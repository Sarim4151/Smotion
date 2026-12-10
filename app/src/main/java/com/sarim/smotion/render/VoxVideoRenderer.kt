package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.sarim.smotion.audio.AudioMixerTranscoder
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.ExportQualityProfile
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.min

/** Max picture subjects stacked in one scene (1 hero + 2 extras). Keeps 6 GB phones safe. */
const val MAX_SUBJECT_LAYERS = 3

/**
 * Hardware-accelerated 30 fps MP4 renderer with exact synthetic PTS +
 * universal mixed AAC audio (MP3/WAV/M4A voiceover + ducked BGM + auto Vox SFX).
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
        bgmUri: Uri?,
        enableAutoSfx: Boolean,
        voiceEnhancerEnabled: Boolean = true,
        posterize12Fps: Boolean = true,
        filmGrainVignette: Boolean = true,
        channelWatermark: String = "WHAT, IF AND WHY?",
        showChannelWatermark: Boolean = true,
        customTypeface: Typeface? = null,
        hostPersona: HostPuppetPersona = HostPuppetPersona.NONE,
        speechEnvelope: List<Float> = emptyList(),
        envelopeBinMs: Int = 100,
        channelLogoBitmap: Bitmap? = null,
        showRetentionBar: Boolean = true,
        enablePaperTearHook: Boolean = true,
        showSubscribeStamp: Boolean = true,
        applyTornPaperToVideoGif: Boolean = true,
        grainIntensity: Float = 0.55f,
        autoVfxDirectorEnabled: Boolean = true,
        enableEndScreenOutro: Boolean = false,
        colorGrade: CinemaColorGrade = CinemaColorGrade.ORIGINAL,
        captionStyle: CaptionStylePreset = CaptionStylePreset.VOX_CLASSIC_BAR,
        captionVerticalPos: Float = 0.0f,
        letterbox235: Boolean = false,
        exportProfile: ExportQualityProfile = ExportQualityProfile.YOUTUBE_STANDARD_1080P,
        voiceGain: Float = 1.0f,
        bgmGain: Float = 1.0f,
        sfxGain: Float = 1.0f,
        enableBoardPaperTear: Boolean = true,
        collageKitEnabled: Boolean = true,
        retentionMotion: Boolean = true,
        beatGrid: com.sarim.smotion.audio.BeatGrid.Grid? = null,
        smartPaperFoleyEnabled: Boolean = true,
        onProgress: (Float, String) -> Unit
    ): RenderResult = withContext(Dispatchers.Default) {
        require(scenes.isNotEmpty()) { "At least one scene is required." }

        val renderFps = exportProfile.fps
        val renderBitrate = exportProfile.bitrate
        val renderW = if (exportProfile.is720p) (format.width * 2 / 3) else format.width
        val renderH = if (exportProfile.is720p) (format.height * 2 / 3) else format.height

        val voiceDurMs = voiceoverUri?.let { com.sarim.smotion.audio.VoiceoverAligner.readAudioDurationMs(context, it) } ?: 0L
        val totalDurationMs = maxOf(scenes.maxOf { it.endMs }, voiceDurMs).coerceAtLeast(1000L)
        val totalFrames = ((totalDurationMs * renderFps) / 1000L).toInt().coerceAtLeast(renderFps)
        val outFile = File(context.cacheDir, "Smotion_${System.currentTimeMillis()}.mp4")

        onProgress(0.05f, "Mixing voiceover, BGM & Vox SFX to AAC...")
        val masterAudio = AudioMixerTranscoder.buildMasterAacTrack(
            context = context,
            totalDurationMs = totalDurationMs,
            voiceoverUri = voiceoverUri,
            bgmUri = bgmUri,
            enableAutoSfx = enableAutoSfx,
            scenes = scenes,
            voiceEnhancerEnabled = voiceEnhancerEnabled,
            voiceGain = voiceGain,
            bgmGainMultiplier = bgmGain,
            sfxGainMultiplier = sfxGain,
            smartPaperFoleyEnabled = smartPaperFoleyEnabled,
            retentionMotion = retentionMotion,
            collageKitEnabled = collageKitEnabled,
            beatGrid = beatGrid
        )

        val videoFormat = MediaFormat.createVideoFormat(
            MediaFormat.MIMETYPE_VIDEO_AVC,
            renderW,
            renderH
        ).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, renderBitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, renderFps)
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

        val bufferInfo = MediaCodec.BufferInfo()
        val painter = VoxFramePainter(
            theme = theme,
            posterize12Fps = posterize12Fps,
            filmGrainVignette = filmGrainVignette,
            channelWatermark = channelWatermark,
            showChannelWatermark = showChannelWatermark,
            customTypeface = customTypeface,
            hostPersona = hostPersona,
            speechEnvelope = speechEnvelope,
            envelopeBinMs = envelopeBinMs,
            channelLogoBitmap = channelLogoBitmap,
            showRetentionBar = showRetentionBar,
            enablePaperTearHook = enablePaperTearHook,
            showSubscribeStamp = showSubscribeStamp,
            totalVideoDurationMs = totalDurationMs,
            autoVfxDirectorEnabled = autoVfxDirectorEnabled,
            enableEndScreenOutro = enableEndScreenOutro,
            colorGrade = colorGrade,
            captionStyle = captionStyle,
            captionVerticalPos = captionVerticalPos,
            letterbox235 = letterbox235,
            enableBoardPaperTear = enableBoardPaperTear,
            collageKitEnabled = collageKitEnabled,
            retentionMotion = retentionMotion,
            beatGrid = beatGrid
        )
        var loadedSceneId = -1
        var activeLayers: List<DecodedMediaLayer> = emptyList()
        var prevBgBmp: android.graphics.Bitmap? = null

        try {
            for (frameIdx in 0 until totalFrames) {
                val timeMs = (frameIdx * 1000L) / renderFps
                val activeScene = scenes.firstOrNull { timeMs in it.startMs..it.endMs } ?: scenes.last()

                if (activeScene.id != loadedSceneId) {
                    // Preserve a lightweight snapshot of the outgoing background for smooth 320ms desk cross-dissolve
                    val outgoingBg = activeLayers.firstOrNull { it.role == AssetRole.BACKGROUND }?.frameAt(0L)
                    prevBgBmp?.recycle()
                    prevBgBmp = if (outgoingBg != null && !outgoingBg.isRecycled) {
                        runCatching {
                            val sw = (outgoingBg.width / 2).coerceAtLeast(1)
                            val sh = (outgoingBg.height / 2).coerceAtLeast(1)
                            android.graphics.Bitmap.createScaledBitmap(outgoingBg, sw, sh, true)
                        }.getOrNull()
                    } else null
                    activeLayers.forEach { it.recycle() }
                    var subjects = 0
                    activeLayers = activeScene.assets.mapNotNull { req ->
                        // 6 GB guard: only the first subject may animate; extra stacked layers are small stills.
                        val extraLayer = req.role == AssetRole.MAIN_SUBJECT && subjects++ > 0
                        if (extraLayer && subjects > MAX_SUBJECT_LAYERS) return@mapNotNull null
                        val maxDim = when {
                            req.role == AssetRole.BACKGROUND -> min(format.width, 960)
                            extraLayer -> min(format.width, 560)
                            else -> min(format.width, 760)
                        }
                        MediaLayerDecoder.loadLayer(context, req, maxDim = maxDim, maxFrames = if (extraLayer) 1 else 24, applyTornPaperToVideoGif = applyTornPaperToVideoGif, grainIntensity = grainIntensity)
                    }
                    loadedSceneId = activeScene.id
                }

                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    painter.drawFrame(
                        canvas = canvas,
                        width = renderW,
                        height = renderH,
                        timeMs = timeMs,
                        scene = activeScene,
                        sceneIndex = scenes.indexOf(activeScene),
                        totalScenes = scenes.size,
                        layers = activeLayers,
                        prevBackgroundBmp = prevBgBmp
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
                        if (masterAudio != null) {
                            audioTrackIndex = muxer.addTrack(masterAudio.format)
                        }
                        muxer.start()
                        muxerStarted = true
                    },
                    isMuxerStarted = { muxerStarted },
                    videoTrackIndex = { videoTrackIndex },
                    nextPtsUs = { (encodedFrameCount++ * 1_000_000L) / renderFps }
                )

                if (frameIdx % 10 == 0 || frameIdx == totalFrames - 1) {
                    val pct = 0.14f + (frameIdx.toFloat() / totalFrames.toFloat()) * 0.78f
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
                        if (masterAudio != null) {
                            audioTrackIndex = muxer.addTrack(masterAudio.format)
                        }
                        muxer.start()
                        muxerStarted = true
                    }
                },
                isMuxerStarted = { muxerStarted },
                videoTrackIndex = { videoTrackIndex },
                nextPtsUs = { (encodedFrameCount++ * 1_000_000L) / renderFps }
            )

            var audioMuxed = false
            if (muxerStarted && audioTrackIndex >= 0 && masterAudio != null) {
                onProgress(0.95f, "Muxing master AAC audio...")
                val aInfo = MediaCodec.BufferInfo()
                for (sample in masterAudio.samples) {
                    aInfo.offset = 0
                    aInfo.size = sample.data.size
                    aInfo.presentationTimeUs = sample.presentationTimeUs
                    aInfo.flags = sample.flags
                    muxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(sample.data), aInfo)
                }
                audioMuxed = true
            }

            muxer.stop()
            onProgress(0.98f, "Saving video to Movies/Smotion...")
            val galleryUri = saveToGallery(context, outFile, title)
            onProgress(1f, "Done!")

            val audioNote = when {
                audioMuxed && bgmUri != null && enableAutoSfx -> "Muxed voiceover + ducked BGM + Vox SFX cleanly!"
                audioMuxed && enableAutoSfx -> "Muxed voiceover + Vox SFX cleanly into MP4!"
                audioMuxed -> "Muxed master AAC audio cleanly into MP4!"
                else -> "Exported silent video."
            }

            RenderResult(galleryUri, outFile.absolutePath, audioMuxed, audioNote)
        } finally {
            prevBgBmp?.recycle()
            activeLayers.forEach { it.recycle() }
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
