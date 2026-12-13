package com.sarim.smotion.render

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * v11.2 Jetpack Media3 Hardware-Accelerated GPU Export Pipeline.
 *
 * Uses official AndroidX Media3 [Transformer] to run a hardware-accelerated OpenGL/MediaCodec
 * pass (subtle GPU editorial contrast polish + fast-start H.264/AAC MP4 remuxing for instant
 * YouTube/Shorts playback). Designed with a zero-crash safety net: if any OEM hardware codec
 * reports an error, it returns [GpuOptimizationResult.success] = false so the caller cleanly
 * keeps the already-rendered [VoxVideoRenderer] master file.
 */
object Media3GpuExportPipeline {

    private const val TAG = "Media3GpuExport"

    data class GpuOptimizationResult(
        val success: Boolean,
        val outputFile: File,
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
                        listOf(Contrast(0.06f)) // Subtle GPU punch for crisp dark-editorial look
                    } else {
                        emptyList()
                    }
                    val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                        .setEffects(Effects(/* audioProcessors = */ emptyList(), videoEffects))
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
}
