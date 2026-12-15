package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v12.1.0 Pro Documentary & Mixed-Media Motion Graphics Engine.
 *
 * Implements 100% offline Android effects:
 *  1. Pure Cutout Stage (clean tactile paper desk, zero forced arch/gate/map backing)
 *     + True Alpha-Silhouette 3D Layered Drop Shadow (2.5D diorama depth)
 *  2. 8-12 FPS Stop-Motion "Posterize Time" & Organic Edge Boil
 *  3. 3D Paper Unfold / Crease Reveal (android.graphics.Camera hinge)
 *  4. Ink-Bleed / Watercolor Mask Reveal
 *  5. Vox Highlighter Sweep & Hand-Drawn Marker/Chalk Callouts
 *  6. Depth-of-Field Rack Focus helper
 *  7. Animated Trim-Path Dashed Connector Lines
 *  8. Ransom-Note / Magazine-Cutout Kinetic Headlines + Halftone & 35mm Film Dust
 *
 * All Android graphics objects use `by lazy` so JVM unit tests remain safe.
 */
object MotionGraphicsFxEngine {

    private val camera3d by lazy { Camera() }
    private val matrix3d by lazy { Matrix() }

    private val shadowPaintAmbient by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
    private val shadowPaintContact by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
    private val inkClipPath by lazy { Path() }
    private val inkRimPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(95, 22, 18, 16)
        }
    }
    private val markerPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
        }
    }
    private val scribblePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    private val connectorPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    private val connectorDotPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }
    private val paperFiberPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    private val tileFillPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    }
    private val tileShadowPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(105, 18, 14, 10)
        }
    }
    private val tileTextPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }
    private val halftonePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(34, 24, 20, 18)
        }
    }
    private val dustPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }

    /**
     * Pure-Kotlin stop-motion "Posterize Time" quantizer (8 / 10 / 12 FPS).
     * Returns smooth `elapsedMs` unchanged when `fps <= 0`.
     */
    fun posterizeTimeMs(elapsedMs: Long, fps: Int): Long {
        if (fps <= 0 || elapsedMs <= 0L) return elapsedMs.coerceAtLeast(0L)
        val clampedFps = fps.coerceIn(4, 24)
        val stepMs = (1000.0 / clampedFps).toLong().coerceAtLeast(1L)
        return (elapsedMs / stepMs) * stepMs
    }

    /**
     * Deterministic subtle stop-motion boil (dxPx, dyPx, rotDeg) stepped at `fps`.
     */
    fun computeStopMotionBoil(
        elapsedMs: Long,
        fps: Int,
        seed: Int,
        unit: Float
    ): Triple<Float, Float, Float> {
        if (fps <= 0) return Triple(0f, 0f, 0f)
        val step = (posterizeTimeMs(elapsedMs, fps) / (1000L / fps.coerceIn(4, 24)).coerceAtLeast(1L)).toInt()
        val h1 = hashFloat(step * 31 + seed * 17 + 11)
        val h2 = hashFloat(step * 47 + seed * 23 + 37)
        val h3 = hashFloat(step * 61 + seed * 13 + 71)
        return Triple(
            (h1 - 0.5f) * 3.8f * unit,
            (h2 - 0.5f) * 3.2f * unit,
            (h3 - 0.5f) * 1.4f
        )
    }

    /**
     * Pure-Kotlin 3D shadow offset vector (dx, dy) in pixels based on `shadowDepth` (0..1.5) and Z-lift.
     */
    fun compute3dShadowOffset(shadowDepth: Float, zLift: Float, unit: Float): Pair<Float, Float> {
        val d = shadowDepth.coerceIn(0f, 1.5f)
        val lift = (1f + zLift.coerceIn(0f, 0.8f) * 0.65f)
        val dx = 14f * d * lift * unit
        val dy = 18f * d * lift * unit
        return dx to dy
    }

    /**
     * 1. Clean Tactile Paper Desk for Pure Cutout Mode (no arches, gates, maps, or busy frames).
     */
    fun drawCleanPaperDesk(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float,
        seed: Int
    ) {
        val baseColor = theme.bgHex
        canvas.drawColor(baseColor)

        // Subtle warm studio radial light (center brighter, soft tactile paper vignette at corners)
        val cx = width * 0.5f
        // v13.7.0 Studio overhead lamp pool + rich tactile cardstock vignette
        val cy = height * 0.42f
        val rad = max(width, height) * 0.82f
        val grad = RadialGradient(
            cx * 0.88f, cy, rad,
            intArrayOf(Color.argb(42, 255, 252, 240), Color.argb(10, 255, 248, 232), Color.argb(72, 24, 17, 10)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        tileFillPaint.shader = grad
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tileFillPaint)
        tileFillPaint.shader = null

        // Subtle tactile cross-grain paper fibers stepped at stop-motion FPS (or ~8fps)
        val effFps = if (stopMotionFps > 0) stopMotionFps else 8
        val step = (posterizeTimeMs(elapsedMs, effFps) / 140L).toInt()
        paperFiberPaint.strokeWidth = 1.3f * unit
        for (i in 0 until 38) {
            val fx = hashFloat(seed * 29 + i * 13 + step * 3) * width
            val fy = hashFloat(seed * 41 + i * 19 + step * 5) * height
            val len = (12f + hashFloat(seed + i * 7) * 32f) * unit
            val ang = hashFloat(seed + i * 23) * PI.toFloat() * 2f
            val dark = (i % 2 == 0)
            paperFiberPaint.color = if (dark) Color.argb(26, 48, 36, 24) else Color.argb(34, 255, 250, 240)
            canvas.drawLine(fx, fy, fx + cos(ang) * len, fy + sin(ang) * len, paperFiberPaint)
        }
    }

    /**
     * 1 + 3 + 4. Draws a cutout bitmap centered at (0, 0) with:
     *  - True alpha-silhouette 3D layered drop shadow (ambient + crisp directional contact shadow)
     *  - Optional 3D Paper Unfold hinge (PAPER_UNFOLD_3D)
     *  - Optional Ink-Bleed organic mask reveal (INK_BLEED_REVEAL)
     */
    fun draw3dCutoutWithShadow(
        canvas: Canvas,
        bmp: Bitmap,
        shadowDepth: Float,
        zLift: Float,
        motionPreset: MotionPreset,
        elapsedMs: Long,
        unit: Float,
        seed: Int,
        basePaint: Paint
    ) {
        if (bmp.isRecycled) return
        val hw = bmp.width * 0.5f
        val hh = bmp.height * 0.5f

        canvas.save()

        // 3D Paper Unfold crease hinge reveal (0..620ms)
        var foldShadeAlpha = 0
        if (motionPreset == MotionPreset.PAPER_UNFOLD_3D && elapsedMs < 650L) {
            val t = easeOutCubic((elapsedMs / 620f).coerceIn(0f, 1f))
            val angleDeg = (1f - t) * 78f * if (seed % 2 == 0) 1f else -1f
            camera3d.save()
            camera3d.setLocation(0f, 0f, -14f)
            camera3d.rotateY(angleDeg)
            matrix3d.reset()
            camera3d.getMatrix(matrix3d)
            camera3d.restore()
            canvas.concat(matrix3d)
            foldShadeAlpha = ((1f - t) * 95f).toInt().coerceIn(0, 120)
        }

        // Ink-Bleed / Watercolor organic mask reveal (0..780ms)
        var drawInkRim = false
        var inkRadius = 0f
        if (motionPreset == MotionPreset.INK_BLEED_REVEAL && elapsedMs < 820L) {
            val t = easeOutCubic((elapsedMs / 760f).coerceIn(0f, 1f))
            val maxR = kotlin.math.hypot(hw.toDouble(), hh.toDouble()).toFloat() * 1.15f
            inkRadius = max(8f, maxR * t)
            inkClipPath.reset()
            val lobes = 14
            for (i in 0..lobes) {
                val a = (i.toFloat() / lobes) * PI.toFloat() * 2f
                val wobble = 1f + 0.16f * sin(a * 3f + seed) + 0.09f * cos(a * 5f - seed * 0.7f)
                val r = inkRadius * wobble
                val px = cos(a) * r
                val py = sin(a) * r
                if (i == 0) inkClipPath.moveTo(px, py) else inkClipPath.lineTo(px, py)
            }
            inkClipPath.close()
            canvas.clipPath(inkClipPath)
            drawInkRim = t in 0.05f..0.94f
        }

        // v13.7.0 3-Tier Physical Paper Drop Shadow (wide soft ambient + mid penumbra + crisp desk contact)
        if (shadowDepth > 0.02f) {
            val depthClamped = shadowDepth.coerceIn(0f, 1.5f)
            val liftClamped = zLift.coerceIn(0f, 2.0f)
            val (dx, dy) = compute3dShadowOffset(depthClamped, liftClamped, unit)
            // Higher lift => softer, wider shadow; landing on desk => tighter, darker contact shadow
            val contactTightness = (1f - liftClamped * 0.24f).coerceIn(0.45f, 1.15f)
            val wideAlpha = (36f * depthClamped).toInt().coerceIn(10, 72)
            val midAlpha = (62f * depthClamped).toInt().coerceIn(16, 105)
            val conAlpha = (128f * depthClamped * contactTightness).toInt().coerceIn(26, 178)

            // Pass 1: Wide diffused studio ambient shadow
            shadowPaintAmbient.colorFilter = PorterDuffColorFilter(Color.argb(wideAlpha, 14, 9, 6), PorterDuff.Mode.SRC_IN)
            canvas.save()
            canvas.translate(dx * 1.78f, dy * 1.82f)
            canvas.scale(1.035f + liftClamped * 0.015f, 1.035f + liftClamped * 0.015f)
            canvas.drawBitmap(bmp, -hw, -hh, shadowPaintAmbient)
            canvas.restore()

            // Pass 2: Mid penumbra shadow
            shadowPaintAmbient.colorFilter = PorterDuffColorFilter(Color.argb(midAlpha, 18, 12, 8), PorterDuff.Mode.SRC_IN)
            canvas.save()
            canvas.translate(dx * 1.16f, dy * 1.20f)
            canvas.scale(1.014f, 1.014f)
            canvas.drawBitmap(bmp, -hw, -hh, shadowPaintAmbient)
            canvas.restore()

            // Pass 3: Crisp directional desk contact shadow
            shadowPaintContact.colorFilter = PorterDuffColorFilter(Color.argb(conAlpha, 22, 15, 10), PorterDuff.Mode.SRC_IN)
            canvas.save()
            canvas.translate(dx * 0.56f, dy * 0.62f)
            canvas.drawBitmap(bmp, -hw, -hh, shadowPaintContact)
            canvas.restore()
        }

        // Foreground cutout itself
        canvas.drawBitmap(bmp, -hw, -hh, basePaint)

        // Subtle hinge shadow + studio specular paper sheen during 3D paper unfold
        if (foldShadeAlpha > 4) {
            tileFillPaint.color = Color.argb(foldShadeAlpha, 18, 14, 10)
            canvas.drawRect(-hw, -hh, 0f, hh, tileFillPaint)
            tileFillPaint.color = Color.argb((foldShadeAlpha * 0.42f).toInt(), 255, 250, 236)
            canvas.drawRect(0f, -hh, hw * 0.45f, hh, tileFillPaint)
        }

        // Subtle watercolor bleed rim during ink-bleed reveal
        if (drawInkRim) {
            inkRimPaint.strokeWidth = 6f * unit
            canvas.drawPath(inkClipPath, inkRimPaint)
        }

        canvas.restore()
    }

    /**
     * 5. Vox Highlighter Sweep + Hand-Drawn Marker/Chalk Callouts around active cutout.
     */
    fun drawHighlighterAndScribble(
        canvas: Canvas,
        width: Int,
        height: Int,
        heroRect: RectF?,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        highlightSweep: Boolean,
        scribbleCallout: Boolean,
        unit: Float,
        seed: Int
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)

        if (highlightSweep) {
            val t = easeOutCubic(((effTime - 120L) / 680f).coerceIn(0f, 1f))
            if (t > 0.01f) {
                val barW = width * 0.56f * t
                val left = width * 0.22f
                val top = height * 0.135f
                val barH = 26f * unit
                markerPaint.color = Color.argb(138, 250, 204, 21) // Vox signature yellow highlighter
                canvas.save()
                canvas.rotate(-1.1f, left + barW * 0.5f, top + barH * 0.5f)
                canvas.drawRoundRect(RectF(left, top, left + barW, top + barH), 6f * unit, 6f * unit, markerPaint)
                canvas.restore()
            }
        }

        if (scribbleCallout && heroRect != null) {
            val t = easeOutCubic(((effTime - 220L) / 760f).coerceIn(0f, 1f))
            if (t > 0.02f) {
                val (bx, by, _) = computeStopMotionBoil(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 10, seed + 9, unit)
                val cx = heroRect.centerX() + bx
                val cy = heroRect.centerY() + by
                val rx = heroRect.width() * 0.56f
                val ry = heroRect.height() * 0.54f

                val loopPath = Path()
                val steps = 36
                for (i in 0..steps) {
                    val frac = i.toFloat() / steps
                    val a = -PI.toFloat() * 0.65f + frac * PI.toFloat() * 2.12f
                    val jitter = 1f + 0.045f * sin(a * 4f + seed)
                    val px = cx + cos(a) * rx * jitter
                    val py = cy + sin(a) * ry * jitter
                    if (i == 0) loopPath.moveTo(px, py) else loopPath.lineTo(px, py)
                }

                val pm = PathMeasure(loopPath, false)
                val trimPath = Path()
                pm.getSegment(0f, pm.length * t, trimPath, true)

                scribblePaint.color = accentHex
                scribblePaint.alpha = 215
                scribblePaint.strokeWidth = 5.5f * unit
                canvas.drawPath(trimPath, scribblePaint)

                // Kinetic chalk/marker doodle ticks at top-right of cutout
                if (t > 0.65f) {
                    val tickT = ((t - 0.65f) / 0.35f).coerceIn(0f, 1f)
                    val tx = cx + rx * 0.82f
                    val ty = cy - ry * 0.78f
                    scribblePaint.strokeWidth = 4.2f * unit
                    for (k in 0..2) {
                        val ang = (-0.95f + k * 0.42f)
                        val len = (18f + k * 5f) * unit * tickT
                        canvas.drawLine(tx, ty, tx + cos(ang) * len, ty + sin(ang) * len, scribblePaint)
                    }
                }
            }
        }
    }

    /**
     * 7. Animated Trim-Path Dashed Connector Line between two cutouts/layers.
     */
    fun drawDashedConnector(
        canvas: Canvas,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = easeOutCubic(((effTime - 260L) / 720f).coerceIn(0f, 1f))
        if (t <= 0.02f) return

        val midX = (fromX + toX) * 0.5f
        val midY = min(fromY, toY) - 48f * unit
        val curve = Path().apply {
            moveTo(fromX, fromY)
            quadTo(midX, midY, toX, toY)
        }
        val pm = PathMeasure(curve, false)
        val trim = Path()
        pm.getSegment(0f, pm.length * t, trim, true)

        connectorPaint.color = accentHex
        connectorPaint.alpha = 225
        connectorPaint.strokeWidth = 4.2f * unit
        connectorPaint.pathEffect = DashPathEffect(floatArrayOf(16f * unit, 11f * unit), -(effTime * 0.04f))
        canvas.drawPath(trim, connectorPaint)
        connectorPaint.pathEffect = null

        // Start node dot
        connectorDotPaint.color = accentHex
        canvas.drawCircle(fromX, fromY, 6.5f * unit, connectorDotPaint)

        // Animated arrowhead at current tip
        val pos = FloatArray(2)
        val tan = FloatArray(2)
        if (pm.getPosTan(pm.length * t, pos, tan)) {
            val ang = atan2(tan[1].toDouble(), tan[0].toDouble()).toFloat()
            val headLen = 15f * unit
            val a1 = ang + 2.55f
            val a2 = ang - 2.55f
            connectorPaint.strokeWidth = 4.5f * unit
            canvas.drawLine(pos[0], pos[1], pos[0] + cos(a1) * headLen, pos[1] + sin(a1) * headLen, connectorPaint)
            canvas.drawLine(pos[0], pos[1], pos[0] + cos(a2) * headLen, pos[1] + sin(a2) * headLen, connectorPaint)
        }
    }

    /**
     * 8A. Ransom-Note / Magazine-Cutout Kinetic Headline (alternating tilted editorial letter tiles).
     */
    fun drawRansomNoteHeadline(
        canvas: Canvas,
        rawText: String,
        centerX: Float,
        centerY: Float,
        maxWidth: Float,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        seed: Int,
        customTypeface: Typeface?
    ) {
        val text = rawText.trim().uppercase().take(28)
        if (text.isEmpty()) return

        val paletteBg = intArrayOf(
            Color.rgb(245, 240, 226),
            Color.rgb(24, 24, 28),
            accentHex,
            Color.rgb(250, 204, 21),
            Color.rgb(217, 56, 46)
        )
        val paletteFg = intArrayOf(
            Color.rgb(22, 20, 18),
            Color.rgb(248, 244, 234),
            Color.WHITE,
            Color.rgb(20, 18, 16),
            Color.WHITE
        )

        val charCount = text.length
        val tileW = min(38f * unit, (maxWidth * 0.92f) / max(1, charCount))
        val tileH = tileW * 1.24f
        val totalW = tileW * charCount
        var curX = centerX - totalW * 0.5f + tileW * 0.5f

        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 10)
        tileTextPaint.typeface = customTypeface ?: Typeface.DEFAULT_BOLD
        tileTextPaint.textSize = tileW * 0.78f

        for (i in text.indices) {
            val ch = text[i]
            if (ch != ' ') {
                val delay = i * 28L
                val pop = easeOutCubic(((effTime - delay) / 220f).coerceIn(0f, 1f))
                if (pop > 0.02f) {
                    val idx = (i + seed) % paletteBg.size
                    val rot = (hashFloat(seed * 19 + i * 37) - 0.5f) * 11f
                    val dy = (hashFloat(seed * 23 + i * 41) - 0.5f) * 6f * unit
                    val rect = RectF(-tileW * 0.44f, -tileH * 0.46f, tileW * 0.44f, tileH * 0.46f)

                    canvas.save()
                    canvas.translate(curX, centerY + dy)
                    canvas.rotate(rot)
                    canvas.scale(0.6f + 0.4f * pop, 0.6f + 0.4f * pop)

                    // Mini 3D drop shadow under magazine tile
                    canvas.save()
                    canvas.translate(3.5f * unit, 4.5f * unit)
                    canvas.drawRect(rect, tileShadowPaint)
                    canvas.restore()

                    tileFillPaint.color = paletteBg[idx]
                    canvas.drawRect(rect, tileFillPaint)

                    tileTextPaint.color = paletteFg[idx]
                    val fm = tileTextPaint.fontMetrics
                    val baseY = -(fm.ascent + fm.descent) * 0.5f
                    canvas.drawText(ch.toString(), 0f, baseY, tileTextPaint)
                    canvas.restore()
                }
            }
            curX += tileW
        }
    }

    /**
     * 8B. Editorial Halftone Print Screen + 35mm Film Dust & Hairline Scratches.
     */
    fun drawHalftoneAndFilmDust(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float,
        seed: Int
    ) {
        // Corner halftone dot clusters (editorial print feel)
        val stepPx = (16f * unit).coerceAtLeast(10f)
        val cols = 9
        val rows = 7
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val fade = 1f - ((r + c).toFloat() / (rows + cols))
                if (fade > 0.15f) {
                    val rad = (3.4f * unit) * fade
                    // Top-left cluster
                    canvas.drawCircle(14f * unit + c * stepPx, 14f * unit + r * stepPx, rad, halftonePaint)
                    // Bottom-right cluster
                    canvas.drawCircle(width - 14f * unit - c * stepPx, height - 14f * unit - r * stepPx, rad, halftonePaint)
                }
            }
        }

        // Animated 35mm film dust specks & 1-2 vertical hairline scratches (stepped at 10-12 FPS)
        val fps = if (stopMotionFps > 0) stopMotionFps else 10
        val frame = (posterizeTimeMs(elapsedMs, fps) / (1000L / fps).coerceAtLeast(1L)).toInt()
        dustPaint.strokeWidth = 1.4f * unit
        for (i in 0 until 18) {
            val dx = hashFloat(frame * 17 + i * 29 + seed) * width
            val dy = hashFloat(frame * 31 + i * 13 + seed) * height
            val bright = (i % 3 == 0)
            dustPaint.color = if (bright) Color.argb(65, 255, 252, 240) else Color.argb(55, 25, 20, 16)
            val rad = (1.2f + hashFloat(frame + i * 7) * 2.2f) * unit
            canvas.drawCircle(dx, dy, rad, dustPaint)
        }
        // Subtle vertical film scratch every ~3 frames
        if (frame % 3 == 0) {
            val sx = hashFloat(frame * 53 + seed * 7) * width
            dustPaint.color = Color.argb(42, 255, 250, 238)
            dustPaint.strokeWidth = 1.1f * unit
            canvas.drawLine(sx, 0f, sx + 3f * unit, height.toFloat(), dustPaint)
        }
    }


    /**
     * v12.2.0 Feature #2: Crisp warm-white die-cut sticker outline directly around an alpha cutout
     * (no heavy torn-paper card backing — matches clean editorial paper-cutout style).
     */
    fun applyThinWhiteDieCutEdge(src: Bitmap, strokePx: Int = 7): Bitmap {
        if (src.isRecycled) return src
        val pad = strokePx.coerceIn(3, 18) + 2
        val outW = src.width + pad * 2
        val outH = src.height + pad * 2
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.rgb(250, 246, 236), PorterDuff.Mode.SRC_IN)
        }
        val dirs = 12
        for (i in 0 until dirs) {
            val a = (i.toFloat() / dirs) * PI.toFloat() * 2f
            val dx = cos(a) * strokePx
            val dy = sin(a) * strokePx
            c.drawBitmap(src, pad + dx, pad + dy, whitePaint)
        }
        c.drawBitmap(src, pad.toFloat(), pad.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /**
     * v12.2.0 Feature #1: 2.5D Layered Paper Scenery Strips with independent parallax & cast 3D paper shadows.
     * Presets: "MOUNTAINS_FOREST", "CITY_SKYLINE", "OCEAN_WAVES", "CLOUDS_SUNBURST".
     */
    fun drawPaperDioramaLayers(
        canvas: Canvas,
        width: Int,
        height: Int,
        preset: String,
        theme: VoxTheme,
        progress: Float,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float,
        seed: Int
    ) {
        if (preset.isBlank() || preset == "NONE") return
        val w = width.toFloat()
        val h = height.toFloat()
        val effElapsed = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val pShift = (progress - 0.5f) * 56f * unit
        val bob = sin(effElapsed / 1000.0 * 1.1).toFloat() * 3.5f * unit

        fun drawShadowedPath(path: Path, fillColor: Int, shadowOffset: Float) {
            canvas.save()
            canvas.translate(shadowOffset * 0.65f, shadowOffset)
            tileShadowPaint.color = Color.argb(72, 18, 12, 8)
            canvas.drawPath(path, tileShadowPaint)
            canvas.restore()
            tileFillPaint.color = fillColor
            canvas.drawPath(path, tileFillPaint)
        }

        when (preset) {
            "MOUNTAINS_FOREST" -> {
                // Far layer: snow-capped blue/teal paper mountains (0.35x parallax)
                val farDx = pShift * 0.35f
                val mtn = Path().apply {
                    moveTo(-80f * unit + farDx, h)
                    lineTo(-40f * unit + farDx, h * 0.54f)
                    lineTo(w * 0.22f + farDx, h * 0.34f)
                    lineTo(w * 0.44f + farDx, h * 0.52f)
                    lineTo(w * 0.68f + farDx, h * 0.30f)
                    lineTo(w * 0.92f + farDx, h * 0.50f)
                    lineTo(w + 80f * unit + farDx, h * 0.42f)
                    lineTo(w + 80f * unit + farDx, h)
                    close()
                }
                drawShadowedPath(mtn, Color.rgb(34, 118, 134), 10f * unit)

                // Snow caps on the two main peaks
                val cap1 = Path().apply {
                    moveTo(w * 0.22f + farDx, h * 0.34f)
                    lineTo(w * 0.14f + farDx, h * 0.42f)
                    lineTo(w * 0.20f + farDx, h * 0.40f)
                    lineTo(w * 0.25f + farDx, h * 0.43f)
                    lineTo(w * 0.30f + farDx, h * 0.41f)
                    close()
                }
                val cap2 = Path().apply {
                    moveTo(w * 0.68f + farDx, h * 0.30f)
                    lineTo(w * 0.60f + farDx, h * 0.39f)
                    lineTo(w * 0.66f + farDx, h * 0.37f)
                    lineTo(w * 0.72f + farDx, h * 0.40f)
                    lineTo(w * 0.77f + farDx, h * 0.38f)
                    close()
                }
                tileFillPaint.color = Color.rgb(248, 246, 240)
                canvas.drawPath(cap1, tileFillPaint)
                canvas.drawPath(cap2, tileFillPaint)

                // Mid layer: layered cut-paper pine trees (0.7x parallax)
                val midDx = pShift * 0.7f
                val trees = Path().apply {
                    moveTo(-60f * unit + midDx, h)
                    val peaks = 11
                    for (i in 0..peaks) {
                        val px = -40f * unit + midDx + (i.toFloat() / peaks) * (w + 100f * unit)
                        val peakH = h * (0.48f + hashFloat(seed + i * 19) * 0.16f)
                        lineTo(px, peakH)
                        lineTo(px + (w / peaks) * 0.48f, h * 0.72f)
                    }
                    lineTo(w + 80f * unit + midDx, h)
                    close()
                }
                drawShadowedPath(trees, Color.rgb(46, 134, 92), 12f * unit)

                // Near layer: warm terracotta/crimson hillside strip (1.0x parallax)
                val nearDx = pShift * 1.0f
                val hill = Path().apply {
                    moveTo(-60f * unit + nearDx, h)
                    lineTo(-60f * unit + nearDx, h * 0.79f + bob * 0.4f)
                    quadTo(w * 0.28f + nearDx, h * 0.70f, w * 0.56f + nearDx, h * 0.80f)
                    quadTo(w * 0.82f + nearDx, h * 0.88f, w + 60f * unit + nearDx, h * 0.75f)
                    lineTo(w + 60f * unit + nearDx, h)
                    close()
                }
                drawShadowedPath(hill, Color.rgb(196, 62, 52), 11f * unit)
            }
            "CITY_SKYLINE" -> {
                val farDx = pShift * 0.35f
                val farCity = Path().apply {
                    moveTo(-60f * unit + farDx, h)
                    var x = -40f * unit + farDx
                    var i = 0
                    while (x < w + 80f * unit) {
                        val bw = (52f + hashFloat(seed + i * 11) * 58f) * unit
                        val bh = h * (0.40f + hashFloat(seed + i * 23) * 0.24f)
                        lineTo(x, bh)
                        lineTo(x + bw, bh)
                        x += bw
                        i++
                    }
                    lineTo(w + 100f * unit, h)
                    close()
                }
                drawShadowedPath(farCity, Color.rgb(48, 58, 76), 10f * unit)

                val nearDx = pShift * 0.85f
                val nearCity = Path().apply {
                    moveTo(-60f * unit + nearDx, h)
                    var x = -30f * unit + nearDx
                    var i = 0
                    while (x < w + 80f * unit) {
                        val bw = (64f + hashFloat(seed + 100 + i * 17) * 70f) * unit
                        val bh = h * (0.58f + hashFloat(seed + 100 + i * 29) * 0.20f)
                        lineTo(x, bh)
                        lineTo(x + bw, bh)
                        x += bw
                        i++
                    }
                    lineTo(w + 100f * unit, h)
                    close()
                }
                drawShadowedPath(nearCity, Color.rgb(28, 34, 46), 12f * unit)
            }
            "OCEAN_WAVES" -> {
                val waveColors = intArrayOf(
                    Color.rgb(44, 126, 158),
                    Color.rgb(28, 94, 132),
                    Color.rgb(18, 64, 98)
                )
                for (layer in 0..2) {
                    val baseY = h * (0.62f + layer * 0.11f)
                    val dx = pShift * (0.4f + layer * 0.35f) + sin(effElapsed / 1000.0 * (1.2 + layer * 0.3)).toFloat() * 14f * unit
                    val wave = Path().apply {
                        moveTo(-80f * unit, h)
                        lineTo(-80f * unit, baseY)
                        val bumps = 8
                        val segW = (w + 160f * unit) / bumps
                        for (b in 0 until bumps) {
                            val x0 = -80f * unit + b * segW + dx
                            quadTo(x0 + segW * 0.5f, baseY - (26f - layer * 4f) * unit, x0 + segW, baseY)
                        }
                        lineTo(w + 100f * unit, h)
                        close()
                    }
                    drawShadowedPath(wave, waveColors[layer], (9f + layer * 2f) * unit)
                }
            }
            "CLOUDS_SUNBURST" -> {
                // Warm paper sunburst rays
                val cx = w * 0.5f + pShift * 0.25f
                val cy = h * 0.44f
                val maxR = max(w, h) * 0.9f
                val rays = 14
                tileFillPaint.color = Color.argb(38, Color.red(theme.accentHex), Color.green(theme.accentHex), Color.blue(theme.accentHex))
                for (i in 0 until rays) {
                    val a0 = (i.toFloat() / rays) * PI.toFloat() * 2f + (effElapsed / 1000f) * 0.08f
                    val a1 = a0 + (PI.toFloat() / rays) * 0.85f
                    val ray = Path().apply {
                        moveTo(cx, cy)
                        lineTo(cx + cos(a0) * maxR, cy + sin(a0) * maxR)
                        lineTo(cx + cos(a1) * maxR, cy + sin(a1) * maxR)
                        close()
                    }
                    canvas.drawPath(ray, tileFillPaint)
                }
                // 3 floating layered die-cut clouds with cast shadows
                val cloudSpots = listOf(Triple(0.18f, 0.24f, 0.9f), Triple(0.80f, 0.28f, 1.05f), Triple(0.52f, 0.19f, 0.75f))
                cloudSpots.forEachIndexed { idx, (fx, fy, sc) ->
                    val ccx = w * fx + pShift * (0.45f + idx * 0.25f)
                    val ccy = h * fy + bob * (if (idx % 2 == 0) 1f else -1f)
                    val r = 28f * sc * unit
                    val cloud = Path().apply {
                        addCircle(ccx - r * 0.9f, ccy, r * 0.72f, Path.Direction.CW)
                        addCircle(ccx, ccy - r * 0.25f, r, Path.Direction.CW)
                        addCircle(ccx + r * 0.95f, ccy + r * 0.05f, r * 0.74f, Path.Direction.CW)
                        addRect(ccx - r * 0.9f, ccy, ccx + r * 0.95f, ccy + r * 0.72f, Path.Direction.CW)
                    }
                    drawShadowedPath(cloud, Color.rgb(250, 246, 236), 8f * unit)
                }
            }
        }
    }

    /**
     * v12.2.0 Feature #4: Cutout Ambient Props — Rising Paper Steam Wisps, 4-Point Sparkles, or Motion Lines.
     * Presets: "STEAM_WISPS", "SPARKLES", "MOTION_LINES".
     */
    fun drawCutoutAmbientProp(
        canvas: Canvas,
        width: Int,
        height: Int,
        heroRect: RectF?,
        propPreset: String,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        if (propPreset.isBlank() || propPreset == "NONE") return
        val box = heroRect ?: RectF(width * 0.25f, height * 0.25f, width * 0.75f, height * 0.75f)
        val fps = if (stopMotionFps > 0) stopMotionFps else 10
        val effElapsed = posterizeTimeMs(elapsedMs, fps)
        val tSec = effElapsed / 1000f

        when (propPreset) {
            "STEAM_WISPS" -> {
                // Rising paper-cutout steam puffs with 3D cast shadows (matches coffee steam in reference!)
                for (i in 0 until 4) {
                    val cycle = ((tSec * 0.42f + i * 0.26f) % 1f)
                    val fade = sin(cycle * PI.toFloat()).coerceIn(0f, 1f)
                    if (fade < 0.05f) continue
                    val sx = box.centerX() - box.width() * 0.26f + i * (box.width() * 0.16f) + sin(cycle * 5f + i).toFloat() * 14f * unit
                    val sy = box.centerY() - cycle * (box.height() * 0.58f)
                    val wispR = (14f + 10f * fade) * unit
                    val wisp = Path().apply {
                        addCircle(sx, sy, wispR, Path.Direction.CW)
                        addCircle(sx + wispR * 0.65f, sy - wispR * 0.45f, wispR * 0.72f, Path.Direction.CW)
                        addCircle(sx - wispR * 0.55f, sy + wispR * 0.35f, wispR * 0.62f, Path.Direction.CW)
                    }
                    canvas.save()
                    canvas.translate(5f * unit, 6f * unit)
                    tileShadowPaint.color = Color.argb((68 * fade).toInt(), 20, 14, 10)
                    canvas.drawPath(wisp, tileShadowPaint)
                    canvas.restore()

                    tileFillPaint.color = Color.argb((220 * fade).toInt(), 248, 242, 224)
                    canvas.drawPath(wisp, tileFillPaint)
                }
            }
            "SPARKLES" -> {
                val frame = (effElapsed / (1000L / fps).coerceAtLeast(1L)).toInt()
                for (i in 0 until 6) {
                    val ang = (i.toFloat() / 6f) * PI.toFloat() * 2f + 0.35f
                    val distX = box.width() * (0.48f + 0.12f * hashFloat(seed + i * 11))
                    val distY = box.height() * (0.46f + 0.12f * hashFloat(seed + i * 17))
                    val sx = box.centerX() + cos(ang) * distX
                    val sy = box.centerY() + sin(ang) * distY
                    val pulse = 0.55f + 0.45f * sin(tSec * 4.5f + i * 1.3f)
                    val r = (12f + 7f * hashFloat(frame + i * 13)) * unit * pulse
                    val star = Path().apply {
                        moveTo(sx, sy - r)
                        quadTo(sx, sy, sx + r, sy)
                        quadTo(sx, sy, sx, sy + r)
                        quadTo(sx, sy, sx - r, sy)
                        quadTo(sx, sy, sx, sy - r)
                        close()
                    }
                    tileFillPaint.color = if (i % 2 == 0) Color.rgb(250, 204, 21) else Color.rgb(252, 248, 238)
                    canvas.drawPath(star, tileFillPaint)
                }
            }
            "MOTION_LINES" -> {
                val frame = (effElapsed / (1000L / fps).coerceAtLeast(1L)).toInt()
                scribblePaint.color = accentHex
                scribblePaint.alpha = 200
                scribblePaint.strokeWidth = 3.8f * unit
                val cx = box.centerX()
                val cy = box.centerY()
                for (i in 0 until 10) {
                    val ang = (i.toFloat() / 10f) * PI.toFloat() * 2f + hashFloat(frame * 7 + i * 13) * 0.18f
                    val r0 = max(box.width(), box.height()) * 0.52f
                    val r1 = r0 + (22f + hashFloat(frame * 11 + i * 19) * 26f) * unit
                    canvas.drawLine(
                        cx + cos(ang) * r0, cy + sin(ang) * r0,
                        cx + cos(ang) * r1, cy + sin(ang) * r1,
                        scribblePaint
                    )
                }
            }
        }
    }


    // ==================== v12.3.0 VIRAL & 2026 MOTION GRAPHICS FX ====================

    /**
     * v12.3.0 #1: Text Behind Subject ("Depth Sandwich").
     * Draws giant editorial display typography behind the floating cutout so the subject overlaps
     * the letters and casts its 3D drop shadow directly onto the text.
     */
    fun drawTextBehindSubject(
        canvas: Canvas,
        rawText: String,
        width: Int,
        height: Int,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val clean = rawText.trim().uppercase().ifBlank { "THE STORY" }.take(28)
        val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val lines = if (words.size >= 3) {
            val mid = (words.size + 1) / 2
            listOf(words.take(mid).joinToString(" "), words.drop(mid).joinToString(" "))
        } else listOf(clean)

        val effElapsed = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = easeOutCubic((effElapsed / 520f).coerceIn(0f, 1f))
        val slideY = (1f - t) * 44f * unit

        tileTextPaint.typeface = customTypeface ?: Typeface.DEFAULT_BOLD
        tileTextPaint.textAlign = Paint.Align.CENTER
        val baseSize = (width * 0.145f).coerceIn(64f * unit, 170f * unit)

        lines.forEachIndexed { idx, line ->
            tileTextPaint.textSize = baseSize
            val measured = tileTextPaint.measureText(line).coerceAtLeast(1f)
            if (measured > width * 0.90f) {
                tileTextPaint.textSize = baseSize * ((width * 0.90f) / measured)
            }
            val cy = height * (if (lines.size == 1) 0.50f else if (idx == 0) 0.41f else 0.59f) + slideY
            // Crisp depth shadow + bold display fill
            tileTextPaint.color = Color.argb((72 * t).toInt(), 18, 14, 12)
            canvas.drawText(line, width * 0.5f + 5f * unit, cy + 7f * unit, tileTextPaint)

            tileTextPaint.color = if (idx == 0) Color.argb((230 * t).toInt(), 26, 22, 20) else accentHex
            tileTextPaint.alpha = (230 * t).toInt().coerceIn(0, 255)
            canvas.drawText(line, width * 0.5f, cy, tileTextPaint)
        }
    }

    /**
     * v12.3.0 #2: Documentary Magnifying Glass / Evidence Loupe.
     * Glides a realistic glass lens with 1.75x magnified zoom, specular glare, brass rim, handle, and cast shadow.
     */
    fun drawMagnifyingGlassLoupe(
        canvas: Canvas,
        heroBmp: Bitmap?,
        heroRect: RectF?,
        width: Int,
        height: Int,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float
    ) {
        if (heroBmp == null || heroBmp.isRecycled || heroRect == null) return
        val effElapsed = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val tSec = effElapsed / 1000f
        val pop = easeOutCubic(((effElapsed - 180L) / 360f).coerceIn(0f, 1f))
        if (pop <= 0.02f) return

        val radius = (min(width, height) * 0.135f) * pop
        val lx = heroRect.centerX() + sin(tSec * 1.15f) * heroRect.width() * 0.24f
        val ly = heroRect.centerY() - heroRect.height() * 0.08f + cos(tSec * 0.85f) * heroRect.height() * 0.16f

        // Cast shadow behind loupe + handle
        val handleAng = 0.78f
        val hx0 = lx + cos(handleAng) * radius
        val hy0 = ly + sin(handleAng) * radius
        val hx1 = lx + cos(handleAng) * (radius * 2.15f)
        val hy1 = ly + sin(handleAng) * (radius * 2.15f)

        scribblePaint.color = Color.argb(95, 16, 12, 8)
        scribblePaint.strokeWidth = 16f * unit * pop
        canvas.drawLine(hx0 + 7f * unit, hy0 + 9f * unit, hx1 + 7f * unit, hy1 + 9f * unit, scribblePaint)
        tileShadowPaint.color = Color.argb(90, 16, 12, 8)
        canvas.drawCircle(lx + 7f * unit, ly + 9f * unit, radius + 5f * unit, tileShadowPaint)

        // Wooden/dark metallic loupe handle
        scribblePaint.color = Color.rgb(42, 34, 28)
        scribblePaint.strokeWidth = 14f * unit * pop
        canvas.drawLine(hx0, hy0, hx1, hy1, scribblePaint)

        // Magnified glass interior (1.75x zoom of heroBmp centered at loupe position)
        val lensPath = Path().apply { addCircle(lx, ly, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(lensPath)
        tileFillPaint.color = Color.rgb(245, 240, 228)
        canvas.drawCircle(lx, ly, radius, tileFillPaint)

        val zoom = 1.75f
        val magRect = RectF(
            lx + (heroRect.left - lx) * zoom,
            ly + (heroRect.top - ly) * zoom,
            lx + (heroRect.right - lx) * zoom,
            ly + (heroRect.bottom - ly) * zoom
        )
        canvas.drawBitmap(heroBmp, null, magRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        // Subtle convex glass tint & curved specular highlight
        tileFillPaint.color = Color.argb(24, 180, 232, 255)
        canvas.drawCircle(lx, ly, radius, tileFillPaint)
        tileFillPaint.color = Color.argb(82, 255, 255, 255)
        canvas.drawOval(
            RectF(lx - radius * 0.62f, ly - radius * 0.72f, lx + radius * 0.15f, ly - radius * 0.25f),
            tileFillPaint
        )
        canvas.restore()

        // Brass/graphite bezel rim
        scribblePaint.color = Color.rgb(212, 168, 72)
        scribblePaint.strokeWidth = 7.5f * unit * pop
        canvas.drawCircle(lx, ly, radius, scribblePaint)
        scribblePaint.color = Color.rgb(40, 32, 24)
        scribblePaint.strokeWidth = 2.4f * unit * pop
        canvas.drawCircle(lx, ly, radius + 3.5f * unit, scribblePaint)
    }

    /**
     * v12.3.0 #3: Liquid Glass (Glassmorphism 2.0) & Bento Grid Floating Fact Cards.
     */
    fun drawLiquidGlassBento(
        canvas: Canvas,
        width: Int,
        height: Int,
        sceneIndex: Int,
        headline: String,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val effElapsed = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t1 = easeOutCubic(((effElapsed - 140L) / 420f).coerceIn(0f, 1f))
        val t2 = easeOutCubic(((effElapsed - 280L) / 420f).coerceIn(0f, 1f))
        if (t1 <= 0.02f) return

        val cardW = width * 0.24f
        val cardH = 66f * unit
        val margin = 22f * unit

        fun drawGlassCard(rect: RectF, title: String, subtitle: String, animT: Float) {
            if (animT <= 0.02f) return
            canvas.save()
            val slide = (1f - animT) * 26f * unit
            canvas.translate(0f, slide)

            // Soft ambient drop shadow
            tileShadowPaint.color = Color.argb((58 * animT).toInt(), 10, 14, 24)
            canvas.drawRoundRect(
                RectF(rect.left + 4f * unit, rect.top + 8f * unit, rect.right + 4f * unit, rect.bottom + 8f * unit),
                16f * unit, 16f * unit, tileShadowPaint
            )

            // Frosted translucent Liquid Glass fill
            tileFillPaint.color = Color.argb((148 * animT).toInt(), 252, 254, 255)
            canvas.drawRoundRect(rect, 16f * unit, 16f * unit, tileFillPaint)

            // Luminous specular top-edge bevel
            scribblePaint.color = Color.argb((210 * animT).toInt(), 255, 255, 255)
            scribblePaint.strokeWidth = 2.2f * unit
            canvas.drawRoundRect(rect, 16f * unit, 16f * unit, scribblePaint)

            // Accent pill indicator
            tileFillPaint.color = accentHex
            tileFillPaint.alpha = (230 * animT).toInt()
            canvas.drawRoundRect(
                RectF(rect.left + 12f * unit, rect.top + 12f * unit, rect.left + 18f * unit, rect.bottom - 12f * unit),
                3f * unit, 3f * unit, tileFillPaint
            )

            tileTextPaint.typeface = customTypeface ?: Typeface.DEFAULT_BOLD
            tileTextPaint.textAlign = Paint.Align.LEFT
            tileTextPaint.textSize = 13f * unit
            tileTextPaint.color = Color.argb((230 * animT).toInt(), 24, 28, 38)
            canvas.drawText(title.take(16), rect.left + 28f * unit, rect.top + 29f * unit, tileTextPaint)

            tileTextPaint.textSize = 11f * unit
            tileTextPaint.color = Color.argb((180 * animT).toInt(), 64, 72, 88)
            canvas.drawText(subtitle.take(20), rect.left + 28f * unit, rect.top + 49f * unit, tileTextPaint)
            tileTextPaint.textAlign = Paint.Align.CENTER
            canvas.restore()
        }

        val r1 = RectF(margin, height * 0.24f, margin + cardW, height * 0.24f + cardH)
        val r2 = RectF(width - margin - cardW, height * 0.24f, width - margin, height * 0.24f + cardH)
        val label1 = "SCENE ${String.format("%02d", sceneIndex + 1)}"
        val sub1 = headline.ifBlank { "KEY INSIGHT" }.uppercase()
        drawGlassCard(r1, label1, sub1, t1)
        drawGlassCard(r2, "LIVE FOCUS", "2.5D DEPTH STAGE", t2)
    }

    /**
     * v12.3.0 #4A: RGB Chromatic Split around cutout on beat impacts.
     */
    fun drawRgbChromaticSplit(
        canvas: Canvas,
        bmp: Bitmap,
        elapsedMs: Long,
        unit: Float
    ) {
        if (bmp.isRecycled) return
        val pulse = kotlin.math.abs(sin((elapsedMs / 1000.0) * PI * 1.4)).toFloat()
        val burst = if (elapsedMs < 360L) (1f - elapsedMs / 360f) else pulse * 0.45f
        val offset = (5f + 11f * burst) * unit
        val hw = bmp.width * 0.5f
        val hh = bmp.height * 0.5f

        shadowPaintAmbient.colorFilter = PorterDuffColorFilter(Color.argb(128, 255, 36, 84), PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bmp, -hw - offset, -hh - offset * 0.25f, shadowPaintAmbient)

        shadowPaintContact.colorFilter = PorterDuffColorFilter(Color.argb(128, 0, 236, 255), PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bmp, -hw + offset, -hh + offset * 0.25f, shadowPaintContact)
    }

    /**
     * v12.3.0 #4B: Bold Two-Tone Duochrome Wash.
     */
    fun drawDuochromeWash(
        canvas: Canvas,
        width: Int,
        height: Int,
        accentHex: Int
    ) {
        tileFillPaint.color = Color.argb(58, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tileFillPaint)
        tileFillPaint.color = Color.argb(38, 12, 16, 36)
        canvas.drawRect(0f, height * 0.55f, width.toFloat(), height.toFloat(), tileFillPaint)
    }

    /**
     * v12.3.0 #5: Liquid Ink Splash & Burning Paper Ember Transitions (0..560ms).
     */
    fun drawProTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        transitionKey: String,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        sceneSeed: Int
    ) {
        if (elapsedMs < 0L || elapsedMs > 560L) return
        val t = easeOutCubic((elapsedMs / 560f).coerceIn(0f, 1f))
        val w = width.toFloat()
        val h = height.toFloat()

        when (transitionKey) {
            "liquid_ink_splash" -> {
                // Organic multi-lobe fluid ink blobs sweeping out to uncover the new scene
                val inv = 1f - t
                if (inv <= 0.02f) return
                tileFillPaint.color = Color.argb((240 * inv).toInt().coerceIn(0, 255), 16, 14, 18)
                val blobs = 7
                for (i in 0 until blobs) {
                    val bx = (i.toFloat() / (blobs - 1)) * w
                    val by = h * (0.25f + hashFloat(sceneSeed + i * 17) * 0.50f)
                    val maxR = max(w, h) * 0.42f * inv * (0.8f + 0.4f * hashFloat(sceneSeed + i * 29))
                    canvas.drawCircle(bx, by, maxR, tileFillPaint)
                }
                // Accent liquid rim drops
                tileFillPaint.color = Color.argb((190 * inv).toInt().coerceIn(0, 255), Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                for (i in 0 until 10) {
                    val dx = hashFloat(sceneSeed * 3 + i * 19) * w
                    val dy = hashFloat(sceneSeed * 5 + i * 23) * h
                    canvas.drawCircle(dx, dy, (12f + 18f * inv) * unit, tileFillPaint)
                }
            }
            "burning_paper_ember" -> {
                // Ragged burning parchment edge with glowing orange-gold ember rim & drifting sparks
                val edgeX = w * t
                val burnPath = Path().apply {
                    moveTo(w, 0f)
                    lineTo(edgeX, 0f)
                    val steps = 18
                    for (i in 1..steps) {
                        val y = (i.toFloat() / steps) * h
                        val jag = (hashFloat(sceneSeed * 11 + i * 31) - 0.5f) * 56f * unit
                        lineTo((edgeX + jag).coerceIn(0f, w), y)
                    }
                    lineTo(w, h)
                    close()
                }
                tileFillPaint.color = Color.argb((235 * (1f - t * 0.35f)).toInt(), 24, 18, 14)
                canvas.drawPath(burnPath, tileFillPaint)

                // Glowing ember rim
                scribblePaint.color = Color.argb(235, 255, 118, 18)
                scribblePaint.strokeWidth = 10f * unit
                canvas.drawPath(burnPath, scribblePaint)
                scribblePaint.color = Color.argb(215, 255, 232, 112)
                scribblePaint.strokeWidth = 4f * unit
                canvas.drawPath(burnPath, scribblePaint)

                // Drifting ember sparks
                for (i in 0 until 14) {
                    val sy = hashFloat(sceneSeed + i * 19) * h
                    val sx = edgeX - hashFloat(sceneSeed + i * 29) * 48f * unit
                    tileFillPaint.color = if (i % 2 == 0) Color.rgb(255, 196, 54) else Color.rgb(255, 92, 24)
                    canvas.drawCircle(sx, sy, (2.5f + hashFloat(i * 13) * 3.5f) * unit, tileFillPaint)
                }
            }
        }
    }

    /**
     * v12.3.0 #6: 3D Grid Shatter / Exploding Tile Reveal (4x4 3D tiles assembling into cutout).
     */
    fun draw3dGridShatter(
        canvas: Canvas,
        bmp: Bitmap,
        elapsedMs: Long,
        shadowDepth: Float,
        unit: Float,
        seed: Int,
        basePaint: Paint
    ) {
        if (bmp.isRecycled) return
        val t = easeOutCubic((elapsedMs / 680f).coerceIn(0f, 1f))
        if (t >= 0.985f) {
            draw3dCutoutWithShadow(canvas, bmp, shadowDepth, 0.35f, MotionPreset.POP_IN, elapsedMs, unit, seed, basePaint)
            return
        }
        val cols = 4
        val rows = 4
        val tileW = bmp.width / cols
        val tileH = bmp.height / rows
        val hw = bmp.width * 0.5f
        val hh = bmp.height * 0.5f

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                val stagger = (idx * 0.032f)
                val localT = easeOutCubic(((t - stagger) / (1f - stagger).coerceAtLeast(0.15f)).coerceIn(0f, 1f))
                val inv = 1f - localT
                val srcRect = android.graphics.Rect(c * tileW, r * tileH, (c + 1) * tileW, (r + 1) * tileH)
                val cx = -hw + c * tileW + tileW * 0.5f
                val cy = -hh + r * tileH + tileH * 0.5f
                val flyX = (hashFloat(seed + idx * 17) - 0.5f) * bmp.width * 1.15f * inv
                val flyY = (hashFloat(seed + idx * 29) - 0.5f) * bmp.height * 1.15f * inv
                val rotDeg = (hashFloat(seed + idx * 41) - 0.5f) * 140f * inv

                canvas.save()
                canvas.translate(cx + flyX, cy + flyY)
                canvas.rotate(rotDeg)
                val sc = 0.35f + 0.65f * localT
                canvas.scale(sc, sc)
                val dst = RectF(-tileW * 0.5f, -tileH * 0.5f, tileW * 0.5f, tileH * 0.5f)
                canvas.drawBitmap(bmp, srcRect, dst, basePaint)
                canvas.restore()
            }
        }
    }

    /**
     * v12.3.0 #7: Echo Trail & Duplicated-Cutout Fan-Out behind subject.
     */
    fun drawEchoFanOut(
        canvas: Canvas,
        bmp: Bitmap,
        elapsedMs: Long,
        unit: Float
    ) {
        if (bmp.isRecycled) return
        val t = easeOutCubic((elapsedMs / 540f).coerceIn(0f, 1f))
        val hw = bmp.width * 0.5f
        val hh = bmp.height * 0.5f
        val alphas = intArrayOf(34, 62, 102)
        for (i in 3 downTo 1) {
            val spread = i * 24f * unit * t
            val tilt = i * 4.5f * t
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphas[3 - i]
            }
            canvas.save()
            canvas.translate(-spread, spread * 0.28f)
            canvas.rotate(-tilt)
            canvas.drawBitmap(bmp, -hw, -hh, p)
            canvas.restore()
        }
    }

    /**
     * v12.3.0 #8: Masked Wipe & Dynamic Weight-Punch Typography Headline.
     */
    fun drawMaskedWipeHeadline(
        canvas: Canvas,
        rawText: String,
        centerX: Float,
        centerY: Float,
        maxWidth: Float,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val text = rawText.trim().uppercase().take(34)
        if (text.isEmpty()) return
        val effElapsed = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = easeOutCubic((effElapsed / 460f).coerceIn(0f, 1f))

        tileTextPaint.typeface = customTypeface ?: Typeface.DEFAULT_BOLD
        tileTextPaint.textAlign = Paint.Align.CENTER
        var textSize = 36f * unit
        tileTextPaint.textSize = textSize
        val measured = tileTextPaint.measureText(text).coerceAtLeast(1f)
        if (measured > maxWidth * 0.92f) {
            textSize *= ((maxWidth * 0.92f) / measured)
            tileTextPaint.textSize = textSize
        }

        // Dynamic weight/width punch on arrival
        val punch = 1f + 0.14f * sin(t * PI.toFloat())
        val boxH = textSize * 1.45f
        val maskRect = RectF(centerX - maxWidth * 0.5f, centerY - boxH * 0.55f, centerX + maxWidth * 0.5f, centerY + boxH * 0.55f)

        canvas.save()
        canvas.clipRect(maskRect)
        // Subtle editorial wipe underline bar
        val barW = min(measured + 24f * unit, maxWidth * 0.92f) * t
        tileFillPaint.color = accentHex
        canvas.drawRect(centerX - barW * 0.5f, centerY + textSize * 0.42f, centerX + barW * 0.5f, centerY + textSize * 0.52f, tileFillPaint)

        val slideY = (1f - t) * boxH
        canvas.translate(centerX, centerY + slideY)
        canvas.scale(punch, 1f + (punch - 1f) * 0.5f)
        tileTextPaint.color = Color.rgb(24, 22, 20)
        val fm = tileTextPaint.fontMetrics
        val baseY = -(fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, 0f, baseY, tileTextPaint)
        canvas.restore()
    }


    /**
     * v12.4.0 Paper-Style Live Audio-Reactive Voice Waveform Bars.
     * Renders a torn-edge cream paper strip with 3D cast shadow and 28 hand-cut ink/accent equalizer bars
     * synced to spoken words in `scene.words` (energetic bounce while speaking, calm idle during pauses).
     */
    fun drawPaperVoiceWaveform(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        words: List<com.sarim.smotion.model.CaptionWord>,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        val effTime = posterizeTimeMs(timeMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val isSpeaking = words.isEmpty() || words.any { timeMs in (it.startMs - 40L)..(it.endMs + 70L) }
        val stripW = width * 0.54f
        val stripH = 44f * unit
        val left = (width - stripW) * 0.5f
        val top = height * 0.72f

        // Torn-edge paper strip path
        val stripPath = Path().apply {
            moveTo(left, top)
            val topSteps = 16
            for (i in 1..topSteps) {
                val x = left + (i.toFloat() / topSteps) * stripW
                val jag = (hashFloat(seed + i * 11) - 0.5f) * 3.5f * unit
                lineTo(x, top + jag)
            }
            lineTo(left + stripW, top + stripH)
            for (i in topSteps downTo 0) {
                val x = left + (i.toFloat() / topSteps) * stripW
                val jag = (hashFloat(seed + 100 + i * 17) - 0.5f) * 3.5f * unit
                lineTo(x, top + stripH + jag)
            }
            close()
        }

        // 3D cast shadow under paper strip
        canvas.save()
        canvas.translate(4.5f * unit, 6f * unit)
        tileShadowPaint.color = Color.argb(88, 18, 13, 10)
        canvas.drawPath(stripPath, tileShadowPaint)
        canvas.restore()

        // Warm cream paper strip body
        tileFillPaint.color = Color.argb(236, 248, 243, 230)
        canvas.drawPath(stripPath, tileFillPaint)

        // Pulsing voice indicator dot on left
        val dotPulse = if (isSpeaking) (0.75f + 0.25f * sin(effTime / 140.0).toFloat()) else 0.35f
        tileFillPaint.color = accentHex
        tileFillPaint.alpha = (255 * dotPulse).toInt().coerceIn(60, 255)
        canvas.drawCircle(left + 18f * unit, top + stripH * 0.5f, 5.2f * unit, tileFillPaint)

        // 28 hand-cut paper/ink equalizer bars
        val bars = 28
        val barsLeft = left + 34f * unit
        val barsWidth = stripW - 48f * unit
        val slotW = barsWidth / bars
        val barW = (slotW * 0.62f).coerceAtLeast(3f * unit)
        val centerY = top + stripH * 0.5f
        val maxHalfH = stripH * 0.36f
        val tSec = effTime / 1000.0

        for (i in 0 until bars) {
            val env = sin((i.toFloat() / (bars - 1)) * PI).toFloat().coerceIn(0.25f, 1f)
            val wave1 = kotlin.math.abs(sin(tSec * 9.5 + i * 0.55 + seed)).toFloat()
            val wave2 = kotlin.math.abs(cos(tSec * 5.2 - i * 0.38)).toFloat()
            val energy = if (isSpeaking) {
                (0.22f + 0.78f * (wave1 * 0.65f + wave2 * 0.35f)) * env
            } else {
                0.12f + 0.08f * wave2
            }
            val hh = (maxHalfH * energy).coerceAtLeast(2.5f * unit)
            val bx = barsLeft + i * slotW + (slotW - barW) * 0.5f
            tileFillPaint.color = if (energy > 0.62f && isSpeaking) accentHex else Color.rgb(34, 30, 26)
            tileFillPaint.alpha = 230
            canvas.drawRoundRect(RectF(bx, centerY - hh, bx + barW, centerY + hh), 2f * unit, 2f * unit, tileFillPaint)
        }
    }


    // ==================== v12.5.0 PURE PAPER-STYLE MOTION GRAPHICS (1-11) ====================

    /**
     * #11 Stop-Motion Multi-Paper Texture Cycling (wrinkled, speckled, fibrous, kraft paper at 8-10 FPS).
     */
    fun drawStopMotionPaperCycle(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float,
        seed: Int
    ) {
        val fps = if (stopMotionFps > 0) stopMotionFps else 9
        val step = (posterizeTimeMs(elapsedMs, fps) / (1000L / fps).coerceAtLeast(1L)).toInt()
        val mode = kotlin.math.abs(step + seed) % 4
        when (mode) {
            0 -> {
                // Wrinkled crease lines
                paperFiberPaint.strokeWidth = 1.6f * unit
                paperFiberPaint.color = Color.argb(26, 56, 42, 28)
                for (i in 0 until 10) {
                    val x0 = hashFloat(step * 13 + i * 7) * width
                    val y0 = hashFloat(step * 19 + i * 11) * height
                    val x1 = x0 + (hashFloat(step + i * 29) - 0.5f) * 240f * unit
                    val y1 = y0 + (hashFloat(step + i * 31) - 0.5f) * 200f * unit
                    canvas.drawLine(x0, y0, x1, y1, paperFiberPaint)
                }
            }
            1 -> {
                // Speckled recycled paper pulp dots
                for (i in 0 until 45) {
                    val px = hashFloat(step * 23 + i * 13) * width
                    val py = hashFloat(step * 29 + i * 17) * height
                    tileFillPaint.color = if (i % 2 == 0) Color.argb(28, 44, 34, 24) else Color.argb(30, 255, 250, 240)
                    canvas.drawCircle(px, py, (1.2f + hashFloat(i * 7) * 1.8f) * unit, tileFillPaint)
                }
            }
            2 -> {
                // Fibrous cotton rag threads
                paperFiberPaint.strokeWidth = 1.1f * unit
                for (i in 0 until 24) {
                    val fx = hashFloat(step * 37 + i * 19) * width
                    val fy = hashFloat(step * 41 + i * 23) * height
                    val ang = hashFloat(i * 13 + step) * PI.toFloat() * 2f
                    val len = (14f + hashFloat(i * 5) * 22f) * unit
                    paperFiberPaint.color = Color.argb(30, 92, 74, 54)
                    canvas.drawLine(fx, fy, fx + cos(ang) * len, fy + sin(ang) * len, paperFiberPaint)
                }
            }
            else -> {
                // Warm kraft wash grain
                tileFillPaint.color = Color.argb(18, 176, 134, 88)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tileFillPaint)
            }
        }
    }

    /**
     * #10 Paper Shadowbox Tunnel (4 concentric cut-paper frames receding in 3D depth with cast shadows).
     */
    fun drawPaperShadowboxTunnel(
        canvas: Canvas,
        width: Int,
        height: Int,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val drift = (progress - 0.5f) * 22f * unit
        val tints = intArrayOf(
            Color.argb(56, 232, 222, 200),
            Color.argb(66, 218, 204, 178),
            Color.argb(74, 198, 182, 154),
            Color.argb(82, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
        )
        for (i in 0 until 4) {
            val insetX = w * (0.04f + i * 0.055f)
            val insetY = h * (0.05f + i * 0.055f)
            val cxOffset = drift * (i + 1) * 0.35f
            val outer = RectF(0f, 0f, w, h)
            val hole = RectF(insetX + cxOffset, insetY, w - insetX + cxOffset, h - insetY)
            val framePath = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(outer, Path.Direction.CW)
                addRoundRect(hole, 18f * unit, 18f * unit, Path.Direction.CCW)
            }
            canvas.save()
            canvas.translate(5f * unit, 7f * unit)
            tileShadowPaint.color = Color.argb(46, 18, 13, 10)
            canvas.drawPath(framePath, tileShadowPaint)
            canvas.restore()

            tileFillPaint.color = tints[i]
            canvas.drawPath(framePath, tileFillPaint)
        }
    }

    /**
     * #2 Isometric Paper-Stack Extrusion & Long Cast Shadow behind cutout.
     */
    fun drawIsometricPaperStack(
        canvas: Canvas,
        bmp: Bitmap,
        unit: Float
    ) {
        if (bmp.isRecycled) return
        val hw = bmp.width * 0.5f
        val hh = bmp.height * 0.5f

        // Long architectural cast shadow stretching down-right
        shadowPaintAmbient.colorFilter = PorterDuffColorFilter(Color.argb(56, 16, 12, 10), PorterDuff.Mode.SRC_IN)
        for (s in 6 downTo 1) {
            canvas.save()
            canvas.translate(s * 9f * unit, s * 11f * unit)
            canvas.drawBitmap(bmp, -hw, -hh, shadowPaintAmbient)
            canvas.restore()
        }

        // 4 stacked cream/kraft paper slabs creating 3D isometric thickness
        val slabColors = intArrayOf(
            Color.rgb(188, 176, 156),
            Color.rgb(208, 196, 176),
            Color.rgb(226, 216, 198),
            Color.rgb(244, 238, 224)
        )
        for (i in 0 until 4) {
            val off = (4 - i) * 5.5f * unit
            shadowPaintContact.colorFilter = PorterDuffColorFilter(slabColors[i], PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(bmp, -hw + off * 0.7f, -hh + off, shadowPaintContact)
        }
    }

    /**
     * #3 Hovering Cutout + Breathing Oval Floor Shadow underneath subject.
     */
    fun drawHoverFloorShadow(
        canvas: Canvas,
        heroRect: RectF?,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float
    ) {
        val box = heroRect ?: return
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val breathe = sin(effTime / 1000.0 * 1.8).toFloat() // -1..1
        val rx = box.width() * (0.34f - 0.04f * breathe)
        val ry = 14f * unit * (1f - 0.14f * breathe)
        val cy = box.bottom + 24f * unit
        val alpha = (92 - 24 * breathe).toInt().coerceIn(40, 125)
        tileShadowPaint.color = Color.argb(alpha, 18, 13, 10)
        canvas.drawOval(RectF(box.centerX() - rx, cy - ry, box.centerX() + rx, cy + ry), tileShadowPaint)
    }

    /**
     * #4 Quiet Macro Pause Card ("Comma" style curved dark paper rim + calm centered pause line).
     */
    fun drawQuietMacroPause(
        canvas: Canvas,
        width: Int,
        height: Int,
        line: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val t = easeOutCubic((elapsedMs / 520f).coerceIn(0f, 1f))
        val w = width.toFloat()
        val h = height.toFloat()
        // Dramatic curved paper rim across the top (inspired by "Comma" cup macro shot)
        val rimPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.16f * t)
            quadTo(w * 0.5f, h * 0.04f * t, 0f, h * 0.16f * t)
            close()
        }
        canvas.save()
        canvas.translate(0f, 6f * unit)
        tileShadowPaint.color = Color.argb(95, 16, 12, 10)
        canvas.drawPath(rimPath, tileShadowPaint)
        canvas.restore()
        tileFillPaint.color = Color.rgb(30, 26, 24)
        canvas.drawPath(rimPath, tileFillPaint)

        // Quiet minimalist pause caption pill
        val msg = line.trim().take(44)
        if (msg.isNotEmpty()) {
            tileTextPaint.typeface = customTypeface ?: Typeface.SERIF
            tileTextPaint.textSize = 20f * unit
            tileTextPaint.color = Color.argb((220 * t).toInt(), 36, 30, 26)
            canvas.drawText("“$msg”", w * 0.5f, h * 0.86f, tileTextPaint)
        }
    }

    /**
     * #5 3D-Tilted Paper UI Card & Animated Paper-Cutout Cursor Click (SaaSWAVE style adapted to paper).
     */
    fun drawPaperUiCursorCard(
        canvas: Canvas,
        width: Int,
        height: Int,
        headline: String,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = easeOutCubic(((effTime - 160L) / 480f).coerceIn(0f, 1f))
        if (t <= 0.02f) return

        val cardW = width * 0.29f
        val cardH = 82f * unit
        val cx = width * 0.78f
        val cy = height * 0.30f + (1f - t) * 28f * unit

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(4.5f)

        val rect = RectF(-cardW * 0.5f, -cardH * 0.5f, cardW * 0.5f, cardH * 0.5f)
        // 3D cast shadow
        canvas.save()
        canvas.translate(6f * unit, 8f * unit)
        tileShadowPaint.color = Color.argb((88 * t).toInt(), 18, 14, 10)
        canvas.drawRoundRect(rect, 10f * unit, 10f * unit, tileShadowPaint)
        canvas.restore()

        // Textured cream paper UI card
        tileFillPaint.color = Color.argb((244 * t).toInt(), 248, 242, 228)
        canvas.drawRoundRect(rect, 10f * unit, 10f * unit, tileFillPaint)
        scribblePaint.color = Color.argb((190 * t).toInt(), 42, 36, 30)
        scribblePaint.strokeWidth = 2f * unit
        canvas.drawRoundRect(rect, 10f * unit, 10f * unit, scribblePaint)

        // Browser dots
        for (d in 0..2) {
            tileFillPaint.color = if (d == 0) accentHex else Color.rgb(180, 170, 154)
            canvas.drawCircle(rect.left + (14f + d * 11f) * unit, rect.top + 14f * unit, 3.4f * unit, tileFillPaint)
        }

        // Card text
        tileTextPaint.typeface = customTypeface ?: Typeface.DEFAULT_BOLD
        tileTextPaint.textAlign = Paint.Align.LEFT
        tileTextPaint.textSize = 13f * unit
        tileTextPaint.color = Color.argb((235 * t).toInt(), 28, 24, 20)
        canvas.drawText(headline.ifBlank { "SYSTEM ACTIVE" }.uppercase().take(18), rect.left + 14f * unit, rect.top + 42f * unit, tileTextPaint)

        // Clickable paper button pill
        val btn = RectF(rect.left + 14f * unit, rect.bottom - 26f * unit, rect.left + 106f * unit, rect.bottom - 8f * unit)
        val clickT = ((effTime - 620L) / 260f).coerceIn(0f, 1f)
        val clickScale = if (clickT in 0.1f..0.7f) 0.90f else 1f
        canvas.save()
        canvas.scale(clickScale, clickScale, btn.centerX(), btn.centerY())
        tileFillPaint.color = accentHex
        canvas.drawRoundRect(btn, 5f * unit, 5f * unit, tileFillPaint)
        tileTextPaint.textAlign = Paint.Align.CENTER
        tileTextPaint.textSize = 10f * unit
        tileTextPaint.color = Color.WHITE
        canvas.drawText("EXPLORE", btn.centerX(), btn.centerY() + 3.5f * unit, tileTextPaint)
        canvas.restore()

        // Animated paper-cutout arrow cursor gliding in to click the pill
        val glide = easeOutCubic(((effTime - 260L) / 420f).coerceIn(0f, 1f))
        val curX = btn.right - 10f * unit + (1f - glide) * 76f * unit
        val curY = btn.centerY() + (1f - glide) * 52f * unit
        val cursorPath = Path().apply {
            moveTo(curX, curY)
            lineTo(curX + 4f * unit, curY + 20f * unit)
            lineTo(curX + 10f * unit, curY + 14f * unit)
            lineTo(curX + 19f * unit, curY + 13f * unit)
            close()
        }
        canvas.save()
        canvas.translate(3f * unit, 4f * unit)
        tileShadowPaint.color = Color.argb(95, 16, 12, 8)
        canvas.drawPath(cursorPath, tileShadowPaint)
        canvas.restore()
        tileFillPaint.color = Color.rgb(252, 248, 238)
        canvas.drawPath(cursorPath, tileFillPaint)
        scribblePaint.color = Color.rgb(28, 24, 20)
        scribblePaint.strokeWidth = 2f * unit
        canvas.drawPath(cursorPath, scribblePaint)

        canvas.restore()
    }

    /**
     * #4, #6, #9 Paper Cutout Entrance Reveals:
     *  - ORIGAMI_DIAMOND_FOLD: rotating diamond paper mask opening into cutout
     *  - CRUMPLED_PAPER_UNFOLD: stop-motion crumpled paper ball snapping flat with wrinkle lines
     *  - KRAFT_ENVELOPE_REVEAL: kraft paper envelope flap opening and sliding photo out
     */
    fun drawSpecialPaperCutoutReveal(
        canvas: Canvas,
        bmp: Bitmap,
        shadowDepth: Float,
        motionPreset: MotionPreset,
        elapsedMs: Long,
        unit: Float,
        seed: Int,
        basePaint: Paint
    ) {
        if (bmp.isRecycled) return
        val hw = bmp.width * 0.5f
        val hh = bmp.height * 0.5f

        when (motionPreset) {
            MotionPreset.ORIGAMI_DIAMOND_FOLD -> {
                val t = easeOutCubic((elapsedMs / 640f).coerceIn(0f, 1f))
                canvas.save()
                if (t < 0.96f) {
                    val r = max(hw, hh) * (0.25f + 1.25f * t)
                    val rot = (1f - t) * 45f
                    val dPath = Path().apply {
                        moveTo(0f, -r)
                        lineTo(r, 0f)
                        lineTo(0f, r)
                        lineTo(-r, 0f)
                        close()
                    }
                    val m = Matrix().apply { setRotate(rot) }
                    dPath.transform(m)
                    canvas.clipPath(dPath)
                }
                draw3dCutoutWithShadow(canvas, bmp, shadowDepth, 0.35f, MotionPreset.POP_IN, elapsedMs, unit, seed, basePaint)
                canvas.restore()
            }
            MotionPreset.CRUMPLED_PAPER_UNFOLD -> {
                val stepT = TornPaperMotionRenderer.stopMotionEase((elapsedMs / 620f).coerceIn(0f, 1f), steps = 6)
                canvas.save()
                val sc = 0.38f + 0.62f * stepT
                canvas.scale(sc, sc)
                draw3dCutoutWithShadow(canvas, bmp, shadowDepth, 0.3f, MotionPreset.POP_IN, elapsedMs, unit, seed, basePaint)
                if (stepT < 0.92f) {
                    paperFiberPaint.color = Color.argb(((1f - stepT) * 140f).toInt(), 42, 32, 24)
                    paperFiberPaint.strokeWidth = 2.6f * unit
                    for (i in 0 until 8) {
                        val x0 = (hashFloat(seed + i * 11) - 0.5f) * bmp.width * 0.85f
                        val y0 = (hashFloat(seed + i * 17) - 0.5f) * bmp.height * 0.85f
                        val x1 = (hashFloat(seed + i * 23) - 0.5f) * bmp.width * 0.85f
                        val y1 = (hashFloat(seed + i * 29) - 0.5f) * bmp.height * 0.85f
                        canvas.drawLine(x0, y0, x1, y1, paperFiberPaint)
                    }
                }
                canvas.restore()
            }
            MotionPreset.KRAFT_ENVELOPE_REVEAL -> {
                val t = easeOutCubic((elapsedMs / 720f).coerceIn(0f, 1f))
                val slideUp = (1f - t) * hh * 0.72f
                // Draw kraft envelope pocket behind bottom half during entrance
                if (elapsedMs < 1300L) {
                    val envFade = if (elapsedMs > 850L) (1f - (elapsedMs - 850L) / 450f).coerceIn(0f, 1f) else 1f
                    val envRect = RectF(-hw * 1.08f, hh * 0.15f, hw * 1.08f, hh * 1.05f)
                    tileFillPaint.color = Color.argb((235 * envFade).toInt(), 184, 144, 98)
                    canvas.drawRoundRect(envRect, 8f * unit, 8f * unit, tileFillPaint)
                }
                canvas.save()
                canvas.translate(0f, slideUp)
                draw3dCutoutWithShadow(canvas, bmp, shadowDepth, 0.35f, MotionPreset.POP_IN, elapsedMs, unit, seed, basePaint)
                canvas.restore()
            }
            MotionPreset.POPUP_BOOK_FOLD -> {
                val t = easeOutCubic((elapsedMs / 680f).coerceIn(0f, 1f))
                val angleX = (1f - t) * 76f
                // Horizontal pop-up book crease line + M-fold hinge flaps
                paperFiberPaint.color = Color.argb(95, 42, 32, 24)
                paperFiberPaint.strokeWidth = 2.5f * unit
                canvas.drawLine(-hw * 1.15f, hh * 0.85f, hw * 1.15f, hh * 0.85f, paperFiberPaint)
                canvas.save()
                camera3d.save()
                camera3d.setLocation(0f, 0f, -16f)
                camera3d.rotateX(angleX)
                matrix3d.reset()
                camera3d.getMatrix(matrix3d)
                camera3d.restore()
                canvas.translate(0f, hh * 0.85f)
                canvas.concat(matrix3d)
                canvas.translate(0f, -hh * 0.85f)
                draw3dCutoutWithShadow(canvas, bmp, shadowDepth * 1.15f, 0.55f, MotionPreset.POP_IN, elapsedMs, unit, seed, basePaint)
                canvas.restore()
            }
            MotionPreset.PULL_TAB_REVEAL -> {
                val t = easeOutCubic((elapsedMs / 640f).coerceIn(0f, 1f))
                val slideX = (1f - t) * hw * 0.85f
                // Paper pull-tab sticking out on the right side
                val tabX = hw * 0.72f + t * 28f * unit
                val tabRect = RectF(tabX - 24f * unit, -18f * unit, tabX + 34f * unit, 18f * unit)
                tileFillPaint.color = Color.rgb(218, 198, 162)
                canvas.drawRoundRect(tabRect, 6f * unit, 6f * unit, tileFillPaint)
                tileFillPaint.color = Color.rgb(42, 34, 28)
                canvas.drawCircle(tabRect.right - 12f * unit, 0f, 4f * unit, tileFillPaint)
                canvas.save()
                canvas.translate(slideX, 0f)
                draw3dCutoutWithShadow(canvas, bmp, shadowDepth, 0.35f, MotionPreset.POP_IN, elapsedMs, unit, seed, basePaint)
                canvas.restore()
            }
            else -> {
                draw3dCutoutWithShadow(canvas, bmp, shadowDepth, 0.35f, motionPreset, elapsedMs, unit, seed, basePaint)
            }
        }
    }

    /**
     * #1, #7, #8 Paper-Style Transitions:
     *  - paper_portal_zoom ("Comma" dark center-hole match-cut zoom-through)
     *  - torn_window_peek (jagged ripped window in center of paper sheet)
     *  - spiral_notebook_curl (lined spiral notebook page peeling from corner)
     */
    fun drawPaperStyleTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        transitionKey: String,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        sceneSeed: Int
    ) {
        if (elapsedMs < 0L || elapsedMs > 580L) return
        val t = easeOutCubic((elapsedMs / 580f).coerceIn(0f, 1f))
        val w = width.toFloat()
        val h = height.toFloat()

        when (transitionKey) {
            "paper_portal_zoom" -> {
                val inv = 1f - t
                if (inv <= 0.02f) return
                val holeR = max(w, h) * (0.04f + 0.95f * t)
                val mask = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(0f, 0f, w, h, Path.Direction.CW)
                    addCircle(w * 0.5f, h * 0.5f, holeR, Path.Direction.CCW)
                }
                tileFillPaint.color = Color.argb((244 * inv).toInt().coerceIn(0, 255), 240, 234, 218)
                canvas.drawPath(mask, tileFillPaint)
                scribblePaint.color = Color.argb((210 * inv).toInt().coerceIn(0, 255), 28, 24, 22)
                scribblePaint.strokeWidth = 6f * unit
                canvas.drawCircle(w * 0.5f, h * 0.5f, holeR, scribblePaint)
            }
            "torn_window_peek" -> {
                val inv = 1f - t
                if (inv <= 0.02f) return
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rx = w * (0.10f + 0.65f * t)
                val ry = h * (0.10f + 0.65f * t)
                val hole = Path()
                val pts = 24
                for (i in 0..pts) {
                    val a = (i.toFloat() / pts) * PI.toFloat() * 2f
                    val jag = 1f + (hashFloat(sceneSeed + i * 19) - 0.5f) * 0.24f
                    val px = cx + cos(a) * rx * jag
                    val py = cy + sin(a) * ry * jag
                    if (i == 0) hole.moveTo(px, py) else hole.lineTo(px, py)
                }
                hole.close()
                val sheet = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(0f, 0f, w, h, Path.Direction.CW)
                    addPath(hole)
                }
                canvas.save()
                canvas.translate(5f * unit, 7f * unit)
                tileShadowPaint.color = Color.argb((120 * inv).toInt(), 18, 12, 8)
                canvas.drawPath(sheet, tileShadowPaint)
                canvas.restore()
                tileFillPaint.color = Color.argb((246 * inv).toInt().coerceIn(0, 255), 244, 236, 216)
                canvas.drawPath(sheet, tileFillPaint)
                scribblePaint.color = Color.argb((185 * inv).toInt(), 252, 248, 240)
                scribblePaint.strokeWidth = 5f * unit
                canvas.drawPath(hole, scribblePaint)
            }
            "spiral_notebook_curl" -> {
                val inv = 1f - t
                if (inv <= 0.02f) return
                val pageW = w * inv
                // Lined notebook sheet sliding/curling left
                val pageRect = RectF(0f, 0f, pageW, h)
                canvas.save()
                canvas.translate(8f * unit, 0f)
                tileShadowPaint.color = Color.argb((110 * inv).toInt(), 16, 12, 8)
                canvas.drawRect(pageRect, tileShadowPaint)
                canvas.restore()
                tileFillPaint.color = Color.rgb(250, 246, 234)
                canvas.drawRect(pageRect, tileFillPaint)

                // Ruled blue notebook lines + red margin
                paperFiberPaint.color = Color.argb(120, 96, 146, 206)
                paperFiberPaint.strokeWidth = 1.6f * unit
                var y = 64f * unit
                while (y < h) {
                    canvas.drawLine(0f, y, pageW, y, paperFiberPaint)
                    y += 38f * unit
                }
                // Spiral binder holes along left edge
                tileFillPaint.color = Color.rgb(44, 38, 34)
                var hy = 52f * unit
                while (hy < h - 30f * unit && pageW > 28f * unit) {
                    canvas.drawCircle(18f * unit, hy, 7f * unit, tileFillPaint)
                    hy += 56f * unit
                }
                // Folded curl lip on right edge
                val curlW = min(38f * unit, pageW * 0.25f)
                tileFillPaint.color = accentHex
                tileFillPaint.alpha = 190
                canvas.drawRect(pageW - curlW, 0f, pageW, h, tileFillPaint)
            }
        }
    }


    // ==================== v12.7.0 PAPER-CRAFT BOOK, STAMP & DETECTIVE FX (1-7) ====================

    /**
     * #3 Crimson Wax Seal & Inked Rubber Stamp Slam ("CLASSIFIED", "FACT", "MYTH", "VERIFIED").
     */
    fun drawWaxSealAndRubberStamp(
        canvas: Canvas,
        width: Int,
        height: Int,
        line: String,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = ((effTime - 260L) / 240f).coerceIn(0f, 1f)
        if (t <= 0.01f) return
        val slam = 1.45f - 0.45f * easeOutCubic(t)
        val lower = line.lowercase()
        val stampWord = when {
            lower.contains("myth") || lower.contains("fake") || lower.contains("false") -> "MYTH"
            lower.contains("classified") || lower.contains("secret") || lower.contains("hidden") -> "CLASSIFIED"
            lower.contains("fact") || lower.contains("proven") || lower.contains("truth") -> "VERIFIED"
            else -> "SEALED"
        }

        val cx = width * 0.83f
        val cy = height * 0.22f
        val r = 34f * unit

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-14f)
        canvas.scale(slam, slam)

        // 3D wax seal shadow
        tileShadowPaint.color = Color.argb(105, 16, 10, 8)
        canvas.drawCircle(4f * unit, 6f * unit, r, tileShadowPaint)

        // Irregular wax puddle outer rim
        val waxPath = Path()
        val lobes = 16
        for (i in 0..lobes) {
            val a = (i.toFloat() / lobes) * PI.toFloat() * 2f
            val rad = r * (0.94f + 0.09f * sin(a * 5f + 1.1f))
            val px = cos(a) * rad
            val py = sin(a) * rad
            if (i == 0) waxPath.moveTo(px, py) else waxPath.lineTo(px, py)
        }
        waxPath.close()
        tileFillPaint.color = Color.rgb(168, 28, 32)
        canvas.drawPath(waxPath, tileFillPaint)

        // Inner embossed ring
        scribblePaint.color = Color.rgb(214, 72, 68)
        scribblePaint.strokeWidth = 2.6f * unit
        canvas.drawCircle(0f, 0f, r * 0.68f, scribblePaint)

        // Stamp label
        tileTextPaint.typeface = Typeface.DEFAULT_BOLD
        tileTextPaint.textAlign = Paint.Align.CENTER
        tileTextPaint.textSize = 10.5f * unit
        tileTextPaint.color = Color.rgb(252, 232, 212)
        canvas.drawText(stampWord, 0f, 3.8f * unit, tileTextPaint)
        canvas.restore()
    }

    /**
     * #4 Newspaper Clipping Pull-Up + Animated Yellow Marker Highlight Sweep.
     */
    fun drawNewspaperClippingPull(
        canvas: Canvas,
        width: Int,
        height: Int,
        headline: String,
        line: String,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = easeOutCubic(((effTime - 160L) / 480f).coerceIn(0f, 1f))
        if (t <= 0.02f) return

        val stripW = width * 0.34f
        val stripH = 92f * unit
        val cx = width * 0.21f
        val cy = height * 0.72f + (1f - t) * 70f * unit

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-2.4f)
        val rect = RectF(-stripW * 0.5f, -stripH * 0.5f, stripW * 0.5f, stripH * 0.5f)

        // Cast shadow
        canvas.save()
        canvas.translate(5f * unit, 7f * unit)
        tileShadowPaint.color = Color.argb((95 * t).toInt(), 18, 14, 10)
        canvas.drawRect(rect, tileShadowPaint)
        canvas.restore()

        // Newsprint paper body
        tileFillPaint.color = Color.rgb(236, 229, 210)
        canvas.drawRect(rect, tileFillPaint)

        // Masthead rule
        paperFiberPaint.color = Color.rgb(42, 38, 34)
        paperFiberPaint.strokeWidth = 2f * unit
        canvas.drawLine(rect.left + 12f * unit, rect.top + 24f * unit, rect.right - 12f * unit, rect.top + 24f * unit, paperFiberPaint)

        // Animated yellow highlighter sweep over key phrase
        val hlProg = easeOutCubic(((effTime - 420L) / 520f).coerceIn(0f, 1f))
        if (hlProg > 0.02f) {
            markerPaint.color = Color.argb(165, 250, 204, 21)
            val hlRight = rect.left + 12f * unit + (stripW - 24f * unit) * hlProg
            canvas.drawRect(rect.left + 12f * unit, rect.top + 32f * unit, hlRight, rect.top + 52f * unit, markerPaint)
        }

        // Newsprint text
        tileTextPaint.typeface = customTypeface ?: Typeface.SERIF
        tileTextPaint.textAlign = Paint.Align.LEFT
        tileTextPaint.textSize = 11.5f * unit
        tileTextPaint.color = Color.rgb(26, 24, 22)
        val title = headline.ifBlank { "DAILY CHRONICLE" }.uppercase().take(24)
        val body = line.trim().take(34)
        canvas.drawText(title, rect.left + 12f * unit, rect.top + 18f * unit, tileTextPaint)
        tileTextPaint.textSize = 10.5f * unit
        canvas.drawText(body, rect.left + 12f * unit, rect.top + 46f * unit, tileTextPaint)
        canvas.drawText("ARCHIVAL REPORT • VERIFIED", rect.left + 12f * unit, rect.top + 70f * unit, tileTextPaint)
        tileTextPaint.textAlign = Paint.Align.CENTER
        canvas.restore()
    }

    /**
     * #5 Redacted Document Tape/Ink Peel (black censor bars peeling away to reveal secret text).
     */
    fun drawRedactedTapeReveal(
        canvas: Canvas,
        width: Int,
        height: Int,
        headline: String,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val cardW = width * 0.36f
        val cardH = 68f * unit
        val cx = width * 0.77f
        val cy = height * 0.72f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(1.8f)
        val rect = RectF(-cardW * 0.5f, -cardH * 0.5f, cardW * 0.5f, cardH * 0.5f)

        canvas.save()
        canvas.translate(4.5f * unit, 6f * unit)
        tileShadowPaint.color = Color.argb(92, 16, 12, 10)
        canvas.drawRect(rect, tileShadowPaint)
        canvas.restore()

        tileFillPaint.color = Color.rgb(244, 238, 222)
        canvas.drawRect(rect, tileFillPaint)

        val secretText = headline.ifBlank { "CLASSIFIED TRUTH" }.uppercase().take(24)
        tileTextPaint.typeface = customTypeface ?: Typeface.MONOSPACE
        tileTextPaint.textAlign = Paint.Align.CENTER
        tileTextPaint.textSize = 14f * unit
        tileTextPaint.color = Color.rgb(22, 20, 18)
        canvas.drawText(secretText, 0f, 5f * unit, tileTextPaint)

        // Black censor bar peeling off from left to right between 380ms and 1100ms
        val peelT = easeOutCubic(((effTime - 380L) / 700f).coerceIn(0f, 1f))
        val barLeft = rect.left + 16f * unit + (cardW - 32f * unit) * peelT
        if (barLeft < rect.right - 16f * unit) {
            tileFillPaint.color = Color.rgb(20, 18, 18)
            canvas.drawRect(barLeft, -11f * unit, rect.right - 16f * unit, 11f * unit, tileFillPaint)
        }
        canvas.restore()
    }

    /**
     * #6 Polaroid Pinboard & Red Detective String (brass pushpins, taped corners, red yarn).
     */
    fun drawPolaroidPinboardString(
        canvas: Canvas,
        width: Int,
        height: Int,
        heroRect: RectF?,
        elapsedMs: Long,
        stopMotionFps: Int,
        unit: Float
    ) {
        val box = heroRect ?: return
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = easeOutCubic(((effTime - 180L) / 680f).coerceIn(0f, 1f))
        if (t <= 0.02f) return

        val pin1X = width * 0.14f
        val pin1Y = height * 0.28f
        val pin2X = box.centerX()
        val pin2Y = box.top + 12f * unit
        val pin3X = width * 0.86f
        val pin3Y = height * 0.34f

        // Animated red detective yarn connecting pins
        val yarn = Path().apply {
            moveTo(pin1X, pin1Y)
            quadTo((pin1X + pin2X) * 0.5f, max(pin1Y, pin2Y) + 36f * unit, pin2X, pin2Y)
            quadTo((pin2X + pin3X) * 0.5f, max(pin2Y, pin3Y) + 32f * unit, pin3X, pin3Y)
        }
        val pm = PathMeasure(yarn, false)
        val seg = Path()
        pm.getSegment(0f, pm.length * t, seg, true)
        scribblePaint.color = Color.rgb(198, 34, 34)
        scribblePaint.strokeWidth = 3.4f * unit
        canvas.drawPath(seg, scribblePaint)

        // Brass pushpins with shadows
        listOf(pin1X to pin1Y, pin2X to pin2Y, pin3X to pin3Y).forEach { (px, py) ->
            tileShadowPaint.color = Color.argb(95, 16, 12, 8)
            canvas.drawCircle(px + 3f * unit, py + 4f * unit, 7.5f * unit, tileShadowPaint)
            tileFillPaint.color = Color.rgb(216, 168, 56)
            canvas.drawCircle(px, py, 7.5f * unit, tileFillPaint)
            tileFillPaint.color = Color.rgb(252, 232, 164)
            canvas.drawCircle(px - 2f * unit, py - 2f * unit, 2.5f * unit, tileFillPaint)
        }
    }

    /**
     * #7 Origami Paper Airplane Flight along a curved dashed trail.
     */
    fun drawOrigamiPaperPlane(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        stopMotionFps: Int,
        accentHex: Int,
        unit: Float
    ) {
        val effTime = posterizeTimeMs(elapsedMs, if (stopMotionFps > 0) stopMotionFps else 12)
        val t = ((effTime % 3200L) / 3200f).coerceIn(0f, 1f)
        val w = width.toFloat()
        val h = height.toFloat()

        val flightPath = Path().apply {
            moveTo(-40f * unit, h * 0.62f)
            quadTo(w * 0.45f, h * 0.14f, w + 50f * unit, h * 0.34f)
        }
        val pm = PathMeasure(flightPath, false)
        val trail = Path()
        pm.getSegment(0f, pm.length * t, trail, true)

        connectorPaint.color = accentHex
        connectorPaint.alpha = 185
        connectorPaint.strokeWidth = 3.2f * unit
        connectorPaint.pathEffect = DashPathEffect(floatArrayOf(14f * unit, 10f * unit), 0f)
        canvas.drawPath(trail, connectorPaint)
        connectorPaint.pathEffect = null

        val pos = FloatArray(2)
        val tan = FloatArray(2)
        if (pm.getPosTan(pm.length * t, pos, tan)) {
            val angleDeg = Math.toDegrees(atan2(tan[1].toDouble(), tan[0].toDouble())).toFloat()
            val s = 22f * unit
            val plane = Path().apply {
                moveTo(s * 1.4f, 0f)
                lineTo(-s, -s * 0.72f)
                lineTo(-s * 0.45f, 0f)
                lineTo(-s, s * 0.72f)
                close()
            }
            canvas.save()
            canvas.translate(pos[0], pos[1])
            canvas.rotate(angleDeg)
            // Paper plane shadow
            canvas.save()
            canvas.translate(4f * unit, 8f * unit)
            tileShadowPaint.color = Color.argb(85, 16, 12, 8)
            canvas.drawPath(plane, tileShadowPaint)
            canvas.restore()

            tileFillPaint.color = Color.rgb(250, 246, 236)
            canvas.drawPath(plane, tileFillPaint)
            scribblePaint.color = Color.rgb(42, 36, 32)
            scribblePaint.strokeWidth = 1.8f * unit
            canvas.drawPath(plane, scribblePaint)
            canvas.restore()
        }
    }


    /**
     * v12.8.0 Pure-Kotlin 2-3 word YouTube Thumbnail Hook Extractor.
     */
    fun buildThumbnailHookWords(headline: String, line: String): String {
        val raw = headline.trim().ifBlank { line.trim() }
        if (raw.isBlank()) return ""
        val cleaned = raw.replace(Regex("[^A-Za-z0-9'\\-\\s]"), " ").trim()
        val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        val stopWords = setOf(
            "THE", "A", "AN", "AND", "OR", "OF", "IN", "ON", "TO", "FOR",
            "IS", "ARE", "WAS", "WERE", "BE", "THIS", "THAT", "IT", "ITS",
            "WITH", "FROM", "BY", "AS", "AT", "INTO", "ABOUT", "HOW"
        )
        val punchy = if (tokens.size > 3) {
            val filtered = tokens.filter { it.uppercase() !in stopWords }
            if (filtered.size >= 2) filtered else tokens
        } else {
            tokens
        }
        return punchy.take(3).joinToString(" ").uppercase().take(26).trim()
    }

    /**
     * v12.8.0 1-Tap Paper-Style YouTube Thumbnail Hook Overlay.
     * Stamps a tilted, layered paper-cutout 2-3 word hook banner with 3D drop shadow and masking tape.
     */
    fun drawThumbnailHookOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        hookTitle: String,
        accentColorInt: Int,
        unit: Float,
        customTypeface: android.graphics.Typeface? = null
    ) {
        val label = hookTitle.trim()
        if (label.isBlank()) return

        val accentColor = accentColorInt

        // Subtle bottom-third vignette so the paper strip pops off any background
        val scrimTop = height * 0.56f
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, scrimTop, 0f, height.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(145, 10, 10, 12)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, scrimTop, width.toFloat(), height.toFloat(), scrimPaint)

        // Configure bold paper-cutout typography
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 18, 16)
            typeface = customTypeface ?: android.graphics.Typeface.DEFAULT_BOLD
            isFakeBoldText = true
            letterSpacing = 0.04f
        }
        var textSize = (minOf(width, height) * 0.115f).coerceIn(36f, 138f)
        val maxTextW = width * 0.78f
        textPaint.textSize = textSize
        while (textPaint.measureText(label) > maxTextW && textSize > 28f) {
            textSize *= 0.92f
            textPaint.textSize = textSize
        }

        val fm = textPaint.fontMetrics
        val textW = textPaint.measureText(label)
        val textH = fm.descent - fm.ascent
        val padX = 34f * unit
        val padY = 18f * unit
        val boxW = textW + padX * 2f
        val boxH = textH + padY * 2f

        val cx = width * 0.5f
        val cy = height * 0.80f
        val left = -boxW * 0.5f
        val top = -boxH * 0.5f
        val right = boxW * 0.5f
        val bottom = boxH * 0.5f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-2.2f)

        // 1. Deep 3D paper drop shadow
        canvas.save()
        canvas.translate(10f * unit, 14f * unit)
        tileShadowPaint.color = Color.argb(135, 8, 6, 4)
        canvas.drawRoundRect(RectF(left, top, right, bottom), 10f * unit, 10f * unit, tileShadowPaint)
        canvas.restore()

        // 2. Offset accent backing strip
        canvas.save()
        canvas.translate(7f * unit, 8f * unit)
        tileFillPaint.color = accentColor
        canvas.drawRoundRect(RectF(left, top, right, bottom), 8f * unit, 8f * unit, tileFillPaint)
        canvas.restore()

        // 3. Main cream paper strip
        tileFillPaint.color = Color.rgb(252, 248, 238)
        canvas.drawRoundRect(RectF(left, top, right, bottom), 8f * unit, 8f * unit, tileFillPaint)

        // Subtle ink border
        scribblePaint.color = Color.rgb(28, 24, 20)
        scribblePaint.strokeWidth = 3f * unit
        canvas.drawRoundRect(RectF(left, top, right, bottom), 8f * unit, 8f * unit, scribblePaint)

        // 4. Translucent masking tape corners
        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 240, 224, 178)
        }
        canvas.save()
        canvas.translate(left + 12f * unit, top + 2f * unit)
        canvas.rotate(-28f)
        canvas.drawRect(-22f * unit, -9f * unit, 22f * unit, 9f * unit, tapePaint)
        canvas.restore()

        canvas.save()
        canvas.translate(right - 12f * unit, bottom - 2f * unit)
        canvas.rotate(-28f)
        canvas.drawRect(-22f * unit, -9f * unit, 22f * unit, 9f * unit, tapePaint)
        canvas.restore()

        // 5. Crisp hook headline text
        val baseline = -((fm.ascent + fm.descent) * 0.5f)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, 0f, baseline, textPaint)

        canvas.restore()
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    private fun hashFloat(n: Int): Float {
        var x = n xor (n shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        return ((x and 0x7FFFFFFF) % 10000) / 10000f
    }
}
