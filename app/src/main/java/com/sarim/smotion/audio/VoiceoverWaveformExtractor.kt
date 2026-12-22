package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.sarim.smotion.model.CaptionWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 100% On-Device Audio Waveform, Lip-Sync Envelope & Word-Level Speech-Burst Aligner:
 * - Extracts a 96-bar normalized waveform for the Scene Director timeline scrubber.
 * - Extracts a high-res 100ms speech amplitude envelope for real-time Host Puppet lip-sync.
 * - Aligns caption words onto active speech bursts (skipping silent breath pauses) so
 *   highlighted subtitle words land on the exact spoken rhythm!
 */
object VoiceoverWaveformExtractor {

    data class WaveformAnalysis(
        val timelineBars: List<Float>,
        val speechEnvelope: List<Float>,
        val binMs: Int = 100
    )

    suspend fun extractBars(context: Context, uri: Uri?, barCount: Int = 96): List<Float> {
        return analyzeVoiceover(context, uri, barCount).timelineBars
    }

    suspend fun analyzeVoiceover(
        context: Context,
        uri: Uri?,
        barCount: Int = 96,
        binMs: Int = 100
    ): WaveformAnalysis = withContext(Dispatchers.Default) {
        if (uri == null) {
            val fallback = syntheticFallbackBars(barCount)
            return@withContext WaveformAnalysis(fallback, fallback, binMs)
        }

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
            if (trackIdx < 0 || format == null) {
                val fb = syntheticFallbackBars(barCount)
                return@withContext WaveformAnalysis(fb, fb, binMs)
            }

            val durationUs = runCatching { format.getLong(MediaFormat.KEY_DURATION) }.getOrDefault(0L)
            val totalBins = if (durationUs > 0L) ((durationUs / 1000L) / binMs).toInt().coerceIn(20, 3600) else 240
            val binPeaks = FloatArray(totalBins)

            extractor.selectTrack(trackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: run {
                val fb = syntheticFallbackBars(barCount)
                return@withContext WaveformAnalysis(fb, fb, binMs)
            }
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val rawPeaks = ArrayList<Float>(1024)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var decodedBuffers = 0

            while (!outputDone && decodedBuffers < 20000) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(4000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx) ?: continue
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
                            k += 8
                        }
                        rawPeaks.add(peak)
                        val binIdx = ((info.presentationTimeUs / 1000L) / binMs).toInt().coerceIn(0, totalBins - 1)
                        if (peak > binPeaks[binIdx]) binPeaks[binIdx] = peak
                        decodedBuffers++
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            if (rawPeaks.isEmpty()) {
                val fb = syntheticFallbackBars(barCount)
                return@withContext WaveformAnalysis(fb, fb, binMs)
            }
            val maxPeak = rawPeaks.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
            val bars = List(barCount) { idx ->
                val start = (idx * rawPeaks.size) / barCount
                val end = max(start + 1, ((idx + 1) * rawPeaks.size) / barCount).coerceAtMost(rawPeaks.size)
                var sum = 0f
                for (j in start until end) sum += rawPeaks[j]
                ((sum / (end - start)) / maxPeak).coerceIn(0.10f, 1.0f)
            }
            val env = binPeaks.map { (it / maxPeak).coerceIn(0f, 1f) }
            WaveformAnalysis(bars, env, binMs)
        } catch (_: Throwable) {
            val fb = syntheticFallbackBars(barCount)
            WaveformAnalysis(fb, fb, binMs)
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Snaps caption word timings onto active vocal bursts (skipping silent breath pauses)
     * so highlighted subtitle words stay locked to the actual spoken voiceover.
     */
    fun alignWordsToSpeechBursts(
        words: List<CaptionWord>,
        sceneStartMs: Long,
        sceneEndMs: Long,
        envelope: List<Float>,
        binMs: Int = 100
    ): List<CaptionWord> {
        if (words.isEmpty() || envelope.isEmpty() || sceneEndMs <= sceneStartMs) return words
        val startBin = (sceneStartMs / binMs).toInt().coerceIn(0, envelope.lastIndex)
        val endBin = (sceneEndMs / binMs).toInt().coerceIn(startBin, envelope.lastIndex)
        val activeBins = (startBin..endBin).filter { envelope[it] >= 0.14f }
        if (activeBins.size < 2) return words

        fun wordWeight(tok: String): Float {
            val syl = StudioVoicePrecisionEngine.countSyllables(tok).toFloat()
            val pauseBonus = when {
                tok.endsWith(".") || tok.endsWith("!") || tok.endsWith("?") -> 1.8f
                tok.endsWith("—") || tok.endsWith("–") || tok.endsWith(";") || tok.endsWith(":") -> 1.5f
                tok.endsWith(",") -> 1.1f
                else -> 0f
            }
            return (syl * 1.15f + (tok.length * 0.12f) + pauseBonus).coerceAtLeast(1.2f)
        }
        val totalWeight = words.sumOf { wordWeight(it.word).toDouble() }.toFloat().coerceAtLeast(1f)
        var accWeight = 0f
        return words.map { w ->
            val weight = wordWeight(w.word)
            val f0 = (accWeight / totalWeight).coerceIn(0f, 0.99f)
            accWeight += weight
            val f1 = (accWeight / totalWeight).coerceIn(f0 + 0.01f, 1f)
            val b0 = activeBins[(f0 * (activeBins.size - 1)).toInt().coerceIn(0, activeBins.lastIndex)]
            val b1 = activeBins[(f1 * (activeBins.size - 1)).toInt().coerceIn(0, activeBins.lastIndex)]
            val wStart = (b0.toLong() * binMs).coerceIn(sceneStartMs, sceneEndMs - 40L)
            val wEnd = max(wStart + 80L, (b1.toLong() + 1L) * binMs).coerceAtMost(sceneEndMs)
            w.copy(startMs = wStart, endMs = wEnd)
        }
    }

    fun amplitudeAt(envelope: List<Float>, timeMs: Long, binMs: Int = 100): Float {
        if (envelope.isEmpty()) return 0.35f
        val idx = (timeMs / binMs).toInt().coerceIn(0, envelope.lastIndex)
        return envelope[idx]
    }

    private fun syntheticFallbackBars(count: Int): List<Float> {
        return List(count) { i ->
            val f = i / count.toFloat()
            val v = 0.35f + 0.45f * abs(sin(f * 26.0).toFloat()) * (0.6f + 0.4f * abs(sin(f * 7.0).toFloat()))
            v.coerceIn(0.14f, 0.95f)
        }
    }
}
