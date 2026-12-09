package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Extracts a compact 96-bar normalized RMS waveform from any voiceover audio file
 * so the Scene Director can display a visual waveform timeline with scene cut pins & SFX markers.
 */
object VoiceoverWaveformExtractor {

    suspend fun extractBars(context: Context, uri: Uri?, barCount: Int = 96): List<Float> = withContext(Dispatchers.Default) {
        if (uri == null) return@withContext syntheticFallbackBars(barCount)

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var trackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    trackIdx = i
                    format = f
                    break
                }
            }
            if (trackIdx < 0 || format == null) return@withContext syntheticFallbackBars(barCount)

            extractor.selectTrack(trackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext syntheticFallbackBars(barCount)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val rawPeaks = ArrayList<Float>(1024)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var decodedBuffers = 0

            while (!outputDone && decodedBuffers < 450) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(4000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sz = extractor.readSampleData(buf, 0)
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 4000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var peak = 0f
                        val n = shortBuf.remaining()
                        var k = 0
                        while (k < n) {
                            val v = abs(shortBuf.get(k).toFloat()) / 32768f
                            if (v > peak) peak = v
                            k += 8 // stride for speed on 6 GB RAM
                        }
                        rawPeaks.add(peak)
                        decodedBuffers++
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            if (rawPeaks.isEmpty()) return@withContext syntheticFallbackBars(barCount)
            val maxPeak = rawPeaks.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
            List(barCount) { idx ->
                val start = (idx * rawPeaks.size) / barCount
                val end = max(start + 1, ((idx + 1) * rawPeaks.size) / barCount).coerceAtMost(rawPeaks.size)
                var sum = 0f
                for (j in start until end) sum += rawPeaks[j]
                ((sum / (end - start)) / maxPeak).coerceIn(0.10f, 1.0f)
            }
        } catch (_: Throwable) {
            syntheticFallbackBars(barCount)
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun syntheticFallbackBars(count: Int): List<Float> {
        return List(count) { i ->
            val f = i / count.toFloat()
            val v = 0.35f + 0.45f * abs(sin(f * 26.0).toFloat()) * (0.6f + 0.4f * abs(sin(f * 7.0).toFloat()))
            v.coerceIn(0.14f, 0.95f)
        }
    }
}
