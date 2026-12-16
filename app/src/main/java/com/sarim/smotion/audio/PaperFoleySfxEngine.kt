package com.sarim.smotion.audio

import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.FoleySoundProfile
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * v9.7 Tactile Paper Foley Synthesizer & Smart Non-Repetitive Auto-Director.
 *
 * Synthesizes 6 distinct, organic paper sounds (Board Paper Tear, Sticker Pop,
 * Card Slide, Crumple Crinkle, Tape Rip, Map Unfold) with per-scene seed timbre
 * variation so no two paper hits sound robotic.
 *
 * The Smart Auto-Director places paper sounds ONLY where they feel natural and
 * high-impact (board reveals, new item pops, page turns, tape slides) while
 * enforcing cooldown spacing and anti-repetition rules.
 */
object PaperFoleySfxEngine {

    private const val SAMPLE_RATE = AudioMixerTranscoder.SAMPLE_RATE

    data class PlannedPaperCue(
        val cue: SceneSfxCue,
        val offsetMs: Long,
        val gain: Float,
        val seed: Int
    )

    /**
     * Plans non-repetitive, context-best paper foley cues across all AUTO scenes.
     * Returns a map of scene index -> PlannedPaperCue (omitting scenes that should stay clean).
     */
    fun planSmartAutoFoley(scenes: List<SceneBeat>, foleyProfile: FoleySoundProfile = FoleySoundProfile.NO_POP_SOUNDS): Map<Int, PlannedPaperCue> {
        val result = mutableMapOf<Int, PlannedPaperCue>()
        var lastPaperCue: SceneSfxCue? = null
        var lastPaperTimeMs = -10_000L
        var consecutivePaperCount = 0

        scenes.forEachIndexed { idx, scene ->
            if (scene.sfxCue != SceneSfxCue.AUTO) return@forEachIndexed

            val seed = scene.id * 97 + idx * 31 + 13
            val hasBoard = scene.boardSurface != BoardSurface.NONE
            val hasResolvedVisual = scene.assets.any { it.importedUri != null }
            val hasOverlay = scene.graphicOverlay != VoxGraphicOverlay.NONE
            val isChapterOrComic = scene.chapterTitle.isNotBlank() || scene.guidedComicPanelPan
            val elapsedSinceLast = scene.startMs - lastPaperTimeMs

            // Priority 1: Guaranteed Board Paper-Tear Reveal whenever a board appears!
            if (hasBoard) {
                result[idx] = PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_TEAR_BOARD,
                    offsetMs = 0L,
                    gain = 0.30f,
                    seed = seed
                )
                lastPaperCue = SceneSfxCue.PAPER_TEAR_BOARD
                lastPaperTimeMs = scene.startMs
                consecutivePaperCount = 1
                return@forEachIndexed
            }

            // Scene 0 opening hook: subtle sticker pop if visual pops in (AudioMixer handles opening boom)
            if (idx == 0) {
                if (foleyProfile == FoleySoundProfile.FULL_PAPER_FOLEY && hasResolvedVisual && (scene.animation == MotionPreset.POP_IN || scene.animation == MotionPreset.COLLAGE_BURST)) {
                    result[idx] = PlannedPaperCue(
                        cue = SceneSfxCue.PAPER_POP_STICKER,
                        offsetMs = 180L,
                        gain = 0.22f,
                        seed = seed
                    )
                    lastPaperCue = SceneSfxCue.PAPER_POP_STICKER
                    lastPaperTimeMs = scene.startMs + 180L
                    consecutivePaperCount = 1
                }
                return@forEachIndexed
            }

            // Anti-repetition breathing room:
            // - Never play more than 2 paper foley scenes in a row
            // - Enforce at least 2.4s cooldown between automatic paper sounds
            val minCooldownMs = if (scene.guidedComicPanelPan) 1500L else 2400L
            if (consecutivePaperCount >= 2 || elapsedSinceLast < minCooldownMs) {
                consecutivePaperCount = 0
                return@forEachIndexed
            }

            // Context-best candidate selection
            val comicLineLower = scene.line.lowercase()
            val candidate: PlannedPaperCue? = when {
                scene.guidedComicPanelPan -> {
                    val comicCue = when {
                        comicLineLower.contains("punch") || comicLineLower.contains("smash") ||
                            comicLineLower.contains("crash") || comicLineLower.contains("hit ") ||
                            comicLineLower.contains("slam") || comicLineLower.contains("attack") ->
                            SceneSfxCue.COMIC_PUNCH_IMPACT
                        comicLineLower.contains("laser") || comicLineLower.contains("zap") ||
                            comicLineLower.contains("blast") || comicLineLower.contains("energy") ||
                            comicLineLower.contains("spider-sense") ->
                            SceneSfxCue.LASER_REPULSOR_BLAST
                        comicLineLower.contains("reveal") || comicLineLower.contains("betray") ||
                            comicLineLower.contains("secret") || comicLineLower.contains("kill") ||
                            comicLineLower.contains("shock") || comicLineLower.contains("twist") ->
                            SceneSfxCue.DRAMATIC_BOOM
                        else -> SceneSfxCue.COMIC_PAGE_SNAP
                    }
                    PlannedPaperCue(
                        cue = comicCue,
                        offsetMs = 15L,
                        gain = if (comicCue == SceneSfxCue.COMIC_PUNCH_IMPACT) 0.30f else 0.25f,
                        seed = seed
                    )
                }
                isChapterOrComic -> PlannedPaperCue(
                    cue = SceneSfxCue.PAGE_FLIP,
                    offsetMs = 20L,
                    gain = 0.24f,
                    seed = seed
                )
                scene.transitionType == SceneTransitionType.SPIRAL_NOTEBOOK_CURL ||
                    scene.animation == MotionPreset.KRAFT_ENVELOPE_REVEAL || scene.animation == MotionPreset.POPUP_BOOK_FOLD || scene.animation == MotionPreset.PULL_TAB_REVEAL -> PlannedPaperCue(
                    cue = SceneSfxCue.PAGE_FLIP,
                    offsetMs = 0L,
                    gain = 0.25f,
                    seed = seed
                )
                scene.transitionType == SceneTransitionType.TORN_WINDOW_PEEK ||
                    scene.transitionType == SceneTransitionType.PAPER_PORTAL_ZOOM -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_RIP,
                    offsetMs = 0L,
                    gain = 0.24f,
                    seed = seed
                )
                scene.animation == MotionPreset.CRUMPLED_PAPER_UNFOLD ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_CRUMPLE ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_COLLAGE_BURST -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_CRUMPLE_SNAP,
                    offsetMs = 0L,
                    gain = 0.26f,
                    seed = seed
                )
                scene.transitionType == SceneTransitionType.TORN_PAPER_PAGE_PEEL -> PlannedPaperCue(
                    cue = SceneSfxCue.PAGE_FLIP,
                    offsetMs = 0L,
                    gain = 0.25f,
                    seed = seed
                )
                scene.transitionType == SceneTransitionType.TORN_PAPER_TAPE_UNPEEL ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR ||
                    scene.transitionType == SceneTransitionType.PAPER_WIPE -> PlannedPaperCue(
                    cue = if (lastPaperCue == SceneSfxCue.PAPER_TAPE_ZIP) SceneSfxCue.PAPER_RIP else SceneSfxCue.PAPER_TAPE_ZIP,
                    offsetMs = 0L,
                    gain = 0.24f,
                    seed = seed
                )
                scene.transitionType == SceneTransitionType.TORN_PAPER_CENTER_RIP ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_STRIPS ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_VERTICAL_RIP ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_QUAD_SHUTTER ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_BURNT_PARCHMENT ||
                    scene.transitionType == SceneTransitionType.TORN_PAPER_PINHOLE_TEAR -> PlannedPaperCue(
                    cue = if (lastPaperCue == SceneSfxCue.PAPER_TEAR_BOARD) SceneSfxCue.PAPER_RIP else SceneSfxCue.PAPER_TEAR_BOARD,
                    offsetMs = 0L,
                    gain = 0.26f,
                    seed = seed
                )
                scene.animation == MotionPreset.TORN_PAPER_SLAP_DOWN -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_POP_STICKER,
                    offsetMs = 90L,
                    gain = 0.25f,
                    seed = seed
                )
                scene.animation == MotionPreset.TORN_PAPER_REVEAL ||
                    scene.animation == MotionPreset.TORN_PAPER_ACCORDION_FOLD ||
                    scene.animation == MotionPreset.TORN_PAPER_FLIP_IN -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_UNFOLD_MAP,
                    offsetMs = 40L,
                    gain = 0.24f,
                    seed = seed
                )
                hasResolvedVisual && (scene.animation == MotionPreset.POP_IN || scene.animation == MotionPreset.COLLAGE_BURST) -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_POP_STICKER,
                    offsetMs = 110L,
                    gain = 0.24f,
                    seed = seed
                )
                scene.animation == MotionPreset.SLIDE_TAPE || scene.transitionType == SceneTransitionType.WHIP_PAN_SLIDE -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_SLIDE_CARD,
                    offsetMs = 40L,
                    gain = 0.22f,
                    seed = seed
                )
                scene.graphicOverlay == VoxGraphicOverlay.WORLD_MAP_ROUTE ||
                    scene.graphicOverlay == VoxGraphicOverlay.TIMELINE_ERAS ||
                    scene.graphicOverlay == VoxGraphicOverlay.RED_STRING_BOARD -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_UNFOLD_MAP,
                    offsetMs = 70L,
                    gain = 0.22f,
                    seed = seed
                )
                hasOverlay && (scene.endMs - scene.startMs) >= 3200L -> PlannedPaperCue(
                    cue = SceneSfxCue.PAPER_CRUMPLE_SNAP,
                    offsetMs = 140L,
                    gain = 0.20f,
                    seed = seed
                )
                else -> null
            }

            val filteredCandidate = candidate?.takeUnless { c ->
                when (foleyProfile) {
                    FoleySoundProfile.NO_POP_SOUNDS -> c.cue == SceneSfxCue.PAPER_POP_STICKER
                    FoleySoundProfile.CLEAN_CINEMATIC -> c.cue in setOf(
                        SceneSfxCue.PAPER_POP_STICKER,
                        SceneSfxCue.PAPER_CRUMPLE_SNAP,
                        SceneSfxCue.PAPER_TAPE_ZIP,
                        SceneSfxCue.PAPER_SLIDE_CARD,
                        SceneSfxCue.PAPER_UNFOLD_MAP,
                        SceneSfxCue.PAPER_TEAR_BOARD
                    )
                    FoleySoundProfile.COMIC_ACTION_ONLY -> c.cue !in setOf(
                        SceneSfxCue.COMIC_PUNCH_IMPACT,
                        SceneSfxCue.LASER_REPULSOR_BLAST,
                        SceneSfxCue.ENERGY_POWERUP_CHARGE,
                        SceneSfxCue.COMIC_PAGE_SNAP,
                        SceneSfxCue.DRAMATIC_BOOM,
                        SceneSfxCue.WHOOSH_FAST,
                        SceneSfxCue.REVEAL_CHORD
                    )
                    FoleySoundProfile.FULL_PAPER_FOLEY -> false
                }
            }

            // Never play the exact same paper sound back-to-back
            if (filteredCandidate != null && filteredCandidate.cue != lastPaperCue) {
                result[idx] = filteredCandidate
                lastPaperCue = filteredCandidate.cue
                lastPaperTimeMs = scene.startMs + candidate.offsetMs
                consecutivePaperCount++
            } else {
                consecutivePaperCount = 0
            }
        }
        return result
    }

    /**
     * Synthesizes a long, crisp, fibrous paper-tearing rip (0.46s) synced to the
     * board paper-tear reveal animation. Uses band-shaped noise with realistic
     * irregular fiber-snap bursts.
     */
    fun addBoardPaperTear(mix: FloatArray, startIdx: Int, gain: Float, seed: Int = 41) {
        val durSec = 0.44 + ((seed % 7) * 0.015)
        val len = (SAMPLE_RATE * durSec).toInt()
        var rng = (seed * 2654435761L) and 0x7fffffffL
        var lp1 = 0.0
        var lp2 = 0.0
        val alphaHi = 0.24 + ((seed % 5) * 0.025)
        val alphaLo = 0.045

        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos < 0 || pos >= mix.size) continue
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / durSec

            rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
            val white = (rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0

            // Band-pass paper texture (removes muddy sub-bass, keeps crispy 1.5kHz-6kHz fibers)
            lp1 += alphaHi * (white - lp1)
            lp2 += alphaLo * (white - lp2)
            val band = lp1 - lp2

            // Organic tearing envelope: quick grab -> jagged fibrous rip -> clean finish snap
            val env = (p / 0.08).coerceAtMost(1.0) * (1.0 - ((p - 0.12) / 0.88).coerceAtLeast(0.0))
            val fiberFlutter = 0.58 + 0.42 * sin(2.0 * PI * (26.0 + (seed % 11)) * t + sin(t * 70.0))
            val microBurst = if ((i / 210 + seed) % 5 == 0) 1.35 else 0.85

            mix[pos] += (band * env * fiberFlutter * microBurst * gain * 1.45).toFloat()
        }
    }

    /**
     * Tactile hollow paper pop + crisp corner flick (~0.13s) for when a sticker,
     * cutout, or new visual element pops onto screen.
     */
    fun addPaperPopSticker(mix: FloatArray, startIdx: Int, gain: Float, seed: Int = 17) {
        val len = (SAMPLE_RATE * 0.14).toInt()
        var rng = (seed * 1103515245L + 777L) and 0x7fffffffL
        var lp = 0.0
        val baseFreq = 210.0 + (seed % 5) * 18.0

        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos < 0 || pos >= mix.size) continue
            val t = i.toDouble() / SAMPLE_RATE

            // Hollow papery "bloop/pop" resonance sweeping upward fast
            val freq = baseFreq + 340.0 * (1.0 - exp(-t * 38.0))
            val body = sin(2.0 * PI * freq * t) * exp(-t * 34.0)

            // Crisp paper flick transient at the front
            rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
            val white = (rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            lp += 0.30 * (white - lp)
            val flick = (white - lp) * exp(-t * 55.0) * 0.65

            mix[pos] += ((body * 0.72 + flick) * gain).toFloat()
        }
    }

    /**
     * Smooth paper-on-paper friction glide (~0.24s) for cards and cutouts sliding in.
     */
    fun addPaperSlideCard(mix: FloatArray, startIdx: Int, gain: Float, seed: Int = 29) {
        val len = (SAMPLE_RATE * 0.24).toInt()
        var rng = (seed * 636413622L + 99L) and 0x7fffffffL
        var lp1 = 0.0
        var lp2 = 0.0

        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos < 0 || pos >= mix.size) continue
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.24

            rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
            val white = (rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            val cut = 0.14 + 0.18 * sin(PI * p)
            lp1 += cut * (white - lp1)
            lp2 += 0.04 * (white - lp2)
            val brush = lp1 - lp2

            val env = sin(PI * p) * sin(PI * p)
            mix[pos] += (brush * env * gain * 1.35).toFloat()
        }
    }

    /**
     * Dry, crisp paper crumple / crinkle burst (~0.22s) for emphasis beats & callouts.
     */
    fun addPaperCrumpleSnap(mix: FloatArray, startIdx: Int, gain: Float, seed: Int = 53) {
        val len = (SAMPLE_RATE * 0.22).toInt()
        var rng = (seed * 1664525L + 1013904223L) and 0x7fffffffL
        var prev = 0.0

        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos < 0 || pos >= mix.size) continue
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.22

            rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
            val white = (rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            val hp = white - prev * 0.82
            prev = white

            // 3 crisp dry crinkle spikes
            val spike = exp(-((p - 0.18) * 14.0) * ((p - 0.18) * 14.0)) +
                0.85 * exp(-((p - 0.52) * 16.0) * ((p - 0.52) * 16.0)) +
                0.65 * exp(-((p - 0.80) * 18.0) * ((p - 0.80) * 18.0))

            mix[pos] += (hp * spike * gain * 0.72).toFloat()
        }
    }

    /**
     * Sharp masking-tape peel zip (~0.19s) for pinned photos and collage wipes.
     */
    fun addPaperTapeZip(mix: FloatArray, startIdx: Int, gain: Float, seed: Int = 67) {
        val len = (SAMPLE_RATE * 0.19).toInt()
        var rng = (seed * 214013L + 2531011L) and 0x7fffffffL
        var prev = 0.0

        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos < 0 || pos >= mix.size) continue
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.19

            rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
            val white = (rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            val hp = white - prev * 0.90
            prev = white

            val zipMod = 0.5 + 0.5 * sin(2.0 * PI * (120.0 + p * 180.0) * t)
            val env = (p / 0.12).coerceAtMost(1.0) * (1.0 - p)
            mix[pos] += (hp * zipMod * env * gain * 0.95).toFloat()
        }
    }

    /**
     * Airy map/blueprint unfolding spread (~0.32s).
     */
    fun addPaperUnfoldMap(mix: FloatArray, startIdx: Int, gain: Float, seed: Int = 83) {
        val len = (SAMPLE_RATE * 0.32).toInt()
        var rng = (seed * 48271L + 17L) and 0x7fffffffL
        var lp1 = 0.0
        var lp2 = 0.0

        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos < 0 || pos >= mix.size) continue
            val t = i.toDouble() / SAMPLE_RATE
            val p = t / 0.32

            rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
            val white = (rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0
            lp1 += 0.22 * (white - lp1)
            lp2 += 0.05 * (white - lp2)
            val rustle = lp1 - lp2

            // Two-phase unfold swoosh (fold 1 -> snap open)
            val env = sin(PI * p) * (0.65 + 0.35 * sin(2.0 * PI * 3.0 * p))
            mix[pos] += (rustle * env * gain * 1.40).toFloat()
        }
    }
}
