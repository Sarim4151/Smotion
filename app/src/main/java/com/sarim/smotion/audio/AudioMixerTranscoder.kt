package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneSfxCue
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Universal on-device audio engine:
 * - Decodes ANY voiceover format (.mp3, .wav, .m4a, .aac, .ogg) to 44.1 kHz mono PCM.
 * - Optionally mixes Background Music (BGM) with automatic voice-active ducking (-16 dB under speech).
 * - Optionally synthesizes crisp Vox SFX (paper-rip transition whoosh & sticker pop clicks) on scene cuts.
 * - Encodes the final mixed master track cleanly to AAC frames ready for MediaMuxer.
 */
object AudioMixerTranscoder {

    const val SAMPLE_RATE = 44100
    const val CHANNEL_COUNT = 1
    private const val BITRATE = 128_000

    data class EncodedAacTrack(
        val format: MediaFormat,
        val samples: List<EncodedAacSample>
    )

    data class EncodedAacSample(
        val data: ByteArray,
        val presentationTimeUs: Long,
        val flags: Int
    )

    fun buildMasterAacTrack(
        context: Context,
        totalDurationMs: Long,
        voiceoverUri: Uri?,
        bgmUri: Uri?,
        enableAutoSfx: Boolean,
        scenes: List<SceneBeat>
    ): EncodedAacTrack? {
        if (voiceoverUri == null && bgmUri == null && !enableAutoSfx) return null

        val totalSamples = ((totalDurationMs.coerceAtLeast(1000L) * SAMPLE_RATE) / 1000L)
            .toInt()
            .coerceAtMost(SAMPLE_RATE * 600) // cap at 10 min for 6 GB RAM safety
        val mix = FloatArray(totalSamples)

        val voicePcm = voiceoverUri?.let { decodeAudioToMono44100(context, it, totalSamples) }
        if (voicePcm != null) {
            val n = min(totalSamples, voicePcm.size)
            for (i in 0 until n) {
                mix[i] += voicePcm[i]
            }
        }

        val bgmPcm = bgmUri?.let { decodeAudioToMono44100(context, it, totalSamples) }
        if (bgmPcm != null && bgmPcm.isNotEmpty()) {
            // Smooth voice-active ducking: -16 dB (0.16) when voice is active, 0.38 during pauses
            var env = 0f
            for (i in 0 until totalSamples) {
                val vAbs = if (voicePcm != null && i < voicePcm.size) abs(voicePcm[i]) else 0f
                env = env * 0.995f + vAbs * 0.005f
                val bgmGain = if (env > 0.025f) 0.15f else 0.36f
                mix[i] += bgmPcm[i % bgmPcm.size] * bgmGain
            }
        }

        if (enableAutoSfx) {
            scenes.forEachIndexed { idx, scene ->
                val startSample = ((scene.startMs * SAMPLE_RATE) / 1000L).toInt()
                val cue = if (scene.sfxCue == SceneSfxCue.AUTO) {
                    if (idx == 0) SceneSfxCue.DRAMATIC_BOOM else SceneSfxCue.PAPER_RIP
                } else scene.sfxCue

                when (cue) {
                    SceneSfxCue.NONE -> Unit
                    SceneSfxCue.PAPER_RIP -> {
                        if (idx > 0) addPaperRipWhoosh(mix, startSample, gain = 0.24f)
                        addStickerPop(mix, startSample + (SAMPLE_RATE * 0.09f).toInt(), gain = 0.22f)
                    }
                    SceneSfxCue.CAMERA_SHUTTER -> {
                        addCameraShutter(mix, startSample + (SAMPLE_RATE * 0.04f).toInt(), gain = 0.28f)
                    }
                    SceneSfxCue.TYPEWRITER_DING -> {
                        addTypewriterDing(mix, startSample + (SAMPLE_RATE * 0.05f).toInt(), gain = 0.22f)
                    }
                    SceneSfxCue.SCI_FI_PING -> {
                        addSciFiPing(mix, startSample + (SAMPLE_RATE * 0.05f).toInt(), gain = 0.22f)
                    }
                    SceneSfxCue.CHALK_SCRATCH -> {
                        addChalkScratch(mix, startSample + (SAMPLE_RATE * 0.04f).toInt(), gain = 0.20f)
                    }
                    SceneSfxCue.DRAMATIC_BOOM -> {
                        addDramaticBoom(mix, startSample, gain = 0.34f)
                    }
                    SceneSfxCue.AUTO -> Unit
                }
            }
        }

        val pcm16 = ShortArray(totalSamples) { i ->
            (mix[i].coerceIn(-0.98f, 0.98f) * 32767f).toInt().toShort()
        }
        return encodeMonoPcmToAac(pcm16)
    }

    private fun addPaperRipWhoosh(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.18f).toInt()
        val rng = Random(startIdx + 17)
        var lp = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            val env = sin(t * PI).toFloat() * exp(-2.2 * t).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.65f + noise * 0.35f
            val hp = noise - lp
            mix[pos] += hp * env * gain
        }
    }

    private fun addStickerPop(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.065f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 320f + 540f * exp(-32.0 * t).toFloat()
            val env = exp(-48.0 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun addCameraShutter(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.055f).toInt()
        val rng = Random(startIdx + 31)
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            // Crisp two-click mechanical shutter envelope
            val click1 = exp(-40.0 * t).toFloat()
            val click2 = if (t > 0.45f) exp(-45.0 * (t - 0.45f)).toFloat() else 0f
            val noise = rng.nextFloat() * 2f - 1f
            mix[pos] += noise * (click1 + click2 * 0.8f) * gain
        }
    }

    private fun addTypewriterDing(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.32f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-9.5 * t).toFloat()
            val bell = sin(2.0 * PI * 1880.0 * t) * 0.65 + sin(2.0 * PI * 3760.0 * t) * 0.35
            mix[pos] += bell.toFloat() * env * gain
        }
    }

    private fun addSciFiPing(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.26f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 880.0 + 440.0 * exp(-18.0 * t)
            val env = sin(min(1.0, t * 50.0) * PI * 0.5).toFloat() * exp(-10.0 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun addChalkScratch(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.22f).toInt()
        val rng = Random(startIdx + 73)
        var prev = 0f
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / len
            val env = sin(t * PI).toFloat() * (0.6f + 0.4f * sin(t * 18.0).toFloat())
            val raw = rng.nextFloat() * 2f - 1f
            val hp = raw - prev * 0.82f
            prev = raw
            mix[pos] += hp * env * gain
        }
    }

    private fun addDramaticBoom(mix: FloatArray, startIdx: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.55f).toInt()
        for (i in 0 until len) {
            val pos = startIdx + i
            if (pos !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 42.0 + 78.0 * exp(-9.0 * t)
            val env = sin(min(1.0, t * 90.0) * PI * 0.5).toFloat() * exp(-4.8 * t).toFloat()
            mix[pos] += sin(2.0 * PI * freq * t).toFloat() * env * gain
        }
    }

    private fun decodeAudioToMono44100(context: Context, uri: Uri, maxOutSamples: Int): FloatArray? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    track = i
                    format = f
                    break
                }
            }
            if (track < 0 || format == null) return null
            extractor.selectTrack(track)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else SAMPLE_RATE
            var srcCh = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()

            val out = FloatArray(maxOutSamples)
            var outCursor = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && outCursor < maxOutSamples) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)
                        if (buf != null) {
                            val sz = extractor.readSampleData(buf, 0)
                            if (sz < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 5000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = decoder.outputFormat
                        if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) srcRate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) srcCh = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val shorts = ShortArray(sb.remaining())
                            sb.get(shorts)
                            val ch = max(1, srcCh)
                            val frameCount = shorts.size / ch
                            val ratio = srcRate.toDouble() / SAMPLE_RATE.toDouble()
                            val targetFrames = (frameCount / ratio).toInt()
                            for (k in 0 until targetFrames) {
                                if (outCursor >= maxOutSamples) break
                                val srcFrame = min(frameCount - 1, (k * ratio).toInt())
                                var sum = 0f
                                for (c in 0 until ch) {
                                    sum += shorts[srcFrame * ch + c] / 32768f
                                }
                                out[outCursor++] = sum / ch
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            out.copyOf(outCursor)
        } catch (_: Throwable) {
            null
        } finally {
            try { decoder?.stop(); decoder?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }

    private fun encodeMonoPcmToAac(pcm: ShortArray): EncodedAacTrack? {
        var encoder: MediaCodec? = null
        return try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                SAMPLE_RATE,
                CHANNEL_COUNT
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val encodedSamples = mutableListOf<EncodedAacSample>()
            var outFormat: MediaFormat? = null
            val info = MediaCodec.BufferInfo()
            var sampleOffset = 0
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val remaining = pcm.size - sampleOffset
                            if (remaining <= 0) {
                                encoder.queueInputBuffer(
                                    inIdx, 0, 0,
                                    (sampleOffset * 1_000_000L) / SAMPLE_RATE,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val chunk = min(remaining, min(2048, inBuf.capacity() / 2))
                                val ptsUs = (sampleOffset * 1_000_000L) / SAMPLE_RATE
                                inBuf.order(ByteOrder.LITTLE_ENDIAN)
                                for (i in 0 until chunk) {
                                    inBuf.putShort(pcm[sampleOffset + i])
                                }
                                sampleOffset += chunk
                                encoder.queueInputBuffer(inIdx, 0, chunk * 2, ptsUs, 0)
                            }
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(info, 5000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outFormat = encoder.outputFormat
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val bytes = ByteArray(info.size)
                            outBuf.get(bytes)
                            encodedSamples.add(EncodedAacSample(bytes, info.presentationTimeUs, info.flags))
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val finalFmt = outFormat ?: return null
            EncodedAacTrack(finalFmt, encodedSamples)
        } catch (_: Throwable) {
            null
        } finally {
            try { encoder?.stop(); encoder?.release() } catch (_: Throwable) {}
        }
    }
}
