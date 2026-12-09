package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared Vox paper-collage frame renderer used by BOTH the live scene-by-scene preview
 * and the 30 fps hardware MediaCodec MP4 exporter, ensuring 100% WYSIWYG output.
 */
class VoxFramePainter(private val theme: VoxTheme) {

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.paperGridHex
        strokeWidth = 1.5f
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accentHex
        style = Paint.Style.FILL
    }
    private val dimPaint = Paint().apply {
        color = Color.BLACK
    }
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
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 0, 0, 0)
    }
    private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(252, 250, 245)
    }
    private val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(24, 24, 24)
        style = Paint.Style.STROKE
        strokeWidth = 4f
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
        captionPaint.textSize = 44f * unit
        captionActivePaint.textSize = 44f * unit

        // 1. Base editorial paper or imported background photo/video/GIF with subtle parallax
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

        // Subtle 6 fps stop-motion paper jitter
        val posterStep = floor(timeMs / 166.0).toInt()
        val wiggleDeg = sin(posterStep * 2.1).toFloat() * 1.4f

        // 2. Top accent editorial bar + scene badge
        val topPad = height * 0.055f
        val marginX = 56f * unit
        canvas.drawRect(RectF(marginX, topPad, width - marginX, topPad + 12f * unit), accentPaint)
        canvas.drawText("SCENE ${sceneIndex + 1} / $totalScenes", marginX, topPad + 52f * unit, badgePaint)

        // 3. Headline with Vox highlighter sweep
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

        // 4. Main Subject layer (image / GIF / video clip) with chosen Vox motion preset
        val centerX = width / 2f
        val centerY = height * 0.50f + scene.style.subjectOffsetY * height * 0.25f
        val mainLayer = layers.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }
        val mainBmp = mainLayer?.frameAt(elapsed)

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
            canvas.rotate(rot)
            canvas.scale(scale, scale)
            canvas.drawBitmap(mainBmp, -mainBmp.width / 2f, -mainBmp.height / 2f, bitmapPaint)
            canvas.restore()
        } else if (bgBitmap == null) {
            drawTypographyCard(canvas, scene.line, centerX, centerY, width, height, wiggleDeg, unit)
        }

        // 5. Supporting Prop / Motion GIF Overlays (corner collage stickers with delayed pop-in)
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

        // 6. Word-synced Vox captions
        if (scene.style.showCaptions) {
            drawSyncedCaptions(canvas, width, height * 0.87f, timeMs, scene, unit)
        }
    }

    private fun drawCoverParallax(
        canvas: Canvas,
        bmp: Bitmap,
        width: Int,
        height: Int,
        progress: Float
    ) {
        val zoom = 1.06f + 0.06f * progress
        val scale = max(width.toFloat() / bmp.width, height.toFloat() / bmp.height) * zoom
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val dx = (width - drawW) / 2f + (progress - 0.5f) * (drawW - width) * 0.35f
        val dy = (height - drawH) / 2f
        val dst = RectF(dx, dy, dx + drawW, dy + drawH)
        canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, bitmapPaint)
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
        val cardH = height * 0.24f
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
        drawWrappedText(canvas, line, centerX, centerY, cardW - 64f * unit, quotePaint, 52f * unit)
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
