package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.sarim.smotion.ai.VoxDirectorPlaybook
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.LlmPlanPayload
import com.sarim.smotion.model.LlmScenePayload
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

    data class SpeechPause(val centerMs: Long, val durationMs: Long)
    data class SpeechProfile(
        val pauses: List<SpeechPause>,
        val firstSpeechMs: Long,
        val lastSpeechMs: Long
    )

    /**
     * v10.43 Auto-Split Overly Long Scenes:
     * Prevents any single scene from stretching 15-20s by splitting multi-sentence scenes (> 22 words)
     * cleanly at their middle sentence boundary before audio alignment.
     */
    fun splitOversizedPlanScenes(scenes: List<LlmScenePayload>): List<LlmScenePayload> {
        val out = mutableListOf<LlmScenePayload>()
        for (scene in scenes) {
            val words = scene.line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.size <= 22) {
                out += scene
                continue
            }
            val sentences = scene.line.trim()
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (sentences.size < 2) {
                out += scene
                continue
            }
            // Split sentences into two balanced halves by word count
            val halfWords = words.size / 2
            var acc = 0
            var splitIdx = 1
            for (i in 0 until sentences.lastIndex) {
                acc += sentences[i].split(Regex("\\s+")).count { it.isNotBlank() }
                splitIdx = i + 1
                if (acc >= halfWords) break
            }
            val part1 = sentences.take(splitIdx).joinToString(" ")
            val part2 = sentences.drop(splitIdx).joinToString(" ")
            if (part1.isBlank() || part2.isBlank()) {
                out += scene
            } else {
                out += scene.copy(line = part1)
                out += scene.copy(
                    headline = scene.headline,
                    line = part2
                )
            }
        }
        return out.mapIndexed { i, sc -> sc.copy(id = i + 1) }
    }

    /**
     * v10.43 Progressive Drift-Free Pause Alignment:
     * After each scene cut snaps to a real silence valley (weighted by closeness + pause length),
     * remaining scenes re-anchor across the remaining active speech window so drift never compounds.
     */
    fun computeProgressivePauseBoundaries(
        weights: List<Double>,
        pauses: List<SpeechPause>,
        startAnchorMs: Long,
        endAnchorMs: Long,
        totalDurationMs: Long
    ): List<Long> {
        if (weights.isEmpty()) return listOf(0L, totalDurationMs)
        val n = weights.size
        val boundaries = mutableListOf<Long>()
        boundaries.add(0L)
        val effectiveEnd = endAnchorMs.coerceIn((startAnchorMs + n * 550L).coerceAtMost(totalDurationMs), totalDurationMs)
        val minSceneFloorMs = ((effectiveEnd - startAnchorMs).coerceAtLeast(550L) / n.coerceAtLeast(1))
            .coerceIn(750L, 1800L)
        var currentAnchorMs = startAnchorMs.coerceIn(0L, effectiveEnd)
        var remainingWeight = weights.sum().coerceAtLeast(1.0)

        for (i in 0 until n - 1) {
            val w = weights[i].coerceAtLeast(1.0)
            val frac = (w / remainingWeight).coerceIn(0.0, 1.0)
            val remainingAudioMs = (effectiveEnd - currentAnchorMs).coerceAtLeast(minSceneFloorMs)
            val targetMs = currentAnchorMs + (remainingAudioMs * frac).toLong()
            val windowMs = (remainingAudioMs * frac * 0.45).toLong().coerceIn(900L, 2200L)
            val snappedMs = snapToBestPause(targetMs, pauses, windowMs)

            val prev = boundaries.last()
            val minAllowed = prev + minSceneFloorMs
            val maxAllowed = (effectiveEnd - (n - 1 - i) * minSceneFloorMs).coerceAtLeast(minAllowed)
            val chosen = snappedMs.coerceIn(minAllowed, maxAllowed)
            boundaries.add(chosen)

            currentAnchorMs = chosen
            remainingWeight = (remainingWeight - w).coerceAtLeast(1.0)
        }
        boundaries.add(totalDurationMs)
        return boundaries
    }

    private fun snapToBestPause(targetMs: Long, pauses: List<SpeechPause>, windowMs: Long): Long {
        if (pauses.isEmpty()) return targetMs
        var bestMs = targetMs
        var bestScore = Double.NEGATIVE_INFINITY
        for (p in pauses) {
            val dist = abs(p.centerMs - targetMs)
            if (dist <= windowMs) {
                val closeness = 1.0 - (dist.toDouble() / windowMs.toDouble())
                val durBonus = (p.durationMs.coerceAtMost(900L) / 900.0) * 0.45
                val score = closeness + durBonus
                if (score > bestScore) {
                    bestScore = score
                    bestMs = p.centerMs
                }
            }
        }
        return bestMs
    }

    suspend fun alignScenesToVoiceover(
        context: Context,
        plan: LlmPlanPayload,
        audioUri: Uri?,
        exactSentenceRangesMs: List<Triple<Long, Long, Long>> = emptyList()
    ): List<SceneBeat> = withContext(Dispatchers.Default) {
        if (plan.scenes.isEmpty()) return@withContext emptyList()

        val provisionalDurationMs = if (audioUri != null) {
            readAudioDurationMs(context, audioUri) ?: estimateDurationMs(plan)
        } else {
            estimateDurationMs(plan)
        }
        val exactRangesCoverVoice = exactSentenceRangesMs.size == plan.scenes.size &&
            exactSentenceRangesMs.isNotEmpty() &&
            exactSentenceRangesMs.last().third >= (provisionalDurationMs * 0.80).toLong()
        val useExactRanges = exactRangesCoverVoice
        val balancedScenes = if (useExactRanges) plan.scenes else splitOversizedPlanScenes(plan.scenes)
        val effectivePlan = plan.copy(scenes = balancedScenes)

        val totalDurationMs = if (audioUri != null) {
            readAudioDurationMs(context, audioUri) ?: estimateDurationMs(effectivePlan)
        } else {
            estimateDurationMs(effectivePlan)
        }

        val profile = if (audioUri != null) {
            detectSpeechProfile(context, audioUri, totalDurationMs)
        } else {
            SpeechProfile(emptyList(), 0L, totalDurationMs)
        }

        val weights = balancedScenes.map { scene ->
            scene.line.split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .sumOf { spokenWeight(it) }
                .coerceAtLeast(10.0)
        }

        val boundaries = computeProgressivePauseBoundaries(
            weights = weights,
            pauses = profile.pauses,
            startAnchorMs = profile.firstSpeechMs,
            endAnchorMs = profile.lastSpeechMs,
            totalDurationMs = totalDurationMs
        )

        val wholeDomain = com.sarim.smotion.ai.ScriptSemanticDirector.analyzeWholeScript(
            effectivePlan.scenes.joinToString(" ") { it.line }
        ).domain
        val isComicScript = wholeDomain == com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO

        balancedScenes.mapIndexed { idx, scene ->
            val rawStartMs = if (useExactRanges) exactSentenceRangesMs[idx].first else boundaries[idx]
            val rawSpokenEndMs = if (useExactRanges) exactSentenceRangesMs[idx].second else boundaries[idx + 1]
            val rawEndMs = if (useExactRanges) exactSentenceRangesMs[idx].third else boundaries[idx + 1]
            val startMs = rawStartMs.coerceAtLeast(0L)
            val endMs = if (idx == balancedScenes.lastIndex) {
                maxOf(rawEndMs, totalDurationMs).coerceAtLeast(startMs + 500L)
            } else {
                rawEndMs.coerceAtLeast(startMs + 500L)
            }
            val spokenEndMs = rawSpokenEndMs.coerceIn(startMs + 250L, endMs)
            val words = buildWordTimings(scene.line, startMs, spokenEndMs)
            var mainOrder = 0
            var propOrder = 0
            val assetReqs = scene.assets.mapIndexed { aIdx, a ->
                val role = AssetRole.fromKey(a.role)
                val enterMs = when (role) {
                    AssetRole.MAIN_SUBJECT -> {
                        val d = if (mainOrder == 0) 0L else (220L * mainOrder).coerceAtMost(660L)
                        mainOrder++
                        d
                    }
                    AssetRole.PROP_OVERLAY -> {
                        val d = (170L + 160L * propOrder).coerceAtMost(650L)
                        propOrder++
                        d
                    }
                    else -> -1L
                }
                AssetRequirement(
                    assetId = "scene_${scene.id}_layer_$aIdx",
                    sceneId = scene.id,
                    role = role,
                    promptToUser = a.promptToUser,
                    mediaHint = a.mediaHint.ifBlank {
                        if (role == AssetRole.BACKGROUND) "photo or video clip" else "image / GIF / clip"
                    },
                    enterDelayMs = enterMs,
                    assetAnimation = a.assetAnimation.ifBlank { "AUTO" }
                )
            }
            val resolvedAnim = if (isComicScript) {
                val comicAnims = listOf(MotionPreset.KEN_BURNS, MotionPreset.POP_IN, MotionPreset.COLLAGE_BURST)
                val parsed = MotionPreset.fromKey(scene.animation)
                if (parsed in comicAnims) parsed else comicAnims[idx % comicAnims.size]
            } else MotionPreset.fromKey(scene.animation)
            val resolvedTransition = if (isComicScript) {
                val comicTrs = listOf(SceneTransitionType.HARD_CUT, SceneTransitionType.WHIP_PAN_SLIDE, SceneTransitionType.HARD_CUT, SceneTransitionType.FLASH_WHITE)
                val parsed = SceneTransitionType.fromKey(scene.transitionType)
                if (parsed in comicTrs) parsed else comicTrs[idx % comicTrs.size]
            } else SceneTransitionType.fromKey(scene.transitionType)
            val resolvedAssets = if (isComicScript) {
                val comicPool = listOf("STAMP_SLAM", "ZOOM_WHIP", "BOUNCE_POP", "IMPACT_SHAKE", "GLIDE_IN_LEFT", "GLIDE_IN_RIGHT")
                assetReqs.mapIndexed { aIdx, a ->
                    if (a.role == AssetRole.BACKGROUND) a
                    else if (a.assetAnimation in setOf("AUTO", "PEEL_SLIDE", "TAPE_PEEL_CORNER", "TORN_UNROLL", "PENDULUM_SWING")) {
                        a.copy(assetAnimation = comicPool[(idx + aIdx) % comicPool.size])
                    } else a
                }
            } else assetReqs
            SceneBeat(
                id = scene.id,
                line = scene.line,
                headline = scene.headline,
                surroundings = scene.surroundings,
                techniqueNote = scene.techniqueNote,
                animation = resolvedAnim,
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
                assets = resolvedAssets,
                style = VoxDirectorPlaybook.inferPaperStyleForScript(
                    line = scene.line,
                    headline = scene.headline,
                    overlayKey = scene.graphicOverlay,
                    boardSurface = scene.boardSurface,
                    sceneIndex = idx,
                    totalScenes = effectivePlan.scenes.size,
                    scriptDomain = wholeDomain
                ),
                particlePreset = SceneParticlePreset.fromKey(scene.particlePreset),
                vfxPreset = SceneVfxPreset.fromKey(scene.vfxPreset),
                transitionType = resolvedTransition,
                cameraMotion = CameraMotionPreset.fromKey(scene.cameraMotion),
                chartDataSpec = scene.chartDataSpec,
                chapterTitle = scene.chapterTitle,
                guidedComicPanelPan = scene.guidedComicPanelPan || isComicScript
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
        val hasCurrency = clean.contains('$') || clean.contains('€') || clean.contains('£') || clean.contains('₹')
        val isClockTime = Regex("^\\d{1,2}:\\d{2}$").matches(clean)
        val digitsOnly = clean.replace(",", "").replace("$", "").replace("€", "").replace("£", "").replace("₹", "").replace("%", "").replace("+", "")
        val numVal = digitsOnly.toLongOrNull()
        val base = when {
            isClockTime -> 14.5 // "eight eleven", "five thirty nine"
            numVal != null && numVal >= 1_000_000L -> 28.0
            numVal != null && numVal >= 100_000L -> 22.0 // "two hundred thousand"
            numVal != null && numVal >= 10_000L -> 18.0
            numVal != null && numVal in 1000L..2099L && !hasCurrency -> 15.5 // "nineteen seventy one"
            numVal != null && numVal >= 1000L -> 17.5 // "five thousand eight hundred"
            numVal != null && numVal >= 100L -> 14.5 // "seven twenty seven"
            numVal != null && numVal >= 20L -> 8.5
            numVal != null -> 5.5
            else -> max(2.8, clean.length.toDouble())
        } + (if (hasCurrency) 4.5 else 0.0)
        val punctPause = when {
            word.endsWith(".") || word.endsWith("?") || word.endsWith("!") -> 6.0
            word.endsWith(",") || word.endsWith(";") || word.endsWith(":") || word.endsWith("—") -> 3.0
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

    private fun detectSpeechProfile(
        context: Context,
        uri: Uri,
        totalDurationMs: Long
    ): SpeechProfile {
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
            if (audioTrack < 0 || format == null) return SpeechProfile(emptyList(), 0L, totalDurationMs)
            extractor.selectTrack(audioTrack)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return SpeechProfile(emptyList(), 0L, totalDurationMs)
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

            var firstSpeechIdx = rms.indexOfFirst { it >= silenceThreshold }
            if (firstSpeechIdx < 0) firstSpeechIdx = 0
            var lastSpeechIdx = rms.indexOfLast { it >= silenceThreshold }
            if (lastSpeechIdx <= firstSpeechIdx) lastSpeechIdx = rms.lastIndex

            val pauses = mutableListOf<SpeechPause>()
            var runStart = -1
            for (i in firstSpeechIdx..lastSpeechIdx) {
                if (rms[i] < silenceThreshold) {
                    if (runStart == -1) runStart = i
                } else if (runStart != -1) {
                    val runLen = i - runStart
                    if (runLen >= 2) {
                        pauses.add(
                            SpeechPause(
                                centerMs = (runStart + runLen / 2) * 100L,
                                durationMs = runLen * 100L
                            )
                        )
                    }
                    runStart = -1
                }
            }
            SpeechProfile(
                pauses = pauses,
                firstSpeechMs = (firstSpeechIdx * 100L).coerceAtLeast(0L),
                lastSpeechMs = ((lastSpeechIdx + 1) * 100L).coerceAtMost(totalDurationMs)
            )
        } catch (_: Throwable) {
            SpeechProfile(emptyList(), 0L, totalDurationMs)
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
            val totalW = scene.words.sumOf { spokenWeight(it.word) }.coerceAtLeast(1.0)
            var cursor = 0.0
            val refined = scene.words.map { word ->
                val weight = spokenWeight(word.word)
                val binStartIdx = ((cursor / totalW) * activeBins.size).toInt()
                    .coerceIn(0, activeBins.lastIndex)
                cursor += weight
                val binEndIdx = ((cursor / totalW) * activeBins.size).toInt()
                    .coerceIn(binStartIdx, activeBins.lastIndex)
                val wStart = (activeBins[binStartIdx].toLong() * binMs).coerceIn(scene.startMs, scene.endMs)
                val wEnd = ((activeBins[binEndIdx].toLong() + 1L) * binMs).coerceIn(wStart + 90L, scene.endMs)
                word.copy(startMs = wStart, endMs = wEnd)
            }
            scene.copy(words = refined)
        }
    }

    /**
     * v10.44 Auto-Resync Existing Scenes to a Newly Imported Voiceover:
     * Re-computes every scene's startMs, endMs, and word timings to match a swapped/imported
     * voiceover (e.g. ElevenLabs MP3/WAV) WITHOUT losing any images, layers, styles, or edits.
     */
    suspend fun realignExistingScenesToVoiceover(
        context: Context,
        scenes: List<SceneBeat>,
        audioUri: Uri,
        exactSentenceRangesMs: List<Triple<Long, Long, Long>> = emptyList()
    ): List<SceneBeat> = withContext(Dispatchers.Default) {
        if (scenes.isEmpty()) return@withContext scenes
        // v13.3.5: Preserve any Editorial Montage Intro scene duration & position; align only spoken scenes to voiceover!
        val introEntries = scenes.mapIndexedNotNull { idx, sc ->
            if (sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) idx to sc else null
        }
        val spokenScenes = scenes.filter {
            it.graphicOverlay != com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
        }
        if (spokenScenes.isEmpty()) return@withContext scenes

        val totalDurationMs = readAudioDurationMs(context, audioUri)
            ?: spokenScenes.maxOfOrNull { it.endMs }?.coerceAtLeast(3000L)
            ?: return@withContext scenes
        val useExactRanges = exactSentenceRangesMs.size == spokenScenes.size &&
            exactSentenceRangesMs.isNotEmpty() &&
            exactSentenceRangesMs.last().third >= (totalDurationMs * 0.80).toLong()

        val alignedSpoken = if (useExactRanges) {
            spokenScenes.mapIndexed { idx, scene ->
                val startMs = exactSentenceRangesMs[idx].first.coerceAtLeast(0L)
                val rawEndMs = exactSentenceRangesMs[idx].third
                val endMs = if (idx == spokenScenes.lastIndex) {
                    maxOf(rawEndMs, totalDurationMs).coerceAtLeast(startMs + 500L)
                } else {
                    rawEndMs.coerceAtLeast(startMs + 500L)
                }
                val spokenEndMs = exactSentenceRangesMs[idx].second.coerceIn(startMs + 250L, endMs)
                scene.copy(
                    startMs = startMs,
                    endMs = endMs,
                    words = buildWordTimings(scene.line, startMs, spokenEndMs)
                )
            }
        } else {
            val profile = detectSpeechProfile(context, audioUri, totalDurationMs)
            val weights = spokenScenes.map { scene ->
                scene.line.split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .sumOf { spokenWeight(it) }
                    .coerceAtLeast(10.0)
            }
            val boundaries = computeProgressivePauseBoundaries(
                weights = weights,
                pauses = profile.pauses,
                startAnchorMs = profile.firstSpeechMs,
                endAnchorMs = profile.lastSpeechMs,
                totalDurationMs = totalDurationMs
            )
            spokenScenes.mapIndexed { idx, scene ->
                val startMs = boundaries[idx]
                val rawEndMs = boundaries[idx + 1]
                val endMs = if (idx == spokenScenes.lastIndex) {
                    maxOf(rawEndMs, totalDurationMs).coerceAtLeast(startMs + 500L)
                } else {
                    rawEndMs.coerceAtLeast(startMs + 500L)
                }
                scene.copy(
                    startMs = startMs,
                    endMs = endMs,
                    words = buildWordTimings(scene.line, startMs, endMs)
                )
            }
        }
        val retimedSpoken = alignedSpoken.map { sc ->
            com.sarim.smotion.storage.ProjectAssetsPackStore.retimeScenePropsSequentially(
                com.sarim.smotion.storage.ProjectAssetsPackStore.retimeSceneHeroesRelay(sc)
            )
        }
        if (introEntries.isEmpty()) return@withContext retimedSpoken

        val combined = retimedSpoken.toMutableList()
        for ((origIdx, intro) in introEntries.sortedBy { it.first }) {
            combined.add(origIdx.coerceIn(0, combined.size), intro)
        }
        var cursorMs = 0L
        combined.mapIndexed { idx, sc ->
            val dur = (sc.endMs - sc.startMs).coerceAtLeast(500L)
            val newStart = cursorMs
            val newEnd = cursorMs + dur
            cursorMs = newEnd
            val delta = newStart - sc.startMs
            sc.copy(
                id = idx + 1,
                startMs = newStart,
                endMs = newEnd,
                words = if (sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                    emptyList()
                } else {
                    sc.words.map { w -> w.copy(startMs = w.startMs + delta, endMs = w.endMs + delta) }
                }
            )
        }
    }

    /**
     * v14.2.0 Voiceover-Master Scene Fit:
     * Guarantees that spoken scenes ALWAYS cover 100% of the full voiceover duration
     * (never cutting off mid-sentence or leaving audio hanging after the last scene ends).
     * Preserves any Editorial Montage Intro scene duration and shifts spoken scenes cleanly around it.
     */
    fun fitScenesToFullVoiceoverDuration(
        scenes: List<SceneBeat>,
        voiceDurationMs: Long
    ): List<SceneBeat> {
        if (scenes.isEmpty() || voiceDurationMs <= 0L) return scenes
        val introEntries = scenes.mapIndexedNotNull { idx, sc ->
            if (sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) idx to sc else null
        }
        val spokenScenes = scenes.filter {
            it.graphicOverlay != com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
        }
        if (spokenScenes.isEmpty()) return scenes

        val spokenDurs = spokenScenes.map { (it.endMs - it.startMs).coerceAtLeast(500L) }
        val spokenSpanMs = spokenDurs.sum()
        if (abs(spokenSpanMs - voiceDurationMs) <= 250L) return scenes

        val scale = voiceDurationMs.toDouble() / spokenSpanMs.coerceAtLeast(1L).toDouble()
        var spokenCursorMs = 0L
        val fittedSpoken = spokenScenes.mapIndexed { idx, sc ->
            val oldStart = sc.startMs
            val oldDur = spokenDurs[idx]
            val newStart = spokenCursorMs
            val newEnd = if (idx == spokenScenes.lastIndex) {
                maxOf(voiceDurationMs, newStart + 500L)
            } else {
                val targetDur = (oldDur * scale).toLong().coerceAtLeast(500L)
                val remainingScenes = spokenScenes.size - 1 - idx
                val maxAllowedEnd = (voiceDurationMs - remainingScenes * 500L).coerceAtLeast(newStart + 500L)
                (newStart + targetDur).coerceAtMost(maxAllowedEnd)
            }
            spokenCursorMs = newEnd
            val newDur = (newEnd - newStart).coerceAtLeast(500L)
            val wordScale = newDur.toDouble() / oldDur.toDouble()
            val scaledWords = if (sc.words.isNotEmpty()) {
                sc.words.map { w ->
                    val wStart = newStart + ((w.startMs - oldStart).coerceAtLeast(0L) * wordScale).toLong()
                    val wEnd = (newStart + ((w.endMs - oldStart).coerceAtLeast(40L) * wordScale).toLong())
                        .coerceIn(wStart + 40L, newEnd)
                    w.copy(startMs = wStart.coerceIn(newStart, newEnd), endMs = wEnd)
                }
            } else {
                buildWordTimings(sc.line, newStart, newEnd)
            }
            val scaledAssets = sc.assets.map { a ->
                val newExit = if (a.exitAtMs > 0L) {
                    (a.exitAtMs * wordScale).toLong().coerceIn(250L, newDur)
                } else a.exitAtMs
                if (newExit != a.exitAtMs) a.copy(exitAtMs = newExit) else a
            }
            sc.copy(
                startMs = newStart,
                endMs = newEnd,
                words = scaledWords,
                assets = scaledAssets
            )
        }

        if (introEntries.isEmpty()) {
            return fittedSpoken.mapIndexed { idx, sc -> sc.copy(id = idx + 1) }
        }

        val combined = fittedSpoken.toMutableList()
        for ((origIdx, intro) in introEntries.sortedBy { it.first }) {
            combined.add(origIdx.coerceIn(0, combined.size), intro)
        }
        var cursorMs = 0L
        return combined.mapIndexed { idx, sc ->
            val dur = (sc.endMs - sc.startMs).coerceAtLeast(500L)
            val newStart = cursorMs
            val newEnd = cursorMs + dur
            cursorMs = newEnd
            val delta = newStart - sc.startMs
            sc.copy(
                id = idx + 1,
                startMs = newStart,
                endMs = newEnd,
                words = if (sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                    emptyList()
                } else {
                    sc.words.map { w -> w.copy(startMs = w.startMs + delta, endMs = w.endMs + delta) }
                }
            )
        }
    }

    /**
     * v10.46 1-Tap Auto-Split Long Scenes (>10s):
     * Splits any scene exceeding maxSceneMs into punchy 2-3 part beats while keeping
     * total timeline duration and voiceover sync untouched.
     */
    fun splitLongTimelineScenes(
        scenes: List<SceneBeat>,
        maxSceneMs: Long = 10_000L
    ): Pair<List<SceneBeat>, Int> {
        if (scenes.isEmpty()) return scenes to 0
        val out = mutableListOf<SceneBeat>()
        var splitCount = 0
        val camCycle = listOf(
            com.sarim.smotion.model.CameraMotionPreset.ZOOM_IN,
            com.sarim.smotion.model.CameraMotionPreset.PAN_LEFT_RIGHT,
            com.sarim.smotion.model.CameraMotionPreset.ZOOM_OUT,
            com.sarim.smotion.model.CameraMotionPreset.PAN_RIGHT_LEFT
        )
        // v16.2.1: Strictly split ONLY at real sentence boundaries (.!?।) — never chop a single sentence mid-sentence!
        scenes.forEach { sc ->
            val dur = (sc.endMs - sc.startMs).coerceAtLeast(500L)
            val sentences = sc.line.trim()
                .split(Regex("""(?<=[.!?।])\s+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (dur <= maxSceneMs || sentences.size < 2 || sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                out += sc
            } else {
                val parts = sentences.size.coerceAtMost(4)
                splitCount++
                val totalWords = sentences.sumOf { s -> s.split(Regex("""\s+""")).count { it.isNotBlank() } }.coerceAtLeast(1)
                var curStart = sc.startMs
                val groupSize = (sentences.size + parts - 1) / parts
                val groups = sentences.chunked(groupSize)
                groups.forEachIndexed { p, grp ->
                    val pLine = grp.joinToString(" ")
                    val gWords = pLine.split(Regex("""\s+""")).count { it.isNotBlank() }.coerceAtLeast(1)
                    val pEnd = if (p == groups.lastIndex) sc.endMs else (curStart + (dur * gWords) / totalWords).coerceAtLeast(curStart + 1000L).coerceAtMost(sc.endMs - 500L)
                    val pWords = buildWordTimings(pLine, curStart, pEnd)
                    val altCam = if (p == 0) sc.cameraMotion else camCycle[(sc.id + p) % camCycle.size]
                    out += sc.copy(
                        line = pLine,
                        startMs = curStart,
                        endMs = pEnd,
                        words = pWords,
                        cameraMotion = altCam,
                        approved = false
                    )
                    curStart = pEnd
                }
            }
        }
        val renumbered = out.mapIndexed { idx, s -> s.copy(id = idx + 1) }
        return renumbered to splitCount
    }

    /**
     * v10.46 1-Tap Auto-Direct Flow:
     * Sequences varied camera motion & tactile torn-paper transitions across all scenes
     * so no two consecutive scenes repeat the same camera move or transition.
     */
    fun applyVarietyFlow(scenes: List<SceneBeat>): List<SceneBeat> {
        if (scenes.isEmpty()) return scenes
        val cams = listOf(
            com.sarim.smotion.model.CameraMotionPreset.ZOOM_IN,
            com.sarim.smotion.model.CameraMotionPreset.PAN_LEFT_RIGHT,
            com.sarim.smotion.model.CameraMotionPreset.ZOOM_OUT,
            com.sarim.smotion.model.CameraMotionPreset.PAN_RIGHT_LEFT
        )
        val transitions = listOf(
            com.sarim.smotion.model.SceneTransitionType.TORN_PAPER_CENTER_RIP,
            com.sarim.smotion.model.SceneTransitionType.PAPER_WIPE,
            com.sarim.smotion.model.SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR,
            com.sarim.smotion.model.SceneTransitionType.WHIP_PAN_SLIDE,
            com.sarim.smotion.model.SceneTransitionType.TORN_PAPER_PAGE_PEEL,
            com.sarim.smotion.model.SceneTransitionType.TORN_PAPER_COLLAGE_BURST
        )
        return scenes.mapIndexed { idx, sc ->
            sc.copy(
                cameraMotion = cams[idx % cams.size],
                transitionType = transitions[idx % transitions.size]
            )
        }
    }

    /**
     * v10.53 No-Repeat Visual Guard:
     * Prevents consecutive scenes from showing the identical primary visual asset URI after
     * assets.zip auto-matching or Auto-Split >10s. Swaps in an unused/different asset from the
     * project pool when available, and always alternates camera motion if visuals would otherwise feel static.
     */
    fun enforceNoRepeatVisuals(
        scenes: List<SceneBeat>,
        poolAssets: List<com.sarim.smotion.model.VaultAsset> = emptyList(),
        uriParser: (String) -> Uri? = { runCatching { Uri.parse(it) }.getOrNull() }
    ): Pair<List<SceneBeat>, Int> {
        if (scenes.size < 2) return scenes to 0
        val camCycle = listOf(
            com.sarim.smotion.model.CameraMotionPreset.ZOOM_IN,
            com.sarim.smotion.model.CameraMotionPreset.PAN_LEFT_RIGHT,
            com.sarim.smotion.model.CameraMotionPreset.ZOOM_OUT,
            com.sarim.smotion.model.CameraMotionPreset.PAN_RIGHT_LEFT
        )
        val out = scenes.toMutableList()
        var fixes = 0
        val usedCounts = mutableMapOf<String, Int>()
        fun primaryUriOf(scene: SceneBeat): String? {
            val primary = scene.assets.firstOrNull { !it.skipped && it.importedUri != null && it.role == com.sarim.smotion.model.AssetRole.BACKGROUND }
                ?: scene.assets.firstOrNull { !it.skipped && it.importedUri != null && it.role == com.sarim.smotion.model.AssetRole.MAIN_SUBJECT }
                ?: scene.assets.firstOrNull { !it.skipped && it.importedUri != null }
            return primary?.importedUri?.toString()
        }
        out.forEach { sc -> primaryUriOf(sc)?.let { u -> usedCounts[u] = (usedCounts[u] ?: 0) + 1 } }

        for (i in 1 until out.size) {
            val prev = out[i - 1]
            val cur = out[i]
            val prevUri = primaryUriOf(prev) ?: continue
            val curUri = primaryUriOf(cur) ?: continue
            if (prevUri == curUri) {
                val targetSlotIdx = cur.assets.indexOfFirst { !it.skipped && it.importedUri?.toString() == curUri }
                val targetRole = if (targetSlotIdx >= 0) cur.assets[targetSlotIdx].role else com.sarim.smotion.model.AssetRole.BACKGROUND
                val nextUri = if (i + 1 < out.size) primaryUriOf(out[i + 1]) else null

                val sameRolePool = poolAssets.filter { it.role == targetRole && it.uriString != prevUri && it.uriString != nextUri }
                val anyVisualPool = poolAssets.filter { it.uriString != prevUri && it.uriString != nextUri }
                val fallbackPool = poolAssets.filter { it.uriString != prevUri }
                val candidatePool = when {
                    sameRolePool.isNotEmpty() -> sameRolePool
                    anyVisualPool.isNotEmpty() -> anyVisualPool
                    else -> fallbackPool
                }

                val semanticAlt = com.sarim.smotion.storage.ProjectAssetsPackStore.matchProjectAssetForScene(
                    projectAssets = candidatePool,
                    sceneId = cur.id,
                    role = targetRole,
                    sceneLine = cur.line,
                    promptHint = ""
                )
                val bestAlt = semanticAlt ?: candidatePool.minByOrNull { usedCounts[it.uriString] ?: 0 }
                val parsedAltUri = bestAlt?.let { uriParser(it.uriString) }
                val altCam = if (cur.cameraMotion == prev.cameraMotion) {
                    camCycle[(camCycle.indexOf(prev.cameraMotion).coerceAtLeast(0) + 1) % camCycle.size]
                } else cur.cameraMotion

                if (bestAlt != null && parsedAltUri != null && targetSlotIdx >= 0) {
                    val updatedAssets = cur.assets.toMutableList()
                    updatedAssets[targetSlotIdx] = updatedAssets[targetSlotIdx].copy(
                        importedUri = parsedAltUri,
                        mediaKind = bestAlt.mediaKind,
                        fromVault = true,
                        skipped = false
                    )
                    out[i] = cur.copy(assets = updatedAssets, cameraMotion = altCam)
                    usedCounts[bestAlt.uriString] = (usedCounts[bestAlt.uriString] ?: 0) + 1
                    fixes++
                } else if (altCam != cur.cameraMotion) {
                    out[i] = cur.copy(cameraMotion = altCam)
                    fixes++
                }
            }
        }
        return out to fixes
    }

    /**
     * Re-packs scene startMs/endMs contiguously from 0 ms after reordering or duplicating scenes.
     */
    fun repackContiguousTimeline(scenes: List<SceneBeat>): List<SceneBeat> {
        var cursor = 0L
        return scenes.mapIndexed { idx, sc ->
            val dur = (sc.endMs - sc.startMs).coerceAtLeast(1000L)
            val newStart = cursor
            val newEnd = cursor + dur
            cursor = newEnd
            sc.copy(
                id = idx + 1,
                startMs = newStart,
                endMs = newEnd,
                words = buildWordTimings(sc.line, newStart, newEnd)
            )
        }
    }

}
