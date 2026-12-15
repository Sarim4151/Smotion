package com.sarim.smotion.storage

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.MotionEnergyPreset
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.CustomAnnotationOverlay
import com.sarim.smotion.model.CustomTextOverlay
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneStyleConfig
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.model.CreatorStylePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.ExportQualityProfile
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.SceneVfxPreset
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
    val skipped: Boolean = false,
    val fromVault: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val enterDelayMs: Long = -1L,
    val exitAtMs: Long = -1L,
    val cutoutEdgeStyle: String = "TORN_PAPER",
    val assetAnimation: String = "AUTO",
    val altFrameUris: List<String> = emptyList()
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
    val approved: Boolean = false,
    val particlePresetKey: String = "auto",
    val vfxPresetKey: String = "auto",
    val enableParallax3D: Boolean = true,
    val enableImpactShake: Boolean = false,
    val chartDataSpec: String = "",
    val chapterTitle: String = "",
    val guidedComicPanelPan: Boolean = false,
    val transitionTypeKey: String = "paper_wipe",
    val cameraMotionKey: String = "zoom_in",
    val customTextOverlays: List<CustomTextOverlay> = emptyList(),
    val customAnnotations: List<CustomAnnotationOverlay> = emptyList()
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
    val colorGradeName: String = CinemaColorGrade.ORIGINAL.name,
    val captionStyleName: String = CaptionStylePreset.VOX_CLASSIC_BAR.name,
    val captionVerticalPos: Float = 0.0f,
    val letterbox235: Boolean = false,
    val exportProfileName: String = ExportQualityProfile.YOUTUBE_STANDARD_1080P.name,
    val voiceGain: Float = 1.0f,
    val bgmGain: Float = 1.0f,
    val sfxGain: Float = 1.0f,
    val enableBoardPaperTear: Boolean = true,
    val collageKitEnabled: Boolean = true,
    val retentionMotionEnabled: Boolean = true,
    val smartPaperFoleyEnabled: Boolean = true,
    val autoVfxDirectorEnabled: Boolean = true,
    val showRetentionBar: Boolean = true,
    val enablePaperTearHook: Boolean = true,
    val showSubscribeStamp: Boolean = true,
    val enableEndScreenOutro: Boolean = true,
    val hostPersonaName: String = "NONE",
    val fullAutoPilotEnabled: Boolean = true,
    val voiceSpeed: Float = 1.00f,
    val voicePitch: Float = 0.98f,
    val sentencePauseMs: Int = 280,
    val voiceEmotionMode: String = "auto",
    val voiceExpressiveness: Float = 0.78f,
    val customIntroVideoUri: String? = null,
    val customIntroVideoName: String? = null,
    val customOutroVideoUri: String? = null,
    val customOutroVideoName: String? = null,
    val globalCaptionsEnabled: Boolean = true,
    val globalHeadlinesEnabled: Boolean = true,
    val globalTornEffectsEnabled: Boolean = true,
    val applyTornPaperToVideoGif: Boolean = true,
    val autoConvertImportsToTornPng: Boolean = true,
    val motionEnergyName: String = MotionEnergyPreset.BALANCED.name,
    val useMedia3GpuPipeline: Boolean = true,
    val autoSyncScenesOnVoiceoverImport: Boolean = true,
    val scenes: List<SavedSceneDto> = emptyList()
)

class ProjectStorage(context: Context) {

    private val file = File(context.filesDir, "smotion_autosave_v3.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true; encodeDefaults = true }

    fun hasSavedProject(): Boolean = file.exists() && file.length() > 10L

    fun save(dto: SavedProjectDto) {
        try {
            val encoded = json.encodeToString(dto)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(encoded, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(encoded, Charsets.UTF_8)
                runCatching { tmp.delete() }
            }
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

    fun delete() {
        runCatching { file.delete() }
    }

    fun encodeProjectDto(dto: SavedProjectDto): String = json.encodeToString(dto)

    fun decodeProjectDto(raw: String): SavedProjectDto? {
        if (!raw.contains("\"scriptText\"") && !raw.contains("\"aspectName\"") && !raw.contains("\"voiceGain\"")) {
            return null
        }
        return try {
            json.decodeFromString<SavedProjectDto>(raw)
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
                skipped = a.skipped,
                fromVault = a.fromVault,
                offsetX = a.offsetX,
                offsetY = a.offsetY,
                scale = a.scale,
                rotationDeg = a.rotationDeg,
                enterDelayMs = a.enterDelayMs,
                exitAtMs = a.exitAtMs,
                cutoutEdgeStyle = a.cutoutEdgeStyle,
                assetAnimation = a.assetAnimation,
                altFrameUris = a.altFrameUris
            )
        },
        style = scene.style,
        approved = scene.approved,
        particlePresetKey = scene.particlePreset.key,
        vfxPresetKey = scene.vfxPreset.key,
        enableParallax3D = scene.enableParallax3D,
        enableImpactShake = scene.enableImpactShake,
        chartDataSpec = scene.chartDataSpec,
        chapterTitle = scene.chapterTitle,
        guidedComicPanelPan = scene.guidedComicPanelPan,
        transitionTypeKey = scene.transitionType.key,
        cameraMotionKey = scene.cameraMotion.key,
        customTextOverlays = scene.customTextOverlays,
        customAnnotations = scene.customAnnotations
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
                skipped = a.skipped,
                fromVault = a.fromVault,
                offsetX = a.offsetX,
                offsetY = a.offsetY,
                scale = a.scale,
                rotationDeg = a.rotationDeg,
                enterDelayMs = a.enterDelayMs,
                exitAtMs = a.exitAtMs,
                cutoutEdgeStyle = a.cutoutEdgeStyle,
                assetAnimation = a.assetAnimation,
                altFrameUris = a.altFrameUris
            )
        },
        style = dto.style,
        approved = dto.approved,
        particlePreset = SceneParticlePreset.fromKey(dto.particlePresetKey),
        vfxPreset = SceneVfxPreset.fromKey(dto.vfxPresetKey),
        enableParallax3D = dto.enableParallax3D,
        enableImpactShake = dto.enableImpactShake,
        chartDataSpec = dto.chartDataSpec,
        chapterTitle = dto.chapterTitle,
        guidedComicPanelPan = dto.guidedComicPanelPan,
        transitionType = SceneTransitionType.fromKey(dto.transitionTypeKey),
        cameraMotion = CameraMotionPreset.fromKey(dto.cameraMotionKey),
        customTextOverlays = dto.customTextOverlays,
        customAnnotations = dto.customAnnotations
    )
}
