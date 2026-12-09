package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

/**
 * v10.1 Built-in 100% Offline Human AI Voice Generator (Sherpa-ONNX: Kokoro-82M & Piper VITS).
 * Runs neural speech synthesis natively on Android CPU (arm64-v8a) with zero PC dependency
 * and zero API keys after a one-time in-app voice pack download.
 */
object LocalNeuralVoiceEngine {

    private const val TAG = "SmotionNeuralTTS"
    private const val VOICES_ROOT_DIR = "smotion_neural_voices_v101"
    private const val OUTPUT_DIR = "smotion_neural_wav_out"
    private const val PREFS_NAME = "smotion_neural_tts_v101"

    enum class EngineArch {
        PIPER_VITS,
        KOKORO
    }

    data class NeuralVoicePack(
        val id: String,
        val displayName: String,
        val subtitle: String,
        val sizeLabel: String,
        val arch: EngineArch,
        val downloadUrl: String,
        val isHindi: Boolean = false
    )

    data class KokoroSpeaker(val sid: Int, val label: String)

    data class SynthesisResult(
        val uri: Uri?,
        val durationMs: Long = 0L,
        val usedPackName: String = "",
        val error: String? = null
    )

    val CATALOG: List<NeuralVoicePack> = listOf(
        NeuralVoicePack(
            id = "piper_ryan_medium",
            displayName = "Ryan Documentary (US Male)",
            subtitle = "Fast, crisp YouTube documentary narrator • Recommended",
            sizeLabel = "~64 MB",
            arch = EngineArch.PIPER_VITS,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-ryan-medium.tar.bz2"
        ),
        NeuralVoicePack(
            id = "piper_lessac_medium",
            displayName = "Lessac Explainer (US Female)",
            subtitle = "Warm, clear Vox-style documentary explainer voice",
            sizeLabel = "~64 MB",
            arch = EngineArch.PIPER_VITS,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-lessac-medium.tar.bz2"
        ),
        NeuralVoicePack(
            id = "piper_ryan_high",
            displayName = "Ryan Studio HD (US Male)",
            subtitle = "Higher-fidelity studio documentary male narrator",
            sizeLabel = "~110 MB",
            arch = EngineArch.PIPER_VITS,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-ryan-high.tar.bz2"
        ),
        NeuralVoicePack(
            id = "kokoro_en_v0_19",
            displayName = "Kokoro-82M Studio (11 Human Voices)",
            subtitle = "Ultra-natural studio English AI with 11 US/UK voices",
            sizeLabel = "~345 MB",
            arch = EngineArch.KOKORO,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-en-v0_19.tar.bz2"
        ),
        NeuralVoicePack(
            id = "piper_hi_pratham",
            displayName = "Pratham Hindi (IN Male)",
            subtitle = "100% offline natural Hindi documentary narrator",
            sizeLabel = "~64 MB",
            arch = EngineArch.PIPER_VITS,
            downloadUrl = "https://huggingface.co/4-alokk/piper-voices/resolve/main/vits-piper-hi_IN-pratham-medium.tar.bz2",
            isHindi = true
        )
    )

    val KOKORO_SPEAKERS: List<KokoroSpeaker> = listOf(
        KokoroSpeaker(0, "Heart (US Warm)"),
        KokoroSpeaker(1, "Bella (US Crisp)"),
        KokoroSpeaker(2, "Nicole (US Soft)"),
        KokoroSpeaker(3, "Sarah (US Clear)"),
        KokoroSpeaker(4, "Sky (US Bright)"),
        KokoroSpeaker(5, "Adam (US Deep Male)"),
        KokoroSpeaker(6, "Michael (US Documentary Male)"),
        KokoroSpeaker(7, "Emma (UK Female)"),
        KokoroSpeaker(8, "Isabella (UK Warm)"),
        KokoroSpeaker(9, "George (UK Documentary Male)"),
        KokoroSpeaker(10, "Lewis (UK Deep Male)")
    )

    private var cachedPackId: String? = null
    private var cachedTts: OfflineTts? = null
    private val engineLock = Any()

    fun getSelectedPackId(context: Context): String {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return sp.getString("selected_pack_id", "piper_ryan_medium") ?: "piper_ryan_medium"
    }

    fun setSelectedPackId(context: Context, packId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString("selected_pack_id", packId).apply()
    }

    fun getSelectedKokoroSid(context: Context): Int {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return sp.getInt("kokoro_sid", 6).coerceIn(0, 10)
    }

    fun setSelectedKokoroSid(context: Context, sid: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt("kokoro_sid", sid.coerceIn(0, 10)).apply()
    }

    fun packDirectory(context: Context, packId: String): File {
        return File(File(context.filesDir, VOICES_ROOT_DIR), packId)
    }

    fun isPackInstalled(context: Context, packId: String): Boolean {
        val dir = packDirectory(context, packId)
        if (!dir.exists() || !dir.isDirectory) return false
        val onnx = findFileByExtension(dir, ".onnx")
        val tokens = findFileByName(dir, "tokens.txt")
        return onnx != null && onnx.length() > 1_000_000L && tokens != null
    }

    fun listInstalledPackIds(context: Context): Set<String> {
        return CATALOG.filter { isPackInstalled(context, it.id) }.map { it.id }.toSet()
    }

    fun bestInstalledPack(context: Context): NeuralVoicePack? {
        val selectedId = getSelectedPackId(context)
        val selected = CATALOG.firstOrNull { it.id == selectedId }
        if (selected != null && isPackInstalled(context, selected.id)) return selected
        return CATALOG.firstOrNull { isPackInstalled(context, it.id) }
    }

    fun deletePack(context: Context, packId: String): Boolean {
        synchronized(engineLock) {
            if (cachedPackId == packId) {
                runCatching { cachedTts?.release() }
                cachedTts = null
                cachedPackId = null
            }
        }
        return runCatching { packDirectory(context, packId).deleteRecursively() }.getOrDefault(false)
    }

    fun release() {
        synchronized(engineLock) {
            runCatching { cachedTts?.release() }
            cachedTts = null
            cachedPackId = null
        }
    }

    suspend fun downloadAndInstallPack(
        context: Context,
        pack: NeuralVoicePack,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = packDirectory(context, pack.id)
            if (destDir.exists()) destDir.deleteRecursively()
            destDir.mkdirs()

            val archiveFile = File(context.cacheDir, "${pack.id}.tar.bz2")
            if (archiveFile.exists()) archiveFile.delete()

            onProgress(0.02f, "Connecting to download ${pack.displayName} (${pack.sizeLabel})...")
            val conn = openRedirectedConnection(pack.downloadUrl)
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L

            conn.inputStream.use { rawIn ->
                FileOutputStream(archiveFile).use { out ->
                    val buf = ByteArray(32 * 1024)
                    var lastReportMs = 0L
                    while (true) {
                        val read = rawIn.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportMs > 220L) {
                            lastReportMs = now
                            val mb = downloaded / (1024.0 * 1024.0)
                            if (totalBytes > 0L) {
                                val pct = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                val totalMb = totalBytes / (1024.0 * 1024.0)
                                onProgress(
                                    0.05f + pct * 0.75f,
                                    "Downloading ${pack.displayName}: ${String.format("%.1f", mb)} / ${String.format("%.1f", totalMb)} MB"
                                )
                            } else {
                                onProgress(0.40f, "Downloading ${pack.displayName}: ${String.format("%.1f", mb)} MB...")
                            }
                        }
                    }
                }
            }
            conn.disconnect()

            onProgress(0.84f, "Extracting neural voice files for offline use...")
            extractTarBz2(archiveFile, destDir)
            archiveFile.delete()

            if (!isPackInstalled(context, pack.id)) {
                destDir.deleteRecursively()
                error("Downloaded archive did not contain valid .onnx and tokens.txt files.")
            }

            setSelectedPackId(context, pack.id)
            onProgress(1f, "${pack.displayName} installed! Ready for 100% offline human voice.")
            destDir
        }
    }

    suspend fun synthesizeScriptToWav(
        context: Context,
        scriptText: String,
        packId: String? = null,
        kokoroSid: Int = getSelectedKokoroSid(context),
        speed: Float = 0.94f,
        sentencePauseMs: Int = 380,
        onProgress: (String) -> Unit = {}
    ): SynthesisResult = withContext(Dispatchers.IO) {
        val cleanText = scriptText.trim()
        if (cleanText.isBlank()) {
            return@withContext SynthesisResult(null, error = "Script text is empty.")
        }

        val pack = (packId?.let { id -> CATALOG.firstOrNull { it.id == id } } ?: bestInstalledPack(context))
            ?: return@withContext SynthesisResult(
                null,
                error = "No built-in neural voice pack installed yet. Download Ryan or Kokoro first."
            )

        if (!isPackInstalled(context, pack.id)) {
            return@withContext SynthesisResult(
                null,
                error = "${pack.displayName} is not downloaded yet."
            )
        }

        try {
            onProgress("Loading ${pack.displayName} on-device neural engine...")
            val tts = getOrCreateTts(context, pack)
                ?: return@withContext SynthesisResult(null, error = "Failed to initialize Sherpa-ONNX for ${pack.displayName}.")

            val sentences = splitIntoNaturalSentences(cleanText)
            val sid = if (pack.arch == EngineArch.KOKORO) kokoroSid.coerceIn(0, 10) else 0
            val clampedSpeed = speed.coerceIn(0.65f, 1.35f)
            val allChunks = mutableListOf<FloatArray>()
            var sampleRate = 22050

            for ((idx, sentence) in sentences.withIndex()) {
                onProgress("Synthesizing human AI voice (${idx + 1}/${sentences.size})...")
                val generated = tts.generate(
                    text = sentence,
                    sid = sid,
                    speed = clampedSpeed
                )
                if (generated.sampleRate > 0) sampleRate = generated.sampleRate
                if (generated.samples.isNotEmpty()) {
                    allChunks += generated.samples
                    if (idx < sentences.lastIndex) {
                        val extraPause = if (sentence.endsWith("?") || sentence.endsWith("!")) 160 else 0
                        val pauseSamples = ((sentencePauseMs + extraPause).coerceIn(120, 1200) * sampleRate) / 1000
                        allChunks += FloatArray(pauseSamples)
                    }
                }
            }

            val totalSamples = allChunks.sumOf { it.size }
            if (totalSamples <= 0) {
                return@withContext SynthesisResult(null, error = "Neural TTS produced empty audio.")
            }

            val merged = FloatArray(totalSamples)
            var cursor = 0
            for (chunk in allChunks) {
                System.arraycopy(chunk, 0, merged, cursor, chunk.size)
                cursor += chunk.size
            }

            applyBroadcastMastering(merged)

            val outDir = File(context.filesDir, OUTPUT_DIR).apply { mkdirs() }
            val outFile = File(outDir, "neural_voice_${pack.id}_${System.currentTimeMillis()}.wav")
            writeMono16BitWav(outFile, merged, sampleRate)

            val durationMs = ((totalSamples.toLong() * 1000L) / max(1, sampleRate))
            SynthesisResult(
                uri = Uri.fromFile(outFile),
                durationMs = durationMs,
                usedPackName = pack.displayName
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Neural TTS synthesis failed", t)
            SynthesisResult(null, error = "Neural AI voice error: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun getOrCreateTts(context: Context, pack: NeuralVoicePack): OfflineTts? {
        synchronized(engineLock) {
            if (cachedPackId == pack.id && cachedTts != null) {
                return cachedTts
            }
            runCatching { cachedTts?.release() }
            cachedTts = null
            cachedPackId = null

            val dir = packDirectory(context, pack.id)
            val onnxFile = findFileByExtension(dir, ".onnx") ?: return null
            val tokensFile = findFileByName(dir, "tokens.txt") ?: return null
            val dataDir = findDirectoryByName(dir, "espeak-ng-data")?.absolutePath ?: ""
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

            val modelConfig = when (pack.arch) {
                EngineArch.KOKORO -> {
                    val voicesFile = findFileByName(dir, "voices.bin") ?: return null
                    OfflineTtsModelConfig(
                        kokoro = OfflineTtsKokoroModelConfig(
                            model = onnxFile.absolutePath,
                            voices = voicesFile.absolutePath,
                            tokens = tokensFile.absolutePath,
                            dataDir = dataDir,
                            lengthScale = 1.0f
                        ),
                        numThreads = threads,
                        debug = false,
                        provider = "cpu"
                    )
                }
                EngineArch.PIPER_VITS -> {
                    OfflineTtsModelConfig(
                        vits = OfflineTtsVitsModelConfig(
                            model = onnxFile.absolutePath,
                            tokens = tokensFile.absolutePath,
                            dataDir = dataDir,
                            noiseScale = 0.667f,
                            noiseScaleW = 0.8f,
                            lengthScale = 1.0f
                        ),
                        numThreads = threads,
                        debug = false,
                        provider = "cpu"
                    )
                }
            }

            val config = OfflineTtsConfig(
                model = modelConfig,
                maxNumSentences = 1,
                silenceScale = 0.25f
            )

            val engine = OfflineTts(assetManager = null, config = config)
            cachedTts = engine
            cachedPackId = pack.id
            return engine
        }
    }

    private fun splitIntoNaturalSentences(text: String): List<String> {
        val cleaned = text.replace(Regex("""\s+"""), " ").trim()
        val raw = cleaned.split(Regex("""(?<=[.!?।])\s+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return if (raw.isEmpty()) listOf(cleaned) else raw
    }

    private fun applyBroadcastMastering(samples: FloatArray) {
        var peak = 0.001f
        for (s in samples) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        val gain = min(2.2f, 0.90f / peak)
        for (i in samples.indices) {
            val boosted = samples[i] * gain
            samples[i] = tanh(boosted * 1.12f).coerceIn(-0.98f, 0.98f)
        }
    }

    private fun writeMono16BitWav(outFile: File, samples: FloatArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        FileOutputStream(outFile).use { fos ->
            fos.write(header.array())
            val pcmBuf = ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) {
                if (pcmBuf.remaining() < 2) {
                    fos.write(pcmBuf.array(), 0, pcmBuf.position())
                    pcmBuf.clear()
                }
                val v = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                pcmBuf.putShort(v)
            }
            if (pcmBuf.position() > 0) {
                fos.write(pcmBuf.array(), 0, pcmBuf.position())
            }
        }
    }

    private fun openRedirectedConnection(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 60000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SmotionStudio/10.1 (Android)")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("Redirect missing Location header.")
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                error("Download failed (HTTP $code)")
            }
        }
        error("Too many redirects downloading voice pack.")
    }

    private fun extractTarBz2(archiveFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalPath
        FileInputStream(archiveFile).use { fis ->
            BufferedInputStream(fis, 64 * 1024).use { bis ->
                BZip2CompressorInputStream(bis).use { bzis ->
                    TarArchiveInputStream(bzis).use { tis ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val entry = tis.nextEntry ?: break
                            val outFile = File(destDir, entry.name)
                            if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                                continue
                            }
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos ->
                                    while (true) {
                                        val len = tis.read(buf)
                                        if (len <= 0) break
                                        fos.write(buf, 0, len)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun findFileByExtension(dir: File, ext: String): File? {
        return dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(ext, ignoreCase = true) }
    }

    private fun findFileByName(dir: File, name: String): File? {
        return dir.walkTopDown().firstOrNull { it.isFile && it.name.equals(name, ignoreCase = true) }
    }

    private fun findDirectoryByName(dir: File, name: String): File? {
        return dir.walkTopDown().firstOrNull { it.isDirectory && it.name.equals(name, ignoreCase = true) }
    }
}
