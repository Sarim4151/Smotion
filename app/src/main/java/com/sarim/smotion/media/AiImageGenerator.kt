package com.sarim.smotion.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * v10.27.5 In-App AI Image Generator for Smotion Studio.
 * 1) Direct Google Gemini API native image generation (gemini-2.5-flash-image / Imagen 4) when Gemini API key is set.
 * 2) Fixed OpenRouter Image Generation (google/gemini-2.5-flash-image GA + FLUX image-only modality).
 * 3) Free keyless Pollinations AI fallback.
 */
object AiImageGenerator {

    private const val TAG = "AiImageGenerator"

    data class GeneratedAssetResult(
        val uri: Uri,
        val sourceLabel: String
    )

    /** Returns a cohesive episode-wide visual style bible matched to the script's detected domain. */
    fun styleDirectiveForDomain(domain: com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain): String = when (domain) {
        com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE ->
            "Clean editorial science documentary illustration (Vox style), deep slate navy and crisp chalk accents, precise technical ink lines, studio lighting, no text, no watermark"
        com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE ->
            "Dramatic classical oil-and-gold-leaf mythological illustration, chiaroscuro lighting, rich ancient parchment texture, painterly detail, no text, no watermark"
        com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO ->
            "Bold vintage inked graphic-novel panel illustration, crisp ink linework, subtle halftone shading, dramatic rim light, no speech bubbles, no text, no watermark"
        com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.TRUE_CRIME ->
            "Atmospheric noir documentary archive illustration, desaturated slate shadows, subtle warm desk lamp highlight, tactile paper texture, no text, no watermark"
        com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.GEOPOLITICS_ECONOMICS ->
            "Modern editorial magazine collage illustration (Economist and Vox style), muted slate and warm amber palette, crisp architectural ink lines, no text, no watermark"
        com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.TECH_AI_STARTUP ->
            "Sleek editorial tech-magazine illustration (Wired and Vox style), dark slate glass lighting with crisp electric cyan accents, minimal clean composition, no text, no watermark"
        else ->
            "Vintage documentary paper-collage editorial illustration, warm archival parchment tones, crisp woodcut ink etching details, no text, no watermark"
    }

    suspend fun generateDocumentaryArt(
        context: Context,
        prompt: String,
        openRouterApiKey: String = "",
        geminiApiKey: String = "",
        cloudflareAccountId: String = "",
        cloudflareApiToken: String = "",
        styleDirective: String = ""
    ): GeneratedAssetResult? = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().ifBlank { "vintage historical archive illustration" }
        val artStyle = styleDirective.trim().ifBlank {
            "Vintage documentary paper-collage editorial illustration, warm archival parchment tones, crisp ink etching details, no text, no watermark"
        }
        val styledPrompt = "$artStyle: $cleanPrompt"

        // 0. 100% Free Cloudflare Workers AI (FLUX.1-schnell — 10,000 free Neurons/day, ~170 images/day)
        if (cloudflareAccountId.isNotBlank() && cloudflareApiToken.isNotBlank()) {
            val cfBytes = tryCloudflareFluxImage(styledPrompt, cloudflareAccountId.trim(), cloudflareApiToken.trim())
            if (cfBytes != null) {
                val saved = saveValidatedPng(context, cfBytes)
                if (saved != null) {
                    return@withContext GeneratedAssetResult(saved, "Cloudflare Free FLUX")
                }
            }
        }

        // 1. Direct Google Gemini API (Nano Banana / gemini-2.5-flash-image + Imagen fallback)
        if (geminiApiKey.isNotBlank()) {
            val geminiBytes = tryGeminiDirectImage(styledPrompt, geminiApiKey.trim())
            if (geminiBytes != null) {
                val saved = saveValidatedPng(context, geminiBytes)
                if (saved != null) {
                    return@withContext GeneratedAssetResult(saved, "Gemini AI Art")
                }
            }
        }

        // 2. OpenRouter Image Generation (fixed GA model IDs & image-only modality for FLUX)
        if (openRouterApiKey.isNotBlank()) {
            val orBytes = tryOpenRouterImage(styledPrompt, openRouterApiKey.trim())
            if (orBytes != null) {
                val saved = saveValidatedPng(context, orBytes)
                if (saved != null) {
                    return@withContext GeneratedAssetResult(saved, "OpenRouter AI Art")
                }
            }
        }

        // 3. Free keyless Pollinations AI fallback
        val freeBytes = tryPollinationsImage(styledPrompt)
        if (freeBytes != null) {
            val saved = saveValidatedPng(context, freeBytes)
            if (saved != null) {
                return@withContext GeneratedAssetResult(saved, "Free AI Art")
            }
        }

        null
    }

    private fun tryCloudflareFluxImage(prompt: String, accountId: String, apiToken: String): ByteArray? {
        return try {
            val payload = JSONObject().apply {
                put("prompt", prompt.take(2048))
                put("steps", 4)
            }
            val url = "https://api.cloudflare.com/client/v4/accounts/$accountId/ai/run/@cf/black-forest-labs/flux-1-schnell"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 90000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $apiToken")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(180) }.getOrNull().orEmpty()
                SmotionLogStore.w(TAG, "Cloudflare FLUX returned HTTP $code: $err")
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val b64 = JSONObject(body).optJSONObject("result")?.optString("image", "")
            if (!b64.isNullOrBlank()) {
                SmotionLogStore.i(TAG, "Generated free image via Cloudflare Workers AI (FLUX.1-schnell)")
                Base64.decode(b64, Base64.DEFAULT)
            } else null
        } catch (t: Throwable) {
            SmotionLogStore.w(TAG, "Cloudflare FLUX image generation failed", t)
            null
        }
    }

    private fun tryGeminiDirectImage(prompt: String, apiKey: String): ByteArray? {
        // 1a. Native Gemini 2.5 Flash Image (Nano Banana) via generateContent
        val geminiModels = listOf("gemini-2.5-flash-image", "gemini-2.0-flash-exp-image-generation")
        for (model in geminiModels) {
            try {
                val payload = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().apply {
                            put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                        }
                    ))
                    put("generationConfig", JSONObject().apply {
                        put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
                    })
                }
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 90000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("x-goog-api-key", apiKey)
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(180) }.getOrNull().orEmpty()
                    SmotionLogStore.w(TAG, "Gemini direct image $model returned HTTP $code: $err")
                    conn.disconnect()
                    continue
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val extracted = extractImageBytesFromGemini(body)
                if (extracted != null) {
                    SmotionLogStore.i(TAG, "Generated image via Gemini direct API ($model)")
                    return extracted
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Gemini direct image $model failed", t)
            }
        }

        // 1b. Imagen 4 Fast / Imagen 3 fallback via :predict
        val imagenModels = listOf("imagen-4.0-fast-generate-001", "imagen-3.0-generate-002")
        for (model in imagenModels) {
            try {
                val payload = JSONObject().apply {
                    put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
                    put("parameters", JSONObject().put("sampleCount", 1))
                }
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:predict"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 90000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("x-goog-api-key", apiKey)
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(180) }.getOrNull().orEmpty()
                    SmotionLogStore.w(TAG, "Gemini Imagen $model returned HTTP $code: $err")
                    conn.disconnect()
                    continue
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val preds = JSONObject(body).optJSONArray("predictions")
                val b64 = preds?.optJSONObject(0)?.optString("bytesBase64Encoded", "")
                if (!b64.isNullOrBlank()) {
                    SmotionLogStore.i(TAG, "Generated image via Gemini Imagen ($model)")
                    return Base64.decode(b64, Base64.DEFAULT)
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Gemini Imagen $model failed", t)
            }
        }
        return null
    }

    private fun extractImageBytesFromGemini(jsonBody: String): ByteArray? {
        val candidates = JSONObject(jsonBody).optJSONArray("candidates") ?: return null
        for (i in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(i)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
            for (p in 0 until parts.length()) {
                val part = parts.optJSONObject(p) ?: continue
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
                val b64 = inline.optString("data", "")
                if (b64.isNotBlank()) {
                    return runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                }
            }
        }
        return null
    }

    private fun tryOpenRouterImage(prompt: String, apiKey: String): ByteArray? {
        // Pair of (modelId, imageOnlyModality)
        val models = listOf(
            "google/gemini-2.5-flash-image" to false,
            "black-forest-labs/flux.2-klein" to true
        )
        for ((model, imageOnly) in models) {
            try {
                val modalities = JSONArray().put("image").apply { if (!imageOnly) put("text") }
                val payload = JSONObject().apply {
                    put("model", model)
                    put("modalities", modalities)
                    put("messages", JSONArray().put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        }
                    ))
                }
                val conn = (URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 90000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $apiKey")
                    setRequestProperty("HTTP-Referer", "https://github.com/Sarim4151/Smotion")
                    setRequestProperty("X-Title", "Smotion Studio")
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(180) }.getOrNull().orEmpty()
                    SmotionLogStore.w(TAG, "OpenRouter image $model returned HTTP $code: $err")
                    conn.disconnect()
                    continue
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val extracted = extractImageBytesFromOpenRouter(body)
                if (extracted != null) {
                    SmotionLogStore.i(TAG, "Generated image via OpenRouter ($model)")
                    return extracted
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "OpenRouter image model $model failed", t)
            }
        }
        return null
    }

    private fun extractImageBytesFromOpenRouter(jsonBody: String): ByteArray? {
        val root = JSONObject(jsonBody)
        val choices = root.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val msg = choices.getJSONObject(0).optJSONObject("message") ?: return null

        // Standard OpenRouter image array: message.images[0].image_url.url
        val images = msg.optJSONArray("images")
        if (images != null && images.length() > 0) {
            val first = images.optJSONObject(0)
            val urlStr = first?.optJSONObject("image_url")?.optString("url")
                ?: first?.optString("url")
            if (!urlStr.isNullOrBlank()) {
                return decodeDataOrHttpUrl(urlStr)
            }
        }

        // Fallback: check content for data URI or URL
        val content = msg.optString("content", "")
        val dataIdx = content.indexOf("data:image/")
        if (dataIdx >= 0) {
            val endIdx = content.indexOfAny(charArrayOf(')', '"', '\'', ' ', '\n'), startIndex = dataIdx)
                .let { if (it < 0) content.length else it }
            return decodeDataOrHttpUrl(content.substring(dataIdx, endIdx))
        }
        return null
    }

    private fun decodeDataOrHttpUrl(urlStr: String): ByteArray? {
        return try {
            if (urlStr.startsWith("data:image/")) {
                val b64 = urlStr.substringAfter("base64,", "")
                if (b64.isNotBlank()) Base64.decode(b64, Base64.DEFAULT) else null
            } else if (urlStr.startsWith("http")) {
                downloadBytes(urlStr)
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun tryPollinationsImage(prompt: String): ByteArray? {
        return try {
            val encoded = URLEncoder.encode(prompt, "UTF-8").replace("+", "%20")
            val seed = (System.currentTimeMillis() % 99999L).toInt()
            val url = "https://image.pollinations.ai/prompt/$encoded?width=1024&height=1024&nologo=true&seed=$seed"
            downloadBytes(url)
        } catch (t: Throwable) {
            SmotionLogStore.w(TAG, "Pollinations AI image generation failed", t)
            null
        }
    }

    private fun downloadBytes(urlStr: String): ByteArray? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SmotionStudio/10.27")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun saveValidatedPng(context: Context, bytes: ByteArray): Uri? {
        if (bytes.size < 1024) return null
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val dir = File(context.filesDir, "ai_generated_assets").apply { mkdirs() }
        val out = File(dir, "ai_${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bmp.recycle()
        return Uri.fromFile(out)
    }
}
