package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Built-in Procedural Animated Science Diagrams + "WHAT / IF / WHY" 3-Act Documentary Bumpers.
 * Draws crisp vector physics, astronomy, biology, wave, and causal diagrams with zero external images.
 */
object ScienceDiagramRenderer {

    fun drawScienceDiagram(
        canvas: Canvas,
        bounds: RectF,
        type: ScienceDiagramType,
        calloutText: String,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        accentHex: Int
    ) {
        if (type == ScienceDiagramType.NONE) return
        if (type == ScienceDiagramType.FUNCTION_GRAPH_2D ||
            type == ScienceDiagramType.EQUATION_MORPH ||
            type == ScienceDiagramType.VECTOR_FIELD
        ) {
            ManimScienceRenderer.drawManimPrimitive(
                canvas = canvas,
                bounds = bounds,
                type = type,
                calloutText = calloutText,
                elapsedMs = elapsedMs,
                progress = progress,
                unit = unit,
                accentHex = accentHex
            )
            return
        }
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val boxW = bounds.width()
        val boxH = bounds.height()
        val left = bounds.left
        val top = bounds.top
        val cx = bounds.centerX()
        val cy = bounds.centerY() - 8f * u
        canvas.save()
        canvas.clipRect(bounds)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left, top + boxH,
                0xF2101D33.toInt(), 0xF5070D19.toInt(), Shader.TileMode.CLAMP
            )
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3f * u; color = accentHex
        }
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 18f * u, 18f * u, bg)
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 18f * u, 18f * u, border)
        val simHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7DD3FC.toInt()
            textSize = 15f * u
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("LAB // ${type.label.uppercase()}", left + 16f * u, top + 24f * u, simHdr)

        val tSec = elapsedMs / 1000f

        when (type) {
            ScienceDiagramType.ORBIT_GRAVITY -> {
                val orbitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 3f * unit; color = 0x7738BDF8
                    pathEffect = DashPathEffect(floatArrayOf(12f * unit, 8f * unit), 0f)
                }
                val rx = boxW * 0.34f
                val ry = boxH * 0.34f
                canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), orbitPaint)

                // Sun / central gravity mass
                val sunGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFC83D }
                val sunCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex }
                canvas.drawCircle(cx, cy, 42f * unit, sunGlow)
                canvas.drawCircle(cx, cy, 24f * unit, sunCore)

                // Orbiting planet
                val angle = tSec * 2.1
                val px = cx + cos(angle).toFloat() * rx
                val py = cy + sin(angle).toFloat() * ry
                val planet = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() }
                canvas.drawCircle(px, py, 14f * unit, planet)
                // Gravity force vector line
                val forceLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF5A5F.toInt(); strokeWidth = 4f * unit }
                canvas.drawLine(px, py, (px + cx) / 2f, (py + cy) / 2f, forceLine)
            }

            ScienceDiagramType.ATOM_PARTICLES -> {
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 3f * unit; color = 0x8838BDF8.toInt()
                }
                val electronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex }
                val rX = min(boxW * 0.34f, 110f * u)
                val rY = min(boxH * 0.19f, 42f * u)
                for (i in 0 until 3) {
                    canvas.save()
                    canvas.rotate(i * 60f, cx, cy)
                    canvas.drawOval(RectF(cx - rX, cy - rY, cx + rX, cy + rY), ringPaint)
                    val ang = tSec * 3.2 + i * 2.1
                    canvas.drawCircle(cx + cos(ang).toFloat() * rX, cy + sin(ang).toFloat() * rY, 9f * unit, electronPaint)
                    canvas.restore()
                }
                val nucPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() }
                canvas.drawCircle(cx, cy, 18f * unit, nucPaint)
            }

            ScienceDiagramType.DNA_HELIX -> {
                val strandA = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt(); strokeWidth = 6f * unit }
                val strandB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; strokeWidth = 6f * unit }
                val rungPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt(); strokeWidth = 3f * unit }
                val startX = left + 48f * unit
                val endX = left + boxW - 48f * unit
                val steps = 22
                var prevX = 0f
                var prevYa = 0f
                var prevYb = 0f
                for (i in 0..steps) {
                    val f = i.toFloat() / steps
                    val x = startX + (endX - startX) * f
                    val phase = f * 4.0 * PI + tSec * 2.6
                    val ya = cy + sin(phase).toFloat() * (boxH * 0.28f)
                    val yb = cy - sin(phase).toFloat() * (boxH * 0.28f)
                    if (i % 2 == 0) canvas.drawLine(x, ya, x, yb, rungPaint)
                    if (i > 0) {
                        canvas.drawLine(prevX, prevYa, x, ya, strandA)
                        canvas.drawLine(prevX, prevYb, x, yb, strandB)
                    }
                    prevX = x; prevYa = ya; prevYb = yb
                }
            }

            ScienceDiagramType.WAVE_FREQUENCY -> {
                val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF; strokeWidth = 2f * unit }
                canvas.drawLine(left + 30f * unit, cy, left + boxW - 30f * unit, cy, axisPaint)
                val wave1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f * unit; color = accentHex }
                val wave2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f * unit; color = 0xFF38BDF8.toInt() }
                val p1 = Path()
                val p2 = Path()
                val span = boxW - 60f * unit
                for (i in 0..60) {
                    val f = i / 60f
                    val x = left + 30f * unit + span * f
                    val y1 = cy + sin(f * 6.0 * PI - tSec * 5.0).toFloat() * (boxH * 0.28f)
                    val y2 = cy + sin(f * 10.0 * PI - tSec * 7.5).toFloat() * (boxH * 0.16f)
                    if (i == 0) { p1.moveTo(x, y1); p2.moveTo(x, y2) } else { p1.lineTo(x, y1); p2.lineTo(x, y2) }
                }
                canvas.drawPath(p1, wave1)
                canvas.drawPath(p2, wave2)
            }

            ScienceDiagramType.CAUSE_FLOWCHART -> {
                val parts = calloutText.split("->", "→", "|").map { it.trim() }.filter { it.isNotEmpty() }
                val nodes = listOf(
                    parts.getOrElse(0) { "CAUSE" }.take(12),
                    parts.getOrElse(1) { "MECHANISM" }.take(12),
                    parts.getOrElse(2) { "EFFECT" }.take(12)
                )
                val nodeW = boxW * 0.25f
                val nodeH = 84f * unit
                val gap = (boxW - nodeW * 3f) / 4f
                val arrowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; strokeWidth = 5f * unit }
                val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 24f * unit; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                for (i in 0 until 3) {
                    val nx = left + gap + i * (nodeW + gap)
                    val active = progress >= i * 0.26f
                    val boxP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (active) (if (i == 2) 0xFFDC2626.toInt() else 0xFF1E3A5F.toInt()) else 0xFF1E293B.toInt()
                    }
                    canvas.drawRoundRect(RectF(nx, cy - nodeH / 2f, nx + nodeW, cy + nodeH / 2f), 12f * unit, 12f * unit, boxP)
                    canvas.drawText(nodes[i].uppercase(), nx + nodeW / 2f, cy + 8f * unit, txtP)
                    if (i < 2 && active) {
                        canvas.drawLine(nx + nodeW + 4f * unit, cy, nx + nodeW + gap - 4f * unit, cy, arrowP)
                    }
                }
            }

            ScienceDiagramType.NONE,
            ScienceDiagramType.FUNCTION_GRAPH_2D,
            ScienceDiagramType.EQUATION_MORPH,
            ScienceDiagramType.VECTOR_FIELD -> Unit
        }

        // Caption tag at bottom of diagram card
        val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = 24f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        FrameLayoutEngine.fitTextSize(lbl, type.label.uppercase(), boxW - 32f * u, 22f * u, 13f * u)
        canvas.drawText(type.label.uppercase(), cx, top + boxH - 12f * u, lbl)
        canvas.restore()
    }

    /**
     * Renders a sleek 950ms full-screen "ACT I: WHAT" / "ACT II: IF" / "ACT III: WHY" bumper card.
     * Returns true if the bumper is currently covering the frame.
     */
    fun drawActBumperIfActive(
        canvas: Canvas,
        width: Int,
        height: Int,
        act: StoryAct,
        showActBumper: Boolean,
        elapsedMs: Long,
        headline: String,
        channelWatermark: String,
        unit: Float,
        accentHex: Int
    ): Boolean {
        if (!showActBumper || act == StoryAct.NONE || elapsedMs > 950L) return false
        val t = (elapsedMs / 950f).coerceIn(0f, 1f)
        val alpha = if (t > 0.78f) ((1f - (t - 0.78f) / 0.22f) * 255).toInt().coerceIn(0, 255) else 255

        val bg = Paint().apply { color = 0xFF0A0E17.toInt(); this.alpha = alpha }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)

        val romanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            this.alpha = alpha
            textSize = 36f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val actPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
            textSize = 112f * unit
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            this.alpha = alpha
            textSize = 32f * unit
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val cx = width / 2f
        val cy = height / 2f
        canvas.drawText("${channelWatermark.uppercase()} • ${act.roman}", cx, cy - 92f * unit, romanPaint)
        canvas.drawText(act.label, cx, cy + 20f * unit, actPaint)

        val barW = min(width * 0.55f, 440f * unit) * min(1f, t * 2.4f)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; this.alpha = alpha }
        canvas.drawRect(RectF(cx - barW / 2f, cy + 44f * unit, cx + barW / 2f, cy + 52f * unit), barPaint)
        canvas.drawText(headline.take(36), cx, cy + 104f * unit, subPaint)
        return true
    }
}
