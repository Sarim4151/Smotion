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
    val animation: String = "pop_in",
    val assetPrompt: String = ""
)

data class CaptionWord(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

data class AssetRequirement(
    val assetId: String,
    val sceneId: Int,
    val sceneLine: String,
    val promptToUser: String,
    val importedUri: Uri? = null,
    val useStickerCutout: Boolean = true,
    val removeLightBackground: Boolean = true,
    val skipped: Boolean = false
) {
    val isResolved: Boolean
        get() = importedUri != null || skipped
}

data class SceneBeat(
    val id: Int,
    val line: String,
    val headline: String,
    val animation: MotionPreset,
    val startMs: Long,
    val endMs: Long,
    val words: List<CaptionWord>,
    val assetRequirement: AssetRequirement?
)

enum class MotionPreset(val key: String, val label: String) {
    POP_IN("pop_in", "Sticker Pop-In"),
    KEN_BURNS("ken_burns", "Ken Burns Zoom"),
    SLIDE_TAPE("slide_tape", "Tape Slide-In"),
    TILT_WIGGLE("tilt_wiggle", "Collage Wiggle");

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
    ASSET_QUEUE,
    REVIEW_AND_RENDER
}
