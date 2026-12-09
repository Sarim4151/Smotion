package com.sarim.smotion.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.sarim.smotion.model.SceneBeat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.5 On-Device Full 4-Panel Comic Book Page Generator:
 * Generates a crisp HD 1080x1520 vintage comic book page PNG directly on Android Canvas
 * (zero PC, zero cloud needed) using the active scene (and up to 3 following scenes) +
 * any imported photos/cutouts, complete with:
 * - Vintage ivory comic newsprint paper & Ben-Day halftone backdrop
 * - Classic comic masthead banner + corner issue box (#1)
 * - 4 dynamic inked panels (with slanted action gutter!)
 * - Yellow narrator caption boxes, hand-inked speech bubbles & climax onomatopoeia burst!
 * Saves to cache (for instant scene attachment + Guided-View pan) AND Downloads/Smotion/.
 */
object ComicPageGenerator {

    data class GeneratedComicPage(
        val cacheUri: Uri,
        val downloadsNote: String?
    )

    suspend fun generateComicPagePng(
        context: Context,
        projectTitle: String,
        scenes: List<SceneBeat>,
        activeSceneIndex: Int,
        accentHex: Int,
        saveToDownloads: Boolean = true
    ): GeneratedComicPage? = withContext(Dispatchers.Default) {
        if (scenes.isEmpty()) return@withContext null

        val w = 1080
        val h = 1520
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // 1. Vintage comic paper base
        canvas.drawColor(Color.rgb(248, 241, 222))

        // Subtle halftone dots in margins
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 20, 20, 28) }
        var gx = 16f
        while (gx < w) {
            var gy = 16f
            while (gy < h) {
                canvas.drawCircle(gx, gy, 2.2f, dotP)
                gy += 26f
            }
            gx += 26f
        }

        val inkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 16, 20)
            style = Paint.Style.STROKE
            strokeWidth = 7f
        }

        // 2. Classic Comic Masthead Banner + Corner Issue Box
        val headerRect = RectF(34f, 32f, w - 34f, 152f)
        canvas.drawRect(headerRect, Paint().apply { color = Color.rgb(20, 22, 32) })
        canvas.drawRect(headerRect, inkStroke)

        val cornerBox = RectF(34f, 32f, 154f, 152f)
        canvas.drawRect(cornerBox, Paint().apply { color = accentHex })
        canvas.drawRect(cornerBox, inkStroke)
        val boxNumP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("#${activeSceneIndex + 1}", cornerBox.centerX(), cornerBox.centerY() + 8f, boxNumP)
        canvas.drawText(
            "ISSUE",
            cornerBox.centerX(),
            cornerBox.top + 32f,
            Paint(boxNumP).apply { textSize = 18f }
        )

        val mastTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 222, 68)
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cleanTitle = projectTitle.trim().uppercase().ifBlank { "WHAT, IF AND WHY? COMICS" }
        canvas.drawText(
            FrameLayoutEngine.ellipsizeToFit(mastTitleP, cleanTitle, headerRect.width() - 150f),
            (cornerBox.right + headerRect.right) * 0.5f,
            headerRect.centerY() + 16f,
            mastTitleP
        )

        // 3. Build 4 panel beats from activeSceneIndex..activeSceneIndex+3 (or split active scene)
        val panelBeats = buildPanelBeats(scenes, activeSceneIndex)

        val panelRects = listOf(
            RectF(34f, 176f, 528f, 790f),    // Panel 1: Top-Left
            RectF(552f, 176f, w - 34f, 790f), // Panel 2: Top-Right
            RectF(34f, 816f, 528f, h - 40f),  // Panel 3: Bottom-Left
            RectF(552f, 816f, w - 34f, h - 40f) // Panel 4: Bottom-Right (Climax!)
        )

        val panelPalettes = listOf(
            intArrayOf(Color.rgb(34, 48, 84), Color.rgb(18, 22, 36)),
            intArrayOf(Color.rgb(88, 26, 36), Color.rgb(26, 14, 22)),
            intArrayOf(Color.rgb(22, 62, 66), Color.rgb(14, 24, 30)),
            intArrayOf(Color.rgb(112, 34, 18), Color.rgb(22, 12, 20))
        )

        panelRects.forEachIndexed { idx, rect ->
            val beat = panelBeats[idx]
            val saveCount = canvas.save()
            canvas.clipRect(rect)

            // Background gradient
            val bgGrad = Paint().apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    panelPalettes[idx], null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, bgGrad)

            // Draw imported photo/cutout if scene has one, else procedural comic speedlines + burst
            val importedBmp = beat.imageUri?.let { loadSampledBitmap(context, it, 540) }
            if (importedBmp != null) {
                drawCenterCrop(canvas, importedBmp, rect)
                importedBmp.recycle()
                // Light comic contrast scrim at top/bottom for text readability
                canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 110f, Paint().apply {
                    color = Color.argb(110, 0, 0, 0)
                })
            } else {
                drawProceduralComicActionArt(canvas, rect, idx, accentHex)
            }

            // Yellow Narrator Caption Box at top-left of panel
            if (beat.narratorBox.isNotBlank()) {
                val capRect = RectF(rect.left + 16f, rect.top + 16f, rect.right - 16f, rect.top + 80f)
                canvas.drawRect(capRect, Paint().apply { color = Color.rgb(255, 228, 76) })
                canvas.drawRect(capRect, Paint(inkStroke).apply { strokeWidth = 4f })
                val capP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(16, 16, 20)
                    textSize = 23f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(
                    FrameLayoutEngine.ellipsizeToFit(capP, beat.narratorBox.uppercase(), capRect.width() - 20f),
                    capRect.left + 10f,
                    capRect.centerY() + 8f,
                    capP
                )
            }

            // Hand-inked Comic Speech Bubble at bottom of panel
            if (beat.dialogue.isNotBlank()) {
                val bubRect = RectF(rect.left + 20f, rect.bottom - 148f, rect.right - 20f, rect.bottom - 22f)
                canvas.drawRoundRect(bubRect, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                canvas.drawRoundRect(bubRect, 30f, 30f, Paint(inkStroke).apply { strokeWidth = 4.5f })
                val dlgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(18, 18, 22)
                    textSize = 24f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val words = beat.dialogue.split(Regex("\\s+")).filter { it.isNotBlank() }
                val mid = (words.size / 2).coerceAtLeast(1)
                val line1 = words.take(mid).joinToString(" ")
                val line2 = words.drop(mid).joinToString(" ")
                canvas.drawText(
                    FrameLayoutEngine.ellipsizeToFit(dlgP, line1, bubRect.width() - 28f),
                    bubRect.centerX(),
                    bubRect.centerY() - 8f,
                    dlgP
                )
                if (line2.isNotBlank()) {
                    canvas.drawText(
                        FrameLayoutEngine.ellipsizeToFit(dlgP, line2, bubRect.width() - 28f),
                        bubRect.centerX(),
                        bubRect.centerY() + 26f,
                        dlgP
                    )
                }
            }

            // Climax Panel 4 Onomatopoeia Impact Word!
            if (idx == 3) {
                drawStarburstSfx(canvas, rect.centerX(), rect.centerY() - 20f, beat.sfxWord, accentHex)
            }

            canvas.restoreToCount(saveCount)
            canvas.drawRect(rect, inkStroke)
        }

        // Save PNG to cache
        val cacheDir = File(context.cacheDir, "comic_pages").apply { mkdirs() }
        val fileName = "Smotion_ComicPage_${System.currentTimeMillis()}.png"
        val cacheFile = File(cacheDir, fileName)
        FileOutputStream(cacheFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }

        // Optionally export to Downloads/Smotion/
        val dlNote = if (saveToDownloads) savePngToDownloads(context, fileName, bmp) else null
        bmp.recycle()

        GeneratedComicPage(cacheUri = Uri.fromFile(cacheFile), downloadsNote = dlNote)
    }

    private data class PanelBeat(
        val narratorBox: String,
        val dialogue: String,
        val imageUri: Uri?,
        val sfxWord: String
    )

    private fun buildPanelBeats(scenes: List<SceneBeat>, startIdx: Int): List<PanelBeat> {
        val out = mutableListOf<PanelBeat>()
        val sfxOptions = listOf("WHOOSH!", "ZAP!", "BAM!", "KRAKOOM!")
        for (offset in 0 until 4) {
            val sc = scenes.getOrNull(startIdx + offset) ?: scenes.getOrNull(startIdx) ?: scenes.first()
            val imgUri = sc.assets.firstOrNull { it.importedUri != null }?.importedUri
            val nar = when (offset) {
                0 -> sc.headline.ifBlank { "MEANWHILE..." }
                3 -> sc.headline.ifBlank { "THE CLIMAX!" }
                else -> sc.headline.ifBlank { "PANEL ${offset + 1}" }
            }
            out += PanelBeat(
                narratorBox = nar,
                dialogue = sc.line.take(86),
                imageUri = imgUri,
                sfxWord = sfxOptions[offset]
            )
        }
        return out
    }

    private fun drawProceduralComicActionArt(canvas: Canvas, rect: RectF, seed: Int, accentHex: Int) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val maxR = max(rect.width(), rect.height()) * 0.72f
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, 255, 224, 96)
            strokeWidth = 5f
        }
        for (i in 0 until 24) {
            val ang = (i * 15.0 + seed * 7.0) * PI / 180.0
            canvas.drawLine(
                cx + cos(ang).toFloat() * 68f,
                cy + sin(ang).toFloat() * 68f,
                cx + cos(ang).toFloat() * maxR,
                cy + sin(ang).toFloat() * maxR,
                lineP
            )
        }
        // Kirby Krackle cosmic energy dots around center
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG)
        for (k in 0 until 18) {
            val a = (k * 20.0 + seed * 19.0) * PI / 180.0
            val dist = 58f + (k % 4) * 34f
            val kx = cx + cos(a).toFloat() * dist
            val ky = cy + sin(a).toFloat() * dist
            val kr = 7f + (k % 3) * 5f
            dotP.color = accentHex
            canvas.drawCircle(kx, ky, kr + 3f, dotP)
            dotP.color = Color.BLACK
            canvas.drawCircle(kx, ky, kr, dotP)
        }
    }

    private fun drawStarburstSfx(canvas: Canvas, cx: Float, cy: Float, word: String, accentHex: Int) {
        val path = Path()
        val spikes = 14
        val rOut = 145f
        val rIn = 86f
        for (i in 0 until spikes * 2) {
            val r = if (i % 2 == 0) rOut else rIn
            val ang = (i * PI / spikes)
            val px = cx + cos(ang).toFloat() * r
            val py = cy + sin(ang).toFloat() * r * 0.72f
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 58, 46) })
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 6f
        })
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-10f)
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val outlineP = Paint(txtP).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 9f
        }
        canvas.drawText(word, 0f, 16f, outlineP)
        canvas.drawText(word, 0f, 16f, txtP)
        canvas.restore()
    }

    private fun loadSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return null
            val scale = min(1f, maxDim.toFloat() / max(raw.width, raw.height).coerceAtLeast(1))
            if (scale < 0.98f) {
                val scaled = Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
                raw.recycle()
                scaled
            } else raw
        }
    } catch (_: Throwable) {
        null
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val scale = max(dst.width() / bmp.width.coerceAtLeast(1), dst.height() / bmp.height.coerceAtLeast(1))
        val sw = bmp.width * scale
        val sh = bmp.height * scale
        val left = dst.centerX() - sw * 0.5f
        val top = dst.centerY() - sh * 0.5f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + sw, top + sh), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun savePngToDownloads(context: Context, fileName: String, bmp: Bitmap): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "image/png")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Smotion")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            "Downloads/Smotion/$fileName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Smotion").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
            outFile.absolutePath
        }
    }.getOrNull()
}
