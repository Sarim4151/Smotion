package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import com.sarim.smotion.model.CustomAnnotationOverlay
import kotlin.math.atan2
import kotlin.math.hypot
import android.graphics.PathMeasure
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.CustomTextOverlay
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.20 Dynamic Multi-Shape Documentary Template Engine.
 * Eliminates repetitive plain-rectangle layouts by rotating 8 visually rich, non-rectangular
 * documentary motion-graphics templates across scenes — each with its own silhouette mask,
 * tactile framing elements, animated accents, and smooth zero-jitter motion.
 */
object DynamicSceneTemplatesRenderer {

    enum class SceneVisualTemplate {
        ARCHED_FILM_GATE,        // 0: Vintage arched cinema gate with brass corners & film ticks
        CIRCULAR_LENS_SPOTLIGHT, // 1: Circular brass spyglass/porthole medallion + rotating compass ticks
        TORN_SCRAPBOOK_COLLAGE,  // 2: Irregular hand-torn paper mask + masking tape + crimson wax seal
        DIAGONAL_BROADSHEET,     // 3: Angled archival newspaper column backdrop + overlapping hero card
        DETECTIVE_PINBOARD_WEB,  // 4: Red push-pins + animated red detective yarn strings + index tag
        OCTAGON_ARCHIVE_BADGE,   // 5: Chamfered geometric octagon/hex frame + technical reticles
        FILMSTRIP_CONTACT_SHEET, // 6: 35mm cinema filmstrip with sprocket perforations & light leak
        FOLDED_MAP_FOLIO,        // 7: Creased tri-fold archival folio + rotating compass rose
        MAP_ROUTE_JOURNEY,       // 8: Animated dotted red documentary map route + pulsing origin/dest pins
        HISTORICAL_TIMELINE,     // 9: Animated brass & ink horizontal year timeline synced to narration
        SPLIT_SCREEN_COMPARE,    // 10: Archival split-screen side-by-side comparison + brass divider & VS badge
        TRIPTYCH_THREE_PANELS,   // 11: 3-panel staggered documentary collage (ideal for 3 theories / comparisons)
        CINEMA_INTRO_TITLE,      // 12: Dramatic channel intro / chapter divider card with expanding brass rules
        YOUTUBE_OUTRO_ENDSCREEN, // 13: YouTube end-screen with 2 animated video frames + pulsing Subscribe seal
        ANIMATED_DATA_CHART      // 14: Live animated archival bar chart & counter card from user numbers
    }

    fun templateForScene(sceneIndex: Int, scene: SceneBeat): SceneVisualTemplate {
        val manual = scene.style.visualTemplate
        if (manual.isNotBlank() && !manual.equals("AUTO", ignoreCase = true)) {
            SceneVisualTemplate.entries.firstOrNull { it.name.equals(manual, ignoreCase = true) }?.let { return it }
        }
        val text = "${scene.headline} ${scene.line}".lowercase()
        val base = when {
            sceneIndex == 0 -> SceneVisualTemplate.ARCHED_FILM_GATE
            text.contains("clue") || text.contains("secret") || text.contains("look") || text.contains("hidden") ->
                SceneVisualTemplate.CIRCULAR_LENS_SPOTLIGHT
            text.contains("war") || text.contains("battle") || text.contains("news") || text.contains("headline") ->
                SceneVisualTemplate.DIAGONAL_BROADSHEET
            text.contains("theor") || text.contains("evidence") || text.contains("mystery") || text.contains("suspect") ->
                SceneVisualTemplate.DETECTIVE_PINBOARD_WEB
            text.contains("three theories") || text.contains("3 theories") || text.contains("theories") ->
                SceneVisualTemplate.TRIPTYCH_THREE_PANELS
            text.contains("versus") || text.contains(" vs ") || text.contains("compare") ->
                SceneVisualTemplate.SPLIT_SCREEN_COMPARE
            text.contains("route") || text.contains("voyage") || text.contains("sailed") || text.contains("journey") ->
                SceneVisualTemplate.MAP_ROUTE_JOURNEY
            text.contains("timeline") || text.contains("years later") || text.contains("decade") ->
                SceneVisualTemplate.HISTORICAL_TIMELINE
            text.contains("ship") || text.contains("sail") || text.contains("island") || text.contains("map") ->
                SceneVisualTemplate.FOLDED_MAP_FOLIO
            else -> SceneVisualTemplate.entries[sceneIndex % SceneVisualTemplate.entries.size]
        }
        // Prevent consecutive scenes from ever using the exact same template
        val prevIdx = if (sceneIndex > 0) (sceneIndex - 1) % SceneVisualTemplate.entries.size else -1
        return if (sceneIndex > 0 && base.ordinal == prevIdx) {
            SceneVisualTemplate.entries[(base.ordinal + 1) % SceneVisualTemplate.entries.size]
        } else {
            base
        }
    }

    private fun easeOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val inv = 1f - c
        return 1f - inv * inv * inv
    }

    /**
     * Rich ambient documentary atmosphere drawn behind the hero & overlays so no frame ever feels empty:
     * - Giant ultra-faint drifting editorial watermark typography
     * - Subtle ruler / archival measurement ticks along frame edges
     * - Soft drifting atmospheric dust motes
     * - Template-specific architectural backdrop accents (newspaper rules, pinboard grid, compass rose)
     */
    fun drawSceneAtmosphere(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        sceneIndex: Int,
        template: SceneVisualTemplate,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        if (!scene.style.showAtmosphere) return
        val w = width.toFloat()
        val h = height.toFloat()
        val timeSec = elapsedMs / 1000.0

        // 1. Giant slow-drifting editorial watermark keyword (editable via scene.style.watermarkText; "NONE" hides it)
        val customWm = scene.style.watermarkText.trim()
        if (!customWm.equals("NONE", ignoreCase = true)) {
            val watermarkWord = if (customWm.isNotBlank()) {
                customWm.uppercase()
            } else {
                scene.headline
                    .split(Regex("\\s+"))
                    .filter { it.length >= 4 }
                    .maxByOrNull { it.length }
                    ?.uppercase()
                    ?: "ARCHIVE"
            }
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(16, 255, 248, 232)
                textSize = min(w, h) * 0.28f
                typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                    ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val driftX = (progress - 0.5f) * 90f * unit * (if (sceneIndex % 2 == 0) 1f else -1f)
            canvas.save()
            canvas.rotate(if (sceneIndex % 2 == 0) -4f else 4f, w * 0.5f, h * 0.52f)
            canvas.drawText(watermarkWord, w * 0.5f + driftX, h * 0.62f, wmPaint)
            canvas.restore()
        }

        // 2. Template-specific rich backdrop elements
        when (template) {
            SceneVisualTemplate.DIAGONAL_BROADSHEET -> {
                val colPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 245, 236, 214) }
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(46, 212, 185, 130)
                    strokeWidth = 1.6f * unit
                }
                canvas.save()
                canvas.rotate(-5f, w * 0.5f, h * 0.5f)
                canvas.drawRect(w * 0.04f, h * 0.14f, w * 0.96f, h * 0.86f, colPaint)
                for (i in 0..8) {
                    val ly = h * (0.20f + i * 0.075f)
                    canvas.drawLine(w * 0.08f, ly, w * 0.92f, ly, rulePaint)
                }
                canvas.restore()
            }
            SceneVisualTemplate.DETECTIVE_PINBOARD_WEB -> {
                // Subtle drafting grid + animated red yarn line stretching across the stage
                val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(22, 230, 200, 140)
                    strokeWidth = 1f * unit
                }
                val step = 64f * unit
                var gx = step
                while (gx < w) { canvas.drawLine(gx, 0f, gx, h, gridP); gx += step }
                var gy = step
                while (gy < h) { canvas.drawLine(0f, gy, w, gy, gridP); gy += step }

                val stringT = easeOutCubic((elapsedMs / 850f).coerceIn(0f, 1f))
                val yarnP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(185, 198, 42, 42)
                    strokeWidth = 3.2f * unit
                    style = Paint.Style.STROKE
                }
                val startX = w * 0.16f
                val startY = h * 0.28f
                val endX = startX + (w * 0.68f) * stringT
                val endY = startY + (h * 0.34f) * stringT
                val yarnPath = Path().apply {
                    moveTo(startX, startY)
                    quadTo((startX + endX) * 0.5f, (startY + endY) * 0.5f + 42f * unit, endX, endY)
                }
                canvas.drawPath(yarnPath, yarnP)
                // Red push-pin at anchor
                drawPushPin(canvas, startX, startY, unit)
            }
            SceneVisualTemplate.FOLDED_MAP_FOLIO -> {
                // Rotating vintage compass rose in bottom-right corner
                drawCompassRose(canvas, w * 0.89f, h * 0.74f, 62f * unit, (timeSec * 8.0).toFloat(), theme.accentHex, unit)
            }
            SceneVisualTemplate.OCTAGON_ARCHIVE_BADGE -> {
                // Technical measurement ruler ticks along left & right edges
                val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 226, 179, 75)
                    strokeWidth = 1.6f * unit
                }
                for (i in 0..16) {
                    val ty = h * 0.14f + i * (h * 0.045f)
                    val len = if (i % 4 == 0) 20f * unit else 10f * unit
                    canvas.drawLine(14f * unit, ty, 14f * unit + len, ty, tickP)
                    canvas.drawLine(w - 14f * unit, ty, w - 14f * unit - len, ty, tickP)
                }
            }
            SceneVisualTemplate.MAP_ROUTE_JOURNEY -> {
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(26, 224, 198, 148)
                    strokeWidth = 1.2f * unit
                }
                val step = 64f * unit
                var gx = step
                while (gx < w) { canvas.drawLine(gx, 0f, gx, h, gridPaint); gx += step }
                var gy = step
                while (gy < h) { canvas.drawLine(0f, gy, w, gy, gridPaint); gy += step }

                val spec = scene.style.mapRouteSpec.trim()
                val parts = when {
                    spec.contains("->") -> spec.split("->")
                    spec.contains(" to ", ignoreCase = true) -> spec.split(Regex("(?i) to "))
                    else -> listOf("ORIGIN", "DESTINATION")
                }.map { it.trim().uppercase() }.filter { it.isNotEmpty() }
                val originLabel = parts.getOrElse(0) { "ORIGIN" }.take(20)
                val destLabel = parts.getOrElse(1) { "DESTINATION" }.take(20)

                val p0x = w * 0.14f
                val p0y = h * 0.72f
                val p1x = w * 0.86f
                val p1y = h * 0.28f
                val ctrlX = w * 0.48f
                val ctrlY = h * 0.18f

                val routePath = Path().apply {
                    moveTo(p0x, p0y)
                    quadTo(ctrlX, ctrlY, p1x, p1y)
                }
                val pm = PathMeasure(routePath, false)
                val drawnPath = Path()
                val routeProg = easeOutCubic((progress * 1.15f).coerceIn(0f, 1f))
                pm.getSegment(0f, pm.length * routeProg, drawnPath, true)

                val dashRoute = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 5.5f * unit
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(225, 198, 40, 40)
                    pathEffect = DashPathEffect(floatArrayOf(14f * unit, 10f * unit), 0f)
                }
                canvas.drawPath(drawnPath, dashRoute)

                val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(206, 42, 42) }
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.4f * unit
                    color = Color.argb(180, 245, 224, 178)
                }
                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(248, 240, 220)
                    textSize = 20f * unit
                    typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawCircle(p0x, p0y, 11f * unit, pinPaint)
                canvas.drawCircle(p0x, p0y, (16f + sin(timeSec * 3.0).toFloat() * 3f) * unit, ringPaint)
                canvas.drawText(originLabel, p0x, p0y + 34f * unit, lblPaint)
                if (routeProg > 0.72f) {
                    val destAlpha = (((routeProg - 0.72f) / 0.28f).coerceIn(0f, 1f) * 255).toInt()
                    pinPaint.alpha = destAlpha
                    lblPaint.alpha = destAlpha
                    canvas.drawCircle(p1x, p1y, 12f * unit, pinPaint)
                    canvas.drawCircle(p1x, p1y, (18f + sin(timeSec * 3.5).toFloat() * 3.5f) * unit, ringPaint)
                    canvas.drawText(destLabel, p1x, p1y - 22f * unit, lblPaint)
                }
            }
            SceneVisualTemplate.HISTORICAL_TIMELINE -> {
                val rawSpec = scene.style.timelineSpec.trim().ifBlank {
                    "1587: FOUNDED | 1590: VANISHED | TODAY: MYSTERY"
                }
                val entries = rawSpec.split("|").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
                val barY = h * 0.79f
                val leftX = w * 0.10f
                val rightX = w * 0.90f
                val railPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(110, 220, 194, 138)
                    strokeWidth = 3.5f * unit
                }
                canvas.drawLine(leftX, barY, rightX, barY, railPaint)
                val progX = leftX + (rightX - leftX) * progress.coerceIn(0f, 1f)
                val activeRail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(212, 168, 72)
                    strokeWidth = 5f * unit
                }
                canvas.drawLine(leftX, barY, progX, barY, activeRail)

                val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val yearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 20f * unit
                    typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 15f * unit
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                entries.forEachIndexed { i, item ->
                    val frac = if (entries.size <= 1) 0.5f else i.toFloat() / (entries.size - 1)
                    val nx = leftX + (rightX - leftX) * frac
                    val reached = progress >= frac - 0.05f
                    nodePaint.color = if (reached) Color.rgb(206, 42, 42) else Color.argb(170, 160, 148, 128)
                    canvas.drawCircle(nx, barY, if (reached) 10f * unit else 7f * unit, nodePaint)
                    val colonParts = item.split(":", limit = 2)
                    val yr = colonParts[0].trim().uppercase()
                    val desc = colonParts.getOrElse(1) { "" }.trim().uppercase()
                    yearPaint.color = if (reached) Color.rgb(252, 232, 174) else Color.argb(150, 220, 210, 190)
                    canvas.drawText(yr, nx, barY - 16f * unit, yearPaint)
                    if (desc.isNotEmpty()) {
                        subPaint.color = if (reached) Color.rgb(245, 240, 230) else Color.argb(130, 210, 200, 185)
                        canvas.drawText(desc.take(18), nx, barY + 24f * unit, subPaint)
                    }
                }
            }
            SceneVisualTemplate.CINEMA_INTRO_TITLE -> {
                val enterT = easeOutCubic((elapsedMs / 650f).coerceIn(0f, 1f))
                val lineHalf = w * 0.36f * enterT
                val ruleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(218, 178, 92)
                    strokeWidth = 3f * unit
                }
                canvas.drawLine(w * 0.5f - lineHalf, h * 0.36f, w * 0.5f + lineHalf, h * 0.36f, ruleP)
                canvas.drawLine(w * 0.5f - lineHalf, h * 0.64f, w * 0.5f + lineHalf, h * 0.64f, ruleP)

                val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((220 * enterT).toInt(), 218, 178, 92)
                    textSize = 22f * unit
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.18f
                }
                val kicker = scene.chapterTitle.ifBlank { "DOCUMENTARY CHAPTER" }.uppercase()
                canvas.drawText(kicker, w * 0.5f, h * 0.32f, subP)

                val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((255 * enterT).toInt(), 252, 246, 232)
                    textSize = 56f * unit
                    typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                        ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val mainTitle = scene.headline.ifBlank { "WHAT, IF AND WHY?" }.uppercase()
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(titleP, mainTitle, w * 0.84f), w * 0.5f, h * 0.52f, titleP)
            }
            SceneVisualTemplate.YOUTUBE_OUTRO_ENDSCREEN -> {
                val enterT = easeOutCubic((elapsedMs / 600f).coerceIn(0f, 1f))
                val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3.5f * unit
                    color = Color.argb((220 * enterT).toInt(), 218, 178, 92)
                    pathEffect = DashPathEffect(floatArrayOf(12f * unit, 8f * unit), (timeSec * 18.0).toFloat())
                }
                val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((120 * enterT).toInt(), 18, 16, 14)
                }
                val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((240 * enterT).toInt(), 248, 240, 222)
                    textSize = 22f * unit
                    typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                        ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val cardW = w * 0.34f
                val cardH = cardW * 0.5625f
                val leftRect = RectF(w * 0.08f, h * 0.44f, w * 0.08f + cardW, h * 0.44f + cardH)
                val rightRect = RectF(w * 0.58f, h * 0.44f, w * 0.58f + cardW, h * 0.44f + cardH)
                canvas.drawRoundRect(leftRect, 12f * unit, 12f * unit, cardBg)
                canvas.drawRoundRect(leftRect, 12f * unit, 12f * unit, dashP)
                canvas.drawText("NEXT MYSTERY", leftRect.centerX(), leftRect.centerY() + 8f * unit, lblP)
                canvas.drawRoundRect(rightRect, 12f * unit, 12f * unit, cardBg)
                canvas.drawRoundRect(rightRect, 12f * unit, 12f * unit, dashP)
                canvas.drawText("WATCH THIS", rightRect.centerX(), rightRect.centerY() + 8f * unit, lblP)

                val pulse = 1f + sin(timeSec * 3.2).toFloat() * 0.045f
                val subR = 54f * unit * pulse
                val subFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((235 * enterT).toInt(), 198, 36, 36) }
                canvas.drawCircle(w * 0.5f, h * 0.28f, subR, subFill)
                canvas.drawCircle(w * 0.5f, h * 0.28f, subR + 6f * unit, dashP)
                lblP.textSize = 18f * unit
                canvas.drawText("SUBSCRIBE", w * 0.5f, h * 0.28f + 6f * unit, lblP)
            }
            SceneVisualTemplate.ANIMATED_DATA_CHART -> {
                val raw = scene.style.dataChartSpec.trim().ifBlank {
                    "1587: 117 | 1588: 117 | 1590: 0"
                }
                val pairs = raw.split("|").mapNotNull { entry ->
                    val parts = entry.split(":", limit = 2)
                    val lbl = parts.getOrNull(0)?.trim()?.uppercase() ?: return@mapNotNull null
                    val numStr = parts.getOrNull(1)?.trim()?.replace(Regex("[^0-9.]"), "") ?: ""
                    val v = numStr.toFloatOrNull() ?: return@mapNotNull null
                    lbl to v
                }.take(6)
                if (pairs.isNotEmpty()) {
                    val card = RectF(w * 0.12f, h * 0.24f, w * 0.88f, h * 0.76f)
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(232, 244, 236, 218) }
                    canvas.drawRoundRect(card, 14f * unit, 14f * unit, bg)
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3f * unit
                        color = Color.rgb(72, 54, 34)
                    }
                    canvas.drawRoundRect(card, 14f * unit, 14f * unit, border)

                    val maxVal = pairs.maxOf { it.second }.coerceAtLeast(1f)
                    val growT = easeOutCubic((progress * 1.35f).coerceIn(0f, 1f))
                    val plotBottom = card.bottom - 54f * unit
                    val plotTop = card.top + 56f * unit
                    val plotH = (plotBottom - plotTop).coerceAtLeast(60f * unit)
                    val slotW = (card.width() - 60f * unit) / pairs.size
                    val barW = (slotW * 0.58f).coerceAtMost(84f * unit)

                    val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(45, 70, 52, 34)
                        strokeWidth = 1.4f * unit
                    }
                    for (g in 0..3) {
                        val gy = plotBottom - plotH * (g / 3f)
                        canvas.drawLine(card.left + 26f * unit, gy, card.right - 26f * unit, gy, gridP)
                    }

                    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(24, 20, 16)
                        textSize = 24f * unit
                        typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                            ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(52, 42, 30)
                        textSize = 19f * unit
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    val barColors = intArrayOf(
                        Color.rgb(186, 44, 44),
                        Color.rgb(42, 92, 128),
                        Color.rgb(196, 142, 36),
                        Color.rgb(54, 118, 72),
                        Color.rgb(112, 58, 122),
                        Color.rgb(164, 78, 38)
                    )
                    pairs.forEachIndexed { idx, (lbl, targetVal) ->
                        val bx = card.left + 30f * unit + slotW * idx + slotW * 0.5f
                        val curVal = targetVal * growT
                        val bh = (curVal / maxVal) * plotH
                        barPaint.color = barColors[idx % barColors.size]
                        val barRect = RectF(bx - barW * 0.5f, plotBottom - bh, bx + barW * 0.5f, plotBottom)
                        canvas.drawRoundRect(barRect, 6f * unit, 6f * unit, barPaint)
                        val displayNum = if (targetVal == targetVal.toInt().toFloat()) curVal.toInt().toString() else String.format("%.1f", curVal)
                        canvas.drawText(displayNum, bx, (plotBottom - bh - 10f * unit).coerceAtLeast(card.top + 32f * unit), valPaint)
                        canvas.drawText(lbl.take(12), bx, card.bottom - 18f * unit, lblPaint)
                    }
                }
            }
            else -> {
                // Subtle corner registration brackets
                val bP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(55, 226, 179, 75)
                    strokeWidth = 2f * unit
                    style = Paint.Style.STROKE
                }
                val m = 24f * unit
                val arm = 26f * unit
                canvas.drawLine(m, m, m + arm, m, bP)
                canvas.drawLine(m, m, m, m + arm, bP)
                canvas.drawLine(w - m, h - m, w - m - arm, h - m, bP)
                canvas.drawLine(w - m, h - m, w - m, h - m - arm, bP)
            }
        }

        // 3. Soft drifting archival dust motes (slow, cinematic, zero jitter)
        val motePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 14) {
            val seed = sceneIndex * 31 + i * 17
            val bx = ((seed * 97) % 1000) / 1000f * w
            val by = ((seed * 193) % 1000) / 1000f * h
            val mx = (bx + (timeSec * (8.0 + (i % 5) * 2.5)).toFloat()) % w
            val my = (by - (timeSec * (5.0 + (i % 4) * 2.0)).toFloat() + h) % h
            val alpha = (26 + ((sin(timeSec * 1.4 + i) + 1.0) * 18.0)).toInt().coerceIn(14, 64)
            motePaint.color = Color.argb(alpha, 255, 240, 200)
            canvas.drawCircle(mx, my, (1.8f + (i % 3) * 1.1f) * unit, motePaint)
        }
    }

    /**
     * Draws the Hero bitmap framed inside the active SceneVisualTemplate's non-rectangular
     * silhouette (circle lens, torn paper, octagon, arched cinema gate, 35mm filmstrip, etc.).
     * Assumes canvas is already translated/rotated/scaled to the hero's center in bitmap-pixel space.
     */
    fun drawFramedHero(
        canvas: Canvas,
        bmp: Bitmap,
        template: SceneVisualTemplate,
        sceneIndex: Int,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float,
        basePaint: Paint,
        shadowPaint: Paint,
        extraBitmaps: List<Bitmap> = emptyList(),
        calloutText: String = ""
    ) {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val halfW = w * 0.5f
        val halfH = h * 0.5f
        val rect = RectF(-halfW, -halfH, halfW, halfH)
        val strokeUnit = (min(w, h) / 420f).coerceIn(0.6f, 3.0f)

        when (template) {
            SceneVisualTemplate.CIRCULAR_LENS_SPOTLIGHT -> {
                val r = min(halfW, halfH) * 0.94f
                val circle = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }
                // Soft drop shadow
                canvas.save()
                canvas.translate(10f * strokeUnit, 14f * strokeUnit)
                canvas.drawPath(circle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(125, 0, 0, 0) })
                canvas.restore()

                // Clipped circular hero image
                canvas.save()
                canvas.clipPath(circle)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Subtle glass lens sheen sweep
                val sheenX = -r + (progress * 2.4f * r)
                val sheenP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        sheenX - r * 0.25f, -r, sheenX + r * 0.25f, r,
                        intArrayOf(Color.TRANSPARENT, Color.argb(46, 255, 250, 235), Color.TRANSPARENT),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(-r, -r, r, r, sheenP)
                canvas.restore()

                // Double brass spyglass rim + rotating degree ticks
                canvas.drawCircle(0f, 0f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 11f * strokeUnit; color = Color.rgb(212, 168, 78)
                })
                canvas.drawCircle(0f, 0f, r + 9f * strokeUnit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.5f * strokeUnit; color = Color.argb(160, 245, 224, 170)
                    pathEffect = DashPathEffect(floatArrayOf(14f * strokeUnit, 10f * strokeUnit), (elapsedMs / 40f))
                })
            }

            SceneVisualTemplate.OCTAGON_ARCHIVE_BADGE -> {
                val cut = min(w, h) * 0.16f
                val oct = Path().apply {
                    moveTo(-halfW + cut, -halfH)
                    lineTo(halfW - cut, -halfH)
                    lineTo(halfW, -halfH + cut)
                    lineTo(halfW, halfH - cut)
                    lineTo(halfW - cut, halfH)
                    lineTo(-halfW + cut, halfH)
                    lineTo(-halfW, halfH - cut)
                    lineTo(-halfW, -halfH + cut)
                    close()
                }
                canvas.save()
                canvas.translate(9f * strokeUnit, 13f * strokeUnit)
                canvas.drawPath(oct, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) })
                canvas.restore()

                canvas.save()
                canvas.clipPath(oct)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                canvas.restore()

                canvas.drawPath(oct, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 7f * strokeUnit; color = accentHex
                })
                canvas.drawPath(oct, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.2f * strokeUnit; color = Color.rgb(248, 242, 226)
                })
            }

            SceneVisualTemplate.ARCHED_FILM_GATE -> {
                val arch = Path().apply {
                    val archR = halfW * 0.42f
                    moveTo(-halfW, halfH)
                    lineTo(-halfW, -halfH + archR)
                    quadTo(-halfW, -halfH, -halfW + archR, -halfH)
                    lineTo(halfW - archR, -halfH)
                    quadTo(halfW, -halfH, halfW, -halfH + archR)
                    lineTo(halfW, halfH)
                    close()
                }
                canvas.save()
                canvas.translate(10f * strokeUnit, 14f * strokeUnit)
                canvas.drawPath(arch, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(125, 0, 0, 0) })
                canvas.restore()

                canvas.save()
                canvas.clipPath(arch)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                canvas.restore()

                canvas.drawPath(arch, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 8f * strokeUnit; color = Color.rgb(235, 224, 198)
                })
                canvas.drawPath(arch, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.5f * strokeUnit; color = Color.rgb(198, 152, 68)
                })
            }

            SceneVisualTemplate.FILMSTRIP_CONTACT_SHEET -> {
                val padX = 16f * strokeUnit
                val padY = 44f * strokeUnit
                val strip = RectF(-halfW - padX, -halfH - padY, halfW + padX, halfH + padY)
                canvas.drawRoundRect(
                    RectF(strip.left + 8f * strokeUnit, strip.top + 12f * strokeUnit, strip.right + 8f * strokeUnit, strip.bottom + 12f * strokeUnit),
                    8f * strokeUnit, 8f * strokeUnit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(135, 0, 0, 0) }
                )
                canvas.drawRoundRect(strip, 6f * strokeUnit, 6f * strokeUnit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 20, 18) })
                // Top & bottom 35mm sprocket holes
                val holeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(236, 226, 204) }
                val holeW = 18f * strokeUnit
                val holeH = 22f * strokeUnit
                var hx = -halfW + 14f * strokeUnit
                while (hx < halfW - 14f * strokeUnit) {
                    canvas.drawRoundRect(RectF(hx, -halfH - padY + 11f * strokeUnit, hx + holeW, -halfH - padY + 11f * strokeUnit + holeH), 3f * strokeUnit, 3f * strokeUnit, holeP)
                    canvas.drawRoundRect(RectF(hx, halfH + 11f * strokeUnit, hx + holeW, halfH + 11f * strokeUnit + holeH), 3f * strokeUnit, 3f * strokeUnit, holeP)
                    hx += 34f * strokeUnit
                }
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
            }

            SceneVisualTemplate.TORN_SCRAPBOOK_COLLAGE -> {
                val torn = buildTornPath(rect, seed = sceneIndex + 11, jag = 10f * strokeUnit)
                canvas.save()
                canvas.translate(9f * strokeUnit, 12f * strokeUnit)
                canvas.drawPath(torn, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) })
                canvas.restore()

                // Cream paper backing slightly larger than image + bright white raw fibrous pulp deckle edge
                val backing = buildTornPath(
                    RectF(-halfW - 14f * strokeUnit, -halfH - 14f * strokeUnit, halfW + 14f * strokeUnit, halfH + 14f * strokeUnit),
                    seed = sceneIndex + 11, jag = 11f * strokeUnit
                )
                canvas.drawPath(backing, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(253, 250, 244)
                    style = Paint.Style.STROKE
                    strokeWidth = 6.5f * strokeUnit
                    strokeJoin = Paint.Join.ROUND
                })
                canvas.drawPath(backing, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(244, 236, 218) })

                canvas.save()
                canvas.clipPath(torn)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                canvas.restore()

                // Masking tape + crimson wax seal in bottom-right corner
                CinemaEditorialKit.drawMaskingTapeCornerStrips(canvas, w, h, strokeUnit, elapsedMs)
                drawWaxSeal(canvas, halfW - 16f * strokeUnit, halfH - 16f * strokeUnit, 24f * strokeUnit)
            }

            SceneVisualTemplate.DETECTIVE_PINBOARD_WEB -> {
                val pad = 16f * strokeUnit
                val card = RectF(-halfW - pad, -halfH - pad, halfW + pad, halfH + pad * 1.4f)
                canvas.drawRect(
                    RectF(card.left + 8f * strokeUnit, card.top + 12f * strokeUnit, card.right + 8f * strokeUnit, card.bottom + 12f * strokeUnit),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) }
                )
                canvas.drawRect(card, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(249, 244, 232) })
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Red detective push-pin at top center
                drawPushPin(canvas, 0f, -halfH - pad * 0.35f, strokeUnit * 1.15f)
            }

            SceneVisualTemplate.SPLIT_SCREEN_COMPARE -> {
                val secondBmp = extraBitmaps.firstOrNull() ?: bmp
                val gap = 10f * strokeUnit
                val leftR = RectF(-halfW, -halfH, -gap * 0.5f, halfH)
                val rightR = RectF(gap * 0.5f, -halfH, halfW, halfH)
                val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(244, 236, 218) }
                canvas.drawRect(-halfW - 8f * strokeUnit, -halfH - 8f * strokeUnit, halfW + 8f * strokeUnit, halfH + 8f * strokeUnit, bgP)
                canvas.save(); canvas.clipRect(leftR); canvas.drawBitmap(bmp, null, leftR, basePaint); canvas.restore()
                canvas.save(); canvas.clipRect(rightR); canvas.drawBitmap(secondBmp, null, rightR, basePaint); canvas.restore()
                val divP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(212, 172, 84); strokeWidth = 4f * strokeUnit }
                canvas.drawLine(0f, -halfH * 1.02f, 0f, halfH * 1.02f, divP)
                val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(186, 36, 36) }
                canvas.drawCircle(0f, 0f, 28f * strokeUnit, badgeFill)
                val vsP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 22f * strokeUnit; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                canvas.drawText("VS", 0f, 8f * strokeUnit, vsP)
            }
            SceneVisualTemplate.TRIPTYCH_THREE_PANELS -> {
                val labels = calloutText.split("|").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
                val bmps = listOf(
                    bmp,
                    extraBitmaps.getOrNull(0) ?: bmp,
                    extraBitmaps.getOrNull(1) ?: extraBitmaps.getOrNull(0) ?: bmp
                )
                val gap = 14f * strokeUnit
                val panelW = (w - gap * 2f) / 3f
                val panelH = h * 0.88f
                val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 239, 224) }
                val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f * strokeUnit; color = Color.rgb(88, 68, 44) }
                val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(26, 22, 18); textSize = 18f * strokeUnit; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                for (i in 0..2) {
                    val popT = easeOutCubic(((elapsedMs - i * 180L).coerceAtLeast(0L) / 380f).coerceIn(0f, 1f))
                    if (popT <= 0.01f) continue
                    val px = -halfW + i * (panelW + gap)
                    val py = -panelH * 0.5f + (1f - popT) * 28f * strokeUnit
                    val cardR = RectF(px, py, px + panelW, py + panelH)
                    val labelBandH = 46f * strokeUnit
                    val imgR = RectF(px + 6f * strokeUnit, py + 6f * strokeUnit, px + panelW - 6f * strokeUnit, py + panelH - labelBandH)
                    canvas.save()
                    canvas.rotate((i - 1) * 1.8f, cardR.centerX(), cardR.centerY())
                    canvas.drawRoundRect(cardR, 6f * strokeUnit, 6f * strokeUnit, cardBg)
                    canvas.save(); canvas.clipRect(imgR); canvas.drawBitmap(bmps[i], null, imgR, basePaint); canvas.restore()
                    canvas.drawRoundRect(cardR, 6f * strokeUnit, 6f * strokeUnit, cardBorder)
                    val lbl = CinemaEditorialKit.trimToWordBoundary(labels.getOrElse(i) { "THEORY ${i + 1}" }, 34)
                    FrameLayoutEngine.drawWrappedCenteredText(
                        canvas = canvas,
                        text = lbl,
                        cx = cardR.centerX(),
                        centerY = cardR.bottom - labelBandH * 0.48f,
                        maxWidth = panelW - 14f * strokeUnit,
                        paint = tagPaint,
                        idealSize = 15.5f * strokeUnit,
                        minSize = 9.5f * strokeUnit,
                        maxLines = 2
                    )
                    canvas.restore()
                }
            }
            SceneVisualTemplate.CINEMA_INTRO_TITLE,
            SceneVisualTemplate.YOUTUBE_OUTRO_ENDSCREEN,
            SceneVisualTemplate.ANIMATED_DATA_CHART -> {
                // Dedicated full-frame Intro / Outro / Data Chart rendered by atmosphere layer
            }
            SceneVisualTemplate.FOLDED_MAP_FOLIO,
            SceneVisualTemplate.MAP_ROUTE_JOURNEY,
            SceneVisualTemplate.HISTORICAL_TIMELINE -> {
                val pad = 14f * strokeUnit
                val folio = RectF(-halfW - pad, -halfH - pad, halfW + pad, halfH + pad)
                canvas.drawRect(
                    RectF(folio.left + 9f * strokeUnit, folio.top + 12f * strokeUnit, folio.right + 9f * strokeUnit, folio.bottom + 12f * strokeUnit),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) }
                )
                canvas.drawRect(folio, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(238, 226, 198) })
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Subtle vertical tri-fold paper creases over the folio
                val creaseDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(50, 30, 20, 10); strokeWidth = 3f * strokeUnit }
                val creaseLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 250, 235); strokeWidth = 2f * strokeUnit }
                val f1 = -halfW + w * 0.33f
                val f2 = -halfW + w * 0.67f
                canvas.drawLine(f1, -halfH, f1, halfH, creaseDark)
                canvas.drawLine(f1 + 2.5f * strokeUnit, -halfH, f1 + 2.5f * strokeUnit, halfH, creaseLight)
                canvas.drawLine(f2, -halfH, f2, halfH, creaseDark)
                canvas.drawLine(f2 + 2.5f * strokeUnit, -halfH, f2 + 2.5f * strokeUnit, halfH, creaseLight)
            }

            SceneVisualTemplate.DIAGONAL_BROADSHEET -> {
                val pad = 12f * strokeUnit
                val sheet = RectF(-halfW - pad, -halfH - pad, halfW + pad, halfH + pad)
                canvas.drawRect(
                    RectF(sheet.left + 10f * strokeUnit, sheet.top + 14f * strokeUnit, sheet.right + 10f * strokeUnit, sheet.bottom + 14f * strokeUnit),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(130, 0, 0, 0) }
                )
                canvas.drawRect(sheet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 238, 220) })
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Crisp ink editorial double-border
                canvas.drawRect(sheet, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f * strokeUnit; color = Color.rgb(34, 28, 22)
                })
                CinemaEditorialKit.drawMaskingTapeCornerStrips(canvas, w, h, strokeUnit, elapsedMs)
            }
        }
    }

    private fun buildTornPath(r: RectF, seed: Int, jag: Float): Path {
        val p = Path()
        val stepsX = 12
        val stepsY = 10
        fun jitter(i: Int, salt: Int): Float {
            val h = ((i * 73 + seed * 31 + salt * 17) and 15) - 7.5f
            return (h / 7.5f) * jag
        }
        p.moveTo(r.left + jitter(0, 1), r.top + jitter(0, 2))
        for (i in 1..stepsX) {
            val x = r.left + r.width() * (i / stepsX.toFloat())
            p.lineTo(x, r.top + jitter(i, 3))
        }
        for (i in 1..stepsY) {
            val y = r.top + r.height() * (i / stepsY.toFloat())
            p.lineTo(r.right + jitter(i, 7), y)
        }
        for (i in stepsX - 1 downTo 0) {
            val x = r.left + r.width() * (i / stepsX.toFloat())
            p.lineTo(x, r.bottom + jitter(i, 11))
        }
        for (i in stepsY - 1 downTo 1) {
            val y = r.top + r.height() * (i / stepsY.toFloat())
            p.lineTo(r.left + jitter(i, 17), y)
        }
        p.close()
        return p
    }

    private fun drawPushPin(canvas: Canvas, x: Float, y: Float, u: Float) {
        canvas.drawCircle(x + 3f * u, y + 4f * u, 11f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) })
        canvas.drawCircle(x, y, 11f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(196, 36, 36) })
        canvas.drawCircle(x - 3f * u, y - 3f * u, 3.8f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 255, 220, 220) })
    }

    private fun drawWaxSeal(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        canvas.drawCircle(cx + 3f, cy + 4f, radius * 1.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) })
        canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(154, 28, 30) })
        canvas.drawCircle(cx, cy, radius * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = radius * 0.12f; color = Color.rgb(112, 18, 20)
        })
        canvas.drawCircle(cx - radius * 0.24f, cy - radius * 0.24f, radius * 0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 255, 200, 195)
        })
    }

    private fun drawCompassRose(canvas: Canvas, cx: Float, cy: Float, r: Float, rotDeg: Float, accentHex: Int, u: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rotDeg)
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * u; color = Color.argb(95, 226, 179, 75)
        }
        canvas.drawCircle(0f, 0f, r, ringP)
        canvas.drawCircle(0f, 0f, r * 0.76f, ringP)
        val starP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 226, 179, 75) }
        for (i in 0 until 4) {
            canvas.save()
            canvas.rotate(i * 90f)
            val tri = Path().apply {
                moveTo(0f, -r * 0.92f)
                lineTo(r * 0.16f, 0f)
                lineTo(-r * 0.16f, 0f)
                close()
            }
            canvas.drawPath(tri, starP)
            canvas.restore()
        }
        canvas.drawCircle(0f, 0f, r * 0.12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        canvas.restore()
    }

    /**
     * v10.21 User-editable custom on-screen text labels / stickers.
     * Supports 5 editorial styles: TORN_PAPER, NEWSPRINT_TAG, YELLOW_HIGHLIGHT, TYPEWRITER_STAMP, CLEAN_OUTLINE.
     */
    fun drawCustomTextOverlays(
        canvas: Canvas,
        width: Int,
        height: Int,
        overlays: List<CustomTextOverlay>,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface?
    ) {
        if (overlays.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()

        overlays.forEachIndexed { idx, ov ->
            val label = ov.text.trim()
            if (label.isEmpty()) return@forEachIndexed

            val delayMs = if (ov.appearDelayMs > 0L) ov.appearDelayMs else idx * 120L
            val enterT = easeOutCubic(((elapsedMs - delayMs).coerceAtLeast(0L) / 360f).coerceIn(0f, 1f))
            if (enterT <= 0.01f) return@forEachIndexed

            val cx = (ov.x.coerceIn(0.05f, 0.95f)) * w
            val cy = (ov.y.coerceIn(0.06f, 0.94f)) * h
            val sc = ov.scale.coerceIn(0.5f, 2.2f) * (0.88f + 0.12f * enterT)

            val tf = when (ov.style) {
                "TYPEWRITER_STAMP" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                else -> customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                    ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 36f * unit
                typeface = tf
                textAlign = Paint.Align.CENTER
                color = ov.colorHex
                alpha = (255 * enterT).toInt()
            }
            val lines = label.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return@forEachIndexed
            val maxLineW = lines.maxOf { textPaint.measureText(it) }
            val lineH = textPaint.textSize * 1.24f
            val totalH = lineH * lines.size
            val padX = 22f * unit
            val padY = 14f * unit
            val boxRect = RectF(
                -maxLineW * 0.5f - padX,
                -totalH * 0.5f - padY,
                maxLineW * 0.5f + padX,
                totalH * 0.5f + padY
            )

            canvas.save()
            canvas.translate(cx, cy + (1f - enterT) * 14f * unit)
            canvas.rotate(ov.rotationDeg)
            canvas.scale(sc, sc)

            when (ov.style) {
                "NEWSPRINT_TAG" -> {
                    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((110 * enterT).toInt(), 0, 0, 0)
                    }
                    canvas.drawRoundRect(
                        RectF(boxRect.left + 4f * unit, boxRect.top + 5f * unit, boxRect.right + 4f * unit, boxRect.bottom + 5f * unit),
                        6f * unit, 6f * unit, shadow
                    )
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((235 * enterT).toInt(), 24, 21, 18)
                    }
                    canvas.drawRoundRect(boxRect, 6f * unit, 6f * unit, bg)
                    val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((240 * enterT).toInt(), 218, 178, 92)
                    }
                    canvas.drawRect(boxRect.left, boxRect.top, boxRect.left + 6f * unit, boxRect.bottom, stripe)
                    if (ov.colorHex == 0xFF14110D.toInt()) {
                        textPaint.color = Color.rgb(248, 240, 222)
                        textPaint.alpha = (255 * enterT).toInt()
                    }
                }
                "YELLOW_HIGHLIGHT" -> {
                    val hi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((235 * enterT).toInt(), 248, 214, 72)
                    }
                    val path = Path().apply {
                        moveTo(boxRect.left + 4f * unit, boxRect.top + 2f * unit)
                        lineTo(boxRect.right, boxRect.top - 2f * unit)
                        lineTo(boxRect.right - 4f * unit, boxRect.bottom + 2f * unit)
                        lineTo(boxRect.left, boxRect.bottom - 1f * unit)
                        close()
                    }
                    canvas.drawPath(path, hi)
                }
                "TYPEWRITER_STAMP" -> {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((220 * enterT).toInt(), 246, 238, 220)
                    }
                    canvas.drawRect(boxRect, bg)
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3f * unit
                        color = Color.argb((235 * enterT).toInt(), 168, 34, 34)
                    }
                    canvas.drawRect(boxRect, border)
                    val inner = RectF(boxRect.left + 5f * unit, boxRect.top + 5f * unit, boxRect.right - 5f * unit, boxRect.bottom - 5f * unit)
                    border.strokeWidth = 1.2f * unit
                    canvas.drawRect(inner, border)
                    if (ov.colorHex == 0xFF14110D.toInt()) {
                        textPaint.color = Color.rgb(156, 28, 28)
                        textPaint.alpha = (255 * enterT).toInt()
                    }
                }
                "CLEAN_OUTLINE" -> {
                    // No background box; draw dark outline before fill
                    val outline = Paint(textPaint).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 6f * unit
                        color = Color.argb((220 * enterT).toInt(), 12, 10, 8)
                    }
                    if (ov.colorHex == 0xFF14110D.toInt()) {
                        textPaint.color = Color.rgb(252, 248, 238)
                        textPaint.alpha = (255 * enterT).toInt()
                    }
                    val startY = -totalH * 0.5f + textPaint.textSize * 0.88f
                    lines.forEachIndexed { li, ln ->
                        canvas.drawText(ln, 0f, startY + li * lineH, outline)
                    }
                }
                else -> {
                    // TORN_PAPER default
                    val torn = Path()
                    val steps = 12
                    val bw = boxRect.width()
                    val bh = boxRect.height()
                    torn.moveTo(boxRect.left, boxRect.top)
                    for (i in 1..steps) {
                        val t = i.toFloat() / steps
                        val jit = if (i % 2 == 0) -2.4f * unit else 2.2f * unit
                        torn.lineTo(boxRect.left + bw * t, boxRect.top + jit)
                    }
                    for (i in 1..4) {
                        val t = i.toFloat() / 4
                        val jit = if (i % 2 == 0) 2.5f * unit else -2.0f * unit
                        torn.lineTo(boxRect.right + jit, boxRect.top + bh * t)
                    }
                    for (i in 1..steps) {
                        val t = 1f - i.toFloat() / steps
                        val jit = if (i % 2 == 0) 2.4f * unit else -2.2f * unit
                        torn.lineTo(boxRect.left + bw * t, boxRect.bottom + jit)
                    }
                    for (i in 1..4) {
                        val t = 1f - i.toFloat() / 4
                        val jit = if (i % 2 == 0) -2.5f * unit else 2.0f * unit
                        torn.lineTo(boxRect.left + jit, boxRect.top + bh * t)
                    }
                    torn.close()
                    canvas.save()
                    canvas.translate(4f * unit, 5f * unit)
                    val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((95 * enterT).toInt(), 0, 0, 0) }
                    canvas.drawPath(torn, sh)
                    canvas.restore()
                    val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((244 * enterT).toInt(), 246, 238, 222) }
                    canvas.drawPath(torn, paper)
                    val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1.4f * unit
                        color = Color.argb((120 * enterT).toInt(), 110, 92, 68)
                    }
                    canvas.drawPath(torn, edge)
                }
            }

            val startY = -totalH * 0.5f + textPaint.textSize * 0.88f
            lines.forEachIndexed { li, ln ->
                canvas.drawText(ln, 0f, startY + li * lineH, textPaint)
            }
            canvas.restore()
        }
    }

    /**
     * v10.22 Animated Hand-Drawn Marker Annotations (Arrows, Circles, Underlines, Highlighter Sweeps).
     */
    fun drawCustomAnnotations(
        canvas: Canvas,
        width: Int,
        height: Int,
        annotations: List<CustomAnnotationOverlay>,
        elapsedMs: Long,
        unit: Float
    ) {
        if (annotations.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()

        annotations.forEach { ann ->
            val drawT = easeOutCubic(((elapsedMs - ann.delayMs).coerceAtLeast(0L) / 560f).coerceIn(0f, 1f))
            if (drawT <= 0.01f) return@forEach

            val sx = ann.startX.coerceIn(0.03f, 0.97f) * w
            val sy = ann.startY.coerceIn(0.03f, 0.97f) * h
            val ex = ann.endX.coerceIn(0.03f, 0.97f) * w
            val ey = ann.endY.coerceIn(0.03f, 0.97f) * h
            val strokeW = (6.5f * unit * ann.strokeScale.coerceIn(0.5f, 2.2f))

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = ann.colorHex
            }

            when (ann.kind.uppercase()) {
                "CIRCLE" -> {
                    val cx = (sx + ex) * 0.5f
                    val cy = (sy + ey) * 0.5f
                    val rx = (kotlin.math.abs(ex - sx) * 0.5f).coerceAtLeast(36f * unit)
                    val ry = (kotlin.math.abs(ey - sy) * 0.5f).coerceAtLeast(26f * unit)
                    val ovalPath = Path()
                    val steps = 48
                    for (i in 0..steps) {
                        val ang = -PI * 0.5 + (i.toDouble() / steps) * PI * 2.15
                        val wobble = 1.0 + 0.035 * sin(ang * 3.0)
                        val px = cx + (rx * wobble * cos(ang)).toFloat()
                        val py = cy + (ry * wobble * sin(ang)).toFloat()
                        if (i == 0) ovalPath.moveTo(px, py) else ovalPath.lineTo(px, py)
                    }
                    val pm = PathMeasure(ovalPath, false)
                    val seg = Path()
                    pm.getSegment(0f, pm.length * drawT, seg, true)
                    canvas.drawPath(seg, paint)
                }
                "UNDERLINE" -> {
                    val linePath = Path().apply {
                        moveTo(sx, sy)
                        val midX = (sx + ex) * 0.5f
                        val midY = (sy + ey) * 0.5f + 8f * unit
                        quadTo(midX, midY, ex, ey)
                    }
                    val pm = PathMeasure(linePath, false)
                    val seg = Path()
                    pm.getSegment(0f, pm.length * drawT, seg, true)
                    canvas.drawPath(seg, paint)
                }
                "HIGHLIGHT_SWEEP" -> {
                    val hiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = strokeW * 4.4f
                        strokeCap = Paint.Cap.SQUARE
                        color = Color.argb(128, Color.red(ann.colorHex), Color.green(ann.colorHex), Color.blue(ann.colorHex))
                    }
                    val curX = sx + (ex - sx) * drawT
                    val curY = sy + (ey - sy) * drawT
                    canvas.drawLine(sx, sy, curX, curY, hiPaint)
                }
                else -> {
                    val dx = ex - sx
                    val dy = ey - sy
                    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                    val ctrlX = (sx + ex) * 0.5f - (dy / dist) * (dist * 0.22f)
                    val ctrlY = (sy + ey) * 0.5f + (dx / dist) * (dist * 0.22f)
                    val arrowPath = Path().apply {
                        moveTo(sx, sy)
                        quadTo(ctrlX, ctrlY, ex, ey)
                    }
                    val pm = PathMeasure(arrowPath, false)
                    val seg = Path()
                    pm.getSegment(0f, pm.length * drawT, seg, true)
                    canvas.drawPath(seg, paint)

                    if (drawT > 0.78f) {
                        val headT = ((drawT - 0.78f) / 0.22f).coerceIn(0f, 1f)
                        val tangentAngle = atan2((ey - ctrlY).toDouble(), (ex - ctrlX).toDouble())
                        val headLen = 24f * unit * ann.strokeScale.coerceIn(0.6f, 1.8f) * headT
                        val wing1X = ex - (headLen * cos(tangentAngle - 0.48)).toFloat()
                        val wing1Y = ey - (headLen * sin(tangentAngle - 0.48)).toFloat()
                        val wing2X = ex - (headLen * cos(tangentAngle + 0.48)).toFloat()
                        val wing2Y = ey - (headLen * sin(tangentAngle + 0.48)).toFloat()
                        canvas.drawLine(ex, ey, wing1X, wing1Y, paint)
                        canvas.drawLine(ex, ey, wing2X, wing2Y, paint)
                    }
                }
            }
        }
    }
}
