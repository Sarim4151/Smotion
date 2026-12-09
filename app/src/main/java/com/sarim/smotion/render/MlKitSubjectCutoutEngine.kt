package com.sarim.smotion.render

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * On-device AI Subject Segmentation powered by Google ML Kit.
 * Isolates people, statues, superheroes, animals, and foreground objects from
 * complex real-world photos or comic panels with zero cloud uploads.
 * Returns null gracefully if the Play Services model is not yet downloaded so
 * StickerCutoutProcessor can fall back seamlessly to its fast flood-fill engine.
 */
object MlKitSubjectCutoutEngine {

    private val segmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        SubjectSegmentation.getClient(options)
    }

    suspend fun extractForegroundOrNull(source: Bitmap): Bitmap? {
        return try {
            val safeBmp = if (source.config == Bitmap.Config.ARGB_8888) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
            val inputImage = InputImage.fromBitmap(safeBmp, 0)
            suspendCancellableCoroutine { cont ->
                segmenter.process(inputImage)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) {
                            val fg = result.foregroundBitmap
                            if (fg != null && hasVisiblePixels(fg)) {
                                cont.resume(fg.copy(Bitmap.Config.ARGB_8888, true))
                            } else {
                                cont.resume(null)
                            }
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun hasVisiblePixels(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return false
        val stepX = (w / 16).coerceAtLeast(1)
        val stepY = (h / 16).coerceAtLeast(1)
        var opaqueCount = 0
        var totalSamples = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                totalSamples++
                if (((bmp.getPixel(x, y) ushr 24) and 0xFF) > 64) {
                    opaqueCount++
                }
                x += stepX
            }
            y += stepY
        }
        if (totalSamples == 0) return false
        val ratio = opaqueCount.toFloat() / totalSamples.toFloat()
        // Reject completely empty or almost-all-opaque masks so fallback can handle flat logos
        return ratio in 0.03f..0.96f
    }
}
