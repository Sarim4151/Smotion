package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.BoardSurface
import kotlin.math.min
import kotlin.math.sin

/**
 * Live Script-Driven Blackboard / Whiteboard / Blueprint / Archival Notebook Writer.
 * v9.7: Includes realistic Board Paper-Tear Reveal — a textured paper sheet sits
 * over the board and rips apart jaggedly from the center to reveal the board below!
 */
object BoardWriterRenderer {

    fun drawLiveBoard(
        canvas: Canvas,
        bounds: RectF,
        surface: BoardSurface,
        rawLines: List<String>,
        fallbackText: String,
        progress: Float,
        unit: Float,
        accentHex: Int,
        enableBoardPaperTear: Boolean = true
    ) {
        if (surface == BoardSurface.NONE) return
        val lines = rawLines.filter { it.isNotBlank() }.ifEmpty {
            fallbackText.split("|", "->", "→").map { it.trim() }.filter { it.isNotBlank() }.take(4)
        }.ifEmpty { listOf("EXPLANATION") }.take(4)

        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val boardW = bounds.width()
        val boardH = bounds.height()
        val left = bounds.left
        val top = bounds.top
        val rect = RectF(left, top, left + boardW, top + boardH)

        // Surface palette
        val (bgColor, frameColor, textColor, highlightColor, tipColor) = when (surface) {
            BoardSurface.GREEN_BLACKBOARD -> BoardPalette(
                bg = 0xF2122A22.toInt(),
                frame = 0xFFC58F56.toInt(),
                ink = 0xFFF7F5EB.toInt(),
                hl = accentHex,
                tip = 0xFFFFFFFF.toInt()
            )
            BoardSurface.LAB_WHITEBOARD -> BoardPalette(
                bg = 0xF5F8FAFC.toInt(),
                frame = 0xFF94A3B8.toInt(),
                ink = 0xFF0F172A.toInt(),
                hl = 0xFF2563EB.toInt(),
                tip = 0xFFEF4444.toInt()
            )
            BoardSurface.BLUEPRINT_GRID -> BoardPalette(
                bg = 0xF208203E.toInt(),
                frame = 0xFF38BDF8.toInt(),
                ink = 0xFFE0F2FE.toInt(),
                hl = 0xFF38BDF8.toInt(),
                tip = 0xFF7DD3FC.toInt()
            )
            BoardSurface.ARCHIVAL_NOTEBOOK -> BoardPalette(
                bg = 0xF5F3E8D2.toInt(),
                frame = 0xFF78350F.toInt(),
                ink = 0xFF292524.toInt(),
                hl = 0xFFB91C1C.toInt(),
                tip = 0xFF451A03.toInt()
            )
            BoardSurface.NONE -> return
        }

        // Drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        canvas.drawRoundRect(RectF(left + 10f * unit, top + 12f * unit, left + boardW + 10f * unit, top + boardH + 12f * unit), 18f * unit, 18f * unit, shadowPaint)

        // Board body & frame (sits BELOW the tearing paper)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f * unit
            color = frameColor
        }
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, bgPaint)
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, framePaint)

        // Subtle surface texture lines (grid for blueprint, ruled lines for notebook)
        if (surface == BoardSurface.BLUEPRINT_GRID) {
            val gp = Paint().apply { color = 0x2638BDF8; strokeWidth = 1.5f * unit }
            var gx = left + 36f * unit
            while (gx < left + boardW - 12f * unit) {
                canvas.drawLine(gx, top + 8f * unit, gx, top + boardH - 8f * unit, gp)
                gx += 36f * unit
            }
            var gy = top + 36f * unit
            while (gy < top + boardH - 12f * unit) {
                canvas.drawLine(left + 8f * unit, gy, left + boardW - 8f * unit, gy, gp)
                gy += 36f * unit
            }
        } else if (surface == BoardSurface.ARCHIVAL_NOTEBOOK) {
            val rp = Paint().apply { color = 0x3378350F; strokeWidth = 1.5f * unit }
            var gy = top + 58f * unit
            while (gy < top + boardH - 16f * unit) {
                canvas.drawLine(left + 20f * unit, gy, left + boardW - 20f * unit, gy, rp)
                gy += 46f * unit
            }
        }

        // Surface header pill
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = highlightColor
            textSize = 22f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(surface.label.uppercase(), left + 28f * unit, top + 36f * unit, tagPaint)

        // Total character budget across all lines for smooth sequential writing
        // When paper-tear reveal is active, writing begins right as the paper tears open
        val totalChars = lines.sumOf { it.length }.coerceAtLeast(1)
        val writeProgress = if (enableBoardPaperTear) {
            ((progress - 0.14f) / 0.72f).coerceIn(0f, 1f)
        } else {
            (progress / 0.84f).coerceIn(0f, 1f)
        }
        var charsLeft = (totalChars * writeProgress).toInt()

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 36f * unit
            typeface = when (surface) {
                BoardSurface.GREEN_BLACKBOARD -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                BoardSurface.BLUEPRINT_GRID -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                else -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        }

        canvas.save()
        canvas.clipRect(RectF(left + 8f * u, top + 8f * u, left + boardW - 8f * u, top + boardH - 8f * u))

        var cursorX = left + 26f * u
        var cursorY = top + 72f * u
        var isActivelyWriting = false

        val headerReserve = 52f * u
        val usableH = (boardH - headerReserve - 16f * u).coerceAtLeast(40f * u)
        val stepY = usableH / lines.size.coerceAtLeast(1)
        val maxLineW = (boardW - 52f * u).coerceAtLeast(40f)

        for (i in lines.indices) {
            val fullLine = lines[i]
            val y = top + headerReserve + stepY * (i + 0.65f)
            val isFormulaOrStar = fullLine.contains("=") || fullLine.startsWith("★") || fullLine.startsWith("→")
            linePaint.color = if (isFormulaOrStar) highlightColor else textColor
            val idealSz = min(stepY * 0.62f, if (i == 0 && fullLine.contains("=")) 44f * u else 34f * u)
            FrameLayoutEngine.fitTextSize(linePaint, fullLine, maxLineW, idealSz, 16f * u)

            if (charsLeft <= 0) break
            val count = min(fullLine.length, charsLeft)
            val shown = FrameLayoutEngine.ellipsizeToFit(linePaint, fullLine.substring(0, count), maxLineW)
            canvas.drawText(shown, left + 26f * u, y, linePaint)

            val measured = linePaint.measureText(shown).coerceAtMost(maxLineW)
            if (count == fullLine.length && isFormulaOrStar) {
                val ulPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = highlightColor
                    strokeWidth = 3f * u
                    alpha = 180
                }
                canvas.drawLine(left + 26f * u, y + 8f * u, left + 26f * u + measured, y + 8f * u, ulPaint)
            }

            if (count < fullLine.length) {
                cursorX = (left + 28f * u + measured).coerceAtMost(left + boardW - 18f * u)
                cursorY = y - 6f * u
                isActivelyWriting = true
            }
            charsLeft -= count
        }

        // Animated moving chalk/marker tip + dust puffs while writing
        if (isActivelyWriting) {
            val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tipColor }
            val jitter = sin(progress * 90.0).toFloat() * 4f * u
            canvas.drawCircle(cursorX, cursorY + jitter, 6.5f * u, tipPaint)
            if (surface == BoardSurface.GREEN_BLACKBOARD) {
                val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF }
                canvas.drawCircle(cursorX - 9f * u, cursorY + 11f * u + jitter, 3.5f * u, dustPaint)
                canvas.drawCircle(cursorX + 7f * u, cursorY + 14f * u - jitter, 2.8f * u, dustPaint)
            }
        }
        canvas.restore()

        // v9.7 Board Paper-Tear Reveal Overlay:
        // Draws textured archival paper OVER the board that tears apart jaggedly from
        // the center outward during the first 24% of the scene to reveal the board below!
        if (enableBoardPaperTear && progress < 0.26f) {
            drawBoardPaperTearOverlay(canvas, rect, progress / 0.26f, u)
        }
    }

    private fun drawBoardPaperTearOverlay(
        canvas: Canvas,
        rect: RectF,
        rawTearProgress: Float,
        u: Float
    ) {
        val p = rawTearProgress.coerceIn(0f, 1f)
        // Smooth cubic ease-out for crisp physical paper pull
        val inv = 1f - p
        val ease = 1f - inv * inv * inv
        val fadeAlpha = ((1f - ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)) * 255f).toInt().coerceIn(0, 255)
        if (fadeAlpha <= 4) return

        val midX = rect.centerX()
        val pad = 10f * u
        val extLeft = rect.left - pad
        val extRight = rect.right + pad
        val extTop = rect.top - pad
        val extBottom = rect.bottom + pad
        val steps = 16
        val stepH = (extBottom - extTop) / steps

        // Deterministic jagged tear profile down the middle
        val jaggedOffsets = FloatArray(steps + 1) { idx ->
            val wave = sin(idx * 2.7 + 0.5).toFloat() * 14f * u + sin(idx * 5.9).toFloat() * 7f * u
            wave
        }

        val splitDx = ease * (rect.width() * 0.58f)
        val rotDeg = ease * 5.5f

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 244, 236, 220)
            style = Paint.Style.FILL
        }
        val fiberEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 255, 253, 248)
            style = Paint.Style.STROKE
            strokeWidth = 7.5f * u
            strokeJoin = Paint.Join.ROUND
        }
        val shadowEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.42f).toInt(), 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 11f * u
            strokeJoin = Paint.Join.ROUND
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.16f).toInt(), 110, 95, 76)
            strokeWidth = 1.4f * u
        }

        // Clip slightly outside board so tearing flaps peel cleanly off the board edges
        canvas.save()
        canvas.clipRect(RectF(extLeft - 24f * u, extTop - 24f * u, extRight + 24f * u, extBottom + 24f * u))

        // --- LEFT TORN PAPER HALF ---
        val leftPath = Path().apply {
            moveTo(extLeft, extTop)
            lineTo(midX + jaggedOffsets[0], extTop)
            for (i in 1..steps) {
                lineTo(midX + jaggedOffsets[i], extTop + i * stepH)
            }
            lineTo(extLeft, extBottom)
            close()
        }
        val leftSeam = Path().apply {
            moveTo(midX + jaggedOffsets[0], extTop)
            for (i in 1..steps) {
                lineTo(midX + jaggedOffsets[i], extTop + i * stepH)
            }
        }

        canvas.save()
        canvas.translate(-splitDx, 0f)
        canvas.rotate(-rotDeg, extLeft, rect.centerY())
        canvas.drawPath(leftSeam, shadowEdgePaint)
        canvas.drawPath(leftPath, paperPaint)
        canvas.drawPath(leftSeam, fiberEdgePaint)
        // Subtle archival paper lines on left flap
        var ry = extTop + 34f * u
        while (ry < extBottom - 16f * u) {
            canvas.drawLine(extLeft + 14f * u, ry, midX - 18f * u, ry, rulePaint)
            ry += 34f * u
        }
        canvas.restore()

        // --- RIGHT TORN PAPER HALF ---
        val rightPath = Path().apply {
            moveTo(midX + jaggedOffsets[0], extTop)
            lineTo(extRight, extTop)
            lineTo(extRight, extBottom)
            lineTo(midX + jaggedOffsets[steps], extBottom)
            for (i in steps - 1 downTo 0) {
                lineTo(midX + jaggedOffsets[i], extTop + i * stepH)
            }
            close()
        }

        canvas.save()
        canvas.translate(splitDx, 0f)
        canvas.rotate(rotDeg, extRight, rect.centerY())
        canvas.drawPath(leftSeam, shadowEdgePaint)
        canvas.drawPath(rightPath, paperPaint)
        canvas.drawPath(leftSeam, fiberEdgePaint)
        var ry2 = extTop + 34f * u
        while (ry2 < extBottom - 16f * u) {
            canvas.drawLine(midX + 18f * u, ry2, extRight - 14f * u, ry2, rulePaint)
            ry2 += 34f * u
        }
        canvas.restore()

        // --- TINY FLYING TORN PAPER SCRAPS ALONG THE SEAM ---
        if (p in 0.08f..0.85f) {
            val scrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((fadeAlpha * 0.9f).toInt(), 252, 248, 238)
            }
            for (k in 0 until 7) {
                val dir = if (k % 2 == 0) -1f else 1f
                val sx = midX + dir * (12f * u + ease * (48f + k * 11f) * u)
                val sy = extTop + ((k + 1) / 8f) * (extBottom - extTop) + ease * (18f * u)
                val sw = (5f + (k % 3) * 3f) * u
                val sh = (3f + (k % 2) * 3f) * u
                canvas.save()
                canvas.rotate(dir * (25f + ease * 110f + k * 19f), sx, sy)
                canvas.drawRect(sx - sw, sy - sh, sx + sw, sy + sh, scrapPaint)
                canvas.restore()
            }
        }

        canvas.restore()
    }

    private data class BoardPalette(
        val bg: Int,
        val frame: Int,
        val ink: Int,
        val hl: Int,
        val tip: Int
    )
}
