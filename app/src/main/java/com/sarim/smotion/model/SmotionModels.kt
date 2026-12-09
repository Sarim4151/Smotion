package com.sarim.smotion.model

import android.net.Uri
import kotlinx.serialization.Serializable

@Serializable
data class LlmPlanPayload(
    val title: String = "Smotion Explainer",
    val scenes: List<LlmScenePayload> = emptyList()
)

@Serializable
data class LlmScenePayload(
    val id: Int = 1,
    val line: String = "",
    val headline: String = "",
    val surroundings: String = "",
    val techniqueNote: String = "",
    val animation: String = "pop_in",
    val graphicOverlay: String = "none",
    val graphicCalloutText: String = "",
    val assets: List<LlmAssetPayload> = emptyList()
)

@Serializable
data class LlmAssetPayload(
    val role: String = "main_subject",
    val promptToUser: String = "",
    val mediaHint: String = "image"
)

@Serializable
data class DirectorLesson(
    val id: Long = System.currentTimeMillis(),
    val ruleText: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class AssetRole(val key: String, val label: String) {
    BACKGROUND("background", "Background / Surroundings"),
    MAIN_SUBJECT("main_subject", "Main Subject Cutout"),
    PROP_OVERLAY("prop_overlay", "Prop / Motion Overlay");

    companion object {
        fun fromKey(raw: String): AssetRole {
            val n = raw.trim().lowercase()
            return when {
                n.contains("back") || n.contains("env") || n.contains("bg") -> BACKGROUND
                n.contains("prop") || n.contains("overlay") || n.contains("gif") || n.contains("extra") -> PROP_OVERLAY
                else -> MAIN_SUBJECT
            }
        }
    }
}

enum class MediaKind(val label: String) {
    IMAGE("Image"),
    GIF("Animated GIF"),
    VIDEO_CLIP("Video Clip")
}

enum class VoxGraphicOverlay(val key: String, val label: String) {
    NONE("none", "None"),
    STAT_COUNTER("stat_counter", "Rolling Stat Counter"),
    BAR_CHART("bar_chart", "Animated Bar Chart"),
    HIGHLIGHT_CIRCLE("highlight_circle", "Red-Pen Circle"),
    CALLOUT_ARROW("callout_arrow", "Callout Arrow"),
    NEWSPAPER_QUOTE("newspaper_quote", "Newspaper Clipping");

    companion object {
        fun fromKey(raw: String): VoxGraphicOverlay {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: NONE
        }
    }
}

@Serializable
data class CaptionWord(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

data class AssetRequirement(
    val assetId: String,
    val sceneId: Int,
    val role: AssetRole,
    val promptToUser: String,
    val mediaHint: String = "image / gif / clip",
    val importedUri: Uri? = null,
    val mediaKind: MediaKind = MediaKind.IMAGE,
    val useStickerCutout: Boolean = role != AssetRole.BACKGROUND,
    val removeLightBackground: Boolean = role != AssetRole.BACKGROUND,
    val skipped: Boolean = false
) {
    val isResolved: Boolean
        get() = importedUri != null || skipped
}

@Serializable
data class SceneStyleConfig(
    val backgroundDim: Float = 0.25f,
    val subjectScale: Float = 1.0f,
    val subjectOffsetY: Float = 0.0f,
    val propScale: Float = 0.42f,
    val showHeadline: Boolean = true,
    val showCaptions: Boolean = true,
    val paperWipeTransition: Boolean = true
)

data class SceneBeat(
    val id: Int,
    val line: String,
    val headline: String,
    val surroundings: String,
    val techniqueNote: String = "",
    val animation: MotionPreset,
    val graphicOverlay: VoxGraphicOverlay = VoxGraphicOverlay.NONE,
    val graphicCalloutText: String = "",
    val startMs: Long,
    val endMs: Long,
    val words: List<CaptionWord>,
    val assets: List<AssetRequirement>,
    val style: SceneStyleConfig = SceneStyleConfig(),
    val approved: Boolean = false
)

enum class MotionPreset(val key: String, val label: String) {
    POP_IN("pop_in", "Sticker Pop-In"),
    KEN_BURNS("ken_burns", "Ken Burns Zoom"),
    SLIDE_TAPE("slide_tape", "Tape Slide-In"),
    TILT_WIGGLE("tilt_wiggle", "Collage Wiggle"),
    PAPER_WIPE("paper_wipe", "Paper Wipe Cut"),
    COLLAGE_BURST("collage_burst", "Collage Burst");

    companion object {
        fun fromKey(raw: String): MotionPreset {
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull { it.key == normalized } ?: POP_IN
        }
    }
}

enum class AspectFormat(val label: String, val width: Int, val height: Int) {
    VERTICAL_9_16("9:16 Shorts (1080×1920)", 1080, 1920),
    HORIZONTAL_16_9("16:9 YouTube (1920×1080)", 1920, 1080)
}

enum class VoxTheme(
    val label: String,
    val bgHex: Int,
    val paperGridHex: Int,
    val accentHex: Int,
    val inkHex: Int,
    val captionBgHex: Int
) {
    VOX_YELLOW(
        label = "Vox Classic Yellow",
        bgHex = 0xFFF4EFE4.toInt(),
        paperGridHex = 0xFFDCD4C2.toInt(),
        accentHex = 0xFFFFD400.toInt(),
        inkHex = 0xFF151515.toInt(),
        captionBgHex = 0xFF151515.toInt()
    ),
    EDITORIAL_DARK(
        label = "Editorial Midnight",
        bgHex = 0xFF14171F.toInt(),
        paperGridHex = 0xFF262B38.toInt(),
        accentHex = 0xFFFFC933.toInt(),
        inkHex = 0xFFF7F5EE.toInt(),
        captionBgHex = 0xFF0A0C10.toInt()
    ),
    NEWSPRINT_RED(
        label = "Newsprint Crimson",
        bgHex = 0xFFEFECE6.toInt(),
        paperGridHex = 0xFFD0CAC0.toInt(),
        accentHex = 0xFFE53935.toInt(),
        inkHex = 0xFF181818.toInt(),
        captionBgHex = 0xFF181818.toInt()
    ),
    COBALT_ZINE(
        label = "Cobalt Paper Zine",
        bgHex = 0xFFEDF2F8.toInt(),
        paperGridHex = 0xFFCBD7E6.toInt(),
        accentHex = 0xFF2563EB.toInt(),
        inkHex = 0xFF111827.toInt(),
        captionBgHex = 0xFF111827.toInt()
    )
}

enum class WorkflowStage {
    SETUP,
    SCENE_DIRECTOR,
    FINAL_EXPORT
}
