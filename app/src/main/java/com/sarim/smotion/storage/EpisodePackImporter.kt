package com.sarim.smotion.storage

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.VoxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Optional Gemini Episode Pack Sync Importer (.zip or .json or pasted JSON):
 * Lets Gemini generate a complete, script-tailored Episode Pack containing:
 * - Episode metadata (title, script, theme, aspect format, host puppet persona, watermark)
 * - Exact scene-by-scene breakdown (headlines, lines, overlays, diagrams, citations, SFX, acts)
 * - Optional bundled image/GIF/audio assets inside the ZIP (or direct public URLs)
 * All unpacked assets are automatically saved into the Reusable Asset Vault so they can be
 * reused in future videos or deleted anytime.
 */
object EpisodePackImporter {

    data class ImportedEpisodePack(
        val title: String,
        val script: String,
        val theme: VoxTheme?,
        val aspectFormat: AspectFormat?,
        val hostPersona: HostPuppetPersona?,
        val channelWatermark: String?,
        val scenes: List<SceneBeat>,
        val bundledAssetsCount: Int,
        val voiceoverUri: Uri? = null,
        val bgmUri: Uri? = null
    )

    suspend fun importFromUri(context: Context, uri: Uri): Result<ImportedEpisodePack> = withContext(Dispatchers.IO) {
        runCatching {
            val packDir = File(context.filesDir, "vault_media/pack_${System.currentTimeMillis()}").apply { mkdirs() }
            val mime = context.contentResolver.getType(uri)?.lowercase() ?: ""
            val uriStr = uri.toString().lowercase()
            val isZip = mime.contains("zip") || uriStr.endsWith(".zip")

            var jsonText: String? = null
            val extractedFiles = mutableMapOf<String, File>()

            if (isZip) {
                context.contentResolver.openInputStream(uri)?.use { raw ->
                    ZipInputStream(raw).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val safeName = File(entry.name).name
                                if (safeName.endsWith(".json", ignoreCase = true) && jsonText == null) {
                                    jsonText = zis.readBytes().toString(Charsets.UTF_8)
                                } else if (safeName.isNotBlank()) {
                                    val outFile = File(packDir, safeName)
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                    extractedFiles[safeName.lowercase()] = outFile
                                    extractedFiles[entry.name.lowercase()] = outFile
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
            } else {
                jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }

            val rawJson = jsonText?.trim().orEmpty()
            require(rawJson.isNotBlank()) { "No episode.json found in the selected file." }
            parseEpisodeJson(context, rawJson, extractedFiles, packDir)
        }
    }

    suspend fun importFromRawJson(context: Context, rawJson: String): Result<ImportedEpisodePack> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            require(cleaned.startsWith("{")) { "Paste a valid Smotion Episode Pack JSON starting with '{'." }
            val packDir = File(context.filesDir, "vault_media/pack_${System.currentTimeMillis()}").apply { mkdirs() }
            parseEpisodeJson(context, cleaned, emptyMap(), packDir)
        }
    }

    private fun parseEpisodeJson(
        context: Context,
        rawJson: String,
        extractedFiles: Map<String, File>,
        packDir: File
    ): ImportedEpisodePack {
        val root = JSONObject(rawJson)
        val title = root.optString("title", "What, If and Why?").ifBlank { "What, If and Why?" }
        val theme = root.optString("theme", "").takeIf { it.isNotBlank() }?.let { raw ->
            VoxTheme.entries.firstOrNull { it.name.equals(raw, true) || it.label.equals(raw, true) }
        }
        val aspectFormat = root.optString("aspectFormat", "").takeIf { it.isNotBlank() }?.let { raw ->
            if (raw.contains("16:9") || raw.contains("HORIZ", true)) AspectFormat.HORIZONTAL_16_9 else AspectFormat.VERTICAL_9_16
        }
        val hostPersona = root.optString("hostPersona", "").takeIf { it.isNotBlank() }?.let { raw ->
            HostPuppetPersona.entries.firstOrNull { it.name.equals(raw, true) || it.key.equals(raw, true) }
        }
        val watermark = root.optString("channelWatermark", "").takeIf { it.isNotBlank() }

        var bundledCount = 0
        val voFile = root.optString("voiceoverFile", "").lowercase().takeIf { it.isNotBlank() }?.let { extractedFiles[it] }
        val bgmFile = root.optString("bgmFile", "").lowercase().takeIf { it.isNotBlank() }?.let { extractedFiles[it] }

        val scenesArr = root.optJSONArray("scenes") ?: JSONArray()
        val scenes = mutableListOf<SceneBeat>()
        var cursorMs = 0L

        for (i in 0 until scenesArr.length()) {
            val s = scenesArr.getJSONObject(i)
            val id = s.optInt("id", i + 1)
            val line = s.optString("line", "").trim()
            val headline = s.optString("headline", title).trim()
            val surroundings = s.optString("surroundings", "").trim()
            val durMs = s.optLong("durationMs", (line.split(Regex("\\s+")).size * 440L).coerceIn(3200L, 11000L))
            val startMs = cursorMs
            val endMs = startMs + durMs
            cursorMs = endMs

            val wordsList = line.split(Regex("\\s+")).filter { it.isNotBlank() }
            val wDur = if (wordsList.isNotEmpty()) durMs / wordsList.size else durMs
            val captionWords = wordsList.mapIndexed { wi, w ->
                CaptionWord(w, startMs + wi * wDur, (startMs + (wi + 1) * wDur).coerceAtMost(endMs))
            }

            // Resolve bundled file OR remote URL asset and save permanently into Asset Vault!
            val assets = mutableListOf<AssetRequirement>()
            val assetFile = s.optString("assetFile", "").trim()
            val assetUrl = s.optString("assetUrl", "").trim()
            val assetRole = AssetRole.fromKey(s.optString("assetRole", "main_subject"))
            val assetPrompt = s.optString("assetPrompt", headline).ifBlank { headline }

            var resolvedUri: Uri? = null
            var mediaKind = MediaKind.IMAGE

            if (assetFile.isNotBlank()) {
                val f = extractedFiles[assetFile.lowercase()]
                if (f != null && f.exists()) {
                    resolvedUri = Uri.fromFile(f)
                    mediaKind = detectKind(f.name)
                    AssetVaultStore.saveAssetToVault(context, headline.take(28), assetRole, resolvedUri.toString(), mediaKind, "$headline $assetPrompt")
                    bundledCount++
                }
            } else if (assetUrl.startsWith("http")) {
                val dlFile = downloadAssetToPack(assetUrl, packDir, "scene_${id}_asset")
                if (dlFile != null) {
                    resolvedUri = Uri.fromFile(dlFile)
                    mediaKind = detectKind(dlFile.name)
                    AssetVaultStore.saveAssetToVault(context, headline.take(28), assetRole, resolvedUri.toString(), mediaKind, "$headline $assetPrompt")
                    bundledCount++
                }
            }

            val packAssetAnim = s.optString("assetAnimation", "").trim().uppercase().ifBlank {
                com.sarim.smotion.ai.VoxDirectorPlaybook.inferAssetAnimation(
                    role = assetRole,
                    mediaKindName = mediaKind.name,
                    promptHint = "$assetPrompt $assetFile",
                    line = line,
                    sceneIndex = i,
                    totalScenes = scenesArr.length(),
                    assetIndex = 0
                )
            }
            assets.add(
                AssetRequirement(
                    assetId = "pack_${id}_main",
                    sceneId = id,
                    role = assetRole,
                    promptToUser = assetPrompt,
                    importedUri = resolvedUri,
                    mediaKind = mediaKind,
                    useStickerCutout = assetRole != AssetRole.BACKGROUND,
                    removeLightBackground = assetRole != AssetRole.BACKGROUND,
                    fromVault = resolvedUri != null,
                    assetAnimation = packAssetAnim
                )
            )

            val boardLinesArr = s.optJSONArray("boardLines") ?: JSONArray()
            val boardLines = buildList {
                for (b in 0 until boardLinesArr.length()) add(boardLinesArr.getString(b))
            }

            scenes.add(
                SceneBeat(
                    id = id,
                    line = line,
                    headline = headline,
                    surroundings = surroundings,
                    techniqueNote = s.optString("techniqueNote", "Gemini Episode Pack"),
                    animation = MotionPreset.fromKey(s.optString("animation", "pop_in")),
                    graphicOverlay = VoxGraphicOverlay.fromKey(s.optString("graphicOverlay", "none")),
                    graphicCalloutText = s.optString("graphicCalloutText", ""),
                    sourceCitation = s.optString("sourceCitation", ""),
                    sfxCue = SceneSfxCue.fromKey(s.optString("sfxCue", "auto")),
                    boardSurface = BoardSurface.fromKey(s.optString("boardSurface", "none")),
                    boardLines = boardLines,
                    scienceDiagram = ScienceDiagramType.fromKey(s.optString("scienceDiagram", "none")),
                    storyAct = StoryAct.fromKey(s.optString("storyAct", "none")),
                    showActBumper = s.optBoolean("showActBumper", false),
                    startMs = startMs,
                    endMs = endMs,
                    words = captionWords,
                    assets = assets,
                    style = if (s.optBoolean("guidedComicPanelPan", false) || theme == VoxTheme.COMIC_POP) {
                        com.sarim.smotion.model.SceneStyleConfig(
                            pureCutoutMode = false,
                            paperDioramaPreset = "NONE",
                            stopMotionFps = 0,
                            shadow3dDepth = 0.55f,
                            hideAutoProp = true,
                            emphasizedWords = com.sarim.smotion.ai.VoxDirectorPlaybook.inferEmphasizedWords(line, headline)
                        )
                    } else com.sarim.smotion.model.SceneStyleConfig(
                        hideAutoProp = assets.any { it.importedUri != null },
                        emphasizedWords = com.sarim.smotion.ai.VoxDirectorPlaybook.inferEmphasizedWords(line, headline)
                    ),
                    particlePreset = SceneParticlePreset.fromKey(s.optString("particlePreset", "auto")),
                    vfxPreset = SceneVfxPreset.fromKey(s.optString("vfxPreset", "auto")),
                    transitionType = SceneTransitionType.fromKey(s.optString("transitionType", "paper_wipe")),
                    cameraMotion = CameraMotionPreset.fromKey(s.optString("cameraMotion", "zoom_in")),
                    chartDataSpec = s.optString("chartDataSpec", ""),
                    chapterTitle = s.optString("chapterTitle", ""),
                    guidedComicPanelPan = s.optBoolean("guidedComicPanelPan", theme == VoxTheme.COMIC_POP)
                )
            )
        }

        val fullScript = root.optString("script", "").ifBlank {
            scenes.joinToString("\n\n") { it.line }
        }

        return ImportedEpisodePack(
            title = title,
            script = fullScript,
            theme = theme,
            aspectFormat = aspectFormat,
            hostPersona = hostPersona,
            channelWatermark = watermark,
            scenes = scenes,
            bundledAssetsCount = bundledCount,
            voiceoverUri = voFile?.let { Uri.fromFile(it) },
            bgmUri = bgmFile?.let { Uri.fromFile(it) }
        )
    }

    private fun downloadAssetToPack(urlStr: String, dir: File, baseName: String): File? {
        return runCatching {
            val ext = if (urlStr.lowercase().contains(".png")) "png" else if (urlStr.lowercase().contains(".gif")) "gif" else "jpg"
            val out = File(dir, "$baseName.$ext")
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 10000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SmotionDocumentaryApp/7.6 (Android)")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { inp -> FileOutputStream(out).use { fos -> inp.copyTo(fos) } }
                conn.disconnect()
                if (out.length() > 1024L) out else null
            } else {
                conn.disconnect()
                null
            }
        }.getOrNull()
    }

    private fun detectKind(name: String): MediaKind {
        val l = name.lowercase()
        return when {
            l.endsWith(".gif") -> MediaKind.GIF
            l.endsWith(".mp4") || l.endsWith(".webm") || l.endsWith(".mov") -> MediaKind.VIDEO_CLIP
            else -> MediaKind.IMAGE
        }
    }
}
