package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class KokoroVoicePreset(
    val id: String,
    val label: String
)

/**
 * Local AI Neural Voice Server Client (100% Free, OpenAI /v1/audio/speech compatible).
 * Connects Smotion directly to Kokoro-82M (Kokoro-FastAPI), Piper HTTP, Chatterbox, or AllTalk
 * running locally in Termux (http://127.0.0.1:8880) or on your Windows PC over Wi-Fi!
 */
object LocalAiVoiceServerClient {

    val KOKORO_PRESETS = listOf(
        KokoroVoicePreset("am_michael", "Michael (Deep Doc)"),
        KokoroVoicePreset("am_adam", "Adam (Bold YT)"),
        KokoroVoicePreset("bm_george", "George (UK Science)"),
        KokoroVoicePreset("af_bella", "Bella (Warm)"),
        KokoroVoicePreset("af_heart", "Heart (Storyteller)")
    )

    data class ServerVoiceResult(
        val uri: Uri?,
        val error: String? = null
    )

    suspend fun synthesizeFromLocalServer(
        context: Context,
        baseUrl: String,
        voiceId: String,
        scriptText: String,
        speed: Float = 0.88f
    ): ServerVoiceResult = withContext(Dispatchers.IO) {
        val trimmedBase = baseUrl.trim().trimEnd('/')
        if (trimmedBase.isBlank()) {
            return@withContext ServerVoiceResult(null, "Enter your Local AI Voice Server URL (e.g. http://127.0.0.1:8880 or PC LAN IP).")
        }
        val endpoint = if (trimmedBase.endsWith("/v1/audio/speech")) {
            trimmedBase
        } else {
            "$trimmedBase/v1/audio/speech"
        }
        val cleanScript = scriptText
            .replace("\r\n", "\n")
            .split(Regex("(?<=[.!?])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n") { s -> if (s.endsWith("?")) "$s ..." else s }
            .take(4500)
        if (cleanScript.isBlank()) {
            return@withContext ServerVoiceResult(null, "Enter a script first.")
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "audio/mpeg, audio/wav, */*")
            }
            val payload = JSONObject().apply {
                put("model", "kokoro")
                put("input", cleanScript)
                put("voice", voiceId.trim().ifBlank { "am_michael" })
                put("response_format", "mp3")
                put("speed", speed.coerceIn(0.70f, 1.20f).toDouble())
            }
            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.readText()?.take(180) }.getOrNull()
                return@withContext ServerVoiceResult(null, "Local AI Server HTTP $code: ${errBody ?: "Check server URL."}")
            }

            val ct = conn.contentType?.lowercase() ?: ""
            val ext = if (ct.contains("wav")) "wav" else "mp3"
            val dir = File(context.filesDir, "local_ai_voice").apply { mkdirs() }
            val outFile = File(dir, "kokoro_${System.currentTimeMillis()}.$ext")
            conn.inputStream.use { inp ->
                FileOutputStream(outFile).use { out -> inp.copyTo(out) }
            }
            if (outFile.exists() && outFile.length() > 1024L) {
                ServerVoiceResult(Uri.fromFile(outFile), null)
            } else {
                ServerVoiceResult(null, "Local AI Voice Server returned an empty audio file.")
            }
        } catch (t: Throwable) {
            ServerVoiceResult(null, "Could not reach Local AI Voice Server at $endpoint: ${t.message}")
        } finally {
            conn?.disconnect()
        }
    }
}
