package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Hardware-accelerated Vox-style paper-collage motion graphics renderer.
 * Draws 30 fps frames onto MediaCodec's input Surface and muxes the imported
 * voiceover track (if AAC/M4A) into a final MP4 saved in Movies/Smotion/.
 */
object VoxVideoRenderer {

    private const val FPS = 30
    private const val BITRATE = 8_000_000

    data class RenderResult(
        val savedUri: Uri?,
        val localFilePath: String,
        val hasAudioMuxed: Boolean,
        val note: String
    )

    suspend fun renderVideo(
        context: Context,
        title: String,
        scenes: List<SceneBeat>,
        format: AspectFormat,
        theme: VoxTheme,
        voiceoverUri: Uri?,
        onProgress: (Float, String) -> Unit
    ): RenderResult = withContext(Dispatchers.Default) {
        require(scenes.isNotEmpty()) { "At least one scene is required to render." }

        onProgress(0.03f, "Preparing collage stickers...")
        val bitmapsByScene = mutableMapOf<Int, Bitmap>()
        for (scene in scenes) {
            val req = scene.assetRequirement
            if (req?.importedUri != null && !req.skipped) {
                StickerProcessor.loadAndStylize(
                    context = context,
                    uri = req.importedUri,
                    maxDim = min(format.width, format.height) - 140,
                    useStickerCutout = req.useStickerCutout,
                    removeLightBackground = req.removeLightBackground
                )?.let { bmp ->
                    bitmapsByScene[scene.id] = bmp
                }
            }
        }

        val totalDurationMs = scenes.maxOf { it.endMs }.coerceAtLeast(1000L)
        val totalFrames = ((totalDurationMs * FPS) / 1000L).toInt().coerceAtLeast(FPS)
        val outFile = File(context.cacheDir, "Smotion_${System.currentTimeMillis()}.mp4")

        val videoFormat = MediaFormat.createVideoFormat(
            MediaFormat.MIMETYPE_VIDEO_AVC,
            format.width,
            format.height
        ).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
            )
            setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        // Optional AAC/M4A voiceover passthrough track
        val audioExtractor = MediaExtractor()
        var sourceAudioTrack = -1
        var audioFormat: MediaFormat? = null
        if (voiceoverUri != null) {
            try {
                audioExtractor.setDataSource(context, voiceoverUri, null)
                for (i in 0 until audioExtractor.trackCount) {
                    val tf = audioExtractor.getTrackFormat(i)
                    val mime = tf.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                        sourceAudioTrack = i
                        audioFormat = tf
                        audioExtractor.selectTrack(i)
                        break
                    }
                }
            } catch (_: Throwable) {
                sourceAudioTrack = -1
            }
        }

        val bufferInfo = MediaCodec.BufferInfo()
        val paints = VoxPaintCache(theme)

        try {
            for (frameIdx in 0 until totalFrames) {
                val timeMs = (frameIdx * 1000L) / FPS
                val activeScene = scenes.firstOrNull { timeMs in it.startMs..it.endMs } ?: scenes.last()

                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    drawVoxFrame(
                        canvas = canvas,
                        width = format.width,
                        height = format.height,
                        timeMs = timeMs,
                        scene = activeScene,
                        sceneIndex = scenes.indexOf(activeScene),
                        totalScenes = scenes.size,
                        sticker = bitmapsByScene[activeScene.id],
                        theme = theme,
                        paints = paints
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(
                    encoder = encoder,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    onFormatReady = { outFormat ->
                        videoTrackIndex = muxer.addTrack(outFormat)
                        if (audioFormat != null && sourceAudioTrack >= 0) {
                            audioTrackIndex = muxer.addTrack(audioFormat)
                        }
                        muxer.start()
                        muxerStarted = true
                    },
                    isMuxerStarted = { muxerStarted },
                    videoTrackIndex = { videoTrackIndex }
                )

                if (frameIdx % 10 == 0 || frameIdx == totalFrames - 1) {
                    val pct = 0.08f + (frameIdx.toFloat() / totalFrames.toFloat()) * 0.84f
                    onProgress(
                        pct,
                        "Rendering Scene ${activeScene.id}/${scenes.size} (${(pct * 100).toInt()}%)"
                    )
                }
            }

            encoder.signalEndOfInputStream()
            drainEncoder(
                encoder = encoder,
                muxer = muxer,
                bufferInfo = bufferInfo,
                endOfStream = true,
                onFormatReady = { outFormat ->
                    if (!muxerStarted) {
                        videoTrackIndex = muxer.addTrack(outFormat)
                        if (audioFormat != null && sourceAudioTrack >= 0) {
                            audioTrackIndex = muxer.addTrack(audioFormat)
                        }
                        muxer.start()
                        muxerStarted = true
                    }
                },
                isMuxerStarted = { muxerStarted },
                videoTrackIndex = { videoTrackIndex }
            )

            // Copy AAC voiceover samples into MP4
            var audioMuxed = false
            if (muxerStarted && audioTrackIndex >= 0 && sourceAudioTrack >= 0) {
                onProgress(0.94f, "Muxing voiceover audio...")
                val audioBuf = ByteBuffer.allocate(256 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                while (true) {
                    val sampleSize = audioExtractor.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break
                    val ptsUs = audioExtractor.sampleTime
                    if (ptsUs > totalDurationMs * 1000L) break
                    audioInfo.offset = 0
                    audioInfo.size = sampleSize
                    audioInfo.presentationTimeUs = ptsUs
                    audioInfo.flags = audioExtractor.sampleFlags
                    muxer.writeSampleData(audioTrackIndex, audioBuf, audioInfo)
                    audioExtractor.advance()
                }
                audioMuxed = true
            }

            muxer.stop()
            onProgress(0.98f, "Saving video to Gallery...")
            val galleryUri = saveToGallery(context, outFile, title)
            onProgress(1f, "Done!")

            val audioNote = when {
                voiceoverUri == null -> "Rendered silent video (no voiceover imported)."
                audioMuxed -> "Voiceover audio muxed cleanly into MP4."
                else -> "Video exported! Tip: import .m4a/.aac voiceover for direct native audio muxing."
            }

            RenderResult(
                savedUri = galleryUri,
                localFilePath = outFile.absolutePath,
                hasAudioMuxed = audioMuxed,
                note = audioNote
            )
        } finally {
            bitmapsByScene.values.forEach { it.recycle() }
            try {
                audioExtractor.release()
            } catch (_: Throwable) {
            }
            try {
                encoder.stop()
                encoder.release()
            } catch (_: Throwable) {
            }
            try {
                inputSurface.release()
            } catch (_: Throwable) {
            }
            try {
                muxer.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onFormatReady: (MediaFormat) -> Unit,
        isMuxerStarted: () -> Boolean,
        videoTrackIndex: () -> Int
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 0L
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onFormatReady(encoder.outputFormat)
                }
                outIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    if (encodedData != null && bufferInfo.size > 0 && isMuxerStarted()) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(videoTrackIndex(), encodedData, bufferInfo)
                        }
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
    }

    private fun drawVoxFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        scene: SceneBeat,
        sceneIndex: Int,
        totalScenes: Int,
        sticker: Bitmap?,
        theme: VoxTheme,
        paints: VoxPaintCache
    ) {
        val sceneDur = max(1L, scene.endMs - scene.startMs).toFloat()
        val elapsed = (timeMs - scene.startMs).coerceAtLeast(0L).toFloat()
        val progress = (elapsed / sceneDur).coerceIn(0f, 1f)

        // 1. Paper background + editorial grid
        canvas.drawColor(theme.bgHex)
        val gridSpacing = 54f
        var gx = 0f
        while (gx < width) {
            canvas.drawLine(gx, 0f, gx, height.toFloat(), paints.gridPaint)
            gx += gridSpacing
        }
        var gy = 0f
        while (gy < height) {
            canvas.drawLine(0f, gy, width.toFloat(), gy, paints.gridPaint)
            gy += gridSpacing
        }

        // Subtle stop-motion poster step (6 fps) for authentic Vox collage feel
        val posterStep = floor(timeMs / 166.0).toInt()
        val wiggleDeg = sin(posterStep * 2.1).toFloat() * 1.4f

        // 2. Top editorial header bar + scene counter
        val topPad = height * 0.06f
        val barRect = RectF(64f, topPad, width - 64f, topPad + 14f)
        canvas.drawRect(barRect, paints.accentPaint)
        canvas.drawText(
            "SCENE ${sceneIndex + 1} / $totalScenes",
            68f,
            topPad + 58f,
            paints.badgePaint
        )

        // 3. Headline with animated Vox yellow highlighter sweep
        val headlineY = topPad + 148f
        val headlineText = scene.headline.ifBlank { "SCENE ${sceneIndex + 1}" }
        val textWidth = paints.headlinePaint.measureText(headlineText).coerceAtMost(width - 140f)
        val sweep = easeOutCubic((elapsed / 420f).coerceIn(0f, 1f))
        val hlLeft = (width - textWidth) / 2f - 24f
        val hlRight = hlLeft + (textWidth + 48f) * sweep
        canvas.drawRoundRect(
            RectF(hlLeft, headlineY - 68f, hlRight, headlineY + 22f),
            8f,
            8f,
            paints.accentPaint
        )
        canvas.drawText(headlineText, width / 2f, headlineY, paints.headlinePaint)

        // 4. Center sticker cutout with motion preset
        val centerX = width / 2f
        val centerY = height * 0.50f
        if (sticker != null) {
            val targetMax = min(width * 0.78f, height * 0.44f)
            val baseScale = min(targetMax / sticker.width, targetMax / sticker.height)

            var scale = baseScale
            var tx = 0f
            var ty = 0f
            var rot = wiggleDeg

            when (scene.animation) {
                MotionPreset.POP_IN -> {
                    val spring = springOvershoot((elapsed / 520f).coerceIn(0f, 1f))
                    scale = baseScale * (0.25f + 0.75f * spring)
                    rot = -3.5f + wiggleDeg
                }
                MotionPreset.KEN_BURNS -> {
                    scale = baseScale * (0.94f + 0.14f * progress)
                    tx = (progress - 0.5f) * 38f
                }
                MotionPreset.SLIDE_TAPE -> {
                    val slide = easeOutCubic((elapsed / 480f).coerceIn(0f, 1f))
                    ty = (1f - slide) * 260f
                    rot = 2.5f + wiggleDeg
                }
                MotionPreset.TILT_WIGGLE -> {
                    val spring = springOvershoot((elapsed / 450f).coerceIn(0f, 1f))
                    scale = baseScale * (0.6f + 0.4f * spring)
                    rot = sin(posterStep * 1.7).toFloat() * 4.5f
                }
            }

            canvas.save()
            canvas.translate(centerX + tx, centerY + ty)
            canvas.rotate(rot)
            canvas.scale(scale, scale)
            canvas.drawBitmap(
                sticker,
                -sticker.width / 2f,
                -sticker.height / 2f,
                paints.bitmapPaint
            )
            canvas.restore()
        } else {
            // Typography quote card fallback when user skipped image
            val cardW = width * 0.80f
            val cardH = height * 0.24f
            val cardRect = RectF(
                centerX - cardW / 2f,
                centerY - cardH / 2f,
                centerX + cardW / 2f,
                centerY + cardH / 2f
            )
            canvas.save()
            canvas.rotate(wiggleDeg * 0.6f, centerX, centerY)
            canvas.drawRoundRect(
                RectF(cardRect.left + 12f, cardRect.top + 14f, cardRect.right + 12f, cardRect.bottom + 14f),
                18f,
                18f,
                paints.shadowPaint
            )
            canvas.drawRoundRect(cardRect, 18f, 18f, paints.cardFillPaint)
            canvas.drawRoundRect(cardRect, 18f, 18f, paints.cardStrokePaint)
            drawWrappedText(
                canvas = canvas,
                text = scene.line,
                centerX = centerX,
                startY = centerY - 24f,
                maxWidth = cardW - 72f,
                paint = paints.quotePaint,
                lineHeight = 56f
            )
            canvas.restore()
        }

        // 5. Burned-in Vox word-synced captions at bottom
        drawSyncedCaptions(
            canvas = canvas,
            width = width,
            bottomY = height * 0.87f,
            timeMs = timeMs,
            scene = scene,
            paints = paints
        )
    }

    private fun drawSyncedCaptions(
        canvas: Canvas,
        width: Int,
        bottomY: Float,
        timeMs: Long,
        scene: SceneBeat,
        paints: VoxPaintCache
    ) {
        if (scene.words.isEmpty()) return
        val activeIdx = scene.words.indexOfLast { timeMs >= it.startMs }.coerceAtLeast(0)
        val chunkStart = (activeIdx / 5) * 5
        val chunk = scene.words.subList(chunkStart, min(scene.words.size, chunkStart + 5))

        val spaceW = paints.captionPaint.measureText(" ")
        val wordWidths = chunk.map { paints.captionPaint.measureText(it.word) }
        val totalW = wordWidths.sum() + spaceW * max(0, chunk.size - 1)
        val pillRect = RectF(
            (width - totalW) / 2f - 34f,
            bottomY - 58f,
            (width + totalW) / 2f + 34f,
            bottomY + 26f
        )
        canvas.drawRoundRect(pillRect, 16f, 16f, paints.captionBgPaint)

        var x = (width - totalW) / 2f
        chunk.forEachIndexed { idx, cw ->
            val isCurrent = (chunkStart + idx) == activeIdx
            val w = wordWidths[idx]
            if (isCurrent) {
                canvas.drawRoundRect(
                    RectF(x - 10f, bottomY - 46f, x + w + 10f, bottomY + 14f),
                    10f,
                    10f,
                    paints.accentPaint
                )
                canvas.drawText(cw.word, x, bottomY, paints.captionActivePaint)
            } else {
                canvas.drawText(cw.word, x, bottomY, paints.captionPaint)
            }
            x += w + spaceW
        }
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ) {
        val words = text.split(Regex("\s+"))
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        val offsetY = startY - ((lines.size - 1) * lineHeight) / 2f
        lines.take(4).forEachIndexed { i, line ->
            canvas.drawText(line, centerX, offsetY + i * lineHeight, paint)
        }
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun springOvershoot(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        return (1.0 - exp(-6.0 * t) * cos(10.0 * t)).toFloat()
    }

    private fun saveToGallery(context: Context, file: File, title: String): Uri? {
        val safeTitle = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "Smotion" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Smotion")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input ->
                    input.copyTo(out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Throwable) {
            null
        }
    }

    private class VoxPaintCache(theme: VoxTheme) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.paperGridHex
            strokeWidth = 1.5f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentHex
            style = Paint.Style.FILL
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.inkHex
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            alpha = 180
        }
        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme == VoxTheme.EDITORIAL_DARK) Color.BLACK else theme.inkHex
            textSize = 68f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 0, 0, 0)
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 250, 245)
        }
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 24)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 22, 22)
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.captionBgHex
            alpha = 228
        }
        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val captionActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
}
