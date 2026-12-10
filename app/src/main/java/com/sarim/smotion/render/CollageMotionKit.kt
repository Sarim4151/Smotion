package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.5 Collage Motion Kit — the four paper-collage "looks" of the reference Shorts, auto-picked per scene:
 * - DIORAMA: mustard paper world, layered mountains + paper-cut forest on the sides, rising paper steam.
 * - NEWSPRINT_POSTER: bold red poster, torn newspaper strips top/bottom with masking tape,
 *   small sticker props drifting around the hero.
 * - TITLE_CARD: hook scene, huge headline on a torn paper sheet with slow push-in + falling paper confetti.
 * - RIBBON: cream paper with stars/dots, headline on a red ribbon banner sliding in, spinning paper gears.
 */
object CollageMotionKit {

    enum class Look { DIORAMA, NEWSPRINT_POSTER, TITLE_CARD, RIBBON }

    private val landKeys = listOf(
        "forest", "jungle", "tree", "mountain", "river", "village", "valley", "island", "land", "farm",
        "coffee", "tea", "plant", "nature", "ancient", "discovered", "country", "kingdom", "desert", "lake", "wild"
    )
    private val steamKeys = listOf("coffee", "tea", "steam", "smoke", "cook", "boil", "hot ", "brew", "kettle", "soup")

    fun lookFor(scene: SceneBeat, sceneIndex: Int): Look {
        Look.entries.firstOrNull { it.name == scene.style.collageLook }?.let { return it }
        val t = "${scene.headline} ${scene.line}".lowercase()
        return when {
            sceneIndex == 0 -> Look.TITLE_CARD
            landKeys.any { t.contains(it) } -> Look.DIORAMA
            sceneIndex % 3 == 1 -> Look.NEWSPRINT_POSTER
            sceneIndex % 3 == 2 -> Look.RIBBON
            else -> Look.DIORAMA
        }
    }

    // ---------------------------------------------------------------- backgrounds

    fun drawBackground(
        canvas: Canvas, width: Int, height: Int, theme: VoxTheme, scene: SceneBeat, sceneIndex: Int,
        look: Look, progress: Float, posterStep: Int, elapsedMs: Long, unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        when (look) {
            Look.DIORAMA -> {
                PaperCollageSceneryRenderer.drawPaperCollageWorld(canvas, width, height, theme, scene, sceneIndex, progress, posterStep, unit)
                drawSideForest(canvas, w, h, progress, posterStep, unit)
            }
            Look.NEWSPRINT_POSTER -> {
                canvas.drawColor(0xFFC8102E.toInt())
                drawPaperGrain(canvas, width, height, scene.id, unit)
                drawNewsprintStrip(canvas, w, 0f, h * 0.10f, top = true, seed = scene.id, unit = unit)
                drawNewsprintStrip(canvas, w, h * 0.90f, h * 0.10f, top = false, seed = scene.id + 7, unit = unit)
            }
            Look.TITLE_CARD -> {
                canvas.drawColor(0xFFE8533A.toInt())
                drawPaperGrain(canvas, width, height, scene.id, unit)
            }
            Look.RIBBON -> {
                canvas.drawColor(0xFFF4ECDC.toInt())
                drawPaperGrain(canvas, width, height, scene.id, unit)
                drawStarsAndDots(canvas, w, h, posterStep, scene.id, unit)
                drawGear(canvas, w * 0.12f, h * 0.70f, 70f * unit, elapsedMs / 22f, 0xFFD93829.toInt(), unit)
                drawGear(canvas, w * 0.90f, h * 0.30f, 48f * unit, -elapsedMs / 16f, 0xFFF2A93B.toInt(), unit)
            }
        }
    }

    /** Front-layer motion that sits over the hero: confetti, steam. */
    fun drawForeground(
        canvas: Canvas, width: Int, height: Int, scene: SceneBeat, look: Look,
        elapsedMs: Long, posterStep: Int, unit: Float
    ) {
        val t = "${scene.headline} ${scene.line}".lowercase()
        val celebratory = listOf("celebrat", "party", "birthday", "confetti", "festival", "won ", "winner", "victory").any { t.contains(it) }
        if (look == Look.TITLE_CARD && celebratory) drawFallingConfetti(canvas, width.toFloat(), height.toFloat(), elapsedMs, scene.id, unit)
        if (steamKeys.any { t.contains(it) }) drawPaperSteam(canvas, width * 0.5f, height * 0.42f, elapsedMs, unit)
    }

    // ---------------------------------------------------------------- headline variants

    /** Big torn paper sheet with the headline (used as the hero when the hook has no photo). */
    fun drawTitleSheet(canvas: Canvas, bounds: RectF, headline: String, elapsedMs: Long, progress: Float, unit: Float, typeface: Typeface?) {
        val pop = springOvershoot((elapsedMs / 420f).coerceIn(0f, 1f))
        val push = 1f + 0.06f * progress
        val sw = bounds.width() * 0.86f
        val sh = min(bounds.height() * 0.86f, sw * 1.05f)
        canvas.save()
        canvas.translate(bounds.centerX(), bounds.centerY())
        canvas.rotate(-2.2f)
        canvas.scale(pop * push, pop * push)
        val r = RectF(-sw / 2f, -sh / 2f, sw / 2f, sh / 2f)
        canvas.drawPath(tornRect(RectF(r.left + 8f * unit, r.top + 10f * unit, r.right + 8f * unit, r.bottom + 10f * unit), 11, unit), fill(0x55000000))
        canvas.drawPath(tornRect(r, 7, unit), fill(0xFFF6EFDF.toInt()))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textAlign = Paint.Align.CENTER
            this.typeface = typeface ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        val lines = wrapFitted(p, headline.uppercase().ifBlank { "WHAT IF?" }, sw * 0.82f, sh * 0.80f, 150f * unit)
        val lh = p.fontSpacing * 0.92f
        var y = -lh * (lines.size - 1) / 2f - (p.ascent() + p.descent()) / 2f
        lines.forEachIndexed { i, line -> drawKineticLine(canvas, line, 0f, y, p, elapsedMs, startMs = 200L + i * 180L, staggerMs = 90L); y += lh }
        canvas.restore()
    }

    /** Red ribbon banner with notched ends sliding in from the left (replaces the masthead). */
    fun drawRibbonBanner(canvas: Canvas, width: Int, topY: Float, headline: String, elapsedMs: Long, unit: Float, typeface: Typeface?, typewriter: Boolean = false) {
        val slide = easeOutCubic((elapsedMs / 450f).coerceIn(0f, 1f))
        val bw = width * 0.86f
        val bh = 92f * unit
        val left = (width - bw) / 2f - (1f - slide) * width
        val notch = 26f * unit
        val path = Path().apply {
            moveTo(left - notch, topY); lineTo(left + bw + notch, topY)
            lineTo(left + bw, topY + bh / 2f); lineTo(left + bw + notch, topY + bh)
            lineTo(left - notch, topY + bh); lineTo(left, topY + bh / 2f); close()
        }
        canvas.save()
        canvas.rotate(-2.5f, width / 2f, topY + bh / 2f)
        canvas.save(); canvas.translate(6f * unit, 8f * unit); canvas.drawPath(path, fill(0x55000000)); canvas.restore()
        canvas.drawPath(path, fill(0xFFD62828.toInt()))
        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt(); strokeWidth = 3f * unit }
        var x = left
        while (x < left + bw) { canvas.drawLine(x, topY + 8f * unit, x + 10f * unit, topY + 8f * unit, dash); canvas.drawLine(x, topY + bh - 8f * unit, x + 10f * unit, topY + bh - 8f * unit, dash); x += 22f * unit }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFF8EC.toInt()
            textAlign = Paint.Align.CENTER
            this.typeface = typeface ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        FrameLayoutEngine.fitTextSize(p, headline.uppercase(), bw * 0.9f, 62f * unit, 24f * unit)
        val text = FrameLayoutEngine.ellipsizeToFit(p, headline.uppercase(), bw * 0.9f)
        val baseline = topY + bh / 2f - (p.ascent() + p.descent()) / 2f
        if (typewriter) {
            drawTypewriterLine(canvas, text, left + bw / 2f, baseline, p, elapsedMs, RetentionMotionKit.TYPE_START_MS, RetentionMotionKit.TYPE_CHAR_MS)
        } else {
            drawKineticLine(canvas, text, left + bw / 2f, baseline, p, elapsedMs, startMs = 380L)
        }
        canvas.restore()
    }

    /** Small sticker copies of the scene's paper prop drifting around the hero (the "beans around the bottle" look). */
    fun drawPropScatter(canvas: Canvas, around: RectF, scene: SceneBeat, theme: VoxTheme, elapsedMs: Long, posterStep: Int, unit: Float) {
        val prop = PaperCutoutPropLibrary.resolvePropForScene(scene, theme)
        val spots = listOf(0.05f to 0.12f, 0.92f to 0.18f, 0.02f to 0.78f, 0.95f to 0.70f, 0.50f to 0.98f)
        val size = min(around.width(), around.height()) * 0.20f
        spots.forEachIndexed { i, (fx, fy) ->
            val local = ((elapsedMs - 200L - i * 140L) / 1000f).coerceAtLeast(0f)
            if (local <= 0f) return@forEachIndexed
            val driftX = sin(local * 0.9f + i).toFloat() * 10f * unit
            val driftY = cos(local * 0.7f + i * 2).toFloat() * 12f * unit
            val cx = around.left + around.width() * fx + driftX
            val cy = around.top + around.height() * fy + driftY
            val b = RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
            canvas.save()
            canvas.rotate((i * 37f + posterStep * 1.5f) % 360f - 180f, cx, cy)
            PaperCutoutPropLibrary.drawPropCutout(canvas, b, prop, (local / 1.5f).coerceIn(0f, 1f), 0f, unit * 0.45f, theme.accentHex)
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------- decor primitives

    private fun drawSideForest(canvas: Canvas, w: Float, h: Float, progress: Float, posterStep: Int, unit: Float) {
        val sway = sin(posterStep * 0.5).toFloat() * 1.5f
        val drift = (progress - 0.5f) * 40f * unit
        // pines enter from the sides with parallax, leafy trees in front
        drawPine(canvas, w * 0.06f - drift, h * 0.90f, 150f * unit, 0xFF0E7490.toInt(), sway, unit)
        drawPine(canvas, w * 0.17f - drift * 0.8f, h * 0.93f, 120f * unit, 0xFF2F855A.toInt(), -sway, unit)
        drawPine(canvas, w * 0.94f + drift, h * 0.90f, 160f * unit, 0xFF0E7490.toInt(), -sway, unit)
        drawPine(canvas, w * 0.83f + drift * 0.8f, h * 0.94f, 115f * unit, 0xFF38A169.toInt(), sway, unit)
        drawLeafyTree(canvas, w * 0.02f - drift * 1.3f, h * 0.99f, 120f * unit, 0xFF1F8A70.toInt(), sway, unit)
        drawLeafyTree(canvas, w * 0.98f + drift * 1.3f, h * 0.99f, 130f * unit, 0xFF2C7A7B.toInt(), -sway, unit)
    }

    private fun drawPine(canvas: Canvas, x: Float, baseY: Float, size: Float, color: Int, sway: Float, unit: Float) {
        canvas.save()
        canvas.rotate(sway, x, baseY)
        canvas.drawRect(x - size * 0.06f, baseY - size * 0.25f, x + size * 0.06f, baseY, fill(0xFF6B4226.toInt()))
        for (k in 0 until 3) {
            val top = baseY - size * (1.3f - k * 0.32f)
            val bot = baseY - size * (0.55f - k * 0.30f)
            val half = size * (0.32f + k * 0.12f)
            val tri = Path().apply { moveTo(x, top); lineTo(x + half, bot); lineTo(x - half, bot); close() }
            canvas.save(); canvas.translate(4f * unit, 5f * unit); canvas.drawPath(tri, fill(0x44000000)); canvas.restore()
            canvas.drawPath(tri, fill(color))
        }
        canvas.restore()
    }

    private fun drawLeafyTree(canvas: Canvas, x: Float, baseY: Float, size: Float, color: Int, sway: Float, unit: Float) {
        canvas.save()
        canvas.rotate(sway * 0.6f, x, baseY)
        canvas.drawRect(x - size * 0.08f, baseY - size * 0.6f, x + size * 0.08f, baseY, fill(0xFF6B4226.toInt()))
        val crown = Path().apply {
            for (i in 0 until 10) {
                val a = i * 2 * PI / 10
                val r = size * (if (i % 2 == 0) 0.55f else 0.42f)
                val px = x + cos(a).toFloat() * r
                val py = baseY - size * 0.95f + sin(a).toFloat() * r
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        canvas.save(); canvas.translate(5f * unit, 6f * unit); canvas.drawPath(crown, fill(0x44000000)); canvas.restore()
        canvas.drawPath(crown, fill(color))
        canvas.restore()
    }

    private fun drawPaperSteam(canvas: Canvas, cx: Float, baseY: Float, elapsedMs: Long, unit: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEEF6EFDF.toInt(); style = Paint.Style.STROKE; strokeWidth = 16f * unit; strokeCap = Paint.Cap.ROUND
        }
        val shadow = Paint(p).apply { color = 0x33000000 }
        for (k in 0 until 3) {
            val phase = ((elapsedMs / 1600f) + k / 3f) % 1f
            val x0 = cx + (k - 1) * 90f * unit
            val y0 = baseY - phase * 260f * unit
            p.alpha = ((1f - phase) * 238).toInt()
            val path = Path().apply {
                moveTo(x0, y0)
                for (s in 1..4) {
                    val yy = y0 - s * 28f * unit
                    lineTo(x0 + sin((s + elapsedMs / 300.0)).toFloat() * 14f * unit, yy)
                }
            }
            canvas.save(); canvas.translate(4f * unit, 4f * unit); canvas.drawPath(path, shadow); canvas.restore()
            canvas.drawPath(path, p)
        }
    }

    private fun drawFallingConfetti(canvas: Canvas, w: Float, h: Float, elapsedMs: Long, seed: Int, unit: Float) {
        val colors = intArrayOf(0xFFF6EFDF.toInt(), 0xFFF2A93B.toInt(), 0xFFE0E0D0.toInt(), 0xFFB5651D.toInt())
        for (i in 0 until 18) {
            val rx = ((i * 7919 + seed * 104729) % 1000) / 1000f
            val speed = 0.10f + ((i * 31) % 7) * 0.02f
            val y = ((elapsedMs / 1000f * speed + i / 18f) % 1.1f) * h - 40f * unit
            val x = rx * w + sin(elapsedMs / 500.0 + i).toFloat() * 20f * unit
            canvas.save()
            canvas.rotate((elapsedMs / 6f + i * 47) % 360f, x, y)
            canvas.drawRect(x - 14f * unit, y - 7f * unit, x + 14f * unit, y + 7f * unit, fill(colors[i % colors.size]))
            canvas.restore()
        }
    }

    private fun drawNewsprintStrip(canvas: Canvas, w: Float, y: Float, sh: Float, top: Boolean, seed: Int, unit: Float) {
        val r = RectF(-10f * unit, y, w + 10f * unit, y + sh)
        canvas.drawPath(tornRect(r, seed, unit), fill(0xFFEDE6D6.toInt()))
        val ink = Paint().apply { color = 0x66333333; strokeWidth = 2f * unit }
        var ly = y + 14f * unit
        while (ly < y + sh - 8f * unit) { canvas.drawLine(10f * unit, ly, w - 10f * unit, ly, ink); ly += 9f * unit }
        // halftone block + headline bar + mustard chevron + masking tape
        val dot = fill(0xAA222222.toInt())
        val bx = w * (if (top) 0.62f else 0.10f)
        var dy = y + 10f * unit
        while (dy < y + sh - 6f * unit) { var dx = bx; while (dx < bx + w * 0.22f) { canvas.drawCircle(dx, dy, 3f * unit, dot); dx += 9f * unit }; dy += 9f * unit }
        canvas.drawRect(w * 0.08f, y + sh * 0.18f, w * 0.40f, y + sh * 0.42f, fill(0xFF1A1A1A.toInt()))
        val chev = Path().apply { val cx = w * 0.48f; val cy = y + sh * (if (top) 0.85f else 0.15f); moveTo(cx - 40f * unit, cy); lineTo(cx, cy - 22f * unit); lineTo(cx + 40f * unit, cy); close() }
        canvas.drawPath(chev, fill(0xFFE0A526.toInt()))
        canvas.save()
        canvas.rotate(if (top) -8f else 7f, w * 0.80f, y + sh * 0.5f)
        canvas.drawRect(w * 0.72f, y + sh * 0.30f, w * 0.90f, y + sh * 0.62f, fill(0x99F5F0E1.toInt()))
        canvas.restore()
    }

    private fun drawStarsAndDots(canvas: Canvas, w: Float, h: Float, posterStep: Int, seed: Int, unit: Float) {
        val colors = intArrayOf(0xFFD93829.toInt(), 0xFFF2A93B.toInt(), 0xFF1F2937.toInt())
        for (i in 0 until 14) {
            val x = ((i * 7919 + seed * 31) % 1000) / 1000f * w
            val y = ((i * 104729 + seed * 17) % 1000) / 1000f * h
            val bob = sin(posterStep * 0.4 + i).toFloat() * 4f * unit
            if (i % 2 == 0) drawStar(canvas, x, y + bob, (10f + i % 3 * 5f) * unit, colors[i % 3])
            else canvas.drawCircle(x, y + bob, (5f + i % 3 * 3f) * unit, fill(colors[i % 3]))
        }
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Path()
        for (i in 0 until 10) {
            val a = -PI / 2 + i * PI / 5
            val rr = if (i % 2 == 0) r else r * 0.45f
            val x = cx + cos(a).toFloat() * rr
            val y = cy + sin(a).toFloat() * rr
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        canvas.drawPath(p, fill(color))
    }

    private fun drawGear(canvas: Canvas, cx: Float, cy: Float, r: Float, rotDeg: Float, color: Int, unit: Float) {
        canvas.save()
        canvas.rotate(rotDeg, cx, cy)
        val teeth = 12
        val p = Path()
        for (i in 0 until teeth * 2) {
            val a = i * PI / teeth
            val rr = if (i % 2 == 0) r else r * 0.82f
            val x = cx + cos(a).toFloat() * rr
            val y = cy + sin(a).toFloat() * rr
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        canvas.save(); canvas.translate(4f * unit, 5f * unit); canvas.drawPath(p, fill(0x44000000)); canvas.restore()
        canvas.drawPath(p, fill(color))
        canvas.drawCircle(cx, cy, r * 0.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x66000000; style = Paint.Style.STROKE; strokeWidth = 3f * unit })
        canvas.drawCircle(cx, cy, r * 0.14f, fill(0xFFF4ECDC.toInt()))
        canvas.restore()
    }

    private fun drawPaperGrain(canvas: Canvas, width: Int, height: Int, seedBase: Int, unit: Float) {
        val dark = Paint().apply { color = 0x12000000 }
        val light = Paint().apply { color = 0x14FFFFFF }
        var seed = seedBase * 9973 + 17
        for (i in 0 until 120) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val x = (seed % width).toFloat()
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val y = (seed % height).toFloat()
            canvas.drawCircle(x, y, (1.4f + i % 3) * unit, if (i % 2 == 0) dark else light)
        }
    }

    /**
     * Kinetic typography: draws [text] centered at [cx] with each word popping in one after another
     * (stagger + overshoot), starting at [startMs]. Falls back to static once every word has landed.
     */
    fun drawKineticLine(canvas: Canvas, text: String, cx: Float, baseline: Float, paint: Paint, elapsedMs: Long, startMs: Long = 120L, staggerMs: Long = 70L) {
        val words = text.split(' ').filter { it.isNotEmpty() }
        val lastLand = startMs + staggerMs * words.size + 300L
        if (elapsedMs >= lastLand || words.size <= 1 && elapsedMs >= startMs + 300L) {
            canvas.drawText(text, cx, baseline, paint); return
        }
        val align = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        val space = kotlin.math.max(paint.measureText(" ") * 1.38f, paint.textSize * 0.30f)
        val widths = words.map { paint.measureText(it) }
        var x = cx - (widths.sum() + space * (words.size - 1)) / 2f
        val midY = baseline + (paint.ascent() + paint.descent()) / 2f
        words.forEachIndexed { i, word ->
            val t = ((elapsedMs - startMs - i * staggerMs) / 300f).coerceIn(0f, 1f)
            if (t > 0f) {
                val sc = springOvershoot(t)
                canvas.save()
                canvas.translate(x + widths[i] / 2f, midY)
                canvas.scale(sc, sc)
                canvas.rotate((1f - t) * -8f)
                canvas.drawText(word, -widths[i] / 2f, baseline - midY, paint)
                canvas.restore()
            }
            x += widths[i] + space
        }
        paint.textAlign = align
    }

    /** Typewriter reveal: letters appear one by one (text never shifts), block cursor blinks a few times. */
    fun drawTypewriterLine(canvas: Canvas, text: String, cx: Float, baseline: Float, paint: Paint, elapsedMs: Long, startMs: Long, charMs: Long) {
        if (elapsedMs < startMs) return
        val n = (((elapsedMs - startMs) / charMs) + 1).toInt().coerceAtMost(text.length)
        val align = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        val x0 = cx - paint.measureText(text) / 2f
        val shown = text.substring(0, n)
        canvas.drawText(shown, x0, baseline, paint)
        val doneAt = startMs + text.length * charMs
        val blinkOn = (elapsedMs / 220L) % 2L == 0L
        if (elapsedMs < doneAt + 1_300L && (elapsedMs < doneAt || blinkOn)) {
            val cxCursor = x0 + paint.measureText(shown) + paint.textSize * 0.08f
            canvas.drawRect(cxCursor, baseline + paint.ascent() * 0.85f, cxCursor + paint.textSize * 0.42f, baseline + paint.descent() * 0.4f, paint)
        }
        paint.textAlign = align
    }

    // ---------------------------------------------------------------- helpers

    private fun tornRect(r: RectF, seed: Int, unit: Float): Path {
        var s = seed * 7 + 3
        fun jit(): Float { s = (s * 1103515245 + 12345) and 0x7fffffff; return ((s % 100) / 100f - 0.5f) * 9f * unit }
        val step = 22f * unit
        return Path().apply {
            moveTo(r.left, r.top)
            var x = r.left; while (x < r.right) { x += step; lineTo(x.coerceAtMost(r.right), r.top + jit()) }
            var y = r.top; while (y < r.bottom) { y += step; lineTo(r.right + jit(), y.coerceAtMost(r.bottom)) }
            x = r.right; while (x > r.left) { x -= step; lineTo(x.coerceAtLeast(r.left), r.bottom + jit()) }
            y = r.bottom; while (y > r.top) { y -= step; lineTo(r.left + jit(), y.coerceAtLeast(r.top)) }
            close()
        }
    }

    /** Greedy word wrap, shrinking the text size until the block fits [maxW] x [maxH]. */
    private fun wrapFitted(p: Paint, text: String, maxW: Float, maxH: Float, startSize: Float): List<String> {
        var size = startSize
        while (true) {
            p.textSize = size
            val lines = mutableListOf<String>()
            var cur = ""
            for (word in text.split(Regex("\\s+"))) {
                val next = if (cur.isEmpty()) word else "$cur $word"
                if (p.measureText(next) <= maxW || cur.isEmpty()) cur = next else { lines += cur; cur = word }
            }
            if (cur.isNotEmpty()) lines += cur
            val fits = lines.size * p.fontSpacing * 0.92f <= maxH && lines.all { p.measureText(it) <= maxW }
            if (fits || size < 24f) return lines
            size *= 0.9f
        }
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun easeOutCubic(t: Float): Float { val u = 1f - t; return 1f - u * u * u }

    private fun springOvershoot(t: Float): Float {
        if (t >= 1f) return 1f
        return (1f + 2.7f * (t - 1f) * (t - 1f) * (t - 1f) + 1.7f * (t - 1f) * (t - 1f)).coerceAtLeast(0f)
    }
}
