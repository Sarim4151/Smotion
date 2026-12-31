package com.sarim.smotion.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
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

class DecodedMediaLayer(
    val role: AssetRole,
    val frames: List<Bitmap>,
    val frameDurationMs: Long,
    val assetId: String = "",
    val isCutout: Boolean = false
) {
    fun frameAt(elapsedMs: Long): Bitmap? {
        if (frames.isEmpty()) return null
        val candidate = if (frames.size == 1) {
            frames[0]
        } else {
            val safeElapsed = elapsedMs.coerceAtLeast(0L)
            val idx = ((safeElapsed / max(33L, frameDurationMs)) % frames.size).toInt()
            frames[idx.coerceIn(0, frames.lastIndex)]
        }
        return if (!candidate.isRecycled) candidate else null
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
        maxFrames: Int = 24,
        applyTornPaperToVideoGif: Boolean = true,
        grainIntensity: Float = 0.55f
    ): DecodedMediaLayer? {
        val uri = req.importedUri ?: return null
        if (req.skipped) return null
        val detectedKind = detectMediaKind(context, uri)
        val kind = if (detectedKind == MediaKind.IMAGE && req.mediaKind != MediaKind.IMAGE) {
            req.mediaKind
        } else {
            detectedKind
        }

        val rawFrames: Pair<List<Bitmap>, Long> = when (kind) {
            MediaKind.GIF -> decodeGifFrames(context, uri, maxDim, maxFrames)
            MediaKind.VIDEO_CLIP -> decodeVideoClipFrames(context, uri, maxDim, maxFrames)
            MediaKind.IMAGE -> {
                val bmp = decodeScaledBitmap(context, uri, maxDim)
                if (bmp != null) {
                    val poseFrames = mutableListOf(bmp)
                    req.altFrameUris.take(3).forEach { altStr ->
                        val altBmp = runCatching { decodeScaledBitmap(context, Uri.parse(altStr), maxDim) }.getOrNull()
                        if (altBmp != null) poseFrames.add(altBmp)
                    }
                    val durMs = if (poseFrames.size > 1) 240L else 1000L
                    Pair(poseFrames, durMs)
                } else Pair(emptyList(), 1000L)
            }
        }

        if (rawFrames.first.isEmpty()) return null

        val isVideoOrGif = kind == MediaKind.VIDEO_CLIP || kind == MediaKind.GIF
        val gifHasTransparentAlpha = kind == MediaKind.GIF && rawFrames.first.firstOrNull()?.let { hasTransparentCorners(it) } == true
        val stylized = rawFrames.first.mapIndexed { frameIdx, frame ->
            // v13.3.2: Only apply archival film grain + vignette border to opaque BACKGROUND layers;
            // running it on transparent cutouts painted a black rectangular frame onto the transparent alpha box.
            val graded = if (grainIntensity > 0.04f && req.role == AssetRole.BACKGROUND) {
                applyArchivalFilmGrain(frame, frameIdx, grainIntensity.coerceIn(0f, 1f))
            } else {
                frame
            }

            val edgeMode = req.cutoutEdgeStyle
            val needsTornPaper = if (isVideoOrGif) {
                applyTornPaperToVideoGif && !gifHasTransparentAlpha && (edgeMode != "CLEAN_ALPHA" && edgeMode != "NONE")
            } else {
                req.useStickerCutout && req.role != AssetRole.BACKGROUND && (edgeMode != "CLEAN_ALPHA" && edgeMode != "NONE")
            }

            if (needsTornPaper) {
                val cleaned = if (!isVideoOrGif && req.removeLightBackground) {
                    stripUniformBorderBackground(graded)
                } else {
                    graded
                }
                val wrapped = if (isVideoOrGif) {
                    wrapVideoOrGifInTornPaper(cleaned, frameIdx)
                } else if (edgeMode == "THIN_WHITE_DIECUT") {
                    MotionGraphicsFxEngine.applyThinWhiteDieCutEdge(cleaned)
                } else {
                    wrapInTornPaperSticker(cleaned)
                }
                if (cleaned !== graded && cleaned !== wrapped && !cleaned.isRecycled) cleaned.recycle()
                if (graded !== frame && graded !== wrapped && !graded.isRecycled) graded.recycle()
                if (frame !== wrapped && !frame.isRecycled) frame.recycle()
                wrapped
            } else {
                // v13.3.1: In Clean mode, still strip uniform light/white square backdrop on non-BG images
                // so tapping Clean gives a true transparent cutout with zero white square behind it.
                val cleanResult = if (!isVideoOrGif && req.role != AssetRole.BACKGROUND && req.removeLightBackground) {
                    stripUniformBorderBackground(graded).also { stripped ->
                        if (stripped !== graded && !graded.isRecycled) graded.recycle()
                    }
                } else {
                    graded
                }
                if (cleanResult !== frame && !frame.isRecycled) frame.recycle()
                if (req.role == AssetRole.BACKGROUND && cleanResult.config != Bitmap.Config.RGB_565) {
                    // Backgrounds are fully opaque: RGB_565 halves their memory (6 GB RAM guard).
                    cleanResult.copy(Bitmap.Config.RGB_565, false)?.also { cleanResult.recycle() } ?: cleanResult
                } else {
                    cleanResult
                }
            }
        }

        return DecodedMediaLayer(
            role = req.role,
            frames = stylized,
            frameDurationMs = rawFrames.second,
            assetId = req.assetId,
            isCutout = req.useStickerCutout
        )
    }

    private fun hasTransparentCorners(bmp: Bitmap): Boolean {
        if (!bmp.hasAlpha() || bmp.width < 4 || bmp.height < 4) return false
        val w = bmp.width
        val h = bmp.height
        val samples = listOf(
            bmp.getPixel(1, 1),
            bmp.getPixel(w - 2, 1),
            bmp.getPixel(1, h - 2),
            bmp.getPixel(w - 2, h - 2),
            bmp.getPixel(w / 2, 1),
            bmp.getPixel(w / 2, h - 2)
        )
        return samples.count { Color.alpha(it) < 200 } >= 3
    }

    @Suppress("DEPRECATION")
    private fun decodeGifFrames(
        context: Context,
        uri: Uri,
        maxDim: Int,
        maxFrames: Int
    ): Pair<List<Bitmap>, Long> {
        return try {
            val movie = context.contentResolver.openInputStream(uri)?.use { Movie.decodeStream(it) }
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
                movie.setTime((i * stepMs) % duration)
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
                val raw = retriever.getFrameAtTime((i * stepMs) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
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
            try { retriever.release() } catch (_: Throwable) {}
        }
    }

    /** Bounded-memory decode (inSampleSize + scale) — use for every user/online photo on 6 GB phones. */
    fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sample = 1
            while (max(srcW / sample, srcH / sample) > maxDim * 2) sample *= 2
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

        // v16.5.0 Rust Native Core fast-path (~10-20x faster BFS flood-fill on arm64-v8a)
        val rustRes = com.sarim.smotion.nativecore.SmotionRustCore.stripUniformBorderBackground(pixels, w, h)
        if (rustRes != null) {
            if (!rustRes) return src
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(pixels, 0, w, 0, 0, w, h)
            return out
        }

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

    /**
     * v9.1 Archival Documentary Film Grain & Warm Editorial Grade:
     * Gives raw modern video clips, GIFs, and photos a cohesive Vox / Johnny Harris
     * grainy 16mm paper-collage look with zero playback overhead.
     */
    private fun applyArchivalFilmGrain(src: Bitmap, frameIdx: Int, intensity: Float): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val sat = 1f - 0.16f * intensity
        val warm = 1f + 0.04f * intensity
        val cool = 1f - 0.05f * intensity
        val cm = ColorMatrix().apply { setSaturation(sat) }
        val tint = ColorMatrix(
            floatArrayOf(
                warm, 0f, 0f, 0f, 4f * intensity,
                0f, 1f, 0f, 0f, 2f * intensity,
                0f, 0f, cool, 0f, -2f * intensity,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(tint)
        val gradePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, gradePaint)

        val speckleCount = ((w * h) / 280).coerceIn(180, 1400)
        val darkGrain = Paint().apply {
            color = Color.argb((72 * intensity).toInt().coerceIn(8, 95), 14, 12, 10)
            strokeWidth = 1.6f
        }
        val lightGrain = Paint().apply {
            color = Color.argb((58 * intensity).toInt().coerceIn(6, 80), 252, 246, 232)
            strokeWidth = 1.4f
        }
        var seed = (frameIdx * 7919 + 104729) xor (w * 31 + h)
        for (i in 0 until speckleCount) {
            seed = seed * 1664525 + 1013904223
            val gx = ((seed ushr 16) and 0x7FFF) % max(1, w)
            seed = seed * 1664525 + 1013904223
            val gy = ((seed ushr 16) and 0x7FFF) % max(1, h)
            val paint = if ((seed and 1) == 0) darkGrain else lightGrain
            canvas.drawPoint(gx.toFloat(), gy.toFloat(), paint)
        }

        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((30 * intensity).toInt().coerceIn(4, 42), 245, 236, 214)
            strokeWidth = 1.1f
        }
        val fiberCount = (10 * intensity).toInt().coerceIn(2, 14)
        for (f in 0 until fiberCount) {
            seed = seed * 1664525 + 1013904223
            val fy = (((seed ushr 16) and 0x7FFF) % max(1, h)).toFloat()
            val fx = (((seed ushr 4) and 0x7FFF) % max(1, w)).toFloat()
            val flen = 18f + (f * 7 % 38)
            canvas.drawLine(fx, fy, fx + flen, fy + ((f % 3) - 1) * 2f, fiberPaint)
        }

        val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(10f, min(w, h) * 0.055f)
            color = Color.argb((52 * intensity).toInt().coerceIn(6, 68), 10, 10, 14)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vigPaint)
        return out
    }

    /**
     * v9.1 Torn Paper Effect for Video Clips & Animated GIFs:
     * Clips the playing video/GIF frame inside a jagged hand-ripped paper silhouette,
     * backs it with warm cream torn paper + soft shadow + translucent masking tape.
     */
    private fun wrapVideoOrGifInTornPaper(src: Bitmap, frameIdx: Int): Bitmap {
        val pad = max(24, min(src.width, src.height) / 14)
        val outW = src.width + pad * 2
        val outH = src.height + pad * 2
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val outerTorn = buildTornPaperPath(
            left = pad * 0.45f,
            top = pad * 0.50f,
            right = outW - pad * 0.45f,
            bottom = outH - pad * 0.45f
        )

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(86, 8, 10, 16)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(8f, 11f)
        canvas.drawPath(outerTorn, shadowPaint)
        canvas.restore()

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(250, 246, 236)
            style = Paint.Style.FILL
        }
        canvas.drawPath(outerTorn, paperPaint)

        val innerTorn = buildTornPaperPath(
            left = pad.toFloat(),
            top = pad.toFloat(),
            right = (outW - pad).toFloat(),
            bottom = (outH - pad).toFloat()
        )
        canvas.save()
        canvas.clipPath(innerTorn)
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()

        val tapeW = min(outW * 0.30f, 145f)
        val tapeH = max(18f, pad * 0.72f)
        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 238, 224, 174)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(outW / 2f, pad * 0.55f)
        canvas.rotate(if (frameIdx % 2 == 0) -3.5f else -3.0f)
        canvas.drawRoundRect(RectF(-tapeW / 2f, -tapeH / 2f, tapeW / 2f, tapeH / 2f), 3f, 3f, tapePaint)
        canvas.restore()

        return out
    }

}
