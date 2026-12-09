package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

/**
 * 100% Offline Draft Voiceover Generator using Android's built-in TextToSpeech engine.
 * Lets creators test-render an entire "What, If and Why?" documentary with spoken timing
 * before recording their real studio microphone voiceover.
 */
object OfflineNarratorDraft {

    suspend fun synthesizeDraftWav(context: Context, scriptText: String): Uri? = withContext(Dispatchers.IO) {
        val cleanText = scriptText.trim().take(3600)
        if (cleanText.isBlank()) return@withContext null

        val outFile = File(context.filesDir, "smotion_draft_voice_${System.currentTimeMillis()}.wav")
        suspendCancellableCoroutine { cont ->
            var ttsRef: TextToSpeech? = null
            val tts = TextToSpeech(context.applicationContext) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    if (cont.isActive) cont.resume(null)
                    return@TextToSpeech
                }
                val engine = ttsRef ?: return@TextToSpeech
                engine.language = Locale.US
                engine.setSpeechRate(0.96f)
                val utteranceId = "smotion_draft_${System.currentTimeMillis()}"
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        runCatching { engine.shutdown() }
                        if (cont.isActive) {
                            cont.resume(if (outFile.exists() && outFile.length() > 1024L) Uri.fromFile(outFile) else null)
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        runCatching { engine.shutdown() }
                        if (cont.isActive) cont.resume(null)
                    }
                })
                val res = engine.synthesizeToFile(cleanText, null, outFile, utteranceId)
                if (res != TextToSpeech.SUCCESS) {
                    runCatching { engine.shutdown() }
                    if (cont.isActive) cont.resume(null)
                }
            }
            ttsRef = tts
            cont.invokeOnCancellation {
                runCatching { tts.shutdown() }
            }
        }
    }
}
