package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.ScienceDiagramType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 3Blue1Brown / Manim-inspired programmable math & physics animation primitives for Android Canvas:
 * - FUNCTION_GRAPH_2D: Animated 2D coordinate grid drawing y = f(x) stroke-by-stroke with live tracer dot.
 * - EQUATION_MORPH: Step-by-step equation transformation with glowing highlighted terms.
 * - VECTOR_FIELD: Animated physics force/velocity vector field arrows pulsing across a grid.
 */
object ManimScienceRenderer {

    fun drawManimPrimitive(
        canvas: Canvas,
        bounds: RectF,
        type: ScienceDiagramType,
        calloutText: String,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        accentHex: Int
    ) {
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val boxW = bounds.width()
        val boxH = bounds.height()
        val left = bounds.left
        val top = bounds.top
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        canvas.save()
        canvas.clipRect(bounds)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEE090D16.toInt() }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f * unit; color = accentHex
        }
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 18f * unit, 18f * unit, bg)
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 18f * unit, 18f * unit, border)

        val tSec = elapsedMs / 1000f
        val drawP = (progress / 0.85f).coerceIn(0.05f, 1f)

        when (type) {
            ScienceDiagramType.FUNCTION_GRAPH_2D -> {
                val padX = 44f * unit
                val padY = 44f * unit
                val gLeft = left + padX
                val gRight = left + boxW - padX
                val gTop = top + padY
                val gBottom = top + boxH - padY - 18f * unit
                val axisY = (gTop + gBottom) / 2f

                val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2638BDF8; strokeWidth = 1.5f * unit }
                for (i in 0..8) {
                    val x = gLeft + (gRight - gLeft) * i / 8f
                    canvas.drawLine(x, gTop, x, gBottom, gridP)
                }
                for (j in 0..4) {
                    val y = gTop + (gBottom - gTop) * j / 4f
                    canvas.drawLine(gLeft, y, gRight, y, gridP)
                }
                val axisP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC94A3B8.toInt(); strokeWidth = 3f * unit }
                canvas.drawLine(gLeft, axisY, gRight, axisY, axisP)
                canvas.drawLine(cx, gTop, cx, gBottom, axisP)

                // Plot smooth curve progressively
                val curveP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 6f * unit; color = accentHex
                }
                val path = Path()
                val steps = (72 * drawP).toInt().coerceAtLeast(2)
                var lastX = gLeft
                var lastY = axisY
                val isExp = calloutText.lowercase().contains("exp") || calloutText.lowercase().contains("growth")
                for (i in 0..steps) {
                    val frac = i / 72f
                    val x = gLeft + (gRight - gLeft) * frac
                    val normY = if (isExp) {
                        val eVal = (exp((frac * 2.4 - 1.2)) / exp(1.2)).toFloat()
                        1f - eVal * 1.7f
                    } else {
                        -sin((frac * 3.0 * PI) - PI).toFloat() * 0.78f
                    }
                    val y = (axisY + normY * ((gBottom - gTop) * 0.45f)).coerceIn(gTop + 6f * unit, gBottom - 6f * unit)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    lastX = x
                    lastY = y
                }
                canvas.drawPath(path, curveP)

                // Glowing tracer dot
                val dotGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x5538BDF8 }
                val dotCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() }
                canvas.drawCircle(lastX, lastY, 18f * unit, dotGlow)
                canvas.drawCircle(lastX, lastY, 8f * unit, dotCore)

                val eqLabel = calloutText.ifBlank { if (isExp) "y = eˣ (EXPONENTIAL)" else "y = sin(x) (HARMONIC)" }
                val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 26f * unit
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                FrameLayoutEngine.fitTextSize(lblP, eqLabel, boxW - 36f * u, 24f * u, 14f * u)
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lblP, eqLabel, boxW - 36f * u), cx, top + boxH - 14f * u, lblP)
            }

            ScienceDiagramType.EQUATION_MORPH -> {
                val stages = calloutText.split("|", "=>", "⟹").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
                    listOf("F = m · a", "a = F / m", "v = (F / m) · t")
                }.take(3)
                val stageIdx = (progress * stages.size).toInt().coerceIn(0, stages.lastIndex)
                val activeEq = stages[stageIdx]
                val localP = ((progress * stages.size) - stageIdx).coerceIn(0f, 1f)

                val stepBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentHex; textSize = 24f * unit
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("DERIVATION STEP ${stageIdx + 1} / ${stages.size}", cx, top + 48f * unit, stepBadge)

                val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 56f * unit
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                    textAlign = Paint.Align.CENTER
                    alpha = (120 + 135 * sin(localP * PI * 0.5).toFloat()).toInt().coerceIn(0, 255)
                }
                FrameLayoutEngine.fitTextSize(eqPaint, activeEq, boxW - 48f * u, 52f * u, 20f * u)
                val safeEq = FrameLayoutEngine.ellipsizeToFit(eqPaint, activeEq, boxW - 48f * u)
                val slideY = (1f - localP) * 18f * u
                canvas.drawText(safeEq, cx, cy + 14f * u + slideY, eqPaint)

                // Subtle previous equation ghost above
                if (stageIdx > 0) {
                    val prevP = Paint(eqPaint).apply { textSize = 30f * unit; alpha = 110; color = 0xFF94A3B8.toInt() }
                    canvas.drawText(stages[stageIdx - 1].take(28), cx, cy - 52f * unit, prevP)
                }

                // Underline bar
                val barW = eqPaint.measureText(activeEq.take(28)).coerceAtMost(boxW - 64f * unit) * localP
                val barP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; strokeWidth = 5f * unit }
                canvas.drawLine(cx - barW / 2f, cy + 34f * unit, cx + barW / 2f, cy + 34f * unit, barP)
            }

            ScienceDiagramType.VECTOR_FIELD -> {
                val cols = 7
                val rows = 4
                val padX = 52f * unit
                val padY = 44f * unit
                val spanX = boxW - padX * 2f
                val spanY = boxH - padY * 2f - 18f * unit
                val vecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF38BDF8.toInt(); strokeWidth = 4f * unit
                }
                val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex }

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val px = left + padX + spanX * c / (cols - 1)
                        val py = top + padY + spanY * r / (rows - 1)
                        val dx = cx - px
                        val dy = cy - py
                        // Swirl + inward gravity vector field
                        val angle = atan2(dy.toDouble(), dx.toDouble()) + 0.55 * sin(tSec * 2.0 + c * 0.5)
                        val len = 26f * unit * (0.75f + 0.25f * sin(tSec * 3.0 + r + c).toFloat())
                        val ex = px + cos(angle).toFloat() * len
                        val ey = py + sin(angle).toFloat() * len
                        canvas.drawLine(px, py, ex, ey, vecPaint)
                        canvas.drawCircle(ex, ey, 4.5f * unit, headPaint)
                    }
                }
                // Central field attractor
                canvas.drawCircle(cx, cy, 14f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })

                val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 24f * unit
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val vfLbl = calloutText.ifBlank { "FORCE / VECTOR FIELD" }.uppercase()
                FrameLayoutEngine.fitTextSize(lblP, vfLbl, boxW - 36f * u, 22f * u, 13f * u)
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lblP, vfLbl, boxW - 36f * u), cx, top + boxH - 14f * u, lblP)
            }

            else -> Unit
        }
        canvas.restore()
    }
}
