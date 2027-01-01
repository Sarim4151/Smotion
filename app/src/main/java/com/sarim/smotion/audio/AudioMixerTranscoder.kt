package com.sarim.smotion.audio

import com.sarim.smotion.render.CollageMotionKit
import com.sarim.smotion.render.RetentionMotionKit
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.sarim.smotion.R
import com.sarim.smotion.model.FoleySoundProfile
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.VoxGraphicOverlay
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Universal on-device audio engine:
 * - Decodes ANY voiceover format (.mp3, .wav, .m4a, .aac, .ogg) to 44.1 kHz mono PCM.
 * - Optionally mixes Background Music (BGM) with automatic voice-active ducking (-16 dB under speech).
 * - Optionally synthesizes crisp Vox SFX (paper-rip transition whoosh & sticker pop clicks) on scene cuts.
 * - Encodes the final mixed master track cleanly to AAC frames ready for MediaMuxer.
 */
object AudioMixerTranscoder {

    const val SAMPLE_RATE = 44100
    const val CHANNEL_COUNT = 1
    private const val BITRATE = 128_000

    data class EncodedAacTrack(
        val format: MediaFormat,
        val samples: List<EncodedAacSample>
    )

    data class EncodedAacSample(
        val data: ByteArray,
        val presentationTimeUs: Long,
        val flags: Int
    )

    /**
     * Extracts the bundled 45s 120-BPM Latin-jazz Khua-style intro song from res/raw
     * to app cache once so both live preview and offline export can decode it seamlessly.
     */
    fun ensureBundledKhuaIntroUri(context: Context): Uri? = runCatching {
        val outFile = java.io.File(context.cacheDir, "smotion_khua_intro_45s.mp3")
        if (!outFile.exists() || outFile.length() < 10_000L) {
            context.resources.openRawResource(R.raw.smotion_khua_intro_45s).use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        Uri.fromFile(outFile)
    }.getOrNull()

    /**
     * v11.9.0 Extracts a 20 Hz (50 ms/bucket) normalized [0..1] RMS beat-energy envelope
     * from any intro song (bundled or user-picked MP3/WAV) so camera punches & flashes
     * react to real snare/bass peaks.
     */
    fun extractRmsEnergyEnvelope(
        context: Context,
        uri: Uri,
        maxDurationMs: Long = 45_000L
    ): FloatArray = runCatching {
        val capSamples = ((maxDurationMs.coerceIn(1000L, 90_000L) * SAMPLE_RATE) / 1000L).toInt()
        val pcm = decodeAudioToMono44100(context, uri, capSamples) ?: return@runCatching FloatArray(0)
        if (pcm.isEmpty()) return@runCatching FloatArray(0)
        val bucketSamples = (SAMPLE_RATE / 20).coerceAtLeast(1) // 50ms buckets
        val count = (pcm.size + bucketSamples - 1) / bucketSamples
        val raw = FloatArray(count)
        var maxRms = 1e-4f
        for (b in 0 until count) {
            val start = b * bucketSamples
            val end = min(pcm.size, start + bucketSamples)
            var sumSq = 0.0
            for (i in start until end) {
                val v = pcm[i].toDouble()
                sumSq += v * v
            }
            val rms = kotlin.math.sqrt(sumSq / max(1, end - start)).toFloat()
            raw[b] = rms
            if (rms > maxRms) maxRms = rms
        }
        val out = FloatArray(count)
        var prev = 0f
        for (b in 0 until count) {
            val norm = (raw[b] / maxRms).coerceIn(0f, 1f)
            val onset = (norm - prev).coerceAtLeast(0f) * 1.85f
            out[b] = (norm * 0.55f + onset * 0.75f).coerceIn(0f, 1f)
            prev = norm * 0.80f + prev * 0.20f
        }
        out
    }.getOrElse { FloatArray(0) }

    fun buildMasterAacTrack(
        context: Context,
        totalDurationMs: Long,
        voiceoverUri: Uri?,
        bgmUri: Uri?,
        enableAutoSfx: Boolean,
        foleySoundProfile: FoleySoundProfile = FoleySoundProfile.NO_POP_SOUNDS,
        scenes: List<SceneBeat>,
        voiceEnhancerEnabled: Boolean = true,
        voiceGain: Float = 1.0f,
        bgmGainMultiplier: Float = 1.0f,
        sfxGainMultiplier: Float = 1.0f,
        smartPaperFoleyEnabled: Boolean = true,
        retentionMotion: Boolean = false,
        collageKitEnabled: Boolean = true,
        beatGrid: BeatGrid.Grid? = null,
        voiceoverOffsetMs: Long = 0L,
        customIntroMusicUri: Uri? = null,
        onStatus: (String) -> Unit = {}
    ): EncodedAacTrack? {
        val introScene = scenes.firstOrNull {
            it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
        }
        if (voiceoverUri == null && bgmUri == null && !enableAutoSfx && introScene == null) return null

        val totalSamples = ((totalDurationMs.coerceAtLeast(1000L) * SAMPLE_RATE) / 1000L)
            .toInt()
            .coerceAtMost(SAMPLE_RATE * 600) // cap at 10 min for 6 GB RAM safety
        val mix = FloatArray(totalSamples)

        val introStartSample = if (introScene != null) {
            ((introScene.startMs.coerceAtLeast(0L) * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, totalSamples)
        } else 0
        val introDurMs = if (introScene != null) (introScene.endMs - introScene.startMs).coerceAtLeast(1000L) else 0L
        val introSamples = ((introDurMs * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, (totalSamples - introStartSample).coerceAtLeast(0))
        val introEndSample = (introStartSample + introSamples).coerceAtMost(totalSamples)

        if (introSamples > 0) {
            onStatus("Audio 0/4: Mixing 120 BPM Khua intro song...")
            val introUri = customIntroMusicUri ?: ensureBundledKhuaIntroUri(context)
            val introPcm = introUri?.let { decodeAudioToMono44100(context, it, introSamples) }
            if (introPcm != null && introPcm.isNotEmpty()) {
                val fadeInSamples = if (introStartSample > 0) min(introSamples / 6, (SAMPLE_RATE * 0.35f).toInt()).coerceAtLeast(1) else 0
                val fadeOutSamples = min(introSamples / 4, (SAMPLE_RATE * 1.5f).toInt()).coerceAtLeast(1)
                val n = min(introSamples, introPcm.size)
                for (i in 0 until n) {
                    val dstIdx = introStartSample + i
                    if (dstIdx >= totalSamples) break
                    val headEnv = if (fadeInSamples > 0 && i < fadeInSamples) i.toFloat() / fadeInSamples.toFloat() else 1f
                    val tail = n - 1 - i
                    val tailEnv = if (tail < fadeOutSamples) tail.toFloat() / fadeOutSamples.toFloat() else 1f
                    mix[dstIdx] += introPcm[i] * 0.92f * min(headEnv, tailEnv)
                }
            }
        }

        onStatus("Audio 1/4: Decoding voiceover track...")
        val voiceCapacity = (totalSamples - introSamples).coerceAtLeast(1)
        val voicePcm = voiceoverUri?.let { decodeAudioToMono44100(context, it, voiceCapacity, startOffsetMs = voiceoverOffsetMs) }
        val processedVoice = if (voicePcm != null) {
            if (voiceEnhancerEnabled) enhanceDocumentaryVoice(voicePcm) else voicePcm
        } else null
        if (processedVoice != null) {
            val n = min(voiceCapacity, processedVoice.size)
            val vGain = voiceGain.coerceIn(0f, 1.8f)
            for (i in 0 until n) {
                // v13.0.0: Support mid-roll intro (e.g., Video Hook -> Intro -> Scene 2+)
                val dstIdx = if (introSamples > 0 && i >= introStartSample) i + introSamples else i
                if (dstIdx < totalSamples) {
                    mix[dstIdx] += processedVoice[i] * vGain
                }
            }
        }

        onStatus("Audio 2/4: Mixing voice-ducked BGM...")
        val bgmPcm = bgmUri?.let { decodeAudioToMono44100(context, it, totalSamples) }
        if (bgmPcm != null && bgmPcm.isNotEmpty()) {
            // Precompute per-scene mood multipliers ONCE (avoids 21M+ allocations on 8-min videos!)
            val sceneMoodMuls = FloatArray(scenes.size) { idx ->
                when (LocalNeuralVoiceEngine.resolveSentenceMood(scenes[idx].line, idx, scenes.size, LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE)) {
                    LocalNeuralVoiceEngine.SentenceMood.ENERGETIC,
                    LocalNeuralVoiceEngine.SentenceMood.ENTHUSIASTIC -> 1.16f
                    LocalNeuralVoiceEngine.SentenceMood.CALM,
                    LocalNeuralVoiceEngine.SentenceMood.SUSPENSE -> 0.74f
                    LocalNeuralVoiceEngine.SentenceMood.DOCUMENTARY -> 1.00f
                }
            }
            val bgmUserGain = bgmGainMultiplier.coerceIn(0f, 1.8f)
            val bgmLen = bgmPcm.size
            val voiceLen = processedVoice?.size ?: 0
            val preIntroFade = (SAMPLE_RATE * 0.45f).toInt().coerceAtLeast(1)
            var env = 0f
            var smoothDuck = 0.34f
            var sceneCursor = 0
            for (i in 0 until totalSamples) {
                val timeMs = (i.toLong() * 1000L) / SAMPLE_RATE
                while (sceneCursor + 1 < scenes.size && timeMs >= scenes[sceneCursor].endMs) {
                    sceneCursor++
                }
                val moodMul = if (sceneCursor in sceneMoodMuls.indices) sceneMoodMuls[sceneCursor] else 1.00f
                val voiceIdx = when {
                    introSamples > 0 && i in introStartSample until introEndSample -> -1
                    introSamples > 0 && i >= introEndSample -> i - introSamples
                    else -> i
                }
                val vAbs = if (processedVoice != null && voiceIdx in 0 until voiceLen) abs(processedVoice[voiceIdx]) else 0f
                env = env * 0.995f + vAbs * 0.005f
                val targetDuck = if (env > 0.022f) 0.20f else 0.42f
                smoothDuck += (targetDuck - smoothDuck) * 0.0015f

                // Mute BGM cleanly during intro (whether at start or after hook) with smooth fades
                val introBgmGate = when {
                    introSamples <= 0 -> 1f
                    i in introStartSample until introEndSample -> 0f
                    introStartSample > 0 && i in (introStartSample - preIntroFade) until introStartSample -> {
                        (introStartSample - i).toFloat() / preIntroFade.toFloat()
                    }
                    i in introEndSample until (introEndSample + SAMPLE_RATE) -> {
                        (i - introEndSample).toFloat() / SAMPLE_RATE.toFloat()
                    }
                    else -> 1f
                }
                if (introBgmGate > 0.001f) {
                    mix[i] += bgmPcm[i % bgmLen] * (smoothDuck * moodMul * bgmUserGain * introBgmGate)
                }
            }
        } else if (enableAutoSfx && bgmGainMultiplier > 0.02f) {
            // v10.31 Universal Procedural Documentary Ambient Bed (warm subtle cinema drone + archival air, voice-ducked)
            var env = 0f
            var smoothDuck = 0.28f
            val fadeInSamples = (SAMPLE_RATE * 0.8f).toInt().coerceAtLeast(1)
            val fadeOutSamples = (SAMPLE_RATE * 1.2f).toInt().coerceAtLeast(1)
            val bgmUser = bgmGainMultiplier.coerceIn(0f, 1.8f)
            var rng = 0x5A17C3B1
            var lpNoise = 0f
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                val vAbs = if (voicePcm != null && i < voicePcm.size) abs(voicePcm[i]) else 0f
                env = env * 0.995f + vAbs * 0.005f
                val targetDuck = if (env > 0.022f) 0.11f else 0.28f
                smoothDuck += (targetDuck - smoothDuck) * 0.0014f

                val lfo = 0.72 + 0.28 * sin(2.0 * PI * 0.125 * t)
                val drone = (
                    0.55 * sin(2.0 * PI * 110.0 * t) +
                    0.30 * sin(2.0 * PI * 164.81 * t + 0.4) +
                    0.15 * sin(2.0 * PI * 220.0 * t + 1.1)
                ).toFloat() * lfo.toFloat()

                rng = (rng * 1103515245 + 12345)
                val white = ((rng ushr 16) and 0x7FFF) / 16384f - 1f
                lpNoise = lpNoise * 0.97f + white * 0.03f

                val fadeIn = (i.toFloat() / fadeInSamples).coerceIn(0f, 1f)
                val fadeOut = ((totalSamples - 1 - i).toFloat() / fadeOutSamples).coerceIn(0f, 1f)
                val bedSample = (drone * 0.12f + lpNoise * 0.022f) * smoothDuck * bgmUser * fadeIn * fadeOut
                mix[i] += bedSample
            }
        }

        onStatus("Audio 3/4: Adding synced Vox & paper-foley SFX...")
        if (enableAutoSfx && sfxGainMultiplier > 0.02f) {
            val sfxMult = sfxGainMultiplier.coerceIn(0f, 2f)
            val allowPopSounds = foleySoundProfile == FoleySoundProfile.FULL_PAPER_FOLEY
            val allowPaperTactile = foleySoundProfile == FoleySoundProfile.FULL_PAPER_FOLEY ||
                foleySoundProfile == FoleySoundProfile.NO_POP_SOUNDS
            val smartPlan = if (smartPaperFoleyEnabled) PaperFoleySfxEngine.planSmartAutoFoley(scenes, foleySoundProfile) else emptyMap()
            var lastAutoTransitionSfxMs = -999_999L

            scenes.forEachIndexed { idx, scene ->
                // v12.2.0 Auto-synced foley for word-timed cutouts, highlighter/scribble, & 3D paper unfold
                val sceneFoleyGain = scene.style.foleySfxGain.coerceIn(0f, 1.8f) * sfxMult
                if (sceneFoleyGain > 0.02f) {
                    if (allowPopSounds) {
                        scene.assets.forEach { asset ->
                            if (asset.importedUri != null && asset.enterDelayMs >= 0L) {
                                val cutSample = (((scene.startMs + asset.enterDelayMs) * SAMPLE_RATE) / 1000L).toInt()
                                addStickerPop(mix, cutSample, gain = 0.16f * sceneFoleyGain)
                            }
                        }
                    }
                    if (allowPaperTactile && (scene.style.highlightSweep || scene.style.scribbleCallout)) {
                        val markSample = (((scene.startMs + 140L) * SAMPLE_RATE) / 1000L).toInt()
                        OfflineDocumentarySfxPack.addPenScratch(mix, markSample, gain = 0.16f * sceneFoleyGain, seed = scene.id * 43 + idx)
                    }
                    when (scene.animation) {
                        MotionPreset.PAPER_UNFOLD_3D,
                        MotionPreset.KRAFT_ENVELOPE_REVEAL,
                        MotionPreset.POPUP_BOOK_FOLD,
                        MotionPreset.PULL_TAB_REVEAL -> if (allowPaperTactile) {
                            val foldSample = (((scene.startMs + 30L) * SAMPLE_RATE) / 1000L).toInt()
                            addPaperRipWhoosh(mix, foldSample, gain = 0.20f * sceneFoleyGain)
                        }
                        MotionPreset.CRUMPLED_PAPER_UNFOLD -> if (allowPaperTactile) {
                            val crumpSample = (((scene.startMs + 20L) * SAMPLE_RATE) / 1000L).toInt()
                            PaperFoleySfxEngine.addPaperCrumpleSnap(mix, crumpSample, gain = 0.22f * sceneFoleyGain, seed = scene.id * 19 + idx)
                        }
                        MotionPreset.ORIGAMI_DIAMOND_FOLD -> if (allowPopSounds) {
                            val oriSample = (((scene.startMs + 40L) * SAMPLE_RATE) / 1000L).toInt()
                            addStickerPop(mix, oriSample, gain = 0.16f * sceneFoleyGain)
                        }
                        MotionPreset.INK_BLEED_REVEAL -> if (allowPaperTactile) {
                            val inkSample = (((scene.startMs + 30L) * SAMPLE_RATE) / 1000L).toInt()
                            PaperFoleySfxEngine.addPaperSlideCard(mix, inkSample, gain = 0.18f * sceneFoleyGain, seed = scene.id * 31 + idx)
                        }
                        MotionPreset.GRID_SHATTER_3D -> {
                            val shSample = (((scene.startMs + 20L) * SAMPLE_RATE) / 1000L).toInt()
                            addDramaticBoom(mix, shSample, gain = 0.22f * sceneFoleyGain)
                        }
                        else -> Unit
                    }
                    when (scene.transitionType) {
                        SceneTransitionType.SPIRAL_NOTEBOOK_CURL -> if (allowPaperTactile) {
                            val pSample = ((scene.startMs * SAMPLE_RATE) / 1000L).toInt()
                            PaperFoleySfxEngine.addPaperSlideCard(mix, pSample, gain = 0.22f * sceneFoleyGain, seed = scene.id * 23 + idx)
                        }
                        SceneTransitionType.TORN_WINDOW_PEEK,
                        SceneTransitionType.PAPER_PORTAL_ZOOM,
                        SceneTransitionType.BURNING_PAPER_EMBER,
                        SceneTransitionType.LIQUID_INK_SPLASH -> if (allowPaperTactile) {
                            val wSample = ((scene.startMs * SAMPLE_RATE) / 1000L).toInt()
                            addPaperRipWhoosh(mix, wSample, gain = 0.20f * sceneFoleyGain)
                        }
                        SceneTransitionType.AE_LIGHT_LEAK_WIPE,
                        SceneTransitionType.AE_RADIAL_SPIN_BLUR,
                        SceneTransitionType.AE_PETAL_FOREGROUND_WIPE,
                        SceneTransitionType.AE_WHIP_BLUR_PAN -> {
                            val wSample = ((scene.startMs * SAMPLE_RATE) / 1000L).toInt()
                            addFastWhoosh(mix, wSample, gain = 0.16f * sceneFoleyGain)
                        }
                        else -> Unit
                    }
                    if (allowPopSounds && scene.style.paperUiCursorCard) {
                        val clickSample = (((scene.startMs + 620L) * SAMPLE_RATE) / 1000L).toInt()
                        addStickerPop(mix, clickSample, gain = 0.15f * sceneFoleyGain)
                    }
                    if (scene.style.waxSealStamp) {
                        val stampSample = (((scene.startMs + 280L) * SAMPLE_RATE) / 1000L).toInt()
                        addDramaticBoom(mix, stampSample, gain = 0.20f * sceneFoleyGain)
                    }
                    if (allowPaperTactile && scene.style.redactedTapeReveal) {
                        val tapeSample = (((scene.startMs + 420L) * SAMPLE_RATE) / 1000L).toInt()
                        addPaperRipWhoosh(mix, tapeSample, gain = 0.18f * sceneFoleyGain)
                    }
                    if (allowPaperTactile && scene.style.newspaperClippingPull) {
                        val newsSample = (((scene.startMs + 180L) * SAMPLE_RATE) / 1000L).toInt()
                        PaperFoleySfxEngine.addPaperSlideCard(mix, newsSample, gain = 0.18f * sceneFoleyGain, seed = scene.id * 37 + idx)
                    }
                    if (allowPopSounds && scene.style.polaroidPinboardString) {
                        val pinSample = (((scene.startMs + 320L) * SAMPLE_RATE) / 1000L).toInt()
                        PaperFoleySfxEngine.addPaperPopSticker(mix, pinSample, gain = 0.16f * sceneFoleyGain, seed = scene.id * 43 + idx)
                    }
                    if (allowPaperTactile && scene.style.paperPlaneFlight) {
                        val planeSample = (((scene.startMs + 220L) * SAMPLE_RATE) / 1000L).toInt()
                        addPaperRipWhoosh(mix, planeSample, gain = 0.14f * sceneFoleyGain)
                    }
                }

                // v10.22 Synced micro-foley for user-added text labels, hand-drawn annotations & emphasized words
                if (allowPopSounds) {
                    scene.customTextOverlays.forEachIndexed { tIdx, ov ->
                        val dMs = if (ov.appearDelayMs > 0L) ov.appearDelayMs else tIdx * 120L
                        val popSample = (((scene.startMs + dMs) * SAMPLE_RATE) / 1000L).toInt()
                        addStickerPop(mix, popSample, gain = 0.14f * sfxMult)
                    }
                }
                if (allowPaperTactile) {
                    scene.customAnnotations.forEachIndexed { aIdx, ann ->
                        val annSample = (((scene.startMs + ann.delayMs) * SAMPLE_RATE) / 1000L).toInt()
                        OfflineDocumentarySfxPack.addPenScratch(mix, annSample, gain = 0.15f * sfxMult, seed = scene.id * 31 + aIdx)
                    }
                }
                if (allowPopSounds && scene.style.emphasizedWords.isNotBlank()) {
                    val emphSet = scene.style.emphasizedWords
                        .split(",")
                        .map { it.trim().lowercase().replace(Regex("[^a-z0-9]"), "") }
                        .filter { it.isNotEmpty() }
                        .toSet()
                    scene.words.forEach { wt ->
                        val clean = wt.word.lowercase().replace(Regex("[^a-z0-9]"), "")
                        if (clean.isNotEmpty() && clean in emphSet) {
                            val wSample = ((wt.startMs * SAMPLE_RATE) / 1000L).toInt()
                            addStickerPop(mix, wSample, gain = 0.16f * sfxMult)
                        }
                    }
                }

                val startSample = ((scene.startMs * SAMPLE_RATE) / 1000L).toInt()
                val seed = scene.id * 97 + idx * 31 + 13

                // v14.7.0 Per-Panel Auto-SFX Hits synced to exact Guided-View voice-synced panel switches
                if (scene.guidedComicPanelPan && scene.style.comicPanelSwitchSfx && sfxMult > 0.01f) {
                    val panelCount = scene.style.comicPanelOrderCsv.trim()
                        .takeIf { it.isNotBlank() }
                        ?.split(",", " ", "-", ">")
                        ?.count { it.trim().toIntOrNull() != null }
                        ?.coerceIn(2, 6) ?: 3
                    val boundaries = com.sarim.smotion.render.ComicPanelDetector.computeVoiceSyncedBoundaries(
                        scene = scene,
                        count = panelCount,
                        sceneStart = scene.startMs,
                        sceneEnd = scene.endMs.coerceAtLeast(scene.startMs + 600L)
                    )
                    val lowerLine = scene.line.lowercase()
                    val isActionBeat = lowerLine.contains("punch") || lowerLine.contains("uppercut") ||
                        lowerLine.contains("smash") || lowerLine.contains("crash") || lowerLine.contains("blast") ||
                        lowerLine.contains("slam") || lowerLine.contains("hit ") || lowerLine.contains("explode")
                    for (k in 1 until panelCount) {
                        val bSample = ((boundaries[k] * SAMPLE_RATE) / 1000L).toInt()
                        if (isActionBeat && k == panelCount - 1) {
                            addComicPunchImpact(mix, bSample, gain = 0.24f * sfxMult)
                        } else {
                            addComicPageSnap(mix, bSample, gain = 0.19f * sfxMult)
                        }
                    }
                }

                // Opening documentary boom + crisp paper-rip hook whoosh on scene 0 when AUTO
                if (scene.sfxCue == SceneSfxCue.AUTO && idx == 0 && smartPlan[0]?.cue != SceneSfxCue.PAPER_TEAR_BOARD) {
                    addDramaticBoom(mix, startSample, gain = 0.34f * sfxMult)
                    addPaperRipWhoosh(mix, startSample + (SAMPLE_RATE * 0.08f).toInt(), gain = 0.24f * sfxMult)
                }

                val planned = if (scene.sfxCue == SceneSfxCue.AUTO) smartPlan[idx] else null
                val rawCue = when {
                    scene.sfxCue != SceneSfxCue.AUTO -> scene.sfxCue
                    smartPaperFoleyEnabled -> planned?.cue ?: SceneSfxCue.NONE
                    else -> if (idx == 0) SceneSfxCue.NONE else SceneSfxCue.PAPER_RIP
                }
                // v10.44 Anti-Repetition Foley Cooldown: space auto transition SFX at least 9.5s apart
                val cue = if (scene.sfxCue == SceneSfxCue.AUTO && idx > 0 && rawCue != SceneSfxCue.NONE) {
                    if (scene.startMs - lastAutoTransitionSfxMs < 9500L) {
                        SceneSfxCue.NONE
                    } else {
                        lastAutoTransitionSfxMs = scene.startMs
                        rawCue
                    }
                } else {
                    if (rawCue != SceneSfxCue.NONE) lastAutoTransitionSfxMs = scene.startMs
                    rawCue
                }
                val cueStartSample = startSample + (((planned?.offsetMs ?: 0L) * SAMPLE_RATE) / 1000L).toInt()

                when (cue) {
                    SceneSfxCue.NONE -> Unit
                    SceneSfxCue.PAPER_RIP -> {
                        if (allowPaperTactile && idx > 0) addPaperRipWhoosh(mix, cueStartSample, gain = 0.24f * sfxMult)
                        if (allowPopSounds) addStickerPop(mix, cueStartSample + (SAMPLE_RATE * 0.09f).toInt(), gain = 0.22f * sfxMult)
                    }
                    SceneSfxCue.PAPER_TEAR_BOARD -> {
                        PaperFoleySfxEngine.addBoardPaperTear(mix, cueStartSample, gain = 0.30f * sfxMult, seed = seed)
                    }
                    SceneSfxCue.PAPER_POP_STICKER -> if (foleySoundProfile == FoleySoundProfile.FULL_PAPER_FOLEY) {
                        PaperFoleySfxEngine.addPaperPopSticker(mix, cueStartSample, gain = 0.25f * sfxMult, seed = seed)
                    }
                    SceneSfxCue.PAPER_SLIDE_CARD -> {
                        PaperFoleySfxEngine.addPaperSlideCard(mix, cueStartSample, gain = 0.23f * sfxMult, seed = seed)
                    }
                    SceneSfxCue.PAPER_CRUMPLE_SNAP -> {
                        PaperFoleySfxEngine.addPaperCrumpleSnap(mix, cueStartSample, gain = 0.22f * sfxMult, seed = seed)
                    }
                    SceneSfxCue.PAPER_TAPE_ZIP -> {
                        PaperFoleySfxEngine.addPaperTapeZip(mix, cueStartSample, gain = 0.24f * sfxMult, seed = seed)
                    }
                    SceneSfxCue.PAPER_UNFOLD_MAP -> {
                        PaperFoleySfxEngine.addPaperUnfoldMap(mix, cueStartSample, gain = 0.24f * sfxMult, seed = seed)
                    }
                    SceneSfxCue.CAMERA_SHUTTER -> {
                        addCameraShutter(mix, startSample + (SAMPLE_RATE * 0.04f).toInt(), gain = 0.28f * sfxMult)
                    }
                    SceneSfxCue.TYPEWRITER_DING -> {
                        addTypewriterDing(mix, startSample + (SAMPLE_RATE * 0.05f).toInt(), gain = 0.22f * sfxMult)
                    }
                    SceneSfxCue.SCI_FI_PING -> {
                        addSciFiPing(mix, startSample + (SAMPLE_RATE * 0.05f).toInt(), gain = 0.22f * sfxMult)
                    }
                    SceneSfxCue.CHALK_SCRATCH -> {
                        addChalkScratch(mix, startSample + (SAMPLE_RATE * 0.04f).toInt(), gain = 0.20f * sfxMult)
                    }
                    SceneSfxCue.DRAMATIC_BOOM -> {
                        addDramaticBoom(mix, startSample, gain = 0.34f * sfxMult)
                    }
                    SceneSfxCue.CHALK_WRITING_LOOP -> {
                        addChalkWritingLoop(mix, startSample + (SAMPLE_RATE * 0.12f).toInt(), gain = 0.20f * sfxMult)
                    }
                    SceneSfxCue.MARKER_SQUEAK -> {
                        addMarkerSqueak(mix, startSample + (SAMPLE_RATE * 0.10f).toInt(), gain = 0.18f * sfxMult)
                    }
                    SceneSfxCue.WHOOSH_FAST -> {
                        addFastWhoosh(mix, startSample, gain = 0.28f * sfxMult)
                    }
                    SceneSfxCue.CLOCK_TICKING -> {
                        addClockTicking(mix, startSample, gain = 0.22f * sfxMult)
                    }
                    SceneSfxCue.HEARTBEAT_TENSE -> {
                        addHeartbeatTense(mix, startSample, gain = 0.30f * sfxMult)
                    }
                    SceneSfxCue.PAGE_FLIP -> {
                        addPageFlip(mix, cueStartSample, gain = 0.24f * sfxMult)
                    }
                    SceneSfxCue.GLITCH_STATIC -> {
                        addGlitchStatic(mix, startSample, gain = 0.18f * sfxMult)
                    }
                    SceneSfxCue.REVEAL_CHORD -> {
                        addRevealChord(mix, startSample, gain = 0.24f * sfxMult)
                    }
                    SceneSfxCue.ANCIENT_WAR_HORN -> {
                        addAncientWarHorn(mix, startSample, gain = 0.30f * sfxMult)
                    }
                    SceneSfxCue.TEMPLE_GONG -> {
                        addTempleGong(mix, startSample, gain = 0.28f * sfxMult)
                    }
                    SceneSfxCue.THUNDERBOLT_CRACK -> {
                        addThunderboltCrack(mix, startSample, gain = 0.32f * sfxMult)
                    }
                    SceneSfxCue.UNDERWORLD_DRONE -> {
                        addUnderworldDrone(mix, startSample, gain = 0.26f * sfxMult)
                    }
                    SceneSfxCue.COMIC_PUNCH_IMPACT -> {
                        addComicPunchImpact(mix, startSample, gain = 0.34f * sfxMult)
                    }
                    SceneSfxCue.LASER_REPULSOR_BLAST -> {
                        addLaserRepulsorBlast(mix, startSample, gain = 0.28f * sfxMult)
                    }
                    SceneSfxCue.ENERGY_POWERUP_CHARGE -> {
                        addEnergyPowerupCharge(mix, startSample, gain = 0.26f * sfxMult)
                    }
                    SceneSfxCue.COMIC_PAGE_SNAP -> {
                        addComicPageSnap(mix, cueStartSample, gain = 0.25f * sfxMult)
                    }
                    SceneSfxCue.AUTO -> Unit
                }

                // v10.25 Offline Studio Documentary SFX Pack: template-matched foley + hand-drawn annotation nib scratch
                when (scene.style.visualTemplate) {
                    "MAP_ROUTE_JOURNEY", "FOLDED_MAP_FOLIO" ->
                        OfflineDocumentarySfxPack.addCompassTick(mix, startSample + (SAMPLE_RATE * 0.12f).toInt(), gain = 0.16f * sfxMult)
                    "FILMSTRIP_CONTACT_SHEET", "ARCHED_FILM_GATE" ->
                        OfflineDocumentarySfxPack.addProjectorClick(mix, startSample, gain = 0.16f * sfxMult, seed = scene.id * 17)
                    "CIRCULAR_LENS_SPOTLIGHT" ->
                        OfflineDocumentarySfxPack.addNewsroomStamp(mix, startSample + (SAMPLE_RATE * 0.18f).toInt(), gain = 0.20f * sfxMult, seed = scene.id * 29)
                    "CINEMA_INTRO_TITLE", "OCTAGON_ARCHIVE_BADGE" ->
                        OfflineDocumentarySfxPack.addWaxSealPress(mix, startSample + (SAMPLE_RATE * 0.10f).toInt(), gain = 0.19f * sfxMult)
                }
                if (idx > 0 && scene.transitionType == com.sarim.smotion.model.SceneTransitionType.DIP_TO_BLACK) {
                    OfflineDocumentarySfxPack.addSuspenseRiser(mix, (startSample - (SAMPLE_RATE * 0.25f).toInt()).coerceAtLeast(0), gain = 0.16f * sfxMult)
                }
            }

            // Retention Motion Pack: a sound for every move the painter makes (same timings).
            if (retentionMotion) {
                scenes.forEachIndexed { idx, scene ->
                    // Title-card hook without a picture shows a title sheet instead of a headline strip.
                    val titleSheet = collageKitEnabled && CollageMotionKit.lookFor(scene, idx) == CollageMotionKit.Look.TITLE_CARD &&
                        scene.assets.none { it.role == com.sarim.smotion.model.AssetRole.MAIN_SUBJECT && it.importedUri != null }
                    val typewriter = scene.style.showHeadline && !titleSheet && RetentionMotionKit.wantsTypewriter(scene)
                    RetentionMotionKit.motionSfx(scene, idx, scenes.size, beatGrid, typewriter).forEach { (ms, kind) ->
                        val at = ((ms * SAMPLE_RATE) / 1000L).toInt()
                        when (kind) {
                            RetentionMotionKit.Sfx.THUMP -> addSoftThump(mix, at, gain = 0.20f * sfxMult)
                            RetentionMotionKit.Sfx.POP -> if (allowPopSounds) addStickerPop(mix, at, gain = 0.22f * sfxMult)
                            RetentionMotionKit.Sfx.MARKER -> if (allowPaperTactile) addMarkerSqueak(mix, at, gain = 0.16f * sfxMult)
                            RetentionMotionKit.Sfx.WHOOSH -> addFastWhoosh(mix, at, gain = 0.18f * sfxMult)
                            RetentionMotionKit.Sfx.UNFOLD -> if (allowPaperTactile) PaperFoleySfxEngine.addPaperUnfoldMap(mix, at, gain = 0.20f * sfxMult, seed = scene.id * 41 + 7)
                            RetentionMotionKit.Sfx.KEY -> if (allowPaperTactile) addTypeKeyClick(mix, at, gain = 0.10f * sfxMult, seed = at)
                            RetentionMotionKit.Sfx.BELL -> if (allowPaperTactile) addTypewriterDing(mix, at, gain = 0.16f * sfxMult)
                        }
                    }
                }
            }
        }

        // v15.0.0 Seamless Shorts Loop audio micro-fade (220ms cosine tail + 18ms head) to eliminate replay click
        if (scenes.lastOrNull()?.style?.shortsSeamlessLoop == true && totalSamples > 0) {
            val tailFadeSamples = min(totalSamples, (SAMPLE_RATE * 0.220).toInt())
            val startFade = totalSamples - tailFadeSamples
            for (k in 0 until tailFadeSamples) {
                val t = k.toDouble() / tailFadeSamples.coerceAtLeast(1).toDouble()
                val env = (0.5 * (1.0 + kotlin.math.cos(PI * t))).toFloat()
                mix[startFade + k] *= env
            }
            val headFadeSamples = min(totalSamples, (SAMPLE_RATE * 0.018).toInt())
            for (k in 0 until headFadeSamples) {
                val t = k.toDouble() / headFadeSamples.coerceAtLeast(1).toDouble()
                mix[k] *= (0.5 * (1.0 - kotlin.math.cos(PI * t))).toFloat()
            }
        }

        val pcm16 = com.sarim.smotion.nativecore.SmotionRustCore.mixAndSoftClipPcm(
            voice = mix,
            bgm = FloatArray(0),
            voiceGain = 1.0f,
            bgmGain = 0f,
            duckAmount = 0f
        )
        onStatus("Audio 4/4: Encoding master AAC track...")
        return encodeMonoPcmToAac(pcm16)
    }

    private fun addAncientWarHorn(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 1.45).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = (t / 0.25).coerceAtMost(1.0) * (1.0 - t / 1.45).coerceAtLeast(0.0)
            val freq = 92.0 - t * 6.0
            val sig = kotlin.math.sin(2.0 * kotlin.math.PI * freq * t) * 0.65 +
                kotlin.math.sin(2.0 * kotlin.math.PI * freq * 2.0 * t) * 0.25 +
                kotlin.math.sin(2.0 * kotlin.math.PI * freq * 3.0 * t) * 0.12
            mix[pos] += (sig * env * gain).toFloat()
        }
    }

    private fun addTempleGong(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 1.8).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = kotlin.math.exp(-t * 2.1)
            val sig = kotlin.math.sin(2.0 * kotlin.math.PI * 196.0 * t) * 0.5 +
                kotlin.math.sin(2.0 * kotlin.math.PI * 297.0 * t) * 0.3 +
                kotlin.math.sin(2.0 * kotlin.math.PI * 518.0 * t) * 0.2
            mix[pos] += (sig * env * gain).toFloat()
        }
    }

    private fun addThunderboltCrack(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 1.1).toInt()
        var seed = 1337L
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = (seed.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            val crack = if (t < 0.12) noise * (1.0 - t / 0.12) else 0.0
            val rumble = kotlin.math.sin(2.0 * kotlin.math.PI * 48.0 * t) * kotlin.math.exp(-t * 2.8)
            mix[pos] += ((crack * 0.7 + rumble * 0.6) * gain).toFloat()
        }
    }

    private fun addUnderworldDrone(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 2.0).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = kotlin.math.sin((t / 2.0) * kotlin.math.PI).coerceAtLeast(0.0)
            val sig = kotlin.math.sin(2.0 * kotlin.math.PI * 52.0 * t) * 0.6 +
                kotlin.math.sin(2.0 * kotlin.math.PI * 55.5 * t) * 0.4
            mix[pos] += (sig * env * gain).toFloat()
        }
    }

    private fun addComicPunchImpact(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.35).toInt()
        var seed = 4242L
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = (seed.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            val snap = if (t < 0.04) noise * (1.0 - t / 0.04) else 0.0
            val thud = kotlin.math.sin(2.0 * kotlin.math.PI * (120.0 - t * 240.0).coerceAtLeast(38.0) * t) * kotlin.math.exp(-t * 14.0)
            mix[pos] += ((snap * 0.55 + thud * 0.85) * gain).toFloat()
        }
    }

    private fun addLaserRepulsorBlast(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.65).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = kotlin.math.exp(-t * 4.5)
            val freq = 1480.0 * kotlin.math.exp(-t * 3.8) + 180.0
            val sig = kotlin.math.sin(2.0 * kotlin.math.PI * freq * t) * 0.7 +
                kotlin.math.sin(2.0 * kotlin.math.PI * freq * 1.5 * t) * 0.3
            mix[pos] += (sig * env * gain).toFloat()
        }
    }

    private fun addEnergyPowerupCharge(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 1.25).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = (t / 0.9).coerceAtMost(1.0) * (1.0 - ((t - 0.95) / 0.3).coerceIn(0.0, 1.0))
            val freq = 140.0 + t * 520.0
            val sig = kotlin.math.sin(2.0 * kotlin.math.PI * freq * t) * 0.6 +
                kotlin.math.sin(2.0 * kotlin.math.PI * freq * 2.0 * t) * 0.25
            mix[pos] += (sig * env * gain).toFloat()
        }
    }

    private fun addComicPageSnap(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.22).toInt()
        var seed = 9001L
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos >= mix.size) break
            val t = i.toDouble() / SAMPLE_RATE
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = (seed.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            val env = kotlin.math.sin((t / 0.22) * kotlin.math.PI).coerceAtLeast(0.0)
            mix[pos] += (noise * env * gain).toFloat()
        }
    }

    private fun addPaperRipWhoosh(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.18f).toInt()
        val rng = Random(startIdx + 17)
        var lp = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            val env = sin(t * PI).toFloat() * exp(-2.2 * t).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.65f + noise * 0.35f
            val hp = noise - lp
            mix[pos] += hp * env * gain
        }
    }

    /** Low soft body thump for camera punch-ins (~90 ms). */
    private fun addSoftThump(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.09f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 62f + 40f * exp(-40.0 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * exp(-30.0 * t).toFloat() * gain
        }
    }

    /** One typewriter key strike (~18 ms noise click). */
    private fun addTypeKeyClick(mix: FloatArray, startIdx: Int, gain: Float, seed: Int) {
        val len = (SAMPLE_RATE * 0.018f).toInt()
        val rng = Random(seed)
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            mix[pos] += (rng.nextFloat() * 2f - 1f) * exp(-9.0 * t).toFloat() * gain
        }
    }

    private fun addStickerPop(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.065f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 320f + 540f * exp(-32.0 * t).toFloat()
            val env = exp(-48.0 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun addCameraShutter(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.055f).toInt()
        val rng = Random(startIdx + 31)
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            // Crisp two-click mechanical shutter envelope
            val click1 = exp(-40.0 * t).toFloat()
            val click2 = if (t > 0.45f) exp(-45.0 * (t - 0.45f)).toFloat() else 0f
            val noise = rng.nextFloat() * 2f - 1f
            mix[pos] += noise * (click1 + click2 * 0.8f) * gain
        }
    }

    private fun addTypewriterDing(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.32f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-9.5 * t).toFloat()
            val bell = sin(2.0 * PI * 1880.0 * t) * 0.65 + sin(2.0 * PI * 3760.0 * t) * 0.35
            mix[pos] += bell.toFloat() * env * gain
        }
    }

    private fun addSciFiPing(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.26f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 880.0 + 440.0 * exp(-18.0 * t)
            val env = sin(min(1.0, t * 50.0) * PI * 0.5).toFloat() * exp(-10.0 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun addChalkScratch(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.22f).toInt()
        val rng = Random(startIdx + 73)
        var prev = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            val env = sin(t * PI).toFloat() * (0.6f + 0.4f * sin(t * 18.0).toFloat())
            val raw = rng.nextFloat() * 2f - 1f
            val hp = raw - prev * 0.82f
            prev = raw
            mix[pos] += hp * env * gain
        }
    }

    private fun addDramaticBoom(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.55f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 42.0 + 78.0 * exp(-9.0 * t)
            val env = sin(min(1.0, t * 90.0) * PI * 0.5).toFloat() * exp(-4.8 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun enhanceDocumentaryVoice(raw: FloatArray): FloatArray {
        // v13.2.1: True envelope-following documentary broadcast compressor (10ms attack / 120ms release)
        // Replaces instantaneous sample-by-sample waveshaping that caused metallic distortion.
        val out = FloatArray(raw.size)
        val hpAlpha = 0.990f
        val attackCoeff = exp(-1.0 / (0.010 * SAMPLE_RATE)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.120 * SAMPLE_RATE)).toFloat()
        val threshold = 0.26f
        val invRatio = 1f / 2.2f

        var prevIn = 0f
        var prevOut = 0f
        var env = 0f
        var sumSq = 0.0
        for (i in raw.indices) {
            val hp = hpAlpha * (prevOut + raw[i] - prevIn)
            prevIn = raw[i]
            prevOut = hp

            val level = abs(hp)
            env = if (level > env) {
                attackCoeff * env + (1f - attackCoeff) * level
            } else {
                releaseCoeff * env + (1f - releaseCoeff) * level
            }
            val compGain = if (env > threshold) {
                (threshold + (env - threshold) * invRatio) / env
            } else {
                1f
            }
            val comp = hp * compGain
            out[i] = comp
            sumSq += (comp * comp).toDouble()
        }
        val rms = kotlin.math.sqrt(sumSq / max(1, out.size)).toFloat()
        val gain = if (rms > 0.005f) (0.18f / rms).coerceIn(0.65f, 2.4f) else 1.0f
        for (i in out.indices) {
            var v = out[i] * gain
            val a = abs(v)
            if (a > 0.90f) {
                val excess = a - 0.90f
                val limited = 0.90f + 0.06f * (excess / (1f + excess * 4f))
                v = if (v >= 0f) limited else -limited
            }
            out[i] = v.coerceIn(-0.96f, 0.96f)
        }
        return out
    }

    private fun addChalkWritingLoop(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 1.15f).toInt()
        val rng = Random(startIdx + 101)
        var prev = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val strokePulse = (0.45f + 0.55f * sin(2.0 * PI * 6.5 * t).toFloat()).coerceAtLeast(0f)
            val fade = sin(min(1f, i.toFloat() / len) * PI).toFloat()
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.86f
            prev = n
            mix[pos] += hp * strokePulse * fade * gain
        }
    }

    private fun addMarkerSqueak(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.45f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 2400.0 + 480.0 * sin(2.0 * PI * 9.0 * t)
            val env = sin(min(1f, i.toFloat() / len) * PI).toFloat() * exp(-2.5 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun addFastWhoosh(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.28f).toInt()
        val rng = Random(startIdx + 211)
        var lp = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val f = i.toFloat() / len
            val env = sin(f * PI).toFloat()
            val cutoff = 0.08f + 0.55f * env
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * cutoff
            mix[pos] += lp * env * gain
        }
    }

    private fun addClockTicking(mix: FloatArray, startIdx: Int, gain: Float) {
        for (tick in 0 until 3) {
            val offset = startIdx + (tick * SAMPLE_RATE * 0.5f).toInt()
            val len = (SAMPLE_RATE * 0.03f).toInt()
            val freq = if (tick % 2 == 0) 1450.0 else 1180.0
            for (i in 0 until len) {
                val pos = offset + i
                if (pos !in mix.indices) break
                val t = i.toFloat() / SAMPLE_RATE
                val env = exp(-120.0 * t).toFloat()
                mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
            }
        }
    }

    private fun addHeartbeatTense(mix: FloatArray, startIdx: Int, gain: Float) {
        val beats = listOf(0f, 0.24f)
        for (b in beats) {
            val offset = startIdx + (b * SAMPLE_RATE).toInt()
            val len = (SAMPLE_RATE * 0.18f).toInt()
            for (i in 0 until len) {
                val pos = offset + i
                if (pos !in mix.indices) break
                val t = i.toFloat() / SAMPLE_RATE
                val freq = 58.0 + 35.0 * exp(-25.0 * t)
                val env = exp(-14.0 * t).toFloat()
                mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
            }
        }
    }

    private fun addPageFlip(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.20f).toInt()
        val rng = Random(startIdx + 307)
        var lp = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val f = i.toFloat() / len
            val env = sin(f * PI).toFloat() * (0.7f + 0.3f * sin(f * 20.0).toFloat())
            val n = rng.nextFloat() * 2f - 1f
            lp = lp * 0.5f + n * 0.5f
            mix[pos] += (n - lp) * env * gain
        }
    }

    private fun addGlitchStatic(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.12f).toInt()
        val rng = Random(startIdx + 409)
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val gate = if ((i / 600) % 2 == 0) 1f else 0.15f
            mix[pos] += (rng.nextFloat() * 2f - 1f) * gate * gain
        }
    }

    private fun addRevealChord(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.75f).toInt()
        val freqs = doubleArrayOf(261.63, 329.63, 392.00, 523.25)
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val env = sin(min(1.0, t * 25.0) * PI * 0.5).toFloat() * exp(-3.4 * t).toFloat()
            var chord = 0.0
            for (f in freqs) chord += sin(2.0 * PI * f * t) * 0.25
            mix[pos] += chord.toFloat() * env * gain
        }
    }

    internal fun decodeAudioToMono44100(
        context: Context,
        uri: Uri,
        maxOutSamples: Int,
        startOffsetMs: Long = 0L
    ): FloatArray? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    track = i
                    format = f
                    break
                }
            }
            if (track < 0 || format == null) return null
            extractor.selectTrack(track)
            val offsetUs = startOffsetMs.coerceAtLeast(0L) * 1000L
            if (offsetUs > 0L) {
                extractor.seekTo(offsetUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else SAMPLE_RATE
            var srcCh = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()

            val out = FloatArray(maxOutSamples)
            var outCursor = 0
            var prev3 = 0f
            var prev2 = 0f
            var prev1 = 0f
            var hasTail = false
            var srcPos = 0.0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var eosStallTries = 0

            while (!outputDone && outCursor < maxOutSamples) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(2000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)
                        if (buf != null) {
                            val sz = extractor.readSampleData(buf, 0)
                            if (sz < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                var drainedAny = false
                while (!outputDone && outCursor < maxOutSamples) {
                    val outIdx = decoder.dequeueOutputBuffer(info, if (drainedAny) 0 else 2000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            drainedAny = true
                            val nf = decoder.outputFormat
                            if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) srcRate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) srcCh = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        outIdx >= 0 -> {
                            drainedAny = true
                            val outBuf = decoder.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0 && (offsetUs <= 0L || info.presentationTimeUs >= offsetUs)) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                val shorts = ShortArray(sb.remaining())
                                sb.get(shorts)
                                val ch = max(1, srcCh)
                                val frameCount = shorts.size / ch
                                if (frameCount > 0) {
                                    val mono = FloatArray(frameCount)
                                    val invCh = 1f / (ch * 32768f)
                                    for (f in 0 until frameCount) {
                                        var sum = 0f
                                        val baseIdx = f * ch
                                        for (c in 0 until ch) sum += shorts[baseIdx + c]
                                        mono[f] = sum * invCh
                                    }
                                    if (srcRate == SAMPLE_RATE) {
                                        val copyLen = min(frameCount, maxOutSamples - outCursor)
                                        System.arraycopy(mono, 0, out, outCursor, copyLen)
                                        outCursor += copyLen
                                    } else {
                                        // v13.2.1: Exact 3-sample-carryover Catmull-Rom cubic interpolation (zero drift, zero chunk clicks)
                                        if (!hasTail) {
                                            prev3 = mono[0]
                                            prev2 = mono[0]
                                            prev1 = mono[0]
                                            srcPos = 2.0
                                            hasTail = true
                                        }
                                        val ext = FloatArray(frameCount + 3)
                                        ext[0] = prev3
                                        ext[1] = prev2
                                        ext[2] = prev1
                                        System.arraycopy(mono, 0, ext, 3, frameCount)
                                        val step = srcRate.toDouble() / SAMPLE_RATE.toDouble()
                                        val limit = frameCount.toDouble()
                                        while (srcPos < limit && outCursor < maxOutSamples) {
                                            val base = srcPos.toInt()
                                            val i1 = base + 1
                                            val t = (srcPos - base).toFloat()
                                            val y0 = ext[i1 - 1]
                                            val y1 = ext[i1]
                                            val y2 = ext[i1 + 1]
                                            val y3 = ext[i1 + 2]
                                            val a0 = -0.5f * y0 + 1.5f * y1 - 1.5f * y2 + 0.5f * y3
                                            val a1 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3
                                            val a2 = -0.5f * y0 + 0.5f * y2
                                            val sample = (((a0 * t + a1) * t + a2) * t + y1).coerceIn(-1f, 1f)
                                            out[outCursor++] = sample
                                            srcPos += step
                                        }
                                        srcPos -= limit
                                        prev3 = ext[frameCount]
                                        prev2 = ext[frameCount + 1]
                                        prev1 = ext[frameCount + 2]
                                    }
                                }
                            }
                            decoder.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                        else -> break
                    }
                }
                if (inputDone && !drainedAny) {
                    if (++eosStallTries >= 60) outputDone = true
                } else {
                    eosStallTries = 0
                }
            }
            val decoded = out.copyOf(outCursor)
            if (decoded.isNotEmpty() && srcRate in 8000 until SAMPLE_RATE) {
                // v13.2.1: 2-pole Butterworth anti-aliasing low-pass after upsampling (e.g. 24kHz -> 44.1kHz)
                val fc = (srcRate * 0.44).coerceIn(3500.0, 19000.0)
                val omega = 2.0 * PI * fc / SAMPLE_RATE.toDouble()
                val sn = sin(omega)
                val cs = kotlin.math.cos(omega)
                val alpha = sn / kotlin.math.sqrt(2.0)
                val a0 = 1.0 + alpha
                val b0 = ((1.0 - cs) / 2.0) / a0
                val b1 = (1.0 - cs) / a0
                val b2 = ((1.0 - cs) / 2.0) / a0
                val a1 = (-2.0 * cs) / a0
                val a2 = (1.0 - alpha) / a0
                var x1 = 0.0
                var x2 = 0.0
                var y1 = 0.0
                var y2 = 0.0
                for (i in decoded.indices) {
                    val x0 = decoded[i].toDouble()
                    val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                    x2 = x1
                    x1 = x0
                    y2 = y1
                    y1 = y0
                    decoded[i] = y0.toFloat().coerceIn(-1f, 1f)
                }
            }
            decoded
        } catch (_: Throwable) {
            null
        } finally {
            try { decoder?.stop(); decoder?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }

    internal fun encodeFloatPcmToAac(pcm: FloatArray): EncodedAacTrack? {
        val shorts = com.sarim.smotion.nativecore.SmotionRustCore.mixAndSoftClipPcm(
            voice = pcm,
            bgm = FloatArray(0),
            voiceGain = 1.0f,
            bgmGain = 0f,
            duckAmount = 0f
        )
        return encodeMonoPcmToAac(shorts)
    }

    internal fun encodeMonoPcmToAac(pcm: ShortArray): EncodedAacTrack? {
        var encoder: MediaCodec? = null
        return try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                SAMPLE_RATE,
                CHANNEL_COUNT
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val encodedSamples = mutableListOf<EncodedAacSample>()
            var outFormat: MediaFormat? = null
            val info = MediaCodec.BufferInfo()
            var sampleOffset = 0
            var inputDone = false
            var outputDone = false
            var eosStallTries = 0

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(2000)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val remaining = pcm.size - sampleOffset
                            if (remaining <= 0) {
                                encoder.queueInputBuffer(
                                    inIdx, 0, 0,
                                    (sampleOffset.toLong() * 1_000_000L) / SAMPLE_RATE,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val chunk = min(remaining, min(4096, inBuf.capacity() / 2))
                                val ptsUs = (sampleOffset.toLong() * 1_000_000L) / SAMPLE_RATE
                                inBuf.order(ByteOrder.LITTLE_ENDIAN)
                                for (i in 0 until chunk) {
                                    inBuf.putShort(pcm[sampleOffset + i])
                                }
                                sampleOffset += chunk
                                encoder.queueInputBuffer(inIdx, 0, chunk * 2, ptsUs, 0)
                            }
                        }
                    }
                }

                var drainedAny = false
                while (!outputDone) {
                    val outIdx = encoder.dequeueOutputBuffer(info, if (drainedAny) 0 else 2000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            drainedAny = true
                            outFormat = encoder.outputFormat
                        }
                        outIdx >= 0 -> {
                            drainedAny = true
                            val outBuf = encoder.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val bytes = ByteArray(info.size)
                                outBuf.get(bytes)
                                encodedSamples.add(EncodedAacSample(bytes, info.presentationTimeUs, info.flags))
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                        else -> break
                    }
                }
                if (inputDone && !drainedAny) {
                    if (++eosStallTries >= 60) outputDone = true
                } else {
                    eosStallTries = 0
                }
            }

            val finalFmt = outFormat ?: return null
            EncodedAacTrack(finalFmt, encodedSamples)
        } catch (_: Throwable) {
            null
        } finally {
            try { encoder?.stop(); encoder?.release() } catch (_: Throwable) {}
        }
    }
}
