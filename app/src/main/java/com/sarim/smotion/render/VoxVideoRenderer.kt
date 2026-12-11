package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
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
import com.sarim.smotion.audio.AudioMixerTranscoder
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.ExportQualityProfile
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.min

/** Max picture subjects stacked in one scene (1 hero + 2 extras). Keeps 6 GB phones safe. */
const val MAX_SUBJECT_LAYERS = 3

/**
 * Hardware-accelerated 30/60 fps MP4 renderer with exact synthetic PTS +
 * universal mixed AAC audio (MP3/WAV/M4A voiceover + ducked BGM + auto Vox SFX).
 *
 * v10.39 Auto-Segmented Long-Video Pipeline:
 * Videos longer than 2.5 minutes are automatically split into 2-minute video-only segments
 * with fresh MediaCodec + bitmap caches per part, then losslessly joined via MediaExtractor
 * + MediaMuxer with the single continuous master AAC audio track so voice, BGM, and transitions
 * remain 100% consistent from start to finish.
 */
object VoxVideoRenderer {

    private const val TAG = "VoxVideoRenderer"
    private const val SEGMENT_DURATION_MS = 120_000L
    private const val SEGMENT_THRESHOLD_MS = 150_000L

    data class VideoSegment(
        val index: Int,
        val startFrame: Int,
        val endFrame: Int
    ) {
        val frameCount: Int get() = (endFrame - startFrame).coerceAtLeast(0)
    }

    data class RenderResult(
        val savedUri: Uri?,
        val localFilePath: String,
        val hasAudioMuxed: Boolean,
        val note: String
    )

    fun computeVideoSegments(
        totalDurationMs: Long,
        fps: Int,
        segmentDurationMs: Long = SEGMENT_DURATION_MS,
        thresholdMs: Long = SEGMENT_THRESHOLD_MS
    ): List<VideoSegment> {
        val safeFps = fps.coerceAtLeast(1)
        val totalFrames = ((totalDurationMs * safeFps) / 1000L).toInt().coerceAtLeast(safeFps)
        if (totalDurationMs <= thresholdMs) {
            return listOf(VideoSegment(index = 0, startFrame = 0, endFrame = totalFrames))
        }
        val framesPerSeg = ((segmentDurationMs * safeFps) / 1000L).toInt().coerceAtLeast(safeFps)
        val segments = mutableListOf<VideoSegment>()
        var start = 0
        var idx = 0
        while (start < totalFrames) {
            val end = min(totalFrames, start + framesPerSeg)
            segments += VideoSegment(index = idx++, startFrame = start, endFrame = end)
            start = end
        }
        return segments
    }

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
        val segments = computeVideoSegments(totalDurationMs, renderFps)
        val totalFrames = segments.last().endFrame
        val outFile = File(context.cacheDir, "Smotion_${System.currentTimeMillis()}.mp4")

        onProgress(0.05f, "Mixing consistent master voiceover, BGM & Vox SFX to AAC...")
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
            beatGrid = beatGrid,
            onStatus = { msg -> onProgress(0.08f, msg) }
        )

        if (segments.size == 1) {
            val audioMuxed = renderSegmentInternal(
                context = context,
                outFile = outFile,
                segment = segments.first(),
                totalFrames = totalFrames,
                totalSegments = 1,
                totalDurationMs = totalDurationMs,
                renderW = renderW,
                renderH = renderH,
                renderFps = renderFps,
                renderBitrate = renderBitrate,
                scenes = scenes,
                format = format,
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
                applyTornPaperToVideoGif = applyTornPaperToVideoGif,
                grainIntensity = grainIntensity,
                autoVfxDirectorEnabled = autoVfxDirectorEnabled,
                enableEndScreenOutro = enableEndScreenOutro,
                colorGrade = colorGrade,
                captionStyle = captionStyle,
                captionVerticalPos = captionVerticalPos,
                letterbox235 = letterbox235,
                enableBoardPaperTear = enableBoardPaperTear,
                collageKitEnabled = collageKitEnabled,
                retentionMotion = retentionMotion,
                beatGrid = beatGrid,
                masterAudio = masterAudio,
                onProgress = onProgress
            )
            onProgress(0.98f, "Saving video to Movies/Smotion...")
            val galleryUri = saveToGallery(context, outFile, title)
            onProgress(1f, "Done!")
            val audioNote = buildAudioNote(audioMuxed, bgmUri != null, enableAutoSfx)
            return@withContext RenderResult(galleryUri, outFile.absolutePath, audioMuxed, audioNote)
        }

        SmotionLogStore.i(
            TAG,
            "Auto-segmenting ${totalDurationMs / 1000L}s video into ${segments.size} x 2-min parts ($totalFrames frames @ ${renderFps}fps)"
        )
        val segmentFiles = mutableListOf<File>()
        try {
            for (seg in segments) {
                val segFile = File(context.cacheDir, "smotion_seg_${seg.index}_${System.currentTimeMillis()}.mp4")
                segmentFiles += segFile
                renderSegmentInternal(
                    context = context,
                    outFile = segFile,
                    segment = seg,
                    totalFrames = totalFrames,
                    totalSegments = segments.size,
                    totalDurationMs = totalDurationMs,
                    renderW = renderW,
                    renderH = renderH,
                    renderFps = renderFps,
                    renderBitrate = renderBitrate,
                    scenes = scenes,
                    format = format,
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
                    applyTornPaperToVideoGif = applyTornPaperToVideoGif,
                    grainIntensity = grainIntensity,
                    autoVfxDirectorEnabled = autoVfxDirectorEnabled,
                    enableEndScreenOutro = enableEndScreenOutro,
                    colorGrade = colorGrade,
                    captionStyle = captionStyle,
                    captionVerticalPos = captionVerticalPos,
                    letterbox235 = letterbox235,
                    enableBoardPaperTear = enableBoardPaperTear,
                    collageKitEnabled = collageKitEnabled,
                    retentionMotion = retentionMotion,
                    beatGrid = beatGrid,
                    masterAudio = null,
                    onProgress = onProgress
                )
            }

            onProgress(0.93f, "Joining ${segments.size} segments + master audio losslessly...")
            val audioMuxed = joinSegmentsWithMasterAudio(
                outFile = outFile,
                segments = segments,
                segmentFiles = segmentFiles,
                renderFps = renderFps,
                masterAudio = masterAudio
            )

            onProgress(0.98f, "Saving joined video to Movies/Smotion...")
            val galleryUri = saveToGallery(context, outFile, title)
            onProgress(1f, "Done!")
            val audioNote = buildAudioNote(audioMuxed, bgmUri != null, enableAutoSfx)
            return@withContext RenderResult(
                savedUri = galleryUri,
                localFilePath = outFile.absolutePath,
                hasAudioMuxed = audioMuxed,
                note = "Joined ${segments.size} × 2-min segments losslessly • $audioNote"
            )
        } finally {
            segmentFiles.forEach { runCatching { it.delete() } }
        }
    }

    private fun renderSegmentInternal(
        context: Context,
        outFile: File,
        segment: VideoSegment,
        totalFrames: Int,
        totalSegments: Int,
        totalDurationMs: Long,
        renderW: Int,
        renderH: Int,
        renderFps: Int,
        renderBitrate: Int,
        scenes: List<SceneBeat>,
        format: AspectFormat,
        theme: VoxTheme,
        posterize12Fps: Boolean,
        filmGrainVignette: Boolean,
        channelWatermark: String,
        showChannelWatermark: Boolean,
        customTypeface: Typeface?,
        hostPersona: HostPuppetPersona,
        speechEnvelope: List<Float>,
        envelopeBinMs: Int,
        channelLogoBitmap: Bitmap?,
        showRetentionBar: Boolean,
        enablePaperTearHook: Boolean,
        showSubscribeStamp: Boolean,
        applyTornPaperToVideoGif: Boolean,
        grainIntensity: Float,
        autoVfxDirectorEnabled: Boolean,
        enableEndScreenOutro: Boolean,
        colorGrade: CinemaColorGrade,
        captionStyle: CaptionStylePreset,
        captionVerticalPos: Float,
        letterbox235: Boolean,
        enableBoardPaperTear: Boolean,
        collageKitEnabled: Boolean,
        retentionMotion: Boolean,
        beatGrid: com.sarim.smotion.audio.BeatGrid.Grid?,
        masterAudio: AudioMixerTranscoder.EncodedAacTrack?,
        onProgress: (Float, String) -> Unit
    ): Boolean {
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
        var prevBgBmp: Bitmap? = null

        try {
            for (frameIdx in segment.startFrame until segment.endFrame) {
                val timeMs = (frameIdx * 1000L) / renderFps
                val activeScene = scenes.firstOrNull { timeMs in it.startMs..it.endMs } ?: scenes.last()
                val activeSceneIndex = scenes.indexOf(activeScene)

                if (activeScene.id != loadedSceneId) {
                    val outgoingBg = activeLayers.firstOrNull { it.role == AssetRole.BACKGROUND }?.frameAt(0L)
                    prevBgBmp?.recycle()
                    prevBgBmp = if (outgoingBg != null && !outgoingBg.isRecycled) {
                        runCatching {
                            val sw = (outgoingBg.width / 2).coerceAtLeast(1)
                            val sh = (outgoingBg.height / 2).coerceAtLeast(1)
                            Bitmap.createScaledBitmap(outgoingBg, sw, sh, true)
                        }.getOrNull()
                    } else if (loadedSceneId == -1 && activeSceneIndex > 0) {
                        // Pre-seed outgoing background across segment boundaries so transitions remain seamless
                        loadPrevSceneBgSnapshot(
                            context = context,
                            prevScene = scenes[activeSceneIndex - 1],
                            format = format,
                            applyTornPaperToVideoGif = applyTornPaperToVideoGif,
                            grainIntensity = grainIntensity
                        )
                    } else null

                    activeLayers.forEach { it.recycle() }
                    var subjects = 0
                    activeLayers = activeScene.assets.mapNotNull { req ->
                        val extraLayer = req.role == AssetRole.MAIN_SUBJECT && subjects++ > 0
                        val maxDim = when {
                            req.role == AssetRole.BACKGROUND -> min(format.width, 960)
                            extraLayer && subjects > MAX_SUBJECT_LAYERS -> min(format.width, 420)
                            extraLayer -> min(format.width, 560)
                            else -> min(format.width, 760)
                        }
                        MediaLayerDecoder.loadLayer(
                            context,
                            req,
                            maxDim = maxDim,
                            maxFrames = if (extraLayer) 1 else 24,
                            applyTornPaperToVideoGif = applyTornPaperToVideoGif,
                            grainIntensity = grainIntensity
                        )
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
                        sceneIndex = activeSceneIndex,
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

                if (frameIdx % 10 == 0 || frameIdx == segment.endFrame - 1) {
                    val maxRenderPct = if (totalSegments > 1) 0.77f else 0.78f
                    val pct = 0.14f + (frameIdx.toFloat() / totalFrames.toFloat()) * maxRenderPct
                    val prefix = if (totalSegments > 1) "Part ${segment.index + 1}/$totalSegments • " else ""
                    onProgress(pct, "${prefix}Rendering Scene ${activeScene.id}/${scenes.size} (${(pct * 100).toInt()}%)")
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
            return audioMuxed
        } finally {
            prevBgBmp?.recycle()
            activeLayers.forEach { it.recycle() }
            try { encoder.stop(); encoder.release() } catch (_: Throwable) {}
            try { inputSurface.release() } catch (_: Throwable) {}
            try { muxer.release() } catch (_: Throwable) {}
        }
    }

    private fun loadPrevSceneBgSnapshot(
        context: Context,
        prevScene: SceneBeat,
        format: AspectFormat,
        applyTornPaperToVideoGif: Boolean,
        grainIntensity: Float
    ): Bitmap? {
        val bgReq = prevScene.assets.firstOrNull { it.role == AssetRole.BACKGROUND } ?: return null
        val layer = MediaLayerDecoder.loadLayer(
            context = context,
            req = bgReq,
            maxDim = min(format.width, 640),
            maxFrames = 1,
            applyTornPaperToVideoGif = applyTornPaperToVideoGif,
            grainIntensity = grainIntensity
        ) ?: return null
        return try {
            val bmp = layer.frameAt(0L)
            if (bmp != null && !bmp.isRecycled) {
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width / 2).coerceAtLeast(1),
                    (bmp.height / 2).coerceAtLeast(1),
                    true
                )
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            layer.recycle()
        }
    }

    private fun joinSegmentsWithMasterAudio(
        outFile: File,
        segments: List<VideoSegment>,
        segmentFiles: List<File>,
        renderFps: Int,
        masterAudio: AudioMixerTranscoder.EncodedAacTrack?
    ): Boolean {
        val firstExt = MediaExtractor()
        val videoFormat: MediaFormat
        try {
            firstExt.setDataSource(segmentFiles.first().absolutePath)
            val vTrack = (0 until firstExt.trackCount).firstOrNull {
                firstExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: error("Segment 0 missing video track.")
            videoFormat = firstExt.getTrackFormat(vTrack)
        } finally {
            runCatching { firstExt.release() }
        }

        val finalMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val finalVideoTrack = finalMuxer.addTrack(videoFormat)
        val finalAudioTrack = if (masterAudio != null) finalMuxer.addTrack(masterAudio.format) else -1
        finalMuxer.start()

        val maxInputSize = if (videoFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            videoFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
        } else {
            0
        }
        val packetBuf = ByteBuffer.allocateDirect(maxOf(2 * 1024 * 1024, maxInputSize))
        val info = MediaCodec.BufferInfo()
        var lastVideoPtsUs = -1L

        try {
            for (i in segments.indices) {
                val seg = segments[i]
                val segFile = segmentFiles[i]
                val segOffsetUs = (seg.startFrame.toLong() * 1_000_000L) / renderFps
                val ext = MediaExtractor()
                try {
                    ext.setDataSource(segFile.absolutePath)
                    val vTrack = (0 until ext.trackCount).firstOrNull {
                        ext.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                    } ?: continue
                    ext.selectTrack(vTrack)
                    while (true) {
                        packetBuf.clear()
                        val size = ext.readSampleData(packetBuf, 0)
                        if (size < 0) break
                        val flags = if ((ext.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        val rawPtsUs = segOffsetUs + ext.sampleTime.coerceAtLeast(0L)
                        val safePtsUs = if (lastVideoPtsUs >= 0L && rawPtsUs <= lastVideoPtsUs) {
                            lastVideoPtsUs + 1L
                        } else {
                            rawPtsUs
                        }
                        lastVideoPtsUs = safePtsUs
                        info.set(0, size, safePtsUs, flags)
                        finalMuxer.writeSampleData(finalVideoTrack, packetBuf, info)
                        ext.advance()
                    }
                } finally {
                    runCatching { ext.release() }
                }
            }

            var audioMuxed = false
            if (finalAudioTrack >= 0 && masterAudio != null) {
                val aInfo = MediaCodec.BufferInfo()
                for (sample in masterAudio.samples) {
                    aInfo.offset = 0
                    aInfo.size = sample.data.size
                    aInfo.presentationTimeUs = sample.presentationTimeUs
                    aInfo.flags = sample.flags
                    finalMuxer.writeSampleData(finalAudioTrack, ByteBuffer.wrap(sample.data), aInfo)
                }
                audioMuxed = true
            }
            finalMuxer.stop()
            return audioMuxed
        } finally {
            runCatching { finalMuxer.release() }
        }
    }

    private fun buildAudioNote(audioMuxed: Boolean, hasBgm: Boolean, enableAutoSfx: Boolean): String {
        return when {
            audioMuxed && hasBgm && enableAutoSfx -> "Muxed voiceover + ducked BGM + Vox SFX cleanly!"
            audioMuxed && enableAutoSfx -> "Muxed voiceover + Vox SFX cleanly into MP4!"
            audioMuxed -> "Muxed master AAC audio cleanly into MP4!"
            else -> "Exported silent video."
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
