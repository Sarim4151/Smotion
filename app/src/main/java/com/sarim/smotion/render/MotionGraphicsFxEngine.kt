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
        val baseColor = theme.paperHex
        canvas.drawColor(baseColor)

        // Subtle warm studio radial light (center brighter, soft tactile paper vignette at corners)
        val cx = width * 0.5f
        val cy = height * 0.46f
        val rad = max(width, height) * 0.78f
        val grad = RadialGradient(
            cx, cy, rad,
            intArrayOf(Color.argb(26, 255, 252, 242), Color.argb(0, 0, 0, 0), Color.argb(54, 22, 16, 10)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        tileFillPaint.shader = grad
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tileFillPaint)
        tileFillPaint.shader = null

        // Subtle organic paper fibers stepped at stop-motion FPS (or ~6fps)
        val effFps = if (stopMotionFps > 0) stopMotionFps else 6
        val step = (posterizeTimeMs(elapsedMs, effFps) / 160L).toInt()
        paperFiberPaint.strokeWidth = 1.2f * unit
        for (i in 0 until 26) {
            val fx = hashFloat(seed * 29 + i * 13 + step * 3) * width
            val fy = hashFloat(seed * 41 + i * 19 + step * 5) * height
            val len = (10f + hashFloat(seed + i * 7) * 26f) * unit
            val ang = hashFloat(seed + i * 23) * PI.toFloat() * 2f
            val dark = (i % 2 == 0)
            paperFiberPaint.color = if (dark) Color.argb(22, 48, 36, 24) else Color.argb(28, 255, 250, 240)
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

        // True Alpha-Silhouette 3D Drop Shadow (2 layered passes: soft ambient + directional contact)
        if (shadowDepth > 0.02f) {
            val (dx, dy) = compute3dShadowOffset(shadowDepth, zLift, unit)
            val ambAlpha = (52f * shadowDepth.coerceIn(0f, 1.5f)).toInt().coerceIn(12, 95)
            val conAlpha = (112f * shadowDepth.coerceIn(0f, 1.5f)).toInt().coerceIn(24, 165)

            shadowPaintAmbient.colorFilter = PorterDuffColorFilter(Color.argb(ambAlpha, 16, 11, 8), PorterDuff.Mode.SRC_IN)
            canvas.save()
            canvas.translate(dx * 1.48f, dy * 1.48f)
            canvas.scale(1.025f, 1.025f)
            canvas.drawBitmap(bmp, -hw, -hh, shadowPaintAmbient)
            canvas.restore()

            shadowPaintContact.colorFilter = PorterDuffColorFilter(Color.argb(conAlpha, 22, 15, 10), PorterDuff.Mode.SRC_IN)
            canvas.save()
            canvas.translate(dx * 0.72f, dy * 0.78f)
            canvas.drawBitmap(bmp, -hw, -hh, shadowPaintContact)
            canvas.restore()
        }

        // Foreground cutout itself
        canvas.drawBitmap(bmp, -hw, -hh, basePaint)

        // Subtle hinge shadow during 3D paper unfold
        if (foldShadeAlpha > 4) {
            tileFillPaint.color = Color.argb(foldShadeAlpha, 18, 14, 10)
            canvas.drawRect(-hw, -hh, 0f, hh, tileFillPaint)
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
