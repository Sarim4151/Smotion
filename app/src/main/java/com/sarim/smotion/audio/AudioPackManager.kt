package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import com.sarim.smotion.ai.ScriptSemanticDirector
import com.sarim.smotion.model.BgmMoodTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * v13.0.0 Studio Documentary Auto-BGM Engine (100% Free & Offline-Guaranteed):
 * - Deeply connected to ScriptSemanticDirector whole-script mood & topic analysis.
 * - Synthesizes warm, beat-aligned 8-bar seamless loopable tracks with continuous phase
 *   accumulators (zero clicks), detuned low-pass pads, felt-piano/Rhodes/kalimba motifs,
 *   phase-integrated soft percussion, and a 3-tap damped studio reverb.
 */
object AudioPackManager {

    private const val PACK_DIR = "audio_packs_v13"
    private const val SAMPLE_RATE = 44100

    fun getCatalog(context: Context): List<BgmMoodTrack> {
        val dir = File(context.filesDir, PACK_DIR)
        fun cached(file: String) = File(dir, file).exists()

        return listOf(
            BgmMoodTrack(
                id = "mystery_pulse",
                title = "Investigative Mystery Pulse",
                mood = "Mystery / What If? / Secrets / Deep Dive",
                remoteUrl = "",
                fileName = "bgm_mystery_pulse_v13.wav",
                isCached = cached("bgm_mystery_pulse_v13.wav")
            ),
            BgmMoodTrack(
                id = "historical_strings",
                title = "Historical Documentary Strings",
                mood = "History / Empires / Biography / Archival",
                remoteUrl = "",
                fileName = "bgm_historical_strings_v13.wav",
                isCached = cached("bgm_historical_strings_v13.wav")
            ),
            BgmMoodTrack(
                id = "cosmic_space",
                title = "Cosmic Space & Quantum Pad",
                mood = "Space / Astrophysics / Quantum / Universe",
                remoteUrl = "",
                fileName = "bgm_cosmic_space_v13.wav",
                isCached = cached("bgm_cosmic_space_v13.wav")
            ),
            BgmMoodTrack(
                id = "curious_science",
                title = "Curious Vox Explainer Pluck",
                mood = "Science / Psychology / Education / Explainer",
                remoteUrl = "",
                fileName = "bgm_curious_science_v13.wav",
                isCached = cached("bgm_curious_science_v13.wav")
            ),
            BgmMoodTrack(
                id = "tech_cyber_beat",
                title = "Tech & AI Synth Pulse",
                mood = "Tech / AI / Coding / Gadgets / Future",
                remoteUrl = "",
                fileName = "bgm_tech_cyber_beat_v13.wav",
                isCached = cached("bgm_tech_cyber_beat_v13.wav")
            ),
            BgmMoodTrack(
                id = "finance_momentum",
                title = "Finance & Business Momentum",
                mood = "Finance / Business / Crypto / Case Study",
                remoteUrl = "",
                fileName = "bgm_finance_momentum_v13.wav",
                isCached = cached("bgm_finance_momentum_v13.wav")
            ),
            BgmMoodTrack(
                id = "gaming_anime_hype",
                title = "Gaming & Anime Action Hype",
                mood = "Gaming / Anime / Comics / Action / Sports",
                remoteUrl = "",
                fileName = "bgm_gaming_anime_hype_v13.wav",
                isCached = cached("bgm_gaming_anime_hype_v13.wav")
            ),
            BgmMoodTrack(
                id = "dark_horror_tension",
                title = "Dark Mythology & Horror Tension",
                mood = "Horror / Mythology / Ghost / Dark Lore",
                remoteUrl = "",
                fileName = "bgm_dark_horror_tension_v13.wav",
                isCached = cached("bgm_dark_horror_tension_v13.wav")
            ),
            BgmMoodTrack(
                id = "chill_lofi_story",
                title = "Chill Lo-Fi Story & Podcast",
                mood = "Podcast / Commentary / Storytime / Reddit",
                remoteUrl = "",
                fileName = "bgm_chill_lofi_story_v13.wav",
                isCached = cached("bgm_chill_lofi_story_v13.wav")
            ),
            BgmMoodTrack(
                id = "viral_shorts_hook",
                title = "Viral Shorts Upbeat Hook",
                mood = "Shorts / Top 10 / Facts / Fast Pacing",
                remoteUrl = "",
                fileName = "bgm_viral_shorts_hook_v13.wav",
                isCached = cached("bgm_viral_shorts_hook_v13.wav")
            )
        )
    }

    /**
     * v13.0.0 Whole-Script Mood Matcher:
     * Combines ScriptSemanticDirector whole-script domain detection with whole-word
     * topic scoring (no substring traps like "war" in "software" or "ai" in "said").
     */
    fun recommendTrackIdForScript(script: String): String {
        val clean = script.trim()
        if (clean.isBlank()) return "curious_science"
        val l = clean.lowercase()
        val words = l.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        fun hasWord(w: String) = if (' ' in w) l.contains(w) else w in words || "${w}s" in words
        fun score(vararg terms: String): Int = terms.count { hasWord(it) }

        val scores = linkedMapOf(
            "dark_horror_tension" to score(
                "horror", "ghost", "cursed", "demon", "haunted", "tartarus", "underworld",
                "hades", "nightmare", "creepy", "scary", "killer", "murder", "abyss", "mythology"
            ) * 3,
            "cosmic_space" to score(
                "space", "planet", "black hole", "quantum", "universe", "galaxy", "nasa",
                "mars", "rocket", "cosmos", "astronomy", "orbit", "supernova", "nebula"
            ) * 3,
            "mystery_pulse" to score(
                "mystery", "vanished", "disappear", "disappeared", "secret", "what if", "hidden",
                "conspiracy", "unsolved", "clue", "investigate", "investigation", "classified",
                "leaked", "dossier", "bermuda", "cover-up"
            ) * 3,
            "gaming_anime_hype" to score(
                "anime", "manga", "superhero", "gaming", "game", "boss", "battle", "marvel",
                "batman", "spider", "esports", "fps", "fight", "shinobi", "saiyan"
            ) * 3,
            "tech_cyber_beat" to score(
                "ai", "artificial intelligence", "coding", "software", "smartphone", "iphone",
                "android", "chip", "nvidia", "robot", "tech", "algorithm", "cyber", "saas",
                "startup", "silicon", "server", "app"
            ) * 3,
            "finance_momentum" to score(
                "billion", "million", "stock", "market", "crypto", "bitcoin", "economy",
                "business", "company", "profit", "wall street", "bank", "finance", "invest",
                "money", "gdp", "trade", "wealth", "recession"
            ) * 3,
            "historical_strings" to score(
                "history", "ancient", "century", "empire", "war", "king", "roman", "egypt",
                "medieval", "biography", "kingdom", "dynasty", "archival", "monument", "colonial"
            ) * 3,
            "chill_lofi_story" to score(
                "podcast", "storytime", "reddit", "commentary", "opinion", "advice", "habit",
                "lifestyle", "routine", "relationship", "vlog", "coffee", "morning", "diary"
            ) * 3,
            "viral_shorts_hook" to score(
                "top 10", "top 5", "facts you", "did you know", "ranked", "tier list",
                "in 60 seconds", "quick tip", "crazy fact", "mind blowing"
            ) * 3,
            "curious_science" to score(
                "science", "brain", "psychology", "dna", "evolution", "experiment", "physics",
                "biology", "chemistry", "study", "research", "neuroscience", "molecule"
            ) * 2
        )

        val top = scores.maxByOrNull { it.value }
        if (top != null && top.value >= 3) {
            return top.key
        }

        // Fall back to whole-script semantic domain so even subtle scripts match their mood
        val profile = ScriptSemanticDirector.analyzeWholeScript(clean)
        return when (profile.domain) {
            ScriptSemanticDirector.ScriptDomain.HISTORICAL_MYSTERY,
            ScriptSemanticDirector.ScriptDomain.TRUE_CRIME -> "mystery_pulse"
            ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE -> "dark_horror_tension"
            ScriptSemanticDirector.ScriptDomain.GEOPOLITICS_ECONOMICS,
            ScriptSemanticDirector.ScriptDomain.TECH_AI_STARTUP -> "finance_momentum"
            ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO -> "gaming_anime_hype"
            ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE -> "curious_science"
            ScriptSemanticDirector.ScriptDomain.PSYCHOLOGY_MIND -> "chill_lofi_story"
            else -> "curious_science"
        }
    }

    suspend fun downloadOrGenerateTrack(context: Context, track: BgmMoodTrack): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, PACK_DIR).apply { mkdirs() }
        val target = File(dir, track.fileName)
        if (target.exists() && target.length() > 40_000L) {
            return@withContext Uri.fromFile(target)
        }
        synthesizeTopicBgmWav(target, track.id)
        Uri.fromFile(target)
    }

    suspend fun autoDownloadAllPacks(context: Context): List<BgmMoodTrack> = withContext(Dispatchers.IO) {
        val catalog = getCatalog(context)
        catalog.forEach { track -> downloadOrGenerateTrack(context, track) }
        getCatalog(context)
    }

    private data class MoodSynthProfile(
        val bpm: Double,
        val chords: Array<DoubleArray>,
        val motifPattern: IntArray,   // 16-step per bar: -1 = rest, 1..4 = chord tone index
        val padCutoffHz: Double,      // warm low-pass cutoff for pad bed
        val padGain: Double,
        val motifGain: Double,
        val motifDecay: Double,       // higher = shorter pluck, lower = lush piano/bell
        val motifBright: Double,      // 2nd/3rd harmonic richness (0.0..0.45)
        val hasKick: Boolean,
        val hasShaker: Boolean,
        val bassPulse: Boolean,
        val vibratoDepth: Double,     // subtle tape/string warmth
        val reverbMix: Double
    )

    private fun profileForMood(moodId: String): MoodSynthProfile = when (moodId) {
        "mystery_pulse" -> MoodSynthProfile(
            bpm = 96.0,
            chords = arrayOf(
                doubleArrayOf(73.42, 146.83, 174.61, 220.00, 329.63), // Dm9
                doubleArrayOf(58.27, 116.54, 146.83, 174.61, 261.63), // Bbmaj7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 293.66), // Cadd9
                doubleArrayOf(55.00, 110.00, 130.81, 164.81, 246.94)  // Am9
            ),
            motifPattern = intArrayOf(1, -1, 3, -1, 4, -1, 2, -1, 1, -1, -1, 3, 2, -1, -1, -1),
            padCutoffHz = 680.0, padGain = 0.28, motifGain = 0.22, motifDecay = 5.2, motifBright = 0.16,
            hasKick = true, hasShaker = true, bassPulse = true, vibratoDepth = 0.0025, reverbMix = 0.34
        )
        "historical_strings" -> MoodSynthProfile(
            bpm = 76.0,
            chords = arrayOf(
                doubleArrayOf(82.41, 164.81, 196.00, 246.94, 329.63), // Em
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 261.63), // Cmaj7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00), // G
                doubleArrayOf(73.42, 146.83, 185.00, 220.00, 293.66)  // D
            ),
            motifPattern = intArrayOf(2, -1, -1, -1, 3, -1, 4, -1, 2, -1, -1, -1, 1, -1, -1, -1),
            padCutoffHz = 760.0, padGain = 0.36, motifGain = 0.17, motifDecay = 2.6, motifBright = 0.12,
            hasKick = false, hasShaker = false, bassPulse = false, vibratoDepth = 0.0038, reverbMix = 0.42
        )
        "cosmic_space" -> MoodSynthProfile(
            bpm = 72.0,
            chords = arrayOf(
                doubleArrayOf(65.41, 130.81, 196.00, 246.94, 293.66), // Cmaj9
                doubleArrayOf(73.42, 146.83, 220.00, 261.63, 329.63), // Dm9
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00)  // G6
            ),
            motifPattern = intArrayOf(4, -1, -1, -1, -1, -1, 3, -1, -1, -1, 2, -1, -1, -1, -1, -1),
            padCutoffHz = 840.0, padGain = 0.38, motifGain = 0.15, motifDecay = 1.9, motifBright = 0.10,
            hasKick = false, hasShaker = false, bassPulse = false, vibratoDepth = 0.0042, reverbMix = 0.48
        )
        "tech_cyber_beat" -> MoodSynthProfile(
            bpm = 114.0,
            chords = arrayOf(
                doubleArrayOf(65.41, 130.81, 155.56, 196.00, 293.66), // Cm9
                doubleArrayOf(51.91, 103.83, 130.81, 155.56, 233.08), // Abmaj7
                doubleArrayOf(58.27, 116.54, 146.83, 174.61, 261.63), // Bb
                doubleArrayOf(98.00, 196.00, 233.08, 293.66, 392.00)  // Gm
            ),
            motifPattern = intArrayOf(1, -1, 2, 4, -1, 3, -1, 2, 1, -1, 4, -1, 3, -1, 2, -1),
            padCutoffHz = 920.0, padGain = 0.24, motifGain = 0.24, motifDecay = 7.2, motifBright = 0.28,
            hasKick = true, hasShaker = true, bassPulse = true, vibratoDepth = 0.0015, reverbMix = 0.26
        )
        "finance_momentum" -> MoodSynthProfile(
            bpm = 108.0,
            chords = arrayOf(
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00), // G6
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 392.00),// Am7
                doubleArrayOf(82.41, 164.81, 196.00, 246.94, 329.63)  // Em7
            ),
            motifPattern = intArrayOf(1, -1, -1, 2, -1, -1, 3, -1, 4, -1, 3, -1, 2, -1, -1, -1),
            padCutoffHz = 860.0, padGain = 0.26, motifGain = 0.23, motifDecay = 5.8, motifBright = 0.20,
            hasKick = true, hasShaker = true, bassPulse = true, vibratoDepth = 0.0018, reverbMix = 0.28
        )
        "gaming_anime_hype" -> MoodSynthProfile(
            bpm = 126.0,
            chords = arrayOf(
                doubleArrayOf(82.41, 164.81, 196.00, 246.94, 329.63), // Em
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 261.63), // C
                doubleArrayOf(73.42, 146.83, 185.00, 220.00, 293.66), // D
                doubleArrayOf(61.74, 123.47, 146.83, 185.00, 246.94)  // Bm
            ),
            motifPattern = intArrayOf(1, -1, 3, 4, -1, 3, 2, -1, 4, -1, 3, 2, 1, -1, 3, -1),
            padCutoffHz = 1050.0, padGain = 0.25, motifGain = 0.26, motifDecay = 6.8, motifBright = 0.34,
            hasKick = true, hasShaker = true, bassPulse = true, vibratoDepth = 0.0012, reverbMix = 0.24
        )
        "dark_horror_tension" -> MoodSynthProfile(
            bpm = 68.0,
            chords = arrayOf(
                doubleArrayOf(55.00, 110.00, 116.54, 164.81, 220.00), // A phrygian
                doubleArrayOf(58.27, 116.54, 146.83, 174.61, 233.08), // Bb
                doubleArrayOf(55.00, 110.00, 130.81, 155.56, 220.00), // Adim
                doubleArrayOf(49.00, 98.00, 116.54, 146.83, 196.00)   // Gm
            ),
            motifPattern = intArrayOf(4, -1, -1, -1, -1, -1, -1, 2, -1, -1, -1, -1, 3, -1, -1, -1),
            padCutoffHz = 480.0, padGain = 0.36, motifGain = 0.16, motifDecay = 1.8, motifBright = 0.08,
            hasKick = false, hasShaker = false, bassPulse = false, vibratoDepth = 0.0052, reverbMix = 0.50
        )
        "chill_lofi_story" -> MoodSynthProfile(
            bpm = 82.0,
            chords = arrayOf(
                doubleArrayOf(73.42, 146.83, 174.61, 220.00, 261.63), // Dm7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 349.23), // G7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 246.94), // Cmaj7
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 392.00) // Am7
            ),
            motifPattern = intArrayOf(2, -1, -1, 4, -1, -1, 3, -1, -1, 2, -1, -1, 1, -1, -1, -1),
            padCutoffHz = 560.0, padGain = 0.30, motifGain = 0.21, motifDecay = 3.8, motifBright = 0.12,
            hasKick = true, hasShaker = true, bassPulse = false, vibratoDepth = 0.0045, reverbMix = 0.36
        )
        "viral_shorts_hook" -> MoodSynthProfile(
            bpm = 120.0,
            chords = arrayOf(
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 440.00),// Am
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 349.23), // F
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 329.63), // C
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00)  // G
            ),
            motifPattern = intArrayOf(1, -1, 3, -1, 4, -1, 3, 2, -1, 4, -1, 3, 2, -1, -1, -1),
            padCutoffHz = 960.0, padGain = 0.24, motifGain = 0.25, motifDecay = 6.5, motifBright = 0.26,
            hasKick = true, hasShaker = true, bassPulse = true, vibratoDepth = 0.0014, reverbMix = 0.24
        )
        else -> MoodSynthProfile( // curious_science (Vox / Johnny Harris warm felt-marimba explainer)
            bpm = 102.0,
            chords = arrayOf(
                doubleArrayOf(110.00, 164.81, 220.00, 261.63, 329.63),// Am7
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 293.66), // Cadd9
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00)  // G
            ),
            motifPattern = intArrayOf(1, -1, 2, -1, -1, 3, -1, 4, -1, 2, -1, 3, -1, -1, 1, -1),
            padCutoffHz = 820.0, padGain = 0.26, motifGain = 0.24, motifDecay = 6.0, motifBright = 0.18,
            hasKick = true, hasShaker = true, bassPulse = false, vibratoDepth = 0.0020, reverbMix = 0.30
        )
    }

    /**
     * Synthesizes a warm, beat-aligned 8-bar seamless loopable documentary music track.
     * Uses continuous phase accumulators, smooth chord glides, felt-piano/Rhodes/pad voicings,
     * filtered percussion, and a 3-tap damped studio reverb so it sits warmly under narration.
     */
    private fun synthesizeTopicBgmWav(outFile: File, moodId: String) {
        val p = profileForMood(moodId)
        val beatsPerSec = p.bpm / 60.0
        val barDurSec = 4.0 / beatsPerSec
        val loopSamples = (8.0 * barDurSec * SAMPLE_RATE).roundToInt().coerceIn(SAMPLE_RATE * 12, SAMPLE_RATE * 32)
        val tailSamples = SAMPLE_RATE // 1-second overlap for equal-power seamless loop crossfade
        val renderSamples = loopSamples + tailSamples
        val dryBuf = FloatArray(renderSamples)

        val twoPiOverSr = (2.0 * PI) / SAMPLE_RATE.toDouble()
        val padPhasesA = DoubleArray(4)
        val padPhasesB = DoubleArray(4)
        val smoothFreqs = DoubleArray(5) { k -> p.chords[0][k] }
        var bassPhase = 0.0
        var motifPhase = 0.0
        var kickPhase = 0.0
        var padLpState = 0.0
        var prevNoise = 0.0
        var rng = 0x13579BDF

        val padLpAlpha = (2.0 * PI * p.padCutoffHz / SAMPLE_RATE.toDouble()).coerceIn(0.02, 0.45)

        var activeMotifFreq = p.chords[0][1]
        var motifNoteAgeSec = 99.0
        var lastStepIdx = -1

        for (i in 0 until renderSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val beatPos = t * beatsPerSec
            val barIdx = ((beatPos / 4.0).toInt()) % p.chords.size
            val chord = p.chords[barIdx]
            val beatFrac = beatPos % 1.0
            val stepIdx = (beatPos * 4.0).toInt()
            val stepInBar = stepIdx % 16

            // Smooth 45ms frequency glide prevents any click on chord changes
            for (k in 0..4) {
                smoothFreqs[k] += (chord[k] - smoothFreqs[k]) * 0.0022
            }

            // Trigger melodic felt-piano / Rhodes / kalimba note on motif steps
            if (stepIdx != lastStepIdx) {
                lastStepIdx = stepIdx
                val toneSlot = p.motifPattern[stepInBar]
                if (toneSlot in 1..4) {
                    activeMotifFreq = chord[toneSlot]
                    motifNoteAgeSec = 0.0
                }
            } else {
                motifNoteAgeSec += 1.0 / SAMPLE_RATE.toDouble()
            }

            // 1. Warm detuned pad / string ensemble through low-pass filter
            val vibrato = 1.0 + p.vibratoDepth * sin(2.0 * PI * 4.2 * t)
            val padSwell = 0.78 + 0.22 * sin(2.0 * PI * (beatsPerSec / 8.0) * t)
            var padRaw = 0.0
            for (k in 0..3) {
                val f = smoothFreqs[k + 1] * vibrato
                padPhasesA[k] += twoPiOverSr * f * 0.997
                padPhasesB[k] += twoPiOverSr * f * 1.003
                val voice = 0.55 * sin(padPhasesA[k]) + 0.45 * sin(padPhasesB[k]) +
                    0.12 * sin(padPhasesA[k] * 2.0)
                padRaw += voice * (0.32 / (k * 0.45 + 1.0))
            }
            padLpState += (padRaw - padLpState) * padLpAlpha
            val padOut = padLpState * padSwell * p.padGain

            // 2. Melodic felt-piano / Rhodes / kalimba voice with soft 8ms attack (zero clicks)
            motifPhase += twoPiOverSr * activeMotifFreq
            val attackEnv = (motifNoteAgeSec / 0.008).coerceIn(0.0, 1.0)
            val decayEnv = exp(-motifNoteAgeSec * p.motifDecay)
            val motifEnv = attackEnv * decayEnv
            val motifOut = (
                sin(motifPhase) +
                p.motifBright * sin(motifPhase * 2.0) * exp(-motifNoteAgeSec * (p.motifDecay * 1.6)) +
                (p.motifBright * 0.35) * sin(motifPhase * 3.0) * exp(-motifNoteAgeSec * (p.motifDecay * 2.5))
            ) * motifEnv * p.motifGain

            // 3. Warm sub-bass + phase-integrated soft kick + high-pass brushed shaker
            bassPhase += twoPiOverSr * smoothFreqs[0]
            val bassEnv = if (p.bassPulse) {
                val bAtk = (beatFrac / 0.025).coerceIn(0.0, 1.0)
                bAtk * exp(-beatFrac * 3.2)
            } else {
                0.68 + 0.32 * sin(2.0 * PI * (beatsPerSec / 4.0) * t)
            }
            val bassOut = (sin(bassPhase) + 0.18 * sin(bassPhase * 2.0)) * bassEnv * 0.22

            var percOut = 0.0
            if (p.hasKick) {
                val beatInBar = beatPos.toInt() % 4
                val kickHit = (beatInBar == 0 || beatInBar == 2)
                if (kickHit) {
                    val kFreq = 46.0 + 72.0 * exp(-beatFrac * 26.0)
                    kickPhase += twoPiOverSr * kFreq
                    val kEnv = (beatFrac / 0.004).coerceIn(0.0, 1.0) * exp(-beatFrac * 14.0)
                    percOut += sin(kickPhase) * kEnv * 0.22
                } else {
                    kickPhase = 0.0
                }
            }
            if (p.hasShaker && (stepInBar % 2 == 1)) {
                rng = rng * 1103515245 + 12345
                val white = ((rng ushr 16) and 0x7FFF) / 16384.0 - 1.0
                val hpNoise = white - prevNoise * 0.85 // crisp high-pass removes harsh mud
                prevNoise = white
                val stepFrac = (beatPos * 4.0) % 1.0
                val shEnv = (stepFrac / 0.006).coerceIn(0.0, 1.0) * exp(-stepFrac * 24.0)
                percOut += hpNoise * shEnv * 0.032
            }

            dryBuf[i] = (padOut + motifOut + bassOut + percOut).toFloat()
        }

        // 4. Lightweight 3-tap damped studio comb reverb + gentle warm master low-pass (~3.8 kHz)
        val d1 = 1289; val d2 = 1783; val d3 = 2311
        val b1 = FloatArray(d1); val b2 = FloatArray(d2); val b3 = FloatArray(d3)
        var i1 = 0; var i2 = 0; var i3 = 0
        var lp1 = 0f; var lp2 = 0f; var lp3 = 0f
        var masterLp = 0f
        val wetMix = p.reverbMix.toFloat()
        val dryMix = 1f - wetMix * 0.45f
        val wetBuf = FloatArray(renderSamples)

        for (i in 0 until renderSamples) {
            val x = dryBuf[i]
            val y1 = b1[i1]; lp1 = lp1 * 0.45f + y1 * 0.55f; b1[i1] = x + lp1 * 0.52f
            val y2 = b2[i2]; lp2 = lp2 * 0.45f + y2 * 0.55f; b2[i2] = x + lp2 * 0.48f
            val y3 = b3[i3]; lp3 = lp3 * 0.45f + y3 * 0.55f; b3[i3] = x + lp3 * 0.44f
            if (++i1 >= d1) i1 = 0
            if (++i2 >= d2) i2 = 0
            if (++i3 >= d3) i3 = 0
            val rev = (y1 + y2 + y3) * 0.333f
            val sum = x * dryMix + rev * wetMix
            // Warm master low-pass keeps presence clear for voiceover
            masterLp += (sum - masterLp) * 0.42f
            wetBuf[i] = masterLp
        }

        // 5. Equal-power seamless loop crossfade (blend tailSamples into start of loop)
        val pcm = ShortArray(loopSamples)
        for (i in 0 until loopSamples) {
            val sample = if (i < tailSamples) {
                val frac = i.toFloat() / tailSamples.toFloat()
                wetBuf[i] * frac + wetBuf[loopSamples + i] * (1f - frac)
            } else {
                wetBuf[i]
            }
            val limited = tanh(sample * 1.15).coerceIn(-0.92, 0.92)
            pcm[i] = (limited * 26500.0).toInt().toShort()
        }

        writeWavPcm16(outFile, pcm)
    }

    private fun writeWavPcm16(outFile: File, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }.array()
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            val buf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) buf.putShort(s)
            fos.write(buf.array())
        }
    }
}
