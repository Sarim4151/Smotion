package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.VoxTheme
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pro Vox Paper-Collage Frame Painter (shared by live playback preview & 30 fps MP4 export):
 * - Multi-layer parallax (background, main subject, corner props/GIFs)
 * - Signature Vox motion graphics overlays (rolling stat counter, rising bar chart,
 *   hand-drawn red-pen circle, callout arrow, newspaper clipping)
 * - Paper-wipe scene entry transition + word-highlighted captions
 */
class VoxFramePainter(
    private val theme: VoxTheme,
    private val posterize12Fps: Boolean = true,
    private val filmGrainVignette: Boolean = true,
    private val channelWatermark: String = "WHAT, IF AND WHY?",
    private val showChannelWatermark: Boolean = true
) {

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.paperGridHex
        strokeWidth = 1.5f
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accentHex
        style = Paint.Style.FILL
    }
    private val dimPaint = Paint().apply { color = Color.BLACK }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.inkHex
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        alpha = 185
    }
    private val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (theme == VoxTheme.EDITORIAL_DARK) Color.BLACK else theme.inkHex
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 0, 0, 0) }
    private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(252, 250, 245) }
    private val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(24, 24, 24)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val redPenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(225, 42, 42)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accentHex
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val statTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(18, 18, 18)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(22, 22, 22)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    private val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.captionBgHex
        alpha = 230
    }
    private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val captionActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        scene: SceneBeat,
        sceneIndex: Int,
        totalScenes: Int,
        layers: List<DecodedMediaLayer>
    ) {
        val unit = min(width, height) / 1080f
        val sceneDur = max(1L, scene.endMs - scene.startMs).toFloat()
        val elapsed = (timeMs - scene.startMs).coerceAtLeast(0L)
        val progress = (elapsed / sceneDur).coerceIn(0f, 1f)

        badgePaint.textSize = 30f * unit
        headlinePaint.textSize = 64f * unit
        quotePaint.textSize = 42f * unit
        statTextPaint.textSize = 54f * unit
        captionPaint.textSize = 44f * unit
        captionActivePaint.textSize = 44f * unit
        redPenPaint.strokeWidth = 9f * unit
        arrowPaint.strokeWidth = 8f * unit
        arrowPaint.pathEffect = DashPathEffect(floatArrayOf(18f * unit, 12f * unit), 0f)

        // 1. Base editorial paper or imported background photo/video/GIF with parallax
        canvas.drawColor(theme.bgHex)
        val bgLayer = layers.firstOrNull { it.role == AssetRole.BACKGROUND }
        val bgBitmap = bgLayer?.frameAt(elapsed)
        if (bgBitmap != null) {
            drawCoverParallax(canvas, bgBitmap, width, height, progress)
            if (scene.style.backgroundDim > 0.01f) {
                dimPaint.alpha = (scene.style.backgroundDim.coerceIn(0f, 0.85f) * 255).toInt()
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
            }
        } else {
            val gridSpacing = 54f * unit
            var gx = 0f
            while (gx < width) {
                canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                gx += gridSpacing
            }
            var gy = 0f
            while (gy < height) {
                canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
                gy += gridSpacing
            }
        }

        val posterStep = if (posterize12Fps) floor(timeMs / 83.33).toInt() else (timeMs / 16).toInt()
        val wiggleDeg = sin(posterStep * 2.1).toFloat() * 1.4f

        // 2. Top editorial bar + scene counter
        val topPad = height * 0.055f
        val marginX = 56f * unit
        canvas.drawRect(RectF(marginX, topPad, width - marginX, topPad + 12f * unit), accentPaint)
        canvas.drawText("SCENE ${sceneIndex + 1} / $totalScenes", marginX, topPad + 52f * unit, badgePaint)
        if (showChannelWatermark && channelWatermark.isNotBlank()) {
            val wmPaint = Paint(badgePaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 26f * unit
                color = theme.accentHex
            }
            canvas.drawText(channelWatermark.uppercase(), width - marginX, topPad + 52f * unit, wmPaint)
        }

        // 3. Headline with Vox yellow highlighter sweep
        if (scene.style.showHeadline) {
            val headlineY = topPad + 136f * unit
            val headlineText = scene.headline.ifBlank { "SCENE ${sceneIndex + 1}" }
            val textWidth = headlinePaint.measureText(headlineText).coerceAtMost(width - marginX * 2)
            val sweep = easeOutCubic((elapsed / 420f).coerceIn(0f, 1f))
            val hlLeft = (width - textWidth) / 2f - 22f * unit
            val hlRight = hlLeft + (textWidth + 44f * unit) * sweep
            canvas.drawRoundRect(
                RectF(hlLeft, headlineY - 62f * unit, hlRight, headlineY + 20f * unit),
                8f * unit,
                8f * unit,
                accentPaint
            )
            canvas.drawText(headlineText, width / 2f, headlineY, headlinePaint)
        }

        // 4. Main Subject layer
        val centerX = width / 2f + scene.style.subjectOffsetX * width * 0.35f
        val centerY = height * 0.50f + scene.style.subjectOffsetY * height * 0.25f
        val mainLayer = layers.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }
        val rawMainBmp = mainLayer?.frameAt(elapsed)
        val useCutout = scene.assets.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }?.useStickerCutout ?: true
        val mainBmp = if (rawMainBmp != null && useCutout) {
            StickerCutoutProcessor.makeVoxSticker(rawMainBmp, seed = scene.id)
        } else {
            rawMainBmp
        }

        if (mainBmp != null) {
            val targetMax = min(width * 0.74f, height * 0.42f) * scene.style.subjectScale
            val baseScale = min(targetMax / mainBmp.width, targetMax / mainBmp.height)

            var scale = baseScale
            var tx = 0f
            var ty = 0f
            var rot = wiggleDeg

            when (scene.animation) {
                MotionPreset.POP_IN -> {
                    val spring = springOvershoot((elapsed / 500f).coerceIn(0f, 1f))
                    scale = baseScale * (0.2f + 0.8f * spring)
                    rot = -3.2f + wiggleDeg
                }
                MotionPreset.KEN_BURNS -> {
                    scale = baseScale * (0.94f + 0.15f * progress)
                    tx = (progress - 0.5f) * 44f * unit
                }
                MotionPreset.SLIDE_TAPE -> {
                    val slide = easeOutCubic((elapsed / 460f).coerceIn(0f, 1f))
                    ty = (1f - slide) * 240f * unit
                    rot = 2.5f + wiggleDeg
                }
                MotionPreset.TILT_WIGGLE -> {
                    val spring = springOvershoot((elapsed / 420f).coerceIn(0f, 1f))
                    scale = baseScale * (0.65f + 0.35f * spring)
                    rot = sin(posterStep * 1.7).toFloat() * 4.8f
                }
                MotionPreset.PAPER_WIPE -> {
                    val slide = easeOutCubic((elapsed / 380f).coerceIn(0f, 1f))
                    tx = (1f - slide) * -width * 0.55f
                    rot = (1f - slide) * -12f + wiggleDeg
                }
                MotionPreset.COLLAGE_BURST -> {
                    val spring = springOvershoot((elapsed / 360f).coerceIn(0f, 1f))
                    scale = baseScale * (0.1f + 0.95f * spring)
                    rot = sin(posterStep * 2.4).toFloat() * 3.5f
                }
            }

            canvas.save()
            canvas.translate(centerX + tx, centerY + ty)
            canvas.rotate(rot + scene.style.subjectRotationDeg)
            canvas.scale(scale, scale)
            canvas.drawBitmap(mainBmp, -mainBmp.width / 2f, -mainBmp.height / 2f, bitmapPaint)
            canvas.restore()
        } else if (bgBitmap == null && scene.graphicOverlay != VoxGraphicOverlay.NEWSPAPER_QUOTE) {
            drawTypographyCard(canvas, scene.line, centerX, centerY, width, height, wiggleDeg, unit)
        }

        // 5. Supporting Prop / Motion GIF Overlays
        val propLayers = layers.filter { it.role == AssetRole.PROP_OVERLAY }
        propLayers.forEachIndexed { idx, propLayer ->
            val propBmp = propLayer.frameAt(elapsed) ?: return@forEachIndexed
            val propDelay = 280L + idx * 180L
            val propElapsed = (elapsed - propDelay).coerceAtLeast(0L)
            val spring = springOvershoot((propElapsed / 420f).coerceIn(0f, 1f))
            if (spring <= 0.02f) return@forEachIndexed

            val targetProp = min(width, height) * scene.style.propScale.coerceIn(0.22f, 0.65f)
            val pScale = min(targetProp / propBmp.width, targetProp / propBmp.height) * spring
            val anchorX = if (idx % 2 == 0) width * 0.77f else width * 0.23f
            val anchorY = if (idx % 2 == 0) height * 0.34f else height * 0.66f
            val pRot = (if (idx % 2 == 0) 7f else -8f) + wiggleDeg * 1.4f

            canvas.save()
            canvas.translate(anchorX, anchorY)
            canvas.rotate(pRot)
            canvas.scale(pScale, pScale)
            canvas.drawBitmap(propBmp, -propBmp.width / 2f, -propBmp.height / 2f, bitmapPaint)
            canvas.restore()
        }

        // 6. Signature Vox Motion Graphics Overlay (Counters, Charts, Red-Pen Circle, Arrows, Newspaper)
        drawVoxGraphicOverlay(canvas, width, height, elapsed, scene, wiggleDeg, unit)

        // 6B. Live Script-Driven Blackboard / Whiteboard / Blueprint / Notebook Writer
        if (scene.boardSurface != BoardSurface.NONE) {
            BoardWriterRenderer.drawLiveBoard(
                canvas = canvas,
                width = width,
                height = height,
                surface = scene.boardSurface,
                rawLines = scene.boardLines,
                fallbackText = scene.graphicCalloutText.ifBlank { scene.line },
                progress = progress,
                unit = unit,
                accentHex = theme.accentHex
            )
        }

        // 6C. Built-In Animated Science Diagram (Orbit, Atom, DNA, Wave, Flowchart)
        if (scene.scienceDiagram != ScienceDiagramType.NONE) {
            ScienceDiagramRenderer.drawScienceDiagram(
                canvas = canvas,
                width = width,
                height = height,
                type = scene.scienceDiagram,
                calloutText = scene.graphicCalloutText.ifBlank { scene.headline },
                elapsedMs = elapsed,
                progress = progress,
                unit = unit,
                accentHex = theme.accentHex
            )
        }

        // 6D. Auto "WHAT / IF / WHY" 3-Act Documentary Bumper Card (first 950ms of new act)
        ScienceDiagramRenderer.drawActBumperIfActive(
            canvas = canvas,
            width = width,
            height = height,
            act = scene.storyAct,
            showActBumper = scene.showActBumper,
            elapsedMs = elapsed,
            headline = scene.headline,
            channelWatermark = channelWatermark,
            unit = unit,
            accentHex = theme.accentHex
        )

        // 7. Word-synced captions
        if (scene.style.showCaptions) {
        // Documentary Source Citation bar (bottom-left above captions)
        if (scene.sourceCitation.isNotBlank()) {
            val citePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCCFFFFFF.toInt()
                textSize = 24f * unit
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val citeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
            val cw = citePaint.measureText(scene.sourceCitation).coerceAtMost(width * 0.72f)
            val cy = height * 0.815f
            canvas.drawRoundRect(
                RectF(marginX - 10f * unit, cy - 28f * unit, marginX + cw + 16f * unit, cy + 12f * unit),
                6f * unit,
                6f * unit,
                citeBg
            )
            canvas.drawText(scene.sourceCitation.take(64), marginX, cy, citePaint)
        }

        // Documentary Film Grain & Vignette finish
        if (filmGrainVignette) {
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width / 2f, height / 2f, max(width, height) * 0.72f,
                    intArrayOf(0x00000000, 0x00000000, 0x55000000),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vigPaint)

            // Subtle Vox editorial halftone dot accent in upper-right corner
            val htPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x18FFFFFF }
            for (hr in 0 until 5) {
                for (hc in 0 until 7) {
                    canvas.drawCircle(
                        width - (70f + hc * 22f) * unit,
                        (120f + hr * 22f) * unit,
                        (3.2f - hr * 0.4f).coerceAtLeast(1.2f) * unit,
                        htPaint
                    )
                }
            }
            val grainPaint = Paint().apply { color = 0x1AFFFFFF }
            var gSeed = posterStep * 7919 + 13
            for (g in 0 until 28) {
                gSeed = (gSeed * 1103515245 + 12345) and 0x7fffffff
                val gx = (gSeed % width).toFloat()
                gSeed = (gSeed * 1103515245 + 12345) and 0x7fffffff
                val gy = (gSeed % height).toFloat()
                canvas.drawCircle(gx, gy, 1.8f * unit, grainPaint)
            }
        }

            drawSyncedCaptions(canvas, width, height * 0.87f, timeMs, scene, unit)
        }

        // 8. Paper-wipe transition sweep on scene entry (first 220ms)
        if (scene.style.paperWipeTransition && sceneIndex > 0 && elapsed < 220L) {
            val wipeT = easeOutCubic(elapsed / 220f)
            val edgeX = width * wipeT
            canvas.drawRect(RectF(edgeX, 0f, width.toFloat(), height.toFloat()), cardFillPaint)
            canvas.drawRect(RectF(edgeX - 16f * unit, 0f, edgeX, height.toFloat()), accentPaint)
        }
    }

    private fun drawVoxGraphicOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        scene: SceneBeat,
        wiggleDeg: Float,
        unit: Float
    ) {
        val t = easeOutCubic(((elapsedMs - 160L).coerceAtLeast(0L) / 650f).coerceIn(0f, 1f))
        if (t <= 0.01f) return
        val label = scene.graphicCalloutText.ifBlank { scene.headline }.take(20)

        when (scene.graphicOverlay) {
            VoxGraphicOverlay.NONE -> Unit

            VoxGraphicOverlay.STAT_COUNTER -> {
                val badgeW = min(width * 0.62f, 520f * unit)
                val badgeH = 126f * unit
                val cx = width * 0.50f
                val cy = height * 0.72f
                val displayText = animateNumericLabel(label, t)
                canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(-2.2f + wiggleDeg * 0.7f)
                canvas.scale(0.5f + 0.5f * t, 0.5f + 0.5f * t)
                val rect = RectF(-badgeW / 2f, -badgeH / 2f, badgeW / 2f, badgeH / 2f)
                canvas.drawRoundRect(RectF(rect.left + 10f * unit, rect.top + 12f * unit, rect.right + 10f * unit, rect.bottom + 12f * unit), 14f * unit, 14f * unit, shadowPaint)
                canvas.drawRoundRect(rect, 14f * unit, 14f * unit, accentPaint)
                canvas.drawRoundRect(rect, 14f * unit, 14f * unit, cardStrokePaint)
                canvas.drawText(displayText, 0f, 18f * unit, statTextPaint)
                canvas.restore()
            }

            VoxGraphicOverlay.BAR_CHART -> {
                val boxW = 340f * unit
                val boxH = 220f * unit
                val left = width * 0.08f
                val top = height * 0.60f
                val rect = RectF(left, top, left + boxW, top + boxH)
                canvas.save()
                canvas.rotate(-2f + wiggleDeg * 0.5f, rect.centerX(), rect.centerY())
                canvas.drawRoundRect(rect, 14f * unit, 14f * unit, cardFillPaint)
                canvas.drawRoundRect(rect, 14f * unit, 14f * unit, cardStrokePaint)
                val heights = listOf(0.35f, 0.62f, 0.92f)
                val barW = 54f * unit
                val baseY = rect.bottom - 26f * unit
                heights.forEachIndexed { idx, hRatio ->
                    val bx = rect.left + 44f * unit + idx * 92f * unit
                    val bh = (boxH - 82f * unit) * hRatio * t
                    val barPaint = if (idx == 2) accentPaint else cardStrokePaint
                    canvas.drawRect(RectF(bx, baseY - bh, bx + barW, baseY), barPaint)
                }
                badgePaint.textSize = 24f * unit
                canvas.drawText(label, rect.left + 20f * unit, rect.top + 36f * unit, badgePaint)
                canvas.restore()
            }

            VoxGraphicOverlay.HIGHLIGHT_CIRCLE -> {
                val r = min(width, height) * 0.25f
                val oval = RectF(width / 2f - r, height * 0.50f - r, width / 2f + r, height * 0.50f + r)
                canvas.drawArc(oval, -90f, 360f * t, false, redPenPaint)
            }

            VoxGraphicOverlay.CALLOUT_ARROW -> {
                val startX = width * 0.16f
                val startY = height * 0.68f
                val endX = width * 0.44f
                val endY = height * 0.54f
                val curX = startX + (endX - startX) * t
                val curY = startY + (endY - startY) * t
                val path = Path().apply {
                    moveTo(startX, startY)
                    quadTo(startX + 40f * unit, endY - 40f * unit, curX, curY)
                }
                canvas.drawPath(path, arrowPaint)
                val pill = RectF(startX - 24f * unit, startY + 8f * unit, startX + 260f * unit, startY + 72f * unit)
                canvas.drawRoundRect(pill, 10f * unit, 10f * unit, accentPaint)
                canvas.drawRoundRect(pill, 10f * unit, 10f * unit, cardStrokePaint)
                statTextPaint.textSize = 28f * unit
                canvas.drawText(label, pill.centerX(), pill.centerY() + 10f * unit, statTextPaint)
            }

            VoxGraphicOverlay.NEWSPAPER_QUOTE -> {
                drawTypographyCard(canvas, scene.line, width / 2f, height * 0.68f, width, height, wiggleDeg, unit)
            }

            VoxGraphicOverlay.WORLD_MAP_ROUTE -> {
                val callout = scene.graphicCalloutText.ifBlank { scene.headline }
                val boxW = width * 0.78f
                val boxH = 290f * unit
                val left = (width - boxW) / 2f
                val top = height * 0.56f
                val card = RectF(left, top, left + boxW, top + boxH)
                val mapBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEE0B1726.toInt() }
                canvas.drawRoundRect(card, 18f * unit, 18f * unit, mapBg)
                val mapBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f * unit; color = theme.accentHex
                }
                canvas.drawRoundRect(card, 18f * unit, 18f * unit, mapBorder)

                val mapGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3338BDF8; strokeWidth = 1.5f * unit }
                for (i in 1..5) {
                    val x = left + boxW * i / 6f
                    canvas.drawLine(x, top + 14f * unit, x, top + boxH - 14f * unit, mapGrid)
                }
                for (j in 1..3) {
                    val y = top + boxH * j / 4f
                    canvas.drawLine(left + 14f * unit, y, left + boxW - 14f * unit, y, mapGrid)
                }
                val landPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E3A5F.toInt() }
                canvas.drawRoundRect(RectF(left + boxW * 0.08f, top + boxH * 0.22f, left + boxW * 0.28f, top + boxH * 0.54f), 20f * unit, 20f * unit, landPaint)
                canvas.drawRoundRect(RectF(left + boxW * 0.22f, top + boxH * 0.56f, left + boxW * 0.34f, top + boxH * 0.84f), 16f * unit, 16f * unit, landPaint)
                canvas.drawRoundRect(RectF(left + boxW * 0.44f, top + boxH * 0.18f, left + boxW * 0.86f, top + boxH * 0.56f), 22f * unit, 22f * unit, landPaint)
                canvas.drawRoundRect(RectF(left + boxW * 0.46f, top + boxH * 0.52f, left + boxW * 0.60f, top + boxH * 0.82f), 18f * unit, 18f * unit, landPaint)
                canvas.drawRoundRect(RectF(left + boxW * 0.74f, top + boxH * 0.64f, left + boxW * 0.88f, top + boxH * 0.84f), 14f * unit, 14f * unit, landPaint)

                val p1x = left + boxW * 0.24f
                val p1y = top + boxH * 0.44f
                val p2x = left + boxW * 0.72f
                val p2y = top + boxH * 0.38f
                val curX = p1x + (p2x - p1x) * t
                val curY = p1y + (p2y - p1y) * t - sin(t * Math.PI).toFloat() * 58f * unit
                val routePath = Path().apply {
                    moveTo(p1x, p1y)
                    quadTo((p1x + curX) / 2f, min(p1y, curY) - 48f * unit * t, curX, curY)
                }
                val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 6f * unit
                    color = theme.accentHex
                    pathEffect = DashPathEffect(floatArrayOf(16f * unit, 10f * unit), 0f)
                }
                canvas.drawPath(routePath, routePaint)

                val pulse = 1f + 0.25f * sin(elapsedMs / 140.0).toFloat()
                val pinGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FF3B30 }
                val pinCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF3B30.toInt() }
                canvas.drawCircle(p1x, p1y, 18f * unit * pulse, pinGlow)
                canvas.drawCircle(p1x, p1y, 9f * unit, pinCore)
                canvas.drawCircle(curX, curY, 18f * unit * pulse, pinGlow)
                canvas.drawCircle(curX, curY, 9f * unit, pinCore)

                val routeLabel = callout.ifBlank { "GLOBAL ROUTE" }
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 30f * unit
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(routeLabel.uppercase(), width / 2f, top + boxH - 22f * unit, labelPaint)
            }

            VoxGraphicOverlay.TIMELINE_ERAS -> {
                val callout = scene.graphicCalloutText
                val milestones = callout.split("|").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
                    listOf("PAST", "TURNING POINT", "TODAY")
                }.take(4)
                val boxW = width * 0.82f
                val boxH = 170f * unit
                val left = (width - boxW) / 2f
                val top = height * 0.62f
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6141821.toInt() }
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 16f * unit, 16f * unit, bg)

                val railY = top + boxH * 0.44f
                val railStart = left + 56f * unit
                val railEnd = left + boxW - 56f * unit
                val railBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt(); strokeWidth = 8f * unit }
                val railFg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex; strokeWidth = 8f * unit }
                canvas.drawLine(railStart, railY, railEnd, railY, railBg)
                canvas.drawLine(railStart, railY, railStart + (railEnd - railStart) * t, railY, railFg)

                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 28f * unit
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                milestones.forEachIndexed { idx, mLabel ->
                    val frac = if (milestones.size == 1) 0.5f else idx.toFloat() / (milestones.size - 1)
                    val nx = railStart + (railEnd - railStart) * frac
                    val active = t >= frac - 0.08f
                    val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (active) theme.accentHex else 0xFF64748B.toInt()
                    }
                    canvas.drawCircle(nx, railY, if (active) 16f * unit else 11f * unit, nodePaint)
                    canvas.drawText(mLabel.take(14), nx, railY + 54f * unit, lblPaint)
                }
            }

            VoxGraphicOverlay.FORMULA_BLACKBOARD -> {
                val parts = scene.graphicCalloutText.split("|").map { it.trim() }
                val formula = parts.getOrElse(0) { "E = mc²" }.ifBlank { "E = mc²" }
                val meaning = parts.getOrElse(1) { "SCIENTIFIC PRINCIPLE" }
                val boxW = width * 0.78f
                val boxH = 190f * unit
                val left = (width - boxW) / 2f
                val top = height * 0.60f
                val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF00F2420.toInt() }
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 6f * unit; color = 0xFFD4A373.toInt()
                }
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 14f * unit, 14f * unit, boardPaint)
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 14f * unit, 14f * unit, framePaint)

                val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFAF8F0.toInt()
                    textSize = 54f * unit
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(formula, width / 2f, top + 86f * unit, eqPaint)

                val ulW = eqPaint.measureText(formula).coerceAtMost(boxW - 60f * unit) * t
                val ulPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex; strokeWidth = 5f * unit }
                canvas.drawLine(width / 2f - ulW / 2f, top + 104f * unit, width / 2f + ulW / 2f, top + 104f * unit, ulPaint)

                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.accentHex
                    textSize = 28f * unit
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(meaning.uppercase(), width / 2f, top + 150f * unit, subPaint)
            }

            VoxGraphicOverlay.HYPOTHESIS_SPLIT -> {
                val sides = scene.graphicCalloutText.split("|").map { it.trim() }
                val leftSide = sides.getOrElse(0) { "WHAT IF?" }.ifBlank { "WHAT IF?" }
                val rightSide = sides.getOrElse(1) { "REALITY" }.ifBlank { "REALITY" }
                val boxW = width * 0.84f
                val boxH = 152f * unit
                val left = (width - boxW) / 2f
                val top = height * 0.62f
                val halfW = boxW / 2f - 10f * unit

                val leftBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex }
                val rightBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEE18181B.toInt() }
                canvas.drawRoundRect(RectF(left, top, left + halfW * t, top + boxH), 14f * unit, 14f * unit, leftBg)
                canvas.drawRoundRect(RectF(width / 2f + 10f * unit, top, width / 2f + 10f * unit + halfW * t, top + boxH), 14f * unit, 14f * unit, rightBg)

                val lText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111111.toInt(); textSize = 34f * unit; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                val rText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 34f * unit; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                canvas.drawText(leftSide.take(18), left + halfW / 2f, top + boxH * 0.58f, lText)
                canvas.drawText(rightSide.take(18), width / 2f + 10f * unit + halfW / 2f, top + boxH * 0.58f, rText)

                val vsBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt() }
                canvas.drawCircle(width / 2f, top + boxH / 2f, 34f * unit, vsBg)
                val vsTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 26f * unit; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                canvas.drawText("VS", width / 2f, top + boxH / 2f + 9f * unit, vsTxt)
            }

            VoxGraphicOverlay.KINETIC_HIGHLIGHT -> {
                val phrase = scene.graphicCalloutText.ifBlank { scene.headline.ifBlank { "WHY DOES THIS HAPPEN?" } }
                val kpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111111.toInt()
                    textSize = 46f * unit
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val tw = kpPaint.measureText(phrase).coerceAtMost(width * 0.80f)
                val cy = height * 0.67f
                val padX = 28f * unit
                val hlLeft = width / 2f - tw / 2f - padX
                val hlRight = hlLeft + (tw + padX * 2) * t
                canvas.drawRoundRect(
                    RectF(hlLeft, cy - 48f * unit, hlRight, cy + 20f * unit),
                    10f * unit,
                    10f * unit,
                    accentPaint
                )
                canvas.drawText(phrase.take(36), width / 2f, cy, kpPaint)
            }
        }
    }

    private fun animateNumericLabel(label: String, progress: Float): String {
        val m = Regex("""(\d+)""").find(label) ?: return label
        val target = m.groupValues[1].toIntOrNull() ?: return label
        val current = max(1, (target * progress).toInt())
        return label.replaceRange(m.range, current.toString())
    }

    private fun drawCoverParallax(canvas: Canvas, bmp: Bitmap, width: Int, height: Int, progress: Float) {
        val zoom = 1.06f + 0.06f * progress
        val scale = max(width.toFloat() / bmp.width, height.toFloat() / bmp.height) * zoom
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val dx = (width - drawW) / 2f + (progress - 0.5f) * (drawW - width) * 0.35f
        val dy = (height - drawH) / 2f
        canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(dx, dy, dx + drawW, dy + drawH), bitmapPaint)
    }

    private fun drawTypographyCard(
        canvas: Canvas,
        line: String,
        centerX: Float,
        centerY: Float,
        width: Int,
        height: Int,
        wiggleDeg: Float,
        unit: Float
    ) {
        val cardW = width * 0.80f
        val cardH = height * 0.22f
        val cardRect = RectF(centerX - cardW / 2f, centerY - cardH / 2f, centerX + cardW / 2f, centerY + cardH / 2f)
        canvas.save()
        canvas.rotate(wiggleDeg * 0.6f, centerX, centerY)
        canvas.drawRoundRect(
            RectF(cardRect.left + 10f * unit, cardRect.top + 12f * unit, cardRect.right + 10f * unit, cardRect.bottom + 12f * unit),
            16f * unit,
            16f * unit,
            shadowPaint
        )
        canvas.drawRoundRect(cardRect, 16f * unit, 16f * unit, cardFillPaint)
        canvas.drawRoundRect(cardRect, 16f * unit, 16f * unit, cardStrokePaint)
        drawWrappedText(canvas, line, centerX, centerY, cardW - 64f * unit, quotePaint, 50f * unit)
        canvas.restore()
    }

    private fun drawSyncedCaptions(
        canvas: Canvas,
        width: Int,
        bottomY: Float,
        timeMs: Long,
        scene: SceneBeat,
        unit: Float
    ) {
        if (scene.words.isEmpty()) return
        val activeIdx = scene.words.indexOfLast { timeMs >= it.startMs }.coerceAtLeast(0)
        val chunkStart = (activeIdx / 5) * 5
        val chunk = scene.words.subList(chunkStart, min(scene.words.size, chunkStart + 5))

        val spaceW = captionPaint.measureText(" ")
        val wordWidths = chunk.map { captionPaint.measureText(it.word) }
        val totalW = wordWidths.sum() + spaceW * max(0, chunk.size - 1)
        val pillRect = RectF(
            (width - totalW) / 2f - 30f * unit,
            bottomY - 54f * unit,
            (width + totalW) / 2f + 30f * unit,
            bottomY + 24f * unit
        )
        canvas.drawRoundRect(pillRect, 14f * unit, 14f * unit, captionBgPaint)

        var x = (width - totalW) / 2f
        chunk.forEachIndexed { idx, cw ->
            val isCurrent = (chunkStart + idx) == activeIdx
            val w = wordWidths[idx]
            if (isCurrent) {
                canvas.drawRoundRect(
                    RectF(x - 8f * unit, bottomY - 44f * unit, x + w + 8f * unit, bottomY + 12f * unit),
                    8f * unit,
                    8f * unit,
                    accentPaint
                )
                canvas.drawText(cw.word, x, bottomY, captionActivePaint)
            } else {
                canvas.drawText(cw.word, x, bottomY, captionPaint)
            }
            x += w + spaceW
        }
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        centerY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ) {
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        val offsetY = centerY - ((lines.size - 1) * lineHeight) / 2f
        lines.take(4).forEachIndexed { i, line ->
            canvas.drawText(line, centerX, offsetY + i * lineHeight, paint)
        }
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun springOvershoot(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        return (1.0 - exp(-6.0 * t) * cos(10.0 * t)).toFloat()
    }
}
