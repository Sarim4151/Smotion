package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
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
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Memory-safe hardware MP4 renderer (loads one scene's media layers at a time so
 * 6 GB RAM devices like CMF Phone 1 never hit OOM even with GIFs and video clips).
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
        require(scenes.isNotEmpty()) { "At least one scene is required." }

        val totalDurationMs = scenes.maxOf { it.endMs }.coerceAtLeast(1000L)
        val totalFrames = ((totalDurationMs * FPS) / 1000L).toInt().coerceAtLeast(FPS)
        val outFile = File(context.cacheDir, "Smotion_${System.currentTimeMillis()}.mp4")

        val videoFormat = MediaFormat.createVideoFormat(
            MediaFormat.MIMETYPE_VIDEO_AVC,
            format.width,
            format.height
        ).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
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
        var encodedFrameCount = 0L

        val audioExtractor = MediaExtractor()
        var sourceAudioTrack = -1
        var audioFormat: MediaFormat? = null
        if (voiceoverUri != null) {
            try {
                audioExtractor.setDataSource(context, voiceoverUri, null)
                for (i in 0 until audioExtractor.trackCount) {
                    val tf = audioExtractor.getTrackFormat(i)
                    if (tf.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC) {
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
        val painter = VoxFramePainter(theme)
        var loadedSceneId = -1
        var activeLayers: List<DecodedMediaLayer> = emptyList()

        try {
            for (frameIdx in 0 until totalFrames) {
                val timeMs = (frameIdx * 1000L) / FPS
                val activeScene = scenes.firstOrNull { timeMs in it.startMs..it.endMs } ?: scenes.last()

                // Stream scene assets one scene at a time for low RAM usage on 6 GB phones
                if (activeScene.id != loadedSceneId) {
                    activeLayers.forEach { it.recycle() }
                    activeLayers = activeScene.assets.mapNotNull { req ->
                        val maxDim = if (req.role == AssetRole.BACKGROUND) {
                            min(format.width, 960)
                        } else {
                            min(format.width, 760)
                        }
                        MediaLayerDecoder.loadLayer(context, req, maxDim = maxDim, maxFrames = 24)
                    }
                    loadedSceneId = activeScene.id
                }

                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    painter.drawFrame(
                        canvas = canvas,
                        width = format.width,
                        height = format.height,
                        timeMs = timeMs,
                        scene = activeScene,
                        sceneIndex = scenes.indexOf(activeScene),
                        totalScenes = scenes.size,
                        layers = activeLayers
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
                    videoTrackIndex = { videoTrackIndex },
                    nextPtsUs = { (encodedFrameCount++ * 1_000_000L) / FPS }
                )

                if (frameIdx % 10 == 0 || frameIdx == totalFrames - 1) {
                    val pct = 0.05f + (frameIdx.toFloat() / totalFrames.toFloat()) * 0.87f
                    onProgress(pct, "Rendering Scene ${activeScene.id}/${scenes.size} (${(pct * 100).toInt()}%)")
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
                videoTrackIndex = { videoTrackIndex },
                nextPtsUs = { (encodedFrameCount++ * 1_000_000L) / FPS }
            )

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
            onProgress(0.98f, "Saving video to Movies/Smotion...")
            val galleryUri = saveToGallery(context, outFile, title)
            onProgress(1f, "Done!")

            val audioNote = when {
                voiceoverUri == null -> "Rendered silent video (no voiceover imported)."
                audioMuxed -> "Voiceover audio muxed cleanly into MP4."
                else -> "Video exported! Tip: import .m4a/.aac voiceover for direct native audio muxing."
            }

            RenderResult(galleryUri, outFile.absolutePath, audioMuxed, audioNote)
        } finally {
            activeLayers.forEach { it.recycle() }
            try { audioExtractor.release() } catch (_: Throwable) {}
            try { encoder.stop(); encoder.release() } catch (_: Throwable) {}
            try { inputSurface.release() } catch (_: Throwable) {}
            try { muxer.release() } catch (_: Throwable) {}
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onFormatReady: (MediaFormat) -> Unit,
        isMuxerStarted: () -> Boolean,
        videoTrackIndex: () -> Int,
        nextPtsUs: () -> Long
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 0L
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> onFormatReady(encoder.outputFormat)
                outIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    if (encodedData != null && bufferInfo.size > 0 && isMuxerStarted()) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            bufferInfo.presentationTimeUs = nextPtsUs()
                            muxer.writeSampleData(videoTrackIndex(), encodedData, bufferInfo)
                        }
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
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
                FileInputStream(file).use { input -> input.copyTo(out) }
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
}
