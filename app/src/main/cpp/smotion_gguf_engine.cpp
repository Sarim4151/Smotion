#include "smotion_gguf_engine.h"

#include <algorithm>
#include <cmath>
#include <chrono>
#include <cstring>
#include <fcntl.h>
#include <sstream>
#include <sys/mman.h>
#include <sys/stat.h>
#include <thread>
#include <unistd.h>

#if defined(__ARM_NEON)
#include <arm_neon.h>
#endif

namespace smotion {

namespace {

constexpr uint32_t GGUF_MAGIC = 0x46554747; // "GGUF"
constexpr int QK_K = 256;

struct BufReader {
    const uint8_t* base;
    size_t size;
    size_t off = 0;

    bool ok(size_t n) const { return off + n <= size; }

    template <typename T>
    bool read(T& out) {
        if (!ok(sizeof(T))) return false;
        std::memcpy(&out, base + off, sizeof(T));
        off += sizeof(T);
        return true;
    }

    bool readString(std::string& out) {
        uint64_t len = 0;
        if (!read(len) || !ok(static_cast<size_t>(len))) return false;
        out.assign(reinterpret_cast<const char*>(base + off), static_cast<size_t>(len));
        off += static_cast<size_t>(len);
        return true;
    }

    bool skip(size_t n) {
        if (!ok(n)) return false;
        off += n;
        return true;
    }
};

bool skipGgufValue(BufReader& r, uint32_t vtype) {
    switch (vtype) {
        case 0: case 1: case 7: return r.skip(1);
        case 2: case 3:         return r.skip(2);
        case 4: case 5: case 6: return r.skip(4);
        case 10: case 11: case 12: return r.skip(8);
        case 8: { std::string s; return r.readString(s); }
        case 9: {
            uint32_t elemType = 0;
            uint64_t count = 0;
            if (!r.read(elemType) || !r.read(count)) return false;
            for (uint64_t i = 0; i < count; ++i) {
                if (!skipGgufValue(r, elemType)) return false;
            }
            return true;
        }
        default: return false;
    }
}

bool readGgufInt(BufReader& r, uint32_t vtype, int64_t& out) {
    switch (vtype) {
        case 0: { uint8_t v;  if (!r.read(v)) return false; out = v; return true; }
        case 1: { int8_t v;   if (!r.read(v)) return false; out = v; return true; }
        case 2: { uint16_t v; if (!r.read(v)) return false; out = v; return true; }
        case 3: { int16_t v;  if (!r.read(v)) return false; out = v; return true; }
        case 4: { uint32_t v; if (!r.read(v)) return false; out = v; return true; }
        case 5: { int32_t v;  if (!r.read(v)) return false; out = v; return true; }
        case 10:{ uint64_t v; if (!r.read(v)) return false; out = static_cast<int64_t>(v); return true; }
        case 11:{ int64_t v;  if (!r.read(v)) return false; out = v; return true; }
        default: return skipGgufValue(r, vtype);
    }
}

bool readGgufFloat(BufReader& r, uint32_t vtype, float& out) {
    if (vtype == 6) return r.read(out);
    if (vtype == 12) { double d; if (!r.read(d)) return false; out = static_cast<float>(d); return true; }
    return skipGgufValue(r, vtype);
}

size_t bytesForTensor(GgmlType type, uint64_t nElems) {
    switch (type) {
        case GgmlType::F32:  return static_cast<size_t>(nElems) * 4;
        case GgmlType::F16:  return static_cast<size_t>(nElems) * 2;
        case GgmlType::Q4_0: return static_cast<size_t>((nElems / 32) * 18);
        case GgmlType::Q8_0: return static_cast<size_t>((nElems / 32) * 34);
        case GgmlType::Q4_K: return static_cast<size_t>((nElems / QK_K) * 144); // 2+2+12+128
        case GgmlType::Q6_K: return static_cast<size_t>((nElems / QK_K) * 210); // 128+64+16+2
        default: return 0;
    }
}

static inline void getScaleMinK4(int j, const uint8_t* q, uint8_t& d, uint8_t& m) {
    if (j < 4) {
        d = q[j] & 63;
        m = q[j + 4] & 63;
    } else {
        d = (q[j + 4] & 0x0F) | ((q[j - 4] >> 6) << 4);
        m = (q[j + 4] >> 4)   | ((q[j]     >> 6) << 4);
    }
}

static inline float dotQ4_0(const uint8_t* rowPtr, const float* x, int cols) {
    const int nb = cols / 32;
    float sum = 0.0f;
    for (int b = 0; b < nb; ++b) {
        const uint8_t* blk = rowPtr + b * 18;
        uint16_t d16; std::memcpy(&d16, blk, 2);
        const float d = SmotionGgufEngine::fp16ToFp32(d16);
        const uint8_t* qs = blk + 2;
        const float* xb = x + b * 32;
        float bsum = 0.0f;
#if defined(__ARM_NEON)
        float32x4_t acc0 = vdupq_n_f32(0.0f);
        float32x4_t acc1 = vdupq_n_f32(0.0f);
        for (int j = 0; j < 16; j += 4) {
            float lo[4], hi[4];
            for (int k = 0; k < 4; ++k) {
                uint8_t byte = qs[j + k];
                lo[k] = static_cast<float>((byte & 0x0F) - 8);
                hi[k] = static_cast<float>((byte >> 4) - 8);
            }
            acc0 = vmlaq_f32(acc0, vld1q_f32(lo), vld1q_f32(xb + j));
            acc1 = vmlaq_f32(acc1, vld1q_f32(hi), vld1q_f32(xb + 16 + j));
        }
        bsum = vaddvq_f32(vaddq_f32(acc0, acc1));
#else
        for (int j = 0; j < 16; ++j) {
            const uint8_t byte = qs[j];
            bsum += static_cast<float>((byte & 0x0F) - 8) * xb[j] +
                    static_cast<float>((byte >> 4) - 8) * xb[j + 16];
        }
#endif
        sum += d * bsum;
    }
    return sum;
}

static inline float dotQ8_0(const uint8_t* rowPtr, const float* x, int cols) {
    const int nb = cols / 32;
    float sum = 0.0f;
    for (int b = 0; b < nb; ++b) {
        const uint8_t* blk = rowPtr + b * 34;
        uint16_t d16; std::memcpy(&d16, blk, 2);
        const float d = SmotionGgufEngine::fp16ToFp32(d16);
        const int8_t* qs = reinterpret_cast<const int8_t*>(blk + 2);
        const float* xb = x + b * 32;
        float bsum = 0.0f;
        for (int j = 0; j < 32; ++j) bsum += static_cast<float>(qs[j]) * xb[j];
        sum += d * bsum;
    }
    return sum;
}

static inline float dotQ4_K(const uint8_t* rowPtr, const float* x, int cols) {
    const int nb = cols / QK_K;
    float sum = 0.0f;
    for (int b = 0; b < nb; ++b) {
        const uint8_t* blk = rowPtr + b * 144;
        uint16_t d16, dmin16;
        std::memcpy(&d16, blk, 2);
        std::memcpy(&dmin16, blk + 2, 2);
        const float d = SmotionGgufEngine::fp16ToFp32(d16);
        const float minv = SmotionGgufEngine::fp16ToFp32(dmin16);
        const uint8_t* scales = blk + 4;
        const uint8_t* qs = blk + 16;
        const float* xb = x + b * QK_K;

        int is = 0;
        for (int j = 0; j < QK_K; j += 64) {
            uint8_t sc1, m1, sc2, m2;
            getScaleMinK4(is,     scales, sc1, m1);
            getScaleMinK4(is + 1, scales, sc2, m2);
            const float d1 = d * sc1, mn1 = minv * m1;
            const float d2 = d * sc2, mn2 = minv * m2;
            const uint8_t* q = qs + (j / 2);
#if defined(__ARM_NEON)
            float32x4_t vs1 = vdupq_n_f32(0.0f), vsx1 = vdupq_n_f32(0.0f);
            float32x4_t vs2 = vdupq_n_f32(0.0f), vsx2 = vdupq_n_f32(0.0f);
            const uint8x16_t mask0f = vdupq_n_u8(0x0F);
            for (int l = 0; l < 32; l += 16) {
                const uint8x16_t qb = vld1q_u8(q + l);
                const uint8x16_t lo8 = vandq_u8(qb, mask0f);
                const uint8x16_t hi8 = vshrq_n_u8(qb, 4);

                const uint16x8_t lo16_0 = vmovl_u8(vget_low_u8(lo8));
                const uint16x8_t lo16_1 = vmovl_u8(vget_high_u8(lo8));
                const uint16x8_t hi16_0 = vmovl_u8(vget_low_u8(hi8));
                const uint16x8_t hi16_1 = vmovl_u8(vget_high_u8(hi8));

                const float* xp0 = xb + j + l;
                const float* xp1 = xb + j + 32 + l;

                float32x4_t x0a = vld1q_f32(xp0 + 0),  x0b = vld1q_f32(xp0 + 4);
                float32x4_t x0c = vld1q_f32(xp0 + 8),  x0d = vld1q_f32(xp0 + 12);
                vs1  = vmlaq_f32(vs1,  vcvtq_f32_u32(vmovl_u16(vget_low_u16(lo16_0))),  x0a);
                vs1  = vmlaq_f32(vs1,  vcvtq_f32_u32(vmovl_u16(vget_high_u16(lo16_0))), x0b);
                vs1  = vmlaq_f32(vs1,  vcvtq_f32_u32(vmovl_u16(vget_low_u16(lo16_1))),  x0c);
                vs1  = vmlaq_f32(vs1,  vcvtq_f32_u32(vmovl_u16(vget_high_u16(lo16_1))), x0d);
                vsx1 = vaddq_f32(vsx1, vaddq_f32(vaddq_f32(x0a, x0b), vaddq_f32(x0c, x0d)));

                float32x4_t x1a = vld1q_f32(xp1 + 0),  x1b = vld1q_f32(xp1 + 4);
                float32x4_t x1c = vld1q_f32(xp1 + 8),  x1d = vld1q_f32(xp1 + 12);
                vs2  = vmlaq_f32(vs2,  vcvtq_f32_u32(vmovl_u16(vget_low_u16(hi16_0))),  x1a);
                vs2  = vmlaq_f32(vs2,  vcvtq_f32_u32(vmovl_u16(vget_high_u16(hi16_0))), x1b);
                vs2  = vmlaq_f32(vs2,  vcvtq_f32_u32(vmovl_u16(vget_low_u16(hi16_1))),  x1c);
                vs2  = vmlaq_f32(vs2,  vcvtq_f32_u32(vmovl_u16(vget_high_u16(hi16_1))), x1d);
                vsx2 = vaddq_f32(vsx2, vaddq_f32(vaddq_f32(x1a, x1b), vaddq_f32(x1c, x1d)));
            }
            sum += d1 * vaddvq_f32(vs1) - mn1 * vaddvq_f32(vsx1)
                 + d2 * vaddvq_f32(vs2) - mn2 * vaddvq_f32(vsx2);
#else
            float s1 = 0.0f, sx1 = 0.0f, s2 = 0.0f, sx2 = 0.0f;
            for (int l = 0; l < 32; ++l) {
                const float x0 = xb[j + l];
                const float x1 = xb[j + 32 + l];
                s1  += static_cast<float>(q[l] & 0x0F) * x0;
                sx1 += x0;
                s2  += static_cast<float>(q[l] >> 4)   * x1;
                sx2 += x1;
            }
            sum += d1 * s1 - mn1 * sx1 + d2 * s2 - mn2 * sx2;
#endif
            is += 2;
        }
    }
    return sum;
}

static inline float dotQ6_K(const uint8_t* rowPtr, const float* x, int cols) {
    const int nb = cols / QK_K;
    float sum = 0.0f;
    for (int b = 0; b < nb; ++b) {
        const uint8_t* blk = rowPtr + b * 210;
        const uint8_t* ql = blk;
        const uint8_t* qh = blk + 128;
        const int8_t* sc  = reinterpret_cast<const int8_t*>(blk + 192);
        uint16_t d16; std::memcpy(&d16, blk + 208, 2);
        const float d = SmotionGgufEngine::fp16ToFp32(d16);
        const float* xb = x + b * QK_K;

        for (int n = 0; n < QK_K; n += 128) {
            const uint8_t* qlp = ql + (n / 2);
            const uint8_t* qhp = qh + (n / 4);
            const int8_t* scp  = sc + (n / 16);
            const float* xp    = xb + n;
            for (int l = 0; l < 32; ++l) {
                const int is = l / 16;
                const int8_t q1 = static_cast<int8_t>(((qlp[l]      & 0xF) | (((qhp[l] >> 0) & 3) << 4)) - 32);
                const int8_t q2 = static_cast<int8_t>(((qlp[l + 32] & 0xF) | (((qhp[l] >> 2) & 3) << 4)) - 32);
                const int8_t q3 = static_cast<int8_t>(((qlp[l]      >> 4)  | (((qhp[l] >> 4) & 3) << 4)) - 32);
                const int8_t q4 = static_cast<int8_t>(((qlp[l + 32] >> 4)  | (((qhp[l] >> 6) & 3) << 4)) - 32);
                sum += d * static_cast<float>(scp[is + 0]) * static_cast<float>(q1) * xp[l + 0];
                sum += d * static_cast<float>(scp[is + 2]) * static_cast<float>(q2) * xp[l + 32];
                sum += d * static_cast<float>(scp[is + 4]) * static_cast<float>(q3) * xp[l + 64];
                sum += d * static_cast<float>(scp[is + 6]) * static_cast<float>(q4) * xp[l + 96];
            }
        }
    }
    return sum;
}

static inline float dotF16(const uint8_t* rowPtr, const float* x, int cols) {
    const uint16_t* w = reinterpret_cast<const uint16_t*>(rowPtr);
    float sum = 0.0f;
    for (int j = 0; j < cols; ++j) sum += SmotionGgufEngine::fp16ToFp32(w[j]) * x[j];
    return sum;
}

static inline float dotF32(const uint8_t* rowPtr, const float* x, int cols) {
    const float* w = reinterpret_cast<const float*>(rowPtr);
    float sum = 0.0f;
#if defined(__ARM_NEON)
    float32x4_t acc = vdupq_n_f32(0.0f);
    int j = 0;
    for (; j + 4 <= cols; j += 4) acc = vmlaq_f32(acc, vld1q_f32(w + j), vld1q_f32(x + j));
    sum = vaddvq_f32(acc);
    for (; j < cols; ++j) sum += w[j] * x[j];
#else
    for (int j = 0; j < cols; ++j) sum += w[j] * x[j];
#endif
    return sum;
}

void dequantRow(float* out, const TensorView& W, int row, int cols) {
    const size_t rowBytes = bytesForTensor(W.type, static_cast<uint64_t>(cols));
    const uint8_t* rp = W.data + static_cast<size_t>(row) * rowBytes;
    if (W.type == GgmlType::F32) {
        std::memcpy(out, rp, static_cast<size_t>(cols) * 4);
    } else if (W.type == GgmlType::F16) {
        const uint16_t* p = reinterpret_cast<const uint16_t*>(rp);
        for (int j = 0; j < cols; ++j) out[j] = SmotionGgufEngine::fp16ToFp32(p[j]);
    } else if (W.type == GgmlType::Q4_0) {
        for (int b = 0; b < cols / 32; ++b) {
            const uint8_t* blk = rp + b * 18;
            uint16_t d16; std::memcpy(&d16, blk, 2);
            const float d = SmotionGgufEngine::fp16ToFp32(d16);
            const uint8_t* qs = blk + 2;
            for (int j = 0; j < 16; ++j) {
                out[b * 32 + j]      = d * static_cast<float>((qs[j] & 0x0F) - 8);
                out[b * 32 + j + 16] = d * static_cast<float>((qs[j] >> 4) - 8);
            }
        }
    } else if (W.type == GgmlType::Q8_0) {
        for (int b = 0; b < cols / 32; ++b) {
            const uint8_t* blk = rp + b * 34;
            uint16_t d16; std::memcpy(&d16, blk, 2);
            const float d = SmotionGgufEngine::fp16ToFp32(d16);
            const int8_t* qs = reinterpret_cast<const int8_t*>(blk + 2);
            for (int j = 0; j < 32; ++j) out[b * 32 + j] = d * static_cast<float>(qs[j]);
        }
    } else if (W.type == GgmlType::Q4_K) {
        for (int b = 0; b < cols / QK_K; ++b) {
            const uint8_t* blk = rp + b * 144;
            uint16_t d16, dmin16;
            std::memcpy(&d16, blk, 2);
            std::memcpy(&dmin16, blk + 2, 2);
            const float d = SmotionGgufEngine::fp16ToFp32(d16);
            const float minv = SmotionGgufEngine::fp16ToFp32(dmin16);
            const uint8_t* scales = blk + 4;
            const uint8_t* qs = blk + 16;
            float* dst = out + b * QK_K;
            int is = 0;
            for (int j = 0; j < QK_K; j += 64) {
                uint8_t sc1, m1, sc2, m2;
                getScaleMinK4(is,     scales, sc1, m1);
                getScaleMinK4(is + 1, scales, sc2, m2);
                const float d1 = d * sc1, mn1 = minv * m1;
                const float d2 = d * sc2, mn2 = minv * m2;
                const uint8_t* q = qs + (j / 2);
                for (int l = 0; l < 32; ++l) {
                    dst[j + l]      = d1 * static_cast<float>(q[l] & 0x0F) - mn1;
                    dst[j + 32 + l] = d2 * static_cast<float>(q[l] >> 4)   - mn2;
                }
                is += 2;
            }
        }
    } else if (W.type == GgmlType::Q6_K) {
        for (int b = 0; b < cols / QK_K; ++b) {
            const uint8_t* blk = rp + b * 210;
            const uint8_t* ql = blk;
            const uint8_t* qh = blk + 128;
            const int8_t* sc  = reinterpret_cast<const int8_t*>(blk + 192);
            uint16_t d16; std::memcpy(&d16, blk + 208, 2);
            const float d = SmotionGgufEngine::fp16ToFp32(d16);
            float* dst = out + b * QK_K;
            for (int n = 0; n < QK_K; n += 128) {
                const uint8_t* qlp = ql + (n / 2);
                const uint8_t* qhp = qh + (n / 4);
                const int8_t* scp  = sc + (n / 16);
                for (int l = 0; l < 32; ++l) {
                    const int is = l / 16;
                    const int8_t q1 = static_cast<int8_t>(((qlp[l]      & 0xF) | (((qhp[l] >> 0) & 3) << 4)) - 32);
                    const int8_t q2 = static_cast<int8_t>(((qlp[l + 32] & 0xF) | (((qhp[l] >> 2) & 3) << 4)) - 32);
                    const int8_t q3 = static_cast<int8_t>(((qlp[l]      >> 4)  | (((qhp[l] >> 4) & 3) << 4)) - 32);
                    const int8_t q4 = static_cast<int8_t>(((qlp[l + 32] >> 4)  | (((qhp[l] >> 6) & 3) << 4)) - 32);
                    dst[n + l + 0]  = d * static_cast<float>(scp[is + 0]) * static_cast<float>(q1);
                    dst[n + l + 32] = d * static_cast<float>(scp[is + 2]) * static_cast<float>(q2);
                    dst[n + l + 64] = d * static_cast<float>(scp[is + 4]) * static_cast<float>(q3);
                    dst[n + l + 96] = d * static_cast<float>(scp[is + 6]) * static_cast<float>(q4);
                }
            }
        }
    }
}

void addBiasIfPresent(float* out, const TensorView& b, int n) {
    if (!b.valid()) return;
    if (b.type == GgmlType::F32) {
        const float* bp = reinterpret_cast<const float*>(b.data);
        for (int i = 0; i < n; ++i) out[i] += bp[i];
    } else if (b.type == GgmlType::F16) {
        const uint16_t* bp = reinterpret_cast<const uint16_t*>(b.data);
        for (int i = 0; i < n; ++i) out[i] += SmotionGgufEngine::fp16ToFp32(bp[i]);
    }
}

} // namespace

SmotionGgufEngine::~SmotionGgufEngine() {
    unload();
}

float SmotionGgufEngine::fp16ToFp32(uint16_t h) {
    const uint32_t sign = (static_cast<uint32_t>(h & 0x8000u)) << 16;
    uint32_t exp = (h & 0x7C00u) >> 10;
    uint32_t mant = h & 0x03FFu;
    uint32_t f = 0;
    if (exp == 0) {
        if (mant == 0) {
            f = sign;
        } else {
            exp = 1;
            while ((mant & 0x0400u) == 0) { mant <<= 1; exp--; }
            mant &= 0x03FFu;
            f = sign | ((exp + 112u) << 23) | (mant << 13);
        }
    } else if (exp == 31) {
        f = sign | 0x7F800000u | (mant << 13);
    } else {
        f = sign | ((exp + 112u) << 23) | (mant << 13);
    }
    float out;
    std::memcpy(&out, &f, 4);
    return out;
}

uint16_t SmotionGgufEngine::fp32ToFp16(float f) {
    uint32_t bits;
    std::memcpy(&bits, &f, 4);
    const uint32_t sign = (bits >> 16) & 0x8000u;
    int32_t exp = static_cast<int32_t>((bits >> 23) & 0xFFu) - 127 + 15;
    uint32_t mant = bits & 0x007FFFFFu;
    if (exp <= 0) return static_cast<uint16_t>(sign);
    if (exp >= 31) return static_cast<uint16_t>(sign | 0x7C00u);
    return static_cast<uint16_t>(sign | (static_cast<uint32_t>(exp) << 10) | (mant >> 13));
}

void SmotionGgufEngine::rmsNorm(float* out, const float* x, const TensorView& w, int n, float eps) {
    float ss = 0.0f;
    for (int i = 0; i < n; ++i) ss += x[i] * x[i];
    const float inv = 1.0f / std::sqrt(ss / static_cast<float>(n) + eps);
    if (w.type == GgmlType::F32) {
        const float* wp = reinterpret_cast<const float*>(w.data);
        for (int i = 0; i < n; ++i) out[i] = x[i] * inv * wp[i];
    } else if (w.type == GgmlType::F16) {
        const uint16_t* wp = reinterpret_cast<const uint16_t*>(w.data);
        for (int i = 0; i < n; ++i) out[i] = x[i] * inv * fp16ToFp32(wp[i]);
    } else {
        for (int i = 0; i < n; ++i) out[i] = x[i] * inv;
    }
}

void SmotionGgufEngine::matVec(float* out, const TensorView& W, const float* x, int rows, int cols, int numThreads) {
    const size_t rowBytes = bytesForTensor(W.type, static_cast<uint64_t>(cols));
    auto worker = [&](int rStart, int rEnd) {
        for (int r = rStart; r < rEnd; ++r) {
            const uint8_t* rp = W.data + static_cast<size_t>(r) * rowBytes;
            switch (W.type) {
                case GgmlType::Q4_0: out[r] = dotQ4_0(rp, x, cols); break;
                case GgmlType::Q8_0: out[r] = dotQ8_0(rp, x, cols); break;
                case GgmlType::Q4_K: out[r] = dotQ4_K(rp, x, cols); break;
                case GgmlType::Q6_K: out[r] = dotQ6_K(rp, x, cols); break;
                case GgmlType::F16:  out[r] = dotF16(rp, x, cols);  break;
                case GgmlType::F32:  out[r] = dotF32(rp, x, cols);  break;
            }
        }
    };
    const int threads = std::max(1, std::min(numThreads, rows / 64));
    if (threads <= 1) {
        worker(0, rows);
        return;
    }
    std::vector<std::thread> pool;
    pool.reserve(static_cast<size_t>(threads - 1));
    const int chunk = (rows + threads - 1) / threads;
    for (int t = 1; t < threads; ++t) {
        const int r0 = t * chunk;
        const int r1 = std::min(rows, r0 + chunk);
        if (r0 < r1) pool.emplace_back(worker, r0, r1);
    }
    worker(0, std::min(rows, chunk));
    for (auto& th : pool) th.join();
}

static inline void runMatVecRange(float* out, const TensorView& W, const float* x, int rStart, int rEnd, int cols, size_t rowBytes) {
    for (int r = rStart; r < rEnd; ++r) {
        const uint8_t* rp = W.data + static_cast<size_t>(r) * rowBytes;
        switch (W.type) {
            case GgmlType::Q4_0: out[r] = dotQ4_0(rp, x, cols); break;
            case GgmlType::Q8_0: out[r] = dotQ8_0(rp, x, cols); break;
            case GgmlType::Q4_K: out[r] = dotQ4_K(rp, x, cols); break;
            case GgmlType::Q6_K: out[r] = dotQ6_K(rp, x, cols); break;
            case GgmlType::F16:  out[r] = dotF16(rp, x, cols);  break;
            case GgmlType::F32:  out[r] = dotF32(rp, x, cols);  break;
        }
    }
}

void SmotionGgufEngine::initThreadPool() {
    destroyThreadPool();
    const int nWorkers = std::max(0, numThreads_ - 1);
    if (nWorkers <= 0) return;
    poolStop_ = false;
    jobGen_ = 0;
    workersRemaining_ = 0;
    workers_.reserve(static_cast<size_t>(nWorkers));
    for (int tid = 1; tid <= nWorkers; ++tid) {
        workers_.emplace_back([this, tid]() {
            uint64_t seenGen = 0;
            while (true) {
                PoolJob job;
                {
                    std::unique_lock<std::mutex> lk(poolMutex_);
                    poolCv_.wait(lk, [&]() { return poolStop_ || jobGen_ != seenGen; });
                    if (poolStop_) return;
                    seenGen = jobGen_;
                    job = currentJob_;
                }
                if (tid < job.activeThreads) {
                    const int chunk = (job.rows + job.activeThreads - 1) / job.activeThreads;
                    const int r0 = tid * chunk;
                    const int r1 = std::min(job.rows, r0 + chunk);
                    if (r0 < r1) {
                        runMatVecRange(job.out, *job.W, job.x, r0, r1, job.cols, job.rowBytes);
                    }
                }
                {
                    std::lock_guard<std::mutex> lk(poolMutex_);
                    if (--workersRemaining_ == 0) {
                        poolDoneCv_.notify_one();
                    }
                }
            }
        });
    }
}

void SmotionGgufEngine::destroyThreadPool() {
    if (workers_.empty()) return;
    {
        std::lock_guard<std::mutex> lk(poolMutex_);
        poolStop_ = true;
    }
    poolCv_.notify_all();
    for (auto& w : workers_) {
        if (w.joinable()) w.join();
    }
    workers_.clear();
}

void SmotionGgufEngine::matVecPool(float* out, const TensorView& W, const float* x, int rows, int cols) {
    const size_t rowBytes = bytesForTensor(W.type, static_cast<uint64_t>(cols));
    const int active = std::max(1, std::min(numThreads_, rows / 64));
    if (active <= 1 || workers_.empty()) {
        runMatVecRange(out, W, x, 0, rows, cols, rowBytes);
        return;
    }
    {
        std::lock_guard<std::mutex> lk(poolMutex_);
        currentJob_ = PoolJob{out, &W, x, rows, cols, rowBytes, active};
        workersRemaining_ = static_cast<int>(workers_.size());
        ++jobGen_;
    }
    poolCv_.notify_all();

    // Main thread executes chunk 0
    const int chunk = (rows + active - 1) / active;
    runMatVecRange(out, W, x, 0, std::min(rows, chunk), cols, rowBytes);

    {
        std::unique_lock<std::mutex> lk(poolMutex_);
        poolDoneCv_.wait(lk, [&]() { return workersRemaining_ == 0; });
    }
}

void SmotionGgufEngine::unload() {
    destroyThreadPool();
    if (mapped_ && mapped_ != MAP_FAILED) {
        madvise(mapped_, mappedSize_, MADV_DONTNEED);
        munmap(mapped_, mappedSize_);
    }
    if (fd_ >= 0) close(fd_);
    mapped_ = nullptr;
    mappedSize_ = 0;
    fd_ = -1;
    loaded_ = false;
    tensors_.clear();
    layers_.clear();
    vocab_.clear();
    tokenToId_.clear();
    ropeCos_.clear();
    ropeSin_.clear();
    x_.clear(); xb_.clear(); xb2_.clear(); hb_.clear(); hb2_.clear();
    q_.clear(); k_.clear(); v_.clear(); attnOut_.clear(); att_.clear(); logits_.clear();
    keyCache_.clear(); keyCache_.shrink_to_fit();
    valueCache_.clear(); valueCache_.shrink_to_fit();
}

void SmotionGgufEngine::precomputeRope() {
    const int half = hp_.head_dim / 2;
    ropeCos_.resize(static_cast<size_t>(hp_.max_seq_len) * half);
    ropeSin_.resize(static_cast<size_t>(hp_.max_seq_len) * half);
    std::vector<float> invFreq(static_cast<size_t>(half));
    for (int i = 0; i < half; ++i) {
        invFreq[static_cast<size_t>(i)] = 1.0f / std::pow(hp_.rope_freq_base, static_cast<float>(2 * i) / static_cast<float>(hp_.head_dim));
    }
    for (int pos = 0; pos < hp_.max_seq_len; ++pos) {
        const size_t base = static_cast<size_t>(pos) * half;
        for (int i = 0; i < half; ++i) {
            const float ang = static_cast<float>(pos) * invFreq[static_cast<size_t>(i)];
            ropeCos_[base + i] = std::cos(ang);
            ropeSin_[base + i] = std::sin(ang);
        }
    }
}

bool SmotionGgufEngine::loadModel(const std::string& path, int maxCtxLen, int numThreads, std::string& errOut) {
    unload();
    numThreads_ = std::max(1, std::min(numThreads, 8));
    hp_ = ModelHyperParams{};
    hp_.max_seq_len = std::max(256, std::min(maxCtxLen, 2048));

    fd_ = open(path.c_str(), O_RDONLY);
    if (fd_ < 0) {
        errOut = "Cannot open GGUF file: " + path;
        return false;
    }
    struct stat st{};
    if (fstat(fd_, &st) != 0 || st.st_size < 64) {
        errOut = "GGUF file is empty or unreadable.";
        unload();
        return false;
    }
    mappedSize_ = static_cast<size_t>(st.st_size);
    mapped_ = static_cast<uint8_t*>(mmap(nullptr, mappedSize_, PROT_READ, MAP_PRIVATE, fd_, 0));
    if (mapped_ == MAP_FAILED) {
        errOut = "mmap() failed for GGUF file.";
        unload();
        return false;
    }
    madvise(mapped_, mappedSize_, MADV_NORMAL);

    if (!parseGguf(errOut)) {
        unload();
        return false;
    }

    precomputeRope();

    const int qDim = hp_.n_head * hp_.head_dim;
    const int kvDim = hp_.n_head_kv * hp_.head_dim;
    x_.assign(static_cast<size_t>(hp_.n_embd), 0.0f);
    xb_.assign(static_cast<size_t>(hp_.n_embd), 0.0f);
    xb2_.assign(static_cast<size_t>(hp_.n_embd), 0.0f);
    hb_.assign(static_cast<size_t>(hp_.n_ff), 0.0f);
    hb2_.assign(static_cast<size_t>(hp_.n_ff), 0.0f);
    q_.assign(static_cast<size_t>(qDim), 0.0f);
    k_.assign(static_cast<size_t>(kvDim), 0.0f);
    v_.assign(static_cast<size_t>(kvDim), 0.0f);
    attnOut_.assign(static_cast<size_t>(qDim), 0.0f);
    att_.assign(static_cast<size_t>(hp_.n_head) * static_cast<size_t>(hp_.max_seq_len), 0.0f);
    logits_.assign(static_cast<size_t>(hp_.n_vocab), 0.0f);
    keyCache_.assign(static_cast<size_t>(hp_.n_layer) * hp_.max_seq_len * kvDim, 0);
    valueCache_.assign(static_cast<size_t>(hp_.n_layer) * hp_.max_seq_len * kvDim, 0);

    initThreadPool();
    loaded_ = true;
    return true;
}

bool SmotionGgufEngine::parseGguf(std::string& errOut) {
    BufReader r{mapped_, mappedSize_, 0};
    uint32_t magic = 0, version = 0;
    uint64_t tensorCount = 0, kvCount = 0;
    if (!r.read(magic) || magic != GGUF_MAGIC) {
        errOut = "Invalid GGUF magic header.";
        return false;
    }
    if (!r.read(version) || version < 2 || version > 3) {
        errOut = "Unsupported GGUF version (need v2 or v3).";
        return false;
    }
    if (!r.read(tensorCount) || !r.read(kvCount)) {
        errOut = "Truncated GGUF header.";
        return false;
    }

    uint64_t alignment = 32;
    for (uint64_t i = 0; i < kvCount; ++i) {
        std::string key;
        uint32_t vtype = 0;
        if (!r.readString(key) || !r.read(vtype)) {
            errOut = "Corrupt GGUF metadata key.";
            return false;
        }
        if (key == "general.architecture" && vtype == 8) {
            if (!r.readString(hp_.arch)) return false;
        } else if (key == "general.alignment") {
            int64_t v = 32; if (!readGgufInt(r, vtype, v)) return false; alignment = static_cast<uint64_t>(v);
        } else if (key.size() > 12 && key.rfind(".block_count") == key.size() - 12) {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.n_layer = static_cast<int>(v);
        } else if (key.size() > 17 && key.rfind(".embedding_length") == key.size() - 17) {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.n_embd = static_cast<int>(v);
        } else if (key.size() > 21 && key.rfind(".attention.head_count") == key.size() - 21) {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.n_head = static_cast<int>(v);
        } else if (key.size() > 24 && key.rfind(".attention.head_count_kv") == key.size() - 24) {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.n_head_kv = static_cast<int>(v);
        } else if (key.size() > 20 && key.rfind(".feed_forward_length") == key.size() - 20) {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.n_ff = static_cast<int>(v);
        } else if (key.size() > 21 && key.rfind(".attention.key_length") == key.size() - 21) {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.head_dim = static_cast<int>(v);
        } else if (key.size() > 15 && key.rfind(".rope.freq_base") == key.size() - 15) {
            float v = 1000000.0f; if (!readGgufFloat(r, vtype, v)) return false; hp_.rope_freq_base = v;
        } else if (key.size() > 33 && key.rfind(".attention.layer_norm_rms_epsilon") == key.size() - 33) {
            float v = 1e-6f; if (!readGgufFloat(r, vtype, v)) return false; hp_.rms_eps = v;
        } else if (key == "tokenizer.ggml.bos_token_id") {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.bos_token_id = static_cast<int>(v);
        } else if (key == "tokenizer.ggml.eos_token_id") {
            int64_t v = 0; if (!readGgufInt(r, vtype, v)) return false; hp_.eos_token_id = static_cast<int>(v);
        } else if (key == "tokenizer.ggml.tokens" && vtype == 9) {
            uint32_t elemType = 0;
            uint64_t count = 0;
            if (!r.read(elemType) || !r.read(count) || elemType != 8) return false;
            vocab_.resize(static_cast<size_t>(count));
            tokenToId_.reserve(static_cast<size_t>(count));
            for (uint64_t t = 0; t < count; ++t) {
                if (!r.readString(vocab_[static_cast<size_t>(t)])) return false;
                const std::string& tok = vocab_[static_cast<size_t>(t)];
                tokenToId_[tok] = static_cast<int>(t);
                if (static_cast<int>(tok.size()) > maxTokenLen_) maxTokenLen_ = static_cast<int>(tok.size());
            }
            hp_.n_vocab = static_cast<int>(count);
        } else {
            if (!skipGgufValue(r, vtype)) {
                errOut = "Unsupported GGUF metadata type on key: " + key;
                return false;
            }
        }
    }

    if (hp_.n_head_kv == 0) hp_.n_head_kv = hp_.n_head;
    if (hp_.head_dim == 0 && hp_.n_head > 0) hp_.head_dim = hp_.n_embd / hp_.n_head;
    if (hp_.n_layer <= 0 || hp_.n_embd <= 0 || hp_.n_head <= 0 || hp_.n_vocab <= 0) {
        errOut = "Missing required GGUF Transformer dimensions.";
        return false;
    }

    struct RawTensorInfo {
        std::string name;
        std::vector<uint64_t> dims;
        GgmlType type;
        uint64_t relOffset;
    };
    std::vector<RawTensorInfo> rawInfos;
    rawInfos.reserve(static_cast<size_t>(tensorCount));
    for (uint64_t i = 0; i < tensorCount; ++i) {
        RawTensorInfo ti;
        uint32_t nDims = 0, tType = 0;
        if (!r.readString(ti.name) || !r.read(nDims)) {
            errOut = "Corrupt GGUF tensor header.";
            return false;
        }
        ti.dims.resize(nDims);
        for (uint32_t d = 0; d < nDims; ++d) {
            if (!r.read(ti.dims[d])) return false;
        }
        if (!r.read(tType) || !r.read(ti.relOffset)) return false;
        ti.type = static_cast<GgmlType>(tType);
        rawInfos.push_back(std::move(ti));
    }

    const size_t dataStart = (r.off + static_cast<size_t>(alignment) - 1) & ~(static_cast<size_t>(alignment) - 1);
    for (const auto& ti : rawInfos) {
        uint64_t elems = 1;
        for (uint64_t d : ti.dims) elems *= d;
        const size_t nbytes = bytesForTensor(ti.type, elems);
        const size_t absOff = dataStart + static_cast<size_t>(ti.relOffset);
        if (nbytes == 0 || absOff + nbytes > mappedSize_) {
            errOut = "Unsupported tensor quant or OOB: " + ti.name + " (use Q4_0, Q4_K_M, Q6_K, Q8_0, F16, or F32 GGUF)";
            return false;
        }
        TensorView tv;
        tv.name = ti.name;
        tv.type = ti.type;
        tv.dims = ti.dims;
        tv.data = mapped_ + absOff;
        tv.nbytes = nbytes;
        tensors_[ti.name] = std::move(tv);
    }

    auto findT = [&](const std::string& name) -> TensorView {
        auto it = tensors_.find(name);
        return it != tensors_.end() ? it->second : TensorView{};
    };

    tok_embd_ = findT("token_embd.weight");
    output_norm_ = findT("output_norm.weight");
    output_weight_ = findT("output.weight");
    if (!output_weight_.valid()) output_weight_ = tok_embd_;
    if (!tok_embd_.valid() || !output_norm_.valid()) {
        errOut = "GGUF missing token_embd.weight or output_norm.weight.";
        return false;
    }

    layers_.resize(static_cast<size_t>(hp_.n_layer));
    for (int l = 0; l < hp_.n_layer; ++l) {
        const std::string p = "blk." + std::to_string(l) + ".";
        auto& lw = layers_[static_cast<size_t>(l)];
        lw.attn_norm = findT(p + "attn_norm.weight");
        lw.wq = findT(p + "attn_q.weight");
        lw.wk = findT(p + "attn_k.weight");
        lw.wv = findT(p + "attn_v.weight");
        lw.wo = findT(p + "attn_output.weight");
        lw.bq = findT(p + "attn_q.bias");
        lw.bk = findT(p + "attn_k.bias");
        lw.bv = findT(p + "attn_v.bias");
        lw.q_norm = findT(p + "attn_q_norm.weight");
        lw.k_norm = findT(p + "attn_k_norm.weight");
        lw.ffn_norm = findT(p + "ffn_norm.weight");
        lw.w_gate = findT(p + "ffn_gate.weight");
        lw.w_up = findT(p + "ffn_up.weight");
        lw.w_down = findT(p + "ffn_down.weight");
        if (!lw.wq.valid() || !lw.wk.valid() || !lw.wv.valid() || !lw.wo.valid() || !lw.w_gate.valid() || !lw.w_up.valid() || !lw.w_down.valid()) {
            errOut = "GGUF layer " + std::to_string(l) + " is missing core attention/FFN weights.";
            return false;
        }
    }

    auto itImEnd = tokenToId_.find("<|im_end|>");
    if (itImEnd != tokenToId_.end()) hp_.eot_token_id = itImEnd->second;
    else {
        auto itEot = tokenToId_.find("<|eot_id|>");
        if (itEot != tokenToId_.end()) hp_.eot_token_id = itEot->second;
        else hp_.eot_token_id = hp_.eos_token_id;
    }
    return true;
}

std::string SmotionGgufEngine::getSummary() const {
    if (!loaded_) return "Not loaded";
    std::ostringstream oss;
    const size_t kvMb = (keyCache_.size() + valueCache_.size()) * 2 / (1024 * 1024);
    oss << hp_.arch << " (" << hp_.n_layer << "L, d=" << hp_.n_embd
        << ", FP16-KV=" << kvMb << "MB, " << numThreads_ << "T ARM64 NEON)";
    return oss.str();
}

void SmotionGgufEngine::resetKvCache() {
    std::fill(keyCache_.begin(), keyCache_.end(), 0);
    std::fill(valueCache_.begin(), valueCache_.end(), 0);
}

std::vector<int> SmotionGgufEngine::encodeText(const std::string& text) const {
    std::vector<int> out;
    if (text.empty()) return out;
    const bool usesGMarker = tokenToId_.find("\xC4\xA0the") != tokenToId_.end() || tokenToId_.find("\xC4\xA0") != tokenToId_.end();
    const bool usesSpMarker = !usesGMarker && (tokenToId_.find("\xE2\x96\x81the") != tokenToId_.end());

    std::string norm;
    norm.reserve(text.size() * 2);
    for (size_t i = 0; i < text.size(); ++i) {
        char c = text[i];
        if (usesGMarker && c == ' ') norm += "\xC4\xA0";
        else if (usesGMarker && c == '\n') norm += "\xC4\x8A";
        else if (usesSpMarker && c == ' ') norm += "\xE2\x96\x81";
        else norm.push_back(c);
    }

    size_t pos = 0;
    while (pos < norm.size()) {
        int bestId = -1;
        size_t bestLen = 0;
        const size_t maxL = std::min(static_cast<size_t>(maxTokenLen_), norm.size() - pos);
        for (size_t len = maxL; len >= 1; --len) {
            auto it = tokenToId_.find(norm.substr(pos, len));
            if (it != tokenToId_.end()) {
                bestId = it->second;
                bestLen = len;
                break;
            }
        }
        if (bestId >= 0) {
            out.push_back(bestId);
            pos += bestLen;
        } else {
            pos += 1;
        }
    }
    return out;
}

std::string SmotionGgufEngine::decodeToken(int id) const {
    if (id < 0 || id >= static_cast<int>(vocab_.size())) return "";
    const std::string& s = vocab_[static_cast<size_t>(id)];
    std::string out;
    out.reserve(s.size());
    for (size_t i = 0; i < s.size();) {
        if (i + 1 < s.size() && static_cast<uint8_t>(s[i]) == 0xC4 && static_cast<uint8_t>(s[i + 1]) == 0xA0) {
            out.push_back(' '); i += 2;
        } else if (i + 1 < s.size() && static_cast<uint8_t>(s[i]) == 0xC4 && static_cast<uint8_t>(s[i + 1]) == 0x8A) {
            out.push_back('\n'); i += 2;
        } else if (i + 2 < s.size() && static_cast<uint8_t>(s[i]) == 0xE2 && static_cast<uint8_t>(s[i + 1]) == 0x96 && static_cast<uint8_t>(s[i + 2]) == 0x81) {
            out.push_back(' '); i += 3;
        } else {
            out.push_back(s[i]); i += 1;
        }
    }
    return out;
}

void SmotionGgufEngine::forwardToken(int token, int pos, bool computeLogits) {
    const int d = hp_.n_embd;
    const int hd = hp_.head_dim;
    const int half = hd / 2;
    const int qDim = hp_.n_head * hd;
    const int kvDim = hp_.n_head_kv * hd;
    const int kvMul = hp_.n_head / hp_.n_head_kv;
    const float* cosP = ropeCos_.data() + static_cast<size_t>(pos) * half;
    const float* sinP = ropeSin_.data() + static_cast<size_t>(pos) * half;

    dequantRow(x_.data(), tok_embd_, token, d);

    for (int l = 0; l < hp_.n_layer; ++l) {
        const auto& lw = layers_[static_cast<size_t>(l)];
        rmsNorm(xb_.data(), x_.data(), lw.attn_norm, d, hp_.rms_eps);

        matVecPool(q_.data(), lw.wq, xb_.data(), qDim, d);
        matVecPool(k_.data(), lw.wk, xb_.data(), kvDim, d);
        matVecPool(v_.data(), lw.wv, xb_.data(), kvDim, d);
        addBiasIfPresent(q_.data(), lw.bq, qDim);
        addBiasIfPresent(k_.data(), lw.bk, kvDim);
        addBiasIfPresent(v_.data(), lw.bv, kvDim);

        if (lw.q_norm.valid()) {
            for (int h = 0; h < hp_.n_head; ++h)
                rmsNorm(q_.data() + h * hd, q_.data() + h * hd, lw.q_norm, hd, hp_.rms_eps);
        }
        if (lw.k_norm.valid()) {
            for (int h = 0; h < hp_.n_head_kv; ++h)
                rmsNorm(k_.data() + h * hd, k_.data() + h * hd, lw.k_norm, hd, hp_.rms_eps);
        }

        // Precomputed NeoX half-split RoPE
        for (int h = 0; h < hp_.n_head; ++h) {
            float* qh = q_.data() + h * hd;
            for (int i = 0; i < half; ++i) {
                const float ca = cosP[i], sa = sinP[i];
                const float q0 = qh[i], q1 = qh[i + half];
                qh[i]        = q0 * ca - q1 * sa;
                qh[i + half] = q0 * sa + q1 * ca;
            }
        }
        for (int h = 0; h < hp_.n_head_kv; ++h) {
            float* kh = k_.data() + h * hd;
            for (int i = 0; i < half; ++i) {
                const float ca = cosP[i], sa = sinP[i];
                const float k0 = kh[i], k1 = kh[i + half];
                kh[i]        = k0 * ca - k1 * sa;
                kh[i + half] = k0 * sa + k1 * ca;
            }
        }

        // Store K/V into compact FP16 cache
        const size_t layerOff = static_cast<size_t>(l) * hp_.max_seq_len * kvDim;
        uint16_t* kDst = keyCache_.data() + layerOff + static_cast<size_t>(pos) * kvDim;
        uint16_t* vDst = valueCache_.data() + layerOff + static_cast<size_t>(pos) * kvDim;
        for (int i = 0; i < kvDim; ++i) {
            kDst[i] = fp32ToFp16(k_[static_cast<size_t>(i)]);
            vDst[i] = fp32ToFp16(v_[static_cast<size_t>(i)]);
        }

        // Grouped-Query Attention (zero heap allocations)
        const float scale = 1.0f / std::sqrt(static_cast<float>(hd));
        std::fill(attnOut_.begin(), attnOut_.end(), 0.0f);
        for (int h = 0; h < hp_.n_head; ++h) {
            const float* qh = q_.data() + h * hd;
            float* attH = att_.data() + static_cast<size_t>(h) * hp_.max_seq_len;
            const int kvh = h / kvMul;
            float maxScore = -1e30f;
            for (int t = 0; t <= pos; ++t) {
                const uint16_t* kt = keyCache_.data() + layerOff + static_cast<size_t>(t) * kvDim + kvh * hd;
                float sc = 0.0f;
                for (int i = 0; i < hd; ++i) sc += qh[i] * fp16ToFp32(kt[i]);
                sc *= scale;
                attH[t] = sc;
                if (sc > maxScore) maxScore = sc;
            }
            float sumExp = 0.0f;
            for (int t = 0; t <= pos; ++t) {
                attH[t] = std::exp(attH[t] - maxScore);
                sumExp += attH[t];
            }
            const float invSum = 1.0f / sumExp;
            float* outH = attnOut_.data() + h * hd;
            for (int t = 0; t <= pos; ++t) {
                const float a = attH[t] * invSum;
                const uint16_t* vt = valueCache_.data() + layerOff + static_cast<size_t>(t) * kvDim + kvh * hd;
                for (int i = 0; i < hd; ++i) outH[i] += a * fp16ToFp32(vt[i]);
            }
        }

        matVecPool(xb2_.data(), lw.wo, attnOut_.data(), d, qDim);
        for (int i = 0; i < d; ++i) x_[i] += xb2_[i];

        // SwiGLU FFN
        rmsNorm(xb_.data(), x_.data(), lw.ffn_norm, d, hp_.rms_eps);
        matVecPool(hb_.data(), lw.w_gate, xb_.data(), hp_.n_ff, d);
        matVecPool(hb2_.data(), lw.w_up, xb_.data(), hp_.n_ff, d);
        for (int i = 0; i < hp_.n_ff; ++i) {
            const float g = hb_[i];
            hb_[i] = (g / (1.0f + std::exp(-g))) * hb2_[i];
        }
        matVecPool(xb_.data(), lw.w_down, hb_.data(), d, hp_.n_ff);
        for (int i = 0; i < d; ++i) x_[i] += xb_[i];
    }

    if (computeLogits) {
        rmsNorm(x_.data(), x_.data(), output_norm_, d, hp_.rms_eps);
        matVecPool(logits_.data(), output_weight_, x_.data(), hp_.n_vocab, d);
    }
}

int SmotionGgufEngine::sampleNextToken(float temperature, uint64_t& rngState) const {
    if (temperature <= 0.05f) {
        return static_cast<int>(std::max_element(logits_.begin(), logits_.end()) - logits_.begin());
    }
    constexpr int K = 32;
    std::vector<std::pair<float, int>> top;
    top.reserve(static_cast<size_t>(hp_.n_vocab));
    for (int i = 0; i < hp_.n_vocab; ++i) top.emplace_back(logits_[static_cast<size_t>(i)], i);
    std::partial_sort(top.begin(), top.begin() + std::min(K, hp_.n_vocab), top.end(),
                      [](const auto& a, const auto& b) { return a.first > b.first; });
    const int lim = std::min(K, hp_.n_vocab);
    const float maxL = top[0].first;
    float sum = 0.0f;
    std::vector<float> probs(static_cast<size_t>(lim));
    for (int i = 0; i < lim; ++i) {
        probs[static_cast<size_t>(i)] = std::exp((top[static_cast<size_t>(i)].first - maxL) / temperature);
        sum += probs[static_cast<size_t>(i)];
    }
    rngState ^= rngState >> 12;
    rngState ^= rngState << 25;
    rngState ^= rngState >> 27;
    const float r = static_cast<float>((rngState * 0x2545F4914F6CDD1DULL) >> 40) / static_cast<float>(1 << 24);
    float cdf = 0.0f;
    for (int i = 0; i < lim; ++i) {
        cdf += probs[static_cast<size_t>(i)] / sum;
        if (r <= cdf) return top[static_cast<size_t>(i)].second;
    }
    return top[0].second;
}

std::string SmotionGgufEngine::generateJson(
    const std::string& systemPrompt,
    const std::string& userPrompt,
    int maxNewTokens,
    float temperature
) {
    if (!loaded_) return "";
    resetKvCache();

    const bool isLlama3 = (tokenToId_.find("<|start_header_id|>") != tokenToId_.end()) &&
                          (tokenToId_.find("<|im_start|>") == tokenToId_.end());

    std::string promptBody;
    std::string assistantSuffix;
    if (isLlama3) {
        promptBody =
            "<|begin_of_text|><|start_header_id|>system<|end_header_id|>\n\n" + systemPrompt + "<|eot_id|>"
            "<|start_header_id|>user<|end_header_id|>\n\n" + userPrompt + "<|eot_id|>";
        assistantSuffix = "<|start_header_id|>assistant<|end_header_id|>\n\n{";
    } else {
        // /no_think disables Qwen3 thinking-tag overhead so JSON starts immediately
        promptBody =
            "<|im_start|>system\n" + systemPrompt + "\n/no_think<|im_end|>\n"
            "<|im_start|>user\n" + userPrompt + "<|im_end|>\n";
        assistantSuffix = "<|im_start|>assistant\n{";
    }

    std::vector<int> bodyTokens = encodeText(promptBody);
    std::vector<int> suffixTokens = encodeText(assistantSuffix);
    if (bodyTokens.empty() || suffixTokens.empty()) return "";

    // Reserve at least 128 tokens for JSON generation and NEVER truncate assistantSuffix
    const int maxBodyTokens = std::max(32, hp_.max_seq_len - 128 - static_cast<int>(suffixTokens.size()));
    if (static_cast<int>(bodyTokens.size()) > maxBodyTokens) {
        bodyTokens.resize(static_cast<size_t>(maxBodyTokens));
    }
    std::vector<int> promptTokens;
    promptTokens.reserve(bodyTokens.size() + suffixTokens.size());
    promptTokens.insert(promptTokens.end(), bodyTokens.begin(), bodyTokens.end());
    promptTokens.insert(promptTokens.end(), suffixTokens.begin(), suffixTokens.end());

    const auto deadline = std::chrono::steady_clock::now() + std::chrono::seconds(45);
    int pos = 0;
    for (size_t i = 0; i < promptTokens.size(); ++i) {
        const bool isLastPrompt = (i + 1 == promptTokens.size());
        forwardToken(promptTokens[i], pos++, isLastPrompt);
        if ((i & 15u) == 15u && std::chrono::steady_clock::now() > deadline) {
            if (mapped_ && mapped_ != MAP_FAILED) madvise(mapped_, mappedSize_, MADV_DONTNEED);
            return "";
        }
    }

    std::string result = "{";
    int braceDepth = 1;
    bool inString = false;
    bool escaped = false;
    uint64_t rng = 0x9E3779B97F4A7C15ULL;

    const int budget = std::min(maxNewTokens, hp_.max_seq_len - pos - 1);
    for (int step = 0; step < budget; ++step) {
        const int nextTok = sampleNextToken(temperature, rng);
        if (nextTok == hp_.eos_token_id || nextTok == hp_.eot_token_id) break;

        const std::string piece = decodeToken(nextTok);
        result += piece;
        for (char c : piece) {
            if (escaped) { escaped = false; continue; }
            if (c == '\\' && inString) { escaped = true; continue; }
            if (c == '"') { inString = !inString; continue; }
            if (!inString) {
                if (c == '{') braceDepth++;
                else if (c == '}') braceDepth--;
            }
        }
        if (braceDepth <= 0) break;
        if ((step & 7) == 7 && std::chrono::steady_clock::now() > deadline) break;
        forwardToken(nextTok, pos++, true);
    }

    // Immediately advise OS that weight pages can be reclaimed so switching apps never triggers LMK!
    if (mapped_ && mapped_ != MAP_FAILED) {
        madvise(mapped_, mappedSize_, MADV_DONTNEED);
    }
    return result;
}

} // namespace smotion
