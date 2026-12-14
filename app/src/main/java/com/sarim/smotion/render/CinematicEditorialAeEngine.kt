package com.sarim.smotion.render

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.CameraMotionPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * v13.4.0 Cinematic Editorial (After Effects / Alight Motion Style) Render Engine:
 * 1. Curated 2-Color Luxury Cinema Palettes + clean ornate mandala/sunburst matte backdrops
 * 2. Smooth 30/60 FPS cubic-bezier speed-ramped camera pans & continuous parallax glides
 * 3. Mixed Condensed Serif + Glowing Gold Script typography sandwiched BEHIND the cutout subject
 * 4. True 3-plane Depth-of-Field foreground blurred botanical petals / floral bokeh framing
 * 5. Cohesive editorial color-matrix grading so cutouts belong naturally to the 2-color scene
 * 6. Speed-ramped Anamorphic Light-Leak Wipe, Radial Spin-Zoom Blur, Foreground Petal Wipe, and Whip-Blur Pan transitions
 */
object CinematicEditorialAeEngine {

    data class AePalette(
        val name: String,
        val bgDeep: Int,
        val bgMid: Int,
        val accentGold: Int,
        val accentLight: Int,
        val petalPrimary: Int,
        val petalSecondary: Int,
        val tintR: Float,
        val tintG: Float,
        val tintB: Float
    )

    private val palettes = listOf(
        // Midnight Moon (Deep Navy + Champagne Gold + Crimson Rose foreground)
        AePalette(
            name = "Midnight Moon",
            bgDeep = 0xFF070C1E.toInt(),
            bgMid = 0xFF132046.toInt(),
            accentGold = 0xFFF4D99B.toInt(),
            accentLight = 0xFFFFF5DE.toInt(),
            petalPrimary = 0xFF9E182B.toInt(),
            petalSecondary = 0xFFD93B52.toInt(),
            tintR = 0.96f, tintG = 0.98f, tintB = 1.06f
        ),
        // Royal Plum (Rich Plum + Ivory Gold + Bougainvillea Magenta petals)
        AePalette(
            name = "Royal Plum",
            bgDeep = 0xFF280B2C.toInt(),
            bgMid = 0xFF541C58.toInt(),
            accentGold = 0xFFF7E2B8.toInt(),
            accentLight = 0xFFFFF7EA.toInt(),
            petalPrimary = 0xFFB8257A.toInt(),
            petalSecondary = 0xFFE86AB5.toInt(),
            tintR = 1.04f, tintG = 0.96f, tintB = 1.03f
        ),
        // Velvet Crimson (Deep Editorial Crimson + Antique Gold + Warm Cream)
        AePalette(
            name = "Velvet Crimson",
            bgDeep = 0xFF420A12.toInt(),
            bgMid = 0xFF8C1D2C.toInt(),
            accentGold = 0xFFF2C97D.toInt(),
            accentLight = 0xFFFFF2D6.toInt(),
            petalPrimary = 0xFFD64550.toInt(),
            petalSecondary = 0xFFF4A261.toInt(),
            tintR = 1.08f, tintG = 0.97f, tintB = 0.93f
        ),
        // Burgundy Noir (Dark Maroon + Rose Gold + Sepia Sunburst)
        AePalette(
            name = "Burgundy Noir",
            bgDeep = 0xFF1F070E.toInt(),
            bgMid = 0xFF4F1422.toInt(),
            accentGold = 0xFFE9BA82.toInt(),
            accentLight = 0xFFFFEED9.toInt(),
            petalPrimary = 0xFF7A1525.toInt(),
            petalSecondary = 0xFFC44558.toInt(),
            tintR = 1.06f, tintG = 0.98f, tintB = 0.94f
        ),
        // Celestial Emerald (Deep Forest Teal + Burnished Gold)
        AePalette(
            name = "Celestial Emerald",
            bgDeep = 0xFF071A19.toInt(),
            bgMid = 0xFF133B36.toInt(),
            accentGold = 0xFFEBCA7A.toInt(),
            accentLight = 0xFFFFF6DE.toInt(),
            petalPrimary = 0xFF1F6F5B.toInt(),
            petalSecondary = 0xFFE8B86D.toInt(),
            tintR = 0.95f, tintG = 1.03f, tintB = 1.00f
        ),
        // Sepia Velvet (Warm Espresso + Parchment Gold)
        AePalette(
            name = "Sepia Velvet",
            bgDeep = 0xFF19100C.toInt(),
            bgMid = 0xFF3E261C.toInt(),
            accentGold = 0xFFF0D090.toInt(),
            accentLight = 0xFFFFF3DC.toInt(),
            petalPrimary = 0xFFA65A38.toInt(),
            petalSecondary = 0xFFE6B57E.toInt(),
            tintR = 1.07f, tintG = 1.01f, tintB = 0.91f
        )
    )

    fun paletteForScene(sceneIndex: Int): AePalette =
        palettes[((sceneIndex % palettes.size) + palettes.size) % palettes.size]

    /**
     * Smooth AE speed-graph cubic-bezier ease-out-expo (fast whip arrival -> silky settle).
     */
    fun easeOutExpo(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x >= 1f) 1f else 1f - 2f.pow(-10f * x)
    }

    /**
     * Smooth 30/60 FPS speed-ramped camera rig:
     * Quick elastic arrival settle in the first 420ms + continuous parallax pan/zoom glide.
     */
    fun applyAeSpeedRampedCamera(
        canvas: Canvas,
        width: Int,
        height: Int,
        preset: CameraMotionPreset,
        progress: Float,
        elapsedMs: Long,
        energyScale: Float
    ) {
        val p = progress.coerceIn(0f, 1f)
        val e = energyScale.coerceIn(0.45f, 1.8f)
        val arrive = easeOutExpo((elapsedMs / 440f).coerceIn(0f, 1f))
        val arrivalZoom = (1f - arrive) * 0.085f * e
        val w = width.toFloat()
        val h = height.toFloat()

        val scale: Float
        val tx: Float
        val ty: Float
        val rotDeg: Float
        when (preset) {
            CameraMotionPreset.ZOOM_IN -> {
                scale = 1.03f + arrivalZoom + 0.09f * p * e
                tx = w * (0.014f * sin(p * PI.toFloat())) * e
                ty = -h * 0.012f * p * e
                rotDeg = (1f - arrive) * -1.4f + 0.6f * p
            }
            CameraMotionPreset.ZOOM_OUT -> {
                scale = 1.13f + arrivalZoom * 0.5f - 0.09f * p * e
                tx = -w * 0.014f * p * e
                ty = h * 0.010f * p * e
                rotDeg = (1f - arrive) * 1.4f - 0.5f * p
            }
            CameraMotionPreset.PAN_LEFT_RIGHT -> {
                scale = 1.09f + arrivalZoom * 0.6f
                tx = w * (0.048f - 0.096f * p) * e + (1f - arrive) * w * 0.04f
                ty = h * 0.008f * sin(p * PI.toFloat())
                rotDeg = 0.4f * (0.5f - p)
            }
            CameraMotionPreset.PAN_RIGHT_LEFT -> {
                scale = 1.09f + arrivalZoom * 0.6f
                tx = w * (-0.048f + 0.096f * p) * e - (1f - arrive) * w * 0.04f
                ty = -h * 0.008f * sin(p * PI.toFloat())
                rotDeg = -0.4f * (0.5f - p)
            }
            CameraMotionPreset.STATIC_LOCK -> {
                scale = 1.02f + arrivalZoom * 0.4f + 0.025f * p
                tx = 0f
                ty = 0f
                rotDeg = 0f
            }
        }
        canvas.translate(w / 2f + tx, h / 2f + ty)
        canvas.rotate(rotDeg)
        canvas.scale(scale, scale)
        canvas.translate(-w / 2f, -h / 2f)
    }

    /**
     * Draws a clean, luxurious 2-color editorial matte backdrop with:
     * - Radial studio vignette gradient
     * - Subtle rotating ornate mandala / vintage sunburst watermark
     * - Soft floating golden dust bokeh particles
     */
    fun drawCinemaEditorialBackdrop(
        canvas: Canvas,
        width: Int,
        height: Int,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val pal = paletteForScene(sceneIndex)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.46f
        val maxR = max(w, h) * 0.82f

        // 1. Rich 2-tone studio radial gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, maxR,
                intArrayOf(pal.bgMid, pal.bgDeep),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Subtle rotating ornate mandala / vintage sunburst behind subject
        canvas.save()
        canvas.translate(cx, cy)
        val rotSpeed = if (sceneIndex % 2 == 0) 9f else -8f
        canvas.rotate(progress * rotSpeed + sceneIndex * 23f)
        if (sceneIndex % 2 == 0) {
            // Ornate filigree mandala rings (like clip 2)
            val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = pal.accentLight
                alpha = 26
                strokeWidth = 2.0f * unit
            }
            val baseR = min(w, h) * 0.34f
            canvas.drawCircle(0f, 0f, baseR, ringP)
            canvas.drawCircle(0f, 0f, baseR * 0.72f, ringP)
            canvas.drawCircle(0f, 0f, baseR * 1.18f, ringP.apply { alpha = 16 })
            val petals = 16
            val petalP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = pal.accentGold
                alpha = 22
                strokeWidth = 1.8f * unit
            }
            for (i in 0 until petals) {
                val ang = (i * 360f / petals)
                canvas.save()
                canvas.rotate(ang)
                val arch = RectF(-baseR * 0.16f, -baseR * 1.12f, baseR * 0.16f, -baseR * 0.62f)
                canvas.drawOval(arch, petalP)
                canvas.drawCircle(0f, -baseR * 1.22f, 3.2f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pal.accentGold
                    alpha = 34
                })
                canvas.restore()
            }
        } else {
            // Vintage editorial radial sunburst rays (like clip 3)
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.accentGold
                alpha = 18
                style = Paint.Style.FILL
            }
            val rays = 18
            val rayR = max(w, h) * 0.95f
            val stepRad = (2.0 * PI / rays).toFloat()
            val path = Path()
            for (i in 0 until rays) {
                val a0 = i * stepRad
                val a1 = a0 + stepRad * 0.44f
                path.reset()
                path.moveTo(0f, 0f)
                path.lineTo(cos(a0) * rayR, sin(a0) * rayR)
                path.lineTo(cos(a1) * rayR, sin(a1) * rayR)
                path.close()
                canvas.drawPath(path, rayPaint)
            }
        }
        canvas.restore()

        // 3. Soft floating golden bokeh dust specks
        val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.accentGold }
        val tSec = elapsedMs / 1000f
        for (i in 0 until 24) {
            val seed = (sceneIndex * 97 + i * 31) and 0x7FFF
            val fx = ((seed % 1000) / 1000f)
            val fy = (((seed * 7 + 131) % 1000) / 1000f)
            val driftX = sin(tSec * (0.45f + (i % 4) * 0.15f) + i) * 14f * unit
            val driftY = -((tSec * (10f + (i % 5) * 4f) * unit) % (h * 0.35f))
            val px = fx * w + driftX
            val py = ((fy * h + driftY) % h + h) % h
            val r = (1.6f + (i % 4) * 1.1f) * unit
            val twinkle = 0.45f + 0.55f * sin(tSec * 2.4f + i * 1.3f)
            dustPaint.alpha = (twinkle * if (i % 3 == 0) 95f else 55f).toInt().coerceIn(12, 110)
            canvas.drawCircle(px, py, r, dustPaint)
        }
    }

    /**
     * Subtle 2-color editorial color wash over an imported background photo so it stays moody
     * and never fights the sharp foreground cutout.
     */
    fun drawBackdropColorWash(canvas: Canvas, width: Int, height: Int, sceneIndex: Int) {
        val pal = paletteForScene(sceneIndex)
        val w = width.toFloat()
        val h = height.toFloat()
        val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.48f, max(w, h) * 0.78f,
                intArrayOf(
                    Color.argb(72, Color.red(pal.bgMid), Color.green(pal.bgMid), Color.blue(pal.bgMid)),
                    Color.argb(175, Color.red(pal.bgDeep), Color.green(pal.bgDeep), Color.blue(pal.bgDeep))
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, wash)
    }

    /**
     * Creates a subtle cohesive Paint color filter so cutout subjects harmonize with the scene's 2-color palette.
     */
    fun createSubjectCohesionPaint(sceneIndex: Int, baseAlpha: Int = 255): Paint {
        val pal = paletteForScene(sceneIndex)
        val cm = ColorMatrix()
        // Gentle cinematic saturation + micro-contrast + palette warmth/coolness harmony
        cm.setSaturation(0.88f)
        val tint = ColorMatrix(
            floatArrayOf(
                pal.tintR, 0f, 0f, 0f, 4f,
                0f, pal.tintG, 0f, 0f, 2f,
                0f, 0f, pal.tintB, 0f, 4f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(tint)
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = baseAlpha.coerceIn(0, 255)
            colorFilter = ColorMatrixColorFilter(cm)
        }
    }

    /**
     * Mixed Condensed Serif + Glowing Gold Italic Script Typography sandwiched BEHIND the hero cutout
     * (inspired by clip 2 "Mathe pe bindiyan" / "Woh teri choodiyaan" & clip 3 "WE HAD the world").
     */
    fun drawAeBehindSubjectTypography(
        canvas: Canvas,
        rawText: String,
        width: Int,
        height: Int,
        sceneIndex: Int,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val cleaned = rawText.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return
        val pal = paletteForScene(sceneIndex)
        val w = width.toFloat()
        val h = height.toFloat()

        val words = cleaned.split(" ").filter { it.isNotBlank() }
        val (primaryLine, scriptAccent) = when {
            words.size <= 2 -> cleaned to ""
            words.size <= 4 -> words.take(2).joinToString(" ") to words.drop(2).joinToString(" ")
            else -> {
                val splitAt = (words.size + 1) / 2
                words.take(splitAt).joinToString(" ") to words.drop(splitAt).take(4).joinToString(" ")
            }
        }

        val reveal = easeOutExpo((elapsedMs / 520f).coerceIn(0f, 1f))
        val slideY = (1f - reveal) * 28f * unit
        val alphaVal = (reveal * 245f).toInt().coerceIn(0, 245)

        val cx = w * 0.5f
        val baseY = h * if (w > h) 0.44f else 0.37f

        // 1. Tall condensed editorial serif (behind subject)
        val maxTextW = w * 0.90f
        var serifSize = min(w, h) * if (w > h) 0.165f else 0.145f
        val serifPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(customTypeface ?: Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textScaleX = 0.78f // tall luxury magazine condensed proportions
            letterSpacing = 0.04f + (1f - reveal) * 0.08f
            textSize = serifSize
        }
        while (serifSize > 26f * unit && serifPaint.measureText(primaryLine) > maxTextW) {
            serifSize *= 0.92f
            serifPaint.textSize = serifSize
        }

        // Soft outer gold bloom glow behind serif
        val glowPaint = Paint(serifPaint).apply {
            color = pal.accentGold
            alpha = (alphaVal * 0.42f).toInt()
            maskFilter = BlurMaskFilter(max(4f, 16f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawText(primaryLine, cx, baseY + slideY, glowPaint)

        // Subtle dark depth shadow
        val shadowPaint = Paint(serifPaint).apply {
            color = Color.argb((alphaVal * 0.45f).toInt(), 0, 0, 0)
        }
        canvas.drawText(primaryLine, cx + 3f * unit, baseY + slideY + 4f * unit, shadowPaint)

        // Warm champagne/ivory vertical gradient fill
        serifPaint.shader = LinearGradient(
            0f, baseY - serifSize, 0f, baseY + serifSize * 0.25f,
            pal.accentLight, pal.accentGold,
            Shader.TileMode.CLAMP
        )
        serifPaint.alpha = alphaVal
        canvas.drawText(primaryLine, cx, baseY + slideY, serifPaint)

        // 2. Contrasting glowing italic script accent below/overlapping
        if (scriptAccent.isNotBlank()) {
            val scriptReveal = easeOutExpo(((elapsedMs - 140L).coerceAtLeast(0L) / 520f).coerceIn(0f, 1f))
            if (scriptReveal > 0.02f) {
                val scriptAlpha = (scriptReveal * 255f).toInt().coerceIn(0, 255)
                var scriptSize = serifSize * 0.76f
                val scriptPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                    textAlign = Paint.Align.CENTER
                    textScaleX = 0.96f
                    letterSpacing = 0.03f
                    textSize = scriptSize
                }
                while (scriptSize > 22f * unit && scriptPaint.measureText(scriptAccent) > maxTextW * 0.92f) {
                    scriptSize *= 0.92f
                    scriptPaint.textSize = scriptSize
                }
                val sy = baseY + serifSize * 0.74f + (1f - scriptReveal) * 20f * unit

                val scriptGlow = Paint(scriptPaint).apply {
                    color = pal.accentGold
                    alpha = (scriptAlpha * 0.65f).toInt()
                    maskFilter = BlurMaskFilter(max(4f, 18f * unit), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawText(scriptAccent, cx, sy, scriptGlow)

                scriptPaint.shader = LinearGradient(
                    0f, sy - scriptSize, 0f, sy + scriptSize * 0.2f,
                    0xFFFFF6DA.toInt(), pal.accentGold,
                    Shader.TileMode.CLAMP
                )
                scriptPaint.alpha = scriptAlpha
                canvas.drawText(scriptAccent, cx, sy, scriptPaint)
            }
        }
    }

    /**
     * True 3-Plane Depth-of-Field Foreground Bokeh Framing:
     * Oversized, softly blurred floral clusters / botanical petals & warm bokeh orbs
     * anchored along the frame corners/edges with faster foreground parallax drift.
     */
    fun drawForegroundBokehFraming(
        canvas: Canvas,
        width: Int,
        height: Int,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val pal = paletteForScene(sceneIndex)
        val w = width.toFloat()
        val h = height.toFloat()
        val tSec = elapsedMs / 1000f
        val parallaxX = (progress - 0.5f) * w * 0.07f * if (sceneIndex % 2 == 0) -1f else 1f
        val swayY = sin(tSec * 1.4f + sceneIndex) * 9f * unit

        val blurRadius = max(6f, 22f * unit)
        val primaryPetalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.petalPrimary
            alpha = 185
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        val highlightPetalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.petalSecondary
            alpha = 145
            maskFilter = BlurMaskFilter(max(5f, 16f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.accentGold
            maskFilter = BlurMaskFilter(max(4f, 14f * unit), BlurMaskFilter.Blur.NORMAL)
        }

        fun drawBlurredBlossom(bx: Float, by: Float, radius: Float, petals: Int, baseRot: Float) {
            canvas.save()
            canvas.translate(bx, by)
            canvas.rotate(baseRot + sin(tSec * 1.1f + bx * 0.01f) * 4f)
            for (i in 0 until petals) {
                canvas.save()
                canvas.rotate(i * (360f / petals))
                val rRect = RectF(-radius * 0.42f, -radius * 1.05f, radius * 0.42f, radius * 0.12f)
                canvas.drawOval(rRect, if (i % 2 == 0) primaryPetalPaint else highlightPetalPaint)
                canvas.restore()
            }
            canvas.drawCircle(0f, 0f, radius * 0.28f, orbPaint.apply { alpha = 120 })
            canvas.restore()
        }

        val minDim = min(w, h)
        // Bottom-right & bottom-left foreground blooms (like clip 2 00:01 & 00:15)
        drawBlurredBlossom(
            bx = w * 0.94f + parallaxX * 1.3f,
            by = h * 0.93f + swayY,
            radius = minDim * 0.19f,
            petals = 6,
            baseRot = 18f
        )
        drawBlurredBlossom(
            bx = w * 0.06f + parallaxX * 1.1f,
            by = h * 0.95f - swayY * 0.7f,
            radius = minDim * 0.15f,
            petals = 5,
            baseRot = -24f
        )
        // Top hanging floral framing (like clip 2 00:03 & 00:10)
        drawBlurredBlossom(
            bx = w * 0.10f - parallaxX * 0.9f,
            by = h * 0.03f + swayY * 0.5f,
            radius = minDim * 0.13f,
            petals = 5,
            baseRot = 40f
        )
        drawBlurredBlossom(
            bx = w * 0.88f - parallaxX * 1.1f,
            by = h * 0.04f - swayY * 0.6f,
            radius = minDim * 0.14f,
            petals = 6,
            baseRot = -15f
        )

        // Subtle warm golden foreground lens bokeh orbs
        val orbCoords = listOf(
            Triple(0.16f, 0.22f, 18f),
            Triple(0.84f, 0.28f, 24f),
            Triple(0.12f, 0.72f, 22f),
            Triple(0.88f, 0.68f, 16f)
        )
        for ((idx, triple) in orbCoords.withIndex()) {
            val (ox, oy, rad) = triple
            orbPaint.alpha = (38 + (idx % 3) * 14)
            canvas.drawCircle(
                w * ox + parallaxX * (0.8f + idx * 0.15f),
                h * oy + sin(tSec * 1.3f + idx) * 8f * unit,
                rad * unit,
                orbPaint
            )
        }
    }

    /**
     * AE Transition #1: Anamorphic Light-Leak Flare Wipe (like clip 3 at 00:08).
     */
    fun drawAnamorphicLightLeakWipe(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        unit: Float
    ) {
        val dur = 480f
        val p = (elapsedMs / dur).coerceIn(0f, 1f)
        if (p >= 1f) return
        val eased = easeOutExpo(p)
        val w = width.toFloat()
        val h = height.toFloat()
        val beamX = w * (1.18f - 1.36f * eased)
        val fade = sin(p * PI.toFloat()).coerceIn(0f, 1f)

        // Wide warm crimson-amber wash
        val glowW = w * 0.36f
        val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                beamX - glowW, 0f, beamX + glowW, 0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((185 * fade).toInt(), 214, 48, 36),
                    Color.argb((245 * fade).toInt(), 255, 225, 165),
                    Color.argb((185 * fade).toInt(), 214, 48, 36),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.32f, 0.50f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(beamX - glowW, 0f, beamX + glowW, h, washPaint)

        // Hot white-gold anamorphic core streak
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((240 * fade).toInt(), 255, 248, 228)
            maskFilter = BlurMaskFilter(max(4f, 12f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRect(beamX - 8f * unit, 0f, beamX + 8f * unit, h, corePaint)
    }

    /**
     * AE Transition #2: Radial Spin-Zoom Motion Blur (like clip 1 at 00:05).
     */
    fun drawRadialSpinBlurTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float
    ) {
        val dur = 420f
        val p = (elapsedMs / dur).coerceIn(0f, 1f)
        if (p >= 1f) return
        val intensity = (1f - easeOutExpo(p)).coerceIn(0f, 1f)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = max(w, h) * 0.85f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(intensity * 52f)
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(max(3f, 9f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        for (ring in 1..7) {
            val r = maxR * (0.18f + ring * 0.11f)
            val rect = RectF(-r, -r, r, r)
            arcPaint.strokeWidth = (10f + ring * 3.5f) * unit * intensity
            arcPaint.color = if (ring % 2 == 0) accentHex else 0xFFD93829.toInt()
            arcPaint.alpha = (intensity * 135f).toInt().coerceIn(0, 150)
            for (seg in 0 until 4) {
                canvas.drawArc(rect, seg * 90f + ring * 17f, 42f + intensity * 35f, false, arcPaint)
            }
        }
        canvas.restore()

        // Warm center flash bloom on impact
        val bloom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, maxR * 0.65f,
                Color.argb((125 * intensity).toInt(), 255, 224, 175),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bloom)
    }

    /**
     * AE Transition #3: Oversized Blurred Foreground Petal Lens Wipe (like clip 2 at 00:05).
     */
    fun drawForegroundPetalWipe(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        unit: Float
    ) {
        val dur = 500f
        val p = (elapsedMs / dur).coerceIn(0f, 1f)
        if (p >= 1f) return
        val eased = easeOutExpo(p)
        val w = width.toFloat()
        val h = height.toFloat()
        val sweepX = w * (-0.35f + 1.75f * eased)
        val sweepY = h * (0.52f - 0.18f * eased)
        val fade = sin(p * PI.toFloat()).coerceIn(0f, 1f)

        canvas.save()
        canvas.translate(sweepX, sweepY)
        canvas.rotate(-22f + eased * 34f)

        val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * fade).toInt(), 252, 248, 240)
            maskFilter = BlurMaskFilter(max(6f, 18f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        val petalR = max(w, h) * 0.62f
        for (i in -2..2) {
            canvas.save()
            canvas.rotate(i * 20f)
            canvas.drawOval(
                RectF(-petalR * 0.34f, -petalR * 0.95f, petalR * 0.34f, petalR * 0.25f),
                petalPaint
            )
            canvas.restore()
        }
        canvas.restore()
    }

    /**
     * AE Transition #4: Speed-Ramped Directional Whip-Pan Motion Blur (like clip 3 at 00:01 & 00:07).
     */
    fun drawWhipBlurPanTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float
    ) {
        val dur = 360f
        val p = (elapsedMs / dur).coerceIn(0f, 1f)
        if (p >= 1f) return
        val intensity = (1f - easeOutExpo(p)).coerceIn(0f, 1f)
        val w = width.toFloat()
        val h = height.toFloat()

        // Fast speed-ramped motion streaks
        val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(max(4f, 12f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        for (i in 0 until 14) {
            val y = h * (0.04f + i * 0.07f)
            val len = w * (0.45f + (i % 3) * 0.22f) * intensity
            val startX = w * ((i % 4) * 0.14f) * intensity
            streakPaint.strokeWidth = (10f + (i % 3) * 8f) * unit * intensity
            streakPaint.color = if (i % 4 == 0) accentHex else 0xFFFFF4E0.toInt()
            streakPaint.alpha = (intensity * 130f).toInt().coerceIn(0, 145)
            canvas.drawLine(startX, y, startX + len, y, streakPaint)
        }
    }
}
