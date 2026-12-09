package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.5 Comic Book, Superhero & Manga Motion-Graphics Visualizers, Particles, VFX,
 * Guided-View 4-Panel Camera Pan & Offline "What If?" Comic Script Templates.
 */
object ComicAndMangaOverlaysRenderer {

    enum class ComicScriptTemplate(val label: String, val title: String, val script: String) {
        WHAT_IF_VILLAIN(
            "What If? Hero Turned Villain",
            "What If the Hero Turned Villain?",
            "ACT I — WHAT: Every superhero follows one unbroken moral rule. But in an alternate Earth, a single catastrophic loss shattered that code forever.\nACT II — IF: What if the world's greatest protector decided that peace required total control? With planetary speed and cosmic strength, no army could stop them.\nACT III — WHY: Why do evil-hero storylines captivate comic fans more than ordinary villains? Because they prove power without restraint is only one bad day away from tyranny."
        ),
        POWER_SCALE_VS(
            "Power-Scale VS Breakdown",
            "Ultimate Superhero Power-Scale VS",
            "ACT I — WHAT: Fans have debated this comic showdown for decades — raw cosmic energy versus unmatched tactical genius and speed.\nACT II — IF: When you compare verified comic-canon feats across Strength, Speed, Durability, and Intelligence, one hidden weakness flips the entire battle.\nACT III — WHY: Why do comic power levels shift across eras? Because writers scale heroes to match the stakes of each universe-shattering crossover."
        ),
        COMIC_VS_MOVIE(
            "Comic Canon vs Movie",
            "Comic Canon vs Movie Adaptation",
            "ACT I — WHAT: The blockbuster movie made this character famous worldwide — yet the original comic issue was darker, stranger, and far more powerful.\nACT II — IF: What if studios had adapted the exact comic origin word-for-word? Half the cinematic universe timeline would have collapsed in Act One.\nACT III — WHY: Why do adaptations rewrite iconic comic arcs? Because sixty years of multiverse continuity must fit into two hours on screen."
        ),
        MULTIVERSE_CRISIS(
            "Multiverse Timeline Crisis",
            "How the Multiverse Broke",
            "ACT I — WHAT: One split-second nexus choice fractured the main comic timeline into infinite colliding realities.\nACT II — IF: What happens when two variant universes occupy the exact same space? Incursions erase entire worlds unless one hero pays the ultimate price.\nACT III — WHY: Why did comics invent the multiverse? To let creators ask the wildest What-If questions without erasing classic canon."
        )
    }

    fun isComicOverlay(overlay: VoxGraphicOverlay): Boolean = when (overlay) {
        VoxGraphicOverlay.COMIC_SPEECH_BUBBLE,
        VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA,
        VoxGraphicOverlay.SUPERHERO_POWER_GRID,
        VoxGraphicOverlay.COMIC_ISSUE_COVER_CARD,
        VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP,
        VoxGraphicOverlay.COMIC_GUIDED_PANEL_PAN,
        VoxGraphicOverlay.COMIC_VS_MOVIE_CARD,
        VoxGraphicOverlay.HERO_ALIGNMENT_CARD,
        VoxGraphicOverlay.COMIC_ARC_TIMELINE,
        VoxGraphicOverlay.COMIC_PAGE_LAYOUT_PREVIEW -> true
        else -> false
    }

    /**
     * ComiXology-style Guided-View 4-Panel Camera Transform:
     * Smoothly pans & zooms across Panel 1 (TL) -> Panel 2 (TR) -> Panel 3 (BL) -> Panel 4 (BR).
     */
    fun applyGuidedPanelCamera(canvas: Canvas, width: Int, height: Int, progress: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val targets = listOf(
            0.27f to 0.30f, // Panel 1: Top-Left
            0.73f to 0.30f, // Panel 2: Top-Right
            0.27f to 0.72f, // Panel 3: Bottom-Left
            0.73f to 0.72f  // Panel 4: Bottom-Right
        )
        val seg = (progress * 3.999f).coerceIn(0f, 3.999f)
        val idx = seg.toInt().coerceIn(0, 3)
        val local = seg - idx
        val nextIdx = (idx + 1).coerceAtMost(3)
        // Hold smoothly on each panel, then glide during last 22% of beat
        val glide = ((local - 0.78f) / 0.22f).coerceIn(0f, 1f)
        val smooth = glide * glide * (3f - 2f * glide)
        val fx = targets[idx].first + (targets[nextIdx].first - targets[idx].first) * smooth
        val fy = targets[idx].second + (targets[nextIdx].second - targets[idx].second) * smooth
        val zoom = 1.62f

        canvas.translate(w * 0.5f, h * 0.5f)
        canvas.scale(zoom, zoom)
        canvas.translate(-w * fx, -h * fy)
    }

    // --- Comic / Manga Particles & VFX ---

    fun drawKirbyKrackleEnergy(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = elapsedMs / 1000f
        val plasmaP = Paint(Paint.ANTI_ALIAS_FLAG)
        val coreP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

        for (i in 0 until 28) {
            val baseX = ((i * 193 + 57) % 1000) / 1000f
            val baseY = ((i * 277 + 89) % 1000) / 1000f
            val x = ((baseX + sin(t * 1.4f + i).toFloat() * 0.04f + 1f) % 1f) * w
            val y = ((baseY + cos(t * 1.1f + i * 0.8f).toFloat() * 0.04f + 1f) % 1f) * h
            val r = (5f + (i % 5) * 3.2f) * unit
            val haloColor = if (i % 2 == 0) Color.argb(175, 255, 58, 198) else Color.argb(175, 52, 224, 255)
            plasmaP.color = haloColor
            canvas.drawCircle(x, y, r + 4.5f * unit, plasmaP)
            canvas.drawCircle(x, y, r, coreP)
        }
    }

    fun drawComicInkSlashWipe(canvas: Canvas, width: Int, height: Int, progress: Float, unit: Float) {
        if (progress > 0.34f) return
        val w = width.toFloat()
        val h = height.toFloat()
        val p = (progress / 0.34f).coerceIn(0f, 1f)
        val alpha = ((1f - p) * 245).toInt().coerceIn(0, 245)

        val slash = Path().apply {
            moveTo(0f, h * 0.68f)
            lineTo(w * (0.25f + p * 0.95f), h * 0.22f)
            lineTo(w * (0.25f + p * 0.95f), h * 0.34f)
            lineTo(0f, h * 0.80f)
            close()
        }
        canvas.drawPath(slash, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, 12, 12, 16) })
        canvas.drawLine(0f, h * 0.74f, w * (0.25f + p * 0.95f), h * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, 255, 255, 255)
            strokeWidth = 7f * unit
        })
    }

    fun drawMangaScreentoneFx(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 0, 0, 0) }
        val step = max(14f, 16f * unit)
        val border = min(w, h) * 0.14f
        var x = step * 0.5f
        while (x < w) {
            var y = step * 0.5f
            while (y < h) {
                if (x < border || x > w - border || y < border || y > h - border) {
                    canvas.drawCircle(x, y, 2.8f * unit, dotP)
                }
                y += step
            }
            x += step
        }
        // Dramatic radial manga ink spikes
        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = max(w, h) * 0.78f
        val innerR = min(w, h) * 0.38f
        val spikeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 12, 12, 16)
            strokeWidth = 4f * unit
        }
        val jitter = ((elapsedMs / 90L) % 3L).toInt()
        for (i in 0 until 28) {
            val a = (i * (360.0 / 28.0) + jitter * 2.5) * PI / 180.0
            canvas.drawLine(
                cx + cos(a).toFloat() * innerR,
                cy + sin(a).toFloat() * innerR,
                cx + cos(a).toFloat() * maxR,
                cy + sin(a).toFloat() * maxR,
                spikeP
            )
        }
    }

    // --- 10 Comic & Manga Overlays ---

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
            VoxGraphicOverlay.COMIC_SPEECH_BUBBLE -> drawComicSpeechBubble(canvas, bounds, scene, progress, unit)
            VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA -> drawComicOnomatopoeia(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.SUPERHERO_POWER_GRID -> drawSuperheroPowerGrid(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_ISSUE_COVER_CARD -> drawComicIssueCoverCard(canvas, bounds, scene, accentHex, unit)
            VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP -> drawMultiverseBranchMap(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_GUIDED_PANEL_PAN -> drawGuidedPanelIndicator(canvas, bounds, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_VS_MOVIE_CARD -> drawComicVsMovieCard(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.HERO_ALIGNMENT_CARD -> drawHeroAlignmentCard(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_ARC_TIMELINE -> drawComicArcTimeline(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_PAGE_LAYOUT_PREVIEW -> drawComicPageLayoutPreview(canvas, bounds, scene, progress, accentHex, unit)
            else -> Unit
        }
    }

    private fun drawInkCard(canvas: Canvas, bounds: RectF, fill: Int, unit: Float) {
        canvas.drawRect(
            RectF(bounds.left + 8f * unit, bounds.top + 8f * unit, bounds.right + 8f * unit, bounds.bottom + 8f * unit),
            Paint().apply { color = Color.rgb(12, 12, 16) }
        )
        canvas.drawRect(bounds, Paint().apply { color = fill })
        canvas.drawRect(bounds, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 14, 18)
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
        })
    }

    private fun drawComicSpeechBubble(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, unit: Float) {
        val pop = (progress * 3.2f).coerceIn(0.2f, 1f)
        canvas.save()
        canvas.scale(pop, pop, bounds.centerX(), bounds.centerY())

        // Top yellow narrator box ("MEANWHILE...")
        val narRect = RectF(bounds.left + 12f * unit, bounds.top + 8f * unit, bounds.left + bounds.width() * 0.62f, bounds.top + 48f * unit)
        drawInkCard(canvas, narRect, Color.rgb(255, 226, 66), unit * 0.7f)
        val narP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (18f * unit).coerceIn(12f, 24f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(narP, scene.headline.ifBlank { "MEANWHILE..." }.uppercase(), narRect.width() - 16f * unit), narRect.left + 10f * unit, narRect.centerY() + 6f * unit, narP)

        // Spoken comic bubble
        val bub = RectF(bounds.left + 16f * unit, bounds.top + 60f * unit, bounds.right - 16f * unit, bounds.bottom - 24f * unit)
        canvas.drawRoundRect(bub, 34f * unit, 34f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(bub, 34f * unit, 34f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 5f * unit
        })
        // Tail
        val tail = Path().apply {
            moveTo(bub.left + 54f * unit, bub.bottom - 2f * unit)
            lineTo(bub.left + 26f * unit, bub.bottom + 24f * unit)
            lineTo(bub.left + 84f * unit, bub.bottom - 2f * unit)
            close()
        }
        canvas.drawPath(tail, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawPath(tail, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 16, 20)
            textSize = (23f * unit).coerceIn(14f, 30f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val quote = scene.graphicCalloutText.ifBlank { scene.line }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(txtP, quote.uppercase(), bub.width() - 32f * unit), bub.centerX(), bub.centerY() + 8f * unit, txtP)
        canvas.restore()
    }

    private fun drawComicOnomatopoeia(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        val lower = "${scene.graphicCalloutText} ${scene.line} ${scene.headline}".lowercase()
        val word = when {
            lower.contains("explode") || lower.contains("boom") || lower.contains("destroy") -> "KRAKOOM!"
            lower.contains("web") || lower.contains("spider") -> "THWIP!"
            lower.contains("claw") || lower.contains("blade") || lower.contains("slash") -> "SNIKT!"
            lower.contains("laser") || lower.contains("lightning") || lower.contains("zap") -> "ZAP!"
            lower.contains("fast") || lower.contains("speed") || lower.contains("fly") -> "WHOOSH!"
            else -> scene.graphicCalloutText.trim().uppercase().take(12).ifBlank { "BAM!" }
        }
        val pop = (progress * 3.8f).coerceIn(0.25f, 1.06f)
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val rOut = min(bounds.width(), bounds.height()) * 0.44f * pop
        val rIn = rOut * 0.62f

        val star = Path()
        for (i in 0 until 24) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = i * PI / 12.0
            val px = cx + cos(a).toFloat() * r
            val py = cy + sin(a).toFloat() * r * 0.72f
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 48, 42) })
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 6f * unit })

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-10f)
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = (46f * unit * pop).coerceIn(24f, 64f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val outP = Paint(txtP).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 9f * unit }
        canvas.drawText(word, 0f, 14f * unit, outP)
        canvas.drawText(word, 0f, 14f * unit, txtP)
        canvas.restore()
    }

    private fun drawSuperheroPowerGrid(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(16, 20, 32), unit)
        val stats = listOf("STR" to 0.92f, "SPD" to 0.85f, "DUR" to 0.88f, "INT" to 0.78f, "ENG" to 0.95f, "FGT" to 0.82f)
        val cx = bounds.left + bounds.width() * 0.42f
        val cy = bounds.centerY() + 8f * unit
        val maxR = min(bounds.width() * 0.28f, bounds.height() * 0.36f)
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f * unit
        }
        for (ring in 1..3) {
            val r = maxR * ring / 3f
            val hex = Path()
            for (i in 0 until 6) {
                val a = (i * 60.0 - 90.0) * PI / 180.0
                val px = cx + cos(a).toFloat() * r
                val py = cy + sin(a).toFloat() * r
                if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
            }
            hex.close()
            canvas.drawPath(hex, gridP)
        }
        val grow = (progress * 1.6f).coerceIn(0.1f, 1f)
        val poly = Path()
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (15f * unit).coerceIn(11f, 20f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        stats.forEachIndexed { i, (lbl, score) ->
            val a = (i * 60.0 - 90.0) * PI / 180.0
            val px = cx + cos(a).toFloat() * maxR * score * grow
            val py = cy + sin(a).toFloat() * maxR * score * grow
            if (i == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
            canvas.drawText(lbl, cx + cos(a).toFloat() * (maxR + 18f * unit), cy + sin(a).toFloat() * (maxR + 18f * unit) + 5f * unit, lblP)
        }
        poly.close()
        canvas.drawPath(poly, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; alpha = 125 })
        canvas.drawPath(poly, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

        // Tier Badge on right
        val tier = scene.graphicCalloutText.ifBlank { "COSMIC TIER" }.uppercase().take(18)
        val badge = RectF(bounds.right - bounds.width() * 0.34f, bounds.centerY() - 26f * unit, bounds.right - 16f * unit, bounds.centerY() + 26f * unit)
        canvas.drawRoundRect(badge, 8f * unit, 8f * unit, Paint().apply { color = Color.rgb(228, 42, 42) })
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lblP, tier, badge.width() - 12f * unit), badge.centerX(), badge.centerY() + 6f * unit, lblP)
    }

    private fun drawComicIssueCoverCard(canvas: Canvas, bounds: RectF, scene: SceneBeat, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(246, 238, 214), unit)
        val topBar = RectF(bounds.left, bounds.top, bounds.right, bounds.top + 46f * unit)
        canvas.drawRect(topBar, Paint().apply { color = Color.rgb(212, 34, 34) })
        val corner = RectF(bounds.left, bounds.top, bounds.left + 64f * unit, bounds.top + 68f * unit)
        canvas.drawRect(corner, Paint().apply { color = accentHex })
        canvas.drawRect(corner, Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = (24f * unit).coerceIn(15f, 32f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("#${scene.id}", corner.centerX(), corner.centerY() + 8f * unit, numP)

        val mastP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (22f * unit).coerceIn(14f, 28f); typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(mastP, scene.headline.ifBlank { "FIRST APPEARANCE" }.uppercase(), bounds.width() - 88f * unit), corner.right + 14f * unit, topBar.centerY() + 8f * unit, mastP)

        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 20, 24); textSize = (20f * unit).coerceIn(13f, 26f); typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, scene.graphicCalloutText.ifBlank { scene.line }, bounds.width() - 32f * unit), bounds.left + 16f * unit, bounds.bottom - 24f * unit, bodyP)
    }

    private fun drawMultiverseBranchMap(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(12, 14, 26), unit)
        val yMid = bounds.centerY()
        val xStart = bounds.left + 26f * unit
        val xNexus = bounds.left + bounds.width() * 0.44f
        val xEnd = bounds.right - 26f * unit

        val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(86, 232, 255); strokeWidth = 6f * unit }
        val varP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 76, 178); strokeWidth = 5f * unit }
        val drawEnd = xStart + (xEnd - xStart) * (progress * 1.4f).coerceIn(0.1f, 1f)
        canvas.drawLine(xStart, yMid, min(drawEnd, xEnd), yMid, mainP)

        if (drawEnd > xNexus) {
            val branchProg = ((drawEnd - xNexus) / (xEnd - xNexus)).coerceIn(0f, 1f)
            val bx = xNexus + (xEnd - xNexus) * branchProg
            canvas.drawLine(xNexus, yMid, bx, yMid - bounds.height() * 0.28f * branchProg, varP)
            canvas.drawLine(xNexus, yMid, bx, yMid + bounds.height() * 0.28f * branchProg, Paint(varP).apply { color = accentHex })
            canvas.drawCircle(xNexus, yMid, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (16f * unit).coerceIn(11f, 21f); typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("MAIN CANON", xStart, yMid - 14f * unit, lblP)
        canvas.drawText("VARIANT A (WHAT IF?)", xNexus + 12f * unit, bounds.top + 30f * unit, Paint(lblP).apply { color = Color.rgb(255, 118, 206) })
        canvas.drawText("VARIANT B", xNexus + 12f * unit, bounds.bottom - 14f * unit, Paint(lblP).apply { color = accentHex })
    }

    private fun drawGuidedPanelIndicator(canvas: Canvas, bounds: RectF, progress: Float, accentHex: Int, unit: Float) {
        val activePanel = ((progress * 4f).toInt() + 1).coerceIn(1, 4)
        val pill = RectF(bounds.right - 190f * unit, bounds.top + 10f * unit, bounds.right - 12f * unit, bounds.top + 48f * unit)
        drawInkCard(canvas, pill, Color.rgb(255, 224, 66), unit * 0.6f)
        canvas.drawText(
            "GUIDED PANEL $activePanel / 4",
            pill.centerX(),
            pill.centerY() + 6f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK; textSize = (15f * unit).coerceIn(11f, 20f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
            }
        )
    }

    private fun drawComicVsMovieCard(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(22, 24, 32), unit)
        val mid = bounds.centerX()
        // Left: Comic Halftone Yellow/Red header
        canvas.drawRect(bounds.left, bounds.top, mid, bounds.top + 42f * unit, Paint().apply { color = accentHex })
        // Right: Widescreen Cinema Dark Blue header
        canvas.drawRect(mid, bounds.top, bounds.right, bounds.top + 42f * unit, Paint().apply { color = Color.rgb(24, 92, 168) })

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (18f * unit).coerceIn(12f, 24f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("COMIC CANON", (bounds.left + mid) * 0.5f, bounds.top + 28f * unit, Paint(hdrP).apply { color = Color.BLACK })
        canvas.drawText("MOVIE / LIVE-ACTION", (mid + bounds.right) * 0.5f, bounds.top + 28f * unit, Paint(hdrP).apply { color = Color.WHITE })

        val parts = scene.graphicCalloutText.split("vs", "|", ignoreCase = true).map { it.trim() }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (19f * unit).coerceIn(12f, 25f); textAlign = Paint.Align.CENTER
        }
        val colW = bounds.width() * 0.44f
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, parts.getOrElse(0) { "Original Issue Lore" }, colW), (bounds.left + mid) * 0.5f, bounds.centerY() + 18f * unit, bodyP)
        if (progress > 0.25f) {
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, parts.getOrElse(1) { "Big-Screen Rewrite" }, colW), (mid + bounds.right) * 0.5f, bounds.centerY() + 18f * unit, bodyP)
        }
    }

    private fun drawHeroAlignmentCard(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(20, 22, 30), unit)
        val pad = 20f * unit
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex; textSize = (24f * unit).coerceIn(15f, 30f); typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(titleP, scene.headline.ifBlank { "CHARACTER DOSSIER" }.uppercase(), bounds.width() - pad * 2f), bounds.left + pad, bounds.top + 36f * unit, titleP)

        // Alignment meter bar: HERO — ANTI-HERO — VILLAIN
        val barY = bounds.centerY() + 4f * unit
        val barL = bounds.left + pad
        val barR = bounds.right - pad
        val segW = (barR - barL) / 3f
        canvas.drawRect(barL, barY, barL + segW, barY + 14f * unit, Paint().apply { color = Color.rgb(46, 178, 255) })
        canvas.drawRect(barL + segW, barY, barL + segW * 2f, barY + 14f * unit, Paint().apply { color = Color.rgb(255, 196, 46) })
        canvas.drawRect(barL + segW * 2f, barY, barR, barY + 14f * unit, Paint().apply { color = Color.rgb(232, 46, 54) })

        val lower = "${scene.graphicCalloutText} ${scene.line}".lowercase()
        val targetFrac = when {
            lower.contains("villain") || lower.contains("evil") || lower.contains("tyrant") -> 0.86f
            lower.contains("anti") || lower.contains("dark") -> 0.50f
            else -> 0.16f
        }
        val needleX = barL + (barR - barL) * (targetFrac * (progress * 1.6f).coerceIn(0.1f, 1f))
        canvas.drawCircle(needleX, barY + 7f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(225, 228, 236); textSize = (17f * unit).coerceIn(11f, 22f); typeface = Typeface.MONOSPACE
        }
        canvas.drawText("HERO          ANTI-HERO          VILLAIN", barL, barY - 8f * unit, subP)
        canvas.drawText(
            FrameLayoutEngine.ellipsizeToFit(subP, "WEAKNESS: ${scene.graphicCalloutText.ifBlank { "Fatal Flaw / Kryptonite" }}", bounds.width() - pad * 2f),
            barL,
            bounds.bottom - 18f * unit,
            Paint(subP).apply { color = Color.rgb(255, 132, 132) }
        )
    }

    private fun drawComicArcTimeline(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(18, 20, 28), unit)
        val nodes = scene.graphicCalloutText.split(">", "|").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Origin #1", "Key Issue", "Crossover", "Aftermath") }
            .take(4)
        val y = bounds.centerY() + 10f * unit
        val left = bounds.left + 36f * unit
        val right = bounds.right - 36f * unit
        val span = right - left

        canvas.drawLine(left, y, left + span * (progress * 1.4f).coerceIn(0.1f, 1f), y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex; strokeWidth = 5f * unit
        })
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (15f * unit).coerceIn(11f, 20f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        nodes.forEachIndexed { idx, label ->
            val nx = left + span * (idx.toFloat() / max(1, nodes.size - 1))
            canvas.drawCircle(nx, y, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 44, 44) })
            canvas.drawCircle(nx, y, 5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawText(label.take(12), nx, y - 18f * unit, lblP)
        }
    }

    private fun drawComicPageLayoutPreview(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(248, 240, 218), unit)
        val pad = 12f * unit
        val midX = bounds.centerX()
        val midY = bounds.centerY()
        val rects = listOf(
            RectF(bounds.left + pad, bounds.top + pad, midX - 5f * unit, midY - 5f * unit),
            RectF(midX + 5f * unit, bounds.top + pad, bounds.right - pad, midY - 5f * unit),
            RectF(bounds.left + pad, midY + 5f * unit, midX - 5f * unit, bounds.bottom - pad),
            RectF(midX + 5f * unit, midY + 5f * unit, bounds.right - pad, bounds.bottom - pad)
        )
        val activeIdx = (progress * 4f).toInt().coerceIn(0, 3)
        rects.forEachIndexed { idx, r ->
            val fill = if (idx == activeIdx) accentHex else Color.rgb(34, 38, 52)
            canvas.drawRect(r, Paint().apply { color = fill })
            canvas.drawRect(r, Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 3.5f * unit })
            canvas.drawText(
                "PANEL ${idx + 1}",
                r.centerX(),
                r.centerY() + 6f * unit,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (idx == activeIdx) Color.BLACK else Color.WHITE
                    textSize = (16f * unit).coerceIn(11f, 22f)
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
            )
        }
    }
}
