package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.storage.SmotionLogStore
import kotlin.math.abs
import kotlin.math.max

/**
 * Tiny offline beat tracker for the BGM (onset envelope + autocorrelation, 70–165 BPM).
 * The BGM loops from 0 ms in the mixer, so beat times are absolute video time.
 */
object BeatGrid {

    data class Grid(val periodMs: Long, val phaseMs: Long) {
        fun prevBeat(t: Long): Long = phaseMs + Math.floorDiv(t - phaseMs, periodMs) * periodMs
        fun nextBeat(t: Long): Long = prevBeat(t) + if ((t - phaseMs) % periodMs == 0L) 0 else periodMs
        fun nearestBeat(t: Long): Long {
            val p = prevBeat(t)
            return if (t - p <= periodMs / 2) p else p + periodMs
        }
        val bpm: Int get() = (60_000L / periodMs).toInt()
    }

    private const val BIN_MS = 20
    private var cacheKey: String? = null
    private var cacheGrid: Grid? = null

    suspend fun analyze(context: Context, uri: Uri?): Grid? {
        if (uri == null) return null
        val key = uri.toString()
        if (key == cacheKey) return cacheGrid
        val env = VoiceoverWaveformExtractor.analyzeVoiceover(context, uri, barCount = 8, binMs = BIN_MS).speechEnvelope
        val grid = if (env.size < 150) null else fromEnvelope(env)
        cacheKey = key
        cacheGrid = grid
        SmotionLogStore.i("BeatGrid", if (grid == null) "No steady beat found in BGM" else "BGM beat: ${grid.bpm} BPM, phase ${grid.phaseMs} ms")
        return grid
    }

    /** Pure math (testable): envelope sampled every 20 ms -> beat grid or null if no steady pulse. */
    fun fromEnvelope(env: List<Float>): Grid? {
        val onset = FloatArray(env.size)
        for (i in 1 until env.size) onset[i] = max(0f, env[i] - env[i - 1])
        val minLag = 18 // 360 ms = 167 BPM
        val maxLag = 43 // 860 ms = 70 BPM
        var bestLag = -1
        var bestScore = 0f
        var energy = 0f
        for (v in onset) energy += v * v
        if (energy < 1e-4f) return null
        for (lag in minLag..maxLag) {
            var s = 0f
            for (i in lag until onset.size) s += onset[i] * onset[i - lag]
            s /= (onset.size - lag)
            if (s > bestScore) { bestScore = s; bestLag = lag }
        }
        // Weak periodicity = speech/ambient pad, not music with a pulse.
        if (bestLag < 0 || bestScore < 0.18f * (energy / onset.size)) return null
        var bestPhase = 0
        var bestSum = -1f
        for (p in 0 until bestLag) {
            var s = 0f
            var i = p
            while (i < onset.size) { s += onset[i]; i += bestLag }
            if (s > bestSum) { bestSum = s; bestPhase = p }
        }
        return Grid(periodMs = bestLag * BIN_MS.toLong(), phaseMs = bestPhase * BIN_MS.toLong())
    }

    /**
     * Moves each cut onto the nearest beat when it is within [maxShiftMs], so cuts land on the music.
     * Shortcut: words stay where the voice put them; a cut moves at most ~150 ms so captions barely notice.
     */
    fun snapCuts(scenes: List<SceneBeat>, grid: Grid?, maxShiftMs: Long = 150L): List<SceneBeat> {
        if (grid == null || scenes.size < 2) return scenes
        val out = scenes.toMutableList()
        for (i in 0 until out.size - 1) {
            val cut = out[i].endMs
            val beat = grid.nearestBeat(cut)
            if (beat == cut || abs(beat - cut) > maxShiftMs || out[i + 1].startMs != cut) continue
            // Keep every scene at least 600 ms long.
            if (beat - out[i].startMs < 600L || out[i + 1].endMs - beat < 600L) continue
            out[i] = out[i].copy(endMs = beat)
            out[i + 1] = out[i + 1].copy(startMs = beat)
        }
        return out
    }
}
