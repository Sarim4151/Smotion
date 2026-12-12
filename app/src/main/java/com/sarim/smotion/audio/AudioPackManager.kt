package com.sarim.smotion.audio

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.BgmMoodTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * v11.1 Universal 10-Genre Auto-BGM Hub (100% Free & Offline-Guaranteed):
 * Automatically picks and synthesizes rich, musical, loopable 24-second background tracks
 * tailored to EVERY creator topic (Mystery, History, Space, Science, Tech/AI, Finance,
 * Gaming/Anime, Dark Horror/Mythology, Lo-Fi Storytime, and Viral Shorts).
 */
object AudioPackManager {

    private const val PACK_DIR = "audio_packs_v11"
    private const val SAMPLE_RATE = 44100

    fun getCatalog(context: Context): List<BgmMoodTrack> {
        val dir = File(context.filesDir, PACK_DIR)
        fun cached(file: String, id: String) =
            File(dir, file).exists() || File(dir, "${id}_remote.ogg").exists()

        return listOf(
            BgmMoodTrack(
                id = "mystery_pulse",
                title = "Investigative Mystery Pulse",
                mood = "Mystery / What If? / Secrets / Deep Dive",
                remoteUrl = "https://upload.wikimedia.org/wikipedia/commons/b/b7/Kevin_MacLeod_-_Crypto.ogg",
                fileName = "bgm_mystery_pulse.wav",
                isCached = cached("bgm_mystery_pulse.wav", "mystery_pulse")
            ),
            BgmMoodTrack(
                id = "historical_strings",
                title = "Historical Documentary Strings",
                mood = "History / Empires / Biography / Archival",
                remoteUrl = "https://upload.wikimedia.org/wikipedia/commons/3/3c/Kevin_MacLeod_-_Fluidscape.ogg",
                fileName = "bgm_historical_strings.wav",
                isCached = cached("bgm_historical_strings.wav", "historical_strings")
            ),
            BgmMoodTrack(
                id = "cosmic_space",
                title = "Cosmic Space & Quantum Pad",
                mood = "Space / Astrophysics / Quantum / Universe",
                remoteUrl = "https://upload.wikimedia.org/wikipedia/commons/4/45/Kevin_MacLeod_-_Deep_Space.ogg",
                fileName = "bgm_cosmic_space.wav",
                isCached = cached("bgm_cosmic_space.wav", "cosmic_space")
            ),
            BgmMoodTrack(
                id = "curious_science",
                title = "Curious Vox Explainer Pluck",
                mood = "Science / Psychology / Education / Explainer",
                remoteUrl = "https://upload.wikimedia.org/wikipedia/commons/e/e5/Kevin_MacLeod_-_Cipher.ogg",
                fileName = "bgm_curious_science.wav",
                isCached = cached("bgm_curious_science.wav", "curious_science")
            ),
            BgmMoodTrack(
                id = "tech_cyber_beat",
                title = "Tech & AI Synth Pulse",
                mood = "Tech / AI / Coding / Gadgets / Future",
                remoteUrl = "",
                fileName = "bgm_tech_cyber_beat.wav",
                isCached = cached("bgm_tech_cyber_beat.wav", "tech_cyber_beat")
            ),
            BgmMoodTrack(
                id = "finance_momentum",
                title = "Finance & Business Momentum",
                mood = "Finance / Business / Crypto / Case Study",
                remoteUrl = "",
                fileName = "bgm_finance_momentum.wav",
                isCached = cached("bgm_finance_momentum.wav", "finance_momentum")
            ),
            BgmMoodTrack(
                id = "gaming_anime_hype",
                title = "Gaming & Anime Action Hype",
                mood = "Gaming / Anime / Comics / Action / Sports",
                remoteUrl = "",
                fileName = "bgm_gaming_anime_hype.wav",
                isCached = cached("bgm_gaming_anime_hype.wav", "gaming_anime_hype")
            ),
            BgmMoodTrack(
                id = "dark_horror_tension",
                title = "Dark Mythology & Horror Tension",
                mood = "Horror / Mythology / Ghost / Dark Lore",
                remoteUrl = "",
                fileName = "bgm_dark_horror_tension.wav",
                isCached = cached("bgm_dark_horror_tension.wav", "dark_horror_tension")
            ),
            BgmMoodTrack(
                id = "chill_lofi_story",
                title = "Chill Lo-Fi Story & Podcast",
                mood = "Podcast / Commentary / Storytime / Reddit",
                remoteUrl = "",
                fileName = "bgm_chill_lofi_story.wav",
                isCached = cached("bgm_chill_lofi_story.wav", "chill_lofi_story")
            ),
            BgmMoodTrack(
                id = "viral_shorts_hook",
                title = "Viral Shorts Upbeat Hook",
                mood = "Shorts / Top 10 / Facts / Fast Pacing",
                remoteUrl = "",
                fileName = "bgm_viral_shorts_hook.wav",
                isCached = cached("bgm_viral_shorts_hook.wav", "viral_shorts_hook")
            )
        )
    }

    /**
     * Automatically matches the best hooking BGM mood to any script topic across all genres.
     */
    fun recommendTrackIdForScript(script: String): String {
        val l = script.lowercase()
        return when {
            listOf("anime", "manga", "superhero", "gaming", "game", "boss", "battle", "marvel", "batman", "spider", "esports", "fps", "fight").any { l.contains(it) } ->
                "gaming_anime_hype"
            listOf("ai ", "artificial intelligence", "coding", "software", "smartphone", "iphone", "android", "chip", "nvidia", "robot", "tech", "algorithm", "cyber").any { l.contains(it) } ->
                "tech_cyber_beat"
            listOf("billion", "million", "stock", "market", "crypto", "bitcoin", "economy", "business", "startup", "company", "profit", "wall street", "bank", "finance", "invest", "money").any { l.contains(it) } ->
                "finance_momentum"
            listOf("horror", "ghost", "cursed", "demon", "haunted", "tartarus", "underworld", "hades", "zeus", "mythology", "monster", "scary", "nightmare", "creepy").any { l.contains(it) } ->
                "dark_horror_tension"
            listOf("space", "planet", "black hole", "quantum", "universe", "galaxy", "nasa", "mars", "rocket", "star", "cosmos", "gravity").any { l.contains(it) } ->
                "cosmic_space"
            listOf("mystery", "vanished", "disappear", "secret", "what if", "hidden", "conspiracy", "unsolved", "clue", "investigat", "mary celeste", "bermuda").any { l.contains(it) } ->
                "mystery_pulse"
            listOf("history", "ancient", "century", "empire", "war", "king", "roman", "egypt", "1800", "1872", "1900", "medieval", "evolution", "biography").any { l.contains(it) } ->
                "historical_strings"
            listOf("podcast", "storytime", "reddit", "commentary", "opinion", "advice", "habits", "lifestyle", "routine", "relationship", "vlog").any { l.contains(it) } ->
                "chill_lofi_story"
            listOf("top 10", "top 5", "facts you", "did you know", "ranked", "tier list", "in 60 seconds", "quick tip").any { l.contains(it) } ->
                "viral_shorts_hook"
            else -> "curious_science"
        }
    }

    suspend fun downloadOrGenerateTrack(context: Context, track: BgmMoodTrack): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, PACK_DIR).apply { mkdirs() }
        val target = File(dir, track.fileName)
        if (target.exists() && target.length() > 40_000L) {
            return@withContext Uri.fromFile(target)
        }
        val cachedRemote = File(dir, track.id + "_remote.ogg")
        if (cachedRemote.exists() && cachedRemote.length() > 60_000L) {
            return@withContext Uri.fromFile(cachedRemote)
        }

        // Optional remote fetch only when URL is provided
        if (track.remoteUrl.startsWith("http")) {
            val downloaded = runCatching {
                val conn = (URL(track.remoteUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "SmotionStudio/11.1 (Android)")
                }
                if (conn.responseCode in 200..299) {
                    val rawExtFile = File(dir, track.id + "_remote.ogg")
                    conn.inputStream.use { inp ->
                        FileOutputStream(rawExtFile).use { out -> inp.copyTo(out) }
                    }
                    conn.disconnect()
                    if (rawExtFile.length() > 60_000L) rawExtFile else null
                } else {
                    conn.disconnect()
                    null
                }
            }.getOrNull()
            if (downloaded != null) return@withContext Uri.fromFile(downloaded)
        }

        // Zero-fail rich musical 24s loopable WAV synthesis
        synthesizeTopicBgmWav(target, track.id)
        Uri.fromFile(target)
    }

    suspend fun autoDownloadAllPacks(context: Context): List<BgmMoodTrack> = withContext(Dispatchers.IO) {
        val catalog = getCatalog(context)
        catalog.forEach { track -> downloadOrGenerateTrack(context, track) }
        getCatalog(context)
    }

    /**
     * Synthesizes a genuinely musical, rhythmic 24-second seamless loopable track with
     * chord progressions, basslines, melodic arpeggios, and genre-appropriate percussion.
     */
    private fun synthesizeTopicBgmWav(outFile: File, moodId: String) {
        val durationSec = 24
        val totalSamples = SAMPLE_RATE * durationSec
        val pcm = ShortArray(totalSamples)

        // 4-bar chord progressions (root, third, fifth, seventh/ninth in Hz)
        val progression: Array<DoubleArray> = when (moodId) {
            "mystery_pulse" -> arrayOf(
                doubleArrayOf(73.42, 146.83, 174.61, 220.00, 329.63), // Dm9
                doubleArrayOf(58.27, 116.54, 146.83, 174.61, 261.63), // Bbmaj7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 293.66), // Cadd9
                doubleArrayOf(55.00, 110.00, 130.81, 164.81, 246.94)  // Am9
            )
            "historical_strings" -> arrayOf(
                doubleArrayOf(82.41, 164.81, 196.00, 246.94, 329.63), // Em
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 261.63), // C
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00), // G
                doubleArrayOf(73.42, 146.83, 185.00, 220.00, 293.66)  // D
            )
            "tech_cyber_beat" -> arrayOf(
                doubleArrayOf(65.41, 130.81, 155.56, 196.00, 293.66), // Cm9
                doubleArrayOf(51.91, 103.83, 130.81, 155.56, 233.08), // Abmaj7
                doubleArrayOf(58.27, 116.54, 146.83, 174.61, 261.63), // Bb
                doubleArrayOf(98.00, 196.00, 233.08, 293.66, 392.00)  // Gm
            )
            "finance_momentum" -> arrayOf(
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00), // G6
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 392.00),// Am7
                doubleArrayOf(82.41, 164.81, 196.00, 246.94, 329.63)  // Em7
            )
            "gaming_anime_hype" -> arrayOf(
                doubleArrayOf(82.41, 164.81, 196.00, 246.94, 329.63), // Em
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 261.63), // C
                doubleArrayOf(73.42, 146.83, 185.00, 220.00, 293.66), // D
                doubleArrayOf(61.74, 123.47, 146.83, 185.00, 246.94)  // Bm
            )
            "dark_horror_tension" -> arrayOf(
                doubleArrayOf(55.00, 110.00, 116.54, 164.81, 220.00), // A phrygian
                doubleArrayOf(58.27, 116.54, 146.83, 174.61, 233.08), // Bb
                doubleArrayOf(55.00, 110.00, 130.81, 155.56, 220.00), // Adim
                doubleArrayOf(49.00, 98.00, 116.54, 146.83, 196.00)   // Gm
            )
            "chill_lofi_story" -> arrayOf(
                doubleArrayOf(73.42, 146.83, 174.61, 220.00, 261.63), // Dm7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 349.23), // G7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 246.94), // Cmaj7
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 392.00) // Am7
            )
            "viral_shorts_hook" -> arrayOf(
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 440.00),// Am
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 349.23), // F
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 329.63), // C
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00)  // G
            )
            "cosmic_space" -> arrayOf(
                doubleArrayOf(65.41, 130.81, 196.00, 246.94, 293.66), // Cmaj9
                doubleArrayOf(73.42, 146.83, 220.00, 261.63, 329.63), // Dm9
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00)  // G6
            )
            else -> arrayOf(
                doubleArrayOf(110.00, 164.81, 220.00, 261.63, 329.63),// Am7
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00, 293.66), // Cadd9
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 392.00)  // G
            )
        }

        val bpm = when (moodId) {
            "gaming_anime_hype" -> 132.0
            "viral_shorts_hook" -> 124.0
            "tech_cyber_beat" -> 120.0
            "finance_momentum" -> 116.0
            "mystery_pulse" -> 112.0
            "curious_science" -> 108.0
            "chill_lofi_story" -> 86.0
            "historical_strings" -> 84.0
            else -> 76.0
        }
        val beatsPerSec = bpm / 60.0
        val hasBeat = moodId in setOf("tech_cyber_beat", "gaming_anime_hype", "viral_shorts_hook", "finance_momentum", "chill_lofi_story", "mystery_pulse")
        var rng = 0x13579BDF

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val loopEnv = when {
                i < 4410 -> i / 4410.0
                i > totalSamples - 4410 -> (totalSamples - i) / 4410.0
                else -> 1.0
            }

            val barIdx = ((t / 3.0).toInt()) % progression.size
            val chord = progression[barIdx]
            val beatPos = t * beatsPerSec
            val beatFrac = beatPos % 1.0
            val eighthPos = (beatPos * 2.0).toInt()
            val eighthFrac = (beatPos * 2.0) % 1.0

            // 1. Warm harmonic pad bed
            val padLfo = 0.72 + 0.28 * sin(2.0 * PI * 0.25 * t)
            var pad = 0.0
            for (k in 0..3) {
                pad += sin(2.0 * PI * chord[k] * t + k * 0.5) * (0.20 / (k + 1.0))
            }
            pad *= padLfo

            // 2. Melodic plucked arpeggio (hooks listener attention)
            val arpNote = chord[1 + (eighthPos % (chord.size - 1))]
            val pluckDecay = if (moodId == "dark_horror_tension" || moodId == "cosmic_space") 3.2 else 7.5
            val pluckEnv = exp(-eighthFrac * pluckDecay)
            val pluck = (sin(2.0 * PI * arpNote * t) + 0.35 * sin(2.0 * PI * arpNote * 2.0 * t)) * pluckEnv * 0.22

            // 3. Punchy sub-bass pulse + soft kick/hat percussion
            var rhythm = 0.0
            if (hasBeat) {
                val kickEnv = exp(-beatFrac * 18.0)
                val kickFreq = 52.0 + 75.0 * exp(-beatFrac * 28.0)
                val kick = sin(2.0 * PI * kickFreq * beatFrac / beatsPerSec) * kickEnv * 0.28
                val bassPulse = sin(2.0 * PI * chord[0] * t) * exp(-beatFrac * 4.5) * 0.24

                // Crisp soft hi-hat on off-beats
                rng = rng * 1103515245 + 12345
                val noise = ((rng ushr 16) and 0x7FFF) / 16384.0 - 1.0
                val hatEnv = if (eighthPos % 2 == 1) exp(-eighthFrac * 35.0) * 0.06 else 0.0
                rhythm = kick + bassPulse + noise * hatEnv
            } else {
                // Cinematic low swell for space / history / horror
                rhythm = sin(2.0 * PI * chord[0] * t) * 0.22 * (0.6 + 0.4 * sin(2.0 * PI * 0.33 * t))
            }

            val mixed = tanh((pad + pluck + rhythm) * 1.18) * loopEnv
            pcm[i] = (mixed.coerceIn(-0.95, 0.95) * 28000.0).toInt().toShort()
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
