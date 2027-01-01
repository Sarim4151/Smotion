package com.sarim.smotion.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.sarim.smotion.ai.LocalScriptBrain
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.40 Hybrid Torn-Paper AI Image Studio (Lightweight for 6 GB RAM phones).
 * - Uses the user's loaded Smotion local AI model (.gguf / .litertlm) to enhance prompts
 *   and design layered torn-paper collage blueprints offline.
 * - Hybrid Mode (default): Generates high-res art online (Cloudflare FLUX / Gemini /
 *   OpenRouter / Pollinations) and stamps it with real procedural torn-paper deckled edges,
 *   archival paper grain, drop shadows, and masking tape; automatically falls back to
 *   100% offline Local-AI Torn-Paper Illustration when offline.
 * - Offline Local AI Mode: Renders instantly (< 1s, ~25 MB RAM) with zero internet.
 */
object TornPaperArtStudio {

    private const val TAG = "TornPaperArtStudio"

    const val TORN_PAPER_STYLE_DIRECTIVE =
        "Handmade torn-paper collage documentary illustration (Vox editorial style), layered deckled archival paper cutouts, tactile kraft and cream paper textures, subtle ink halftone shading, dramatic studio shadow, clean focal subject, no text, no watermark"

    data class CollageLayer(
        val shape: String,
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val hex: String,
        val rotDeg: Float = 0f
    )

    data class CollageBlueprint(
        val skyHex: String,
        val paperHex: String,
        val accentHex: String,
        val stampTitle: String,
        val subLabel: String,
        val layers: List<CollageLayer>
    )

    data class StudioArtResult(
        val uri: Uri,
        val sourceLabel: String,
        val usedOfflineFallback: Boolean
    )

    fun buildDefaultTornPaperPrompt(rawTopic: String): String {
        val clean = rawTopic.trim().ifBlank { "vintage documentary mystery scene" }
        return if (clean.contains("torn paper", ignoreCase = true) || clean.contains("collage", ignoreCase = true)) {
            clean
        } else {
            "$clean, torn-paper collage cutout style, archival kraft texture, bold documentary lighting"
        }
    }

    suspend fun enhancePromptWithLocalAi(
        brain: LocalScriptBrain,
        modelFilePath: String?,
        rawTopic: String
    ): String = withContext(Dispatchers.IO) {
        val topic = rawTopic.trim().ifBlank { "vintage documentary mystery scene" }
        if (!modelFilePath.isNullOrBlank()) {
            val sys = """
                You are an art director for a torn-paper collage documentary channel.
                Return ONLY a JSON object: {"prompt":"..."}
                Expand the user's topic into one vivid 25-40 word image prompt describing the main subject, setting, torn-paper cutout textures, archival colors, and dramatic lighting. No text or watermarks in image.
            """.trimIndent()
            val raw = runCatching {
                brain.runQuickLocalJson(modelFilePath, sys, "Topic: $topic", maxTokens = 160)
            }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val extracted = extractJsonField(raw, "prompt")
                if (!extracted.isNullOrBlank() && extracted.length >= 12) {
                    SmotionLogStore.i(TAG, "Enhanced prompt via local AI (${extracted.length} chars)")
                    return@withContext extracted.trim()
                }
            }
        }
        buildDefaultTornPaperPrompt(topic)
    }

    suspend fun generateTornPaperArt(
        context: Context,
        brain: LocalScriptBrain,
        modelFilePath: String?,
        prompt: String,
        offlineOnly: Boolean = false,
        openRouterApiKey: String = "",
        geminiApiKey: String = "",
        cloudflareAccountId: String = "",
        cloudflareApiToken: String = ""
    ): StudioArtResult? = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().ifBlank { "vintage documentary mystery scene" }
        val seed = abs(cleanPrompt.hashCode()) + 37

        // 1. Online Hybrid Path (fast, high-res AI art + real procedural torn-paper cutout finish)
        if (!offlineOnly) {
            val online = runCatching {
                AiImageGenerator.generateDocumentaryArt(
                    context = context,
                    prompt = cleanPrompt,
                    openRouterApiKey = openRouterApiKey,
                    geminiApiKey = geminiApiKey,
                    cloudflareAccountId = cloudflareAccountId,
                    cloudflareApiToken = cloudflareApiToken,
                    styleDirective = TORN_PAPER_STYLE_DIRECTIVE
                )
            }.getOrNull()

            if (online != null) {
                val styledUri = runCatching {
                    context.contentResolver.openInputStream(online.uri)?.use { inp ->
                        BitmapFactory.decodeStream(inp)
                    }?.let { bmp ->
                        val finished = applyTornPaperFinish(bmp, seed)
                        if (finished !== bmp) bmp.recycle()
                        saveStudioPng(context, finished).also { finished.recycle() }
                    }
                }.getOrNull()

                if (styledUri != null) {
                    return@withContext StudioArtResult(
                        uri = styledUri,
                        sourceLabel = "${online.sourceLabel} + Torn-Paper Finish",
                        usedOfflineFallback = false
                    )
                }
                return@withContext StudioArtResult(
                    uri = online.uri,
                    sourceLabel = online.sourceLabel,
                    usedOfflineFallback = false
                )
            }
        }

        // 2. 100% Offline Local-AI Torn-Paper Collage Blueprint -> Procedural Cutout PNG
        var llmJson: String? = null
        var usedLocalModel = false
        if (!modelFilePath.isNullOrBlank()) {
            val sys = """
                Design a torn-paper collage illustration blueprint for the topic.
                Return ONLY valid JSON:
                {"skyHex":"#1B263B","paperHex":"#F3E9D2","accentHex":"#D94E34","stampTitle":"SHORT TITLE","subLabel":"SUBTITLE","layers":[{"shape":"mountain|city|ocean|plane|rocket|planet|person|forest|document|money|lightning|clock|ship|burst|circle|rect|triangle","x":0.5,"y":0.5,"w":0.4,"h":0.4,"hex":"#2B3A4A","rot":0}]}
                Include 4 to 7 layers sorted back-to-front. Coordinates x,y,w,h are 0.0 to 1.0.
            """.trimIndent()
            llmJson = runCatching {
                brain.runQuickLocalJson(modelFilePath, sys, "Topic: $cleanPrompt", maxTokens = 360)
            }.getOrNull()
            usedLocalModel = !llmJson.isNullOrBlank()
        }

        val blueprint = parseCollageBlueprint(llmJson, cleanPrompt)
        val rawBmp = renderCollageBlueprint(blueprint, width = 1024, height = 1024, seed = seed)
        val finishedBmp = applyTornPaperFinish(rawBmp, seed)
        if (finishedBmp !== rawBmp) rawBmp.recycle()
        val savedUri = saveStudioPng(context, finishedBmp)
        finishedBmp.recycle()

        if (savedUri == null) return@withContext null
        val label = if (usedLocalModel) {
            "Local AI Torn-Paper Collage (Offline)"
        } else {
            "Offline Torn-Paper Collage Studio"
        }
        StudioArtResult(uri = savedUri, sourceLabel = label, usedOfflineFallback = true)
    }

    /** Pure-Kotlin parser (100% JVM unit-test safe) that converts Local LLM JSON or keyword prompt into a valid CollageBlueprint. */
    fun parseCollageBlueprint(rawJson: String?, fallbackPrompt: String): CollageBlueprint {
        val fallback = buildHeuristicBlueprint(fallbackPrompt)
        if (rawJson.isNullOrBlank()) return fallback
        return runCatching {
            val cleaned = rawJson.replace(Regex("<think>[\\s\\S]*?</think>"), "")
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start < 0 || end <= start) return fallback
            val jsonParser = Json { isLenient = true; ignoreUnknownKeys = true }
            val obj = jsonParser.parseToJsonElement(cleaned.substring(start, end + 1)).jsonObject
            fun strField(key: String): String = obj[key]?.jsonPrimitive?.contentOrNull.orEmpty()
            val sky = sanitizeHex(strField("skyHex"), fallback.skyHex)
            val paper = sanitizeHex(strField("paperHex"), fallback.paperHex)
            val accent = sanitizeHex(strField("accentHex"), fallback.accentHex)
            val title = strField("stampTitle").trim().take(24).ifBlank { fallback.stampTitle }
            val sub = strField("subLabel").trim().take(34).ifBlank { fallback.subLabel }

            val arr = obj["layers"]?.jsonArray
            val parsedLayers = mutableListOf<CollageLayer>()
            if (arr != null) {
                for (i in 0 until min(arr.size, 8)) {
                    val item = runCatching { arr[i].jsonObject }.getOrNull() ?: continue
                    val shape = item["shape"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().lowercase().ifBlank { "rect" }
                    val x = (item["x"]?.jsonPrimitive?.doubleOrNull ?: 0.5).toFloat().coerceIn(0.05f, 0.95f)
                    val y = (item["y"]?.jsonPrimitive?.doubleOrNull ?: 0.5).toFloat().coerceIn(0.05f, 0.95f)
                    val w = (item["w"]?.jsonPrimitive?.doubleOrNull ?: 0.35).toFloat().coerceIn(0.08f, 0.95f)
                    val h = (item["h"]?.jsonPrimitive?.doubleOrNull ?: 0.35).toFloat().coerceIn(0.08f, 0.95f)
                    val hex = sanitizeHex(item["hex"]?.jsonPrimitive?.contentOrNull.orEmpty(), fallback.accentHex)
                    val rot = (item["rot"]?.jsonPrimitive?.doubleOrNull ?: 0.0).toFloat().coerceIn(-45f, 45f)
                    parsedLayers += CollageLayer(shape, x, y, w, h, hex, rot)
                }
            }
            if (parsedLayers.size < 2) {
                fallback.copy(skyHex = sky, paperHex = paper, accentHex = accent, stampTitle = title, subLabel = sub)
            } else {
                CollageBlueprint(sky, paper, accent, title, sub, parsedLayers)
            }
        }.getOrDefault(fallback)
    }

    private fun buildHeuristicBlueprint(prompt: String): CollageBlueprint {
        val low = prompt.lowercase()
        val words = prompt.replace(Regex("[^A-Za-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
        val stamp = words.take(3).joinToString(" ").uppercase().ifBlank { "ARCHIVE FILE" }.take(22)
        val sub = words.drop(3).take(5).joinToString(" ").ifBlank { "TORN-PAPER EDITION" }.take(32)

        val isSpace = listOf("space", "planet", "mars", "moon", "rocket", "galaxy", "star", "nasa", "gravity", "black hole").any { low.contains(it) }
        val isMystery = listOf("cooper", "mystery", "crime", "fbi", "vanished", "secret", "ghost", "night", "dark", "hijack", "ransom").any { low.contains(it) }
        val isOcean = listOf("ocean", "sea", "ship", "titanic", "trench", "mariana", "water", "island", "river").any { low.contains(it) }
        val isFlight = listOf("plane", "boeing", "flight", "jet", "parachute", "sky", "pilot", "tibet", "window").any { low.contains(it) }
        val isMyth = listOf("zeus", "myth", "god", "ancient", "rome", "temple", "greek", "nyx", "flood", "bronze").any { low.contains(it) }

        val sky = when {
            isSpace -> "#0D1321"
            isMystery -> "#1B263B"
            isOcean -> "#133C55"
            isMyth -> "#2D1E17"
            else -> "#23395B"
        }
        val paper = if (isSpace) "#EAE4D3" else "#F4ECD8"
        val accent = when {
            isMystery -> "#C83E37"
            isSpace -> "#F4A261"
            isMyth -> "#D4A34A"
            else -> "#E05A47"
        }

        val layers = mutableListOf<CollageLayer>()
        // Backdrop torn paper strip
        layers += CollageLayer("rect", 0.50f, 0.52f, 0.84f, 0.78f, paper, -1.5f)
        if (isSpace) {
            layers += CollageLayer("planet", 0.68f, 0.34f, 0.34f, 0.34f, accent, -8f)
            layers += CollageLayer("rocket", 0.34f, 0.52f, 0.24f, 0.42f, "#264653", 18f)
            layers += CollageLayer("burst", 0.28f, 0.72f, 0.22f, 0.22f, "#E76F51", 0f)
        } else if (isFlight) {
            layers += CollageLayer("mountain", 0.50f, 0.76f, 0.88f, 0.34f, "#2C3E50", 0f)
            layers += CollageLayer("forest", 0.50f, 0.84f, 0.86f, 0.24f, "#1E3A2F", 0f)
            layers += CollageLayer("plane", 0.46f, 0.34f, 0.52f, 0.24f, "#33415C", -7f)
            layers += CollageLayer("person", 0.68f, 0.58f, 0.16f, 0.24f, accent, 8f)
        } else if (isOcean) {
            layers += CollageLayer("circle", 0.74f, 0.28f, 0.24f, 0.24f, "#E9C46A", 0f)
            layers += CollageLayer("ship", 0.48f, 0.50f, 0.46f, 0.26f, "#2B2D42", -3f)
            layers += CollageLayer("ocean", 0.50f, 0.76f, 0.90f, 0.34f, "#1D4E89", 0f)
        } else if (isMystery) {
            layers += CollageLayer("document", 0.38f, 0.48f, 0.42f, 0.50f, "#E6D8B8", -5f)
            layers += CollageLayer("person", 0.64f, 0.54f, 0.34f, 0.46f, "#1F2937", 2f)
            layers += CollageLayer("money", 0.30f, 0.72f, 0.26f, 0.16f, "#3A7D44", -12f)
            layers += CollageLayer("burst", 0.72f, 0.28f, 0.22f, 0.22f, accent, 10f)
        } else if (isMyth) {
            layers += CollageLayer("circle", 0.50f, 0.36f, 0.40f, 0.40f, accent, 0f)
            layers += CollageLayer("mountain", 0.50f, 0.74f, 0.88f, 0.36f, "#4A3728", 0f)
            layers += CollageLayer("lightning", 0.58f, 0.42f, 0.22f, 0.46f, "#F4D35E", 6f)
        } else {
            layers += CollageLayer("circle", 0.66f, 0.36f, 0.34f, 0.34f, accent, 0f)
            layers += CollageLayer("city", 0.50f, 0.72f, 0.84f, 0.34f, "#2B3A4A", 0f)
            layers += CollageLayer("document", 0.36f, 0.46f, 0.34f, 0.40f, "#E9DFC8", -6f)
            layers += CollageLayer("clock", 0.66f, 0.36f, 0.22f, 0.22f, "#1D3557", 0f)
        }

        return CollageBlueprint(sky, paper, accent, stamp, sub, layers)
    }

    private fun renderCollageBlueprint(
        bp: CollageBlueprint,
        width: Int,
        height: Int,
        seed: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Background sky / mat board
        canvas.drawColor(parseColorSafe(bp.skyHex, Color.rgb(27, 38, 59)))

        // Subtle halftone grid dots on background
        paint.color = Color.argb(26, 255, 250, 235)
        val step = width / 28
        for (gx in step / 2 until width step step) {
            for (gy in step / 2 until height step step) {
                canvas.drawCircle(gx.toFloat(), gy.toFloat(), 2.2f, paint)
            }
        }

        // 2. Draw each torn-paper cutout layer with soft drop shadow & deckled white edge
        bp.layers.forEachIndexed { idx, layer ->
            val cx = layer.x * width
            val cy = layer.y * height
            val lw = layer.w * width
            val lh = layer.h * height
            val path = buildShapePath(layer.shape, lw, lh, seed + idx * 97)

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(layer.rotDeg)

            // Paper drop shadow
            canvas.save()
            canvas.translate(8f, 11f)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(72, 10, 8, 6)
            canvas.drawPath(path, paint)
            canvas.restore()

            // Deckled cream paper backing border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 9f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = Color.rgb(246, 240, 224)
            canvas.drawPath(path, paint)

            // Main colored paper fill
            paint.style = Paint.Style.FILL
            paint.color = parseColorSafe(layer.hex, Color.rgb(200, 62, 55))
            canvas.drawPath(path, paint)

            // Inner editorial ink outline
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.argb(120, 20, 18, 15)
            canvas.drawPath(path, paint)

            canvas.restore()
        }

        // 3. Torn archival label strip at bottom
        val stripRect = RectF(width * 0.12f, height * 0.79f, width * 0.88f, height * 0.91f)
        val stripPath = buildTornRectPath(stripRect, seed + 511, amp = 7f)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(80, 0, 0, 0)
        canvas.save()
        canvas.translate(5f, 7f)
        canvas.drawPath(stripPath, paint)
        canvas.restore()

        paint.color = Color.rgb(250, 244, 228)
        canvas.drawPath(stripPath, paint)

        paint.color = Color.rgb(24, 22, 20)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        paint.textSize = width * 0.044f
        canvas.drawText(bp.stampTitle, width * 0.5f, height * 0.855f, paint)

        paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        paint.textSize = width * 0.022f
        paint.color = parseColorSafe(bp.accentHex, Color.rgb(200, 62, 55))
        canvas.drawText(bp.subLabel.uppercase(), width * 0.5f, height * 0.892f, paint)

        return bmp
    }

    /**
     * Stamps ANY bitmap (online AI image OR offline collage) with real procedural torn-paper
     * jagged edges, cream deckled border, drop shadow, archival paper fiber grain, and masking tape.
     */
    fun applyTornPaperFinish(source: Bitmap, seed: Int): Bitmap {
        val w = source.width.coerceIn(512, 1280)
        val h = source.height.coerceIn(512, 1280)
        val scaled = if (source.width != w || source.height != h) {
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = min(w, h) * 0.045f
        val innerRect = RectF(pad, pad, w - pad, h - pad)
        val outerRect = RectF(pad - 9f, pad - 9f, w - pad + 9f, h - pad + 9f)
        val tornInner = buildTornRectPath(innerRect, seed, amp = 8.5f)
        val tornOuter = buildTornRectPath(outerRect, seed + 13, amp = 9.5f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Soft drop shadow underneath the torn paper sheet
        canvas.save()
        canvas.translate(8f, 10f)
        paint.color = Color.argb(95, 12, 10, 8)
        canvas.drawPath(tornOuter, paint)
        canvas.restore()

        // 2. Deckled cream paper backing rim
        paint.color = Color.rgb(245, 238, 220)
        canvas.drawPath(tornOuter, paint)

        // 3. Clip & draw the artwork inside the jagged torn silhouette
        val layerId = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        canvas.drawPath(tornInner, paint)
        paint.xfermode = null
        canvas.restoreToCount(layerId)

        // 4. Subtle archival paper grain overlay (lightweight deterministic speckles)
        var s = seed * 1664525 + 1013904223
        val grainDark = Paint().apply { color = Color.argb(18, 30, 22, 14) }
        val grainLight = Paint().apply { color = Color.argb(20, 255, 250, 236) }
        repeat(650) {
            s = s * 1664525 + 1013904223
            val gx = ((s ushr 16) and 0x7FFF) / 32767f * w
            s = s * 1664525 + 1013904223
            val gy = ((s ushr 16) and 0x7FFF) / 32767f * h
            canvas.drawRect(gx, gy, gx + 2.2f, gy + 2.2f, if (it % 2 == 0) grainDark else grainLight)
        }

        // 5. Translucent archival masking tape strips on top-left & top-right corners
        drawMaskingTape(canvas, w * 0.14f, pad + 6f, w * 0.18f, h * 0.048f, -24f)
        drawMaskingTape(canvas, w * 0.86f, pad + 6f, w * 0.18f, h * 0.048f, 22f)

        if (scaled !== source) scaled.recycle()
        return out
    }

    private fun drawMaskingTape(canvas: Canvas, cx: Float, cy: Float, tw: Float, th: Float, deg: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(deg)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(175, 236, 223, 186)
        canvas.drawRect(-tw / 2f, -th / 2f, tw / 2f, th / 2f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f
        p.color = Color.argb(70, 140, 122, 86)
        canvas.drawRect(-tw / 2f, -th / 2f, tw / 2f, th / 2f, p)
        canvas.restore()
    }

    private fun buildTornRectPath(rect: RectF, seed: Int, amp: Float): Path {
        val path = Path()
        val steps = 28
        fun jitter(idx: Int): Float {
            val h = sin((idx * 12.9898 + seed * 0.713) * 4.31) * 43758.5453
            return ((h - kotlin.math.floor(h)).toFloat() - 0.5f) * 2f * amp
        }
        path.moveTo(rect.left, rect.top)
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            path.lineTo(rect.left + rect.width() * t, rect.top + jitter(i))
        }
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            path.lineTo(rect.right + jitter(steps + i), rect.top + rect.height() * t)
        }
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            path.lineTo(rect.right - rect.width() * t, rect.bottom + jitter(steps * 2 + i))
        }
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            path.lineTo(rect.left + jitter(steps * 3 + i), rect.bottom - rect.height() * t)
        }
        path.close()
        return path
    }

    private fun buildShapePath(shape: String, w: Float, h: Float, seed: Int): Path {
        val hw = w / 2f
        val hh = h / 2f
        return when (shape) {
            "circle", "planet", "clock" -> {
                val p = Path()
                val n = 24
                val rx = hw
                val ry = hh
                for (i in 0 until n) {
                    val a = (2.0 * PI * i) / n
                    val j = 1f + sin(i * 3.7 + seed).toFloat() * 0.04f
                    val px = cos(a).toFloat() * rx * j
                    val py = sin(a).toFloat() * ry * j
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
                p
            }
            "triangle", "mountain" -> Path().apply {
                moveTo(-hw, hh)
                lineTo(-hw * 0.32f, -hh * 0.65f)
                lineTo(0f, -hh * 0.20f)
                lineTo(hw * 0.34f, -hh)
                lineTo(hw, hh)
                close()
            }
            "forest" -> Path().apply {
                moveTo(-hw, hh)
                val trees = 7
                for (i in 0 until trees) {
                    val x0 = -hw + (w * i / trees)
                    val xm = x0 + (w / trees) * 0.5f
                    val x1 = x0 + (w / trees)
                    lineTo(xm, -hh * (0.65f + (i % 3) * 0.16f))
                    lineTo(x1, hh * 0.35f)
                }
                lineTo(hw, hh)
                close()
            }
            "city" -> Path().apply {
                moveTo(-hw, hh)
                val b = 6
                val bw = w / b
                val heights = floatArrayOf(0.55f, 0.92f, 0.68f, 1.0f, 0.74f, 0.58f)
                for (i in 0 until b) {
                    val x0 = -hw + i * bw
                    val topY = hh - h * heights[i % heights.size]
                    lineTo(x0, topY)
                    lineTo(x0 + bw * 0.88f, topY)
                    lineTo(x0 + bw * 0.88f, hh * 0.45f)
                }
                lineTo(hw, hh)
                close()
            }
            "ocean" -> Path().apply {
                moveTo(-hw, hh)
                val waves = 10
                for (i in 0..waves) {
                    val t = i / waves.toFloat()
                    val wy = -hh * 0.55f + sin(t * PI * 4.0).toFloat() * hh * 0.22f
                    lineTo(-hw + w * t, wy)
                }
                lineTo(hw, hh)
                close()
            }
            "plane" -> Path().apply {
                moveTo(-hw, 0f)
                lineTo(hw * 0.65f, -hh * 0.22f)
                lineTo(hw, 0f)
                lineTo(hw * 0.65f, hh * 0.22f)
                lineTo(hw * 0.05f, hh * 0.20f)
                lineTo(-hw * 0.25f, hh)
                lineTo(-hw * 0.45f, hh)
                lineTo(-hw * 0.25f, hh * 0.20f)
                lineTo(-hw * 0.78f, hh * 0.22f)
                lineTo(-hw, hh * 0.60f)
                lineTo(-hw * 0.92f, 0f)
                lineTo(-hw, -hh * 0.60f)
                lineTo(-hw * 0.75f, -hh * 0.20f)
                lineTo(-hw * 0.25f, -hh * 0.20f)
                lineTo(-hw * 0.45f, -hh)
                lineTo(-hw * 0.25f, -hh)
                lineTo(hw * 0.05f, -hh * 0.20f)
                close()
            }
            "rocket" -> Path().apply {
                moveTo(0f, -hh)
                lineTo(hw * 0.45f, -hh * 0.25f)
                lineTo(hw * 0.45f, hh * 0.55f)
                lineTo(hw, hh)
                lineTo(hw * 0.35f, hh * 0.80f)
                lineTo(-hw * 0.35f, hh * 0.80f)
                lineTo(-hw, hh)
                lineTo(-hw * 0.45f, hh * 0.55f)
                lineTo(-hw * 0.45f, -hh * 0.25f)
                close()
            }
            "person" -> Path().apply {
                addCircle(0f, -hh * 0.58f, min(hw, hh) * 0.36f, Path.Direction.CW)
                moveTo(-hw * 0.72f, hh)
                lineTo(-hw * 0.58f, -hh * 0.12f)
                lineTo(hw * 0.58f, -hh * 0.12f)
                lineTo(hw * 0.72f, hh)
                close()
            }
            "ship" -> Path().apply {
                moveTo(-hw * 0.85f, hh * 0.2f)
                lineTo(hw * 0.95f, hh * 0.2f)
                lineTo(hw * 0.65f, hh)
                lineTo(-hw * 0.65f, hh)
                close()
                moveTo(-hw * 0.35f, hh * 0.2f)
                lineTo(-hw * 0.35f, -hh * 0.55f)
                lineTo(hw * 0.25f, -hh * 0.55f)
                lineTo(hw * 0.25f, hh * 0.2f)
                close()
            }
            "lightning" -> Path().apply {
                moveTo(hw * 0.2f, -hh)
                lineTo(-hw * 0.55f, hh * 0.05f)
                lineTo(0f, hh * 0.05f)
                lineTo(-hw * 0.25f, hh)
                lineTo(hw * 0.60f, -hh * 0.10f)
                lineTo(hw * 0.05f, -hh * 0.10f)
                close()
            }
            "burst" -> Path().apply {
                val spikes = 12
                for (i in 0 until spikes * 2) {
                    val a = (PI * i) / spikes
                    val r = if (i % 2 == 0) 1.0f else 0.54f
                    val px = cos(a).toFloat() * hw * r
                    val py = sin(a).toFloat() * hh * r
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            else -> buildTornRectPath(RectF(-hw, -hh, hw, hh), seed, amp = 5f)
        }
    }

    private val lenientJson = Json { isLenient = true; ignoreUnknownKeys = true }

    private fun extractJsonField(raw: String, key: String): String? {
        return runCatching {
            val cleaned = raw.replace(Regex("<think>[\\s\\S]*?</think>"), "")
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            lenientJson.parseToJsonElement(cleaned.substring(start, end + 1)).jsonObject[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun sanitizeHex(candidate: String?, fallback: String): String {
        val c = candidate?.trim() ?: return fallback
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(c)) c else fallback
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
    }

    private fun saveStudioPng(context: Context, bmp: Bitmap): Uri? {
        return runCatching {
            val dir = File(context.filesDir, "smotion_torn_art").apply { mkdirs() }
            val outFile = File(dir, "torn_art_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            Uri.fromFile(outFile)
        }.onFailure { t ->
            SmotionLogStore.e(TAG, "Failed to save torn-paper PNG", t)
        }.getOrNull()
    }
}
