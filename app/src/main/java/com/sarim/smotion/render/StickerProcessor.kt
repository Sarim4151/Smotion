package com.sarim.smotion.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Loads an imported image and optionally turns it into a Vox-style torn-paper
 * collage sticker with background flood-fill removal (for light/solid backgrounds),
 * crisp white torn-paper outline, drop shadow, and translucent masking tape.
 */
object StickerProcessor {

    fun loadAndStylize(
        context: Context,
        uri: Uri,
        maxDim: Int = 900,
        useStickerCutout: Boolean = true,
        removeLightBackground: Boolean = true
    ): Bitmap? {
        val decoded = decodeScaledBitmap(context, uri, maxDim) ?: return null
        if (!useStickerCutout) return decoded

        val cleaned = if (removeLightBackground) {
            stripUniformBorderBackground(decoded)
        } else {
            decoded
        }
        return wrapInTornPaperSticker(cleaned)
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sample = 1
            while (max(srcW / sample, srcH / sample) > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val scale = min(1f, maxDim.toFloat() / max(raw.width, raw.height).toFloat())
            if (scale < 0.99f) {
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    max(1, (raw.width * scale).toInt()),
                    max(1, (raw.height * scale).toInt()),
                    true
                )
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Flood-fills from the four corners to make uniform/white studio backgrounds
     * transparent, turning product/object photos into cutouts cleanly offline.
     */
    private fun stripUniformBorderBackground(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val corners = listOf(
            pixels[0],
            pixels[w - 1],
            pixels[(h - 1) * w],
            pixels[h * w - 1]
        )
        val refR = corners.map { Color.red(it) }.average().toInt()
        val refG = corners.map { Color.green(it) }.average().toInt()
        val refB = corners.map { Color.blue(it) }.average().toInt()

        // Only strip if at least 3 corners look similar to each other (uniform backdrop)
        val matchingCorners = corners.count { colorDist(it, refR, refG, refB) < 42 }
        if (matchingCorners < 3) return src

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun enqueueIfBg(x: Int, y: Int) {
            val idx = y * w + x
            if (visited[idx]) return
            val c = pixels[idx]
            if (Color.alpha(c) < 20 || colorDist(c, refR, refG, refB) < 46) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueueIfBg(x, 0)
            enqueueIfBg(x, h - 1)
        }
        for (y in 0 until h) {
            enqueueIfBg(0, y)
            enqueueIfBg(w - 1, y)
        }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            if (x > 0) enqueueIfBg(x - 1, y)
            if (x + 1 < w) enqueueIfBg(x + 1, y)
            if (y > 0) enqueueIfBg(x, y - 1)
            if (y + 1 < h) enqueueIfBg(x, y + 1)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun colorDist(color: Int, r: Int, g: Int, b: Int): Int {
        return max(
            abs(Color.red(color) - r),
            max(abs(Color.green(color) - g), abs(Color.blue(color) - b))
        )
    }

    /**
     * Wraps the bitmap on a slightly jagged torn-paper white card with drop shadow
     * and a translucent piece of Vox masking tape at the top.
     */
    private fun wrapInTornPaperSticker(src: Bitmap): Bitmap {
        val pad = 42
        val outW = src.width + pad * 2
        val outH = src.height + pad * 2
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val tornPath = buildTornPaperPath(
            left = pad * 0.55f,
            top = pad * 0.65f,
            right = outW - pad * 0.55f,
            bottom = outH - pad * 0.55f
        )

        // Drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 10, 12, 18)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(10f, 14f)
        canvas.drawPath(tornPath, shadowPaint)
        canvas.restore()

        // Torn white paper backing
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 250, 245)
            style = Paint.Style.FILL
        }
        canvas.drawPath(tornPath, paperPaint)

        // Draw actual image inside
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))

        // Translucent masking tape strip on top center
        val tapeW = min(outW * 0.34f, 180f)
        val tapeH = 34f
        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 238, 224, 174)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(outW / 2f, pad * 0.62f)
        canvas.rotate(-4f)
        canvas.drawRoundRect(
            RectF(-tapeW / 2f, -tapeH / 2f, tapeW / 2f, tapeH / 2f),
            4f,
            4f,
            tapePaint
        )
        canvas.restore()

        return out
    }

    private fun buildTornPaperPath(left: Float, top: Float, right: Float, bottom: Float): Path {
        val path = Path()
        val step = 18f
        path.moveTo(left, top)

        var x = left
        var i = 0
        while (x < right) {
            x = min(right, x + step)
            val jitter = sin(i * 1.9f) * 3.8f
            path.lineTo(x, top + jitter)
            i++
        }
        var y = top
        while (y < bottom) {
            y = min(bottom, y + step)
            val jitter = sin(i * 2.1f) * 3.8f
            path.lineTo(right + jitter, y)
            i++
        }
        while (x > left) {
            x = max(left, x - step)
            val jitter = sin(i * 1.7f) * 3.8f
            path.lineTo(x, bottom + jitter)
            i++
        }
        while (y > top) {
            y = max(top, y - step)
            val jitter = sin(i * 2.3f) * 3.8f
            path.lineTo(left + jitter, y)
            i++
        }
        path.close()
        return path
    }
}
