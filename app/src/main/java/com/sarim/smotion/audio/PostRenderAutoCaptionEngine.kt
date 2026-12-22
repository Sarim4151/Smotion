package com.sarim.smotion.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import java.util.Locale
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * v15.2 Post-Render Offline AI Auto-Caption Engine.
 *
 * Uses Sherpa-ONNX [OfflineRecognizer] (bundled via sherpa-onnx-1.12.21.aar) with the official
 * English Zipformer GigaSpeech int8 transducer model to transcribe any rendered MP4's audio track
 * into accurate word-level timed captions completely offline on-device, preserving per-word
 * timestamps for viral Shorts karaoke word-by-word highlighting.
 */
object PostRenderAutoCaptionEngine {

    private const val TAG = "PostRenderASR"

    private const val MODEL_ARCHIVE_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-zipformer-gigaspeech-2023-12-12.tar.bz2"

    private const val ENCODER_FILE = "encoder-epoch-30-avg-1.int8.onnx"
    private const val DECODER_FILE = "decoder-epoch-30-avg-1.onnx"
    private const val JOINER_FILE = "joiner-epoch-30-avg-1.int8.onnx"
    private const val TOKENS_FILE = "tokens.txt"

    private const val ASR_SAMPLE_RATE = 16_000
    private const val SRC_SAMPLE_RATE = 44_100
    private const val CHUNK_SECONDS = 24

    data class TimedWord(
        val word: String,
        val startMs: Long,
        val endMs: Long
    )

    data class EditableCaptionCue(
        val id: String = UUID.randomUUID().toString(),
        val startMs: Long,
        val endMs: Long,
        val text: String,
        val words: List<TimedWord> = emptyList()
    )

    enum class PostCaptionStyle(val label: String) {
        SHORTS_YELLOW("Shorts Yellow Pop"),
        COMIC_BOLD("Comic Bold"),
        DARK_PILL("Clean Dark Pill"),
        MINIMAL_WHITE("Minimal White")
    }

    data class AutoCaptionResult(
        val cues: List<EditableCaptionCue>,
        val transcript: String,
        val engineLabel: String,
        val error: String? = null
    )

    fun modelDir(context: Context): File =
        File(context.filesDir, "smotion_asr_models/zipformer_gigaspeech_en")

    fun isModelReady(context: Context): Boolean {
        val dir = modelDir(context)
        val required = listOf(ENCODER_FILE, DECODER_FILE, JOINER_FILE, TOKENS_FILE)
        return required.all { name ->
            val f = File(dir, name)
            f.exists() && f.length() > 1024L
        }
    }

    /**
     * Keeps per-word karaoke timings synchronized when the user edits a cue's text or timing.
     */
    fun syncWordsWithEditedText(cue: EditableCaptionCue, newText: String): EditableCaptionCue {
        val tokens = newText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) {
            return cue.copy(text = newText, words = emptyList())
        }
        val syncedWords = if (cue.words.size == tokens.size) {
            cue.words.mapIndexed { idx, oldW -> oldW.copy(word = tokens[idx]) }
        } else {
            distributeWordsEvenly(tokens, cue.startMs, cue.endMs)
        }
        return cue.copy(text = newText, words = syncedWords)
    }

    fun rescaleCueWords(cue: EditableCaptionCue, newStartMs: Long, newEndMs: Long): EditableCaptionCue {
        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = newEndMs.coerceAtLeast(safeStart + 200L)
        val tokens = cue.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return cue.copy(startMs = safeStart, endMs = safeEnd, words = emptyList())
        return cue.copy(
            startMs = safeStart,
            endMs = safeEnd,
            words = distributeWordsEvenly(tokens, safeStart, safeEnd)
        )
    }

    /**
     * Sorts cues chronologically and clamps any overlapping endMs to the next cue's startMs so
     * GPU binary-search lookup and .SRT output are always strictly monotonic and deterministic.
     */
    fun normalizeCues(cues: List<EditableCaptionCue>): List<EditableCaptionCue> {
        val sorted = cues.filter { it.text.isNotBlank() }.sortedBy { it.startMs }
        if (sorted.isEmpty()) return emptyList()
        val result = ArrayList<EditableCaptionCue>(sorted.size)
        for (i in sorted.indices) {
            val cur = sorted[i]
            val minStart = if (i == 0) cur.startMs.coerceAtLeast(0L) else maxOf(cur.startMs, result[i - 1].endMs)
            val nextStart = sorted.getOrNull(i + 1)?.startMs
            val maxEnd = if (nextStart != null && nextStart > minStart + 120L) {
                minOf(cur.endMs, nextStart)
            } else {
                cur.endMs
            }
            val safeEnd = maxEnd.coerceAtLeast(minStart + 160L)
            val clampedWords = cur.words.map { w ->
                val ws = w.startMs.coerceIn(minStart, safeEnd)
                val we = w.endMs.coerceIn(ws, safeEnd)
                w.copy(startMs = ws, endMs = we)
            }
            result += cur.copy(startMs = minStart, endMs = safeEnd, words = clampedWords)
        }
        return result
    }

    fun shiftAllCues(cues: List<EditableCaptionCue>, deltaMs: Long): List<EditableCaptionCue> {
        return cues.map { cue ->
            val newStart = (cue.startMs + deltaMs).coerceAtLeast(0L)
            val newEnd = (cue.endMs + deltaMs).coerceAtLeast(newStart + 200L)
            val shiftedWords = cue.words.map { w ->
                val ws = (w.startMs + deltaMs).coerceIn(newStart, newEnd)
                val we = (w.endMs + deltaMs).coerceIn(ws, newEnd)
                w.copy(startMs = ws, endMs = we)
            }
            cue.copy(startMs = newStart, endMs = newEnd, words = shiftedWords)
        }
    }

    fun splitCue(target: EditableCaptionCue): Pair<EditableCaptionCue, EditableCaptionCue> {
        val words = target.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val midMs = ((target.startMs + target.endMs) / 2L).coerceAtLeast(target.startMs + 200L)
        val splitIdx = (words.size / 2).coerceAtLeast(1)
        val firstWords = if (words.size >= 2) words.take(splitIdx) else words
        val secondWords = if (words.size >= 2) words.drop(splitIdx) else words
        val secondEnd = target.endMs.coerceAtLeast(midMs + 300L)
        val firstCue = target.copy(
            endMs = midMs,
            text = firstWords.joinToString(" "),
            words = distributeWordsEvenly(firstWords, target.startMs, midMs)
        )
        val secondCue = EditableCaptionCue(
            startMs = midMs,
            endMs = secondEnd,
            text = secondWords.joinToString(" "),
            words = distributeWordsEvenly(secondWords, midMs, secondEnd)
        )
        return firstCue to secondCue
    }

    fun resolveActiveWordIndex(cue: EditableCaptionCue, timeMs: Long): Int {
        val words = if (cue.words.isNotEmpty()) {
            cue.words
        } else {
            val tokens = cue.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            distributeWordsEvenly(tokens, cue.startMs, cue.endMs)
        }
        if (words.isEmpty()) return -1
        for (i in words.indices) {
            if (timeMs >= words[i].startMs && timeMs <= words[i].endMs) return i
        }
        if (timeMs < words.first().startMs) return 0
        if (timeMs > words.last().endMs) return words.lastIndex
        // Between words: highlight the most recently started word
        var best = 0
        for (i in words.indices) {
            if (words[i].startMs <= timeMs) best = i else break
        }
        return best
    }

    private fun distributeWordsEvenly(tokens: List<String>, startMs: Long, endMs: Long): List<TimedWord> {
        if (tokens.isEmpty()) return emptyList()
        val total = (endMs - startMs).coerceAtLeast(200L)
        val totalChars = tokens.sumOf { it.length.coerceAtLeast(1) }.coerceAtLeast(1)
        var cursor = startMs
        return tokens.mapIndexed { idx, token ->
            val share = ((token.length.coerceAtLeast(1).toDouble() / totalChars.toDouble()) * total).toLong()
                .coerceAtLeast(80L)
            val wStart = cursor
            val wEnd = if (idx == tokens.lastIndex) endMs else (wStart + share).coerceAtMost(endMs)
            cursor = wEnd
            TimedWord(word = token, startMs = wStart, endMs = wEnd.coerceAtLeast(wStart + 60L))
        }
    }

    /**
     * Populates an immediate editable cue list from the project's existing scenes/words so the
     * Post-Render Auto-Caption Studio opens ready to edit even before running Sherpa-ONNX ASR.
     */
    fun buildInitialCuesFromScenes(scenes: List<SceneBeat>): List<EditableCaptionCue> {
        val out = mutableListOf<EditableCaptionCue>()
        var lastEndMs = 0L
        for (scene in scenes) {
            if (scene.words.isNotEmpty()) {
                val chunks = scene.words.chunked(4)
                for (chunk in chunks) {
                    val start = chunk.first().startMs.coerceAtLeast(lastEndMs)
                    val end = chunk.last().endMs.coerceAtLeast(start + 380L)
                    val text = chunk.joinToString(" ") { it.word }
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (text.isNotBlank()) {
                        val timed = chunk.map { w ->
                            TimedWord(
                                word = w.word.trim(),
                                startMs = w.startMs.coerceAtLeast(start),
                                endMs = w.endMs.coerceAtLeast(w.startMs + 80L)
                            )
                        }
                        out += EditableCaptionCue(startMs = start, endMs = end, text = text, words = timed)
                        lastEndMs = end
                    }
                }
            } else if (scene.line.isNotBlank()) {
                val words = scene.line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                val sceneStart = scene.startMs.coerceAtLeast(lastEndMs)
                val sceneEnd = scene.endMs.coerceAtLeast(sceneStart + 900L)
                val totalDur = (sceneEnd - sceneStart).coerceAtLeast(900L)
                val chunks = words.chunked(4)
                val chunkDur = (totalDur / chunks.size.coerceAtLeast(1)).coerceAtLeast(350L)
                chunks.forEachIndexed { idx, chunk ->
                    val s = sceneStart + idx * chunkDur
                    val e = (if (idx == chunks.lastIndex) sceneEnd else (s + chunkDur).coerceAtMost(sceneEnd))
                        .coerceAtLeast(s + 300L)
                    out += EditableCaptionCue(
                        startMs = s,
                        endMs = e,
                        text = chunk.joinToString(" "),
                        words = distributeWordsEvenly(chunk, s, e)
                    )
                    lastEndMs = e
                }
            }
        }
        return out
    }

    /**
     * Downloads and extracts the official Sherpa-ONNX English Zipformer GigaSpeech int8 model
     * (~70 MB) into app-private storage using Apache Commons Compress.
     */
    suspend fun ensureModelDownloaded(
        context: Context,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = modelDir(context)
        if (isModelReady(context)) {
            onProgress(1f, "Sherpa-ONNX English ASR model ready")
            return@withContext Result.success(dir)
        }
        dir.mkdirs()
        val archiveFile = File(context.cacheDir, "sherpa_zipformer_gigaspeech_en.tar.bz2")
        try {
            onProgress(0.02f, "Connecting to Sherpa-ONNX model server (~70 MB)...")
            val conn = openFollowingRedirects(MODEL_ARCHIVE_URL)
            val totalBytes = conn.contentLengthLong.coerceAtLeast(70L * 1024L * 1024L)
            var downloaded = 0L
            conn.inputStream.use { rawIn ->
                FileOutputStream(archiveFile).use { fos ->
                    val buf = ByteArray(32 * 1024)
                    var read = rawIn.read(buf)
                    while (read >= 0) {
                        if (read > 0) {
                            fos.write(buf, 0, read)
                            downloaded += read
                            val pct = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.78f)
                            val mb = downloaded / (1024.0 * 1024.0)
                            val totMb = totalBytes / (1024.0 * 1024.0)
                            onProgress(pct, String.format(Locale.US, "Downloading Sherpa-ONNX ASR: %.1f / %.1f MB", mb, totMb))
                        }
                        read = rawIn.read(buf)
                    }
                }
            }
            conn.disconnect()

            onProgress(0.80f, "Extracting Zipformer ONNX weights...")
            val neededNames = setOf(ENCODER_FILE, DECODER_FILE, JOINER_FILE, TOKENS_FILE)
            var extractedCount = 0
            archiveFile.inputStream().use { fis ->
                BZip2CompressorInputStream(BufferedInputStream(fis, 64 * 1024)).use { bzis ->
                    TarArchiveInputStream(bzis).use { tis ->
                        var entry = tis.nextEntry
                        while (entry != null) {
                            val baseName = File(entry.name).name
                            if (!entry.isDirectory && baseName in neededNames) {
                                val outFile = File(dir, baseName)
                                FileOutputStream(outFile).use { out ->
                                    tis.copyTo(out, 32 * 1024)
                                }
                                extractedCount++
                                onProgress(
                                    0.80f + 0.18f * (extractedCount / 4f),
                                    "Extracted $baseName ($extractedCount/4)"
                                )
                            }
                            entry = tis.nextEntry
                        }
                    }
                }
            }
            runCatching { archiveFile.delete() }

            if (!isModelReady(context)) {
                return@withContext Result.failure(
                    IllegalStateException("Downloaded ASR archive missing required ONNX files.")
                )
            }
            SmotionLogStore.i(TAG, "Sherpa-ONNX Zipformer English ASR model installed in ${dir.absolutePath}")
            onProgress(1f, "Sherpa-ONNX ASR model ready!")
            Result.success(dir)
        } catch (t: Throwable) {
            runCatching { archiveFile.delete() }
            SmotionLogStore.e(TAG, "Failed to download Sherpa-ONNX ASR model: ${t.message}", t)
            Result.failure(t)
        }
    }

    /**
     * Transcribes the rendered MP4's audio track with Sherpa-ONNX [OfflineRecognizer] and returns
     * tightly synced word-grouped [EditableCaptionCue] items with per-word timestamps.
     */
    suspend fun transcribeRenderedVideo(
        context: Context,
        videoUri: Uri,
        cleanVoiceoverUri: Uri? = null,
        scenes: List<SceneBeat> = emptyList(),
        voiceoverOffsetMs: Long = 0L,
        wordsPerCue: Int = 4,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): AutoCaptionResult = withContext(Dispatchers.Default) {
        val modelRes = ensureModelDownloaded(context) { p, msg ->
            onProgress(p * 0.45f, msg)
        }
        val dir = modelRes.getOrElse { err ->
            return@withContext AutoCaptionResult(
                cues = emptyList(),
                transcript = "",
                engineLabel = "Sherpa-ONNX Zipformer",
                error = "Model download failed: ${err.message}"
            )
        }

        val useCleanVoice = cleanVoiceoverUri != null
        onProgress(
            0.48f,
            if (useCleanVoice) "Extracting clean voiceover track (no BGM/SFX noise)..." else "Extracting audio track from rendered MP4..."
        )
        val durationMs = queryVideoDurationMs(context, cleanVoiceoverUri ?: videoUri).coerceIn(1_000L, 600_000L)
        val maxSamples44k = ((durationMs / 1000.0) * SRC_SAMPLE_RATE).toInt()
            .coerceIn(SRC_SAMPLE_RATE, SRC_SAMPLE_RATE * 600)
        var usedIsolatedVoice = false
        val pcm44k = (if (cleanVoiceoverUri != null) {
            AudioMixerTranscoder.decodeAudioToMono44100(
                context = context,
                uri = cleanVoiceoverUri,
                maxOutSamples = maxSamples44k,
                startOffsetMs = voiceoverOffsetMs.coerceAtLeast(0L)
            )?.also { usedIsolatedVoice = true }
        } else null) ?: AudioMixerTranscoder.decodeAudioToMono44100(
            context = context,
            uri = videoUri,
            maxOutSamples = maxSamples44k,
            startOffsetMs = 0L
        ) ?: return@withContext AutoCaptionResult(
            cues = emptyList(),
            transcript = "",
            engineLabel = "Sherpa-ONNX Zipformer",
            error = "Could not decode audio track from rendered video."
        )

        onProgress(0.56f, "Resampling audio to 16 kHz for neural ASR...")
        val pcm16k = resample44100To16000(pcm44k)
        if (pcm16k.size < 1600) {
            return@withContext AutoCaptionResult(
                cues = emptyList(),
                transcript = "",
                engineLabel = "Sherpa-ONNX Zipformer",
                error = "Rendered video audio track is too short or silent."
            )
        }

        onProgress(0.62f, "Loading Sherpa-ONNX Zipformer engine...")
        var recognizer: OfflineRecognizer? = null
        try {
            val config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    transducer = OfflineTransducerModelConfig(
                        encoder = File(dir, ENCODER_FILE).absolutePath,
                        decoder = File(dir, DECODER_FILE).absolutePath,
                        joiner = File(dir, JOINER_FILE).absolutePath
                    ),
                    tokens = File(dir, TOKENS_FILE).absolutePath,
                    numThreads = 2,
                    provider = "cpu",
                    modelType = "transducer"
                )
            )
            recognizer = OfflineRecognizer(assetManager = null, config = config)

            val chunkRanges = buildSilenceAwareChunkRanges(pcm16k, CHUNK_SECONDS * ASR_SAMPLE_RATE)
            val totalChunks = chunkRanges.size.coerceAtLeast(1)
            val allWords = mutableListOf<TimedWord>()
            val transcriptParts = mutableListOf<String>()

            for ((chunkIdx, range) in chunkRanges.withIndex()) {
                val startSample = range.first
                val endSample = range.second
                if (endSample - startSample < 800) continue

                val pct = 0.65f + 0.32f * (chunkIdx.toFloat() / totalChunks.toFloat())
                onProgress(pct, "Transcribing audio chunk ${chunkIdx + 1}/$totalChunks...")

                val slice = pcm16k.copyOfRange(startSample, endSample)
                val offsetMs = (startSample.toLong() * 1000L) / ASR_SAMPLE_RATE
                val chunkDurationMs = ((endSample - startSample).toLong() * 1000L) / ASR_SAMPLE_RATE

                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(slice, ASR_SAMPLE_RATE)
                    recognizer.decode(stream)
                    val res = recognizer.getResult(stream)
                    val text = res.text.trim()
                    if (text.isNotBlank()) {
                        transcriptParts += text
                    }
                    allWords += extractTimedWords(
                        tokens = res.tokens,
                        timestampsSec = res.timestamps,
                        fallbackText = text,
                        chunkOffsetMs = offsetMs,
                        chunkDurationMs = chunkDurationMs
                    )
                } finally {
                    runCatching { stream.release() }
                }
            }

            val introScene = if (usedIsolatedVoice) {
                scenes.firstOrNull { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
            } else null
            val introStartMs = introScene?.startMs?.coerceAtLeast(0L) ?: 0L
            val introDurMs = if (introScene != null) (introScene.endMs - introScene.startMs).coerceAtLeast(1000L) else 0L
            val timelineWords = if (usedIsolatedVoice && introDurMs > 0L) {
                allWords.map { w ->
                    val s = if (w.startMs >= introStartMs) w.startMs + introDurMs else w.startMs
                    val e = if (w.endMs >= introStartMs) w.endMs + introDurMs else w.endMs
                    w.copy(startMs = s, endMs = e.coerceAtLeast(s + 100L))
                }
            } else {
                allWords
            }
            val cues = groupWordsIntoCues(timelineWords, wordsPerCue.coerceIn(2, 7))
            val fullTranscript = transcriptParts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            SmotionLogStore.i(TAG, "Sherpa-ONNX transcribed ${allWords.size} words -> ${cues.size} caption cues")
            onProgress(1f, "Auto-caption complete (${cues.size} cues)")
            val srcLabel = if (usedIsolatedVoice) "Clean Voiceover" else "Rendered Audio"
            AutoCaptionResult(
                cues = normalizeCues(cues),
                transcript = fullTranscript,
                engineLabel = "Sherpa-ONNX Zipformer ($srcLabel)",
                error = if (cues.isEmpty()) "No speech detected in the audio track." else null
            )
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "Sherpa-ONNX ASR failed: ${t.message}", t)
            AutoCaptionResult(
                cues = emptyList(),
                transcript = "",
                engineLabel = "Sherpa-ONNX Zipformer",
                error = "Auto-caption error: ${t.message}"
            )
        } finally {
            runCatching { recognizer?.release() }
        }
    }

    private fun extractTimedWords(
        tokens: Array<String>,
        timestampsSec: FloatArray,
        fallbackText: String,
        chunkOffsetMs: Long,
        chunkDurationMs: Long
    ): List<TimedWord> {
        if (tokens.isEmpty() || timestampsSec.isEmpty()) {
            val words = fallbackText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return emptyList()
            val step = (chunkDurationMs / words.size).coerceAtLeast(180L)
            return words.mapIndexed { i, w ->
                val s = chunkOffsetMs + i * step
                TimedWord(w, s, (s + step).coerceAtMost(chunkOffsetMs + chunkDurationMs))
            }
        }

        val count = minOf(tokens.size, timestampsSec.size)
        val merged = mutableListOf<TimedWord>()
        val curText = StringBuilder()
        var curStartMs = -1L
        var curLastMs = -1L

        fun flushWord(nextStartMs: Long?) {
            val cleaned = curText.toString().trim()
            if (cleaned.isNotEmpty() && curStartMs >= 0L) {
                val naturalEnd = (curLastMs + 240L).coerceAtLeast(curStartMs + 160L)
                val endMs = if (nextStartMs != null && nextStartMs > curStartMs) {
                    minOf(naturalEnd, nextStartMs)
                } else {
                    naturalEnd.coerceAtMost(chunkOffsetMs + chunkDurationMs)
                }
                merged += TimedWord(
                    word = formatWordCasing(cleaned),
                    startMs = curStartMs,
                    endMs = endMs.coerceAtLeast(curStartMs + 120L)
                )
            }
            curText.setLength(0)
            curStartMs = -1L
            curLastMs = -1L
        }

        for (i in 0 until count) {
            val rawTok = tokens[i]
            if (rawTok.isEmpty()) continue
            val tsMs = chunkOffsetMs + (timestampsSec[i] * 1000f).toLong().coerceAtLeast(0L)
            val rawStartsNewWord = rawTok.startsWith(" ") || rawTok.startsWith("\u2581")
            val piece = rawTok.replace("\u2581", "").trim()
            if (piece.isEmpty()) continue
            val isAttachedSuffix = piece.startsWith("'") || piece.startsWith("\u2019") || piece.startsWith("-") ||
                piece == "," || piece == "." || piece == "?" || piece == "!"
            val startsNewWord = rawStartsNewWord && !isAttachedSuffix

            if (startsNewWord && curText.isNotEmpty()) {
                flushWord(tsMs)
            }
            if (curStartMs < 0L) {
                curStartMs = tsMs
            }
            curLastMs = tsMs
            curText.append(piece)
        }
        flushWord(null)
        return merged
    }

    private fun groupWordsIntoCues(words: List<TimedWord>, maxWords: Int): List<EditableCaptionCue> {
        if (words.isEmpty()) return emptyList()
        val cues = mutableListOf<EditableCaptionCue>()
        val bucket = mutableListOf<TimedWord>()

        fun emitBucket() {
            if (bucket.isEmpty()) return
            val start = bucket.first().startMs
            val end = bucket.last().endMs.coerceAtLeast(start + 320L)
            val text = bucket.joinToString(" ") { it.word }
                .replace(Regex("\\s+"), " ")
                .trim()
            if (text.isNotBlank()) {
                val safeStart = cues.lastOrNull()?.endMs?.let { maxOf(start, it) } ?: start
                val safeEnd = end.coerceAtLeast(safeStart + 280L)
                val prevGap = cues.lastOrNull()?.let { safeStart - it.endMs } ?: Long.MAX_VALUE
                val shouldCapFirst = cues.isEmpty() || prevGap >= 650L
                val clampedWords = bucket.mapIndexed { idx, w ->
                    val displayW = if (idx == 0 && shouldCapFirst) {
                        w.word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.uppercase() else ch.toString() }
                    } else {
                        w.word
                    }
                    w.copy(
                        word = displayW,
                        startMs = w.startMs.coerceIn(safeStart, safeEnd),
                        endMs = w.endMs.coerceIn(w.startMs.coerceIn(safeStart, safeEnd), safeEnd)
                    )
                }
                val finalCueText = clampedWords.joinToString(" ") { it.word }
                cues += EditableCaptionCue(
                    startMs = safeStart,
                    endMs = safeEnd,
                    text = finalCueText,
                    words = clampedWords
                )
            }
            bucket.clear()
        }

        for (w in words) {
            if (bucket.isNotEmpty()) {
                val gap = w.startMs - bucket.last().endMs
                val span = w.endMs - bucket.first().startMs
                val prevEndedSentence = bucket.last().word.endsWith(".") ||
                    bucket.last().word.endsWith("?") ||
                    bucket.last().word.endsWith("!")
                if (bucket.size >= maxWords || gap > 550L || span > 2_500L || prevEndedSentence) {
                    emitBucket()
                }
            }
            bucket += w
        }
        emitBucket()
        return cues
    }

    private val PRESERVED_ACRONYMS = setOf(
        "AI", "USA", "UK", "US", "UN", "EU", "NASA", "FBI", "CIA", "NSA",
        "CEO", "CTO", "CFO", "GPU", "CPU", "DNA", "RNA", "UFO", "DC", "MCU",
        "TV", "VR", "AR", "XR", "IQ", "GTA", "FPS", "OK", "NYC", "LA",
        "WW1", "WW2", "USSR", "NATO", "FIFA", "NBA", "NFL", "UFC", "WWE", "API"
    )

    private fun formatWordCasing(raw: String): String {
        val lettersOnly = raw.filter { it.isLetterOrDigit() }
        if (lettersOnly.uppercase(Locale.US) in PRESERVED_ACRONYMS) {
            return raw.uppercase(Locale.US)
        }
        val alphaOnly = raw.filter { it.isLetter() }
        if (alphaOnly.length >= 2 && alphaOnly.all { it.isUpperCase() }) {
            val lower = raw.lowercase(Locale.US)
            return if (lower == "i" || lower.startsWith("i'")) {
                lower.replaceFirstChar { it.uppercase(Locale.US) }
            } else {
                lower
            }
        }
        return raw
    }

    /**
     * Splits 16 kHz mono PCM into ~targetChunkSamples slices, snapping each internal cut point to the
     * quietest 80 ms energy valley within ±2.5 s so spoken words are never sliced in half across chunks.
     */
    private fun buildSilenceAwareChunkRanges(pcm: FloatArray, targetChunkSamples: Int): List<Pair<Int, Int>> {
        if (pcm.isEmpty()) return emptyList()
        if (pcm.size <= targetChunkSamples + ASR_SAMPLE_RATE * 3) {
            return listOf(0 to pcm.size)
        }
        val ranges = mutableListOf<Pair<Int, Int>>()
        var cursor = 0
        val searchRadius = (ASR_SAMPLE_RATE * 2.5f).toInt()
        val windowSamples = (ASR_SAMPLE_RATE * 0.08f).toInt().coerceAtLeast(320)
        val stepSamples = (ASR_SAMPLE_RATE * 0.04f).toInt().coerceAtLeast(160)

        while (cursor < pcm.size) {
            val remaining = pcm.size - cursor
            if (remaining <= targetChunkSamples + ASR_SAMPLE_RATE * 3) {
                ranges += cursor to pcm.size
                break
            }
            val idealCut = cursor + targetChunkSamples
            val minCut = (idealCut - searchRadius).coerceAtLeast(cursor + ASR_SAMPLE_RATE * 6)
            val maxCut = (idealCut + searchRadius).coerceAtMost(pcm.size - ASR_SAMPLE_RATE * 2)
            var bestCut = idealCut.coerceIn(minCut, maxCut)
            var bestEnergy = Double.MAX_VALUE
            var pos = minCut
            while (pos + windowSamples <= maxCut) {
                var sumSq = 0.0
                for (k in pos until pos + windowSamples) {
                    val v = pcm[k].toDouble()
                    sumSq += v * v
                }
                if (sumSq < bestEnergy) {
                    bestEnergy = sumSq
                    bestCut = pos + windowSamples / 2
                }
                pos += stepSamples
            }
            ranges += cursor to bestCut
            cursor = bestCut
        }
        return ranges
    }

    private fun resample44100To16000(input: FloatArray): FloatArray {
        val ratio = SRC_SAMPLE_RATE.toDouble() / ASR_SAMPLE_RATE.toDouble()
        val outLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }

    private fun queryVideoDurationMs(context: Context, uri: Uri): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 60_000L
        } catch (_: Throwable) {
            60_000L
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun openFollowingRedirects(urlStr: String, maxRedirects: Int = 5): HttpURLConnection {
        var current = urlStr
        repeat(maxRedirects) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 30_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "Smotion-Android/15.2")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without Location header")
                current = loc
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IllegalStateException("HTTP $code downloading ASR model")
            }
        }
        throw IllegalStateException("Too many redirects downloading ASR model")
    }

    fun buildSrtFromCues(cues: List<EditableCaptionCue>): String {
        val sb = StringBuilder()
        var idx = 1
        for (cue in normalizeCues(cues)) {
            val txt = cue.text.replace(Regex("\\s+"), " ").trim()
            if (txt.isBlank()) continue
            sb.appendLine(idx++)
            sb.appendLine("${formatSrtTime(cue.startMs)} --> ${formatSrtTime(cue.endMs)}")
            sb.appendLine(txt)
            sb.appendLine()
        }
        return sb.toString().trim() + "\n"
    }

    fun saveCuesSrtToDownloads(
        context: Context,
        projectTitle: String,
        cues: List<EditableCaptionCue>
    ): String? {
        val srtText = buildSrtFromCues(cues)
        val safeTitle = projectTitle.trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(36)
            .ifBlank { "Smotion_Video" }
        val fileName = "${safeTitle}_edited_captions.srt"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Smotion")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(srtText.toByteArray(Charsets.UTF_8))
                }
                "Downloads/Smotion/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Smotion"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                outFile.writeText(srtText, Charsets.UTF_8)
                outFile.absolutePath
            }
        }.getOrNull()
    }

    fun formatTimeShort(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val secs = clamped / 1000L
        val tenths = (clamped % 1000L) / 100L
        val mins = secs / 60L
        val remSecs = secs % 60L
        return String.format(Locale.US, "%d:%02d.%d", mins, remSecs, tenths)
    }

    private fun formatSrtTime(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val mins = (clamped % 3_600_000L) / 60_000L
        val secs = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }

    data class VoiceoverWordSyncResult(
        val scenes: List<SceneBeat>,
        val matchedWordCount: Int,
        val totalWordCount: Int,
        val asrWordCount: Int,
        val error: String? = null
    )

    /**
     * v16.2.0 True Neural Spoken-Word Aligner:
     * Uses the bundled offline Sherpa-ONNX Zipformer int8 ASR model to actually LISTEN to the
     * voiceover track, detect the exact millisecond every word is spoken, and lock every
     * SceneBeat's `words` (and sentence boundaries) onto real spoken audio timestamps!
     */
    suspend fun alignScenesToVoiceoverWithAsr(
        context: Context,
        voiceoverUri: Uri,
        scenes: List<SceneBeat>,
        voiceoverOffsetMs: Long = 0L,
        allowModelDownload: Boolean = true,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): VoiceoverWordSyncResult = withContext(Dispatchers.Default) {
        if (scenes.isEmpty()) {
            return@withContext VoiceoverWordSyncResult(scenes, 0, 0, 0, "No scenes to sync.")
        }
        if (!allowModelDownload && !isModelReady(context)) {
            return@withContext VoiceoverWordSyncResult(scenes, 0, 0, 0, "Offline ASR model not downloaded yet.")
        }
        val res = transcribeRenderedVideo(
            context = context,
            videoUri = voiceoverUri,
            cleanVoiceoverUri = voiceoverUri,
            scenes = scenes,
            voiceoverOffsetMs = voiceoverOffsetMs,
            wordsPerCue = 5,
            onProgress = onProgress
        )
        if (res.error != null) {
            return@withContext VoiceoverWordSyncResult(scenes, 0, 0, 0, res.error)
        }
        val asrWords = res.cues.flatMap { it.words }.sortedBy { it.startMs }
        if (asrWords.isEmpty()) {
            return@withContext VoiceoverWordSyncResult(scenes, 0, 0, 0, "No spoken words detected in voiceover.")
        }

        fun normWord(raw: String): String =
            raw.lowercase(Locale.US).replace(Regex("""[^a-z0-9]"""), "")

        fun wordsMatch(a: String, b: String): Boolean {
            if (a.isEmpty() || b.isEmpty()) return false
            if (a == b) return true
            if (a.length >= 4 && b.length >= 4 && (a.startsWith(b) || b.startsWith(a))) return true
            if (a.length >= 5 && b.length >= 5 && a.take(4) == b.take(4)) return true
            return false
        }

        var asrCursor = 0
        var totalWords = 0
        var matchedWords = 0

        val syncedScenes = scenes.map { sc ->
            if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) return@map sc
            val rawTokens = sc.line.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
            if (rawTokens.isEmpty()) return@map sc
            totalWords += rawTokens.size

            val matched = arrayOfNulls<TimedWord>(rawTokens.size)
            val lookAheadLimit = (asrWords.size - asrCursor).coerceAtMost(rawTokens.size * 3 + 14)

            for (wIdx in rawTokens.indices) {
                val target = normWord(rawTokens[wIdx])
                if (target.isEmpty()) continue
                // Search forward monotonically in a local window around asrCursor
                val maxSearch = (asrCursor + 12).coerceAtMost(asrWords.size)
                var foundAt = -1
                for (aIdx in asrCursor until maxSearch) {
                    if (wordsMatch(target, normWord(asrWords[aIdx].word))) {
                        foundAt = aIdx
                        break
                    }
                }
                // Fallback slightly wider search only for longer content words (len >= 5)
                if (foundAt < 0 && target.length >= 5) {
                    val wideEnd = (asrCursor + lookAheadLimit).coerceAtMost(asrWords.size)
                    for (aIdx in asrCursor until wideEnd) {
                        if (wordsMatch(target, normWord(asrWords[aIdx].word))) {
                            foundAt = aIdx
                            break
                        }
                    }
                }
                if (foundAt >= 0) {
                    matched[wIdx] = asrWords[foundAt]
                    asrCursor = foundAt + 1
                    matchedWords++
                }
            }

            // Interpolate any un-matched filler words strictly between nearest ASR-anchored neighbors
            val firstAnchorIdx = matched.indexOfFirst { it != null }
            val lastAnchorIdx = matched.indexOfLast { it != null }
            if (firstAnchorIdx < 0) {
                // No ASR hit in this scene — preserve existing words
                return@map sc
            }

            val sceneStartRef = minOf(sc.startMs, matched[firstAnchorIdx]!!.startMs)
            val sceneEndRef = maxOf(sc.endMs, matched[lastAnchorIdx]!!.endMs)
            val newWords = rawTokens.mapIndexed { wIdx, tok ->
                val direct = matched[wIdx]
                if (direct != null) {
                    CaptionWord(
                        word = tok,
                        startMs = direct.startMs,
                        endMs = direct.endMs.coerceAtLeast(direct.startMs + 80L)
                    )
                } else {
                    val prevIdx = (wIdx - 1 downTo 0).firstOrNull { matched[it] != null }
                    val nextIdx = (wIdx + 1 until rawTokens.size).firstOrNull { matched[it] != null }
                    val spanStart = if (prevIdx != null) matched[prevIdx]!!.endMs else sceneStartRef
                    val spanEnd = if (nextIdx != null) matched[nextIdx]!!.startMs else sceneEndRef
                    val steps = ((nextIdx ?: rawTokens.size) - (prevIdx ?: -1)).coerceAtLeast(1)
                    val step = (wIdx - (prevIdx ?: -1)).coerceIn(0, steps)
                    val safeSpan = (spanEnd - spanStart).coerceAtLeast(steps * 70L)
                    val estStart = spanStart + (safeSpan * (step - 1).coerceAtLeast(0)) / steps
                    val estEnd = (spanStart + (safeSpan * step) / steps).coerceAtLeast(estStart + 80L)
                    CaptionWord(word = tok, startMs = estStart, endMs = estEnd)
                }
            }

            // Keep scene boundaries comfortably enclosing the real ASR-aligned words
            val firstWordStart = newWords.first().startMs
            val lastWordEnd = newWords.last().endMs
            val updatedStart = minOf(sc.startMs, firstWordStart).coerceAtLeast(0L)
            val updatedEnd = maxOf(sc.endMs, lastWordEnd + 180L).coerceAtLeast(updatedStart + 500L)
            sc.copy(
                startMs = updatedStart,
                endMs = updatedEnd,
                words = newWords
            )
        }

        // Enforce monotonic non-overlapping scene boundaries while preserving real ASR word timestamps
        val continuousScenes = syncedScenes.mapIndexed { idx, sc ->
            if (idx == 0) sc
            else {
                val prevEnd = syncedScenes[idx - 1].endMs
                val firstW = sc.words.firstOrNull()?.startMs
                val cleanStart = if (firstW != null && firstW >= prevEnd - 80L) {
                    firstW.coerceAtLeast(prevEnd)
                } else {
                    maxOf(sc.startMs, prevEnd)
                }
                val cleanEnd = maxOf(sc.endMs, cleanStart + 500L)
                sc.copy(startMs = cleanStart, endMs = cleanEnd)
            }
        }

        SmotionLogStore.i(TAG, "v16.2.0 Neural Word-Sync: matched $matchedWords/$totalWords script words across ${asrWords.size} ASR words")
        VoiceoverWordSyncResult(
            scenes = continuousScenes,
            matchedWordCount = matchedWords,
            totalWordCount = totalWords,
            asrWordCount = asrWords.size,
            error = null
        )
    }

}
