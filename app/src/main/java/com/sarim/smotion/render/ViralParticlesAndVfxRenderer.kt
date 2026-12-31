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
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneVfxPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.2 Hardware-Accelerated Procedural Particles, Viral Documentary Visual FX,
 * Impact Camera Shake, 3D Parallax Drift & YouTube End-Screen Outro Renderer.
 * 100% pure Android Canvas (zero extra downloads, zero per-frame bitmap allocations).
 */
object ViralParticlesAndVfxRenderer {

    /**
     * Computes micro-camera impact shake offset (dx, dy) during the first 420ms of a beat.
     */
    fun computeImpactShakeOffset(
        elapsedMs: Long,
        enabled: Boolean,
        unit: Float
    ): Pair<Float, Float> {
        if (!enabled || elapsedMs < 0L || elapsedMs > 460L) return 0f to 0f
        val decay = (1f - elapsedMs / 460f).coerceIn(0f, 1f)
        val amp = 14f * unit * decay * decay
        val t = elapsedMs * 0.095
        val dx = (sin(t) * amp).toFloat()
        val dy = (cos(t * 1.37) * amp * 0.75f).toFloat()
        return dx to dy
    }

    /**
     * Computes subtle 3D parallax camera drift so foreground cutouts feel suspended above the backdrop.
     */
    fun computeParallaxDrift(progress: Float, unit: Float): Pair<Float, Float> {
        val dx = sin(progress * PI).toFloat() * 12f * unit
        val dy = (progress - 0.5f) * 10f * unit
        return dx to dy
    }

    /**
     * Renders any of the 10 procedural documentary particle systems at 30 fps.
     */
    fun drawParticles(
        canvas: Canvas,
        preset: SceneParticlePreset,
        width: Int,
        height: Int,
        elapsedMs: Long,
        unit: Float
    ) {
        if (preset == SceneParticlePreset.NONE || preset == SceneParticlePreset.AUTO) return
        val t = elapsedMs / 1000f
        val w = width.toFloat()
        val h = height.toFloat()

        when (preset) {
            SceneParticlePreset.ARCHIVE_DUST -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 26) {
                    val baseX = ((i * 197 + 43) % 1000) / 1000f
                    val baseY = ((i * 313 + 71) % 1000) / 1000f
                    val x = ((baseX + t * (0.015f + (i % 4) * 0.006f)) % 1f) * w
                    val y = ((baseY + sin(t * 0.8f + i).toFloat() * 0.03f + 1f) % 1f) * h
                    val r = (2.2f + (i % 4) * 1.3f) * unit
                    val alpha = (42 + (sin(t * 2f + i).toFloat() * 22).toInt()).coerceIn(18, 95)
                    p.color = Color.argb(alpha, 250, 240, 212)
                    canvas.drawCircle(x, y, r, p)
                }
            }

            SceneParticlePreset.FIRE_EMBERS -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 32) {
                    val baseX = ((i * 173 + 29) % 1000) / 1000f
                    val speedY = 0.14f + (i % 5) * 0.045f
                    val yFrac = 1f - (((i * 0.13f) + t * speedY) % 1f)
                    val x = (baseX + sin(t * 2.4f + i * 1.1f).toFloat() * 0.035f) * w
                    val y = yFrac * h
                    val r = (2.8f + (i % 4) * 1.6f) * unit * (0.4f + yFrac * 0.6f)
                    val alpha = (yFrac * 215).toInt().coerceIn(30, 220)
                    p.color = if (i % 3 == 0) Color.argb(alpha, 255, 218, 88) else Color.argb(alpha, 255, 102, 34)
                    canvas.drawCircle(x, y, r, p)
                }
            }

            SceneParticlePreset.COMIC_SPEEDLINES -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeCap = Paint.Cap.ROUND
                }
                val cx = w * 0.5f
                val cy = h * 0.5f
                val maxR = max(w, h) * 0.78f
                val innerR = min(w, h) * 0.34f
                val step = ((elapsedMs / 83L) % 4L).toInt()
                for (i in 0 until 32) {
                    val angle = (i * (360.0 / 32.0) + step * 3.5) * PI / 180.0
                    val lenJitter = if ((i + step) % 2 == 0) 0.08f else 0.16f
                    val rStart = innerR + maxR * lenJitter
                    val x1 = cx + cos(angle).toFloat() * rStart
                    val y1 = cy + sin(angle).toFloat() * rStart
                    val x2 = cx + cos(angle).toFloat() * maxR
                    val y2 = cy + sin(angle).toFloat() * maxR
                    p.strokeWidth = (2.5f + (i % 3) * 1.8f) * unit
                    p.color = if (i % 4 == 0) Color.argb(95, 255, 214, 56) else Color.argb(72, 255, 255, 255)
                    canvas.drawLine(x1, y1, x2, y2, p)
                }
            }

            SceneParticlePreset.SPACE_STARFIELD -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 44) {
                    val bx = ((i * 227 + 19) % 1000) / 1000f
                    val by = ((i * 389 + 53) % 1000) / 1000f
                    val x = ((bx + t * (0.008f + (i % 3) * 0.004f)) % 1f) * w
                    val y = by * h
                    val twinkle = (110 + (sin(t * 3.5f + i * 2.1f).toFloat() * 90).toInt()).coerceIn(35, 235)
                    p.color = if (i % 5 == 0) Color.argb(twinkle, 165, 218, 255) else Color.argb(twinkle, 255, 252, 240)
                    canvas.drawCircle(x, y, (1.5f + (i % 3) * 1.1f) * unit, p)
                }
            }

            SceneParticlePreset.STORM_RAIN_LIGHTNING -> {
                val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, 195, 222, 245)
                    strokeWidth = 2.0f * unit
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0 until 46) {
                    val bx = ((i * 149 + 11) % 1000) / 1000f
                    val by = (((i * 0.17f) + t * (0.85f + (i % 4) * 0.18f)) % 1f)
                    val x = bx * w
                    val y = by * h
                    canvas.drawLine(x, y, x - 9f * unit, y + 32f * unit, rainPaint)
                }
                // Periodic lightning flash burst
                val cycle = (elapsedMs % 2400L)
                if (cycle in 120L..210L || cycle in 260L..310L) {
                    canvas.drawColor(Color.argb(72, 220, 238, 255))
                }
            }

            SceneParticlePreset.FLYING_PAPER_DOCS -> {
                val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 245, 238, 220) }
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(55, 60, 56, 48)
                    strokeWidth = 2f * unit
                }
                for (i in 0 until 7) {
                    val x = (((i * 0.21f) + t * (0.06f + (i % 3) * 0.025f)) % 1.2f - 0.1f) * w
                    val y = (((i * 0.31f) + sin(t * 1.1f + i).toFloat() * 0.06f + 1f) % 1f) * h
                    val pw = (46f + (i % 3) * 18f) * unit
                    val ph = pw * 1.32f
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate((t * 18f + i * 47f) % 360f)
                    canvas.drawRect(-pw * 0.5f, -ph * 0.5f, pw * 0.5f, ph * 0.5f, paperPaint)
                    canvas.drawLine(-pw * 0.32f, -ph * 0.18f, pw * 0.32f, -ph * 0.18f, linePaint)
                    canvas.drawLine(-pw * 0.32f, 0f, pw * 0.24f, 0f, linePaint)
                    canvas.restore()
                }
            }

            SceneParticlePreset.SNOW_MIST -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 36) {
                    val bx = ((i * 181 + 37) % 1000) / 1000f
                    val yFrac = (((i * 0.19f) + t * (0.09f + (i % 4) * 0.025f)) % 1f)
                    val x = (bx + sin(t * 1.6f + i).toFloat() * 0.03f) * w
                    val y = yFrac * h
                    p.color = Color.argb(120 + (i % 3) * 30, 240, 248, 255)
                    canvas.drawCircle(x, y, (2.2f + (i % 4) * 1.2f) * unit, p)
                }
            }

            SceneParticlePreset.DIGITAL_DATA_RAIN -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.MONOSPACE
                    textSize = (18f * unit).coerceIn(12f, 24f)
                }
                val glyphs = listOf("01", "10", "AF", "7E", "00", "FF", "9C")
                for (i in 0 until 18) {
                    val x = ((i + 0.5f) / 18f) * w
                    val y = (((i * 0.23f) + t * (0.22f + (i % 4) * 0.07f)) % 1f) * h
                    p.color = Color.argb(85, 56, 232, 180)
                    canvas.drawText(glyphs[(i + (elapsedMs / 180L).toInt()) % glyphs.size], x, y, p)
                }
            }

            SceneParticlePreset.GOLDEN_MYTHIC_MOTES -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 28) {
                    val bx = ((i * 211 + 61) % 1000) / 1000f
                    val yFrac = 1f - (((i * 0.11f) + t * (0.055f + (i % 4) * 0.02f)) % 1f)
                    val x = (bx + sin(t * 1.3f + i).toFloat() * 0.025f) * w
                    val y = yFrac * h
                    val glow = (80 + (sin(t * 3f + i).toFloat() * 55).toInt()).coerceIn(35, 185)
                    p.color = Color.argb(glow, 255, 212, 92)
                    canvas.drawCircle(x, y, (3.2f + (i % 3) * 1.8f) * unit, p)
                }
            }

            SceneParticlePreset.FLOATING_CURRENCY -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = (28f * unit).coerceIn(18f, 38f)
                    textAlign = Paint.Align.CENTER
                }
                for (i in 0 until 12) {
                    val bx = ((i * 263 + 17) % 1000) / 1000f
                    val yFrac = 1f - (((i * 0.19f) + t * (0.08f + (i % 3) * 0.025f)) % 1f)
                    val x = (bx + sin(t * 1.4f + i).toFloat() * 0.03f) * w
                    val y = yFrac * h
                    p.color = Color.argb(68, 118, 224, 134)
                    canvas.drawText("$", x, y, p)
                }
            }

            SceneParticlePreset.TARTARUS_ASH_FOG -> {
                MythologyOverlaysAndVfxRenderer.drawTartarusAshFog(canvas, width, height, elapsedMs, unit)
            }

            SceneParticlePreset.DIVINE_GOD_RAYS -> {
                MythologyOverlaysAndVfxRenderer.drawDivineGodRays(canvas, width, height, elapsedMs, unit)
            }

            SceneParticlePreset.KIRBY_KRACKLE_ENERGY -> {
                ComicAndMangaOverlaysRenderer.drawKirbyKrackleEnergy(canvas, width, height, elapsedMs, unit)
            }

            SceneParticlePreset.CHERRY_PETALS -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 34) {
                    val depth = 0.55f + (i % 4) * 0.22f
                    val speedY = (0.085f + (i % 5) * 0.024f) * depth
                    val speedX = (0.045f + (i % 3) * 0.018f) * depth
                    val bx = ((i * 193 + 37) % 1000) / 1000f
                    val by = ((i * 317 + 83) % 1000) / 1000f
                    val x = ((bx + t * speedX + sin(t * 1.6f + i * 0.9f).toFloat() * 0.045f + 2f) % 1f) * w
                    val y = ((by + t * speedY) % 1f) * h
                    val rx = (7.5f + (i % 4) * 2.4f) * unit * depth
                    val ry = rx * 0.56f
                    val rot = (t * (42f + (i % 5) * 18f) + i * 47f) % 360f
                    val tumble = 0.38f + 0.62f * kotlin.math.abs(cos(t * 2.1f + i * 1.3f).toFloat())
                    val alpha = (145 + (depth * 75).toInt()).coerceIn(120, 232)
                    p.color = when (i % 3) {
                        0 -> Color.argb(alpha, 255, 186, 208)
                        1 -> Color.argb(alpha, 255, 218, 230)
                        else -> Color.argb(alpha, 248, 154, 186)
                    }
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate(rot)
                    canvas.scale(1f, tumble)
                    canvas.drawOval(RectF(-rx, -ry, rx, ry), p)
                    canvas.restore()
                }
            }

            SceneParticlePreset.FIREFLIES_GLOW -> {
                // Soft low atmospheric mist veil
                val mistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, h * 0.68f, 0f, h,
                        intArrayOf(Color.TRANSPARENT, Color.argb(48, 196, 224, 242), Color.argb(72, 168, 206, 228)),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, h * 0.68f, w, h, mistPaint)

                // Warm glowing bobbing fireflies
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 28) {
                    val bx = ((i * 223 + 41) % 1000) / 1000f
                    val by = 0.16f + (((i * 359 + 67) % 1000) / 1000f) * 0.74f
                    val x = ((bx + sin(t * (0.45f + (i % 4) * 0.12f) + i * 1.4f).toFloat() * 0.06f + 1f) % 1f) * w
                    val y = (by + cos(t * (0.55f + (i % 3) * 0.15f) + i * 2.1f).toFloat() * 0.04f) * h
                    val pulse = 0.25f + 0.75f * ((sin(t * (2.2f + (i % 5) * 0.45f) + i * 1.7f).toFloat() + 1f) * 0.5f)
                    val haloR = (14f + (i % 4) * 5.5f) * unit * (0.7f + 0.35f * pulse)
                    haloPaint.shader = RadialGradient(
                        x, y, haloR,
                        intArrayOf(
                            Color.argb((195 * pulse).toInt(), 255, 222, 118),
                            Color.argb((85 * pulse).toInt(), 255, 178, 62),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.42f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(x, y, haloR, haloPaint)
                    corePaint.color = Color.argb((245 * pulse).toInt(), 255, 250, 224)
                    canvas.drawCircle(x, y, (2.6f + (i % 3) * 0.9f) * unit, corePaint)
                }
            }

            else -> Unit
        }
    }

    /**
     * Renders any of the 8 viral documentary visual FX & transitions + Mythology VFX.
     */
    fun drawVfxOverlay(
        canvas: Canvas,
        preset: SceneVfxPreset,
        width: Int,
        height: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        if (preset == SceneVfxPreset.NONE || preset == SceneVfxPreset.AUTO || preset == SceneVfxPreset.IMPACT_CAMERA_SHAKE) return
        val w = width.toFloat()
        val h = height.toFloat()

        when (preset) {
            SceneVfxPreset.FILM_BURN_LEAK -> {
                // Organic amber/crimson 8mm film burn flash at the start (0..0.22) and end (0.86..1.0)
                val burnAlpha = when {
                    progress < 0.22f -> ((1f - progress / 0.22f) * 0.85f)
                    progress > 0.86f -> (((progress - 0.86f) / 0.14f) * 0.72f)
                    else -> 0.08f
                }.coerceIn(0f, 0.9f)
                if (burnAlpha > 0.02f) {
                    val leak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            w * (0.15f + progress * 0.65f),
                            h * 0.22f,
                            max(w, h) * 0.75f,
                            intArrayOf(
                                Color.argb((210 * burnAlpha).toInt(), 255, 198, 72),
                                Color.argb((150 * burnAlpha).toInt(), 245, 76, 36),
                                Color.TRANSPARENT
                            ),
                            floatArrayOf(0f, 0.45f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(0f, 0f, w, h, leak)
                }
            }

            SceneVfxPreset.INK_BLEED_REVEAL -> {
                // Spreading dark watercolor ink frame reveal during first 28% of scene
                if (progress < 0.28f) {
                    val frac = 1f - (progress / 0.28f)
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            w * 0.5f, h * 0.5f,
                            max(w, h) * (0.28f + (1f - frac) * 0.65f),
                            intArrayOf(Color.TRANSPARENT, Color.argb((225 * frac).toInt(), 12, 12, 16)),
                            floatArrayOf(0.55f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(0f, 0f, w, h, border)
                }
            }

            SceneVfxPreset.CRT_VHS_GLITCH -> {
                // Horizontal CRT scanlines + subtle RGB chromatic edge glitch
                val scanPaint = Paint().apply {
                    color = Color.argb(34, 0, 0, 0)
                    strokeWidth = 2f * unit
                }
                val step = max(6f, 7f * unit)
                var y = 0f
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, scanPaint)
                    y += step
                }
                // Periodic VHS tracking bar & RGB edge split
                val glitchPhase = (elapsedMs / 120L) % 9L
                if (glitchPhase == 0L || glitchPhase == 4L) {
                    val gy = ((elapsedMs * 0.37f) % h)
                    canvas.drawRect(0f, gy, w, gy + 14f * unit, Paint().apply { color = Color.argb(46, 0, 245, 255) })
                    canvas.drawRect(0f, gy + 4f * unit, w, gy + 10f * unit, Paint().apply { color = Color.argb(46, 255, 42, 108) })
                }
            }

            SceneVfxPreset.SPOTLIGHT_DIMMER -> {
                val cx = w * (0.5f + sin(progress * PI * 1.4).toFloat() * 0.08f)
                val cy = h * 0.44f
                val spotRadius = min(w, h) * 0.42f
                val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, spotRadius * 1.65f,
                        intArrayOf(Color.TRANSPARENT, Color.argb(45, 0, 0, 0), Color.argb(185, 6, 8, 14)),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, spotPaint)
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f * unit
                    color = Color.argb(115, 255, 214, 72)
                }
                canvas.drawCircle(cx, cy, spotRadius * 0.72f, ringPaint)
            }

            SceneVfxPreset.RADAR_SONAR_SWEEP -> {
                val cx = w * 0.5f
                val cy = h * 0.46f
                val maxR = min(w, h) * 0.42f
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * unit
                    color = Color.argb(72, 62, 232, 142)
                }
                for (rIdx in 1..3) {
                    canvas.drawCircle(cx, cy, maxR * rIdx / 3f, ringPaint)
                }
                val angle = ((elapsedMs / 1000f) * 1.8f) % (2f * PI.toFloat())
                val ex = cx + cos(angle) * maxR
                val ey = cy + sin(angle) * maxR
                val sweepLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(175, 86, 255, 162)
                    strokeWidth = 4f * unit
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(cx, cy, ex, ey, sweepLine)
            }

            SceneVfxPreset.COMIC_HALFTONE_DOTS -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(58, 255, 208, 48)
                }
                val spacing = max(18f, 22f * unit)
                val margin = min(w, h) * 0.16f
                var gx = spacing * 0.5f
                while (gx < w) {
                    var gy = spacing * 0.5f
                    while (gy < h) {
                        val nearEdge = gx < margin || gx > w - margin || gy < margin || gy > h - margin
                        if (nearEdge) {
                            canvas.drawCircle(gx, gy, 3.2f * unit, dotPaint)
                        }
                        gy += spacing
                    }
                    gx += spacing
                }
            }

            SceneVfxPreset.BEFORE_AFTER_WIPE -> {
                val wipeX = w * (0.18f + progress * 0.64f)
                // Subtle cool vintage tint on the "BEFORE" left side
                canvas.drawRect(0f, 0f, wipeX, h, Paint().apply { color = Color.argb(38, 120, 96, 54) })
                // Vertical glowing divider bar
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(255, 214, 72)
                    strokeWidth = 5f * unit
                }
                canvas.drawLine(wipeX, h * 0.12f, wipeX, h * 0.84f, barPaint)
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 18, 20, 26) }
                val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (20f * unit).coerceIn(14f, 28f)
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                val beforeRect = RectF(wipeX - 118f * unit, h * 0.16f, wipeX - 12f * unit, h * 0.16f + 36f * unit)
                val afterRect = RectF(wipeX + 12f * unit, h * 0.16f, wipeX + 118f * unit, h * 0.16f + 36f * unit)
                canvas.drawRoundRect(beforeRect, 6f * unit, 6f * unit, pillPaint)
                canvas.drawRoundRect(afterRect, 6f * unit, 6f * unit, pillPaint)
                canvas.drawText("BEFORE", beforeRect.centerX(), beforeRect.centerY() + 7f * unit, txtPaint)
                canvas.drawText("AFTER", afterRect.centerX(), afterRect.centerY() + 7f * unit, txtPaint)
            }

            SceneVfxPreset.SACRED_RUNE_HALO -> {
                MythologyOverlaysAndVfxRenderer.drawSacredRuneHalo(canvas, width, height, elapsedMs, unit)
            }

            SceneVfxPreset.BLOOD_MOON_ECLIPSE -> {
                MythologyOverlaysAndVfxRenderer.drawBloodMoonEclipse(canvas, width, height, progress, unit)
            }

            SceneVfxPreset.COMIC_INK_SLASH_WIPE -> {
                ComicAndMangaOverlaysRenderer.drawComicInkSlashWipe(canvas, width, height, progress, unit)
            }

            SceneVfxPreset.MANGA_SCREENTONE_FX -> {
                ComicAndMangaOverlaysRenderer.drawMangaScreentoneFx(canvas, width, height, elapsedMs, unit)
            }

            SceneVfxPreset.VOLUMETRIC_GOD_RAYS -> {
                val t = elapsedMs / 1000f
                val srcX = w * 0.14f
                val srcY = -h * 0.08f
                // Warm upper-left sun source glow
                val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        srcX, h * 0.04f, max(w, h) * 0.55f,
                        intArrayOf(Color.argb(92, 255, 236, 176), Color.argb(38, 255, 206, 128), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.42f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, sunPaint)

                // 6 angled volumetric light shafts breathing softly
                for (i in 0 until 6) {
                    val drift = sin(t * (0.45f + i * 0.08f) + i * 1.1f).toFloat() * w * 0.025f
                    val breath = 0.62f + 0.38f * sin(t * (0.85f + i * 0.14f) + i * 1.7f).toFloat()
                    val topX = srcX + (i - 1.5f) * w * 0.055f + drift * 0.4f
                    val botX = w * (0.16f + i * 0.17f) + drift
                    val topHalf = (18f + (i % 3) * 10f) * unit
                    val botHalf = (68f + (i % 3) * 28f) * unit
                    val rayPath = Path().apply {
                        moveTo(topX - topHalf, srcY)
                        lineTo(topX + topHalf, srcY)
                        lineTo(botX + botHalf, h * 0.96f)
                        lineTo(botX - botHalf, h * 0.96f)
                        close()
                    }
                    val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            topX, 0f, botX, h * 0.92f,
                            intArrayOf(
                                Color.argb((66 * breath).toInt(), 255, 242, 198),
                                Color.argb((34 * breath).toInt(), 255, 218, 146),
                                Color.TRANSPARENT
                            ),
                            floatArrayOf(0f, 0.55f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawPath(rayPath, rayPaint)
                }
            }

            SceneVfxPreset.CINEMATIC_BLOOM_FINISH -> {
                val t = elapsedMs / 1000f
                val pulse = 0.88f + 0.12f * sin(t * 1.2f).toFloat()
                // Warm golden-hour highlight bloom
                val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.52f, h * 0.34f, max(w, h) * 0.62f,
                        intArrayOf(
                            Color.argb((64 * pulse).toInt(), 255, 224, 152),
                            Color.argb((28 * pulse).toInt(), 255, 178, 96),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, bloomPaint)

                // Filmic teal shadow grade at bottom corners
                val tealShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, h * 0.58f, 0f, h,
                        intArrayOf(Color.TRANSPARENT, Color.argb(44, 14, 72, 92)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, h * 0.58f, w, h, tealShadow)

                // Soft cinema finish vignette
                val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.5f, h * 0.5f, max(w, h) * 0.72f,
                        intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(115, 6, 8, 14)),
                        floatArrayOf(0f, 0.62f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, vigPaint)
            }

            else -> Unit
        }
    }

    /**
     * v9.2 Paper-Collage YouTube End-Screen Outro Card (Last 8 Seconds):
     * Aligned cleanly to YouTube Studio's clickable "Watch Next" video boxes & circular Subscribe badge.
     */
    fun drawYouTubeEndScreenOutro(
        canvas: Canvas,
        width: Int,
        height: Int,
        outroProgress: Float,
        channelName: String,
        channelLogoBitmap: Bitmap?,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val alpha = (outroProgress * 3.5f).coerceIn(0f, 1f)
        val w = width.toFloat()
        val h = height.toFloat()

        // Dim backdrop smoothly so end-screen cards pop
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            color = Color.argb((215 * alpha).toInt(), 14, 17, 24)
        })

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * alpha).toInt(), 248, 242, 228)
        }
        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
            color = Color.argb((245 * alpha).toInt(), 255, 212, 64)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((255 * alpha).toInt(), 255, 255, 255)
            textSize = (42f * unit).coerceIn(24f, 54f)
            typeface = customTypeface ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((235 * alpha).toInt(), 24, 24, 30)
            textSize = (24f * unit).coerceIn(15f, 32f)
            typeface = customTypeface ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText("KEEP EXPLORING • ${channelName.uppercase()}", w * 0.5f, h * 0.14f, titlePaint)

        // Two Watch-Next torn-paper card slots aligned to YouTube End-Screen safe zones
        val boxW = if (w > h) w * 0.32f else w * 0.72f
        val boxH = boxW * 9f / 16f
        val leftBox = if (w > h) {
            RectF(w * 0.08f, h * 0.28f, w * 0.08f + boxW, h * 0.28f + boxH)
        } else {
            RectF((w - boxW) * 0.5f, h * 0.22f, (w + boxW) * 0.5f, h * 0.22f + boxH)
        }
        val rightBox = if (w > h) {
            RectF(w * 0.92f - boxW, h * 0.28f, w * 0.92f, h * 0.28f + boxH)
        } else {
            RectF((w - boxW) * 0.5f, h * 0.52f, (w + boxW) * 0.5f, h * 0.52f + boxH)
        }

        listOf(leftBox to "WATCH NEXT", rightBox to "BEST FOR YOU").forEach { (rect, lbl) ->
            canvas.drawRoundRect(rect, 12f * unit, 12f * unit, paperPaint)
            canvas.drawRoundRect(rect, 12f * unit, 12f * unit, frameStroke)
            canvas.drawText(lbl, rect.centerX(), rect.centerY() + 8f * unit, labelPaint)
        }

        // Circular Subscribe / Channel Logo ring
        val subRadius = min(w, h) * 0.085f
        val subCx = w * 0.5f
        val subCy = if (w > h) h * 0.78f else h * 0.86f
        canvas.drawCircle(subCx, subCy, subRadius + 6f * unit, paperPaint)
        canvas.drawCircle(subCx, subCy, subRadius + 6f * unit, frameStroke)
        if (channelLogoBitmap != null && !channelLogoBitmap.isRecycled) {
            val logoRect = RectF(subCx - subRadius, subCy - subRadius, subCx + subRadius, subCy + subRadius)
            val clip = Path().apply { addCircle(subCx, subCy, subRadius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(channelLogoBitmap, null, logoRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            val subTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((240 * alpha).toInt(), 220, 36, 36)
                textSize = (22f * unit).coerceIn(14f, 28f)
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("SUBSCRIBE", subCx, subCy + 7f * unit, subTxt)
        }
    }
}
