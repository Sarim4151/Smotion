package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.tanh

data class LocalTtsEngineOption(
    val packageName: String,
    val label: String,
    val isSherpaOrNeural: Boolean,
    val isNekoSpeak: Boolean = false
)

data class LocalVoiceOption(
    val name: String,
    val label: String,
    val isNeural: Boolean
)

data class DraftTtsResult(
    val uri: Uri?,
    val sentenceRangesMs: List<Triple<Long, Long, Long>> = emptyList()
)

/**
 * Upgraded 100% Offline Human-Like Local Neural Voice Studio:
 * - Auto-discovers and ranks high-quality local neural voices installed on Android (WaveNet/local).
 * - Synthesizes SENTENCE-BY-SENTENCE with adjustable speed (default 0.84x calm documentary pace),
 *   warm baritone pitch (default 0.92x), and real silent breath pauses (default 520ms, +220ms after '?').
 * - Applies warm broadcast vocal EQ & soft dynamic limiter to the stitched WAV so narration sounds
 *   deep, calm, and natural instead of rushed or robotic.
 */
object OfflineNarratorDraft {

    suspend fun listInstalledTtsEngines(context: Context): List<LocalTtsEngineOption> = withContext(Dispatchers.IO) {
        val engine = initTtsEngine(context, null) ?: return@withContext emptyList()
        try {
            engine.engines.orEmpty()
                .map { info ->
                    val pkg = info.name ?: ""
                    val rawLabel = info.label?.take(24) ?: pkg.substringAfterLast(".")
                    val isNeko = pkg.contains("neko", true) || rawLabel.contains("neko", true)
                    val isSherpa = isNeko || pkg.contains("sherpa", true) || pkg.contains("piper", true) || pkg.contains("kokoro", true)
                    LocalTtsEngineOption(
                        packageName = pkg,
                        label = when {
                            isNeko -> "★ NekoSpeak (Pocket/Kokoro AI)"
                            isSherpa -> "★ $rawLabel (AI)"
                            else -> rawLabel
                        },
                        isSherpaOrNeural = isSherpa,
                        isNekoSpeak = isNeko
                    )
                }
                .sortedWith(compareByDescending<LocalTtsEngineOption> { it.isNekoSpeak }.thenByDescending { it.isSherpaOrNeural })
        } finally {
            runCatching { engine.shutdown() }
        }
    }

    suspend fun listLocalHumanVoices(context: Context, enginePackageName: String? = null): List<LocalVoiceOption> = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            var ttsRef: TextToSpeech? = null
            val initListener = TextToSpeech.OnInitListener { status ->
                val engine = ttsRef
                if (status != TextToSpeech.SUCCESS || engine == null) {
                    runCatching { engine?.shutdown() }
                    if (cont.isActive) cont.resume(emptyList())
                    return@OnInitListener
                }
                val ranked = runCatching {
                    engine.voices
                        .orEmpty()
                        .filter { v ->
                            val isNekoPkg = enginePackageName?.contains("neko", true) == true
                            val langOk = isNekoPkg || v.locale?.language.equals("en", ignoreCase = true)
                            langOk && !v.isNetworkConnectionRequired
                        }
                        .sortedWith(
                            compareByDescending<Voice> { it.quality }
                                .thenBy { it.latency }
                                .thenBy { it.name }
                        )
                        .take(if (enginePackageName?.contains("neko", true) == true) 16 else 8)
                        .mapIndexed { idx, v ->
                            val isNekoPkg = enginePackageName?.contains("neko", true) == true
                            val region = v.locale?.country?.uppercase()?.ifBlank { "EN" } ?: "EN"
                            val qual = if (v.quality >= Voice.QUALITY_HIGH) "HD Neural" else "Local"
                            val label = if (isNekoPkg) {
                                v.name.replace('_', ' ').take(22)
                            } else {
                                val shortCode = v.name.substringAfterLast("-x-").substringBefore("-").uppercase().take(4)
                                "$region #$idx $shortCode ($qual)"
                            }
                            LocalVoiceOption(
                                name = v.name,
                                label = label,
                                isNeural = isNekoPkg || v.quality >= Voice.QUALITY_HIGH
                            )
                        }
                }.getOrDefault(emptyList())
                runCatching { engine.shutdown() }
                if (cont.isActive) cont.resume(ranked)
            }
            val tts = if (!enginePackageName.isNullOrBlank()) {
                TextToSpeech(context.applicationContext, initListener, enginePackageName)
            } else {
                TextToSpeech(context.applicationContext, initListener)
            }
            ttsRef = tts
            cont.invokeOnCancellation { runCatching { tts.shutdown() } }
        }
    }

    private val knownAcronyms = setOf(
        "NASA", "NATO", "DARPA", "UNESCO", "WHO", "FBI", "CIA", "USA", "UK", "EU", "UN",
        "AI", "DNA", "RNA", "GPS", "CEO", "UFO", "UAP", "MIT", "CERN", "ISS", "HTTP", "API"
    )

    /** Converts standalone ALL-CAPS words >= 5 letters (e.g. CROATOAN) to Title Case for TTS so engines pronounce instead of spelling them. */
    fun normalizeForSpeech(text: String): String =
        Regex("\\b[A-Z]{5,}\\b").replace(
            com.sarim.smotion.render.StorybookBanterShortsEngine.stripSpeakerTag(text)
        ) { m ->
            val w = m.value
            if (w in knownAcronyms) w else w.lowercase().replaceFirstChar { it.uppercaseChar() }
        }

    suspend fun synthesizeDraftWav(
        context: Context,
        scriptText: String,
        enginePackageName: String? = null,
        voiceName: String? = null,
        speechRate: Float = 0.84f,
        pitch: Float = 1.0f,
        sentencePauseMs: Int = 520,
        languageTag: String = "en"
    ): Uri? = synthesizeDraftWavWithTiming(
        context = context,
        scriptText = scriptText,
        enginePackageName = enginePackageName,
        voiceName = voiceName,
        speechRate = speechRate,
        pitch = pitch,
        sentencePauseMs = sentencePauseMs,
        languageTag = languageTag
    ).uri

    suspend fun synthesizeDraftWavWithTiming(
        context: Context,
        scriptText: String,
        enginePackageName: String? = null,
        voiceName: String? = null,
        speechRate: Float = 0.84f,
        pitch: Float = 1.0f,
        sentencePauseMs: Int = 520,
        languageTag: String = "en"
    ): DraftTtsResult = withContext(Dispatchers.IO) {
        val expressiveSentences = LocalNeuralVoiceEngine.parseScriptIntoExpressiveSentences(scriptText, sentencePauseMs)
        if (expressiveSentences.isEmpty()) return@withContext DraftTtsResult(null)

        val engine = initTtsEngine(context, enginePackageName) ?: return@withContext DraftTtsResult(null)
        val tempFiles = mutableListOf<File>()
        try {
            val targetLocale = if (languageTag.equals("hi", true)) Locale("hi", "IN") else Locale.US
            engine.language = targetLocale
            // Auto-select best local high-quality neural voice matching requested language
            val chosenVoice = if (!voiceName.isNullOrBlank() && !languageTag.equals("hi", true)) {
                engine.voices?.firstOrNull { it.name == voiceName }
            } else {
                engine.voices
                    ?.filter { it.locale?.language.equals(targetLocale.language, true) && !it.isNetworkConnectionRequired }
                    ?.maxByOrNull { it.quality * 100 - it.latency }
            }
            if (chosenVoice != null) {
                runCatching { engine.voice = chosenVoice }
            }
            engine.setSpeechRate(speechRate.coerceIn(0.65f, 1.25f))
            engine.setPitch(pitch.coerceIn(0.70f, 1.25f))

            var sampleRate = 24000
            var channels = 1
            var leadInWritten = false
            val pcmOut = ByteArrayOutputStream(256 * 1024)
            val sentenceRangesMs = mutableListOf<Triple<Long, Long, Long>>()
            var cumulativeBytes = 0L

            fun bytesToMs(bytes: Long): Long {
                val bytesPerSec = sampleRate.toLong() * channels.toLong() * 2L
                return if (bytesPerSec > 0L) (bytes * 1000L) / bytesPerSec else 0L
            }

            expressiveSentences.forEachIndexed { idx, expSent ->
                val (speakerTag, _) = com.sarim.smotion.render.StorybookBanterShortsEngine.parseSpeakerTag(expSent.rawSentence)
                val hostPitch = when (speakerTag) {
                    1 -> (pitch * 1.07f).coerceIn(0.75f, 1.30f)
                    2 -> (pitch * 0.90f).coerceIn(0.70f, 1.20f)
                    else -> pitch.coerceIn(0.70f, 1.25f)
                }
                engine.setPitch(hostPitch)
                val sentStartMs = bytesToMs(cumulativeBytes)
                var sentHadAudio = false
                expSent.clauses.forEachIndexed { cIdx, clauseObj ->
                    val spokenClause = normalizeForSpeech(clauseObj.text)
                    if (spokenClause.isBlank()) return@forEachIndexed
                    val tmp = File(context.cacheDir, "smotion_sent_${System.currentTimeMillis()}_${idx}_$cIdx.wav")
                    tempFiles.add(tmp)
                    val ok = synthesizeSingleUtterance(engine, spokenClause, tmp, "smotion_s_${idx}_$cIdx")
                    if (ok && tmp.exists() && tmp.length() > 64L) {
                        val parsed = readWavPcm(tmp)
                        if (parsed != null && parsed.pcm.isNotEmpty()) {
                            if (!leadInWritten) {
                                sampleRate = parsed.sampleRate
                                channels = parsed.channels
                                val beforeLead = pcmOut.size()
                                appendSilence(pcmOut, sampleRate, channels, 200)
                                cumulativeBytes += (pcmOut.size() - beforeLead).toLong()
                                leadInWritten = true
                            }
                            sentHadAudio = true
                            val trimmed = trimSilenceEdges(parsed.pcm)
                            pcmOut.write(trimmed)
                            cumulativeBytes += trimmed.size.toLong()
                            if (cIdx < expSent.clauses.lastIndex && clauseObj.trailingPauseMs > 0) {
                                val beforeClausePause = pcmOut.size()
                                appendSilence(pcmOut, sampleRate, channels, clauseObj.trailingPauseMs.coerceIn(100, 3000))
                                cumulativeBytes += (pcmOut.size() - beforeClausePause).toLong()
                            }
                        }
                    }
                }
                if (sentHadAudio) {
                    val spokenEndMs = bytesToMs(cumulativeBytes)
                    val pause = expSent.trailingSentencePauseMs.coerceIn(200, 3000)
                    val beforePause = pcmOut.size()
                    appendSilence(pcmOut, sampleRate, channels, pause)
                    cumulativeBytes += (pcmOut.size() - beforePause).toLong()
                    val slotEndMs = bytesToMs(cumulativeBytes)
                    sentenceRangesMs.add(
                        Triple(sentStartMs, kotlin.math.max(sentStartMs + 220L, spokenEndMs), kotlin.math.max(sentStartMs + 220L, slotEndMs))
                    )
                }
            }

            val rawPcm = pcmOut.toByteArray()
            if (rawPcm.size < 1024) return@withContext DraftTtsResult(null)

            // Apply warm broadcast vocal presence & soft limiter
            val masteredPcm = applyWarmDocumentaryMastering(rawPcm)

            val outFile = File(context.filesDir, "smotion_neural_voice_${System.currentTimeMillis()}.wav")
            writeWavFile(outFile, masteredPcm, sampleRate, channels)
            val uri = if (outFile.exists() && outFile.length() > 1024L) Uri.fromFile(outFile) else null
            DraftTtsResult(uri = uri, sentenceRangesMs = if (uri != null) sentenceRangesMs else emptyList())
        } finally {
            runCatching { engine.shutdown() }
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    private suspend fun initTtsEngine(context: Context, enginePackageName: String?): TextToSpeech? = suspendCancellableCoroutine { cont ->
        var ref: TextToSpeech? = null
        val listener = TextToSpeech.OnInitListener { status ->
            if (cont.isActive) {
                cont.resume(if (status == TextToSpeech.SUCCESS) ref else null)
            }
        }
        val tts = if (!enginePackageName.isNullOrBlank()) {
            TextToSpeech(context.applicationContext, listener, enginePackageName)
        } else {
            TextToSpeech(context.applicationContext, listener)
        }
        ref = tts
        cont.invokeOnCancellation { runCatching { tts.shutdown() } }
    }

    private suspend fun synthesizeSingleUtterance(
        engine: TextToSpeech,
        text: String,
        outFile: File,
        utteranceId: String
    ): Boolean = suspendCancellableCoroutine { cont ->
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId && cont.isActive) cont.resume(true)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId && cont.isActive) cont.resume(false)
            }
        })
        val res = engine.synthesizeToFile(text, null, outFile, utteranceId)
        if (res != TextToSpeech.SUCCESS && cont.isActive) {
            cont.resume(false)
        }
    }

    private data class WavData(val sampleRate: Int, val channels: Int, val pcm: ByteArray)

    private fun readWavPcm(file: File): WavData? {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.size < 44) return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt().coerceIn(1, 2)
        val sampleRate = bb.getInt(24).coerceIn(8000, 48000)

        // Locate "data" chunk cleanly (some Android TTS engines include extra metadata chunks)
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val tag = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(offset + 4).coerceAtLeast(0)
            if (tag == "data") {
                val start = offset + 8
                val end = min(bytes.size, start + chunkSize)
                return WavData(sampleRate, channels, bytes.copyOfRange(start, end))
            }
            offset += 8 + chunkSize + (chunkSize and 1)
        }
        return WavData(sampleRate, channels, bytes.copyOfRange(44, bytes.size))
    }

    private fun trimSilenceEdges(pcm: ByteArray): ByteArray {
        val samples = pcm.size / 2
        if (samples < 200) return pcm
        val bb = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        var first = 0
        while (first < samples && abs(bb.getShort(first * 2).toInt()) < 220) first++
        var last = samples - 1
        while (last > first && abs(bb.getShort(last * 2).toInt()) < 220) last--
        val padStart = (first - 160).coerceAtLeast(0)
        val padEnd = (last + 220).coerceAtMost(samples - 1)
        if (padEnd <= padStart) return pcm
        return pcm.copyOfRange(padStart * 2, (padEnd + 1) * 2)
    }

    private fun appendSilence(out: ByteArrayOutputStream, sampleRate: Int, channels: Int, durationMs: Int) {
        val numSamples = ((sampleRate.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(0)
        val silenceBytes = ByteArray(numSamples * channels * 2)
        out.write(silenceBytes)
    }

    private fun applyWarmDocumentaryMastering(pcm: ByteArray): ByteArray {
        // v13.2.2: Transparent studio normalization — removes tanh(warm * 1.28f) metallic saturation
        val count = pcm.size / 2
        if (count == 0) return pcm
        val inBuf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        val work = FloatArray(count)
        var lpState = 0f
        var hpState = 0f
        var prevIn = 0f
        var peak = 0.001f
        for (i in 0 until count) {
            val x = inBuf.getShort(i * 2).toFloat() / 32768f
            hpState = 0.988f * (hpState + x - prevIn)
            prevIn = x
            lpState += 0.12f * (hpState - lpState)
            val warm = hpState + lpState * 0.10f
            work[i] = warm
            val a = kotlin.math.abs(warm)
            if (a > peak) peak = a
        }
        val gain = kotlin.math.min(2.0f, 0.89f / peak)
        val out = ByteArray(pcm.size)
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            var v = work[i] * gain
            val a = kotlin.math.abs(v)
            if (a > 0.88f) {
                val excess = a - 0.88f
                val limited = 0.88f + 0.08f * (excess / (1f + excess * 4f))
                v = if (v >= 0f) limited else -limited
            }
            val s16 = (v.coerceIn(-0.96f, 0.96f) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            outBuf.putShort(i * 2, s16)
        }
        return out
    }

    private fun writeWavFile(file: File, pcm: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcm.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcm.size)
        }.array()
        FileOutputStream(file).use { fos ->
            fos.write(header)
            fos.write(pcm)
        }
    }
}
