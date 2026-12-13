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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Smotion v11.4.1 — Unified Master-Craft Cinematic Asset Intro Engine (Khua Style).
 *
 * Packs ALL signature editorial motion-graphics sequences into ONE cohesive, beat-synced
 * full-bleed intro built directly from the real assets used in the current video project:
 *  1. Archival Paper Canvas + 3D-shadowed `>|` Playhead-Slash Shutter Open
 *  2. Split-Horizon Converge & Rapid Beat-Synced Asset Match-Cuts
 *  3. Obsidian Glowing Horizontal Eye-Slit Aperture Reveal
 *  4. Radial Motion-Blur Zoom-Out into 3D Antique Gold Museum Frame (Sage Gallery Wall)
 *  5. 3D Perspective-Tilted Vintage Parchment Title Card Peel-In (Crimson Serif Ink)
 *  6. Giant 3D Depth-Layered Kinetic Amber Typography Over Asset
 *  7. Spinning Gold Medallion Portal Over Starlit Night Sky with Radial Flare
 *  8. Pleated Crimson Velvet Curtains + 2.5D Floating Framed Asset Gallery Wall
 *  9. Golden Anamorphic Lens-Flare Sweep & Crisp Blush-Cream Flash into Scene 1
 *
 * Uses Android's native `android.graphics.Camera` for real 3D perspective foreshortening
 * at full 30/60fps offline with zero external dependencies.
 */
object EditorialMontageIntroRenderer {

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

    data class BeatState(
        val phase: IntroBeatPhase,
        val phaseProgress: Float,
        val assetIndex: Int,
        val flashAlpha: Float
    )

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val matrix = Matrix()
    private val cam3D = Camera()
    private val camMatrix = Matrix()
    private val tmpRect = RectF()

    /**
     * Harvests up to [maxAssets] unique imported visual assets across all non-intro scenes
     * in the video project, prioritizing hero subjects and backgrounds so every shot in the
     * intro showcases the actual visuals of that specific video.
     */
    fun harvestUniqueVideoAssets(
        scenes: List<SceneBeat>,
        maxAssets: Int = 10
    ): List<AssetRequirement> {
        val roleOrder = mapOf(
            AssetRole.HERO_SUBJECT to 0,
            AssetRole.BACKGROUND to 1,
            AssetRole.SECONDARY_OBJECT to 2,
            AssetRole.PROP_OVERLAY to 3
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
                    role = if (idx == 0) AssetRole.BACKGROUND else AssetRole.HERO_SUBJECT,
                    useStickerCutout = false,
                    removeLightBackground = false,
                    skipped = false
                )
            }
    }

    /**
     * Unified 9-act cinematic timeline mapping normalized progress `[0f..1f]` to each
     * signature visual sequence.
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
            p < 0.37f -> {
                val lp = ((p - 0.25f) / 0.12f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.APERTURE_SLIT, lp, 3 % n, 0f)
            }
            p < 0.49f -> {
                val lp = ((p - 0.37f) / 0.12f).coerceIn(0f, 1f)
                val flash = if (lp < 0.10f) (1f - lp / 0.10f) * 0.42f else 0f
                BeatState(IntroBeatPhase.GOLD_FRAME_ZOOM, lp, 4 % n, flash)
            }
            p < 0.62f -> {
                val lp = ((p - 0.49f) / 0.13f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.PARCHMENT_PEEL_TITLE, lp, 4 % n, 0f)
            }
            p < 0.74f -> {
                val lp = ((p - 0.62f) / 0.12f).coerceIn(0f, 1f)
                val flash = if (lp < 0.10f) (1f - lp / 0.10f) * 0.40f else 0f
                BeatState(IntroBeatPhase.KINETIC_DEPTH_TYPE, lp, 5 % n, flash)
            }
            p < 0.85f -> {
                val lp = ((p - 0.74f) / 0.11f).coerceIn(0f, 1f)
                val flash = if (lp > 0.86f) ((lp - 0.86f) / 0.14f) * 0.70f else 0f
                BeatState(IntroBeatPhase.SPIN_PORTAL, lp, 6 % n, flash)
            }
            p < 0.96f -> {
                val lp = ((p - 0.85f) / 0.11f).coerceIn(0f, 1f)
                BeatState(IntroBeatPhase.CURTAIN_GALLERY_WALL, lp, 0, 0f)
            }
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
        progress: Float,
        theme: VoxTheme,
        scene: SceneBeat,
        layers: List<DecodedMediaLayer>,
        customTypeface: Typeface?,
        channelWatermark: String
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val unit = min(w, h) / 1080f

        val bitmaps = layers.mapNotNull { it.frameAt(elapsedMs) }
        val titleText = scene.headline.ifBlank { channelWatermark.ifBlank { "SMOTION" } }.trim()
        val subtitleText = scene.graphicCalloutText.ifBlank { channelWatermark }.trim()
        val beat = computeBeatState(EditorialIntroStyle.KHUA_GALLERY, progress, max(1, bitmaps.size))

        when (beat.phase) {
            IntroBeatPhase.SHUTTER_OPEN -> drawKineticShutterOpen(
                canvas, w, h, unit, beat.phaseProgress, bitmaps.firstOrNull(), theme, titleText, customTypeface
            )
            IntroBeatPhase.SPLIT_AND_MATCH_CUTS -> drawSplitAndMatchCuts(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.APERTURE_SLIT -> drawGlowingApertureSlit(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.GOLD_FRAME_ZOOM -> drawGoldFrameZoom(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.PARCHMENT_PEEL_TITLE -> drawParchmentPeelOverFrame(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, beat.assetIndex, theme, titleText, subtitleText, customTypeface
            )
            IntroBeatPhase.KINETIC_DEPTH_TYPE -> drawKineticDepthTypography(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.SPIN_PORTAL -> drawSpinningMedallionPortal(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, beat.assetIndex, theme, titleText, customTypeface
            )
            IntroBeatPhase.CURTAIN_GALLERY_WALL -> drawVelvetCurtainGalleryWall(
                canvas, w, h, unit, beat.phaseProgress, bitmaps, theme, titleText, subtitleText, customTypeface
            )
            IntroBeatPhase.ANAMORPHIC_FLASH_OUT -> drawAnamorphicFlareSweep(
                canvas, w, h, unit, beat.phaseProgress, bitmaps.firstOrNull(), theme, titleText, customTypeface
            )
        }

        // Subtle organic 35mm film grain specks across all dark/cinematic shots
        if (beat.phase != IntroBeatPhase.SHUTTER_OPEN && beat.phase != IntroBeatPhase.ANAMORPHIC_FLASH_OUT) {
            drawSubtleFilmGrain(canvas, w, h, unit, (elapsedMs / 42L).toInt())
        }

        // Warm archival cream flash cut overlay
        if (beat.flashAlpha > 0.01f) {
            fillPaint.color = Color.rgb(248, 236, 228)
            fillPaint.alpha = (beat.flashAlpha.coerceIn(0f, 1f) * 255f).toInt()
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.alpha = 255
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 1: Archival Paper + 3D-Shadowed `>|` Playhead-Slash Shutter Reveal
    // -------------------------------------------------------------------------
    private fun drawKineticShutterOpen(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        firstBmp: Bitmap?,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        val openP = ((p - 0.64f) / 0.36f).coerceIn(0f, 1f)
        val openEase = easeOutExpo(openP)
        if (openEase > 0.01f) {
            drawAssetOrPlate(canvas, w, h, firstBmp, 0, 1.22f - 0.16f * openEase, theme, title, unit, customTypeface)
        }

        // Archival warm paper curtains (#F5F3EE)
        fillPaint.color = Color.rgb(245, 243, 238)
        val gapHalf = (w * 0.56f) * openEase
        if (openEase < 0.99f) {
            canvas.drawRect(0f, 0f, w * 0.5f - gapHalf, h, fillPaint)
            canvas.drawRect(w * 0.5f + gapHalf, 0f, w, h, fillPaint)
        }

        val glyphAlpha = (1f - openEase * 1.5f).coerceIn(0f, 1f)
        if (glyphAlpha > 0.02f) {
            val snap = easeOutBack((p / 0.52f).coerceIn(0f, 1f))
            val cx = w * 0.5f
            val cy = h * 0.5f
            val barW = 28f * unit
            val barH = 122f * unit * (0.3f + 0.7f * snap)
            val spread = (1f - snap) * 145f * unit

            // Kinetic diagonal motion-blur shadow slash (00:00 reference)
            val slashP = (p / 0.42f).coerceIn(0f, 1f)
            if (slashP < 0.96f) {
                for (i in 0..3) {
                    val off = i * 9f * unit
                    strokePaint.color = Color.argb((((1f - slashP) * (58 - i * 12)).toInt()).coerceAtLeast(0), 16, 16, 16)
                    strokePaint.strokeWidth = (22f - i * 4f) * unit
                    canvas.drawLine(cx - 210f * unit + off, cy + 175f * unit, cx + 190f * unit - off, cy - 175f * unit, strokePaint)
                }
            }

            // Crisp black `>|` glyph
            fillPaint.color = Color.rgb(16, 16, 16)
            fillPaint.alpha = (glyphAlpha * 255).toInt()
            canvas.drawRect(cx + 12f * unit + spread, cy - barH * 0.5f, cx + 12f * unit + barW + spread, cy + barH * 0.5f, fillPaint)

            strokePaint.color = Color.rgb(16, 16, 16)
            strokePaint.alpha = (glyphAlpha * 255).toInt()
            strokePaint.strokeWidth = 10f * unit
            strokePaint.strokeCap = Paint.Cap.SQUARE
            strokePaint.strokeJoin = Paint.Join.MITER
            val chev = Path().apply {
                val lx = cx - 46f * unit - spread
                moveTo(lx, cy - 36f * unit)
                lineTo(lx + 34f * unit, cy)
                lineTo(lx, cy + 36f * unit)
            }
            canvas.drawPath(chev, strokePaint)
            fillPaint.alpha = 255
            strokePaint.alpha = 255
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 2: Split-Horizon Converge & Rapid Beat-Synced Asset Match-Cuts
    // -------------------------------------------------------------------------
    private fun drawSplitAndMatchCuts(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        assetIndex: Int,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        val slotP = (p * 3f) % 1f
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null

        if (assetIndex == 0 && p < 0.34f) {
            // Opposing-halves split converge (inspired by 00:02-00:03 hands reaching across frame)
            canvas.drawColor(Color.rgb(228, 218, 198))
            val converge = easeOutExpo(slotP)
            val slide = (1f - converge) * w * 0.22f

            canvas.save()
            canvas.clipRect(0f, 0f, w * 0.5f, h)
            canvas.translate(-slide, 0f)
            drawAssetOrPlate(canvas, w, h, bmp, 0, 1.08f + 0.06f * converge, theme, title, unit, customTypeface)
            canvas.restore()

            val bmpR = if (bitmaps.size > 1) bitmaps[1] else bmp
            canvas.save()
            canvas.clipRect(w * 0.5f, 0f, w, h)
            canvas.translate(slide, 0f)
            drawAssetOrPlate(canvas, w, h, bmpR, 2, 1.08f + 0.06f * converge, theme, title, unit, customTypeface)
            canvas.restore()

            // Luminous vertical seam flare that fades as halves lock together
            if (converge < 0.92f) {
                fillPaint.color = Color.argb(((1f - converge) * 190).toInt(), 255, 244, 214)
                canvas.drawRect(w * 0.5f - 4f * unit, 0f, w * 0.5f + 4f * unit, h, fillPaint)
            }
        } else {
            val punch = 1.05f + 0.16f * easeOutCubic(slotP)
            val tilt = if (assetIndex % 2 == 0) 1.6f * (1f - slotP) else -1.6f * (1f - slotP)
            canvas.save()
            canvas.rotate(tilt, w * 0.5f, h * 0.5f)
            drawAssetOrPlate(canvas, w, h, bmp, assetIndex % 4, punch, theme, title, unit, customTypeface)
            canvas.restore()
        }
        drawMuseumVignette(canvas, w, h, 0.44f)
    }

    // -------------------------------------------------------------------------
    // SHOT 3: Obsidian Glowing Horizontal Eye-Slit Aperture Reveal (00:05)
    // -------------------------------------------------------------------------
    private fun drawGlowingApertureSlit(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        assetIndex: Int,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        canvas.drawColor(Color.rgb(12, 10, 9))
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null

        val openEase = easeOutCubic(p)
        val slitW = w * (0.62f + 0.26f * openEase)
        val slitH = h * (0.16f + 0.24f * openEase)
        val left = (w - slitW) * 0.5f
        val top = (h - slitH) * 0.5f
        tmpRect.set(left, top, left + slitW, top + slitH)

        // Multi-pass warm amber cinema bloom around the slit
        for (i in 5 downTo 1) {
            val pad = i * 11f * unit
            strokePaint.color = Color.argb(38 / i + 10, 240, 158, 78)
            strokePaint.strokeWidth = 16f * unit
            canvas.drawRoundRect(left - pad, top - pad, left + slitW + pad, top + slitH + pad, 16f * unit, 16f * unit, strokePaint)
        }

        canvas.save()
        val clipPath = Path().apply { addRoundRect(tmpRect, 10f * unit, 10f * unit, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        canvas.translate((openEase - 0.5f) * 56f * unit, 0f)
        drawAssetOrPlate(canvas, w, h, bmp, (assetIndex + 1) % 4, 1.32f - 0.12f * openEase, theme, title, unit, customTypeface)
        canvas.restore()

        strokePaint.color = Color.argb(215, 255, 214, 152)
        strokePaint.strokeWidth = 3.5f * unit
        canvas.drawRoundRect(tmpRect, 10f * unit, 10f * unit, strokePaint)
    }

    // -------------------------------------------------------------------------
    // SHOT 4: Radial Zoom-Out into 3D Antique Gold Museum Frame on Sage Wall (00:08-00:10)
    // -------------------------------------------------------------------------
    private fun drawGoldFrameZoom(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        assetIndex: Int,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        // Classic museum sage-green gallery wall (#455846) matching 00:10 in reference!
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.45f, max(w, h) * 0.78f,
            intArrayOf(Color.rgb(86, 104, 84), Color.rgb(42, 54, 44)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val settle = easeOutExpo(p)
        val scale = 1.65f - 0.65f * settle
        val fw = w * (if (h > w) 0.82f else 0.70f) * scale
        val fh = h * (if (h > w) 0.42f else 0.72f) * scale
        val cx = w * 0.5f
        val cy = h * 0.5f

        // Real 3D perspective tilt settling flat onto the gallery wall
        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = (1f - settle) * 14f, rotY = (1f - settle) * -18f, unit = unit)
        drawOrnateGoldFrame(
            canvas,
            RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
            bmp, assetIndex % 4, unit, 1f, isHeroFrame = true, theme = theme, label = title, customTypeface = customTypeface
        )
        canvas.restore()

        // Radial zoom speed lines fading out as the frame locks in
        if (settle < 0.75f) {
            val rayAlpha = ((1f - settle / 0.75f) * 95).toInt()
            strokePaint.color = Color.argb(rayAlpha, 255, 240, 200)
            strokePaint.strokeWidth = 3f * unit
            for (i in 0 until 20) {
                val ang = (i / 20.0) * PI * 2.0
                val r1 = min(w, h) * 0.34f
                val r2 = max(w, h) * 0.68f
                canvas.drawLine(
                    cx + cos(ang).toFloat() * r1, cy + sin(ang).toFloat() * r1,
                    cx + cos(ang).toFloat() * r2, cy + sin(ang).toFloat() * r2,
                    strokePaint
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 5: 3D Tilted Vintage Parchment Title Card Peel-In Over Gold Frame (00:11-00:12)
    // -------------------------------------------------------------------------
    private fun drawParchmentPeelOverFrame(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        assetIndex: Int,
        theme: VoxTheme,
        title: String,
        subtitle: String,
        customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.45f, max(w, h) * 0.78f,
            intArrayOf(Color.rgb(86, 104, 84), Color.rgb(42, 54, 44)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val cx = w * 0.5f
        val cy = h * 0.5f
        val tiltEase = easeOutCubic(p)

        // Underlying antique gold frame tilts slightly in 3D space
        val fw = w * (if (h > w) 0.80f else 0.66f)
        val fh = h * (if (h > w) 0.42f else 0.70f)
        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 6f * tiltEase, rotY = -12f * tiltEase, unit = unit)
        canvas.rotate(4f * tiltEase, cx, cy)
        drawOrnateGoldFrame(
            canvas,
            RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
            bmp, assetIndex % 4, unit, 1f, isHeroFrame = true, theme = theme, label = title, customTypeface = customTypeface
        )
        canvas.restore()

        // Vintage burned-edge parchment card swooping in across the frame with 3D perspective
        val slam = easeOutBack((p / 0.58f).coerceIn(0f, 1f))
        val cardW = w * (if (h > w) 0.82f else 0.64f) * (0.76f + 0.24f * slam)
        val cardH = h * (if (h > w) 0.28f else 0.44f) * (0.76f + 0.24f * slam)
        val slideY = (1f - slam) * h * 0.28f

        canvas.save()
        apply3DPerspective(canvas, cx, cy + slideY, rotX = (1f - slam) * 26f - 4f, rotY = -8f * (1f - p * 0.5f), unit = unit)
        canvas.rotate(-4.5f + 2f * p, cx, cy + slideY)
        val rect = RectF(cx - cardW * 0.5f, cy + slideY - cardH * 0.5f, cx + cardW * 0.5f, cy + slideY + cardH * 0.5f)

        shadowPaint.color = Color.argb(155, 0, 0, 0)
        canvas.drawRoundRect(RectF(rect.left + 18f * unit, rect.top + 24f * unit, rect.right + 18f * unit, rect.bottom + 24f * unit), 8f * unit, 8f * unit, shadowPaint)

        bgPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            Color.rgb(246, 232, 198), Color.rgb(214, 186, 138), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, 8f * unit, 8f * unit, bgPaint)
        bgPaint.shader = null

        // Warm scorched parchment inner vignette + double editorial border
        strokePaint.color = Color.rgb(154, 108, 48)
        strokePaint.strokeWidth = 7f * unit
        canvas.drawRoundRect(rect, 8f * unit, 8f * unit, strokePaint)
        strokePaint.color = Color.argb(135, 88, 54, 24)
        strokePaint.strokeWidth = 2.5f * unit
        canvas.drawRoundRect(RectF(rect.left + 14f * unit, rect.top + 14f * unit, rect.right - 14f * unit, rect.bottom - 14f * unit), 4f * unit, 4f * unit, strokePaint)

        // Crimson-ink serif title (00:12 reference)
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
    // SHOT 6: Giant 3D Depth-Layered Kinetic Amber Typography Over Asset (00:16-00:17)
    // -------------------------------------------------------------------------
    private fun drawKineticDepthTypography(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        assetIndex: Int,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        val bmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        val push = 1.06f + 0.14f * easeOutCubic(p)
        drawAssetOrPlate(canvas, w, h, bmp, (assetIndex + 1) % 4, push, theme, title, unit, customTypeface)
        drawMuseumVignette(canvas, w, h, 0.55f)

        val words = title.uppercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        val bigWord = if (p < 0.52f) {
            words.take(2).joinToString(" ").ifBlank { "WATCH" }
        } else {
            words.drop(2).take(2).joinToString(" ").ifBlank { words.lastOrNull() ?: "NOW" }
        }
        val subP = if (p < 0.52f) (p / 0.52f) else ((p - 0.52f) / 0.48f)
        val pop = easeOutBack(subP.coerceIn(0f, 1f))
        val cx = w * 0.5f
        val cy = h * 0.54f

        canvas.save()
        apply3DPerspective(canvas, cx, cy, rotX = 8f * (1f - subP), rotY = (if (p < 0.52f) -14f else 14f) * (1f - subP * 0.6f), unit = unit)
        textPaint.typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        var tSize = (if (h > w) 136f else 156f) * unit * (0.78f + 0.22f * pop)
        while (tSize > 42f * unit) {
            textPaint.textSize = tSize
            if (textPaint.measureText(bigWord) <= w * 0.86f) break
            tSize -= 4f * unit
        }

        // Deep 3D extruded cast shadow
        textPaint.color = Color.argb(175, 12, 8, 4)
        canvas.drawText(bigWord, cx + 10f * unit, cy + 14f * unit, textPaint)

        // Glowing warm amber-gold monument gradient (00:16-00:17 reference)
        textPaint.shader = LinearGradient(
            cx, cy - tSize, cx, cy + 16f * unit,
            Color.rgb(255, 224, 130), Color.rgb(228, 128, 24), Shader.TileMode.CLAMP
        )
        canvas.drawText(bigWord, cx, cy, textPaint)
        textPaint.shader = null
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHOT 7: Spinning Gold Medallion Portal Over Starlit Sky (00:18-00:20)
    // -------------------------------------------------------------------------
    private fun drawSpinningMedallionPortal(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        assetIndex: Int,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        val bgBmp = if (bitmaps.isNotEmpty()) bitmaps[assetIndex % bitmaps.size] else null
        val nextBmp = if (bitmaps.size > 1) bitmaps[(assetIndex + 1) % bitmaps.size] else bgBmp

        drawAssetOrPlate(canvas, w, h, bgBmp, 2, 1.12f + 0.16f * p, theme, title, unit, customTypeface)
        fillPaint.color = Color.argb(185, 8, 11, 20)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        // Starlit night specks
        fillPaint.color = Color.argb(175, 255, 244, 212)
        for (i in 0 until 28) {
            val sx = ((i * 197.3f + p * 65f) % w)
            val sy = ((i * 311.7f) % h)
            canvas.drawCircle(sx, sy, (1.6f + (i % 3) * 1.1f) * unit, fillPaint)
        }

        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = hypot(w.toDouble(), h.toDouble()).toFloat() * 0.60f
        val expand = if (p < 0.68f) {
            min(w, h) * 0.30f * easeOutBack((p / 0.68f).coerceIn(0f, 1f))
        } else {
            val t = easeInOutCubic(((p - 0.68f) / 0.32f).coerceIn(0f, 1f))
            min(w, h) * 0.30f + (maxR - min(w, h) * 0.30f) * t
        }.coerceAtLeast(10f * unit)

        val spinDeg = (1f - easeOutCubic(p)) * 185f

        // Concentric spinning motion rings
        strokePaint.color = Color.argb(110, 232, 192, 108)
        strokePaint.strokeWidth = 7f * unit
        canvas.drawCircle(cx, cy, expand + 18f * unit, strokePaint)
        strokePaint.color = Color.argb(55, 232, 192, 108)
        strokePaint.strokeWidth = 3f * unit
        canvas.drawCircle(cx, cy, expand + 40f * unit, strokePaint)

        canvas.save()
        val circlePath = Path().apply { addCircle(cx, cy, expand, Path.Direction.CW) }
        canvas.clipPath(circlePath)
        canvas.rotate(spinDeg * 0.38f, cx, cy)
        drawAssetOrPlate(canvas, w, h, nextBmp, (assetIndex + 2) % 4, 1.10f, theme, title, unit, customTypeface)
        canvas.restore()

        // Ornate brushed-gold coin bezel
        strokePaint.color = Color.rgb(222, 184, 98)
        strokePaint.strokeWidth = 13f * unit
        canvas.drawCircle(cx, cy, expand, strokePaint)
        strokePaint.color = Color.rgb(112, 82, 34)
        strokePaint.strokeWidth = 3f * unit
        canvas.drawCircle(cx, cy, expand - 8f * unit, strokePaint)
    }

    // -------------------------------------------------------------------------
    // SHOT 8: Pleated Crimson Velvet Curtains + 2.5D Museum Gallery Wall (00:21-00:22)
    // -------------------------------------------------------------------------
    private fun drawVelvetCurtainGalleryWall(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        bitmaps: List<Bitmap>,
        theme: VoxTheme,
        title: String,
        subtitle: String,
        customTypeface: Typeface?
    ) {
        val heroBmp = bitmaps.firstOrNull()
        drawAssetOrPlate(canvas, w, h, heroBmp, 0, 1.05f + 0.08f * p, theme, title, unit, customTypeface)
        fillPaint.color = Color.argb(135, 16, 14, 14)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        // Pleated crimson velvet theater curtains flanking left & right edges (00:21-00:22 reference)
        val curtainW = w * (if (h > w) 0.14f else 0.16f) * (1.12f - 0.18f * easeOutCubic(p))
        drawVelvetCurtain(canvas, 0f, curtainW, h, isLeft = true)
        drawVelvetCurtain(canvas, w - curtainW, curtainW, h, isLeft = false)
        drawMuseumVignette(canvas, w, h, 0.52f)

        val isPortrait = h > w
        data class FrameSlot(val cx: Float, val cy: Float, val fw: Float, val fh: Float, val startP: Float, val driftSign: Float, val rotY: Float)
        val slots = if (isPortrait) {
            listOf(
                FrameSlot(0.28f, 0.24f, 0.40f, 0.19f, 0.00f, -1f, 10f),
                FrameSlot(0.73f, 0.28f, 0.38f, 0.21f, 0.14f, 1f, -10f),
                FrameSlot(0.26f, 0.67f, 0.38f, 0.21f, 0.28f, -1f, 8f),
                FrameSlot(0.74f, 0.71f, 0.40f, 0.19f, 0.42f, 1f, -8f),
                FrameSlot(0.50f, 0.48f, 0.60f, 0.29f, 0.55f, 0.35f, 0f)
            )
        } else {
            listOf(
                FrameSlot(0.22f, 0.28f, 0.24f, 0.34f, 0.00f, -1f, 12f),
                FrameSlot(0.78f, 0.28f, 0.24f, 0.34f, 0.14f, 1f, -12f),
                FrameSlot(0.23f, 0.72f, 0.25f, 0.32f, 0.28f, -1f, 9f),
                FrameSlot(0.77f, 0.72f, 0.25f, 0.32f, 0.42f, 1f, -9f),
                FrameSlot(0.50f, 0.50f, 0.38f, 0.52f, 0.55f, 0.25f, 0f)
            )
        }

        slots.forEachIndexed { idx, slot ->
            val localP = ((p - slot.startP) / 0.26f).coerceIn(0f, 1f)
            if (localP <= 0f) return@forEachIndexed
            val pop = easeOutBack(localP)
            val cx = w * slot.cx + slot.driftSign * (p - slot.startP) * 20f * unit
            val cy = h * slot.cy + sin((p * PI * 2.0 + idx).toDouble()).toFloat() * 7f * unit
            val fw = w * slot.fw * (0.70f + 0.30f * pop)
            val fh = h * slot.fh * (0.70f + 0.30f * pop)
            val bmp = if (bitmaps.isNotEmpty()) bitmaps[(idx + 1) % bitmaps.size] else null

            canvas.save()
            apply3DPerspective(canvas, cx, cy, rotX = 4f * (1f - localP), rotY = slot.rotY * (1f - 0.35f * localP), unit = unit)
            drawOrnateGoldFrame(
                canvas,
                RectF(cx - fw * 0.5f, cy - fh * 0.5f, cx + fw * 0.5f, cy + fh * 0.5f),
                bmp, idx % 4, unit, (localP * 1.45f).coerceIn(0f, 1f),
                isHeroFrame = idx == slots.lastIndex, theme = theme,
                label = if (idx == slots.lastIndex) title else subtitle, customTypeface = customTypeface
            )
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // SHOT 9: Golden Anamorphic Lens-Flare Sweep into Scene 1 (00:25 & 00:36)
    // -------------------------------------------------------------------------
    private fun drawAnamorphicFlareSweep(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        p: Float,
        firstBmp: Bitmap?,
        theme: VoxTheme,
        title: String,
        customTypeface: Typeface?
    ) {
        drawAssetOrPlate(canvas, w, h, firstBmp, 0, 1.12f + 0.14f * p, theme, title, unit, customTypeface)
        val sweepY = h * (0.55f - 0.10f * p)
        val flareH = (48f + 160f * p) * unit
        bgPaint.shader = LinearGradient(
            0f, sweepY - flareH, 0f, sweepY + flareH,
            intArrayOf(Color.TRANSPARENT, Color.argb(220, 255, 224, 152), Color.WHITE, Color.argb(220, 255, 224, 152), Color.TRANSPARENT),
            floatArrayOf(0f, 0.35f, 0.5f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, sweepY - flareH, w, sweepY + flareH, bgPaint)
        bgPaint.shader = null
    }

    // -------------------------------------------------------------------------
    // Shared Craft Helpers: 3D Camera Perspective, Ornate Gold Frame, Velvet Pleats
    // -------------------------------------------------------------------------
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
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(x0, 0f, x0 + foldW + 1f, h, bgPaint)
        }
        bgPaint.shader = null
    }

    private fun drawOrnateGoldFrame(
        canvas: Canvas,
        rect: RectF,
        bmp: Bitmap?,
        cropVariant: Int,
        unit: Float,
        alpha: Float,
        isHeroFrame: Boolean,
        theme: VoxTheme,
        label: String,
        customTypeface: Typeface?
    ) {
        val aInt = (alpha.coerceIn(0f, 1f) * 255).toInt()
        shadowPaint.color = Color.argb((aInt * 0.58f).toInt(), 0, 0, 0)
        canvas.drawRect(rect.left + 14f * unit, rect.top + 18f * unit, rect.right + 14f * unit, rect.bottom + 18f * unit, shadowPaint)

        val framePad = (if (isHeroFrame) 24f else 14f) * unit
        // Multi-tone brushed antique gold frame
        bgPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            if (isHeroFrame) intArrayOf(Color.rgb(228, 194, 118), Color.rgb(156, 118, 52), Color.rgb(218, 180, 102))
            else intArrayOf(Color.rgb(232, 224, 206), Color.rgb(196, 184, 160), Color.rgb(226, 218, 198)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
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

        // Inner rabbet shadow + outer bevel + corner filigree accents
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
        canvas: Canvas,
        w: Float,
        h: Float,
        bmp: Bitmap?,
        cropVariant: Int,
        zoom: Float,
        theme: VoxTheme,
        label: String,
        unit: Float,
        customTypeface: Typeface?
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
        canvas: Canvas,
        rect: RectF,
        theme: VoxTheme,
        label: String,
        variant: Int,
        unit: Float,
        customTypeface: Typeface?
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
            floatArrayOf(0.32f, 1.0f),
            Shader.TileMode.CLAMP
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
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxCharsPerLine) {
                current.append(' ').append(word)
            } else {
                lines += current.toString()
                current = StringBuilder(word)
                if (lines.size >= maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines += current.toString()
        return lines.ifEmpty { listOf(text.take(maxCharsPerLine)) }
    }

    private fun easeInCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * x
    }

    private fun easeOutCubic(t: Float): Float {
        val x = 1f - t.coerceIn(0f, 1f)
        return 1f - x * x * x
    }

    private fun easeInOutCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
    }

    private fun easeOutExpo(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x >= 1f) 1f else 1f - 2f.pow(-10f * x)
    }

    private fun easeOutBack(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
    }
}
