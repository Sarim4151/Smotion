package com.sarim.smotion.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * v10.25 100% Offline Studio Documentary SFX & Foley Pack.
 * Synthesizes crisp, cinema-grade documentary foley directly into 44.1 kHz float PCM buffers:
 * newsroom ink stamp, 35mm projector gate click, brass compass tick, dark suspense riser,
 * hand-drawn pen/marker scratch, and wax seal press.
 */
object OfflineDocumentarySfxPack {

    private const val SAMPLE_RATE = 44100

    /** Heavy archival ink-stamp thud + paper slap (ideal for clues, redactions, reveals). */
    fun addNewsroomStamp(mix: FloatArray, startSample: Int, gain: Float = 0.24f, seed: Int = 11) {
        val durSamples = (SAMPLE_RATE * 0.22f).toInt()
        val rng = Random(seed)
        var lp = 0f
        for (i in 0 until durSamples) {
            val idx = startSample + i
            if (idx !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val bodyEnv = exp(-t * 28f)
            val thud = sin(2.0 * PI * (128.0 - 65.0 * (i.toFloat() / durSamples)) * t).toFloat() * bodyEnv
            val slapEnv = exp(-t * 68f)
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.62f + noise * 0.38f
            val sample = (thud * 0.72f + lp * slapEnv * 0.55f) * gain
            mix[idx] += sample
        }
    }

    /** Vintage 35mm film projector shutter/gate click (ideal for filmstrip & cinema gate cuts). */
    fun addProjectorClick(mix: FloatArray, startSample: Int, gain: Float = 0.18f, seed: Int = 23) {
        val durSamples = (SAMPLE_RATE * 0.085f).toInt()
        val rng = Random(seed)
        for (i in 0 until durSamples) {
            val idx = startSample + i
            if (idx !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val click1 = exp(-t * 140f) * sin(2.0 * PI * 1850.0 * t).toFloat()
            val click2 = if (t > 0.028f) exp(-(t - 0.028f) * 160f) * sin(2.0 * PI * 2400.0 * (t - 0.028f)).toFloat() * 0.65f else 0f
            val mech = (rng.nextFloat() * 2f - 1f) * exp(-t * 90f) * 0.28f
            mix[idx] += (click1 + click2 + mech) * gain
        }
    }

    /** Crisp brass compass escapement tick (ideal for map route journeys & archival folios). */
    fun addCompassTick(mix: FloatArray, startSample: Int, gain: Float = 0.17f) {
        val durSamples = (SAMPLE_RATE * 0.14f).toInt()
        for (i in 0 until durSamples) {
            val idx = startSample + i
            if (idx !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 42f)
            val ring = sin(2.0 * PI * 2720.0 * t).toFloat() * 0.6f + sin(2.0 * PI * 4180.0 * t).toFloat() * 0.35f
            mix[idx] += ring * env * gain
        }
    }

    /** Dark cinematic bowed sub-swell riser (ideal for mystery hooks & dramatic reveals). */
    fun addSuspenseRiser(mix: FloatArray, startSample: Int, gain: Float = 0.19f) {
        val durSamples = (SAMPLE_RATE * 0.65f).toInt()
        for (i in 0 until durSamples) {
            val idx = startSample + i
            if (idx !in mix.indices) break
            val p = i.toFloat() / durSamples
            val t = i.toFloat() / SAMPLE_RATE
            val env = if (p < 0.82f) (p / 0.82f) * (p / 0.82f) else ((1f - p) / 0.18f)
            val freq = 58.0 + 44.0 * p
            val sub = sin(2.0 * PI * freq * t).toFloat() * 0.72f + sin(2.0 * PI * freq * 1.5 * t).toFloat() * 0.28f
            mix[idx] += sub * env * gain
        }
    }

    /** Hand-drawn archival ink nib / red marker scratch synced to custom drawn arrows & circles. */
    fun addPenScratch(mix: FloatArray, startSample: Int, gain: Float = 0.15f, seed: Int = 47) {
        val durSamples = (SAMPLE_RATE * 0.24f).toInt()
        val rng = Random(seed)
        var prev = 0f
        for (i in 0 until durSamples) {
            val idx = startSample + i
            if (idx !in mix.indices) break
            val p = i.toFloat() / durSamples
            val env = sin(PI * p).toFloat()
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.75f
            prev = n
            val grit = sin(2.0 * PI * (1200.0 + 600.0 * p) * (i.toFloat() / SAMPLE_RATE)).toFloat() * 0.25f
            mix[idx] += (hp * 0.65f + grit) * env * gain
        }
    }

    /** Warm tactile wax seal press thump (ideal for intros, badges, and verdict stamps). */
    fun addWaxSealPress(mix: FloatArray, startSample: Int, gain: Float = 0.21f) {
        val durSamples = (SAMPLE_RATE * 0.18f).toInt()
        for (i in 0 until durSamples) {
            val idx = startSample + i
            if (idx !in mix.indices) break
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 24f)
            val tone = sin(2.0 * PI * (92.0 - 30.0 * (i.toFloat() / durSamples)) * t).toFloat()
            mix[idx] += tone * env * gain
        }
    }
}
