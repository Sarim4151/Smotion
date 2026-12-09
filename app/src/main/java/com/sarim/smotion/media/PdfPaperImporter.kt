package com.sarim.smotion.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.sarim.smotion.render.StickerCutoutProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * v9.3 On-Device Research Paper PDF Importer:
 * Uses Android's built-in PdfRenderer (zero external libraries, 100% offline) to render any page
 * of a downloaded research paper / government PDF into a crisp HD PNG with optional torn-paper
 * cutout edges ready to drop directly into a documentary scene.
 */
object PdfPaperImporter {

    suspend fun getPageCount(context: Context, pdfUri: Uri): Int = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openFileDescriptor(pdfUri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            } ?: 0
        } catch (_: Throwable) {
            0
        }
    }

    suspend fun renderPdfPageToCachePng(
        context: Context,
        pdfUri: Uri,
        pageIndex: Int = 0,
        applyTornPaper: Boolean = true
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r") ?: return@withContext null
            pfd.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (renderer.pageCount <= 0) return@withContext null
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIdx).use { page ->
                        val targetW = 1280
                        val scale = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val targetH = (page.height * scale).toInt().coerceIn(480, 1920)
                        val rawBmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(rawBmp)
                        canvas.drawColor(Color.rgb(248, 244, 234)) // Warm archival paper tint
                        page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val finalBmp = if (applyTornPaper) {
                            val torn = StickerCutoutProcessor.makeVoxSticker(rawBmp, seed = safeIdx + 17)
                            if (torn !== rawBmp) rawBmp.recycle()
                            torn
                        } else {
                            rawBmp
                        }

                        val outDir = File(context.cacheDir, "pdf_pages").apply { mkdirs() }
                        val outFile = File(outDir, "paper_p${safeIdx + 1}_${System.currentTimeMillis()}.png")
                        FileOutputStream(outFile).use { fos ->
                            finalBmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                        }
                        finalBmp.recycle()
                        Uri.fromFile(outFile)
                    }
                }
            }
        } catch (_: Throwable) {
            null
        }
    }
}
