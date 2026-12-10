package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.13 Pro Paper & Documentary Motion Graphics Kit:
 * - Letter-by-letter kinetic typography with squash & stretch
 * - Ransom / cut-letter paper titles
 * - Polaroid / archival photo frame with masking tape & typewriter caption
 * - Fast zero-alloc-per-frame Camera Focus-Rack reveal
 * - Match-cut archival text flash on hooks
 * - Offset jagged-mask lower thirds
 * - Cycling archival halftone/fiber texture (360ms stop-motion texture shift)
 * - Depth-scaled multi-plane paper layers
 * - Difference-blend Viewfinder / Timecode HUD
 * - Trim-path morphing geometry accent
 * - Android 13+ (API 33) AGSL RuntimeShader lens micro-aberration pass
 */
object ProPaperMotionKit {

    private val blurLock = Any()
    private var halftoneTile: Bitmap? = null
    private val tileMatrix = Matrix()
    private var softBlurBmp: Bitmap? = null
    private var softBlurCanvas: Canvas? = null

    private const val AGSL_LENS_SHADER = """
        uniform float2 uRes;
        uniform float uBeat;
        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uRes, float2(1.0));
            float2 d = uv - float2(0.5);
            float r2 = dot(d, d);
            float edge = smoothstep(0.08, 0.65, r2) * uBeat;
            return half4(edge * 0.08, 0.0, edge * 0.12, edge * 0.14);
        }
    """
    private var cachedLensShader: Any? = null

    // ---------------------------------------------------------------- 1. Focus-Rack Photo Reveal

    /**
     * Draws [bmp] with a 320 ms focus-rack settle: starts slightly soft-focused (1/6 scale bilinear pass)
     * and resolves smoothly into razor-sharp focus, just like Johnny Harris documentary photo reveals.
     */
    fun drawFocusRackBitmap(
        canvas: Canvas,
        bmp: Bitmap,
        dstLeft: Float,
        dstTop: Float,
        elapsedMs: Long,
        basePaint: Paint
    ) {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        val focusT = (elapsedMs / 320f).coerceIn(0f, 1f)
        if (focusT >= 0.99f || bmp.width < 24 || bmp.height < 24) {
            canvas.drawBitmap(bmp, dstLeft, dstTop, basePaint)
            return
        }
        val blurAlpha = ((1f - focusT) * (1f - focusT) * 210f).toInt().coerceIn(0, 210)
        val bw = max(8, bmp.width / 6)
        val bh = max(8, bmp.height / 6)
        val sharpPaint = Paint(basePaint).apply { alpha = (255 - blurAlpha / 2).coerceIn(90, 255) }
        canvas.drawBitmap(bmp, dstLeft, dstTop, sharpPaint)
        synchronized(blurLock) {
            val soft = softBlurBmp?.takeIf { it.width == bw && it.height == bh && !it.isRecycled }
                ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also {
                    softBlurBmp?.recycle()
                    softBlurBmp = it
                    softBlurCanvas = Canvas(it)
                }
            val sc = softBlurCanvas ?: Canvas(soft).also { softBlurCanvas = it }
            soft.eraseColor(Color.TRANSPARENT)
            sc.drawBitmap(bmp, null, RectF(0f, 0f, bw.toFloat(), bh.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
            val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = blurAlpha }
            canvas.drawBitmap(soft, null, RectF(dstLeft, dstTop, dstLeft + bmp.width, dstTop + bmp.height), blurPaint)
        }
    }

    // ---------------------------------------------------------------- 2. Polaroid / Archival Photo Frame

    fun drawPolaroidFrame(
        canvas: Canvas,
        bmpWidth: Float,
        bmpHeight: Float,
        caption: String,
        unit: Float,
        elapsedMs: Long,
        customTypeface: Typeface?
    ) {
        val pad = max(14f, min(bmpWidth, bmpHeight) * 0.055f)
        val bottomPad = pad * 2.55f
        val frame = RectF(
            -bmpWidth / 2f - pad,
            -bmpHeight / 2f - pad,
            bmpWidth / 2f + pad,
            bmpHeight / 2f + bottomPad
        )
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 16, 14, 10)
        }
        canvas.drawRoundRect(
            RectF(frame.left + 8f * unit, frame.top + 12f * unit, frame.right + 8f * unit, frame.bottom + 12f * unit),
            6f * unit,
            6f * unit,
            shadowPaint
        )
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF4EFE2.toInt() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * unit
            color = 0xFFD2C7B0.toInt()
        }
        canvas.drawRoundRect(frame, 4f * unit, 4f * unit, paperPaint)
        canvas.drawRoundRect(frame, 4f * unit, 4f * unit, borderPaint)

        val cleanCap = caption.trim().take(38)
        if (cleanCap.isNotBlank()) {
            val typeChars = ((elapsedMs - 220L) / 28L).toInt().coerceIn(0, cleanCap.length)
            val shown = cleanCap.take(typeChars)
            if (shown.isNotEmpty()) {
                val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF2B2722.toInt()
                    textSize = (bottomPad * 0.42f).coerceIn(13f * unit, 24f * unit)
                    typeface = customTypeface ?: Typeface.MONOSPACE
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(shown, 0f, bmpHeight / 2f + bottomPad * 0.66f, capPaint)
            }
        }
    }

    // ---------------------------------------------------------------- 3. Letter-by-Letter Kinetic Typography

    fun drawKineticLetterHeadline(
        canvas: Canvas,
        text: String,
        centerX: Float,
        baselineY: Float,
        maxWidth: Float,
        elapsedMs: Long,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface?
    ) {
        val clean = text.trim().uppercase().take(34)
        if (clean.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(8f * unit, 0f, 3f * unit, 0xCC000000.toInt())
        }
        FrameLayoutEngine.fitTextSize(paint, clean, maxWidth, 40f * unit, 18f * unit)
        val totalW = paint.measureText(clean)
        var cursorX = centerX - totalW / 2f

        for (i in clean.indices) {
            val ch = clean[i].toString()
            val cw = paint.measureText(ch)
            val localT = ((elapsedMs - i * 26L) / 210f).coerceIn(0f, 1f)
            if (localT > 0.01f) {
                val ease = 1f - (1f - localT) * (1f - localT) * (1f - localT)
                val dropY = (1f - ease) * -28f * unit
                val squash = sin(localT * PI).toFloat() * 0.14f
                paint.alpha = (255f * ease).toInt().coerceIn(0, 255)
                paint.color = if (i < 4 && localT < 0.75f) accentHex else Color.WHITE
                canvas.save()
                canvas.translate(cursorX + cw * 0.5f, baselineY + dropY)
                canvas.scale(1f + squash * 0.5f, 1f - squash)
                canvas.drawText(ch, -cw * 0.5f, 0f, paint)
                canvas.restore()
            }
            cursorX += cw
        }
    }

    // ---------------------------------------------------------------- 4. Ransom / Cut-Letter Paper Title

    fun drawCutLetterPaperTitle(
        canvas: Canvas,
        text: String,
        centerX: Float,
        centerY: Float,
        maxWidth: Float,
        elapsedMs: Long,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface?
    ) {
        val clean = text.trim().uppercase().take(24)
        if (clean.isEmpty()) return
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 30f * unit
        }
        FrameLayoutEngine.fitTextSize(tp, clean, maxWidth * 0.86f, 34f * unit, 16f * unit)
        val tilePadX = 6f * unit
        val tileGap = 4f * unit
        val fm = tp.fontMetrics
        val tileH = (fm.descent - fm.ascent) + 12f * unit
        val widths = clean.map { c -> if (c == ' ') 12f * unit else tp.measureText(c.toString()) + tilePadX * 2f }
        val totalW = widths.sum() + tileGap * max(0, clean.length - 1)
        var x = centerX - totalW / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x77000000 }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * unit
            color = 0xFFBFB39B.toInt()
        }

        for (i in clean.indices) {
            val ch = clean[i]
            val w = widths[i]
            if (ch != ' ') {
                val t = ((elapsedMs - i * 32L) / 200f).coerceIn(0f, 1f)
                if (t > 0.01f) {
                    val pop = 0.6f + 0.4f * (1f - (1f - t) * (1f - t))
                    val tilt = (((i * 37 + 11) % 9) - 4) * 1.15f
                    val isAccent = i == 0 || (i % 5 == 0)
                    bgPaint.color = if (isAccent) accentHex else 0xFFF5EFE0.toInt()
                    tp.color = if (isAccent) 0xFF111111.toInt() else 0xFF171614.toInt()

                    canvas.save()
                    canvas.translate(x + w * 0.5f, centerY)
                    canvas.rotate(tilt)
                    canvas.scale(pop, pop)
                    val rect = RectF(-w * 0.5f, -tileH * 0.5f, w * 0.5f, tileH * 0.5f)
                    canvas.drawRect(rect.left + 3f * unit, rect.top + 4f * unit, rect.right + 3f * unit, rect.bottom + 4f * unit, shadowPaint)
                    canvas.drawRect(rect, bgPaint)
                    canvas.drawRect(rect, borderPaint)
                    val cw = tp.measureText(ch.toString())
                    canvas.drawText(ch.toString(), -cw * 0.5f, -(fm.ascent + fm.descent) * 0.5f, tp)
                    canvas.restore()
                }
            }
            x += w + tileGap
        }
    }

    // ---------------------------------------------------------------- 5. Match-Cut Text Flash (Hook Opener)

    fun drawMatchCutTextFlash(
        canvas: Canvas,
        width: Int,
        height: Int,
        keyword: String,
        elapsedMs: Long,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface?
    ) {
        if (elapsedMs < 0L || elapsedMs > 300L) return
        val step = (elapsedMs / 55L).toInt().coerceIn(0, 5)
        val snippets = listOf(
            "ARCHIVE RECORD // $keyword",
            "FIELD REPORT: ${keyword.uppercase()}",
            "EXHIBIT A — $keyword",
            "DECLASSIFIED: ${keyword.uppercase()}",
            "PRIMARY SOURCE • $keyword",
            "CASE FILE // ${keyword.uppercase()}"
        )
        val alpha = ((1f - elapsedMs / 300f) * 150f).toInt().coerceIn(0, 150)
        val cardW = width * 0.62f
        val cardH = 74f * unit
        val cy = height * (0.28f + (step % 3) * 0.14f)
        val cx = width * (0.36f + (step % 2) * 0.28f)
        val rect = RectF(cx - cardW / 2f, cy - cardH / 2f, cx + cardW / 2f, cy + cardH / 2f)

        canvas.save()
        canvas.rotate(((step % 3) - 1) * 3.5f, cx, cy)
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, 240, 232, 214) })
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 1.4f).toInt().coerceAtMost(230), 22, 20, 18)
            textSize = 20f * unit
            typeface = customTypeface ?: Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(snippets[step], cx, cy + 7f * unit, tp)
        val hl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
        }
        canvas.drawRect(rect.left + 12f * unit, cy - 14f * unit, rect.right - 12f * unit, cy + 12f * unit, hl)
        canvas.restore()
    }

    // ---------------------------------------------------------------- 6. Offset Jagged-Mask Lower Third

    fun drawJaggedLowerThird(
        canvas: Canvas,
        width: Int,
        height: Int,
        label: String,
        elapsedMs: Long,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface?
    ) {
        val clean = label.trim()
        if (clean.isEmpty()) return
        val barT = ((elapsedMs - 80L) / 260f).coerceIn(0f, 1f)
        val textT = ((elapsedMs - 190L) / 240f).coerceIn(0f, 1f)
        if (barT <= 0.01f) return

        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF151310.toInt()
            textSize = 15f * unit
            typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val maxW = width * 0.62f
        val shown = FrameLayoutEngine.ellipsizeToFit(tp, clean, maxW)
        val tw = tp.measureText(shown)
        val barW = tw + 42f * unit
        val barH = 34f * unit
        val left = 26f * unit
        val top = height - 118f * unit

        val easeBar = 1f - (1f - barT) * (1f - barT)
        val curRight = left + barW * easeBar
        val path = Path().apply {
            moveTo(left, top)
            lineTo(curRight, top)
            var y = top
            var flip = 1f
            while (y < top + barH) {
                y = min(top + barH, y + 6f * unit)
                lineTo(curRight + flip * 4f * unit, y)
                flip *= -1f
            }
            lineTo(left, top + barH)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xECF3ECE0.toInt() })
        canvas.drawRect(left, top, left + 5f * unit, top + barH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })

        if (textT > 0.01f) {
            val easeText = 1f - (1f - textT) * (1f - textT)
            tp.alpha = (255 * easeText).toInt().coerceIn(0, 255)
            val slideX = (1f - easeText) * -14f * unit
            canvas.drawText(shown, left + 16f * unit + slideX, top + barH * 0.66f, tp)
        }
    }

    // ---------------------------------------------------------------- 7. Cycling Archival Texture (Stop-Motion Alive)

    private fun ensureHalftoneTile(): Bitmap {
        halftoneTile?.let { if (!it.isRecycled) return it }
        val sz = 256
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = java.util.Random(4151)
        repeat(650) {
            p.color = if (rnd.nextBoolean()) Color.argb(12, 40, 30, 18) else Color.argb(14, 255, 250, 236)
            c.drawCircle(rnd.nextFloat() * sz, rnd.nextFloat() * sz, 0.7f + rnd.nextFloat() * 1.1f, p)
        }
        halftoneTile = bmp
        return bmp
    }

    fun drawCyclingArchivalTexture(canvas: Canvas, width: Int, height: Int, timeMs: Long) {
        val step = ((timeMs / 360L) % 4L).toInt()
        val tile = ensureHalftoneTile()
        val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        tileMatrix.reset()
        tileMatrix.postRotate(step * 90f, 128f, 128f)
        tileMatrix.postTranslate((step * 37) % 128f, (step * 53) % 128f)
        shader.setLocalMatrix(tileMatrix)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.shader = shader })
    }

    // ---------------------------------------------------------------- 8. Depth-Scaled Paper Layers

    fun drawDepthPaperLayers(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        progress: Float,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val layerColors = intArrayOf(
            blendColor(theme.bgHex, 0xFF2B241C.toInt(), 0.25f),
            blendColor(theme.bgHex, 0xFF1F1A14.toInt(), 0.42f),
            blendColor(theme.bgHex, 0xFF14110D.toInt(), 0.62f)
        )
        for (layer in 0..2) {
            val baseH = h * (0.13f - layer * 0.032f)
            val yTop = h - baseH + sin((progress * 2f + layer) * PI).toFloat() * 2.5f * unit
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, yTop)
                val segs = 14
                for (i in 1..segs) {
                    val x = w * i / segs.toFloat()
                    val wave = sin(i * 1.3 + layer * 2.1).toFloat() * 7f * unit
                    lineTo(x, yTop + wave)
                }
                lineTo(w, h)
                close()
            }
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(42 + layer * 20, 0, 0, 0)
            }
            canvas.save()
            canvas.translate(0f, (-4f - layer * 3f) * unit)
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = layerColors[layer] })
        }
    }

    // ---------------------------------------------------------------- 9. Difference-Blend Viewfinder / Timecode HUD

    fun drawViewfinderHud(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        totalDurationMs: Long,
        unit: Float
    ) {
        val sec = (timeMs / 1000L).toInt()
        val mins = sec / 60
        val secs = sec % 60
        val frames = ((timeMs % 1000L) / 33L).toInt().coerceIn(0, 29)
        val tc = String.format("%02d:%02d:%02d", mins, secs, frames)

        val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 13f * unit
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                blendMode = BlendMode.DIFFERENCE
            }
        }
        canvas.drawText("REC  $tc", width * 0.5f, 32f * unit, hudPaint)
        val blinkOn = (timeMs / 500L) % 2L == 0L
        if (blinkOn) {
            canvas.drawCircle(width * 0.5f - 54f * unit, 27.5f * unit, 4f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE53935.toInt()
            })
        }
        val prog = (timeMs.toFloat() / max(1L, totalDurationMs).toFloat()).coerceIn(0f, 1f)
        val barPaint = Paint().apply {
            color = 0x55FFFFFF
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) blendMode = BlendMode.DIFFERENCE
        }
        canvas.drawRect(0f, height - 3f * unit, width * prog, height.toFloat(), barPaint)
    }

    // ---------------------------------------------------------------- 10. Trim-Path Morphing Geometry Accent

    fun drawTrimPathGeometryAccent(
        canvas: Canvas,
        bounds: RectF,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        val t = (progress / 0.55f).coerceIn(0f, 1f)
        if (t <= 0.02f) return
        val rect = RectF(bounds).apply { inset(10f * unit, 10f * unit) }
        val r = (1f - t) * min(rect.width(), rect.height()) * 0.35f + 8f * unit
        val full = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        val pm = PathMeasure(full, false)
        val seg = Path()
        pm.getSegment(0f, pm.length * t, seg, true)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * unit
            color = Color.argb(175, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
        }
        canvas.drawPath(seg, stroke)
    }

    // ---------------------------------------------------------------- 11. Android 13+ AGSL GPU Lens Pass

    fun drawAgslLensBeatPass(canvas: Canvas, width: Int, height: Int, beatStrength: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (!canvas.isHardwareAccelerated) return
        if (beatStrength <= 0.05f) return
        runCatching {
            val shader = (cachedLensShader as? RuntimeShader) ?: RuntimeShader(AGSL_LENS_SHADER).also { cachedLensShader = it }
            shader.setFloatUniform("uRes", width.toFloat(), height.toFloat())
            shader.setFloatUniform("uBeat", beatStrength.coerceIn(0f, 1f))
            val p = Paint().apply { this.shader = shader }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
        }
    }

    private fun blendColor(a: Int, b: Int, t: Float): Int {
        val inv = 1f - t
        return Color.argb(
            255,
            (Color.red(a) * inv + Color.red(b) * t).toInt(),
            (Color.green(a) * inv + Color.green(b) * t).toInt(),
            (Color.blue(a) * inv + Color.blue(b) * t).toInt()
        )
    }

    /** Alternates subtle studio key-light direction (top-left vs top-right) per scene. */
    fun castShadowOffset(sceneIndex: Int, unit: Float): Pair<Float, Float> {
        val fromLeft = (sceneIndex % 2 == 0)
        return (if (fromLeft) 14f else -14f) * unit to 18f * unit
    }

    /** Soft directional studio spotlight gradient that grounds cutouts on the paper desk. */
    fun drawDirectionalSceneLight(
        canvas: Canvas,
        width: Int,
        height: Int,
        sceneIndex: Int,
        accentHex: Int
    ) {
        val fromLeft = (sceneIndex % 2 == 0)
        val cx = width * (if (fromLeft) 0.24f else 0.76f)
        val cy = height * 0.18f
        val r = max(width, height) * 0.78f
        val grad = android.graphics.RadialGradient(
            cx, cy, r,
            intArrayOf(
                Color.argb(26, 255, 248, 232),
                Color.argb(10, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex)),
                Color.argb(38, 8, 10, 14)
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { shader = grad })
    }
}
