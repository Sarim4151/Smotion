package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.25 100% Offline Animated Paper, Ink & 35mm Film Overlay Engine.
 * Draws crisp, zero-jitter procedural tactile overlays over any scene with zero external assets.
 */
object OfflineOverlayTextureEngine {

    enum class OverlayPack(val key: String, val label: String) {
        AUTO("AUTO", "Auto Pack"),
        NONE("NONE", "Clean (None)"),
        PAPER_GRAIN_VIGNETTE("PAPER_GRAIN_VIGNETTE", "Aged Parchment"),
        INK_BLEED_BORDER("INK_BLEED_BORDER", "Ink Deckle"),
        FILM_35MM_DUST("FILM_35MM_DUST", "35mm Cinema"),
        HALFTONE_PRESS("HALFTONE_PRESS", "Halftone Press"),
        ARCHIVAL_GRID_BLUEPRINT("ARCHIVAL_GRID_BLUEPRINT", "Blueprint Grid");

        companion object {
            fun fromKey(raw: String): OverlayPack =
                entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
        }
    }

    fun resolvePack(scene: SceneBeat, template: DynamicSceneTemplatesRenderer.SceneVisualTemplate): OverlayPack {
        val explicit = OverlayPack.fromKey(scene.style.offlineOverlayPack)
        if (explicit != OverlayPack.AUTO) return explicit
        return when (template) {
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.FILMSTRIP_CONTACT_SHEET,
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.ARCHED_FILM_GATE -> OverlayPack.FILM_35MM_DUST
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.DIAGONAL_BROADSHEET,
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.SPLIT_SCREEN_COMPARE -> OverlayPack.HALFTONE_PRESS
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.OCTAGON_ARCHIVE_BADGE,
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.ANIMATED_DATA_CHART -> OverlayPack.ARCHIVAL_GRID_BLUEPRINT
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.TORN_SCRAPBOOK_COLLAGE,
            DynamicSceneTemplatesRenderer.SceneVisualTemplate.DETECTIVE_PINBOARD_WEB -> OverlayPack.INK_BLEED_BORDER
            else -> OverlayPack.PAPER_GRAIN_VIGNETTE
        }
    }

    fun drawOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        template: DynamicSceneTemplatesRenderer.SceneVisualTemplate,
        elapsedMs: Long,
        unit: Float
    ) {
        if (!scene.style.showAtmosphere) return
        val pack = resolvePack(scene, template)
        if (pack == OverlayPack.NONE) return

        val w = width.toFloat()
        val h = height.toFloat()
        val tSec = elapsedMs / 1000f

        when (pack) {
            OverlayPack.PAPER_GRAIN_VIGNETTE -> drawPaperGrainVignette(canvas, w, h, theme, scene.id, tSec, unit)
            OverlayPack.INK_BLEED_BORDER -> drawInkBleedBorder(canvas, w, h, theme, scene.id, unit)
            OverlayPack.FILM_35MM_DUST -> drawFilm35mmDust(canvas, w, h, scene.id, tSec, unit)
            OverlayPack.HALFTONE_PRESS -> drawHalftonePress(canvas, w, h, theme, unit)
            OverlayPack.ARCHIVAL_GRID_BLUEPRINT -> drawArchivalBlueprint(canvas, w, h, theme, tSec, unit)
            else -> Unit
        }
    }

    private fun drawPaperGrainVignette(
        canvas: Canvas,
        w: Float,
        h: Float,
        theme: VoxTheme,
        seed: Int,
        tSec: Float,
        unit: Float
    ) {
        // Warm sepia/charcoal archival edge vignette
        val edgeColor = if (theme.isLight) Color.argb(58, 72, 48, 22) else Color.argb(95, 10, 8, 6)
        val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.5f, maxOf(w, h) * 0.76f,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, edgeColor),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, vigPaint)

        // Subtle paper fiber strokes (deterministic, zero flicker)
        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme.isLight) Color.argb(26, 90, 62, 34) else Color.argb(22, 232, 214, 180)
            strokeWidth = 1.1f * unit
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 26) {
            val fx = (((seed * 73 + i * 197) % 1000) / 1000f) * w
            val fy = (((seed * 41 + i * 313) % 1000) / 1000f) * h
            val ang = ((seed + i * 37) % 360) * (PI / 180.0)
            val len = (10f + (i % 5) * 4f) * unit
            canvas.drawLine(fx, fy, fx + (cos(ang) * len).toFloat(), fy + (sin(ang) * len).toFloat(), fiberPaint)
        }

        // Gentle archival fold crease line across center
        val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme.isLight) Color.argb(22, 65, 45, 25) else Color.argb(20, 255, 240, 210)
            strokeWidth = 1.4f * unit
            pathEffect = DashPathEffect(floatArrayOf(12f * unit, 6f * unit), (tSec * 2f) % 18f)
        }
        canvas.drawLine(w * 0.04f, h * 0.50f, w * 0.96f, h * 0.50f, creasePaint)
    }

    private fun drawInkBleedBorder(
        canvas: Canvas,
        w: Float,
        h: Float,
        theme: VoxTheme,
        seed: Int,
        unit: Float
    ) {
        val margin = 18f * unit
        val inkColor = if (theme.isLight) Color.argb(120, 28, 22, 18) else Color.argb(115, 226, 198, 138)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = inkColor
            strokeWidth = 2.0f * unit
            pathEffect = DashPathEffect(floatArrayOf(28f * unit, 6f * unit, 10f * unit, 5f * unit), (seed * 11f) % 40f)
        }
        canvas.drawRoundRect(
            RectF(margin, margin, w - margin, h - margin),
            12f * unit, 12f * unit, borderPaint
        )

        // Vintage corner brackets
        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(175, 194, 58, 42)
            strokeWidth = 3.2f * unit
            strokeCap = Paint.Cap.SQUARE
        }
        val cl = 26f * unit
        val m2 = margin + 8f * unit
        // Top-left
        canvas.drawLine(m2, m2, m2 + cl, m2, cornerPaint)
        canvas.drawLine(m2, m2, m2, m2 + cl, cornerPaint)
        // Top-right
        canvas.drawLine(w - m2, m2, w - m2 - cl, m2, cornerPaint)
        canvas.drawLine(w - m2, m2, w - m2, m2 + cl, cornerPaint)
        // Bottom-left
        canvas.drawLine(m2, h - m2, m2 + cl, h - m2, cornerPaint)
        canvas.drawLine(m2, h - m2, m2, h - m2 - cl, cornerPaint)
        // Bottom-right
        canvas.drawLine(w - m2, h - m2, w - m2 - cl, h - m2, cornerPaint)
        canvas.drawLine(w - m2, h - m2, w - m2, h - m2 - cl, cornerPaint)
    }

    private fun drawFilm35mmDust(
        canvas: Canvas,
        w: Float,
        h: Float,
        seed: Int,
        tSec: Float,
        unit: Float
    ) {
        // Gentle slow-drifting 35mm cinema dust motes & occasional soft vertical grain hair
        val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 245, 232, 200)
            style = Paint.Style.FILL
        }
        for (i in 0 until 18) {
            val baseX = ((seed * 53 + i * 163) % 1000) / 1000f
            val baseY = ((seed * 29 + i * 257) % 1000) / 1000f
            val dx = ((baseX + tSec * (0.008f + (i % 4) * 0.003f)) % 1.0f) * w
            val dy = ((baseY + sin(tSec * 0.6f + i) * 0.015f).toFloat().coerceIn(0f, 1f)) * h
            val r = (1.2f + (i % 3) * 0.9f) * unit
            canvas.drawCircle(dx, dy, r, dustPaint)
        }
        // Subtle cinema gate vertical registration hair
        val scratchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 248, 236, 208)
            strokeWidth = 1.0f * unit
        }
        val sx = (((seed * 97 + (tSec * 0.4f).toInt() * 31) % 860) / 1000f + 0.07f) * w
        canvas.drawLine(sx, h * 0.08f, sx + 2f * unit, h * 0.92f, scratchPaint)

        // Warm top & bottom subtle cinema gate edges
        val gatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 16, 12, 8)
            style = Paint.Style.STROKE
            strokeWidth = 6f * unit
        }
        canvas.drawRect(3f * unit, 3f * unit, w - 3f * unit, h - 3f * unit, gatePaint)
    }

    private fun drawHalftonePress(
        canvas: Canvas,
        w: Float,
        h: Float,
        theme: VoxTheme,
        unit: Float
    ) {
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme.isLight) Color.argb(30, 32, 26, 22) else Color.argb(34, 238, 212, 152)
            style = Paint.Style.FILL
        }
        val step = 18f * unit
        val edgeBand = minOf(w, h) * 0.14f
        var y = step * 0.5f
        var row = 0
        while (y < h) {
            var x = if (row % 2 == 0) step * 0.5f else step
            while (x < w) {
                val distEdge = minOf(x, w - x, y, h - y)
                if (distEdge < edgeBand) {
                    val factor = (1f - distEdge / edgeBand).coerceIn(0f, 1f)
                    val r = (1.0f + factor * 2.4f) * unit
                    canvas.drawCircle(x, y, r, dotPaint)
                }
                x += step
            }
            y += step
            row++
        }
    }

    private fun drawArchivalBlueprint(
        canvas: Canvas,
        w: Float,
        h: Float,
        theme: VoxTheme,
        tSec: Float,
        unit: Float
    ) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme.isLight) Color.argb(22, 24, 58, 96) else Color.argb(26, 126, 198, 245)
            strokeWidth = 1.0f * unit
        }
        val step = 52f * unit
        var x = step
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += step
        }
        var y = step
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += step
        }
        // Subtle technical crosshair in top-right corner
        val cx = w - 42f * unit
        val cy = 42f * unit
        val retPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(110, 212, 175, 92)
            strokeWidth = 1.6f * unit
        }
        val pulseR = (14f + sin(tSec * 2.0f).toFloat() * 1.6f) * unit
        canvas.drawCircle(cx, cy, pulseR, retPaint)
        canvas.drawLine(cx - 20f * unit, cy, cx + 20f * unit, cy, retPaint)
        canvas.drawLine(cx, cy - 20f * unit, cx, cy + 20f * unit, retPaint)
    }
}
