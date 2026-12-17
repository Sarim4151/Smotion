package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.sarim.smotion.audio.PostRenderAutoCaptionEngine
import com.sarim.smotion.audio.PostRenderAutoCaptionEngine.EditableCaptionCue
import com.sarim.smotion.audio.PostRenderAutoCaptionEngine.PostCaptionStyle
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.resume

/**
 * v15.2 Jetpack Media3 Hardware-Accelerated GPU Export & Post-Render Karaoke Caption Burn-In Pipeline.
 *
 * Uses official AndroidX Media3 [Transformer] to run hardware-accelerated OpenGL/MediaCodec passes:
 * - Editorial contrast polish + fast-start H.264/AAC MP4 remuxing
 * - GPU-accelerated post-render caption burn-in via [OverlayEffect] + [BitmapOverlay] with
 *   active word-by-word karaoke highlighting
 */
object Media3GpuExportPipeline {

    private const val TAG = "Media3GpuExport"

    data class GpuOptimizationResult(
        val success: Boolean,
        val outputFile: File,
        val elapsedMs: Long,
        val note: String
    )

    data class CaptionBurnResult(
        val success: Boolean,
        val savedUri: Uri?,
        val outputFile: File?,
        val elapsedMs: Long,
        val note: String
    )

    @OptIn(UnstableApi::class)
    suspend fun optimizeVideoWithMedia3Gpu(
        context: Context,
        inputFile: File,
        outputFile: File,
        applyEditorialContrastPolish: Boolean = true,
        hasAudio: Boolean = true,
        onProgress: (Float) -> Unit = {}
    ): GpuOptimizationResult {
        if (!inputFile.exists() || inputFile.length() < 4096L) {
            return GpuOptimizationResult(
                success = false,
                outputFile = inputFile,
                elapsedMs = 0L,
                note = "Skipped Media3 GPU pass (input file missing)"
            )
        }
        val startedMs = System.currentTimeMillis()
        runCatching { if (outputFile.exists()) outputFile.delete() }

        return suspendCancellableCoroutine { cont ->
            val mainHandler = Handler(Looper.getMainLooper())
            mainHandler.post {
                try {
                    val mediaItem = MediaItem.fromUri(Uri.fromFile(inputFile))
                    val videoEffects = if (applyEditorialContrastPolish) {
                        listOf(Contrast(0.06f))
                    } else {
                        emptyList()
                    }
                    val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                        .setEffects(Effects(emptyList(), videoEffects))
                        .build()

                    val progressHolder = ProgressHolder()
                    var transformerRef: Transformer? = null
                    var finished = false

                    val progressRunnable = object : Runnable {
                        override fun run() {
                            if (finished) return
                            val t = transformerRef ?: return
                            val state = runCatching { t.getProgress(progressHolder) }
                                .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress((progressHolder.progress / 100f).coerceIn(0f, 1f))
                            }
                            mainHandler.postDelayed(this, 140L)
                        }
                    }

                    val builder = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                    if (hasAudio) {
                        builder.setAudioMimeType(MimeTypes.AUDIO_AAC)
                    }
                    val transformer = builder
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (finished) return
                                finished = true
                                mainHandler.removeCallbacks(progressRunnable)
                                val elapsed = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                                val ok = outputFile.exists() && outputFile.length() > 4096L
                                SmotionLogStore.i(
                                    TAG,
                                    "Media3 GPU optimization completed in ${elapsed}ms (bytes=${outputFile.length()})"
                                )
                                if (cont.isActive) {
                                    cont.resume(
                                        GpuOptimizationResult(
                                            success = ok,
                                            outputFile = if (ok) outputFile else inputFile,
                                            elapsedMs = elapsed,
                                            note = if (ok) {
                                                "⚡ Media3 GPU H.264/AAC optimized (${elapsed / 1000.0}s)"
                                            } else {
                                                "Media3 output empty; kept master render"
                                            }
                                        )
                                    )
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (finished) return
                                finished = true
                                mainHandler.removeCallbacks(progressRunnable)
                                val elapsed = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                                SmotionLogStore.w(
                                    TAG,
                                    "Media3 GPU pass fell back to master render: ${exportException.message}"
                                )
                                runCatching { if (outputFile.exists()) outputFile.delete() }
                                if (cont.isActive) {
                                    cont.resume(
                                        GpuOptimizationResult(
                                            success = false,
                                            outputFile = inputFile,
                                            elapsedMs = elapsed,
                                            note = "Media3 fallback (${exportException.errorCodeName})"
                                        )
                                    )
                                }
                            }
                        })
                        .build()

                    transformerRef = transformer

                    cont.invokeOnCancellation {
                        mainHandler.post {
                            if (!finished) {
                                finished = true
                                mainHandler.removeCallbacks(progressRunnable)
                                runCatching { transformer.cancel() }
                                runCatching { if (outputFile.exists()) outputFile.delete() }
                            }
                        }
                    }

                    transformer.start(editedMediaItem, outputFile.absolutePath)
                    mainHandler.postDelayed(progressRunnable, 140L)
                } catch (t: Throwable) {
                    val elapsed = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    SmotionLogStore.w(TAG, "Media3 GPU init skipped: ${t.message}")
                    if (cont.isActive) {
                        cont.resume(
                            GpuOptimizationResult(
                                success = false,
                                outputFile = inputFile,
                                elapsedMs = elapsed,
                                note = "Media3 unavailable on device; kept master render"
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * v15.2 Burns edited post-render captions (with optional active word-by-word karaoke
     * highlighting) onto an existing rendered MP4 on GPU using Media3 [OverlayEffect] +
     * [BitmapOverlay], then saves the captioned MP4 into Movies/Smotion.
     */
    @OptIn(UnstableApi::class)
    suspend fun burnCaptionsWithMedia3Gpu(
        context: Context,
        inputUri: Uri,
        projectTitle: String,
        cues: List<EditableCaptionCue>,
        style: PostCaptionStyle = PostCaptionStyle.SHORTS_YELLOW,
        verticalPosition: Float = 0.78f,
        captionSizeScale: Float = 1.0f,
        highlightActiveWord: Boolean = true,
        onProgress: (Float) -> Unit = {}
    ): CaptionBurnResult {
        val sortedCues = PostRenderAutoCaptionEngine.normalizeCues(cues)
        if (sortedCues.isEmpty()) {
            return CaptionBurnResult(
                success = false,
                savedUri = null,
                outputFile = null,
                elapsedMs = 0L,
                note = "No non-empty captions to burn."
            )
        }

        val (vidW, vidH, hasAudioTrack) = queryVideoMetadata(context, inputUri)
        val outFile = File(context.cacheDir, "smotion_captioned_${System.currentTimeMillis()}.mp4")
        val startedMs = System.currentTimeMillis()
        val overlay = DynamicCaptionBitmapOverlay(
            width = vidW,
            height = vidH,
            cues = sortedCues,
            style = style,
            verticalPosition = verticalPosition.coerceIn(0.15f, 0.88f),
            captionSizeScale = captionSizeScale.coerceIn(0.55f, 1.60f),
            highlightActiveWord = highlightActiveWord
        )

        val transformOk = try {
            suspendCancellableCoroutine<Pair<Boolean, String>> { cont ->
            val mainHandler = Handler(Looper.getMainLooper())
            mainHandler.post {
                try {
                    val mediaItem = MediaItem.fromUri(inputUri)
                    val overlayEffect = OverlayEffect(listOf<TextureOverlay>(overlay))
                    val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                        .setEffects(Effects(emptyList(), listOf(overlayEffect)))
                        .build()

                    val progressHolder = ProgressHolder()
                    var transformerRef: Transformer? = null
                    var finished = false

                    val progressRunnable = object : Runnable {
                        override fun run() {
                            if (finished) return
                            val t = transformerRef ?: return
                            val state = runCatching { t.getProgress(progressHolder) }
                                .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.96f))
                            }
                            mainHandler.postDelayed(this, 120L)
                        }
                    }

                    val transformerBuilder = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                    if (hasAudioTrack) {
                        transformerBuilder.setAudioMimeType(MimeTypes.AUDIO_AAC)
                    }
                    val transformer = transformerBuilder
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (finished) return
                                finished = true
                                mainHandler.removeCallbacks(progressRunnable)
                                val ok = outFile.exists() && outFile.length() > 4096L
                                if (cont.isActive) {
                                    cont.resume(ok to if (ok) "OK" else "Output video was empty")
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (finished) return
                                finished = true
                                mainHandler.removeCallbacks(progressRunnable)
                                SmotionLogStore.e(
                                    TAG,
                                    "Caption burn-in failed: ${exportException.message}",
                                    exportException
                                )
                                if (cont.isActive) {
                                    cont.resume(false to "Media3 error (${exportException.errorCodeName}): ${exportException.message}")
                                }
                            }
                        })
                        .build()

                    transformerRef = transformer
                    cont.invokeOnCancellation {
                        mainHandler.post {
                            if (!finished) {
                                finished = true
                                mainHandler.removeCallbacks(progressRunnable)
                                runCatching { transformer.cancel() }
                            }
                        }
                    }

                    transformer.start(editedMediaItem, outFile.absolutePath)
                    mainHandler.postDelayed(progressRunnable, 120L)
                } catch (t: Throwable) {
                    if (cont.isActive) {
                        cont.resume(false to "GPU caption burn-in init failed: ${t.message}")
                    }
                }
            }
        }
        } finally {
            overlay.recycleBitmaps()
        }

        val elapsed = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
        if (!transformOk.first) {
            runCatching { if (outFile.exists()) outFile.delete() }
            return CaptionBurnResult(
                success = false,
                savedUri = null,
                outputFile = null,
                elapsedMs = elapsed,
                note = transformOk.second
            )
        }

        onProgress(0.98f)
        val savedUri = saveCaptionedMp4ToMovies(context, outFile, projectTitle)
        if (savedUri != null) {
            runCatching { if (outFile.exists()) outFile.delete() }
        }
        onProgress(1f)
        return if (savedUri != null) {
            val modeLabel = if (highlightActiveWord) "karaoke captions" else "captions"
            SmotionLogStore.i(TAG, "Burned ${sortedCues.size} $modeLabel on GPU in ${elapsed}ms -> $savedUri")
            CaptionBurnResult(
                success = true,
                savedUri = savedUri,
                outputFile = null,
                elapsedMs = elapsed,
                note = "Burned ${sortedCues.size} $modeLabel on GPU (${String.format(java.util.Locale.US, "%.1f", elapsed / 1000.0)}s) -> Movies/Smotion"
            )
        } else {
            CaptionBurnResult(
                success = false,
                savedUri = null,
                outputFile = outFile,
                elapsedMs = elapsed,
                note = "Captions burned, but failed to save to Movies/Smotion."
            )
        }
    }

    @UnstableApi
    private class DynamicCaptionBitmapOverlay(
        private val width: Int,
        private val height: Int,
        private val cues: List<EditableCaptionCue>,
        private val style: PostCaptionStyle,
        private val verticalPosition: Float,
        private val captionSizeScale: Float = 1.0f,
        private val highlightActiveWord: Boolean
    ) : BitmapOverlay() {

        private val emptyBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        private val slotA: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        private val slotB: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        private val canvasA = Canvas(slotA)
        private val canvasB = Canvas(slotB)

        private var useSlotA = true
        private var lastStateKey = Int.MIN_VALUE
        private var lastReturnedBitmap: Bitmap = emptyBitmap

        fun recycleBitmaps() {
            runCatching { if (!emptyBitmap.isRecycled) emptyBitmap.recycle() }
            runCatching { if (!slotA.isRecycled) slotA.recycle() }
            runCatching { if (!slotB.isRecycled) slotB.recycle() }
        }

        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            this.style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
        }

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val timeMs = presentationTimeUs / 1000L
            val activeIdx = findCueIndex(timeMs)
            val activeWordIdx = if (activeIdx >= 0 && highlightActiveWord) {
                PostRenderAutoCaptionEngine.resolveActiveWordIndex(cues[activeIdx], timeMs)
            } else {
                -1
            }
            val stateKey = (activeIdx shl 16) xor (activeWordIdx and 0xFFFF)
            if (stateKey == lastStateKey) {
                return lastReturnedBitmap
            }
            lastStateKey = stateKey
            if (activeIdx < 0) {
                lastReturnedBitmap = emptyBitmap
                return emptyBitmap
            }

            // Alternate between slotA and slotB so Media3 sees a new Bitmap reference and uploads the texture
            val targetBitmap = if (useSlotA) slotA else slotB
            val targetCanvas = if (useSlotA) canvasA else canvasB
            useSlotA = !useSlotA

            targetCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            drawCueOnCanvas(targetCanvas, cues[activeIdx], activeWordIdx)
            lastReturnedBitmap = targetBitmap
            return targetBitmap
        }

        private fun findCueIndex(timeMs: Long): Int {
            var lo = 0
            var hi = cues.lastIndex
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val c = cues[mid]
                when {
                    timeMs < c.startMs -> hi = mid - 1
                    timeMs > c.endMs -> lo = mid + 1
                    else -> return mid
                }
            }
            return -1
        }

        private fun drawCueOnCanvas(canvas: Canvas, cue: EditableCaptionCue, activeWordIdx: Int) {
            val isPortrait = height >= width
            val baseDim = minOf(width, height).toFloat()
            val baseTextSizePx = when (style) {
                PostCaptionStyle.SHORTS_YELLOW -> baseDim * (if (isPortrait) 0.068f else 0.062f)
                PostCaptionStyle.COMIC_BOLD -> baseDim * (if (isPortrait) 0.062f else 0.056f)
                PostCaptionStyle.DARK_PILL -> baseDim * (if (isPortrait) 0.054f else 0.050f)
                PostCaptionStyle.MINIMAL_WHITE -> baseDim * (if (isPortrait) 0.058f else 0.054f)
            }
            val rawWords = cue.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (rawWords.isEmpty()) return
            val upper = style == PostCaptionStyle.SHORTS_YELLOW || style == PostCaptionStyle.COMIC_BOLD
            val displayWords = rawWords.map { if (upper) it.uppercase() else it }

            val maxTextWidth = width * 0.88f
            val minTextSizePx = baseDim * 0.026f
            var textSizePx = (baseTextSizePx * captionSizeScale.coerceIn(0.55f, 1.60f)).coerceAtLeast(minTextSizePx)
            var wrappedLines: List<List<Int>> = emptyList()

            // Auto-fit textSizePx so no single word or line ever splits mid-word or clips off-screen.
            for (attempt in 0 until 18) {
                textPaint.textSize = textSizePx
                strokePaint.textSize = textSizePx
                val spaceMeasure = textPaint.measureText(" ")
                val longestWordW = displayWords.maxOf { textPaint.measureText(it) } * 1.10f
                wrappedLines = wrapWordIndices(displayWords, textPaint, maxTextWidth, maxLines = 2)
                val widestLineW = wrappedLines.maxOfOrNull { indices ->
                    indices.sumOf { textPaint.measureText(displayWords[it]).toDouble() }.toFloat() +
                        spaceMeasure * (indices.size - 1).coerceAtLeast(0)
                } ?: 0f
                if ((longestWordW <= maxTextWidth && widestLineW * 1.05f <= maxTextWidth) || textSizePx <= minTextSizePx) {
                    break
                }
                textSizePx = (textSizePx * 0.93f).coerceAtLeast(minTextSizePx)
            }
            textPaint.textSize = textSizePx
            strokePaint.textSize = textSizePx
            if (wrappedLines.isEmpty()) return

            val fm = textPaint.fontMetrics
            val lineHeight = (fm.descent - fm.ascent) * 1.18f
            val totalBlockH = lineHeight * wrappedLines.size
            val centerX = width * 0.5f
            val centerY = (height * verticalPosition).coerceIn(
                totalBlockH * 0.6f + 24f,
                height - totalBlockH * 0.6f - 24f
            )
            val startBaselineY = centerY - totalBlockH * 0.5f - fm.ascent

            val spaceW = textPaint.measureText(" ")
            val lineWidths = wrappedLines.map { indices ->
                indices.sumOf { textPaint.measureText(displayWords[it]).toDouble() }.toFloat() +
                    spaceW * (indices.size - 1).coerceAtLeast(0)
            }
            val maxLineW = lineWidths.maxOrNull() ?: 0f
            val padX = textSizePx * 0.45f
            val padY = textSizePx * 0.28f
            val boxRect = RectF(
                (centerX - maxLineW * 0.5f - padX).coerceAtLeast(16f),
                (centerY - totalBlockH * 0.5f - padY).coerceAtLeast(16f),
                (centerX + maxLineW * 0.5f + padX).coerceAtMost(width - 16f),
                (centerY + totalBlockH * 0.5f + padY).coerceAtMost(height - 16f)
            )

            // Draw background box for box/pill styles
            when (style) {
                PostCaptionStyle.COMIC_BOLD -> {
                    bgPaint.color = Color.argb(232, 16, 18, 28)
                    borderPaint.color = Color.parseColor("#FFD600")
                    borderPaint.strokeWidth = (textSizePx * 0.08f).coerceAtLeast(4f)
                    val radius = textSizePx * 0.24f
                    canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
                    canvas.drawRoundRect(boxRect, radius, radius, borderPaint)
                }
                PostCaptionStyle.DARK_PILL -> {
                    bgPaint.color = Color.argb(198, 12, 14, 22)
                    val radius = textSizePx * 0.42f
                    canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
                }
                else -> Unit
            }

            // Configure stroke & colors
            val useStroke = style != PostCaptionStyle.DARK_PILL
            strokePaint.color = if (style == PostCaptionStyle.MINIMAL_WHITE) Color.argb(210, 0, 0, 0) else Color.BLACK
            strokePaint.strokeWidth = when (style) {
                PostCaptionStyle.SHORTS_YELLOW -> (textSizePx * 0.20f).coerceAtLeast(6f)
                PostCaptionStyle.COMIC_BOLD -> (textSizePx * 0.11f).coerceAtLeast(3f)
                PostCaptionStyle.MINIMAL_WHITE -> (textSizePx * 0.12f).coerceAtLeast(3f)
                PostCaptionStyle.DARK_PILL -> 0f
            }

            val baseTextColor = when {
                highlightActiveWord && style == PostCaptionStyle.SHORTS_YELLOW -> Color.WHITE
                style == PostCaptionStyle.SHORTS_YELLOW -> Color.parseColor("#FFE600")
                else -> Color.WHITE
            }
            val activeTextColor = when (style) {
                PostCaptionStyle.SHORTS_YELLOW -> Color.parseColor("#FFE600")
                PostCaptionStyle.COMIC_BOLD -> Color.parseColor("#FFD600")
                PostCaptionStyle.DARK_PILL -> Color.parseColor("#00FF88")
                PostCaptionStyle.MINIMAL_WHITE -> Color.parseColor("#FFE600")
            }

            if (style == PostCaptionStyle.SHORTS_YELLOW || style == PostCaptionStyle.MINIMAL_WHITE) {
                textPaint.setShadowLayer(textSizePx * 0.14f, 0f, textSizePx * 0.08f, Color.argb(210, 0, 0, 0))
            } else {
                textPaint.clearShadowLayer()
            }

            // Draw word-by-word so the active spoken word pops cleanly
            wrappedLines.forEachIndexed { lineIdx, wordIndices ->
                val y = startBaselineY + lineIdx * lineHeight
                var x = centerX - lineWidths[lineIdx] * 0.5f
                wordIndices.forEachIndexed { posInLine, wordIdx ->
                    val wordText = displayWords[wordIdx]
                    val wordW = textPaint.measureText(wordText)
                    val isActive = highlightActiveWord && wordIdx == activeWordIdx

                    if (isActive) {
                        val popScale = 1.09f
                        canvas.save()
                        canvas.scale(popScale, popScale, x + wordW * 0.5f, y - textSizePx * 0.35f)
                        textPaint.color = activeTextColor
                        if (useStroke) canvas.drawText(wordText, x, y, strokePaint)
                        canvas.drawText(wordText, x, y, textPaint)
                        canvas.restore()
                    } else {
                        textPaint.color = baseTextColor
                        if (useStroke) canvas.drawText(wordText, x, y, strokePaint)
                        canvas.drawText(wordText, x, y, textPaint)
                    }

                    x += wordW + if (posInLine < wordIndices.lastIndex) spaceW else 0f
                }
            }
        }

        private fun wrapWordIndices(
            words: List<String>,
            paint: Paint,
            maxWidth: Float,
            maxLines: Int
        ): List<List<Int>> {
            if (words.isEmpty()) return emptyList()
            val spaceW = paint.measureText(" ")
            val widths = FloatArray(words.size) { paint.measureText(words[it]) }
            val singleLineW = widths.sum() + spaceW * (words.size - 1).coerceAtLeast(0)
            if (words.size == 1 || maxLines <= 1 || singleLineW <= maxWidth) {
                return listOf(words.indices.toList())
            }
            // Choose the most balanced word-boundary split for 2 lines so no word is ever split or orphaned awkwardly.
            if (maxLines == 2) {
                var bestSplit = 1
                var bestWidest = Float.MAX_VALUE
                for (split in 1 until words.size) {
                    var leftW = 0f
                    for (i in 0 until split) {
                        leftW += widths[i]
                        if (i > 0) leftW += spaceW
                    }
                    var rightW = 0f
                    for (i in split until words.size) {
                        rightW += widths[i]
                        if (i > split) rightW += spaceW
                    }
                    val widest = maxOf(leftW, rightW)
                    if (widest < bestWidest) {
                        bestWidest = widest
                        bestSplit = split
                    }
                }
                return listOf((0 until bestSplit).toList(), (bestSplit until words.size).toList())
            }
            val lines = mutableListOf<MutableList<Int>>()
            var current = mutableListOf<Int>()
            var currentWidth = 0f
            for (idx in words.indices) {
                val w = widths[idx]
                val addedW = if (current.isEmpty()) w else spaceW + w
                if (currentWidth + addedW <= maxWidth || current.isEmpty()) {
                    current += idx
                    currentWidth += addedW
                } else {
                    lines += current
                    if (lines.size >= maxLines - 1) {
                        lines += (idx until words.size).toMutableList()
                        return lines
                    }
                    current = mutableListOf(idx)
                    currentWidth = w
                }
            }
            if (current.isNotEmpty()) lines += current
            return lines.take(maxLines)
        }

        override fun release() {
            super.release()
            runCatching { if (!emptyBitmap.isRecycled) emptyBitmap.recycle() }
            runCatching { if (!slotA.isRecycled) slotA.recycle() }
            runCatching { if (!slotB.isRecycled) slotB.recycle() }
        }
    }

    private fun queryVideoMetadata(context: Context, uri: Uri): Triple<Int, Int, Boolean> {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val rawW = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val rawH = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val hasAudio = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
            val (w, h) = if (rot == 90 || rot == 270) rawH to rawW else rawW to rawH
            val maxEdge = maxOf(w, h)
            if (maxEdge > 1920) {
                val scale = 1920f / maxEdge.toFloat()
                Triple((w * scale).toInt().coerceAtLeast(320), (h * scale).toInt().coerceAtLeast(320), hasAudio)
            } else {
                Triple(w.coerceAtLeast(320), h.coerceAtLeast(320), hasAudio)
            }
        } catch (_: Throwable) {
            Triple(1080, 1920, true)
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun saveCaptionedMp4ToMovies(context: Context, file: File, title: String): Uri? {
        val safeTitle = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "Smotion" }
        val fileName = "${safeTitle}_captioned_${System.currentTimeMillis()}.mp4"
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
