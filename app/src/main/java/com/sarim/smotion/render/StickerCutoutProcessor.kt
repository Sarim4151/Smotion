package com.sarim.smotion.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 100% pure-Kotlin, MTE-safe on-device Auto-PNG + Torn Paper Cutout Studio Processor:
 * - Auto-PNG Mode: Detects and removes uniform/solid backgrounds via 4-border flood fill,
 *   supports Finger-Touch Edge Cleaner brush strokes, and wraps the transparent subject in a
 *   realistic jagged Torn Paper Effect border + drop shadow!
 * - Saves finished transparent .png stickers permanently into app storage for the Asset Vault.
 */
object StickerCutoutProcessor {

    private val cache = object : LruCache<String, Bitmap>(16) {}

    /** v13.3.4 Flushes cached cutout stickers after Auto-Direct or style repairs. */
    fun clearCache() {
        cache.evictAll()
    }

    fun makeVoxSticker(source: Bitmap, seed: Int = 7): Bitmap {
        val key = "${System.identityHashCode(source)}_${source.width}x${source.height}_$seed"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val maxSide = 720
        val scale = min(1f, maxSide.toFloat() / max(source.width, source.height).toFloat())
        val w = max(64, (source.width * scale).toInt())
        val h = max(64, (source.height * scale).toInt())
        val work = if (scale < 0.99f) Bitmap.createScaledBitmap(source, w, h, true) else source.copy(Bitmap.Config.ARGB_8888, true)

        val result = if (hasUniformBorderBackdrop(work)) {
            stripUniformBackdropAndOutline(work, sensitivity = 52, jaggedTornEdge = true, erasedPoints = emptyList())
        } else {
            applyTornPaperCutout(work, seed)
        }

        if (work !== source && work !== result) {
            work.recycle()
        }
        cache.put(key, result)
        return result
    }

    /**
     * Interactive Auto-PNG + Torn Paper Studio generator:
     * Converts any photo into a transparent PNG with adjustable background removal sensitivity,
     * optional finger-touch erased points (normalized 0..1), and authentic jagged Torn Paper border!
     */

    /**
     * v9.0 Upgrade: Runs on-device Google ML Kit Subject Segmentation first for crisp
     * AI background removal on busy photos, statues, and comic art, then applies
     * finger-erased touch-ups and Smotion's jagged Torn Paper border + drop shadow.
     * Falls back seamlessly to flood-fill Auto-PNG if ML Kit model is not yet ready.
     */
    suspend fun makeAutoPngTornPaperWithAi(
        source: Bitmap,
        useAiSegmentation: Boolean = true,
        autoRemoveBg: Boolean = true,
        sensitivity: Int = 54,
        addTornPaperEffect: Boolean = true,
        erasedPoints: List<Pair<Float, Float>> = emptyList(),
        seed: Int = 13
    ): Bitmap {
        if (useAiSegmentation && autoRemoveBg) {
            val maxSide = 720
            val scale = min(1f, maxSide.toFloat() / max(source.width, source.height).toFloat())
            val w = max(64, (source.width * scale).toInt())
            val h = max(64, (source.height * scale).toInt())
            val work = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(source, w, h, true)
            } else {
                source.copy(Bitmap.Config.ARGB_8888, true)
            }
            val aiCutout = MlKitSubjectCutoutEngine.extractForegroundOrNull(work)
            if (aiCutout != null) {
                return applyErasedPointsAndTornPaperBorder(
                    fgBmp = aiCutout,
                    addTornPaperEffect = addTornPaperEffect,
                    erasedPoints = erasedPoints,
                    seed = seed
                )
            }
        }
        return makeAutoPngTornPaper(
            source = source,
            autoRemoveBg = autoRemoveBg,
            sensitivity = sensitivity,
            addTornPaperEffect = addTornPaperEffect,
            erasedPoints = erasedPoints,
            seed = seed
        )
    }

    private fun applyErasedPointsAndTornPaperBorder(
        fgBmp: Bitmap,
        addTornPaperEffect: Boolean,
        erasedPoints: List<Pair<Float, Float>>,
        seed: Int
    ): Bitmap {
        val w = fgBmp.width
        val h = fgBmp.height
        val pixels = IntArray(w * h)
        fgBmp.getPixels(pixels, 0, w, 0, 0, w, h)

        // Apply optional finger-touch eraser points
        if (erasedPoints.isNotEmpty()) {
            val brushR = max(10, min(w, h) / 20)
            val brushR2 = brushR * brushR
            for ((nx, ny) in erasedPoints) {
                val cx = (nx * w).toInt().coerceIn(0, w - 1)
                val cy = (ny * h).toInt().coerceIn(0, h - 1)
                val y0 = (cy - brushR).coerceAtLeast(0)
                val y1 = (cy + brushR).coerceAtMost(h - 1)
                val x0 = (cx - brushR).coerceAtLeast(0)
                val x1 = (cx + brushR).coerceAtMost(w - 1)
                for (yy in y0..y1) {
                    val dy = yy - cy
                    for (xx in x0..x1) {
                        val dx = xx - cx
                        if (dx * dx + dy * dy <= brushR2) {
                            pixels[yy * w + xx] = 0
                        }
                    }
                }
            }
        }

        if (!addTornPaperEffect) {
            val plain = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            plain.setPixels(pixels, 0, w, 0, 0, w, h)
            return plain
        }

        // Build jagged torn-paper white border around the AI foreground alpha silhouette
        val pad = max(14, min(w, h) / 28)
        val outW = w + pad * 2
        val outH = h + pad * 2
        val outPixels = IntArray(outW * outH)
        val fgMask = BooleanArray(w * h) { ((pixels[it] ushr 24) and 0xFF) > 36 }
        val baseRadius = max(5, min(w, h) / 62)

        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!fgMask[y * w + x]) continue
                val jag = (sin((x * 0.27 + y * 0.19 + seed).toDouble()) * 2.2 +
                    cos((x * 0.13 - y * 0.31).toDouble()) * 1.6).toInt()
                val r = (baseRadius + jag).coerceIn(3, pad - 2)
                val r2 = r * r
                for (dy in -r..r) {
                    val oy = y + pad + dy
                    if (oy !in 0 until outH) continue
                    for (dx in -r..r) {
                        if (dx * dx + dy * dy > r2) continue
                        val ox = x + pad + dx
                        if (ox in 0 until outW) {
                            outPixels[oy * outW + ox] = 0xFFFBF8F1.toInt()
                        }
                    }
                }
            }
        }

        // Composite original crisp AI foreground over torn-paper border
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pxl = pixels[y * w + x]
                if (((pxl ushr 24) and 0xFF) > 20) {
                    outPixels[(y + pad) * outW + (x + pad)] = pxl
                }
            }
        }

        val sticker = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        sticker.setPixels(outPixels, 0, outW, 0, 0, outW, outH)

        // Subtle documentary paper drop shadow
        val shadowed = Bitmap.createBitmap(outW + 12, outH + 14, Bitmap.Config.ARGB_8888)
        val c = Canvas(shadowed)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = 90
            colorFilter = android.graphics.PorterDuffColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN)
        }
        c.drawBitmap(sticker, 7f, 9f, shadowPaint)
        c.drawBitmap(sticker, 0f, 0f, null)
        return shadowed
    }

    fun makeAutoPngTornPaper(
        source: Bitmap,
        autoRemoveBg: Boolean = true,
        sensitivity: Int = 54,
        addTornPaperEffect: Boolean = true,
        erasedPoints: List<Pair<Float, Float>> = emptyList(),
        seed: Int = 13
    ): Bitmap {
        val maxSide = 720
        val scale = min(1f, maxSide.toFloat() / max(source.width, source.height).toFloat())
        val w = max(64, (source.width * scale).toInt())
        val h = max(64, (source.height * scale).toInt())
        val work = if (scale < 0.99f) Bitmap.createScaledBitmap(source, w, h, true) else source.copy(Bitmap.Config.ARGB_8888, true)

        val result = if (autoRemoveBg) {
            stripUniformBackdropAndOutline(
                bmp = work,
                sensitivity = sensitivity.coerceIn(18, 120),
                jaggedTornEdge = addTornPaperEffect,
                erasedPoints = erasedPoints
            )
        } else if (addTornPaperEffect) {
            applyTornPaperCutout(work, seed)
        } else {
            work.copy(Bitmap.Config.ARGB_8888, true)
        }

        if (work !== source && work !== result) {
            work.recycle()
        }
        return result
    }

    /**
     * Saves a transparent Auto-PNG bitmap permanently inside private vault storage and returns its file URI.
     */
    fun saveAutoPngToVaultFile(context: Context, bmp: Bitmap, label: String): Uri? {
        return runCatching {
            val dir = File(context.filesDir, "vault_media").apply { mkdirs() }
            val safe = label.lowercase().replace(Regex("""[^a-z0-9]+"""), "_").take(24).ifBlank { "sticker" }
            val out = File(dir, "autopng_${safe}_${System.currentTimeMillis()}.png")
            FileOutputStream(out).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (out.exists() && out.length() > 512L) Uri.fromFile(out) else null
        }.getOrNull()
    }

    private fun hasUniformBorderBackdrop(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val samples = ArrayList<Int>(48)
        for (i in 0 until 12) {
            val x = (w - 1) * i / 11
            val y = (h - 1) * i / 11
            samples.add(bmp.getPixel(x, 0))
            samples.add(bmp.getPixel(x, h - 1))
            samples.add(bmp.getPixel(0, y))
            samples.add(bmp.getPixel(w - 1, y))
        }
        val transparentCount = samples.count { Color.alpha(it) < 40 }
        if (transparentCount > samples.size * 0.5) return true

        val ref = samples.first()
        val r0 = Color.red(ref)
        val g0 = Color.green(ref)
        val b0 = Color.blue(ref)
        val similar = samples.count { c ->
            val dr = Color.red(c) - r0
            val dg = Color.green(c) - g0
            val db = Color.blue(c) - b0
            sqrt((dr * dr + dg * dg + db * db).toDouble()) < 48.0
        }
        return similar >= (samples.size * 0.68).toInt()
    }

    private fun stripUniformBackdropAndOutline(
        bmp: Bitmap,
        sensitivity: Int,
        jaggedTornEdge: Boolean,
        erasedPoints: List<Pair<Float, Float>>
    ): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        // v16.5.0 Rust Native Core fast-path (BFS + finger eraser + jagged torn-paper contour + shadow in compiled Rust)
        if (com.sarim.smotion.nativecore.SmotionRustCore.isAvailable) {
            val pad = max(12, min(w, h) / 28)
            val rustOut = com.sarim.smotion.nativecore.SmotionRustCore.stripUniformBackdropAndOutline(
                pixels = pixels,
                width = w,
                height = h,
                sensitivity = sensitivity,
                jaggedTornEdge = jaggedTornEdge,
                erasedPoints = erasedPoints,
                pad = pad
            )
            return if (rustOut != null) {
                Bitmap.createBitmap(rustOut, w + pad * 2, h + pad * 2, Bitmap.Config.ARGB_8888)
            } else {
                applyTornPaperCutout(bmp, 11)
            }
        }

        val ref = pixels[0]
        val r0 = Color.red(ref)
        val g0 = Color.green(ref)
        val b0 = Color.blue(ref)
        val refTransparent = Color.alpha(ref) < 40
        val threshSq = sensitivity * sensitivity

        val isBg = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun matchesBg(c: Int): Boolean {
            val a = Color.alpha(c)
            if (a < 32) return true
            if (refTransparent) return false
            val dr = Color.red(c) - r0
            val dg = Color.green(c) - g0
            val db = Color.blue(c) - b0
            return (dr * dr + dg * dg + db * db) < threshSq
        }

        fun enqueue(idx: Int) {
            if (!isBg[idx] && matchesBg(pixels[idx])) {
                isBg[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueue(x)
            enqueue((h - 1) * w + x)
        }
        for (y in 0 until h) {
            enqueue(y * w)
            enqueue(y * w + (w - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % w
            val y = idx / w
            if (x > 0) enqueue(idx - 1)
            if (x + 1 < w) enqueue(idx + 1)
            if (y > 0) enqueue(idx - w)
            if (y + 1 < h) enqueue(idx + w)
        }

        // Apply Finger-Touch Edge Cleaner eraser strokes
        if (erasedPoints.isNotEmpty()) {
            val brushR = max(10, min(w, h) / 18)
            val brushSq = brushR * brushR
            for ((nx, ny) in erasedPoints) {
                val cx = (nx * w).toInt().coerceIn(0, w - 1)
                val cy = (ny * h).toInt().coerceIn(0, h - 1)
                for (dy in -brushR..brushR) {
                    val py = cy + dy
                    if (py !in 0 until h) continue
                    for (dx in -brushR..brushR) {
                        val px = cx + dx
                        if (px in 0 until w && dx * dx + dy * dy <= brushSq) {
                            isBg[py * w + px] = true
                        }
                    }
                }
            }
        }

        val pad = max(12, min(w, h) / 28)
        val outW = w + pad * 2
        val outH = h + pad * 2
        val outPixels = IntArray(outW * outH)

        val fg = BooleanArray(w * h)
        var fgCount = 0
        for (i in pixels.indices) {
            if (!isBg[i] && Color.alpha(pixels[i]) >= 32) {
                fg[i] = true
                fgCount++
            }
        }
        if (fgCount < (w * h * 0.06f)) {
            return applyTornPaperCutout(bmp, 11)
        }

        val baseBorderR = max(6, (pad * 0.62f).toInt())
        val creamPaper = Color.argb(255, 248, 243, 232)
        val shadowCol = Color.argb(90, 0, 0, 0)

        if (jaggedTornEdge) {
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (!fg[y * w + x]) continue
                    val isEdge = x == 0 || y == 0 || x == w - 1 || y == h - 1 ||
                        !fg[y * w + (x - 1)] || !fg[y * w + (x + 1)] ||
                        !fg[(y - 1) * w + x] || !fg[(y + 1) * w + x]
                    if (isEdge) {
                        // Organic jagged torn-paper radius variation along the contour
                        val ripWave = sin(x * 0.24 + y * 0.19).toFloat() * 0.32f +
                            cos(x * 0.51 - y * 0.43).toFloat() * 0.22f
                        val localR = (baseBorderR * (1.0f + ripWave)).toInt().coerceIn(3, pad - 1)
                        val rSq = localR * localR
                        for (dy in -localR..localR) {
                            for (dx in -localR..localR) {
                                if (dx * dx + dy * dy <= rSq) {
                                    val ox = x + pad + dx
                                    val oy = y + pad + dy
                                    if (ox in 0 until outW && oy in 0 until outH) {
                                        outPixels[oy * outW + ox] = creamPaper
                                    }
                                    val sx = ox + 4
                                    val sy = oy + 5
                                    if (sx in 0 until outW && sy in 0 until outH && outPixels[sy * outW + sx] == 0) {
                                        outPixels[sy * outW + sx] = shadowCol
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Paint original foreground pixels cleanly on top of the torn paper border
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (fg[y * w + x]) {
                    outPixels[(y + pad) * outW + (x + pad)] = pixels[y * w + x]
                }
            }
        }

        return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
    }

    private fun applyTornPaperCutout(bmp: Bitmap, seed: Int): Bitmap {
        val pad = max(12, min(bmp.width, bmp.height) / 26)
        val outW = bmp.width + pad * 2
        val outH = bmp.height + pad * 2
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val outerPath = buildJaggedRectPath(
            left = pad * 0.22f,
            top = pad * 0.22f,
            right = outW - pad * 0.22f,
            bottom = outH - pad * 0.22f,
            jitter = pad * 0.28f,
            seed = seed
        )

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 0, 0, 0)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(pad * 0.35f, pad * 0.45f)
        canvas.drawPath(outerPath, shadowPaint)
        canvas.restore()

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 243, 232)
            style = Paint.Style.FILL
        }
        canvas.drawPath(outerPath, paperPaint)
        canvas.drawBitmap(bmp, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun buildJaggedRectPath(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        jitter: Float,
        seed: Int
    ): Path {
        val path = Path()
        val stepsX = 28
        val stepsY = 22
        fun wave(idx: Int, salt: Int): Float {
            val a = sin((idx * 1.9 + seed * 3.1 + salt).toDouble()).toFloat()
            val b = cos((idx * 4.3 + salt * 2.7).toDouble()).toFloat()
            return (a * 0.6f + b * 0.4f) * jitter
        }

        path.moveTo(left, top)
        for (i in 1..stepsX) {
            val x = left + (right - left) * i / stepsX
            path.lineTo(x, top + wave(i, 1))
        }
        for (i in 1..stepsY) {
            val y = top + (bottom - top) * i / stepsY
            path.lineTo(right + wave(i, 2), y)
        }
        for (i in 1..stepsX) {
            val x = right - (right - left) * i / stepsX
            path.lineTo(x, bottom + wave(i, 3))
        }
        for (i in 1..stepsY) {
            val y = bottom - (bottom - top) * i / stepsY
            path.lineTo(left + wave(i, 4), y)
        }
        path.close()
        return path
    }
}
