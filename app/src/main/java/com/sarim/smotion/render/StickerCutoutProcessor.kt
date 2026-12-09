package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 100% pure-Kotlin, MTE-safe on-device Vox Sticker Cutout processor.
 * - Samples image border pixels to detect uniform studio/white/solid backdrops and softly strips them
 *   using connected border flood-fill (preserving interior colors).
 * - If the photo is a full natural scene (non-uniform edges), creates a crisp jagged torn-paper
 *   editorial cutout frame around the subject instead so it never ruins complex documentary photos.
 * - Caches results by (identityHashCode, size) for smooth 30 fps export on 6 GB RAM phones.
 */
object StickerCutoutProcessor {

    private val cache = object : LruCache<String, Bitmap>(16) {}

    fun makeVoxSticker(source: Bitmap, seed: Int = 7): Bitmap {
        val key = "${System.identityHashCode(source)}_${source.width}x${source.height}_$seed"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        // Downscale working copy if huge to stay fast & light on 6 GB RAM
        val maxSide = 720
        val scale = min(1f, maxSide.toFloat() / max(source.width, source.height).toFloat())
        val w = max(64, (source.width * scale).toInt())
        val h = max(64, (source.height * scale).toInt())
        val work = if (scale < 0.99f) Bitmap.createScaledBitmap(source, w, h, true) else source.copy(Bitmap.Config.ARGB_8888, true)

        val result = if (hasUniformBorderBackdrop(work)) {
            stripUniformBackdropAndOutline(work)
        } else {
            applyTornPaperCutout(work, seed)
        }

        if (work !== source && work !== result) {
            work.recycle()
        }
        cache.put(key, result)
        return result
    }

    private fun hasUniformBorderBackdrop(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val samples = ArrayList<Int>(48)
        for (i in 0 until 12) {
            val x = (w - 1) * i / 11
            val y = (h - 1) * i / 11
            samples.add(bmp.getPixel(x, 0))
            samples.add(bmp.getPixel(x, h - 1))
            samples.add(bmp.getPixel(0, y))
            samples.add(bmp.getPixel(w - 1, y))
        }
        // Check if >= 70% of border pixels are close to the top-left corner color (or already transparent)
        val transparentCount = samples.count { Color.alpha(it) < 40 }
        if (transparentCount > samples.size * 0.5) return true

        val ref = samples.first()
        val r0 = Color.red(ref)
        val g0 = Color.green(ref)
        val b0 = Color.blue(ref)
        val similar = samples.count { c ->
            val dr = Color.red(c) - r0
            val dg = Color.green(c) - g0
            val db = Color.blue(c) - b0
            sqrt((dr * dr + dg * dg + db * db).toDouble()) < 48.0
        }
        return similar >= (samples.size * 0.68).toInt()
    }

    private fun stripUniformBackdropAndOutline(bmp: Bitmap): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        val ref = pixels[0]
        val r0 = Color.red(ref)
        val g0 = Color.green(ref)
        val b0 = Color.blue(ref)
        val refTransparent = Color.alpha(ref) < 40

        val isBg = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun matchesBg(c: Int): Boolean {
            val a = Color.alpha(c)
            if (a < 32) return true
            if (refTransparent) return false
            val dr = Color.red(c) - r0
            val dg = Color.green(c) - g0
            val db = Color.blue(c) - b0
            return (dr * dr + dg * dg + db * db) < 52 * 52
        }

        fun enqueue(idx: Int) {
            if (!isBg[idx] && matchesBg(pixels[idx])) {
                isBg[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueue(x)
            enqueue((h - 1) * w + x)
        }
        for (y in 0 until h) {
            enqueue(y * w)
            enqueue(y * w + (w - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % w
            val y = idx / w
            if (x > 0) enqueue(idx - 1)
            if (x + 1 < w) enqueue(idx + 1)
            if (y > 0) enqueue(idx - w)
            if (y + 1 < h) enqueue(idx + w)
        }

        // Clear background pixels & build white sticker halo around foreground silhouette
        val pad = max(8, min(w, h) / 36)
        val outW = w + pad * 2
        val outH = h + pad * 2
        val outPixels = IntArray(outW * outH)

        // Foreground alpha mask
        val fg = BooleanArray(w * h)
        var fgCount = 0
        for (i in pixels.indices) {
            if (!isBg[i] && Color.alpha(pixels[i]) >= 32) {
                fg[i] = true
                fgCount++
            }
        }
        // Safety guard: if flood-fill ate >92% of the image, fall back to torn-paper frame
        if (fgCount < (w * h * 0.08f)) {
            return applyTornPaperCutout(bmp, 11)
        }

        val borderRadius = max(4, pad / 2)
        val rSq = borderRadius * borderRadius
        val whitePaper = Color.argb(255, 250, 248, 242)

        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!fg[y * w + x]) continue
                // Check if this is an edge foreground pixel
                val isEdge = x == 0 || y == 0 || x == w - 1 || y == h - 1 ||
                    !fg[y * w + (x - 1)] || !fg[y * w + (x + 1)] ||
                    !fg[(y - 1) * w + x] || !fg[(y + 1) * w + x]
                if (isEdge) {
                    for (dy in -borderRadius..borderRadius) {
                        for (dx in -borderRadius..borderRadius) {
                            if (dx * dx + dy * dy <= rSq) {
                                val ox = x + pad + dx
                                val oy = y + pad + dy
                                if (ox in 0 until outW && oy in 0 until outH) {
                                    outPixels[oy * outW + ox] = whitePaper
                                }
                            }
                        }
                    }
                }
            }
        }

        // Paint original foreground pixels cleanly on top of the white paper border
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (fg[y * w + x]) {
                    outPixels[(y + pad) * outW + (x + pad)] = pixels[y * w + x]
                }
            }
        }

        return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
    }

    private fun applyTornPaperCutout(bmp: Bitmap, seed: Int): Bitmap {
        val pad = max(10, min(bmp.width, bmp.height) / 28)
        val outW = bmp.width + pad * 2
        val outH = bmp.height + pad * 2
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Build a subtle jagged torn-paper outer silhouette
        val outerPath = buildJaggedRectPath(
            left = pad * 0.25f,
            top = pad * 0.25f,
            right = outW - pad * 0.25f,
            bottom = outH - pad * 0.25f,
            jitter = pad * 0.24f,
            seed = seed
        )

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 0, 0, 0)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(pad * 0.35f, pad * 0.45f)
        canvas.drawPath(outerPath, shadowPaint)
        canvas.restore()

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(250, 247, 240)
            style = Paint.Style.FILL
        }
        canvas.drawPath(outerPath, paperPaint)

        // Draw photo slightly inset inside the torn-paper sticker
        canvas.drawBitmap(bmp, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun buildJaggedRectPath(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        jitter: Float,
        seed: Int
    ): Path {
        val path = Path()
        val stepsX = 24
        val stepsY = 18
        fun wave(idx: Int, salt: Int): Float {
            val a = sin((idx * 1.9 + seed * 3.1 + salt).toDouble()).toFloat()
            val b = cos((idx * 4.3 + salt * 2.7).toDouble()).toFloat()
            return (a * 0.6f + b * 0.4f) * jitter
        }

        path.moveTo(left, top)
        for (i in 1..stepsX) {
            val x = left + (right - left) * i / stepsX
            path.lineTo(x, top + wave(i, 1))
        }
        for (i in 1..stepsY) {
            val y = top + (bottom - top) * i / stepsY
            path.lineTo(right + wave(i, 2), y)
        }
        for (i in 1..stepsX) {
            val x = right - (right - left) * i / stepsX
            path.lineTo(x, bottom + wave(i, 3))
        }
        for (i in 1..stepsY) {
            val y = bottom - (bottom - top) * i / stepsY
            path.lineTo(left + wave(i, 4), y)
        }
        path.close()
        return path
    }
}
