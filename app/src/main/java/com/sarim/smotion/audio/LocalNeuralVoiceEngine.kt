package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

/**
 * v10.4 Built-in 100% Offline Human AI Voice Generator (Sherpa-ONNX v1.12.21 with espeak-ng + piper-phonemize).
 * Runs Kokoro-82M & Piper VITS neural speech synthesis natively on Android CPU (arm64-v8a)
 * with zero PC dependency, zero API keys, and full live diagnostic logging.
 */
object LocalNeuralVoiceEngine {

    private const val TAG = "NeuralTTS"
    private const val VOICES_ROOT_DIR = "smotion_neural_voices_v101"
    private const val OUTPUT_DIR = "smotion_neural_wav_out"
    private const val PREFS_NAME = "smotion_neural_tts_v101"
    const val CUSTOM_ONNX_PACK_ID = "custom_cloned_onnx"
    const val KOKORO_V1_0_PACK_ID = "kokoro_v1_0"
    const val KOKORO_V0_19_PACK_ID = "kokoro_en_v0_19"

    enum class EngineArch {
        PIPER_VITS,
        KOKORO,
        PHONON_CPU
    }

    data class NeuralVoicePack(
        val id: String,
        val displayName: String,
        val subtitle: String,
        val sizeLabel: String,
        val arch: EngineArch,
        val downloadUrl: String,
        val isHindi: Boolean = false,
        val phononFiles: List<String> = emptyList(),
        val requiresHfToken: Boolean = false
    )

    data class KokoroSpeaker(val sid: Int, val label: String)

    enum class VoiceEmotionMode(val key: String, val label: String) {
        AUTO_ADAPTIVE("auto", "Auto Emotion (Smart)"),
        ENERGETIC("energetic", "Energetic"),
        ENTHUSIASTIC("enthusiastic", "Enthusiastic"),
        CALM_WARM("calm", "Calm & Warm"),
        SUSPENSE("suspense", "Suspense / Mystery"),
        STUDIO_NEUTRAL("neutral", "Studio Documentary");

        companion object {
            fun fromKey(key: String?): VoiceEmotionMode =
                entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTO_ADAPTIVE
        }
    }

    enum class SentenceMood {
        ENERGETIC,
        ENTHUSIASTIC,
        CALM,
        SUSPENSE,
        DOCUMENTARY
    }

    data class SynthesisResult(
        val uri: Uri?,
        val durationMs: Long = 0L,
        val usedPackName: String = "",
        val error: String? = null,
        val sentenceRangesMs: List<Triple<Long, Long, Long>> = emptyList()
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
            id = KOKORO_V1_0_PACK_ID,
            displayName = "Kokoro-82M v1.0 Studio (53 Voices • EN + HI)",
            subtitle = "Flagship v1.0 offline neural voice • US/UK Documentary & Hindi",
            sizeLabel = "~350 MB",
            arch = EngineArch.KOKORO,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-multi-lang-v1_0.tar.bz2"
        ),
        NeuralVoicePack(
            id = KOKORO_V0_19_PACK_ID,
            displayName = "Kokoro-82M v0.19 Legacy (11 Voices)",
            subtitle = "Legacy English-only Kokoro build (11 US/UK voices)",
            sizeLabel = "~345 MB",
            arch = EngineArch.KOKORO,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-en-v0_19.tar.bz2"
        ),
        NeuralVoicePack(
            id = "phonon_31m_en",
            displayName = "Phonon-31M Ultra-Fast (English)",
            subtitle = "Gradium 24 kHz neural voice • Sub-50ms CPU latency, Apache 2.0",
            sizeLabel = "~65 MB",
            arch = EngineArch.PHONON_CPU,
            downloadUrl = "https://huggingface.co/gradium/phonon-31m-en/resolve/main",
            phononFiles = listOf("config.json", "tokenizer.json", "model.q8.gguf", "default-voice.safetensors")
        ),
        NeuralVoicePack(
            id = "phonon_40m_hi",
            displayName = "Phonon-40M Hindi (Non-Commercial)",
            subtitle = "Gradium 24 kHz Hindi • Needs free HF token (gated, CC BY-NC 4.0)",
            sizeLabel = "~75 MB",
            arch = EngineArch.PHONON_CPU,
            downloadUrl = "https://huggingface.co/gradium/phonon-40m-hi/resolve/main",
            isHindi = true,
            phononFiles = listOf("config.json", "tokenizer.json", "model.q8.gguf", "default-voice.safetensors"),
            requiresHfToken = true
        ),
        NeuralVoicePack(
            id = "piper_hi_pratham",
            displayName = "Pratham Hindi (IN Male)",
            subtitle = "100% offline natural Hindi documentary narrator",
            sizeLabel = "~64 MB",
            arch = EngineArch.PIPER_VITS,
            downloadUrl = "https://huggingface.co/4-alokk/piper-voices/resolve/main/vits-piper-hi_IN-pratham-medium.tar.bz2",
            isHindi = true
        ),
        NeuralVoicePack(
            id = CUSTOM_ONNX_PACK_ID,
            displayName = "My Cloned Voice (Custom .onnx)",
            subtitle = "Import your own Piper VITS .onnx + .onnx.json (or .zip) • 100% offline",
            sizeLabel = "Local",
            arch = EngineArch.PIPER_VITS,
            downloadUrl = ""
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

    // Verified official kokoro-multi-lang-v1_0 speaker IDs (0..52) curated for documentary & storytelling
    val KOKORO_V1_0_SPEAKERS: List<KokoroSpeaker> = listOf(
        KokoroSpeaker(16, "Michael (US Documentary Male)"),
        KokoroSpeaker(14, "Fenrir (US Dramatic Male)"),
        KokoroSpeaker(11, "Adam (US Deep Male)"),
        KokoroSpeaker(17, "Onyx (US Cinematic Male)"),
        KokoroSpeaker(18, "Puck (US Storyteller Male)"),
        KokoroSpeaker(15, "Liam (US Warm Male)"),
        KokoroSpeaker(12, "Echo (US Crisp Male)"),
        KokoroSpeaker(13, "Eric (US Clear Male)"),
        KokoroSpeaker(26, "George (UK Documentary Male)"),
        KokoroSpeaker(27, "Lewis (UK Deep Male)"),
        KokoroSpeaker(24, "Daniel (UK Narrator Male)"),
        KokoroSpeaker(25, "Fable (UK Storyteller Male)"),
        KokoroSpeaker(3, "Heart (US Flagship Female)"),
        KokoroSpeaker(2, "Bella (US Crisp Female)"),
        KokoroSpeaker(7, "Nova (US Studio Female)"),
        KokoroSpeaker(9, "Sarah (US Clear Female)"),
        KokoroSpeaker(10, "Sky (US Bright Female)"),
        KokoroSpeaker(6, "Nicole (US Soft Female)"),
        KokoroSpeaker(0, "Alloy (US Neutral Female)"),
        KokoroSpeaker(1, "Aoede (US Warm Female)"),
        KokoroSpeaker(21, "Emma (UK Female)"),
        KokoroSpeaker(22, "Isabella (UK Warm Female)"),
        KokoroSpeaker(20, "Alice (UK Clear Female)"),
        KokoroSpeaker(23, "Lily (UK Soft Female)"),
        KokoroSpeaker(33, "Omega (Hindi Male)"),
        KokoroSpeaker(34, "Psi (Hindi Male 2)"),
        KokoroSpeaker(31, "Alpha (Hindi Female)"),
        KokoroSpeaker(32, "Beta (Hindi Female 2)")
    )

    fun kokoroSpeakersForPack(packId: String): List<KokoroSpeaker> =
        if (packId == KOKORO_V1_0_PACK_ID) KOKORO_V1_0_SPEAKERS else KOKORO_SPEAKERS

    fun defaultKokoroSidForPack(packId: String): Int =
        if (packId == KOKORO_V1_0_PACK_ID) 16 else 6

    fun maxKokoroSidForPack(packId: String): Int =
        if (packId == KOKORO_V1_0_PACK_ID) 52 else 10

    fun resolveKokoroLang(packId: String, sid: Int, text: String): String {
        if (packId != KOKORO_V1_0_PACK_ID) return ""
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        return when {
            sid in 31..34 || hasDevanagari -> "hi"
            sid in 20..27 -> "en-gb"
            else -> "en-us"
        }
    }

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

    private fun kokoroSidPrefKey(packId: String): String =
        if (packId == KOKORO_V1_0_PACK_ID) "kokoro_v1_sid" else "kokoro_sid"

    fun getSelectedKokoroSid(context: Context, packId: String = getSelectedPackId(context)): Int {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultSid = defaultKokoroSidForPack(packId)
        val maxSid = maxKokoroSidForPack(packId)
        return sp.getInt(kokoroSidPrefKey(packId), defaultSid).coerceIn(0, maxSid)
    }

    fun setSelectedKokoroSid(context: Context, sid: Int, packId: String = getSelectedPackId(context)) {
        val maxSid = maxKokoroSidForPack(packId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(kokoroSidPrefKey(packId), sid.coerceIn(0, maxSid)).apply()
    }

    fun getHfToken(context: Context): String {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return sp.getString("phonon_hf_token", "") ?: ""
    }

    fun setHfToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString("phonon_hf_token", token.trim()).apply()
    }

    fun packDirectory(context: Context, packId: String): File {
        return File(File(context.filesDir, VOICES_ROOT_DIR), packId)
    }

    fun isPackInstalled(context: Context, packId: String): Boolean {
        val dir = packDirectory(context, packId)
        if (!dir.exists() || !dir.isDirectory) return false
        val pack = CATALOG.firstOrNull { it.id == packId }
        if (pack?.arch == EngineArch.PHONON_CPU) {
            val config = File(dir, "config.json")
            val tokenizer = File(dir, "tokenizer.json")
            val weights = File(dir, "model.q8.gguf")
            val voice = File(dir, "default-voice.safetensors")
            return config.isFile && config.length() > 64L &&
                tokenizer.isFile && tokenizer.length() > 1024L &&
                weights.isFile && weights.length() > 20_000_000L &&
                voice.isFile && voice.length() > 1024L
        }
        val onnx = findFileByExtension(dir, ".onnx")
        val tokens = findFileByName(dir, "tokens.txt")
        val espeakDir = findDirectoryByName(dir, "espeak-ng-data")
        val hasEspeakFiles = espeakDir != null && (espeakDir.listFiles()?.isNotEmpty() == true)
        val hasKokoroVoices = if (pack?.arch == EngineArch.KOKORO) {
            val vf = findFileByName(dir, "voices.bin")
            vf != null && vf.length() > 1024L
        } else true
        return onnx != null && onnx.length() > 1_000_000L && tokens != null && hasEspeakFiles && hasKokoroVoices
    }

    /**
     * v10.24 Auto-extracts any pre-bundled offline neural TTS voice packs from APK assets/bundled_voices/
     * into filesDir/neural_tts/<packId> on first launch (zero downloads needed on device).
     */
    fun installBundledVoicesIfNeeded(context: Context): Int {
        var extracted = 0
        val assetPacks = runCatching { context.assets.list("bundled_voices")?.toList() ?: emptyList() }.getOrDefault(emptyList())
        for (packId in assetPacks) {
            if (isPackInstalled(context, packId)) continue
            val targetDir = packDirectory(context, packId)
            val ok = runCatching {
                copyAssetDirRecursive(context, "bundled_voices/$packId", targetDir)
                isPackInstalled(context, packId)
            }.getOrDefault(false)
            if (ok) {
                extracted++
                SmotionLogStore.i(TAG, "Auto-installed bundled offline voice: $packId")
            }
        }
        return extracted
    }

    private fun copyAssetDirRecursive(context: Context, assetPath: String, destDir: File) {
        val children = context.assets.list(assetPath) ?: return
        if (children.isEmpty()) {
            runCatching {
                context.assets.open(assetPath).use { inp ->
                    destDir.parentFile?.mkdirs()
                    destDir.outputStream().use { out -> inp.copyTo(out) }
                }
            }
        } else {
            destDir.mkdirs()
            for (child in children) {
                copyAssetDirRecursive(context, "$assetPath/$child", File(destDir, child))
            }
        }
    }

    fun listInstalledPackIds(context: Context): Set<String> {
        return CATALOG.filter { isPackInstalled(context, it.id) }.map { it.id }.toSet()
    }

    fun bestInstalledPack(context: Context): NeuralVoicePack? {
        val selectedId = getSelectedPackId(context)
        // Prefer Kokoro-82M or Ryan HD over default Ryan Medium if installed and user hasn't picked another voice.
        if (selectedId == "piper_ryan_medium") {
            CATALOG.firstOrNull { it.id == KOKORO_V1_0_PACK_ID && isPackInstalled(context, it.id) }?.let { return it }
            CATALOG.firstOrNull { it.id == KOKORO_V0_19_PACK_ID && isPackInstalled(context, it.id) }?.let { return it }
            CATALOG.firstOrNull { it.id == "piper_ryan_high" && isPackInstalled(context, it.id) }?.let { return it }
        }
        val selected = CATALOG.firstOrNull { it.id == selectedId }
        if (selected != null && isPackInstalled(context, selected.id)) return selected
        val priority = listOf(KOKORO_V1_0_PACK_ID, KOKORO_V0_19_PACK_ID, "phonon_31m_en", "piper_ryan_high", "piper_lessac_medium", "piper_ryan_medium", "piper_hi_pratham")
        return priority.firstNotNullOfOrNull { id -> CATALOG.firstOrNull { it.id == id && isPackInstalled(context, it.id) } }
    }

    fun deletePack(context: Context, packId: String): Boolean {
        SmotionLogStore.i(TAG, "Deleting voice pack: $packId")
        synchronized(engineLock) {
            if (cachedPackId == packId || cachedPackId?.startsWith("$packId|") == true) {
                runCatching { cachedTts?.release() }
                cachedTts = null
                cachedPackId = null
            }
        }
        if (CATALOG.firstOrNull { it.id == packId }?.arch == EngineArch.PHONON_CPU) {
            runCatching { PhononNativeBridge.release() }
        }
        return runCatching { packDirectory(context, packId).deleteRecursively() }.getOrDefault(false)
    }

    fun release() {
        synchronized(engineLock) {
            runCatching { cachedTts?.release() }
            cachedTts = null
            cachedPackId = null
        }
        runCatching { PhononNativeBridge.release() }
    }

    suspend fun downloadAndInstallPack(
        context: Context,
        pack: NeuralVoicePack,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (pack.id == CUSTOM_ONNX_PACK_ID || pack.downloadUrl.isBlank()) {
                error("Use 'Import Custom .onnx Voice' to install your own .onnx + .onnx.json voice files.")
            }
            SmotionLogStore.i(TAG, "Starting download for ${pack.id} (${pack.sizeLabel}) from ${pack.downloadUrl}")
            val destDir = packDirectory(context, pack.id)
            if (destDir.exists()) destDir.deleteRecursively()
            destDir.mkdirs()

            if (pack.arch == EngineArch.PHONON_CPU) {
                val hfToken = if (pack.requiresHfToken) getHfToken(context).trim() else ""
                if (pack.requiresHfToken && hfToken.isBlank()) {
                    destDir.deleteRecursively()
                    error("This model is gated on Hugging Face. Accept terms on huggingface.co/gradium/phonon-40m-hi and paste your free HF token first.")
                }
                val baseUrl = pack.downloadUrl.trimEnd('/')
                val files = pack.phononFiles
                var totalDownloadedBytes = 0L
                val estimatedTotalBytes = if (pack.id == "phonon_40m_hi") 75_500_000L else 65_200_000L
                val estimatedMbLabel = String.format("%.0f", estimatedTotalBytes / (1024.0 * 1024.0))
                files.forEachIndexed { fIdx, fileName ->
                    val fileUrl = "$baseUrl/$fileName"
                    val outFile = File(destDir, fileName)
                    onProgress(
                        (0.04f + (totalDownloadedBytes.toFloat() / estimatedTotalBytes) * 0.90f).coerceIn(0.04f, 0.95f),
                        "Downloading ${pack.displayName} (${fIdx + 1}/${files.size}: $fileName)..."
                    )
                    val conn = openRedirectedConnection(fileUrl, bearerToken = hfToken.ifBlank { null })
                    conn.inputStream.use { rawIn ->
                        FileOutputStream(outFile).use { out ->
                            val buf = ByteArray(32 * 1024)
                            var lastReportMs = 0L
                            while (true) {
                                val read = rawIn.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                totalDownloadedBytes += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs > 220L) {
                                    lastReportMs = now
                                    val mb = totalDownloadedBytes / (1024.0 * 1024.0)
                                    val pct = (totalDownloadedBytes.toFloat() / estimatedTotalBytes).coerceIn(0f, 1f)
                                    onProgress(
                                        0.04f + pct * 0.90f,
                                        "Downloading ${pack.displayName}: ${String.format("%.1f", mb)} / ~${estimatedMbLabel} MB ($fileName)"
                                    )
                                }
                            }
                        }
                    }
                    conn.disconnect()
                }
                if (!isPackInstalled(context, pack.id)) {
                    SmotionLogStore.e(TAG, "Phonon pack ${pack.id} is missing required checkpoint files!")
                    destDir.deleteRecursively()
                    error("Downloaded Phonon files are incomplete (expected config.json, tokenizer.json, model.q8.gguf, default-voice.safetensors).")
                }
                setSelectedPackId(context, pack.id)
                SmotionLogStore.i(TAG, "Installed ${pack.displayName} successfully at ${destDir.absolutePath}")
                onProgress(1f, "${pack.displayName} installed! Ready for ultra-fast offline voice.")
                return@runCatching destDir
            }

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
            SmotionLogStore.i(TAG, "Downloaded ${String.format("%.1f", downloaded / (1024.0 * 1024.0))} MB for ${pack.id}. Extracting...")

            onProgress(0.84f, "Extracting neural voice files for offline use...")
            extractTarBz2(archiveFile, destDir)
            archiveFile.delete()

            if (!isPackInstalled(context, pack.id)) {
                SmotionLogStore.e(TAG, "Extracted archive for ${pack.id} is missing .onnx, tokens.txt, or espeak-ng-data!")
                destDir.deleteRecursively()
                error("Downloaded archive did not contain valid .onnx, tokens.txt, and espeak-ng-data files.")
            }

            setSelectedPackId(context, pack.id)
            SmotionLogStore.i(TAG, "Installed ${pack.displayName} successfully at ${destDir.absolutePath}")
            onProgress(1f, "${pack.displayName} installed! Ready for 100% offline human voice.")
            destDir
        }.onFailure { t ->
            SmotionLogStore.e(TAG, "Voice pack download/install failed for ${pack.id}", t)
        }
    }

    /**
     * v11.3 Converts a standard Piper VITS `.onnx.json` config (containing `phoneme_id_map`)
     * into Sherpa-ONNX's `tokens.txt` format (`<symbol> <id>` per line, sorted by ID).
     */
    fun convertPiperJsonToTokensTxt(jsonText: String): String {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        val idMap = root["phoneme_id_map"]?.jsonObject
            ?: error("JSON file is missing 'phoneme_id_map'. Export a valid Piper .onnx.json config.")
        val pairs = mutableListOf<Pair<Int, String>>()
        for ((symbol, idArrayEl) in idMap) {
            if (symbol.contains('\n') || symbol.contains('\r')) continue
            val firstId = idArrayEl.jsonArray.firstOrNull()?.jsonPrimitive?.intOrNull ?: continue
            pairs.add(firstId to symbol)
        }
        if (pairs.isEmpty()) error("No valid phoneme tokens found in 'phoneme_id_map'.")
        pairs.sortBy { it.first }
        return pairs.joinToString("\n") { (id, sym) -> "$sym $id" } + "\n"
    }

    /**
     * v11.3 100% Offline Custom Piper VITS `.onnx` Voice Importer.
     *
     * Accepts `.onnx` + `.onnx.json` (auto-generates `tokens.txt`), `.onnx` + `tokens.txt`,
     * `.zip` / `.tar.bz2`, or a single `.onnx` (auto-borrows Piper `tokens.txt`), and automatically
     * links Smotion's bundled `espeak-ng-data`.
     */
    suspend fun importCustomOnnxVoice(
        context: Context,
        uris: List<Uri>,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.isNotEmpty()) { "Select your .onnx (and .onnx.json or tokens.txt) files first." }
            onProgress("Importing custom .onnx voice into offline storage...")

            val destDir = packDirectory(context, CUSTOM_ONNX_PACK_ID)
            if (destDir.exists()) destDir.deleteRecursively()
            destDir.mkdirs()

            var importedLabel = "Custom Cloned Voice"

            for (uri in uris) {
                val rawName = queryUriDisplayName(context, uri) ?: "imported_file"
                val lower = rawName.lowercase()
                when {
                    lower.endsWith(".zip") -> {
                        onProgress("Extracting $rawName...")
                        context.contentResolver.openInputStream(uri)?.use { rawIn ->
                            ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                                var entry = zis.nextEntry
                                while (entry != null) {
                                    val cleanName = entry.name.replace("\\", "/").trimStart('/')
                                    if (!cleanName.contains("..") && cleanName.isNotBlank()) {
                                        val outFile = File(destDir, cleanName)
                                        if (entry.isDirectory) {
                                            outFile.mkdirs()
                                        } else {
                                            outFile.parentFile?.mkdirs()
                                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                            if (cleanName.lowercase().endsWith(".onnx")) {
                                                importedLabel = outFile.nameWithoutExtension
                                            }
                                        }
                                    }
                                    zis.closeEntry()
                                    entry = zis.nextEntry
                                }
                            }
                        } ?: error("Could not read ZIP file $rawName")
                    }
                    lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> {
                        onProgress("Extracting $rawName...")
                        context.contentResolver.openInputStream(uri)?.use { rawIn ->
                            BZip2CompressorInputStream(BufferedInputStream(rawIn)).use { bzis ->
                                TarArchiveInputStream(bzis).use { tis ->
                                    var entry = tis.nextTarEntry
                                    while (entry != null) {
                                        val cleanName = entry.name.replace("\\", "/").trimStart('/')
                                        if (!cleanName.contains("..") && cleanName.isNotBlank()) {
                                            val outFile = File(destDir, cleanName)
                                            if (entry.isDirectory) {
                                                outFile.mkdirs()
                                            } else {
                                                outFile.parentFile?.mkdirs()
                                                FileOutputStream(outFile).use { fos -> tis.copyTo(fos) }
                                                if (cleanName.lowercase().endsWith(".onnx")) {
                                                    importedLabel = outFile.nameWithoutExtension
                                                }
                                            }
                                        }
                                        entry = tis.nextTarEntry
                                    }
                                }
                            }
                        } ?: error("Could not read archive $rawName")
                    }
                    else -> {
                        val safeName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        val outFile = File(destDir, safeName)
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(outFile).use { output -> input.copyTo(output) }
                        } ?: error("Could not read selected file $rawName")
                        if (lower.endsWith(".onnx")) {
                            importedLabel = outFile.nameWithoutExtension
                        }
                    }
                }
            }

            val onnxFile = findFileByExtension(destDir, ".onnx")
                ?: error("No .onnx voice model found. Pick your Piper .onnx file (plus .onnx.json or tokens.txt).")
            if (onnxFile.length() < 1_000_000L) {
                error("Selected .onnx file (${onnxFile.name}) is too small (${onnxFile.length() / 1024} KB). Pick the full Piper VITS .onnx model.")
            }

            var tokensFile = findFileByName(destDir, "tokens.txt")
            if (tokensFile == null) {
                val jsonConfig = findFileByExtension(destDir, ".json")
                if (jsonConfig != null) {
                    onProgress("Converting ${jsonConfig.name} -> tokens.txt...")
                    val tokensContent = convertPiperJsonToTokensTxt(jsonConfig.readText(Charsets.UTF_8))
                    tokensFile = File(destDir, "tokens.txt").apply { writeText(tokensContent, Charsets.UTF_8) }
                } else {
                    val donorTokens = findExistingDonorFile(context, "tokens.txt", preferPiper = true)
                    if (donorTokens != null) {
                        tokensFile = File(destDir, "tokens.txt")
                        donorTokens.copyTo(tokensFile, overwrite = true)
                        SmotionLogStore.i(TAG, "Reused donor Piper tokens.txt from ${donorTokens.parentFile?.name}")
                    }
                }
            }
            if (tokensFile == null) {
                error("Missing .onnx.json or tokens.txt. Select both your .onnx and .onnx.json files together.")
            }

            val existingEspeak = findDirectoryByName(destDir, "espeak-ng-data")
            if (existingEspeak == null || existingEspeak.listFiles().isNullOrEmpty()) {
                val donorEspeak = findExistingEspeakDir(context)
                    ?: error("espeak-ng-data not found on device. Download any built-in voice (e.g. Ryan) once, then re-import your .onnx.")
                onProgress("Linking offline espeak-ng-data...")
                donorEspeak.copyRecursively(File(destDir, "espeak-ng-data"), overwrite = true)
            }

            if (!isPackInstalled(context, CUSTOM_ONNX_PACK_ID)) {
                error("Imported custom voice is incomplete (requires .onnx, tokens.txt, and espeak-ng-data).")
            }

            synchronized(engineLock) {
                if (cachedPackId == CUSTOM_ONNX_PACK_ID) {
                    runCatching { cachedTts?.release() }
                    cachedTts = null
                    cachedPackId = null
                }
            }
            setSelectedPackId(context, CUSTOM_ONNX_PACK_ID)
            SmotionLogStore.i(TAG, "Installed custom cloned .onnx voice '$importedLabel' (${onnxFile.length() / (1024 * 1024)} MB)")
            importedLabel
        }.onFailure { t ->
            SmotionLogStore.e(TAG, "Custom .onnx voice import failed", t)
        }
    }

    private fun queryUriDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/')
        } catch (_: Throwable) {
            uri.lastPathSegment?.substringAfterLast('/')
        }
    }

    private fun findExistingEspeakDir(context: Context): File? {
        val root = File(context.filesDir, VOICES_ROOT_DIR)
        if (!root.exists()) return null
        for (pack in CATALOG) {
            if (pack.id == CUSTOM_ONNX_PACK_ID || pack.arch == EngineArch.PHONON_CPU) continue
            val d = findDirectoryByName(File(root, pack.id), "espeak-ng-data")
            if (d != null && !d.listFiles().isNullOrEmpty()) return d
        }
        return null
    }

    private fun findExistingDonorFile(context: Context, fileName: String, preferPiper: Boolean): File? {
        val root = File(context.filesDir, VOICES_ROOT_DIR)
        if (!root.exists()) return null
        val ordered = CATALOG.filter { it.id != CUSTOM_ONNX_PACK_ID && it.arch != EngineArch.PHONON_CPU }
            .sortedByDescending { if (preferPiper && it.arch == EngineArch.PIPER_VITS) 1 else 0 }
        for (pack in ordered) {
            val f = findFileByName(File(root, pack.id), fileName)
            if (f != null && f.isFile && f.length() > 32L) return f
        }
        return null
    }

    suspend fun synthesizeScriptToWav(
        context: Context,
        scriptText: String,
        packId: String? = null,
        kokoroSid: Int = getSelectedKokoroSid(context),
        speed: Float = 1.00f,
        sentencePauseMs: Int = 280,
        emotionMode: VoiceEmotionMode = VoiceEmotionMode.AUTO_ADAPTIVE,
        expressiveness: Float = 0.78f,
        onProgress: (String) -> Unit = {}
    ): SynthesisResult = withContext(Dispatchers.IO) {
        val cleanText = sanitizeTextForSpeech(scriptText)
        if (cleanText.isBlank()) {
            SmotionLogStore.w(TAG, "Synthesis aborted: script text is empty after sanitization.")
            return@withContext SynthesisResult(null, error = "Script text is empty.")
        }

        val pack = (packId?.let { id -> CATALOG.firstOrNull { it.id == id } } ?: bestInstalledPack(context))
            ?: run {
                SmotionLogStore.w(TAG, "Synthesis aborted: no installed neural voice pack found.")
                return@withContext SynthesisResult(
                    null,
                    error = "No built-in neural voice pack installed yet. Download Ryan or Kokoro first."
                )
            }

        if (!isPackInstalled(context, pack.id)) {
            SmotionLogStore.w(TAG, "Pack ${pack.id} is missing files (onnx/tokens/espeak-ng-data).")
            return@withContext SynthesisResult(
                null,
                error = "${pack.displayName} is not downloaded or incomplete. Delete & re-download it."
            )
        }

        try {
            SmotionLogStore.i(TAG, "Synthesizing with ${pack.id} (arch=${pack.arch}, speed=$speed, chars=${cleanText.length})")
            onProgress("Loading ${pack.displayName} on-device neural engine...")
            val isPhonon = pack.arch == EngineArch.PHONON_CPU
            val phononDir = if (isPhonon) packDirectory(context, pack.id) else null
            val sid = if (pack.arch == EngineArch.KOKORO) {
                kokoroSid.coerceIn(0, maxKokoroSidForPack(pack.id))
            } else {
                0
            }
            val kokoroLang = if (pack.arch == EngineArch.KOKORO) {
                resolveKokoroLang(pack.id, sid, cleanText)
            } else {
                ""
            }
            val tts = if (isPhonon) {
                if (!PhononNativeBridge.isNativeLibraryAvailable()) {
                    return@withContext SynthesisResult(
                        null,
                        error = "Phonon native library (libptts_ffi.so) is not bundled in this APK build."
                    )
                }
                null
            } else {
                getOrCreateTts(context, pack, kokoroLang)
                    ?: return@withContext SynthesisResult(
                        null,
                        error = "Failed to initialize Sherpa-ONNX for ${pack.displayName}. Open Logs for details."
                    )
            }

            val expressiveSentences = parseScriptIntoExpressiveSentences(scriptText, sentencePauseMs)
            // v16.3.1: Calm, human documentary pacing (no artificial +3% rush on Piper/Kokoro)
            val baseSpeed = if (pack.arch == EngineArch.PIPER_VITS) {
                (speed * 0.96f).coerceIn(0.80f, 1.20f)
            } else {
                (speed * 0.95f).coerceIn(0.80f, 1.18f)
            }
            val expr = expressiveness.coerceIn(0f, 1f)
            val allChunks = mutableListOf<FloatArray>()
            val sentenceRangesMs = mutableListOf<Triple<Long, Long, Long>>()
            var sampleRate = when (pack.arch) {
                EngineArch.PHONON_CPU -> PhononNativeBridge.SAMPLE_RATE
                EngineArch.KOKORO -> 24000
                EngineArch.PIPER_VITS -> 22050
            }
            var cumulativeSamples = 0L

            SmotionLogStore.i(TAG, "Split script into ${expressiveSentences.size} expressive sentence(s), sid=$sid, baseSpeed=$baseSpeed, emotion=${emotionMode.key}, expr=$expr")

            // v16.3.1: Natural 220ms room-tone lead-in so opening words ("Look at...") never clip or burst in
            val leadInSamples = (220 * sampleRate) / 1000
            allChunks += buildNaturalRoomPause(leadInSamples, 7)
            cumulativeSamples += leadInSamples

            for ((idx, expSent) in expressiveSentences.withIndex()) {
                val sentence = expSent.rawSentence
                val mood = resolveSentenceMood(sentence, idx, expressiveSentences.size, emotionMode)
                val delivery = moodDelivery(mood, expr, sentencePauseMs)
                // Opening hook sentence (idx == 0) gets a slightly more deliberate, authoritative pace
                val hookPaceMul = if (idx == 0) 0.94f else 1.0f
                val sentSpeed = (baseSpeed * delivery.speedMul * hookPaceMul).coerceIn(0.78f, 1.22f)
                onProgress("Synthesizing ${mood.name.lowercase()} delivery (${idx + 1}/${expressiveSentences.size})...")
                val clauses = expSent.clauses
                val startMs = (cumulativeSamples * 1000L) / max(1, sampleRate)
                var sentenceHadAudio = false
                for ((cIdx, clauseObj) in clauses.withIndex()) {
                    val clause = OfflineNarratorDraft.normalizeForSpeech(clauseObj.text)
                    if (clause.isBlank()) {
                        if (clauseObj.trailingPauseMs > 0) {
                            val pSamples = (clauseObj.trailingPauseMs.coerceIn(80, 3000) * sampleRate) / 1000
                            allChunks += buildNaturalRoomPause(pSamples, idx * 17 + cIdx)
                            cumulativeSamples += pSamples
                        }
                        continue
                    }
                    var rawSamples: FloatArray
                    // v16.3.1: Short punchy clauses (<= 6 words, e.g. "Look at your hand right now") are slowed 6% so TTS never rushes them
                    val clauseWords = clause.split(Regex("""\s+""")).count { it.isNotBlank() }
                    val clauseSpeed = (sentSpeed * if (clauseWords <= 6) 0.94f else 1.0f).coerceIn(0.76f, 1.22f)
                    if (isPhonon && phononDir != null) {
                        val langCode = if (pack.isHindi) "hi" else "en"
                        rawSamples = PhononNativeBridge.synthesizeClause(phononDir, clause, langCode)
                        if (rawSamples.isEmpty()) {
                            val simplified = clause.replace(Regex("""[^A-Za-z0-9\u0900-\u097F\s.,!?']"""), " ")
                                .replace(Regex("""\s+"""), " ")
                                .trim()
                            SmotionLogStore.w(TAG, "Phonon sentence ${idx + 1}.${cIdx + 1} returned 0 samples; retrying simplified: \"${simplified.take(60)}\"")
                            if (simplified.isNotBlank()) {
                                rawSamples = PhononNativeBridge.synthesizeClause(phononDir, simplified, langCode)
                            }
                        }
                        if (rawSamples.isNotEmpty() && abs(clauseSpeed - 1f) > 0.02f) {
                            rawSamples = timeStretchSmooth(rawSamples, clauseSpeed)
                        }
                        sampleRate = PhononNativeBridge.SAMPLE_RATE
                    } else {
                        val sherpa = tts!!
                        var generated = sherpa.generate(
                            text = clause,
                            sid = sid,
                            speed = clauseSpeed
                        )
                        if (generated.samples.isEmpty()) {
                            val simplified = clause.replace(Regex("""[^A-Za-z0-9\u0900-\u097F\s.,!?']"""), " ")
                                .replace(Regex("""\s+"""), " ")
                                .trim()
                            SmotionLogStore.w(TAG, "Sentence ${idx + 1}.${cIdx + 1} returned 0 samples; retrying simplified: \"${simplified.take(60)}\"")
                            if (simplified.isNotBlank()) {
                                generated = sherpa.generate(
                                    text = simplified,
                                    sid = sid,
                                    speed = clauseSpeed
                                )
                            }
                        }
                        if (generated.sampleRate > 0) sampleRate = generated.sampleRate
                        rawSamples = generated.samples
                    }
                    if (rawSamples.isNotEmpty()) {
                        sentenceHadAudio = true
                        var shaped = if (abs(delivery.pitchMul - 1f) > 0.004f) {
                            shiftPitchSmooth(rawSamples, delivery.pitchMul)
                        } else {
                            rawSamples.copyOf()
                        }
                        if (abs(delivery.gainMul - 1f) > 0.01f) {
                            for (i in shaped.indices) shaped[i] = (shaped[i] * delivery.gainMul).coerceIn(-0.98f, 0.98f)
                        }
                        applyEdgeCosineFade(shaped, (sampleRate * 0.014f).toInt())
                        allChunks += shaped
                        cumulativeSamples += shaped.size
                        // Real punctuation / <break> pause after each clause (comma, colon, dash, ellipsis, or explicit break)
                        val clausePauseMs = clauseObj.trailingPauseMs
                        if (cIdx < clauses.lastIndex && clausePauseMs > 0) {
                            val breathSamples = (clausePauseMs.coerceIn(100, 3000) * sampleRate) / 1000
                            allChunks += buildNaturalRoomPause(breathSamples, idx * 13 + cIdx)
                            cumulativeSamples += breathSamples
                        }
                    }
                }
                SmotionLogStore.i(TAG, "Sentence ${idx + 1}/${expressiveSentences.size} [$mood, ${clauses.size} clause(s), pause=${expSent.trailingSentencePauseMs}ms]: speed=$sentSpeed, pitch=${delivery.pitchMul}")
                val spokenEndMs = (cumulativeSamples * 1000L) / max(1, sampleRate)
                if (sentenceHadAudio && idx < expressiveSentences.lastIndex) {
                    val effectivePauseMs = max(delivery.pauseMs, expSent.trailingSentencePauseMs).coerceIn(180, 3000)
                    val pauseSamples = (effectivePauseMs * sampleRate) / 1000
                    allChunks += buildNaturalRoomPause(pauseSamples, idx)
                    cumulativeSamples += pauseSamples
                }
                val slotEndMs = (cumulativeSamples * 1000L) / max(1, sampleRate)
                sentenceRangesMs += Triple(startMs, max(startMs + 200L, spokenEndMs), max(startMs + 200L, slotEndMs))
            }

            val totalSamples = allChunks.sumOf { it.size }
            if (totalSamples <= 0) {
                SmotionLogStore.e(TAG, "Neural TTS produced 0 total audio samples for ${pack.id} across ${expressiveSentences.size} sentences!")
                return@withContext SynthesisResult(
                    null,
                    error = "Neural TTS produced 0 audio samples for ${pack.displayName}. Tap Logs to inspect espeak-ng-data & model paths."
                )
            }

            val merged = FloatArray(totalSamples)
            var cursor = 0
            for (chunk in allChunks) {
                System.arraycopy(chunk, 0, merged, cursor, chunk.size)
                cursor += chunk.size
            }

            applyBroadcastMastering(merged, sampleRate, isStudio24k = pack.arch != EngineArch.PIPER_VITS)

            val outDir = File(context.filesDir, OUTPUT_DIR).apply { mkdirs() }
            val outFile = File(outDir, "neural_voice_${pack.id}_${System.currentTimeMillis()}.wav")
            writeMono16BitWav(outFile, merged, sampleRate)

            val durationMs = ((totalSamples.toLong() * 1000L) / max(1, sampleRate))
            SmotionLogStore.i(TAG, "WAV complete: ${outFile.name} (${durationMs}ms, ${sampleRate}Hz, ${outFile.length() / 1024} KB)")
            SynthesisResult(
                uri = Uri.fromFile(outFile),
                durationMs = durationMs,
                usedPackName = pack.displayName,
                sentenceRangesMs = sentenceRangesMs
            )
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "Neural TTS synthesis exception for ${pack.id}", t)
            SynthesisResult(null, error = "Neural AI voice error: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun getOrCreateTts(context: Context, pack: NeuralVoicePack, kokoroLang: String = ""): OfflineTts? {
        synchronized(engineLock) {
            val cacheKey = if (kokoroLang.isNotBlank()) "${pack.id}|$kokoroLang" else pack.id
            if (cachedPackId == cacheKey && cachedTts != null) {
                return cachedTts
            }
            runCatching { cachedTts?.release() }
            cachedTts = null
            cachedPackId = null

            val dir = packDirectory(context, pack.id)
            val onnxFile = findFileByExtension(dir, ".onnx")
            val tokensFile = findFileByName(dir, "tokens.txt")
            val espeakDir = findDirectoryByName(dir, "espeak-ng-data")
            val espeakCount = espeakDir?.walkTopDown()?.count { it.isFile } ?: 0
            val dataDir = espeakDir?.absolutePath ?: ""

            SmotionLogStore.i(
                TAG,
                "Init ${pack.id}: onnx=${onnxFile?.name} (${(onnxFile?.length() ?: 0L) / (1024 * 1024)}MB), " +
                    "tokens=${tokensFile != null}, espeak-ng-data=$dataDir ($espeakCount files)"
            )

            if (onnxFile == null || tokensFile == null) {
                SmotionLogStore.e(TAG, "Missing required model files in ${dir.absolutePath}")
                return null
            }
            if (dataDir.isBlank() || espeakCount == 0) {
                SmotionLogStore.e(TAG, "espeak-ng-data directory missing or empty in ${dir.absolutePath}")
                return null
            }

            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

            val modelConfig = when (pack.arch) {
                EngineArch.KOKORO -> {
                    val voicesFile = findFileByName(dir, "voices.bin")
                    if (voicesFile == null) {
                        SmotionLogStore.e(TAG, "Kokoro voices.bin missing in ${dir.absolutePath}")
                        return null
                    }
                    val lexiconFile = when (kokoroLang) {
                        "hi" -> null
                        "en-gb" -> findFileByName(dir, "lexicon-gb-en.txt") ?: findFileByName(dir, "lexicon-us-en.txt")
                        else -> findFileByName(dir, "lexicon-us-en.txt")
                    }
                    OfflineTtsModelConfig(
                        kokoro = OfflineTtsKokoroModelConfig(
                            model = onnxFile.absolutePath,
                            voices = voicesFile.absolutePath,
                            tokens = tokensFile.absolutePath,
                            dataDir = dataDir,
                            lexicon = lexiconFile?.absolutePath ?: "",
                            lang = kokoroLang,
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
                            noiseScale = 0.72f,
                            noiseScaleW = 0.86f,
                            lengthScale = 1.0f
                        ),
                        numThreads = threads,
                        debug = false,
                        provider = "cpu"
                    )
                }
                EngineArch.PHONON_CPU -> return null
            }

            val config = OfflineTtsConfig(
                model = modelConfig,
                maxNumSentences = 1,
                silenceScale = 0.25f
            )

            val engine = OfflineTts(assetManager = null, config = config)
            SmotionLogStore.i(TAG, "OfflineTts created successfully for ${pack.id} (threads=$threads)")
            cachedTts = engine
            cachedPackId = cacheKey
            return engine
        }
    }

    data class ExpressiveClause(
        val text: String,
        val trailingPauseMs: Int
    )

    data class ExpressiveSentence(
        val rawSentence: String,
        val clauses: List<ExpressiveClause>,
        val trailingSentencePauseMs: Int
    )

    /**
     * v10.51 Expressive Script Pause & Punctuation Parser (100% JVM unit-testable):
     * - Understands commas (210ms), semicolons/colons (290ms), em-dashes (330ms), ellipses (460ms),
     *   question/exclamation hooks (+160ms), blank-line paragraph/scene breaks (+360ms),
     *   and explicit ElevenLabs `<break time="0.8s" />` or `[pause 500ms]` tags (never spoken aloud!).
     * - Protects numbers with commas (e.g. `1,701`) and times (e.g. `3:30`) from false splits.
     */
    fun parseScriptIntoExpressiveSentences(
        rawScript: String,
        baseSentencePauseMs: Int = 340
    ): List<ExpressiveSentence> {
        val basePause = baseSentencePauseMs.coerceIn(220, 1200)
        // 1. Normalize line endings & convert explicit <break time="..."/> and [pause ...] tags into tokens
        val breakRegex = Regex(
            """<break\s+time\s*=\s*["']?(\d+(?:\.\d+)?)\s*(ms|s)["']?\s*/?>|\[pause(?:\s+|=)(\d+(?:\.\d+)?)\s*(ms|s)?\]""",
            RegexOption.IGNORE_CASE
        )
        var text = rawScript.replace("\r\n", "\n").replace("\r", "\n")
        text = breakRegex.replace(text) { m ->
            val numStr = m.groupValues[1].ifBlank { m.groupValues[3] }
            val unit = m.groupValues[2].ifBlank { m.groupValues[4].ifBlank { "s" } }.lowercase()
            val v = numStr.toDoubleOrNull() ?: 0.5
            val ms = (if (unit == "ms") v else v * 1000.0).toInt().coerceIn(80, 3000)
            " ⟦BRK:$ms⟧ "
        }

        // 2. Split by paragraph blocks (blank lines add +360ms scene-change breath!)
        val paragraphs = text.split(Regex("""\n\s*\n+"""))
            .map { it.replace("\n", " ").trim() }
            .filter { it.isNotBlank() }

        val out = mutableListOf<ExpressiveSentence>()
        for ((pIdx, para) in paragraphs.withIndex()) {
            // Protect ellipses and em-dashes before sentence splitting
            val protectedPara = para
                .replace("...", " ⟦ELLIP⟧ ")
                .replace("…", " ⟦ELLIP⟧ ")
                .replace("—", " ⟦DASH⟧ ")
                .replace("–", " ⟦DASH⟧ ")
                .replace(" -- ", " ⟦DASH⟧ ")

            val rawSents = protectedPara.split(Regex("""(?<=[.!?।]["”']?)\s+(?!⟦BRK:)"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            for ((sIdx, rawSent) in rawSents.withIndex()) {
                val isParaEnd = (sIdx == rawSents.lastIndex && pIdx < paragraphs.lastIndex)
                val clauses = splitSentenceIntoExpressiveClauses(rawSent)
                val lastTrailing = clauses.lastOrNull()?.trailingPauseMs ?: 0
                val cleanDisplay = sanitizeTextForSpeech(
                    rawSent.replace(Regex("""⟦(?:BRK:\d+|ELLIP|DASH)⟧"""), " ")
                )
                val hookBonus = if (cleanDisplay.endsWith("?") || cleanDisplay.endsWith("!")) 160 else 0
                val paraBonus = if (isParaEnd) 360 else 0
                val computedSentPause = if (lastTrailing >= 400) {
                    max(lastTrailing, basePause + hookBonus + paraBonus).coerceIn(220, 3000)
                } else {
                    (basePause + hookBonus + paraBonus).coerceIn(220, 3000)
                }
                if (clauses.isNotEmpty()) {
                    out += ExpressiveSentence(
                        rawSentence = cleanDisplay,
                        clauses = clauses,
                        trailingSentencePauseMs = computedSentPause
                    )
                }
            }
        }
        return out
    }

    private fun splitSentenceIntoExpressiveClauses(protectedSent: String): List<ExpressiveClause> {
        val result = mutableListOf<ExpressiveClause>()
        val tokenRegex = Regex("""⟦BRK:(\d+)⟧|⟦ELLIP⟧|⟦DASH⟧|,(?!\d)|[;:](?!\d)""")
        var cursor = 0
        val pendingText = StringBuilder()

        fun flushClause(pauseMs: Int) {
            val cleaned = sanitizeTextForSpeech(pendingText.toString())
            pendingText.clear()
            if (cleaned.isNotBlank()) {
                result += ExpressiveClause(text = cleaned, trailingPauseMs = pauseMs)
            } else if (result.isNotEmpty() && pauseMs > 0) {
                val prev = result.last()
                result[result.lastIndex] = prev.copy(trailingPauseMs = max(prev.trailingPauseMs, pauseMs))
            }
        }

        for (m in tokenRegex.findAll(protectedSent)) {
            val before = protectedSent.substring(cursor, m.range.first)
            val tok = m.value
            cursor = m.range.last + 1

            when {
                tok.startsWith("⟦BRK:") -> {
                    pendingText.append(before)
                    val ms = m.groupValues[1].toIntOrNull()?.coerceIn(80, 3000) ?: 500
                    flushClause(ms)
                }
                tok == "⟦ELLIP⟧" -> {
                    pendingText.append(before)
                    flushClause(520)
                }
                tok == "⟦DASH⟧" -> {
                    pendingText.append(before)
                    flushClause(440)
                }
                tok == ";" || tok == ":" -> {
                    pendingText.append(before).append(tok)
                    val wc = pendingText.toString().trim().split(Regex("""\s+""")).count { it.isNotBlank() }
                    if (wc >= 2) flushClause(340)
                }
                tok == "," -> {
                    pendingText.append(before).append(",")
                    val wc = pendingText.toString().trim().split(Regex("""\s+""")).count { it.isNotBlank() }
                    // v16.3.1: Pause at meaningful comma clauses (>= 2 words, e.g. "Worse still,", "Now imagine,") for natural breath
                    if (wc >= 2) flushClause(250)
                }
            }
        }
        if (cursor < protectedSent.length) {
            pendingText.append(protectedSent.substring(cursor))
        }
        val tail = sanitizeTextForSpeech(pendingText.toString())
        if (tail.isNotBlank()) {
            result += ExpressiveClause(text = tail, trailingPauseMs = 0)
        }
        // v16.3.1: Auto-insert a natural 180ms breath inside long unpunctuated clauses (>= 10 words) before contrast/flow pivots
        val pivotWords = setOf("yet", "but", "because", "until", "before", "while", "instead", "however", "which")
        val refined = mutableListOf<ExpressiveClause>()
        for (c in result) {
            val words = c.text.split(Regex("""\s+""")).filter { it.isNotBlank() }
            if (words.size >= 10) {
                val splitIdx = words.indices.firstOrNull { i ->
                    i in 4..(words.size - 4) && words[i].lowercase().trim(',', '.', ';', ':') in pivotWords
                }
                if (splitIdx != null) {
                    val left = words.subList(0, splitIdx).joinToString(" ")
                    val right = words.subList(splitIdx, words.size).joinToString(" ")
                    refined += ExpressiveClause(text = left, trailingPauseMs = 190)
                    refined += ExpressiveClause(text = right, trailingPauseMs = c.trailingPauseMs)
                    continue
                }
            }
            refined += c
        }
        return refined
    }

    private fun sanitizeTextForSpeech(raw: String): String {
        return raw
            .replace(Regex("""<break\s+[^>]*/>|\[pause[^\]]*\]""", RegexOption.IGNORE_CASE), " ")
            .replace("\r\n", "\n")
            .replace("—", ", ")
            .replace("–", ", ")
            .replace("…", ".")
            .replace("“", "\"")
            .replace("”", "\"")
            .replace("‘", "'")
            .replace("’", "'")
            .replace(Regex("""(\d+(?:\.\d+)?)%"""), "$1 percent")
            .replace(Regex("""(\d+)-([A-Za-z]+)(?:-([A-Za-z]+))?""")) { m ->
                listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3]).filter { it.isNotBlank() }.joinToString(" ")
            }
            .replace(Regex("""\b(1[1-9])([0-9]{2})\b""")) { m ->
                val century = m.groupValues[1].toInt()
                val yr = m.groupValues[2].toInt()
                val tens = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
                val teens = arrayOf("ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
                val ones = arrayOf("", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
                val cWord = teens[century - 10]
                val yWord = when {
                    yr == 0 -> "hundred"
                    yr < 10 -> "oh ${ones[yr]}"
                    yr < 20 -> teens[yr - 10]
                    else -> "${tens[yr / 10]}${if (yr % 10 > 0) " ${ones[yr % 10]}" else ""}"
                }
                "$cWord $yWord"
            }
            .replace("&", " and ")
            .replace(Regex("""\bvs\.?\b""", RegexOption.IGNORE_CASE), "versus")
            .replace(Regex("""\bkm/h\b""", RegexOption.IGNORE_CASE), "kilometers per hour")
            .replace(Regex("""\bmph\b""", RegexOption.IGNORE_CASE), "miles per hour")
            .replace(Regex("""\be\.g\.\b""", RegexOption.IGNORE_CASE), "for example")
            .replace(Regex("""\bi\.e\.\b""", RegexOption.IGNORE_CASE), "that is")
            .replace(Regex("""[*_`#\[\]]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /** Splits long compound sentences (>11 words) at commas/semicolons so the AI takes natural micro-breaths. */
    private fun splitLongSentenceClauses(sentence: String): List<String> {
        val words = sentence.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 11) return listOf(sentence)
        val parts = sentence.split(Regex("(?<=[,;:])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (parts.size <= 1) return listOf(sentence)
        val merged = mutableListOf<String>()
        var buf = StringBuilder()
        for (part in parts) {
            if (buf.isNotEmpty()) buf.append(" ")
            buf.append(part)
            if (buf.toString().split(Regex("\\s+")).size >= 5) {
                merged += buf.toString()
                buf = StringBuilder()
            }
        }
        if (buf.isNotEmpty()) {
            if (merged.isNotEmpty() && buf.toString().split(Regex("\\s+")).size < 3) {
                merged[merged.lastIndex] = merged.last() + " " + buf.toString()
            } else {
                merged += buf.toString()
            }
        }
        return if (merged.isEmpty()) listOf(sentence) else merged
    }

    private fun splitIntoNaturalSentences(text: String): List<String> {
        val cleaned = text.replace(Regex("""\s+"""), " ").trim()
        val raw = cleaned.split(Regex("""(?<=[.!?।])\s+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return if (raw.isEmpty()) listOf(cleaned) else raw
    }

    private data class MoodDelivery(val speedMul: Float, val pitchMul: Float, val gainMul: Float, val pauseMs: Int)

    fun resolveSentenceMood(
        sentence: String,
        index: Int,
        total: Int,
        mode: VoiceEmotionMode
    ): SentenceMood {
        when (mode) {
            VoiceEmotionMode.ENERGETIC -> return SentenceMood.ENERGETIC
            VoiceEmotionMode.ENTHUSIASTIC -> return SentenceMood.ENTHUSIASTIC
            VoiceEmotionMode.CALM_WARM -> return SentenceMood.CALM
            VoiceEmotionMode.SUSPENSE -> return SentenceMood.SUSPENSE
            VoiceEmotionMode.STUDIO_NEUTRAL -> return SentenceMood.DOCUMENTARY
            VoiceEmotionMode.AUTO_ADAPTIVE -> Unit
        }
        val l = sentence.lowercase()
        val energeticHits = listOf("what if", "imagine", "suddenly", "explode", "instantly", "fastest", "shocking", "never", "every single", "crazy", "impossible")
        val enthusiasticHits = listOf("incredible", "amazing", "breakthrough", "discovered", "revealed", "million", "billion", "revolutionary", "genius", "brilliant", "miracle", "finally", "extraordinary", "transformed", "power")
        val suspenseHits = listOf("vanished", "disappeared", "ghost", "secret", "shadow", "unsolved", "nobody knows", "mystery", "missing", "buried", "dark", "silent", "whisper", "abandoned", "clue", "roanoke", "weird")
        val calmHits = listOf("centuries", "ancient", "quietly", "slowly", "peaceful", "memory", "warm", "gentle", "home", "family", "remember", "ocean", "stars", "forever", "still", "softly")

        return when {
            sentence.endsWith("!") || energeticHits.any { l.contains(it) } || (index == 0 && sentence.endsWith("?")) -> SentenceMood.ENERGETIC
            enthusiasticHits.any { l.contains(it) } -> SentenceMood.ENTHUSIASTIC
            suspenseHits.any { l.contains(it) } -> SentenceMood.SUSPENSE
            calmHits.any { l.contains(it) } || (index == total - 1 && total > 2 && !sentence.endsWith("?")) -> SentenceMood.CALM
            sentence.endsWith("?") -> SentenceMood.ENERGETIC
            else -> SentenceMood.DOCUMENTARY
        }
    }

    private fun moodDelivery(mood: SentenceMood, expr: Float, basePauseMs: Int): MoodDelivery {
        // v13.2.1: Keep pitchMul = 1.0f so natural neural prosody is preserved without
        // granular OLA comb-filter / metallic artifacts; express emotion cleanly via pacing, pauses & dynamics.
        val target = when (mood) {
            SentenceMood.ENERGETIC -> MoodDelivery(1.000f, 1.000f, 1.05f, (basePauseMs * 0.95f).toInt())
            SentenceMood.ENTHUSIASTIC -> MoodDelivery(0.995f, 1.000f, 1.06f, (basePauseMs * 0.98f).toInt())
            SentenceMood.CALM -> MoodDelivery(0.945f, 1.000f, 0.96f, (basePauseMs * 1.30f).toInt())
            SentenceMood.SUSPENSE -> MoodDelivery(0.950f, 1.000f, 0.97f, (basePauseMs * 1.40f).toInt())
            SentenceMood.DOCUMENTARY -> MoodDelivery(0.985f, 1.000f, 1.00f, (basePauseMs * 1.05f).toInt())
        }
        fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
        return MoodDelivery(
            speedMul = lerp(1.0f, target.speedMul, expr),
            pitchMul = 1.0f,
            gainMul = lerp(1.0f, target.gainMul, expr),
            pauseMs = lerp(basePauseMs.toFloat(), target.pauseMs.toFloat(), expr).toInt()
        )
    }

    /**
     * Smooth Hann-windowed overlap-add time-stretcher so Gradium Phonon TTS respects
     * Smotion's Voice Speed slider and Emotion pacing without altering vocal pitch.
     */
    private fun timeStretchSmooth(samples: FloatArray, speed: Float): FloatArray {
        // v13.2.1: WSOLA phase-aligned overlap-add (eliminates metallic comb-filter buzz on Phonon TTS)
        val rate = speed.coerceIn(0.75f, 1.35f)
        if (abs(rate - 1f) <= 0.02f || samples.size < 1536) return samples
        val win = 640
        val hopOut = 320
        val searchRadius = 96
        val hopIn = (hopOut * rate).toDouble()
        val outLen = ((samples.size / rate).toInt()).coerceAtLeast(win)
        val out = FloatArray(outLen)
        val norm = FloatArray(outLen)
        val hann = FloatArray(win) { k ->
            0.5f - 0.5f * kotlin.math.cos(2.0 * Math.PI * k / win).toFloat()
        }
        var inPos = 0.0
        var outPos = 0
        var prevInEnd = 0
        while (outPos + win < outLen && inPos.toInt() + win < samples.size) {
            val targetIn = inPos.toInt()
            var bestIn = targetIn
            if (outPos > 0 && prevInEnd + hopOut < samples.size) {
                var bestCorr = Float.NEGATIVE_INFINITY
                val minOff = max(0, targetIn - searchRadius)
                val maxOff = min(samples.size - win - 1, targetIn + searchRadius)
                var cand = minOff
                while (cand <= maxOff) {
                    var corr = 0f
                    var k = 0
                    while (k < hopOut) {
                        corr += samples[prevInEnd + k] * samples[cand + k]
                        k += 2
                    }
                    if (corr > bestCorr) {
                        bestCorr = corr
                        bestIn = cand
                    }
                    cand += 2
                }
            }
            for (k in 0 until win) {
                val w = hann[k]
                out[outPos + k] += samples[bestIn + k] * w
                norm[outPos + k] += w
            }
            prevInEnd = bestIn + hopOut
            outPos += hopOut
            inPos += hopIn
        }
        for (i in out.indices) {
            if (norm[i] > 0.01f) out[i] /= norm[i]
        }
        return out
    }

    /**
     * Smooth cubic-interpolated pitch-contour shift while preserving spoken duration
     * via overlap-add granular windows (clean for subtle +/-3.5% emotional inflection).
     */
    private fun shiftPitchSmooth(samples: FloatArray, pitchMul: Float): FloatArray {
        val n = samples.size
        if (n < 64) return samples.copyOf()
        val win = 512
        val hopOut = 256
        val hopIn = (hopOut / pitchMul).coerceIn(128f, 512f)
        val out = FloatArray(n)
        val norm = FloatArray(n)
        var inPos = 0.0
        var outPos = 0
        while (outPos + win < n && inPos.toInt() + win + 2 < n) {
            val baseIn = inPos.toInt()
            val frac = (inPos - baseIn).toFloat()
            for (k in 0 until win) {
                val w = 0.5f - 0.5f * kotlin.math.cos(2.0 * Math.PI * k / win).toFloat()
                val idx = baseIn + (k * pitchMul).toInt()
                if (idx + 1 < n) {
                    val f = (k * pitchMul) - (k * pitchMul).toInt()
                    val v = samples[idx] * (1f - f) + samples[idx + 1] * f
                    out[outPos + k] += v * w
                    norm[outPos + k] += w
                }
            }
            outPos += hopOut
            inPos += hopOut.toDouble()
            if (inPos > n - win - 2) break
            // keep time-aligned!
            val _ignore = frac + hopIn
        }
        for (i in out.indices) {
            out[i] = if (norm[i] > 0.01f) (out[i] / norm[i]) else samples[i]
        }
        return out
    }

    private fun applyEdgeCosineFade(samples: FloatArray, fadeSamples: Int) {
        val n = min(fadeSamples, samples.size / 4)
        if (n <= 1) return
        for (i in 0 until n) {
            val g = 0.5f - 0.5f * kotlin.math.cos(Math.PI * i / n).toFloat()
            samples[i] *= g
            samples[samples.size - 1 - i] *= g
        }
    }

    private fun buildNaturalRoomPause(pauseSamples: Int, seed: Int): FloatArray {
        val out = FloatArray(pauseSamples)
        var x = (seed + 17) * 1103515245 + 12345
        for (i in 0 until pauseSamples) {
            x = x * 1664525 + 1013904223
            val n = ((x ushr 16) and 0xFFFF) / 32768f - 1f
            out[i] = n * 0.00055f // -65 dB natural studio room floor instead of dead digital zero
        }
        return out
    }

    /**
     * Studio documentary vocal chain:
     * 1) DC-offset + 65 Hz high-pass rumble cut
     * 2) 7.5 kHz de-metallic / sibilance smoothing (eliminates Piper VITS robotic buzz)
     * 3) Gentle 200 Hz warm chest presence + soft-knee dynamics + -1 dBFS normalization
     */
    private fun applyBroadcastMastering(samples: FloatArray, sampleRate: Int, isStudio24k: Boolean = false) {
        // v13.2.1: Transparent studio vocal mastering — no global tanh saturation harmonics.
        if (samples.isEmpty()) return
        val dt = 1.0f / max(8000, sampleRate)
        val hpRc = 1.0f / (2.0f * Math.PI.toFloat() * 65.0f)
        val hpAlpha = hpRc / (hpRc + dt)
        val lpCutoffHz = if (isStudio24k) 11800.0f else 7800.0f
        val lpRc = 1.0f / (2.0f * Math.PI.toFloat() * lpCutoffHz)
        val lpAlpha = dt / (lpRc + dt)
        val warmRc = 1.0f / (2.0f * Math.PI.toFloat() * 200.0f)
        val warmAlpha = dt / (warmRc + dt)
        val warmMix = if (isStudio24k) 0.07f else 0.12f

        var prevIn = 0f
        var hpOut = 0f
        var lpOut = 0f
        var warmOut = 0f

        for (i in samples.indices) {
            val x = samples[i]
            hpOut = hpAlpha * (hpOut + x - prevIn)
            prevIn = x
            val body = if (isStudio24k) {
                hpOut
            } else {
                lpOut += lpAlpha * (hpOut - lpOut)
                lpOut
            }
            warmOut += warmAlpha * (body - warmOut)
            samples[i] = body + warmOut * warmMix
        }

        // v15.8.1 Studio Split-Band Dynamic De-Esser (eliminates harsh 's'/'c'/'sh' hissing on Kokoro & Piper TTS)
        StudioVoicePrecisionEngine.applySplitBandDeEsser(
            samples = samples,
            sampleRate = sampleRate,
            maxReductionDb = if (isStudio24k) 9.5f else 8.0f,
            isStudio24k = isStudio24k
        )

        var peak = 0.001f
        for (s in samples) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        val gain = min(2.2f, 0.89f / peak)
        for (i in samples.indices) {
            var v = samples[i] * gain
            val a = abs(v)
            if (a > 0.88f) {
                val excess = a - 0.88f
                val limited = 0.88f + 0.08f * (excess / (1f + excess * 4f))
                v = if (v >= 0f) limited else -limited
            }
            samples[i] = v.coerceIn(-0.96f, 0.96f)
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

    private fun openRedirectedConnection(startUrl: String, bearerToken: String? = null): HttpURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val parsed = URL(currentUrl)
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 60000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "SmotionStudio/10.38 (Android)")
                if (!bearerToken.isNullOrBlank() && parsed.host.endsWith("huggingface.co", ignoreCase = true)) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("Redirect missing Location header.")
                currentUrl = URL(parsed, loc).toString()
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                if ((code == 401 || code == 403) && !bearerToken.isNullOrBlank()) {
                    error("Hugging Face rejected download (HTTP $code). Accept terms on the model page & check your HF token.")
                }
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
