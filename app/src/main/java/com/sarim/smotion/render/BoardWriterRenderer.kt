package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.BoardSurface
import kotlin.math.min
import kotlin.math.sin

/**
 * Live Script-Driven Blackboard / Whiteboard / Blueprint / Archival Notebook Writer.
 * Reveals formulas, derivations, and cause-and-effect steps character-by-character
 * synced to scene playback, with a moving chalk/marker tip and animated chalk-dust puffs.
 */
object BoardWriterRenderer {

    fun drawLiveBoard(
        canvas: Canvas,
        width: Int,
        height: Int,
        surface: BoardSurface,
        rawLines: List<String>,
        fallbackText: String,
        progress: Float,
        unit: Float,
        accentHex: Int
    ) {
        if (surface == BoardSurface.NONE) return
        val lines = rawLines.filter { it.isNotBlank() }.ifEmpty {
            fallbackText.split("|", "->", "→").map { it.trim() }.filter { it.isNotBlank() }.take(4)
        }.ifEmpty { listOf("EXPLANATION") }.take(4)

        val boardW = width * 0.86f
        val boardH = min(height * 0.36f, (125f + lines.size * 68f) * unit)
        val left = (width - boardW) / 2f
        val top = height * 0.45f - boardH * 0.12f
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

        // Board body & frame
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
        val totalChars = lines.sumOf { it.length }.coerceAtLeast(1)
        val writeProgress = (progress / 0.84f).coerceIn(0f, 1f)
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

        var cursorX = left + 30f * unit
        var cursorY = top + 92f * unit
        var isActivelyWriting = false

        val stepY = (boardH - 84f * unit) / lines.size.coerceAtLeast(1)
        for (i in lines.indices) {
            val fullLine = lines[i]
            val y = top + 92f * unit + i * stepY
            val isFormulaOrStar = fullLine.contains("=") || fullLine.startsWith("★") || fullLine.startsWith("→")
            linePaint.color = if (isFormulaOrStar) highlightColor else textColor
            linePaint.textSize = if (i == 0 && fullLine.contains("=")) 44f * unit else 34f * unit

            if (charsLeft <= 0) break
            val count = min(fullLine.length, charsLeft)
            val shown = fullLine.substring(0, count)
            canvas.drawText(shown, left + 30f * unit, y, linePaint)

            val measured = linePaint.measureText(shown).coerceAtMost(boardW - 60f * unit)
            if (count == fullLine.length && isFormulaOrStar) {
                // Draw subtle chalk/marker underline once the formula line completes
                val ulPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = highlightColor
                    strokeWidth = 3.5f * unit
                    alpha = 180
                }
                canvas.drawLine(left + 30f * unit, y + 10f * unit, left + 30f * unit + measured, y + 10f * unit, ulPaint)
            }

            if (count < fullLine.length) {
                cursorX = left + 32f * unit + measured
                cursorY = y - 6f * unit
                isActivelyWriting = true
            }
            charsLeft -= count
        }

        // Animated moving chalk/marker tip + dust puffs while writing
        if (isActivelyWriting) {
            val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tipColor }
            val jitter = sin(progress * 90.0).toFloat() * 4f * unit
            canvas.drawCircle(cursorX, cursorY + jitter, 7f * unit, tipPaint)
            if (surface == BoardSurface.GREEN_BLACKBOARD) {
                val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF }
                canvas.drawCircle(cursorX - 10f * unit, cursorY + 12f * unit + jitter, 4f * unit, dustPaint)
                canvas.drawCircle(cursorX + 8f * unit, cursorY + 16f * unit - jitter, 3f * unit, dustPaint)
            }
        }
    }

    private data class BoardPalette(
        val bg: Int,
        val frame: Int,
        val ink: Int,
        val hl: Int,
        val tip: Int
    )
}
