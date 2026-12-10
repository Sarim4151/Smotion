package com.sarim.smotion.ai

import com.sarim.smotion.storage.SmotionLogStore
import java.io.File

/**
 * v10.26 Bare-Metal C++17 ARM64 NEON GGUF Inference Engine (libsmotion_llm.so).
 * Tuned specifically for Smotion on 6 GB RAM ARM64 phones (e.g., Dimensity 7300 Cortex-A78):
 * - Zero-copy mmap() GGUF v2/v3 reader (Q4_0, Q8_0, F16, F32)
 * - Supports Qwen3-1.7B (top benchmark winner for JSON & resisting single-word traps),
 *   SmolLM2-1.7B, Qwen2.5-1.5B, and Llama-3.2-1B GGUF models
 * - JSON-brace-aware stopping directly in C++
 */
object SmotionNativeLlmEngine {

    private const val TAG = "SmotionNativeLLM"
    private var loadedPath: String? = null

    val isNativeAvailable: Boolean = runCatching {
        System.loadLibrary("smotion_llm")
        true
    }.getOrElse { t ->
        SmotionLogStore.w(TAG, "libsmotion_llm.so unavailable on this ABI: ${t.message}")
        false
    }

    private external fun nativeLoadModel(path: String, maxCtxLen: Int, numThreads: Int): Boolean
    private external fun nativeGenerateJson(systemPrompt: String, userPrompt: String, maxNewTokens: Int, temperature: Float): String
    private external fun nativeGetSummary(): String
    private external fun nativeGetLastError(): String
    private external fun nativeUnload()

    fun isGgufFile(path: String?): Boolean =
        !path.isNullOrBlank() && path.lowercase().endsWith(".gguf") && File(path).exists()

    @Synchronized
    fun ensureLoaded(path: String, maxCtxLen: Int = 1536, numThreads: Int = 4): Boolean {
        if (!isNativeAvailable || !isGgufFile(path)) return false
        if (loadedPath == path) return true
        val ok = runCatching { nativeLoadModel(path, maxCtxLen, numThreads) }.getOrDefault(false)
        if (ok) {
            loadedPath = path
            SmotionLogStore.i(TAG, "Loaded GGUF into bare-metal C++ engine: ${nativeGetSummary()}")
        } else {
            loadedPath = null
            SmotionLogStore.e(TAG, "GGUF load failed: ${runCatching { nativeGetLastError() }.getOrDefault("unknown")}")
        }
        return ok
    }

    @Synchronized
    fun generateJson(
        path: String,
        systemPrompt: String,
        userPrompt: String,
        maxNewTokens: Int = 640,
        temperature: Float = 0.15f
    ): String? {
        if (!ensureLoaded(path)) return null
        val out = runCatching {
            nativeGenerateJson(systemPrompt, userPrompt, maxNewTokens, temperature)
        }.getOrNull()
        return out?.takeIf { it.isNotBlank() }
    }

    @Synchronized
    fun summary(): String = if (isNativeAvailable && loadedPath != null) {
        runCatching { nativeGetSummary() }.getOrDefault("Not loaded")
    } else {
        "Not loaded"
    }

    @Synchronized
    fun unload() {
        if (isNativeAvailable && loadedPath != null) {
            runCatching { nativeUnload() }
        }
        loadedPath = null
    }
}
