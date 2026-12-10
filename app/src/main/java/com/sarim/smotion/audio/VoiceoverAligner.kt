package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.LlmPlanPayload
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object VoiceoverAligner {

    suspend fun alignScenesToVoiceover(
        context: Context,
        plan: LlmPlanPayload,
        audioUri: Uri?,
        exactSentenceRangesMs: List<Triple<Long, Long, Long>> = emptyList()
    ): List<SceneBeat> = withContext(Dispatchers.Default) {
        if (plan.scenes.isEmpty()) return@withContext emptyList()

        val totalDurationMs = if (audioUri != null) {
            readAudioDurationMs(context, audioUri) ?: estimateDurationMs(plan)
        } else {
            estimateDurationMs(plan)
        }

        val pauseTimestampsMs = if (audioUri != null) {
            detectSpeechPausesMs(context, audioUri, totalDurationMs)
        } else {
            emptyList()
        }

        val weights = plan.scenes.map { scene ->
            scene.line.split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .sumOf { spokenWeight(it) }
                .toInt()
                .coerceAtLeast(10)
        }
        val totalWeight = weights.sum().toDouble().coerceAtLeast(1.0)

        val boundaries = mutableListOf<Long>()
        boundaries.add(0L)
        var cumulative = 0.0
        for (i in 0 until plan.scenes.size - 1) {
            cumulative += weights[i]
            val targetMs = ((cumulative / totalWeight) * totalDurationMs).toLong()
            val snappedMs = snapToNearestPause(targetMs, pauseTimestampsMs, windowMs = 900L)
            val prev = boundaries.last()
            val minAllowed = prev + 600L
            val maxAllowed = (totalDurationMs - (plan.scenes.size - 1 - i) * 600L).coerceAtLeast(minAllowed)
            boundaries.add(snappedMs.coerceIn(minAllowed, maxAllowed))
        }
        boundaries.add(totalDurationMs)

        val useExactRanges = exactSentenceRangesMs.size == plan.scenes.size
        plan.scenes.mapIndexed { idx, scene ->
            val startMs = if (useExactRanges) exactSentenceRangesMs[idx].first else boundaries[idx]
            val spokenEndMs = if (useExactRanges) exactSentenceRangesMs[idx].second else boundaries[idx + 1]
            val endMs = if (useExactRanges) exactSentenceRangesMs[idx].third else boundaries[idx + 1]
            val words = buildWordTimings(scene.line, startMs, spokenEndMs)
            val assetReqs = scene.assets.mapIndexed { aIdx, a ->
                val role = AssetRole.fromKey(a.role)
                AssetRequirement(
                    assetId = "scene_${scene.id}_layer_$aIdx",
                    sceneId = scene.id,
                    role = role,
                    promptToUser = a.promptToUser,
                    mediaHint = a.mediaHint.ifBlank {
                        if (role == AssetRole.BACKGROUND) "photo or video clip" else "image / GIF / clip"
                    }
                )
            }
            SceneBeat(
                id = scene.id,
                line = scene.line,
                headline = scene.headline,
                surroundings = scene.surroundings,
                techniqueNote = scene.techniqueNote,
                animation = MotionPreset.fromKey(scene.animation),
                graphicOverlay = VoxGraphicOverlay.fromKey(scene.graphicOverlay),
                graphicCalloutText = scene.graphicCalloutText,
                sourceCitation = scene.sourceCitation,
                sfxCue = SceneSfxCue.fromKey(scene.sfxCue),
                boardSurface = BoardSurface.fromKey(scene.boardSurface),
                boardLines = scene.boardLines,
                scienceDiagram = ScienceDiagramType.fromKey(scene.scienceDiagram),
                storyAct = StoryAct.fromKey(scene.storyAct),
                showActBumper = false,
                startMs = startMs,
                endMs = endMs,
                words = words,
                assets = assetReqs,
                particlePreset = SceneParticlePreset.fromKey(scene.particlePreset),
                vfxPreset = SceneVfxPreset.fromKey(scene.vfxPreset),
                transitionType = SceneTransitionType.fromKey(scene.transitionType),
                cameraMotion = CameraMotionPreset.fromKey(scene.cameraMotion),
                chartDataSpec = scene.chartDataSpec,
                chapterTitle = scene.chapterTitle,
                guidedComicPanelPan = scene.guidedComicPanelPan
            )
        }
    }

    /**
     * Estimates spoken duration weight for a word, expanding numbers & years
     * (e.g., "115" -> "one hundred fifteen", "1587" -> "fifteen eighty seven")
     * so captions never race ahead of spoken digits.
     */
    private fun spokenWeight(word: String): Double {
        val clean = word.trim().trimEnd('.', ',', ';', ':', '!', '?', '"', '\'', ')').trimStart('(', '"', '\'')
        val digitsOnly = clean.replace(",", "").replace("$", "").replace("€", "").replace("£", "").replace("₹", "").replace("%", "")
        val numVal = digitsOnly.toLongOrNull()
        val base = when {
            numVal != null && numVal in 1000L..2099L -> 15.5 // "fifteen eighty seven"
            numVal != null && numVal >= 100L -> 13.5 // "one hundred fifteen"
            numVal != null && numVal >= 20L -> 8.5 // "twenty five"
            numVal != null -> 5.5
            else -> max(2.8, clean.length.toDouble())
        }
        val punctPause = when {
            word.endsWith(".") || word.endsWith("?") || word.endsWith("!") -> 4.2
            word.endsWith(",") || word.endsWith(";") || word.endsWith(":") || word.endsWith("—") -> 2.8
            else -> 0.0
        }
        return base + punctPause
    }

    fun buildWordTimings(line: String, startMs: Long, endMs: Long): List<CaptionWord> {
        val tokens = line.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val onsetLeadMs = minOf(65L, ((endMs - startMs) / 14L).coerceAtLeast(0L))
        val effectiveStart = startMs + onsetLeadMs
        val span = (endMs - effectiveStart).coerceAtLeast(300L)
        val wordWeights = tokens.map { spokenWeight(it) }
        val totalWeight = wordWeights.sum().coerceAtLeast(1.0)
        var cursor = effectiveStart
        return tokens.mapIndexed { index, word ->
            val weight = wordWeights[index] / totalWeight
            val wordEnd = if (index == tokens.lastIndex) {
                endMs
            } else {
                (cursor + (span * weight).toLong()).coerceAtMost(endMs)
            }
            val item = CaptionWord(
                word = word,
                startMs = if (index == 0) startMs else cursor,
                endMs = max(cursor + 80L, wordEnd)
            )
            cursor = wordEnd
            item
        }
    }

    fun readAudioDurationMs(context: Context, uri: Uri): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            raw?.toLongOrNull()?.takeIf { it > 0L }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun estimateDurationMs(plan: LlmPlanPayload): Long {
        val totalWords = plan.scenes.sumOf { it.line.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
        return max(3000L, totalWords * 400L)
    }

    private fun snapToNearestPause(targetMs: Long, pauses: List<Long>, windowMs: Long): Long {
        if (pauses.isEmpty()) return targetMs
        var best = targetMs
        var bestDist = windowMs + 1
        for (p in pauses) {
            val d = abs(p - targetMs)
            if (d < bestDist) {
                bestDist = d
                best = p
            }
        }
        return best
    }

    private fun detectSpeechPausesMs(
        context: Context,
        uri: Uri,
        totalDurationMs: Long
    ): List<Long> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    format = f
                    break
                }
            }
            if (audioTrack < 0 || format == null) return emptyList()
            extractor.selectTrack(audioTrack)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return emptyList()
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bucketCount = ((totalDurationMs / 100L) + 1L).toInt().coerceIn(1, 6000)
            val bucketEnergySum = DoubleArray(bucketCount)
            val bucketSamples = IntArray(bucketCount)

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var totalDecodedFrames = 0L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)
                        if (buf != null) {
                            val size = extractor.readSampleData(buf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val shorts = ShortArray(shortBuf.remaining())
                        shortBuf.get(shorts)
                        val frames = shorts.size / max(1, channels)
                        val bucketIdx = (((totalDecodedFrames * 1000L) / max(1, sampleRate)) / 100L)
                            .toInt()
                            .coerceIn(0, bucketCount - 1)
                        var sumSq = 0.0
                        for (s in shorts) {
                            val n = s / 32768.0
                            sumSq += n * n
                        }
                        bucketEnergySum[bucketIdx] += sumSq
                        bucketSamples[bucketIdx] += shorts.size
                        totalDecodedFrames += frames
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            val rms = DoubleArray(bucketCount) { i ->
                if (bucketSamples[i] > 0) sqrt(bucketEnergySum[i] / bucketSamples[i]) else 0.0
            }
            val avgRms = rms.average().coerceAtLeast(0.01)
            val silenceThreshold = avgRms * 0.35

            val pauses = mutableListOf<Long>()
            var runStart = -1
            for (i in rms.indices) {
                if (rms[i] < silenceThreshold) {
                    if (runStart == -1) runStart = i
                } else if (runStart != -1) {
                    val runLen = i - runStart
                    if (runLen >= 2) {
                        pauses.add((runStart + runLen / 2) * 100L)
                    }
                    runStart = -1
                }
            }
            pauses
        } catch (_: Throwable) {
            emptyList()
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Throwable) {
            }
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * v9.0 Precision Audio-Burst Word Alignment:
     * Snaps caption word timestamps to actual active-speech bins in the voiceover envelope
     * so imported ElevenLabs/Sherpa/external MP3s never drift across breath pauses.
     */
    fun refineWordTimingsWithSpeechEnvelope(
        scenes: List<SceneBeat>,
        envelope: List<Float>,
        binMs: Int = 100
    ): List<SceneBeat> {
        if (envelope.isEmpty() || binMs <= 0) return scenes
        return scenes.map { scene ->
            if (scene.words.isEmpty()) return@map scene
            val startBin = (scene.startMs / binMs).toInt().coerceIn(0, envelope.lastIndex)
            val endBin = (scene.endMs / binMs).toInt().coerceIn(startBin, envelope.lastIndex)
            val activeBins = (startBin..endBin).filter { envelope[it] > 0.14f }
            if (activeBins.size < 2) return@map scene
            val totalChars = scene.words.sumOf { it.word.length.coerceAtLeast(1) }.coerceAtLeast(1)
            var cursor = 0
            val refined = scene.words.map { word ->
                val weight = word.word.length.coerceAtLeast(1)
                val binStartIdx = ((cursor.toFloat() / totalChars) * activeBins.size).toInt()
                    .coerceIn(0, activeBins.lastIndex)
                cursor += weight
                val binEndIdx = ((cursor.toFloat() / totalChars) * activeBins.size).toInt()
                    .coerceIn(binStartIdx, activeBins.lastIndex)
                val wStart = (activeBins[binStartIdx].toLong() * binMs).coerceIn(scene.startMs, scene.endMs)
                val wEnd = ((activeBins[binEndIdx].toLong() + 1L) * binMs).coerceIn(wStart + 90L, scene.endMs)
                word.copy(startMs = wStart, endMs = wEnd)
            }
            scene.copy(words = refined)
        }
    }

}
