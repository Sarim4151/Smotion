package com.sarim.smotion.audio

import android.system.Os
import com.sarim.smotion.storage.SmotionLogStore
import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.Structure
import java.io.File

/**
 * v10.37 Native JNA bridge to Gradium Phonon TTS (libptts_ffi.so from gradium-ai/xn-ptts).
 *
 * Design guarantees:
 * - Lazy native library loading: zero static/init native calls so JVM unit tests run cleanly.
 * - Exact C ABI mapping for ptts.h: C `bool` is mapped to 1-byte `Byte` (never 4-byte JNA Boolean),
 *   and `size_t` is mapped to `NativeLong` (8 bytes on 64-bit arm64-v8a / x86_64).
 * - Sets RAYON_NUM_THREADS=2 before first ptts_new() to prevent big.LITTLE core thrashing on Android.
 * - Thread-safe handle caching with explicit release() to keep RAM low alongside LiteRT-LM.
 */
object PhononNativeBridge {

    private const val TAG = "PhononTTS"
    const val SAMPLE_RATE = 24_000
    private const val PTTS_UNIT_CPU = 0

    @Structure.FieldOrder("frames", "samples", "ttfa_ms", "total_ms")
    open class PttsResult : Structure() {
        @JvmField var frames: Int = 0
        @JvmField var samples: NativeLong = NativeLong(0L)
        @JvmField var ttfa_ms: Double = 0.0
        @JvmField var total_ms: Double = 0.0
    }

    interface PttsFrameCallback : Callback {
        fun invoke(pcm: Pointer?, n: NativeLong, user: Pointer?): Byte
    }

    private interface PttsNativeLib : Library {
        fun ptts_new(dir: String, unit: Int, lang: String): Pointer?
        fun ptts_speak(
            h: Pointer,
            text: String,
            cb: PttsFrameCallback,
            user: Pointer?,
            out: PttsResult?
        ): Byte
        fun ptts_free(h: Pointer)
        fun ptts_last_error(h: Pointer?): String?
    }

    private val nativeLib: PttsNativeLib? by lazy {
        runCatching {
            runCatching { Os.setenv("RAYON_NUM_THREADS", "2", false) }
            Native.load("ptts_ffi", PttsNativeLib::class.java)
        }.onFailure { t ->
            SmotionLogStore.e(TAG, "Failed to load libptts_ffi.so via JNA", t)
        }.getOrNull()
    }

    private val lock = Any()
    private var cachedDir: String? = null
    private var cachedLang: String? = null
    private var cachedHandle: Pointer? = null

    fun isNativeLibraryAvailable(): Boolean = nativeLib != null

    /**
     * Synthesizes a single clause or sentence into 24 kHz mono float32 PCM samples.
     * Returns an empty FloatArray on failure and logs the native error message.
     */
    fun synthesizeClause(
        modelDir: File,
        text: String,
        lang: String = "en"
    ): FloatArray {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return FloatArray(0)

        synchronized(lock) {
            val lib = nativeLib ?: run {
                SmotionLogStore.e(TAG, "libptts_ffi.so is not available in this APK build.")
                return FloatArray(0)
            }
            val handle = getOrCreateHandleLocked(lib, modelDir.absolutePath, lang)
                ?: return FloatArray(0)

            val chunks = ArrayList<FloatArray>(16)
            var totalSamples = 0
            val callback = object : PttsFrameCallback {
                override fun invoke(pcm: Pointer?, n: NativeLong, user: Pointer?): Byte {
                    val count = n.toInt()
                    if (pcm != null && count > 0) {
                        val arr = pcm.getFloatArray(0L, count)
                        chunks.add(arr)
                        totalSamples += count
                    }
                    return 1.toByte()
                }
            }

            val result = PttsResult()
            val okByte = lib.ptts_speak(handle, trimmed, callback, null, result)
            if (okByte == 0.toByte()) {
                val err = runCatching { lib.ptts_last_error(handle) }.getOrNull() ?: "unknown error"
                SmotionLogStore.e(TAG, "ptts_speak failed for \"${trimmed.take(48)}\": $err")
                return FloatArray(0)
            }

            if (totalSamples <= 0) return FloatArray(0)
            val merged = FloatArray(totalSamples)
            var offset = 0
            for (c in chunks) {
                System.arraycopy(c, 0, merged, offset, c.size)
                offset += c.size
            }
            SmotionLogStore.i(
                TAG,
                "Phonon clause ok: ${totalSamples} samples (${String.format("%.0f", result.ttfa_ms)}ms TTFA, ${String.format("%.0f", result.total_ms)}ms total)"
            )
            return merged
        }
    }

    private fun getOrCreateHandleLocked(
        lib: PttsNativeLib,
        dirPath: String,
        lang: String
    ): Pointer? {
        if (cachedHandle != null && cachedDir == dirPath && cachedLang == lang) {
            return cachedHandle
        }
        releaseLocked(lib)
        SmotionLogStore.i(TAG, "Initializing Phonon native handle at $dirPath (lang=$lang, CPU)")
        val handle = lib.ptts_new(dirPath, PTTS_UNIT_CPU, lang)
        if (handle == null) {
            val err = runCatching { lib.ptts_last_error(null) }.getOrNull() ?: "unknown init error"
            SmotionLogStore.e(TAG, "ptts_new failed for $dirPath: $err")
            return null
        }
        cachedHandle = handle
        cachedDir = dirPath
        cachedLang = lang
        return handle
    }

    private fun releaseLocked(lib: PttsNativeLib?) {
        val h = cachedHandle
        if (h != null && lib != null) {
            runCatching { lib.ptts_free(h) }
        }
        cachedHandle = null
        cachedDir = null
        cachedLang = null
    }

    fun release() {
        synchronized(lock) {
            if (cachedHandle != null) {
                releaseLocked(nativeLib)
                SmotionLogStore.i(TAG, "Released Phonon native handle.")
            }
        }
    }
}
