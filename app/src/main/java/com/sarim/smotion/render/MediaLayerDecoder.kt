package com.sarim.smotion.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Decodes static images, looping animated GIFs, or video clips into RAM-safe
 * frame sequences (tuned for 6 GB RAM phones) and optionally wraps foreground
 * frames in Vox torn-paper sticker borders + masking tape.
 */
class DecodedMediaLayer(
    val role: AssetRole,
    val frames: List<Bitmap>,
    val frameDurationMs: Long
) {
    fun frameAt(elapsedMs: Long): Bitmap? {
        if (frames.isEmpty()) return null
        if (frames.size == 1) return frames[0]
        val idx = ((elapsedMs / max(33L, frameDurationMs)) % frames.size).toInt()
        return frames[idx.coerceIn(0, frames.lastIndex)]
    }

    fun recycle() {
        frames.forEach { if (!it.isRecycled) it.recycle() }
    }
}

object MediaLayerDecoder {

    fun detectMediaKind(context: Context, uri: Uri): MediaKind {
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        return when {
            mime.startsWith("video/") -> MediaKind.VIDEO_CLIP
            mime == "image/gif" || uri.toString().lowercase().endsWith(".gif") -> MediaKind.GIF
            else -> MediaKind.IMAGE
        }
    }

    fun loadLayer(
        context: Context,
        req: AssetRequirement,
        maxDim: Int,
        maxFrames: Int = 24
    ): DecodedMediaLayer? {
        val uri = req.importedUri ?: return null
        if (req.skipped) return null
        val kind = detectMediaKind(context, uri)

        val rawFrames: Pair<List<Bitmap>, Long> = when (kind) {
            MediaKind.GIF -> decodeGifFrames(context, uri, maxDim, maxFrames)
            MediaKind.VIDEO_CLIP -> decodeVideoClipFrames(context, uri, maxDim, maxFrames)
            MediaKind.IMAGE -> {
                val bmp = decodeScaledBitmap(context, uri, maxDim)
                if (bmp != null) Pair(listOf(bmp), 1000L) else Pair(emptyList(), 1000L)
            }
        }

        if (rawFrames.first.isEmpty()) return null

        val stylized = rawFrames.first.map { frame ->
            if (req.useStickerCutout && req.role != AssetRole.BACKGROUND) {
                val cleaned = if (req.removeLightBackground) {
                    stripUniformBorderBackground(frame)
                } else {
                    frame
                }
                val wrapped = wrapInTornPaperSticker(cleaned)
                if (cleaned !== frame && !cleaned.isRecycled) cleaned.recycle()
                if (!frame.isRecycled) frame.recycle()
                wrapped
            } else {
                frame
            }
        }

        return DecodedMediaLayer(
            role = req.role,
            frames = stylized,
            frameDurationMs = rawFrames.second
        )
    }

    @Suppress("DEPRECATION")
    private fun decodeGifFrames(
        context: Context,
        uri: Uri,
        maxDim: Int,
        maxFrames: Int
    ): Pair<List<Bitmap>, Long> {
        return try {
            val movie = context.contentResolver.openInputStream(uri)?.use {
                Movie.decodeStream(it)
            }
            if (movie == null || movie.width() <= 0 || movie.height() <= 0) {
                val single = decodeScaledBitmap(context, uri, maxDim)
                return if (single != null) Pair(listOf(single), 1000L) else Pair(emptyList(), 1000L)
            }
            val duration = movie.duration().takeIf { it > 0 } ?: 1000
            val count = min(maxFrames, max(6, duration / 80))
            val stepMs = max(50, duration / count)

            val scale = min(1f, maxDim.toFloat() / max(movie.width(), movie.height()).toFloat())
            val outW = max(1, (movie.width() * scale).toInt())
            val outH = max(1, (movie.height() * scale).toInt())

            val frames = mutableListOf<Bitmap>()
            for (i in 0 until count) {
                val t = (i * stepMs) % duration
                movie.setTime(t)
                val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.scale(scale, scale)
                movie.draw(c, 0f, 0f)
                frames.add(bmp)
            }
            Pair(frames, stepMs.toLong())
        } catch (_: Throwable) {
            val single = decodeScaledBitmap(context, uri, maxDim)
            if (single != null) Pair(listOf(single), 1000L) else Pair(emptyList(), 1000L)
        }
    }

    private fun decodeVideoClipFrames(
        context: Context,
        uri: Uri,
        maxDim: Int,
        maxFrames: Int
    ): Pair<List<Bitmap>, Long> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceIn(500L, 12_000L) ?: 3000L
            val count = min(maxFrames, max(8, (durMs / 120L).toInt()))
            val stepMs = max(80L, durMs / count)

            val frames = mutableListOf<Bitmap>()
            for (i in 0 until count) {
                val timeUs = (i * stepMs) * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val scale = min(1f, maxDim.toFloat() / max(raw.width, raw.height).toFloat())
                    val scaled = if (scale < 0.99f) {
                        Bitmap.createScaledBitmap(
                            raw,
                            max(1, (raw.width * scale).toInt()),
                            max(1, (raw.height * scale).toInt()),
                            true
                        ).also { if (it !== raw) raw.recycle() }
                    } else {
                        raw
                    }
                    frames.add(scaled)
                }
            }
            Pair(frames, stepMs)
        } catch (_: Throwable) {
            Pair(emptyList(), 120L)
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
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
                Bitmap.createScaledBitmap(
                    raw,
                    max(1, (raw.width * scale).toInt()),
                    max(1, (raw.height * scale).toInt()),
                    true
                ).also { if (it !== raw) raw.recycle() }
            } else {
                raw
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun stripUniformBorderBackground(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val corners = listOf(pixels[0], pixels[w - 1], pixels[(h - 1) * w], pixels[h * w - 1])
        val refR = corners.map { Color.red(it) }.average().toInt()
        val refG = corners.map { Color.green(it) }.average().toInt()
        val refB = corners.map { Color.blue(it) }.average().toInt()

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
        return max(abs(Color.red(color) - r), max(abs(Color.green(color) - g), abs(Color.blue(color) - b)))
    }

    private fun wrapInTornPaperSticker(src: Bitmap): Bitmap {
        val pad = 38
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

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 10, 12, 18)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(10f, 14f)
        canvas.drawPath(tornPath, shadowPaint)
        canvas.restore()

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 250, 245)
            style = Paint.Style.FILL
        }
        canvas.drawPath(tornPath, paperPaint)
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))

        val tapeW = min(outW * 0.34f, 165f)
        val tapeH = 30f
        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 238, 224, 174)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(outW / 2f, pad * 0.62f)
        canvas.rotate(-4f)
        canvas.drawRoundRect(RectF(-tapeW / 2f, -tapeH / 2f, tapeW / 2f, tapeH / 2f), 4f, 4f, tapePaint)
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
            path.lineTo(x, top + sin(i * 1.9f) * 3.5f)
            i++
        }
        var y = top
        while (y < bottom) {
            y = min(bottom, y + step)
            path.lineTo(right + sin(i * 2.1f) * 3.5f, y)
            i++
        }
        while (x > left) {
            x = max(left, x - step)
            path.lineTo(x, bottom + sin(i * 1.7f) * 3.5f)
            i++
        }
        while (y > top) {
            y = max(top, y - step)
            path.lineTo(left + sin(i * 2.3f) * 3.5f, y)
            i++
        }
        path.close()
        return path
    }
}
