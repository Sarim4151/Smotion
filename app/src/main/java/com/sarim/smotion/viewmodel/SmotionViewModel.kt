package com.sarim.smotion.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sarim.smotion.ai.AutoTemplatePresetEngine
import com.sarim.smotion.ai.AutoVfxDirector
import com.sarim.smotion.ai.DirectorMemoryStore
import com.sarim.smotion.ai.LocalScriptBrain
import com.sarim.smotion.ai.ScriptSemanticDirector
import android.content.Context
import com.sarim.smotion.audio.AudioPackManager
import com.sarim.smotion.audio.BeatGrid
import com.sarim.smotion.audio.ElevenLabsVoiceClient
import com.sarim.smotion.audio.LocalTtsEngineOption
import com.sarim.smotion.audio.LocalVoiceOption
import com.sarim.smotion.audio.LocalNeuralVoiceEngine
import com.sarim.smotion.audio.OfflineNarratorDraft
import com.sarim.smotion.audio.SceneAudioPreviewPlayer
import com.sarim.smotion.media.AiImageGenerator
import com.sarim.smotion.media.FreeDocumentaryMediaFetcher
import com.sarim.smotion.media.MythologyArchiveAndLoreLibrary
import com.sarim.smotion.media.PdfPaperImporter
import com.sarim.smotion.media.ResearchPaperAndScienceClient
import com.sarim.smotion.storage.YouTubeExportHelper
import com.sarim.smotion.media.NominatimGeoResolver
import com.sarim.smotion.media.FreeSfxArchiveFetcher
import com.sarim.smotion.media.StarterPaperPack
import com.sarim.smotion.model.FreeMediaCandidate
import com.sarim.smotion.model.StyleBakeOffItem
import com.sarim.smotion.audio.VoiceoverAligner
import com.sarim.smotion.audio.VoiceoverWaveformExtractor
import com.sarim.smotion.model.BgmMoodTrack
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.YouTubePackaging
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.DirectorLesson
import com.sarim.smotion.model.MotionEnergyPreset
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.CustomAnnotationOverlay
import com.sarim.smotion.model.CustomTextOverlay
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import com.sarim.smotion.model.SceneStyleConfig
import com.sarim.smotion.render.MlKitSubjectCutoutEngine
import com.sarim.smotion.model.CustomStylePreset
import com.sarim.smotion.model.FoleySoundProfile
import com.sarim.smotion.model.SavedPlaybookProfile
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.EditorialIntroStyle
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.render.EditorialMontageIntroRenderer
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.VoxTheme
import com.sarim.smotion.model.WorkflowStage
import com.sarim.smotion.render.ComicAndMangaOverlaysRenderer
import com.sarim.smotion.render.ComicPageGenerator
import com.sarim.smotion.render.DecodedMediaLayer
import com.sarim.smotion.render.MediaLayerDecoder
import com.sarim.smotion.render.ExplainerStyleBackdropRenderer
import com.sarim.smotion.render.VoxFramePainter
import com.sarim.smotion.render.VoxVideoRenderer
import com.sarim.smotion.model.CreatorStylePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.VaultAsset
import com.sarim.smotion.storage.AssetVaultStore
import com.sarim.smotion.storage.CustomLogoManager
import com.sarim.smotion.storage.EpisodePackImporter
import com.sarim.smotion.storage.MultiProjectStore
import com.sarim.smotion.storage.ProjectAssetsPackStore
import com.sarim.smotion.render.StickerCutoutProcessor
import com.sarim.smotion.storage.CustomFontManager
import com.sarim.smotion.storage.ProjectStorage
import com.sarim.smotion.storage.ApiKeysStore
import com.sarim.smotion.storage.BrandKitAndBackupStore
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.EpisodeStylePreset
import com.sarim.smotion.model.DirectorStudioTab
import com.sarim.smotion.model.ExportQualityProfile
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.storage.SavedProjectDto
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger
import android.graphics.Typeface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SmotionUiState(
    val stage: WorkflowStage = WorkflowStage.PROJECTS,
    val scriptText: String = "",
    val projectTitle: String = "What, If and Why?",
    val localModelPath: String? = null,
    val localModelName: String? = null,
    val isCopyingModel: Boolean = false,
    val voiceoverUri: Uri? = null,
    val voiceoverName: String? = null,
    val voiceoverDurationMs: Long? = null,
    val bgmUri: Uri? = null,
    val bgmName: String? = null,
    val enableAutoSfx: Boolean = true,
    val aspectFormat: AspectFormat = AspectFormat.HORIZONTAL_16_9,
    val stylePreset: CreatorStylePreset = CreatorStylePreset.WHAT_IF_AND_WHY,
    val theme: VoxTheme = VoxTheme.EDITORIAL_DARK,
    val posterize12Fps: Boolean = true,
    val filmGrainVignette: Boolean = true,
    val channelWatermark: String = "WHAT, IF AND WHY?",
    val showChannelWatermark: Boolean = true,
    val showSafeZones: Boolean = false,
    val vaultAssets: List<VaultAsset> = emptyList(),
    val vaultAutoMatchedCount: Int = 0,
    val voiceEnhancerEnabled: Boolean = true,
    val bgmCatalog: List<BgmMoodTrack> = emptyList(),
    val isDownloadingAudioPack: Boolean = false,
    val packaging: YouTubePackaging? = null,
    val pexelsApiKey: String = "",
    val freeMediaResults: List<FreeMediaCandidate> = emptyList(),
    val isSearchingFreeMedia: Boolean = false,
    val isGeneratingDraftVoice: Boolean = false,
    val talkingHeadUri: Uri? = null,
    val talkingHeadName: String? = null,
    val bakeOffItems: List<StyleBakeOffItem> = emptyList(),
    val isBuildingBakeOff: Boolean = false,
    val waveformBars: List<Float> = emptyList(),
    val customFontName: String? = null,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "pNInz6obpgDQGcFmaJgB",
    val isGeneratingElevenLabs: Boolean = false,
    val localTtsEngines: List<LocalTtsEngineOption> = emptyList(),
    val selectedTtsEnginePkg: String? = null,
    val localVoices: List<LocalVoiceOption> = emptyList(),
    val hostPersona: HostPuppetPersona = HostPuppetPersona.NONE,
    val speechEnvelope: List<Float> = emptyList(),
    val envelopeBinMs: Int = 100,
    val isDubbingHindi: Boolean = false,
    val isImportingPack: Boolean = false,
    val vaultStorageMb: Float = 0f,
    val hasChannelLogo: Boolean = false,
    val showRetentionBar: Boolean = true,
    val enablePaperTearHook: Boolean = true,
    val showSubscribeStamp: Boolean = true,
    val globalCaptionsEnabled: Boolean = true,
    val globalHeadlinesEnabled: Boolean = true,
    val globalTornEffectsEnabled: Boolean = true,
    val autoSyncScenesOnVoiceoverImport: Boolean = true,
    val hideSourceCitationsByDefault: Boolean = false,
    val customIntroVideoUri: Uri? = null,
    val customIntroVideoName: String? = null,
    val customOutroVideoUri: Uri? = null,
    val customOutroVideoName: String? = null,
    val activeProjectId: String = "proj_default",
    val savedProjects: List<MultiProjectStore.SavedProjectSummary> = emptyList(),
    val projectAssets: List<VaultAsset> = emptyList(),
    val projectAssetCounts: Map<String, Int> = emptyMap(),
    val isImportingAssetsZip: Boolean = false,
    val autoPngSource: Bitmap? = null,
    val autoPngPreview: Bitmap? = null,
    val autoPngRemoveBg: Boolean = true,
    val autoPngSensitivity: Int = 54,
    val autoPngTornPaper: Boolean = true,
    val autoConvertImportsToTornPng: Boolean = true,
    val autoPngUseAiCutout: Boolean = true,
    val applyTornPaperToVideoGif: Boolean = true,
    val mediaGrainIntensity: Float = 0.55f,
    val autoVfxDirectorEnabled: Boolean = true,
    val enableEndScreenOutro: Boolean = false,
    val selectedIntroStyle: EditorialIntroStyle = EditorialIntroStyle.KHUA_GALLERY,
    val introDurationSec: Float = 30.0f,
    val introAfterSceneIndex: Int = 0,
    val customIntroMusicUri: Uri? = null,
    val customIntroMusicLabel: String? = null,
    val retentionAuditReport: AutoVfxDirector.RetentionAuditReport? = null,
    val isSearchingPapers: Boolean = false,
    val researchPapers: List<ResearchPaperAndScienceClient.ResearchPaperResult> = emptyList(),
    val selectedPaperRepo: ResearchPaperAndScienceClient.PaperRepo = ResearchPaperAndScienceClient.PaperRepo.OPENALEX,
    val isFetchingScienceData: Boolean = false,
    val scienceToolStatus: String? = null,
    val pdfSelectedUri: Uri? = null,
    val pdfTotalPages: Int = 0,
    val pdfSelectedPage: Int = 0,
    val bibliographyText: String? = null,
    val selectedPantheon: MythologyArchiveAndLoreLibrary.Pantheon = MythologyArchiveAndLoreLibrary.Pantheon.GREEK,
    val mythToolStatus: String? = null,
    val isGeneratingComicPage: Boolean = false,
    val comicToolStatus: String? = null,
    val directorTab: DirectorStudioTab = DirectorStudioTab.LAYERS,
    val colorGrade: CinemaColorGrade = CinemaColorGrade.ORIGINAL,
    val captionStyle: CaptionStylePreset = CaptionStylePreset.VOX_CLASSIC_BAR,
    val captionVerticalPos: Float = 0.0f,
    val letterbox235: Boolean = false,
    val exportProfile: ExportQualityProfile = ExportQualityProfile.YOUTUBE_STANDARD_1080P,
    val voiceGain: Float = 1.0f,
    val bgmGain: Float = 1.0f,
    val sfxGain: Float = 1.0f,
    val pacingMultiplier: Float = 1.0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isBatchAutoFilling: Boolean = false,
    val generalToolStatus: String? = null,
    val enableBoardPaperTear: Boolean = true,
    val collageKitEnabled: Boolean = true,
    val retentionMotionEnabled: Boolean = true,
    /** Beat grid of the current BGM (null = no BGM or no steady beat). */
    val beatGrid: BeatGrid.Grid? = null,
    val smartPaperFoleyEnabled: Boolean = true,
    val fullAutoPilotEnabled: Boolean = true,
    val preferAiArtInAutoPilot: Boolean = false,
    val installedNeuralVoiceIds: Set<String> = emptySet(),
    val selectedNeuralVoicePackId: String = "piper_ryan_medium",
    val selectedKokoroSpeakerId: Int = 6,
    val isDownloadingNeuralVoice: Boolean = false,
    val neuralVoiceDownloadProgress: Float = 0f,
    val isGeneratingNeuralVoice: Boolean = false,
    val isTestingVoiceSample: Boolean = false,
    val neuralVoiceStatus: String? = null,
    val phononHfToken: String = "",
    val savedApiKeys: ApiKeysStore.SavedApiKeys = ApiKeysStore.SavedApiKeys(),
    val isSearchingSfx: Boolean = false,
    val freeSfxCandidates: List<FreeSfxArchiveFetcher.SfxCandidate> = emptyList(),
    val lastChaptersText: String? = null,
    val lastChaptersOnlyText: String? = null,
    val lastSrtExportPath: String? = null,
    val motionEnergy: MotionEnergyPreset = MotionEnergyPreset.BALANCED,
    val autoPngErasedPoints: List<Pair<Float, Float>> = emptyList(),
    val selectedLocalVoiceName: String? = null,
    val voiceSpeed: Float = 1.00f,
    val voicePitch: Float = 0.98f,
    val sentencePauseMs: Int = 280,
    val voiceEmotionMode: LocalNeuralVoiceEngine.VoiceEmotionMode = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
    val voiceExpressiveness: Float = 0.78f,
    val activeAutoTemplateName: String? = null,
    val isPlanning: Boolean = false,
    val isFixingScene: Boolean = false,
    val isGeneratingAiImage: Boolean = false,
    val isEnhancingAiPrompt: Boolean = false,
    val aiImagePromptDraft: String = "",
    val aiImageOfflineOnly: Boolean = false,
    val plannerStatus: String? = null,
    val scenes: List<SceneBeat> = emptyList(),
    val activeSceneIndex: Int = 0,
    val activeAssetSlotIndex: Int = 0,
    val previewProgress: Float = 0.55f,
    val isPlayingPreview: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val hasSavedProject: Boolean = false,
    val lessons: List<DirectorLesson> = emptyList(),
    val useMedia3GpuPipeline: Boolean = true,
    val isRendering: Boolean = false,
    val renderProgress: Float = 0f,
    val renderStatus: String? = null,
    val exportedVideoUri: Uri? = null,
    val exportedVideoNote: String? = null,
    val showPostRenderStudio: Boolean = false,
    val playbookDirectorMode: com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode = com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode.AUTO_SMART,
    val foleySoundProfile: FoleySoundProfile = FoleySoundProfile.NO_POP_SOUNDS,
    val savedPlaybookProfiles: List<SavedPlaybookProfile> = emptyList(),
    val renderCleanForPostCaptions: Boolean = false,
    val lastExportCleanVoiceoverUri: Uri? = null,
    val lastExportVoiceoverOffsetMs: Long = 0L,
    val lastExportedScenes: List<SceneBeat>? = null,
    val lastExportAspectFormat: AspectFormat? = null,
    val customStylePresets: List<CustomStylePreset> = emptyList(),
    val errorMessage: String? = null
)

class SmotionViewModel(application: Application) : AndroidViewModel(application) {

    private val brain = LocalScriptBrain(application.applicationContext)
    private val memoryStore = DirectorMemoryStore(application.applicationContext)
    private val storage = ProjectStorage(application.applicationContext)

    private var previewPlayJob: Job? = null
    // v14.8.1 Zero-allocation double-buffered preview pool + cached VoxFramePainter
    private val previewDoubleBuf = arrayOfNulls<Bitmap>(2)
    private var previewBufIdx = 0
    private var cachedPreviewPainterKey: String? = null
    private var cachedPreviewPainter: VoxFramePainter? = null

    private fun acquirePreviewBufferLocked(w: Int, h: Int): Bitmap {
        previewBufIdx = (previewBufIdx + 1) and 1
        val existing = previewDoubleBuf[previewBufIdx]
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h) {
            existing.eraseColor(android.graphics.Color.TRANSPARENT)
            return existing
        }
        val fresh = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        previewDoubleBuf[previewBufIdx] = fresh
        return fresh
    }
    private val previewAudioPlayer = SceneAudioPreviewPlayer()
    private var lastVoiceTestFile: java.io.File? = null
    private val previewTrigger = Channel<Unit>(Channel.CONFLATED)
    private val previewMutex = Mutex()
    private var autoSaveJob: Job? = null
    private var transitionPreviewJob: Job? = null
    private var lastContinuousUndoMs: Long = 0L
    private var cachedLayerKey: String? = null
    private var cachedPreviewLayers: List<DecodedMediaLayer> = emptyList()
    private var cachedTypeface: Typeface? = null
    private var cachedTypefaceLoaded: Boolean = false
    private var cachedLogoBmp: Bitmap? = null
    private var cachedLogoLoaded: Boolean = false
    private val prefs = application.getSharedPreferences("smotion_v6_prefs", Context.MODE_PRIVATE)

    private val undoStack = ArrayDeque<List<SceneBeat>>()
    private var lastNeuralSentenceRangesMs: List<Triple<Long, Long, Long>> = emptyList()
    private var lastTimedVoiceUri: Uri? = null
    private val redoStack = ArrayDeque<List<SceneBeat>>()

    // v16.2.0: Protects user's manual In/Out word timings from being overwritten by auto-retiming
    private val manualTimedAssetIds = mutableSetOf<String>()

    private val _ui = MutableStateFlow(
        SmotionUiState(
            lessons = memoryStore.loadLessons(),
            hasSavedProject = storage.hasSavedProject(),
            vaultAssets = AssetVaultStore.loadVault(application),
            vaultStorageMb = AssetVaultStore.computeVaultStorageMb(application),
            hasChannelLogo = CustomLogoManager.hasLogo(application),
            savedProjects = MultiProjectStore.listProjects(application),
            projectAssets = ProjectAssetsPackStore.loadProjectAssets(application, "proj_default"),
            projectAssetCounts = MultiProjectStore.listProjects(application).associate { p ->
                p.id to ProjectAssetsPackStore.countProjectAssets(application, p.id)
            },
            bgmCatalog = AudioPackManager.getCatalog(application),
            savedApiKeys = ApiKeysStore.load(application),
            pexelsApiKey = ApiKeysStore.load(application).pexelsApiKey,
            customFontName = CustomFontManager.loadSavedFontName(application),
            elevenLabsApiKey = ApiKeysStore.load(application).elevenLabsApiKey,
            elevenLabsVoiceId = ApiKeysStore.load(application).elevenLabsVoiceId,
            installedNeuralVoiceIds = LocalNeuralVoiceEngine.listInstalledPackIds(application),
            selectedNeuralVoicePackId = LocalNeuralVoiceEngine.getSelectedPackId(application),
            selectedKokoroSpeakerId = LocalNeuralVoiceEngine.getSelectedKokoroSid(application),
            phononHfToken = LocalNeuralVoiceEngine.getHfToken(application)
        )
    )
    val ui: StateFlow<SmotionUiState> = _ui.asStateFlow()

    private val customStyleJson = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        loadCustomStylePresets()
        loadPlaybookPrefs()
        SmotionLogStore.init(application)
        restoreLastExportedVideo()
        viewModelScope.launch(Dispatchers.IO) {
            val extracted = LocalNeuralVoiceEngine.installBundledVoicesIfNeeded(application)
            if (extracted > 0) {
                val installed = LocalNeuralVoiceEngine.listInstalledPackIds(application)
                _ui.update { it.copy(installedNeuralVoiceIds = installed) }
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            for (ignored in previewTrigger) {
                renderSingleLivePreviewFrame()
            }
        }
        // Beat sync: re-analyze the BGM tempo whenever the track changes.
        viewModelScope.launch(Dispatchers.Default) {
            _ui.map { it.bgmUri }.distinctUntilChanged().collect { uri ->
                val grid = runCatching { BeatGrid.analyze(application, uri) }.getOrNull()
                _ui.update { it.copy(beatGrid = grid) }
            }
        }
        BrandKitAndBackupStore.loadBrandKit(application)?.let { kit ->
            val savedTheme = VoxTheme.entries.firstOrNull { it.name == kit.themeName } ?: VoxTheme.EDITORIAL_DARK
            val savedGrade = CinemaColorGrade.entries.firstOrNull { it.name == kit.colorGradeName } ?: CinemaColorGrade.ORIGINAL
            val savedCap = CaptionStylePreset.entries.firstOrNull { it.name == kit.captionStyleName } ?: CaptionStylePreset.VOX_CLASSIC_BAR
            val savedProfile = ExportQualityProfile.entries.firstOrNull { it.name == kit.exportProfileName } ?: ExportQualityProfile.YOUTUBE_STANDARD_1080P
            val introUri = kit.customIntroVideoUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val outroUri = kit.customOutroVideoUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            _ui.update {
                it.copy(
                    channelWatermark = kit.channelWatermark,
                    theme = savedTheme,
                    colorGrade = savedGrade,
                    captionStyle = savedCap,
                    voiceGain = kit.voiceGain.coerceIn(0f, 2f),
                    bgmGain = kit.bgmGain.coerceIn(0f, 2f),
                    sfxGain = kit.sfxGain.coerceIn(0f, 2f),
                    exportProfile = savedProfile,
                    letterbox235 = kit.letterbox235,
                    globalCaptionsEnabled = kit.globalCaptionsEnabled,
                    hideSourceCitationsByDefault = kit.hideSourceCitationsByDefault,
                    enableAutoSfx = kit.enableAutoSfx,
                    posterize12Fps = kit.posterize12Fps,
                    filmGrainVignette = kit.filmGrainVignette,
                    showRetentionBar = kit.showRetentionBar,
                    showSubscribeStamp = kit.showSubscribeStamp,
                    enablePaperTearHook = kit.enablePaperTearHook,
                    customIntroVideoUri = introUri,
                    customIntroVideoName = introUri?.let { u -> queryDisplayName(u).orEmpty().ifBlank { "Saved Intro.mp4" } },
                    customOutroVideoUri = outroUri,
                    customOutroVideoName = outroUri?.let { u -> queryDisplayName(u).orEmpty().ifBlank { "Saved Outro.mp4" } }
                )
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = application.getSharedPreferences("smotion_automation_prefs", Context.MODE_PRIVATE)
            var savedModelPath = prefs.getString("local_model_path", null)
            var savedModelName = prefs.getString("local_model_name", null)
            if (savedModelPath.isNullOrBlank() || !File(savedModelPath).exists()) {
                val modelsDir = File(application.filesDir, "models")
                val discovered = modelsDir.listFiles()
                    ?.filter { it.isFile && (it.name.endsWith(".gguf", true) || it.name.endsWith(".litertlm", true)) }
                    ?.maxByOrNull { it.lastModified() }
                savedModelPath = discovered?.absolutePath
                savedModelName = discovered?.name
            }
            val engines = OfflineNarratorDraft.listInstalledTtsEngines(application)
            val savedPreferAiArt = prefs.getBoolean("prefer_ai_art_autopilot", false)
            val savedTtsPkg = prefs.getString("selected_tts_engine_pkg", null)
            val resolvedPkg = when {
                savedTtsPkg != null && engines.any { it.packageName == savedTtsPkg } -> savedTtsPkg
                else -> engines.firstOrNull { it.isNekoSpeak || it.isSherpaOrNeural }?.packageName
            }
            val voices = OfflineNarratorDraft.listLocalHumanVoices(application, resolvedPkg)
            val savedVoiceName = prefs.getString("selected_local_voice_name", null)
                ?.takeIf { v -> voices.any { it.name == v } }
            _ui.update {
                it.copy(
                    preferAiArtInAutoPilot = savedPreferAiArt,
                    localModelPath = savedModelPath,
                    localModelName = savedModelName ?: "",
                    localTtsEngines = engines,
                    selectedTtsEnginePkg = resolvedPkg,
                    localVoices = voices,
                    selectedLocalVoiceName = savedVoiceName
                )
            }
        }
    }

    fun updateScript(text: String) {
        _ui.update { it.copy(scriptText = text, errorMessage = null) }
    }

    fun loadDemoScript() {
        updateScript(
            "What if Earth suddenly stopped spinning for just one second? " +
                "At the equator, the atmosphere moves at 1,670 km/h, triggering supersonic winds across every continent from Asia to America. " +
                "By Newton's laws of inertia and gravity, oceans would surge poleward in minutes. " +
                "Between 1905 and 2026, astrophysicists studied planetary rotation to understand why Earth's 24-hour spin keeps our climate stable. " +
                "And why does Earth spin at all? Because angular momentum from the solar system's birth 4.5 billion years ago never stopped."
        )
    }

    fun selectFormat(format: AspectFormat) {
        _ui.update { it.copy(aspectFormat = format) }
        autoSave()
        refreshLivePreview()
    }

    fun selectTheme(theme: VoxTheme) {
        _ui.update { it.copy(theme = theme) }
        autoSave()
        refreshLivePreview()
    }

    fun toggleAutoSfx(enabled: Boolean) {
        _ui.update { it.copy(enableAutoSfx = enabled) }
        autoSave()
    }

    /**
     * v13.4.2 1-Tap Whole-Project Cinematic AE Mode Toggle:
     * Instantly switches every non-intro scene in the project (even already-saved projects)
     * into full Cinematic AE Editorial mode (or cleanly back to Paper Collage mode) with Undo support.
     */
    fun toggleWholeProjectCinematicAeMode() {
        val st = _ui.value
        val currentlyAe = st.stylePreset == CreatorStylePreset.CINEMATIC_AE_EDITORIAL ||
            (st.scenes.isNotEmpty() && st.scenes.filter { it.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
                .all { it.style.cinematicAeMode })
        if (st.scenes.isNotEmpty()) {
            pushUndoSnapshot(st.scenes)
        }
        selectStylePreset(
            if (currentlyAe) CreatorStylePreset.WHAT_IF_AND_WHY
            else CreatorStylePreset.CINEMATIC_AE_EDITORIAL
        )
    }

    private fun creatorPresetForTheme(theme: VoxTheme): CreatorStylePreset? = when (theme) {
        VoxTheme.KURZGESAGT_COSMOS -> CreatorStylePreset.KURZGESAGT_COSMOS
        VoxTheme.LEMMINO_DOSSIER -> CreatorStylePreset.LEMMINO_MYSTERY
        VoxTheme.EVIDENCE_BOARD -> CreatorStylePreset.EVIDENCE_BOARD
        VoxTheme.MATH_MATRIX_3B1B -> CreatorStylePreset.MATH_MATRIX_3B1B
        VoxTheme.SWISS_GRID_STOMP -> CreatorStylePreset.SWISS_GRID_STOMP
        VoxTheme.INDUSTRIAL_GLITCH_HUD -> CreatorStylePreset.INDUSTRIAL_GLITCH_HUD
        VoxTheme.STORYBOOK_PAPERCUT -> CreatorStylePreset.STORYBOOK_PAPERCUT
        VoxTheme.TOPO_SPOTLIGHT_MAP -> CreatorStylePreset.INVESTIGATIVE_MAP
        VoxTheme.COMIC_POP -> CreatorStylePreset.COMIC_SUPERHERO
        VoxTheme.MYTHOLOGY_GOLD -> CreatorStylePreset.MYTH_AND_LEGEND
        VoxTheme.COBALT_ZINE -> CreatorStylePreset.SCIENCE_BLUEPRINT
        VoxTheme.VOX_YELLOW -> CreatorStylePreset.VOX_CLASSIC
        VoxTheme.NEWSPRINT_RED -> CreatorStylePreset.DOCUMENTARY_NOIR
        else -> null
    }

    private fun detectRequestedStyleFromAiPrompt(feedback: String): CreatorStylePreset? {
        val f = feedback.lowercase()
        return when {
            f.contains("kurzgesagt") || f.contains("cosmos style") || f.contains("space style") -> CreatorStylePreset.KURZGESAGT_COSMOS
            f.contains("lemmino") || f.contains("mystery dossier") -> CreatorStylePreset.LEMMINO_MYSTERY
            f.contains("evidence board") || f.contains("magnates") || f.contains("red string") -> CreatorStylePreset.EVIDENCE_BOARD
            f.contains("3blue1brown") || f.contains("3b1b") || f.contains("math matrix") -> CreatorStylePreset.MATH_MATRIX_3B1B
            f.contains("swiss grid") || f.contains("type stomp") -> CreatorStylePreset.SWISS_GRID_STOMP
            f.contains("glitch hud") || f.contains("industrial hud") || f.contains("coldfusion") -> CreatorStylePreset.INDUSTRIAL_GLITCH_HUD
            f.contains("storybook") || f.contains("ted-ed") || f.contains("ted ed") -> CreatorStylePreset.STORYBOOK_PAPERCUT
            f.contains("topographic") || f.contains("johnny harris") || f.contains("wendover") -> CreatorStylePreset.INVESTIGATIVE_MAP
            else -> null
        }
    }

    fun selectStylePreset(preset: CreatorStylePreset) {
        val isAe = preset == CreatorStylePreset.CINEMATIC_AE_EDITORIAL
        val aeTransitions = listOf(
            SceneTransitionType.AE_LIGHT_LEAK_WIPE,
            SceneTransitionType.AE_RADIAL_SPIN_BLUR,
            SceneTransitionType.AE_WHIP_BLUR_PAN
        )
        val aeCameras = listOf(
            CameraMotionPreset.PAN_LEFT_RIGHT,
            CameraMotionPreset.ZOOM_IN,
            CameraMotionPreset.PAN_RIGHT_LEFT,
            CameraMotionPreset.ZOOM_OUT
        )
        StickerCutoutProcessor.clearCache()
        _ui.update { st ->
            val updatedScenes = if (st.scenes.isNotEmpty()) {
                var nonIntroIdx = 0
                st.scenes.map { sc ->
                    if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                        sc
                    } else if (isAe) {
                        val idx = nonIntroIdx++
                        sc.copy(
                            transitionType = aeTransitions[idx % aeTransitions.size],
                            cameraMotion = aeCameras[idx % aeCameras.size],
                            assets = sc.assets.map { a ->
                                if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                            },
                            style = sc.style.copy(
                                cinematicAeMode = true,
                                aeForegroundBokeh = true,
                                aeGlowingEditorialType = true,
                                aeSubjectColorMatch = true,
                                rackFocusDof = true,
                                pureCutoutMode = true,
                                polaroidPinboardString = false,
                                stopMotionFps = 0
                            )
                        )
                    } else if (sc.style.cinematicAeMode) {
                        val revertedTr = if (sc.transitionType in aeTransitions) SceneTransitionType.PAPER_WIPE else sc.transitionType
                        sc.copy(
                            transitionType = revertedTr,
                            style = sc.style.copy(
                                cinematicAeMode = false,
                                aeForegroundBokeh = false,
                                aeGlowingEditorialType = false,
                                aeSubjectColorMatch = false,
                                stopMotionFps = if (preset.posterize12Fps) 12 else 0
                            )
                        )
                    } else {
                        val isSmoothDigital = ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(preset.theme)
                        sc.copy(
                            assets = if (isSmoothDigital) {
                                sc.assets.map { a ->
                                    if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                                }
                            } else sc.assets,
                            style = sc.style.copy(
                                stopMotionFps = if (preset.posterize12Fps) 12 else 0,
                                stopMotionPaperCycle = if (isSmoothDigital) false else sc.style.stopMotionPaperCycle,
                                paperDioramaPreset = if (ExplainerStyleBackdropRenderer.isExplainerTheme(preset.theme)) "NONE" else sc.style.paperDioramaPreset,
                                polaroidPinboardString = if (isSmoothDigital) false else sc.style.polaroidPinboardString
                            )
                        )
                    }
                }
            } else st.scenes
            st.copy(
                stylePreset = preset,
                theme = preset.theme,
                posterize12Fps = preset.posterize12Fps,
                filmGrainVignette = preset.filmGrain,
                scenes = updatedScenes,
                plannerStatus = if (isAe) {
                    "✨ Applied Cinematic AE Editorial look (3-plane bokeh, glowing behind-text & light leaks) to ${updatedScenes.size} scenes!"
                } else {
                    "Applied ${preset.label} style preset."
                }
            )
        }
        refreshLivePreview()
        autoSave()
    }

    fun applyDocumentaryTemplate(template: AutoTemplatePresetEngine.DocumentaryTemplate) {
        val isSmoothDigital = ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(template.theme)
        val isExplainer = ExplainerStyleBackdropRenderer.isExplainerTheme(template.theme)
        _ui.update { st ->
            val updatedScenes = st.scenes.map { sc ->
                sc.copy(
                    assets = if (isSmoothDigital) {
                        sc.assets.map { a ->
                            if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                        }
                    } else sc.assets,
                    style = sc.style.copy(
                        cinematicAeMode = false,
                        stopMotionFps = if (template.posterize12Fps) 12 else 0,
                        stopMotionPaperCycle = if (isSmoothDigital) false else sc.style.stopMotionPaperCycle,
                        paperDioramaPreset = if (isExplainer) "NONE" else sc.style.paperDioramaPreset
                    )
                )
            }
            st.copy(
                theme = template.theme,
                colorGrade = template.colorGrade,
                captionStyle = template.captionStyle,
                posterize12Fps = template.posterize12Fps,
                filmGrainVignette = template.filmGrain,
                enablePaperTearHook = if (isSmoothDigital || template.id == "comic_panel_pop") false else st.enablePaperTearHook,
                scenes = updatedScenes,
                activeAutoTemplateName = template.label,
                plannerStatus = "Applied template: ${template.label} (${template.badge})"
            )
        }
        refreshLivePreview()
        autoSave()
    }

    fun togglePosterize12Fps(enabled: Boolean) {
        _ui.update { it.copy(posterize12Fps = enabled) }
        refreshLivePreview()
        autoSave()
    }

    fun toggleFilmGrain(enabled: Boolean) {
        _ui.update { it.copy(filmGrainVignette = enabled) }
        refreshLivePreview()
        autoSave()
    }

    fun toggleChannelWatermark(enabled: Boolean) {
        _ui.update { it.copy(showChannelWatermark = enabled) }
        refreshLivePreview()
        autoSave()
    }

    fun updateChannelWatermark(text: String) {
        _ui.update { it.copy(channelWatermark = text) }
        refreshLivePreview()
        autoSave()
    }

    fun toggleSafeZones(enabled: Boolean) {
        _ui.update { it.copy(showSafeZones = enabled) }
    }

    fun smartReframeAspect() {
        val next = if (_ui.value.aspectFormat == AspectFormat.HORIZONTAL_16_9) {
            AspectFormat.VERTICAL_9_16
        } else {
            AspectFormat.HORIZONTAL_16_9
        }
        _ui.update {
            it.copy(
                aspectFormat = next,
                showSafeZones = next == AspectFormat.VERTICAL_9_16,
                plannerStatus = "Smart-reframed to ${next.label}"
            )
        }
        refreshLivePreview()
        autoSave()
    }

    fun nudgeActiveSceneCanvas(
        deltaXNorm: Float,
        deltaYNorm: Float,
        scaleFactor: Float,
        rotationDeltaDeg: Float
    ) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val updatedStyle = scene.style.copy(
            subjectOffsetX = (scene.style.subjectOffsetX + deltaXNorm).coerceIn(-0.9f, 0.9f),
            subjectOffsetY = (scene.style.subjectOffsetY + deltaYNorm).coerceIn(-0.9f, 0.9f),
            subjectScale = (scene.style.subjectScale * scaleFactor).coerceIn(0.35f, 2.2f),
            subjectRotationDeg = (scene.style.subjectRotationDeg + rotationDeltaDeg).coerceIn(-45f, 45f)
        )
        updateSceneAt(st.activeSceneIndex, scene.copy(style = updatedStyle), continuousEdit = true)
    }

    fun trimActiveSceneTiming(deltaStartMs: Long, deltaEndMs: Long) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val newStart = (scene.startMs + deltaStartMs).coerceAtLeast(0L)
        val newEnd = (scene.endMs + deltaEndMs).coerceAtLeast(newStart + 600L)
        val newWords = VoiceoverAligner.buildWordTimings(scene.line, newStart, newEnd)
        updateSceneAt(
            st.activeSceneIndex,
            scene.copy(startMs = newStart, endMs = newEnd, words = newWords)
        )
    }

    fun applyVaultAssetToActiveSlot(asset: VaultAsset) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val slotIdx = st.activeAssetSlotIndex
        if (slotIdx !in scene.assets.indices) return
        val uri = Uri.parse(asset.uriString)
        val updatedAssets = scene.assets.mapIndexed { idx, item ->
            if (idx == slotIdx) {
                item.copy(
                    importedUri = uri,
                    mediaKind = asset.mediaKind,
                    skipped = false,
                    fromVault = true
                )
            } else item
        }
        // v15.9.0: Stay on the selected layer when replacing an existing asset so users can audition multiple assets in 1 tap
        val wasAlreadyLoaded = scene.assets[slotIdx].importedUri != null
        val nextSlot = if (wasAlreadyLoaded) slotIdx else updatedAssets.indexOfFirst { !it.isResolved }.let { if (it >= 0) it else slotIdx }
        updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets), nextSlot)
    }


    fun toggleVoiceEnhancer(enabled: Boolean) {
        _ui.update { it.copy(voiceEnhancerEnabled = enabled) }
        autoSave()
    }

    fun autoDownloadBgmAndSfxPacks() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isDownloadingAudioPack = true,
                    plannerStatus = "Fetching & caching royalty-free documentary BGM + 14 SFX cues..."
                )
            }
            val updatedCatalog = AudioPackManager.autoDownloadAllPacks(ctx)
            val recId = AudioPackManager.recommendTrackIdForScript(_ui.value.scriptText)
            val recTrack = updatedCatalog.firstOrNull { it.id == recId } ?: updatedCatalog.firstOrNull()
            val recUri = recTrack?.let { AudioPackManager.downloadOrGenerateTrack(ctx, it) }
            _ui.update {
                it.copy(
                    isDownloadingAudioPack = false,
                    bgmCatalog = updatedCatalog,
                    bgmUri = recUri ?: it.bgmUri,
                    bgmName = recTrack?.let { t -> "${t.title} (Auto-Matched)" } ?: it.bgmName,
                    enableAutoSfx = true,
                    plannerStatus = "Ready! All 4 documentary BGM moods & 14 SFX cues cached offline."
                )
            }
            autoSave()
        }
    }

    fun selectBgmMoodTrack(track: BgmMoodTrack) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isDownloadingAudioPack = true) }
            val uri = AudioPackManager.downloadOrGenerateTrack(ctx, track)
            val refreshed = AudioPackManager.getCatalog(ctx)
            val grid = runCatching { withContext(Dispatchers.IO) { BeatGrid.analyze(ctx, uri) } }.getOrNull()
            _ui.update {
                it.copy(
                    isDownloadingAudioPack = false,
                    bgmCatalog = refreshed,
                    bgmUri = uri,
                    bgmName = "${track.title} (Cached Offline)",
                    beatGrid = grid,
                    plannerStatus = "Loaded BGM: ${track.title}"
                )
            }
            autoSave()
        }
    }

    fun editActiveBoardAndDiagram(
        boardSurface: BoardSurface? = null,
        boardLinesText: String? = null,
        scienceDiagram: ScienceDiagramType? = null,
        storyAct: StoryAct? = null,
        showActBumper: Boolean? = null
    ) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val newLines = boardLinesText?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: scene.boardLines
        updateSceneAt(
            st.activeSceneIndex,
            scene.copy(
                boardSurface = boardSurface ?: scene.boardSurface,
                boardLines = newLines,
                scienceDiagram = scienceDiagram ?: scene.scienceDiagram,
                storyAct = storyAct ?: scene.storyAct,
                showActBumper = showActBumper ?: scene.showActBumper
            )
        )
    }



    fun selectBundledStudioFont(fileName: String, displayName: String) {
        val selected = CustomFontManager.selectBundledFont(getApplication(), fileName, displayName)
        if (selected != null) {
            cachedTypeface = selected.second
            cachedTypefaceLoaded = true
            _ui.update { it.copy(customFontName = selected.first, generalToolStatus = "Studio Font: ${selected.first}") }
            refreshLivePreview()
        }
    }

    fun importCustomFont(uri: Uri) {
        val ctx = getApplication<Application>()
        val name = queryDisplayName(uri) ?: "CustomFont.ttf"
        val imported = CustomFontManager.importFont(ctx, uri, name)
        if (imported != null) {
            _ui.update {
                it.copy(
                    customFontName = imported.first,
                    plannerStatus = "Loaded custom channel font: ${imported.first}"
                )
            }
            refreshLivePreview()
        } else {
            _ui.update { it.copy(errorMessage = "Could not load font file. Please pick a valid .ttf or .otf file.") }
        }
    }

    fun clearCustomFont() {
        CustomFontManager.clearCustomFont(getApplication())
        _ui.update {
            it.copy(
                customFontName = null,
                plannerStatus = "Reset to default Vox typography."
            )
        }
        refreshLivePreview()
    }

    fun scrubTimelineByFraction(fraction: Float) {
        val st = _ui.value
        if (st.scenes.isEmpty()) return
        stopPreviewPlayback()
        val totalMs = st.scenes.maxOf { it.endMs }.coerceAtLeast(1000L)
        val targetMs = (fraction.coerceIn(0f, 1f) * totalMs).toLong()
        val targetIdx = st.scenes.indexOfFirst { targetMs in it.startMs..it.endMs }
            .let { if (it >= 0) it else st.scenes.lastIndex }
        val sc = st.scenes[targetIdx]
        val localProg = ((targetMs - sc.startMs).toFloat() / (sc.endMs - sc.startMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val nextUnresolved = sc.assets.indexOfFirst { !it.isResolved }.coerceAtLeast(0)
        _ui.update {
            it.copy(
                activeSceneIndex = targetIdx,
                activeAssetSlotIndex = nextUnresolved,
                previewProgress = localProg
            )
        }
        refreshLivePreview()
    }

    private fun refreshWaveform(uri: Uri?) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val analysis = VoiceoverWaveformExtractor.analyzeVoiceover(ctx, uri, barCount = 96, binMs = 100)
            val locked = manualTimedAssetIds.toSet()
            _ui.update { st ->
                val syncedScenes = if (st.scenes.isNotEmpty() && analysis.speechEnvelope.isNotEmpty()) {
                    st.scenes.map { sc ->
                        val alignedScene = sc.copy(
                            words = VoiceoverWaveformExtractor.alignWordsToSpeechBursts(
                                words = sc.words,
                                sceneStartMs = sc.startMs,
                                sceneEndMs = sc.endMs,
                                envelope = analysis.speechEnvelope,
                                binMs = analysis.binMs
                            )
                        )
                        val heroRelayed = ProjectAssetsPackStore.retimeSceneHeroesRelay(alignedScene, locked)
                        ProjectAssetsPackStore.retimeScenePropsSequentially(heroRelayed, locked)
                    }
                } else st.scenes
                st.copy(
                    waveformBars = analysis.timelineBars,
                    speechEnvelope = analysis.speechEnvelope,
                    envelopeBinMs = analysis.binMs,
                    scenes = syncedScenes
                )
            }
            refreshLivePreview()

            // v16.2.0: If offline Sherpa-ONNX Neural ASR model is already downloaded, automatically
            // upgrade word timestamps to true neural spoken-word recognition in the background!
            if (uri != null && _ui.value.scenes.isNotEmpty() && com.sarim.smotion.audio.PostRenderAutoCaptionEngine.isModelReady(ctx)) {
                syncTimelineWordsWithNeuralAsr(allowDownload = false)
            }
        }
    }

    /**
     * v16.2.0 1-Tap Offline Neural AI Word-Sync:
     * Runs Sherpa-ONNX Zipformer ASR on the voiceover so Smotion hears the exact millisecond
     * every spoken word starts/ends, then locks every Hero & Prop onto its exact spoken word!
     */
    fun syncTimelineWordsWithNeuralAsr(allowDownload: Boolean = true) {
        val st = _ui.value
        val voUri = st.voiceoverUri
        if (voUri == null || st.scenes.isEmpty()) {
            _ui.update { it.copy(plannerStatus = "Import or generate a voiceover first to run AI Word-Sync.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(plannerStatus = "🎙️ AI Word-Sync: Listening to voiceover...") }
            val asrRes = com.sarim.smotion.audio.PostRenderAutoCaptionEngine.alignScenesToVoiceoverWithAsr(
                context = ctx,
                voiceoverUri = voUri,
                scenes = _ui.value.scenes,
                voiceoverOffsetMs = _ui.value.lastExportVoiceoverOffsetMs,
                allowModelDownload = allowDownload,
                onProgress = { _, msg ->
                    _ui.update { it.copy(plannerStatus = "🎙️ $msg") }
                }
            )
            if (asrRes.error != null) {
                if (allowDownload) {
                    _ui.update { it.copy(plannerStatus = "AI Word-Sync: ${asrRes.error}") }
                }
                return@launch
            }
            val locked = manualTimedAssetIds.toSet()
            val retimed = asrRes.scenes.map { sc ->
                val h = ProjectAssetsPackStore.retimeSceneHeroesRelay(sc, locked)
                ProjectAssetsPackStore.retimeScenePropsSequentially(h, locked)
            }
            _ui.update { cur ->
                cur.copy(
                    scenes = retimed,
                    plannerStatus = "🎙️ AI Word-Sync locked ${asrRes.matchedWordCount}/${asrRes.totalWordCount} exact spoken words!"
                )
            }
            autoSave()
            refreshLivePreview()
        }
    }



    fun selectLocalTtsEngine(packageName: String?) {
        val ctx = getApplication<Application>()
        ctx.getSharedPreferences("smotion_automation_prefs", Context.MODE_PRIVATE).edit()
            .putString("selected_tts_engine_pkg", packageName)
            .remove("selected_local_voice_name")
            .apply()
        _ui.update { it.copy(selectedTtsEnginePkg = packageName, selectedLocalVoiceName = null) }
        viewModelScope.launch {
            val voices = OfflineNarratorDraft.listLocalHumanVoices(ctx, packageName)
            _ui.update { it.copy(localVoices = voices) }
        }
    }

    fun selectHostPersona(persona: HostPuppetPersona) {
        _ui.update { it.copy(hostPersona = persona) }
        refreshLivePreview()
        autoSave()
    }

    /**
     * 100% On-Device Hindi Auto-Dubbing:
     * Translates all scene narrations to natural Hindi (using on-device LiteRT-LM if loaded,
     * or smart offline documentary Hindi phrasing), synthesizes a paced Hindi offline neural voiceover,
     * and re-aligns all scene timings & speech-burst captions ready to export a Hindi Short!
     */
    fun dubProjectToHindi() {
        val st = _ui.value
        if (st.scenes.isEmpty() && st.scriptText.isBlank()) {
            _ui.update { it.copy(errorMessage = "Write or plan a script first before dubbing to Hindi.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isDubbingHindi = true,
                    errorMessage = null,
                    plannerStatus = "Dubbing script & narration to Hindi (100% On-Device)..."
                )
            }
            val sourceScript = if (st.scenes.isNotEmpty()) {
                st.scenes.joinToString("\n") { it.line }
            } else {
                st.scriptText
            }
            val hindiScript = translateToHindiOffline(sourceScript)
            var uri: Uri? = null
            val installedHindiPackId = when {
                st.selectedNeuralVoicePackId == "phonon_40m_hi" && LocalNeuralVoiceEngine.isPackInstalled(ctx, "phonon_40m_hi") -> "phonon_40m_hi"
                LocalNeuralVoiceEngine.isPackInstalled(ctx, "piper_hi_pratham") -> "piper_hi_pratham"
                LocalNeuralVoiceEngine.isPackInstalled(ctx, "phonon_40m_hi") -> "phonon_40m_hi"
                else -> null
            }
            if (installedHindiPackId != null) {
                val label = if (installedHindiPackId == "phonon_40m_hi") "Phonon-40M Hindi AI Voice" else "Pratham Human AI Voice"
                _ui.update { it.copy(plannerStatus = "Dubbing to Hindi with Built-In $label...") }
                val neuralHi = LocalNeuralVoiceEngine.synthesizeScriptToWav(
                    context = ctx,
                    scriptText = hindiScript,
                    packId = installedHindiPackId,
                    speed = st.voiceSpeed.coerceIn(0.75f, 1.20f),
                    sentencePauseMs = st.sentencePauseMs
                )
                uri = neuralHi.uri
            }
            if (uri == null) {
                uri = OfflineNarratorDraft.synthesizeDraftWav(
                    context = ctx,
                    scriptText = hindiScript,
                    enginePackageName = st.selectedTtsEnginePkg,
                    voiceName = null,
                    speechRate = st.voiceSpeed,
                    pitch = st.voicePitch,
                    sentencePauseMs = st.sentencePauseMs,
                    languageTag = "hi"
                )
            }
            if (uri != null) {
                val dur = VoiceoverAligner.readAudioDurationMs(ctx, uri)
                val safeDur = (dur ?: 12_000L).coerceAtLeast(1500L)
                val hindiLines = hindiScript.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                val updatedScenes = if (st.scenes.isNotEmpty()) {
                    val rawUpdated = st.scenes.mapIndexed { idx, sc ->
                        val hLine = hindiLines.getOrNull(idx) ?: sc.line
                        sc.copy(line = hLine)
                    }
                    val totalChars = rawUpdated.sumOf { it.line.length.coerceAtLeast(8) }.toFloat()
                    var cursor = 0L
                    rawUpdated.mapIndexed { idx, sc ->
                        val share = (sc.line.length.coerceAtLeast(8) / totalChars)
                        val scDur = if (idx == rawUpdated.lastIndex) {
                            (safeDur - cursor).coerceAtLeast(800L)
                        } else {
                            (safeDur * share).toLong().coerceAtLeast(900L)
                        }
                        val start = cursor
                        val end = (start + scDur).coerceAtMost(safeDur)
                        cursor = end
                        val words = sc.line.split(Regex("\\s+")).filter { it.isNotBlank() }
                        val wDur = if (words.isNotEmpty()) (end - start) / words.size else (end - start)
                        val capWords = words.mapIndexed { wi, w ->
                            com.sarim.smotion.model.CaptionWord(
                                word = w,
                                startMs = start + wi * wDur,
                                endMs = (start + (wi + 1) * wDur).coerceAtMost(end)
                            )
                        }
                        sc.copy(startMs = start, endMs = end, words = capWords)
                    }
                } else st.scenes

                _ui.update {
                    it.copy(
                        isDubbingHindi = false,
                        scriptText = hindiScript,
                        scenes = updatedScenes,
                        voiceoverUri = uri,
                        voiceoverName = "Offline Hindi Dub (${st.voiceSpeed}x)",
                        voiceoverDurationMs = safeDur,
                        plannerStatus = "Hindi Auto-Dub ready! Audio & captions synced on-device."
                    )
                }
                refreshWaveform(uri)
                autoSave()
            } else {
                _ui.update {
                    it.copy(
                        isDubbingHindi = false,
                        errorMessage = "No offline Hindi TTS voice found. Install Hindi voice data in Android TTS settings or Sherpa-ONNX."
                    )
                }
            }
        }
    }

    private fun translateToHindiOffline(text: String): String {
        // Lightweight on-device Hinglish/Hindi documentary phrasing fallback when no Hindi LLM is loaded
        return text
            .replace("What if", "क्या होगा अगर", ignoreCase = true)
            .replace("What, If and Why?", "क्या, अगर और क्यों?", ignoreCase = true)
            .replace("Because", "क्योंकि", ignoreCase = true)
            .replace("seconds", "सेकंड", ignoreCase = true)
            .replace("Earth", "पृथ्वी", ignoreCase = true)
            .replace("gravity", "गुरुत्वाकर्षण", ignoreCase = true)
            .replace("myth", "पौराणिक कथा", ignoreCase = true)
            .replace("superhero", "सुपरहीरो", ignoreCase = true)
            .replace("world", "दुनिया", ignoreCase = true)
            .replace("science", "विज्ञान", ignoreCase = true)
    }

    fun updateElevenLabsApiKey(key: String) {
        prefs.edit().putString("elevenlabs_key", key.trim()).apply()
        _ui.update { it.copy(elevenLabsApiKey = key.trim()) }
    }

    fun selectElevenLabsVoice(voiceId: String) {
        prefs.edit().putString("elevenlabs_voice", voiceId.trim()).apply()
        _ui.update { it.copy(elevenLabsVoiceId = voiceId.trim()) }
    }

    fun selectLocalVoice(voiceName: String?) {
        val ctx = getApplication<Application>()
        ctx.getSharedPreferences("smotion_automation_prefs", Context.MODE_PRIVATE).edit()
            .putString("selected_local_voice_name", voiceName)
            .apply()
        _ui.update { it.copy(selectedLocalVoiceName = voiceName) }
    }

    fun updateVoiceSpeed(speed: Float) {
        _ui.update { it.copy(voiceSpeed = speed.coerceIn(0.68f, 1.15f)) }
    }

    fun updateVoicePitch(pitch: Float) {
        _ui.update { it.copy(voicePitch = pitch.coerceIn(0.74f, 1.20f)) }
    }

    fun updateSentencePauseMs(pauseMs: Int) {
        _ui.update { it.copy(sentencePauseMs = pauseMs.coerceIn(180, 900)) }
    }

    fun selectVoiceEmotionMode(mode: LocalNeuralVoiceEngine.VoiceEmotionMode) {
        _ui.update { it.copy(voiceEmotionMode = mode) }
        autoSave()
    }

    fun updateVoiceExpressiveness(value: Float) {
        _ui.update { it.copy(voiceExpressiveness = value.coerceIn(0f, 1f)) }
        autoSave()
    }

    fun generateElevenLabsVoiceover() {
        val st = _ui.value
        if (st.scriptText.isBlank()) {
            _ui.update { it.copy(errorMessage = "Enter a script first to generate ElevenLabs voiceover.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isGeneratingElevenLabs = true,
                    errorMessage = null,
                    plannerStatus = "Generating studio documentary narration with ElevenLabs..."
                )
            }
            val result = ElevenLabsVoiceClient.synthesizeSpeech(
                context = ctx,
                apiKey = st.elevenLabsApiKey,
                voiceId = st.elevenLabsVoiceId,
                scriptText = st.scriptText,
                speed = st.voiceSpeed.coerceIn(0.75f, 1.15f)
            )
            if (result.uri != null) {
                val dur = VoiceoverAligner.readAudioDurationMs(ctx, result.uri)
                val voiceLabel = ElevenLabsVoiceClient.PRESETS.firstOrNull { it.id == st.elevenLabsVoiceId }?.label ?: "ElevenLabs Studio"
                val curScenes = _ui.value.scenes
                val syncedScenes = if (curScenes.isNotEmpty()) {
                    VoiceoverAligner.realignExistingScenesToVoiceover(ctx, curScenes, result.uri)
                } else curScenes
                _ui.update {
                    it.copy(
                        isGeneratingElevenLabs = false,
                        scenes = syncedScenes,
                        voiceoverUri = result.uri,
                        voiceoverName = "ElevenLabs: $voiceLabel",
                        voiceoverDurationMs = dur,
                        plannerStatus = if (syncedScenes.isNotEmpty()) {
                            "ElevenLabs voiceover ready & ${syncedScenes.size} scenes auto-synced to full audio length!"
                        } else {
                            "ElevenLabs voiceover ready! Natural breath pauses & documentary cadence applied."
                        }
                    )
                }
                refreshWaveform(result.uri)
                if (syncedScenes.isNotEmpty()) refreshLivePreview()
                autoSave()
            } else {
                _ui.update {
                    it.copy(
                        isGeneratingElevenLabs = false,
                        errorMessage = result.error ?: "ElevenLabs generation failed."
                    )
                }
            }
        }
    }

    fun updatePexelsApiKey(key: String) {
        prefs.edit().putString("pexels_key", key.trim()).apply()
        _ui.update { it.copy(pexelsApiKey = key.trim()) }
    }

    fun generateOfflineDraftVoiceover() {
        val st = _ui.value
        if (st.scriptText.isBlank()) {
            _ui.update { it.copy(errorMessage = "Enter a script first to generate a draft voiceover.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isGeneratingDraftVoice = true, errorMessage = null, plannerStatus = "Synthesizing 100% offline draft voiceover...") }
            val draftRes = OfflineNarratorDraft.synthesizeDraftWavWithTiming(
                context = ctx,
                scriptText = st.scriptText,
                enginePackageName = st.selectedTtsEnginePkg,
                voiceName = st.selectedLocalVoiceName,
                speechRate = st.voiceSpeed,
                pitch = st.voicePitch,
                sentencePauseMs = st.sentencePauseMs
            )
            val wavUri = draftRes.uri
            if (wavUri != null) {
                lastNeuralSentenceRangesMs = draftRes.sentenceRangesMs
                lastTimedVoiceUri = wavUri
                val dur = VoiceoverAligner.readAudioDurationMs(ctx, wavUri)
                val curScenes = _ui.value.scenes
                val syncedScenes = if (curScenes.isNotEmpty()) {
                    VoiceoverAligner.realignExistingScenesToVoiceover(ctx, curScenes, wavUri, draftRes.sentenceRangesMs)
                } else curScenes
                _ui.update {
                    it.copy(
                        isGeneratingDraftVoice = false,
                        scenes = syncedScenes,
                        voiceoverUri = wavUri,
                        voiceoverName = "Offline Draft Narrator (WAV)",
                        voiceoverDurationMs = dur,
                        plannerStatus = if (syncedScenes.isNotEmpty()) {
                            "Offline draft voiceover ready & ${syncedScenes.size} scenes auto-synced to full audio length!"
                        } else {
                            "Generated offline draft voiceover! You can replace it with your real mic recording anytime."
                        }
                    )
                }
                refreshWaveform(wavUri)
                if (syncedScenes.isNotEmpty()) refreshLivePreview()
                autoSave()
            } else {
                _ui.update {
                    it.copy(
                        isGeneratingDraftVoice = false,
                        errorMessage = "Offline TTS unavailable on this device—import your voiceover file instead."
                    )
                }
            }
        }
    }

    fun selectNeuralVoicePack(packId: String) {
        val ctx = getApplication<Application>()
        LocalNeuralVoiceEngine.setSelectedPackId(ctx, packId)
        val nextSid = if (packId == LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID || packId == LocalNeuralVoiceEngine.KOKORO_V0_19_PACK_ID) {
            LocalNeuralVoiceEngine.getSelectedKokoroSid(ctx, packId)
        } else {
            _ui.value.selectedKokoroSpeakerId
        }
        _ui.update { it.copy(selectedNeuralVoicePackId = packId, selectedKokoroSpeakerId = nextSid) }
    }

    fun selectKokoroSpeaker(sid: Int) {
        val ctx = getApplication<Application>()
        val packId = _ui.value.selectedNeuralVoicePackId
        val maxSid = LocalNeuralVoiceEngine.maxKokoroSidForPack(packId)
        val safeSid = sid.coerceIn(0, maxSid)
        LocalNeuralVoiceEngine.setSelectedKokoroSid(ctx, safeSid, packId)
        _ui.update { it.copy(selectedKokoroSpeakerId = safeSid) }
    }

    fun updatePhononHfToken(token: String) {
        val ctx = getApplication<Application>()
        LocalNeuralVoiceEngine.setHfToken(ctx, token)
        _ui.update { it.copy(phononHfToken = token.trim()) }
    }

    fun downloadNeuralVoicePack(packId: String) {
        val st = _ui.value
        if (st.isDownloadingNeuralVoice) return
        val pack = LocalNeuralVoiceEngine.CATALOG.firstOrNull { it.id == packId } ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isDownloadingNeuralVoice = true,
                    neuralVoiceDownloadProgress = 0.02f,
                    neuralVoiceStatus = "Starting download for ${pack.displayName}...",
                    errorMessage = null
                )
            }
            val res = LocalNeuralVoiceEngine.downloadAndInstallPack(ctx, pack) { pct, msg ->
                _ui.update {
                    it.copy(
                        neuralVoiceDownloadProgress = pct,
                        neuralVoiceStatus = msg
                    )
                }
            }
            val installed = LocalNeuralVoiceEngine.listInstalledPackIds(ctx)
            if (res.isSuccess) {
                LocalNeuralVoiceEngine.setSelectedPackId(ctx, pack.id)
                val nextSid = if (pack.arch == LocalNeuralVoiceEngine.EngineArch.KOKORO) {
                    LocalNeuralVoiceEngine.getSelectedKokoroSid(ctx, pack.id)
                } else {
                    _ui.value.selectedKokoroSpeakerId
                }
                _ui.update {
                    it.copy(
                        isDownloadingNeuralVoice = false,
                        neuralVoiceDownloadProgress = 1f,
                        installedNeuralVoiceIds = installed,
                        selectedNeuralVoicePackId = pack.id,
                        selectedKokoroSpeakerId = nextSid,
                        neuralVoiceStatus = "${pack.displayName} installed! 100% offline human voice ready."
                    )
                }
            } else {
                _ui.update {
                    it.copy(
                        isDownloadingNeuralVoice = false,
                        neuralVoiceDownloadProgress = 0f,
                        installedNeuralVoiceIds = installed,
                        errorMessage = "Voice pack download failed: ${res.exceptionOrNull()?.message ?: "check internet"}",
                        neuralVoiceStatus = null
                    )
                }
            }
        }
    }

    /**
     * v11.3 100% Offline Custom Piper VITS `.onnx` Voice Importer.
     */
    fun importCustomOnnxVoice(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isDownloadingNeuralVoice = true,
                    neuralVoiceDownloadProgress = 0.25f,
                    neuralVoiceStatus = "Importing custom .onnx voice model...",
                    errorMessage = null
                )
            }
            val result = LocalNeuralVoiceEngine.importCustomOnnxVoice(ctx, uris) { msg ->
                _ui.update { it.copy(neuralVoiceStatus = msg) }
            }
            val installed = withContext(Dispatchers.IO) { LocalNeuralVoiceEngine.listInstalledPackIds(ctx) }
            result.onSuccess { label ->
                _ui.update {
                    it.copy(
                        isDownloadingNeuralVoice = false,
                        neuralVoiceDownloadProgress = 1f,
                        installedNeuralVoiceIds = installed,
                        selectedNeuralVoicePackId = LocalNeuralVoiceEngine.CUSTOM_ONNX_PACK_ID,
                        neuralVoiceStatus = "✓ Installed custom offline voice '$label'! Tap ▶ 5s Test or Generate AI Voice."
                    )
                }
            }.onFailure { err ->
                _ui.update {
                    it.copy(
                        isDownloadingNeuralVoice = false,
                        neuralVoiceDownloadProgress = 0f,
                        installedNeuralVoiceIds = installed,
                        neuralVoiceStatus = "Import failed: ${err.message}",
                        errorMessage = "Custom .onnx voice import failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun deleteNeuralVoicePack(packId: String) {
        val ctx = getApplication<Application>()
        LocalNeuralVoiceEngine.deletePack(ctx, packId)
        val installed = LocalNeuralVoiceEngine.listInstalledPackIds(ctx)
        _ui.update {
            it.copy(
                installedNeuralVoiceIds = installed,
                neuralVoiceStatus = "Removed voice pack to free storage."
            )
        }
    }

    fun generateBuiltInNeuralVoiceover() {
        val st = _ui.value
        if (st.scriptText.isBlank()) {
            _ui.update { it.copy(errorMessage = "Enter or paste a script first to generate human AI voiceover.") }
            return
        }
        if (st.isGeneratingNeuralVoice) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isGeneratingNeuralVoice = true,
                    errorMessage = null,
                    neuralVoiceStatus = "Loading built-in human neural voice engine..."
                )
            }
            val res = LocalNeuralVoiceEngine.synthesizeScriptToWav(
                context = ctx,
                scriptText = st.scriptText,
                packId = st.selectedNeuralVoicePackId,
                kokoroSid = st.selectedKokoroSpeakerId,
                speed = st.voiceSpeed.coerceIn(0.75f, 1.25f),
                sentencePauseMs = st.sentencePauseMs,
                emotionMode = st.voiceEmotionMode,
                expressiveness = st.voiceExpressiveness,
                onProgress = { msg -> _ui.update { it.copy(neuralVoiceStatus = msg) } }
            )
            if (res.uri != null) {
                lastNeuralSentenceRangesMs = res.sentenceRangesMs
                lastTimedVoiceUri = res.uri
                val dur = if (res.durationMs > 0L) res.durationMs else VoiceoverAligner.readAudioDurationMs(ctx, res.uri)
                val curScenes = _ui.value.scenes
                val syncedScenes = if (curScenes.isNotEmpty()) {
                    VoiceoverAligner.realignExistingScenesToVoiceover(ctx, curScenes, res.uri, res.sentenceRangesMs)
                } else curScenes
                _ui.update {
                    it.copy(
                        isGeneratingNeuralVoice = false,
                        scenes = syncedScenes,
                        voiceoverUri = res.uri,
                        voiceoverName = "AI Human Voice: ${res.usedPackName}",
                        voiceoverDurationMs = dur,
                        neuralVoiceStatus = "Human AI voiceover ready (${res.usedPackName}) — 100% offline!",
                        plannerStatus = if (syncedScenes.isNotEmpty()) {
                            "AI voiceover ready (${res.usedPackName}) & ${syncedScenes.size} scenes auto-synced to full audio length!"
                        } else {
                            "Generated 100% offline human AI voiceover (${res.usedPackName})!"
                        }
                    )
                }
                refreshWaveform(res.uri)
                if (syncedScenes.isNotEmpty()) refreshLivePreview()
                autoSave()
            } else {
                _ui.update {
                    it.copy(
                        isGeneratingNeuralVoice = false,
                        errorMessage = res.error ?: "Built-in human AI voice generation failed.",
                        neuralVoiceStatus = null
                    )
                }
            }
        }
    }

    /**
     * v10.53 5-Second Voice Test (Script Tab):
     * Synthesizes only the first sentence/hook of the script (or a crisp built-in documentary line)
     * using the currently selected neural voice (or offline draft TTS) and plays it immediately
     * without overwriting the project's main voiceover track.
     */
    fun testSelectedVoiceSample() {
        val st = _ui.value
        if (st.isTestingVoiceSample || st.isGeneratingNeuralVoice || st.isDownloadingNeuralVoice) return
        val sampleText = extractVoiceSampleSnippet(st.scriptText)
        val ctx = getApplication<Application>()
        stopPreviewPlayback()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isTestingVoiceSample = true,
                    errorMessage = null,
                    neuralVoiceStatus = "Synthesizing 5s voice preview..."
                )
            }
            val useNeural = st.selectedNeuralVoicePackId in st.installedNeuralVoiceIds
            val wavUri: Uri?
            val errMsg: String?
            if (useNeural) {
                val res = LocalNeuralVoiceEngine.synthesizeScriptToWav(
                    context = ctx,
                    scriptText = sampleText,
                    packId = st.selectedNeuralVoicePackId,
                    kokoroSid = st.selectedKokoroSpeakerId,
                    speed = st.voiceSpeed.coerceIn(0.75f, 1.25f),
                    sentencePauseMs = st.sentencePauseMs,
                    emotionMode = st.voiceEmotionMode,
                    expressiveness = st.voiceExpressiveness,
                    onProgress = { msg -> _ui.update { it.copy(neuralVoiceStatus = "5s Test • $msg") } }
                )
                wavUri = res.uri
                errMsg = res.error
            } else {
                val res = OfflineNarratorDraft.synthesizeDraftWavWithTiming(
                    context = ctx,
                    scriptText = sampleText,
                    enginePackageName = st.selectedTtsEnginePkg,
                    voiceName = st.selectedLocalVoiceName,
                    speechRate = st.voiceSpeed,
                    pitch = st.voicePitch,
                    sentencePauseMs = st.sentencePauseMs
                )
                wavUri = res.uri
                errMsg = if (wavUri == null) "Install a neural voice pack or enable Android TTS to test voice." else null
            }

            if (wavUri != null) {
                val prevTest = lastVoiceTestFile
                val activeVoPath = _ui.value.voiceoverUri?.path
                if (prevTest != null && prevTest.absolutePath != activeVoPath && prevTest.absolutePath != wavUri.path) {
                    runCatching { prevTest.delete() }
                }
                lastVoiceTestFile = wavUri.path?.let { java.io.File(it) }?.takeIf { it.exists() }
                val durMs = VoiceoverAligner.readAudioDurationMs(ctx, wavUri) ?: 4000L
                previewAudioPlayer.startSlice(
                    context = ctx,
                    uri = wavUri,
                    startMs = 0L,
                    voiceGain = st.voiceGain
                )
                _ui.update {
                    it.copy(
                        isTestingVoiceSample = false,
                        neuralVoiceStatus = "🔊 Playing ${String.format("%.1f", durMs / 1000.0)}s voice test!",
                        plannerStatus = "🔊 Playing 5s voice test — check pacing & pauses before full generation."
                    )
                }
            } else {
                _ui.update {
                    it.copy(
                        isTestingVoiceSample = false,
                        errorMessage = errMsg ?: "Voice test failed.",
                        neuralVoiceStatus = null
                    )
                }
            }
        }
    }

    fun importTalkingHeadVideo(uri: Uri) {
        val ctx = getApplication<Application>()
        try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Throwable) {}
        val name = queryDisplayName(uri) ?: "Talking-Head A-Roll Clip"
        _ui.update {
            it.copy(
                talkingHeadUri = uri,
                talkingHeadName = name,
                plannerStatus = "A-Roll Talking-Head Mode active: Vox overlays will animate around $name."
            )
        }
        // If scenes are already planned, apply talking-head clip to BACKGROUND slots that aren't filled yet
        val st = _ui.value
        if (st.scenes.isNotEmpty()) {
            val updated = st.scenes.map { sc ->
                sc.copy(
                    assets = sc.assets.map { req ->
                        if (req.role == AssetRole.BACKGROUND && req.importedUri == null) {
                            req.copy(importedUri = uri, mediaKind = com.sarim.smotion.model.MediaKind.VIDEO_CLIP, skipped = false)
                        } else req
                    }
                )
            }
            _ui.update { it.copy(scenes = updated) }
            refreshLivePreview()
            autoSave()
        }
    }

    fun clearTalkingHeadVideo() {
        _ui.update { it.copy(talkingHeadUri = null, talkingHeadName = null) }
    }

    fun searchFreeMediaForActiveSlot(customQuery: String? = null) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val slot = scene.assets.getOrNull(st.activeAssetSlotIndex) ?: return
        val query = customQuery?.trim()?.takeIf { it.isNotEmpty() } ?: "${scene.headline} ${slot.promptToUser}"
        SmotionLogStore.i("MediaSearch", "Scene ${scene.id} ${slot.role.key} manual search: \"${query.take(60)}\"")
        viewModelScope.launch {
            _ui.update { it.copy(isSearchingFreeMedia = true, freeMediaResults = emptyList(), errorMessage = null) }
            val keys = ApiKeysStore.load(getApplication())
            val results = FreeDocumentaryMediaFetcher.searchFreeMedia(
                rawQuery = query,
                pexelsApiKey = keys.pexelsApiKey,
                pixabayApiKey = keys.pixabayApiKey,
                unsplashApiKey = keys.unsplashApiKey,
                nasaApiKey = keys.nasaApiKey
            )
            _ui.update {
                it.copy(
                    isSearchingFreeMedia = false,
                    freeMediaResults = results,
                    plannerStatus = if (results.isEmpty()) "No free media hits—try importing from gallery or check internet." else "Found ${results.size} copyright-free documentary images!"
                )
            }
        }
    }

    /** Marks every still-missing background/main-subject slot as skipped -> procedural paper props fill them. */
    fun skipAllMissingAssets() {
        val st = _ui.value
        if (st.scenes.isEmpty()) return
        pushUndoSnapshot(st.scenes)
        var count = 0
        val updated = st.scenes.map { sc ->
            sc.copy(assets = sc.assets.map { a ->
                if (!a.isResolved && a.role != AssetRole.PROP_OVERLAY) { count++; a.copy(skipped = true) } else a
            })
        }
        SmotionLogStore.i("AutoFill", "Skipped $count missing slot(s) -> procedural paper props.")
        _ui.update {
            it.copy(
                scenes = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "$count missing slot(s) will use built-in paper-cutout props."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun clearFreeMediaResults() {
        _ui.update { it.copy(freeMediaResults = emptyList()) }
    }

    fun selectFreeMediaCandidate(candidate: FreeMediaCandidate) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isSearchingFreeMedia = true, plannerStatus = "Downloading ${candidate.sourceName} asset...") }
            val localUri = FreeDocumentaryMediaFetcher.downloadToLocalCache(ctx, candidate)
            if (localUri != null) {
                attachMediaToActiveSlot(localUri)
                // Auto-populate editorial citation if scene citation is currently blank
                val st = _ui.value
                val sc = st.scenes.getOrNull(st.activeSceneIndex)
                if (sc != null && sc.sourceCitation.isBlank()) {
                    editActiveScene(sourceCitation = "Image: ${candidate.sourceName} (${candidate.licenseLabel})")
                }
                _ui.update { it.copy(isSearchingFreeMedia = false, freeMediaResults = emptyList()) }
            } else {
                _ui.update {
                    it.copy(isSearchingFreeMedia = false, errorMessage = "Could not download ${candidate.title}. Try another match.")
                }
            }
        }
    }

    fun generateStyleBakeOff() {
        val st = _ui.value
        val firstScene = st.scenes.firstOrNull() ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.Default) {
            _ui.update { it.copy(isBuildingBakeOff = true, bakeOffItems = emptyList()) }
            val presets = listOf(
                CreatorStylePreset.WHAT_IF_AND_WHY,
                CreatorStylePreset.VOX_CLASSIC,
                CreatorStylePreset.SCIENCE_BLUEPRINT,
                CreatorStylePreset.DOCUMENTARY_NOIR
            )
            val prevW = if (st.aspectFormat == AspectFormat.VERTICAL_9_16) 270 else 400
            val prevH = if (st.aspectFormat == AspectFormat.VERTICAL_9_16) 480 else 225
            val layers = firstScene.assets.mapNotNull { req ->
                MediaLayerDecoder.loadLayer(ctx, req, maxDim = 320, maxFrames = 1, applyTornPaperToVideoGif = st.applyTornPaperToVideoGif, grainIntensity = st.mediaGrainIntensity)
            }
            val items = try {
                presets.map { preset ->
                    val bmp = Bitmap.createBitmap(prevW, prevH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    val painter = VoxFramePainter(
                        theme = preset.theme,
                        posterize12Fps = preset.posterize12Fps,
                        filmGrainVignette = preset.filmGrain,
                        channelWatermark = st.channelWatermark,
                        showChannelWatermark = st.showChannelWatermark,
                        customTypeface = CustomFontManager.loadSavedTypeface(ctx),
                        hostPersona = st.hostPersona,
                        speechEnvelope = st.speechEnvelope,
                        envelopeBinMs = st.envelopeBinMs,
                        channelLogoBitmap = CustomLogoManager.loadLogo(ctx),
                        introAudioEnvelope = cachedIntroEnvelope ?: (st.customIntroMusicUri ?: com.sarim.smotion.audio.AudioMixerTranscoder.ensureBundledKhuaIntroUri(ctx))?.let {
                            com.sarim.smotion.audio.AudioMixerTranscoder.extractRmsEnergyEnvelope(ctx, it, 45_000L)
                        },
                        showRetentionBar = st.showRetentionBar,
                        enablePaperTearHook = st.enablePaperTearHook,
                        showSubscribeStamp = st.showSubscribeStamp,
                        totalVideoDurationMs = st.scenes.maxOfOrNull { it.endMs } ?: 0L,
                        autoVfxDirectorEnabled = st.autoVfxDirectorEnabled,
                        enableEndScreenOutro = false
                    )
                    val sampleTime = firstScene.startMs + ((firstScene.endMs - firstScene.startMs) * 0.6f).toLong()
                    painter.drawFrame(canvas, prevW, prevH, sampleTime, firstScene, 0, st.scenes.size, layers)
                    StyleBakeOffItem(preset = preset, previewBitmap = bmp)
                }
            } finally {
                layers.forEach { it.recycle() }
            }
            _ui.update { it.copy(isBuildingBakeOff = false, bakeOffItems = items) }
        }
    }

    fun applyBakeOffPreset(preset: CreatorStylePreset) {
        selectStylePreset(preset)
        _ui.update { it.copy(bakeOffItems = emptyList(), plannerStatus = "Applied '${preset.label}' style from Bake-Off!") }
    }

    fun dismissStyleBakeOff() {
        _ui.update { it.copy(bakeOffItems = emptyList()) }
    }

    fun generateYouTubePackaging() {
        val st = _ui.value
        val titleBase = st.projectTitle.ifBlank { "What If Everything Changed?" }
        val firstHeadline = st.scenes.firstOrNull()?.headline?.ifBlank { titleBase } ?: titleBase
        val titles = listOf(
            "What If $firstHeadline? (The Real Science)",
            "Why $titleBase Changes Everything We Knew",
            "$titleBase — Explained in ${((st.scenes.lastOrNull()?.endMs ?: 60_000L) / 1000L)} Seconds"
        )
        val thumbnail = "Left: High-contrast subject cutout with red arrow • Right: Bold yellow 'WHAT IF?' text on dark slate grid • Bottom badge: ${st.channelWatermark}"
        val chapters = buildString {
            var lastAct: StoryAct? = null
            st.scenes.forEach { sc ->
                val sec = (sc.startMs / 1000L).toInt()
                val mm = sec / 60
                val ss = sec % 60
                val ts = String.format("%d:%02d", mm, ss)
                if (sc.storyAct != StoryAct.NONE && sc.storyAct != lastAct) {
                    appendLine("$ts ${sc.storyAct.roman}: ${sc.storyAct.label} — ${sc.headline}")
                    lastAct = sc.storyAct
                } else if (sc.id == 1) {
                    appendLine("$ts Intro — ${sc.headline}")
                }
            }
        }.trim()
        _ui.update {
            it.copy(packaging = YouTubePackaging(titles = titles, thumbnailConcept = thumbnail, chaptersText = chapters))
        }
    }

    fun renameVaultAsset(id: String, newLabel: String, newRole: AssetRole? = null) {
        val ctx = getApplication<Application>()
        val clean = newLabel.trim()
        if (clean.isBlank()) return
        val updated = AssetVaultStore.renameAsset(ctx, id, clean, newRole)
        _ui.update {
            it.copy(
                vaultAssets = updated,
                plannerStatus = "Renamed asset to '$clean' — AI will now recognize it in your script!"
            )
        }
    }

    fun importAssetDirectlyToVault(uri: Uri, role: AssetRole = AssetRole.MAIN_SUBJECT) {
        val ctx = getApplication<Application>()
        val rawName = queryDisplayName(uri).orEmpty()
        val cleanLabel = rawName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .take(48)
            .ifBlank { "Custom Asset" }
        val mime = ctx.contentResolver.getType(uri).orEmpty().lowercase()
        val kind = when {
            mime.contains("gif") || rawName.lowercase().endsWith(".gif") -> MediaKind.GIF
            mime.startsWith("video/") || rawName.lowercase().endsWith(".mp4") -> MediaKind.VIDEO_CLIP
            else -> MediaKind.IMAGE
        }
        val updated = AssetVaultStore.saveAssetToVault(
            context = ctx,
            label = cleanLabel,
            role = role,
            uriString = uri.toString(),
            mediaKind = kind,
            promptHint = cleanLabel
        )
        _ui.update {
            it.copy(
                vaultAssets = updated,
                vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                plannerStatus = "Added '$cleanLabel' to Studio Assets! Tap Rename if you want a clearer AI name."
            )
        }
    }

    fun deleteVaultAsset(id: String) {
        val ctx = getApplication<Application>()
        val updated = AssetVaultStore.removeAsset(ctx, id)
        _ui.update {
            it.copy(
                vaultAssets = updated,
                vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                plannerStatus = "Deleted asset from Vault & freed storage."
            )
        }
    }

    fun clearAllVaultAssets() {
        val ctx = getApplication<Application>()
        val updated = AssetVaultStore.clearAllAssets(ctx)
        _ui.update {
            it.copy(
                vaultAssets = updated,
                vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                plannerStatus = "Cleared all stored Vault assets."
            )
        }
    }

    fun deleteSavedProject() {
        storage.delete()
        _ui.update {
            it.copy(
                hasSavedProject = false,
                plannerStatus = "Deleted saved project draft."
            )
        }
    }

    fun importEpisodePackUri(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isImportingPack = true, errorMessage = null, plannerStatus = "Importing Gemini Episode Pack & unpacking assets...") }
            val result = EpisodePackImporter.importFromUri(ctx, uri)
            applyImportedPack(ctx, result)
        }
    }

    fun importEpisodePackJson(rawJson: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isImportingPack = true, errorMessage = null, plannerStatus = "Applying Gemini Episode Pack JSON...") }
            val result = EpisodePackImporter.importFromRawJson(ctx, rawJson)
            applyImportedPack(ctx, result)
        }
    }

    fun importChannelLogo(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = CustomLogoManager.importLogo(ctx, uri)
            cachedLogoLoaded = false
            _ui.update {
                it.copy(
                    hasChannelLogo = bmp != null,
                    plannerStatus = if (bmp != null) "Channel Logo PNG saved! It will stamp inside the top-right paper seal." else "Could not decode logo image."
                )
            }
            refreshLivePreview()
        }
    }

    fun clearChannelLogo() {
        val ctx = getApplication<Application>()
        CustomLogoManager.clearLogo(ctx)
        cachedLogoLoaded = false
        cachedLogoBmp = null
        _ui.update { it.copy(hasChannelLogo = false, plannerStatus = "Removed custom channel logo.") }
        refreshLivePreview()
    }

    fun toggleRetentionBar(enabled: Boolean) {
        _ui.update { it.copy(showRetentionBar = enabled) }
        refreshLivePreview()
    }

    fun togglePaperTearHook(enabled: Boolean) {
        _ui.update { it.copy(enablePaperTearHook = enabled) }
        refreshLivePreview()
    }

    fun toggleGlobalCaptions(enabled: Boolean) {
        val st = _ui.value
        if (st.scenes.isNotEmpty()) {
            pushUndoSnapshot(st.scenes)
        }
        val updatedScenes = st.scenes.map { sc ->
            sc.copy(style = sc.style.copy(showCaptions = enabled))
        }
        _ui.update {
            it.copy(
                globalCaptionsEnabled = enabled,
                scenes = updatedScenes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = if (enabled) "Captions turned ON for all ${updatedScenes.size} scenes." else "Captions turned OFF for all ${updatedScenes.size} scenes."
            )
        }
        if (updatedScenes.isNotEmpty()) {
            autoSave()
            refreshLivePreview()
        }
    }

    fun toggleGlobalHeadlines(enabled: Boolean) {
        val st = _ui.value
        if (st.scenes.isNotEmpty()) {
            pushUndoSnapshot(st.scenes)
        }
        val updatedScenes = st.scenes.map { sc ->
            sc.copy(
                style = sc.style.copy(
                    showHeadline = enabled,
                    textBehindSubject = if (enabled) sc.style.textBehindSubject else false,
                    maskedWipeHeadline = if (enabled) sc.style.maskedWipeHeadline else false,
                    ransomNoteHeadline = if (enabled) sc.style.ransomNoteHeadline else false,
                    aeGlowingEditorialType = if (enabled) sc.style.aeGlowingEditorialType else false
                )
            )
        }
        _ui.update {
            it.copy(
                globalHeadlinesEnabled = enabled,
                scenes = updatedScenes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = if (enabled) "Headlines turned ON for all ${updatedScenes.size} scenes." else "Headlines turned OFF for all ${updatedScenes.size} scenes."
            )
        }
        if (updatedScenes.isNotEmpty()) {
            autoSave()
            refreshLivePreview()
        }
    }

    fun toggleGlobalTornEffects(enabled: Boolean) {
        val st = _ui.value
        if (st.scenes.isNotEmpty()) {
            pushUndoSnapshot(st.scenes)
        }
        val updatedScenes = st.scenes.map { sc ->
            val updatedAssets = sc.assets.map { req ->
                req.copy(
                    useStickerCutout = enabled,
                    removeLightBackground = if (enabled) req.removeLightBackground else false
                )
            }
            val updatedTransition = if (enabled) {
                if (sc.transitionType == SceneTransitionType.CROSSFADE || sc.transitionType == SceneTransitionType.HARD_CUT) {
                    SceneTransitionType.TORN_PAPER_CENTER_RIP
                } else sc.transitionType
            } else {
                if (com.sarim.smotion.render.TornPaperMotionRenderer.isTornTransition(sc.transitionType)) {
                    SceneTransitionType.CROSSFADE
                } else sc.transitionType
            }
            val updatedOverlay = if (!enabled && com.sarim.smotion.render.TornPaperMotionRenderer.isTornOverlay(sc.graphicOverlay)) {
                VoxGraphicOverlay.NONE
            } else sc.graphicOverlay
            val updatedAnim = if (!enabled && sc.animation.key.startsWith("torn_paper")) {
                MotionPreset.KEN_BURNS
            } else sc.animation

            sc.copy(
                animation = updatedAnim,
                graphicOverlay = updatedOverlay,
                transitionType = updatedTransition,
                assets = updatedAssets,
                style = sc.style.copy(paperWipeTransition = enabled)
            )
        }
        _ui.update {
            it.copy(
                globalTornEffectsEnabled = enabled,
                enablePaperTearHook = enabled,
                enableBoardPaperTear = enabled,
                collageKitEnabled = enabled,
                applyTornPaperToVideoGif = enabled,
                autoConvertImportsToTornPng = enabled,
                scenes = updatedScenes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = if (enabled) {
                    "Torn-paper effects restored ON for all ${updatedScenes.size} scenes."
                } else {
                    "Removed torn-paper borders, cutouts & rip transitions from all ${updatedScenes.size} scenes!"
                }
            )
        }
        if (updatedScenes.isNotEmpty()) {
            autoSave()
            refreshLivePreview()
        }
    }

    fun resyncExistingScenesToCurrentVoiceover() {
        val st = _ui.value
        val uri = st.voiceoverUri
        if (uri == null || st.scenes.isEmpty()) {
            _ui.update { it.copy(plannerStatus = "Import a voiceover first to auto-sync scenes.") }
            return
        }
        val ctx = getApplication<Application>()
        pushUndoSnapshot(st.scenes)
        viewModelScope.launch {
            _ui.update { it.copy(plannerStatus = "Re-syncing ${st.scenes.size} scenes to voiceover pauses...") }
            val synced = VoiceoverAligner.realignExistingScenesToVoiceover(ctx, st.scenes, uri)
            _ui.update {
                it.copy(
                    scenes = synced,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    plannerStatus = "Auto-synced all ${synced.size} scenes to voiceover!"
                )
            }
            refreshWaveform(uri)
            autoSave()
            refreshLivePreview()
        }
    }

    fun clearAllSourceCitations() {
        val st = _ui.value
        if (st.scenes.isEmpty()) {
            _ui.update { it.copy(hideSourceCitationsByDefault = true) }
            return
        }
        pushUndoSnapshot(st.scenes)
        val cleaned = st.scenes.map { sc -> sc.copy(sourceCitation = "") }
        _ui.update {
            it.copy(
                scenes = cleaned,
                hideSourceCitationsByDefault = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Cleared source badges from all ${cleaned.size} scenes."
            )
        }
        autoSave()
        refreshLivePreview()
    }



    /**
     * v10.46 1-Tap Auto-Split All Long Scenes (>10s) for punchy YouTube retention.
     */
    fun autoSplitLongScenes() {
        val st = _ui.value
        if (st.scenes.isEmpty()) return
        val (rawSplitScenes, count) = VoiceoverAligner.splitLongTimelineScenes(st.scenes, maxSceneMs = 10_000L)
        if (count == 0) {
            _ui.update { it.copy(plannerStatus = "All scenes are already ≤10s — pacing looks punchy!") }
            return
        }
        val pool = (st.projectAssets + st.vaultAssets).distinctBy { it.uriString }
        val (splitScenes, dedupFixes) = VoiceoverAligner.enforceNoRepeatVisuals(rawSplitScenes, pool)
        pushUndoSnapshot(st.scenes)
        _ui.update {
            it.copy(
                scenes = splitScenes,
                activeSceneIndex = it.activeSceneIndex.coerceIn(0, (splitScenes.size - 1).coerceAtLeast(0)),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = buildString {
                    append("✂️ Auto-split $count long scene(s) into ${splitScenes.size} crisp beats!")
                    if (dedupFixes > 0) append(" 🛡️ Guard swapped $dedupFixes duplicate visual(s).")
                }
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.53 1-Tap No-Repeat Visual Guard:
     * Scans the active timeline and replaces any back-to-back duplicate scene visuals from the
     * project assets.zip / vault pool (or varies camera motion if only one asset exists).
     */
    fun fixConsecutiveDuplicateVisuals() {
        val st = _ui.value
        if (st.scenes.size < 2) return
        val pool = (st.projectAssets + st.vaultAssets).distinctBy { it.uriString }
        val (guarded, fixes) = VoiceoverAligner.enforceNoRepeatVisuals(st.scenes, pool)
        if (fixes == 0) {
            _ui.update { it.copy(plannerStatus = "🛡️ No back-to-back duplicate visuals found — timeline is clean!") }
            return
        }
        pushUndoSnapshot(st.scenes)
        _ui.update {
            it.copy(
                scenes = guarded,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "🛡️ No-Repeat Guard fixed $fixes consecutive duplicate visual(s)!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.53 1-Tap Motion Energy (Calm Doc / Balanced / Punchy):
     * Scales camera zoom, pan, and parallax drift smoothly across preview and final MP4 export.
     */
    fun setMotionEnergy(preset: MotionEnergyPreset) {
        _ui.update {
            it.copy(
                motionEnergy = preset,
                plannerStatus = "Motion Energy set to ${preset.label} (${String.format("%.2fx", preset.scale)})."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.46 1-Tap Auto-Direct Flow: alternates camera motions & torn-paper transitions across all scenes.
     */
    fun autoDirectVarietyFlow() {
        autoDirectAllScenesWithPaperAi()
    }

    /**
     * v10.46 Move Active Scene Left (-1) or Right (+1) and repack contiguous timeline.
     */
    fun moveActiveScene(delta: Int) {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val target = idx + delta
        if (idx !in st.scenes.indices || target !in st.scenes.indices) return
        pushUndoSnapshot(st.scenes)
        val list = st.scenes.toMutableList()
        val moved = list.removeAt(idx)
        list.add(target, moved)
        val repacked = VoiceoverAligner.repackContiguousTimeline(list)
        _ui.update {
            it.copy(
                scenes = repacked,
                activeSceneIndex = target,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Moved scene to position #${target + 1}."
            )
        }
        autoSave()
        refreshLivePreview()
    }



    /**
     * v12.8.0 1-Tap Paper-Style YouTube Thumbnail Exporter (1920x1080 / 1080x1920 PNG -> Pictures/Smotion).
     * Automatically hides captions, boosts cutout 3D drop shadow, and stamps a 2-3 word paper-cut hook banner.
     */
    fun exportActiveSceneThumbnailPng() = exportActiveSceneThumbnailPng("")

    fun exportActiveSceneThumbnailPng(customHookTitle: String) {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        val ctx = getApplication<Application>()
        _ui.update { it.copy(plannerStatus = "🖼️ Rendering 1080p paper-style thumbnail...") }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val thumbW = if (st.aspectFormat == AspectFormat.VERTICAL_9_16) 1080 else 1920
                val thumbH = if (st.aspectFormat == AspectFormat.VERTICAL_9_16) 1920 else 1080
                val thumbScene = scene.copy(
                    style = scene.style.copy(
                        showCaptions = false,
                        shadow3dDepth = maxOf(scene.style.shadow3dDepth, 1.25f)
                    )
                )
                val hookTitle = customHookTitle.trim().ifBlank {
                    com.sarim.smotion.render.MotionGraphicsFxEngine.buildThumbnailHookWords(
                        headline = scene.headline,
                        line = scene.line
                    )
                }
                val bmp = previewMutex.withLock {
                    val layers = getOrLoadPreviewLayersLocked(ctx, thumbScene, st)
                    val painter = buildPreviewPainter(ctx, st)
                    val out = Bitmap.createBitmap(thumbW, thumbH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(out)
                    val sampleTime = thumbScene.startMs + ((thumbScene.endMs - thumbScene.startMs) * st.previewProgress.coerceIn(0f, 1f)).toLong()
                    painter.drawFrame(
                        canvas = canvas,
                        width = thumbW,
                        height = thumbH,
                        timeMs = sampleTime,
                        scene = thumbScene,
                        sceneIndex = idx,
                        totalScenes = st.scenes.size,
                        layers = layers
                    )
                    if (hookTitle.isNotBlank()) {
                        com.sarim.smotion.render.MotionGraphicsFxEngine.drawThumbnailHookOverlay(
                            canvas = canvas,
                            width = thumbW,
                            height = thumbH,
                            hookTitle = hookTitle,
                            accentColorInt = st.theme.accentHex,
                            unit = minOf(thumbW, thumbH) / 720f,
                            customTypeface = cachedTypeface
                        )
                    }
                    out
                }
                val safeTitle = st.projectTitle.replace(Regex("[^A-Za-z0-9_-]"), "_").take(20).ifBlank { "Smotion" }
                val fileName = "${safeTitle}_Thumb_S${scene.id}_${System.currentTimeMillis()}.png"
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_PICTURES}/Smotion")
                    }
                }
                val uri = ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    ctx.contentResolver.openOutputStream(uri)?.use { os ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                    }
                }
                bmp.recycle()
                _ui.update { it.copy(plannerStatus = "🖼️ Saved ${thumbW}×${thumbH} Paper Thumbnail PNG to Pictures/Smotion/$fileName") }
            } catch (t: Throwable) {
                SmotionLogStore.e("Thumbnail", "Failed to save thumbnail PNG", t)
                _ui.update { it.copy(errorMessage = "Thumbnail save failed: ${t.message}") }
            }
        }
    }

    /**
     * v10.45 Custom Intro & Outro Video Clip Stitcher pickers.
     */
    fun setCustomIntroVideo(uri: Uri?) {
        if (uri == null) {
            _ui.update { it.copy(customIntroVideoUri = null, customIntroVideoName = null, generalToolStatus = "Cleared custom Intro clip.") }
            autoSave()
            return
        }
        val ctx = getApplication<Application>()
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val name = queryDisplayName(uri).orEmpty().ifBlank { "Intro.mp4" }
        _ui.update { it.copy(customIntroVideoUri = uri, customIntroVideoName = name, generalToolStatus = "Attached custom Intro: $name") }
        autoSave()
    }

    fun setCustomOutroVideo(uri: Uri?) {
        if (uri == null) {
            _ui.update { it.copy(customOutroVideoUri = null, customOutroVideoName = null, generalToolStatus = "Cleared custom Outro clip.") }
            autoSave()
            return
        }
        val ctx = getApplication<Application>()
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val name = queryDisplayName(uri).orEmpty().ifBlank { "Outro.mp4" }
        _ui.update { it.copy(customOutroVideoUri = uri, customOutroVideoName = name, generalToolStatus = "Attached custom Outro: $name") }
        autoSave()
    }

    fun toggleSubscribeStamp(enabled: Boolean) {
        _ui.update { it.copy(showSubscribeStamp = enabled) }
        refreshLivePreview()
    }

    // ---- Multi-Project Studio Shelf ----
    private fun buildCurrentProjectDto(s: SmotionUiState): SavedProjectDto = SavedProjectDto(
        title = s.projectTitle,
        scriptText = s.scriptText,
        voiceoverUri = s.voiceoverUri?.toString(),
        voiceoverName = s.voiceoverName,
        voiceoverDurationMs = s.voiceoverDurationMs,
        bgmUri = s.bgmUri?.toString(),
        bgmName = s.bgmName,
        enableAutoSfx = s.enableAutoSfx,
        aspectName = s.aspectFormat.name,
        themeName = s.theme.name,
        stylePresetName = s.stylePreset.name,
        posterize12Fps = s.posterize12Fps,
        filmGrainVignette = s.filmGrainVignette,
        channelWatermark = s.channelWatermark,
        showChannelWatermark = s.showChannelWatermark,
        voiceEnhancerEnabled = s.voiceEnhancerEnabled,
        activeSceneIndex = s.activeSceneIndex,
        colorGradeName = s.colorGrade.name,
        captionStyleName = s.captionStyle.name,
        captionVerticalPos = s.captionVerticalPos,
        letterbox235 = s.letterbox235,
        exportProfileName = s.exportProfile.name,
        voiceGain = s.voiceGain,
        bgmGain = s.bgmGain,
        sfxGain = s.sfxGain,
        enableBoardPaperTear = s.enableBoardPaperTear,
        collageKitEnabled = s.collageKitEnabled,
        retentionMotionEnabled = s.retentionMotionEnabled,
        smartPaperFoleyEnabled = s.smartPaperFoleyEnabled,
        autoVfxDirectorEnabled = s.autoVfxDirectorEnabled,
        showRetentionBar = s.showRetentionBar,
        enablePaperTearHook = s.enablePaperTearHook,
        showSubscribeStamp = s.showSubscribeStamp,
        enableEndScreenOutro = s.enableEndScreenOutro,
        hostPersonaName = s.hostPersona.name,
        fullAutoPilotEnabled = s.fullAutoPilotEnabled,
        voiceSpeed = s.voiceSpeed,
        voicePitch = s.voicePitch,
        sentencePauseMs = s.sentencePauseMs,
        voiceEmotionMode = s.voiceEmotionMode.key,
        voiceExpressiveness = s.voiceExpressiveness,
        customIntroVideoUri = s.customIntroVideoUri?.toString(),
        customIntroVideoName = s.customIntroVideoName,
        customOutroVideoUri = s.customOutroVideoUri?.toString(),
        customOutroVideoName = s.customOutroVideoName,
        globalCaptionsEnabled = s.globalCaptionsEnabled,
        globalHeadlinesEnabled = s.globalHeadlinesEnabled,
        globalTornEffectsEnabled = s.globalTornEffectsEnabled,
        applyTornPaperToVideoGif = s.applyTornPaperToVideoGif,
        autoConvertImportsToTornPng = s.autoConvertImportsToTornPng,
        motionEnergyName = s.motionEnergy.name,
        useMedia3GpuPipeline = s.useMedia3GpuPipeline,
        autoSyncScenesOnVoiceoverImport = s.autoSyncScenesOnVoiceoverImport,
        scenes = s.scenes.map { storage.toDto(it) }
    )

    private fun applySavedProjectDto(
        dto: SavedProjectDto,
        targetProjectId: String? = null,
        packAssets: List<VaultAsset>? = null,
        statusMessage: String? = null
    ) {
        stopPreviewPlayback()
        undoStack.clear()
        redoStack.clear()
        val restoredScenes = dto.scenes.map { storage.fromDto(it) }
        val voUri = dto.voiceoverUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val bgmUri = dto.bgmUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val introUri = dto.customIntroVideoUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val outroUri = dto.customOutroVideoUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        _ui.update {
            it.copy(
                activeProjectId = targetProjectId ?: it.activeProjectId,
                projectAssets = packAssets ?: it.projectAssets,
                projectTitle = dto.title,
                scriptText = dto.scriptText,
                voiceoverUri = voUri,
                voiceoverName = dto.voiceoverName,
                voiceoverDurationMs = dto.voiceoverDurationMs,
                bgmUri = bgmUri,
                bgmName = dto.bgmName,
                enableAutoSfx = dto.enableAutoSfx,
                aspectFormat = AspectFormat.entries.firstOrNull { f -> f.name == dto.aspectName } ?: AspectFormat.VERTICAL_9_16,
                theme = VoxTheme.entries.firstOrNull { t -> t.name == dto.themeName } ?: VoxTheme.EDITORIAL_DARK,
                stylePreset = CreatorStylePreset.entries.firstOrNull { p -> p.name == dto.stylePresetName } ?: CreatorStylePreset.WHAT_IF_AND_WHY,
                posterize12Fps = dto.posterize12Fps,
                filmGrainVignette = dto.filmGrainVignette,
                channelWatermark = dto.channelWatermark,
                showChannelWatermark = dto.showChannelWatermark,
                voiceEnhancerEnabled = dto.voiceEnhancerEnabled,
                colorGrade = CinemaColorGrade.entries.firstOrNull { c -> c.name == dto.colorGradeName } ?: CinemaColorGrade.ORIGINAL,
                captionStyle = CaptionStylePreset.entries.firstOrNull { c -> c.name == dto.captionStyleName } ?: CaptionStylePreset.VOX_CLASSIC_BAR,
                captionVerticalPos = dto.captionVerticalPos.coerceIn(0f, 1f),
                letterbox235 = dto.letterbox235,
                exportProfile = ExportQualityProfile.entries.firstOrNull { p -> p.name == dto.exportProfileName } ?: ExportQualityProfile.YOUTUBE_STANDARD_1080P,
                voiceGain = dto.voiceGain.coerceIn(0f, 2f),
                bgmGain = dto.bgmGain.coerceIn(0f, 2f),
                sfxGain = dto.sfxGain.coerceIn(0f, 2f),
                enableBoardPaperTear = dto.enableBoardPaperTear,
                collageKitEnabled = dto.collageKitEnabled,
                retentionMotionEnabled = dto.retentionMotionEnabled,
                smartPaperFoleyEnabled = dto.smartPaperFoleyEnabled,
                autoVfxDirectorEnabled = dto.autoVfxDirectorEnabled,
                showRetentionBar = dto.showRetentionBar,
                enablePaperTearHook = dto.enablePaperTearHook,
                showSubscribeStamp = dto.showSubscribeStamp,
                enableEndScreenOutro = dto.enableEndScreenOutro,
                hostPersona = HostPuppetPersona.entries.firstOrNull { h -> h.name == dto.hostPersonaName } ?: HostPuppetPersona.NONE,
                fullAutoPilotEnabled = dto.fullAutoPilotEnabled,
                voiceSpeed = if (dto.voiceSpeed == 0.84f && dto.sentencePauseMs == 520) 1.00f else dto.voiceSpeed,
                voicePitch = dto.voicePitch.coerceIn(0.65f, 1.35f),
                sentencePauseMs = if (dto.voiceSpeed == 0.84f && dto.sentencePauseMs == 520) 280 else dto.sentencePauseMs,
                voiceEmotionMode = LocalNeuralVoiceEngine.VoiceEmotionMode.fromKey(dto.voiceEmotionMode),
                voiceExpressiveness = dto.voiceExpressiveness,
                customIntroVideoUri = introUri,
                customIntroVideoName = if (introUri != null) (dto.customIntroVideoName ?: "Intro.mp4") else null,
                customOutroVideoUri = outroUri,
                customOutroVideoName = if (outroUri != null) (dto.customOutroVideoName ?: "Outro.mp4") else null,
                globalCaptionsEnabled = dto.globalCaptionsEnabled,
                globalHeadlinesEnabled = dto.globalHeadlinesEnabled,
                globalTornEffectsEnabled = dto.globalTornEffectsEnabled,
                applyTornPaperToVideoGif = dto.applyTornPaperToVideoGif,
                autoConvertImportsToTornPng = dto.autoConvertImportsToTornPng,
                motionEnergy = MotionEnergyPreset.fromKey(dto.motionEnergyName),
                useMedia3GpuPipeline = dto.useMedia3GpuPipeline,
                autoSyncScenesOnVoiceoverImport = dto.autoSyncScenesOnVoiceoverImport,
                canUndo = false,
                canRedo = false,
                lastChaptersText = null,
                lastChaptersOnlyText = null,
                lastSrtExportPath = null,
                scenes = restoredScenes,
                activeSceneIndex = dto.activeSceneIndex.coerceIn(0, (restoredScenes.size - 1).coerceAtLeast(0)),
                activeAssetSlotIndex = 0,
                stage = if (restoredScenes.isNotEmpty()) WorkflowStage.SCENE_DIRECTOR else WorkflowStage.SETUP,
                plannerStatus = statusMessage ?: "Loaded '${dto.title}' (${restoredScenes.size} scenes)."
            )
        }
        refreshWaveform(voUri)
        if (restoredScenes.isNotEmpty()) {
            refreshLivePreview()
        }
    }

    fun saveCurrentToProjectShelf() {
        val ctx = getApplication<Application>()
        val st = _ui.value
        val pid = if (st.activeProjectId == "proj_default") "proj_${System.currentTimeMillis()}" else st.activeProjectId
        val dto = buildCurrentProjectDto(st)
        val snapshot = storage.encodeProjectDto(dto)
        val updated = MultiProjectStore.saveProjectSnapshot(
            context = ctx,
            id = pid,
            title = st.projectTitle.ifBlank { st.scriptText.take(28).ifBlank { "Untitled Episode" } },
            themeName = st.theme.name,
            sceneCount = st.scenes.size,
            snapshotJson = snapshot
        )
        _ui.update { it.copy(activeProjectId = pid, savedProjects = updated, plannerStatus = "Saved '${st.projectTitle}' to Studio Projects Shelf!") }
    }

    /**
     * v10.47 Project-First Hub: Create a fresh project with its own isolated assets.zip folder.
     */
    fun createNewProject(title: String, openSetupStage: Boolean = true): String {
        stopPreviewPlayback()
        undoStack.clear()
        redoStack.clear()
        val ctx = getApplication<Application>()
        val cleanTitle = title.trim().take(60).ifBlank { "Untitled Documentary" }
        val pid = "proj_${System.currentTimeMillis()}"
        val snapshot = storage.encodeProjectDto(
            buildCurrentProjectDto(
                _ui.value.copy(
                    projectTitle = cleanTitle,
                    scriptText = "",
                    scenes = emptyList(),
                    voiceoverUri = null,
                    voiceoverName = null,
                    voiceoverDurationMs = null,
                    bgmUri = null,
                    bgmName = null,
                    activeSceneIndex = 0
                )
            )
        )
        val updated = MultiProjectStore.saveProjectSnapshot(
            context = ctx,
            id = pid,
            title = cleanTitle,
            themeName = _ui.value.theme.name,
            sceneCount = 0,
            snapshotJson = snapshot
        )
        val counts = updated.associate { p -> p.id to ProjectAssetsPackStore.countProjectAssets(ctx, p.id) }
        _ui.update {
            it.copy(
                activeProjectId = pid,
                projectTitle = cleanTitle,
                scriptText = "",
                scenes = emptyList(),
                activeSceneIndex = 0,
                activeAssetSlotIndex = 0,
                voiceoverUri = null,
                voiceoverName = null,
                voiceoverDurationMs = null,
                bgmUri = null,
                bgmName = null,
                customIntroVideoUri = null,
                customIntroVideoName = null,
                customOutroVideoUri = null,
                customOutroVideoName = null,
                lastChaptersText = null,
                lastChaptersOnlyText = null,
                lastSrtExportPath = null,
                canUndo = false,
                canRedo = false,
                waveformBars = emptyList(),
                previewBitmap = null,
                exportedVideoUri = null,
                exportedVideoNote = null,
                showPostRenderStudio = false,
                lastExportCleanVoiceoverUri = null,
                    lastExportVoiceoverOffsetMs = 0L,
                    lastExportedScenes = null,
                    lastExportAspectFormat = null,
                savedProjects = updated,
                projectAssets = emptyList(),
                projectAssetCounts = counts,
                stage = if (openSetupStage) WorkflowStage.SETUP else WorkflowStage.PROJECTS,
                plannerStatus = "Created project '$cleanTitle'. Now import its assets.zip or paste your script!"
            )
        }
        return pid
    }

    /**
     * v10.47 Per-Project assets.zip Importer:
     * Unzips project-specific media into an isolated folder, parses filenames for Local AI +
     * auto-matching, loads bundled script.txt/title.txt if present, and auto-binds onto existing scenes.
     */
    fun importProjectAssetsZip(uri: Uri, targetProjectId: String? = null) {
        val ctx = getApplication<Application>()
        val st0 = _ui.value
        val pid = targetProjectId ?: if (st0.activeProjectId == "proj_default") {
            createNewProject(st0.projectTitle.ifBlank { "New Episode" }, openSetupStage = false)
        } else st0.activeProjectId

        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(isImportingAssetsZip = true, errorMessage = null, plannerStatus = "Unpacking project assets.zip...") }
            try {
                if (pid != _ui.value.activeProjectId) {
                    val raw = MultiProjectStore.loadProjectSnapshot(ctx, pid)
                    val loadedDto = raw?.let { storage.decodeProjectDto(it) }
                    if (loadedDto != null) {
                        applySavedProjectDto(
                            dto = loadedDto,
                            targetProjectId = pid,
                            packAssets = ProjectAssetsPackStore.loadProjectAssets(ctx, pid),
                            statusMessage = "Switched to '${loadedDto.title}' & unpacking assets.zip..."
                        )
                    } else {
                        val summaryTitle = MultiProjectStore.listProjects(ctx).firstOrNull { it.id == pid }?.title
                            ?: _ui.value.projectTitle
                        _ui.update {
                            it.copy(
                                activeProjectId = pid,
                                projectTitle = summaryTitle,
                                scriptText = "",
                                scenes = emptyList(),
                                voiceoverUri = null,
                                voiceoverName = null,
                                voiceoverDurationMs = null,
                                bgmUri = null,
                                bgmName = null,
                                activeSceneIndex = 0,
                                projectAssets = ProjectAssetsPackStore.loadProjectAssets(ctx, pid)
                            )
                        }
                    }
                }

                val res = ProjectAssetsPackStore.importAssetsZipForProject(ctx, pid, uri)
                val updatedCounts = _ui.value.projectAssetCounts.toMutableMap().apply {
                    put(pid, res.assets.size)
                }
                val curState = _ui.value
                val newTitle = res.bundledTitle?.takeIf { it.isNotBlank() } ?: curState.projectTitle
                val newScript = res.bundledScript?.takeIf { it.isNotBlank() } ?: curState.scriptText

                var autoBound = 0
                var reboundScenes = if (curState.scenes.isNotEmpty()) {
                    curState.scenes.map { sc ->
                        val usedInScene = mutableSetOf<String>()
                        sc.copy(
                            assets = sc.assets.map { req ->
                                if (req.importedUri != null && !req.fromVault) {
                                    usedInScene.add(req.importedUri.toString())
                                    req
                                } else {
                                    val match = ProjectAssetsPackStore.matchProjectAssetForScene(
                                        projectAssets = res.assets,
                                        sceneId = sc.id,
                                        role = req.role,
                                        sceneLine = sc.line,
                                        promptHint = req.promptToUser,
                                        excludeUris = usedInScene
                                    )
                                    if (match != null) usedInScene.add(match.uriString)
                                    if (match != null) {
                                        autoBound++
                                        val wordEnterMs = ProjectAssetsPackStore.computeSpokenWordEnterDelayMs(match, sc)
                                        req.copy(
                                            promptToUser = match.label,
                                            importedUri = Uri.parse(match.uriString),
                                            mediaKind = match.mediaKind,
                                            fromVault = true,
                                            skipped = false,
                                            enterDelayMs = wordEnterMs
                                        )
                                    } else req
                                }
                            }
                        )
                    }
                } else curState.scenes

                if (reboundScenes.isNotEmpty()) {
                    val (withGifs, gifCount) = ProjectAssetsPackStore.attachNarrationGifsAndPropsToScenes(
                        scenes = reboundScenes,
                        projectAssets = res.assets,
                        vaultAssets = curState.vaultAssets
                    )
                    reboundScenes = withGifs
                    autoBound += gifCount
                }
                if (reboundScenes.size >= 2) {
                    val (guardedScenes, _) = VoiceoverAligner.enforceNoRepeatVisuals(reboundScenes, res.assets)
                    reboundScenes = guardedScenes
                }

                val bundledVoUri = res.bundledVoiceoverUri
                val bundledVoDur = bundledVoUri?.let { VoiceoverAligner.readAudioDurationMs(ctx, it) }
                var voiceSynced = false
                if (bundledVoUri != null && reboundScenes.isNotEmpty()) {
                    reboundScenes = VoiceoverAligner.realignExistingScenesToVoiceover(ctx, reboundScenes, bundledVoUri)
                    voiceSynced = true
                }

                val bundledBgmUri = res.bundledBgmUri

                val noteParts = buildList {
                    add("Imported ${res.importedCount} asset(s) from assets.zip (${res.assets.size} total)")
                    if (res.bundledScript != null) add("script.txt")
                    if (bundledVoUri != null) add(if (voiceSynced) "voiceover (auto-synced)" else "voiceover")
                    if (bundledBgmUri != null) add("BGM")
                    if (autoBound > 0) add("auto-bound $autoBound slot(s)")
                }

                _ui.update {
                    it.copy(
                        activeProjectId = pid,
                        projectTitle = newTitle,
                        scriptText = newScript,
                        voiceoverUri = bundledVoUri ?: it.voiceoverUri,
                        voiceoverName = if (bundledVoUri != null) (res.bundledVoiceoverName ?: "ZIP Voiceover") else it.voiceoverName,
                        voiceoverDurationMs = bundledVoDur ?: it.voiceoverDurationMs,
                        bgmUri = bundledBgmUri ?: it.bgmUri,
                        bgmName = if (bundledBgmUri != null) (res.bundledBgmName ?: "ZIP BGM") else it.bgmName,
                        scenes = reboundScenes,
                        projectAssets = res.assets,
                        projectAssetCounts = updatedCounts,
                        isImportingAssetsZip = false,
                        stage = if (it.stage == WorkflowStage.PROJECTS) WorkflowStage.SETUP else it.stage,
                        plannerStatus = "📦 ${noteParts.joinToString(" • ")}!"
                    )
                }
                if (bundledVoUri != null) {
                    refreshWaveform(bundledVoUri)
                }
                if (reboundScenes.isNotEmpty()) {
                    autoSave()
                    refreshLivePreview()
                } else {
                    saveCurrentToProjectShelf()
                }
            } catch (t: Throwable) {
                SmotionLogStore.e("AssetsZip", "Failed to import assets.zip", t)
                _ui.update { it.copy(isImportingAssetsZip = false, errorMessage = "assets.zip import failed: ${t.message}") }
            }
        }
    }

    fun clearActiveProjectAssetsZip() {
        val ctx = getApplication<Application>()
        val pid = _ui.value.activeProjectId
        ProjectAssetsPackStore.clearProjectAssets(ctx, pid)
        val counts = _ui.value.projectAssetCounts.toMutableMap().apply { put(pid, 0) }
        _ui.update {
            it.copy(
                projectAssets = emptyList(),
                projectAssetCounts = counts,
                plannerStatus = "Cleared imported assets.zip media for this project."
            )
        }
    }

    /**
     * v10.48 Rename or re-classify an asset inside the active project's assets.zip pack so AI matches it cleanly.
     */
    fun renameProjectAsset(assetId: String, newLabel: String, newRole: AssetRole) {
        val ctx = getApplication<Application>()
        val pid = _ui.value.activeProjectId
        val updated = ProjectAssetsPackStore.renameProjectAsset(ctx, pid, assetId, newLabel, newRole)
        _ui.update {
            it.copy(
                projectAssets = updated,
                plannerStatus = "Renamed project asset to '$newLabel' (${newRole.label})."
            )
        }
    }

    /**
     * v10.48 1-Tap Re-Match All Scenes from Project assets.zip without losing timeline cuts or voiceover sync.
     */
    fun rematchAllScenesFromProjectZip() {
        val st = _ui.value
        if (st.scenes.isEmpty() || st.projectAssets.isEmpty()) return
        pushUndoSnapshot(st.scenes)
        var matched = 0
        val rebound = st.scenes.map { sc ->
            val usedInScene = mutableSetOf<String>()
            // v16.0.2: Strip stale auto-attached extra hero/prop slots before re-matching so repeated Re-Match stays clean
            var keptPrimaryHero = false
            val baseSlots = sc.assets.filter { req ->
                when {
                    req.role == AssetRole.BACKGROUND -> true
                    !req.fromVault && req.importedUri != null -> true
                    req.role == AssetRole.MAIN_SUBJECT && !keptPrimaryHero -> {
                        keptPrimaryHero = true
                        true
                    }
                    else -> false
                }
            }.ifEmpty { sc.assets.take(2) }
            sc.copy(
                assets = baseSlots.map { req ->
                    val hit = ProjectAssetsPackStore.matchProjectAssetForScene(
                        projectAssets = st.projectAssets,
                        sceneId = sc.id,
                        role = req.role,
                        sceneLine = sc.line,
                        promptHint = req.promptToUser,
                        excludeUris = usedInScene
                    )
                    if (hit != null) {
                        usedInScene.add(hit.uriString)
                        matched++
                        val wordEnterMs = ProjectAssetsPackStore.computeSpokenWordEnterDelayMs(hit, sc)
                        req.copy(
                            promptToUser = hit.label,
                            importedUri = Uri.parse(hit.uriString),
                            mediaKind = hit.mediaKind,
                            fromVault = true,
                            skipped = false,
                            enterDelayMs = wordEnterMs
                        )
                    } else req
                }
            )
        }
        val (reboundWithGifs, gifBound) = ProjectAssetsPackStore.attachNarrationGifsAndPropsToScenes(
            scenes = rebound,
            projectAssets = st.projectAssets,
            vaultAssets = st.vaultAssets
        )
        matched += gifBound
        _ui.update {
            it.copy(
                scenes = reboundWithGifs,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "🔄 Re-matched $matched scene slot(s) (incl. $gifBound GIF/prop overlay(s)) from your project assets!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun loadProjectFromShelf(id: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val raw = MultiProjectStore.loadProjectSnapshot(ctx, id) ?: return@launch
            val packAssets = ProjectAssetsPackStore.loadProjectAssets(ctx, id)
            val fullDto = storage.decodeProjectDto(raw)
            if (fullDto != null) {
                applySavedProjectDto(
                    dto = fullDto,
                    targetProjectId = id,
                    packAssets = packAssets,
                    statusMessage = "Opened '${fullDto.title}' (${fullDto.scenes.size} scenes, ${packAssets.size} ZIP assets)."
                )
            } else {
                val result = EpisodePackImporter.importFromRawJson(ctx, raw)
                _ui.update { it.copy(activeProjectId = id, projectAssets = packAssets) }
                applyImportedPack(ctx, result)
            }
        }
    }

    fun duplicateProjectInShelf(id: String) {
        val ctx = getApplication<Application>()
        val updated = MultiProjectStore.duplicateProject(ctx, id)
        val counts = updated.associate { p -> p.id to ProjectAssetsPackStore.countProjectAssets(ctx, p.id) }
        _ui.update { it.copy(savedProjects = updated, projectAssetCounts = counts, plannerStatus = "Duplicated project and its assets.zip pack in Studio Shelf.") }
    }

    fun deleteProjectFromShelf(id: String) {
        val ctx = getApplication<Application>()
        ProjectAssetsPackStore.clearProjectAssets(ctx, id)
        val updated = MultiProjectStore.deleteProject(ctx, id)
        val counts = updated.associate { p -> p.id to ProjectAssetsPackStore.countProjectAssets(ctx, p.id) }
        _ui.update { st ->
            val deletedActive = st.activeProjectId == id
            if (deletedActive) {
                stopPreviewPlayback()
                undoStack.clear()
                redoStack.clear()
                storage.delete()
                st.copy(
                    activeProjectId = "proj_default",
                    customIntroVideoUri = null,
                    customIntroVideoName = null,
                    customOutroVideoUri = null,
                    customOutroVideoName = null,
                    lastChaptersText = null,
                    lastChaptersOnlyText = null,
                    lastSrtExportPath = null,
                    canUndo = false,
                    canRedo = false,
                    projectTitle = "What, If and Why? Documentary",
                    scriptText = "",
                    scenes = emptyList(),
                    activeSceneIndex = 0,
                    activeAssetSlotIndex = 0,
                    voiceoverUri = null,
                    voiceoverName = null,
                    voiceoverDurationMs = null,
                    bgmUri = null,
                    bgmName = null,
                    waveformBars = emptyList(),
                    previewBitmap = null,
                    projectAssets = emptyList(),
                    savedProjects = updated,
                    projectAssetCounts = counts,
                    stage = WorkflowStage.PROJECTS,
                    plannerStatus = "Deleted active project and its assets.zip pack."
                )
            } else {
                st.copy(
                    savedProjects = updated,
                    projectAssetCounts = counts,
                    plannerStatus = "Deleted project and its assets.zip pack."
                )
            }
        }
    }

    // ---- Interactive Auto-PNG + Torn Paper Cutout Studio ----
    fun toggleAutoConvertImportsToTornPng(enabled: Boolean) {
        _ui.update { it.copy(autoConvertImportsToTornPng = enabled) }
    }


    fun toggleTornPaperVideoGif(enabled: Boolean) {
        _ui.update { it.copy(applyTornPaperToVideoGif = enabled) }
        refreshLivePreview()
    }

    fun updateMediaGrainIntensity(intensity: Float) {
        _ui.update { it.copy(mediaGrainIntensity = intensity.coerceIn(0f, 1f)) }
        refreshLivePreview()
    }

    // --- v9.2 AI Auto-VFX Director, Timeline Reorder/Split/Duplicate, Retention Audit & End-Screen Outro ---

    fun toggleAutoVfxDirector(enabled: Boolean) {
        _ui.update { it.copy(autoVfxDirectorEnabled = enabled) }
        refreshLivePreview()
    }

    fun toggleEndScreenOutro(enabled: Boolean) {
        _ui.update { it.copy(enableEndScreenOutro = enabled) }
        refreshLivePreview()
    }

    fun setSceneParticlePreset(preset: SceneParticlePreset) {
        val idx = _ui.value.activeSceneIndex
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s -> if (i == idx) s.copy(particlePreset = preset) else s }
            st.copy(scenes = updated)
        }
        refreshLivePreview()
    }

    fun setSceneVfxPreset(preset: SceneVfxPreset) {
        val idx = _ui.value.activeSceneIndex
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s -> if (i == idx) s.copy(vfxPreset = preset) else s }
            st.copy(scenes = updated)
        }
        refreshLivePreview()
    }

    fun toggleSceneImpactShake(enabled: Boolean) {
        val idx = _ui.value.activeSceneIndex
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s -> if (i == idx) s.copy(enableImpactShake = enabled) else s }
            st.copy(scenes = updated)
        }
        refreshLivePreview()
    }

    fun runRetentionPacingAudit() {
        val report = AutoVfxDirector.auditRetentionPacing(_ui.value.scenes)
        _ui.update { it.copy(retentionAuditReport = report) }
    }

    // --- v9.3 Research Paper Finder, PDF Importer, World Bank Charts, Scientist Bio & Bibliography ---

    fun selectPaperRepo(repo: ResearchPaperAndScienceClient.PaperRepo) {
        _ui.update { it.copy(selectedPaperRepo = repo) }
    }

    fun searchResearchPapers(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val repo = _ui.value.selectedPaperRepo
        viewModelScope.launch {
            _ui.update { it.copy(isSearchingPapers = true, scienceToolStatus = "Searching ${repo.label}...") }
            val list = ResearchPaperAndScienceClient.searchResearchPapers(clean, repo)
            _ui.update {
                it.copy(
                    isSearchingPapers = false,
                    researchPapers = list,
                    scienceToolStatus = if (list.isEmpty()) "No papers found for \"$clean\"." else "Found ${list.size} peer-reviewed paper(s)!"
                )
            }
        }
    }

    fun applyResearchPaperToActiveScene(paper: ResearchPaperAndScienceClient.ResearchPaperResult) {
        val idx = _ui.value.activeSceneIndex
        val cite = paper.shortCitation()
        val keySentence = paper.abstractSnippet.split(".").firstOrNull()?.trim().orEmpty().ifBlank { paper.title }
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s ->
                if (i == idx) {
                    s.copy(
                        headline = paper.title.take(64),
                        graphicOverlay = VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT,
                        graphicCalloutText = keySentence.take(140),
                        sourceCitation = cite
                    )
                } else s
            }
            st.copy(
                scenes = updated,
                scienceToolStatus = "Applied Paper Highlight + citation to Scene ${idx + 1}!"
            )
        }
        refreshLivePreview()
    }

    fun buildScriptFromResearchPaper(paper: ResearchPaperAndScienceClient.ResearchPaperResult) {
        val draft = ResearchPaperAndScienceClient.buildThreeActScriptFromPaper(paper)
        _ui.update {
            it.copy(
                projectTitle = paper.title.take(48),
                scriptText = draft,
                stage = WorkflowStage.SETUP,
                scienceToolStatus = "Drafted 3-Act WHAT/IF/WHY script from ${paper.sourceRepo} paper — tap Analyze Script!"
            )
        }
    }

    fun fetchWorldBankChartForActiveScene(countryCode: String, preset: ResearchPaperAndScienceClient.WorldBankIndicatorPreset) {
        viewModelScope.launch {
            _ui.update { it.copy(isFetchingScienceData = true, scienceToolStatus = "Fetching World Bank ${preset.label}...") }
            val series = ResearchPaperAndScienceClient.fetchWorldBankSeries(countryCode, preset)
            if (series == null) {
                _ui.update { it.copy(isFetchingScienceData = false, scienceToolStatus = "No World Bank data found for $countryCode.") }
                return@launch
            }
            val idx = _ui.value.activeSceneIndex
            val spec = series.toChartDataSpec()
            _ui.update { st ->
                val updated = st.scenes.mapIndexed { i, s ->
                    if (i == idx) {
                        s.copy(
                            graphicOverlay = VoxGraphicOverlay.DATA_LINE_CHART,
                            graphicCalloutText = series.indicatorLabel,
                            chartDataSpec = spec,
                            sourceCitation = "Source: World Bank Open Data (${series.countryCode}, ${preset.code})"
                        )
                    } else s
                }
                st.copy(
                    scenes = updated,
                    isFetchingScienceData = false,
                    scienceToolStatus = "Loaded ${series.points.size} years of ${series.indicatorLabel}!"
                )
            }
            refreshLivePreview()
        }
    }

    fun fetchScientistDossierForActiveScene(personQuery: String) {
        val clean = personQuery.trim()
        if (clean.isBlank()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isFetchingScienceData = true, scienceToolStatus = "Fetching bio dossier for $clean...") }
            val dossier = ResearchPaperAndScienceClient.fetchWikipediaDossier(clean)
            if (dossier == null) {
                _ui.update { it.copy(isFetchingScienceData = false, scienceToolStatus = "Could not find dossier for \"$clean\".") }
                return@launch
            }
            val idx = _ui.value.activeSceneIndex
            _ui.update { st ->
                val updated = st.scenes.mapIndexed { i, s ->
                    if (i == idx) {
                        s.copy(
                            headline = dossier.name,
                            graphicOverlay = VoxGraphicOverlay.SCIENTIST_BIO_DOSSIER,
                            graphicCalloutText = dossier.credential,
                            sourceCitation = "Wikipedia / Wikimedia Archive: ${dossier.name}"
                        )
                    } else s
                }
                st.copy(
                    scenes = updated,
                    isFetchingScienceData = false,
                    scienceToolStatus = "Loaded Subject Dossier for ${dossier.name}!"
                )
            }
            // If portrait thumbnail exists, download & attach to active slot automatically
            dossier.thumbnailUrl?.let { thumbUrl ->
                val cand = FreeMediaCandidate(
                    id = "wiki_${dossier.name.hashCode()}",
                    title = dossier.name,
                    sourceName = "Wikimedia Archive",
                    licenseLabel = "CC / Public Domain",
                    downloadUrl = thumbUrl
                )
                val localUri = FreeDocumentaryMediaFetcher.downloadToLocalCache(ctx, cand)
                if (localUri != null) {
                    attachMediaToActiveSlot(localUri)
                }
            }
            refreshLivePreview()
        }
    }

    fun loadPdfPaperUri(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val pages = PdfPaperImporter.getPageCount(ctx, uri)
            if (pages <= 0) {
                _ui.update { it.copy(scienceToolStatus = "Could not read PDF file.") }
                return@launch
            }
            _ui.update {
                it.copy(
                    pdfSelectedUri = uri,
                    pdfTotalPages = pages,
                    pdfSelectedPage = 0,
                    scienceToolStatus = "Loaded PDF ($pages pages) — importing Page 1..."
                )
            }
            importSelectedPdfPage(0)
        }
    }

    fun importSelectedPdfPage(pageIndex: Int) {
        val uri = _ui.value.pdfSelectedUri ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(pdfSelectedPage = pageIndex, isFetchingScienceData = true) }
            val renderedUri = PdfPaperImporter.renderPdfPageToCachePng(
                context = ctx,
                pdfUri = uri,
                pageIndex = pageIndex,
                applyTornPaper = _ui.value.autoConvertImportsToTornPng
            )
            _ui.update {
                it.copy(
                    isFetchingScienceData = false,
                    scienceToolStatus = if (renderedUri != null) "Imported PDF Page ${pageIndex + 1} as Torn-Paper Cutout!" else "Failed to render PDF page."
                )
            }
            if (renderedUri != null) {
                attachMediaToActiveSlot(renderedUri)
            }
        }
    }

    fun updateActiveSceneDocExtras(chapterTitle: String, chartDataSpec: String) {
        val idx = _ui.value.activeSceneIndex
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s ->
                if (i == idx) s.copy(chapterTitle = chapterTitle, chartDataSpec = chartDataSpec) else s
            }
            st.copy(scenes = updated)
        }
        refreshLivePreview()
    }

    fun generateResearchBibliography() {
        val bib = ResearchPaperAndScienceClient.formatYouTubeBibliography(_ui.value.scenes)
        _ui.update { it.copy(bibliographyText = bib) }
    }

    // --- v9.4 Mythology, Pantheon Lore & CC0 Ancient Museum Art Studio ---

    fun selectPantheon(pantheon: MythologyArchiveAndLoreLibrary.Pantheon) {
        _ui.update { it.copy(selectedPantheon = pantheon) }
    }

    fun applyMythOverlayPresetToActiveScene(overlay: VoxGraphicOverlay) {
        val entry = MythologyArchiveAndLoreLibrary.entryFor(_ui.value.selectedPantheon)
        val idx = _ui.value.activeSceneIndex
        val callout = when (overlay) {
            VoxGraphicOverlay.MYTH_FAMILY_TREE -> entry.familyTreeSpec
            VoxGraphicOverlay.DEITY_LORE_CODEX -> "Pantheon: ${entry.pantheon.label} | Realm: ${entry.realm} | Relic: ${entry.weaponOrSymbol}"
            VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL -> entry.prophecyQuote
            VoxGraphicOverlay.MYTH_REALMS_MAP -> entry.realmsSpec
            VoxGraphicOverlay.MYTH_ARTIFACT_COMPARE -> entry.relicVsSpec
            VoxGraphicOverlay.ANCIENT_SCRIPT_MORPH -> "${entry.ancientScript} | ${entry.etymology}"
            VoxGraphicOverlay.PARALLEL_MYTH_COMPARE -> entry.parallelCultureSpec
            else -> entry.name
        }
        val sfx = when (entry.pantheon) {
            MythologyArchiveAndLoreLibrary.Pantheon.GREEK -> SceneSfxCue.UNDERWORLD_DRONE
            MythologyArchiveAndLoreLibrary.Pantheon.NORSE -> SceneSfxCue.ANCIENT_WAR_HORN
            MythologyArchiveAndLoreLibrary.Pantheon.HINDU,
            MythologyArchiveAndLoreLibrary.Pantheon.JAPANESE -> SceneSfxCue.TEMPLE_GONG
            else -> SceneSfxCue.THUNDERBOLT_CRACK
        }
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s ->
                if (i == idx) {
                    s.copy(
                        headline = entry.name,
                        graphicOverlay = overlay,
                        graphicCalloutText = callout,
                        sfxCue = sfx,
                        sourceCitation = "${entry.pantheon.label} Mythology Lore Archive"
                    )
                } else s
            }
            st.copy(
                scenes = updated,
                mythToolStatus = "Applied ${overlay.label} (${entry.pantheon.label}) + ${sfx.label} SFX to Scene ${idx + 1}!"
            )
        }
        refreshLivePreview()
    }

    fun loadMythVsScienceScriptTemplate() {
        val entry = MythologyArchiveAndLoreLibrary.entryFor(_ui.value.selectedPantheon)
        _ui.update {
            it.copy(
                projectTitle = "${entry.name} — Myth vs Reality",
                scriptText = entry.mythVsScienceScript,
                stage = WorkflowStage.SETUP,
                mythToolStatus = "Loaded ${entry.pantheon.label} Myth vs. Science 3-Act script — tap Analyze Script!"
            )
        }
    }

    // --- v9.5 Comic Book Page Generator, Guided-View Pan, 10 Comic Visualizers & What-If Templates ---

    fun generateFullComicPageForActiveScene() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        if (st.scenes.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isGeneratingComicPage = true, comicToolStatus = "Drawing HD 4-Panel Comic Page...") }
            val result = ComicPageGenerator.generateComicPagePng(
                context = ctx,
                projectTitle = st.projectTitle,
                scenes = st.scenes,
                activeSceneIndex = idx,
                accentHex = st.theme.accentHex,
                saveToDownloads = true
            )
            if (result == null) {
                _ui.update { it.copy(isGeneratingComicPage = false, comicToolStatus = "Could not generate comic page.") }
                return@launch
            }
            _ui.update { cur ->
                val updated = cur.scenes.mapIndexed { i, s ->
                    if (i == idx) {
                        s.copy(
                            guidedComicPanelPan = true,
                            graphicOverlay = VoxGraphicOverlay.COMIC_GUIDED_PANEL_PAN,
                            sfxCue = SceneSfxCue.COMIC_PAGE_SNAP
                        )
                    } else s
                }
                val dl = result.downloadsNote?.let { " • Saved to $it" }.orEmpty()
                cur.copy(
                    scenes = updated,
                    isGeneratingComicPage = false,
                    comicToolStatus = "Generated 4-Panel Comic Page + enabled Guided-View Pan!$dl"
                )
            }
            attachMediaToActiveSlot(result.cacheUri)
            refreshLivePreview()
        }
    }

    /** v14.7.0 1-Tap Channel Profile Preset Switcher (updates Theme, Captions, Aspect, Guided-View & Styles together). */
    fun applyChannelProfilePreset(preset: com.sarim.smotion.model.ChannelProfilePreset) {
        val isSmoothDigital = ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(preset.theme)
        val isExplainer = ExplainerStyleBackdropRenderer.isExplainerTheme(preset.theme)
        val targetFps = if (preset.isComic || preset.isAe || !preset.stylePreset.posterize12Fps) 0 else 12
        _ui.update { st ->
            val updatedScenes = st.scenes.map { sc ->
                sc.copy(
                    guidedComicPanelPan = preset.isComic,
                    assets = if (isSmoothDigital) {
                        sc.assets.map { a ->
                            if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                        }
                    } else sc.assets,
                    style = sc.style.copy(
                        pureCutoutMode = !preset.isComic && !preset.isAe && !isExplainer,
                        hideAutoProp = preset.isComic || sc.assets.any { it.importedUri != null },
                        stopMotionFps = targetFps,
                        stopMotionPaperCycle = if (isSmoothDigital || preset.isComic || preset.isAe) false else sc.style.stopMotionPaperCycle,
                        paperDioramaPreset = if (preset.isComic || isExplainer) "NONE" else sc.style.paperDioramaPreset,
                        cinematicAeMode = preset.isAe,
                        aeForegroundBokeh = preset.isAe,
                        comicPanelSwitchSfx = preset.isComic,
                        comicAutoQuoteBubble = preset.isComic
                    )
                )
            }
            st.copy(
                theme = preset.theme,
                captionStyle = preset.captionStyle,
                aspectFormat = preset.aspectFormat,
                stylePreset = preset.stylePreset,
                posterize12Fps = preset.stylePreset.posterize12Fps,
                filmGrainVignette = preset.stylePreset.filmGrain,
                enablePaperTearHook = if (preset.isComic || isSmoothDigital) false else st.enablePaperTearHook,
                scenes = updatedScenes,
                comicToolStatus = "Applied ${preset.label} preset to all ${updatedScenes.size} scenes!"
            )
        }
        refreshLivePreview()
        autoSave()
    }

    fun toggleGuidedComicPanelPan(enabled: Boolean) {
        val idx = _ui.value.activeSceneIndex
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s ->
                if (i == idx) s.copy(guidedComicPanelPan = enabled) else s
            }
            st.copy(scenes = updated)
        }
        refreshLivePreview()
    }

    fun applyComicOverlayToActiveScene(overlay: VoxGraphicOverlay) {
        val idx = _ui.value.activeSceneIndex
        val defaultCallout = when (overlay) {
            VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA -> "KRAKOOM!"
            VoxGraphicOverlay.SUPERHERO_POWER_GRID -> "COSMIC TIER"
            VoxGraphicOverlay.COMIC_VS_MOVIE_CARD -> "Comic Canon vs Movie Adaptation"
            VoxGraphicOverlay.HERO_ALIGNMENT_CARD -> "Anti-Hero • Kryptonite / Sonic Weakness"
            VoxGraphicOverlay.COMIC_ARC_TIMELINE -> "Origin #1 > Key Issue > Crisis > Aftermath"
            else -> ""
        }
        val sfx = when (overlay) {
            VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA -> SceneSfxCue.COMIC_PUNCH_IMPACT
            VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP -> SceneSfxCue.ENERGY_POWERUP_CHARGE
            VoxGraphicOverlay.SUPERHERO_POWER_GRID -> SceneSfxCue.LASER_REPULSOR_BLAST
            else -> SceneSfxCue.COMIC_PAGE_SNAP
        }
        _ui.update { st ->
            val updated = st.scenes.mapIndexed { i, s ->
                if (i == idx) {
                    s.copy(
                        graphicOverlay = overlay,
                        graphicCalloutText = if (defaultCallout.isNotBlank()) defaultCallout else s.graphicCalloutText,
                        sfxCue = sfx
                    )
                } else s
            }
            st.copy(
                scenes = updated,
                comicToolStatus = "Applied ${overlay.label} + ${sfx.label} SFX to Scene ${idx + 1}!"
            )
        }
        refreshLivePreview()
    }

    // =========================================================================
    // v9.6 GENERAL CREATOR, EDITING, CINEMA POLISH & RELIABILITY STUDIO
    // =========================================================================

    fun saveAllApiKeys(keys: ApiKeysStore.SavedApiKeys) {
        val ctx = getApplication<Application>()
        ApiKeysStore.save(ctx, keys)
        val loaded = ApiKeysStore.load(ctx)
        _ui.update {
            it.copy(
                savedApiKeys = loaded,
                pexelsApiKey = loaded.pexelsApiKey,
                elevenLabsApiKey = loaded.elevenLabsApiKey,
                elevenLabsVoiceId = loaded.elevenLabsVoiceId,
                generalToolStatus = "Saved ${loaded.configuredCount()} API key(s) permanently to your API Vault!"
            )
        }
    }

    fun exportDiagnosticLogsToDownloads() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = SmotionLogStore.exportToDownloads(ctx)
            _ui.update {
                it.copy(
                    generalToolStatus = if (savedPath != null) "Saved diagnostic logs to $savedPath" else "Could not save logs to Downloads."
                )
            }
        }
    }

    fun clearDiagnosticLogs() {
        SmotionLogStore.clear()
        SmotionLogStore.i("Logs", "Diagnostic log buffer cleared by user.")
    }

    fun setDirectorTab(tab: DirectorStudioTab) {
        _ui.update { it.copy(directorTab = tab) }
    }

    fun undoScenes() {
        val prev = undoStack.removeLastOrNull() ?: return
        val current = _ui.value.scenes
        if (current.isNotEmpty()) {
            if (redoStack.size >= 20) redoStack.removeFirst()
            redoStack.addLast(current)
        }
        val safeIdx = _ui.value.activeSceneIndex.coerceIn(0, (prev.lastIndex).coerceAtLeast(0))
        _ui.update {
            it.copy(
                scenes = prev,
                activeSceneIndex = safeIdx,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Undid last edit (${undoStack.size} left)."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun redoScenes() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = _ui.value.scenes
        if (current.isNotEmpty()) {
            if (undoStack.size >= 20) undoStack.removeFirst()
            undoStack.addLast(current)
        }
        val safeIdx = _ui.value.activeSceneIndex.coerceIn(0, (next.lastIndex).coerceAtLeast(0))
        _ui.update {
            it.copy(
                scenes = next,
                activeSceneIndex = safeIdx,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Redid edit (${redoStack.size} redo left)."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun setColorGrade(grade: CinemaColorGrade) {
        _ui.update { it.copy(colorGrade = grade, generalToolStatus = "Color Grade: ${grade.label}") }
        refreshLivePreview()
    }

    fun setCaptionStyle(style: CaptionStylePreset) {
        _ui.update { it.copy(captionStyle = style, generalToolStatus = "Caption Style: ${style.label}") }
        refreshLivePreview()
    }

    fun setCaptionVerticalPos(pos: Float) {
        _ui.update { it.copy(captionVerticalPos = pos.coerceIn(0f, 1f)) }
        refreshLivePreview()
    }

    fun toggleCollageKit(enabled: Boolean) {
        _ui.update {
            it.copy(
                collageKitEnabled = enabled,
                generalToolStatus = if (enabled) "Paper Collage Studio Look ON (diorama / newsprint poster / title card / ribbon looks + paper backgrounds)" else "Paper Collage Studio Look OFF (classic paper world + photo backgrounds)"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun toggleRetentionMotion(enabled: Boolean) {
        _ui.update {
            it.copy(
                retentionMotionEnabled = enabled,
                generalToolStatus = if (enabled) "Retention Motion ON (punch-ins, hook slam, exit moves, auto map / stat / arrow, key-word captions, beat sync)" else "Retention Motion OFF"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun toggleBoardPaperTear(enabled: Boolean) {
        _ui.update {
            it.copy(
                enableBoardPaperTear = enabled,
                generalToolStatus = if (enabled) "Board Paper-Tear Reveal ON (paper rips to reveal board below)" else "Board Paper-Tear Reveal OFF"
            )
        }
        refreshLivePreview()
    }

    fun toggleSmartPaperFoley(enabled: Boolean) {
        _ui.update {
            it.copy(
                smartPaperFoleyEnabled = enabled,
                generalToolStatus = if (enabled) "Smart Non-Repetitive Paper Foley SFX ON" else "Smart Paper Foley SFX OFF"
            )
        }
        autoSave()
    }

    fun togglePreferAiArtInAutoPilot(enabled: Boolean) {
        getApplication<Application>().getSharedPreferences("smotion_automation_prefs", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("prefer_ai_art_autopilot", enabled).apply()
        _ui.update {
            it.copy(
                preferAiArtInAutoPilot = enabled,
                generalToolStatus = if (enabled) {
                    "Auto-Pilot will now generate cohesive Free Cloudflare AI art for main scenes!"
                } else {
                    "Auto-Pilot switched back to stock archive photos + AI fallback."
                }
            )
        }
    }

    fun toggleFullAutoPilot(enabled: Boolean) {
        _ui.update {
            it.copy(
                fullAutoPilotEnabled = enabled,
                generalToolStatus = if (enabled) {
                    "Full Auto-Pilot ON (Auto Voice + AI + Multi-API Media + Maps)"
                } else {
                    "Full Auto-Pilot OFF (Manual step-by-step control)"
                }
            )
        }
        autoSave()
    }

    fun toggleLetterbox235(enabled: Boolean) {
        _ui.update { it.copy(letterbox235 = enabled, generalToolStatus = if (enabled) "2.35:1 Anamorphic Letterbox ON" else "2.35:1 Letterbox OFF") }
        refreshLivePreview()
    }

    fun setActiveSceneTransition(transition: SceneTransitionType) {
        val idx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(idx) ?: return
        updateSceneAt(idx, scene.copy(transitionType = transition))
        _ui.update { it.copy(generalToolStatus = "Scene ${scene.id} Transition: ${transition.label}") }
        previewActiveSceneTransition()
    }

    /**
     * v10.36 Live 1.5s Animated Transition & Motion Previewer inside the Scene Editor.
     * Plays 18 crisp frames (0..1500ms) at ~13 fps directly into the live preview canvas.
     */
    fun previewActiveSceneTransition() {
        transitionPreviewJob?.cancel()
        transitionPreviewJob = viewModelScope.launch(Dispatchers.Default) {
            val state0 = _ui.value
            val scene0 = state0.scenes.getOrNull(state0.activeSceneIndex) ?: return@launch
            val dur = (scene0.endMs - scene0.startMs).coerceAtLeast(1500L)
            val totalFrames = 18
            for (f in 0..totalFrames) {
                val localMs = (f.toFloat() / totalFrames.toFloat()) * 1500f
                val prog = (localMs / dur.toFloat()).coerceIn(0f, 1f)
                _ui.update { it.copy(previewProgress = prog) }
                renderSingleLivePreviewFrame()
                delay(72L)
            }
            _ui.update { it.copy(previewProgress = 0.55f) }
            renderSingleLivePreviewFrame()
        }
    }

    /**
     * v10.36 1-Tap Episode Style Preset: configures Theme, LUT Color Grade, Caption Style,
     * Paper Foley SFX, and signature Torn-Paper Transitions & Motions across all scenes.
     */
    fun applyEpisodeStylePreset(preset: EpisodeStylePreset) {
        val currentScenes = _ui.value.scenes
        val isStepUpgrade = preset == EpisodeStylePreset.STEP_UPGRADE_SHOWCASE
        val isSmoothDigital = ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(preset.theme) || isStepUpgrade
        val isExplainer = ExplainerStyleBackdropRenderer.isExplainerTheme(preset.theme)
        val fullScriptLower = currentScenes.joinToString(" ") { "${it.headline} ${it.line}" }.lowercase()
        val prefersPetals = listOf("cherry", "blossom", "petal", "sakura", "flower", "valley", "spring").any { it in fullScriptLower }
        val total = currentScenes.size.coerceAtLeast(1)
        val updatedScenes = currentScenes.mapIndexed { idx, s ->
            val tr = if (isStepUpgrade) {
                when {
                    idx == 0 -> SceneTransitionType.DIP_TO_BLACK
                    total >= 2 && idx == total - 1 -> SceneTransitionType.BEFORE_AFTER_SPLIT_COMPARE
                    else -> SceneTransitionType.GLOWING_LASER_WIPE
                }
            } else {
                when {
                    idx == 0 -> if (_ui.value.enablePaperTearHook && preset.paperFoleyEnabled) preset.primaryTransition else SceneTransitionType.DIP_TO_BLACK
                    idx % 2 == 1 -> preset.primaryTransition
                    else -> preset.secondaryTransition
                }
            }
            val stepFrac = (idx + 1).toFloat() / total.toFloat()
            val stepParticles = if (isStepUpgrade) {
                when {
                    stepFrac < 0.35f -> SceneParticlePreset.NONE
                    prefersPetals -> SceneParticlePreset.CHERRY_PETALS
                    else -> SceneParticlePreset.FIREFLIES_GLOW
                }
            } else s.particlePreset
            val stepVfx = if (isStepUpgrade) {
                when {
                    stepFrac < 0.45f -> SceneVfxPreset.NONE
                    stepFrac < 0.80f -> SceneVfxPreset.VOLUMETRIC_GOD_RAYS
                    else -> SceneVfxPreset.CINEMATIC_BLOOM_FINISH
                }
            } else s.vfxPreset
            s.copy(
                transitionType = tr,
                animation = preset.defaultMotion,
                graphicOverlay = if (isStepUpgrade) VoxGraphicOverlay.STEP_PROGRESS_HUD else s.graphicOverlay,
                particlePreset = stepParticles,
                vfxPreset = stepVfx,
                assets = if (isSmoothDigital) {
                    s.assets.map { a ->
                        if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                    }
                } else s.assets,
                style = s.style.copy(
                    cinematicAeMode = false,
                    stopMotionFps = if (preset.paperFoleyEnabled) 12 else 0,
                    stopMotionPaperCycle = if (isSmoothDigital) false else s.style.stopMotionPaperCycle,
                    paperDioramaPreset = if (isExplainer || isStepUpgrade) "NONE" else s.style.paperDioramaPreset
                )
            )
        }
        _ui.update {
            it.copy(
                theme = preset.theme,
                colorGrade = preset.colorGrade,
                captionStyle = preset.captionStyle,
                posterize12Fps = preset.paperFoleyEnabled,
                smartPaperFoleyEnabled = preset.paperFoleyEnabled,
                enablePaperTearHook = if (isSmoothDigital) false else it.enablePaperTearHook,
                scenes = updatedScenes,
                generalToolStatus = if (currentScenes.isEmpty())
                    "Preset saved: ${preset.label} (generate scenes to preview)"
                else "Applied 1-Tap Style Preset: ${preset.label}"
            )
        }
        autoSave()
        if (currentScenes.isNotEmpty()) previewActiveSceneTransition()
    }

    fun setActiveSceneCameraMotion(motion: CameraMotionPreset) {
        val idx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(idx) ?: return
        updateSceneAt(idx, scene.copy(cameraMotion = motion))
        _ui.update { it.copy(generalToolStatus = "Scene ${scene.id} Camera: ${motion.label}") }
    }

    fun applyGlobalPacingMultiplier(multiplier: Float) {
        val m = multiplier.coerceIn(0.65f, 1.45f)
        val current = _ui.value.scenes
        if (current.isEmpty()) return
        pushUndoSnapshot(current)
        val prevMult = _ui.value.pacingMultiplier.coerceAtLeast(0.5f)
        val ratio = m / prevMult
        var cursorMs = 0L
        val rescaled = current.map { sc ->
            val oldDur = (sc.endMs - sc.startMs).coerceAtLeast(900L)
            val newDur = (oldDur * ratio).toLong().coerceAtLeast(900L)
            val newStart = cursorMs
            val newEnd = cursorMs + newDur
            val scaledWords = sc.words.map { w ->
                val relStart = (w.startMs - sc.startMs).coerceAtLeast(0L)
                val relEnd = (w.endMs - sc.startMs).coerceAtLeast(relStart + 60L)
                w.copy(
                    startMs = newStart + (relStart * ratio).toLong(),
                    endMs = (newStart + (relEnd * ratio).toLong()).coerceAtMost(newEnd)
                )
            }
            cursorMs = newEnd
            sc.copy(startMs = newStart, endMs = newEnd, words = scaledWords)
        }
        _ui.update {
            it.copy(
                scenes = rescaled,
                pacingMultiplier = m,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Global pacing set to ${String.format("%.2fx", m)} (${cursorMs / 1000}s total)."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * Fills EVERY unresolved background + main_subject slot of every scene online
     * (Museums/NASA/Pexels/Pixabay/Unsplash/Wikimedia/Openverse). Slots that still have no
     * match stay unresolved, so Stage 2 surfaces them in the "Missing Assets" request card.
     * Prop overlay slots are left to the procedural paper-prop library.
     */
    private suspend fun autoFillScenesWithAllApis(
        ctx: Application,
        scenes: List<SceneBeat>,
        keys: ApiKeysStore.SavedApiKeys,
        autoCutoutForeground: Boolean,
        useAiCutout: Boolean,
        cutoutSensitivity: Int,
        onProgress: (String) -> Unit
    ): Pair<List<SceneBeat>, Int> = coroutineScope {
        val usedUrls = java.util.Collections.synchronizedSet(mutableSetOf<String>())
        val cutoutLock = Mutex()
        val gate = Semaphore(3) // shortcut: fixed 3 parallel scenes, tune if APIs start rate-limiting
        val filled = AtomicInteger(0)
        val done = AtomicInteger(0)

        val results = scenes.map { sc ->
            async {
                gate.withPermit {
                    if ((sc.graphicOverlay == VoxGraphicOverlay.GEO_FLIGHT_PATH || sc.graphicOverlay == VoxGraphicOverlay.WORLD_MAP_ROUTE) &&
                        sc.graphicCalloutText.isNotBlank()
                    ) {
                        runCatching { NominatimGeoResolver.prefetchRouteOnline(sc.graphicCalloutText) }
                            .onFailure { SmotionLogStore.w("AutoFill", "Geo prefetch failed for Scene ${sc.id}: ${it.message}") }
                    }
                    val newAssets = sc.assets.toMutableList()
                    var citation = sc.sourceCitation
                    sc.assets.forEachIndexed { slotIdx, slot ->
                        if (slot.isResolved || slot.role == AssetRole.PROP_OVERLAY) return@forEachIndexed
                        val hit = runCatching {
                            fetchBestAssetForSlot(ctx, sc, slot, slotIdx, keys, usedUrls, autoCutoutForeground, useAiCutout, cutoutSensitivity, cutoutLock)
                        }.onFailure { SmotionLogStore.e("AutoFill", "Scene ${sc.id} ${slot.role.key} auto-fill crashed", it) }.getOrNull()
                        if (hit != null) {
                            newAssets[slotIdx] = slot.copy(importedUri = hit.first, mediaKind = MediaKind.IMAGE, skipped = false)
                            if (citation.isBlank()) citation = "Source: ${hit.second.sourceName.take(48)}"
                            filled.incrementAndGet()
                        } else {
                            SmotionLogStore.w("AutoFill", "Scene ${sc.id} ${slot.role.key}: no online match for \"${slot.promptToUser.take(60)}\" -> needs your pick")
                        }
                    }
                    onProgress("Auto-filling visuals: ${done.incrementAndGet()}/${scenes.size} scenes checked...")
                    sc.copy(assets = newAssets, sourceCitation = citation)
                }
            }
        }.awaitAll()
        results to filled.get()
    }

    private suspend fun fetchBestAssetForSlot(
        ctx: Application,
        sc: SceneBeat,
        slot: AssetRequirement,
        slotIdx: Int,
        keys: ApiKeysStore.SavedApiKeys,
        usedUrls: MutableSet<String>,
        autoCutoutForeground: Boolean,
        useAiCutout: Boolean,
        cutoutSensitivity: Int,
        cutoutLock: Mutex
    ): Pair<Uri, FreeMediaCandidate>? {
        val isMythOverlay = sc.graphicOverlay.key.startsWith("myth_") ||
            sc.graphicOverlay == VoxGraphicOverlay.DEITY_LORE_CODEX ||
            sc.graphicOverlay == VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL ||
            sc.graphicOverlay == VoxGraphicOverlay.ANCIENT_ODYSSEY_MAP ||
            sc.graphicOverlay == VoxGraphicOverlay.ANCIENT_SCRIPT_MORPH || sc.graphicOverlay == VoxGraphicOverlay.PARALLEL_MYTH_COMPARE

        // v10.33 Prefer Free Cloudflare AI Art in Auto-Pilot for unified episode illustration style
        if (slot.role == AssetRole.MAIN_SUBJECT && _ui.value.preferAiArtInAutoPilot) {
            val domainStyle = AiImageGenerator.styleDirectiveForDomain(
                ScriptSemanticDirector.analyzeWholeScript(_ui.value.scriptText).domain
            )
            val aiArt = AiImageGenerator.generateDocumentaryArt(
                context = ctx,
                prompt = slot.promptToUser.ifBlank { sc.headline.ifBlank { sc.line.take(64) } },
                openRouterApiKey = keys.openRouterApiKey,
                geminiApiKey = keys.geminiApiKey,
                cloudflareAccountId = keys.cloudflareAccountId,
                cloudflareApiToken = keys.cloudflareApiToken,
                styleDirective = domainStyle
            )
            if (aiArt != null) {
                SmotionLogStore.i("AutoFill", "Scene ${sc.id} ${slot.role.key} <- AI Preferred (${aiArt.sourceLabel})")
                return aiArt.uri to FreeMediaCandidate(
                    id = "ai_${sc.id}_${slotIdx}",
                    title = slot.promptToUser.ifBlank { sc.headline },
                    sourceName = aiArt.sourceLabel,
                    licenseLabel = "AI Generated",
                    downloadUrl = aiArt.uri.toString()
                )
            }
        }

        // Most specific first (the slot's visual prompt), then the scene headline as a broader retry.
        val queries = listOf(slot.promptToUser, "${sc.headline} ${slot.promptToUser}", lineSearchKeywords(sc.line), sc.headline)
            .map { it.trim().take(72) }.filter { it.isNotBlank() }.distinct()
        var candidates: List<FreeMediaCandidate> = emptyList()
        var usedQuery = ""
        for (q in queries) {
            candidates = searchCandidates(q, isMythOverlay, keys)
            SmotionLogStore.i("AutoFill", "Scene ${sc.id} ${slot.role.key} query=\"${q.take(48)}\" -> ${candidates.size} hit(s)")
            if (candidates.isNotEmpty()) { usedQuery = q; break }
        }
        if (candidates.isEmpty()) {
            // v10.23 Automation Gap Fix: fallback to in-app AI documentary art so auto-fill never leaves empty slots
            val domainStyle = AiImageGenerator.styleDirectiveForDomain(
                ScriptSemanticDirector.analyzeWholeScript(_ui.value.scriptText).domain
            )
            val aiArt = AiImageGenerator.generateDocumentaryArt(
                context = ctx,
                prompt = slot.promptToUser.ifBlank { sc.headline },
                openRouterApiKey = keys.openRouterApiKey,
                geminiApiKey = keys.geminiApiKey,
                cloudflareAccountId = keys.cloudflareAccountId,
                cloudflareApiToken = keys.cloudflareApiToken,
                styleDirective = domainStyle
            )
            if (aiArt != null) {
                SmotionLogStore.i("AutoFill", "Scene ${sc.id} ${slot.role.key} <- ${aiArt.sourceLabel}")
                return aiArt.uri to FreeMediaCandidate(
                    id = "ai_${sc.id}_${slotIdx}",
                    title = slot.promptToUser.ifBlank { sc.headline },
                    sourceName = aiArt.sourceLabel,
                    licenseLabel = "AI Generated",
                    downloadUrl = aiArt.uri.toString()
                )
            }
            return null
        }

        val queryTokens = usedQuery.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
        val ranked = candidates.sortedWith(
            compareBy<FreeMediaCandidate> { it.downloadUrl in usedUrls }
                .thenByDescending { c -> queryTokens.count { c.title.lowercase().contains(it) } }
        )
        for (best in ranked.take(3)) {
            var localUri = FreeDocumentaryMediaFetcher.downloadToLocalCache(ctx, best) ?: continue
            val bmp = withContext(Dispatchers.IO) { MediaLayerDecoder.decodeScaledBitmap(ctx, localUri, 1600) }
            if (bmp == null) {
                SmotionLogStore.w("AutoFill", "Scene ${sc.id}: downloaded ${best.sourceName} file is not a decodable image, trying next")
                continue
            }
            if (autoCutoutForeground && slot.role != AssetRole.BACKGROUND) {
                cutoutLock.withLock {
                    tornCutoutToFile(ctx, bmp, "auto_${sc.id}_${slot.role.key}", slot.removeLightBackground, useAiCutout, cutoutSensitivity, sc.id + slotIdx * 7)
                }?.let { localUri = it }
            }
            bmp.recycle()
            usedUrls.add(best.downloadUrl)
            SmotionLogStore.i("AutoFill", "Scene ${sc.id} ${slot.role.key} <- ${best.sourceName}: ${best.title.take(40)}")
            return localUri to best
        }
        return null
    }

    /** Torn-paper PNG cutout of [bmp] saved to the vault folder; null (logged) if cutout fails. Does not recycle [bmp]. */
    private suspend fun tornCutoutToFile(
        ctx: Application, bmp: Bitmap, label: String, removeLightBg: Boolean, useAi: Boolean, sensitivity: Int, seed: Int
    ): Uri? = withContext(Dispatchers.Default) {
        runCatching {
            val torn = StickerCutoutProcessor.makeAutoPngTornPaperWithAi(
                source = bmp,
                useAiSegmentation = useAi,
                autoRemoveBg = removeLightBg,
                sensitivity = sensitivity,
                addTornPaperEffect = true,
                erasedPoints = emptyList(),
                seed = seed
            )
            val out = StickerCutoutProcessor.saveAutoPngToVaultFile(ctx, torn, label)
            if (torn !== bmp) torn.recycle()
            out
        }.onFailure { SmotionLogStore.w("AutoFill", "Torn-paper cutout failed for $label; using raw photo", it) }
            .getOrNull()
    }

    /** Downloads + cuts out + saves Starter Paper Pack items into the Vault as "Starter • name". Returns installed count. */
    private suspend fun installStarterItems(
        ctx: Application,
        items: List<StarterPaperPack.Item>,
        candidateIndex: Int = 0,
        onProgress: (String) -> Unit
    ): Int {
        val st = _ui.value
        var installed = 0
        items.forEachIndexed { i, item ->
            onProgress("Starter Paper Pack ${i + 1}/${items.size}: ${item.name}...")
            val ok = runCatching {
                val best = FreeDocumentaryMediaFetcher.searchOpenversePublicDomain(item.query).getOrNull(candidateIndex)
                    ?: return@runCatching false
                val raw = FreeDocumentaryMediaFetcher.downloadToLocalCache(ctx, best) ?: return@runCatching false
                val bmp = withContext(Dispatchers.IO) { MediaLayerDecoder.decodeScaledBitmap(ctx, raw, 1600) } ?: return@runCatching false
                val cut = tornCutoutToFile(ctx, bmp, "starter_${item.name}", true, st.autoPngUseAiCutout, st.autoPngSensitivity, item.name.hashCode())
                bmp.recycle()
                AssetVaultStore.saveAssetToVault(
                    context = ctx,
                    label = StarterPaperPack.LABEL_PREFIX + item.name,
                    role = AssetRole.MAIN_SUBJECT,
                    uriString = (cut ?: raw).toString(),
                    mediaKind = MediaKind.IMAGE,
                    promptHint = item.keys.joinToString(" ")
                )
                StarterPaperPack.markInstalled(ctx, item.name)
                SmotionLogStore.i("StarterPack", "Installed \"${item.name}\" <- ${best.sourceName} ${best.licenseLabel}: ${best.title.take(40)}")
                true
            }.onFailure { SmotionLogStore.w("StarterPack", "Install failed for ${item.name}", it) }.getOrDefault(false)
            if (ok) installed++ else SmotionLogStore.w("StarterPack", "No public-domain match for \"${item.name}\"")
        }
        return installed
    }

    private val starterSwapCount = mutableMapOf<String, Int>()

    /** Vault review: replace a bad Starter Pack cutout with the next public-domain search hit. */
    fun swapStarterAsset(asset: VaultAsset) {
        if (_ui.value.isBatchAutoFilling) return
        val ctx = getApplication<Application>()
        val name = asset.label.removePrefix(StarterPaperPack.LABEL_PREFIX)
        val item = StarterPaperPack.ITEMS.firstOrNull { it.name == name } ?: return
        val next = (starterSwapCount[name] ?: 0) + 1
        starterSwapCount[name] = next
        viewModelScope.launch {
            _ui.update { it.copy(isBatchAutoFilling = true, generalToolStatus = "Finding another \"$name\" (option ${next + 1})...") }
            val n = installStarterItems(ctx, listOf(item), candidateIndex = next) { msg -> _ui.update { it.copy(generalToolStatus = msg) } }
            if (n > 0) AssetVaultStore.removeAsset(ctx, asset.id)
            _ui.update {
                it.copy(
                    isBatchAutoFilling = false,
                    vaultAssets = AssetVaultStore.loadVault(ctx),
                    vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                    generalToolStatus = if (n > 0) "Swapped \"$name\" for search option ${next + 1}." else "No more public-domain options for \"$name\" — delete it or add your own from Gallery."
                )
            }
        }
    }

    /** Stage 1 button: install every not-yet-installed Starter Paper Pack item. */
    fun downloadStarterPaperPack() {
        if (_ui.value.isBatchAutoFilling) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val done = StarterPaperPack.installedNames(ctx)
            val todo = StarterPaperPack.ITEMS.filter { it.name !in done }
            _ui.update { it.copy(isBatchAutoFilling = true, generalToolStatus = "Downloading ${todo.size} named paper cutouts (CC0 / Public Domain)...") }
            val n = installStarterItems(ctx, todo) { msg -> _ui.update { it.copy(generalToolStatus = msg) } }
            _ui.update {
                it.copy(
                    isBatchAutoFilling = false,
                    vaultAssets = AssetVaultStore.loadVault(ctx),
                    vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                    generalToolStatus = "Starter Paper Pack: $n/${todo.size} new named cutouts saved to Vault (${StarterPaperPack.installedNames(ctx).size}/${StarterPaperPack.ITEMS.size} total)."
                )
            }
        }
    }

    /** Proper nouns first, then strong long words from the spoken line, e.g. "Earth gravity vanished". */
    private fun lineSearchKeywords(line: String): String {
        val words = line.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }
        val proper = words.drop(1).filter { it.first().isUpperCase() }
        val strong = words.filter { it.length >= 6 && it !in proper }
        return (proper + strong).distinct().take(3).joinToString(" ")
    }

    private suspend fun searchCandidates(
        query: String,
        isMythOverlay: Boolean,
        keys: ApiKeysStore.SavedApiKeys
    ): List<FreeMediaCandidate> {
        if (isMythOverlay) {
            val chicago = MythologyArchiveAndLoreLibrary.searchArtInstituteChicago(query, limit = 3)
            val cleveland = if (chicago.size < 2) MythologyArchiveAndLoreLibrary.searchClevelandMuseum(query, limit = 3) else emptyList()
            val mythHits = (chicago + cleveland).distinctBy { it.downloadUrl }
            if (mythHits.isNotEmpty()) return mythHits
        }
        return FreeDocumentaryMediaFetcher.searchFreeMedia(
            rawQuery = query,
            pexelsApiKey = keys.pexelsApiKey,
            pixabayApiKey = keys.pixabayApiKey,
            unsplashApiKey = keys.unsplashApiKey,
            nasaApiKey = keys.nasaApiKey
        )
    }

    fun batchAutoFillEmptyScenes() {
        val st = _ui.value
        if (st.isBatchAutoFilling || st.scenes.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isBatchAutoFilling = true, generalToolStatus = "Auto-filling empty scenes across all connected APIs...") }
            pushUndoSnapshot(st.scenes)
            val keys = ApiKeysStore.load(ctx)
            val (updated, filledCount) = autoFillScenesWithAllApis(
                ctx = ctx,
                scenes = st.scenes,
                keys = keys,
                autoCutoutForeground = st.autoConvertImportsToTornPng,
                useAiCutout = st.autoPngUseAiCutout,
                cutoutSensitivity = st.autoPngSensitivity,
                onProgress = { msg -> _ui.update { it.copy(generalToolStatus = msg) } }
            )
            _ui.update {
                it.copy(
                    scenes = updated,
                    isBatchAutoFilling = false,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    generalToolStatus = if (filledCount > 0) "Auto-filled $filledCount empty scenes (with citations & cutouts)!" else "All scenes already have visuals (or no archive hits)."
                )
            }
            autoSave()
            refreshLivePreview()
        }
    }

    /**
     * v10.31 Universal 1-Tap AI Illustration Batch Generator:
     * Fills every empty MAIN_SUBJECT slot across the episode using the domain-locked art style bible
     * (Free Cloudflare Workers AI FLUX -> Gemini -> OpenRouter -> Pollinations).
     */
    fun batchGenerateAllMissingAiArt() {
        val st = _ui.value
        if (st.isBatchAutoFilling || st.isGeneratingAiImage || st.scenes.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isBatchAutoFilling = true, isGeneratingAiImage = true, generalToolStatus = "Generating cohesive AI art for empty scenes...") }
            pushUndoSnapshot(st.scenes)
            val keys = ApiKeysStore.load(ctx)
            val domainStyle = AiImageGenerator.styleDirectiveForDomain(
                ScriptSemanticDirector.analyzeWholeScript(st.scriptText).domain
            )
            val targets = st.scenes.filter { sc ->
                sc.assets.any { it.role == AssetRole.MAIN_SUBJECT && it.importedUri == null }
            }
            if (targets.isEmpty()) {
                _ui.update {
                    it.copy(
                        isBatchAutoFilling = false,
                        isGeneratingAiImage = false,
                        generalToolStatus = "All scenes already have main illustrations!"
                    )
                }
                return@launch
            }
            var updatedScenes = st.scenes
            var generatedCount = 0
            targets.forEachIndexed { idx, sc ->
                val slot = sc.assets.firstOrNull { it.role == AssetRole.MAIN_SUBJECT && it.importedUri == null } ?: return@forEachIndexed
                _ui.update { it.copy(generalToolStatus = "AI Illustrating scene ${idx + 1}/${targets.size}: ${sc.headline.take(28)}...") }
                val res = AiImageGenerator.generateDocumentaryArt(
                    context = ctx,
                    prompt = slot.promptToUser.ifBlank { sc.headline.ifBlank { sc.line.take(64) } },
                    openRouterApiKey = keys.openRouterApiKey,
                    geminiApiKey = keys.geminiApiKey,
                    cloudflareAccountId = keys.cloudflareAccountId,
                    cloudflareApiToken = keys.cloudflareApiToken,
                    styleDirective = domainStyle
                )
                if (res != null) {
                    generatedCount++
                    updatedScenes = updatedScenes.map { s ->
                        if (s.id != sc.id) s else s.copy(
                            sourceCitation = s.sourceCitation.ifBlank { "Art: ${res.sourceLabel}" },
                            assets = s.assets.map { a ->
                                if (a.assetId == slot.assetId) a.copy(
                                    importedUri = res.uri,
                                    mediaKind = com.sarim.smotion.model.MediaKind.IMAGE
                                ) else a
                            }
                        )
                    }
                    _ui.update { it.copy(scenes = updatedScenes) }
                }
            }
            _ui.update {
                it.copy(
                    scenes = updatedScenes,
                    isBatchAutoFilling = false,
                    isGeneratingAiImage = false,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    generalToolStatus = if (generatedCount > 0) "Generated cohesive AI art for $generatedCount/${targets.size} scenes!" else "AI art generation failed — check Cloudflare key or internet."
                )
            }
            autoSave()
            refreshLivePreview()
        }
    }

    fun setExportProfile(profile: ExportQualityProfile) {
        _ui.update { it.copy(exportProfile = profile, generalToolStatus = "Export Profile: ${profile.label}") }
    }

    fun setAudioMixGains(voice: Float, bgm: Float, sfx: Float) {
        _ui.update {
            it.copy(
                voiceGain = voice.coerceIn(0f, 2f),
                bgmGain = bgm.coerceIn(0f, 2f),
                sfxGain = sfx.coerceIn(0f, 2f)
            )
        }
    }

    fun saveBrandKitDefaults() {
        val st = _ui.value
        val ctx = getApplication<Application>()
        BrandKitAndBackupStore.saveBrandKit(
            ctx,
            BrandKitAndBackupStore.SavedBrandKit(
                channelWatermark = st.channelWatermark,
                themeName = st.theme.name,
                colorGradeName = st.colorGrade.name,
                captionStyleName = st.captionStyle.name,
                voiceGain = st.voiceGain,
                bgmGain = st.bgmGain,
                sfxGain = st.sfxGain,
                exportProfileName = st.exportProfile.name,
                letterbox235 = st.letterbox235,
                globalCaptionsEnabled = st.globalCaptionsEnabled,
                hideSourceCitationsByDefault = st.hideSourceCitationsByDefault,
                enableAutoSfx = st.enableAutoSfx,
                posterize12Fps = st.posterize12Fps,
                filmGrainVignette = st.filmGrainVignette,
                showRetentionBar = st.showRetentionBar,
                showSubscribeStamp = st.showSubscribeStamp,
                enablePaperTearHook = st.enablePaperTearHook,
                customIntroVideoUri = st.customIntroVideoUri?.toString(),
                customOutroVideoUri = st.customOutroVideoUri?.toString()
            )
        )
        _ui.update {
            it.copy(
                generalToolStatus = "🔒 Channel Preset locked! Captions, SFX, visuals & intro/outro auto-load on every launch.",
                plannerStatus = "🔒 Channel Preset saved!"
            )
        }
    }

    fun importProjectBackupUri(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val restored = BrandKitAndBackupStore.importProjectJsonBackup(ctx, uri)
            if (restored == null) {
                _ui.update { it.copy(generalToolStatus = "Could not import .smotion.json backup.") }
                return@launch
            }
            _ui.update {
                it.copy(
                    projectTitle = restored.title,
                    scriptText = restored.scenes.joinToString("\n\n") { sc -> sc.line },
                    scenes = restored.scenes,
                    activeSceneIndex = 0,
                    activeAssetSlotIndex = 0,
                    stage = WorkflowStage.SCENE_DIRECTOR,
                    generalToolStatus = "Restored '${restored.title}' (${restored.scenes.size} scenes) from backup!"
                )
            }
            autoSave()
            refreshLivePreview()
        }
    }

    fun exportProjectBackupJson() {
        val st = _ui.value
        if (st.scenes.isEmpty()) {
            _ui.update { it.copy(generalToolStatus = "Build scenes first before exporting a .smotion.json backup.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = BrandKitAndBackupStore.exportProjectJsonBackup(ctx, st.projectTitle, st.scenes)
            _ui.update {
                it.copy(
                    generalToolStatus = if (savedPath != null) "Saved project backup: $savedPath" else "Failed to write .smotion.json backup."
                )
            }
        }
    }

    fun loadComicScriptTemplate(template: ComicAndMangaOverlaysRenderer.ComicScriptTemplate) {
        _ui.update {
            it.copy(
                projectTitle = template.title,
                scriptText = template.script,
                stage = WorkflowStage.SETUP,
                comicToolStatus = "Loaded \"${template.label}\" 3-Act script — tap Analyze Script!"
            )
        }
    }

    fun searchMuseumMythArtForActiveScene(customQuery: String) {
        val entry = MythologyArchiveAndLoreLibrary.entryFor(_ui.value.selectedPantheon)
        val q = customQuery.trim().ifBlank { entry.name }
        viewModelScope.launch {
            _ui.update { it.copy(isSearchingFreeMedia = true, mythToolStatus = "Searching CC0 Museums (Chicago + Cleveland + Met) for \"$q\"...") }
            val chicago = MythologyArchiveAndLoreLibrary.searchArtInstituteChicago(q)
            val cleveland = MythologyArchiveAndLoreLibrary.searchClevelandMuseum(q)
            val combined = (chicago + cleveland).distinctBy { it.downloadUrl }
            _ui.update {
                it.copy(
                    isSearchingFreeMedia = false,
                    freeMediaResults = combined.ifEmpty { it.freeMediaResults },
                    mythToolStatus = if (combined.isEmpty()) "No CC0 museum art found for \"$q\"." else "Found ${combined.size} CC0 museum artworks (Chicago & Cleveland) — pick one in Online Media above!"
                )
            }
        }
    }

    private fun reindexTimeline(rawScenes: List<SceneBeat>): List<SceneBeat> {
        var cursor = 0L
        return rawScenes.mapIndexed { i, s ->
            val dur = (s.endMs - s.startMs).coerceAtLeast(500L)
            val start = cursor
            val end = cursor + dur
            cursor = end
            val newId = i + 1
            val deltaMs = start - s.startMs
            val shiftedWords = if (deltaMs != 0L && s.words.isNotEmpty()) {
                s.words.map { w ->
                    val ws = (w.startMs + deltaMs).coerceIn(start, end)
                    val we = (w.endMs + deltaMs).coerceIn(ws, end)
                    w.copy(startMs = ws, endMs = we)
                }
            } else s.words
            s.copy(
                id = newId,
                startMs = start,
                endMs = end,
                words = shiftedWords,
                assets = s.assets.mapIndexed { aIdx, a ->
                    a.copy(assetId = "s${newId}_a${aIdx + 1}", sceneId = newId)
                }
            )
        }
    }

    fun setEditorialIntroStyle(style: EditorialIntroStyle) {
        _ui.update { it.copy(selectedIntroStyle = style) }
        val st = _ui.value
        if (st.scenes.any { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }) {
            generateOrUpdateAssetMontageIntro(style = style, durationSec = st.introDurationSec, afterSceneIndex = st.introAfterSceneIndex)
        }
    }

    fun setEditorialIntroDuration(durationSec: Float) {
        val clamped = durationSec.coerceIn(5.0f, 45.0f)
        _ui.update { it.copy(introDurationSec = clamped) }
        val st = _ui.value
        if (st.scenes.any { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }) {
            generateOrUpdateAssetMontageIntro(style = st.selectedIntroStyle, durationSec = clamped, afterSceneIndex = st.introAfterSceneIndex)
        }
    }

    fun moveEditorialIntroPosition(afterSceneIndex: Int) {
        val st = _ui.value
        val nonIntroCount = st.scenes.count { it.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
        val clamped = afterSceneIndex.coerceIn(0, nonIntroCount)
        _ui.update { it.copy(introAfterSceneIndex = clamped) }
        if (st.scenes.any { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }) {
            generateOrUpdateAssetMontageIntro(
                style = st.selectedIntroStyle,
                durationSec = st.introDurationSec,
                afterSceneIndex = clamped
            )
        } else {
            val posLabel = if (clamped == 0) "Before Scene 1 (Start)" else "After Scene $clamped"
            _ui.update { it.copy(generalToolStatus = "Intro placement set: $posLabel. Tap Add Intro to insert it there.") }
        }
    }

    @Volatile
    private var cachedIntroEnvelope: FloatArray? = null
    @Volatile
    private var cachedIntroEnvelopeKey: String? = null

    fun setCustomIntroMusic(uri: Uri?) {
        val ctx = getApplication<Application>()
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val label = uri?.lastPathSegment?.substringAfterLast('/')?.take(28)
        cachedIntroEnvelope = null
        cachedIntroEnvelopeKey = null
        _ui.update {
            it.copy(
                customIntroMusicUri = uri,
                customIntroMusicLabel = label,
                generalToolStatus = if (uri != null) "Custom intro song set: ${label ?: "audio"}. Syncing beat energy..." else "Reset to built-in 30s 120 BPM intro song."
            )
        }
        preloadIntroAudioEnvelope()
    }

    private fun preloadIntroAudioEnvelope() {
        val ctx = getApplication<Application>()
        val targetUri = _ui.value.customIntroMusicUri
            ?: com.sarim.smotion.audio.AudioMixerTranscoder.ensureBundledKhuaIntroUri(ctx)
            ?: return
        val key = targetUri.toString()
        if (cachedIntroEnvelopeKey == key && cachedIntroEnvelope != null) return
        viewModelScope.launch(Dispatchers.IO) {
            val env = com.sarim.smotion.audio.AudioMixerTranscoder.extractRmsEnergyEnvelope(ctx, targetUri, 45_000L)
            if (env.isNotEmpty()) {
                cachedIntroEnvelope = env
                cachedIntroEnvelopeKey = key
            }
        }
    }

    /**
     * v11.4.0: Builds or refreshes a full-bleed Khua-style Editorial Asset Montage Intro
     * at Scene 0 using all unique imported visual assets from the current video's scenes.
     */
    fun generateOrUpdateAssetMontageIntro(
        style: EditorialIntroStyle = _ui.value.selectedIntroStyle,
        durationSec: Float = _ui.value.introDurationSec,
        afterSceneIndex: Int = _ui.value.introAfterSceneIndex
    ) {
        val st = _ui.value
        if (st.scenes.isEmpty()) {
            _ui.update { it.copy(generalToolStatus = "Create or generate scenes first, then add an Asset Montage Intro.") }
            return
        }
        val clampedSec = durationSec.coerceIn(5.0f, 45.0f)
        val introDurationMs = (clampedSec * 1000f).toLong()
        val nonIntroScenes = st.scenes.filter { it.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
        val harvestedAssets = EditorialMontageIntroRenderer.harvestUniqueVideoAssets(nonIntroScenes, maxAssets = 10)

        val videoTitle = st.projectTitle.trim()
            .ifBlank { nonIntroScenes.firstOrNull()?.headline?.trim().orEmpty() }
            .ifBlank { st.channelWatermark.trim() }
            .ifBlank { "SMOTION" }
            .take(120)

        val subtitle = st.channelWatermark.trim().ifBlank { "SMOTION STUDIO" }

        val introScene = SceneBeat(
            id = 1,
            line = "",
            headline = videoTitle,
            surroundings = "Editorial Asset Montage Intro (${style.label})",
            techniqueNote = "Auto-harvested ${harvestedAssets.size} video assets into ${style.label} montage intro.",
            animation = MotionPreset.KEN_BURNS,
            graphicOverlay = VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO,
            graphicCalloutText = subtitle,
            sourceCitation = "",
            sfxCue = SceneSfxCue.WHOOSH_FAST,
            boardSurface = BoardSurface.NONE,
            boardLines = emptyList(),
            scienceDiagram = ScienceDiagramType.NONE,
            storyAct = StoryAct.NONE,
            showActBumper = false,
            startMs = 0L,
            endMs = introDurationMs,
            words = emptyList(),
            assets = harvestedAssets,
            approved = true,
            enableParallax3D = false,
            enableImpactShake = false,
            chapterTitle = style.key,
            transitionType = SceneTransitionType.CROSSFADE,
            cameraMotion = CameraMotionPreset.STATIC_LOCK
        )

        val insertAt = afterSceneIndex.coerceIn(0, nonIntroScenes.size)
        val combined = nonIntroScenes.toMutableList().apply { add(insertAt, introScene) }
        val reindexed = reindexTimeline(combined)
        val posLabel = if (insertAt == 0) "at start" else "after Scene $insertAt"
        val statusMsg = if (harvestedAssets.isNotEmpty()) {
            "${style.label} intro placed $posLabel (${String.format(java.util.Locale.US, "%.1fs", clampedSec)}) using ${harvestedAssets.size} real assets."
        } else {
            "${style.label} intro placed $posLabel (${String.format(java.util.Locale.US, "%.1fs", clampedSec)}) — import/fetch scene photos & tap Sync Assets."
        }
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = insertAt,
                activeAssetSlotIndex = 0,
                selectedIntroStyle = style,
                introDurationSec = clampedSec,
                introAfterSceneIndex = insertAt,
                generalToolStatus = statusMsg
            )
        }
        preloadIntroAudioEnvelope()
        refreshLivePreview()
    }

    fun removeAssetMontageIntro() {
        val st = _ui.value
        val remaining = st.scenes.filter { it.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
        if (remaining.size == st.scenes.size || remaining.isEmpty()) return
        val reindexed = reindexTimeline(remaining)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = 0,
                activeAssetSlotIndex = 0,
                generalToolStatus = "Removed Asset Montage Intro."
            )
        }
        refreshLivePreview()
    }

    fun moveActiveSceneUp() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        if (idx <= 0 || idx >= st.scenes.size) return
        val mutable = st.scenes.toMutableList()
        val moved = mutable.removeAt(idx)
        mutable.add(idx - 1, moved)
        val reindexed = reindexTimeline(mutable)
        _ui.update { it.copy(scenes = reindexed, activeSceneIndex = idx - 1, activeAssetSlotIndex = 0) }
        refreshLivePreview()
    }

    fun moveActiveSceneDown() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        if (idx < 0 || idx >= st.scenes.size - 1) return
        val mutable = st.scenes.toMutableList()
        val moved = mutable.removeAt(idx)
        mutable.add(idx + 1, moved)
        val reindexed = reindexTimeline(mutable)
        _ui.update { it.copy(scenes = reindexed, activeSceneIndex = idx + 1, activeAssetSlotIndex = 0) }
        refreshLivePreview()
    }

    fun splitActiveScene() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        val dur = (scene.endMs - scene.startMs).coerceAtLeast(2400L)
        val halfDur = (dur / 2L).coerceAtLeast(1200L)
        val words = scene.line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val midWord = (words.size / 2).coerceAtLeast(1)
        val firstLine = if (words.size >= 2) words.take(midWord).joinToString(" ") else scene.line
        val secondLine = if (words.size >= 2) words.drop(midWord).joinToString(" ") else scene.line

        val capMid = (scene.words.size / 2).coerceAtLeast(1)
        val firstCaps = if (scene.words.size >= 2) scene.words.take(capMid) else scene.words
        val secondCaps = if (scene.words.size >= 2) scene.words.drop(capMid) else emptyList()

        val firstHalf = scene.copy(
            line = firstLine,
            endMs = scene.startMs + halfDur,
            words = firstCaps,
            approved = false
        )
        val secondHalf = scene.copy(
            headline = "${scene.headline} (Part 2)",
            line = secondLine,
            startMs = scene.startMs + halfDur,
            endMs = scene.startMs + halfDur * 2L,
            words = secondCaps,
            approved = false
        )
        val mutable = st.scenes.toMutableList()
        mutable[idx] = firstHalf
        mutable.add(idx + 1, secondHalf)
        val reindexed = reindexTimeline(mutable)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = idx,
                activeAssetSlotIndex = 0,
                plannerStatus = "Split Scene ${idx + 1} into two faster beats!"
            )
        }
        refreshLivePreview()
    }

    fun duplicateActiveScene() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        val copy = scene.copy(headline = "${scene.headline} (Copy)", approved = false)
        val mutable = st.scenes.toMutableList()
        mutable.add(idx + 1, copy)
        val reindexed = reindexTimeline(mutable)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = idx + 1,
                activeAssetSlotIndex = 0,
                plannerStatus = "Duplicated Scene ${idx + 1}!"
            )
        }
        refreshLivePreview()
    }

    private fun reindexIdsOnly(rawScenes: List<SceneBeat>): List<SceneBeat> {
        return rawScenes.mapIndexed { i, s ->
            val newId = i + 1
            s.copy(
                id = newId,
                assets = s.assets.mapIndexed { aIdx, a ->
                    a.copy(assetId = "s${newId}_a${aIdx + 1}", sceneId = newId)
                }
            )
        }
    }

    /**
     * v10.41 NLE Cut: Splits the active scene at the exact current playhead position
     * without shifting any surrounding scene's audio timestamps.
     */
    fun splitActiveSceneAtPlayhead() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        val totalDur = (scene.endMs - scene.startMs).coerceAtLeast(500L)
        if (totalDur < 1000L) {
            _ui.update { it.copy(plannerStatus = "Scene ${scene.id} is too short (< 1.0s) to split.") }
            return
        }
        pushUndoSnapshot(st.scenes)
        val rawSplitMs = scene.startMs + (totalDur * st.previewProgress.coerceIn(0.05f, 0.95f)).toLong()
        val splitMs = rawSplitMs.coerceIn(scene.startMs + 500L, scene.endMs - 500L)
        val ratio = ((splitMs - scene.startMs).toFloat() / totalDur.toFloat()).coerceIn(0.1f, 0.9f)

        val textWords = scene.line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val splitWordIdx = (textWords.size * ratio).toInt().coerceIn(1, (textWords.size - 1).coerceAtLeast(1))
        val firstLine = if (textWords.size >= 2) textWords.take(splitWordIdx).joinToString(" ") else scene.line
        val secondLine = if (textWords.size >= 2) textWords.drop(splitWordIdx).joinToString(" ") else scene.line

        val firstWords = if (scene.words.isNotEmpty()) {
            scene.words.filter { it.endMs <= splitMs }.ifEmpty {
                VoiceoverAligner.buildWordTimings(firstLine, scene.startMs, splitMs)
            }
        } else {
            VoiceoverAligner.buildWordTimings(firstLine, scene.startMs, splitMs)
        }
        val secondWords = if (scene.words.isNotEmpty()) {
            scene.words.filter { it.startMs >= splitMs }.ifEmpty {
                VoiceoverAligner.buildWordTimings(secondLine, splitMs, scene.endMs)
            }
        } else {
            VoiceoverAligner.buildWordTimings(secondLine, splitMs, scene.endMs)
        }

        val firstHalf = scene.copy(
            line = firstLine,
            endMs = splitMs,
            words = firstWords,
            approved = false
        )
        val secondHalf = scene.copy(
            headline = "${scene.headline} (Part 2)",
            line = secondLine,
            startMs = splitMs,
            endMs = scene.endMs,
            words = secondWords,
            approved = false
        )
        val mutable = st.scenes.toMutableList()
        mutable[idx] = firstHalf
        mutable.add(idx + 1, secondHalf)
        val reindexed = reindexIdsOnly(mutable)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = idx + 1,
                activeAssetSlotIndex = 0,
                previewProgress = 0.05f,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Cut Scene ${idx + 1} at ${String.format("%.2f", splitMs / 1000.0)}s — audio locked!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.41 NLE Insert: Creates a brand-new blank scene before or after the active scene.
     * In Audio-Sync Lock mode (rippleFollowing = false), carves time from the active scene so all
     * other scenes keep their exact audio alignment. In Ripple mode, inserts 3.5s and shifts later scenes.
     */
    fun insertNewSceneRelative(insertAfter: Boolean, rippleFollowing: Boolean) {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        pushUndoSnapshot(st.scenes)

        val currentDur = (scene.endMs - scene.startMs).coerceAtLeast(500L)
        val insertIndex = if (insertAfter) idx + 1 else idx
        val mutable = st.scenes.toMutableList()

        val newStartMs: Long
        val newEndMs: Long
        val statusMsg: String

        if (!rippleFollowing && currentDur >= 1600L) {
            val carveDur = (currentDur / 2L).coerceIn(800L, 3000L)
            if (insertAfter) {
                val splitPoint = scene.endMs - carveDur
                mutable[idx] = scene.copy(
                    endMs = splitPoint,
                    words = VoiceoverAligner.buildWordTimings(scene.line, scene.startMs, splitPoint)
                )
                newStartMs = splitPoint
                newEndMs = scene.endMs
            } else {
                val splitPoint = scene.startMs + carveDur
                mutable[idx] = scene.copy(
                    startMs = splitPoint,
                    words = VoiceoverAligner.buildWordTimings(scene.line, splitPoint, scene.endMs)
                )
                newStartMs = scene.startMs
                newEndMs = splitPoint
            }
            statusMsg = "Inserted new scene (${String.format("%.1f", (newEndMs - newStartMs) / 1000.0)}s) with Audio-Sync locked!"
        } else {
            val insertDur = 3500L
            newStartMs = if (insertAfter) scene.endMs else scene.startMs
            newEndMs = newStartMs + insertDur
            for (j in insertIndex until mutable.size) {
                val sc = mutable[j]
                mutable[j] = sc.copy(
                    startMs = sc.startMs + insertDur,
                    endMs = sc.endMs + insertDur,
                    words = sc.words.map { w -> w.copy(startMs = w.startMs + insertDur, endMs = w.endMs + insertDur) }
                )
            }
            statusMsg = "Inserted 3.5s scene ${if (insertAfter) "after" else "before"} Scene ${idx + 1} (rippled timeline)."
        }

        val freshScene = SceneBeat(
            id = insertIndex + 1,
            line = "",
            headline = "NEW SCENE",
            surroundings = scene.surroundings,
            animation = scene.animation,
            startMs = newStartMs,
            endMs = newEndMs,
            words = emptyList(),
            assets = listOf(
                AssetRequirement(
                    assetId = "new_bg_${System.currentTimeMillis()}",
                    sceneId = insertIndex + 1,
                    role = AssetRole.BACKGROUND,
                    promptToUser = "documentary torn paper texture backdrop"
                ),
                AssetRequirement(
                    assetId = "new_sub_${System.currentTimeMillis()}",
                    sceneId = insertIndex + 1,
                    role = AssetRole.MAIN_SUBJECT,
                    promptToUser = "main subject cutout"
                )
            ),
            style = scene.style,
            transitionType = SceneTransitionType.PAPER_WIPE
        )
        mutable.add(insertIndex, freshScene)
        val reindexed = reindexIdsOnly(mutable)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = insertIndex,
                activeAssetSlotIndex = 1,
                previewProgress = 0.2f,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = statusMsg
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.41 NLE Delete: Removes the active scene.
     * In Audio-Sync Lock mode, absorbs its audio range into the neighboring scene so later scenes never drift.
     * In Ripple mode, closes the gap by shifting later scenes earlier.
     */
    fun deleteActiveScene(rippleFollowing: Boolean) {
        val st = _ui.value
        val idx = st.activeSceneIndex
        if (st.scenes.size <= 1 || idx !in st.scenes.indices) {
            _ui.update { it.copy(plannerStatus = "At least 1 scene is required in the project.") }
            return
        }
        pushUndoSnapshot(st.scenes)
        val removed = st.scenes[idx]
        val removedDur = (removed.endMs - removed.startMs).coerceAtLeast(0L)
        val mutable = st.scenes.toMutableList()
        mutable.removeAt(idx)

        if (rippleFollowing) {
            for (j in idx until mutable.size) {
                val sc = mutable[j]
                val ns = (sc.startMs - removedDur).coerceAtLeast(0L)
                val ne = (sc.endMs - removedDur).coerceAtLeast(ns + 500L)
                mutable[j] = sc.copy(
                    startMs = ns,
                    endMs = ne,
                    words = sc.words.map { w ->
                        w.copy(
                            startMs = (w.startMs - removedDur).coerceAtLeast(ns),
                            endMs = (w.endMs - removedDur).coerceAtLeast(ns)
                        )
                    }
                )
            }
        } else {
            if (idx > 0) {
                val prev = mutable[idx - 1]
                mutable[idx - 1] = prev.copy(
                    endMs = removed.endMs,
                    words = VoiceoverAligner.buildWordTimings(prev.line, prev.startMs, removed.endMs)
                )
            } else if (mutable.isNotEmpty()) {
                val next = mutable[0]
                mutable[0] = next.copy(
                    startMs = removed.startMs,
                    words = VoiceoverAligner.buildWordTimings(next.line, removed.startMs, next.endMs)
                )
            }
        }
        val reindexed = reindexIdsOnly(mutable)
        val nextActive = idx.coerceAtMost(reindexed.lastIndex)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = nextActive,
                activeAssetSlotIndex = 0,
                previewProgress = 0.2f,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Deleted Scene ${idx + 1} (${if (rippleFollowing) "rippled gap closed" else "audio sync preserved"})."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.41 NLE Merge: Merges the active scene with the next scene cleanly with zero audio drift.
     */
    fun mergeActiveSceneWithNext() {
        val st = _ui.value
        val idx = st.activeSceneIndex
        if (idx < 0 || idx + 1 >= st.scenes.size) {
            _ui.update { it.copy(plannerStatus = "No next scene to merge with.") }
            return
        }
        pushUndoSnapshot(st.scenes)
        val first = st.scenes[idx]
        val second = st.scenes[idx + 1]
        val combinedLine = listOf(first.line.trim(), second.line.trim()).filter { it.isNotBlank() }.joinToString(" ")
        val combinedWords = (first.words + second.words).ifEmpty {
            VoiceoverAligner.buildWordTimings(combinedLine, first.startMs, second.endMs)
        }
        val merged = first.copy(
            line = combinedLine,
            endMs = second.endMs,
            words = combinedWords,
            approved = false
        )
        val mutable = st.scenes.toMutableList()
        mutable[idx] = merged
        mutable.removeAt(idx + 1)
        val reindexed = reindexIdsOnly(mutable)
        _ui.update {
            it.copy(
                scenes = reindexed,
                activeSceneIndex = idx,
                activeAssetSlotIndex = 0,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Merged Scene ${idx + 1} + Scene ${idx + 2} (${String.format("%.1f", (merged.endMs - merged.startMs) / 1000.0)}s)."
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.41 NLE Audio-Sync & Ripple Trim:
     * Adjusts the active scene's startMs and/or endMs with 0.5s min / 120s max precision.
     * - When rippleFollowing = false (Audio-Sync Roll): rolls the shared cut with the adjacent scene so
     *   there are never gaps/overlaps and every other scene remains locked to the master voiceover.
     * - When rippleFollowing = true (Ripple Edit): expands/shrinks this scene and shifts all following scenes.
     */
    /**
     * v11.2 Toggle Jetpack Media3 Hardware-Accelerated GPU Export Pipeline.
     */
    fun toggleMedia3GpuPipeline(enabled: Boolean) {
        _ui.update {
            it.copy(
                useMedia3GpuPipeline = enabled,
                generalToolStatus = if (enabled) {
                    "⚡ Media3 GPU Turbo Export ON (hardware H.264/AAC + GPU contrast polish)"
                } else {
                    "Media3 GPU Turbo Export OFF (direct MediaMuxer export)"
                }
            )
        }
        autoSave()
    }

    /**
     * v11.2 CapCut-Style Visual Timeline Cut-Handle Drag:
     * Moves the cut boundary between scenes[boundaryIndex] and scenes[boundaryIndex + 1]
     * in real time while clamping both scenes to >= 600ms and refreshing word timings.
     */
    fun dragSceneBoundary(boundaryIndex: Int, deltaMs: Long) {
        val st = _ui.value
        if (boundaryIndex < 0 || boundaryIndex >= st.scenes.lastIndex || deltaMs == 0L) return
        val now = System.currentTimeMillis()
        if (now - lastContinuousUndoMs > 900L) {
            pushUndoSnapshot(st.scenes)
            lastContinuousUndoMs = now
        }
        val mutable = st.scenes.toMutableList()
        val left = mutable[boundaryIndex]
        val right = mutable[boundaryIndex + 1]
        val minBoundary = left.startMs + 600L
        val maxBoundary = (right.endMs - 600L).coerceAtLeast(minBoundary)
        val newBoundary = (left.endMs + deltaMs).coerceIn(minBoundary, maxBoundary)
        if (newBoundary == left.endMs) return

        mutable[boundaryIndex] = left.copy(
            endMs = newBoundary,
            words = VoiceoverAligner.buildWordTimings(left.line, left.startMs, newBoundary)
        )
        mutable[boundaryIndex + 1] = right.copy(
            startMs = newBoundary,
            words = VoiceoverAligner.buildWordTimings(right.line, newBoundary, right.endMs)
        )
        _ui.update {
            it.copy(
                scenes = mutable,
                generalToolStatus = "🎞️ Trimmed cut S${left.id}┃S${right.id} -> ${String.format(java.util.Locale.US, "%.1fs", (newBoundary - left.startMs) / 1000.0)} / ${String.format(java.util.Locale.US, "%.1fs", (right.endMs - newBoundary) / 1000.0)}"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v11.2 1-Tap Studio Voice Denoiser + 10ms Syllable-Exact Forced Alignment (100% Offline):
     * Cleans AC hum, fan/room hiss, and applies broadcast presence + soft-knee limiter, then
     * locks every caption word across all scenes onto exact 10ms spoken syllable bursts.
     */
    fun denoiseAndPrecisionAlignVoiceover() {
        val st = _ui.value
        val voUri = st.voiceoverUri ?: run {
            _ui.update { it.copy(generalToolStatus = "Import or record a voiceover first to denoise & exact-sync.") }
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(generalToolStatus = "🎙️ Denoising studio audio & running 10ms syllable alignment...", errorMessage = null) }
            try {
                val result = withContext(Dispatchers.Default) {
                    val sr = com.sarim.smotion.audio.AudioMixerTranscoder.SAMPLE_RATE
                    val estDurMs = (st.voiceoverDurationMs ?: VoiceoverAligner.readAudioDurationMs(ctx, voUri) ?: 300_000L)
                        .coerceIn(5_000L, 1_800_000L)
                    val maxSamples = (((estDurMs + 5_000L) * sr) / 1000L).toInt().coerceIn(sr * 5, sr * 1800)
                    val rawPcm = com.sarim.smotion.audio.AudioMixerTranscoder.decodeAudioToMono44100(
                        context = ctx,
                        uri = voUri,
                        maxOutSamples = maxSamples
                    ) ?: throw IllegalStateException("Could not decode voiceover audio.")
                    if (rawPcm.isEmpty()) throw IllegalStateException("Decoded voiceover audio is empty.")
                    val (denoisedPcm, report) = com.sarim.smotion.audio.StudioVoicePrecisionEngine.denoiseVoicePcmSpectral(rawPcm, sr)
                    val outWav = File(ctx.filesDir, "smotion_vo_studio_${System.currentTimeMillis()}.wav")
                    com.sarim.smotion.audio.AudioToolsAndClipperEngine.writeMonoWav16(outWav, denoisedPcm, sr)
                    val outUri = Uri.fromFile(outWav)
                    val alignedScenes = com.sarim.smotion.audio.StudioVoicePrecisionEngine.alignScenesWordsToVoiceover(
                        scenes = st.scenes,
                        pcmMono44100 = denoisedPcm,
                        sampleRate = sr
                    )
                    val wf = VoiceoverWaveformExtractor.analyzeVoiceover(ctx, outUri)
                    val cleanedDurMs = (denoisedPcm.size.toLong() * 1000L) / sr.toLong()
                    Triple(Triple(outUri, outWav.name to cleanedDurMs, report), alignedScenes, wf)
                }
                val (audioMeta, alignedScenes, wf) = result
                val (newUri, nameAndDur, report) = audioMeta
                val (newName, cleanedDurMs) = nameAndDur
                val baseVoName = (st.voiceoverName ?: newName).removePrefix("StudioClean_")
                pushUndoSnapshot(st.scenes)
                _ui.update {
                    it.copy(
                        voiceoverUri = newUri,
                        voiceoverName = "StudioClean_$baseVoName",
                        voiceoverDurationMs = cleanedDurMs.coerceAtLeast(500L),
                        scenes = alignedScenes,
                        waveformBars = wf.timelineBars,
                        speechEnvelope = wf.speechEnvelope,
                        envelopeBinMs = wf.binMs,
                        generalToolStatus = "🎙️ Studio Denoised (-${report.estimatedReductionDb.toInt()} dB noise) + 10ms syllable-locked ${alignedScenes.sumOf { s -> s.words.size }} words!"
                    )
                }
                autoSave()
                refreshLivePreview()
            } catch (t: Throwable) {
                SmotionLogStore.e("StudioVoice", "Denoise & syllable sync failed", t)
                _ui.update { it.copy(errorMessage = "Studio denoise/sync failed: ${t.message}") }
            }
        }
    }

    fun nudgeActiveSceneAudioBoundary(
        deltaStartMs: Long,
        deltaEndMs: Long,
        rippleFollowing: Boolean
    ) {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        pushUndoSnapshot(st.scenes)
        val mutable = st.scenes.toMutableList()

        var updated = scene
        if (deltaStartMs != 0L) {
            val minStart = if (idx > 0) mutable[idx - 1].startMs + 500L else 0L
            val maxStart = (updated.endMs - 500L).coerceAtLeast(minStart)
            val newStart = (updated.startMs + deltaStartMs).coerceIn(minStart, maxStart)
            updated = updated.copy(
                startMs = newStart,
                words = VoiceoverAligner.buildWordTimings(updated.line, newStart, updated.endMs)
            )
            mutable[idx] = updated
            if (idx > 0) {
                val prev = mutable[idx - 1]
                mutable[idx - 1] = prev.copy(
                    endMs = newStart,
                    words = VoiceoverAligner.buildWordTimings(prev.line, prev.startMs, newStart)
                )
            }
        }

        if (deltaEndMs != 0L) {
            val oldEnd = updated.endMs
            if (rippleFollowing || idx == mutable.lastIndex) {
                val newEnd = (oldEnd + deltaEndMs).coerceIn(updated.startMs + 500L, updated.startMs + 120000L)
                val actualDelta = newEnd - oldEnd
                updated = updated.copy(
                    endMs = newEnd,
                    words = VoiceoverAligner.buildWordTimings(updated.line, updated.startMs, newEnd)
                )
                mutable[idx] = updated
                if (rippleFollowing && actualDelta != 0L) {
                    for (j in (idx + 1) until mutable.size) {
                        val sc = mutable[j]
                        mutable[j] = sc.copy(
                            startMs = (sc.startMs + actualDelta).coerceAtLeast(0L),
                            endMs = (sc.endMs + actualDelta).coerceAtLeast(500L),
                            words = sc.words.map { w ->
                                w.copy(
                                    startMs = (w.startMs + actualDelta).coerceAtLeast(0L),
                                    endMs = (w.endMs + actualDelta).coerceAtLeast(0L)
                                )
                            }
                        )
                    }
                }
            } else {
                val next = mutable[idx + 1]
                val maxEnd = (next.endMs - 500L).coerceAtLeast(updated.startMs + 500L)
                val newEnd = (oldEnd + deltaEndMs).coerceIn(updated.startMs + 500L, maxEnd)
                updated = updated.copy(
                    endMs = newEnd,
                    words = VoiceoverAligner.buildWordTimings(updated.line, updated.startMs, newEnd)
                )
                mutable[idx] = updated
                mutable[idx + 1] = next.copy(
                    startMs = newEnd,
                    words = VoiceoverAligner.buildWordTimings(next.line, newEnd, next.endMs)
                )
            }
        }

        val finalScene = mutable[idx]
        val newDurSec = String.format("%.2f", (finalScene.endMs - finalScene.startMs) / 1000.0)
        _ui.update {
            it.copy(
                scenes = mutable,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Scene ${idx + 1}: ${String.format("%.2f", finalScene.startMs / 1000.0)}s – ${String.format("%.2f", finalScene.endMs / 1000.0)}s (${newDurSec}s)"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    /**
     * v10.41 NLE Playhead Sync: Locks the active scene's start or end directly to the current playhead time!
     */
    fun snapActiveSceneEdgeToPlayhead(isStart: Boolean) {
        val st = _ui.value
        val idx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(idx) ?: return
        val totalDur = (scene.endMs - scene.startMs).coerceAtLeast(500L)
        val playheadMs = scene.startMs + (totalDur * st.previewProgress.coerceIn(0f, 1f)).toLong()
        if (isStart) {
            nudgeActiveSceneAudioBoundary(deltaStartMs = playheadMs - scene.startMs, deltaEndMs = 0L, rippleFollowing = false)
            _ui.update { it.copy(previewProgress = 0.02f) }
        } else {
            nudgeActiveSceneAudioBoundary(deltaStartMs = 0L, deltaEndMs = playheadMs - scene.endMs, rippleFollowing = false)
            _ui.update { it.copy(previewProgress = 0.96f) }
        }
    }

    fun toggleAutoPngUseAiCutout(enabled: Boolean) {
        _ui.update { it.copy(autoPngUseAiCutout = enabled) }
        rebuildAutoPngPreview()
    }

    fun searchFreeSfxOnline(query: String) {
        val q = query.trim().ifBlank { "thunder" }
        viewModelScope.launch {
            _ui.update { it.copy(isSearchingSfx = true, plannerStatus = "Searching Internet Archive CC0 SFX for '$q'...") }
            val keys = ApiKeysStore.load(getApplication())
            val results = FreeSfxArchiveFetcher.searchFreeSfx(q, keys.freesoundApiKey)
            _ui.update {
                it.copy(
                    isSearchingSfx = false,
                    freeSfxCandidates = results,
                    plannerStatus = if (results.isNotEmpty()) {
                        "Found ${results.size} free CC0 sound effects from Internet Archive!"
                    } else {
                        "No CC0 SFX found for '$q'. Try 'thunder', 'crowd', 'door', or 'radio'."
                    }
                )
            }
        }
    }

    fun downloadFreeSfxCandidate(candidate: FreeSfxArchiveFetcher.SfxCandidate) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(plannerStatus = "Downloading '${candidate.title}'...") }
            val uri = FreeSfxArchiveFetcher.downloadSfxToVaultFile(ctx, candidate)
            if (uri != null) {
                val updatedVault = AssetVaultStore.saveAssetToVault(
                    context = ctx,
                    label = "${candidate.title} (SFX)",
                    role = AssetRole.PROP_OVERLAY,
                    uriString = uri.toString(),
                    mediaKind = MediaKind.VIDEO_CLIP,
                    promptHint = "cc0 sfx audio ${candidate.title}"
                )
                _ui.update {
                    it.copy(
                        bgmUri = uri,
                        bgmName = candidate.title,
                        vaultAssets = updatedVault,
                        vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                        plannerStatus = "Saved CC0 SFX '${candidate.title}' to Vault & loaded into Audio Mixer!"
                    )
                }
            } else {
                _ui.update { it.copy(errorMessage = "Could not download SFX '${candidate.title}'. Check connection.") }
            }
        }
    }

    fun reframeProjectToVerticalShorts() {
        val st = _ui.value
        if (st.scenes.isEmpty()) {
            _ui.update { it.copy(aspectFormat = AspectFormat.VERTICAL_9_16, plannerStatus = "Switched to 9:16 Vertical Shorts (1080x1920)!") }
            return
        }
        val reframed = st.scenes.map { scene ->
            scene.copy(
                style = scene.style.copy(
                    subjectOffsetX = 0f,
                    subjectOffsetY = -0.04f,
                    subjectScale = 1.10f,
                    showCaptions = true,
                    showHeadline = st.globalHeadlinesEnabled,
                    textBehindSubject = if (st.globalHeadlinesEnabled) scene.style.textBehindSubject else false
                )
            )
        }
        _ui.update {
            it.copy(
                aspectFormat = AspectFormat.VERTICAL_9_16,
                scenes = reframed,
                plannerStatus = "1-Tap 9:16 Shorts Auto-Reframe applied across all ${reframed.size} scenes!"
            )
        }
        refreshLivePreview()
    }

    fun exportSrtOnly() {
        val ctx = getApplication<Application>()
        val st = _ui.value
        if (st.scenes.isEmpty()) {
            _ui.update { it.copy(errorMessage = "Build scenes first before exporting .srt subtitles.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val srtPath = YouTubeExportHelper.saveSrtToDownloads(ctx, st.projectTitle, st.scenes)
            _ui.update {
                it.copy(
                    lastSrtExportPath = srtPath,
                    plannerStatus = if (srtPath != null) {
                        "📄 Saved YouTube .SRT subtitles to $srtPath!"
                    } else {
                        "Could not save .srt file to Downloads."
                    }
                )
            }
        }
    }

    fun exportYouTubeChaptersAndSrt() {
        val ctx = getApplication<Application>()
        val st = _ui.value
        if (st.scenes.isEmpty()) {
            _ui.update { it.copy(errorMessage = "Build scenes first before exporting YouTube Chapters & .srt captions.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val uploadPack = YouTubeExportHelper.buildYouTubeUploadPack(
                projectTitle = st.projectTitle,
                channelName = st.channelWatermark,
                scriptText = st.scriptText,
                scenes = st.scenes
            )
            val chaptersOnly = YouTubeExportHelper.buildYouTubeChaptersOnly(st.scenes)
            val srtPath = YouTubeExportHelper.saveSrtToDownloads(ctx, st.projectTitle, st.scenes)
            _ui.update {
                it.copy(
                    lastChaptersText = uploadPack,
                    lastChaptersOnlyText = chaptersOnly,
                    lastSrtExportPath = srtPath,
                    plannerStatus = if (srtPath != null) {
                        "Ready! Full YouTube Upload Pack (Title, 00:00 Chapters, Pinned Comment, Tags) + .srt saved to $srtPath!"
                    } else {
                        "Generated full YouTube Upload Pack! (Could not save .srt file to Downloads.)"
                    }
                )
            }
        }
    }

    fun resyncCaptionsToSpeechEnvelope() {
        val st = _ui.value
        if (st.scenes.isEmpty() || st.speechEnvelope.isEmpty()) {
            _ui.update { it.copy(plannerStatus = "Generate or import a voiceover first to snap word timings to speech bursts.") }
            return
        }
        val refined = VoiceoverAligner.refineWordTimingsWithSpeechEnvelope(
            scenes = st.scenes,
            envelope = st.speechEnvelope,
            binMs = st.envelopeBinMs
        )
        _ui.update {
            it.copy(
                scenes = refined,
                plannerStatus = "Snapped word-level karaoke captions to voiceover speech bursts across ${refined.size} scenes!"
            )
        }
        refreshLivePreview()
    }

    fun prefetchGeoFlightRoute(calloutText: String) {
        if (calloutText.isBlank()) return
        viewModelScope.launch {
            NominatimGeoResolver.prefetchRouteOnline(calloutText)
            refreshLivePreview()
        }
    }


    fun openActiveSlotInAutoPngStudio() {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val slot = scene.assets.getOrNull(st.activeAssetSlotIndex) ?: return
        val uri = slot.importedUri ?: return
        loadAutoPngSource(uri)
    }

    fun loadAutoPngSource(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val raw = MediaLayerDecoder.decodeScaledBitmap(ctx, uri, 1600) ?: run {
                SmotionLogStore.w("AutoPNG", "Could not decode image for Auto-PNG Studio: $uri")
                return@launch
            }
            val st = _ui.value
            val prev = StickerCutoutProcessor.makeAutoPngTornPaperWithAi(
                source = raw,
                useAiSegmentation = st.autoPngUseAiCutout,
                autoRemoveBg = st.autoPngRemoveBg,
                sensitivity = st.autoPngSensitivity,
                addTornPaperEffect = st.autoPngTornPaper,
                erasedPoints = emptyList()
            )
            _ui.update {
                it.copy(
                    autoPngSource = raw,
                    autoPngPreview = prev,
                    autoPngErasedPoints = emptyList(),
                    plannerStatus = "Auto-PNG preview ready! Swipe on edges to clean or tap Save to Vault."
                )
            }
        }
    }

    fun updateAutoPngConfig(removeBg: Boolean, sensitivity: Int, tornPaper: Boolean) {
        _ui.update { it.copy(autoPngRemoveBg = removeBg, autoPngSensitivity = sensitivity, autoPngTornPaper = tornPaper) }
        rebuildAutoPngPreview()
    }

    fun addAutoPngErasePoint(nx: Float, ny: Float) {
        val pts = _ui.value.autoPngErasedPoints + (nx.coerceIn(0f, 1f) to ny.coerceIn(0f, 1f))
        _ui.update { it.copy(autoPngErasedPoints = pts.takeLast(80)) }
        rebuildAutoPngPreview()
    }

    fun undoAutoPngErase() {
        val pts = _ui.value.autoPngErasedPoints
        if (pts.isEmpty()) return
        _ui.update { it.copy(autoPngErasedPoints = pts.dropLast(1)) }
        rebuildAutoPngPreview()
    }

    fun clearAutoPngErases() {
        _ui.update { it.copy(autoPngErasedPoints = emptyList()) }
        rebuildAutoPngPreview()
    }

    private fun rebuildAutoPngPreview() {
        val st = _ui.value
        val src = st.autoPngSource ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val prev = StickerCutoutProcessor.makeAutoPngTornPaperWithAi(
                source = src,
                useAiSegmentation = st.autoPngUseAiCutout,
                autoRemoveBg = st.autoPngRemoveBg,
                sensitivity = st.autoPngSensitivity,
                addTornPaperEffect = st.autoPngTornPaper,
                erasedPoints = st.autoPngErasedPoints
            )
            _ui.update { it.copy(autoPngPreview = prev) }
        }
    }

    fun saveAutoPngResult(label: String, attachToActiveScene: Boolean) {
        val ctx = getApplication<Application>()
        val bmp = _ui.value.autoPngPreview ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val savedUri = StickerCutoutProcessor.saveAutoPngToVaultFile(ctx, bmp, label.ifBlank { "Torn PNG" })
            if (savedUri != null) {
                val updatedVault = AssetVaultStore.saveAssetToVault(
                    context = ctx,
                    label = label.ifBlank { "Auto-PNG Sticker" },
                    role = AssetRole.MAIN_SUBJECT,
                    uriString = savedUri.toString(),
                    mediaKind = MediaKind.IMAGE,
                    promptHint = "$label torn paper png cutout"
                )
                _ui.update {
                    it.copy(
                        vaultAssets = updatedVault,
                        vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                        plannerStatus = "Saved Auto-PNG + Torn Paper sticker to Vault!"
                    )
                }
                if (attachToActiveScene && _ui.value.stage == WorkflowStage.SCENE_DIRECTOR) {
                    attachMediaToActiveSlot(savedUri, skipAutoConvert = true)
                }
            }
        }
    }

    private fun applyImportedPack(ctx: Application, result: Result<EpisodePackImporter.ImportedEpisodePack>) {
        val pack = result.getOrNull()
        if (pack == null) {
            _ui.update {
                it.copy(
                    isImportingPack = false,
                    errorMessage = result.exceptionOrNull()?.message ?: "Could not import Episode Pack."
                )
            }
            return
        }
        val refreshedVault = AssetVaultStore.loadVault(ctx)
        val storageMb = AssetVaultStore.computeVaultStorageMb(ctx)
        val effectivePackVoiceUri = pack.voiceoverUri ?: _ui.value.voiceoverUri
        val effectivePackVoiceDur = effectivePackVoiceUri?.let { VoiceoverAligner.readAudioDurationMs(ctx, it) }
        val basePackScenes = if (pack.scenes.isNotEmpty()) pack.scenes else _ui.value.scenes
        val alignedPackScenes = if (effectivePackVoiceDur != null && effectivePackVoiceDur > 0L && basePackScenes.isNotEmpty()) {
            VoiceoverAligner.fitScenesToFullVoiceoverDuration(basePackScenes, effectivePackVoiceDur)
        } else basePackScenes
        val packIsComic = pack.theme == VoxTheme.COMIC_POP ||
            ScriptSemanticDirector.analyzeWholeScript("${pack.title} ${pack.script}").domain ==
            ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO
        _ui.update { st ->
            st.copy(
                isImportingPack = false,
                projectTitle = pack.title,
                scriptText = pack.script.ifBlank { st.scriptText },
                theme = pack.theme ?: if (packIsComic) VoxTheme.COMIC_POP else st.theme,
                colorGrade = if (packIsComic) CinemaColorGrade.VIBRANT_COMIC_POP else st.colorGrade,
                captionStyle = if (packIsComic) CaptionStylePreset.COMIC_INK else st.captionStyle,
                posterize12Fps = if (packIsComic) false else st.posterize12Fps,
                filmGrainVignette = if (packIsComic) false else st.filmGrainVignette,
                enablePaperTearHook = if (packIsComic) false else st.enablePaperTearHook,
                aspectFormat = pack.aspectFormat ?: st.aspectFormat,
                hostPersona = pack.hostPersona ?: st.hostPersona,
                channelWatermark = pack.channelWatermark ?: st.channelWatermark,
                scenes = alignedPackScenes,
                activeSceneIndex = 0,
                voiceoverUri = effectivePackVoiceUri,
                voiceoverDurationMs = effectivePackVoiceDur ?: st.voiceoverDurationMs,
                bgmUri = pack.bgmUri ?: st.bgmUri,
                vaultAssets = refreshedVault,
                vaultStorageMb = storageMb,
                stage = if (alignedPackScenes.isNotEmpty()) WorkflowStage.SCENE_DIRECTOR else WorkflowStage.SETUP,
                plannerStatus = "Episode Pack '${pack.title}' synced! (${alignedPackScenes.size} scenes, ${pack.bundledAssetsCount} assets saved to Vault)"
            )
        }
        if (effectivePackVoiceUri != null) {
            refreshWaveform(effectivePackVoiceUri)
            if (alignedPackScenes.isNotEmpty()) {
                viewModelScope.launch {
                    val synced = VoiceoverAligner.realignExistingScenesToVoiceover(ctx, alignedPackScenes, effectivePackVoiceUri)
                    _ui.update { it.copy(scenes = synced) }
                    refreshLivePreview()
                    autoSave()
                }
            }
        }
        refreshLivePreview()
        autoSave()
    }


    fun importLocalModel(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update { it.copy(isCopyingModel = true, errorMessage = null) }
            try {
                val fileName = queryDisplayName(uri) ?: "local-model.gguf"
                val modelsDir = File(ctx.filesDir, "models")
                val dest = File(modelsDir, fileName)
                withContext(Dispatchers.IO) {
                    modelsDir.mkdirs()
                    // Remove older imported local models so 1+ GB files don't accumulate on 6 GB RAM phones
                    modelsDir.listFiles()?.forEach { old ->
                        if (old.isFile && old.name != fileName) old.delete()
                    }
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    ctx.getSharedPreferences("smotion_automation_prefs", Context.MODE_PRIVATE).edit()
                        .putString("local_model_path", dest.absolutePath)
                        .putString("local_model_name", fileName)
                        .apply()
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
                    it.copy(isCopyingModel = false, errorMessage = "Could not import model: ${t.message}")
                }
            }
        }
    }

    /**
     * v11.0: Trims long dead-air silences (>650ms) from the current voiceover into crisp 220ms breaths
     * and automatically re-syncs scene timings to the tightened audio.
     */
    fun trimVoiceoverDeadAir() {
        val state = _ui.value
        val voUri = state.voiceoverUri ?: run {
            _ui.update { it.copy(generalToolStatus = "Import or generate a voiceover first to trim silence.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(generalToolStatus = "Trimming dead-air silences from voiceover...") }
            val app = getApplication<Application>()
            val durMs = (state.voiceoverDurationMs ?: 120_000L).coerceIn(2_000L, 600_000L)
            val maxSamples = ((durMs * com.sarim.smotion.audio.AudioMixerTranscoder.SAMPLE_RATE) / 1000L).toInt()
            val pcm = com.sarim.smotion.audio.AudioMixerTranscoder.decodeAudioToMono44100(app, voUri, maxSamples)
            if (pcm == null || pcm.isEmpty()) {
                _ui.update { it.copy(generalToolStatus = "Could not decode voiceover audio for silence trimming.") }
                return@launch
            }
            val trimmed = com.sarim.smotion.audio.AudioToolsAndClipperEngine.trimDeadAirPcm(pcm)
            val savedMs = ((pcm.size - trimmed.size).coerceAtLeast(0).toLong() * 1000L) / com.sarim.smotion.audio.AudioMixerTranscoder.SAMPLE_RATE
            val outFile = java.io.File(app.filesDir, "smotion_vo_trimmed_${System.currentTimeMillis()}.wav")
            com.sarim.smotion.audio.AudioToolsAndClipperEngine.writeMonoWav16(outFile, trimmed)
            val newUri = Uri.fromFile(outFile)
            withContext(Dispatchers.Main) {
                importVoiceover(newUri)
                _ui.update {
                    it.copy(generalToolStatus = "✂️ Trimmed ${"%.1f".format(savedMs / 1000.0)}s of dead air & synced scenes!")
                }
            }
        }
    }

    /**
     * v11.0: Extracts the audio track from any selected video file (.mp4/.mov) and imports it as the voiceover.
     */
    fun extractAudioFromVideoUri(videoUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(generalToolStatus = "Extracting audio track from video...") }
            val app = getApplication<Application>()
            val outFile = com.sarim.smotion.audio.AudioToolsAndClipperEngine.extractAudioFromVideo(app, videoUri)
            if (outFile == null || !outFile.exists()) {
                _ui.update { it.copy(generalToolStatus = "No audio track found in selected video.") }
                return@launch
            }
            val uri = Uri.fromFile(outFile)
            withContext(Dispatchers.Main) {
                importVoiceover(uri)
                _ui.update { it.copy(generalToolStatus = "🎬 Extracted audio from video & loaded as voiceover!") }
            }
        }
    }

    /**
     * v11.0: Analyzes the current BGM track for beat onsets and snaps scene cuts to the nearest beat.
     */
    fun snapScenesToBgmBeats() {
        val state = _ui.value
        val bgm = state.bgmUri ?: run {
            _ui.update { it.copy(generalToolStatus = "Import background music (BGM) first to beat-sync cuts.") }
            return
        }
        if (state.scenes.size < 2) return
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(generalToolStatus = "Detecting music beats...") }
            val grid = com.sarim.smotion.audio.BeatGrid.analyze(getApplication(), bgm)
            if (grid == null) {
                _ui.update { it.copy(generalToolStatus = "No steady beat detected in this BGM track.") }
                return@launch
            }
            val totalMs = state.scenes.last().endMs
            val beats = mutableListOf<Long>()
            var t = grid.phaseMs
            while (t <= totalMs) {
                beats.add(t)
                t += grid.periodMs
            }
            val snapped = com.sarim.smotion.audio.AudioToolsAndClipperEngine.snapScenesToBeats(state.scenes, beats)
            withContext(Dispatchers.Main) {
                pushUndoSnapshot(state.scenes)
                _ui.update {
                    it.copy(
                        scenes = snapped,
                        generalToolStatus = "🥁 Beat-synced ${snapped.size} scenes to ${grid.bpm} BPM!"
                    )
                }
                autoSave()
            }
        }
    }

    /**
     * v11.0: 1-tap Viral Shorts Auto-Clipper — extracts the highest-retention 20–55s window
     * and switches the project cleanly to 9:16 Vertical Shorts format.
     */
    fun autoClipBestViralShort() {
        val state = _ui.value
        if (state.scenes.size < 2) return
        val (clipped, offsetMs) = com.sarim.smotion.audio.AudioToolsAndClipperEngine.extractBestViralShortWindow(state.scenes)
        if (clipped.isEmpty()) return
        pushUndoSnapshot(state.scenes)
        val clipDurMs = (clipped.last().endMs - clipped.first().startMs).coerceAtLeast(1_000L)
        val durSec = clipDurMs / 1000.0
        val voUri = state.voiceoverUri
        val ctx = getApplication<Application>()

        if (voUri == null) {
            _ui.update {
                it.copy(
                    scenes = clipped,
                    activeSceneIndex = 0,
                    aspectFormat = AspectFormat.VERTICAL_9_16,
                    generalToolStatus = "⚡ Auto-Clipped ${clipped.size} high-retention scenes (${"%.1f".format(durSec)}s) in 9:16 Shorts!"
                )
            }
            autoSave()
            refreshLivePreview()
            return
        }

        viewModelScope.launch {
            _ui.update { it.copy(generalToolStatus = "⚡ Auto-Clipping ${clipped.size} scenes & syncing Short voiceover slice...") }
            val slicedAudio = withContext(Dispatchers.IO) {
                runCatching {
                    val sr = com.sarim.smotion.audio.AudioMixerTranscoder.SAMPLE_RATE
                    val maxSamples = (((clipDurMs + 500L) * sr) / 1000L).toInt().coerceIn(sr, sr * 180)
                    val pcm = com.sarim.smotion.audio.AudioMixerTranscoder.decodeAudioToMono44100(
                        context = ctx,
                        uri = voUri,
                        maxOutSamples = maxSamples,
                        startOffsetMs = offsetMs.coerceAtLeast(0L)
                    ) ?: return@runCatching null
                    if (pcm.isEmpty()) return@runCatching null
                    val outWav = File(ctx.filesDir, "smotion_short_vo_${System.currentTimeMillis()}.wav")
                    com.sarim.smotion.audio.AudioToolsAndClipperEngine.writeMonoWav16(outWav, pcm, sr)
                    val outUri = Uri.fromFile(outWav)
                    val wf = VoiceoverWaveformExtractor.analyzeVoiceover(ctx, outUri)
                    val actualDurMs = (pcm.size.toLong() * 1000L) / sr.toLong()
                    Triple(outUri, actualDurMs, wf)
                }.getOrNull()
            }
            _ui.update { cur ->
                val baseName = (cur.voiceoverName ?: "voiceover.wav").removePrefix("ShortSlice_")
                if (slicedAudio != null) {
                    val (newUri, actualDurMs, wf) = slicedAudio
                    cur.copy(
                        scenes = clipped,
                        activeSceneIndex = 0,
                        aspectFormat = AspectFormat.VERTICAL_9_16,
                        voiceoverUri = newUri,
                        voiceoverName = "ShortSlice_$baseName",
                        voiceoverDurationMs = actualDurMs.coerceAtLeast(500L),
                        waveformBars = wf.timelineBars,
                        speechEnvelope = wf.speechEnvelope,
                        envelopeBinMs = wf.binMs,
                        generalToolStatus = "⚡ Auto-Clipped ${clipped.size} viral scenes (${"%.1f".format(durSec)}s) + synced voiceover slice in 9:16!"
                    )
                } else {
                    cur.copy(
                        scenes = clipped,
                        activeSceneIndex = 0,
                        aspectFormat = AspectFormat.VERTICAL_9_16,
                        generalToolStatus = "⚡ Auto-Clipped ${clipped.size} high-retention scenes (${"%.1f".format(durSec)}s) in 9:16 Shorts!"
                    )
                }
            }
            autoSave()
            refreshLivePreview()
        }
    }

    /**
     * v11.1: 1-tap automatic topic-matched BGM picker (covers all 10 creator genres offline).
     */
    fun autoPickTopicBgm() {
        val state = _ui.value
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(generalToolStatus = "Picking hooking background music for your topic...") }
            val ctx = getApplication<Application>()
            val topicText = "${state.projectTitle} ${state.scriptText} ${state.scenes.take(5).joinToString(" ") { it.line }}"
            val moodId = AudioPackManager.recommendTrackIdForScript(topicText)
            val catalog = AudioPackManager.getCatalog(ctx)
            val track = catalog.firstOrNull { it.id == moodId } ?: catalog.first()
            val uri = runCatching { AudioPackManager.downloadOrGenerateTrack(ctx, track) }.getOrNull()
            if (uri == null) {
                _ui.update { it.copy(generalToolStatus = "Could not generate topic BGM.") }
                return@launch
            }
            val refreshedCatalog = AudioPackManager.getCatalog(ctx)
            withContext(Dispatchers.Main) {
                _ui.update {
                    it.copy(
                        bgmUri = uri,
                        bgmName = "Auto BGM: ${track.title}",
                        bgmCatalog = refreshedCatalog,
                        bgmGain = if (it.bgmGain < 0.25f) 1.0f else it.bgmGain,
                        generalToolStatus = "🎵 Auto-picked '${track.title}' (${track.mood})!"
                    )
                }
                autoSave()
            }
        }
    }

    fun toggleAutoSyncOnVoiceoverImport(enabled: Boolean) {
        _ui.update {
            it.copy(
                autoSyncScenesOnVoiceoverImport = enabled,
                plannerStatus = if (enabled) {
                    "Auto-Arrange Scenes on VO Import: ON — importing audio will auto-align all scenes."
                } else {
                    "Auto-Arrange Scenes on VO Import: OFF — importing audio will keep current scene timestamps."
                }
            )
        }
    }

    fun importVoiceover(uri: Uri) {
        lastNeuralSentenceRangesMs = emptyList()
        stopPreviewPlayback()
        val ctx = getApplication<Application>()
        try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Throwable) {}
        viewModelScope.launch {
            val name = queryDisplayName(uri) ?: "voiceover_audio"
            val duration = withContext(Dispatchers.IO) {
                VoiceoverAligner.readAudioDurationMs(ctx, uri)
            }
            val existingScenes = _ui.value.scenes
            val shouldAutoArrange = _ui.value.autoSyncScenesOnVoiceoverImport
            if (existingScenes.isNotEmpty() && shouldAutoArrange) {
                pushUndoSnapshot(existingScenes)
                _ui.update {
                    it.copy(
                        voiceoverUri = uri,
                        voiceoverName = name,
                        voiceoverDurationMs = duration,
                        previewProgress = 0f,
                        errorMessage = null,
                        plannerStatus = "Auto-arranging ${existingScenes.size} scenes to '$name'..."
                    )
                }
                val aligned = VoiceoverAligner.realignExistingScenesToVoiceover(ctx, existingScenes, uri)
                val wf = withContext(Dispatchers.IO) {
                    runCatching { VoiceoverWaveformExtractor.analyzeVoiceover(ctx, uri) }.getOrNull()
                }
                val finalScenes = if (wf != null && wf.speechEnvelope.isNotEmpty()) {
                    VoiceoverAligner.refineWordTimingsWithSpeechEnvelope(aligned, wf.speechEnvelope, wf.binMs)
                } else {
                    aligned
                }
                _ui.update {
                    it.copy(
                        scenes = finalScenes,
                        waveformBars = wf?.timelineBars ?: it.waveformBars,
                        speechEnvelope = wf?.speechEnvelope ?: it.speechEnvelope,
                        envelopeBinMs = wf?.binMs ?: it.envelopeBinMs,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        plannerStatus = "🎙️ Imported '$name' & auto-arranged ${finalScenes.size} scenes + word timings!"
                    )
                }
                if (wf == null) refreshWaveform(uri)
                autoSave()
                refreshLivePreview()
            } else {
                _ui.update {
                    it.copy(
                        voiceoverUri = uri,
                        voiceoverName = name,
                        voiceoverDurationMs = duration,
                        previewProgress = 0f,
                        errorMessage = null,
                        plannerStatus = if (existingScenes.isNotEmpty()) {
                            "Loaded voiceover '$name' (Auto-Arrange OFF — tap Auto-Sync Audio anytime)."
                        } else {
                            "Loaded voiceover '$name'."
                        }
                    )
                }
                refreshWaveform(uri)
                autoSave()
            }
        }
    }

    fun importBgm(uri: Uri) {
        val ctx = getApplication<Application>()
        try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Throwable) {}
        val name = queryDisplayName(uri) ?: "background_music"
        _ui.update { it.copy(bgmUri = uri, bgmName = name, errorMessage = null) }
        autoSave()
    }

    fun clearBgm() {
        _ui.update { it.copy(bgmUri = null, bgmName = null) }
        autoSave()
    }

    fun resumeSavedProject() {
        val dto = storage.load() ?: return
        applySavedProjectDto(
            dto = dto,
            statusMessage = "Resumed saved project (${dto.scenes.size} scenes)."
        )
    }

    fun analyzeScriptAndBeginSceneByScene() {
        val state = _ui.value
        if (state.scriptText.isBlank()) {
            _ui.update { it.copy(errorMessage = "Please enter or paste your script first.") }
            return
        }
        val ctx = getApplication<Application>()
        stopPreviewPlayback()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isPlanning = true,
                    errorMessage = null,
                    plannerStatus = "Directing scenes with Vox Motion Playbook & syncing voiceover..."
                )
            }
            try {
                val autoTpl = if (state.fullAutoPilotEnabled) {
                    AutoTemplatePresetEngine.detectBestTemplate(
                        scriptText = state.scriptText,
                        isShorts = state.aspectFormat == AspectFormat.VERTICAL_9_16
                    ).also { tpl ->
                        SmotionLogStore.i("AutoPilot", "Auto-selected script template: ${tpl.label} (${tpl.theme.label} / ${tpl.colorGrade.label})")
                    }
                } else null
                val keys = ApiKeysStore.load(ctx)
                var activeVoiceUri = state.voiceoverUri
                var activeVoiceName = state.voiceoverName
                var activeVoiceDur = state.voiceoverDurationMs
                var autoVoiceTag = ""

                if (state.fullAutoPilotEnabled && activeVoiceUri == null) {
                    lastNeuralSentenceRangesMs = emptyList()
                    val selectedExtEngine = state.localTtsEngines.firstOrNull { it.packageName == state.selectedTtsEnginePkg }
                    val preferNekoOrExt = selectedExtEngine != null && (selectedExtEngine.isNekoSpeak || selectedExtEngine.isSherpaOrNeural)

                    // Priority 1: If user explicitly selected NekoSpeak / external neural TTS, honor it first
                    if (preferNekoOrExt) {
                        _ui.update { it.copy(plannerStatus = "Auto-Pilot 1/4: Generating voiceover via ${selectedExtEngine!!.label}...") }
                        val extRes = OfflineNarratorDraft.synthesizeDraftWavWithTiming(
                            context = ctx,
                            scriptText = state.scriptText,
                            enginePackageName = state.selectedTtsEnginePkg,
                            voiceName = state.selectedLocalVoiceName,
                            speechRate = state.voiceSpeed,
                            pitch = state.voicePitch,
                            sentencePauseMs = state.sentencePauseMs
                        )
                        val extWav = extRes.uri
                        if (extWav != null) {
                            lastNeuralSentenceRangesMs = extRes.sentenceRangesMs
                            lastTimedVoiceUri = extWav
                            activeVoiceUri = extWav
                            activeVoiceName = "Auto ${selectedExtEngine!!.label}"
                            activeVoiceDur = VoiceoverAligner.readAudioDurationMs(ctx, extWav)
                            autoVoiceTag = " • Auto ${selectedExtEngine.label}"
                        } else {
                            SmotionLogStore.w("AutoPilot", "${selectedExtEngine!!.label} synthesis failed; falling back to built-in neural voice.")
                        }
                    }

                    // Priority 2: ElevenLabs studio voice if API key is configured
                    if (activeVoiceUri == null && keys.elevenLabsApiKey.isNotBlank()) {
                        _ui.update { it.copy(plannerStatus = "Auto-Pilot 1/4: Generating studio voiceover via ElevenLabs...") }
                        val elRes = ElevenLabsVoiceClient.synthesizeSpeech(
                            context = ctx,
                            apiKey = keys.elevenLabsApiKey,
                            voiceId = keys.elevenLabsVoiceId,
                            scriptText = state.scriptText,
                            speed = state.voiceSpeed.coerceIn(0.75f, 1.15f)
                        )
                        if (elRes.uri != null) {
                            activeVoiceUri = elRes.uri
                            activeVoiceName = "Auto ElevenLabs Narration"
                            activeVoiceDur = VoiceoverAligner.readAudioDurationMs(ctx, elRes.uri)
                            autoVoiceTag = " • Auto Voiceover (ElevenLabs)"
                        }
                    }

                    // Priority 3: Built-in 100% offline Sherpa-ONNX Neural Voice (Piper / Kokoro)
                    if (activeVoiceUri == null) {
                        val installedNeural = LocalNeuralVoiceEngine.bestInstalledPack(ctx)
                        if (installedNeural != null) {
                            _ui.update { it.copy(plannerStatus = "Auto-Pilot 1/4: Generating 100% offline human AI voice (${installedNeural.displayName})...") }
                            val neuralRes = LocalNeuralVoiceEngine.synthesizeScriptToWav(
                                context = ctx,
                                scriptText = state.scriptText,
                                packId = installedNeural.id,
                                kokoroSid = state.selectedKokoroSpeakerId,
                                speed = state.voiceSpeed.coerceIn(0.75f, 1.25f),
                                sentencePauseMs = state.sentencePauseMs,
                                emotionMode = state.voiceEmotionMode,
                                expressiveness = state.voiceExpressiveness,
                                onProgress = { msg -> _ui.update { it.copy(plannerStatus = "Auto-Pilot 1/4: $msg") } }
                            )
                            if (neuralRes.uri != null) {
                                lastNeuralSentenceRangesMs = neuralRes.sentenceRangesMs
                                lastTimedVoiceUri = neuralRes.uri
                                activeVoiceUri = neuralRes.uri
                                activeVoiceName = "Auto Human AI: ${neuralRes.usedPackName}"
                                activeVoiceDur = if (neuralRes.durationMs > 0L) neuralRes.durationMs else VoiceoverAligner.readAudioDurationMs(ctx, neuralRes.uri)
                                autoVoiceTag = " • Auto Human AI Voice"
                            } else {
                                SmotionLogStore.w("AutoPilot", "Neural TTS failed (${neuralRes.error}); falling back to Android TTS.")
                            }
                        }
                    }

                    // Priority 4: System Android TTS fallback
                    if (activeVoiceUri == null && !preferNekoOrExt) {
                        _ui.update { it.copy(plannerStatus = "Auto-Pilot 1/4: Generating 100% offline draft voiceover...") }
                        val draftRes = OfflineNarratorDraft.synthesizeDraftWavWithTiming(
                            context = ctx,
                            scriptText = state.scriptText,
                            enginePackageName = state.selectedTtsEnginePkg,
                            voiceName = state.selectedLocalVoiceName,
                            speechRate = state.voiceSpeed,
                            pitch = state.voicePitch,
                            sentencePauseMs = state.sentencePauseMs
                        )
                        val wavUri = draftRes.uri
                        if (wavUri == null) SmotionLogStore.w("AutoPilot", "All voice engines failed; scenes will use estimated timing without voiceover.")
                        if (wavUri != null) {
                            lastNeuralSentenceRangesMs = draftRes.sentenceRangesMs
                            lastTimedVoiceUri = wavUri
                            activeVoiceUri = wavUri
                            activeVoiceName = "Auto Offline Narrator (WAV)"
                            activeVoiceDur = VoiceoverAligner.readAudioDurationMs(ctx, wavUri)
                            autoVoiceTag = " • Auto Voiceover (Offline)"
                        }
                    }
                } else if (activeVoiceUri != null && activeVoiceUri != lastTimedVoiceUri) {
                    // Prevent stale sentence ranges from misaligning a different imported voiceover
                    lastNeuralSentenceRangesMs = emptyList()
                }

                val projectPackForAi = ProjectAssetsPackStore.loadProjectAssets(ctx, state.activeProjectId)
                val zipCatalogHint = ProjectAssetsPackStore.buildAssetCatalogPromptHint(projectPackForAi)
                val hasPreMatchedZipPack = projectPackForAi.count { asset ->
                    asset.tags.any { it.startsWith("scene_") }
                } >= 2 || projectPackForAi.size >= 4
                val enrichedLessons = if (zipCatalogHint.isNotBlank()) {
                    listOf(DirectorLesson(ruleText = zipCatalogHint)) + state.lessons
                } else state.lessons
                _ui.update { it.copy(plannerStatus = if (state.fullAutoPilotEnabled) "Auto-Pilot 2/4: Directing scenes, overlays, boards & paper foley..." else "Directing scenes with Vox Motion Playbook...") }
                val result = brain.planScript(
                    scriptText = state.scriptText,
                    modelFilePath = state.localModelPath,
                    lessons = enrichedLessons,
                    geminiApiKey = keys.geminiApiKey,
                    openRouterApiKey = keys.openRouterApiKey,
                    openRouterModel = keys.openRouterModel,
                    preferInstantOfflinePlaybook = hasPreMatchedZipPack
                )
                val baseAligned = VoiceoverAligner.alignScenesToVoiceover(ctx, result.plan, activeVoiceUri, lastNeuralSentenceRangesMs)
                val semanticProfile = ScriptSemanticDirector.analyzeWholeScript(state.scriptText)
                val usedSemanticTemplates = mutableListOf<String>()
                val rawAligned = baseAligned.mapIndexed { idx, sc ->
                    val dir = ScriptSemanticDirector.directSentence(
                        sentence = sc.line,
                        index = idx,
                        total = baseAligned.size,
                        profile = semanticProfile,
                        previousTemplates = usedSemanticTemplates
                    )
                    usedSemanticTemplates.add(dir.visualTemplate)
                    // v16.2.1: Never auto-inject red scribble circles
                    val autoAnns = sc.customAnnotations
                    val domainOverlayPack = when (semanticProfile.domain) {
                        ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE -> "ARCHIVAL_GRID_BLUEPRINT"
                        ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE -> "PAPER_GRAIN_VIGNETTE"
                        ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO -> "HALFTONE_PRESS"
                        ScriptSemanticDirector.ScriptDomain.HISTORICAL_MYSTERY,
                        ScriptSemanticDirector.ScriptDomain.TRUE_CRIME -> "FILM_35MM_DUST"
                        ScriptSemanticDirector.ScriptDomain.GEOPOLITICS_ECONOMICS -> "INK_BLEED_BORDER"
                        else -> "AUTO"
                    }
                    val hlOn = state.globalHeadlinesEnabled
                    sc.copy(
                        style = sc.style.copy(
                            showHeadline = hlOn,
                            textBehindSubject = if (hlOn) sc.style.textBehindSubject else false,
                            aeGlowingEditorialType = if (hlOn) sc.style.aeGlowingEditorialType else false,
                            scribbleCallout = false,
                            magnifyingGlassLoupe = false,
                            visualTemplate = if (sc.style.visualTemplate == "AUTO") dir.visualTemplate else sc.style.visualTemplate,
                            emphasizedWords = sc.style.emphasizedWords.ifBlank { dir.emphasizedWords },
                            mapRouteSpec = sc.style.mapRouteSpec.ifBlank { dir.mapRouteSpec },
                            timelineSpec = sc.style.timelineSpec.ifBlank { dir.timelineSpec },
                            dataChartSpec = sc.style.dataChartSpec.ifBlank { dir.dataChartSpec },
                            offlineOverlayPack = if (sc.style.offlineOverlayPack == "AUTO") domainOverlayPack else sc.style.offlineOverlayPack
                        ),
                        customAnnotations = autoAnns
                    )
                }
                if (state.fullAutoPilotEnabled) {
                    val have = StarterPaperPack.installedNames(ctx)
                    // shortcut: max 10 new pack items per run keeps Auto-Pilot fast; the Stage 1 button installs the rest
                    val needed = StarterPaperPack.itemsForScript(state.scriptText).filter { it.name !in have }.take(10)
                    if (needed.isNotEmpty()) {
                        installStarterItems(ctx, needed) { msg -> _ui.update { it.copy(plannerStatus = "Auto-Pilot 3/4: $msg") } }
                    }
                }
                val vault = AssetVaultStore.loadVault(ctx)
                var autoMatched = 0
                val projectPack = ProjectAssetsPackStore.loadProjectAssets(ctx, state.activeProjectId)
                val vaultMatched = rawAligned.map { sc ->
                    val usedInScene = mutableSetOf<String>()
                    sc.copy(
                        assets = sc.assets.map { req ->
                            val projectMatch = if (req.role == AssetRole.BACKGROUND && state.talkingHeadUri != null) {
                                null
                            } else ProjectAssetsPackStore.matchProjectAssetForScene(
                                projectAssets = projectPack,
                                sceneId = sc.id,
                                role = req.role,
                                sceneLine = sc.line,
                                promptHint = req.promptToUser,
                                excludeUris = usedInScene
                            )
                            val match = projectMatch
                                ?: if (req.role == AssetRole.BACKGROUND && state.talkingHeadUri != null) {
                                    null
                                } else AssetVaultStore.findBestMatch(vault, req.role, req.promptToUser)
                                    ?: StarterPaperPack.matchVaultAsset(vault, req.role, "${sc.line} ${req.promptToUser}")
                            if (req.role == AssetRole.BACKGROUND && state.talkingHeadUri != null) {
                                req.copy(importedUri = state.talkingHeadUri, mediaKind = com.sarim.smotion.model.MediaKind.VIDEO_CLIP)
                            } else if (projectMatch != null) {
                                usedInScene.add(projectMatch.uriString)
                                autoMatched++
                                val wordEnterMs = ProjectAssetsPackStore.computeSpokenWordEnterDelayMs(projectMatch, sc)
                                req.copy(
                                    promptToUser = projectMatch.label,
                                    importedUri = Uri.parse(projectMatch.uriString),
                                    mediaKind = projectMatch.mediaKind,
                                    fromVault = true,
                                    skipped = false,
                                    enterDelayMs = wordEnterMs
                                )
                            } else if (req.role == AssetRole.BACKGROUND && state.collageKitEnabled) {
                                // Paper Collage Studio Look: the procedural paper world IS the background.
                                req.copy(skipped = true)
                            } else if (match != null) {
                                autoMatched++
                                req.copy(
                                    importedUri = Uri.parse(match.uriString),
                                    mediaKind = match.mediaKind,
                                    fromVault = true
                                )
                            } else req
                        }
                    )
                }

                // v15.7.1 Auto-attach narration-matched GIFs & PROP_OVERLAY assets from project pack + Vault
                val (gifMatchedScenes, gifAutoCount) = ProjectAssetsPackStore.attachNarrationGifsAndPropsToScenes(
                    scenes = vaultMatched,
                    projectAssets = projectPack,
                    vaultAssets = vault
                )
                autoMatched += gifAutoCount

                // Layer stack automation: every extra Starter Pack subject the line names becomes its own layer.
                val layered = gifMatchedScenes.map { sc ->
                    val usedUris = sc.assets.mapNotNull { it.importedUri?.toString() }.toSet()
                    val extras = StarterPaperPack.itemsForScript(sc.line)
                        .mapNotNull { item -> vault.firstOrNull { it.label == StarterPaperPack.LABEL_PREFIX + item.name } }
                        .filter { it.uriString !in usedUris }
                        .take(2)
                        .mapIndexed { i, va ->
                            AssetRequirement(
                                assetId = "scene_${sc.id}_layer_${i + 2}",
                                sceneId = sc.id,
                                role = AssetRole.MAIN_SUBJECT,
                                promptToUser = va.label.removePrefix(StarterPaperPack.LABEL_PREFIX),
                                mediaHint = "photo or PNG cutout",
                                importedUri = Uri.parse(va.uriString),
                                mediaKind = va.mediaKind,
                                fromVault = true
                            )
                        }
                    if (extras.isEmpty()) sc else sc.copy(assets = sc.assets + extras)
                }

                var autoApiFilled = 0
                val finalScenes = if (state.fullAutoPilotEnabled) {
                    val (filled, count) = autoFillScenesWithAllApis(
                        ctx = ctx,
                        scenes = layered,
                        keys = keys,
                        autoCutoutForeground = state.autoConvertImportsToTornPng,
                        useAiCutout = state.autoPngUseAiCutout,
                        cutoutSensitivity = state.autoPngSensitivity,
                        onProgress = { msg -> _ui.update { it.copy(plannerStatus = "Auto-Pilot 3/4: $msg") } }
                    )
                    autoApiFilled = count
                    filled
                } else {
                    layered
                }.mapIndexed { idx, sc ->
                    val s1 = if (!state.globalCaptionsEnabled) sc.copy(style = sc.style.copy(showCaptions = false)) else sc
                    val s2 = if (state.hideSourceCitationsByDefault) s1.copy(sourceCitation = "") else s1
                    if (state.stylePreset == CreatorStylePreset.CINEMATIC_AE_EDITORIAL &&
                        !s2.guidedComicPanelPan &&
                        s2.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
                    ) {
                        val aeTr = listOf(
                            SceneTransitionType.AE_LIGHT_LEAK_WIPE,
                            SceneTransitionType.AE_RADIAL_SPIN_BLUR,
                            SceneTransitionType.AE_WHIP_BLUR_PAN
                        )
                        val aeCam = listOf(
                            CameraMotionPreset.PAN_LEFT_RIGHT,
                            CameraMotionPreset.ZOOM_IN,
                            CameraMotionPreset.PAN_RIGHT_LEFT,
                            CameraMotionPreset.ZOOM_OUT
                        )
                        s2.copy(
                            transitionType = aeTr[idx % aeTr.size],
                            cameraMotion = aeCam[idx % aeCam.size],
                            assets = s2.assets.map { a ->
                                if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                            },
                            style = s2.style.copy(
                                cinematicAeMode = true,
                                aeForegroundBokeh = true,
                                aeGlowingEditorialType = true,
                                aeSubjectColorMatch = true,
                                rackFocusDof = true,
                                pureCutoutMode = true,
                                polaroidPinboardString = false,
                                stopMotionFps = 0
                            )
                        )
                    } else if (autoTpl != null && ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(autoTpl.theme)) {
                        s2.copy(
                            assets = s2.assets.map { a ->
                                if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                            },
                            style = s2.style.copy(
                                stopMotionFps = 0,
                                stopMotionPaperCycle = false,
                                paperDioramaPreset = "NONE",
                                polaroidPinboardString = false
                            )
                        )
                    } else s2
                }

                val statusSummary = buildString {
                    append(result.note)
                    append(autoVoiceTag)
                    if (autoMatched > 0) append(" • $autoMatched Vault")
                    if (autoApiFilled > 0) append(" • $autoApiFilled Auto-Filled")
                    val missing = finalScenes.sumOf { sc -> sc.assets.count { !it.isResolved && it.role != AssetRole.PROP_OVERLAY } }
                    if (state.fullAutoPilotEnabled && missing > 0) append(" • $missing slot(s) need your pick")
                }
                SmotionLogStore.i("AutoPilot", "Plan done: ${finalScenes.size} scenes. $statusSummary")

                var activeBgmUri = state.bgmUri
                var activeBgmName = state.bgmName
                val isAutoManagedBgm = activeBgmUri == null || (activeBgmName?.startsWith("Auto BGM:") == true)
                if (isAutoManagedBgm && state.bgmGain > 0.02f) {
                    // Always attach topic-matched hooking BGM (10 genres, offline-guaranteed).
                    val moodId = AudioPackManager.recommendTrackIdForScript("${result.plan.title} ${state.scriptText}")
                    val catalog = AudioPackManager.getCatalog(ctx)
                    val track = catalog.firstOrNull { it.id == moodId } ?: catalog.first()
                    runCatching { AudioPackManager.downloadOrGenerateTrack(ctx, track) }
                        .onSuccess {
                            activeBgmUri = it
                            activeBgmName = "Auto BGM: ${track.title}"
                            SmotionLogStore.i("AutoPilot", "Attached mood BGM: ${track.title}")
                        }
                        .onFailure { SmotionLogStore.w("AutoPilot", "Auto BGM failed", it) }
                }
                val autoBeatGrid = activeBgmUri?.let { uri ->
                    runCatching { withContext(Dispatchers.IO) { BeatGrid.analyze(ctx, uri) } }.getOrNull()
                } ?: state.beatGrid
                val autoRetentionReport = AutoVfxDirector.auditRetentionPacing(finalScenes)

                _ui.update {
                    it.copy(
                        isPlanning = false,
                        projectTitle = it.projectTitle.trim().takeIf { cur ->
                            cur.isNotBlank() &&
                                !cur.equals("New Episode", ignoreCase = true) &&
                                !cur.equals("What, If and Why?", ignoreCase = true) &&
                                !cur.equals("What, If and Why? Documentary", ignoreCase = true) &&
                                !cur.equals("Untitled", ignoreCase = true)
                        } ?: result.plan.title,
                        theme = autoTpl?.theme ?: it.theme,
                        stylePreset = autoTpl?.theme?.let { t -> creatorPresetForTheme(t) } ?: it.stylePreset,
                        colorGrade = autoTpl?.colorGrade ?: it.colorGrade,
                        captionStyle = autoTpl?.captionStyle ?: it.captionStyle,
                        posterize12Fps = autoTpl?.posterize12Fps ?: it.posterize12Fps,
                        filmGrainVignette = autoTpl?.filmGrain ?: it.filmGrainVignette,
                        enablePaperTearHook = if (autoTpl?.id == "comic_panel_pop" || (autoTpl != null && ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(autoTpl.theme))) false else it.enablePaperTearHook,
                        activeAutoTemplateName = autoTpl?.label ?: it.activeAutoTemplateName,
                        voiceoverUri = activeVoiceUri,
                        voiceoverName = activeVoiceName,
                        voiceoverDurationMs = activeVoiceDur,
                        bgmUri = activeBgmUri,
                        bgmName = activeBgmName,
                        beatGrid = autoBeatGrid,
                        vaultAssets = vault,
                        vaultAutoMatchedCount = autoMatched,
                        retentionAuditReport = autoRetentionReport,
                        plannerStatus = statusSummary,
                        scenes = finalScenes,
                        activeSceneIndex = 0,
                        activeAssetSlotIndex = 0,
                        stage = WorkflowStage.SCENE_DIRECTOR
                    )
                }
                refreshWaveform(activeVoiceUri)
                autoSave()
                refreshLivePreview()
            } catch (t: Throwable) {
                SmotionLogStore.e("AutoPilot", "Script analysis / Auto-Pilot failed", t)
                _ui.update {
                    it.copy(isPlanning = false, errorMessage = "Script analysis failed: ${t.message}")
                }
            }
        }
    }

    fun selectScene(index: Int) {
        if (index !in _ui.value.scenes.indices) return
        stopPreviewPlayback()
        val targetScene = _ui.value.scenes[index]
        val nextUnresolved = targetScene.assets.indexOfFirst { !it.isResolved }.coerceAtLeast(0)
        val targetSlot = targetScene.assets.getOrNull(nextUnresolved)
        val nextPrompt = targetSlot?.promptToUser?.ifBlank { "${targetScene.headline} ${targetScene.surroundings}".trim() } ?: targetScene.headline
        _ui.update {
            it.copy(
                aiImagePromptDraft = nextPrompt,
                activeSceneIndex = index,
                activeAssetSlotIndex = nextUnresolved,
                errorMessage = null
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun selectAssetSlot(slotIndex: Int) {
        val scene = _ui.value.scenes.getOrNull(_ui.value.activeSceneIndex) ?: return
        if (slotIndex in scene.assets.indices) {
            val slot = scene.assets[slotIndex]
            val defaultPrompt = slot.promptToUser.ifBlank { "${scene.headline} ${scene.surroundings}".trim() }
            _ui.update { it.copy(activeAssetSlotIndex = slotIndex, aiImagePromptDraft = defaultPrompt) }
        }
    }

    fun attachMediaToActiveSlot(uri: Uri, skipAutoConvert: Boolean = false) {
        val ctx = getApplication<Application>()
        try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Throwable) {}
        val state = _ui.value
        val sIdx = state.activeSceneIndex
        val scene = state.scenes.getOrNull(sIdx) ?: return
        val aIdx = state.activeAssetSlotIndex
        if (aIdx !in scene.assets.indices) return

        val kind = MediaLayerDecoder.detectMediaKind(ctx, uri)
        val slot = scene.assets[aIdx]
        val displayName = queryDisplayName(uri) ?: slot.role.label
        val shouldAutoPng = !skipAutoConvert &&
            state.autoConvertImportsToTornPng &&
            kind == MediaKind.IMAGE &&
            slot.role != AssetRole.BACKGROUND

        if (shouldAutoPng) {
            viewModelScope.launch(Dispatchers.IO) {
                _ui.update { it.copy(plannerStatus = "Converting image to Auto-PNG + Torn Paper cutout...") }
                val rawBmp = MediaLayerDecoder.decodeScaledBitmap(ctx, uri, 1600)
                val convertedUri = if (rawBmp != null) {
                    val saved = runCatching {
                        val tornBmp = StickerCutoutProcessor.makeAutoPngTornPaperWithAi(
                            source = rawBmp,
                            useAiSegmentation = state.autoPngUseAiCutout,
                            autoRemoveBg = slot.removeLightBackground,
                            sensitivity = state.autoPngSensitivity,
                            addTornPaperEffect = true,
                            erasedPoints = emptyList(),
                            seed = scene.id + aIdx * 7
                        )
                        val out = StickerCutoutProcessor.saveAutoPngToVaultFile(ctx, tornBmp, displayName)
                        if (tornBmp !== rawBmp) tornBmp.recycle()
                        out
                    }.onFailure { SmotionLogStore.w("AutoPNG", "Torn-paper conversion failed; attaching original image", it) }
                        .getOrNull()
                    rawBmp.recycle()
                    saved ?: uri
                } else uri

                val updatedVault = AssetVaultStore.saveAssetToVault(
                    context = ctx,
                    label = "$displayName (Torn PNG)",
                    role = slot.role,
                    uriString = convertedUri.toString(),
                    mediaKind = MediaKind.IMAGE,
                    promptHint = "${scene.headline} ${slot.promptToUser} torn paper png"
                )
                val latestState = _ui.value
                val latestScene = latestState.scenes.getOrNull(sIdx) ?: return@launch
                if (aIdx !in latestScene.assets.indices) return@launch
                val updatedAssets = latestScene.assets.toMutableList()
                updatedAssets[aIdx] = updatedAssets[aIdx].copy(
                    importedUri = convertedUri,
                    mediaKind = MediaKind.IMAGE,
                    useStickerCutout = false,
                    skipped = false
                )
                val nextSlot = updatedAssets.indexOfFirst { !it.isResolved }.let { if (it >= 0) it else aIdx }
                _ui.update {
                    it.copy(
                        vaultAssets = updatedVault,
                        vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx),
                        plannerStatus = "Auto-converted to Torn Paper PNG & saved to Vault!"
                    )
                }
                updateSceneAt(sIdx, latestScene.copy(assets = updatedAssets), nextSlot)
            }
            return
        }

        val updatedVault = AssetVaultStore.saveAssetToVault(
            context = ctx,
            label = displayName,
            role = slot.role,
            uriString = uri.toString(),
            mediaKind = kind,
            promptHint = "${scene.headline} ${slot.promptToUser}"
        )
        _ui.update {
            it.copy(
                vaultAssets = updatedVault,
                vaultStorageMb = AssetVaultStore.computeVaultStorageMb(ctx)
            )
        }
        val updatedAssets = scene.assets.toMutableList()
        updatedAssets[aIdx] = updatedAssets[aIdx].copy(
            importedUri = uri,
            mediaKind = kind,
            useStickerCutout = if (skipAutoConvert) false else updatedAssets[aIdx].useStickerCutout,
            skipped = false
        )
        val nextSlot = updatedAssets.indexOfFirst { !it.isResolved }.let { if (it >= 0) it else aIdx }
        updateSceneAt(sIdx, scene.copy(assets = updatedAssets), nextSlot)
    }

    fun skipActiveSlot() {
        val state = _ui.value
        val sIdx = state.activeSceneIndex
        val scene = state.scenes.getOrNull(sIdx) ?: return
        val aIdx = state.activeAssetSlotIndex
        if (aIdx !in scene.assets.indices) return

        val updatedAssets = scene.assets.toMutableList()
        updatedAssets[aIdx] = updatedAssets[aIdx].copy(importedUri = null, skipped = true)
        val nextSlot = updatedAssets.indexOfFirst { !it.isResolved }.let { if (it >= 0) it else aIdx }
        updateSceneAt(sIdx, scene.copy(assets = updatedAssets), nextSlot)
    }

    fun toggleSlotCutout(slotIndex: Int, enabled: Boolean) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        if (slotIndex !in scene.assets.indices) return
        val list = scene.assets.toMutableList()
        list[slotIndex] = list[slotIndex].copy(useStickerCutout = enabled)
        updateSceneAt(sIdx, scene.copy(assets = list))
    }

    fun toggleSlotBgRemoval(slotIndex: Int, enabled: Boolean) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        if (slotIndex !in scene.assets.indices) return
        val list = scene.assets.toMutableList()
        list[slotIndex] = list[slotIndex].copy(removeLightBackground = enabled)
        updateSceneAt(sIdx, scene.copy(assets = list))
    }

    fun addManualPropSlot() {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val newReq = AssetRequirement(
            assetId = "scene_${scene.id}_extra_${System.currentTimeMillis()}",
            sceneId = scene.id,
            role = AssetRole.PROP_OVERLAY,
            promptToUser = "Extra prop, sticker, or motion GIF for Scene ${scene.id}",
            mediaHint = "image / GIF / clip",
            enterDelayMs = 0L
        )
        val updated = scene.assets + newReq
        updateSceneAt(sIdx, scene.copy(assets = updated), updated.lastIndex)
    }

    /** Layer stack z-order: moves the active slot one step back (-1) or forward (+1). First main subject = hero. */
    fun moveActiveSlot(delta: Int) {
        val st = _ui.value
        val sIdx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(sIdx) ?: return
        val from = st.activeAssetSlotIndex
        val to = from + delta
        if (from !in scene.assets.indices || to !in scene.assets.indices) return
        pushUndoSnapshot(st.scenes)
        val list = scene.assets.toMutableList()
        list.add(to, list.removeAt(from))
        updateSceneAt(sIdx, scene.copy(assets = list), to)
    }

    /** Adds another main-subject layer to stack on top of the hero (e.g. a second character). */
    /** Per-scene look picker: "AUTO" or a CollageMotionKit.Look name. */
    fun setActiveSceneLook(look: String) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        updateSceneAt(sIdx, scene.copy(style = scene.style.copy(collageLook = look)))
    }

    fun addSubjectLayerSlot() {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val layerNum = scene.assets.count { it.role == AssetRole.MAIN_SUBJECT } + 1
        val newReq = AssetRequirement(
            assetId = "scene_${scene.id}_layer_${System.currentTimeMillis()}",
            sceneId = scene.id,
            role = AssetRole.MAIN_SUBJECT,
            promptToUser = "${scene.headline} — layer $layerNum".trim(),
            mediaHint = "photo or PNG cutout"
        )
        val updated = scene.assets + newReq
        updateSceneAt(sIdx, scene.copy(assets = updated), updated.lastIndex)
        _ui.update { it.copy(aiImagePromptDraft = newReq.promptToUser) }
    }

    fun removeAssetSlot(slotIndex: Int) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        if (slotIndex !in scene.assets.indices || scene.assets.size <= 1) return
        val updated = scene.assets.filterIndexed { i, _ -> i != slotIndex }
        val nextSlot = _ui.value.activeAssetSlotIndex.coerceAtMost(updated.lastIndex)
        updateSceneAt(sIdx, scene.copy(assets = updated), nextSlot)
    }

    fun editActiveScene(
        headline: String? = null,
        line: String? = null,
        animation: MotionPreset? = null,
        graphicOverlay: VoxGraphicOverlay? = null,
        graphicCalloutText: String? = null,
        sourceCitation: String? = null,
        sfxCue: SceneSfxCue? = null,
        bgDim: Float? = null,
        subjectScale: Float? = null,
        subjectOffsetY: Float? = null,
        durationDeltaMs: Long? = null
    ) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val newLine = line ?: scene.line
        val newEndMs = if (durationDeltaMs != null) {
            (scene.endMs + durationDeltaMs).coerceAtLeast(scene.startMs + 800L)
        } else {
            scene.endMs
        }
        val newWords = if (line != null || durationDeltaMs != null) {
            VoiceoverAligner.buildWordTimings(newLine, scene.startMs, newEndMs)
        } else {
            scene.words
        }
        val updated = scene.copy(
            headline = headline ?: scene.headline,
            line = newLine,
            animation = animation ?: scene.animation,
            graphicOverlay = graphicOverlay ?: scene.graphicOverlay,
            graphicCalloutText = graphicCalloutText ?: scene.graphicCalloutText,
            sourceCitation = sourceCitation ?: scene.sourceCitation,
            sfxCue = sfxCue ?: scene.sfxCue,
            endMs = newEndMs,
            words = newWords,
            style = scene.style.copy(
                backgroundDim = bgDim ?: scene.style.backgroundDim,
                subjectScale = subjectScale ?: scene.style.subjectScale,
                subjectOffsetY = subjectOffsetY ?: scene.style.subjectOffsetY
            )
        )
        val isSliderOnly = headline == null && line == null && animation == null &&
            graphicOverlay == null && graphicCalloutText == null && sourceCitation == null &&
            sfxCue == null && durationDeltaMs == null &&
            (bgDim != null || subjectScale != null || subjectOffsetY != null)
        updateSceneAt(sIdx, updated, continuousEdit = isSliderOnly)
    }

    fun updateActiveSceneStyle(
        continuousEdit: Boolean = false,
        transform: (SceneStyleConfig) -> SceneStyleConfig
    ) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        updateSceneAt(sIdx, scene.copy(style = transform(scene.style)), continuousEdit = continuousEdit)
    }

    fun addCustomTextOverlay() {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val nextNum = scene.customTextOverlays.size + 1
        val newItem = CustomTextOverlay(
            id = "txt_${System.currentTimeMillis()}_$nextNum",
            text = "TEXT LABEL $nextNum",
            x = 0.5f,
            y = (0.28f + (nextNum % 4) * 0.14f).coerceIn(0.18f, 0.78f),
            scale = 1.0f,
            rotationDeg = if (nextNum % 2 == 0) -2f else 2f,
            style = "TORN_PAPER"
        )
        updateSceneAt(sIdx, scene.copy(customTextOverlays = scene.customTextOverlays + newItem))
    }

    fun updateCustomTextOverlay(
        overlayId: String,
        continuousEdit: Boolean = false,
        transform: (CustomTextOverlay) -> CustomTextOverlay
    ) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val updatedList = scene.customTextOverlays.map { if (it.id == overlayId) transform(it) else it }
        updateSceneAt(sIdx, scene.copy(customTextOverlays = updatedList), continuousEdit = continuousEdit)
    }

    fun removeCustomTextOverlay(overlayId: String) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        updateSceneAt(sIdx, scene.copy(customTextOverlays = scene.customTextOverlays.filterNot { it.id == overlayId }))
    }

    fun resetActiveSceneLayout() {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val resetStyle = scene.style.copy(
            backgroundDim = 0.25f,
            subjectScale = 1.0f,
            subjectOffsetX = 0.0f,
            subjectOffsetY = 0.0f,
            subjectRotationDeg = 0.0f,
            propScale = 0.42f,
            headlineScale = 1.0f,
            headlineOffsetY = 0.0f,
            captionScale = 1.0f,
            captionOffsetY = 0.0f
        )
        val resetAssets = scene.assets.map { it.copy(offsetX = 0f, offsetY = 0f, scale = 1f, rotationDeg = 0f, enterDelayMs = -1L, exitAtMs = -1L) }
        updateSceneAt(st.activeSceneIndex, scene.copy(style = resetStyle, assets = resetAssets))
    }

    /**
     * v12.0.0 Sets per-asset entrance/exit timing (relative to scene start in ms; -1L = auto/full).
     */
    /**
     * v12.6.0 Feature #4: 1-Tap "Auto-Direct All Scenes" — runs the topic & script-aware Paper Director
     * across every scene in an existing/saved project without touching voiceover or imported pics/GIFs.
     */
    fun autoDirectAllScenesWithPaperAi() {
        val st = _ui.value
        if (st.scenes.isEmpty()) return
        pushUndoSnapshot(st.scenes)
        StickerCutoutProcessor.clearCache()

        val ctx = getApplication<Application>()
        val projectPack = ProjectAssetsPackStore.loadProjectAssets(ctx, st.activeProjectId)
            .ifEmpty { st.projectAssets }

        // Separate any Editorial Montage Intro scene so non-intro scenes align 1..N with s01/s02 filenames
        val introEntries = st.scenes.mapIndexedNotNull { idx, sc ->
            if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) idx to sc else null
        }
        val nonIntroScenes = st.scenes.filter { it.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }

        var reboundAssets = 0
        var timingSynced = 0
        var reboundNonIntro = nonIntroScenes.mapIndexed { nonIntroIdx, sc ->
            val narrativeSceneNum = nonIntroIdx + 1
            val usedInScene = mutableSetOf<String>()
            val fixedAssets = sc.assets.map { req ->
                val uriStr = req.importedUri?.toString().orEmpty()
                val isPackOrAutoAsset = req.importedUri == null || req.fromVault || uriStr.contains("/project_packs/")
                if (!isPackOrAutoAsset) {
                    usedInScene.add(uriStr)
                    val syncedDelay = ProjectAssetsPackStore.computeSpokenWordEnterDelayMsForSlot(req, sc)
                    if (syncedDelay != req.enterDelayMs) timingSynced++
                    req.copy(enterDelayMs = syncedDelay)
                } else if (projectPack.isNotEmpty()) {
                    val match = ProjectAssetsPackStore.matchProjectAssetForScene(
                        projectAssets = projectPack,
                        sceneId = narrativeSceneNum,
                        role = req.role,
                        sceneLine = sc.line,
                        promptHint = req.promptToUser,
                        excludeUris = usedInScene
                    )
                    if (match != null) {
                        usedInScene.add(match.uriString)
                        reboundAssets++
                        val wordEnterMs = ProjectAssetsPackStore.computeSpokenWordEnterDelayMs(match, sc)
                        timingSynced++
                        req.copy(
                            promptToUser = match.label,
                            importedUri = Uri.parse(match.uriString),
                            mediaKind = match.mediaKind,
                            fromVault = true,
                            skipped = false,
                            enterDelayMs = wordEnterMs
                        )
                    } else if (req.importedUri != null) {
                        usedInScene.add(uriStr)
                        val syncedDelay = ProjectAssetsPackStore.computeSpokenWordEnterDelayMsForSlot(req, sc)
                        if (syncedDelay != req.enterDelayMs) timingSynced++
                        req.copy(enterDelayMs = syncedDelay)
                    } else {
                        req
                    }
                } else if (req.importedUri != null) {
                    usedInScene.add(uriStr)
                    val syncedDelay = ProjectAssetsPackStore.computeSpokenWordEnterDelayMsForSlot(req, sc)
                    if (syncedDelay != req.enterDelayMs) timingSynced++
                    req.copy(enterDelayMs = syncedDelay)
                } else {
                    req
                }
            }
            sc.copy(assets = fixedAssets)
        }

        // v15.7.1 Auto-attach narration-matched GIFs & PROP_OVERLAY assets onto scenes missing one
        val (nonIntroWithGifs, gifRebound) = ProjectAssetsPackStore.attachNarrationGifsAndPropsToScenes(
            scenes = reboundNonIntro,
            projectAssets = projectPack,
            vaultAssets = st.vaultAssets
        )
        reboundNonIntro = nonIntroWithGifs
        reboundAssets += gifRebound

        // Prevent back-to-back repeated visuals across non-intro scenes
        var dedupFixes = 0
        if (projectPack.isNotEmpty() && reboundNonIntro.size >= 2) {
            val (guarded, fixes) = VoiceoverAligner.enforceNoRepeatVisuals(reboundNonIntro, projectPack)
            reboundNonIntro = guarded
            dedupFixes = fixes
        }

        // If Cinematic AE Editorial preset is active, ensure every non-intro scene is in AE mode with CLEAN_ALPHA cutouts
        val preparedNonIntro = if (st.stylePreset == CreatorStylePreset.CINEMATIC_AE_EDITORIAL) {
            reboundNonIntro.map { sc ->
                sc.copy(
                    assets = sc.assets.map { a ->
                        if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                    },
                    style = sc.style.copy(
                        cinematicAeMode = true,
                        aeForegroundBokeh = true,
                        aeGlowingEditorialType = true,
                        aeSubjectColorMatch = true,
                        rackFocusDof = true,
                        pureCutoutMode = true,
                        polaroidPinboardString = false,
                        stopMotionFps = 0
                    )
                )
            }
        } else reboundNonIntro

        // Run Topic & Script-Aware Paper AI (respecting CLEAN_ALPHA cutouts, hideAutoProp & AE Editorial mode)
        val rawDirectedNonIntro = com.sarim.smotion.ai.VoxDirectorPlaybook.directEntireTimelineWithScriptAi(
            scenes = preparedNonIntro,
            fullScript = st.scriptText,
            directorMode = st.playbookDirectorMode
        )
        // v16.1.4 Keep smooth digital Explainer styles crisp & 60fps after Auto-Direct runs
        val directedNonIntro = if (ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(st.theme)) {
            rawDirectedNonIntro.mapIndexed { idx, sc ->
                val cleanTr = if (com.sarim.smotion.render.TornPaperMotionRenderer.isTornTransition(sc.transitionType)) {
                    if (idx % 2 == 0) SceneTransitionType.CROSSFADE else SceneTransitionType.WHIP_PAN_SLIDE
                } else sc.transitionType
                sc.copy(
                    transitionType = cleanTr,
                    assets = sc.assets.map { a ->
                        if (a.role != AssetRole.BACKGROUND) a.copy(cutoutEdgeStyle = "CLEAN_ALPHA") else a
                    },
                    style = sc.style.copy(
                        stopMotionFps = 0,
                        stopMotionPaperCycle = false,
                        paperDioramaPreset = "NONE",
                        polaroidPinboardString = false
                    )
                )
            }
        } else rawDirectedNonIntro

        // Rebuild full scene list & refresh any saved Editorial Montage Intro (full title + freshly harvested assets)
        val fullProjectTitle = st.projectTitle.trim().take(120)
        val rebuilt = directedNonIntro.toMutableList()
        var introFixed = false
        for ((origIdx, intro) in introEntries.sortedBy { it.first }) {
            val harvested = EditorialMontageIntroRenderer.harvestUniqueVideoAssets(directedNonIntro, maxAssets = 10)
            val fixedHeadline = if (fullProjectTitle.isNotBlank() &&
                (intro.headline.isBlank() ||
                    (intro.headline.length < fullProjectTitle.length &&
                        fullProjectTitle.startsWith(intro.headline.trim(), ignoreCase = true)))
            ) {
                fullProjectTitle
            } else {
                intro.headline.ifBlank { fullProjectTitle.ifBlank { "SMOTION" } }
            }
            val oldIntroDur = (intro.endMs - intro.startMs).coerceAtLeast(1000L)
            val targetIntroDur = if (oldIntroDur >= 44_000L) 30_000L else oldIntroDur
            val repairedIntro = intro.copy(
                headline = fixedHeadline,
                endMs = intro.startMs + targetIntroDur,
                assets = if (harvested.isNotEmpty()) harvested else intro.assets,
                animation = MotionPreset.KEN_BURNS,
                transitionType = SceneTransitionType.CROSSFADE,
                cameraMotion = CameraMotionPreset.STATIC_LOCK
            )
            rebuilt.add(origIdx.coerceIn(0, rebuilt.size), repairedIntro)
            introFixed = true
        }
        val finalRebuilt = if (introFixed) reindexTimeline(rebuilt) else rebuilt

        val summaryBits = buildList {
            if (reboundAssets > 0) add("$reboundAssets assets matched")
            if (dedupFixes > 0) add("$dedupFixes repeats fixed")
            if (timingSynced > 0) add("timing synced")
            if (introFixed) add("intro repaired")
        }.joinToString(", ")

        _ui.update {
            it.copy(
                scenes = finalRebuilt,
                introDurationSec = if (introFixed && st.introDurationSec >= 44.0f) 30.0f else st.introDurationSec,
                projectAssets = projectPack,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = if (summaryBits.isNotBlank()) {
                    "🪄 Auto-Directed & repaired ${rebuilt.size} scenes ($summaryBits)!"
                } else {
                    "🪄 Auto-Directed & repaired all ${rebuilt.size} scenes with Paper AI!"
                }
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun setPlaybookDirectorMode(mode: com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode) {
        runCatching { playbookPrefs().edit().putString("director_mode", mode.key).apply() }
        _ui.update {
            it.copy(
                playbookDirectorMode = mode,
                plannerStatus = "Playbook Director Mode set to ${mode.label}"
            )
        }
    }

    fun applyPlaybookModeToTimeline(mode: com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode) {
        runCatching { playbookPrefs().edit().putString("director_mode", mode.key).apply() }
        _ui.update { it.copy(playbookDirectorMode = mode) }
        autoDirectAllScenesWithPaperAi()
    }

    fun auditAndUpgradeTimelineWithPlaybook(mode: com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode) {
        runCatching { playbookPrefs().edit().putString("director_mode", mode.key).apply() }
        _ui.update { it.copy(playbookDirectorMode = mode) }
        autoDirectAllScenesWithPaperAi()
        val afterDirect = _ui.value
        if (afterDirect.scenes.isEmpty()) return
        val (auditedScenes, fixes) = AutoVfxDirector.auditAndFixShotsBeforeRender(afterDirect.scenes)
        val report = AutoVfxDirector.auditRetentionPacing(auditedScenes)
        val pbAudit = com.sarim.smotion.ai.VoxDirectorPlaybook.auditTimelineWithPlaybook(auditedScenes, afterDirect.scriptText)
        _ui.update {
            it.copy(
                scenes = auditedScenes,
                retentionAuditReport = report,
                plannerStatus = "Playbook v15.6 (${mode.badge}) upgraded ${auditedScenes.size} scenes • Score ${pbAudit.totalScore}/100 (${pbAudit.grade})" +
                    if (fixes.isNotEmpty()) " • ${fixes.size} shot fix(es)" else ""
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun jumpToSceneFromPlaybook(index: Int) {
        val st = _ui.value
        if (index in st.scenes.indices) {
            _ui.update { it.copy(stage = WorkflowStage.SCENE_DIRECTOR) }
            selectScene(index)
        }
    }

    private fun playbookPrefs() =
        getApplication<Application>().getSharedPreferences("smotion_playbook_prefs_v15", Context.MODE_PRIVATE)

    private fun loadPlaybookPrefs() {
        runCatching {
            val sp = playbookPrefs()
            val mode = com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode.fromKey(
                sp.getString("director_mode", com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode.AUTO_SMART.key)
            )
            val foley = FoleySoundProfile.fromKey(sp.getString("foley_profile", FoleySoundProfile.NO_POP_SOUNDS.key))
            val rawProfiles = sp.getString("saved_profiles_json", null)
            val parsedProfiles = if (!rawProfiles.isNullOrBlank()) {
                kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString<List<SavedPlaybookProfile>>(rawProfiles)
            } else emptyList()
            _ui.update {
                it.copy(
                    playbookDirectorMode = mode,
                    foleySoundProfile = foley,
                    savedPlaybookProfiles = parsedProfiles
                )
            }
        }
    }

    fun setFoleySoundProfile(profile: FoleySoundProfile) {
        runCatching {
            playbookPrefs().edit().putString("foley_profile", profile.key).apply()
        }
        _ui.update {
            it.copy(
                foleySoundProfile = profile,
                plannerStatus = "Foley Sound Profile: ${profile.label}"
            )
        }
    }

    fun savePlaybookProfile(rawName: String) {
        val st = _ui.value
        val cleanName = rawName.trim().ifBlank { "My Profile #${st.savedPlaybookProfiles.size + 1}" }.take(28)
        val profile = SavedPlaybookProfile(
            id = "pb_${System.currentTimeMillis()}",
            name = cleanName,
            directorModeKey = st.playbookDirectorMode.key,
            foleyProfileKey = st.foleySoundProfile.key,
            captionStyleKey = st.captionStyle.key,
            aspectFormatName = st.aspectFormat.name,
            enableAutoSfx = st.enableAutoSfx
        )
        val updated = (st.savedPlaybookProfiles + profile).takeLast(12)
        runCatching {
            val json = kotlinx.serialization.json.Json.encodeToString(
                kotlinx.serialization.builtins.ListSerializer(SavedPlaybookProfile.serializer()),
                updated
            )
            playbookPrefs().edit().putString("saved_profiles_json", json).apply()
        }
        _ui.update {
            it.copy(
                savedPlaybookProfiles = updated,
                plannerStatus = "Saved Playbook Profile '$cleanName'"
            )
        }
    }

    fun applyPlaybookProfile(profileId: String) {
        val st = _ui.value
        val profile = st.savedPlaybookProfiles.firstOrNull { it.id == profileId } ?: return
        val mode = com.sarim.smotion.ai.VoxDirectorPlaybook.PlaybookDirectorMode.fromKey(profile.directorModeKey)
        val foley = FoleySoundProfile.fromKey(profile.foleyProfileKey)
        val capStyle = CaptionStylePreset.entries.firstOrNull { it.key == profile.captionStyleKey } ?: st.captionStyle
        val fmt = AspectFormat.entries.firstOrNull { it.name == profile.aspectFormatName } ?: st.aspectFormat
        runCatching {
            playbookPrefs().edit()
                .putString("director_mode", mode.key)
                .putString("foley_profile", foley.key)
                .apply()
        }
        _ui.update {
            it.copy(
                playbookDirectorMode = mode,
                foleySoundProfile = foley,
                captionStyle = capStyle,
                aspectFormat = fmt,
                enableAutoSfx = profile.enableAutoSfx,
                plannerStatus = "Applied Playbook Profile '${profile.name}' (${mode.badge} • ${foley.label})"
            )
        }
        if (st.scenes.isNotEmpty()) {
            autoDirectAllScenesWithPaperAi()
        }
    }

    fun deletePlaybookProfile(profileId: String) {
        val updated = _ui.value.savedPlaybookProfiles.filterNot { it.id == profileId }
        runCatching {
            val json = kotlinx.serialization.json.Json.encodeToString(
                kotlinx.serialization.builtins.ListSerializer(SavedPlaybookProfile.serializer()),
                updated
            )
            playbookPrefs().edit().putString("saved_profiles_json", json).apply()
        }
        _ui.update { it.copy(savedPlaybookProfiles = updated) }
    }

    fun applyContinuityLocksToTimeline() {
        val st = _ui.value
        if (st.scenes.isEmpty()) return
        val warnings = com.sarim.smotion.ai.VoxDirectorPlaybook.auditStoryContinuity(st.scenes, st.scriptText)
        if (warnings.isEmpty()) {
            _ui.update { it.copy(plannerStatus = "Story & visual continuity already looks clean!") }
            return
        }
        pushUndoSnapshot(st.scenes)
        val locked = com.sarim.smotion.ai.VoxDirectorPlaybook.applyContinuityLocksToScenes(st.scenes, warnings)
        _ui.update {
            it.copy(
                scenes = locked,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Applied ${warnings.size} Story Continuity Lock(s) to scene prompts!"
            )
        }
        autoSave()
    }

    /**
     * v15.5.0 1-Tap Auto-Split Long Scenes (>maxDurationMs) at natural clause boundaries
     * with proportional word-timing distribution for crisp Shorts pacing.
     */
    fun autoSplitLongScenes(maxDurationMs: Long = 5000L) {
        val st = _ui.value
        if (st.scenes.isEmpty()) return
        var current = st.scenes
        var splitsDone = 0

        // v16.2.1: Strictly split ONLY at real sentence boundaries (.!?।) — never chop a single sentence into 1-2s fragments!
        repeat(4) {
            var passSplits = 0
            val nextPass = mutableListOf<SceneBeat>()
            for (sc in current) {
                val dur = sc.endMs - sc.startMs
                val sentences = sc.line.trim()
                    .split(Regex("""(?<=[.!?।])\s+"""))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO || dur <= maxDurationMs || sentences.size < 2) {
                    nextPass += sc
                    continue
                }
                val halfSent = (sentences.size / 2).coerceAtLeast(1)
                val leftLine = sentences.take(halfSent).joinToString(" ").trim()
                val rightLine = sentences.drop(halfSent).joinToString(" ").trim()
                if (leftLine.isBlank() || rightLine.isBlank()) {
                    nextPass += sc
                    continue
                }
                val tokens = sc.line.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
                val splitAt = leftLine.split(Regex("""\s+""")).count { it.isNotBlank() }.coerceIn(1, (tokens.size - 1).coerceAtLeast(1))

                // Prefer exact voice-synced word timestamp when available so we never cut mid-word
                val wordAnchorMs = if (sc.words.size >= tokens.size && splitAt in sc.words.indices) {
                    sc.words[splitAt].startMs
                } else if (sc.words.size >= 4) {
                    val wIdx = ((splitAt.toFloat() / tokens.size.toFloat()) * sc.words.size).toInt().coerceIn(1, sc.words.lastIndex)
                    sc.words[wIdx].startMs
                } else null
                val ratio = (splitAt.toFloat() / tokens.size.toFloat()).coerceIn(0.32f, 0.68f)
                val rawMidMs = wordAnchorMs ?: (sc.startMs + (dur * ratio).toLong())
                val midMs = rawMidMs.coerceIn(sc.startMs + 950L, sc.endMs - 950L)

                val leftWords = if (sc.words.isNotEmpty()) {
                    sc.words.filter { it.startMs < midMs }.ifEmpty { sc.words.take(splitAt) }
                } else emptyList()
                val rightWords = if (sc.words.isNotEmpty()) {
                    sc.words.filter { it.startMs >= midMs }.ifEmpty { sc.words.drop(leftWords.size) }
                } else emptyList()

                val leftHeadline = sc.headline.ifBlank { leftLine.split(" ").take(4).joinToString(" ").uppercase() }
                val rightHeadline = rightLine.split(" ").take(4).joinToString(" ").trimEnd('.', ',', ';', ':').uppercase()

                val leftScene = sc.copy(
                    line = leftLine,
                    headline = leftHeadline,
                    endMs = midMs,
                    words = leftWords,
                    style = sc.style.copy(
                        emphasizedWords = com.sarim.smotion.ai.VoxDirectorPlaybook.inferEmphasizedWords(leftLine, leftHeadline)
                    )
                )
                val rightScene = sc.copy(
                    line = rightLine,
                    headline = rightHeadline,
                    startMs = midMs,
                    words = rightWords,
                    style = sc.style.copy(
                        emphasizedWords = com.sarim.smotion.ai.VoxDirectorPlaybook.inferEmphasizedWords(rightLine, rightHeadline)
                    )
                )
                nextPass += leftScene
                nextPass += rightScene
                passSplits++
                splitsDone++
            }
            current = nextPass
            if (passSplits == 0) return@repeat
        }
        val splitResult = current

        if (splitsDone == 0) {
            _ui.update { it.copy(plannerStatus = "All scenes are already under ${maxDurationMs / 1000L}s — pacing is tight!") }
            return
        }
        pushUndoSnapshot(st.scenes)
        val reindexed = reindexTimeline(splitResult)
        val report = AutoVfxDirector.auditRetentionPacing(reindexed)
        _ui.update {
            it.copy(
                scenes = reindexed,
                retentionAuditReport = report,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                plannerStatus = "Split $splitsDone long scene(s) into ${reindexed.size} crisp beats!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun setAssetTiming(assetId: String, enterDelayMs: Long, exitAtMs: Long) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(600L)
        val prevAsset = scene.assets.firstOrNull { it.assetId == assetId }
        val safeEnter = if (enterDelayMs < 0L) -1L else enterDelayMs.coerceIn(0L, sceneDur - 120L)
        val safeExit = if (exitAtMs < 0L) -1L else exitAtMs.coerceIn((safeEnter.coerceAtLeast(0L) + 180L), sceneDur)
        if (safeEnter < 0L && safeExit < 0L) {
            manualTimedAssetIds.remove(assetId)
        } else {
            manualTimedAssetIds.add(assetId)
        }
        val updatedAssets = scene.assets.map { a ->
            if (a.assetId == assetId) a.copy(enterDelayMs = safeEnter, exitAtMs = safeExit) else a
        }
        val focusMs = when {
            prevAsset != null && safeEnter != prevAsset.enterDelayMs && safeEnter >= 0L -> safeEnter
            prevAsset != null && safeExit != prevAsset.exitAtMs && safeExit > 0L -> safeExit
            safeEnter >= 0L -> safeEnter
            else -> null
        }
        if (focusMs != null) {
            val newProg = (focusMs.toFloat() / sceneDur.toFloat()).coerceIn(0f, 0.99f)
            _ui.update { it.copy(previewProgress = newProg) }
        }
        updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets))
    }

    /** v12.2.0 Feature #2: 1-Tap Offline ML Kit Background Removal directly on any scene asset */
    fun removeBgForSceneAsset(assetId: String) {
        val st = _ui.value
        val sIdx = st.activeSceneIndex
        val scene = st.scenes.getOrNull(sIdx) ?: return
        val target = scene.assets.firstOrNull { it.assetId == assetId } ?: return
        val srcUri = target.importedUri ?: return
        viewModelScope.launch {
            _ui.update { it.copy(plannerStatus = "✂️ Removing background offline (ML Kit)...") }
            val savedUri = withContext(Dispatchers.Default) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val rawBmp = ctx.contentResolver.openInputStream(srcUri)?.use { ins ->
                        android.graphics.BitmapFactory.decodeStream(ins)
                    } ?: return@runCatching null
                    val fg = MlKitSubjectCutoutEngine.extractForegroundOrNull(rawBmp)
                    if (fg == null) {
                        if (!rawBmp.isRecycled) rawBmp.recycle()
                        return@runCatching null
                    }
                    val dir = java.io.File(ctx.cacheDir, "cutouts").apply { mkdirs() }
                    val outFile = java.io.File(dir, "cut_${assetId}_${System.currentTimeMillis()}.png")
                    java.io.FileOutputStream(outFile).use { fos ->
                        fg.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
                    }
                    if (!fg.isRecycled) fg.recycle()
                    if (rawBmp !== fg && !rawBmp.isRecycled) rawBmp.recycle()
                    Uri.fromFile(outFile)
                }.getOrNull()
            }
            if (savedUri != null) {
                val curSt = _ui.value
                val curScene = curSt.scenes.getOrNull(sIdx) ?: return@launch
                val updatedAssets = curScene.assets.map { a ->
                    if (a.assetId == assetId) {
                        a.copy(
                            importedUri = savedUri,
                            useStickerCutout = false,
                            cutoutEdgeStyle = "CLEAN_ALPHA"
                        )
                    } else a
                }
                updateSceneAt(sIdx, curScene.copy(assets = updatedAssets))
                _ui.update { it.copy(plannerStatus = "✅ Background removed! Floating 3D cutout ready.") }
            } else {
                _ui.update { it.copy(plannerStatus = "⚠️ Could not segment subject — try a clearer photo.") }
            }
        }
    }

    /** v12.2.0 Feature #2: Switch cutout edge style ("CLEAN_ALPHA", "THIN_WHITE_DIECUT", "TORN_PAPER") */
    fun setAssetCutoutEdgeStyle(assetId: String, edgeStyle: String) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val updatedAssets = scene.assets.map { a ->
            if (a.assetId == assetId) {
                a.copy(
                    cutoutEdgeStyle = edgeStyle,
                    useStickerCutout = edgeStyle != "CLEAN_ALPHA"
                )
            } else a
        }
        updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets))
    }

    /** v13.9.0 Switch per-asset animation choreography preset ("AUTO", "SLAP_DOWN", "PEEL_SLIDE", etc.) */
    fun setAssetAnimation(assetId: String, animStyle: String) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val updatedAssets = scene.assets.map { a ->
            if (a.assetId == assetId) a.copy(assetAnimation = animStyle) else a
        }
        updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets))
    }

    /** v13.3.0 1-Tap Clear Auto-Graphic: hides forced fallback cartoon prop and clears procedural overlays/boards/diagrams */
    fun clearActiveSceneAutoGraphics() {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        updateSceneAt(
            st.activeSceneIndex,
            scene.copy(
                graphicOverlay = VoxGraphicOverlay.NONE,
                boardSurface = BoardSurface.NONE,
                scienceDiagram = ScienceDiagramType.NONE,
                style = scene.style.copy(
                    hideAutoProp = true,
                    paperDioramaPreset = "NONE",
                    cutoutAmbientProp = "NONE",
                    pureCutoutMode = true
                )
            )
        )
        _ui.update { it.copy(plannerStatus = "Cleared auto-graphic & fallback prop on Scene ${scene.id}.") }
    }

    /** v12.2.0 Feature #4: Append alternate pose frame URI (up to 3) for 2-3 frame talking/action cutout swap */
    fun addAltPoseFrameForAsset(assetId: String, uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val updatedAssets = scene.assets.map { a ->
            if (a.assetId == assetId) {
                val next = (a.altFrameUris + uri.toString()).distinct().take(3)
                a.copy(altFrameUris = next)
            } else a
        }
        updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets))
        _ui.update { it.copy(plannerStatus = "🎭 Added pose frame! Cutout will animate between poses.") }
    }

    fun clearAltPoseFramesForAsset(assetId: String) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val updatedAssets = scene.assets.map { a ->
            if (a.assetId == assetId) a.copy(altFrameUris = emptyList()) else a
        }
        updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets))
    }

    /** v12.2.0 Feature #5: Save, apply, & delete named "My Channel Look" style presets across projects */
    private fun loadCustomStylePresets() {
        val raw = prefs.getString("custom_style_presets_v1", null) ?: return
        val parsed = runCatching {
            customStyleJson.decodeFromString<List<CustomStylePreset>>(raw)
        }.getOrDefault(emptyList())
        _ui.update { it.copy(customStylePresets = parsed) }
    }

    private fun persistCustomStylePresets(list: List<CustomStylePreset>) {
        val encoded = runCatching { customStyleJson.encodeToString(list) }.getOrNull() ?: return
        prefs.edit().putString("custom_style_presets_v1", encoded).apply()
    }

    fun saveCurrentStyleAsPreset(rawName: String) {
        val st = _ui.value
        val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
        val cleanName = rawName.trim().ifBlank { "My Look #${st.customStylePresets.size + 1}" }.take(26)
        val newPreset = CustomStylePreset(
            id = "look_${System.currentTimeMillis()}",
            name = cleanName,
            style = scene.style
        )
        val updated = (st.customStylePresets + newPreset).takeLast(12)
        persistCustomStylePresets(updated)
        _ui.update { it.copy(customStylePresets = updated, plannerStatus = "🎨 Saved look '$cleanName'") }
    }

    fun applyCustomStylePreset(presetId: String) {
        val st = _ui.value
        val preset = st.customStylePresets.firstOrNull { it.id == presetId } ?: return
        updateActiveSceneStyle(continuousEdit = false) { preset.style }
        _ui.update { it.copy(plannerStatus = "🎨 Applied saved look '${preset.name}'") }
    }

    fun deleteCustomStylePreset(presetId: String) {
        val st = _ui.value
        val updated = st.customStylePresets.filterNot { it.id == presetId }
        persistCustomStylePresets(updated)
        _ui.update { it.copy(customStylePresets = updated) }
    }

    fun addCustomAnnotation(kind: String = "ARROW") {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val n = scene.customAnnotations.size + 1
        val item = when (kind) {
            "CIRCLE" -> CustomAnnotationOverlay(
                id = "ann_${System.currentTimeMillis()}_$n",
                kind = "CIRCLE",
                startX = 0.34f, startY = 0.36f, endX = 0.66f, endY = 0.60f,
                colorHex = 0xFFD32F2F.toInt()
            )
            "UNDERLINE" -> CustomAnnotationOverlay(
                id = "ann_${System.currentTimeMillis()}_$n",
                kind = "UNDERLINE",
                startX = 0.28f, startY = 0.62f, endX = 0.72f, endY = 0.62f,
                colorHex = 0xFFD32F2F.toInt()
            )
            "HIGHLIGHT_SWEEP" -> CustomAnnotationOverlay(
                id = "ann_${System.currentTimeMillis()}_$n",
                kind = "HIGHLIGHT_SWEEP",
                startX = 0.24f, startY = 0.48f, endX = 0.76f, endY = 0.48f,
                colorHex = 0xFFF9C72A.toInt()
            )
            else -> CustomAnnotationOverlay(
                id = "ann_${System.currentTimeMillis()}_$n",
                kind = "ARROW",
                startX = 0.24f, startY = 0.34f, endX = 0.56f, endY = 0.52f,
                colorHex = 0xFFD32F2F.toInt()
            )
        }
        updateSceneAt(sIdx, scene.copy(customAnnotations = scene.customAnnotations + item))
    }

    fun updateCustomAnnotation(
        annId: String,
        continuousEdit: Boolean = false,
        transform: (CustomAnnotationOverlay) -> CustomAnnotationOverlay
    ) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val updated = scene.customAnnotations.map { if (it.id == annId) transform(it) else it }
        updateSceneAt(sIdx, scene.copy(customAnnotations = updated), continuousEdit = continuousEdit)
    }

    fun removeCustomAnnotation(annId: String) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        updateSceneAt(sIdx, scene.copy(customAnnotations = scene.customAnnotations.filterNot { it.id == annId }))
    }

    fun toggleEmphasizedWord(rawWord: String) {
        val clean = rawWord.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        if (clean.isEmpty()) return
        updateActiveSceneStyle(continuousEdit = false) { st ->
            val current = st.emphasizedWords
                .split(",")
                .map { it.trim().lowercase().replace(Regex("[^a-z0-9]"), "") }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            if (clean in current) current.remove(clean) else current.add(clean)
            st.copy(emphasizedWords = current.joinToString(","))
        }
    }

    fun setKeyframeStartFromCurrent() {
        updateActiveSceneStyle(continuousEdit = false) { st ->
            st.copy(
                useKeyframes = true,
                kfStartX = st.subjectOffsetX,
                kfStartY = st.subjectOffsetY,
                kfStartScale = st.subjectScale,
                kfStartRot = st.subjectRotationDeg
            )
        }
    }

    fun setKeyframeEndFromCurrent() {
        updateActiveSceneStyle(continuousEdit = false) { st ->
            st.copy(
                useKeyframes = true,
                kfEndX = st.subjectOffsetX,
                kfEndY = st.subjectOffsetY,
                kfEndScale = st.subjectScale,
                kfEndRot = st.subjectRotationDeg
            )
        }
    }

    fun updateAiImagePromptDraft(text: String) {
        _ui.update { it.copy(aiImagePromptDraft = text) }
    }

    fun toggleAiImageOfflineOnly(enabled: Boolean) {
        _ui.update { it.copy(aiImageOfflineOnly = enabled) }
    }

    fun enhanceAiImagePromptWithLocalAi() {
        val state = _ui.value
        if (state.isEnhancingAiPrompt || state.isGeneratingAiImage) return
        val scene = state.scenes.getOrNull(state.activeSceneIndex)
        val slot = scene?.assets?.getOrNull(state.activeAssetSlotIndex)
        val raw = state.aiImagePromptDraft.ifBlank {
            slot?.promptToUser?.ifBlank { "${scene?.headline ?: ""} ${scene?.surroundings ?: ""}".trim() } ?: ""
        }
        if (raw.isBlank()) return
        viewModelScope.launch {
            _ui.update { it.copy(isEnhancingAiPrompt = true, generalToolStatus = "Enhancing torn-paper prompt with Local AI...") }
            val enhanced = runCatching {
                com.sarim.smotion.media.TornPaperArtStudio.enhancePromptWithLocalAi(
                    brain = brain,
                    modelFilePath = state.localModelPath,
                    rawTopic = raw
                )
            }.getOrDefault(com.sarim.smotion.media.TornPaperArtStudio.buildDefaultTornPaperPrompt(raw))
            _ui.update {
                it.copy(
                    isEnhancingAiPrompt = false,
                    aiImagePromptDraft = enhanced,
                    generalToolStatus = "Prompt ready! Edit freely or tap Generate Torn-Paper Art."
                )
            }
        }
    }

    fun generateAiImageForActiveSlot() {
        val state = _ui.value
        val scene = state.scenes.getOrNull(state.activeSceneIndex) ?: return
        val slot = scene.assets.getOrNull(state.activeAssetSlotIndex) ?: return
        val prompt = state.aiImagePromptDraft.trim()
            .ifBlank { slot.promptToUser.ifBlank { "${scene.headline} ${scene.surroundings}".trim() } }
        if (state.isGeneratingAiImage) return

        // Save user's edited prompt back onto the slot for future reference
        if (prompt.isNotBlank() && prompt != slot.promptToUser) {
            val updatedAssets = scene.assets.mapIndexed { i, a ->
                if (i == state.activeAssetSlotIndex) a.copy(promptToUser = prompt) else a
            }
            updateSceneAt(state.activeSceneIndex, scene.copy(assets = updatedAssets), state.activeAssetSlotIndex)
        }

        viewModelScope.launch {
            val modeLabel = if (state.aiImageOfflineOnly) "Offline Local AI Torn-Paper Collage" else "Hybrid Torn-Paper AI Art"
            _ui.update { it.copy(isGeneratingAiImage = true, errorMessage = null, generalToolStatus = "Generating $modeLabel...") }
            try {
                val keys = ApiKeysStore.load(getApplication())
                val res = com.sarim.smotion.media.TornPaperArtStudio.generateTornPaperArt(
                    context = getApplication(),
                    brain = brain,
                    modelFilePath = state.localModelPath,
                    prompt = prompt,
                    offlineOnly = state.aiImageOfflineOnly,
                    openRouterApiKey = keys.openRouterApiKey,
                    geminiApiKey = keys.geminiApiKey,
                    cloudflareAccountId = keys.cloudflareAccountId,
                    cloudflareApiToken = keys.cloudflareApiToken
                )
                if (res != null) {
                    attachMediaToActiveSlot(res.uri, skipAutoConvert = true)
                    _ui.update {
                        it.copy(
                            isGeneratingAiImage = false,
                            aiImagePromptDraft = prompt,
                            generalToolStatus = "Generated via ${res.sourceLabel}!"
                        )
                    }
                } else {
                    _ui.update { it.copy(isGeneratingAiImage = false, errorMessage = "Torn-paper image generation failed. Try Offline Local AI mode.") }
                }
            } catch (t: Throwable) {
                _ui.update { it.copy(isGeneratingAiImage = false, errorMessage = "AI art error: ${t.message}") }
            }
        }
    }

    fun applyActiveSceneStyleToAll() {
        val state = _ui.value
        val src = state.scenes.getOrNull(state.activeSceneIndex) ?: return
        if (state.scenes.size <= 1) return
        pushUndoSnapshot(state.scenes)
        val updated = state.scenes.map { sc ->
            sc.copy(
                transitionType = src.transitionType,
                cameraMotion = src.cameraMotion,
                style = sc.style.copy(
                    backgroundDim = src.style.backgroundDim,
                    showHeadline = src.style.showHeadline,
                    headlineScale = src.style.headlineScale,
                    headlineOffsetY = src.style.headlineOffsetY,
                    showCaptions = src.style.showCaptions,
                    captionScale = src.style.captionScale,
                    captionOffsetY = src.style.captionOffsetY,
                    showAtmosphere = src.style.showAtmosphere,
                    collageLook = src.style.collageLook,
                    offlineOverlayPack = src.style.offlineOverlayPack
                )
            )
        }
        _ui.update {
            it.copy(
                scenes = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Applied Scene ${src.id}'s style to all ${updated.size} scenes!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun insertCinemaIntroScene() {
        val state = _ui.value
        pushUndoSnapshot(state.scenes)
        val dur = 3000L
        val intro = SceneBeat(
            id = 1,
            line = state.projectTitle.ifBlank { state.channelWatermark },
            headline = state.projectTitle.ifBlank { state.channelWatermark },
            surroundings = "Vintage documentary title card",
            animation = MotionPreset.POP_IN,
            startMs = 0L,
            endMs = dur,
            words = emptyList(),
            assets = listOf(
                AssetRequirement(
                    assetId = "intro_bg_${System.currentTimeMillis()}",
                    sceneId = 1,
                    role = AssetRole.BACKGROUND,
                    promptToUser = "vintage dark archival parchment texture",
                    skipped = true
                )
            ),
            style = SceneStyleConfig(
                visualTemplate = "CINEMA_INTRO_TITLE",
                showHeadline = false,
                showCaptions = false,
                showAtmosphere = true
            ),
            chapterTitle = state.channelWatermark,
            transitionType = SceneTransitionType.PAPER_WIPE
        )
        val shifted = listOf(intro) + state.scenes.mapIndexed { i, sc ->
            sc.copy(
                id = i + 2,
                startMs = sc.startMs + dur,
                endMs = sc.endMs + dur,
                words = sc.words.map { w -> w.copy(startMs = w.startMs + dur, endMs = w.endMs + dur) }
            )
        }
        _ui.update {
            it.copy(
                scenes = shifted,
                activeSceneIndex = 0,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Added 3s Cinema Intro Card at Scene 1!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun insertChapterDividerScene() {
        val state = _ui.value
        val insertAt = state.activeSceneIndex.coerceIn(0, state.scenes.size)
        pushUndoSnapshot(state.scenes)
        val dur = 2500L
        val startAt = state.scenes.getOrNull(insertAt)?.startMs ?: (state.scenes.lastOrNull()?.endMs ?: 0L)
        val chapterNum = state.scenes.count { it.style.visualTemplate == "CINEMA_INTRO_TITLE" } + 1
        val divider = SceneBeat(
            id = insertAt + 1,
            line = "CHAPTER $chapterNum",
            headline = "ACT $chapterNum",
            surroundings = "Chapter divider card",
            animation = MotionPreset.POP_IN,
            startMs = startAt,
            endMs = startAt + dur,
            words = emptyList(),
            assets = listOf(
                AssetRequirement(
                    assetId = "chap_bg_${System.currentTimeMillis()}",
                    sceneId = insertAt + 1,
                    role = AssetRole.BACKGROUND,
                    promptToUser = "archival paper chapter divider",
                    skipped = true
                )
            ),
            style = SceneStyleConfig(
                visualTemplate = "CINEMA_INTRO_TITLE",
                showHeadline = false,
                showCaptions = false,
                showAtmosphere = true
            ),
            chapterTitle = "CHAPTER $chapterNum",
            transitionType = SceneTransitionType.PAPER_WIPE
        )
        val before = state.scenes.take(insertAt)
        val after = state.scenes.drop(insertAt).map { sc ->
            sc.copy(
                startMs = sc.startMs + dur,
                endMs = sc.endMs + dur,
                words = sc.words.map { w -> w.copy(startMs = w.startMs + dur, endMs = w.endMs + dur) }
            )
        }
        val combined = (before + divider + after).mapIndexed { i, sc -> sc.copy(id = i + 1) }
        _ui.update {
            it.copy(
                scenes = combined,
                activeSceneIndex = insertAt,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Inserted Chapter Divider at Scene ${insertAt + 1}!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun appendYouTubeOutroScene() {
        val state = _ui.value
        pushUndoSnapshot(state.scenes)
        val dur = 5000L
        val startAt = state.scenes.lastOrNull()?.endMs ?: 0L
        val nextId = state.scenes.size + 1
        val outro = SceneBeat(
            id = nextId,
            line = "Subscribe for more mysteries on ${state.channelWatermark}",
            headline = "WATCH NEXT",
            surroundings = "YouTube end screen card",
            animation = MotionPreset.POP_IN,
            startMs = startAt,
            endMs = startAt + dur,
            words = emptyList(),
            assets = listOf(
                AssetRequirement(
                    assetId = "outro_bg_${System.currentTimeMillis()}",
                    sceneId = nextId,
                    role = AssetRole.BACKGROUND,
                    promptToUser = "vintage dark archive end screen",
                    skipped = true
                )
            ),
            style = SceneStyleConfig(
                visualTemplate = "YOUTUBE_OUTRO_ENDSCREEN",
                showHeadline = false,
                showCaptions = false,
                showAtmosphere = true
            ),
            chapterTitle = state.channelWatermark,
            transitionType = SceneTransitionType.CROSSFADE
        )
        val updated = state.scenes + outro
        _ui.update {
            it.copy(
                scenes = updated,
                activeSceneIndex = updated.lastIndex,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                generalToolStatus = "Added 5s YouTube Outro End-Screen!"
            )
        }
        autoSave()
        refreshLivePreview()
    }

    fun setActiveSceneExactDuration(durationMs: Long) {
        val sIdx = _ui.value.activeSceneIndex
        val scene = _ui.value.scenes.getOrNull(sIdx) ?: return
        val clampedDur = durationMs.coerceIn(1000L, 25000L)
        val newEnd = scene.startMs + clampedDur
        val newWords = VoiceoverAligner.buildWordTimings(scene.line, scene.startMs, newEnd)
        updateSceneAt(sIdx, scene.copy(endMs = newEnd, words = newWords), continuousEdit = true)
    }

    fun nudgeTouchTarget(
        targetKey: String,
        dxFrac: Float,
        dyFrac: Float,
        scaleFactor: Float,
        rotDeltaDeg: Float
    ) {
        when {
            targetKey == "COMIC_BUBBLE" -> {
                updateActiveSceneStyle(false) { st ->
                    st.copy(
                        comicBubbleOffsetX = (st.comicBubbleOffsetX + dxFrac * 0.65f).coerceIn(-0.42f, 0.42f),
                        comicBubbleOffsetY = (st.comicBubbleOffsetY + dyFrac * 0.65f).coerceIn(-0.14f, 0.68f),
                        comicBubbleScale = (st.comicBubbleScale * scaleFactor).coerceIn(0.55f, 1.65f)
                    )
                }
            }
            targetKey == "SUBJECT" -> nudgeActiveSceneCanvas(dxFrac, dyFrac, scaleFactor, rotDeltaDeg)
            targetKey.startsWith("ASSET:") -> {
                val aid = targetKey.removePrefix("ASSET:")
                val st = _ui.value
                val scene = st.scenes.getOrNull(st.activeSceneIndex) ?: return
                val primaryMainId = scene.assets.firstOrNull { it.role == AssetRole.MAIN_SUBJECT && it.importedUri != null }?.assetId
                if (aid == primaryMainId) {
                    nudgeActiveSceneCanvas(dxFrac, dyFrac, scaleFactor, rotDeltaDeg)
                } else {
                    val updatedAssets = scene.assets.map { a ->
                        if (a.assetId == aid) {
                            a.copy(
                                offsetX = (a.offsetX + dxFrac * 0.65f).coerceIn(-0.75f, 0.75f),
                                offsetY = (a.offsetY + dyFrac * 0.65f).coerceIn(-0.75f, 0.75f),
                                scale = (a.scale * scaleFactor).coerceIn(0.25f, 3.0f),
                                rotationDeg = (a.rotationDeg + rotDeltaDeg).coerceIn(-180f, 180f)
                            )
                        } else a
                    }
                    updateSceneAt(st.activeSceneIndex, scene.copy(assets = updatedAssets), continuousEdit = true)
                }
            }
            targetKey == "HEADLINE" -> updateActiveSceneStyle(continuousEdit = true) { st ->
                st.copy(
                    headlineOffsetY = (st.headlineOffsetY + dyFrac * 0.55f).coerceIn(-0.25f, 0.25f),
                    headlineScale = (st.headlineScale * scaleFactor).coerceIn(0.6f, 1.5f)
                )
            }
            targetKey == "CAPTIONS" -> updateActiveSceneStyle(continuousEdit = true) { st ->
                st.copy(
                    captionOffsetY = (st.captionOffsetY + dyFrac * 0.55f).coerceIn(-0.35f, 0.25f),
                    captionScale = (st.captionScale * scaleFactor).coerceIn(0.6f, 1.5f)
                )
            }
            targetKey.startsWith("TXT:") -> {
                val id = targetKey.removePrefix("TXT:")
                updateCustomTextOverlay(id, continuousEdit = true) { ov ->
                    val rawX = (ov.x + dxFrac * 0.62f).coerceIn(0.06f, 0.94f)
                    val snappedX = if (kotlin.math.abs(rawX - 0.5f) < 0.015f) 0.5f else rawX
                    val rawY = (ov.y + dyFrac * 0.62f).coerceIn(0.06f, 0.94f)
                    val snappedY = if (kotlin.math.abs(rawY - 0.5f) < 0.015f) 0.5f else rawY
                    ov.copy(
                        x = snappedX,
                        y = snappedY,
                        scale = (ov.scale * scaleFactor).coerceIn(0.5f, 2.2f),
                        rotationDeg = (ov.rotationDeg + rotDeltaDeg).coerceIn(-35f, 35f)
                    )
                }
            }
            targetKey.startsWith("ANN:") -> {
                val id = targetKey.removePrefix("ANN:")
                updateCustomAnnotation(id, continuousEdit = true) { ann ->
                    val dx = dxFrac * 0.62f
                    val dy = dyFrac * 0.62f
                    val cx = (ann.startX + ann.endX) * 0.5f + dx
                    val cy = (ann.startY + ann.endY) * 0.5f + dy
                    val halfW = (ann.endX - ann.startX) * 0.5f * scaleFactor
                    val halfH = (ann.endY - ann.startY) * 0.5f * scaleFactor
                    ann.copy(
                        startX = (cx - halfW).coerceIn(0.03f, 0.97f),
                        startY = (cy - halfH).coerceIn(0.03f, 0.97f),
                        endX = (cx + halfW).coerceIn(0.03f, 0.97f),
                        endY = (cy + halfH).coerceIn(0.03f, 0.97f)
                    )
                }
            }
        }
    }

    fun askAiToFixActiveScene(feedback: String, saveAsLesson: Boolean) {
        val state = _ui.value
        val sIdx = state.activeSceneIndex
        val scene = state.scenes.getOrNull(sIdx) ?: return
        if (feedback.isBlank()) return
        stopPreviewPlayback()

        viewModelScope.launch {
            _ui.update { it.copy(isFixingScene = true, errorMessage = null) }
            try {
                val keys = ApiKeysStore.load(getApplication())
                val fix = brain.fixSingleScene(
                    scene = scene,
                    userFeedback = feedback,
                    modelFilePath = state.localModelPath,
                    lessons = state.lessons,
                    geminiApiKey = keys.geminiApiKey,
                    openRouterApiKey = keys.openRouterApiKey,
                    openRouterModel = keys.openRouterModel
                )
                val updatedLessons = if (saveAsLesson) {
                    memoryStore.addLesson(fix.learnedRule)
                } else {
                    state.lessons
                }
                val mergedAssets = fix.updatedScene.assets.mapIndexed { idx, a ->
                    val role = AssetRole.fromKey(a.role)
                    val existing = scene.assets.firstOrNull {
                        it.role == role && it.promptToUser.equals(a.promptToUser, ignoreCase = true)
                    }
                    existing?.copy(
                        assetAnimation = if (a.assetAnimation.isNotBlank() && !a.assetAnimation.equals("AUTO", ignoreCase = true)) a.assetAnimation else existing.assetAnimation
                    ) ?: AssetRequirement(
                        assetId = "scene_${scene.id}_rev_${System.currentTimeMillis()}_$idx",
                        sceneId = scene.id,
                        role = role,
                        promptToUser = a.promptToUser,
                        mediaHint = a.mediaHint,
                        assetAnimation = a.assetAnimation.ifBlank { "AUTO" }
                    )
                }
                val revised = scene.copy(
                    headline = fix.updatedScene.headline,
                    surroundings = fix.updatedScene.surroundings,
                    techniqueNote = fix.updatedScene.techniqueNote,
                    animation = MotionPreset.fromKey(fix.updatedScene.animation),
                    graphicOverlay = VoxGraphicOverlay.fromKey(fix.updatedScene.graphicOverlay),
                    graphicCalloutText = fix.updatedScene.graphicCalloutText,
                    sourceCitation = fix.updatedScene.sourceCitation.ifBlank { scene.sourceCitation },
                    sfxCue = SceneSfxCue.fromKey(fix.updatedScene.sfxCue),
                    boardSurface = BoardSurface.fromKey(fix.updatedScene.boardSurface),
                    boardLines = fix.updatedScene.boardLines.ifEmpty { scene.boardLines },
                    scienceDiagram = ScienceDiagramType.fromKey(fix.updatedScene.scienceDiagram),
                    particlePreset = SceneParticlePreset.fromKey(fix.updatedScene.particlePreset),
                    vfxPreset = SceneVfxPreset.fromKey(fix.updatedScene.vfxPreset),
                    transitionType = SceneTransitionType.fromKey(fix.updatedScene.transitionType),
                    cameraMotion = CameraMotionPreset.fromKey(fix.updatedScene.cameraMotion),
                    chartDataSpec = fix.updatedScene.chartDataSpec.ifBlank { scene.chartDataSpec },
                    chapterTitle = fix.updatedScene.chapterTitle.ifBlank { scene.chapterTitle },
                    guidedComicPanelPan = fix.updatedScene.guidedComicPanelPan,
                    style = com.sarim.smotion.ai.VoxDirectorPlaybook.applyPaperStyleFeedback(scene.style, feedback),
                    assets = mergedAssets,
                    approved = false
                )
                val requestedStyle = detectRequestedStyleFromAiPrompt(feedback)
                val list = _ui.value.scenes.toMutableList()
                list[sIdx] = revised
                _ui.update {
                    it.copy(
                        isFixingScene = false,
                        scenes = list,
                        activeAssetSlotIndex = 0,
                        lessons = updatedLessons,
                        plannerStatus = if (requestedStyle != null) "${fix.note} • Switched style to ${requestedStyle.label}" else fix.note
                    )
                }
                if (requestedStyle != null) {
                    selectStylePreset(requestedStyle)
                }
                autoSave()
                refreshLivePreview()
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(isFixingScene = false, errorMessage = "AI fix failed: ${t.message}")
                }
            }
        }
    }

    fun approveActiveSceneAndNext() {
        stopPreviewPlayback()
        val state = _ui.value
        val sIdx = state.activeSceneIndex
        val scene = state.scenes.getOrNull(sIdx) ?: return
        val list = state.scenes.toMutableList()
        list[sIdx] = scene.copy(approved = true)

        if (sIdx + 1 < list.size) {
            _ui.update {
                it.copy(
                    scenes = list,
                    activeSceneIndex = sIdx + 1,
                    activeAssetSlotIndex = 0
                )
            }
            autoSave()
            refreshLivePreview()
        } else {
            _ui.update { it.copy(scenes = list, stage = WorkflowStage.FINAL_EXPORT) }
            autoSave()
        }
    }

    fun toggleLivePreviewPlayback() {
        transitionPreviewJob?.cancel()
        if (_ui.value.isPlayingPreview) {
            stopPreviewPlayback()
            return
        }
        val state = _ui.value
        val scene = state.scenes.getOrNull(state.activeSceneIndex) ?: return
        val ctx = getApplication<Application>()
        _ui.update { it.copy(isPlayingPreview = true) }

        val durMs = (scene.endMs - scene.startMs).coerceAtLeast(1200L)
        val startFrac = if (state.previewProgress >= 0.98f) 0f else state.previewProgress.coerceIn(0f, 1f)
        val startOffsetMs = (durMs * startFrac).toLong().coerceIn(0L, (durMs - 50L).coerceAtLeast(0L))

        val isIntroPreview = scene.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
        val priorIntroMs = state.scenes
            .filter { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO && it.startMs < scene.startMs }
            .sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }
        val bundledIntroUri = if (isIntroPreview) {
            preloadIntroAudioEnvelope()
            state.customIntroMusicUri ?: com.sarim.smotion.audio.AudioMixerTranscoder.ensureBundledKhuaIntroUri(ctx)
        } else null
        previewAudioPlayer.startSlice(
            context = ctx,
            uri = if (isIntroPreview) bundledIntroUri else state.voiceoverUri,
            startMs = if (isIntroPreview) startOffsetMs else (scene.startMs - priorIntroMs).coerceAtLeast(0L) + startOffsetMs,
            voiceGain = if (isIntroPreview) 1.0f else state.voiceGain,
            bgmUri = if (isIntroPreview) null else state.bgmUri,
            bgmGain = state.bgmGain
        )
        previewPlayJob = viewModelScope.launch(Dispatchers.Default) {
            var wallStartMs = SystemClock.elapsedRealtime() - startOffsetMs
            var prevTMs = startOffsetMs
            try {
                while (isActive && _ui.value.isPlayingPreview) {
                    val curState = _ui.value
                    val curScene = curState.scenes.getOrNull(curState.activeSceneIndex) ?: break
                    val curDurMs = (curScene.endMs - curScene.startMs).coerceAtLeast(1200L)
                    val prevW = if (curState.aspectFormat == AspectFormat.VERTICAL_9_16) 405 else 640
                    val prevH = if (curState.aspectFormat == AspectFormat.VERTICAL_9_16) 720 else 360

                    val elapsedWall = (SystemClock.elapsedRealtime() - wallStartMs).coerceAtLeast(0L)
                    val tMs = if (elapsedWall >= curDurMs) {
                        wallStartMs = SystemClock.elapsedRealtime()
                        val isCurIntro = curScene.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
                        val curPriorIntroMs = curState.scenes
                            .filter { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO && it.startMs < curScene.startMs }
                            .sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }
                        previewAudioPlayer.seekTo(if (isCurIntro) 0L else (curScene.startMs - curPriorIntroMs).coerceAtLeast(0L))
                        0L
                    } else {
                        elapsedWall
                    }
                    // v14.8.0 Real-Time SFX Preview during Direct playback (fires per-panel comic snap/punch or paper pop live!)
                    if (curState.enableAutoSfx && curScene.style.foleySfxGain > 0.01f && tMs >= prevTMs) {
                        val gain = (0.55f * curScene.style.foleySfxGain).coerceIn(0.1f, 1.0f)
                        if (curScene.guidedComicPanelPan && curScene.style.comicPanelSwitchSfx) {
                            val pCount = curScene.style.comicPanelOrderCsv.trim()
                                .takeIf { it.isNotBlank() }
                                ?.split(",", " ", "-", ">")
                                ?.count { it.trim().toIntOrNull() != null }
                                ?.coerceIn(2, 6) ?: 3
                            val bounds = com.sarim.smotion.render.ComicPanelDetector.computeVoiceSyncedBoundaries(
                                scene = curScene,
                                count = pCount,
                                sceneStart = curScene.startMs,
                                sceneEnd = curScene.endMs.coerceAtLeast(curScene.startMs + 600L)
                            )
                            val lowerL = curScene.line.lowercase()
                            val isAction = lowerL.contains("punch") || lowerL.contains("uppercut") ||
                                lowerL.contains("smash") || lowerL.contains("crash") || lowerL.contains("blast") ||
                                lowerL.contains("slam") || lowerL.contains("explode")
                            for (k in 1 until pCount) {
                                val relB = (bounds[k] - curScene.startMs).coerceAtLeast(0L)
                                if (prevTMs < relB && tMs >= relB) {
                                    val cue = if (isAction && k == pCount - 1) {
                                        com.sarim.smotion.audio.LiveSfxPreviewPlayer.CueKind.COMIC_PUNCH
                                    } else {
                                        com.sarim.smotion.audio.LiveSfxPreviewPlayer.CueKind.COMIC_SNAP
                                    }
                                    com.sarim.smotion.audio.LiveSfxPreviewPlayer.play(cue, gain)
                                }
                            }
                        } else if (prevTMs < 120L && tMs >= 120L) {
                            com.sarim.smotion.audio.LiveSfxPreviewPlayer.play(
                                com.sarim.smotion.audio.LiveSfxPreviewPlayer.CueKind.PAPER_POP,
                                gain * 0.7f
                            )
                        }
                    }
                    prevTMs = tMs

                    val frameStart = SystemClock.elapsedRealtime()
                    val bmp = previewMutex.withLock {
                        val layers = getOrLoadPreviewLayersLocked(ctx, curScene, curState)
                        val painter = buildPreviewPainter(ctx, curState)
                        val out = acquirePreviewBufferLocked(prevW, prevH)
                        painter.drawFrame(
                            canvas = Canvas(out),
                            width = prevW,
                            height = prevH,
                            timeMs = curScene.startMs + tMs,
                            scene = curScene,
                            sceneIndex = curState.activeSceneIndex,
                            totalScenes = curState.scenes.size,
                            layers = layers
                        )
                        out
                    }
                    val pct = (tMs.toFloat() / curDurMs.toFloat()).coerceIn(0f, 1f)
                    _ui.update { it.copy(previewBitmap = bmp, previewProgress = pct) }
                    val renderElapsed = SystemClock.elapsedRealtime() - frameStart
                    val sleepMs = (42L - renderElapsed).coerceIn(12L, 42L)
                    delay(sleepMs) // Wall-clock locked ~24 fps live preview with zero A/V drift
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                SmotionLogStore.e("Preview", "Preview playback failed", t)
            } finally {
                _ui.update { it.copy(isPlayingPreview = false) }
            }
        }
    }

    private fun stopPreviewPlayback() {
        previewPlayJob?.cancel()
        previewPlayJob = null
        previewAudioPlayer.stop()
        _ui.update { it.copy(isPlayingPreview = false) }
    }

    fun updatePreviewScrub(progress: Float) {
        transitionPreviewJob?.cancel()
        stopPreviewPlayback()
        _ui.update { it.copy(previewProgress = progress.coerceIn(0f, 1f)) }
        refreshLivePreview()
    }

    fun addManualLesson(rule: String) {
        _ui.update { it.copy(lessons = memoryStore.addLesson(rule)) }
    }

    fun deleteLesson(id: Long) {
        _ui.update { it.copy(lessons = memoryStore.removeLesson(id)) }
    }

    fun goToStage(stage: WorkflowStage) {
        stopPreviewPlayback()
        _ui.update { it.copy(stage = stage, errorMessage = null) }
        if (stage == WorkflowStage.SCENE_DIRECTOR) refreshLivePreview()
    }

    fun openPostRenderStudio() {
        if (_ui.value.exportedVideoUri != null) {
            _ui.update { it.copy(showPostRenderStudio = true) }
        }
    }

    fun closePostRenderStudio() {
        _ui.update { it.copy(showPostRenderStudio = false) }
    }

    fun setRenderCleanForPostCaptions(enabled: Boolean) {
        _ui.update { it.copy(renderCleanForPostCaptions = enabled) }
    }

    fun updateExportedVideoFromStudio(uri: Uri, note: String) {
        _ui.update {
            it.copy(
                exportedVideoUri = uri,
                exportedVideoNote = note
            )
        }
        persistLastExportedVideo(uri, note, _ui.value.lastExportAspectFormat ?: _ui.value.aspectFormat)
    }

    /**
     * v15.8.2 Opens any already-exported .mp4 video from device storage/gallery directly inside
     * Post-Render Studio (Auto-Captions + Direct YouTube Upload) without re-exporting.
     */
    fun openExistingVideoInPostRenderStudio(uri: Uri) {
        val ctx = getApplication<Application>()
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val displayName = runCatching {
                var name: String? = null
                ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = c.getString(idx)
                    }
                }
                name
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment ?: "Exported Video.mp4")

            val detectedFormat = runCatching {
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(ctx, uri)
                    val w = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
                    val h = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
                    val rot = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    val effW = if (rot == 90 || rot == 270) h else w
                    val effH = if (rot == 90 || rot == 270) w else h
                    if (effH >= effW) AspectFormat.VERTICAL_9_16 else AspectFormat.HORIZONTAL_16_9
                } finally {
                    runCatching { mmr.release() }
                }
            }.getOrDefault(_ui.value.aspectFormat)

            val note = "Loaded existing video: $displayName"
            persistLastExportedVideo(uri, note, detectedFormat)
            _ui.update {
                it.copy(
                    exportedVideoUri = uri,
                    exportedVideoNote = note,
                    showPostRenderStudio = true,
                    lastExportCleanVoiceoverUri = null,
                    lastExportVoiceoverOffsetMs = 0L,
                    lastExportedScenes = emptyList(),
                    lastExportAspectFormat = detectedFormat,
                    errorMessage = null
                )
            }
        }
    }

    private fun persistLastExportedVideo(uri: Uri?, note: String?, format: AspectFormat) {
        if (uri == null) return
        val ctx = getApplication<Application>()
        ctx.getSharedPreferences("smotion_last_export_v1", android.content.Context.MODE_PRIVATE).edit()
            .putString("uri", uri.toString())
            .putString("note", note.orEmpty())
            .putString("format", format.name)
            .apply()
    }

    private fun restoreLastExportedVideo() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val sp = ctx.getSharedPreferences("smotion_last_export_v1", android.content.Context.MODE_PRIVATE)
            val uriStr = sp.getString("uri", null)?.takeIf { it.isNotBlank() } ?: return@launch
            val savedUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return@launch
            val readable = runCatching {
                ctx.contentResolver.openFileDescriptor(savedUri, "r")?.use { true } ?: false
            }.getOrDefault(false)
            if (!readable) return@launch
            val savedNote = sp.getString("note", null)?.takeIf { it.isNotBlank() } ?: "Last exported video ready"
            val savedFmt = sp.getString("format", null)?.let { name ->
                AspectFormat.entries.firstOrNull { it.name == name }
            }
            _ui.update { cur ->
                if (cur.exportedVideoUri != null) cur else cur.copy(
                    exportedVideoUri = savedUri,
                    exportedVideoNote = savedNote,
                    lastExportAspectFormat = savedFmt ?: cur.lastExportAspectFormat
                )
            }
        }
    }

    fun renderFinalVideo() {
        stopPreviewPlayback()
        val state = _ui.value
        if (state.isRendering || state.scenes.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isRendering = true,
                    renderProgress = 0.01f,
                    renderStatus = "Starting master audio & hardware video encoder...",
                    exportedVideoUri = null,
                    exportedVideoNote = null,
                    showPostRenderStudio = false,
                    lastExportCleanVoiceoverUri = null,
                    lastExportVoiceoverOffsetMs = 0L,
                    lastExportedScenes = null,
                    lastExportAspectFormat = null,
                    errorMessage = null
                )
            }
            try {
                val (auditedScenes, auditFixes) = AutoVfxDirector.auditAndFixShotsBeforeRender(state.scenes)
                if (auditFixes.isNotEmpty()) {
                    SmotionLogStore.i("ShotAudit", "Pre-export self-audit applied ${auditFixes.size} fix(es): ${auditFixes.joinToString("; ")}")
                }
                var effectiveBgmUri = state.bgmUri
                if (effectiveBgmUri == null && state.bgmGain > 0.02f) {
                    val topicHint = "${state.projectTitle} ${state.scriptText} ${auditedScenes.take(4).joinToString(" ") { it.line }}"
                    val moodId = AudioPackManager.recommendTrackIdForScript(topicHint)
                    val catalog = AudioPackManager.getCatalog(ctx)
                    val track = catalog.firstOrNull { it.id == moodId } ?: catalog.first()
                    effectiveBgmUri = runCatching { AudioPackManager.downloadOrGenerateTrack(ctx, track) }.getOrNull()
                    if (effectiveBgmUri != null) {
                        val pickedUri = effectiveBgmUri
                        _ui.update { it.copy(bgmUri = pickedUri, bgmName = "Auto BGM: ${track.title}") }
                        SmotionLogStore.i("Render", "Auto-selected topic BGM for render: ${track.title}")
                    }
                }
                SmotionLogStore.i("Render", "Starting render: ${auditedScenes.size} scenes, format=${state.aspectFormat.name}, profile=${state.exportProfile.name}, voice=${state.voiceoverName ?: "none"}, bgm=${effectiveBgmUri != null}")
                val res = VoxVideoRenderer.renderVideo(
                    context = ctx,
                    title = state.projectTitle,
                    // Beat sync + Double-Caption Guard: strip in-render captions if user chose clean export for Post-Render Studio
                    scenes = (if (state.retentionMotionEnabled && state.voiceoverUri == null) BeatGrid.snapCuts(auditedScenes, state.beatGrid) else auditedScenes)
                        .let { list ->
                            if (state.renderCleanForPostCaptions) list.map { it.copy(style = it.style.copy(showCaptions = false)) } else list
                        },
                    format = state.aspectFormat,
                    theme = state.theme,
                    voiceoverUri = state.voiceoverUri,
                    bgmUri = effectiveBgmUri,
                    enableAutoSfx = state.enableAutoSfx,
                    foleySoundProfile = state.foleySoundProfile,
                    voiceEnhancerEnabled = state.voiceEnhancerEnabled,
                    posterize12Fps = state.posterize12Fps,
                    filmGrainVignette = state.filmGrainVignette,
                    channelWatermark = state.channelWatermark,
                    showChannelWatermark = state.showChannelWatermark,
                    customTypeface = CustomFontManager.loadSavedTypeface(ctx),
                    hostPersona = state.hostPersona,
                    speechEnvelope = state.speechEnvelope,
                    envelopeBinMs = state.envelopeBinMs,
                    channelLogoBitmap = CustomLogoManager.loadLogo(ctx),
                    introAudioEnvelope = cachedIntroEnvelope,
                    showRetentionBar = state.showRetentionBar,
                    enablePaperTearHook = state.enablePaperTearHook,
                    showSubscribeStamp = state.showSubscribeStamp,
                    applyTornPaperToVideoGif = state.applyTornPaperToVideoGif,
                    grainIntensity = state.mediaGrainIntensity,
                    autoVfxDirectorEnabled = state.autoVfxDirectorEnabled,
                    enableEndScreenOutro = state.enableEndScreenOutro,
                    colorGrade = state.colorGrade,
                    captionStyle = state.captionStyle,
                    captionVerticalPos = state.captionVerticalPos,
                    letterbox235 = state.letterbox235,
                    exportProfile = state.exportProfile,
                    voiceGain = state.voiceGain,
                    bgmGain = state.bgmGain,
                    sfxGain = state.sfxGain,
                    enableBoardPaperTear = state.enableBoardPaperTear,
                    collageKitEnabled = state.collageKitEnabled,
                    retentionMotion = state.retentionMotionEnabled,
                    beatGrid = state.beatGrid,
                    smartPaperFoleyEnabled = state.smartPaperFoleyEnabled,
                    customIntroVideoUri = state.customIntroVideoUri,
                    customOutroVideoUri = state.customOutroVideoUri,
                    motionEnergyScale = state.motionEnergy.scale,
                    useMedia3GpuPipeline = state.useMedia3GpuPipeline,
                    onProgress = { pct, msg ->
                        _ui.update { it.copy(renderProgress = pct, renderStatus = msg) }
                    }
                )
                SmotionLogStore.i("Render", "Export complete: ${res.note}")
                persistLastExportedVideo(res.savedUri, res.note, state.aspectFormat)
                _ui.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = 1f,
                        renderStatus = "Export complete!",
                        exportedVideoUri = res.savedUri,
                        exportedVideoNote = res.note,
                        showPostRenderStudio = res.savedUri != null,
                        lastExportCleanVoiceoverUri = if (state.customIntroVideoUri == null) state.voiceoverUri else null,
                        lastExportVoiceoverOffsetMs = 0L,
                        lastExportedScenes = auditedScenes,
                        lastExportAspectFormat = state.aspectFormat
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.e("Render", "Video render failed", t)
                _ui.update {
                    it.copy(isRendering = false, errorMessage = "Video render failed: ${t.message}")
                }
            }
        }
    }

    /**
     * v10.45 1-Tap YouTube Shorts Clipper (9:16 Highlight Export):
     * Renders scenes[startIdx..endIdx] as a standalone vertical 9:16 Short with matching
     * voiceover audio window without modifying the main 16:9 documentary project.
     */
    fun renderShortsHighlightClip(startIdx: Int, endIdx: Int) {
        stopPreviewPlayback()
        val state = _ui.value
        if (state.isRendering || state.scenes.isEmpty()) return
        val sIdx = startIdx.coerceIn(0, state.scenes.lastIndex)
        val eIdx = endIdx.coerceIn(sIdx, state.scenes.lastIndex)
        val slice = VoxVideoRenderer.sliceScenesForShort(state.scenes, sIdx, eIdx)
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isRendering = true,
                    renderProgress = 0.01f,
                    renderStatus = "Rendering 9:16 Short (Scenes ${sIdx + 1}–${eIdx + 1}, ${String.format(java.util.Locale.US, "%.1f", slice.durationMs / 1000.0)}s)...",
                    exportedVideoUri = null,
                    exportedVideoNote = null,
                    showPostRenderStudio = false,
                    lastExportCleanVoiceoverUri = null,
                    lastExportVoiceoverOffsetMs = 0L,
                    lastExportedScenes = null,
                    lastExportAspectFormat = null,
                    errorMessage = null
                )
            }
            try {
                val (auditedShort, _) = AutoVfxDirector.auditAndFixShotsBeforeRender(slice.scenes)
                var effectiveShortBgmUri = state.bgmUri
                if (effectiveShortBgmUri == null && state.bgmGain > 0.02f) {
                    val topicHint = "${state.projectTitle} ${auditedShort.joinToString(" ") { it.line }}"
                    val moodId = AudioPackManager.recommendTrackIdForScript(topicHint)
                    val catalog = AudioPackManager.getCatalog(ctx)
                    val track = catalog.firstOrNull { it.id == moodId } ?: catalog.first()
                    effectiveShortBgmUri = runCatching { AudioPackManager.downloadOrGenerateTrack(ctx, track) }.getOrNull()
                }
                val shortTitle = "${state.projectTitle.take(18)}_Short_S${sIdx + 1}_S${eIdx + 1}"
                val res = VoxVideoRenderer.renderVideo(
                    context = ctx,
                    title = shortTitle,
                    scenes = if (state.renderCleanForPostCaptions) {
                        auditedShort.map { it.copy(style = it.style.copy(showCaptions = false)) }
                    } else {
                        auditedShort
                    },
                    format = AspectFormat.VERTICAL_9_16,
                    theme = state.theme,
                    voiceoverUri = state.voiceoverUri,
                    bgmUri = effectiveShortBgmUri,
                    enableAutoSfx = state.enableAutoSfx,
                    foleySoundProfile = state.foleySoundProfile,
                    voiceEnhancerEnabled = state.voiceEnhancerEnabled,
                    posterize12Fps = state.posterize12Fps,
                    filmGrainVignette = state.filmGrainVignette,
                    channelWatermark = state.channelWatermark,
                    showChannelWatermark = state.showChannelWatermark,
                    customTypeface = CustomFontManager.loadSavedTypeface(ctx),
                    hostPersona = state.hostPersona,
                    speechEnvelope = state.speechEnvelope,
                    envelopeBinMs = state.envelopeBinMs,
                    channelLogoBitmap = CustomLogoManager.loadLogo(ctx),
                    introAudioEnvelope = cachedIntroEnvelope,
                    showRetentionBar = state.showRetentionBar,
                    enablePaperTearHook = false,
                    showSubscribeStamp = state.showSubscribeStamp,
                    applyTornPaperToVideoGif = state.applyTornPaperToVideoGif,
                    grainIntensity = state.mediaGrainIntensity,
                    autoVfxDirectorEnabled = state.autoVfxDirectorEnabled,
                    enableEndScreenOutro = false,
                    colorGrade = state.colorGrade,
                    captionStyle = state.captionStyle,
                    captionVerticalPos = state.captionVerticalPos,
                    letterbox235 = false,
                    exportProfile = state.exportProfile,
                    voiceGain = state.voiceGain,
                    bgmGain = state.bgmGain,
                    sfxGain = state.sfxGain,
                    enableBoardPaperTear = state.enableBoardPaperTear,
                    collageKitEnabled = state.collageKitEnabled,
                    retentionMotion = state.retentionMotionEnabled,
                    beatGrid = state.beatGrid,
                    smartPaperFoleyEnabled = state.smartPaperFoleyEnabled,
                    voiceoverOffsetMs = slice.audioOffsetMs,
                    customIntroVideoUri = null,
                    customOutroVideoUri = null,
                    motionEnergyScale = state.motionEnergy.scale,
                    useMedia3GpuPipeline = state.useMedia3GpuPipeline,
                    onProgress = { pct, msg ->
                        _ui.update { it.copy(renderProgress = pct, renderStatus = "9:16 Short • $msg") }
                    }
                )
                SmotionLogStore.i("ShortsExport", "Exported 9:16 Short S${sIdx + 1}–S${eIdx + 1}: ${res.note}")
                persistLastExportedVideo(res.savedUri, "9:16 Short (Scenes ${sIdx + 1}–${eIdx + 1}) • ${res.note}", AspectFormat.VERTICAL_9_16)
                _ui.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = 1f,
                        renderStatus = "9:16 Short exported to Movies/Smotion!",
                        exportedVideoUri = res.savedUri,
                        exportedVideoNote = "9:16 Short (Scenes ${sIdx + 1}–${eIdx + 1}) • ${res.note}",
                        showPostRenderStudio = res.savedUri != null,
                        lastExportCleanVoiceoverUri = state.voiceoverUri,
                        lastExportVoiceoverOffsetMs = slice.audioOffsetMs,
                        lastExportedScenes = auditedShort,
                        lastExportAspectFormat = AspectFormat.VERTICAL_9_16
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.e("ShortsExport", "Shorts export failed", t)
                _ui.update {
                    it.copy(isRendering = false, errorMessage = "Shorts export failed: ${t.message}")
                }
            }
        }
    }

    private fun pushUndoSnapshot(current: List<SceneBeat>) {
        if (current.isEmpty()) return
        if (undoStack.size >= 20) undoStack.removeFirst()
        undoStack.addLast(current)
        redoStack.clear()
    }

    private fun updateSceneAt(
        index: Int,
        scene: SceneBeat,
        newSlotIndex: Int? = null,
        continuousEdit: Boolean = false
    ) {
        if (_ui.value.isPlayingPreview) stopPreviewPlayback()
        val now = System.currentTimeMillis()
        if (!continuousEdit || now - lastContinuousUndoMs > 700L) {
            pushUndoSnapshot(_ui.value.scenes)
            lastContinuousUndoMs = now
        }
        val list = _ui.value.scenes.toMutableList()
        if (index !in list.indices) return
        list[index] = scene
        _ui.update {
            it.copy(
                scenes = list,
                activeAssetSlotIndex = newSlotIndex ?: it.activeAssetSlotIndex,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        autoSave()
        refreshLivePreview()
    }

    private fun autoSave() {
        val s = _ui.value
        if (s.scenes.isEmpty() && s.scriptText.isBlank()) return
        val dto = buildCurrentProjectDto(s)
        _ui.update { it.copy(hasSavedProject = true) }
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(350L)
            runCatching { storage.save(dto) }
                .onFailure { SmotionLogStore.w("Storage", "Background autoSave failed", it) }
            if (s.activeProjectId != "proj_default") {
                runCatching {
                    val ctx = getApplication<Application>()
                    val snapshot = storage.encodeProjectDto(dto)
                    val updated = MultiProjectStore.saveProjectSnapshot(
                        context = ctx,
                        id = s.activeProjectId,
                        title = s.projectTitle.ifBlank { "Untitled Episode" },
                        themeName = s.theme.name,
                        sceneCount = s.scenes.size,
                        snapshotJson = snapshot
                    )
                    _ui.update { it.copy(savedProjects = updated) }
                }
            }
        }
    }

    private fun buildPreviewPainter(ctx: Context, state: SmotionUiState): VoxFramePainter {
        if (!cachedTypefaceLoaded) {
            cachedTypeface = runCatching { CustomFontManager.loadSavedTypeface(ctx) }.getOrNull()
            cachedTypefaceLoaded = true
        }
        if (!cachedLogoLoaded) {
            cachedLogoBmp = runCatching { CustomLogoManager.loadLogo(ctx) }.getOrNull()
            cachedLogoLoaded = true
        }
        val totalDur = state.scenes.maxOfOrNull { it.endMs } ?: 0L
        val pKey = buildString {
            append(state.theme.name).append('|')
            append(state.posterize12Fps).append('|')
            append(state.filmGrainVignette).append('|')
            append(state.channelWatermark).append('|')
            append(state.showChannelWatermark).append('|')
            append(state.hostPersona.name).append('|')
            append(state.speechEnvelope.size).append('|')
            append(state.envelopeBinMs).append('|')
            append(cachedIntroEnvelope?.size ?: 0).append('|')
            append(state.showRetentionBar).append('|')
            append(state.enablePaperTearHook).append('|')
            append(state.showSubscribeStamp).append('|')
            append(totalDur).append('|')
            append(state.autoVfxDirectorEnabled).append('|')
            append(state.enableEndScreenOutro).append('|')
            append(state.colorGrade.name).append('|')
            append(state.captionStyle.name).append('|')
            append((state.captionVerticalPos * 100f).toInt()).append('|')
            append(state.letterbox235).append('|')
            append(state.enableBoardPaperTear).append('|')
            append(state.collageKitEnabled).append('|')
            append(state.retentionMotionEnabled).append('|')
            append(state.beatGrid?.hashCode() ?: 0).append('|')
            append((state.motionEnergy.scale * 100f).toInt())
        }
        val cached = cachedPreviewPainter
        if (cached != null && pKey == cachedPreviewPainterKey) return cached
        val fresh = VoxFramePainter(
            theme = state.theme,
            posterize12Fps = state.posterize12Fps,
            filmGrainVignette = state.filmGrainVignette,
            channelWatermark = state.channelWatermark,
            showChannelWatermark = state.showChannelWatermark,
            customTypeface = cachedTypeface,
            hostPersona = state.hostPersona,
            speechEnvelope = state.speechEnvelope,
            envelopeBinMs = state.envelopeBinMs,
            channelLogoBitmap = cachedLogoBmp,
            introAudioEnvelope = cachedIntroEnvelope,
            showRetentionBar = state.showRetentionBar,
            enablePaperTearHook = state.enablePaperTearHook,
            showSubscribeStamp = state.showSubscribeStamp,
            totalVideoDurationMs = totalDur,
            autoVfxDirectorEnabled = state.autoVfxDirectorEnabled,
            enableEndScreenOutro = state.enableEndScreenOutro,
            colorGrade = state.colorGrade,
            captionStyle = state.captionStyle,
            captionVerticalPos = state.captionVerticalPos,
            letterbox235 = state.letterbox235,
            enableBoardPaperTear = state.enableBoardPaperTear,
            collageKitEnabled = state.collageKitEnabled,
            retentionMotion = state.retentionMotionEnabled,
            beatGrid = state.beatGrid,
            motionEnergyScale = state.motionEnergy.scale,
            isPreviewMode = true
        )
        cachedPreviewPainterKey = pKey
        cachedPreviewPainter = fresh
        return fresh
    }

    private fun getOrLoadPreviewLayersLocked(
        ctx: Context,
        scene: SceneBeat,
        state: SmotionUiState
    ): List<DecodedMediaLayer> {
        val key = buildString {
            append(scene.id).append('|')
            append(state.applyTornPaperToVideoGif).append('|')
            append((state.mediaGrainIntensity * 100).toInt()).append('|')
            scene.assets.forEach { a ->
                append(a.assetId).append(':')
                append(a.role.name).append(':')
                append(a.importedUri?.toString() ?: "none").append(':')
                append(a.mediaKind.name).append(':')
                append(a.useStickerCutout).append(':')
                append(a.cutoutEdgeStyle).append(':')
                append(a.removeLightBackground).append(':')
                append(a.skipped).append(';')
            }
        }
        if (key == cachedLayerKey && cachedPreviewLayers.none { layer -> layer.frames.any { it.isRecycled } }) {
            return cachedPreviewLayers
        }
        cachedPreviewLayers.forEach { runCatching { it.recycle() } }
        cachedPreviewLayers = emptyList()
        cachedLayerKey = key
        cachedPreviewLayers = scene.assets.mapNotNull { req ->
            runCatching {
                MediaLayerDecoder.loadLayer(
                    ctx,
                    req,
                    maxDim = 360,
                    maxFrames = 8,
                    applyTornPaperToVideoGif = state.applyTornPaperToVideoGif,
                    grainIntensity = state.mediaGrainIntensity
                )
            }.onFailure { SmotionLogStore.w("Preview", "Layer decode failed for ${req.role.key}", it) }.getOrNull()
        }
        return cachedPreviewLayers
    }

    private fun refreshLivePreview() {
        previewTrigger.trySend(Unit)
    }

    private suspend fun renderSingleLivePreviewFrame() {
        val state = _ui.value
        val scene = state.scenes.getOrNull(state.activeSceneIndex) ?: return
        val ctx = getApplication<Application>()
        try {
            val bmp = previewMutex.withLock {
                val latestState = _ui.value
                val latestScene = latestState.scenes.getOrNull(latestState.activeSceneIndex) ?: return@withLock null
                val prevW = if (latestState.aspectFormat == AspectFormat.VERTICAL_9_16) 405 else 640
                val prevH = if (latestState.aspectFormat == AspectFormat.VERTICAL_9_16) 720 else 360
                val layers = getOrLoadPreviewLayersLocked(ctx, latestScene, latestState)
                val painter = buildPreviewPainter(ctx, latestState)
                val out = acquirePreviewBufferLocked(prevW, prevH)
                val sampleTime = latestScene.startMs + ((latestScene.endMs - latestScene.startMs) * latestState.previewProgress).toLong()
                painter.drawFrame(
                    canvas = Canvas(out),
                    width = prevW,
                    height = prevH,
                    timeMs = sampleTime,
                    scene = latestScene,
                    sceneIndex = latestState.activeSceneIndex,
                    totalScenes = latestState.scenes.size,
                    layers = layers
                )
                out
            } ?: return
            _ui.update { it.copy(previewBitmap = bmp) }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SmotionLogStore.e("Preview", "Live preview frame failed", t)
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

    /**
     * v10.26.1 6 GB RAM Background Guard:
     * Auto-saves project state and unloads heavy LLM + Neural TTS engines (+ clears preview bitmap on low memory)
     * whenever you switch out of Smotion to download assets so Android LMK never kills the app.
     */
    @Volatile
    private var lastMemoryGuardAtMs: Long = 0L

    fun onAppBackgrounded(lowMemory: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastMemoryGuardAtMs < 5_000L) return
        lastMemoryGuardAtMs = now
        val st = _ui.value
        if (st.isPlanning || st.isGeneratingDraftVoice || st.isGeneratingElevenLabs || st.isDubbingHindi) {
            // Never yank Kokoro TTS or Auto-Pilot engines mid-synthesis on Android trim bursts
            return
        }
        autoSave()
        brain.releaseBackgroundMemory()
        LocalNeuralVoiceEngine.release()
        if (lowMemory) {
            _ui.update { it.copy(previewBitmap = null) }
        }
        SmotionLogStore.i("MemoryGuard", "Background RAM guard freed AI/TTS engines (lowMemory=$lowMemory).")
    }

    fun onAppForegrounded() {
        if (_ui.value.scenes.isNotEmpty() && _ui.value.previewBitmap == null) {
            refreshLivePreview()
        }
    }

    override fun onCleared() {
        transitionPreviewJob?.cancel()
        previewAudioPlayer.stop()
        super.onCleared()
        stopPreviewPlayback()
        autoSaveJob?.cancel()
        previewTrigger.close()
        cachedPreviewLayers.forEach { runCatching { it.recycle() } }
        cachedPreviewLayers = emptyList()
        for (i in previewDoubleBuf.indices) {
            runCatching { previewDoubleBuf[i]?.recycle() }
            previewDoubleBuf[i] = null
        }
        cachedPreviewPainter = null
        cachedPreviewPainterKey = null
        brain.release()
        LocalNeuralVoiceEngine.release()
    }

    companion object {
        const val DEFAULT_VOICE_TEST_LINE =
            "In December 1872, a ship was found drifting in the Atlantic — sails set, cargo intact, and not a single soul aboard."

        /**
         * Extracts the first 1–2 sentences (up to ~180 chars) from a script for a fast ~5-second voice audition,
         * keeping punctuation and <break .../> tags intact while falling back cleanly if blank.
         */
        fun extractVoiceSampleSnippet(rawScript: String): String {
            val cleaned = rawScript.trim()
            if (cleaned.isBlank()) return DEFAULT_VOICE_TEST_LINE
            val paragraphs = cleaned.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotBlank() }
            val firstPara = paragraphs.firstOrNull() ?: cleaned
            val sentenceMatch = Regex("^(.{20,180}?[.!?](?:[\"”'])?)(?:\\s|$)", RegexOption.DOT_MATCHES_ALL)
                .find(firstPara)
            if (sentenceMatch != null) return sentenceMatch.groupValues[1].trim()
            if (firstPara.length <= 180) return firstPara
            val cut = firstPara.take(180)
            val lastSpace = cut.lastIndexOf(' ')
            return (if (lastSpace > 40) cut.substring(0, lastSpace) else cut).trim() + "."
        }
    }
}
