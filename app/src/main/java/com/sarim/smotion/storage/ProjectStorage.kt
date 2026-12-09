package com.sarim.smotion.storage

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneStyleConfig
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.model.CreatorStylePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.VoxTheme
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class SavedAssetDto(
    val assetId: String,
    val sceneId: Int,
    val roleKey: String,
    val promptToUser: String,
    val mediaHint: String,
    val uriString: String? = null,
    val mediaKindName: String = MediaKind.IMAGE.name,
    val useStickerCutout: Boolean = true,
    val removeLightBackground: Boolean = true,
    val skipped: Boolean = false
)

@Serializable
data class SavedSceneDto(
    val id: Int,
    val line: String,
    val headline: String,
    val surroundings: String,
    val techniqueNote: String = "",
    val animationKey: String,
    val graphicOverlayKey: String = "none",
    val graphicCalloutText: String = "",
    val sourceCitation: String = "",
    val sfxCueKey: String = "auto",
    val boardSurfaceKey: String = "none",
    val boardLines: List<String> = emptyList(),
    val scienceDiagramKey: String = "none",
    val storyActKey: String = "none",
    val showActBumper: Boolean = false,
    val startMs: Long,
    val endMs: Long,
    val words: List<CaptionWord>,
    val assets: List<SavedAssetDto>,
    val style: SceneStyleConfig = SceneStyleConfig(),
    val approved: Boolean = false
)

@Serializable
data class SavedProjectDto(
    val title: String,
    val scriptText: String,
    val voiceoverUri: String? = null,
    val voiceoverName: String? = null,
    val voiceoverDurationMs: Long? = null,
    val bgmUri: String? = null,
    val bgmName: String? = null,
    val enableAutoSfx: Boolean = true,
    val aspectName: String = AspectFormat.VERTICAL_9_16.name,
    val themeName: String = VoxTheme.EDITORIAL_DARK.name,
    val stylePresetName: String = CreatorStylePreset.WHAT_IF_AND_WHY.name,
    val posterize12Fps: Boolean = true,
    val filmGrainVignette: Boolean = true,
    val channelWatermark: String = "WHAT, IF AND WHY?",
    val showChannelWatermark: Boolean = true,
    val voiceEnhancerEnabled: Boolean = true,
    val activeSceneIndex: Int = 0,
    val scenes: List<SavedSceneDto> = emptyList()
)

class ProjectStorage(context: Context) {

    private val file = File(context.filesDir, "smotion_autosave_v3.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }

    fun hasSavedProject(): Boolean = file.exists() && file.length() > 10L

    fun save(dto: SavedProjectDto) {
        try {
            file.writeText(json.encodeToString(dto), Charsets.UTF_8)
        } catch (_: Throwable) {
        }
    }

    fun load(): SavedProjectDto? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString<SavedProjectDto>(file.readText(Charsets.UTF_8))
        } catch (_: Throwable) {
            null
        }
    }

    fun toDto(scene: SceneBeat): SavedSceneDto = SavedSceneDto(
        id = scene.id,
        line = scene.line,
        headline = scene.headline,
        surroundings = scene.surroundings,
        techniqueNote = scene.techniqueNote,
        animationKey = scene.animation.key,
        graphicOverlayKey = scene.graphicOverlay.key,
        graphicCalloutText = scene.graphicCalloutText,
        sourceCitation = scene.sourceCitation,
        sfxCueKey = scene.sfxCue.key,
        boardSurfaceKey = scene.boardSurface.key,
        boardLines = scene.boardLines,
        scienceDiagramKey = scene.scienceDiagram.key,
        storyActKey = scene.storyAct.key,
        showActBumper = scene.showActBumper,
        startMs = scene.startMs,
        endMs = scene.endMs,
        words = scene.words,
        assets = scene.assets.map { a ->
            SavedAssetDto(
                assetId = a.assetId,
                sceneId = a.sceneId,
                roleKey = a.role.key,
                promptToUser = a.promptToUser,
                mediaHint = a.mediaHint,
                uriString = a.importedUri?.toString(),
                mediaKindName = a.mediaKind.name,
                useStickerCutout = a.useStickerCutout,
                removeLightBackground = a.removeLightBackground,
                skipped = a.skipped
            )
        },
        style = scene.style,
        approved = scene.approved
    )

    fun fromDto(dto: SavedSceneDto): SceneBeat = SceneBeat(
        id = dto.id,
        line = dto.line,
        headline = dto.headline,
        surroundings = dto.surroundings,
        techniqueNote = dto.techniqueNote,
        animation = MotionPreset.fromKey(dto.animationKey),
        graphicOverlay = VoxGraphicOverlay.fromKey(dto.graphicOverlayKey),
        graphicCalloutText = dto.graphicCalloutText,
        sourceCitation = dto.sourceCitation,
        sfxCue = SceneSfxCue.fromKey(dto.sfxCueKey),
        boardSurface = BoardSurface.fromKey(dto.boardSurfaceKey),
        boardLines = dto.boardLines,
        scienceDiagram = ScienceDiagramType.fromKey(dto.scienceDiagramKey),
        storyAct = StoryAct.fromKey(dto.storyActKey),
        showActBumper = dto.showActBumper,
        startMs = dto.startMs,
        endMs = dto.endMs,
        words = dto.words,
        assets = dto.assets.map { a ->
            AssetRequirement(
                assetId = a.assetId,
                sceneId = a.sceneId,
                role = AssetRole.fromKey(a.roleKey),
                promptToUser = a.promptToUser,
                mediaHint = a.mediaHint,
                importedUri = a.uriString?.let { Uri.parse(it) },
                mediaKind = MediaKind.entries.firstOrNull { it.name == a.mediaKindName } ?: MediaKind.IMAGE,
                useStickerCutout = a.useStickerCutout,
                removeLightBackground = a.removeLightBackground,
                skipped = a.skipped
            )
        },
        style = dto.style,
        approved = dto.approved
    )
}
