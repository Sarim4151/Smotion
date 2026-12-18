package com.sarim.smotion.audio

import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.SceneBeat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v11.2 Studio Voice Precision Engine (100% Offline, Pure Kotlin Float32 DSP):
 *
 * 1. **10ms Micro-Frame Syllable-Burst Forced Aligner**:
 *    Locks every [CaptionWord] start/end onto real spoken syllable bursts inside the voiceover PCM
 *    (`FloatArray` normalized -1f..1f) using 10ms RMS energy + zero-crossing rate (voiced speech
 *    detector) + syllable counting.
 *
 * 2. **Studio Spectral Voice Denoiser**:
 *    Removes AC hum/desk rumble (85 Hz 2-pole HPF), attenuates stationary room/fan noise floor
 *    using adaptive soft-knee downward expansion, adds a gentle 3.2 kHz vocal presence shelf, and
 *    applies a broadcast soft-knee limiter so phone-recorded voiceovers sound studio-clean.
 */
object StudioVoicePrecisionEngine {

    data class DenoiseReport(
        val noiseFloorDb: Float,
        val estimatedReductionDb: Float,
        val peakGainDb: Float
    )

    /**
     * Counts spoken syllables in an English or Hindi/Hinglish word for accurate forced alignment.
     * Always returns >= 1 for any non-blank token.
     */
    fun countSyllables(rawWord: String): Int {
        val cleaned = rawWord.lowercase().replace(Regex("[^a-z0-9]"), "")
        if (cleaned.isEmpty()) return 1
        if (cleaned.all { it.isDigit() }) {
            return cleaned.length.coerceIn(1, 5)
        }
        val vowels = setOf('a', 'e', 'i', 'o', 'u', 'y')
        var count = 0
        var prevVowel = false
        for (ch in cleaned) {
            val isVowel = ch in vowels
            if (isVowel && !prevVowel) {
                count++
            }
            prevVowel = isVowel
        }
        if (cleaned.endsWith("e") && !cleaned.endsWith("le") && count > 1) {
            count--
        }
        if (cleaned.endsWith("ed") && cleaned.length > 3) {
            val beforeEd = cleaned[cleaned.length - 3]
            if (beforeEd != 't' && beforeEd != 'd' && count > 1) {
                count--
            }
        }
        return count.coerceAtLeast(1)
    }

    /**
     * Aligns [words] inside `[windowStartMs, windowEndMs]` using 10ms micro-frame voiced-energy
     * analysis of [pcmMono44100] (`FloatArray` in -1f..1f). Trims leading/trailing silence inside
     * the window and snaps inter-word boundaries onto nearby voiced-energy valleys.
     */
    fun alignWordsWithSyllableBursts(
        words: List<String>,
        windowStartMs: Long,
        windowEndMs: Long,
        pcmMono44100: FloatArray,
        sampleRate: Int = 44100
    ): List<CaptionWord> {
        val cleanWords = words.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanWords.isEmpty()) return emptyList()
        val safeEnd = windowEndMs.coerceAtLeast(windowStartMs + 200L)
        val totalWindowMs = safeEnd - windowStartMs

        val frameMs = 10L
        val frameSamples = ((sampleRate * frameMs) / 1000L).toInt().coerceAtLeast(64)
        val startSample = ((windowStartMs * sampleRate) / 1000L).toInt().coerceIn(0, pcmMono44100.size)
        val endSample = ((safeEnd * sampleRate) / 1000L).toInt().coerceIn(startSample, pcmMono44100.size)
        val sliceLen = endSample - startSample
        val frameCount = (sliceLen / frameSamples).coerceAtLeast(1)

        val voicedEnergy = FloatArray(frameCount)
        var maxEnergy = 0f
        if (sliceLen >= frameSamples) {
            for (f in 0 until frameCount) {
                val base = startSample + f * frameSamples
                var sumSq = 0.0
                var zc = 0
                var prev = pcmMono44100[base]
                for (i in 0 until frameSamples) {
                    val s = pcmMono44100[base + i]
                    sumSq += s.toDouble() * s.toDouble()
                    if ((s >= 0f && prev < 0f) || (s < 0f && prev >= 0f)) zc++
                    prev = s
                }
                val rms = sqrt(sumSq / frameSamples).toFloat()
                val zcr = (zc.toFloat() / frameSamples.toFloat()).coerceIn(0f, 1f)
                val score = rms * (1f - 0.35f * zcr).coerceAtLeast(0.25f)
                voicedEnergy[f] = score
                if (score > maxEnergy) maxEnergy = score
            }
        }

        val activeThreshold = (maxEnergy * 0.14f).coerceAtLeast(0.008f)
        var speechStartFrame = 0
        var speechEndFrame = frameCount - 1
        if (maxEnergy > 0.01f && frameCount >= 8) {
            while (speechStartFrame < frameCount - 2 && voicedEnergy[speechStartFrame] < activeThreshold) {
                speechStartFrame++
            }
            while (speechEndFrame > speechStartFrame + 2 && voicedEnergy[speechEndFrame] < activeThreshold) {
                speechEndFrame--
            }
        }
        val speechStartMs = (windowStartMs + speechStartFrame * frameMs).coerceIn(windowStartMs, safeEnd - 120L)
        val speechEndMs = (windowStartMs + (speechEndFrame + 1) * frameMs).coerceIn(speechStartMs + 120L, safeEnd)
        val activeSpanMs = (speechEndMs - speechStartMs).coerceAtLeast(120L)

        val weights = FloatArray(cleanWords.size) { i ->
            val w = cleanWords[i]
            val syl = countSyllables(w).toFloat()
            val punctBonus = when {
                w.endsWith(".") || w.endsWith("!") || w.endsWith("?") -> 0.55f
                w.endsWith(",") || w.endsWith(";") || w.endsWith(":") || w.endsWith("—") -> 0.30f
                else -> 0f
            }
            syl + punctBonus
        }
        val totalWeight = weights.sum().coerceAtLeast(1f)

        val boundariesMs = LongArray(cleanWords.size + 1)
        boundariesMs[0] = speechStartMs
        boundariesMs[cleanWords.size] = speechEndMs

        var cumWeight = 0f
        for (i in 1 until cleanWords.size) {
            cumWeight += weights[i - 1]
            val nominalMs = speechStartMs + ((cumWeight / totalWeight) * activeSpanMs).roundToLong()
            var snappedMs = nominalMs
            if (maxEnergy > 0.01f && frameCount >= 8) {
                val nominalFrame = ((nominalMs - windowStartMs) / frameMs).toInt()
                val searchLo = (nominalFrame - 7).coerceAtLeast(speechStartFrame + 1)
                val searchHi = (nominalFrame + 7).coerceAtMost(speechEndFrame - 1)
                if (searchLo <= searchHi) {
                    var bestFrame = nominalFrame.coerceIn(searchLo, searchHi)
                    var bestScore = Float.MAX_VALUE
                    for (f in searchLo..searchHi) {
                        val distPenalty = abs(f - nominalFrame) * 0.015f * maxEnergy
                        val v = voicedEnergy[f] + distPenalty
                        if (v < bestScore) {
                            bestScore = v
                            bestFrame = f
                        }
                    }
                    snappedMs = windowStartMs + bestFrame * frameMs
                }
            }
            val minAllowed = boundariesMs[i - 1] + 45L
            val maxAllowed = (speechEndMs - (cleanWords.size - i) * 45L).coerceAtLeast(minAllowed)
            boundariesMs[i] = snappedMs.coerceIn(minAllowed, maxAllowed)
        }

        if (totalWindowMs > 0L && boundariesMs[cleanWords.size] < boundariesMs[cleanWords.size - 1] + 45L) {
            boundariesMs[cleanWords.size] = (boundariesMs[cleanWords.size - 1] + 45L).coerceAtMost(safeEnd)
        }

        return cleanWords.indices.map { i ->
            CaptionWord(
                word = cleanWords[i],
                startMs = boundariesMs[i],
                endMs = boundariesMs[i + 1].coerceAtLeast(boundariesMs[i] + 40L)
            )
        }
    }

    /**
     * Aligns all scenes' [CaptionWord] lists to exact spoken syllables using the decoded voiceover PCM.
     */
    fun alignScenesWordsToVoiceover(
        scenes: List<SceneBeat>,
        pcmMono44100: FloatArray,
        sampleRate: Int = 44100
    ): List<SceneBeat> {
        if (scenes.isEmpty() || pcmMono44100.isEmpty()) return scenes
        return scenes.map { sc ->
            val rawTokens = sc.line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val aligned = alignWordsWithSyllableBursts(
                words = rawTokens,
                windowStartMs = sc.startMs,
                windowEndMs = sc.endMs,
                pcmMono44100 = pcmMono44100,
                sampleRate = sampleRate
            )
            sc.copy(words = aligned)
        }
    }

    /**
     * 100% Offline Studio Voice Denoiser & Broadcast Polisher (Float32 -1f..1f PCM):
     * - 85 Hz 2-pole Butterworth high-pass filter (kills rumble/AC hum)
     * - Adaptive 20ms-frame noise-floor estimator + smooth downward expansion (suppresses fan/room hiss)
     * - Gentle 3.2 kHz vocal presence shelf (clearer narration on phone speakers)
     * - Soft-knee broadcast limiter & -1.5 dBFS peak normalization
     */
    fun denoiseVoicePcmSpectral(
        pcm: FloatArray,
        sampleRate: Int = 44100
    ): Pair<FloatArray, DenoiseReport> {
        if (pcm.isEmpty()) {
            return FloatArray(0) to DenoiseReport(-60f, 0f, 0f)
        }

        val n = pcm.size
        val work = pcm.copyOf()

        // 1. 85 Hz 2-pole Butterworth High-Pass Filter
        val fc = 85.0
        val omega = 2.0 * PI * fc / sampleRate.toDouble()
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / sqrt(2.0)
        val a0 = 1.0 + alpha
        val b0 = ((1.0 + cs) / 2.0) / a0
        val b1 = (-(1.0 + cs)) / a0
        val b2 = ((1.0 + cs) / 2.0) / a0
        val a1 = (-2.0 * cs) / a0
        val a2 = (1.0 - alpha) / a0

        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (i in 0 until n) {
            val x0 = work[i].toDouble()
            val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            work[i] = y0.toFloat()
        }

        // 2. Adaptive 20ms frame noise floor estimation (15th percentile RMS)
        val frameSize = (sampleRate / 50).coerceAtLeast(128)
        val numFrames = (n + frameSize - 1) / frameSize
        val frameRms = FloatArray(numFrames)
        for (f in 0 until numFrames) {
            val s = f * frameSize
            val e = min(n, s + frameSize)
            var sumSq = 0.0
            for (i in s until e) {
                val v = work[i].toDouble()
                sumSq += v * v
            }
            frameRms[f] = sqrt(sumSq / (e - s).coerceAtLeast(1)).toFloat()
        }
        val sortedRms = frameRms.sorted()
        val noiseFloor = sortedRms[(sortedRms.size * 0.15f).toInt().coerceIn(0, sortedRms.lastIndex)]
            .coerceIn(0.0005f, 0.06f)

        val frameGain = FloatArray(numFrames)
        var suppressedFrames = 0
        for (f in 0 until numFrames) {
            val rms = frameRms[f]
            val snr = rms / noiseFloor
            val targetGain = when {
                snr <= 1.25f -> {
                    suppressedFrames++
                    0.16f
                }
                snr < 3.2f -> {
                    val t = ((snr - 1.25f) / 1.95f).coerceIn(0f, 1f)
                    0.16f + 0.84f * (t * t * (3f - 2f * t))
                }
                else -> 1.0f
            }
            frameGain[f] = targetGain
        }
        for (f in 1 until numFrames) {
            val prev = frameGain[f - 1]
            val cur = frameGain[f]
            frameGain[f] = if (cur > prev) prev * 0.25f + cur * 0.75f else prev * 0.65f + cur * 0.35f
        }

        var lpState = 0f
        val lpAlpha = 0.26f
        var smoothG = frameGain.firstOrNull() ?: 1f
        for (f in 0 until numFrames) {
            val s = f * frameSize
            val e = min(n, s + frameSize)
            val targetG = frameGain[f]
            for (i in s until e) {
                smoothG += 0.008f * (targetG - smoothG)
                val presenceBoost = -0.04f + 0.07f * smoothG
                val sample = work[i]
                lpState += lpAlpha * (sample - lpState)
                val high = sample - lpState
                work[i] = (sample + high * presenceBoost) * smoothG
            }
        }

        // 2b. v15.8.1 Split-Band Dynamic De-Esser (tames harsh 's'/'c'/'sh' sibilance hiss without muffling)
        applySplitBandDeEsser(work, sampleRate, maxReductionDb = 8.5f, isStudio24k = sampleRate >= 23000)

        // 3. Soft-knee normalization to -1.5 dBFS (0.84f peak)
        var peak = 0.001f
        for (i in 0 until n) {
            val a = abs(work[i])
            if (a > peak) peak = a
        }
        val makeupGain = (0.84f / peak).coerceIn(0.8f, 3.2f)
        val out = FloatArray(n)
        for (i in 0 until n) {
            var v = work[i] * makeupGain
            if (abs(v) > 0.85f) {
                val sign = if (v >= 0f) 1f else -1f
                val excess = abs(v) - 0.85f
                v = sign * (0.85f + 0.14f * (excess / (1f + excess * 4f)))
            }
            out[i] = v.coerceIn(-0.995f, 0.995f)
        }

        val noiseDb = (20.0 * log10(noiseFloor.toDouble().coerceAtLeast(1e-5))).toFloat()
        val estReductionDb = if (suppressedFrames > 0) {
            (12f * (suppressedFrames.toFloat() / numFrames.coerceAtLeast(1).toFloat()) + 4f).coerceIn(3f, 16f)
        } else {
            3f
        }
        val gainDb = (20.0 * log10(makeupGain.toDouble().coerceAtLeast(0.1))).toFloat()

        return out to DenoiseReport(
            noiseFloorDb = noiseDb,
            estimatedReductionDb = estReductionDb,
            peakGainDb = gainDb
        )
    }

    /**
     * v15.8.1 Studio Split-Band Dynamic De-Esser (Pure Kotlin Float32 DSP):
     * Isolates only the harsh sibilance band (~5.2 kHz - 9.2 kHz, center 6.8 kHz) via a 2nd-order
     * RBJ biquad bandpass sidechain, detects true fricative bursts ('s', soft 'c', 'sh', 'ch', 'z')
     * using both absolute level and sibilance-to-body ratio (so vowels & clarity stay untouched),
     * and smoothly attenuates only the sibilance band up to [maxReductionDb].
     * Also applies a gentle -2.0 dB high-shelf air smoother above 8.5 kHz for neural TTS vocoders.
     */
    fun applySplitBandDeEsser(
        samples: FloatArray,
        sampleRate: Int,
        maxReductionDb: Float = 9.0f,
        isStudio24k: Boolean = true
    ) {
        if (samples.size < 64 || sampleRate < 16000) return

        val nyquist = sampleRate * 0.5
        // Center frequency in core sibilance hiss zone (clamped safely below Nyquist)
        val centerHz = 6800.0.coerceAtMost(nyquist * 0.72)
        val q = 0.85
        val w0 = 2.0 * PI * centerHz / sampleRate.toDouble()
        val sn = sin(w0)
        val cs = cos(w0)
        val alpha = sn / (2.0 * q)

        // Constant 0 dB peak gain bandpass biquad (isolates ~5.0 kHz - 9.2 kHz cleanly)
        val a0 = 1.0 + alpha
        val bpB0 = alpha / a0
        val bpB1 = 0.0
        val bpB2 = -alpha / a0
        val bpA1 = (-2.0 * cs) / a0
        val bpA2 = (1.0 - alpha) / a0

        // Fast attack (~1.5 ms) to catch the leading hiss of 's'/'c', smooth release (~28 ms)
        val attackCoeff = exp(-1.0 / (sampleRate * 0.0015)).toFloat()
        val releaseCoeff = exp(-1.0 / (sampleRate * 0.028)).toFloat()
        val bodyCoeff = exp(-1.0 / (sampleRate * 0.022)).toFloat()

        val minBandGain = 10.0.pow(-maxReductionDb.coerceIn(2f, 14f).toDouble() / 20.0).toFloat()
        val absThresh = 0.026f
        val ratioThresh = 0.22f

        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        var envSib = 0f
        var envBody = 0.001f
        var smoothGain = 1f

        for (i in samples.indices) {
            val x0 = samples[i].toDouble()
            val sib = (bpB0 * x0 + bpB1 * x1 + bpB2 * x2 - bpA1 * y1 - bpA2 * y2).toFloat()
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = sib.toDouble()

            val absSib = abs(sib)
            val absFull = abs(samples[i])

            envSib = if (absSib > envSib) {
                attackCoeff * envSib + (1f - attackCoeff) * absSib
            } else {
                releaseCoeff * envSib + (1f - releaseCoeff) * absSib
            }
            envBody = bodyCoeff * envBody + (1f - bodyCoeff) * absFull

            val sibRatio = envSib / (envBody + 0.0015f)
            val targetGain = if (envSib > absThresh && sibRatio > ratioThresh) {
                val excessAbs = ((envSib - absThresh) / 0.09f).coerceIn(0f, 1f)
                val excessRatio = ((sibRatio - ratioThresh) / 0.45f).coerceIn(0f, 1f)
                val severity = (excessAbs * 0.55f + excessRatio * 0.45f).coerceIn(0f, 1f)
                1f - severity * (1f - minBandGain)
            } else {
                1f
            }

            smoothGain = if (targetGain < smoothGain) {
                attackCoeff * smoothGain + (1f - attackCoeff) * targetGain
            } else {
                releaseCoeff * smoothGain + (1f - releaseCoeff) * targetGain
            }

            // Split-band attenuation: remove only the excess sibilance band energy
            samples[i] = samples[i] - (1f - smoothGain) * sib
        }

        // Gentle -2.2 dB high-shelf air smoother above 8.5 kHz for 24 kHz+ neural TTS vocoder fizz
        if (isStudio24k && sampleRate >= 22050) {
            val shelfHz = 8500.0.coerceAtMost(nyquist * 0.80)
            val gainDb = -2.2
            val aLin = 10.0.pow(gainDb / 40.0)
            val sw0 = 2.0 * PI * shelfHz / sampleRate.toDouble()
            val scs = cos(sw0)
            val ssn = sin(sw0)
            val sAlpha = ssn / 2.0 * sqrt((aLin + 1.0 / aLin) * (1.0 / 0.75 - 1.0) + 2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(aLin) * sAlpha

            val sa0 = (aLin + 1.0) - (aLin - 1.0) * scs + twoSqrtAAlpha
            val sb0 = (aLin * ((aLin + 1.0) + (aLin - 1.0) * scs + twoSqrtAAlpha)) / sa0
            val sb1 = (-2.0 * aLin * ((aLin - 1.0) + (aLin + 1.0) * scs)) / sa0
            val sb2 = (aLin * ((aLin + 1.0) + (aLin - 1.0) * scs - twoSqrtAAlpha)) / sa0
            val sa1 = (2.0 * ((aLin - 1.0) - (aLin + 1.0) * scs)) / sa0
            val sa2 = ((aLin + 1.0) - (aLin - 1.0) * scs - twoSqrtAAlpha) / sa0

            var sx1 = 0.0
            var sx2 = 0.0
            var sy1 = 0.0
            var sy2 = 0.0
            for (i in samples.indices) {
                val sx0 = samples[i].toDouble()
                val sy0 = sb0 * sx0 + sb1 * sx1 + sb2 * sx2 - sa1 * sy1 - sa2 * sy2
                sx2 = sx1
                sx1 = sx0
                sy2 = sy1
                sy1 = sy0
                samples[i] = sy0.toFloat()
            }
        }
    }
}
