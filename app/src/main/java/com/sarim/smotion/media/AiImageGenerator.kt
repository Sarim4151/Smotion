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
 * v10.23 In-App AI Image Generator for Smotion Studio.
 * Generates custom archival paper-collage documentary illustrations directly into any asset slot:
 * 1) Uses OpenRouter Image Generation when the user has an OpenRouter API key configured.
 * 2) Falls back to 100% free keyless Pollinations AI image generation so every creator can use it immediately.
 */
object AiImageGenerator {

    private const val TAG = "AiImageGenerator"

    data class GeneratedAssetResult(
        val uri: Uri,
        val sourceLabel: String
    )

    suspend fun generateDocumentaryArt(
        context: Context,
        prompt: String,
        openRouterApiKey: String = ""
    ): GeneratedAssetResult? = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().ifBlank { "vintage historical archive illustration" }
        val styledPrompt =
            "Vintage documentary paper-collage editorial illustration, warm archival parchment tones, " +
                "crisp ink etching details, no text, no watermark: $cleanPrompt"

        // 1. Try OpenRouter image generation when key is configured
        if (openRouterApiKey.isNotBlank()) {
            val orBytes = tryOpenRouterImage(styledPrompt, openRouterApiKey.trim())
            if (orBytes != null) {
                val saved = saveValidatedPng(context, orBytes)
                if (saved != null) {
                    return@withContext GeneratedAssetResult(saved, "OpenRouter AI Art")
                }
            }
        }

        // 2. Free keyless Pollinations AI fallback
        val freeBytes = tryPollinationsImage(styledPrompt)
        if (freeBytes != null) {
            val saved = saveValidatedPng(context, freeBytes)
            if (saved != null) {
                return@withContext GeneratedAssetResult(saved, "Free AI Art")
            }
        }

        null
    }

    private fun tryOpenRouterImage(prompt: String, apiKey: String): ByteArray? {
        val models = listOf(
            "google/gemini-2.5-flash-image-preview",
            "black-forest-labs/flux.2-klein"
        )
        for (model in models) {
            try {
                val payload = JSONObject().apply {
                    put("model", model)
                    put("modalities", JSONArray().put("image").put("text"))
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
                if (conn.responseCode !in 200..299) {
                    SmotionLogStore.w(TAG, "OpenRouter image $model returned HTTP ${conn.responseCode}")
                    conn.disconnect()
                    continue
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val extracted = extractImageBytesFromOpenRouter(body)
                if (extracted != null) return extracted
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
            setRequestProperty("User-Agent", "SmotionStudio/10.23")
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
