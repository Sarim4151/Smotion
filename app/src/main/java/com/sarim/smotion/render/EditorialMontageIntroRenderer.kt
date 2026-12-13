package com.sarim.smotion.render

import android.graphics.Bitmap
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

/**
 * Smotion v11.5.0 — 120 BPM Song-Synced Master Cinematic Asset Intro Engine (Khua Style).
 *
 * Locked directly to the bundled 45-second 120 BPM Latin-jazz / bossa-nova male-vocal song
 * (`res/raw/smotion_khua_intro_45s.mp3`, 500 ms per beat, 2000 ms per 4-beat bar):
 *  - 0.0s – 4.0s  (Solo conga/hand-drum fill): Archival paper `>|` shutter pulsing on every 500ms drum hit
 *  - 4.0s – 12.0s (Vocals + bouncy nylon guitar): Split-horizon converge & beat-quantized match-cuts
 *  - 12.0s – 16.0s: Obsidian glowing eye-slit aperture pulsing warm amber rim-light on every rimshot
 *  - 16.0s – 20.0s: Radial zoom-out into 3D Antique Gold Museum Frame swaying on the 120 BPM groove
 *  - 20.0s – 26.0s (BIG CHORUS DROP!): 3D tilted burned-edge parchment crimson-serif title slam
 *  - 26.0s – 32.0s: Giant 3D depth-layered amber typography slamming words on exact 2-beat hits
 *  - 32.0s – 37.0s: Spinning gold medallion portal over starlit sky kicking faster on downbeats
 *  - 37.0s – 43.0s: Pleated crimson velvet curtains + 2.5D floating museum frames popping on each beat
 *  - 43.0s – 45.0s (2s song fade-out): Golden anamorphic flare sweep & cream flash into Scene 1
 *
 * Also adapts seamlessly when shortened to 7s or 15s while keeping all animations locked to 120 BPM.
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
     * Exact 120 BPM musical beat clock (500ms/beat, 2000ms/bar) driving every camera pump,
     * glow pulse, 3D sway, and transition flash in the intro.
     */
    fun computeBeatClock(elapsedMs: Long): BeatClock {
        val safeMs = elapsedMs.coerceAtLeast(0L)
        val beatIndex = (safeMs / BEAT_MS).toInt()
        val barIndex = beatIndex / 4
        val beatPhase = ((safeMs % BEAT_MS).toFloat() / BEAT_MS.toFloat()).coerceIn(0f, 1f)
        // Sharp percussive attack with smooth exponential decay on every 500ms beat
        val beatPulse = exp(-beatPhase * 5.2f).coerceIn(0f, 1f)
        val barPhase = ((safeMs % (BEAT_MS * 4L)).toFloat() / (BEAT_MS * 4L).toFloat()).coerceIn(0f, 1f)
        val barPulse = exp(-barPhase * 4.5f).coerceIn(0f, 1f)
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
                    useStickerCutout = false,
                    removeLightBackground = false,
                    skipped = false
                )
            }
    }

    /**
     * Exact song-structure choreography for 45s full-song intros (or proportional fallback for shorter durations).
     */
    fun computeSongSyncedBeatState(
        elapsedMs: Long,
        sceneDurationMs: Long,
        assetCount: Int
    ): BeatState {
        val n = max(1, assetCount)
        if (sceneDurationMs < 30_000L) {
            val p = (elapsedMs.toFloat() / max(1L, sceneDurationMs).toFloat()).coerceIn(0f, 1f)
            return computeBeatState(EditorialIntroStyle.KHUA_GALLERY, p, n)
        }

        val sec = (elapsedMs.coerceAtLeast(0L) / 1000f)
        val clock = computeBeatClock(elapsedMs)

        return when {
            // 0.0s - 4.0s: Solo conga & hand-drum percussion fill!
            sec < 4.0f -> {
                val lp = (sec / 4.0f).coerceIn(0f, 1f)
                val flash = if (sec > 3.80f) ((sec - 3.80f) / 0.20f) * 0.55f else 0f
                BeatState(IntroBeatPhase.SHUTTER_OPEN, lp, 0, flash)
            }
            // 4.0s - 12.0s: Vocals + bouncy nylon-guitar groove! Cut cleanly every 2s (4 beats)
            sec < 12.0f -> {
                val lp = ((sec - 4.0f) / 8.0f).coerceIn(0f, 1f)
                val barSlot = ((sec - 4.0f) / 2.0f).toInt().coerceIn(0, 3)
                val flash = if (clock.barPulse > 0.72f) (clock.barPulse - 0.72f) * 1.4f else 0f
                BeatState(IntroBeatPhase.SPLIT_AND_MATCH_CUTS, lp, barSlot % n, flash)
            }
            // 12.0s - 16.0s: Glowing obsidian eye-slit aperture breathing on every beat
            sec < 16.0f -> {
                val lp = ((sec - 12.0f) / 4.0f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.APERTURE_SLIT, lp, 4 % n, 0f)
            }
            // 16.0s - 20.0s: Pre-chorus build -> 3D Antique Gold Museum Frame zoom-out
            sec < 20.0f -> {
                val lp = ((sec - 16.0f) / 4.0f).coerceIn(0f, 1f)
                val flash = if (sec > 19.75f) ((sec - 19.75f) / 0.25f) * 0.65f else 0f
                BeatState(IntroBeatPhase.GOLD_FRAME_ZOOM, lp, 5 % n, flash)
            }
            // 20.0s - 26.0s: BIG CHORUS DROP! 3D Tilted Parchment Title Card slams in right at 20.0s
            sec < 26.0f -> {
                val lp = ((sec - 20.0f) / 6.0f).coerceIn(0f, 1f)
                val flash = if (sec < 20.22f) (1f - (sec - 20.0f) / 0.22f) * 0.60f else 0f
                BeatState(IntroBeatPhase.PARCHMENT_PEEL_TITLE, lp, 5 % n, flash)
            }
            // 26.0s - 32.0s: Chorus peak -> Giant 3D kinetic amber words hitting every 2 beats
            sec < 32.0f -> {
                val lp = ((sec - 26.0f) / 6.0f).coerceIn(0f, 1f)
                val subIdx = ((sec - 26.0f) / 2.0f).toInt()
                val flash = if (clock.barPulse > 0.75f) 0.35f * clock.barPulse else 0f
                BeatState(IntroBeatPhase.KINETIC_DEPTH_TYPE, lp, (6 + subIdx) % n, flash)
            }
            // 32.0s - 37.0s: Spinning gold medallion portal over starlit night sky
            sec < 37.0f -> {
                val lp = ((sec - 32.0f) / 5.0f).coerceIn(0f, 1f)
                val flash = if (sec > 36.75f) ((sec - 36.75f) / 0.25f) * 0.65f else 0f
                BeatState(IntroBeatPhase.SPIN_PORTAL, lp, 7 % n, flash)
            }
            // 37.0s - 43.0s: Pleated crimson velvet curtains + 2.5D floating gallery wall
            sec < 43.0f -> {
                val lp = ((sec - 37.0f) / 6.0f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.CURTAIN_GALLERY_WALL, lp, 0, 0f)
            }
            // 43.0s - 45.0s: 2-second musical fade-out -> Golden anamorphic flare sweep into Scene 1
            else -> {
                val lp = ((sec - 43.0f) / 2.0f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.ANAMORPHIC_FLASH_OUT, lp, 0, easeInCubic(lp))
            }
        }
    }

    /**
     * Normalized 9-act timeline fallback for shorter intro durations (7s / 15s).
     */
    fun computeBeatState(
        @Suppress("UNUSED_PARAMETER") style: EditorialIntroStyle,
        progress: Float,
        assetCount: Int
    ): BeatState {
        val p = progress.coerceIn(0f, 1f)
        val n = max(1, assetCount)

        return when {
            p < 0.11f -> {
                val lp = (p / 0.11f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.SHUTTER_OPEN, lp, 0, if (lp > 0.88f) (lp - 0.88f) / 0.12f * 0.45f else 0f)
            }
            p < 0.25f -> {
                val lp = ((p - 0.11f) / 0.14f).coerceIn(0f, 1f)
                val cuts = 3
                val slot = min(cuts - 1, (lp * cuts).toInt())
                val sp = (lp * cuts) - slot
                val flash = if (sp < 0.14f) (1f - sp / 0.14f) * 0.48f else 0f
                BeatState(IntroBeatPhase.SPLIT_AND_MATCH_CUTS, lp, slot % n, flash)
            }
            p < 0.37f -> BeatState(IntroBeatPhase.APERTURE_SLIT, ((p - 0.25f) / 0.12f).coerceIn(0f, 1f), 3 % n, 0f)
            p < 0.49f -> {
                val lp = ((p - 0.37f) / 0.12f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.GOLD_FRAME_ZOOM, lp, 4 % n, if (lp < 0.10f) (1f - lp / 0.10f) * 0.42f else 0f)
            }
            p < 0.62f -> BeatState(IntroBeatPhase.PARCHMENT_PEEL_TITLE, ((p - 0.49f) / 0.13f).coerceIn(0f, 1f), 4 % n, 0f)
            p < 0.74f -> {
                val lp = ((p - 0.62f) / 0.12f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.KINETIC_DEPTH_TYPE, lp, 5 % n, if (lp < 0.10f) (1f - lp / 0.10f) * 0.40f else 0f)
            }
            p < 0.85f -> {
                val lp = ((p - 0.74f) / 0.11f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.SPIN_PORTAL, lp, 6 % n, if (lp > 0.86f) ((lp - 0.86f) / 0.14f) * 0.70f else 0f)
            }
            p < 0.96f -> BeatState(IntroBeatPhase.CURTAIN_GALLERY_WALL, ((p - 0.85f) / 0.11f).coerceIn(0f, 1f), 0, 0f)
            else -> {
                val lp = ((p - 0.96f) / 0.04f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.ANAMORPHIC_FLASH_OUT, lp, 0, easeInCubic(lp))
            }
        }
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
        channelWatermark: String
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val unit = min(w, h) / 1080f

        val bitmaps = layers.mapNotNull { it.frameAt(elapsedMs) }.filter { !it.isRecycled && it.width > 0 && it.height > 0 }
        val titleText = scene.headline.ifBlank { channelWatermark.ifBlank { "SMOTION" } }.trim()
        val subtitleText = scene.graphicCalloutText.ifBlank { channelWatermark }.trim()
        val clock = computeBeatClock(elapsedMs)
        val beat = computeSongSyncedBeatState(elapsedMs, sceneDurationMs, max(1, bitmaps.size))

        // Subtle global 120 BPM musical camera pump on active rhythm sections
        val pumpActive = beat.phase != IntroBeatPhase.SHUTTER_OPEN && beat.phase != IntroBeatPhase.ANAMORPHIC_FLASH_OUT
        val camSaved = canvas.save()
        if (pumpActive) {
            val beatScale = 1.0f + 0.026f * clock.beatPulse + 0.016f * clock.barPulse
            canvas.scale(beatScale, beatScale, w * 0.5f, h * 0.5f)
        }

        when (beat.phase) {
            IntroBeatPhase.SHUTTER_OPEN -> drawKineticShutterOpen(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps.firstOrNull(), theme, titleText, customTypeface
            )
            IntroBeatPhase.SPLIT_AND_MATCH_CUTS -> drawSplitAndMatchCuts(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.APERTURE_SLIT -> drawGlowingApertureSlit(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.GOLD_FRAME_ZOOM -> drawGoldFrameZoom(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.PARCHMENT_PEEL_TITLE -> drawParchmentPeelOverFrame(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, subtitleText, customTypeface
            )
            IntroBeatPhase.KINETIC_DEPTH_TYPE -> drawKineticDepthTypography(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.SPIN_PORTAL -> drawSpinningMedallionPortal(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.CURTAIN_GALLERY_WALL -> drawVelvetCurtainGalleryWall(
                canvas, w, h, unit, beat.phaseProgress, clock, bitmaps, theme, titleText, subtitleText, customTypeface
            )
            IntroBeatPhase.ANAMORPHIC_FLASH_OUT -> drawAnamorphicFlareSweep(
                canvas, w, h, unit, beat.phaseProgress, bitmaps.firstOrNull(), theme, titleText, customTypeface
            )
        }

        canvas.restoreToCount(camSaved)

        if (pumpActive) {
            drawSubtleFilmGrain(canvas, w, h, unit, (elapsedMs / 42L).toInt())
        }

        if (beat.flashAlpha > 0.01f) {
            fillPaint.color = Color.rgb(248, 236, 228)
            fillPaint.alpha = (beat.flashAlpha.coerceIn(0f, 1f) * 255f).toInt()
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.alpha = 255
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 1 (0-4s Solo Conga Fill): Archival Paper + Beat-Pulsing `>|` Shutter
    // -------------------------------------------------------------------------
    private fun drawKineticShutterOpen(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        firstBmp: Bitmap?, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        val openP = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
        val openEase = easeOutExpo(openP)
        if (openEase > 0.01f) {
            drawAssetOrPlate(canvas, w, h, firstBmp, 0, 1.24f - 0.18f * openEase, theme, title, unit, customTypeface)
        }

        fillPaint.color = Color.rgb(245, 243, 238)
        val gapHalf = (w * 0.56f) * openEase
        if (openEase < 0.99f) {
            canvas.drawRect(0f, 0f, w * 0.5f - gapHalf, h, fillPaint)
            canvas.drawRect(w * 0.5f + gapHalf, 0f, w, h, fillPaint)
        }

        val glyphAlpha = (1f - openEase * 1.5f).coerceIn(0f, 1f)
        if (glyphAlpha > 0.02f) {
            val beatKick = 1f + 0.14f * clock.beatPulse
            val snap = easeOutBack((p / 0.38f).coerceIn(0f, 1f))
            val cx = w * 0.5f
            val cy = h * 0.5f
            val barW = 28f * unit * beatKick
            val barH = 124f * unit * (0.35f + 0.65f * snap) * beatKick
            val spread = (1f - snap) * 145f * unit + clock.beatPulse * 14f * unit

            // Kinetic diagonal drum-hit slash bursts on every 500ms conga hit
            val slashAlpha = (clock.beatPulse * 115 * glyphAlpha).toInt().coerceIn(0, 140)
            if (slashAlpha > 6) {
                for (i in 0..2) {
                    val off = i * 11f * unit
                    strokePaint.color = Color.argb((slashAlpha / (i + 1)), 18, 18, 18)
                    strokePaint.strokeWidth = (20f - i * 5f) * unit
                    val dir = if (clock.beatIndex % 2 == 0) 1f else -1f
                    canvas.drawLine(cx - 210f * unit * dir + off, cy + 175f * unit, cx + 190f * unit * dir - off, cy - 175f * unit, strokePaint)
                }
            }

            fillPaint.color = Color.rgb(16, 16, 16)
            fillPaint.alpha = (glyphAlpha * 255).toInt()
            canvas.drawRect(cx + 12f * unit + spread, cy - barH * 0.5f, cx + 12f * unit + barW + spread, cy + barH * 0.5f, fillPaint)

            strokePaint.color = Color.rgb(16, 16, 16)
            strokePaint.alpha = (glyphAlpha * 255).toInt()
            strokePaint.strokeWidth = 10f * unit * beatKick
            strokePaint.strokeCap = Paint.Cap.SQUARE
            strokePaint.strokeJoin = Paint.Join.MITER
            val chev = Path().apply {
                val lx = cx - 46f * unit - spread
                moveTo(lx, cy - 36f * unit * beatKick)
                lineTo(lx + 34f * unit * beatKick, cy)
                lineTo(lx, cy + 36f * unit * beatKick)
            }
            canvas.drawPath(chev, strokePaint)
            fillPaint.alpha = 255
            strokePaint.alpha = 255
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 2 (4-12s Groove): Split-Horizon Converge & Beat-Quantized Match-Cuts
    // -------------------------------------------------------------------------
    private fun drawSplitAndMatchCuts(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null

        if (assetIndex == 0 && p < 0.28f) {
            canvas.drawColor(Color.rgb(228, 218, 198))
            val converge = easeOutExpo((p / 0.25f).coerceIn(0f, 1f))
            val slide = (1f - converge) * w * 0.24f

            canvas.save()
            canvas.clipRect(0f, 0f, w * 0.5f, h)
            canvas.translate(-slide, 0f)
            drawAssetOrPlate(canvas, w, h, bmp, 0, 1.08f + 0.06f * converge + 0.03f * clock.beatPulse, theme, title, unit, customTypeface)
            canvas.restore()

            val bmpR = if (bitmaps.size > 1) bitmaps[1] else bmp
            canvas.save()
            canvas.clipRect(w * 0.5f, 0f, w, h)
            canvas.translate(slide, 0f)
            drawAssetOrPlate(canvas, w, h, bmpR, 2, 1.08f + 0.06f * converge + 0.03f * clock.beatPulse, theme, title, unit, customTypeface)
            canvas.restore()

            if (converge < 0.94f) {
                fillPaint.color = Color.argb(((1f - converge) * 200).toInt(), 255, 244, 214)
                canvas.drawRect(w * 0.5f - 4f * unit, 0f, w * 0.5f + 4f * unit, h, fillPaint)
            }
        } else {
            val punch = 1.05f + 0.12f * clock.beatPulse + 0.08f * (1f - clock.beatPhase)
            val tilt = clock.swayWave * 1.8f
            canvas.save()
            canvas.rotate(tilt, w * 0.5f, h * 0.5f)
            drawAssetOrPlate(canvas, w, h, bmp, (assetIndex + clock.beatIndex / 2) % 4, punch, theme, title, unit, customTypeface)
            canvas.restore()
        }
        drawMuseumVignette(canvas, w, h, 0.44f)
    }

    // -------------------------------------------------------------------------
    // SHOT 3 (12-16s): Obsidian Glowing Eye-Slit Breathing on Every 500ms Beat
    // -------------------------------------------------------------------------
    private fun drawGlowingApertureSlit(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        canvas.drawColor(Color.rgb(12, 10, 9))
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null

        val openEase = easeOutCubic(p)
        val slitW = w * (0.62f + 0.24f * openEase + 0.03f * clock.beatPulse)
        val slitH = h * (0.16f + 0.22f * openEase + 0.035f * clock.beatPulse)
        val left = (w - slitW) * 0.5f
        val top = (h - slitH) * 0.5f
        tmpRect.set(left, top, left + slitW, top + slitH)

        // Warm amber glow breathing strongly on every percussion hit
        val glowBoost = 1f + 0.75f * clock.beatPulse
        for (i in 5 downTo 1) {
            val pad = i * 11f * unit * (1f + 0.12f * clock.beatPulse)
            strokePaint.color = Color.argb(((34 / i + 10) * glowBoost).toInt().coerceIn(0, 190), 242, 162, 78)
            strokePaint.strokeWidth = 16f * unit
            canvas.drawRoundRect(left - pad, top - pad, left + slitW + pad, top + slitH + pad, 16f * unit, 16f * unit, strokePaint)
        }

        canvas.save()
        val clipPath = Path().apply { addRoundRect(tmpRect, 10f * unit, 10f * unit, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        canvas.translate((openEase - 0.5f) * 64f * unit + clock.swayWave * 14f * unit, 0f)
        drawAssetOrPlate(canvas, w, h, bmp, (assetIndex + 1) % 4, 1.32f - 0.10f * openEase + 0.04f * clock.beatPulse, theme, title, unit, customTypeface)
        canvas.restore()

        strokePaint.color = Color.argb((195 + 55 * clock.beatPulse).toInt().coerceAtMost(255), 255, 218, 156)
        strokePaint.strokeWidth = (3.5f + 1.5f * clock.beatPulse) * unit
        canvas.drawRoundRect(tmpRect, 10f * unit, 10f * unit, strokePaint)
    }

    // -------------------------------------------------------------------------
    // SHOT 4 (16-20s Pre-Chorus): 3D Antique Gold Frame Swaying on Bossa Groove
    // -------------------------------------------------------------------------
    private fun drawGoldFrameZoom(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.45f, max(w, h) * 0.78f,
            intArrayOf(Color.rgb(86, 104, 84), Color.rgb(42, 54, 44)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val settle = easeOutExpo(p)
        val scale = (1.62f - 0.62f * settle) * (1f + 0.03f * clock.beatPulse)
        val fw = w * (if (h > w) 0.82f else 0.70f) * scale
        val fh = h * (if (h > w) 0.42f else 0.72f) * scale
        val cx = w * 0.5f
        val cy = h * 0.5f

        canvas.save()
        apply3DPerspective(
            canvas, cx, cy,
            rotX = (1f - settle) * 14f + clock.beatPulse * 2.5f,
            rotY = (1f - settle) * -18f + clock.swayWave * 6f,
            unit = unit
        )
        drawOrnateGoldFrame(
            canvas, RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
            bmp, assetIndex % 4, unit, 1f, isHeroFrame = true, theme = theme, label = title, customTypeface = customTypeface
        )
        canvas.restore()

        if (settle < 0.78f) {
            val rayAlpha = ((1f - settle / 0.78f) * 95 + 30 * clock.beatPulse).toInt().coerceIn(0, 140)
            strokePaint.color = Color.argb(rayAlpha, 255, 240, 200)
            strokePaint.strokeWidth = 3f * unit
            for (i in 0 until 20) {
                val ang = (i / 20.0) * PI * 2.0
                val r1 = min(w, h) * 0.34f
                val r2 = max(w, h) * 0.68f
                canvas.drawLine(cx + cos(ang).toFloat() * r1, cy + sin(ang).toFloat() * r1, cx + cos(ang).toFloat() * r2, cy + sin(ang).toFloat() * r2, strokePaint)
            }
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 5 (20-26s CHORUS DROP!): 3D Tilted Parchment Title Card Over Gold Frame
    // -------------------------------------------------------------------------
    private fun drawParchmentPeelOverFrame(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, subtitle: String, customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.45f, max(w, h) * 0.78f,
            intArrayOf(Color.rgb(86, 104, 84), Color.rgb(42, 54, 44)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val cx = w * 0.5f
        val cy = h * 0.5f
        val tiltEase = easeOutCubic(p)
        val fw = w * (if (h > w) 0.80f else 0.66f)
        val fh = h * (if (h > w) 0.42f else 0.70f)

        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 6f * tiltEase, rotY = -12f * tiltEase + clock.swayWave * 4f, unit = unit)
        canvas.rotate(4f * tiltEase, cx, cy)
        drawOrnateGoldFrame(
            canvas, RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
            bmp, assetIndex % 4, unit, 1f, isHeroFrame = true, theme = theme, label = title, customTypeface = customTypeface
        )
        canvas.restore()

        val slam = easeOutBack((p / 0.35f).coerceIn(0f, 1f))
        val pulseScale = 1f + 0.032f * clock.beatPulse
        val cardW = w * (if (h > w) 0.82f else 0.64f) * (0.76f + 0.24f * slam) * pulseScale
        val cardH = h * (if (h > w) 0.28f else 0.44f) * (0.76f + 0.24f * slam) * pulseScale
        val slideY = (1f - slam) * h * 0.28f

        canvas.save()
        apply3DPerspective(canvas, cx, cy + slideY, rotX = (1f - slam) * 26f - 4f, rotY = -8f + clock.swayWave * 5f, unit = unit)
        canvas.rotate(-4.5f + clock.swayWave * 1.4f, cx, cy + slideY)
        val rect = RectF(cx - cardW * 0.5f, cy + slideY - cardH * 0.5f, cx + cardW * 0.5f, cy + slideY + cardH * 0.5f)

        shadowPaint.color = Color.argb(155, 0, 0, 0)
        canvas.drawRoundRect(RectF(rect.left + 18f * unit, rect.top + 24f * unit, rect.right + 18f * unit, rect.bottom + 24f * unit), 8f * unit, 8f * unit, shadowPaint)

        bgPaint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, Color.rgb(246, 232, 198), Color.rgb(214, 186, 138), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, 8f * unit, 8f * unit, bgPaint)
        bgPaint.shader = null

        strokePaint.color = Color.rgb(154, 108, 48)
        strokePaint.strokeWidth = 7f * unit
        canvas.drawRoundRect(rect, 8f * unit, 8f * unit, strokePaint)
        strokePaint.color = Color.argb(135, 88, 54, 24)
        strokePaint.strokeWidth = 2.5f * unit
        canvas.drawRoundRect(RectF(rect.left + 14f * unit, rect.top + 14f * unit, rect.right - 14f * unit, rect.bottom - 14f * unit), 4f * unit, 4f * unit, strokePaint)

        textPaint.typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.rgb(148, 22, 18)
        val lines = wrapTextLines(title, maxCharsPerLine = if (h > w) 17 else 22, maxLines = 2)
        var size = (if (h > w) 64f else 68f) * unit
        val maxTextW = rect.width() - 64f * unit
        while (size > 26f * unit) {
            textPaint.textSize = size
            if ((lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f) <= maxTextW) break
            size -= 3f * unit
        }
        val lineH = size * 1.18f
        val startY = rect.centerY() - ((lines.size - 1) * lineH) * 0.5f + size * 0.30f - (if (subtitle.isNotBlank()) 10f * unit else 0f)
        lines.forEachIndexed { i, ln -> canvas.drawText(ln, rect.centerX(), startY + i * lineH, textPaint) }

        if (subtitle.isNotBlank()) {
            textPaint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textPaint.color = Color.rgb(74, 52, 30)
            textPaint.textSize = 21f * unit
            canvas.drawText(subtitle.take(34).uppercase(), rect.centerX(), rect.bottom - 24f * unit, textPaint)
        }
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHOT 6 (26-32s Chorus Peak): Giant 3D Kinetic Amber Words on Every 2 Beats
    // -------------------------------------------------------------------------
    private fun drawKineticDepthTypography(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        val push = 1.06f + 0.14f * easeOutCubic(p) + 0.04f * clock.beatPulse
        drawAssetOrPlate(canvas, w, h, bmp, (assetIndex + 1) % 4, push, theme, title, unit, customTypeface)
        drawMuseumVignette(canvas, w, h, 0.55f)

        val words = title.uppercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        val chunkSlot = (clock.beatIndex / 2) % max(1, (words.size + 1) / 2)
        val bigWord = words.drop(chunkSlot * 2).take(2).joinToString(" ").ifBlank { words.firstOrNull() ?: "SMOTION" }
        val pop = 0.88f + 0.18f * clock.beatPulse
        val cx = w * 0.5f
        val cy = h * 0.54f

        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 6f * clock.beatPulse, rotY = clock.swayWave * 14f, unit = unit)
        textPaint.typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        var tSize = (if (h > w) 136f else 156f) * unit * pop
        while (tSize > 42f * unit) {
            textPaint.textSize = tSize
            if (textPaint.measureText(bigWord) <= w * 0.86f) break
            tSize -= 4f * unit
        }

        textPaint.color = Color.argb(180, 12, 8, 4)
        canvas.drawText(bigWord, cx + 10f * unit, cy + 14f * unit, textPaint)

        textPaint.shader = LinearGradient(cx, cy - tSize, cx, cy + 16f * unit, Color.rgb(255, 228, 134), Color.rgb(228, 124, 22), Shader.TileMode.CLAMP)
        canvas.drawText(bigWord, cx, cy, textPaint)
        textPaint.shader = null
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHOT 7 (32-37s): Spinning Gold Medallion Portal Kicking on Every Downbeat
    // -------------------------------------------------------------------------
    private fun drawSpinningMedallionPortal(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, assetIndex: Int, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        val bgBmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        val nextBmp = if (bitmaps.size > 1) bitmaps[(assetIndex + 1) % bitmaps.size] else bgBmp

        drawAssetOrPlate(canvas, w, h, bgBmp, 2, 1.12f + 0.16f * p, theme, title, unit, customTypeface)
        fillPaint.color = Color.argb(185, 8, 11, 20)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        fillPaint.color = Color.argb((155 + 90 * clock.beatPulse).toInt().coerceAtMost(255), 255, 244, 212)
        for (i in 0 until 28) {
            val sx = ((i * 197.3f + p * 85f) % w)
            val sy = ((i * 311.7f) % h)
            canvas.drawCircle(sx, sy, (1.6f + (i % 3) * 1.1f) * unit, fillPaint)
        }

        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = hypot(w.toDouble(), h.toDouble()).toFloat() * 0.60f
        val baseExpand = if (p < 0.72f) {
            min(w, h) * 0.30f * easeOutBack((p / 0.45f).coerceIn(0f, 1f))
        } else {
            val t = easeInOutCubic(((p - 0.72f) / 0.28f).coerceIn(0f, 1f))
            min(w, h) * 0.30f + (maxR - min(w, h) * 0.30f) * t
        }
        val expand = (baseExpand * (1f + 0.07f * clock.beatPulse)).coerceAtLeast(10f * unit)
        val spinDeg = (1f - easeOutCubic(p)) * 210f + clock.beatPulse * 14f

        strokePaint.color = Color.argb((110 + 90 * clock.beatPulse).toInt().coerceAtMost(230), 232, 192, 108)
        strokePaint.strokeWidth = (7f + 4f * clock.beatPulse) * unit
        canvas.drawCircle(cx, cy, expand + 18f * unit, strokePaint)
        strokePaint.color = Color.argb(65, 232, 192, 108)
        strokePaint.strokeWidth = 3f * unit
        canvas.drawCircle(cx, cy, expand + 42f * unit, strokePaint)

        canvas.save()
        val circlePath = Path().apply { addCircle(cx, cy, expand, Path.Direction.CW) }
        canvas.clipPath(circlePath)
        canvas.rotate(spinDeg * 0.35f, cx, cy)
        drawAssetOrPlate(canvas, w, h, nextBmp, (assetIndex + 2) % 4, 1.10f + 0.04f * clock.beatPulse, theme, title, unit, customTypeface)
        canvas.restore()

        strokePaint.color = Color.rgb(222, 184, 98)
        strokePaint.strokeWidth = 13f * unit
        canvas.drawCircle(cx, cy, expand, strokePaint)
        strokePaint.color = Color.rgb(112, 82, 34)
        strokePaint.strokeWidth = 3f * unit
        canvas.drawCircle(cx, cy, expand - 8f * unit, strokePaint)
    }

    // -------------------------------------------------------------------------
    // SHOT 8 (37-43s Finale): Velvet Curtains + Frames Popping Right on the Beat
    // -------------------------------------------------------------------------
    private fun drawVelvetCurtainGalleryWall(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float, clock: BeatClock,
        bitmaps: List<Bitmap>, theme: VoxTheme, title: String, subtitle: String, customTypeface: Typeface?
    ) {
        val heroBmp = bitmaps.firstOrNull()
        drawAssetOrPlate(canvas, w, h, heroBmp, 0, 1.05f + 0.08f * p, theme, title, unit, customTypeface)
        fillPaint.color = Color.argb(135, 16, 14, 14)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        val curtainW = w * (if (h > w) 0.14f else 0.16f) * (1.12f - 0.18f * easeOutCubic(p))
        drawVelvetCurtain(canvas, 0f, curtainW, h, isLeft = true)
        drawVelvetCurtain(canvas, w - curtainW, curtainW, h, isLeft = false)
        drawMuseumVignette(canvas, w, h, 0.52f)

        val isPortrait = h > w
        data class FrameSlot(val cx: Float, val cy: Float, val fw: Float, val fh: Float, val startP: Float, val driftSign: Float, val rotY: Float)
        val slots = if (isPortrait) {
            listOf(
                FrameSlot(0.28f, 0.24f, 0.40f, 0.19f, 0.00f, -1f, 10f),
                FrameSlot(0.73f, 0.28f, 0.38f, 0.21f, 0.16f, 1f, -10f),
                FrameSlot(0.26f, 0.67f, 0.38f, 0.21f, 0.33f, -1f, 8f),
                FrameSlot(0.74f, 0.71f, 0.40f, 0.19f, 0.50f, 1f, -8f),
                FrameSlot(0.50f, 0.48f, 0.60f, 0.29f, 0.66f, 0.35f, 0f)
            )
        } else {
            listOf(
                FrameSlot(0.22f, 0.28f, 0.24f, 0.34f, 0.00f, -1f, 12f),
                FrameSlot(0.78f, 0.28f, 0.24f, 0.34f, 0.16f, 1f, -12f),
                FrameSlot(0.23f, 0.72f, 0.25f, 0.32f, 0.33f, -1f, 9f),
                FrameSlot(0.77f, 0.72f, 0.25f, 0.32f, 0.50f, 1f, -9f),
                FrameSlot(0.50f, 0.50f, 0.38f, 0.52f, 0.66f, 0.25f, 0f)
            )
        }

        slots.forEachIndexed { idx, slot ->
            val localP = ((p - slot.startP) / 0.22f).coerceIn(0f, 1f)
            if (localP <= 0f) return@forEachIndexed
            val pop = easeOutBack(localP) * (1f + 0.03f * clock.beatPulse)
            val cx = w * slot.cx + slot.driftSign * (p - slot.startP) * 20f * unit
            val cy = h * slot.cy + clock.swayWave * (if (idx % 2 == 0) 9f else -9f) * unit
            val fw = w * slot.fw * (0.70f + 0.30f * pop)
            val fh = h * slot.fh * (0.70f + 0.30f * pop)
            val bmp = if (bitmaps.isNotEmpty()) bitmaps[(idx + 1) % bitmaps.size] else null

            canvas.save()
            apply3DPerspective(canvas, cx, cy, rotX = 4f * clock.beatPulse, rotY = slot.rotY + clock.swayWave * 4f, unit = unit)
            drawOrnateGoldFrame(
                canvas, RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
                bmp, idx % 4, unit, (localP * 1.45f).coerceIn(0f, 1f),
                isHeroFrame = idx == slots.lastIndex, theme = theme,
                label = if (idx == slots.lastIndex) title else subtitle, customTypeface = customTypeface
            )
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 9 (43-45s 2s Fade-Out): Golden Anamorphic Lens-Flare Sweep into Scene 1
    // -------------------------------------------------------------------------
    private fun drawAnamorphicFlareSweep(
        canvas: Canvas, w: Float, h: Float, unit: Float, p: Float,
        firstBmp: Bitmap?, theme: VoxTheme, title: String, customTypeface: Typeface?
    ) {
        drawAssetOrPlate(canvas, w, h, firstBmp, 0, 1.12f + 0.14f * p, theme, title, unit, customTypeface)
        val sweepY = h * (0.55f - 0.10f * p)
        val flareH = (52f + 180f * p) * unit
        bgPaint.shader = LinearGradient(
            0f, sweepY - flareH, 0f, sweepY + flareH,
            intArrayOf(Color.TRANSPARENT, Color.argb(225, 255, 224, 152), Color.WHITE, Color.argb(225, 255, 224, 152), Color.TRANSPARENT),
            floatArrayOf(0f, 0.35f, 0.5f, 0.65f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, sweepY - flareH, w, sweepY + flareH, bgPaint)
        bgPaint.shader = null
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

    private fun drawVelvetCurtain(canvas: Canvas, left: Float, width: Float, h: Float, isLeft: Boolean) {
        val folds = 4
        val foldW = width / folds
        for (i in 0 until folds) {
            val x0 = left + i * foldW
            val cDark = Color.rgb(78, 8, 12)
            val cMid = Color.rgb(142, 18, 22)
            val cBright = Color.rgb(178, 28, 32)
            bgPaint.shader = LinearGradient(
                x0, 0f, x0 + foldW, 0f,
                if (isLeft) intArrayOf(cDark, cBright, cMid, cDark) else intArrayOf(cDark, cMid, cBright, cDark),
                floatArrayOf(0f, 0.35f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(x0, 0f, x0 + foldW + 1f, h, bgPaint)
        }
        bgPaint.shader = null
    }

    private fun drawOrnateGoldFrame(
        canvas: Canvas, rect: RectF, bmp: Bitmap?, cropVariant: Int, unit: Float,
        alpha: Float, isHeroFrame: Boolean, theme: VoxTheme, label: String, customTypeface: Typeface?
    ) {
        val aInt = (alpha.coerceIn(0f, 1f) * 255).toInt()
        shadowPaint.color = Color.argb((aInt * 0.58f).toInt(), 0, 0, 0)
        canvas.drawRect(rect.left + 14f * unit, rect.top + 18f * unit, rect.right + 14f * unit, rect.bottom + 18f * unit, shadowPaint)

        val framePad = (if (isHeroFrame) 24f else 14f) * unit
        bgPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            if (isHeroFrame) intArrayOf(Color.rgb(228, 194, 118), Color.rgb(156, 118, 52), Color.rgb(218, 180, 102))
            else intArrayOf(Color.rgb(232, 224, 206), Color.rgb(196, 184, 160), Color.rgb(226, 218, 198)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        bgPaint.alpha = aInt
        canvas.drawRect(rect, bgPaint)
        bgPaint.shader = null
        bgPaint.alpha = 255

        val inner = RectF(rect.left + framePad, rect.top + framePad, rect.right - framePad, rect.bottom - framePad)
        canvas.save()
        canvas.clipRect(inner)
        if (bmp != null && !bmp.isRecycled) {
            bmpPaint.alpha = aInt
            drawBitmapCoverInRect(canvas, bmp, inner, cropVariant, zoom = 1.05f)
            bmpPaint.alpha = 255
        } else {
            drawArchivalPlateInRect(canvas, inner, theme, label, cropVariant, unit, customTypeface)
        }
        canvas.restore()

        strokePaint.color = Color.rgb(92, 66, 26)
        strokePaint.alpha = aInt
        strokePaint.strokeWidth = 3.5f * unit
        canvas.drawRect(rect, strokePaint)
        canvas.drawRect(inner, strokePaint)

        if (isHeroFrame) {
            val mid = RectF(rect.left + framePad * 0.42f, rect.top + framePad * 0.42f, rect.right - framePad * 0.42f, rect.bottom - framePad * 0.42f)
            strokePaint.color = Color.argb((aInt * 0.72f).toInt(), 255, 236, 182)
            strokePaint.strokeWidth = 2f * unit
            canvas.drawRect(mid, strokePaint)
        }
        strokePaint.alpha = 255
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
        bgPaint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, topColors[abs(variant) % topColors.size], Color.rgb(14, 13, 12), Shader.TileMode.CLAMP)
        canvas.drawRect(rect, bgPaint)
        bgPaint.shader = null
        strokePaint.color = Color.argb(65, 224, 194, 132)
        strokePaint.strokeWidth = 2.5f * unit
        val r = min(rect.width(), rect.height()) * 0.28f
        canvas.drawCircle(rect.centerX(), rect.centerY(), r, strokePaint)
        canvas.drawCircle(rect.centerX(), rect.centerY(), r * 1.26f, strokePaint)
        textPaint.typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.argb(215, 242, 232, 208)
        textPaint.textSize = (min(rect.width(), rect.height()) * 0.085f).coerceIn(18f * unit, 52f * unit)
        canvas.drawText(label.take(24).uppercase(), rect.centerX(), rect.centerY() + textPaint.textSize * 0.35f, textPaint)
    }

    private fun drawSubtleFilmGrain(canvas: Canvas, w: Float, h: Float, unit: Float, seed: Int) {
        fillPaint.color = Color.argb(18, 255, 246, 230)
        var s = seed * 1103515245 + 12345
        for (i in 0 until 26) {
            s = s * 1103515245 + 12345
            val rx = abs(s % 1000) / 1000f * w
            s = s * 1103515245 + 12345
            val ry = abs(s % 1000) / 1000f * h
            canvas.drawRect(rx, ry, rx + 2.2f * unit, ry + 2.2f * unit, fillPaint)
        }
    }

    private fun drawMuseumVignette(canvas: Canvas, w: Float, h: Float, strength: Float) {
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.5f, max(w, h) * 0.72f,
            intArrayOf(Color.TRANSPARENT, Color.argb((strength.coerceIn(0f, 1f) * 225).toInt(), 8, 6, 5)),
            floatArrayOf(0.32f, 1.0f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null
    }

    private fun wrapTextLines(text: String, maxCharsPerLine: Int, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return listOf("SMOTION")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) current.append(word)
            else if (current.length + 1 + word.length <= maxCharsPerLine) current.append(' ').append(word)
            else {
                lines += current.toString()
                current = StringBuilder(word)
                if (lines.size >= maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines += current.toString()
        return lines.ifEmpty { listOf(text.take(maxCharsPerLine)) }
    }

    private fun easeInCubic(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * x }
    private fun easeOutCubic(t: Float): Float { val x = 1f - t.coerceIn(0f, 1f); return 1f - x * x * x }
    private fun easeInOutCubic(t: Float): Float { val x = t.coerceIn(0f, 1f); return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f }
    private fun easeOutExpo(t: Float): Float { val x = t.coerceIn(0f, 1f); return if (x >= 1f) 1f else 1f - 2f.pow(-10f * x) }
    private fun easeOutBack(t: Float): Float { val x = t.coerceIn(0f, 1f); val c1 = 1.70158f; val c3 = c1 + 1f; return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2) }
}
