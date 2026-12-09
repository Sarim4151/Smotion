package com.sarim.smotion.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sarim.smotion.ai.LocalScriptBrain
import com.sarim.smotion.audio.VoiceoverAligner
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import com.sarim.smotion.model.WorkflowStage
import com.sarim.smotion.render.VoxVideoRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SmotionUiState(
    val stage: WorkflowStage = WorkflowStage.SETUP,
    val scriptText: String = "",
    val projectTitle: String = "Smotion Explainer",
    val localModelPath: String? = null,
    val localModelName: String? = null,
    val isCopyingModel: Boolean = false,
    val voiceoverUri: Uri? = null,
    val voiceoverName: String? = null,
    val voiceoverDurationMs: Long? = null,
    val aspectFormat: AspectFormat = AspectFormat.VERTICAL_9_16,
    val theme: VoxTheme = VoxTheme.VOX_YELLOW,
    val isPlanning: Boolean = false,
    val plannerStatus: String? = null,
    val scenes: List<SceneBeat> = emptyList(),
    val currentAssetIndex: Int = 0,
    val isRendering: Boolean = false,
    val renderProgress: Float = 0f,
    val renderStatus: String? = null,
    val exportedVideoUri: Uri? = null,
    val exportedVideoNote: String? = null,
    val errorMessage: String? = null
)

class SmotionViewModel(application: Application) : AndroidViewModel(application) {

    private val brain = LocalScriptBrain(application.applicationContext)

    private val _ui = MutableStateFlow(SmotionUiState())
    val ui: StateFlow<SmotionUiState> = _ui.asStateFlow()

    fun updateScript(text: String) {
        _ui.update { it.copy(scriptText = text, errorMessage = null) }
    }

    fun loadDemoScript() {
        val sample = """
            Every morning starts with a hot cup of coffee.
            Inside that cup, caffeine races straight to your brain in twenty minutes.
            It blocks the tired signal on your internal clock so you feel wide awake.
            Across the world, people drink over two billion cups every single day.
        """.trimIndent()
        _ui.update { it.copy(scriptText = sample, errorMessage = null) }
    }

    fun selectFormat(format: AspectFormat) {
        _ui.update { it.copy(aspectFormat = format) }
    }

    fun selectTheme(theme: VoxTheme) {
        _ui.update { it.copy(theme = theme) }
    }

    fun importLocalModel(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isCopyingModel = true, errorMessage = null) }
            try {
                val fileName = queryDisplayName(uri) ?: "local-model.litertlm"
                val dest = File(ctx.filesDir, "models/$fileName")
                withContext(Dispatchers.IO) {
                    dest.parentFile?.mkdirs()
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                _ui.update {
                    it.copy(
                        isCopyingModel = false,
                        localModelPath = dest.absolutePath,
                        localModelName = fileName
                    )
                }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(
                        isCopyingModel = false,
                        errorMessage = "Could not import model: ${t.message}"
                    )
                }
            }
        }
    }

    fun importVoiceover(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val name = queryDisplayName(uri) ?: "voiceover_audio"
            val duration = withContext(Dispatchers.IO) {
                VoiceoverAligner.readAudioDurationMs(ctx, uri)
            }
            _ui.update {
                it.copy(
                    voiceoverUri = uri,
                    voiceoverName = name,
                    voiceoverDurationMs = duration,
                    errorMessage = null
                )
            }
        }
    }

    fun analyzeScriptAndStartQueue() {
        val state = _ui.value
        if (state.scriptText.isBlank()) {
            _ui.update { it.copy(errorMessage = "Please enter or paste your script first.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isPlanning = true,
                    errorMessage = null,
                    plannerStatus = "Understanding script & aligning voiceover..."
                )
            }
            try {
                val result = brain.planScript(state.scriptText, state.localModelPath)
                val alignedScenes = VoiceoverAligner.alignScenesToVoiceover(
                    context = ctx,
                    plan = result.plan,
                    audioUri = state.voiceoverUri
                )
                val firstPending = alignedScenes.indexOfFirst { it.assetRequirement != null }
                val nextStage = if (firstPending >= 0) {
                    WorkflowStage.ASSET_QUEUE
                } else {
                    WorkflowStage.REVIEW_AND_RENDER
                }
                _ui.update {
                    it.copy(
                        isPlanning = false,
                        projectTitle = result.plan.title,
                        plannerStatus = result.note,
                        scenes = alignedScenes,
                        currentAssetIndex = firstPending.coerceAtLeast(0),
                        stage = nextStage
                    )
                }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(
                        isPlanning = false,
                        errorMessage = "Script analysis failed: ${t.message}"
                    )
                }
            }
        }
    }

    fun attachImageToCurrentScene(uri: Uri) {
        val state = _ui.value
        val idx = state.currentAssetIndex
        if (idx !in state.scenes.indices) return

        val updated = state.scenes.toMutableList()
        val target = updated[idx]
        val req = target.assetRequirement ?: return
        updated[idx] = target.copy(
            assetRequirement = req.copy(importedUri = uri, skipped = false)
        )
        advanceQueue(updated, idx)
    }

    fun toggleCurrentCutout(enabled: Boolean) {
        val state = _ui.value
        val idx = state.currentAssetIndex
        if (idx !in state.scenes.indices) return
        val updated = state.scenes.toMutableList()
        val target = updated[idx]
        val req = target.assetRequirement ?: return
        updated[idx] = target.copy(
            assetRequirement = req.copy(useStickerCutout = enabled)
        )
        _ui.update { it.copy(scenes = updated) }
    }

    fun toggleCurrentBgRemoval(enabled: Boolean) {
        val state = _ui.value
        val idx = state.currentAssetIndex
        if (idx !in state.scenes.indices) return
        val updated = state.scenes.toMutableList()
        val target = updated[idx]
        val req = target.assetRequirement ?: return
        updated[idx] = target.copy(
            assetRequirement = req.copy(removeLightBackground = enabled)
        )
        _ui.update { it.copy(scenes = updated) }
    }

    fun skipCurrentAsset() {
        val state = _ui.value
        val idx = state.currentAssetIndex
        if (idx !in state.scenes.indices) return
        val updated = state.scenes.toMutableList()
        val target = updated[idx]
        val req = target.assetRequirement ?: return
        updated[idx] = target.copy(
            assetRequirement = req.copy(importedUri = null, skipped = true)
        )
        advanceQueue(updated, idx)
    }

    private fun advanceQueue(updatedScenes: List<SceneBeat>, currentIdx: Int) {
        val nextIdx = (currentIdx + 1 until updatedScenes.size)
            .firstOrNull { updatedScenes[it].assetRequirement != null }
        if (nextIdx != null) {
            _ui.update {
                it.copy(
                    scenes = updatedScenes,
                    currentAssetIndex = nextIdx
                )
            }
        } else {
            _ui.update {
                it.copy(
                    scenes = updatedScenes,
                    stage = WorkflowStage.REVIEW_AND_RENDER
                )
            }
        }
    }

    fun goToStage(stage: WorkflowStage) {
        _ui.update { it.copy(stage = stage, errorMessage = null) }
    }

    fun jumpToAssetScene(index: Int) {
        if (index in _ui.value.scenes.indices) {
            _ui.update {
                it.copy(
                    currentAssetIndex = index,
                    stage = WorkflowStage.ASSET_QUEUE
                )
            }
        }
    }

    fun renderFinalVideo() {
        val state = _ui.value
        if (state.isRendering || state.scenes.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isRendering = true,
                    renderProgress = 0.01f,
                    renderStatus = "Starting hardware video encoder...",
                    exportedVideoUri = null,
                    exportedVideoNote = null,
                    errorMessage = null
                )
            }
            try {
                val res = VoxVideoRenderer.renderVideo(
                    context = ctx,
                    title = state.projectTitle,
                    scenes = state.scenes,
                    format = state.aspectFormat,
                    theme = state.theme,
                    voiceoverUri = state.voiceoverUri,
                    onProgress = { pct, msg ->
                        _ui.update {
                            it.copy(renderProgress = pct, renderStatus = msg)
                        }
                    }
                )
                _ui.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = 1f,
                        renderStatus = "Export complete!",
                        exportedVideoUri = res.savedUri,
                        exportedVideoNote = res.note
                    )
                }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(
                        isRendering = false,
                        errorMessage = "Video render failed: ${t.message}"
                    )
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val ctx = getApplication<Application>()
        return try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        brain.release()
    }
}
