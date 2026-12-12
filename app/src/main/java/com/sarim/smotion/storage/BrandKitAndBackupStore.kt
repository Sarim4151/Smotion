package com.sarim.smotion.storage

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.sarim.smotion.model.ExportQualityProfile
import android.net.Uri
import com.sarim.smotion.audio.VoiceoverAligner
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.VoxGraphicOverlay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * v9.6 Saved Brand Kit Defaults, Full-Project .smotion.json Backup Exporter,
 * and Render File-Size / Duration Estimator.
 */
object BrandKitAndBackupStore {

    private const val PREFS = "smotion_brand_kit_v96"

    data class SavedBrandKit(
        val channelWatermark: String,
        val themeName: String,
        val colorGradeName: String,
        val captionStyleName: String,
        val voiceGain: Float,
        val bgmGain: Float,
        val sfxGain: Float,
        val exportProfileName: String,
        val letterbox235: Boolean,
        val globalCaptionsEnabled: Boolean = true,
        val hideSourceCitationsByDefault: Boolean = false,
        val enableAutoSfx: Boolean = true,
        val posterize12Fps: Boolean = true,
        val filmGrainVignette: Boolean = true,
        val showRetentionBar: Boolean = true,
        val showSubscribeStamp: Boolean = true,
        val enablePaperTearHook: Boolean = true,
        val customIntroVideoUri: String? = null,
        val customOutroVideoUri: String? = null
    )

    fun saveBrandKit(context: Context, kit: SavedBrandKit) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("channelWatermark", kit.channelWatermark)
            .putString("themeName", kit.themeName)
            .putString("colorGradeName", kit.colorGradeName)
            .putString("captionStyleName", kit.captionStyleName)
            .putFloat("voiceGain", kit.voiceGain)
            .putFloat("bgmGain", kit.bgmGain)
            .putFloat("sfxGain", kit.sfxGain)
            .putString("exportProfileName", kit.exportProfileName)
            .putBoolean("letterbox235", kit.letterbox235)
            .putBoolean("globalCaptionsEnabled", kit.globalCaptionsEnabled)
            .putBoolean("hideSourceCitationsByDefault", kit.hideSourceCitationsByDefault)
            .putBoolean("enableAutoSfx", kit.enableAutoSfx)
            .putBoolean("posterize12Fps", kit.posterize12Fps)
            .putBoolean("filmGrainVignette", kit.filmGrainVignette)
            .putBoolean("showRetentionBar", kit.showRetentionBar)
            .putBoolean("showSubscribeStamp", kit.showSubscribeStamp)
            .putBoolean("enablePaperTearHook", kit.enablePaperTearHook)
            .putString("customIntroVideoUri", kit.customIntroVideoUri)
            .putString("customOutroVideoUri", kit.customOutroVideoUri)
            .apply()
    }

    fun loadBrandKit(context: Context): SavedBrandKit? {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!sp.contains("channelWatermark")) return null
        return SavedBrandKit(
            channelWatermark = sp.getString("channelWatermark", "WHAT, IF AND WHY?") ?: "WHAT, IF AND WHY?",
            themeName = sp.getString("themeName", "EDITORIAL_DARK") ?: "EDITORIAL_DARK",
            colorGradeName = sp.getString("colorGradeName", "ORIGINAL") ?: "ORIGINAL",
            captionStyleName = sp.getString("captionStyleName", "VOX_CLASSIC_BAR") ?: "VOX_CLASSIC_BAR",
            voiceGain = sp.getFloat("voiceGain", 1.0f),
            bgmGain = sp.getFloat("bgmGain", 1.0f),
            sfxGain = sp.getFloat("sfxGain", 1.0f),
            exportProfileName = sp.getString("exportProfileName", "YOUTUBE_STANDARD_1080P") ?: "YOUTUBE_STANDARD_1080P",
            letterbox235 = sp.getBoolean("letterbox235", false),
            globalCaptionsEnabled = sp.getBoolean("globalCaptionsEnabled", true),
            hideSourceCitationsByDefault = sp.getBoolean("hideSourceCitationsByDefault", false),
            enableAutoSfx = sp.getBoolean("enableAutoSfx", true),
            posterize12Fps = sp.getBoolean("posterize12Fps", true),
            filmGrainVignette = sp.getBoolean("filmGrainVignette", true),
            showRetentionBar = sp.getBoolean("showRetentionBar", true),
            showSubscribeStamp = sp.getBoolean("showSubscribeStamp", true),
            enablePaperTearHook = sp.getBoolean("enablePaperTearHook", true),
            customIntroVideoUri = sp.getString("customIntroVideoUri", null),
            customOutroVideoUri = sp.getString("customOutroVideoUri", null)
        )
    }

    fun estimateExportStats(scenes: List<SceneBeat>, profile: ExportQualityProfile): String {
        val totalSec = ((scenes.maxOfOrNull { it.endMs } ?: 0L) / 1000.0).coerceAtLeast(1.0)
        val totalFrames = (totalSec * profile.fps).toInt()
        val estMb = ((profile.bitrate + 128_000) * totalSec) / (8.0 * 1024.0 * 1024.0)
        return "Est. ${String.format("%.1f", totalSec)}s • $totalFrames frames (${profile.fps} fps) • ~${String.format("%.1f", estMb)} MB MP4"
    }

    fun exportProjectJsonBackup(context: Context, projectTitle: String, scenes: List<SceneBeat>): String? {
        val rootObj = JSONObject().apply {
            put("app", "Smotion")
            put("version", "9.6.0")
            put("title", projectTitle)
            put("exportedAtMs", System.currentTimeMillis())
            val arr = JSONArray()
            scenes.forEach { s ->
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("headline", s.headline)
                    put("line", s.line)
                    put("surroundings", s.surroundings)
                    put("startMs", s.startMs)
                    put("endMs", s.endMs)
                    put("graphicOverlay", s.graphicOverlay.key)
                    put("graphicCalloutText", s.graphicCalloutText)
                    put("sourceCitation", s.sourceCitation)
                    put("sfxCue", s.sfxCue.key)
                    put("particlePreset", s.particlePreset.key)
                    put("vfxPreset", s.vfxPreset.key)
                    put("transitionType", s.transitionType.key)
                    put("cameraMotion", s.cameraMotion.key)
                    put("chapterTitle", s.chapterTitle)
                    put("chartDataSpec", s.chartDataSpec)
                    put("animation", s.animation.key)
                    put("boardSurface", s.boardSurface.key)
                    put("guidedComicPanelPan", s.guidedComicPanelPan)
                })
            }
            put("scenes", arr)
        }
        val jsonText = rootObj.toString(2)
        val safeTitle = projectTitle.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "Smotion_Project" }
        val fileName = "${safeTitle}.smotion.json"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Smotion")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
                "Downloads/Smotion/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Smotion").apply { mkdirs() }
                val outFile = File(dir, fileName)
                outFile.writeText(jsonText, Charsets.UTF_8)
                outFile.absolutePath
            }
        }.getOrNull()
    }

    data class ImportedProjectBackup(
        val title: String,
        val scenes: List<SceneBeat>
    )

    fun importProjectJsonBackup(context: Context, uri: Uri): ImportedProjectBackup? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return@runCatching null
            val root = JSONObject(raw)
            val title = root.optString("title", "Restored Smotion Project").ifBlank { "Restored Smotion Project" }
            val arr = root.optJSONArray("scenes") ?: return@runCatching null
            val restored = mutableListOf<SceneBeat>()
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                val id = s.optInt("id", i + 1)
                val line = s.optString("line", "")
                val headline = s.optString("headline", "SCENE $id")
                val startMs = s.optLong("startMs", i * 4000L)
                val endMs = s.optLong("endMs", startMs + 4000L).coerceAtLeast(startMs + 1000L)
                val words = VoiceoverAligner.buildWordTimings(line, startMs, endMs)
                val defaultAssets = listOf(
                    AssetRequirement("backup_${id}_bg", id, AssetRole.BACKGROUND, "Background for $headline", "photo or video clip"),
                    AssetRequirement("backup_${id}_sub", id, AssetRole.MAIN_SUBJECT, "Main visual for $headline", "photo or PNG cutout")
                )
                restored.add(
                    SceneBeat(
                        id = id,
                        line = line,
                        headline = headline,
                        surroundings = s.optString("surroundings", ""),
                        animation = MotionPreset.fromKey(s.optString("animation", "pop_in")),
                        graphicOverlay = VoxGraphicOverlay.fromKey(s.optString("graphicOverlay", "none")),
                        graphicCalloutText = s.optString("graphicCalloutText", ""),
                        sourceCitation = s.optString("sourceCitation", ""),
                        sfxCue = SceneSfxCue.fromKey(s.optString("sfxCue", "auto")),
                        boardSurface = BoardSurface.fromKey(s.optString("boardSurface", "none")),
                        startMs = startMs,
                        endMs = endMs,
                        words = words,
                        assets = defaultAssets,
                        particlePreset = SceneParticlePreset.fromKey(s.optString("particlePreset", "auto")),
                        vfxPreset = SceneVfxPreset.fromKey(s.optString("vfxPreset", "auto")),
                        transitionType = SceneTransitionType.fromKey(s.optString("transitionType", "paper_wipe")),
                        cameraMotion = CameraMotionPreset.fromKey(s.optString("cameraMotion", "zoom_in")),
                        chapterTitle = s.optString("chapterTitle", ""),
                        chartDataSpec = s.optString("chartDataSpec", ""),
                        guidedComicPanelPan = s.optBoolean("guidedComicPanelPan", false)
                    )
                )
            }
            if (restored.isEmpty()) null else ImportedProjectBackup(title, restored)
        }.getOrNull()
    }
}
