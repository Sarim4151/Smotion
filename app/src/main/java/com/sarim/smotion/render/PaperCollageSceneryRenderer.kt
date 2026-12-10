package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Tactile Paper-Cutout Collage Scenery Renderer (inspired by Vox / Johnny Harris editorial craft).
 * Renders warm saturated paper-craft worlds with:
 * - Multi-stop mustard-gold / kraft / midnight paper backdrop & subtle fiber texture
 * - Vintage torn-newspaper scraps peeking from corners with real drop shadows
 * - Parallax layered paper-cut mountains, rolling hills, ocean waves, or planetary horizons
 * - Animated 12 fps floating paper clouds, Bauhaus geometric cutouts (red/teal/gold triangles & dots)
 * - Torn-newspaper masthead banner for the headline (no debug "SCENE X/Y" text!)
 * - Circular vintage paper seal badge in the top-right corner for channel branding
 */
object PaperCollageSceneryRenderer {

    private data class CollagePalette(
        val bgCenter: Int,
        val bgEdge: Int,
        val mountainBack: Int,
        val mountainMid: Int,
        val mountainFront: Int,
        val snowCap: Int,
        val accentRed: Int,
        val accentTeal: Int,
        val accentGold: Int,
        val newsprint: Int,
        val newsprintInk: Int
    )

    private fun paletteFor(theme: VoxTheme, sceneIndex: Int): CollagePalette {
        return when (theme) {
            VoxTheme.EDITORIAL_DARK -> if (sceneIndex % 2 == 0) {
                CollagePalette(
                    bgCenter = 0xFFE8B93B.toInt(), // Warm editorial mustard-gold (classic Vox collage!)
                    bgEdge = 0xFFC58E1E.toInt(),
                    mountainBack = 0xFF145369.toInt(),
                    mountainMid = 0xFF0E7490.toInt(),
                    mountainFront = 0xFF0F3D3E.toInt(),
                    snowCap = 0xFFF7F2E4.toInt(),
                    accentRed = 0xFFD93829.toInt(),
                    accentTeal = 0xFF0D9488.toInt(),
                    accentGold = 0xFFFACC15.toInt(),
                    newsprint = 0xFFF4ECDC.toInt(),
                    newsprintInk = 0xFF1E1B18.toInt()
                )
            } else {
                CollagePalette(
                    bgCenter = 0xFF1E2B3E.toInt(), // Deep editorial slate-indigo for contrast scenes
                    bgEdge = 0xFF0D1522.toInt(),
                    mountainBack = 0xFF284B63.toInt(),
                    mountainMid = 0xFF1B6B7A.toInt(),
                    mountainFront = 0xFF143A4A.toInt(),
                    snowCap = 0xFFE2E8F0.toInt(),
                    accentRed = 0xFFEF4444.toInt(),
                    accentTeal = 0xFF2DD4BF.toInt(),
                    accentGold = 0xFFFACC15.toInt(),
                    newsprint = 0xFFF5EFE0.toInt(),
                    newsprintInk = 0xFF18181B.toInt()
                )
            }
            VoxTheme.COBALT_ZINE -> CollagePalette(
                bgCenter = 0xFF12365E.toInt(),
                bgEdge = 0xFF071A33.toInt(),
                mountainBack = 0xFF1D4E89.toInt(),
                mountainMid = 0xFF0077B6.toInt(),
                mountainFront = 0xFF0A2E4D.toInt(),
                snowCap = 0xFFE0F2FE.toInt(),
                accentRed = 0xFFF97316.toInt(),
                accentTeal = 0xFF38BDF8.toInt(),
                accentGold = 0xFFFDE047.toInt(),
                newsprint = 0xFFEDF6FF.toInt(),
                newsprintInk = 0xFF0B1F3A.toInt()
            )
            VoxTheme.MYTHOLOGY_GOLD -> CollagePalette(
                bgCenter = 0xFF3E2716.toInt(), // Ancient golden-bronze temple twilight
                bgEdge = 0xFF1A0F08.toInt(),
                mountainBack = 0xFF5C3A1E.toInt(),
                mountainMid = 0xFF432814.toInt(),
                mountainFront = 0xFF26150A.toInt(),
                snowCap = 0xFFFDE68A.toInt(),
                accentRed = 0xFFDC2626.toInt(),
                accentTeal = 0xFFD97706.toInt(),
                accentGold = 0xFFFACC15.toInt(),
                newsprint = 0xFFF6E7C1.toInt(),
                newsprintInk = 0xFF29180B.toInt()
            )
            VoxTheme.COMIC_POP -> CollagePalette(
                bgCenter = 0xFF2563EB.toInt(), // Vibrant superhero comic halftone blue
                bgEdge = 0xFF1E3A8A.toInt(),
                mountainBack = 0xFF0F172A.toInt(),
                mountainMid = 0xFF1E293B.toInt(),
                mountainFront = 0xFF090D16.toInt(),
                snowCap = 0xFFFACC15.toInt(),
                accentRed = 0xFFEF4444.toInt(),
                accentTeal = 0xFF38BDF8.toInt(),
                accentGold = 0xFFFACC15.toInt(),
                newsprint = 0xFFFFFBEB.toInt(),
                newsprintInk = 0xFF09090B.toInt()
            )
            else -> CollagePalette(
                bgCenter = 0xFFECD06F.toInt(), // Rich warm parchment-mustard paper
                bgEdge = 0xFFD3A43B.toInt(),
                mountainBack = 0xFF1A5E63.toInt(),
                mountainMid = 0xFF028090.toInt(),
                mountainFront = 0xFF114B5F.toInt(),
                snowCap = 0xFFFAF6EB.toInt(),
                accentRed = 0xFFD62828.toInt(),
                accentTeal = 0xFF00A896.toInt(),
                accentGold = 0xFFFFC300.toInt(),
                newsprint = 0xFFF7F0DF.toInt(),
                newsprintInk = 0xFF1C1917.toInt()
            )
        }
    }

    /**
     * Draws the full-bleed tactile paper-cutout background world with parallax layers,
     * vintage newspaper scraps, paper-cut mountains/horizon, floating clouds, and Bauhaus shapes.
     */
    fun drawPaperCollageWorld(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        posterStep: Int,
        unit: Float
    ) {
        val pal = paletteFor(theme, sceneIndex)
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Rich warm kraft/editorial paper radial gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.50f, h * 0.42f, max(w, h) * 0.80f,
                pal.bgCenter, pal.bgEdge, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle tactile paper fiber speckles (static per scene seed so it feels like real cardstock)
        val fiberDark = Paint().apply { color = 0x14000000 }
        val fiberLight = Paint().apply { color = 0x16FFFFFF }
        var seed = (scene.id * 9973 + 31)
        for (i in 0 until 110) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val fx = (seed % width).toFloat()
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val fy = (seed % height).toFloat()
            canvas.drawCircle(fx, fy, (1.5f + (i % 3) * 0.8f) * unit, if (i % 2 == 0) fiberDark else fiberLight)
        }

        // 1b. Genre-specific atmospheric texture (Comic Ben-Day halftone dots & speed lines OR Mythology golden embers)
        if (theme == VoxTheme.COMIC_POP) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26000000 }
            val step = (38f * unit).coerceAtLeast(14f)
            var gy = step * 0.5f
            while (gy < h) {
                var gx = step * 0.5f
                while (gx < w) {
                    canvas.drawCircle(gx, gy, 5.5f * unit, dotPaint)
                    gx += step
                }
                gy += step
            }
            // Radial comic action lines around edges
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF; strokeWidth = 4f * unit }
            for (k in 0 until 24) {
                val ang = (k * 15.0 + posterStep * 1.2) * PI / 180.0
                canvas.drawLine(
                    w * 0.5f + cos(ang).toFloat() * min(w, h) * 0.36f,
                    h * 0.45f + sin(ang).toFloat() * min(w, h) * 0.36f,
                    w * 0.5f + cos(ang).toFloat() * max(w, h) * 0.90f,
                    h * 0.45f + sin(ang).toFloat() * max(w, h) * 0.90f,
                    rayPaint
                )
            }
        } else if (theme == VoxTheme.MYTHOLOGY_GOLD) {
            // Drifting golden embers & constellation stars
            val ember = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FACC15.toInt() }
            for (k in 0 until 28) {
                val ex = ((k * 137 + scene.id * 43) % width).toFloat()
                val ey = ((h - ((progress * h * 0.6f + k * 79f) % h))).coerceIn(0f, h)
                canvas.drawCircle(ex, ey, (2.5f + (k % 3) * 1.6f) * unit, ember)
            }
        }

        // 2. Vintage torn newspaper clipping peeking from the bottom-left / top-right corners
        drawTornNewsprintScrap(canvas, w * 0.02f, h * 0.64f, w * 0.34f, h * 0.24f, -7f, pal, unit)
        drawTornNewsprintScrap(canvas, w * 0.68f, h * 0.60f, w * 0.34f, h * 0.24f, 6f, pal, unit)

        // 3. Soft floating paper-cutout clouds drifting gently with parallax
        val cloudDrift = (progress - 0.5f) * 60f * unit
        val bob = sin(posterStep * 0.45).toFloat() * 5f * unit
        drawPaperCloud(canvas, w * 0.20f + cloudDrift, h * 0.27f + bob, 95f * unit, pal.newsprint, unit)
        drawPaperCloud(canvas, w * 0.82f - cloudDrift * 0.7f, h * 0.24f - bob, 78f * unit, pal.newsprint, unit)

        // 4. Layered paper-cut mountain range / horizon with soft drop shadows & snow caps
        val parallaxBack = (progress - 0.5f) * 28f * unit
        val parallaxMid = (progress - 0.5f) * 52f * unit
        val parallaxFront = (progress - 0.5f) * 76f * unit
        val horizonBaseY = h * 0.88f

        drawPaperMountainLayer(
            canvas = canvas,
            width = w,
            baseY = horizonBaseY,
            peaks = listOf(0.05f to 0.34f, 0.28f to 0.44f, 0.56f to 0.39f, 0.84f to 0.46f, 1.05f to 0.33f),
            offsetX = parallaxBack,
            fillColor = pal.mountainBack,
            snowColor = pal.snowCap,
            drawSnow = true,
            unit = unit
        )
        drawPaperMountainLayer(
            canvas = canvas,
            width = w,
            baseY = h * 0.94f,
            peaks = listOf(-0.05f to 0.24f, 0.20f to 0.32f, 0.48f to 0.26f, 0.76f to 0.34f, 1.06f to 0.25f),
            offsetX = parallaxMid,
            fillColor = pal.mountainMid,
            snowColor = pal.snowCap,
            drawSnow = false,
            unit = unit
        )
        // Subtle foreground paper-cut hill band at very bottom (provides dark contrast bed for floating captions!)
        drawPaperMountainLayer(
            canvas = canvas,
            width = w,
            baseY = h + 10f * unit,
            peaks = listOf(-0.04f to 0.14f, 0.24f to 0.19f, 0.54f to 0.15f, 0.82f to 0.20f, 1.06f to 0.14f),
            offsetX = parallaxFront,
            fillColor = pal.mountainFront,
            snowColor = pal.snowCap,
            drawSnow = false,
            unit = unit
        )

        // 5. Floating 12 fps Bauhaus paper-cut geometric accents (crimson triangles, teal circles, gold dots)
        val triBob = sin(posterStep * 0.7 + sceneIndex).toFloat() * 8f * unit
        val triRot = posterStep * 2.5f
        drawPaperTriangle(canvas, w * 0.10f, h * 0.22f + triBob, 26f * unit, triRot, pal.accentRed, unit)
        drawPaperTriangle(canvas, w * 0.91f, h * 0.46f - triBob, 22f * unit, -triRot * 0.8f, pal.accentTeal, unit)
        drawPaperDot(canvas, w * 0.14f, h * 0.26f - triBob * 0.6f, 12f * unit, pal.accentTeal, unit)
        drawPaperDot(canvas, w * 0.87f, h * 0.29f + triBob * 0.7f, 10f * unit, pal.accentRed, unit)
        drawPaperDot(canvas, w * 0.08f, h * 0.50f + triBob * 0.5f, 9f * unit, pal.accentGold, unit)
    }

    /**
     * Draws a tactile torn-newspaper masthead banner at the top of the frame for the headline,
     * replacing the sterile yellow bar & debug "SCENE 1 / 8" label.
     */
    fun drawTornNewspaperMasthead(
        canvas: Canvas,
        width: Int,
        topY: Float,
        headline: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface?,
        typewriter: Boolean = false
    ): Float {
        val w = width.toFloat()
        val stripW = w * 0.86f
        val left = (w - stripW) / 2f
        val stripH = 92f * unit
        val bottom = topY + stripH

        val slide = (elapsedMs / 360f).coerceIn(0f, 1f)
        val ease = 1f - (1f - slide) * (1f - slide) * (1f - slide)
        val dy = (1f - ease) * -60f * unit

        canvas.save()
        canvas.translate(0f, dy)

        // Build jagged torn-paper bottom edge path
        val tornPath = Path().apply {
            moveTo(left, topY)
            lineTo(left + stripW, topY)
            lineTo(left + stripW, bottom - 8f * unit)
            val teeth = 26
            for (i in teeth downTo 0) {
                val tx = left + stripW * (i / teeth.toFloat())
                val jag = if (i % 2 == 0) 0f else (5f + (i * 7 % 5)) * unit
                lineTo(tx, bottom - jag)
            }
            close()
        }

        // Paper drop shadow
        canvas.save()
        canvas.translate(5f * unit, 8f * unit)
        canvas.drawPath(tornPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 })
        canvas.restore()

        // Newsprint paper body
        canvas.drawPath(tornPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5EFE0.toInt() })
        // Top editorial double rule line
        val ruleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F1D1A.toInt(); strokeWidth = 3f * unit }
        canvas.drawLine(left + 16f * unit, topY + 12f * unit, left + stripW - 16f * unit, topY + 12f * unit, ruleP)

        // Bold condensed editorial headline auto-fit inside strip
        val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF181614.toInt()
            textAlign = Paint.Align.CENTER
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val cleanHl = headline.uppercase()
        val maxW = stripW - 44f * unit
        FrameLayoutEngine.fitTextSize(hlPaint, cleanHl, maxW, 48f * unit, 22f * unit)
        val safeHl = FrameLayoutEngine.ellipsizeToFit(hlPaint, cleanHl, maxW)
        val fm = hlPaint.fontMetrics
        val baseline = topY + stripH * 0.56f - (fm.ascent + fm.descent) / 2f
        if (typewriter) {
            CollageMotionKit.drawTypewriterLine(canvas, safeHl, w / 2f, baseline, hlPaint, elapsedMs, RetentionMotionKit.TYPE_START_MS, RetentionMotionKit.TYPE_CHAR_MS)
        } else {
            CollageMotionKit.drawKineticLine(canvas, safeHl, w / 2f, baseline, hlPaint, elapsedMs, startMs = 300L)
        }

        canvas.restore()
        return bottom + 12f * unit
    }

    /**
     * Draws a circular vintage paper stamp badge in the top-right corner for channel branding
     * (like the circular seal in Vox/editorial paper-cut animations).
     */
    fun drawChannelStampBadge(
        canvas: Canvas,
        width: Int,
        topY: Float,
        channelName: String,
        wiggleDeg: Float,
        accentHex: Int,
        unit: Float,
        channelLogoBitmap: Bitmap? = null
    ) {
        if (channelName.isBlank()) return
        val r = 42f * unit
        val cx = width - 58f * unit
        val cy = topY + r + 4f * unit

        canvas.save()
        canvas.rotate(-8f + wiggleDeg * 0.8f, cx, cy)
        // Shadow
        canvas.drawCircle(cx + 4f * unit, cy + 5f * unit, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x50000000 })
        // Outer cream paper disc
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7F1E3.toInt() })
        // Crimson inner ring
        canvas.drawCircle(
            cx, cy, r - 6f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.5f * unit; color = 0xFFD62828.toInt() }
        )
        if (channelLogoBitmap != null && !channelLogoBitmap.isRecycled) {
            canvas.save()
            val clip = Path().apply { addCircle(cx, cy, r - 6f * unit, Path.Direction.CW) }
            canvas.clipPath(clip)
            val dst = RectF(cx - (r - 6f * unit), cy - (r - 6f * unit), cx + (r - 6f * unit), cy + (r - 6f * unit))
            canvas.drawBitmap(channelLogoBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            canvas.restore()
            return
        }
        // Monogram initials ("W?" for "What, If and Why?")
        val initials = channelName.split(Regex("[\\s,]+"))
            .filter { it.isNotBlank() }
            .take(3)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "W?" }
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1C1917.toInt()
            textSize = 24f * unit
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = txtP.fontMetrics
        canvas.drawText(initials, cx, cy - (fm.ascent + fm.descent) / 2f, txtP)
        // Tiny accent dot
        canvas.drawCircle(cx, cy + r * 0.48f, 3.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        canvas.restore()
    }

    private fun drawTornNewsprintScrap(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        rotDeg: Float,
        pal: CollagePalette,
        unit: Float
    ) {
        canvas.save()
        canvas.rotate(rotDeg, x + w / 2f, y + h / 2f)
        val r = RectF(x, y, x + w, y + h)
        canvas.drawRoundRect(RectF(r.left + 6f * unit, r.top + 8f * unit, r.right + 6f * unit, r.bottom + 8f * unit), 6f * unit, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3A000000 })
        canvas.drawRoundRect(r, 4f * unit, 4f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.newsprint })
        // Fake printed newspaper columns
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x331E1B18; strokeWidth = 3f * unit }
        var ly = y + 20f * unit
        while (ly < y + h - 14f * unit) {
            canvas.drawLine(x + 14f * unit, ly, x + w - 18f * unit, ly, lineP)
            ly += 12f * unit
        }
        canvas.restore()
    }

    private fun drawPaperCloud(canvas: Canvas, cx: Float, cy: Float, w: Float, color: Int, unit: Float) {
        val path = Path().apply {
            addOval(RectF(cx - w * 0.50f, cy - w * 0.16f, cx + w * 0.50f, cy + w * 0.22f), Path.Direction.CW)
            addCircle(cx - w * 0.18f, cy - w * 0.10f, w * 0.22f, Path.Direction.CW)
            addCircle(cx + w * 0.14f, cy - w * 0.14f, w * 0.26f, Path.Direction.CW)
        }
        canvas.save()
        canvas.translate(4f * unit, 6f * unit)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x33000000 })
        canvas.restore()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; alpha = 235 })
    }

    private fun drawPaperMountainLayer(
        canvas: Canvas,
        width: Float,
        baseY: Float,
        peaks: List<Pair<Float, Float>>,
        offsetX: Float,
        fillColor: Int,
        snowColor: Int,
        drawSnow: Boolean,
        unit: Float
    ) {
        val path = Path()
        path.moveTo(-120f * unit + offsetX, baseY + 60f * unit)
        peaks.forEach { (xf, hf) ->
            path.lineTo(width * xf + offsetX, baseY - width * hf)
        }
        path.lineTo(width + 120f * unit + offsetX, baseY + 60f * unit)
        path.close()

        // Paper-cut shadow behind ridge
        canvas.save()
        canvas.translate(0f, -6f * unit)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x35000000 })
        canvas.restore()

        // Main mountain cutout
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor })

        // Optional crisp snow caps on highest peaks (just like the white mountain peaks in reference clip!)
        if (drawSnow) {
            val snowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = snowColor }
            for (i in 1 until peaks.size - 1) {
                val px = width * peaks[i].first + offsetX
                val py = baseY - width * peaks[i].second
                val capH = 44f * unit
                val capW = 48f * unit
                val cap = Path().apply {
                    moveTo(px, py)
                    lineTo(px + capW, py + capH)
                    lineTo(px + capW * 0.35f, py + capH * 0.78f)
                    lineTo(px, py + capH * 1.05f)
                    lineTo(px - capW * 0.35f, py + capH * 0.78f)
                    lineTo(px - capW, py + capH)
                    close()
                }
                canvas.drawPath(cap, snowP)
            }
        }
    }

    private fun drawPaperTriangle(canvas: Canvas, cx: Float, cy: Float, r: Float, rotDeg: Float, color: Int, unit: Float) {
        val path = Path().apply {
            for (i in 0 until 3) {
                val a = Math.toRadians((i * 120.0) - 90.0)
                val x = cx + (cos(a) * r).toFloat()
                val y = cy + (sin(a) * r).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        canvas.save()
        canvas.rotate(rotDeg, cx, cy)
        canvas.save()
        canvas.translate(3f * unit, 5f * unit)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x44000000 })
        canvas.restore()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        canvas.restore()
    }

    private fun drawPaperDot(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, unit: Float) {
        canvas.drawCircle(cx + 2f * unit, cy + 4f * unit, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x40000000 })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    /**
     * Vox-style tilted vintage newspaper clipping zoom-in with an animated sweeping yellow highlighter
     * across the key fact/stat (adapts to Comic caption box in COMIC_POP and Scroll card in MYTHOLOGY_GOLD).
     */
    fun drawNewspaperClippingHighlighter(
        canvas: Canvas,
        rect: RectF,
        factText: String,
        sourceLabel: String,
        theme: VoxTheme,
        progress: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val enter = (progress / 0.18f).coerceIn(0f, 1f)
        val ease = 1f - (1f - enter) * (1f - enter) * (1f - enter)
        val sweep = ((progress - 0.16f) / 0.45f).coerceIn(0f, 1f)

        canvas.save()
        val tilt = when (theme) {
            VoxTheme.COMIC_POP -> -2.2f
            VoxTheme.MYTHOLOGY_GOLD -> 1.2f
            else -> -1.8f
        }
        canvas.translate(rect.centerX(), rect.centerY() + (1f - ease) * 45f * unit)
        canvas.rotate(tilt)
        canvas.scale(0.88f + 0.12f * ease, 0.88f + 0.12f * ease)

        val halfW = rect.width() * 0.48f
        val halfH = rect.height() * 0.46f
        val card = RectF(-halfW, -halfH, halfW, halfH)

        // Drop shadow
        canvas.drawRoundRect(
            RectF(card.left + 8f * unit, card.top + 10f * unit, card.right + 8f * unit, card.bottom + 10f * unit),
            10f * unit, 10f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x58000000 }
        )

        val bgColor = when (theme) {
            VoxTheme.MYTHOLOGY_GOLD -> 0xFFF6E7C1.toInt()
            VoxTheme.COMIC_POP -> 0xFFFFFBEB.toInt()
            else -> 0xFFF4ECDC.toInt()
        }
        canvas.drawRoundRect(card, 10f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        canvas.drawRoundRect(
            card, 10f * unit, 10f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (theme == VoxTheme.COMIC_POP) Color.BLACK else 0xFF292524.toInt()
                style = Paint.Style.STROKE
                strokeWidth = (if (theme == VoxTheme.COMIC_POP) 6f else 3.5f) * unit
            }
        )

        // Top editorial masthead rule
        val headerLabel = when (theme) {
            VoxTheme.MYTHOLOGY_GOLD -> sourceLabel.ifBlank { "ANCIENT CHRONICLE" }.uppercase()
            VoxTheme.COMIC_POP -> sourceLabel.ifBlank { "ISSUE #1 • FACT FILE" }.uppercase()
            else -> sourceLabel.ifBlank { "DOCUMENTARY ARCHIVE" }.uppercase()
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF78716C.toInt()
            textSize = 20f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(headerLabel.take(36), card.left + 20f * unit, card.top + 32f * unit, metaPaint)
        canvas.drawLine(
            card.left + 18f * unit, card.top + 42f * unit,
            card.right - 18f * unit, card.top + 42f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000; strokeWidth = 2f * unit }
        )

        // Sweeping translucent yellow/gold highlighter band across the key text
        val hlLeft = card.left + 22f * unit
        val hlMaxW = card.width() - 44f * unit
        val hlTop = card.centerY() - 22f * unit
        val hlBot = card.centerY() + 28f * unit
        if (sweep > 0.01f) {
            val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (theme == VoxTheme.COMIC_POP) 0xCCEF4444.toInt() else 0xCCFACC15.toInt()
            }
            canvas.drawRoundRect(RectF(hlLeft, hlTop, hlLeft + hlMaxW * sweep, hlBot), 6f * unit, 6f * unit, hlPaint)
        }

        // Auto-fitted bold fact text
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme == VoxTheme.COMIC_POP && sweep > 0.4f) Color.WHITE else 0xFF18181B.toInt()
            textAlign = Paint.Align.CENTER
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val cleanFact = factText.trim().ifBlank { "VERIFIED FACT" }
        var sz = 36f * unit
        textPaint.textSize = sz
        while (textPaint.measureText(cleanFact) > card.width() - 48f * unit && sz > 20f * unit) {
            sz -= 2f * unit
            textPaint.textSize = sz
        }
        canvas.drawText(cleanFact.take(48), 0f, card.centerY() + sz * 0.34f, textPaint)
        canvas.restore()
    }
}
