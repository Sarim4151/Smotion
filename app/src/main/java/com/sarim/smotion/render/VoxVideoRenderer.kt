package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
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

    data class ShortsClipSlice(
        val scenes: List<SceneBeat>,
        val audioOffsetMs: Long,
        val durationMs: Long
    )

    /**
     * v10.45 1-Tap YouTube Shorts Clipper helper:
     * Slices scenes[startIdx..endIdx] to begin at 0 ms and returns the matching
     * voiceover audio offset so vertical 9:16 highlight Shorts stay 100% in sync.
     */
    /**
     * v10.55 Exact-Duration PTS Normalizer (JVM unit-testable):
     * Maps sample index 0 until totalSamples uniformly across expectedDurationUs starting at segOffsetUs,
     * guaranteeing scenes NEVER play too fast or desync from voiceover audio even if an OEM hardware
     * encoder drops or coalesces Surface frames.
     */
    fun computeNormalizedSegmentPtsUs(
        sampleIndex: Int,
        totalSamples: Int,
        expectedDurationUs: Long,
        segOffsetUs: Long
    ): Long {
        if (totalSamples <= 1 || expectedDurationUs <= 0L) return segOffsetUs
        val clampedIdx = sampleIndex.coerceIn(0, totalSamples - 1).toLong()
        val relUs = (clampedIdx * expectedDurationUs) / totalSamples.toLong()
        return segOffsetUs + relUs
    }

    fun sliceScenesForShort(
        scenes: List<SceneBeat>,
        startIdx: Int,
        endIdx: Int
    ): ShortsClipSlice {
        require(scenes.isNotEmpty()) { "At least one scene is required." }
        val s = startIdx.coerceIn(0, scenes.lastIndex)
        val e = endIdx.coerceIn(s, scenes.lastIndex)
        val baseMs = scenes[s].startMs.coerceAtLeast(0L)
        var cursorMs = 0L
        val sliced = (s..e).mapIndexed { idx, srcIdx ->
            val sc = scenes[srcIdx]
            val dur = (sc.endMs - sc.startMs).coerceAtLeast(500L)
            val newStart = (sc.startMs - baseMs).coerceAtLeast(cursorMs)
            val newEnd = (newStart + dur).coerceAtLeast(newStart + 500L)
            val shiftedWords = sc.words.map { w ->
                val ws = (w.startMs - baseMs).coerceIn(newStart, newEnd)
                val we = (w.endMs - baseMs).coerceIn(ws + 40L, newEnd)
                w.copy(startMs = ws, endMs = we)
            }
            cursorMs = newEnd
            sc.copy(
                id = idx + 1,
                startMs = newStart,
                endMs = newEnd,
                words = shiftedWords
            )
        }
        return ShortsClipSlice(
            scenes = sliced,
            audioOffsetMs = baseMs,
            durationMs = sliced.lastOrNull()?.endMs ?: 1000L
        )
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
        customIntroMusicUri: Uri? = null,
        introAudioEnvelope: FloatArray? = null,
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
        voiceoverOffsetMs: Long = 0L,
        customIntroVideoUri: Uri? = null,
        customOutroVideoUri: Uri? = null,
        motionEnergyScale: Float = 1.0f,
        activeProjectId: String = "",
        useMedia3GpuPipeline: Boolean = true,
        activeProjectId: String = "",
        onProgress: (Float, String) -> Unit
    ): RenderResult = withContext(Dispatchers.Default) {
        require(scenes.isNotEmpty()) { "At least one scene is required." }

        val renderFps = exportProfile.fps
        val renderBitrate = exportProfile.bitrate
        val renderW = if (exportProfile.is720p) (format.width * 2 / 3) else format.width
        val renderH = if (exportProfile.is720p) (format.height * 2 / 3) else format.height

        val voiceDurMs = if (voiceoverOffsetMs > 0L) 0L else (voiceoverUri?.let { com.sarim.smotion.audio.VoiceoverAligner.readAudioDurationMs(context, it) } ?: 0L)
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
            voiceoverOffsetMs = voiceoverOffsetMs,
            customIntroMusicUri = customIntroMusicUri,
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
                motionEnergyScale = motionEnergyScale,
                activeProjectId = activeProjectId,
                masterAudio = masterAudio,
                onProgress = onProgress
            )
            val (finalFile, stitchNote) = maybeStitchIntroOutro(
                context = context,
                mainDocFile = outFile,
                customIntroVideoUri = customIntroVideoUri,
                customOutroVideoUri = customOutroVideoUri,
                renderW = renderW,
                renderH = renderH,
                renderFps = renderFps,
                renderBitrate = renderBitrate,
                onProgress = onProgress
            )
            var deliverableFile = finalFile
            var gpuNote = ""
            if (useMedia3GpuPipeline) {
                onProgress(0.95f, "⚡ Running Media3 GPU H.264/AAC polish...")
                val gpuOutFile = File(context.cacheDir, "Smotion_gpu_${System.currentTimeMillis()}.mp4")
                val gpuRes = Media3GpuExportPipeline.optimizeVideoWithMedia3Gpu(
                    context = context,
                    inputFile = finalFile,
                    outputFile = gpuOutFile,
                    applyEditorialContrastPolish = true,
                    hasAudio = audioMuxed,
                    onProgress = { pct -> onProgress(0.95f + pct * 0.03f, "⚡ Media3 GPU pass ${(pct * 100).toInt()}%...") }
                )
                if (gpuRes.success) {
                    deliverableFile = gpuRes.outputFile
                    gpuNote = gpuRes.note
                    if (finalFile.absolutePath != gpuOutFile.absolutePath) {
                        runCatching { finalFile.delete() }
                    }
                } else {
                    runCatching { if (gpuOutFile.exists()) gpuOutFile.delete() }
                }
            }
            onProgress(0.98f, "Saving video to Movies/Smotion...")
            val galleryUri = saveToGallery(context, deliverableFile, title)
            onProgress(1f, "Done!")
            val audioNote = buildAudioNote(audioMuxed, bgmUri != null, enableAutoSfx)
            val fullNote = listOf(stitchNote, gpuNote, audioNote).filter { it.isNotBlank() }.joinToString(" • ")
            return@withContext RenderResult(galleryUri, deliverableFile.absolutePath, audioMuxed, fullNote)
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
                    activeProjectId = activeProjectId,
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

            val (finalFile, stitchNote) = maybeStitchIntroOutro(
                context = context,
                mainDocFile = outFile,
                customIntroVideoUri = customIntroVideoUri,
                customOutroVideoUri = customOutroVideoUri,
                renderW = renderW,
                renderH = renderH,
                renderFps = renderFps,
                renderBitrate = renderBitrate,
                onProgress = onProgress
            )
            var deliverableFile = finalFile
            var gpuNote = ""
            if (useMedia3GpuPipeline) {
                onProgress(0.95f, "⚡ Running Media3 GPU H.264/AAC polish...")
                val gpuOutFile = File(context.cacheDir, "Smotion_gpu_${System.currentTimeMillis()}.mp4")
                val gpuRes = Media3GpuExportPipeline.optimizeVideoWithMedia3Gpu(
                    context = context,
                    inputFile = finalFile,
                    outputFile = gpuOutFile,
                    applyEditorialContrastPolish = true,
                    hasAudio = audioMuxed,
                    onProgress = { pct -> onProgress(0.95f + pct * 0.03f, "⚡ Media3 GPU pass ${(pct * 100).toInt()}%...") }
                )
                if (gpuRes.success) {
                    deliverableFile = gpuRes.outputFile
                    gpuNote = gpuRes.note
                    if (finalFile.absolutePath != gpuOutFile.absolutePath) {
                        runCatching { finalFile.delete() }
                    }
                } else {
                    runCatching { if (gpuOutFile.exists()) gpuOutFile.delete() }
                }
            }
            onProgress(0.98f, "Saving joined video to Movies/Smotion...")
            val galleryUri = saveToGallery(context, deliverableFile, title)
            onProgress(1f, "Done!")
            val audioNote = buildAudioNote(audioMuxed, bgmUri != null, enableAutoSfx)
            val fullNote = listOf(
                stitchNote,
                "Joined ${segments.size} × 2-min segments losslessly",
                gpuNote,
                audioNote
            ).filter { it.isNotBlank() }.joinToString(" • ")
            return@withContext RenderResult(
                savedUri = galleryUri,
                localFilePath = deliverableFile.absolutePath,
                hasAudioMuxed = audioMuxed,
                note = fullNote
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
        motionEnergyScale: Float = 1.0f,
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            }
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
        var submittedFrameCount = 0L

        val bufferInfo = MediaCodec.BufferInfo()
        val targetHostPx = (format.height * 0.36f).toInt().coerceIn(256, 760)
        val dualHost1Bmp = runCatching {
            val f = StorybookBanterShortsEngine.resolveHostPngFile(context.filesDir, activeProjectId, 1, isTalk = false)
            if (f != null) StorybookBanterShortsEngine.scaleHostBitmapIfNeeded(
                android.graphics.BitmapFactory.decodeFile(f.absolutePath), targetHostPx
            ) else null
        }.getOrNull()
        val dualHost2Bmp = runCatching {
            val f = StorybookBanterShortsEngine.resolveHostPngFile(context.filesDir, activeProjectId, 2, isTalk = false)
            if (f != null) StorybookBanterShortsEngine.scaleHostBitmapIfNeeded(
                android.graphics.BitmapFactory.decodeFile(f.absolutePath), targetHostPx
            ) else null
        }.getOrNull()
        val dualHost1TalkBmp = runCatching {
            val f = StorybookBanterShortsEngine.resolveHostPngFile(context.filesDir, activeProjectId, 1, isTalk = true)
            if (f != null) StorybookBanterShortsEngine.scaleHostBitmapIfNeeded(
                android.graphics.BitmapFactory.decodeFile(f.absolutePath), targetHostPx
            ) else null
        }.getOrNull()
        val dualHost2TalkBmp = runCatching {
            val f = StorybookBanterShortsEngine.resolveHostPngFile(context.filesDir, activeProjectId, 2, isTalk = true)
            if (f != null) StorybookBanterShortsEngine.scaleHostBitmapIfNeeded(
                android.graphics.BitmapFactory.decodeFile(f.absolutePath), targetHostPx
            ) else null
        }.getOrNull()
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
            beatGrid = beatGrid,
            motionEnergyScale = motionEnergyScale,
            host1Bitmap = dualHost1Bmp,
            host2Bitmap = dualHost2Bmp,
            host1TalkBitmap = dualHost1TalkBmp,
            host2TalkBitmap = dualHost2TalkBmp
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
                    submittedFrameCount++
                }

                // v10.55 Surface Back-Pressure: keep <= 3 frames in flight so MediaTek/OEM Surface BufferQueue
                // never overwrites or drops frames during fast render loops (prevents sped-up scenes / A/V desync).
                var backPressureTries = 0
                do {
                    val waitUs = if ((submittedFrameCount - encodedFrameCount) > 3L) 10_000L else 0L
                    drainEncoder(
                        encoder = encoder,
                        muxer = muxer,
                        bufferInfo = bufferInfo,
                        endOfStream = false,
                        dequeueTimeoutUs = waitUs,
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
                    backPressureTries++
                } while ((submittedFrameCount - encodedFrameCount) > 3L && backPressureTries < 12)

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
            runCatching { if (dualHost1Bmp != null && !dualHost1Bmp.isRecycled) dualHost1Bmp.recycle() }
            runCatching { if (dualHost2Bmp != null && !dualHost2Bmp.isRecycled) dualHost2Bmp.recycle() }
            runCatching { if (dualHost1TalkBmp != null && !dualHost1TalkBmp.isRecycled) dualHost1TalkBmp.recycle() }
            runCatching { if (dualHost2TalkBmp != null && !dualHost2TalkBmp.isRecycled) dualHost2TalkBmp.recycle() }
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
                val expectedFrames = (seg.endFrame - seg.startFrame).coerceAtLeast(1)
                val expectedDurationUs = (expectedFrames.toLong() * 1_000_000L) / renderFps
                val segOffsetUs = (seg.startFrame.toLong() * 1_000_000L) / renderFps

                // Fast pass: count actual encoded video frames in this segment to detect any OEM dropped frames
                var segSampleCount = 0
                val countExt = MediaExtractor()
                try {
                    countExt.setDataSource(segFile.absolutePath)
                    val vt = (0 until countExt.trackCount).firstOrNull {
                        countExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                    }
                    if (vt != null) {
                        countExt.selectTrack(vt)
                        while (countExt.sampleTime >= 0L) {
                            segSampleCount++
                            if (!countExt.advance()) break
                        }
                    }
                } finally {
                    runCatching { countExt.release() }
                }
                val needsPtsNormalization = segSampleCount > 1 && kotlin.math.abs(segSampleCount - expectedFrames) > 1

                val ext = MediaExtractor()
                try {
                    ext.setDataSource(segFile.absolutePath)
                    val vTrack = (0 until ext.trackCount).firstOrNull {
                        ext.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                    } ?: continue
                    ext.selectTrack(vTrack)
                    var sampleIdx = 0
                    while (true) {
                        packetBuf.clear()
                        val size = ext.readSampleData(packetBuf, 0)
                        if (size < 0) break
                        val flags = if ((ext.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        val rawPtsUs = if (needsPtsNormalization) {
                            computeNormalizedSegmentPtsUs(sampleIdx, segSampleCount, expectedDurationUs, segOffsetUs)
                        } else {
                            segOffsetUs + ext.sampleTime.coerceAtLeast(0L)
                        }
                        sampleIdx++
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

    private fun maybeStitchIntroOutro(
        context: Context,
        mainDocFile: File,
        customIntroVideoUri: Uri?,
        customOutroVideoUri: Uri?,
        renderW: Int,
        renderH: Int,
        renderFps: Int,
        renderBitrate: Int,
        onProgress: (Float, String) -> Unit
    ): Pair<File, String> {
        if (customIntroVideoUri == null && customOutroVideoUri == null) {
            return mainDocFile to ""
        }
        val clips = mutableListOf<File>()
        val tempFiles = mutableListOf<File>()
        val tags = mutableListOf<String>()
        try {
            if (customIntroVideoUri != null) {
                onProgress(0.94f, "Transcoding custom Intro MP4 to match project format...")
                val introFile = File(context.cacheDir, "smotion_intro_${System.currentTimeMillis()}.mp4")
                if (transcodeExternalClipToSegment(context, customIntroVideoUri, introFile, renderW, renderH, renderFps, renderBitrate)) {
                    clips += introFile
                    tempFiles += introFile
                    tags += "Intro"
                }
            }
            clips += mainDocFile
            if (customOutroVideoUri != null) {
                onProgress(0.96f, "Transcoding custom Outro MP4 to match project format...")
                val outroFile = File(context.cacheDir, "smotion_outro_${System.currentTimeMillis()}.mp4")
                if (transcodeExternalClipToSegment(context, customOutroVideoUri, outroFile, renderW, renderH, renderFps, renderBitrate)) {
                    clips += outroFile
                    tempFiles += outroFile
                    tags += "Outro"
                }
            }
            if (clips.size <= 1) return mainDocFile to ""
            onProgress(0.97f, "Stitching ${tags.joinToString(" + ")} seamlessly...")
            val stitchedFile = File(context.cacheDir, "Smotion_stitched_${System.currentTimeMillis()}.mp4")
            joinMp4ClipsWithAudio(clips, stitchedFile, renderFps)
            runCatching { mainDocFile.delete() }
            return stitchedFile to "Stitched custom ${tags.joinToString(" & ")}"
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "Intro/Outro stitch failed, falling back to main documentary", t)
            return mainDocFile to ""
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    private fun transcodeExternalClipToSegment(
        context: Context,
        clipUri: Uri,
        outFile: File,
        renderW: Int,
        renderH: Int,
        renderFps: Int,
        renderBitrate: Int,
        maxDurationMs: Long = 15_000L
    ): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, clipUri)
            val rawDurMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val clipDurMs = rawDurMs.coerceIn(500L, maxDurationMs)
            val totalFrames = ((clipDurMs * renderFps) / 1000L).toInt().coerceAtLeast(1)

            val totalSamples = ((clipDurMs * AudioMixerTranscoder.SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1024)
            val decodedAudio = AudioMixerTranscoder.decodeAudioToMono44100(context, clipUri, totalSamples)
            val audioPcm = if (decodedAudio != null && decodedAudio.isNotEmpty()) {
                FloatArray(totalSamples) { i -> if (i < decodedAudio.size) decodedAudio[i] else 0f }
            } else {
                FloatArray(totalSamples)
            }
            val clipAac = AudioMixerTranscoder.encodeFloatPcmToAac(audioPcm)

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, renderW, renderH).apply {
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
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            var lastBmp: Bitmap? = null
            // Sample source frames at ~15 fps (step=2 for 30fps, step=4 for 60fps) for fast mobile transcode
            val sampleStep = (renderFps / 15).coerceAtLeast(1)

            try {
                for (f in 0 until totalFrames) {
                    if (f % sampleStep == 0 || lastBmp == null) {
                        val timeUs = (f.toLong() * 1_000_000L) / renderFps
                        val fresh = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        if (fresh != null) {
                            lastBmp?.recycle()
                            lastBmp = fresh
                        }
                    }
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        canvas.drawColor(Color.BLACK)
                        val bmp = lastBmp
                        if (bmp != null && !bmp.isRecycled) {
                            val srcAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            val dstAspect = renderW.toFloat() / renderH.coerceAtLeast(1).toFloat()
                            val dstRect = if (srcAspect > dstAspect) {
                                val scaledW = (renderH * srcAspect).toInt()
                                val dx = (renderW - scaledW) / 2
                                Rect(dx, 0, dx + scaledW, renderH)
                            } else {
                                val scaledH = (renderW / srcAspect).toInt()
                                val dy = (renderH - scaledH) / 2
                                Rect(0, dy, renderW, dy + scaledH)
                            }
                            canvas.drawBitmap(bmp, null, dstRect, paint)
                        }
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(
                        encoder = encoder,
                        muxer = muxer,
                        bufferInfo = bufferInfo,
                        endOfStream = false,
                        onFormatReady = { fmt ->
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(fmt)
                                if (clipAac != null) {
                                    audioTrackIndex = muxer.addTrack(clipAac.format)
                                }
                                muxer.start()
                                muxerStarted = true
                            }
                        },
                        isMuxerStarted = { muxerStarted },
                        videoTrackIndex = { videoTrackIndex },
                        nextPtsUs = { (encodedFrameCount++ * 1_000_000L) / renderFps }
                    )
                }
                encoder.signalEndOfInputStream()
                drainEncoder(
                    encoder = encoder,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    endOfStream = true,
                    onFormatReady = { fmt ->
                        if (!muxerStarted) {
                            videoTrackIndex = muxer.addTrack(fmt)
                            if (clipAac != null) {
                                audioTrackIndex = muxer.addTrack(clipAac.format)
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                    },
                    isMuxerStarted = { muxerStarted },
                    videoTrackIndex = { videoTrackIndex },
                    nextPtsUs = { (encodedFrameCount++ * 1_000_000L) / renderFps }
                )
                if (muxerStarted && audioTrackIndex >= 0 && clipAac != null) {
                    val aInfo = MediaCodec.BufferInfo()
                    for (sample in clipAac.samples) {
                        aInfo.set(0, sample.data.size, sample.presentationTimeUs, sample.flags)
                        muxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(sample.data), aInfo)
                    }
                }
                muxerStarted
            } finally {
                lastBmp?.recycle()
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                runCatching { inputSurface.release() }
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "Failed transcoding external clip", t)
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun joinMp4ClipsWithAudio(
        clipFiles: List<File>,
        outFile: File,
        renderFps: Int
    ) {
        var videoFormat: MediaFormat? = null
        var audioFormat: MediaFormat? = null
        val probe = MediaExtractor()
        try {
            probe.setDataSource(clipFiles.first().absolutePath)
            for (i in 0 until probe.trackCount) {
                val f = probe.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoFormat == null) videoFormat = f
                if (mime.startsWith("audio/") && audioFormat == null) audioFormat = f
            }
        } finally {
            runCatching { probe.release() }
        }
        val vFmt = videoFormat ?: error("First clip missing video track.")
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val outVTrack = muxer.addTrack(vFmt)
        val outATrack = if (audioFormat != null) muxer.addTrack(audioFormat) else -1
        muxer.start()

        val frameDurUs = 1_000_000L / renderFps.coerceAtLeast(1)
        val buf = ByteBuffer.allocateDirect(2 * 1024 * 1024)
        val info = MediaCodec.BufferInfo()
        var clipOffsetUs = 0L
        var lastVideoPtsUs = -1L
        var lastAudioPtsUs = -1L

        try {
            for (clip in clipFiles) {
                var clipMaxPtsUs = 0L
                // Copy video track
                val vExt = MediaExtractor()
                try {
                    vExt.setDataSource(clip.absolutePath)
                    val vTrack = (0 until vExt.trackCount).firstOrNull {
                        vExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                    }
                    if (vTrack != null) {
                        vExt.selectTrack(vTrack)
                        while (true) {
                            buf.clear()
                            val sz = vExt.readSampleData(buf, 0)
                            if (sz < 0) break
                            val sampleUs = vExt.sampleTime.coerceAtLeast(0L)
                            if (sampleUs > clipMaxPtsUs) clipMaxPtsUs = sampleUs
                            val rawPts = clipOffsetUs + sampleUs
                            val safePts = if (lastVideoPtsUs >= 0L && rawPts <= lastVideoPtsUs) lastVideoPtsUs + 1L else rawPts
                            lastVideoPtsUs = safePts
                            val flags = if ((vExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                            info.set(0, sz, safePts, flags)
                            muxer.writeSampleData(outVTrack, buf, info)
                            vExt.advance()
                        }
                    }
                } finally {
                    runCatching { vExt.release() }
                }

                // Copy audio track
                if (outATrack >= 0) {
                    val aExt = MediaExtractor()
                    try {
                        aExt.setDataSource(clip.absolutePath)
                        val aTrack = (0 until aExt.trackCount).firstOrNull {
                            aExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                        }
                        if (aTrack != null) {
                            aExt.selectTrack(aTrack)
                            while (true) {
                                buf.clear()
                                val sz = aExt.readSampleData(buf, 0)
                                if (sz < 0) break
                                val sampleUs = aExt.sampleTime.coerceAtLeast(0L)
                                if (sampleUs > clipMaxPtsUs) clipMaxPtsUs = sampleUs
                                val rawPts = clipOffsetUs + sampleUs
                                val safePts = if (lastAudioPtsUs >= 0L && rawPts <= lastAudioPtsUs) lastAudioPtsUs + 1L else rawPts
                                lastAudioPtsUs = safePts
                                info.set(0, sz, safePts, 0)
                                muxer.writeSampleData(outATrack, buf, info)
                                aExt.advance()
                            }
                        }
                    } finally {
                        runCatching { aExt.release() }
                    }
                }
                clipOffsetUs += clipMaxPtsUs + frameDurUs
            }
            muxer.stop()
        } finally {
            runCatching { muxer.release() }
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
        dequeueTimeoutUs: Long = 0L,
        onFormatReady: (MediaFormat) -> Unit,
        isMuxerStarted: () -> Boolean,
        videoTrackIndex: () -> Int,
        nextPtsUs: () -> Long
    ) {
        val timeoutUs = if (endOfStream) 10_000L else dequeueTimeoutUs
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
