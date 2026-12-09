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

data class ElevenLabsVoicePreset(
    val id: String,
    val label: String
)

/**
 * Built-In ElevenLabs Studio Narrator Client.
 * Generates human-quality documentary voiceovers directly inside Smotion using ElevenLabs TTS API,
 * automatically formatting sentence breaks for natural Vox / Johnny Harris documentary breathing.
 */
object ElevenLabsVoiceClient {

    val PRESETS = listOf(
        ElevenLabsVoicePreset("pNInz6obpgDQGcFmaJgB", "Adam (Deep Doc)"),
        ElevenLabsVoicePreset("onwK4e9ZLuTAKqWW03F9", "Daniel (UK Science)"),
        ElevenLabsVoicePreset("ErXwobaYiN019PkySvjV", "Antoni (Warm)"),
        ElevenLabsVoicePreset("21m00Tcm4TlvDq8ikWAM", "Rachel (Calm)"),
        ElevenLabsVoicePreset("TxGEqnHWrfWFTfGW9XjX", "Josh (YouTube)"),
        ElevenLabsVoicePreset("IKne3meq5aSn9XLyUdCD", "Charlie (Natural)")
    )

    data class SynthesisResult(
        val uri: Uri?,
        val error: String? = null
    )

    suspend fun synthesizeSpeech(
        context: Context,
        apiKey: String,
        voiceId: String,
        scriptText: String,
        speed: Float = 0.90f,
        stability: Float = 0.48f,
        similarityBoost: Float = 0.78f,
        style: Float = 0.25f
    ): SynthesisResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanVoice = voiceId.trim().ifBlank { PRESETS.first().id }
        if (cleanKey.isBlank()) {
            return@withContext SynthesisResult(null, "Please enter your ElevenLabs API key first.")
        }
        val cleanScript = formatScriptForDocumentaryPauses(scriptText)
        if (cleanScript.isBlank()) {
            return@withContext SynthesisResult(null, "Enter a script before generating ElevenLabs audio.")
        }

        val endpoint = "https://api.elevenlabs.io/v1/text-to-speech/$cleanVoice"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("xi-api-key", cleanKey)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "audio/mpeg")
            }

            val voiceSettings = JSONObject().apply {
                put("stability", stability.coerceIn(0.1f, 1.0f).toDouble())
                put("similarity_boost", similarityBoost.coerceIn(0.1f, 1.0f).toDouble())
                put("style", style.coerceIn(0.0f, 1.0f).toDouble())
                put("use_speaker_boost", true)
                put("speed", speed.coerceIn(0.70f, 1.20f).toDouble())
            }
            val payload = JSONObject().apply {
                put("text", cleanScript)
                put("model_id", "eleven_multilingual_v2")
                put("voice_settings", voiceSettings)
            }

            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.readText()?.take(180) }.getOrNull()
                return@withContext SynthesisResult(null, "ElevenLabs HTTP $code: ${errBody ?: "Check API key or voice ID."}")
            }

            val dir = File(context.filesDir, "elevenlabs_audio").apply { mkdirs() }
            val outFile = File(dir, "elevenlabs_${System.currentTimeMillis()}.mp3")
            conn.inputStream.use { inp ->
                FileOutputStream(outFile).use { out -> inp.copyTo(out) }
            }

            if (outFile.exists() && outFile.length() > 1024L) {
                SynthesisResult(Uri.fromFile(outFile), null)
            } else {
                SynthesisResult(null, "ElevenLabs returned an empty audio file.")
            }
        } catch (t: Throwable) {
            SynthesisResult(null, "ElevenLabs request failed: ${t.message}")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Adds clean paragraph breaks after sentences & dramatic hooks so ElevenLabs naturally breathes
     * and pauses like a real documentary narrator instead of rushing straight through.
     */
    private fun formatScriptForDocumentaryPauses(script: String): String {
        val sentences = script
            .replace("\r\n", "\n")
            .split(Regex("(?<=[.!?])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return sentences.joinToString("\n\n") { s ->
            if (s.endsWith("?")) "$s ..." else s
        }.take(4500)
    }
}
