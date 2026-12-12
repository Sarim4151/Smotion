package com.sarim.smotion.storage

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.sarim.smotion.media.ResearchPaperAndScienceClient
import com.sarim.smotion.model.SceneBeat
import java.io.File

/**
 * Creator Publishing Helpers for YouTube Studio:
 * - Generates copy-ready YouTube description chapter timestamps (00:00 Hook, 00:18 ...)
 * - Generates standards-compliant .srt closed captions from word-level or scene-level timings
 * - Saves .srt directly to Downloads/Smotion/ without external storage permissions on Android 10+.
 */
object YouTubeExportHelper {

    /**
     * v10.33 1-Tap YouTube Upload Pack:
     * Generates a ready-to-paste Title, Hook Description, exact 00:00 Chapters, Pinned Comment Hook,
     * SEO Hashtags/Tags, and Bibliography from the episode's real scenes.
     */
    fun buildYouTubeUploadPack(
        projectTitle: String,
        channelName: String,
        scriptText: String,
        scenes: List<SceneBeat>
    ): String {
        val cleanTitle = projectTitle.trim().ifBlank {
            scenes.firstOrNull()?.headline?.trim().orEmpty().ifBlank { "New Documentary Episode" }
        }
        val hookLine = scenes.firstOrNull()?.line?.trim().orEmpty().ifBlank { scriptText.trim().take(160) }
        val chapters = buildYouTubeChaptersText(scenes)

        val stopWords = setOf(
            "the", "and", "for", "that", "with", "this", "from", "into", "over", "after", "when",
            "what", "were", "their", "there", "about", "which", "would", "could", "should", "have",
            "been", "more", "than", "only", "still", "most", "some", "very", "just", "they", "them"
        )
        val keywords = "$cleanTitle $scriptText"
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 4 && it !in stopWords }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(8)
        val hashtags = (listOf("documentary", "explained", "history") + keywords.take(4))
            .distinct()
            .take(5)
            .joinToString(" ") { "#$it" }
        val csvTags = (listOf(cleanTitle, channelName.ifBlank { "What If and Why" }, "documentary", "mini documentary") + keywords)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(12)
            .joinToString(", ")

        val pinnedQuestion = if (hookLine.endsWith("?")) {
            "What's your theory? $hookLine Drop your answer below!"
        } else {
            "What surprised you most about $cleanTitle? Let us know in the comments!"
        }

        return buildString {
            appendLine("=== TITLE ===")
            appendLine(cleanTitle)
            appendLine()
            appendLine("=== DESCRIPTION ===")
            appendLine(hookLine)
            appendLine()
            appendLine("Chapters:")
            appendLine(chapters)
            appendLine()
            appendLine(hashtags)
            appendLine()
            appendLine("=== PINNED COMMENT ===")
            appendLine(pinnedQuestion)
            appendLine()
            appendLine("=== YOUTUBE TAGS ===")
            appendLine(csvTags)
        }.trim()
    }

    /**
     * v10.53 YouTube-Compliant Chapters Builder:
     * Enforces YouTube Studio's 00:00 start, strictly ascending timestamps, and >=10s minimum gap
     * between chapters so YouTube always activates clickable progress-bar chapters.
     */
    fun buildYouTubeChaptersOnly(scenes: List<SceneBeat>, minChapterGapMs: Long = 10_000L): String {
        if (scenes.isEmpty()) return "00:00 Intro"
        val sb = StringBuilder()
        var lastEmittedMs = -minChapterGapMs
        var lastStamp = ""
        scenes.forEachIndexed { idx, scene ->
            val explicitChapter = scene.chapterTitle.trim().isNotBlank()
            val gapOk = (scene.startMs - lastEmittedMs) >= minChapterGapMs
            val include = idx == 0 || gapOk || (explicitChapter && scene.startMs > lastEmittedMs)
            if (!include) return@forEachIndexed

            val stamp = if (idx == 0) "00:00" else formatChapterTime(scene.startMs)
            if (idx > 0 && stamp == lastStamp) return@forEachIndexed

            val rawLabel = scene.chapterTitle.trim().ifBlank {
                scene.headline.trim().ifBlank {
                    scene.line.trim().split(Regex("\\s+")).take(5).joinToString(" ")
                }
            }
            val cleanLabel = rawLabel.replace(Regex("[\r\n\t]+"), " ").replace(Regex("\\s{2,}"), " ").trim().take(56)
                .ifBlank { "Part ${idx + 1}" }
            sb.appendLine("$stamp $cleanLabel")
            lastEmittedMs = if (idx == 0) 0L else scene.startMs
            lastStamp = stamp
        }
        return sb.toString().trim()
    }

    fun buildYouTubeChaptersText(scenes: List<SceneBeat>, minChapterGapMs: Long = 10_000L): String {
        val chaptersOnly = buildYouTubeChaptersOnly(scenes, minChapterGapMs)
        val sb = StringBuilder(chaptersOnly)
        val bib = ResearchPaperAndScienceClient.formatYouTubeBibliography(scenes)
        if (bib.isNotBlank() && !bib.contains("No citations added yet")) {
            sb.appendLine()
            sb.appendLine()
            sb.appendLine(bib)
        }
        return sb.toString().trim()
    }

    fun buildSrtContent(scenes: List<SceneBeat>): String {
        val sb = StringBuilder()
        var cueIndex = 1
        var lastEndMs = 0L
        for (scene in scenes) {
            if (scene.words.isNotEmpty()) {
                // Group 5–6 words per subtitle card with strictly monotonic non-overlapping cues
                val chunks = scene.words.chunked(6)
                for (chunk in chunks) {
                    val start = chunk.first().startMs.coerceAtLeast(lastEndMs)
                    val end = chunk.last().endMs.coerceAtLeast(start + 350L)
                    val text = chunk.joinToString(" ") { it.word }
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (text.isNotBlank()) {
                        sb.appendLine(cueIndex++)
                        sb.appendLine("${formatSrtTime(start)} --> ${formatSrtTime(end)}")
                        sb.appendLine(text)
                        sb.appendLine()
                        lastEndMs = end
                    }
                }
            } else if (scene.line.isNotBlank()) {
                val start = scene.startMs.coerceAtLeast(lastEndMs)
                val end = scene.endMs.coerceAtLeast(start + 800L)
                val text = scene.line.replace(Regex("\\s+"), " ").trim()
                sb.appendLine(cueIndex++)
                sb.appendLine("${formatSrtTime(start)} --> ${formatSrtTime(end)}")
                sb.appendLine(text)
                sb.appendLine()
                lastEndMs = end
            }
        }
        return sb.toString().trim() + "\n"
    }

    fun saveSrtToDownloads(context: Context, projectTitle: String, scenes: List<SceneBeat>): String? {
        val srtText = buildSrtContent(scenes)
        val safeTitle = projectTitle.trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(36)
            .ifBlank { "Smotion_Episode" }
        val fileName = "${safeTitle}_captions.srt"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Smotion")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(srtText.toByteArray(Charsets.UTF_8))
                }
                "Downloads/Smotion/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Smotion"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                outFile.writeText(srtText, Charsets.UTF_8)
                outFile.absolutePath
            }
        }.getOrNull()
    }

    private fun formatChapterTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format("%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }

    private fun formatSrtTime(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val mins = (clamped % 3_600_000L) / 60_000L
        val secs = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format("%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }
}
