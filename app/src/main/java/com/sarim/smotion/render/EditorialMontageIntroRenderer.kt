package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.EditorialIntroStyle
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.atan2

/**
 * Smotion v11.7.0 — Multi-Asset Khua-Style 3D Editorial Intro Engine (120 BPM Song-Synced).
 *
 * - Direct Start (0.0s): ZERO generic starting logo — immediately launches with 3 user assets
 *   whipping in together as torn-paper editorial triptych strips on the opening hand-drum hits.
 * - 2–3 Assets Simultaneously in Every Shot: Layered foreground/midground/background parallax,
 *   opposite-direction split glides, torn-paper cutouts, 3D flanking gold museum frames,
 *   orbiting medallion satellites, and depth-sandwiched kinetic typography (not just a beat pulse).
 * - Torn-Pages Channel Logo Finale (37s–45s): Every user asset transforms into jagged torn-paper
 *   pages that swirl and converge together from all edges to physically assemble the user's
 *   Channel Logo (custom logo PNG or editorial torn-paper crest with channel name).
 */
object EditorialMontageIntroRenderer {

    const val SONG_BPM = 120f
    const val BEAT_MS = 500L

    enum class IntroBeatPhase {
        SHUTTER_OPEN,
        SPLIT_AND_MATCH_CUTS,
        APERTURE_SLIT,
        GOLD_FRAME_ZOOM,
        PARCHMENT_PEEL_TITLE,
        KINETIC_DEPTH_TYPE,
        SPIN_PORTAL,
        CURTAIN_GALLERY_WALL,
        ANAMORPHIC_FLASH_OUT
    }

    data class BeatClock(
        val beatIndex: Int,
        val barIndex: Int,
        val beatPhase: Float,
        val beatPulse: Float,
        val barPulse: Float,
        val swayWave: Float
    )

    data class BeatState(
        val phase: IntroBeatPhase,
        val phaseProgress: Float,
        val assetIndex: Int,
        val flashAlpha: Float
    )

    data class CameraRigState(
        val txNorm: Float,
        val tyNorm: Float,
        val zoom: Float,
        val rollDeg: Float,
        val pitchDeg: Float,
        val yawDeg: Float,
        val blurStreakStrength: Float,
        val blurAngleDeg: Float,
        val isRadialBlur: Boolean
    )

    // Lazy so plain JVM unit tests can call pure-Kotlin math methods without Android Stub! errors
    private val bgPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val bmpPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    private val strokePaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    private val fillPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val textPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    private val shadowPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val matrix by lazy { Matrix() }
    private val cam3D by lazy { Camera() }
    private val camMatrix by lazy { Matrix() }
    private val tmpRect by lazy { RectF() }

    /**
     * Exact 120 BPM beat clock locked to `res/raw/smotion_khua_intro_45s.mp3` (500ms / beat).
     */
    fun computeBeatClock(elapsedMs: Long, audioEnergyEnvelope: FloatArray? = null): BeatClock {
        val safeMs = elapsedMs.coerceAtLeast(0L)
        val beatIndex = (safeMs / BEAT_MS).toInt()
        val barIndex = beatIndex / 4
        val beatPhase = ((safeMs % BEAT_MS).toFloat() / BEAT_MS.toFloat()).coerceIn(0f, 1f)
        val barPhase = ((safeMs % (BEAT_MS * 4L)).toFloat() / (BEAT_MS * 4L).toFloat()).coerceIn(0f, 1f)
        val mathPulse = exp(-6.2 * beatPhase.toDouble()).toFloat().coerceIn(0f, 1f)
        val envPulse = if (audioEnergyEnvelope != null && audioEnergyEnvelope.isNotEmpty()) {
            val idx = ((safeMs / 50L).toInt()).coerceIn(0, audioEnergyEnvelope.lastIndex)
            audioEnergyEnvelope[idx].coerceIn(0f, 1f)
        } else {
            -1f
        }
        val beatPulse = if (envPulse >= 0f) {
            (mathPulse * 0.45f + envPulse * 0.72f).coerceIn(0f, 1f)
        } else {
            mathPulse
        }
        val barPulse = exp(-5.0 * barPhase.toDouble()).toFloat().coerceIn(0f, 1f)
        val swayWave = sin((safeMs.toDouble() / (BEAT_MS * 2.0)) * PI).toFloat()
        return BeatClock(beatIndex, barIndex, beatPhase, beatPulse, barPulse, swayWave)
    }

    /**
     * Harvests up to [maxAssets] unique imported visual assets across all non-intro scenes.
     */
    fun harvestUniqueVideoAssets(
        scenes: List<SceneBeat>,
        maxAssets: Int = 10
    ): List<AssetRequirement> {
        val roleOrder = mapOf(
            AssetRole.MAIN_SUBJECT to 0,
            AssetRole.BACKGROUND to 1,
            AssetRole.PROP_OVERLAY to 2
        )
        val seenUris = LinkedHashSet<String>()
        val candidates = mutableListOf<Pair<Int, AssetRequirement>>()

        scenes.forEachIndexed { sceneIdx, sc ->
            if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) return@forEachIndexed
            sc.assets.forEach { asset ->
                val uri = asset.importedUri ?: return@forEach
                val key = uri.toString().trim()
                if (key.isEmpty() || !seenUris.add(key)) return@forEach
                val priority = (roleOrder[asset.role] ?: 4) * 100 + sceneIdx
                candidates += priority to asset
            }
        }

        return candidates
            .sortedBy { it.first }
            .take(maxAssets.coerceAtLeast(1))
            .mapIndexed { idx, (_, src) ->
                src.copy(
                    assetId = "intro_asset_${idx + 1}",
                    sceneId = 1,
                    role = if (idx == 0) AssetRole.BACKGROUND else AssetRole.MAIN_SUBJECT,
                    useStickerCutout = (src.mediaKind == com.sarim.smotion.model.MediaKind.IMAGE && (idx == 1 || idx == 2 || idx == 4)),
                    removeLightBackground = (src.mediaKind == com.sarim.smotion.model.MediaKind.IMAGE && (idx == 1 || idx == 2 || idx == 4)),
                    skipped = false
                )
            }
    }

    /**
     * Exact song-structure choreography for 45s full-song intros (or proportional fallback for shorter durations).
     */
    fun computeSongSyncedBeatState(
        elapsedMs: Long,
        totalDurationMs: Long,
        assetCount: Int
    ): BeatState {
        val count = assetCount.coerceAtLeast(1)
        val safeDur = totalDurationMs.coerceAtLeast(1000L)
        val safeMs = elapsedMs.coerceIn(0L, safeDur)

        if (safeDur < 26_000L) {
            return computeBeatState(
                style = EditorialIntroStyle.KHUA_GALLERY,
                progress = (safeMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f),
                assetCount = count
            )
        }

        val t = safeMs.toFloat() / 1000f
        val beatIdx = (safeMs / BEAT_MS).toInt()

        fun cutFlash(localSec: Float): Float = when {
            localSec < 0.08f -> (1f - localSec / 0.08f) * 0.60f
            else -> 0f
        }

        // v13.4.5: Dedicated 120 BPM beat-locked 30s choreography (26s..37.9s) so ALL 9 acts
        // including the luxury Title Slate and Asset-Assembled Logo Finale land on exact beats!
        if (safeDur < 38_000L) {
            val durSec = safeDur.toFloat() / 1000f
            val k = durSec / 30.0f
            val t1 = 2.5f * k   // SHUTTER_OPEN
            val t2 = 7.5f * k   // SPLIT_AND_MATCH_CUTS
            val t3 = 10.5f * k  // APERTURE_SLIT
            val t4 = 13.5f * k  // GOLD_FRAME_ZOOM
            val t5 = 18.0f * k  // PARCHMENT_PEEL_TITLE (4.5s Luxury Cinema Title Slate)
            val t6 = 21.5f * k  // KINETIC_DEPTH_TYPE
            val t7 = 24.5f * k  // SPIN_PORTAL
            val t8 = 28.5f * k  // CURTAIN_GALLERY_WALL (4.0s High-Res Asset-Assembled Logo Finale)
            return when {
                t < t1 -> BeatState(
                    IntroBeatPhase.SHUTTER_OPEN,
                    (t / t1).coerceIn(0f, 1f),
                    0,
                    0f
                )
                t < t2 -> {
                    val localSec = t - t1
                    val span = (t2 - t1).coerceAtLeast(0.5f)
                    val subIdx = (localSec / 0.85f).toInt()
                    val localBeat = localSec % 0.85f
                    BeatState(
                        IntroBeatPhase.SPLIT_AND_MATCH_CUTS,
                        (localSec / span).coerceIn(0f, 1f),
                        subIdx % count,
                        if (localBeat < 0.07f) (1f - localBeat / 0.07f) * 0.45f else 0f
                    )
                }
                t < t3 -> {
                    val localSec = t - t2
                    BeatState(
                        IntroBeatPhase.APERTURE_SLIT,
                        (localSec / (t3 - t2).coerceAtLeast(0.5f)).coerceIn(0f, 1f),
                        (beatIdx / 2) % count,
                        cutFlash(localSec)
                    )
                }
                t < t4 -> {
                    val localSec = t - t3
                    BeatState(
                        IntroBeatPhase.GOLD_FRAME_ZOOM,
                        (localSec / (t4 - t3).coerceAtLeast(0.5f)).coerceIn(0f, 1f),
                        (beatIdx / 3) % count,
                        cutFlash(localSec)
                    )
                }
                t < t5 -> {
                    val localSec = t - t4
                    BeatState(
                        IntroBeatPhase.PARCHMENT_PEEL_TITLE,
                        (localSec / (t5 - t4).coerceAtLeast(0.5f)).coerceIn(0f, 1f),
                        (beatIdx / 2) % count,
                        if (localSec < 0.14f) (1f - localSec / 0.14f) * 0.78f else 0f
                    )
                }
                t < t6 -> {
                    val localSec = t - t5
                    BeatState(
                        IntroBeatPhase.KINETIC_DEPTH_TYPE,
                        (localSec / (t6 - t5).coerceAtLeast(0.5f)).coerceIn(0f, 1f),
                        (beatIdx / 2) % count,
                        cutFlash(localSec)
                    )
                }
                t < t7 -> {
                    val localSec = t - t6
                    BeatState(
                        IntroBeatPhase.SPIN_PORTAL,
                        (localSec / (t7 - t6).coerceAtLeast(0.5f)).coerceIn(0f, 1f),
                        (beatIdx / 2) % count,
                        cutFlash(localSec)
                    )
                }
                t < t8 -> {
                    val localSec = t - t7
                    BeatState(
                        IntroBeatPhase.CURTAIN_GALLERY_WALL,
                        (localSec / (t8 - t7).coerceAtLeast(0.5f)).coerceIn(0f, 1f),
                        (beatIdx / 2) % count,
                        cutFlash(localSec)
                    )
                }
                else -> {
                    val localSec = (t - t8).coerceAtLeast(0f)
                    val p = (localSec / max(0.8f, durSec - t8)).coerceIn(0f, 1f)
                    BeatState(
                        IntroBeatPhase.ANAMORPHIC_FLASH_OUT,
                        p,
                        0,
                        easeInCubic(p) * 0.92f
                    )
                }
            }
        }

        return when {
            t < 4.0f -> BeatState(
                IntroBeatPhase.SHUTTER_OPEN,
                (t / 4.0f).coerceIn(0f, 1f),
                0,
                0f
            )
            t < 12.0f -> {
                val localSec = t - 4.0f
                val subIdx = (localSec / 1.0f).toInt()
                val localBeat = localSec % 1.0f
                BeatState(
                    IntroBeatPhase.SPLIT_AND_MATCH_CUTS,
                    (localSec / 8.0f).coerceIn(0f, 1f),
                    subIdx % count,
                    if (localBeat < 0.07f) (1f - localBeat / 0.07f) * 0.45f else 0f
                )
            }
            t < 16.0f -> {
                val localSec = t - 12.0f
                BeatState(
                    IntroBeatPhase.APERTURE_SLIT,
                    (localSec / 4.0f).coerceIn(0f, 1f),
                    (beatIdx / 2) % count,
                    cutFlash(localSec)
                )
            }
            t < 20.0f -> {
                val localSec = t - 16.0f
                BeatState(
                    IntroBeatPhase.GOLD_FRAME_ZOOM,
                    (localSec / 4.0f).coerceIn(0f, 1f),
                    (beatIdx / 4) % count,
                    cutFlash(localSec)
                )
            }
            t < 26.0f -> {
                val localSec = t - 20.0f
                BeatState(
                    IntroBeatPhase.PARCHMENT_PEEL_TITLE,
                    (localSec / 6.0f).coerceIn(0f, 1f),
                    (beatIdx / 2) % count,
                    if (localSec < 0.14f) (1f - localSec / 0.14f) * 0.80f else 0f
                )
            }
            t < 32.0f -> {
                val localSec = t - 26.0f
                BeatState(
                    IntroBeatPhase.KINETIC_DEPTH_TYPE,
                    (localSec / 6.0f).coerceIn(0f, 1f),
                    (beatIdx / 2) % count,
                    cutFlash(localSec)
                )
            }
            t < 37.0f -> {
                val localSec = t - 32.0f
                BeatState(
                    IntroBeatPhase.SPIN_PORTAL,
                    (localSec / 5.0f).coerceIn(0f, 1f),
                    (beatIdx / 2) % count,
                    cutFlash(localSec)
                )
            }
            t < 43.0f -> {
                val localSec = t - 37.0f
                BeatState(
                    IntroBeatPhase.CURTAIN_GALLERY_WALL,
                    (localSec / 6.0f).coerceIn(0f, 1f),
                    (beatIdx / 2) % count,
                    cutFlash(localSec)
                )
            }
            else -> {
                val localSec = (t - 43.0f).coerceAtLeast(0f)
                val p = (localSec / max(1.0f, (safeDur / 1000f) - 43.0f)).coerceIn(0f, 1f)
                BeatState(
                    IntroBeatPhase.ANAMORPHIC_FLASH_OUT,
                    p,
                    0,
                    easeInCubic(p) * 0.92f
                )
            }
        }
    }

    /**
     * Proportional 9-act timeline for shorter (7s / 15s) intros and deterministic unit tests.
     */
    fun computeBeatState(
        @Suppress("UNUSED_PARAMETER") style: EditorialIntroStyle,
        progress: Float,
        assetCount: Int
    ): BeatState {
        val p = progress.coerceIn(0f, 1f)
        val count = assetCount.coerceAtLeast(1)

        fun seg(start: Float, end: Float): Float = ((p - start) / (end - start)).coerceIn(0f, 1f)
        fun flash(localP: Float): Float = if (localP < 0.08f) (1f - localP / 0.08f) * 0.50f else 0f

        return when {
            p < 0.10f -> BeatState(IntroBeatPhase.SHUTTER_OPEN, seg(0.00f, 0.10f), 0, 0f)
            p < 0.27f -> {
                val lp = seg(0.10f, 0.27f)
                val cuts = 6
                val sub = (lp * cuts).toInt().coerceAtMost(cuts - 1)
                val subP = (lp * cuts) - sub
                BeatState(IntroBeatPhase.SPLIT_AND_MATCH_CUTS, lp, sub % count, if (subP < 0.12f) (1f - subP / 0.12f) * 0.45f else 0f)
            }
            p < 0.37f -> { val lp = seg(0.27f, 0.37f); BeatState(IntroBeatPhase.APERTURE_SLIT, lp, 2 % count, flash(lp)) }
            p < 0.49f -> { val lp = seg(0.37f, 0.49f); BeatState(IntroBeatPhase.GOLD_FRAME_ZOOM, lp, 3 % count, flash(lp)) }
            p < 0.62f -> { val lp = seg(0.49f, 0.62f); BeatState(IntroBeatPhase.PARCHMENT_PEEL_TITLE, lp, 4 % count, flash(lp)) }
            p < 0.74f -> { val lp = seg(0.62f, 0.74f); BeatState(IntroBeatPhase.KINETIC_DEPTH_TYPE, lp, 5 % count, flash(lp)) }
            p < 0.84f -> { val lp = seg(0.74f, 0.84f); BeatState(IntroBeatPhase.SPIN_PORTAL, lp, 6 % count, flash(lp)) }
            p < 0.95f -> { val lp = seg(0.84f, 0.95f); BeatState(IntroBeatPhase.CURTAIN_GALLERY_WALL, lp, 0, flash(lp)) }
            else -> {
                val lp = seg(0.95f, 1.00f)
                BeatState(IntroBeatPhase.ANAMORPHIC_FLASH_OUT, lp, 0, easeInCubic(lp) * 0.92f)
            }
        }
    }

    /**
     * Smotion v11.8.0 Virtual 3D Camera Rig:
     * Produces continuous whip-pans, Z-axis crash-zoom push-throughs, Dutch-angle camera roll
     * with damped elastic spring overshoot, organic handheld float, and velocity-driven motion blur.
     */
    fun computeCameraRig(
        phase: IntroBeatPhase,
        phaseProgress: Float,
        clock: BeatClock
    ): CameraRigState {
        val p = phaseProgress.coerceIn(0f, 1f)
        // Damped spring overshoot on shot entry (0 -> 0.28)
        val entrySpring = exp(-7.5 * p.toDouble()).toFloat() * sin(15.0 * p.toDouble()).toFloat()
        // Smooth exit acceleration window (final 14% of shot)
        val exitP = ((p - 0.86f) / 0.14f).coerceIn(0f, 1f)
        val exitWhip = easeInCubic(exitP)
        // Smooth entry deceleration window (first 16% of shot)
        val enterP = (1f - (p / 0.16f).coerceIn(0f, 1f))
        val enterWhip = enterP * enterP

        // Subtle continuous organic cinema camera float
        val driftX = sin(clock.swayWave * 1.4f) * 0.008f
        val driftY = cos(clock.swayWave * 1.1f) * 0.008f

        var tx = driftX
        var ty = driftY
        var zoom = 1.0f + 0.018f * clock.beatPulse
        var roll = clock.swayWave * 1.4f
        var pitch = 0f
        var yaw = clock.swayWave * 2.2f
        var blur = 0f
        var blurAngle = 0f
        var radial = false

        when (phase) {
            IntroBeatPhase.SHUTTER_OPEN -> {
                // Pull-back crash settle into whip-right exit
                zoom += 0.28f * enterWhip + 0.04f * entrySpring + 0.18f * exitWhip
                tx += -0.34f * exitWhip
                roll += -5.5f * enterWhip + 2.2f * entrySpring - 6.5f * exitWhip
                yaw += -10f * exitWhip
                blur = max(enterWhip * 0.55f, exitWhip * 0.95f)
                blurAngle = 0f
            }
            IntroBeatPhase.SPLIT_AND_MATCH_CUTS -> {
                // Arrive from whip-right -> rhythmic Dutch banking -> whip-up exit
                tx += 0.32f * enterWhip + 0.03f * entrySpring
                ty += -0.34f * exitWhip
                val barBank = if (clock.barIndex % 2 == 0) 3.8f else -3.8f
                roll += 6.0f * enterWhip + barBank * (0.45f + 0.55f * clock.beatPulse) + 5.0f * exitWhip
                pitch += 10f * exitWhip
                zoom += 0.12f * enterWhip + 0.14f * exitWhip
                blur = max(enterWhip * 0.75f, exitWhip * 0.95f)
                blurAngle = if (exitWhip > enterWhip) 90f else 0f
            }
            IntroBeatPhase.APERTURE_SLIT -> {
                // Arrive from whip-up -> dramatic Z-axis crash-zoom straight THROUGH the glowing eye!
                ty += 0.28f * enterWhip
                val crashP = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                val crashEase = easeInCubic(crashP)
                zoom += 0.14f * enterWhip + 1.15f * crashEase
                roll += -4.5f * enterWhip + 8.5f * crashEase
                pitch += -6f * enterWhip + 8f * crashEase
                blur = max(enterWhip * 0.65f, crashEase * 1.0f)
                blurAngle = 90f
                radial = crashEase > enterWhip
            }
            IntroBeatPhase.GOLD_FRAME_ZOOM -> {
                // Emerge from Z-crash -> silky 3D gallery arc -> whip-left into Chorus Drop
                zoom += 0.44f * enterWhip + 0.05f * entrySpring + 0.16f * exitWhip
                tx += 0.36f * exitWhip
                yaw += -14f * enterWhip + sin(p * PI).toFloat() * 7f + 12f * exitWhip
                roll += -6.5f * enterWhip + 2.5f * entrySpring + 7.5f * exitWhip
                blur = max(enterWhip * 0.85f, exitWhip * 0.95f)
                blurAngle = 0f
                radial = enterWhip > exitWhip
            }
            IntroBeatPhase.PARCHMENT_PEEL_TITLE -> {
                // BIG CHORUS DROP: heavy crash-slam zoom overshoot + Dutch-angle snap -> diagonal whip exit
                tx += -0.32f * enterWhip + 0.26f * exitWhip
                ty += -0.22f * exitWhip
                zoom += 0.36f * enterWhip + 0.07f * entrySpring + 0.20f * exitWhip
                roll += -8.5f * enterWhip + 4.2f * entrySpring - 6.5f * exitWhip
                pitch += 7f * enterWhip - 7f * exitWhip
                blur = max(enterWhip * 0.95f, exitWhip * 0.90f)
                blurAngle = if (exitWhip > enterWhip) -35f else 0f
            }
            IntroBeatPhase.KINETIC_DEPTH_TYPE -> {
                // Punchy beat-synced micro-dolly + alternating Dutch tilts -> whip-down into Spin Portal
                val beatBank = if ((clock.beatIndex / 2) % 2 == 0) 4.8f else -4.8f
                tx += -0.22f * enterWhip
                ty += 0.20f * enterWhip + 0.34f * exitWhip
                zoom += 0.18f * enterWhip + 0.06f * clock.beatPulse + 0.18f * exitWhip
                roll += beatBank * (0.4f + 0.6f * clock.beatPulse) + 4.5f * entrySpring
                pitch += -9f * exitWhip
                blur = max(enterWhip * 0.70f, exitWhip * 0.95f)
                blurAngle = if (exitWhip > enterWhip) 90f else -35f
            }
            IntroBeatPhase.SPIN_PORTAL -> {
                // Orbital 3D sway + escalating Z-axis vortex pull-in into Torn-Pages Finale
                ty += -0.28f * enterWhip
                val vortexP = ((p - 0.70f) / 0.30f).coerceIn(0f, 1f)
                val vortexEase = easeInCubic(vortexP)
                zoom += 0.14f * enterWhip + 0.72f * vortexEase
                roll += sin(p * PI * 2.0).toFloat() * 4.5f - 11f * vortexEase
                yaw += cos(p * PI * 2.0).toFloat() * 8f
                blur = max(enterWhip * 0.60f, vortexEase * 0.95f)
                blurAngle = 90f
                radial = vortexEase > enterWhip
            }
            IntroBeatPhase.CURTAIN_GALLERY_WALL -> {
                // Pull-back reveal for torn-pages vortex -> elastic lock-on punch right as logo forms at p=0.64!
                val snapDelta = (p - 0.64f).coerceIn(0f, 0.36f)
                val logoSnap = if (p >= 0.64f) exp(-11.0 * snapDelta.toDouble()).toFloat() * sin(18.0 * snapDelta.toDouble()).toFloat() else 0f
                zoom += 0.24f * enterWhip + 0.08f * logoSnap
                roll += 5.5f * enterWhip + 3.2f * logoSnap
                blur = max(enterWhip * 0.70f, abs(logoSnap) * 0.45f)
                radial = true
            }
            IntroBeatPhase.ANAMORPHIC_FLASH_OUT -> {
                // Smooth cinematic push-in on assembled Channel Logo
                zoom = 1.0f + 0.12f * easeInOutCubic(p)
                roll = 0f
                yaw = 0f
                blur = easeInCubic(p) * 0.45f
                radial = true
            }
        }

        return CameraRigState(
            txNorm = tx,
            tyNorm = ty,
            zoom = zoom.coerceIn(0.95f, 2.5f),
            rollDeg = roll.coerceIn(-16f, 16f),
            pitchDeg = pitch.coerceIn(-18f, 18f),
            yawDeg = yaw.coerceIn(-20f, 20f),
            blurStreakStrength = blur.coerceIn(0f, 1f),
            blurAngleDeg = blurAngle,
            isRadialBlur = radial
        )
    }

    fun drawIntroFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        sceneDurationMs: Long = 45_000L,
        @Suppress("UNUSED_PARAMETER") progress: Float,
        theme: VoxTheme,
        scene: SceneBeat,
        layers: List<DecodedMediaLayer>,
        customTypeface: Typeface?,
        channelWatermark: String,
        channelLogoBitmap: Bitmap? = null,
        audioEnergyEnvelope: FloatArray? = null
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val unit = min(w, h) / 1080f

        val validLayers = layers.mapNotNull { layer ->
            val bmp = layer.frameAt(elapsedMs)?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            if (bmp != null) layer to bmp else null
        }
        val bitmaps = validLayers.map { it.second }
        val cutoutBitmaps = validLayers.filter { it.first.isCutout }.map { it.second }
        val safeLogo = channelLogoBitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
        val titleText = scene.headline.ifBlank { channelWatermark.ifBlank { "SMOTION" } }.trim()
        val subtitleText = scene.graphicCalloutText.ifBlank { channelWatermark }.trim()
        val clock = computeBeatClock(elapsedMs, audioEnergyEnvelope)
        val beat = computeSongSyncedBeatState(elapsedMs, sceneDurationMs, max(1, bitmaps.size))
        val rig = computeCameraRig(beat.phase, beat.phaseProgress, clock)

        // Painterly hand-brushed canvas backdrop behind camera transform so zero edge gaps ever show
        drawPaintedCanvasBackdrop(canvas, w, h, unit, clock, beat)

        // Apply Virtual 3D Camera Rig (overscan-protected whip-pan, crash-zoom, roll & 3D banking)
        val rigSaved = canvas.save()
        val overscan = 1.0f + abs(rig.rollDeg) * 0.017f + (abs(rig.txNorm) + abs(rig.tyNorm)) * 0.62f
        val finalZoom = max(rig.zoom, overscan)
        canvas.translate(rig.txNorm * w, rig.tyNorm * h)
        canvas.scale(finalZoom, finalZoom, w * 0.5f, h * 0.5f)
        if (abs(rig.rollDeg) > 0.05f) {
            canvas.rotate(rig.rollDeg, w * 0.5f, h * 0.5f)
        }
        if (abs(rig.pitchDeg) > 0.1f || abs(rig.yawDeg) > 0.1f) {
            apply3DPerspective(canvas, w * 0.5f, h * 0.5f, rig.pitchDeg, rig.yawDeg, unit)
        }

        when (beat.phase) {
            IntroBeatPhase.SHUTTER_OPEN -> drawDirectTriptychOpen(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, theme, titleText, customTypeface
            )
            IntroBeatPhase.SPLIT_AND_MATCH_CUTS -> drawMultiAssetSplitCollage(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.APERTURE_SLIT -> drawApertureWithFloatingCutouts(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.GOLD_FRAME_ZOOM -> drawGoldFrameTrioGallery(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.PARCHMENT_PEEL_TITLE -> drawParchmentPeelOverCollage(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, subtitleText, customTypeface
            )
            IntroBeatPhase.KINETIC_DEPTH_TYPE -> drawDepthLayeredTripleStack(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, cutoutBitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.SPIN_PORTAL -> drawSpinningMedallionWithSatellites(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.CURTAIN_GALLERY_WALL -> drawTornPagesLogoConvergence(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, safeLogo, theme, channelWatermark.ifBlank { titleText }, customTypeface
            )
            IntroBeatPhase.ANAMORPHIC_FLASH_OUT -> drawChannelLogoHoldAndFlare(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, safeLogo, theme, channelWatermark.ifBlank { titleText }, customTypeface
            )
        }

        canvas.restoreToCount(rigSaved)

        // Painterly Khua-style gouache brush-stroke sweeps & organic pigment splatters synced to beats
        drawPainterlyBrushStrokes(canvas, w, h, unit, clock, beat, elapsedMs)

        // Velocity-driven directional & radial motion-blur streaks on fast whip-pans & crash-zooms
        if (rig.blurStreakStrength > 0.06f) {
            drawCameraMotionBlurStreaks(canvas, w, h, unit, rig)
        }

        drawSubtleFilmGrain(canvas, w, h, unit, (elapsedMs / 42L).toInt())

        if (beat.flashAlpha > 0.01f) {
            fillPaint.color = Color.argb((beat.flashAlpha * 255).toInt().coerceIn(0, 255), 255, 248, 232)
            canvas.drawRect(0f, 0f, w, h, fillPaint)
        }
    }

    private fun assetAt(bitmaps: List<Bitmap>, index: Int): Bitmap? =
        if (bitmaps.isEmpty()) null else bitmaps[((index % bitmaps.size) + bitmaps.size) % bitmaps.size]

    // -------------------------------------------------------------------------
    // SHOT 1 (0–4s Direct Start — ZERO Starting Logo):
    // 3 User Assets Whip-In Together as Torn-Paper Triptych Strips on Drum Hits
    // -------------------------------------------------------------------------
    private fun drawDirectTriptychOpen(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        // Warm archival paper table backdrop
        canvas.drawColor(Color.rgb(228, 219, 202))

        // 3 simultaneous torn-paper vertical editorial strips whipping in from alternating directions
        val stripCount = 3
        val stripW = w / stripCount.toFloat()
        for (i in 0 until stripCount) {
            val enterStart = i * 0.14f
            val localP = ((p - enterStart) / 0.42f).coerceIn(0f, 1f)
            val ease = easeOutExpo(localP)
            val dir = if (i % 2 == 0) -1f else 1f
            val slideY = (1f - ease) * h * 0.95f * dir + sin((p * 3.1f + i * 1.4f).toDouble()).toFloat() * 14f * unit
            val left = i * stripW - 14f * unit
            val right = (i + 1) * stripW + 14f * unit
            val rect = RectF(left, -24f * unit, right, h + 24f * unit)

            canvas.save()
            canvas.translate(0f, slideY)
            apply3DPerspective(canvas, rect.centerX(), h * 0.5f, rotX = dir * (1f - ease) * 14f, rotY = (i - 1) * 7f * (1f - p * 0.5f), unit = unit)
            drawTornPaperAssetCard(
                canvas = canvas,
                rect = rect,
                bmp = assetAt(bitmaps, i),
                cropVariant = i,
                zoom = 1.08f + 0.08f * p,
                seed = 101 + i * 37,
                paperBorder = 10f * unit,
                alpha = (ease * 1.35f).coerceIn(0f, 1f),
                theme = theme,
                label = title,
                unit = unit,
                customTypeface = customTypeface
            )
            canvas.restore()
        }

        // Foreground floating torn-paper hero scrap (Asset 3 or Asset 1) gliding horizontally on beat 4+
        val fgP = ((p - 0.48f) / 0.52f).coerceIn(0f, 1f)
        if (fgP > 0f) {
            val fgEase = easeOutBack(fgP)
            val cardW = w * (if (h > w) 0.62f else 0.36f)
            val cardH = h * (if (h > w) 0.32f else 0.52f)
            val cx = w * 0.5f + (1f - fgEase) * w * 0.45f
            val cy = h * 0.5f + clock.swayWave * 12f * unit
            canvas.save()
            apply3DPerspective(canvas, cx, cy, rotX = 5f, rotY = -12f + fgEase * 10f, unit = unit)
            canvas.rotate(-4.5f + 3f * fgEase, cx, cy)
            drawTornPaperAssetCard(
                canvas = canvas,
                rect = RectF(cx - cardW * 0.5f, cy - cardH * 0.5f, cx + cardW * 0.5f, cy + cardH * 0.5f),
                bmp = assetAt(bitmaps, 3),
                cropVariant = 3,
                zoom = 1.06f + 0.06f * fgP,
                seed = 777,
                paperBorder = 14f * unit,
                alpha = fgEase.coerceIn(0f, 1f),
                theme = theme,
                label = title,
                unit = unit,
                customTypeface = customTypeface
            )
            canvas.restore()
        }

        drawMuseumVignette(canvas, w, h, 0.34f)
    }

    // -------------------------------------------------------------------------
    // SHOT 2 (4–12s Groove): 3-Asset Opposite-Glide Split Horizon + Foreground Cutout
    // -------------------------------------------------------------------------
    private fun drawMultiAssetSplitCollage(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        canvas.drawColor(Color.rgb(20, 18, 16))
        val bmpA = assetAt(bitmaps, assetIndex)
        val bmpB = assetAt(bitmaps, assetIndex + 1)
        val bmpC = assetAt(bitmaps, assetIndex + 2)

        // Dynamic split seam moving smoothly across frame
        val splitX = w * (0.48f + 0.08f * sin(p * PI * 2.0).toFloat())
        val glide = (p * 110f * unit) % (180f * unit)

        // Left half: Asset A gliding gently downward
        canvas.save()
        canvas.clipRect(0f, 0f, splitX, h)
        drawAssetOrPlate(canvas, w, h, bmpA, assetIndex % 4, 1.14f + 0.05f * sin(p * PI).toFloat(), theme, title, unit, customTypeface)
        canvas.restore()

        // Right half: Asset B gliding gently upward in opposite parallax
        canvas.save()
        canvas.clipRect(splitX, 0f, w, h)
        canvas.translate(0f, -glide * 0.18f)
        drawAssetOrPlate(canvas, w, h, bmpB, (assetIndex + 1) % 4, 1.16f + 0.04f * cos(p * PI).toFloat(), theme, title, unit, customTypeface)
        canvas.restore()

        // Torn cream archival seam divider between Left & Right
        val seamPath = buildTornVerticalLinePath(splitX, h, seed = 200 + assetIndex * 19, amp = 8f * unit)
        strokePaint.color = Color.rgb(244, 236, 218)
        strokePaint.strokeWidth = 10f * unit
        canvas.drawPath(seamPath, strokePaint)

        // 3rd asset (Asset C) flying across as an angled 3D torn-paper editorial card!
        val cardCycle = ((p * 4f) % 1f)
        val cardEase = easeOutExpo((cardCycle / 0.45f).coerceIn(0f, 1f))
        val fromLeft = (assetIndex % 2 == 0)
        val cardW = w * (if (h > w) 0.56f else 0.34f)
        val cardH = h * (if (h > w) 0.28f else 0.48f)
        val targetCx = w * (if (fromLeft) 0.36f else 0.64f)
        val startCx = if (fromLeft) -cardW * 0.6f else w + cardW * 0.6f
        val cx = startCx + (targetCx - startCx) * cardEase
        val cy = h * (if (fromLeft) 0.64f else 0.38f) + clock.swayWave * 16f * unit
        val tilt = (if (fromLeft) -7f else 7f) + clock.swayWave * 2.5f

        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 6f, rotY = if (fromLeft) 14f else -14f, unit = unit)
        canvas.rotate(tilt, cx, cy)
        drawTornPaperAssetCard(
            canvas = canvas,
            rect = RectF(cx - cardW * 0.5f, cy - cardH * 0.5f, cx + cardW * 0.5f, cy + cardH * 0.5f),
            bmp = bmpC,
            cropVariant = (assetIndex + 2) % 4,
            zoom = 1.08f,
            seed = 310 + assetIndex * 23,
            paperBorder = 14f * unit,
            alpha = 1f,
            theme = theme,
            label = title,
            unit = unit,
            customTypeface = customTypeface
        )
        canvas.restore()

        drawMuseumVignette(canvas, w, h, 0.36f)
    }

    // -------------------------------------------------------------------------
    // SHOT 3 (12–16s): Obsidian Glowing Eye-Slit + 2 Floating Parallax Torn Cards
    // -------------------------------------------------------------------------
    private fun drawApertureWithFloatingCutouts(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        val bgBmp = assetAt(bitmaps, assetIndex)
        val leftBmp = assetAt(bitmaps, assetIndex + 1)
        val rightBmp = assetAt(bitmaps, assetIndex + 2)

        canvas.drawColor(Color.rgb(10, 10, 12))

        // Background Asset A revealed inside warm glowing obsidian eye-slit
        val openAmount = 0.22f + 0.54f * easeInOutCubic(p) + 0.04f * clock.beatPulse
        val slitH = h * openAmount
        val cy = h * 0.5f
        val eyePath = Path().apply {
            moveTo(-w * 0.04f, cy)
            quadTo(w * 0.5f, cy - slitH, w * 1.04f, cy)
            quadTo(w * 0.5f, cy + slitH, -w * 0.04f, cy)
            close()
        }

        canvas.save()
        canvas.clipPath(eyePath)
        drawAssetOrPlate(canvas, w, h, bgBmp, assetIndex % 4, 1.18f - 0.12f * p, theme, title, unit, customTypeface)
        canvas.restore()

        // Warm amber rim light around the eye-slit
        strokePaint.color = Color.argb((190 + 55 * clock.beatPulse).toInt().coerceIn(0, 255), 255, 198, 105)
        strokePaint.strokeWidth = (10f + 5f * clock.beatPulse) * unit
        canvas.drawPath(eyePath, strokePaint)

        // Asset B (top-left) & Asset C (bottom-right) gliding in opposite directions in 3D foreground
        val ease = easeOutCubic(p)
        val cw = w * (if (h > w) 0.42f else 0.26f)
        val ch = h * (if (h > w) 0.20f else 0.34f)

        val lx = w * (0.12f + 0.14f * ease)
        val ly = h * 0.22f + clock.swayWave * 10f * unit
        canvas.save()
        apply3DPerspective(canvas, lx, ly, rotX = -6f, rotY = 16f, unit = unit)
        canvas.rotate(-6f, lx, ly)
        drawTornPaperAssetCard(
            canvas, RectF(lx - cw * 0.5f, ly - ch * 0.5f, lx + cw * 0.5f, ly + ch * 0.5f),
            leftBmp, 1, 1.08f, seed = 411, paperBorder = 11f * unit, alpha = (ease * 1.4f).coerceIn(0f, 1f),
            theme = theme, label = title, unit = unit, customTypeface = customTypeface
        )
        canvas.restore()

        val rx = w * (0.88f - 0.14f * ease)
        val ry = h * 0.78f - clock.swayWave * 10f * unit
        canvas.save()
        apply3DPerspective(canvas, rx, ry, rotX = 6f, rotY = -16f, unit = unit)
        canvas.rotate(6f, rx, ry)
        drawTornPaperAssetCard(
            canvas, RectF(rx - cw * 0.5f, ry - ch * 0.5f, rx + cw * 0.5f, ry + ch * 0.5f),
            rightBmp, 2, 1.08f, seed = 427, paperBorder = 11f * unit, alpha = (ease * 1.4f).coerceIn(0f, 1f),
            theme = theme, label = title, unit = unit, customTypeface = customTypeface
        )
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHOT 4 (16–20s): 3D Antique Gold Museum Frame Centerpiece + 2 Flanking Frames
    // -------------------------------------------------------------------------
    private fun drawGoldFrameTrioGallery(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        // Rich 2-color luxury AE cinema editorial backdrop (deep velvet/navy + mandala + golden dust)
        CinematicEditorialAeEngine.drawCinemaEditorialBackdrop(
            canvas = canvas,
            width = w.toInt().coerceAtLeast(1),
            height = h.toInt().coerceAtLeast(1),
            sceneIndex = assetIndex,
            progress = p,
            elapsedMs = (p * 4000f).toLong() + clock.beatIndex * 500L,
            unit = unit
        )

        val zoomOut = easeOutExpo(p)
        val isPortrait = h > w

        // Flanking Left Frame (Asset B) & Right Frame (Asset C) swinging in behind hero
        val sideAlpha = ((p - 0.12f) / 0.45f).coerceIn(0f, 1f)
        if (sideAlpha > 0.01f) {
            val sideEase = easeOutBack(sideAlpha)
            val sw = w * (if (isPortrait) 0.42f else 0.26f)
            val sh = h * (if (isPortrait) 0.24f else 0.42f)
            val spreadX = w * (if (isPortrait) 0.31f else 0.34f) * sideEase

            // Left angled gold frame
            val lcx = w * 0.5f - spreadX
            val lcy = h * (if (isPortrait) 0.24f else 0.50f) + clock.swayWave * 9f * unit
            canvas.save()
            apply3DPerspective(canvas, lcx, lcy, rotX = 4f, rotY = 22f, unit = unit)
            drawOrnateGoldFrame(
                canvas, RectF(lcx - sw * 0.5f, lcy - sh * 0.5f, lcx + sw * 0.5f, lcy + sh * 0.5f),
                assetAt(bitmaps, assetIndex + 1), 1, unit, sideAlpha, false, theme, title, customTypeface
            )
            canvas.restore()

            // Right angled gold frame
            val rcx = w * 0.5f + spreadX
            val rcy = h * (if (isPortrait) 0.76f else 0.50f) - clock.swayWave * 9f * unit
            canvas.save()
            apply3DPerspective(canvas, rcx, rcy, rotX = -4f, rotY = -22f, unit = unit)
            drawOrnateGoldFrame(
                canvas, RectF(rcx - sw * 0.5f, rcy - sh * 0.5f, rcx + sw * 0.5f, rcy + sh * 0.5f),
                assetAt(bitmaps, assetIndex + 2), 2, unit, sideAlpha, false, theme, title, customTypeface
            )
            canvas.restore()
        }

        // Centerpiece Hero 3D Gold Museum Frame (Asset A) zooming out from full-bleed into frame
        val fw = w * (1.06f - zoomOut * (if (isPortrait) 0.34f else 0.54f))
        val fh = h * (1.06f - zoomOut * (if (isPortrait) 0.54f else 0.36f))
        val cx = w * 0.5f
        val cy = h * 0.5f + clock.swayWave * 6f * unit
        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 4f * clock.swayWave, rotY = -8f * zoomOut + clock.swayWave * 5f, unit = unit)
        drawOrnateGoldFrame(
            canvas, RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
            assetAt(bitmaps, assetIndex), 0, unit, 1f, true, theme, title, customTypeface
        )
        canvas.restore()
        drawMuseumVignette(canvas, w, h, 0.38f)
    }

    // -------------------------------------------------------------------------
    // SHOT 5 (20–26s Chorus Drop): 3D Burned-Edge Parchment Title Over 3-Asset Collage
    // -------------------------------------------------------------------------
    private fun drawParchmentPeelOverCollage(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, subtitle: String, customTypeface: Typeface?
    ) {
        // 1. Rich luxury cinema AE backdrop blended with darkened full-bleed hero atmosphere
        CinematicEditorialAeEngine.drawCinemaEditorialBackdrop(
            canvas = canvas,
            width = w.toInt().coerceAtLeast(1),
            height = h.toInt().coerceAtLeast(1),
            sceneIndex = assetIndex + 2,
            progress = p,
            elapsedMs = (p * 4500f).toLong() + clock.beatIndex * 350L,
            unit = unit
        )
        val bgBmp = assetAt(bitmaps, assetIndex)
        if (bgBmp != null && !bgBmp.isRecycled) {
            bmpPaint.alpha = 72
            drawBitmapCoverInRect(canvas, bgBmp, RectF(0f, 0f, w, h), assetIndex % 4, 1.08f + 0.06f * p)
            bmpPaint.alpha = 255
        }
        // Soft cinematic gradient veil so the title slate pops cleanly
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.5f, max(w, h) * 0.68f,
            intArrayOf(Color.argb(65, 18, 15, 22), Color.argb(185, 8, 8, 14)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        // 2. Two floating 3D luxury framed gallery cards (Asset B & Asset C) peeking in depth behind the slate
        val isPortrait = h > w
        val cardW = w * (if (isPortrait) 0.44f else 0.26f)
        val cardH = h * (if (isPortrait) 0.21f else 0.35f)
        val orbitShift = easeOutCubic(p)

        val bx = w * (if (isPortrait) 0.76f else 0.80f) - w * 0.03f * orbitShift
        val by = h * (if (isPortrait) 0.20f else 0.23f) + clock.swayWave * 8f * unit
        canvas.save()
        apply3DPerspective(canvas, bx, by, rotX = -4f, rotY = -16f, unit = unit)
        canvas.rotate(6f - 2.5f * orbitShift, bx, by)
        drawOrnateGoldFrame(
            canvas, RectF(bx - cardW * 0.5f, by - cardH * 0.5f, bx + cardW * 0.5f, by + cardH * 0.5f),
            assetAt(bitmaps, assetIndex + 1), 1, unit, 0.88f, false, theme, title, customTypeface
        )
        canvas.restore()

        val cx2 = w * (if (isPortrait) 0.24f else 0.20f) + w * 0.03f * orbitShift
        val cy2 = h * (if (isPortrait) 0.80f else 0.77f) - clock.swayWave * 8f * unit
        canvas.save()
        apply3DPerspective(canvas, cx2, cy2, rotX = 4f, rotY = 16f, unit = unit)
        canvas.rotate(-6f + 2.5f * orbitShift, cx2, cy2)
        drawOrnateGoldFrame(
            canvas, RectF(cx2 - cardW * 0.5f, cy2 - cardH * 0.5f, cx2 + cardW * 0.5f, cy2 + cardH * 0.5f),
            assetAt(bitmaps, assetIndex + 2), 2, unit, 0.88f, false, theme, title, customTypeface
        )
        canvas.restore()

        // 3. Architectural Luxury Cinema Title Slate (Smoked Obsidian Glass + Champagne Gold Double Rim)
        val slam = easeOutBack((p / 0.22f).coerceIn(0f, 1f))
        val breathe = 1f + 0.012f * clock.beatPulse
        val slateW = w * (if (isPortrait) 0.88f else 0.68f) * (0.84f + 0.16f * slam) * breathe
        val slateH = h * (if (isPortrait) 0.32f else 0.48f) * (0.84f + 0.16f * slam) * breathe
        val pcx = w * 0.5f
        val pcy = h * 0.5f + clock.swayWave * 5f * unit
        val rect = RectF(pcx - slateW * 0.5f, pcy - slateH * 0.5f, pcx + slateW * 0.5f, pcy + slateH * 0.5f)
        val cornerR = 20f * unit

        // Warm golden radial backlight behind the slate
        bgPaint.shader = RadialGradient(
            pcx, pcy, max(slateW, slateH) * 0.72f,
            intArrayOf(Color.argb(105, 242, 198, 108), Color.argb(28, 196, 128, 48), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(pcx, pcy, max(slateW, slateH) * 0.72f, bgPaint)
        bgPaint.shader = null

        canvas.save()
        apply3DPerspective(canvas, pcx, pcy, rotX = 5f * (1f - p * 0.6f), rotY = -5f + p * 8f, unit = unit)

        // Deep multi-layer cinema shadow
        val softShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 2, 2, 6)
            maskFilter = BlurMaskFilter(max(6f, 28f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        tmpRect.set(rect.left + 4f * unit, rect.top + 18f * unit, rect.right + 4f * unit, rect.bottom + 18f * unit)
        canvas.drawRoundRect(tmpRect, cornerR, cornerR, softShadow)

        // Smoked obsidian velvet glass fill with subtle vertical luxury sheen
        bgPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(
                Color.argb(232, 18, 16, 26),
                Color.argb(238, 12, 11, 18),
                Color.argb(232, 22, 18, 28)
            ),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, cornerR, cornerR, bgPaint)
        bgPaint.shader = null

        // Animated diagonal specular light sweep gliding across the smoked glass
        val sweepP = ((p - 0.16f) / 0.58f).coerceIn(0f, 1f)
        if (sweepP > 0.01f && sweepP < 0.99f) {
            val clipSlate = Path().apply { addRoundRect(rect, cornerR, cornerR, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipSlate)
            val sx = rect.left - slateW * 0.35f + (slateW * 1.7f) * sweepP
            val bandW = slateW * 0.24f
            val sweepFade = sin(sweepP * PI.toFloat()).coerceIn(0f, 1f)
            bgPaint.shader = LinearGradient(
                sx - bandW, rect.top, sx + bandW, rect.bottom,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((54 * sweepFade).toInt(), 255, 232, 174),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(rect, bgPaint)
            bgPaint.shader = null
            canvas.restore()
        }

        // Outer champagne-gold hairline border + subtle inner inset frame
        strokePaint.color = Color.argb(215, 244, 212, 138)
        strokePaint.strokeWidth = 2.6f * unit
        canvas.drawRoundRect(rect, cornerR, cornerR, strokePaint)

        val inset = 10f * unit
        val innerRect = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        strokePaint.color = Color.argb(85, 244, 212, 138)
        strokePaint.strokeWidth = 1.2f * unit
        canvas.drawRoundRect(innerRect, (cornerR - inset).coerceAtLeast(4f), (cornerR - inset).coerceAtLeast(4f), strokePaint)

        // Precision luxury corner brackets at all 4 inner corners
        val bLen = 18f * unit
        strokePaint.color = Color.argb(235, 252, 226, 162)
        strokePaint.strokeWidth = 2.4f * unit
        strokePaint.strokeCap = Paint.Cap.SQUARE
        val l = innerRect.left + 6f * unit
        val r = innerRect.right - 6f * unit
        val topY = innerRect.top + 6f * unit
        val botY = innerRect.bottom - 6f * unit
        canvas.drawLine(l, topY, l + bLen, topY, strokePaint); canvas.drawLine(l, topY, l, topY + bLen, strokePaint)
        canvas.drawLine(r, topY, r - bLen, topY, strokePaint); canvas.drawLine(r, topY, r, topY + bLen, strokePaint)
        canvas.drawLine(l, botY, l + bLen, botY, strokePaint); canvas.drawLine(l, botY, l, botY - bLen, strokePaint)
        canvas.drawLine(r, botY, r - bLen, botY, strokePaint); canvas.drawLine(r, botY, r, botY - bLen, strokePaint)
        strokePaint.strokeCap = Paint.Cap.ROUND

        // 4. Top Editorial Kicker with flanking gold hairlines
        val textReveal = easeOutCubic(((p - 0.08f) / 0.24f).coerceIn(0f, 1f))
        val textAlpha = (textReveal * 255f).toInt().coerceIn(0, 255)
        val hasSub = subtitle.isNotBlank() && !subtitle.equals(title, ignoreCase = true)
        val kickerText = if (hasSub) subtitle.uppercase().take(32) else "FEATURE PRESENTATION"
        val kickerY = innerRect.top + 38f * unit
        val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = 17f * unit
            letterSpacing = 0.26f
            color = Color.argb((textAlpha * 0.88f).toInt(), 242, 208, 132)
        }
        val kickerW = kickerPaint.measureText(kickerText)
        val ruleGap = 14f * unit
        val ruleLen = min(68f * unit, (innerRect.width() - kickerW) * 0.32f).coerceAtLeast(12f * unit)
        strokePaint.color = Color.argb((textAlpha * 0.65f).toInt(), 242, 208, 132)
        strokePaint.strokeWidth = 1.6f * unit
        canvas.drawLine(pcx - kickerW * 0.5f - ruleGap - ruleLen, kickerY - 5.5f * unit, pcx - kickerW * 0.5f - ruleGap, kickerY - 5.5f * unit, strokePaint)
        canvas.drawLine(pcx + kickerW * 0.5f + ruleGap, kickerY - 5.5f * unit, pcx + kickerW * 0.5f + ruleGap + ruleLen, kickerY - 5.5f * unit, strokePaint)
        canvas.drawText(kickerText, pcx, kickerY, kickerPaint)

        // 5. Auto-fit FULL project/intro title (up to 5 lines — NEVER truncates words!)
        // Warm ivory luxury serif + luminous champagne-gold accent on the final hook line
        textPaint.typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.letterSpacing = 0.05f
        val lines = wrapTextLines(title.uppercase(), maxCharsPerLine = if (isPortrait) 16 else 23, maxLines = 5)
        val maxTextW = innerRect.width() * 0.86f
        val maxTextH = (innerRect.height() * 0.62f).coerceAtLeast(54f * unit)
        var fontSize = (when (lines.size) { 1 -> 72f; 2 -> 56f; 3 -> 46f; 4 -> 38f; else -> 33f }) * unit
        textPaint.textSize = fontSize
        val widest = lines.maxOfOrNull { textPaint.measureText(it) } ?: 1f
        if (widest > maxTextW && widest > 1f) {
            fontSize *= (maxTextW / widest)
        }
        val totalH = lines.size * fontSize * 1.18f
        if (totalH > maxTextH && totalH > 1f) {
            fontSize *= (maxTextH / totalH)
        }
        textPaint.textSize = fontSize

        val titleGlow = Paint(textPaint).apply {
            maskFilter = BlurMaskFilter(max(3f, 12f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        val blockCenterY = pcy + 8f * unit
        val startY = blockCenterY - (lines.size - 1) * fontSize * 0.59f + fontSize * 0.32f
        lines.forEachIndexed { idx, line ->
            val ly = startY + idx * fontSize * 1.18f
            val isAccentLine = (lines.size > 1 && idx == lines.lastIndex)
            // Deep soft drop shadow for razor-sharp readability
            textPaint.color = Color.argb((textAlpha * 0.72f).toInt(), 4, 4, 8)
            canvas.drawText(line, pcx + 2.5f * unit, ly + 4f * unit, textPaint)
            // Warm glow halo
            titleGlow.color = if (isAccentLine) {
                Color.argb((textAlpha * 0.52f).toInt(), 246, 200, 96)
            } else {
                Color.argb((textAlpha * 0.28f).toInt(), 255, 240, 200)
            }
            canvas.drawText(line, pcx, ly, titleGlow)
            // Crisp foreground letterforms
            textPaint.color = if (isAccentLine) {
                Color.argb(textAlpha, 248, 214, 128)
            } else {
                Color.argb(textAlpha, 252, 246, 234)
            }
            canvas.drawText(line, pcx, ly, textPaint)
        }
        textPaint.letterSpacing = 0f

        // 6. Ornamental gold diamond divider at bottom of slate
        val divY = innerRect.bottom - 26f * unit
        val divHalf = min(96f * unit, innerRect.width() * 0.22f)
        strokePaint.color = Color.argb((textAlpha * 0.55f).toInt(), 242, 208, 132)
        strokePaint.strokeWidth = 1.4f * unit
        canvas.drawLine(pcx - divHalf, divY, pcx - 10f * unit, divY, strokePaint)
        canvas.drawLine(pcx + 10f * unit, divY, pcx + divHalf, divY, strokePaint)
        val dSz = 5f * unit
        val diamond = Path().apply {
            moveTo(pcx, divY - dSz)
            lineTo(pcx + dSz, divY)
            lineTo(pcx, divY + dSz)
            lineTo(pcx - dSz, divY)
            close()
        }
        fillPaint.color = Color.argb((textAlpha * 0.90f).toInt(), 252, 224, 152)
        canvas.drawPath(diamond, fillPaint)

        canvas.restore()

        // 7. Foreground 3-plane golden atmospheric bokeh framing
        CinematicEditorialAeEngine.drawForegroundBokehFraming(
            canvas = canvas,
            width = w.toInt().coerceAtLeast(1),
            height = h.toInt().coerceAtLeast(1),
            sceneIndex = assetIndex + 2,
            progress = p,
            elapsedMs = (p * 4500f).toLong() + clock.beatIndex * 350L,
            unit = unit
        )
        drawMuseumVignette(canvas, w, h, 0.36f)
    }

    // -------------------------------------------------------------------------
    // SHOT 6 (26–32s): Depth-Layered Kinetic Typography Sandwiched Between 3 Assets
    // -------------------------------------------------------------------------
    private fun drawDepthLayeredTripleStack(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, cutoutBitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        // Layer 1 (Background): Asset A darkened for contrast
        drawAssetOrPlate(canvas, w, h, assetAt(bitmaps, assetIndex), assetIndex % 4, 1.12f - 0.06f * p, theme, title, unit, customTypeface)
        fillPaint.color = Color.argb(155, 16, 14, 18)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        // Layer 2 (Midground): Giant kinetic amber typography slamming word-by-word on 2-beat hits
        val words = title.uppercase().split(Regex("\\s+")).filter { it.isNotBlank() }.ifEmpty { listOf("SMOTION") }
        val wordIdx = ((p * words.size * 1.4f).toInt()).coerceIn(0, words.lastIndex)
        val activeWord = words[wordIdx]
        val wordScale = 1f + 0.08f * clock.beatPulse

        canvas.save()
        canvas.scale(wordScale, wordScale, w * 0.5f, h * 0.5f)
        textPaint.typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.textSize = (if (h > w) 128f else 172f) * unit
        textPaint.color = Color.argb(235, 248, 198, 92)
        canvas.drawText(activeWord.take(14), w * 0.5f, h * 0.54f, textPaint)
        canvas.restore()

        // Layer 3 (Foreground): ML Kit Subject Cutout popping right IN FRONT OF the giant kinetic text!
        val cw = w * (if (h > w) 0.44f else 0.25f)
        val ch = h * (if (h > w) 0.22f else 0.36f)
        val drift = (p - 0.5f) * w * 0.22f

        val fgCutout = assetAt(cutoutBitmaps, assetIndex)
        if (fgCutout != null && !fgCutout.isRecycled) {
            val targetH = h * (if (h > w) 0.48f else 0.68f) * (1f + 0.04f * clock.beatPulse)
            val sc = min((w * 0.58f) / fgCutout.width.coerceAtLeast(1), targetH / fgCutout.height.coerceAtLeast(1))
            val fx = w * 0.5f + drift * 0.35f
            val fy = h * 0.58f + clock.swayWave * 10f * unit
            canvas.save()
            apply3DPerspective(canvas, fx, fy, rotX = 4f, rotY = -8f + p * 16f, unit = unit)
            canvas.translate(fx, fy)
            canvas.scale(sc, sc)
            canvas.drawBitmap(fgCutout, -fgCutout.width * 0.5f, -fgCutout.height * 0.5f, bmpPaint)
            canvas.restore()
        }

        val lx = w * 0.22f + drift * 0.7f
        val ly = h * 0.28f + clock.swayWave * 14f * unit
        canvas.save()
        apply3DPerspective(canvas, lx, ly, rotX = -5f, rotY = 18f, unit = unit)
        canvas.rotate(-7f, lx, ly)
        drawTornPaperAssetCard(
            canvas, RectF(lx - cw * 0.5f, ly - ch * 0.5f, lx + cw * 0.5f, ly + ch * 0.5f),
            assetAt(bitmaps, assetIndex + 1), 1, 1.08f, seed = 611, paperBorder = 12f * unit, alpha = 1f,
            theme = theme, label = title, unit = unit, customTypeface = customTypeface
        )
        canvas.restore()

        val rx = w * 0.78f - drift * 0.7f
        val ry = h * 0.74f - clock.swayWave * 14f * unit
        canvas.save()
        apply3DPerspective(canvas, rx, ry, rotX = 5f, rotY = -18f, unit = unit)
        canvas.rotate(7f, rx, ry)
        drawTornPaperAssetCard(
            canvas, RectF(rx - cw * 0.5f, ry - ch * 0.5f, rx + cw * 0.5f, ry + ch * 0.5f),
            assetAt(bitmaps, assetIndex + 2), 2, 1.08f, seed = 637, paperBorder = 12f * unit, alpha = 1f,
            theme = theme, label = title, unit = unit, customTypeface = customTypeface
        )
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHOT 7 (32–37s): Spinning Gold Medallion Portal + 2 Orbiting Asset Satellites
    // -------------------------------------------------------------------------
    private fun drawSpinningMedallionWithSatellites(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        // Deep starlit midnight sky + faint Asset A atmosphere
        drawAssetOrPlate(canvas, w, h, assetAt(bitmaps, assetIndex), 0, 1.08f, theme, title, unit, customTypeface)
        fillPaint.color = Color.argb(200, 12, 14, 24)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        // Starfield speckles
        fillPaint.color = Color.argb(170, 255, 240, 200)
        for (s in 0..32) {
            val sx = ((s * 197 + 41) % 1000) / 1000f * w
            val sy = ((s * 313 + 73) % 1000) / 1000f * h
            canvas.drawCircle(sx, sy, (1.5f + (s % 3)) * unit, fillPaint)
        }

        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = min(w, h) * (0.28f + 0.03f * sin(p * PI).toFloat())

        // 2 Orbiting Torn-Paper Asset Satellites (Asset C & Asset D) circling the medallion!
        val orbitRx = w * (if (h > w) 0.34f else 0.36f)
        val orbitRy = h * (if (h > w) 0.28f else 0.28f)
        val satW = w * (if (h > w) 0.34f else 0.20f)
        val satH = h * (if (h > w) 0.17f else 0.28f)
        for (k in 0..1) {
            val ang = p * PI.toFloat() * 1.6f + k * PI.toFloat()
            val sx = cx + cos(ang) * orbitRx
            val sy = cy + sin(ang) * orbitRy
            canvas.save()
            apply3DPerspective(canvas, sx, sy, rotX = sin(ang) * 12f, rotY = -cos(ang) * 18f, unit = unit)
            canvas.rotate(sin(ang) * 10f, sx, sy)
            drawTornPaperAssetCard(
                canvas, RectF(sx - satW * 0.5f, sy - satH * 0.5f, sx + satW * 0.5f, sy + satH * 0.5f),
                assetAt(bitmaps, assetIndex + 2 + k), (k + 2) % 4, 1.06f, seed = 710 + k * 41,
                paperBorder = 10f * unit, alpha = 0.96f, theme = theme, label = title, unit = unit, customTypeface = customTypeface
            )
            canvas.restore()
        }

        // Centerpiece Spinning Gold Medallion showing Asset B
        val spinAngle = p * 360f * 0.75f + clock.beatPulse * 8f
        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 6f * clock.swayWave, rotY = sin(p * PI * 2.0).toFloat() * 18f, unit = unit)
        val circlePath = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(circlePath)
        drawAssetOrPlate(canvas, w, h, assetAt(bitmaps, assetIndex + 1), 1, 1.16f, theme, title, unit, customTypeface)
        canvas.restore()

        // Ornate double gold medallion rings
        strokePaint.color = Color.rgb(228, 186, 98)
        strokePaint.strokeWidth = 14f * unit
        canvas.drawCircle(cx, cy, radius, strokePaint)
        strokePaint.color = Color.rgb(138, 96, 36)
        strokePaint.strokeWidth = 4f * unit
        canvas.drawCircle(cx, cy, radius + 12f * unit, strokePaint)

        // Rotating tick marks around ring
        canvas.save()
        canvas.rotate(spinAngle, cx, cy)
        strokePaint.color = Color.rgb(255, 224, 146)
        strokePaint.strokeWidth = 4f * unit
        for (i in 0 until 16) {
            val a = (i * 22.5 * PI / 180.0)
            val r1 = radius + 16f * unit
            val r2 = radius + 28f * unit
            canvas.drawLine(
                cx + (cos(a) * r1).toFloat(), cy + (sin(a) * r1).toFloat(),
                cx + (cos(a) * r2).toFloat(), cy + (sin(a) * r2).toFloat(),
                strokePaint
            )
        }
        canvas.restore()
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHOT 8 (37–43s FINALE): ALL User Assets Move Together as Torn Pages
    // and Physically Assemble into the User's Channel Logo!
    // -------------------------------------------------------------------------
    private data class LogoMosaicCell(
        val nx: Float, // -1..1
        val ny: Float, // -1..1
        val color: Int,
        val lum: Float
    )

    private var cachedLogoId: Int = 0
    private var cachedLogoCells: List<LogoMosaicCell> = emptyList()

    /**
     * v13.4.4 Samples the channel logo bitmap on an 11x11 grid so the video's own assets
     * physically fly in and arrange themselves into the exact shape & colors of the logo!
     * When no custom logo is uploaded, arranges assets into a bold "?" emblem inside a ring.
     */
    private fun getLogoMosaicCells(channelLogoBitmap: Bitmap?): List<LogoMosaicCell> {
        val logoId = if (channelLogoBitmap != null && !channelLogoBitmap.isRecycled) System.identityHashCode(channelLogoBitmap) else -1
        if (logoId == cachedLogoId && cachedLogoCells.isNotEmpty()) return cachedLogoCells

        // v13.4.5: High-resolution 17x17 2x2-averaged photomosaic grid so the logo formed by
        // the video's assets has razor-sharp curves, clean edges, and unmistakable brand identity!
        val grid = 17
        val cells = ArrayList<LogoMosaicCell>(240)
        if (channelLogoBitmap != null && !channelLogoBitmap.isRecycled && channelLogoBitmap.width > 4 && channelLogoBitmap.height > 4) {
            val bw = channelLogoBitmap.width
            val bh = channelLogoBitmap.height
            for (gy in 0 until grid) {
                for (gx in 0 until grid) {
                    val nx = ((gx + 0.5f) / grid) * 2f - 1f
                    val ny = ((gy + 0.5f) / grid) * 2f - 1f
                    val dist = sqrt((nx * nx + ny * ny).toDouble()).toFloat()
                    if (dist > 0.98f) continue
                    // 2x2 sub-cell average sampling for clean anti-aliased mosaic colors
                    var rSum = 0; var gSum = 0; var bSum = 0; var aSum = 0; var hits = 0
                    for (sy in 0..1) {
                        for (sx in 0..1) {
                            val px = (((gx + 0.25f + sx * 0.5f) / grid) * bw).toInt().coerceIn(0, bw - 1)
                            val py = (((gy + 0.25f + sy * 0.5f) / grid) * bh).toInt().coerceIn(0, bh - 1)
                            val c = channelLogoBitmap.getPixel(px, py)
                            val a = Color.alpha(c)
                            aSum += a
                            if (a >= 36) {
                                rSum += Color.red(c)
                                gSum += Color.green(c)
                                bSum += Color.blue(c)
                                hits++
                            }
                        }
                    }
                    if (hits == 0 || (aSum / 4) < 32) continue
                    val r = (rSum / hits).coerceIn(0, 255)
                    val g = (gSum / hits).coerceIn(0, 255)
                    val b = (bSum / hits).coerceIn(0, 255)
                    val lum = (r * 0.299f + g * 0.587f + b * 0.114f) / 255f
                    cells.add(LogoMosaicCell(nx, ny, Color.rgb(r, g, b), lum))
                }
            }
        }

        // High-res 17x17 fallback: crisp double-ring + sculpted "?" emblem mosaic when no custom logo is uploaded
        if (cells.size < 18) {
            cells.clear()
            for (gy in 0 until grid) {
                for (gx in 0 until grid) {
                    val nx = ((gx + 0.5f) / grid) * 2f - 1f
                    val ny = ((gy + 0.5f) / grid) * 2f - 1f
                    val dist = sqrt((nx * nx + ny * ny).toDouble()).toFloat()
                    val onOuterRing = dist in 0.78f..0.95f
                    val onQTopArc = (gy == 3 && gx in 6..10) || (gy == 4 && (gx in 5..6 || gx in 10..11)) || (gy == 5 && (gx == 5 || gx in 10..11))
                    val onQCurve = (gy == 6 && gx in 10..11) || (gy == 7 && gx in 8..10) || (gy == 8 && gx in 8..9) || (gy == 9 && gx in 8..9)
                    val onQDot = (gy in 11..12 && gx in 8..9)
                    if (onOuterRing || onQTopArc || onQCurve || onQDot) {
                        val col = if (onOuterRing) Color.rgb(236, 194, 108) else Color.rgb(255, 244, 214)
                        cells.add(LogoMosaicCell(nx, ny, col, if (onOuterRing) 0.78f else 0.96f))
                    }
                }
            }
        }

        cachedLogoId = logoId
        cachedLogoCells = cells
        return cells
    }

    private fun drawTornPagesLogoConvergence(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, channelLogoBitmap: Bitmap?, theme: VoxTheme,
        channelName: String, customTypeface: Typeface?
    ) {
        // 1. Rich dark luxury AE backdrop with rotating sacred geometry & golden dust
        CinematicEditorialAeEngine.drawCinemaEditorialBackdrop(
            canvas = canvas,
            width = w.toInt().coerceAtLeast(1),
            height = h.toInt().coerceAtLeast(1),
            sceneIndex = 0,
            progress = p,
            elapsedMs = (p * 4000f).toLong() + clock.beatIndex * 380L,
            unit = unit
        )

        val cx = w * 0.5f
        val cy = h * 0.44f
        val mosaicRadius = min(w, h) * 0.275f
        val cells = getLogoMosaicCells(channelLogoBitmap)
        val grid = 17f
        // Slight overlap (1.05f) eliminates harsh dark gaps so tiles fuse into a seamless luxury photomosaic
        val baseTileSize = (mosaicRadius * 2f / grid) * 1.05f

        val settleScale = 1f + 0.020f * clock.beatPulse
        val lockP = easeOutCubic(((p - 0.52f) / 0.34f).coerceIn(0f, 1f))

        // 2. Soft volumetric golden backlight halo behind the assembling emblem
        if (lockP > 0.01f) {
            bgPaint.shader = RadialGradient(
                cx, cy, mosaicRadius * 1.65f,
                intArrayOf(
                    Color.argb((lockP * 115).toInt(), 246, 206, 118),
                    Color.argb((lockP * 38).toInt(), 188, 122, 42),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, mosaicRadius * 1.65f, bgPaint)
            bgPaint.shader = null
        }

        // 3. Phase A (0.00 -> 0.72): Video assets spiral in from off-screen and physically arrange into the logo!
        //    Phase B (0.50 -> 1.00): Micro-beveled photo tiles fuse cleanly into the logo's exact colors & silhouette.
        val startSpread = max(w, h) * 0.74f
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val glazePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(0.8f, 1.1f * unit)
        }
        val tileRect = RectF()
        val tileCorner = 2.4f * unit

        cells.forEachIndexed { idx, cell ->
            val distNorm = sqrt((cell.nx * cell.nx + cell.ny * cell.ny).toDouble()).toFloat().coerceIn(0f, 1f)
            // Radial wave stagger (inner core locks slightly first, outer rim snaps in tightly behind it)
            val stagger = distNorm * 0.16f + ((idx * 13) % 11) / 11f * 0.06f
            val localP = ((p - stagger) / 0.56f).coerceIn(0f, 1f)
            val eased = easeOutExpo(localP)

            val angle = atan2(cell.ny.toDouble(), cell.nx.toDouble()).toFloat() + (1f - eased) * 1.55f
            val targetX = cx + cell.nx * mosaicRadius * settleScale
            val targetY = cy + cell.ny * mosaicRadius * settleScale
            val startX = cx + cos(angle) * startSpread
            val startY = cy + sin(angle) * startSpread

            val curX = startX * (1f - eased) + targetX * eased
            val curY = startY * (1f - eased) + targetY * eased
            val curScale = (2.15f - 1.15f * eased) * settleScale
            val curRot = ((idx * 37 % 70) - 35) * (1f - eased)
            val half = (baseTileSize * curScale) * 0.5f

            val bmp = assetAt(bitmaps, idx)
            canvas.save()
            canvas.translate(curX, curY)
            if (abs(curRot) > 0.3f) canvas.rotate(curRot)
            tileRect.set(-half, -half, half, half)

            val clip = Path().apply { addRoundRect(tileRect, tileCorner, tileCorner, Path.Direction.CW) }
            canvas.clipPath(clip)
            if (bmp != null && !bmp.isRecycled) {
                tilePaint.alpha = (95 + 160 * eased).toInt().coerceIn(0, 255)
                drawBitmapCoverInRect(canvas, bmp, tileRect, idx % 4, 1.08f)
            } else {
                glazePaint.color = cell.color
                glazePaint.alpha = (210 * eased).toInt().coerceIn(0, 255)
                canvas.drawRect(tileRect, glazePaint)
            }

            // Photomosaic color harmonization: tints each video asset tile into the exact logo cell color
            // while keeping the asset photography visibly woven through the mid-tones
            val tintStrength = ((p - 0.36f) / 0.42f).coerceIn(0f, 1f)
            if (tintStrength > 0.02f) {
                glazePaint.color = cell.color
                glazePaint.alpha = (tintStrength * 138f).toInt().coerceIn(0, 142)
                canvas.drawRect(tileRect, glazePaint)
            }
            // Delicate champagne-gold micro-bevel around each tile while flying & settling
            rimPaint.color = Color.argb(((0.38f - 0.16f * lockP) * 255).toInt().coerceIn(28, 110), 250, 224, 160)
            canvas.drawRoundRect(tileRect, tileCorner, tileCorner, rimPaint)
            canvas.restore()
        }

        // 4. Delicate translucent detail-weave for custom logos (NOT an opaque cover — keeps all asset tiles clearly visible!)
        if (channelLogoBitmap != null && !channelLogoBitmap.isRecycled && lockP > 0.05f) {
            val logoSize = mosaicRadius * 2f * settleScale
            val logoRect = RectF(cx - logoSize * 0.5f, cy - logoSize * 0.5f, cx + logoSize * 0.5f, cy + logoSize * 0.5f)
            val circleClip = Path().apply { addCircle(cx, cy, mosaicRadius * 0.99f * settleScale, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(circleClip)
            bmpPaint.alpha = (lockP * 112f).toInt().coerceIn(0, 118)
            drawBitmapCoverInRect(canvas, channelLogoBitmap, logoRect, 0, 1.0f)
            bmpPaint.alpha = 255

            // Glossy diagonal champagne-gold light sheen sweeping across the assembled asset-mosaic logo
            val sheenP = ((p - 0.66f) / 0.30f).coerceIn(0f, 1f)
            if (sheenP > 0.01f && sheenP < 0.99f) {
                val sx = (cx - mosaicRadius * 1.4f) + (mosaicRadius * 2.8f) * sheenP
                val sheenFade = sin(sheenP * PI.toFloat()).coerceIn(0f, 1f)
                bgPaint.shader = LinearGradient(
                    sx - mosaicRadius * 0.35f, cy - mosaicRadius, sx + mosaicRadius * 0.35f, cy + mosaicRadius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((118 * sheenFade).toInt(), 255, 242, 204),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, mosaicRadius * 1.02f * settleScale, bgPaint)
                bgPaint.shader = null
            }
            canvas.restore()
        }

        // 5. Dual concentric precision champagne-gold rings + rotating compass micro-ticks
        if (lockP > 0.02f) {
            val outerR = mosaicRadius * 1.05f * settleScale
            val ringGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.argb((lockP * 145).toInt(), 246, 212, 132)
                strokeWidth = 9f * unit
                maskFilter = BlurMaskFilter(max(4f, 14f * unit), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(cx, cy, outerR, ringGlow)

            strokePaint.color = Color.argb((lockP * 238).toInt(), 252, 230, 172)
            strokePaint.strokeWidth = 3.0f * unit
            canvas.drawCircle(cx, cy, outerR, strokePaint)

            // Secondary fine outer architectural halo ring with subtle rotating ticks
            val haloR = mosaicRadius * 1.13f * settleScale
            strokePaint.color = Color.argb((lockP * 92).toInt(), 244, 210, 134)
            strokePaint.strokeWidth = 1.2f * unit
            canvas.drawCircle(cx, cy, haloR, strokePaint)

            canvas.save()
            canvas.rotate(p * 28f, cx, cy)
            strokePaint.color = Color.argb((lockP * 155).toInt(), 252, 226, 160)
            strokePaint.strokeWidth = 1.6f * unit
            for (i in 0 until 24) {
                val a = (i * 15.0 * PI / 180.0)
                val r1 = haloR + 2f * unit
                val r2 = haloR + (if (i % 6 == 0) 11f else 5.5f) * unit
                canvas.drawLine(
                    cx + (cos(a) * r1).toFloat(), cy + (sin(a) * r1).toFloat(),
                    cx + (cos(a) * r2).toFloat(), cy + (sin(a) * r2).toFloat(),
                    strokePaint
                )
            }
            canvas.restore()

            // 6. Refined Luxury Editorial Channel Title + "PRESENTS" kicker with gold hairlines
            val label = channelName.trim().ifBlank { "SMOTION" }.uppercase()
            val titleY = cy + mosaicRadius * 1.38f
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = (if (h > w) 38f else 44f) * unit
                letterSpacing = 0.20f
                color = Color.argb((lockP * 248).toInt(), 252, 244, 224)
            }
            val maxTitleW = w * 0.84f
            val measuredW = titleP.measureText(label.take(28))
            if (measuredW > maxTitleW && measuredW > 1f) {
                titleP.textSize *= (maxTitleW / measuredW)
            }
            val titleGlow = Paint(titleP).apply {
                color = Color.argb((lockP * 125).toInt(), 242, 196, 98)
                maskFilter = BlurMaskFilter(max(3f, 12f * unit), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawText(label.take(28), cx, titleY, titleGlow)
            canvas.drawText(label.take(28), cx, titleY, titleP)

            // Subtle "PRESENTS" editorial kicker underneath with fine gold rules
            val kickerY = titleY + 30f * unit
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = 15f * unit
                letterSpacing = 0.34f
                color = Color.argb((lockP * 195).toInt(), 242, 208, 132)
            }
            val subText = "PRESENTS"
            val subW = subP.measureText(subText)
            strokePaint.color = Color.argb((lockP * 115).toInt(), 242, 208, 132)
            strokePaint.strokeWidth = 1.3f * unit
            canvas.drawLine(cx - subW * 0.5f - 46f * unit, kickerY - 5f * unit, cx - subW * 0.5f - 12f * unit, kickerY - 5f * unit, strokePaint)
            canvas.drawLine(cx + subW * 0.5f + 12f * unit, kickerY - 5f * unit, cx + subW * 0.5f + 46f * unit, kickerY - 5f * unit, strokePaint)
            canvas.drawText(subText, cx, kickerY, subP)
        }

        // 7. Subtle golden convergence shimmer right as tiles snap into place
        val snapFlash = exp(-18.0 * abs(p - 0.64f).toDouble()).toFloat()
        if (snapFlash > 0.04f) {
            bgPaint.shader = RadialGradient(
                cx, cy, mosaicRadius * 1.48f,
                intArrayOf(Color.argb((snapFlash * 155).toInt(), 255, 236, 178), Color.TRANSPARENT),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, mosaicRadius * 1.48f, bgPaint)
            bgPaint.shader = null
        }

        drawMuseumVignette(canvas, w, h, 0.40f)
    }

    // -------------------------------------------------------------------------
    // SHOT 9 (Final 1.5–2s Fade-Out): Asset-Formed Logo Hold + Golden Anamorphic Flare Sweep
    // -------------------------------------------------------------------------
    private fun drawChannelLogoHoldAndFlare(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float,
        bitmaps: List<Bitmap>, channelLogoBitmap: Bitmap?, theme: VoxTheme,
        channelName: String, customTypeface: Typeface?
    ) {
        drawTornPagesLogoConvergence(
            canvas = canvas,
            w = w,
            h = h,
            unit = unit,
            p = 1.0f,
            clock = BeatClock(0, 0, 0f, 0f, 0f, 0f),
            bitmaps = bitmaps,
            channelLogoBitmap = channelLogoBitmap,
            theme = theme,
            channelName = channelName,
            customTypeface = customTypeface
        )

        // Warm golden anamorphic light-leak flare sweeping into the next scene
        val sweepX = w * (1.15f - 1.35f * easeOutExpo(p))
        val flareW = w * 0.34f
        val fade = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        bgPaint.shader = LinearGradient(
            sweepX - flareW, 0f, sweepX + flareW, 0f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb((180 * fade).toInt(), 218, 64, 42),
                Color.argb((240 * fade).toInt(), 255, 234, 178),
                Color.argb((180 * fade).toInt(), 218, 64, 42),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.32f, 0.5f, 0.68f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(sweepX - flareW, 0f, sweepX + flareW, h, bgPaint)
        bgPaint.shader = null
    }

    // -------------------------------------------------------------------------
    // Procedural Torn-Paper Asset Card & Edge Generators
    // -------------------------------------------------------------------------
    private fun drawTornPaperAssetCard(
        canvas: Canvas,
        rect: RectF,
        bmp: Bitmap?,
        cropVariant: Int,
        zoom: Float,
        seed: Int,
        paperBorder: Float,
        alpha: Float,
        theme: VoxTheme,
        label: String,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val a = (alpha * 255).toInt().coerceIn(0, 255)
        if (a <= 2) return

        val outerPath = buildTornRectPath(rect, seed = seed, amp = max(4f * unit, paperBorder * 0.65f))

        // Soft paper drop shadow
        canvas.save()
        canvas.translate(7f * unit, 11f * unit)
        shadowPaint.color = Color.argb((a * 0.45f).toInt(), 8, 6, 5)
        canvas.drawPath(outerPath, shadowPaint)
        canvas.restore()

        // Cream fibrous torn-paper border
        fillPaint.color = Color.argb(a, 244, 236, 218)
        canvas.drawPath(outerPath, fillPaint)

        // Inner torn image clip
        val innerRect = RectF(
            rect.left + paperBorder,
            rect.top + paperBorder,
            rect.right - paperBorder,
            rect.bottom - paperBorder
        )
        if (innerRect.width() > 4f && innerRect.height() > 4f) {
            val innerPath = buildTornRectPath(innerRect, seed = seed + 17, amp = max(2.5f * unit, paperBorder * 0.30f))
            canvas.save()
            canvas.clipPath(innerPath)
            bmpPaint.alpha = a
            if (bmp != null && !bmp.isRecycled) {
                drawBitmapCoverInRect(canvas, bmp, innerRect, cropVariant, zoom)
            } else {
                drawArchivalPlateInRect(canvas, innerRect, theme, label, cropVariant, unit, customTypeface)
            }
            bmpPaint.alpha = 255
            canvas.restore()
        }

        // Painterly dry-brush gouache corner accents (Khua paint-collage texture)
        val dabColor = when (seed % 3) {
            0 -> Color.argb((a * 0.62f).toInt(), 212, 152, 54)   // warm ochre paint
            1 -> Color.argb((a * 0.56f).toInt(), 176, 52, 42)    // crimson gouache
            else -> Color.argb((a * 0.52f).toInt(), 62, 118, 154) // prussian blue wash
        }
        strokePaint.color = dabColor
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeWidth = max(4f * unit, paperBorder * 0.52f)
        val dabLen = min(rect.width(), rect.height()) * 0.16f
        canvas.drawLine(rect.left + 4f * unit, rect.top + 6f * unit, rect.left + dabLen, rect.top + 2f * unit, strokePaint)
        canvas.drawLine(rect.right - dabLen, rect.bottom - 3f * unit, rect.right - 4f * unit, rect.bottom - 7f * unit, strokePaint)
    }

    private fun buildTornRectPath(rect: RectF, seed: Int, amp: Float): Path {
        val path = Path()
        val stepsH = 14
        val stepsV = 10
        fun jitter(idx: Int): Float {
            val v = sin((idx * 12.9898 + seed * 78.233)) * 43758.5453
            val frac = (v - kotlin.math.floor(v)).toFloat()
            return (frac * 2f - 1f) * amp
        }

        path.moveTo(rect.left, rect.top)
        for (i in 1..stepsH) {
            val x = rect.left + (rect.width() * i / stepsH)
            val y = rect.top + jitter(i * 3 + 1)
            path.lineTo(x, y)
        }
        for (i in 1..stepsV) {
            val x = rect.right + jitter(i * 5 + 101)
            val y = rect.top + (rect.height() * i / stepsV)
            path.lineTo(x, y)
        }
        for (i in 1..stepsH) {
            val x = rect.right - (rect.width() * i / stepsH)
            val y = rect.bottom + jitter(i * 7 + 211)
            path.lineTo(x, y)
        }
        for (i in 1..stepsV) {
            val x = rect.left + jitter(i * 11 + 307)
            val y = rect.bottom - (rect.height() * i / stepsV)
            path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun buildTornCirclePath(cx: Float, cy: Float, radius: Float, seed: Int, amp: Float): Path {
        val path = Path()
        val segs = 36
        for (i in 0 until segs) {
            val ang = (i.toDouble() / segs.toDouble()) * 2.0 * PI
            val v = sin((i * 19.13 + seed * 47.7)) * 23421.63
            val frac = (v - kotlin.math.floor(v)).toFloat()
            val r = radius + (frac * 2f - 1f) * amp
            val x = cx + (cos(ang) * r).toFloat()
            val y = cy + (sin(ang) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun buildTornVerticalLinePath(x: Float, h: Float, seed: Int, amp: Float): Path {
        val path = Path()
        val steps = 22
        for (i in 0..steps) {
            val y = h * i / steps
            val v = sin((i * 17.3 + seed * 31.7)) * 12345.6
            val frac = (v - kotlin.math.floor(v)).toFloat()
            val jx = x + (frac * 2f - 1f) * amp
            if (i == 0) path.moveTo(jx, y) else path.lineTo(jx, y)
        }
        return path
    }

    private fun apply3DPerspective(canvas: Canvas, cx: Float, cy: Float, rotX: Float, rotY: Float, unit: Float) {
        cam3D.save()
        cam3D.setLocation(0f, 0f, -14f / unit.coerceAtLeast(0.4f))
        cam3D.rotateX(rotX)
        cam3D.rotateY(rotY)
        cam3D.getMatrix(camMatrix)
        cam3D.restore()
        camMatrix.preTranslate(-cx, -cy)
        camMatrix.postTranslate(cx, cy)
        canvas.concat(camMatrix)
    }

    private fun drawOrnateGoldFrame(
        canvas: Canvas, rect: RectF, bmp: Bitmap?, cropVariant: Int, unit: Float,
        alpha: Float, isHeroFrame: Boolean, theme: VoxTheme, label: String, customTypeface: Typeface?
    ) {
        val a = (alpha * 255).toInt().coerceIn(0, 255)
        val radius = (if (isHeroFrame) 18f else 13f) * unit
        val border = (if (isHeroFrame) 5f else 3.5f) * unit

        // Deep soft luxury cinema drop shadow
        val softShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((a * 0.68f).toInt(), 4, 4, 8)
            maskFilter = BlurMaskFilter(max(4f, 20f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        tmpRect.set(rect.left + 6f * unit, rect.top + 14f * unit, rect.right + 6f * unit, rect.bottom + 14f * unit)
        canvas.drawRoundRect(tmpRect, radius, radius, softShadow)

        // Sleek obsidian matte backing card
        fillPaint.color = Color.argb(a, 16, 15, 20)
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        val inner = RectF(rect.left + border, rect.top + border, rect.right - border, rect.bottom - border)
        val clipPath = Path().apply { addRoundRect(inner, (radius - border).coerceAtLeast(2f), (radius - border).coerceAtLeast(2f), Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        bmpPaint.alpha = a
        if (bmp != null && !bmp.isRecycled) {
            drawBitmapCoverInRect(canvas, bmp, inner, cropVariant, 1.06f)
        } else {
            drawArchivalPlateInRect(canvas, inner, theme, label, cropVariant, unit, customTypeface)
        }
        bmpPaint.alpha = 255
        canvas.restore()

        // Ultra-fine champagne gold hairline editorial rim
        strokePaint.color = Color.argb((a * 0.85f).toInt(), 246, 218, 148)
        strokePaint.strokeWidth = (if (isHeroFrame) 3.2f else 2.2f) * unit
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }

    private fun drawAssetOrPlate(
        canvas: Canvas, w: Float, h: Float, bmp: Bitmap?, cropVariant: Int, zoom: Float,
        theme: VoxTheme, label: String, unit: Float, customTypeface: Typeface?
    ) {
        val full = RectF(0f, 0f, w, h)
        if (bmp != null && !bmp.isRecycled) {
            drawBitmapCoverInRect(canvas, bmp, full, cropVariant, zoom)
        } else {
            drawArchivalPlateInRect(canvas, full, theme, label, cropVariant, unit, customTypeface)
        }
    }

    private fun drawBitmapCoverInRect(canvas: Canvas, bmp: Bitmap, dst: RectF, cropVariant: Int, zoom: Float) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val dw = dst.width().coerceAtLeast(1f)
        val dh = dst.height().coerceAtLeast(1f)
        val scale = max(dw / bw, dh / bh) * zoom.coerceAtLeast(1f)
        val biasX = when (cropVariant % 4) { 1 -> -0.10f; 2 -> 0.10f; else -> 0f }
        val biasY = when (cropVariant % 4) { 1 -> -0.08f; 3 -> 0.08f; else -> 0f }
        val tx = dst.centerX() - bw * scale * (0.5f + biasX * 0.25f)
        val ty = dst.centerY() - bh * scale * (0.5f + biasY * 0.25f)
        matrix.reset()
        matrix.postScale(scale, scale)
        matrix.postTranslate(tx, ty)
        canvas.drawBitmap(bmp, matrix, bmpPaint)
    }

    private fun drawArchivalPlateInRect(
        canvas: Canvas, rect: RectF, theme: VoxTheme, label: String, variant: Int, unit: Float, customTypeface: Typeface?
    ) {
        val topColors = intArrayOf(Color.rgb(36, 30, 26), Color.rgb(24, 34, 44), Color.rgb(48, 26, 22), Color.rgb(28, 38, 30))
        val botColors = intArrayOf(Color.rgb(18, 15, 13), Color.rgb(12, 18, 24), Color.rgb(22, 13, 12), Color.rgb(14, 20, 16))
        val i = abs(variant) % topColors.size
        bgPaint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, topColors[i], botColors[i], Shader.TileMode.CLAMP)
        canvas.drawRect(rect, bgPaint)
        bgPaint.shader = null
        textPaint.typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.argb(65, 244, 232, 206)
        textPaint.textSize = (rect.width() * 0.08f).coerceIn(20f * unit, 68f * unit)
        canvas.drawText(label.uppercase().take(18), rect.centerX(), rect.centerY() + textPaint.textSize * 0.32f, textPaint)
    }

    private fun drawCameraMotionBlurStreaks(
        canvas: Canvas, w: Float, h: Float, unit: Float, rig: CameraRigState
    ) {
        val s = rig.blurStreakStrength.coerceIn(0f, 1f)
        if (s <= 0.05f) return
        val cx = w * 0.5f
        val cy = h * 0.5f

        if (rig.isRadialBlur) {
            // Radial crash-zoom speed lines radiating from viewport center
            val maxR = hypot(w, h) * 0.65f
            val innerR = min(w, h) * (0.28f - 0.10f * s)
            strokePaint.strokeCap = Paint.Cap.ROUND
            for (i in 0 until 26) {
                val ang = (i.toDouble() / 26.0) * 2.0 * PI + (s * 0.25)
                val alpha = ((45 + (i % 4) * 28) * s).toInt().coerceIn(0, 185)
                strokePaint.color = Color.argb(alpha, 255, 240, 206)
                strokePaint.strokeWidth = (3f + (i % 3) * 2.5f) * unit
                val r1 = innerR + ((i * 37) % 90) * unit
                val r2 = maxR
                canvas.drawLine(
                    cx + (cos(ang) * r1).toFloat(), cy + (sin(ang) * r1).toFloat(),
                    cx + (cos(ang) * r2).toFloat(), cy + (sin(ang) * r2).toFloat(),
                    strokePaint
                )
            }
        } else {
            // Directional whip-pan motion-blur smears aligned to pan angle
            canvas.save()
            canvas.rotate(rig.blurAngleDeg, cx, cy)
            val span = hypot(w, h) * 0.85f
            val streakLen = span * (0.28f + 0.55f * s)
            strokePaint.strokeCap = Paint.Cap.ROUND
            for (i in 0 until 18) {
                val frac = (i.toFloat() / 17f) - 0.5f
                val y = cy + frac * span * 0.82f
                val offset = (((i * 113) % 100) / 100f - 0.5f) * span * 0.35f
                val alpha = ((38 + (i % 4) * 24) * s).toInt().coerceIn(0, 165)
                strokePaint.color = Color.argb(alpha, 255, 244, 218)
                strokePaint.strokeWidth = (4f + (i % 4) * 3.5f) * unit
                canvas.drawLine(cx + offset - streakLen * 0.5f, y, cx + offset + streakLen * 0.5f, y, strokePaint)
            }
            canvas.restore()
        }
    }

    private fun drawSubtleFilmGrain(canvas: Canvas, w: Float, h: Float, unit: Float, seed: Int) {
        fillPaint.color = Color.argb(18, 255, 245, 225)
        for (i in 0 until 24) {
            val x = (((seed * 73 + i * 199) % 1000) / 1000f) * w
            val y = (((seed * 131 + i * 277) % 1000) / 1000f) * h
            canvas.drawCircle(x, y, 1.4f * unit, fillPaint)
        }
    }

    private fun drawMuseumVignette(canvas: Canvas, w: Float, h: Float, strength: Float) {
        val alpha = (strength * 255).toInt().coerceIn(0, 220)
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.5f, hypot(w * 0.5f, h * 0.5f) * 1.05f,
            intArrayOf(Color.TRANSPARENT, Color.argb(alpha / 3, 0, 0, 0), Color.argb(alpha, 0, 0, 0)),
            floatArrayOf(0.45f, 0.78f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null
    }

    private fun wrapTextLines(text: String, maxCharsPerLine: Int, maxLines: Int): List<String> {
        // v13.3.3: Never truncate or drop trailing words (e.g. "7 DAYS?") — keep the entire title intact.
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return listOf("SMOTION")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            if (current.isEmpty()) {
                current.append(w)
            } else if (current.length + 1 + w.length <= maxCharsPerLine || lines.size >= maxLines - 1) {
                current.append(' ').append(w)
            } else {
                lines += current.toString()
                current = StringBuilder(w)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }

    private fun easeInCubic(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * x }
    private fun easeOutCubic(t: Float): Float { val x = 1f - t.coerceIn(0f, 1f); return 1f - x * x * x }
    private fun easeInOutCubic(t: Float): Float { val x = t.coerceIn(0f, 1f); return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f }
    private fun easeOutExpo(t: Float): Float { val x = t.coerceIn(0f, 1f); return if (x >= 1f) 1f else 1f - 2f.pow(-10f * x) }
    private fun easeOutBack(t: Float): Float { val x = t.coerceIn(0f, 1f); val c1 = 1.70158f; val c3 = c1 + 1f; return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2) }

    // -------------------------------------------------------------------------
    // PAINTERLY GOUACHE & IMPASTO BRUSH-STROKE ENGINE (Khua Reference Paint Look)
    // -------------------------------------------------------------------------
    private fun drawPaintedCanvasBackdrop(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        clock: BeatClock,
        beat: BeatState
    ) {
        // v13.4.4: Rich 2-color luxury AE cinema backdrop with rotating mandala/sunburst & golden bokeh dust (zero flat stripes!)
        CinematicEditorialAeEngine.drawCinemaEditorialBackdrop(
            canvas = canvas,
            width = w.toInt().coerceAtLeast(1),
            height = h.toInt().coerceAtLeast(1),
            sceneIndex = beat.assetIndex + beat.phase.ordinal,
            progress = beat.phaseProgress,
            elapsedMs = clock.beatIndex * 500L + (beat.phaseProgress * 2000f).toLong(),
            unit = unit
        )
    }

    private fun drawPainterlyBrushStrokes(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        clock: BeatClock,
        beat: BeatState,
        elapsedMs: Long
    ) {
        // v13.4.4: Replaced flat horizontal bars with lush 3-plane AE foreground depth bokeh + beat-synced anamorphic light leaks!
        val wi = w.toInt().coerceAtLeast(1)
        val hi = h.toInt().coerceAtLeast(1)
        CinematicEditorialAeEngine.drawForegroundBokehFraming(
            canvas = canvas,
            width = wi,
            height = hi,
            sceneIndex = beat.assetIndex + beat.phase.ordinal,
            progress = beat.phaseProgress,
            elapsedMs = elapsedMs,
            unit = unit
        )
        // Subtle warm anamorphic light-leak flash on fresh shot transitions
        if (beat.phaseProgress < 0.16f && beat.phase != IntroBeatPhase.ANAMORPHIC_FLASH_OUT) {
            val leakMs = ((beat.phaseProgress / 0.16f) * 440f).toLong()
            CinematicEditorialAeEngine.drawAnamorphicLightLeakWipe(
                canvas = canvas,
                width = wi,
                height = hi,
                elapsedMs = leakMs,
                unit = unit
            )
        }
    }
}
