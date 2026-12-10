#pragma once

#include <cstdint>
#include <cstddef>
#include <string>
#include <vector>
#include <unordered_map>
#include <thread>
#include <mutex>
#include <condition_variable>
#include <atomic>

namespace smotion {

enum class GgmlType : uint32_t {
    F32  = 0,
    F16  = 1,
    Q4_0 = 2,
    Q8_0 = 8,
    Q4_K = 12,
    Q6_K = 14,
};

struct TensorView {
    std::string name;
    GgmlType type = GgmlType::F32;
    std::vector<uint64_t> dims;
    const uint8_t* data = nullptr;
    size_t nbytes = 0;

    uint64_t ne(size_t i) const { return i < dims.size() ? dims[i] : 1; }
    bool valid() const { return data != nullptr && !dims.empty(); }
};

struct ModelHyperParams {
    std::string arch = "qwen3";
    int n_vocab = 0;
    int n_embd = 0;
    int n_layer = 0;
    int n_head = 0;
    int n_head_kv = 0;
    int n_ff = 0;
    int head_dim = 0;
    int max_seq_len = 1024;
    float rms_eps = 1e-6f;
    float rope_freq_base = 1000000.0f;
    int bos_token_id = 151643;
    int eos_token_id = 151645;
    int eot_token_id = 151645;
};

struct LayerWeights {
    TensorView attn_norm;
    TensorView wq, wk, wv, wo;
    TensorView bq, bk, bv;        // Optional QKV bias (Qwen2.5)
    TensorView q_norm, k_norm;    // Optional QK RMSNorm (Qwen3-1.7B)
    TensorView ffn_norm;
    TensorView w_gate, w_up, w_down;
};

class SmotionGgufEngine {
public:
    SmotionGgufEngine() = default;
    ~SmotionGgufEngine();

    SmotionGgufEngine(const SmotionGgufEngine&) = delete;
    SmotionGgufEngine& operator=(const SmotionGgufEngine&) = delete;

    bool loadModel(const std::string& path, int maxCtxLen, int numThreads, std::string& errOut);
    void unload();
    bool isLoaded() const { return loaded_; }
    std::string getSummary() const;

    /**
     * Generates a JSON object response for Smotion's director prompt.
     * Stops automatically once the root JSON object closes or EOS is reached.
     * Advises OS via MADV_DONTNEED after generation to keep 6 GB RAM phones crash-free.
     */
    std::string generateJson(const std::string& systemPrompt,
                             const std::string& userPrompt,
                             int maxNewTokens,
                             float temperature);

    // Public helpers exposed for unit testing on host VM
    static float fp16ToFp32(uint16_t h);
    static uint16_t fp32ToFp16(float f);
    static void rmsNorm(float* out, const float* x, const TensorView& w, int n, float eps);
    static void matVec(float* out, const TensorView& W, const float* x, int rows, int cols, int numThreads);

private:
    bool parseGguf(std::string& errOut);
    void precomputeRope();
    std::vector<int> encodeText(const std::string& text) const;
    std::string decodeToken(int id) const;
    void forwardToken(int token, int pos, bool computeLogits);
    void initThreadPool();
    void destroyThreadPool();
    void matVecPool(float* out, const TensorView& W, const float* x, int rows, int cols);
    int sampleNextToken(float temperature, uint64_t& rngState) const;
    void resetKvCache();

    int fd_ = -1;
    uint8_t* mapped_ = nullptr;
    size_t mappedSize_ = 0;
    bool loaded_ = false;
    int numThreads_ = 4;

    ModelHyperParams hp_;
    std::unordered_map<std::string, TensorView> tensors_;
    TensorView tok_embd_;
    TensorView output_norm_;
    TensorView output_weight_;
    std::vector<LayerWeights> layers_;

    // Tokenizer vocabulary
    std::vector<std::string> vocab_;
    std::unordered_map<std::string, int> tokenToId_;
    int maxTokenLen_ = 1;

    // Precomputed RoPE tables [max_seq_len * (head_dim / 2)]
    std::vector<float> ropeCos_;
    std::vector<float> ropeSin_;

    // Runtime scratch buffers (zero per-token heap allocations)
    std::vector<float> x_, xb_, xb2_, hb_, hb2_;
    std::vector<float> q_, k_, v_, attnOut_, att_, logits_;

    // Compact FP16 KV-cache (50% less RAM than FP32 for 6 GB Android devices!)
    std::vector<uint16_t> keyCache_;   // [n_layer, max_seq, kv_dim]
    std::vector<uint16_t> valueCache_; // [n_layer, max_seq, kv_dim]

    // Persistent worker thread pool (zero per-token pthread_create overhead!)
    struct PoolJob {
        float* out = nullptr;
        const TensorView* W = nullptr;
        const float* x = nullptr;
        int rows = 0;
        int cols = 0;
        size_t rowBytes = 0;
        int activeThreads = 1;
    };
    std::vector<std::thread> workers_;
    std::mutex poolMutex_;
    std::condition_variable poolCv_;
    std::condition_variable poolDoneCv_;
    PoolJob currentJob_{};
    uint64_t jobGen_ = 0;
    int workersRemaining_ = 0;
    bool poolStop_ = false;
};

} // namespace smotion
