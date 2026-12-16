package com.sarim.smotion.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sin
import kotlin.random.Random

/**
 * v14.8.0 Zero-Latency Real-Time SFX Preview Player for Direct Mode playback.
 * Pre-synthesizes short tactile PCM clips (Comic Snap, Comic Punch, Paper Pop) in RAM
 * and plays them asynchronously via Android AudioTrack right when each panel pops.
 */
object LiveSfxPreviewPlayer {

    enum class CueKind {
        COMIC_SNAP,
        COMIC_PUNCH,
        PAPER_POP
    }

    private const val SAMPLE_RATE = 22050
    private const val MIN_COOLDOWN_MS = 90L
    private val lastPlayedMs = AtomicLong(0L)
    private val sfxExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "SmotionLiveSfx").apply { isDaemon = true }
    }

    private val snapPcm: ShortArray by lazy { synthComicSnap() }
    private val punchPcm: ShortArray by lazy { synthComicPunch() }
    private val paperPopPcm: ShortArray by lazy { synthPaperPop() }

    fun play(kind: CueKind, gain: Float = 0.7f) {
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs.get()
        if (now - prev < MIN_COOLDOWN_MS || !lastPlayedMs.compareAndSet(prev, now)) return
        val clampedGain = gain.coerceIn(0.05f, 1.0f)
        val raw = when (kind) {
            CueKind.COMIC_SNAP -> snapPcm
            CueKind.COMIC_PUNCH -> punchPcm
            CueKind.PAPER_POP -> paperPopPcm
        }
        sfxExecutor.execute {
            var track: AudioTrack? = null
            try {
                val scaled = ShortArray(raw.size) { i ->
                    (raw[i] * clampedGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val byteLen = scaled.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteLen)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(scaled, 0, scaled.size)
                track.play()
                val durMs = (scaled.size * 1000L / SAMPLE_RATE) + 45L
                Thread.sleep(durMs)
            } catch (_: Throwable) {
                // Ignore transient audio focus / emulator errors during preview
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
    }

    private fun synthComicSnap(): ShortArray {
        val len = (SAMPLE_RATE * 0.12f).toInt()
        val rng = Random(4151)
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 34f)
            val sweepFreq = 920f - t * 4800f
            val tone = sin(2.0 * PI * sweepFreq.coerceAtLeast(180f) * t).toFloat() * 0.45f
            val noise = (rng.nextFloat() * 2f - 1f) * 0.55f * exp(-t * 48f)
            val s = (tone + noise) * env * 0.85f
            (s * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthComicPunch(): ShortArray {
        val len = (SAMPLE_RATE * 0.18f).toInt()
        val rng = Random(9182)
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val subEnv = exp(-t * 19f)
            val crackEnv = exp(-t * 62f)
            val freq = 145f * exp(-t * 14f) + 42f
            val sub = sin(2.0 * PI * freq * t).toFloat() * 0.82f * subEnv
            val crack = (rng.nextFloat() * 2f - 1f) * 0.65f * crackEnv
            val s = (sub + crack).coerceIn(-1f, 1f) * 0.92f
            (s * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthPaperPop(): ShortArray {
        val len = (SAMPLE_RATE * 0.09f).toInt()
        val rng = Random(3021)
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 42f)
            val pop = sin(2.0 * PI * (320f + t * 1800f) * t).toFloat() * 0.55f
            val crisp = (rng.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 58f)
            val s = (pop + crisp) * env * 0.8f
            (s * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
