package com.sarim.smotion.nativecore

import com.sarim.smotion.storage.SmotionLogStore
import kotlin.math.abs
import kotlin.math.tanh

/**
 * v16.5.0 Smotion Native Rust Acceleration Bridge (`libsmotion_rust.so`):
 * Offloads CPU-heavy ARGB pixel BFS flood-fills, torn-paper cutout contour rasterization,
 * and multi-track PCM audio mixing/ducking to compiled Rust (-C opt-level=3, LTO, NEON).
 * Gracefully falls back to Kotlin on JVM unit tests or unsupported ABIs.
 */
object SmotionRustCore {

    val isAvailable: Boolean = try {
        System.loadLibrary("smotion_rust")
        SmotionLogStore.i("RustCore", "Loaded libsmotion_rust.so: ${runCatching { nativeEngineInfo() }.getOrDefault("OK")}")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: Throwable) {
        false
    }

    fun engineInfo(): String {
        return if (isAvailable) {
            runCatching { nativeEngineInfo() }.getOrDefault("Rust Native Core v16.5.0")
        } else {
            "Kotlin JVM Fallback (libsmotion_rust.so not loaded)"
        }
    }

    /**
     * Mutates `pixels` in-place via Rust BFS flood-fill.
     * Returns `true` if background stripped, `false` if <3 corners matched, or `null` if native lib unavailable.
     */
    fun stripUniformBorderBackground(pixels: IntArray, width: Int, height: Int): Boolean? {
        if (!isAvailable) return null
        return runCatching {
            nativeStripUniformBorderBackground(pixels, width, height)
        }.getOrNull()
    }

    /**
     * Runs backdrop BFS + finger eraser + jagged torn-paper outline + shadow + foreground composite in Rust.
     * Returns output ARGB array of size `(width + 2*pad) * (height + 2*pad)`, or `null` if foreground < 6%
     * or native lib unavailable.
     */
    fun stripUniformBackdropAndOutline(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: Int,
        jaggedTornEdge: Boolean,
        erasedPoints: List<Pair<Float, Float>>,
        pad: Int
    ): IntArray? {
        if (!isAvailable) return null
        val flat = FloatArray(erasedPoints.size * 2)
        for (i in erasedPoints.indices) {
            flat[i * 2] = erasedPoints[i].first
            flat[i * 2 + 1] = erasedPoints[i].second
        }
        return runCatching {
            nativeStripUniformBackdropAndOutline(pixels, width, height, sensitivity, jaggedTornEdge, flat, pad)
        }.getOrNull()
    }

    /**
     * Mixes voiceover + BGM float PCM with smooth voice-activity ducking and tanh soft-clipping.
     * Uses Rust native when available, with an identical pure-Kotlin fallback for JVM tests.
     */
    fun mixAndSoftClipPcm(
        voice: FloatArray,
        bgm: FloatArray,
        voiceGain: Float = 1.0f,
        bgmGain: Float = 0.35f,
        duckAmount: Float = 0.55f
    ): ShortArray {
        if (isAvailable) {
            val nativeRes = runCatching {
                nativeMixAndSoftClipPcm(voice, bgm, voiceGain, bgmGain, duckAmount)
            }.getOrNull()
            if (nativeRes != null) return nativeRes
        }
        val n = maxOf(voice.size, bgm.size)
        val out = ShortArray(n)
        val duck = duckAmount.coerceIn(0f, 0.92f)
        var envLevel = 0f
        for (i in 0 until n) {
            val v = if (i < voice.size) voice[i] else 0f
            val b = if (i < bgm.size) bgm[i] else 0f
            val absV = abs(v)
            val coeff = if (absV > envLevel) 0.02f else 0.0008f
            envLevel += coeff * (absV - envLevel)
            val duckFactor = if (envLevel > 0.025f) 1f - duck else 1f
            val mixed = v * voiceGain + b * bgmGain * duckFactor
            val clipped = tanh(mixed.toDouble()).toFloat().coerceIn(-1f, 1f)
            out[i] = (clipped * 32767f).toInt().toShort()
        }
        return out
    }

    @JvmStatic private external fun nativeEngineInfo(): String
    @JvmStatic private external fun nativeStripUniformBorderBackground(pixels: IntArray, width: Int, height: Int): Boolean
    @JvmStatic private external fun nativeStripUniformBackdropAndOutline(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: Int,
        jaggedTornEdge: Boolean,
        erasedFlat: FloatArray,
        pad: Int
    ): IntArray?
    @JvmStatic private external fun nativeMixAndSoftClipPcm(
        voice: FloatArray,
        bgm: FloatArray,
        voiceGain: Float,
        bgmGain: Float,
        duckAmount: Float
    ): ShortArray?
}
