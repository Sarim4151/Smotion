package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.sarim.smotion.model.SceneBeat
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min

/**
 * v11.0 Universal Creator Audio & Viral Shorts Engine (100% Offline):
 * 1. Smart Dead-Air / Silence Trimmer (compresses pauses > 650ms down to crisp 220ms breaths)
 * 2. 1-Tap Extract Audio from any imported Video (.mp4/.mov/.mkv) via MediaExtractor + MediaMuxer
 * 3. Auto Beat-Sync Scene Cutter (snaps scene boundaries to nearest musical beat onset)
 * 4. 1-Tap Viral Shorts Auto-Clipper (scores scenes and extracts the highest-retention 20–55s window)
 */
object AudioToolsAndClipperEngine {

    /**
     * Compresses long silent runs in 44.1 kHz mono PCM while preserving natural 220ms documentary breaths
     * and applying 10ms crossfades at every splice so there are zero clicks or pops.
     */
    fun trimDeadAirPcm(
        pcm: FloatArray,
        sampleRate: Int = 44100,
        silenceThreshold: Float = 0.014f,
        minSilenceMs: Int = 650,
        keepBreathMs: Int = 220
    ): FloatArray {
        if (pcm.isEmpty()) return pcm
        val windowSamples = (sampleRate * 20) / 1000 // 20ms RMS window
        val minSilentWindows = (minSilenceMs / 20).coerceAtLeast(4)
        val keepBreathSamples = ((sampleRate * keepBreathMs) / 1000).coerceAtLeast(windowSamples)
        val fadeSamples = ((sampleRate * 10) / 1000).coerceAtLeast(16)

        val numWindows = (pcm.size + windowSamples - 1) / windowSamples
        val isSilent = BooleanArray(numWindows) { w ->
            val start = w * windowSamples
            val end = min(pcm.size, start + windowSamples)
            var peak = 0f
            for (i in start until end) {
                val a = abs(pcm[i])
                if (a > peak) peak = a
            }
            peak < silenceThreshold
        }

        val out = ArrayList<Float>(pcm.size)
        var w = 0
        while (w < numWindows) {
            if (!isSilent[w]) {
                val start = w * windowSamples
                val end = min(pcm.size, start + windowSamples)
                for (i in start until end) out.add(pcm[i])
                w++
            } else {
                var runEnd = w
                while (runEnd < numWindows && isSilent[runEnd]) runEnd++
                val runWindows = runEnd - w
                val startSample = w * windowSamples
                val endSample = min(pcm.size, runEnd * windowSamples)
                if (runWindows < minSilentWindows) {
                    for (i in startSample until endSample) out.add(pcm[i])
                } else {
                    val halfKeep = keepBreathSamples / 2
                    val headEnd = min(endSample, startSample + halfKeep)
                    val tailStart = (endSample - halfKeep).coerceAtLeast(headEnd)
                    for (i in startSample until headEnd) {
                        val rem = headEnd - i
                        val gain = if (rem < fadeSamples) rem.toFloat() / fadeSamples else 1f
                        out.add(pcm[i] * gain)
                    }
                    for (i in tailStart until endSample) {
                        val pos = i - tailStart
                        val gain = if (pos < fadeSamples) pos.toFloat() / fadeSamples else 1f
                        out.add(pcm[i] * gain)
                    }
                }
                w = runEnd
            }
        }
        return FloatArray(out.size) { out[it] }
    }

    /**
     * Writes 44.1 kHz mono Float PCM to a standard 16-bit WAV file.
     */
    fun writeMonoWav16(target: File, pcm: FloatArray, sampleRate: Int = 44100) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }.array()
        FileOutputStream(target).use { fos ->
            fos.write(header)
            val buf = ByteBuffer.allocate(min(65536, maxOf(2, dataSize))).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) {
                if (buf.remaining() < 2) {
                    fos.write(buf.array(), 0, buf.position())
                    buf.clear()
                }
                val v = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                buf.putShort(v)
            }
            if (buf.position() > 0) fos.write(buf.array(), 0, buf.position())
        }
    }

    /**
     * Extracts the raw audio track from any video URI into an M4A file in cacheDir (zero re-encoding!).
     */
    fun extractAudioFromVideo(context: Context, videoUri: Uri): File? {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null
            extractor.selectTrack(audioTrackIndex)
            val outFile = File(context.cacheDir, "smotion_extracted_audio_${System.currentTimeMillis()}.m4a")
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()
            val buf = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val sz = extractor.readSampleData(buf, 0)
                if (sz < 0) break
                info.offset = 0
                info.size = sz
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrack, buf, info)
                extractor.advance()
            }
            outFile
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Snaps internal scene boundaries to the nearest musical beat onset within ±450ms
     * while preserving monotonic durations (>= 800ms per scene).
     */
    fun snapScenesToBeats(scenes: List<SceneBeat>, beatTimesMs: List<Long>, maxSnapMs: Long = 450L): List<SceneBeat> {
        if (scenes.size < 2 || beatTimesMs.isEmpty()) return scenes
        val mutable = scenes.toMutableList()
        for (i in 0 until mutable.lastIndex) {
            val cur = mutable[i]
            val next = mutable[i + 1]
            val boundary = cur.endMs
            val nearest = beatTimesMs.minByOrNull { abs(it - boundary) } ?: continue
            if (abs(nearest - boundary) <= maxSnapMs) {
                val minAllowed = cur.startMs + 800L
                val maxAllowed = next.endMs - 800L
                if (nearest in minAllowed..maxAllowed) {
                    mutable[i] = cur.copy(endMs = nearest)
                    mutable[i + 1] = next.copy(startMs = nearest)
                }
            }
        }
        return mutable
    }

    /**
     * Scores scenes by hook/energy density and selects the strongest 20–55 second contiguous
     * window for a 1-tap 9:16 Viral Short, re-zeroing timestamps cleanly to start at 0ms.
     */
    fun extractBestViralShortWindow(
        scenes: List<SceneBeat>,
        targetMinMs: Long = 20_000L,
        targetMaxMs: Long = 55_000L
    ): Pair<List<SceneBeat>, Long> {
        if (scenes.isEmpty()) return emptyList<SceneBeat>() to 0L
        fun scoreScene(s: SceneBeat): Double {
            var sc = 1.0
            val txt = "${s.headline} ${s.line}".lowercase()
            if (txt.contains("?") || txt.contains("!")) sc += 2.2
            if (Regex("""\b(why|how|secret|never|million|billion|shocking|truth|mystery|suddenly|zero)\b""").containsMatchIn(txt)) sc += 2.5
            if (Regex("""\d+""").containsMatchIn(txt)) sc += 1.4
            if (s.graphicOverlay.key != "none") sc += 1.2
            return sc
        }

        var bestStart = 0
        var bestEnd = 0
        var bestScore = -1.0
        for (i in scenes.indices) {
            var dur = 0L
            var sum = 0.0
            for (j in i until scenes.size) {
                dur += (scenes[j].endMs - scenes[j].startMs).coerceAtLeast(500L)
                sum += scoreScene(scenes[j])
                if (dur in targetMinMs..targetMaxMs) {
                    val density = sum / (j - i + 1).toDouble()
                    if (density > bestScore) {
                        bestScore = density
                        bestStart = i
                        bestEnd = j
                    }
                }
                if (dur > targetMaxMs) break
            }
        }
        if (bestScore < 0.0) {
            // Short project: take first scenes up to targetMaxMs
            var acc = 0L
            var endIdx = 0
            for (i in scenes.indices) {
                acc += (scenes[i].endMs - scenes[i].startMs).coerceAtLeast(500L)
                endIdx = i
                if (acc >= targetMaxMs) break
            }
            bestStart = 0
            bestEnd = endIdx
        }

        val slice = scenes.subList(bestStart, bestEnd + 1)
        val offsetMs = slice.first().startMs
        val rezeroed = slice.mapIndexed { idx, s ->
            val newStart = (s.startMs - offsetMs).coerceAtLeast(0L)
            val newEnd = (s.endMs - offsetMs).coerceAtLeast(newStart + 500L)
            val shiftedWords = s.words.map { w ->
                w.copy(
                    startMs = (w.startMs - offsetMs).coerceAtLeast(0L),
                    endMs = (w.endMs - offsetMs).coerceAtLeast(100L)
                )
            }
            s.copy(id = idx + 1, startMs = newStart, endMs = newEnd, words = shiftedWords)
        }
        return rezeroed to offsetMs
    }
}
