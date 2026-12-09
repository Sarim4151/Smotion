package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.3 Science, Research Paper & Investigative Documentary Visualizers:
 * Pure Android Canvas hardware-accelerated overlays:
 * 1. ACADEMIC_PAPER_HIGHLIGHT (2-column journal page + animated highlighter sweep + DOI/citation stamp)
 * 2. DATA_LINE_CHART (animated trend graph from World Bank or custom Label: Value rows)
 * 3. DATA_DONUT_CHART (animated percentage ring breakdown)
 * 4. SCALE_MAGNITUDE_RULER (orders-of-magnitude zoom ruler: 1 nm -> 1 AU)
 * 5. MAGNIFIER_LOUPE (gliding circular glass microscope/magnifying lens)
 * 6. VERDICT_STAMP_CARD (Hypothesis -> Evidence -> Animated CONFIRMED / DEBUNKED / PEER-REVIEWED stamp)
 * 7. SCIENTIST_BIO_DOSSIER (Vox / Lemmino subject lower-third dossier card)
 * 8. YEAR_SCRUBBER_RULER (fast-ticking century/year ruler locking onto target year)
 * 9. ANATOMY_CALLOUT_POINTERS (3 animated leader lines + pulsing target dots)
 * 10. CLAIM_VS_EVIDENCE_MATRIX (2-column Myth/Claim vs Peer-Reviewed Data board)
 * 11. ARCHIVAL_QUOTE_WAVEFORM (expert quote + live animated audio waveform bars)
 * Plus full-screen Lemmino / Johnny Harris Documentary Chapter Title Cards.
 */
object ScienceDocumentaryOverlaysRenderer {

    fun isScienceDocOverlay(overlay: VoxGraphicOverlay): Boolean = when (overlay) {
        VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT,
        VoxGraphicOverlay.DATA_LINE_CHART,
        VoxGraphicOverlay.DATA_DONUT_CHART,
        VoxGraphicOverlay.SCALE_MAGNITUDE_RULER,
        VoxGraphicOverlay.MAGNIFIER_LOUPE,
        VoxGraphicOverlay.VERDICT_STAMP_CARD,
        VoxGraphicOverlay.SCIENTIST_BIO_DOSSIER,
        VoxGraphicOverlay.YEAR_SCRUBBER_RULER,
        VoxGraphicOverlay.ANATOMY_CALLOUT_POINTERS,
        VoxGraphicOverlay.CLAIM_VS_EVIDENCE_MATRIX,
        VoxGraphicOverlay.ARCHIVAL_QUOTE_WAVEFORM -> true
        else -> false
    }

    /**
     * Full-screen minimalist Lemmino / Johnny Harris Chapter Title Card (first 1,100ms of beat).
     * Returns true if the chapter card took over the frame cleanly.
     */
    fun drawDocumentaryChapterCard(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        elapsedMs: Long,
        channelWatermark: String,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ): Boolean {
        val chTitle = scene.chapterTitle.trim()
        if (chTitle.isBlank() || elapsedMs > 1100L) return false

        val w = width.toFloat()
        val h = height.toFloat()
        val prog = (elapsedMs / 1100f).coerceIn(0f, 1f)
        val fade = when {
            prog < 0.18f -> prog / 0.18f
            prog > 0.82f -> (1f - prog) / 0.18f
            else -> 1f
        }.coerceIn(0f, 1f)

        canvas.drawColor(Color.rgb(12, 14, 19))

        // Subtle documentary grid
        val gridPaint = Paint().apply {
            color = Color.argb((24 * fade).toInt(), 255, 255, 255)
            strokeWidth = 1.5f * unit
        }
        val step = 72f * unit
        var gx = 0f
        while (gx < w) {
            canvas.drawLine(gx, 0f, gx, h, gridPaint)
            gx += step
        }

        // Accent horizontal rule expanding from center
        val lineW = w * 0.42f * (prog * 1.8f).coerceIn(0f, 1f)
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            alpha = (240 * fade).toInt()
            strokeWidth = 5f * unit
        }
        canvas.drawLine(w * 0.5f - lineW * 0.5f, h * 0.43f, w * 0.5f + lineW * 0.5f, h * 0.43f, rulePaint)

        val partPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            alpha = (235 * fade).toInt()
            textSize = (28f * unit).coerceIn(18f, 38f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("CHAPTER ${String.format("%02d", sceneIndex + 1)} • ${channelWatermark.uppercase()}", w * 0.5f, h * 0.39f, partPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((255 * fade).toInt(), 246, 244, 238)
            textSize = (58f * unit).coerceIn(30f, 74f)
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val safeTitle = FrameLayoutEngine.ellipsizeToFit(titlePaint, chTitle.uppercase(), w * 0.84f)
        canvas.drawText(safeTitle, w * 0.5f, h * 0.53f, titlePaint)

        if (scene.sourceCitation.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((190 * fade).toInt(), 200, 206, 218)
                textSize = (22f * unit).coerceIn(14f, 28f)
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(subPaint, scene.sourceCitation, w * 0.80f), w * 0.5f, h * 0.61f, subPaint)
        }
        return true
    }

    fun drawOverlay(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        overlay: VoxGraphicOverlay,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        when (overlay) {
            VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT -> drawAcademicPaperHighlight(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.DATA_LINE_CHART -> drawDataLineChart(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.DATA_DONUT_CHART -> drawDataDonutChart(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.SCALE_MAGNITUDE_RULER -> drawScaleMagnitudeRuler(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.MAGNIFIER_LOUPE -> drawMagnifierLoupe(canvas, bounds, progress, accentHex, unit)
            VoxGraphicOverlay.VERDICT_STAMP_CARD -> drawVerdictStampCard(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.SCIENTIST_BIO_DOSSIER -> drawScientistBioDossier(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.YEAR_SCRUBBER_RULER -> drawYearScrubberRuler(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.ANATOMY_CALLOUT_POINTERS -> drawAnatomyCalloutPointers(canvas, bounds, scene, elapsedMs, progress, accentHex, unit)
            VoxGraphicOverlay.CLAIM_VS_EVIDENCE_MATRIX -> drawClaimVsEvidenceMatrix(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.ARCHIVAL_QUOTE_WAVEFORM -> drawArchivalQuoteWaveform(canvas, bounds, scene, elapsedMs, progress, accentHex, unit)
            else -> Unit
        }
    }

    private fun parseDataSeries(spec: String, fallbackHeadline: String): List<Pair<String, Float>> {
        val parsed = spec.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val sep = when {
                    line.contains(":") -> ":"
                    line.contains(",") -> ","
                    line.contains("=") -> "="
                    else -> null
                } ?: return@mapNotNull null
                val parts = line.split(sep, limit = 2)
                val label = parts[0].trim()
                val num = Regex("-?[0-9]+(?:\\.[0-9]+)?").find(parts[1])?.value?.toFloatOrNull()
                if (label.isNotBlank() && num != null) label to num else null
            }
        if (parsed.size >= 2) return parsed.take(8)
        return listOf(
            "2000" to 18f,
            "2005" to 27f,
            "2010" to 42f,
            "2015" to 61f,
            "2020" to 79f,
            "2026" to 96f
        )
    }

    private fun drawCardBackdrop(canvas: Canvas, bounds: RectF, fill: Int, stroke: Int, unit: Float) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(85, 0, 0, 0) }
        canvas.drawRoundRect(
            RectF(bounds.left + 8f * unit, bounds.top + 10f * unit, bounds.right + 8f * unit, bounds.bottom + 10f * unit),
            14f * unit, 14f * unit, shadow
        )
        canvas.drawRoundRect(bounds, 14f * unit, 14f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        canvas.drawRoundRect(bounds, 14f * unit, 14f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * unit
        })
    }

    private fun drawAcademicPaperHighlight(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(250, 247, 238), Color.rgb(34, 34, 40), unit)
        val pad = 20f * unit
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 28, 28)
            textSize = (18f * unit).coerceIn(12f, 24f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val cite = scene.sourceCitation.ifBlank { "PEER-REVIEWED RESEARCH PAPER" }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(headerPaint, cite.uppercase(), bounds.width() - pad * 2f), bounds.left + pad, bounds.top + pad + 18f * unit, headerPaint)

        // Divider rule
        canvas.drawLine(bounds.left + pad, bounds.top + pad + 28f * unit, bounds.right - pad, bounds.top + pad + 28f * unit, Paint().apply {
            color = Color.rgb(40, 40, 46)
            strokeWidth = 2.5f * unit
        })

        // Paper title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 18, 22)
            textSize = (24f * unit).coerceIn(15f, 30f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val paperTitle = scene.headline.ifBlank { "Empirical Findings & Analysis" }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(titlePaint, paperTitle, bounds.width() - pad * 2f), bounds.left + pad, bounds.top + pad + 60f * unit, titlePaint)

        // Two-column simulated journal lines
        val fauxLinePaint = Paint().apply {
            color = Color.argb(55, 40, 42, 50)
            strokeWidth = 6f * unit
            strokeCap = Paint.Cap.ROUND
        }
        val colMid = bounds.centerX()
        var ly = bounds.top + pad + 82f * unit
        val highlightY = bounds.top + bounds.height() * 0.56f
        for (row in 0 until 4) {
            if (ly < highlightY - 20f * unit) {
                canvas.drawLine(bounds.left + pad, ly, colMid - 12f * unit, ly, fauxLinePaint)
                canvas.drawLine(colMid + 12f * unit, ly, bounds.right - pad, ly, fauxLinePaint)
            }
            ly += 18f * unit
        }

        // Animated yellow highlighter sweep over key quote
        val sweep = (progress * 2.2f).coerceIn(0f, 1f)
        val hlRect = RectF(
            bounds.left + pad,
            highlightY - 26f * unit,
            bounds.left + pad + (bounds.width() - pad * 2f) * sweep,
            highlightY + 26f * unit
        )
        canvas.drawRoundRect(hlRect, 6f * unit, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 255, 224, 58)
        })

        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 16, 20)
            textSize = (22f * unit).coerceIn(14f, 28f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val keyFinding = scene.graphicCalloutText.ifBlank { scene.line }
        canvas.drawText(
            FrameLayoutEngine.ellipsizeToFit(quotePaint, "“$keyFinding”", bounds.width() - pad * 2.4f),
            bounds.left + pad + 6f * unit,
            highlightY + 8f * unit,
            quotePaint
        )

        // Bottom badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
        }
        val bRect = RectF(bounds.right - 190f * unit, bounds.bottom - 42f * unit, bounds.right - pad, bounds.bottom - 14f * unit)
        canvas.drawRoundRect(bRect, 6f * unit, 6f * unit, badgePaint)
        canvas.drawText(
            "VERIFIED STUDY",
            bRect.centerX(),
            bRect.centerY() + 6f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = (15f * unit).coerceIn(11f, 20f)
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
        )
    }

    private fun drawDataLineChart(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(18, 22, 31), accentHex, unit)
        val series = parseDataSeries(scene.chartDataSpec, scene.headline)
        val padL = 54f * unit
        val padR = 26f * unit
        val padT = 48f * unit
        val padB = 46f * unit

        val chartRect = RectF(bounds.left + padL, bounds.top + padT, bounds.right - padR, bounds.bottom - padB)

        // Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (22f * unit).coerceIn(14f, 28f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val title = scene.graphicCalloutText.ifBlank { scene.headline.ifBlank { "Data Trend" } }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(titlePaint, title, bounds.width() - 40f * unit), bounds.left + 20f * unit, bounds.top + 30f * unit, titlePaint)

        val maxVal = (series.maxOf { it.second } * 1.12f).coerceAtLeast(1f)
        val minVal = min(0f, series.minOf { it.second })
        val span = (maxVal - minVal).coerceAtLeast(1f)

        // Horizontal grid lines
        val gridP = Paint().apply { color = Color.argb(45, 255, 255, 255); strokeWidth = 1.5f * unit }
        for (g in 0..3) {
            val gy = chartRect.bottom - chartRect.height() * (g / 3f)
            canvas.drawLine(chartRect.left, gy, chartRect.right, gy, gridP)
        }

        val pts = series.mapIndexed { idx, (_, v) ->
            val x = chartRect.left + chartRect.width() * (idx.toFloat() / max(1, series.size - 1).toFloat())
            val y = chartRect.bottom - chartRect.height() * ((v - minVal) / span)
            x to y
        }

        val revealCount = (progress * (pts.size - 1) * 1.35f).coerceIn(0.05f, (pts.size - 1).toFloat())
        val linePath = Path()
        linePath.moveTo(pts[0].first, pts[0].second)
        var lastX = pts[0].first
        var lastY = pts[0].second
        for (i in 1 until pts.size) {
            if (i <= revealCount) {
                linePath.lineTo(pts[i].first, pts[i].second)
                lastX = pts[i].first
                lastY = pts[i].second
            } else if (i - 1 < revealCount) {
                val frac = revealCount - (i - 1)
                lastX = pts[i - 1].first + (pts[i].first - pts[i - 1].first) * frac
                lastY = pts[i - 1].second + (pts[i].second - pts[i - 1].second) * frac
                linePath.lineTo(lastX, lastY)
                break
            }
        }

        canvas.drawPath(linePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            style = Paint.Style.STROKE
            strokeWidth = 6f * unit
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        })

        // Glowing lead dot
        canvas.drawCircle(lastX, lastY, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex; alpha = 95
        })
        canvas.drawCircle(lastX, lastY, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // X-axis labels
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 220, 226, 236)
            textSize = (16f * unit).coerceIn(11f, 21f)
            textAlign = Paint.Align.CENTER
        }
        val step = max(1, series.size / 4)
        series.forEachIndexed { idx, (lbl, _) ->
            if (idx % step == 0 || idx == series.lastIndex) {
                canvas.drawText(lbl.take(8), pts[idx].first, bounds.bottom - 14f * unit, lblP)
            }
        }
    }

    private fun drawDataDonutChart(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(20, 24, 34), accentHex, unit)
        val series = parseDataSeries(scene.chartDataSpec, scene.headline).take(4)
        val total = series.sumOf { it.second.toDouble().coerceAtLeast(0.0) }.toFloat().coerceAtLeast(1f)
        val palette = intArrayOf(accentHex, Color.rgb(66, 198, 255), Color.rgb(255, 107, 107), Color.rgb(120, 230, 150))

        val r = min(bounds.height() * 0.34f, bounds.width() * 0.22f)
        val cx = bounds.left + r + 32f * unit
        val cy = bounds.centerY()
        val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
        val sweepScale = (progress * 1.6f).coerceIn(0.05f, 1f)

        var startDeg = -90f
        series.forEachIndexed { i, (label, v) ->
            val deg = (v.coerceAtLeast(0f) / total) * 360f * sweepScale
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette[i % palette.size]
                style = Paint.Style.STROKE
                strokeWidth = r * 0.38f
            }
            canvas.drawArc(arcRect, startDeg, deg, false, p)
            startDeg += deg

            // Legend row on right
            val lx = cx + r + 28f * unit
            val ly = bounds.top + 52f * unit + i * 38f * unit
            if (ly < bounds.bottom - 14f * unit) {
                canvas.drawCircle(lx, ly - 6f * unit, 7f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[i % palette.size] })
                val pct = ((v / total) * 100f).toInt()
                canvas.drawText(
                    "${label.take(14)}: $pct%",
                    lx + 16f * unit,
                    ly,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = (19f * unit).coerceIn(13f, 25f)
                        typeface = Typeface.DEFAULT_BOLD
                    }
                )
            }
        }
    }

    private fun drawScaleMagnitudeRuler(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(16, 20, 28), accentHex, unit)
        val tiers = listOf("1 nm", "1 µm", "1 mm", "1 m", "1 km", "1 AU")
        val y = bounds.centerY() + 10f * unit
        val left = bounds.left + 32f * unit
        val right = bounds.right - 32f * unit

        canvas.drawText(
            "ORDERS OF MAGNITUDE SCALE",
            bounds.left + 24f * unit,
            bounds.top + 32f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentHex
                textSize = (18f * unit).coerceIn(12f, 24f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )

        canvas.drawLine(left, y, right, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 255, 255, 255)
            strokeWidth = 4f * unit
        })

        val activeX = left + (right - left) * progress.coerceIn(0f, 1f)
        canvas.drawLine(left, y, activeX, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            strokeWidth = 7f * unit
        })

        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (17f * unit).coerceIn(12f, 22f)
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        tiers.forEachIndexed { idx, t ->
            val tx = left + (right - left) * (idx.toFloat() / (tiers.size - 1))
            canvas.drawLine(tx, y - 14f * unit, tx, y + 14f * unit, Paint().apply { color = Color.WHITE; strokeWidth = 3f * unit })
            canvas.drawText(t, tx, y + 36f * unit, lblP)
        }
        canvas.drawCircle(activeX, y, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 72, 72) })
    }

    private fun drawMagnifierLoupe(
        canvas: Canvas,
        bounds: RectF,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        val r = min(bounds.width(), bounds.height()) * 0.28f
        val cx = bounds.left + bounds.width() * (0.28f + 0.44f * progress)
        val cy = bounds.centerY() + sin(progress * PI * 2.0).toFloat() * bounds.height() * 0.12f

        // Glass tint
        val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.3f, cy - r * 0.3f, r,
                intArrayOf(Color.argb(85, 255, 255, 255), Color.argb(30, 110, 210, 255), Color.argb(110, 12, 18, 28)),
                floatArrayOf(0f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, glass)
        // Crosshair
        val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 255, 214, 68)
            strokeWidth = 2f * unit
        }
        canvas.drawLine(cx - r * 0.6f, cy, cx + r * 0.6f, cy, cross)
        canvas.drawLine(cx, cy - r * 0.6f, cx, cy + r * 0.6f, cross)
        // Rim & handle
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            style = Paint.Style.STROKE
            strokeWidth = 7f * unit
        })
        val hx1 = cx + r * 0.72f
        val hy1 = cy + r * 0.72f
        canvas.drawLine(hx1, hy1, hx1 + r * 0.55f, hy1 + r * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 34, 40)
            strokeWidth = 14f * unit
            strokeCap = Paint.Cap.ROUND
        })
    }

    private fun drawVerdictStampCard(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(246, 240, 224), Color.rgb(30, 30, 36), unit)
        val pad = 22f * unit
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 22, 28)
            textSize = (24f * unit).coerceIn(15f, 30f)
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("HYPOTHESIS → EVIDENCE → VERDICT", bounds.left + pad, bounds.top + pad + 20f * unit, titleP)

        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 55, 64)
            textSize = (20f * unit).coerceIn(13f, 26f)
        }
        val claim = scene.graphicCalloutText.ifBlank { scene.headline }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, claim, bounds.width() - pad * 2f), bounds.left + pad, bounds.top + pad + 54f * unit, bodyP)

        // Auto-pick verdict text
        val lower = "${scene.graphicCalloutText} ${scene.line} ${scene.headline}".lowercase()
        val (stampText, stampColor) = when {
            lower.contains("debunk") || lower.contains("myth") || lower.contains("false") -> "DEBUNKED" to Color.rgb(208, 36, 36)
            lower.contains("secret") || lower.contains("cia") || lower.contains("classified") -> "DECLASSIFIED" to Color.rgb(198, 42, 42)
            lower.contains("paper") || lower.contains("study") || lower.contains("peer") -> "PEER-REVIEWED" to Color.rgb(24, 134, 72)
            else -> "CONFIRMED" to Color.rgb(24, 134, 72)
        }

        // Animated slam scale on progress 0.25..0.55
        if (progress >= 0.2f) {
            val slam = ((progress - 0.2f) / 0.25f).coerceIn(0f, 1f)
            val scale = 2.1f - 1.1f * slam
            canvas.save()
            canvas.translate(bounds.centerX(), bounds.bottom - 52f * unit)
            canvas.rotate(-8f)
            canvas.scale(scale, scale)
            val sRect = RectF(-150f * unit, -28f * unit, 150f * unit, 28f * unit)
            canvas.drawRoundRect(sRect, 8f * unit, 8f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stampColor
                style = Paint.Style.STROKE
                strokeWidth = 6f * unit
                alpha = (235 * slam).toInt()
            })
            canvas.drawText(
                stampText,
                0f,
                10f * unit,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = stampColor
                    alpha = (235 * slam).toInt()
                    textSize = (28f * unit).coerceIn(18f, 36f)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            canvas.restore()
        }
    }

    private fun drawScientistBioDossier(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        val slide = (progress * 3.5f).coerceIn(0f, 1f)
        val dx = (1f - slide) * -60f * unit
        val rect = RectF(bounds.left + dx, bounds.top + bounds.height() * 0.22f, bounds.right + dx, bounds.bottom - 8f * unit)
        drawCardBackdrop(canvas, rect, Color.rgb(18, 22, 30), accentHex, unit)

        // Left accent ribbon
        canvas.drawRect(rect.left, rect.top, rect.left + 12f * unit, rect.bottom, Paint().apply { color = accentHex })

        val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (28f * unit).coerceIn(17f, 36f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val credP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = (20f * unit).coerceIn(13f, 25f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bioP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(214, 220, 232)
            textSize = (18f * unit).coerceIn(12f, 23f)
        }
        val name = scene.headline.ifBlank { "Subject Dossier" }
        val cred = scene.graphicCalloutText.ifBlank { "Researcher / Historical Figure" }
        val sum = scene.line

        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(nameP, name, rect.width() - 40f * unit), rect.left + 26f * unit, rect.top + 38f * unit, nameP)
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(credP, cred, rect.width() - 40f * unit), rect.left + 26f * unit, rect.top + 66f * unit, credP)
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bioP, sum, rect.width() - 40f * unit), rect.left + 26f * unit, rect.top + 96f * unit, bioP)
    }

    private fun drawYearScrubberRuler(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(16, 18, 24), Color.rgb(80, 88, 102), unit)
        val yearMatch = Regex("(1[0-9]{3}|20[0-2][0-9])").find("${scene.graphicCalloutText} ${scene.headline} ${scene.line}")
        val targetYear = yearMatch?.value?.toIntOrNull() ?: 2026
        val startYear = (targetYear - 120).coerceAtLeast(1500)
        val ease = (1f - (1f - progress) * (1f - progress)).coerceIn(0f, 1f)
        val currentYear = (startYear + (targetYear - startYear) * ease).toInt()

        val bigYr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = (48f * unit).coerceIn(28f, 62f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(currentYear.toString(), bounds.centerX(), bounds.top + 58f * unit, bigYr)

        // Scrolling ruler ticks
        val ry = bounds.bottom - 36f * unit
        val tickP = Paint().apply { color = Color.argb(175, 240, 240, 245); strokeWidth = 2.5f * unit }
        val span = bounds.width() - 48f * unit
        for (i in 0..24) {
            val tx = bounds.left + 24f * unit + span * (i / 24f)
            val th = if (i % 4 == 0) 22f * unit else 11f * unit
            canvas.drawLine(tx, ry - th, tx, ry, tickP)
        }
        // Center red lock needle
        canvas.drawLine(bounds.centerX(), ry - 30f * unit, bounds.centerX(), ry + 8f * unit, Paint().apply {
            color = Color.rgb(235, 52, 52)
            strokeWidth = 5f * unit
        })
    }

    private fun drawAnatomyCalloutPointers(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        val rawLabels = scene.graphicCalloutText.split("|", ",", ";").map { it.trim() }.filter { it.isNotBlank() }
        val labels = listOf(
            rawLabels.getOrElse(0) { "Primary Mechanism" },
            rawLabels.getOrElse(1) { "Measured Effect" },
            rawLabels.getOrElse(2) { "Key Anomaly" }
        )
        val pulse = 1f + sin(elapsedMs * 0.008).toFloat() * 0.25f
        val reveal = (progress * 1.8f).coerceIn(0f, 1f)

        val targets = listOf(
            Triple(bounds.left + bounds.width() * 0.28f, bounds.top + bounds.height() * 0.30f, labels[0]),
            Triple(bounds.left + bounds.width() * 0.68f, bounds.top + bounds.height() * 0.45f, labels[1]),
            Triple(bounds.left + bounds.width() * 0.42f, bounds.top + bounds.height() * 0.72f, labels[2])
        )
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            strokeWidth = 3.5f * unit
            pathEffect = DashPathEffect(floatArrayOf(10f * unit, 6f * unit), 0f)
        }
        val boxP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 16, 18, 24) }
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (18f * unit).coerceIn(12f, 24f)
            typeface = Typeface.DEFAULT_BOLD
        }
        targets.forEachIndexed { idx, (tx, ty, lbl) ->
            if (reveal >= idx * 0.28f) {
                canvas.drawCircle(tx, ty, 11f * unit * pulse, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; alpha = 100 })
                canvas.drawCircle(tx, ty, 5.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                val bx = if (tx < bounds.centerX()) tx + 42f * unit else tx - 172f * unit
                val by = ty - 26f * unit
                canvas.drawLine(tx, ty, bx + 12f * unit, by + 16f * unit, lineP)
                val rect = RectF(bx, by, bx + 150f * unit, by + 32f * unit)
                canvas.drawRoundRect(rect, 6f * unit, 6f * unit, boxP)
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(txtP, lbl, rect.width() - 16f * unit), rect.left + 8f * unit, rect.centerY() + 6f * unit, txtP)
            }
        }
    }

    private fun drawClaimVsEvidenceMatrix(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(18, 21, 29), accentHex, unit)
        val mid = bounds.centerX()
        canvas.drawLine(mid, bounds.top + 14f * unit, mid, bounds.bottom - 14f * unit, Paint().apply {
            color = Color.argb(100, 255, 255, 255); strokeWidth = 2.5f * unit
        })
        val parts = scene.graphicCalloutText.split("vs", "|", ignoreCase = true).map { it.trim() }
        val leftTxt = parts.getOrElse(0) { "Common Assumption" }
        val rightTxt = parts.getOrElse(1) { scene.headline.ifBlank { "Peer-Reviewed Evidence" } }

        val hdrLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 96, 96)
            textSize = (20f * unit).coerceIn(13f, 26f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val hdrRight = Paint(hdrLeft).apply { color = Color.rgb(86, 232, 148) }
        canvas.drawText("✗ CLAIM / MYTH", (bounds.left + mid) * 0.5f, bounds.top + 38f * unit, hdrLeft)
        canvas.drawText("✓ EVIDENCE", (mid + bounds.right) * 0.5f, bounds.top + 38f * unit, hdrRight)

        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (19f * unit).coerceIn(12f, 25f)
            textAlign = Paint.Align.CENTER
        }
        val colW = bounds.width() * 0.44f
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, leftTxt, colW), (bounds.left + mid) * 0.5f, bounds.centerY() + 14f * unit, bodyP)
        if (progress > 0.25f) {
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, rightTxt, colW), (mid + bounds.right) * 0.5f, bounds.centerY() + 14f * unit, bodyP)
        }
    }

    private fun drawArchivalQuoteWaveform(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        drawCardBackdrop(canvas, bounds, Color.rgb(22, 20, 26), accentHex, unit)
        val pad = 22f * unit
        val qPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 244, 234)
            textSize = (23f * unit).coerceIn(14f, 30f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val quote = scene.graphicCalloutText.ifBlank { scene.line }
        canvas.drawText(
            FrameLayoutEngine.ellipsizeToFit(qPaint, "“$quote”", bounds.width() - pad * 2f),
            bounds.left + pad,
            bounds.top + 46f * unit,
            qPaint
        )

        // Live animated archival audio waveform bars
        val barCount = 28
        val barAreaW = bounds.width() - pad * 2f
        val barW = (barAreaW / barCount) * 0.62f
        val baseY = bounds.bottom - 42f * unit
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex }
        val t = elapsedMs / 160f
        for (i in 0 until barCount) {
            val hFrac = (0.25f + 0.75f * kotlin.math.abs(sin(t + i * 0.55f).toFloat()))
            val bh = (12f + 34f * hFrac) * unit
            val bx = bounds.left + pad + i * (barAreaW / barCount)
            canvas.drawRoundRect(RectF(bx, baseY - bh, bx + barW, baseY), 3f * unit, 3f * unit, barPaint)
        }

        val attr = scene.sourceCitation.ifBlank { "ARCHIVAL TRANSCRIPT" }
        canvas.drawText(
            FrameLayoutEngine.ellipsizeToFit(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(195, 220, 220, 228)
                    textSize = (16f * unit).coerceIn(11f, 21f)
                    typeface = Typeface.MONOSPACE
                },
                "— $attr",
                bounds.width() - pad * 2f
            ),
            bounds.left + pad,
            bounds.bottom - 14f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(195, 220, 220, 228)
                textSize = (16f * unit).coerceIn(11f, 21f)
                typeface = Typeface.MONOSPACE
            }
        )
    }
}
