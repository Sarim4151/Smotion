package com.sarim.smotion.ui

import com.sarim.smotion.media.FreeSfxArchiveFetcher
import com.sarim.smotion.media.MythologyArchiveAndLoreLibrary
import com.sarim.smotion.render.ComicAndMangaOverlaysRenderer
import com.sarim.smotion.media.ResearchPaperAndScienceClient

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.runtime.DisposableEffect
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.MotionEnergyPreset
import com.sarim.smotion.storage.YouTubeExportHelper
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.EpisodeStylePreset
import com.sarim.smotion.model.CustomAnnotationOverlay
import com.sarim.smotion.model.CustomTextOverlay
import com.sarim.smotion.model.SceneStyleConfig
import com.sarim.smotion.model.DirectorStudioTab
import com.sarim.smotion.model.ExportQualityProfile
import com.sarim.smotion.model.SceneTransitionType
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.sarim.smotion.storage.ApiKeysStore
import com.sarim.smotion.storage.CustomFontManager
import com.sarim.smotion.storage.SmotionLogStore
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.sarim.smotion.storage.BrandKitAndBackupStore
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material3.TopAppBarDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RecordVoiceOver
import com.sarim.smotion.audio.LocalNeuralVoiceEngine
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ElevatedAssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.EditorialIntroStyle
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.render.EditorialMontageIntroRenderer
import com.sarim.smotion.ai.AutoTemplatePresetEngine
import com.sarim.smotion.model.CreatorStylePreset
import com.sarim.smotion.ai.AutoVfxDirector
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.BgmMoodTrack
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.FreeMediaCandidate
import com.sarim.smotion.model.StyleBakeOffItem
import com.sarim.smotion.model.VaultAsset
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.VoxTheme
import com.sarim.smotion.model.WorkflowStage
import com.sarim.smotion.viewmodel.SmotionUiState
import com.sarim.smotion.audio.ElevenLabsVoiceClient
import com.sarim.smotion.viewmodel.SmotionViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmotionApp(viewModel: SmotionViewModel) {
    val ui by viewModel.ui.collectAsState()
    val hostContext = LocalContext.current
    DisposableEffect(ui.isRendering) {
        val window = (hostContext as? Activity)?.window
        if (ui.isRendering) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var showPlaybookStudio by remember { mutableStateOf(false) }
    var showVaultDialog by remember { mutableStateOf(false) }
    var renamingAsset by remember { mutableStateOf<com.sarim.smotion.model.VaultAsset?>(null) }
    var showPackSyncDialog by remember { mutableStateOf(false) }
    var showAutoPngDialog by remember { mutableStateOf(false) }
    var showProjectsDialog by remember { mutableStateOf(false) }
    var showApiVaultDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    val diagnosticLogs by SmotionLogStore.entries.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importChannelLogo(it) } }

    val autoPngPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.loadAutoPngSource(it) } }

    val episodePackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importEpisodePackUri(it) } }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importLocalModel(it) } }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importVoiceover(it) } }

    val videoAudioExtractPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.extractAudioFromVideoUri(it) } }

    val bgmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importBgm(it) } }

    val talkingHeadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importTalkingHeadVideo(it) } }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.attachMediaToActiveSlot(it) } }
    val vaultImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importAssetDirectlyToVault(it) } }

    val pdfPaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.loadPdfPaperUri(it) } }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importCustomFont(it) } }

    val backupJsonPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importProjectBackupUri(it) } }

    val customIntroPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.setCustomIntroVideo(it) } }

    val customOutroPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.setCustomOutroVideo(it) } }

    val existingExportedVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.openExistingVideoInPostRenderStudio(it) } }

    var pendingAssetsZipProjectId by remember { mutableStateOf<String?>(null) }
    var renamingProjectAsset by remember { mutableStateOf<VaultAsset?>(null) }
    val projectAssetsZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pid = pendingAssetsZipProjectId
        pendingAssetsZipProjectId = null
        uri?.let { viewModel.importProjectAssetsZip(it, targetProjectId = pid) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(bottom = 6.dp)
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Smotion",
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                            ) {
                                val liveAppVersion = remember(hostContext) {
                                    "v" + (runCatching {
                                        hostContext.packageManager.getPackageInfo(hostContext.packageName, 0).versionName
                                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "16.2.2")
                                }
                                Text(
                                    text = liveAppVersion,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        if (ui.stage == WorkflowStage.SCENE_DIRECTOR) {
                            IconButton(
                                onClick = viewModel::undoScenes,
                                enabled = ui.canUndo,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    "↶",
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (ui.canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = viewModel::redoScenes,
                                enabled = ui.canRedo,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    "↷",
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (ui.canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                            }
                        }
                        IconButton(onClick = { showApiVaultDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.VpnKey,
                                contentDescription = "API Keys Vault",
                                modifier = Modifier.size(19.dp),
                                tint = if (ui.savedApiKeys.configuredCount() > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showProjectsDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.LibraryBooks,
                                contentDescription = "Projects Shelf",
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showPlaybookStudio = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.AutoStories,
                                contentDescription = "Director Playbook Studio",
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showMemoryDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Psychology,
                                contentDescription = "AI Learned Memory",
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = { showLogsDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Terminal,
                                contentDescription = "Live Diagnostic Logs",
                                modifier = Modifier.size(19.dp),
                                tint = if (diagnosticLogs.any { it.level == SmotionLogStore.Level.ERROR }) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
                // Compact Segmented Pill Stepper (zero text truncation)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val steps = listOf(
                            Triple(WorkflowStage.PROJECTS, "Projects", true),
                            Triple(WorkflowStage.SETUP, "Script", true),
                            Triple(WorkflowStage.SCENE_DIRECTOR, if (ui.scenes.isNotEmpty()) "Direct (${ui.scenes.size})" else "Direct", ui.scenes.isNotEmpty()),
                            Triple(WorkflowStage.FINAL_EXPORT, "Export", ui.scenes.isNotEmpty())
                        )
                        steps.forEach { (stStage, label, enabled) ->
                            val active = ui.stage == stStage
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = enabled) { viewModel.goToStage(stStage) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent
                            ) {
                                Text(
                                    text = label,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp, horizontal = 3.dp),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else if (enabled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val isDirectorStage = ui.stage == WorkflowStage.SCENE_DIRECTOR
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (isDirectorStage) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(horizontal = 14.dp, vertical = if (isDirectorStage) 6.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isDirectorStage) 8.dp else 12.dp)
        ) {
            ui.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(err, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }

            if (ui.stage == WorkflowStage.SETUP) {
                // Sleek 1-Row Horizontal Studio Quick-Dock (zero screen clutter!)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val keyCount = ui.savedApiKeys.configuredCount()
                        FilterChip(
                            selected = keyCount > 0,
                            onClick = { showApiVaultDialog = true },
                            leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (keyCount > 0) "API Vault ($keyCount)" else "API Keys") }
                        )
                    }
                    item {
                        val hasErr = diagnosticLogs.any { it.level == SmotionLogStore.Level.ERROR }
                        FilterChip(
                            selected = hasErr,
                            onClick = { showLogsDialog = true },
                            leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Logs (${diagnosticLogs.size})") }
                        )
                    }
                    if (ui.exportedVideoUri != null) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = viewModel::openPostRenderStudio,
                                leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Upload Last Export") }
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { existingExportedVideoPicker.launch(arrayOf("video/mp4", "video/*")) },
                            leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Upload Existing .mp4") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showPackSyncDialog = true },
                            leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Sync Pack") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showAutoPngDialog = true },
                            leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Auto-PNG") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = ui.vaultAssets.isNotEmpty(),
                            onClick = { showVaultDialog = true },
                            leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Vault (${ui.vaultAssets.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = ui.hasChannelLogo,
                            onClick = { logoPicker.launch(arrayOf("image/*")) },
                            label = { Text(if (ui.hasChannelLogo) "Logo ✓" else "Logo PNG") }
                        )
                    }
                    if (ui.hasChannelLogo) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = viewModel::clearChannelLogo,
                                label = { Text("Clear Logo") }
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = ui.showRetentionBar,
                            onClick = { viewModel.toggleRetentionBar(!ui.showRetentionBar) },
                            label = { Text("Progress Bar") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = ui.enablePaperTearHook,
                            onClick = { viewModel.togglePaperTearHook(!ui.enablePaperTearHook) },
                            label = { Text("1s Tear Hook") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = ui.showSubscribeStamp,
                            onClick = { viewModel.toggleSubscribeStamp(!ui.showSubscribeStamp) },
                            label = { Text("Subscribe Stamp") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = ui.globalCaptionsEnabled,
                            onClick = { viewModel.toggleGlobalCaptions(!ui.globalCaptionsEnabled) },
                            label = { Text(if (ui.globalCaptionsEnabled) "Captions ON" else "Captions OFF") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = viewModel::saveBrandKitDefaults,
                            label = { Text("🔒 Save Preset") }
                        )
                    }
                    if (ui.hasSavedProject) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = viewModel::resumeSavedProject,
                                leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Resume Last") }
                            )
                        }
                    }
                }
            }

            if (ui.stage == WorkflowStage.SETUP) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "📦 Project: ${ui.projectTitle.ifBlank { "Untitled" }}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    if (ui.projectAssets.isEmpty())
                                        "No assets.zip loaded yet — import your episode ZIP so AI auto-detects & binds every image!"
                                    else
                                        "${ui.projectAssets.size} project asset(s) loaded from assets.zip (priority matched by AI)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    pendingAssetsZipProjectId = ui.activeProjectId
                                    projectAssetsZipPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                },
                                enabled = !ui.isImportingAssetsZip,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(if (ui.isImportingAssetsZip) "Unpacking..." else "📦 Import assets.zip")
                            }
                        }
                        if (ui.projectAssets.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ui.projectAssets) { pa ->
                                    val roleBadge = when (pa.role) {
                                        AssetRole.BACKGROUND -> "BG"
                                        AssetRole.PROP_OVERLAY -> "Prop"
                                        AssetRole.MAIN_SUBJECT -> "Hero"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.clickable { renamingProjectAsset = pa }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (pa.mediaKind == MediaKind.IMAGE) {
                                                VaultThumb(pa.uriString)
                                            }
                                            Column {
                                                Text(pa.label.take(20), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                                Text("$roleBadge • Tap to rename", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (ui.stage) {
                WorkflowStage.PROJECTS -> ProjectsHubStage(
                    ui = ui,
                    onCreateProject = { title -> viewModel.createNewProject(title, openSetupStage = true) },
                    onCreateAndImportZip = { title ->
                        val pid = viewModel.createNewProject(title, openSetupStage = false)
                        pendingAssetsZipProjectId = pid
                        projectAssetsZipPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    onImportZipForProject = { pid ->
                        pendingAssetsZipProjectId = pid
                        projectAssetsZipPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    onOpenProject = { id -> viewModel.loadProjectFromShelf(id) },
                    onContinueActive = { viewModel.goToStage(WorkflowStage.SETUP) },
                    onResumeLast = viewModel::resumeSavedProject,
                    onDuplicateProject = viewModel::duplicateProjectInShelf,
                    onDeleteProject = viewModel::deleteProjectFromShelf,
                    onClearActiveAssetsZip = viewModel::clearActiveProjectAssetsZip,
                    onRenameProjectAsset = { pa -> renamingProjectAsset = pa }
                )

                WorkflowStage.SETUP -> SetupStage(
                    ui = ui,
                    onScriptChange = viewModel::updateScript,
                    onLoadDemo = viewModel::loadDemoScript,
                    onResumeSaved = viewModel::resumeSavedProject,
                    onPickModel = { modelPicker.launch(arrayOf("*/*")) },
                    onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    onPickBgm = { bgmPicker.launch(arrayOf("audio/*")) },
                    onClearBgm = viewModel::clearBgm,
                    onToggleAutoSfx = viewModel::toggleAutoSfx,
                    onSelectStylePreset = viewModel::selectStylePreset,
                    onApplyDocumentaryTemplate = viewModel::applyDocumentaryTemplate,
                    onSelectFormat = viewModel::selectFormat,
                    onSelectTheme = viewModel::selectTheme,
                    onTogglePosterize12Fps = viewModel::togglePosterize12Fps,
                    onToggleFilmGrain = viewModel::toggleFilmGrain,
                    onToggleWatermark = viewModel::toggleChannelWatermark,
                    onWatermarkChange = viewModel::updateChannelWatermark,
                    onToggleVoiceEnhancer = viewModel::toggleVoiceEnhancer,
                    onAutoDownloadAudio = viewModel::autoDownloadBgmAndSfxPacks,
                    onSelectBgmMood = viewModel::selectBgmMoodTrack,
                    onGenerateDraftVoice = viewModel::generateOfflineDraftVoiceover,
                    onPickTalkingHead = { talkingHeadPicker.launch(arrayOf("video/*")) },
                    onClearTalkingHead = viewModel::clearTalkingHeadVideo,
                    onPexelsKeyChange = viewModel::updatePexelsApiKey,
                    onPickCustomFont = { fontPicker.launch(arrayOf("*/*")) },
                    onClearCustomFont = viewModel::clearCustomFont,
                    onElevenLabsKeyChange = viewModel::updateElevenLabsApiKey,
                    onSelectElevenLabsVoice = viewModel::selectElevenLabsVoice,
                    onGenerateElevenLabsVoice = viewModel::generateElevenLabsVoiceover,
                    onSelectLocalVoice = viewModel::selectLocalVoice,
                    onVoiceSpeedChange = viewModel::updateVoiceSpeed,
                    onVoicePitchChange = viewModel::updateVoicePitch,
                    onSentencePauseChange = viewModel::updateSentencePauseMs,
                    onSelectTtsEngine = viewModel::selectLocalTtsEngine,
                    onSelectHostPersona = viewModel::selectHostPersona,
                    onDubHindi = viewModel::dubProjectToHindi,
                    onSelectNeuralVoicePack = viewModel::selectNeuralVoicePack,
                    onSelectKokoroSpeaker = viewModel::selectKokoroSpeaker,
                    onPhononHfTokenChange = viewModel::updatePhononHfToken,
                    onDownloadNeuralVoicePack = viewModel::downloadNeuralVoicePack,
                    onImportCustomOnnxVoice = viewModel::importCustomOnnxVoice,
                    onDeleteNeuralVoicePack = viewModel::deleteNeuralVoicePack,
                    onGenerateBuiltInNeuralVoice = viewModel::generateBuiltInNeuralVoiceover,
                    onTestVoiceSample = viewModel::testSelectedVoiceSample,
                    onSelectVoiceEmotionMode = viewModel::selectVoiceEmotionMode,
                    onVoiceExpressivenessChange = viewModel::updateVoiceExpressiveness,
                    onToggleFullAutoPilot = viewModel::toggleFullAutoPilot,
                    onToggleCollageKit = viewModel::toggleCollageKit,
                    onToggleRetentionMotion = viewModel::toggleRetentionMotion,
                    onDownloadStarterPack = viewModel::downloadStarterPaperPack,
                    onAddVaultAsset = { vaultImportPicker.launch(arrayOf("image/*", "video/*")) },
                    onRenameVaultAsset = { asset -> renamingAsset = asset },
                    onDeleteVaultAsset = viewModel::deleteVaultAsset,
                    onStart = viewModel::analyzeScriptAndBeginSceneByScene
                )

                WorkflowStage.SCENE_DIRECTOR -> Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    SceneDirectorStageHost(
                        ui = ui,
                        viewModel = viewModel,
                        onPickMedia = { mediaPicker.launch(arrayOf("image/*", "video/*")) },
                        onPickPdfPaper = { pdfPaperPicker.launch(arrayOf("application/pdf")) },
                        onSwapVoiceover = { audioPicker.launch(arrayOf("audio/*")) },
                        onExtractVideoAudio = { videoAudioExtractPicker.launch(arrayOf("video/*")) },
                        onOpenVault = { showVaultDialog = true },
                        onOpenAutoPng = {
                            viewModel.openActiveSlotInAutoPngStudio()
                            showAutoPngDialog = true
                        }
                    )
                }

                WorkflowStage.FINAL_EXPORT -> FinalExportStage(
                    ui = ui,
                    onJumpToScene = { idx ->
                        viewModel.selectScene(idx)
                        viewModel.goToStage(WorkflowStage.SCENE_DIRECTOR)
                    },
                    onBackToDirector = { viewModel.goToStage(WorkflowStage.SCENE_DIRECTOR) },
                    onGeneratePackaging = viewModel::generateYouTubePackaging,
                    onRender = viewModel::renderFinalVideo,
                    onReframeShorts = viewModel::reframeProjectToVerticalShorts,
                    onExportChaptersSrt = viewModel::exportYouTubeChaptersAndSrt,
                    onExportSrtOnly = viewModel::exportSrtOnly,
                    onResyncCaptions = viewModel::resyncCaptionsToSpeechEnvelope,
                    onSearchFreeSfx = viewModel::searchFreeSfxOnline,
                    onDownloadFreeSfx = viewModel::downloadFreeSfxCandidate,
                    onRunRetentionAudit = viewModel::runRetentionPacingAudit,
                    onToggleEndScreenOutro = viewModel::toggleEndScreenOutro,
                    onGenerateBibliography = viewModel::generateResearchBibliography,
                    onSelectExportProfile = viewModel::setExportProfile,
                    onAudioMixChange = viewModel::setAudioMixGains,
                    onSaveBrandKit = viewModel::saveBrandKitDefaults,
                    onExportProjectBackup = viewModel::exportProjectBackupJson,
                    onImportProjectBackup = { backupJsonPicker.launch(arrayOf("application/json", "*/*")) },
                    onPickCustomIntro = { customIntroPicker.launch(arrayOf("video/*")) },
                    onClearCustomIntro = { viewModel.setCustomIntroVideo(null) },
                    onPickCustomOutro = { customOutroPicker.launch(arrayOf("video/*")) },
                    onClearCustomOutro = { viewModel.setCustomOutroVideo(null) },
                    onExportShortsClip = viewModel::renderShortsHighlightClip,
                    onOpenPostRenderStudio = viewModel::openPostRenderStudio,
                    onPickExistingVideoForStudio = { existingExportedVideoPicker.launch(arrayOf("video/mp4", "video/*")) },
                    onToggleRenderCleanForPostCaptions = viewModel::setRenderCleanForPostCaptions
                )
            }
        }
    }

    renamingProjectAsset?.let { pa ->
        var editLabel by remember(pa.id) { mutableStateOf(pa.label) }
        var editRole by remember(pa.id) { mutableStateOf(pa.role) }
        AlertDialog(
            onDismissRequest = { renamingProjectAsset = null },
            title = { Text("Rename Project ZIP Asset for AI", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Give this asset a clear name matching your script so Local AI and Re-Match bind it to the right scene.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = editLabel,
                        onValueChange = { editLabel = it },
                        label = { Text("Asset Name (e.g. DB Cooper Sketch)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssetRole.entries.forEach { roleOpt ->
                            FilterChip(
                                selected = editRole == roleOpt,
                                onClick = { editRole = roleOpt },
                                label = { Text(roleOpt.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editLabel.isNotBlank()) {
                        viewModel.renameProjectAsset(pa.id, editLabel, editRole)
                    }
                    renamingProjectAsset = null
                }) { Text("Save Name") }
            },
            dismissButton = {
                TextButton(onClick = { renamingProjectAsset = null }) { Text("Cancel") }
            }
        )
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Diagnostic Logs (${diagnosticLogs.size})", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Inspect Neural TTS (espeak-ng/samples), Local AI (.gguf Bare-Metal ARM64 / .litertlm), Auto-Pilot, Media Auto-Fill, and Video Render events.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(SmotionLogStore.getFormattedText()))
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Copy All", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { viewModel.exportDiagnosticLogsToDownloads() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Save .txt", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearDiagnosticLogs() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        color = Color(0xFF0B0E14),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (diagnosticLogs.isEmpty()) {
                                Text(
                                    "No log entries yet.",
                                    color = Color(0xFF94A3B8),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            } else {
                                diagnosticLogs.asReversed().forEach { entry ->
                                    val entryColor = when (entry.level) {
                                        SmotionLogStore.Level.ERROR -> Color(0xFFFF6B6B)
                                        SmotionLogStore.Level.WARN -> Color(0xFFFBBF24)
                                        SmotionLogStore.Level.INFO -> Color(0xFF7DD3FC)
                                    }
                                    Text(
                                        text = entry.formatted(),
                                        color = entryColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showApiVaultDialog) {
        var pexelsKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.pexelsApiKey) }
        var elevenKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.elevenLabsApiKey) }
        var elevenVoice by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.elevenLabsVoiceId) }
        var pixabayKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.pixabayApiKey) }
        var unsplashKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.unsplashApiKey) }
        var freesoundKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.freesoundApiKey) }
        var nasaKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.nasaApiKey) }
        var geminiKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.geminiApiKey) }
        var openRouterKey by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.openRouterApiKey) }
        var openRouterModel by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.openRouterModel) }
        var cfAccountId by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.cloudflareAccountId) }
        var cfApiToken by remember(ui.savedApiKeys) { mutableStateOf(ui.savedApiKeys.cloudflareApiToken) }
        var revealKeys by remember { mutableStateOf(false) }
        val mask = if (revealKeys) VisualTransformation.None else PasswordVisualTransformation()
        val uriHandler = LocalUriHandler.current

        AlertDialog(
            onDismissRequest = { showApiVaultDialog = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Permanent API Keys Vault", fontWeight = FontWeight.Bold)
                    Text(
                        "All 8 APIs live-connected • Tap 'Get Key ↗' to open signup page",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show API Keys", style = MaterialTheme.typography.labelMedium)
                        Switch(checked = revealKeys, onCheckedChange = { revealKeys = it })
                    }

                    ApiKeyLinkInputField(
                        title = "Pexels (Free HD Stock Photos)",
                        value = pexelsKey,
                        onValueChange = { pexelsKey = it },
                        placeholder = "Paste Pexels API Key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://www.pexels.com/api/") } }
                    )
                    ApiKeyLinkInputField(
                        title = "ElevenLabs (Pro Studio Voice)",
                        value = elevenKey,
                        onValueChange = { elevenKey = it },
                        placeholder = "Paste ElevenLabs API Key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://elevenlabs.io/app/settings/api-keys") } }
                    )
                    OutlinedTextField(
                        value = elevenVoice,
                        onValueChange = { elevenVoice = it },
                        label = { Text("ElevenLabs Voice ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ApiKeyLinkInputField(
                        title = "NASA (Space & APOD HD)",
                        value = nasaKey,
                        onValueChange = { nasaKey = it },
                        placeholder = "DEMO_KEY or personal NASA key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://api.nasa.gov/") } }
                    )
                    ApiKeyLinkInputField(
                        title = "Pixabay (Free Stock Photos)",
                        value = pixabayKey,
                        onValueChange = { pixabayKey = it },
                        placeholder = "Paste Pixabay API Key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://pixabay.com/api/docs/") } }
                    )
                    ApiKeyLinkInputField(
                        title = "Unsplash (Editorial Photography)",
                        value = unsplashKey,
                        onValueChange = { unsplashKey = it },
                        placeholder = "Paste Unsplash Access Key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://unsplash.com/developers") } }
                    )
                    ApiKeyLinkInputField(
                        title = "Freesound (HQ Sound Effects)",
                        value = freesoundKey,
                        onValueChange = { freesoundKey = it },
                        placeholder = "Paste Freesound API Key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://freesound.org/apiv2/apply/") } }
                    )
                    ApiKeyLinkInputField(
                        title = "Gemini (Optional Cloud AI Director)",
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        placeholder = "Paste Google AI Studio Key",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") } }
                    )
                    ApiKeyLinkInputField(
                        title = "OpenRouter API Key (100+ Free & Pro LLMs)",
                        value = openRouterKey,
                        onValueChange = { openRouterKey = it },
                        placeholder = "sk-or-v1-...",
                        visualTransformation = mask,
                        onOpenLink = { runCatching { uriHandler.openUri("https://openrouter.ai/keys") } }
                    )
                    OutlinedTextField(
                        value = openRouterModel,
                        onValueChange = { openRouterModel = it },
                        label = { Text("OpenRouter Model ID") },
                        placeholder = { Text("google/gemini-2.0-flash-exp:free") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "google/gemini-2.0-flash-exp:free" to "Gemini 2.0 Free",
                            "meta-llama/llama-3.3-70b-instruct:free" to "Llama 3.3 70B Free",
                            "deepseek/deepseek-chat-v3-0324:free" to "DeepSeek V3 Free",
                            "anthropic/claude-3.5-haiku" to "Claude 3.5 Haiku",
                            "openai/gpt-4o-mini" to "GPT-4o Mini"
                        ).forEach { (modelId, label) ->
                            FilterChip(
                                selected = openRouterModel.trim() == modelId,
                                onClick = { openRouterModel = modelId },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Cloudflare Workers AI (100% Free ~170 FLUX Images/Day)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = { uriHandler.openUri("https://dash.cloudflare.com/?to=/:account/ai/workers-ai") }) {
                            Text("Get Free Key ↗")
                        }
                    }
                    OutlinedTextField(
                        value = cfAccountId,
                        onValueChange = { cfAccountId = it },
                        label = { Text("Cloudflare Account ID") },
                        placeholder = { Text("32-character hex Account ID") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = cfApiToken,
                        onValueChange = { cfApiToken = it },
                        label = { Text("Cloudflare Workers AI API Token") },
                        placeholder = { Text("Paste Workers AI token (Free tier)") },
                        visualTransformation = mask,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Built-in Free Keyless APIs (Always Active)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                "OpenAlex • arXiv • PubMed • World Bank • Wikimedia • Art Institute of Chicago • Cleveland Museum • The Met • Internet Archive SFX • Nominatim Maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAllApiKeys(
                            ApiKeysStore.SavedApiKeys(
                                pexelsApiKey = pexelsKey,
                                elevenLabsApiKey = elevenKey,
                                elevenLabsVoiceId = elevenVoice,
                                pixabayApiKey = pixabayKey,
                                unsplashApiKey = unsplashKey,
                                freesoundApiKey = freesoundKey,
                                nasaApiKey = nasaKey,
                                geminiApiKey = geminiKey,
                                openRouterApiKey = openRouterKey,
                                openRouterModel = openRouterModel,
                                cloudflareAccountId = cfAccountId,
                                cloudflareApiToken = cfApiToken
                            )
                        )
                        showApiVaultDialog = false
                    }
                ) {
                    Text("Save Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiVaultDialog = false }) { Text("Close") }
            }
        )
    }

    if (showMemoryDialog) {
        AiMemoryDialog(
            ui = ui,
            onAddRule = viewModel::addManualLesson,
            onDeleteRule = viewModel::deleteLesson,
            onOpenPlaybookStudio = {
                showMemoryDialog = false
                showPlaybookStudio = true
            },
            onDismiss = { showMemoryDialog = false }
        )
    }

    if (showAutoPngDialog) {
        var pngLabel by remember { mutableStateOf("Torn Paper Sticker") }
        AlertDialog(
            onDismissRequest = { showAutoPngDialog = false },
            title = { Text("Auto-PNG + Torn Paper Studio", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Pick any photo to auto-remove its background into a transparent PNG, add a jagged Torn Paper border, and swipe with your finger to erase any stray edges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Subject Cutout (ML Kit)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text("Cleanly cuts people, statues & comics from busy photos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = ui.autoPngUseAiCutout,
                            onCheckedChange = viewModel::toggleAutoPngUseAiCutout
                        )
                    }
                    Button(
                        onClick = { autoPngPicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (ui.autoPngSource == null) "Pick Photo to Convert to PNG" else "Pick Different Photo")
                    }

                    val preview = ui.autoPngPreview
                    if (preview != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF232834))
                                .pointerInput(preview) {
                                    detectTapGestures { offset ->
                                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        viewModel.addAutoPngErasePoint(nx, ny)
                                    }
                                }
                        ) {
                            Image(
                                bitmap = preview.asImageBitmap(),
                                contentDescription = "Auto PNG Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(8.dp)
                            )
                        }
                        Text(
                            "Tip: Tap anywhere on leftover edges to erase (${ui.autoPngErasedPoints.size} touches).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = viewModel::undoAutoPngErase,
                                enabled = ui.autoPngErasedPoints.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) { Text("Undo Touch") }
                            OutlinedButton(
                                onClick = viewModel::clearAutoPngErases,
                                enabled = ui.autoPngErasedPoints.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) { Text("Reset") }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto Remove Background (PNG)", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = ui.autoPngRemoveBg,
                            onCheckedChange = { viewModel.updateAutoPngConfig(it, ui.autoPngSensitivity, ui.autoPngTornPaper) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Add Jagged Torn Paper Effect", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = ui.autoPngTornPaper,
                            onCheckedChange = { viewModel.updateAutoPngConfig(ui.autoPngRemoveBg, ui.autoPngSensitivity, it) }
                        )
                    }
                    if (ui.autoPngRemoveBg) {
                        SmotionSlider(
                            label = "Cutout Sensitivity",
                            value = ui.autoPngSensitivity.toFloat(),
                            range = 20f..110f,
                            default = 54f,
                            valueText = "${ui.autoPngSensitivity}",
                            onChange = { viewModel.updateAutoPngConfig(ui.autoPngRemoveBg, it.toInt(), ui.autoPngTornPaper) },
                            hint = "Higher removes more background."
                        )
                    }
                    OutlinedTextField(
                        value = pngLabel,
                        onValueChange = { pngLabel = it },
                        label = { Text("Sticker Name (saved to Vault)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            viewModel.saveAutoPngResult(pngLabel, attachToActiveScene = ui.stage == WorkflowStage.SCENE_DIRECTOR)
                            showAutoPngDialog = false
                        },
                        enabled = ui.autoPngPreview != null
                    ) {
                        Text(if (ui.stage == WorkflowStage.SCENE_DIRECTOR) "Save & Use" else "Save PNG")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoPngDialog = false }) { Text("Close") }
            }
        )
    }

    if (showProjectsDialog) {
        AlertDialog(
            onDismissRequest = { showProjectsDialog = false },
            title = { Text("Studio Projects Shelf (${ui.savedProjects.size})", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.saveCurrentToProjectShelf() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Current Episode to Shelf")
                    }
                    if (ui.savedProjects.isEmpty()) {
                        Text(
                            "No saved episodes on your shelf yet. Save your current video to switch between multiple Shorts anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ui.savedProjects.forEach { proj ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${proj.sceneCount} scenes • ${proj.themeName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = {
                                        viewModel.loadProjectFromShelf(proj.id)
                                        showProjectsDialog = false
                                    }) { Text("Open") }
                                    TextButton(onClick = { viewModel.duplicateProjectInShelf(proj.id) }) { Text("Copy") }
                                    IconButton(onClick = { viewModel.deleteProjectFromShelf(proj.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Project", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectsDialog = false }) { Text("Done") }
            }
        )
    }

    if (showPackSyncDialog) {
        var pastedPackJson by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPackSyncDialog = false },
            title = { Text("Gemini Episode Pack Sync (Optional)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Import a .zip or .json Episode Pack tailored to your script—or paste the JSON below—to auto-load scenes, theme, host puppet, and bundled assets directly into your Reusable Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showPackSyncDialog = false
                            episodePackPicker.launch(arrayOf("application/zip", "application/json", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick .zip / .json Episode Pack File")
                    }
                    OutlinedTextField(
                        value = pastedPackJson,
                        onValueChange = { pastedPackJson = it },
                        label = { Text("Or Paste Gemini Episode Pack JSON") },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pastedPackJson.isNotBlank()) {
                            viewModel.importEpisodePackJson(pastedPackJson)
                            showPackSyncDialog = false
                        }
                    },
                    enabled = pastedPackJson.isNotBlank() && !ui.isImportingPack
                ) {
                    Text("Apply JSON Pack")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPackSyncDialog = false }) { Text("Close") }
            }
        )
    }

    if (showVaultDialog) {
        var vaultFilterRole by remember { mutableStateOf<AssetRole?>(null) }
        var vaultSearch by remember { mutableStateOf("") }
        var starterOnly by remember { mutableStateOf(false) }
        val filteredVault = ui.vaultAssets.filter { asset ->
            (!starterOnly || asset.label.startsWith(com.sarim.smotion.media.StarterPaperPack.LABEL_PREFIX)) &&
            (vaultFilterRole == null || asset.role == vaultFilterRole) &&
                (vaultSearch.isBlank() || asset.label.contains(vaultSearch, true) || asset.tags.any { it.contains(vaultSearch, true) })
        }
        AlertDialog(
            onDismissRequest = { showVaultDialog = false },
            title = {
                Column {
                    Text("Studio Asset Vault (${ui.vaultAssets.size})", fontWeight = FontWeight.Bold)
                    Text(
                        "Stored on-device: ${"%.1f".format(ui.vaultStorageMb)} MB • Reuse or delete anytime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = vaultSearch,
                        onValueChange = { vaultSearch = it },
                        label = { Text("Search stored assets by name or tag...") },
                        singleLine = true,
                        trailingIcon = if (vaultSearch.isNotEmpty()) {
                            {
                                IconButton(onClick = { vaultSearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        item {
                            FilterChip(
                                selected = vaultFilterRole == null,
                                onClick = { vaultFilterRole = null },
                                label = { Text("All") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = starterOnly,
                                onClick = { starterOnly = !starterOnly },
                                label = { Text("Starter Pack") }
                            )
                        }
                        items(AssetRole.entries) { r ->
                            FilterChip(
                                selected = vaultFilterRole == r,
                                onClick = { vaultFilterRole = r },
                                label = { Text(r.label.substringBefore(" ")) }
                            )
                        }
                    }
                    if (starterOnly) {
                        Text(
                            "Check each cutout. Bad picture? Tap Swap for the next public-domain match, or delete it.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (ui.isBatchAutoFilling && !ui.generalToolStatus.isNullOrBlank()) {
                            Text(ui.generalToolStatus.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (filteredVault.isEmpty()) {
                        Text(
                            "No stored assets yet. Every photo, GIF, clip, or Episode Pack asset you use is saved permanently here for reuse across future videos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredVault, key = { it.id }) { asset ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (asset.mediaKind == MediaKind.IMAGE) {
                                                VaultThumb(asset.uriString)
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = asset.label,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${asset.role.label} • ${asset.mediaKind.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (ui.stage == WorkflowStage.SCENE_DIRECTOR) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        viewModel.applyVaultAssetToActiveSlot(asset)
                                                        showVaultDialog = false
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                                ) { Text("Use", style = MaterialTheme.typography.labelMedium) }
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            if (asset.label.startsWith(com.sarim.smotion.media.StarterPaperPack.LABEL_PREFIX)) {
                                                TextButton(
                                                    onClick = { viewModel.swapStarterAsset(asset) },
                                                    enabled = !ui.isBatchAutoFilling,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) { Text("Swap", style = MaterialTheme.typography.labelMedium) }
                                            }
                                            TextButton(
                                                onClick = { renamingAsset = asset },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text("Rename", style = MaterialTheme.typography.labelMedium)
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteVaultAsset(asset.id) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete Asset",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (ui.vaultAssets.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { viewModel.clearAllVaultAssets() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear All", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (ui.hasSavedProject) {
                            OutlinedButton(
                                onClick = { viewModel.deleteSavedProject() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Delete Draft", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVaultDialog = false }) { Text("Done") }
            }
        )
    }

    if (ui.freeMediaResults.isNotEmpty()) {
        FreeMediaPickerDialog(
            results = ui.freeMediaResults,
            onSelect = viewModel::selectFreeMediaCandidate,
            onDismiss = viewModel::clearFreeMediaResults
        )
    }

    if (ui.bakeOffItems.isNotEmpty()) {
        StyleBakeOffDialog(
            items = ui.bakeOffItems,
            onPickPreset = viewModel::applyBakeOffPreset,
            onDismiss = viewModel::dismissStyleBakeOff
        )
    }
    renamingAsset?.let { targetAsset ->
        var nameInput by remember(targetAsset.id) { mutableStateOf(targetAsset.label) }
        var roleInput by remember(targetAsset.id) { mutableStateOf(targetAsset.role) }
        AlertDialog(
            onDismissRequest = { renamingAsset = null },
            title = { Text("Rename Asset for AI", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Give this asset a clear name matching words in your script (e.g. 'D.B. Cooper Sketch', 'Boeing 727', 'Parachute') so the AI auto-matches it to the right scene.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Asset Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Layer Role:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssetRole.entries.forEach { r ->
                            FilterChip(
                                selected = roleInput == r,
                                onClick = { roleInput = r },
                                label = { Text(r.label.substringBefore(" ")) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameVaultAsset(targetAsset.id, nameInput, roleInput)
                        renamingAsset = null
                    },
                    enabled = nameInput.trim().isNotEmpty()
                ) {
                    Text("Save Name")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingAsset = null }) { Text("Cancel") }
            }
        )
    }

    val studioVideoUri = ui.exportedVideoUri
    if (ui.showPostRenderStudio && studioVideoUri != null) {
        val exportedScenesForStudio = ui.lastExportedScenes ?: ui.scenes
        val exportedFormatForStudio = ui.lastExportAspectFormat ?: ui.aspectFormat
        PostRenderStudioDialog(
            videoUri = studioVideoUri,
            cleanVoiceoverUri = ui.lastExportCleanVoiceoverUri,
            voiceoverOffsetMs = ui.lastExportVoiceoverOffsetMs,
            projectTitle = ui.projectTitle,
            channelName = ui.channelWatermark,
            scriptText = ui.scriptText,
            scenes = exportedScenesForStudio,
            aspectFormat = exportedFormatForStudio,
            inRenderCaptionsWereBaked = exportedScenesForStudio.any { it.style.showCaptions } && !ui.renderCleanForPostCaptions,
            onVideoUpdated = { newUri, note -> viewModel.updateExportedVideoFromStudio(newUri, note) },
            onDismiss = viewModel::closePostRenderStudio
        )
    }

    if (showPlaybookStudio) {
        PlaybookStudioDialog(
            scenes = ui.scenes,
            scriptText = ui.scriptText,
            selectedMode = ui.playbookDirectorMode,
            selectedFoleyProfile = ui.foleySoundProfile,
            savedProfiles = ui.savedPlaybookProfiles,
            lessons = ui.lessons,
            onSelectMode = viewModel::setPlaybookDirectorMode,
            onSelectFoleyProfile = viewModel::setFoleySoundProfile,
            onApplyPlaybookToTimeline = viewModel::applyPlaybookModeToTimeline,
            onAuditAndAutoFixAll = viewModel::auditAndUpgradeTimelineWithPlaybook,
            onAutoSplitLongScenes = { viewModel.autoSplitLongScenes(5000L) },
            onApplyContinuityLocks = viewModel::applyContinuityLocksToTimeline,
            onSaveProfile = viewModel::savePlaybookProfile,
            onApplyProfile = viewModel::applyPlaybookProfile,
            onDeleteProfile = viewModel::deletePlaybookProfile,
            onJumpToScene = viewModel::jumpToSceneFromPlaybook,
            onAddRule = viewModel::addManualLesson,
            onDeleteRule = viewModel::deleteLesson,
            onDismiss = { showPlaybookStudio = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStage(
    ui: SmotionUiState,
    onScriptChange: (String) -> Unit,
    onLoadDemo: () -> Unit,
    onResumeSaved: () -> Unit,
    onPickModel: () -> Unit,
    onPickAudio: () -> Unit,
    onPickBgm: () -> Unit,
    onClearBgm: () -> Unit,
    onToggleAutoSfx: (Boolean) -> Unit,
    onSelectStylePreset: (CreatorStylePreset) -> Unit,
    onApplyDocumentaryTemplate: (AutoTemplatePresetEngine.DocumentaryTemplate) -> Unit,
    onSelectFormat: (AspectFormat) -> Unit,
    onSelectTheme: (VoxTheme) -> Unit,
    onTogglePosterize12Fps: (Boolean) -> Unit,
    onToggleFilmGrain: (Boolean) -> Unit,
    onToggleWatermark: (Boolean) -> Unit,
    onWatermarkChange: (String) -> Unit,
    onToggleVoiceEnhancer: (Boolean) -> Unit,
    onAutoDownloadAudio: () -> Unit,
    onSelectBgmMood: (BgmMoodTrack) -> Unit,
    onGenerateDraftVoice: () -> Unit,
    onPickTalkingHead: () -> Unit,
    onClearTalkingHead: () -> Unit,
    onPexelsKeyChange: (String) -> Unit,
    onPickCustomFont: () -> Unit,
    onClearCustomFont: () -> Unit,
    onElevenLabsKeyChange: (String) -> Unit,
    onSelectElevenLabsVoice: (String) -> Unit,
    onGenerateElevenLabsVoice: () -> Unit,
    onSelectLocalVoice: (String?) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onSentencePauseChange: (Int) -> Unit,
    onSelectTtsEngine: (String?) -> Unit,
    onSelectHostPersona: (HostPuppetPersona) -> Unit,
    onDubHindi: () -> Unit,
    onSelectNeuralVoicePack: (String) -> Unit,
    onSelectKokoroSpeaker: (Int) -> Unit,
    onPhononHfTokenChange: (String) -> Unit,
    onDownloadNeuralVoicePack: (String) -> Unit,
    onImportCustomOnnxVoice: (List<Uri>) -> Unit,
    onDeleteNeuralVoicePack: (String) -> Unit,
    onGenerateBuiltInNeuralVoice: () -> Unit,
    onTestVoiceSample: () -> Unit,
    onSelectVoiceEmotionMode: (LocalNeuralVoiceEngine.VoiceEmotionMode) -> Unit,
    onVoiceExpressivenessChange: (Float) -> Unit,
    onToggleFullAutoPilot: (Boolean) -> Unit,
    onToggleCollageKit: (Boolean) -> Unit,
    onToggleRetentionMotion: (Boolean) -> Unit,
    onDownloadStarterPack: () -> Unit,
    onAddVaultAsset: () -> Unit,
    onRenameVaultAsset: (com.sarim.smotion.model.VaultAsset) -> Unit,
    onDeleteVaultAsset: (String) -> Unit,
    onStart: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Video Script", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${ui.scriptText.split(Regex("\\s+")).count { it.isNotBlank() }} words • Auto-planned into visual beats",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onLoadDemo,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Demo Script", style = MaterialTheme.typography.labelMedium)
                }
            }
            OutlinedTextField(
                value = ui.scriptText,
                onValueChange = onScriptChange,
                modifier = Modifier.fillMaxWidth().height(150.dp),
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Paste your script here. Smotion's Local AI + Vox Playbook plans scenes, boards, charts, myth/comic overlays & paper foley...") }
            )
        }
    }

    // v10.42 Script-Page Assets Viewer & AI Renamer
    var showScriptAssets by remember { mutableStateOf(false) }
    var scriptAssetSearch by remember { mutableStateOf("") }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Studio Assets (${ui.vaultAssets.size})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "View & rename your images so AI auto-matches them to your script",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onAddVaultAsset,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+ Add", style = MaterialTheme.typography.labelMedium)
                    }
                    FilterChip(
                        selected = showScriptAssets,
                        onClick = { showScriptAssets = !showScriptAssets },
                        label = { Text(if (showScriptAssets) "Hide" else "View") }
                    )
                }
            }
            if (showScriptAssets) {
                if (ui.vaultAssets.isEmpty()) {
                    Text(
                        "No assets saved yet. Tap '+ Add' to import images, cutouts, or clips, then rename them so the AI knows which scene to place them in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedTextField(
                        value = scriptAssetSearch,
                        onValueChange = { scriptAssetSearch = it },
                        label = { Text("Filter assets by name...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val shownAssets = ui.vaultAssets.filter { asset ->
                        val q = scriptAssetSearch.trim().lowercase()
                        q.isBlank() || asset.label.lowercase().contains(q) || asset.tags.any { it.contains(q) }
                    }
                    shownAssets.take(30).forEach { asset ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (asset.mediaKind == MediaKind.IMAGE) {
                                    VaultThumb(asset.uriString)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        asset.label,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${asset.role.label.substringBefore(" ")} • AI tags: ${asset.tags.take(4).joinToString(", ").ifBlank { "none" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { onRenameVaultAsset(asset) }) {
                                    Text("Rename")
                                }
                                IconButton(onClick = { onDeleteVaultAsset(asset.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Asset",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                    if (shownAssets.size > 30) {
                        Text(
                            "Showing first 30 of ${shownAssets.size} assets — type above to filter.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Audio Mix (Any MP3/WAV/M4A) & Local AI", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPickAudio, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (ui.voiceoverUri != null) "Voiceover ✓" else "Voiceover")
                }
                OutlinedButton(onClick = onPickBgm, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (ui.bgmUri != null) "BGM ✓" else "Add BGM")
                }
            }
            if (ui.voiceoverName != null) {
                val sec = (ui.voiceoverDurationMs ?: 0L) / 1000.0
                Text(
                    "Voiceover: ${ui.voiceoverName} (${String.format("%.1f", sec)}s) — auto-transcoded to AAC",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (ui.bgmName != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "BGM: ${ui.bgmName} (auto-ducked under speech)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearBgm) { Text("Remove") }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto Vox SFX (Paper Rip & Sticker Pops)")
                Switch(checked = ui.enableAutoSfx, onCheckedChange = onToggleAutoSfx)
            }

            OutlinedButton(
                onClick = onPickModel,
                modifier = Modifier.fillMaxWidth(),
                enabled = !ui.isCopyingModel
            ) {
                Icon(Icons.Default.Memory, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (ui.localModelPath != null) "Local AI: ${ui.localModelName}" else "Import Local AI (.gguf / .litertlm)")
            }
            if (ui.isCopyingModel) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (ui.lessons.isNotEmpty()) {
                Text(
                    "AI Memory Active: ${ui.lessons.size} learned rule(s) + Built-In Vox Playbook.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Style, Format & Channel Branding", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Creator Style Preset", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CreatorStylePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = ui.stylePreset == preset,
                        onClick = { onSelectStylePreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }
            Text(
                ui.activeAutoTemplateName?.let { "Smart Script Templates (Auto-Selected: $it)" }
                    ?: "Smart Script Templates (14 Documentary Looks — Auto-Selected in Auto-Pilot)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AutoTemplatePresetEngine.TEMPLATES.forEach { tpl ->
                    FilterChip(
                        selected = ui.activeAutoTemplateName == tpl.label,
                        onClick = { onApplyDocumentaryTemplate(tpl) },
                        label = { Text(tpl.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Text(ui.stylePreset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)

            OutlinedTextField(
                value = ui.channelWatermark,
                onValueChange = onWatermarkChange,
                label = { Text("Channel Watermark Badge") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Show Channel Watermark", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = ui.showChannelWatermark, onCheckedChange = onToggleWatermark)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onPickCustomFont, modifier = Modifier.weight(1f)) {
                    Text(ui.customFontName?.let { "Font: ${it.take(20)}" } ?: "Import Custom Channel Font (.ttf / .otf)")
                }
                if (ui.customFontName != null) {
                    TextButton(onClick = onClearCustomFont) { Text("Reset") }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("12 fps Stop-Motion Collage Feel", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = ui.posterize12Fps, onCheckedChange = onTogglePosterize12Fps)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Documentary Film Grain & Vignette", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = ui.filmGrainVignette, onCheckedChange = onToggleFilmGrain)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Documentary Voice Enhancer (-14 LUFS)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = ui.voiceEnhancerEnabled, onCheckedChange = onToggleVoiceEnhancer)
            }
            Text("Auto-Download Royalty-Free BGM & 14 SFX Pack", style = MaterialTheme.typography.labelLarge)
            Button(
                onClick = onAutoDownloadAudio,
                enabled = !ui.isDownloadingAudioPack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ui.isDownloadingAudioPack) "Downloading & Caching Audio Pack..." else "Auto-Download All Documentary BGM & SFX")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ui.bgmCatalog.forEach { track ->
                    FilterChip(
                        selected = ui.bgmName?.contains(track.title) == true,
                        onClick = { onSelectBgmMood(track) },
                        label = { Text(if (track.isCached) "✓ ${track.title}" else track.title) }
                    )
                }
            }
            // AI Narrator Studio: Local Human-Like Neural Voice + Built-In ElevenLabs
            Text("AI Narrator Studio (No Mic Needed)", fontWeight = FontWeight.Bold)
            SmotionSlider(
                label = "Voice Speed",
                value = ui.voiceSpeed,
                range = 0.75f..1.20f,
                default = 1.00f,
                valueText = "${String.format("%.2f", ui.voiceSpeed)}× · ${changeVsNormal(ui.voiceSpeed, "faster", "slower")}",
                onChange = onVoiceSpeedChange,
                hint = "Reset = 1.00× (natural human pace). Emotional pacing auto-adapts per sentence."
            )
            SmotionSlider(
                label = "Voice Pitch (Offline Fallback)",
                value = ui.voicePitch,
                range = 0.75f..1.20f,
                default = 0.98f,
                valueText = "${String.format("%.2f", ui.voicePitch)}× · ${changeVsNormal(ui.voicePitch, "higher", "lower")} · ${semitones(ui.voicePitch)}",
                onChange = onVoicePitchChange,
                hint = "Reset = 0.98×. Neural TTS auto-inflects pitch per sentence emotion."
            )
            SmotionSlider(
                label = "Pause Between Sentences",
                value = ui.sentencePauseMs.toFloat(),
                range = 180f..800f,
                default = 280f,
                valueText = "${ui.sentencePauseMs} ms (${if (ui.sentencePauseMs >= 280) "+" else "−"}${kotlin.math.abs(ui.sentencePauseMs - 280)} ms)",
                onChange = { onSentencePauseChange(it.toInt()) },
                hint = "Reset = 280 ms natural breath pause."
            )
            val nekoEngine = ui.localTtsEngines.firstOrNull { it.isNekoSpeak }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (nekoEngine != null) {
                        Text(
                            "NekoSpeak Detected ✓ (Pocket-TTS / Kokoro / Voice Clone)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = ui.selectedTtsEnginePkg == nekoEngine.packageName,
                                onClick = { onSelectTtsEngine(nekoEngine.packageName) },
                                label = { Text(if (ui.selectedTtsEnginePkg == nekoEngine.packageName) "NekoSpeak Active ✓" else "Use NekoSpeak") }
                            )
                            Button(
                                onClick = {
                                    onSelectTtsEngine(nekoEngine.packageName)
                                    onGenerateDraftVoice()
                                },
                                enabled = !ui.isGeneratingDraftVoice
                            ) {
                                Text("Synthesize via NekoSpeak")
                            }
                        }
                    } else {
                        Text(
                            "NekoSpeak Offline TTS (Optional): Install NekoSpeak v1.5.9+ ARM64 on your phone to unlock Pocket-TTS voice cloning & Kokoro directly inside Smotion.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (ui.localTtsEngines.isNotEmpty()) {
                Text("On-Device Voice Engine (Supports NekoSpeak & Sherpa-ONNX APK)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = ui.selectedTtsEnginePkg == null,
                        onClick = { onSelectTtsEngine(null) },
                        label = { Text("System Default") }
                    )
                    ui.localTtsEngines.forEach { eng ->
                        FilterChip(
                            selected = ui.selectedTtsEnginePkg == eng.packageName,
                            onClick = { onSelectTtsEngine(eng.packageName) },
                            label = { Text(eng.label) }
                        )
                    }
                }
            }
            if (ui.localVoices.isNotEmpty()) {
                Text("Local Neural Voice", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = ui.selectedLocalVoiceName == null,
                        onClick = { onSelectLocalVoice(null) },
                        label = { Text("Auto Best Neural") }
                    )
                    ui.localVoices.forEach { lv ->
                        FilterChip(
                            selected = ui.selectedLocalVoiceName == lv.name,
                            onClick = { onSelectLocalVoice(lv.name) },
                            label = { Text(lv.label) }
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onGenerateDraftVoice,
                enabled = !ui.isGeneratingDraftVoice && !ui.isGeneratingElevenLabs,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (ui.isGeneratingDraftVoice) "Synthesizing Paced Local Neural Voice..."
                    else "Generate Local Human-Like Voice (Offline + Breath Pauses)"
                )
            }

            val localCtx = androidx.compose.ui.platform.LocalContext.current
            OutlinedButton(
                onClick = {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://k2-fsa.github.io/sherpa/onnx/tts/apk-engine.html"))
                        localCtx.startActivity(intent)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Download Free On-Device AI Voice APK (Sherpa-ONNX Kokoro / Piper)")
            }

            OutlinedButton(
                onClick = onDubHindi,
                enabled = !ui.isDubbingHindi && !ui.isGeneratingDraftVoice && !ui.isGeneratingElevenLabs,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (ui.isDubbingHindi) "Dubbing Project to Hindi (On-Device)..."
                    else "1-Tap Offline Hindi Auto-Dub (Audio + Captions)"
                )
            }

            Text("Paper-Cutout Host Puppet (Lip-Synced On-Device)", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HostPuppetPersona.entries.forEach { persona ->
                    FilterChip(
                        selected = ui.hostPersona == persona,
                        onClick = { onSelectHostPersona(persona) },
                        label = { Text(persona.label) }
                    )
                }
            }

            Text("ElevenLabs Studio Voice (Pro Human Realism)", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = ui.elevenLabsApiKey,
                onValueChange = onElevenLabsKeyChange,
                label = { Text("ElevenLabs API Key (xi-api-key)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ElevenLabsVoiceClient.PRESETS.forEach { preset ->
                    FilterChip(
                        selected = ui.elevenLabsVoiceId == preset.id,
                        onClick = { onSelectElevenLabsVoice(preset.id) },
                        label = { Text(preset.label) }
                    )
                }
            }
            OutlinedTextField(
                value = ui.elevenLabsVoiceId,
                onValueChange = onSelectElevenLabsVoice,
                label = { Text("ElevenLabs Voice ID (or pick preset above)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(
                onClick = onGenerateElevenLabsVoice,
                enabled = !ui.isGeneratingElevenLabs && !ui.isGeneratingDraftVoice && ui.elevenLabsApiKey.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (ui.isGeneratingElevenLabs) "Generating ElevenLabs Studio Audio..."
                    else "Generate ElevenLabs Documentary Voiceover"
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onPickTalkingHead, modifier = Modifier.weight(1f)) {
                    Text(ui.talkingHeadName?.let { "A-Roll: ${it.take(18)}" } ?: "A-Roll Talking-Head Clip (Optional)")
                }
                if (ui.talkingHeadUri != null) {
                    TextButton(onClick = onClearTalkingHead) { Text("Clear") }
                }
            }
            OutlinedTextField(
                value = ui.pexelsApiKey,
                onValueChange = onPexelsKeyChange,
                label = { Text("Optional Free Pexels API Key (Wikimedia & Archive work with zero key)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectFormat.entries.forEach { fmt ->
                    FilterChip(selected = ui.aspectFormat == fmt, onClick = { onSelectFormat(fmt) }, label = { Text(fmt.label) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoxTheme.entries.forEach { theme ->
                    FilterChip(selected = ui.theme == theme, onClick = { onSelectTheme(theme) }, label = { Text(theme.label) })
                }
            }
        }
    }

    // v10.1 Built-In 100% Offline Human AI Voice Generator (Sherpa-ONNX: Kokoro-82M & Piper VITS)
    val selectedPack = LocalNeuralVoiceEngine.CATALOG.firstOrNull { it.id == ui.selectedNeuralVoicePackId }
        ?: LocalNeuralVoiceEngine.CATALOG.first()
    val isSelectedPackInstalled = ui.installedNeuralVoiceIds.contains(selectedPack.id)
    val customOnnxVoicePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportCustomOnnxVoice(uris)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            "Built-In Human AI Voice (Offline)",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "Kokoro, Piper & Gradium Phonon • 0 API Keys • 100% Offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text("Human Emotion & Delivery", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LocalNeuralVoiceEngine.VoiceEmotionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = ui.voiceEmotionMode == mode,
                        onClick = { onSelectVoiceEmotionMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            SmotionSlider(
                label = "Human Expressiveness",
                value = ui.voiceExpressiveness,
                range = 0f..1f,
                default = 0.78f,
                valueText = "${(ui.voiceExpressiveness * 100).toInt()}%",
                onChange = onVoiceExpressivenessChange,
                hint = "Controls energetic/enthusiastic/calm/suspense pitch, speed & breath variation."
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LocalNeuralVoiceEngine.CATALOG.forEach { pack ->
                    val installed = ui.installedNeuralVoiceIds.contains(pack.id)
                    val selected = ui.selectedNeuralVoicePackId == pack.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectNeuralVoicePack(pack.id) },
                        label = {
                            Text(
                                text = (if (installed) "✓ " else "") + pack.displayName.substringBefore(" ("),
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Text(
                "${selectedPack.displayName} (${selectedPack.sizeLabel}) — ${selectedPack.subtitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (selectedPack.requiresHfToken && !isSelectedPackInstalled) {
                OutlinedTextField(
                    value = ui.phononHfToken,
                    onValueChange = onPhononHfTokenChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Hugging Face Token (hf_...)") },
                    placeholder = { Text("Accept terms at huggingface.co/gradium/phonon-40m-hi") }
                )
                Text(
                    "Gated model (CC BY-NC 4.0): 1) Accept terms on Hugging Face  2) Paste free read token above  3) Tap Download.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (selectedPack.arch == LocalNeuralVoiceEngine.EngineArch.KOKORO) {
                Text(
                    "Kokoro Studio Speaker:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LocalNeuralVoiceEngine.kokoroSpeakersForPack(selectedPack.id).forEach { spk ->
                        FilterChip(
                            selected = ui.selectedKokoroSpeakerId == spk.sid,
                            onClick = { onSelectKokoroSpeaker(spk.sid) },
                            label = { Text(spk.label, maxLines = 1) }
                        )
                    }
                }
            }

            if (ui.isDownloadingNeuralVoice) {
                LinearProgressIndicator(
                    progress = { ui.neuralVoiceDownloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!ui.neuralVoiceStatus.isNullOrBlank()) {
                Text(
                    ui.neuralVoiceStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isSelectedPackInstalled) {
                    val isCustomOnnx = selectedPack.id == LocalNeuralVoiceEngine.CUSTOM_ONNX_PACK_ID
                    Button(
                        onClick = {
                            if (isCustomOnnx) {
                                customOnnxVoicePicker.launch(arrayOf("*/*"))
                            } else {
                                onDownloadNeuralVoicePack(selectedPack.id)
                            }
                        },
                        enabled = !ui.isDownloadingNeuralVoice && !ui.isGeneratingNeuralVoice,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                ui.isDownloadingNeuralVoice -> if (isCustomOnnx) "Importing..." else "Downloading..."
                                isCustomOnnx -> "Import .onnx + .json"
                                else -> "Download Voice (${selectedPack.sizeLabel})"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onTestVoiceSample,
                        enabled = !ui.isTestingVoiceSample && !ui.isGeneratingNeuralVoice && !ui.isDownloadingNeuralVoice,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(if (ui.isTestingVoiceSample) "..." else "▶ 5s Test", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onGenerateBuiltInNeuralVoice,
                        enabled = !ui.isGeneratingNeuralVoice && !ui.isDownloadingNeuralVoice && !ui.isTestingVoiceSample,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (ui.isGeneratingNeuralVoice) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp).width(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Synthesizing...")
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Generate AI Voice", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = onTestVoiceSample,
                        enabled = !ui.isTestingVoiceSample && !ui.isGeneratingNeuralVoice && !ui.isDownloadingNeuralVoice,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        if (ui.isTestingVoiceSample) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(16.dp).width(16.dp))
                        } else {
                            Text("▶ 5s", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    if (selectedPack.id == LocalNeuralVoiceEngine.CUSTOM_ONNX_PACK_ID) {
                        OutlinedButton(
                            onClick = { customOnnxVoicePicker.launch(arrayOf("*/*")) },
                            enabled = !ui.isDownloadingNeuralVoice && !ui.isGeneratingNeuralVoice,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text("Swap", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { onDeleteNeuralVoicePack(selectedPack.id) },
                        enabled = !ui.isGeneratingNeuralVoice && !ui.isDownloadingNeuralVoice && !ui.isTestingVoiceSample,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete voice pack")
                    }
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (ui.fullAutoPilotEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Full Auto-Pilot Mode",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "1-Tap: Auto Voiceover • AI Directing • All 7 APIs + Museum Art • Geo-Maps • Torn-Paper Cutouts",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = ui.fullAutoPilotEnabled,
                onCheckedChange = onToggleFullAutoPilot
            )
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Paper Collage Studio Look", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Auto per scene: Paper Diorama • Newsprint Poster • Torn Title Card • Ribbon Banner. Backgrounds stay paper; only subjects are fetched.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = ui.collageKitEnabled, onCheckedChange = onToggleCollageKit)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Retention Motion Pack", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Punch-in every ~2.5 s • hook slam • exit moves • paper map zoom on places • stat counter cards • draw-on arrows • yellow key words • beat sync" +
                            (ui.beatGrid?.let { " (BGM ${it.bpm} BPM)" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = ui.retentionMotionEnabled, onCheckedChange = onToggleRetentionMotion)
            }
            OutlinedButton(
                onClick = onDownloadStarterPack,
                enabled = !ui.isBatchAutoFilling,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ui.isBatchAutoFilling) "Downloading paper cutouts..." else "Download Starter Paper Pack (${com.sarim.smotion.media.StarterPaperPack.ITEMS.size} named vintage cutouts)")
            }
            if (ui.isBatchAutoFilling && !ui.generalToolStatus.isNullOrBlank()) {
                Text(ui.generalToolStatus.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    Button(
        onClick = onStart,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        enabled = !ui.isPlanning && !ui.isCopyingModel
    ) {
        if (ui.isPlanning) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(20.dp).width(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                ui.plannerStatus.orEmpty().ifBlank { "Running Auto-Pilot..." },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (ui.fullAutoPilotEnabled) "Run Full Auto-Pilot & Direct Video" else "Start Scene-by-Scene Vox Director",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneDirectorStage(
    ui: SmotionUiState,
    onSelectScene: (Int) -> Unit,
    onSelectAssetSlot: (Int) -> Unit,
    onPickMedia: () -> Unit,
    onSkipSlot: () -> Unit,
    onToggleCutout: (Int, Boolean) -> Unit,
    onToggleBgRemoval: (Int, Boolean) -> Unit,
    onAddManualProp: () -> Unit,
    onAddSubjectLayer: () -> Unit,
    onMoveLayer: (Int) -> Unit,
    onSetSceneLook: (String) -> Unit,
    onRemoveSlot: (Int) -> Unit,
    onScrubPreview: (Float) -> Unit,
    onScrubTimeline: (Float) -> Unit,
    onTogglePlayPreview: () -> Unit,
    onAiFixScene: (String, Boolean) -> Unit,
    onManualEdit: (String?, String?, MotionPreset?, VoxGraphicOverlay?, String?, Float?, Float?, Float?, Long?) -> Unit,
    onEditCitation: (String) -> Unit,
    onEditSfx: (SceneSfxCue) -> Unit,
    onEditBoardAndDiagram: (BoardSurface?, String?, ScienceDiagramType?, StoryAct?, Boolean?) -> Unit,
    onTrimTiming: (Long, Long) -> Unit,
    onCanvasTransform: (Float, Float, Float, Float) -> Unit,
    onSmartReframe: () -> Unit,
    onToggleSafeZones: (Boolean) -> Unit,
    onOpenVault: () -> Unit,
    onSearchFreeMedia: () -> Unit,
    onSearchActiveSlotWithQuery: (String) -> Unit,
    onSkipAllMissingAssets: () -> Unit,
    onToggleAutoConvertPng: (Boolean) -> Unit,
    onToggleTornPaperVideoGif: (Boolean) -> Unit,
    onUpdateMediaGrain: (Float) -> Unit,
    onToggleAutoVfxDirector: (Boolean) -> Unit,
    onSetParticlePreset: (SceneParticlePreset) -> Unit,
    onSetVfxPreset: (SceneVfxPreset) -> Unit,
    onToggleImpactShake: (Boolean) -> Unit,
    onSelectIntroStyle: (EditorialIntroStyle) -> Unit,
    onSelectIntroDuration: (Float) -> Unit,
    onGenerateOrSyncAssetIntro: () -> Unit,
    onRemoveAssetIntro: () -> Unit,
    onMoveIntroPosition: (Int) -> Unit,
    onPickIntroMusic: (Uri) -> Unit,
    onClearIntroMusic: () -> Unit,
    onPickChannelLogo: (Uri) -> Unit,
    onMoveSceneUp: () -> Unit,
    onMoveSceneDown: () -> Unit,
    onSplitScene: () -> Unit,
    onDuplicateScene: () -> Unit,
    onSelectPaperRepo: (ResearchPaperAndScienceClient.PaperRepo) -> Unit,
    onSearchPapers: (String) -> Unit,
    onApplyPaperToScene: (ResearchPaperAndScienceClient.ResearchPaperResult) -> Unit,
    onBuildScriptFromPaper: (ResearchPaperAndScienceClient.ResearchPaperResult) -> Unit,
    onFetchWorldBank: (String, ResearchPaperAndScienceClient.WorldBankIndicatorPreset) -> Unit,
    onFetchScientistDossier: (String) -> Unit,
    onPickPdfPaper: () -> Unit,
    onImportPdfPage: (Int) -> Unit,
    onUpdateDocExtras: (String, String) -> Unit,
    comicMythVm: SmotionViewModel,
    onSelectDirectorTab: (DirectorStudioTab) -> Unit,
    onSelectColorGrade: (CinemaColorGrade) -> Unit,
    onSelectCaptionStyle: (CaptionStylePreset) -> Unit,
    onCaptionVerticalPosChange: (Float) -> Unit,
    onToggleLetterbox235: (Boolean) -> Unit,
    onToggleBoardPaperTear: (Boolean) -> Unit,
    onToggleSmartPaperFoley: (Boolean) -> Unit,
    onSelectSceneTransition: (SceneTransitionType) -> Unit,
    onPreviewTransition: () -> Unit,
    onApplyStylePreset: (EpisodeStylePreset) -> Unit,
    onSelectCameraMotion: (CameraMotionPreset) -> Unit,
    onApplyPacingMultiplier: (Float) -> Unit,
    onBatchAutoFillEmptyScenes: () -> Unit,
    onBatchGenerateAiArt: () -> Unit,
    onTogglePreferAiArtInAutoPilot: (Boolean) -> Unit,
    onOpenSlotInAutoPng: () -> Unit,
    onOpenBakeOff: () -> Unit,
    onApproveNext: () -> Unit,
    onGoExport: () -> Unit,
    onUpdateSceneStyle: (Boolean, (SceneStyleConfig) -> SceneStyleConfig) -> Unit,
    onAddTextOverlay: () -> Unit,
    onUpdateTextOverlay: (String, Boolean, (CustomTextOverlay) -> CustomTextOverlay) -> Unit,
    onRemoveTextOverlay: (String) -> Unit,
    onResetSceneLayout: () -> Unit,
    onEditChannelWatermark: (String) -> Unit,
    onToggleChannelWatermark: (Boolean) -> Unit,
    onAddAnnotation: (String) -> Unit,
    onUpdateAnnotation: (String, Boolean, (CustomAnnotationOverlay) -> CustomAnnotationOverlay) -> Unit,
    onRemoveAnnotation: (String) -> Unit,
    onToggleEmphasizedWord: (String) -> Unit,
    onSetKeyframeStart: () -> Unit,
    onSetKeyframeEnd: () -> Unit,
    onTouchTargetTransform: (String, Float, Float, Float, Float) -> Unit,
    onSetAssetTiming: (String, Long, Long) -> Unit,
    onRemoveBgForAsset: (String) -> Unit,
    onSetAssetEdgeStyle: (String, String) -> Unit,
    onSetAssetAnimation: (String, String) -> Unit,
    onAddAltPoseFrame: (String, Uri) -> Unit,
    onClearAltPoseFrames: (String) -> Unit,
    onSaveCustomStylePreset: (String) -> Unit,
    onApplyCustomStylePreset: (String) -> Unit,
    onDeleteCustomStylePreset: (String) -> Unit,
    onAutoDirectAllScenes: () -> Unit,
    onToggleWholeProjectAeMode: () -> Unit,
    onGenerateAiImage: () -> Unit,
    onAiImagePromptChange: (String) -> Unit,
    onEnhanceAiPrompt: () -> Unit,
    onToggleAiImageOfflineOnly: (Boolean) -> Unit,
    onApplyStyleToAll: () -> Unit,
    onInsertIntro: () -> Unit,
    onInsertChapter: () -> Unit,
    onAppendOutro: () -> Unit,
    onSetExactDuration: (Long) -> Unit,
    onUndoEdit: () -> Unit,
    onRedoEdit: () -> Unit,
    onSelectBundledFont: (String, String) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onInsertSceneRelative: (Boolean, Boolean) -> Unit,
    onDeleteScene: (Boolean) -> Unit,
    onMergeWithNext: () -> Unit,
    onNudgeAudioBoundary: (Long, Long, Boolean) -> Unit,
    onSnapEdgeToPlayhead: (Boolean) -> Unit,
    onToggleGlobalCaptions: (Boolean) -> Unit,
    onToggleGlobalHeadlines: (Boolean) -> Unit,
    onToggleGlobalTornEffects: (Boolean) -> Unit,
    onSetMotionEnergy: (MotionEnergyPreset) -> Unit,
    onFixDuplicateVisuals: () -> Unit,
    onSwapVoiceover: () -> Unit,
    onToggleAutoSyncOnVoImport: (Boolean) -> Unit,
    onResyncToAudio: () -> Unit,
    onTrimVoiceoverSilence: () -> Unit,
    onSyncWordsWithNeuralAsr: () -> Unit = {},
    onExtractVideoAudio: () -> Unit,
    onBeatSyncCuts: () -> Unit,
    onAutoClipViralShort: () -> Unit,
    onAutoPickTopicBgm: () -> Unit,
    onDragSceneBoundary: (Int, Long) -> Unit,
    onDenoiseAndPrecisionAlignVoiceover: () -> Unit,
    onToggleMedia3GpuPipeline: (Boolean) -> Unit,
    onClearAllCitations: () -> Unit,
    onToggleAutoSfx: (Boolean) -> Unit,
    onSetCameraMotion: (CameraMotionPreset) -> Unit,
    onSetTransition: (SceneTransitionType) -> Unit,
    onAutoSplitLongScenes: () -> Unit,
    onAutoDirectFlow: () -> Unit,
    onMoveScene: (Int) -> Unit,
    onExportThumbnailPng: () -> Unit,
    onApplyProjectZipAsset: (VaultAsset) -> Unit,
    onRematchProjectZip: () -> Unit,
    onBackSetup: () -> Unit
) {
    val scene = ui.scenes.getOrNull(ui.activeSceneIndex) ?: return
    val activeSlot = scene.assets.getOrNull(ui.activeAssetSlotIndex)

    var fixFeedback by remember(scene.id) { mutableStateOf("") }
    var saveAsLesson by remember { mutableStateOf(true) }
    var showManualEditor by remember { mutableStateOf(false) }
    var touchTarget by remember(scene.id) {
        val initSlot = scene.assets.getOrNull(ui.activeAssetSlotIndex)
        mutableStateOf(initSlot?.let { "ASSET:${it.assetId}" } ?: "SUBJECT")
    }
    var showQuickTimingFx by remember(scene.id) { mutableStateOf(false) }
    var quickAssetSource by remember { mutableStateOf("ZIP") }
    var quickAssetRoleFilter by remember { mutableStateOf<AssetRole?>(null) }
    LaunchedEffect(scene.id, ui.activeAssetSlotIndex) {
        val slot = scene.assets.getOrNull(ui.activeAssetSlotIndex)
        if (slot != null &&
            !touchTarget.startsWith("TXT:") &&
            !touchTarget.startsWith("ANN:") &&
            touchTarget != "HEADLINE" &&
            touchTarget != "CAPTIONS" &&
            touchTarget != "COMIC_BUBBLE"
        ) {
            touchTarget = "ASSET:${slot.assetId}"
        }
    }
    // 0 = Sleek Default (gives ~55%+ height to editing options below), 1 = Mini (~72% for options), 2 = Tall Preview
    var previewSizeMode by remember { mutableStateOf(0) }
    var rippleEditMode by remember { mutableStateOf(false) }

    val sceneDurSec = (scene.endMs - scene.startMs).coerceAtLeast(500L) / 1000.0
    val playheadMs = scene.startMs + ((scene.endMs - scene.startMs).coerceAtLeast(500L) * ui.previewProgress.coerceIn(0f, 1f)).toLong()
    val playheadLabel = String.format("%02d:%04.1f", (playheadMs / 60000L), (playheadMs % 60000L) / 1000.0)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // v10.50 SLEEK PRO-EDITOR PINNED PREVIEW DOCK (compact by default so 2x+ options stay visible below!)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable(enabled = ui.activeSceneIndex > 0) {
                                onSelectScene((ui.activeSceneIndex - 1).coerceAtLeast(0))
                            }
                        ) {
                            Text(
                                "◀",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ui.activeSceneIndex > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                        Text(
                            "S${scene.id}/${ui.scenes.size} • ${String.format("%.1f", sceneDurSec)}s",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable(enabled = ui.activeSceneIndex < ui.scenes.lastIndex) {
                                onSelectScene((ui.activeSceneIndex + 1).coerceAtMost(ui.scenes.lastIndex))
                            }
                        ) {
                            Text(
                                "▶",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ui.activeSceneIndex < ui.scenes.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                    val isWholeProjectAe = ui.stylePreset == CreatorStylePreset.CINEMATIC_AE_EDITORIAL ||
                        scene.style.cinematicAeMode
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            playheadLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isWholeProjectAe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (isWholeProjectAe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { onToggleWholeProjectAeMode() }
                        ) {
                            Text(
                                text = if (isWholeProjectAe) "✨ AE ON" else "✨ AE Mode",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWholeProjectAe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { onAutoDirectAllScenes() }
                        ) {
                            Text(
                                text = "🪄 Auto-Direct",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { onExportThumbnailPng() }
                        ) {
                            Text(
                                text = "🖼️ Thumb",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (previewSizeMode == 1) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { previewSizeMode = (previewSizeMode + 1) % 3 }
                        ) {
                            Text(
                                text = when (previewSizeMode) {
                                    1 -> "Expand"
                                    2 -> "Normal"
                                    else -> "Mini"
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (previewSizeMode == 1) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                val previewHeight = when (previewSizeMode) {
                    1 -> if (ui.aspectFormat == AspectFormat.VERTICAL_9_16) 104.dp else 92.dp
                    2 -> if (ui.aspectFormat == AspectFormat.VERTICAL_9_16) 232.dp else 184.dp
                    else -> if (ui.aspectFormat == AspectFormat.VERTICAL_9_16) 156.dp else 134.dp
                }
                val livePreviewProgress by rememberUpdatedState(ui.previewProgress)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(scene.id, scene.assets, scene.style, scene.customTextOverlays, scene.customAnnotations, ui.aspectFormat) {
                            detectTapGestures { tapOffset ->
                                val vidAspect = if (ui.aspectFormat == AspectFormat.VERTICAL_9_16) 9f / 16f else 16f / 9f
                                val curSceneDurMs = (scene.endMs - scene.startMs).coerceAtLeast(500L)
                                val curElapsedMs = (livePreviewProgress.coerceIn(0f, 1f) * curSceneDurMs).toLong()
                                val hitKey = hitTestPreviewLayer(
                                    tapX = tapOffset.x,
                                    tapY = tapOffset.y,
                                    boxW = size.width.toFloat(),
                                    boxH = size.height.toFloat(),
                                    videoAspect = vidAspect,
                                    scene = scene,
                                    elapsedMs = curElapsedMs
                                )
                                if (hitKey != null) {
                                    touchTarget = hitKey
                                    if (hitKey.startsWith("ASSET:")) {
                                        val hitId = hitKey.removePrefix("ASSET:")
                                        val hitIdx = scene.assets.indexOfFirst { it.assetId == hitId }
                                        if (hitIdx >= 0 && hitIdx != ui.activeAssetSlotIndex) {
                                            onSelectAssetSlot(hitIdx)
                                        }
                                    } else if (hitKey == "SUBJECT") {
                                        val mainIdx = scene.assets.indexOfFirst { it.role == AssetRole.MAIN_SUBJECT }
                                        if (mainIdx >= 0 && mainIdx != ui.activeAssetSlotIndex) {
                                            onSelectAssetSlot(mainIdx)
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(scene.id, touchTarget) {
                            detectTransformGestures { _, pan, zoom, rotation ->
                                val dx = if (size.width > 0) pan.x / size.width.toFloat() * 1.6f else 0f
                                val dy = if (size.height > 0) pan.y / size.height.toFloat() * 1.6f else 0f
                                onTouchTargetTransform(touchTarget, dx, dy, zoom, rotation)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val previewBmp = ui.previewBitmap?.takeIf { !it.isRecycled }
                    if (previewBmp != null) {
                        val imgBmp = remember(previewBmp) { previewBmp.asImageBitmap() }
                        Image(
                            bitmap = imgBmp,
                            contentDescription = "Live Vox Preview (Tap to Select, Drag/Pinch to Resize)",
                            modifier = Modifier
                                .aspectRatio(if (ui.aspectFormat == AspectFormat.VERTICAL_9_16) 9f / 16f else 16f / 9f)
                                .fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text("Rendering preview...", style = MaterialTheme.typography.labelSmall)
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (ui.showSafeZones && kotlin.math.abs(scene.style.subjectOffsetX) < 0.03f && kotlin.math.abs(scene.style.subjectOffsetY) < 0.03f) {
                            drawLine(
                                color = Color(0x4438BDF8),
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 2f
                            )
                        }
                        if (ui.showSafeZones) {
                            val safeMarginX = size.width * 0.08f
                            val safeTop = size.height * 0.12f
                            val safeBottom = size.height * 0.78f
                            drawRect(
                                color = Color(0x99FACC15),
                                topLeft = Offset(safeMarginX, safeTop),
                                size = Size(size.width - safeMarginX * 2f, safeBottom - safeTop),
                                style = Stroke(width = 3f)
                            )
                        }
                        // v12.0.0 CapCut-style dashed gold selection bounding box & 4 corner handles (editor-only, hidden on play/export)
                        if (!ui.isPlayingPreview && scene.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                            val vidAspect = if (ui.aspectFormat == AspectFormat.VERTICAL_9_16) 9f / 16f else 16f / 9f
                            val selBox = computePreviewLayerBox(
                                targetKey = touchTarget,
                                boxW = size.width,
                                boxH = size.height,
                                videoAspect = vidAspect,
                                scene = scene
                            )
                            if (selBox != null) {
                                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                drawRect(
                                    color = Color(0xFFFACC15),
                                    topLeft = Offset(selBox.left, selBox.top),
                                    size = Size(selBox.width, selBox.height),
                                    style = Stroke(width = 2.6f, pathEffect = dashEffect)
                                )
                                val handleR = 5.5f
                                val corners = listOf(
                                    Offset(selBox.left, selBox.top),
                                    Offset(selBox.left + selBox.width, selBox.top),
                                    Offset(selBox.left, selBox.top + selBox.height),
                                    Offset(selBox.left + selBox.width, selBox.top + selBox.height)
                                )
                                corners.forEach { c ->
                                    drawCircle(color = Color.White, radius = handleR, center = c)
                                    drawCircle(
                                        color = Color(0xFFFACC15),
                                        radius = handleR,
                                        center = c,
                                        style = Stroke(width = 2.4f)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(34.dp)
                ) {
                    IconButton(onClick = onTogglePlayPreview, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (ui.isPlayingPreview) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause Live Preview",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Slider(
                        value = ui.previewProgress,
                        onValueChange = onScrubPreview,
                        modifier = Modifier.weight(1f)
                    )
                }
                // v15.9.0 DIRECT LAYER SELECTOR BAR (always visible right below the video renderer!)
                val hasComicBubble = scene.style.comicBubbleText.isNotBlank() ||
                    scene.graphicOverlay == VoxGraphicOverlay.COMIC_SPEECH_BUBBLE ||
                    (scene.guidedComicPanelPan && scene.style.comicAutoQuoteBubble)
                val isNonAssetTarget = touchTarget == "COMIC_BUBBLE" ||
                    touchTarget == "HEADLINE" ||
                    touchTarget == "CAPTIONS" ||
                    touchTarget.startsWith("TXT:") ||
                    touchTarget.startsWith("ANN:")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        Text(
                            "Layers:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    itemsIndexed(scene.assets) { idx, asset ->
                        val k = "ASSET:${asset.assetId}"
                        val isSel = !isNonAssetTarget && (
                            idx == ui.activeAssetSlotIndex ||
                                touchTarget == k
                            )
                        val roleCountBefore = scene.assets.take(idx).count { it.role == asset.role }
                        val shortRole = when (asset.role) {
                            AssetRole.BACKGROUND -> if (roleCountBefore == 0) "BG" else "BG ${roleCountBefore + 1}"
                            AssetRole.MAIN_SUBJECT -> if (roleCountBefore == 0) "Hero" else "Hero ${roleCountBefore + 1}"
                            AssetRole.PROP_OVERLAY -> "Prop ${roleCountBefore + 1}"
                        }
                        val kindIcon = when {
                            asset.importedUri == null -> "➕"
                            asset.mediaKind == MediaKind.GIF -> "🎞️"
                            asset.mediaKind == MediaKind.VIDEO_CLIP -> "🎬"
                            else -> "🖼️"
                        }
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (isSel) 1.6.dp else 1.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.clickable {
                                onSelectAssetSlot(idx)
                                touchTarget = k
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (asset.importedUri != null && asset.mediaKind != MediaKind.VIDEO_CLIP) {
                                    VaultThumb(asset.importedUri.toString(), size = 22.dp)
                                } else {
                                    Text(kindIcon, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = "${idx + 1}.$shortRole",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (hasComicBubble) {
                        item {
                            FilterChip(
                                selected = touchTarget == "COMIC_BUBBLE",
                                onClick = { touchTarget = "COMIC_BUBBLE" },
                                label = { Text("💬 Bubble", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                    if (scene.style.showHeadline) {
                        item {
                            FilterChip(
                                selected = touchTarget == "HEADLINE",
                                onClick = { touchTarget = "HEADLINE" },
                                label = { Text("📰 Title", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                    if (scene.style.showCaptions && scene.words.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = touchTarget == "CAPTIONS",
                                onClick = { touchTarget = "CAPTIONS" },
                                label = { Text("💬 Subs", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                    itemsIndexed(scene.customTextOverlays) { tIdx, ov ->
                        val k = "TXT:${ov.id}"
                        FilterChip(
                            selected = touchTarget == k,
                            onClick = { touchTarget = k },
                            label = { Text("🏷️ T${tIdx + 1}", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                    itemsIndexed(scene.customAnnotations) { anIdx, ann ->
                        val k = "ANN:${ann.id}"
                        FilterChip(
                            selected = touchTarget == k,
                            onClick = { touchTarget = k },
                            label = { Text("🖊️ D${anIdx + 1}", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                    item {
                        ElevatedAssistChip(
                            onClick = onAddManualProp,
                            label = { Text("+ Prop", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                    item {
                        ElevatedAssistChip(
                            onClick = onAddSubjectLayer,
                            label = { Text("+ Hero", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                }
                if (ui.scenes.isNotEmpty() && previewSizeMode != 1) {
                    WaveformTimelineBar(
                        bars = ui.waveformBars,
                        scenes = ui.scenes,
                        activeSceneIndex = ui.activeSceneIndex,
                        activeSceneProgress = ui.previewProgress,
                        onScrubFraction = onScrubTimeline
                    )
                }
            }
        }

        // v10.50 SCROLLABLE DIRECTOR WORKSPACE (2x+ vertical space for editing controls!)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // v15.9.0 INSTANT LAYER ASSET DOCK (directly below the video renderer & layer bar for 1-tap asset swapping!)
            activeSlot?.let { slot ->
                val slotRoleLabel = when (slot.role) {
                    AssetRole.BACKGROUND -> "Background"
                    AssetRole.MAIN_SUBJECT -> "Hero Subject"
                    AssetRole.PROP_OVERLAY -> "Prop / GIF"
                }
                val slotStatus = when {
                    slot.importedUri != null -> slot.mediaKind.label
                    slot.skipped -> "Skipped"
                    else -> "Empty"
                }
                val hasZipAssets = ui.projectAssets.isNotEmpty()
                val hasVaultAssets = ui.vaultAssets.isNotEmpty()
                val effectiveSource = when {
                    quickAssetSource == "ZIP" && hasZipAssets -> "ZIP"
                    quickAssetSource == "VAULT" && hasVaultAssets -> "VAULT"
                    hasZipAssets -> "ZIP"
                    hasVaultAssets -> "VAULT"
                    else -> "NONE"
                }
                val shelfPool = when (effectiveSource) {
                    "ZIP" -> ui.projectAssets
                    "VAULT" -> ui.vaultAssets
                    else -> emptyList()
                }
                val filteredShelf = shelfPool.filter { item ->
                    quickAssetRoleFilter == null || item.role == quickAssetRoleFilter
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.52f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Row 1: Selected Layer Summary + Quick Z-Order / Remove BG / Delete
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (slot.importedUri != null && slot.mediaKind != MediaKind.VIDEO_CLIP) {
                                    VaultThumb(slot.importedUri.toString(), size = 30.dp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Layer #${ui.activeAssetSlotIndex + 1} • $slotRoleLabel ($slotStatus)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (slot.promptToUser.isNotBlank()) {
                                        Text(
                                            text = slot.promptToUser,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (ui.activeAssetSlotIndex > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.clickable { onMoveLayer(-1) }
                                    ) {
                                        Text("◀", modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (ui.activeAssetSlotIndex < scene.assets.lastIndex) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.clickable { onMoveLayer(1) }
                                    ) {
                                        Text("▶", modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (scene.assets.size > 1) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                        modifier = Modifier.clickable { onRemoveSlot(ui.activeAssetSlotIndex) }
                                    ) {
                                        Text("🗑", modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        // Row 2: 1-Tap Change Asset Action Buttons
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilledTonalButton(
                                    onClick = onPickMedia,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        if (slot.importedUri != null) "📁 Replace" else "📁 Pick Media",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (slot.importedUri != null && slot.role != AssetRole.BACKGROUND) {
                                item {
                                    ElevatedAssistChip(
                                        onClick = { onRemoveBgForAsset(slot.assetId) },
                                        label = { Text("✂️ Remove BG", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                            }
                            item {
                                ElevatedAssistChip(
                                    onClick = onSearchFreeMedia,
                                    enabled = !ui.isSearchingFreeMedia,
                                    label = {
                                        Text(
                                            if (ui.isSearchingFreeMedia) "Searching..." else "🔍 Free Media",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                            item {
                                ElevatedAssistChip(
                                    onClick = onGenerateAiImage,
                                    enabled = !ui.isGeneratingAiImage && !ui.isEnhancingAiPrompt,
                                    label = {
                                        Text(
                                            if (ui.isGeneratingAiImage) "Generating..." else "✨ AI Art",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                            item {
                                ElevatedAssistChip(
                                    onClick = onOpenVault,
                                    label = { Text("🗂️ Vault (${ui.vaultAssets.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                )
                            }
                            if (slot.importedUri != null) {
                                item {
                                    FilterChip(
                                        selected = showQuickTimingFx,
                                        onClick = { showQuickTimingFx = !showQuickTimingFx },
                                        label = { Text("⏱ Timing & FX", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        // Optional Expandable Per-Layer Timing, Cutout Edge & Animation Controls
                        if (showQuickTimingFx && slot.importedUri != null) {
                            val sceneDurMs = (scene.endMs - scene.startMs).coerceAtLeast(500L)
                            val relPlayheadMs = (ui.previewProgress * sceneDurMs).toLong().coerceIn(0L, sceneDurMs)
                            val inLabel = if (slot.enterDelayMs >= 0L) String.format("%.1fs", slot.enterDelayMs / 1000f) else "Auto"
                            val outLabel = if (slot.exitAtMs > 0L) String.format("%.1fs", slot.exitAtMs / 1000f) else "End"
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item {
                                    Text(
                                        "⏱ $inLabel→$outLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                item {
                                    ElevatedAssistChip(
                                        onClick = { onSetAssetTiming(slot.assetId, relPlayheadMs, slot.exitAtMs) },
                                        label = { Text("In @ now", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                                item {
                                    ElevatedAssistChip(
                                        onClick = {
                                            val clampedOut = relPlayheadMs.coerceAtLeast((slot.enterDelayMs.coerceAtLeast(0L)) + 250L)
                                            onSetAssetTiming(slot.assetId, slot.enterDelayMs, clampedOut)
                                        },
                                        label = { Text("Out @ now", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                                if (slot.enterDelayMs >= 0L || slot.exitAtMs > 0L) {
                                    item {
                                        ElevatedAssistChip(
                                            onClick = { onSetAssetTiming(slot.assetId, -1L, -1L) },
                                            label = { Text("Full", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            // v15.9.2 Appear ("In on word") & Disappear ("Out on word") word-synced timing strips
                            val timingWords = remember(scene.id, scene.words, scene.line, sceneDurMs) {
                                if (scene.words.isNotEmpty()) {
                                    scene.words.take(40).map { cw ->
                                        Triple(
                                            cw.word,
                                            (cw.startMs - scene.startMs).coerceIn(0L, sceneDurMs),
                                            (cw.endMs - scene.startMs).coerceIn(0L, sceneDurMs)
                                        )
                                    }
                                } else {
                                    val toks = scene.line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(40)
                                    val step = if (toks.isNotEmpty()) sceneDurMs / toks.size else sceneDurMs
                                    toks.mapIndexed { wIdx, w ->
                                        Triple(w, wIdx * step, ((wIdx + 1) * step).coerceAtMost(sceneDurMs))
                                    }
                                }
                            }
                            if (timingWords.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    item {
                                        Text(
                                            "▶ In word:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    itemsIndexed(timingWords) { _, (wText, relStartMs, _) ->
                                        val isInSelected = slot.enterDelayMs >= 0L && kotlin.math.abs(slot.enterDelayMs - relStartMs) <= 100L
                                        FilterChip(
                                            selected = isInSelected,
                                            onClick = {
                                                val safeExit = if (slot.exitAtMs > 0L && slot.exitAtMs <= relStartMs + 200L) -1L else slot.exitAtMs
                                                onSetAssetTiming(slot.assetId, relStartMs, safeExit)
                                            },
                                            label = { Text(wText.take(12), style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    item {
                                        Text(
                                            "⏹ Out word:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = slot.exitAtMs <= 0L,
                                            onClick = { onSetAssetTiming(slot.assetId, slot.enterDelayMs, -1L) },
                                            label = { Text("Scene End", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                    itemsIndexed(timingWords) { _, (wText, _, relEndMs) ->
                                        val isOutSelected = slot.exitAtMs > 0L && kotlin.math.abs(slot.exitAtMs - relEndMs) <= 120L
                                        FilterChip(
                                            selected = isOutSelected,
                                            onClick = {
                                                val minOut = (slot.enterDelayMs.coerceAtLeast(0L)) + 180L
                                                val clampedOut = relEndMs.coerceAtLeast(minOut).coerceAtMost(sceneDurMs)
                                                onSetAssetTiming(slot.assetId, slot.enterDelayMs, clampedOut)
                                            },
                                            label = { Text(wText.take(12), style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            val posePicker = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.OpenDocument()
                            ) { pickedUri ->
                                if (pickedUri != null) {
                                    onAddAltPoseFrame(slot.assetId, pickedUri)
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val edgeOpts = listOf(
                                    "CLEAN_ALPHA" to "Clean",
                                    "THIN_WHITE_DIECUT" to "White Cut",
                                    "TORN_PAPER" to "Torn"
                                )
                                items(edgeOpts) { (edgeKey, edgeLbl) ->
                                    FilterChip(
                                        selected = slot.cutoutEdgeStyle == edgeKey,
                                        onClick = { onSetAssetEdgeStyle(slot.assetId, edgeKey) },
                                        label = { Text(edgeLbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                                if (slot.role != AssetRole.BACKGROUND) {
                                    items(com.sarim.smotion.model.AssetAnimationStyle.entries) { animOpt ->
                                        FilterChip(
                                            selected = slot.assetAnimation.equals(animOpt.key, ignoreCase = true),
                                            onClick = { onSetAssetAnimation(slot.assetId, animOpt.key) },
                                            label = { Text("✨ ${animOpt.label}", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                                item {
                                    ElevatedAssistChip(
                                        onClick = { posePicker.launch(arrayOf("image/*")) },
                                        label = {
                                            val poseCount = slot.altFrameUris.size
                                            Text(
                                                if (poseCount > 0) "🎭 +Pose (${poseCount + 1})" else "🎭 +Pose",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                                if (slot.altFrameUris.isNotEmpty()) {
                                    item {
                                        ElevatedAssistChip(
                                            onClick = { onClearAltPoseFrames(slot.assetId) },
                                            label = { Text("Reset Poses", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }

                        // Row 3: 1-Tap Visual Asset Shelf (Project ZIP + Vault) right below the layer selector!
                        if (hasZipAssets || hasVaultAssets) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (hasZipAssets) {
                                    item {
                                        FilterChip(
                                            selected = effectiveSource == "ZIP",
                                            onClick = { quickAssetSource = "ZIP" },
                                            label = { Text("📦 ZIP (${ui.projectAssets.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                                if (hasVaultAssets) {
                                    item {
                                        FilterChip(
                                            selected = effectiveSource == "VAULT",
                                            onClick = { quickAssetSource = "VAULT" },
                                            label = { Text("🗂️ Vault (${ui.vaultAssets.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                        )
                                    }
                                }
                                item {
                                    FilterChip(
                                        selected = quickAssetRoleFilter == null,
                                        onClick = { quickAssetRoleFilter = null },
                                        label = { Text("All", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                                items(AssetRole.entries) { rOpt ->
                                    val rLbl = when (rOpt) {
                                        AssetRole.BACKGROUND -> "BG"
                                        AssetRole.MAIN_SUBJECT -> "Hero"
                                        AssetRole.PROP_OVERLAY -> "Prop"
                                    }
                                    FilterChip(
                                        selected = quickAssetRoleFilter == rOpt,
                                        onClick = { quickAssetRoleFilter = if (quickAssetRoleFilter == rOpt) null else rOpt },
                                        label = { Text(rLbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                    )
                                }
                                if (effectiveSource == "ZIP") {
                                    item {
                                        TextButton(
                                            onClick = onRematchProjectZip,
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Text("🔄 Re-Match", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            if (filteredShelf.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(filteredShelf, key = { it.id }) { pa ->
                                        val isCurrentOnLayer = slot.importedUri?.toString() == pa.uriString
                                        val paRoleTag = when (pa.role) {
                                            AssetRole.BACKGROUND -> "BG"
                                            AssetRole.MAIN_SUBJECT -> "Hero"
                                            AssetRole.PROP_OVERLAY -> "Prop"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isCurrentOnLayer) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                width = if (isCurrentOnLayer) 1.8.dp else 1.dp,
                                                color = if (isCurrentOnLayer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier.clickable { onApplyProjectZipAsset(pa) }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .width(86.dp)
                                                    .padding(5.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                if (pa.mediaKind != MediaKind.VIDEO_CLIP) {
                                                    VaultThumb(pa.uriString, size = 48.dp)
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("🎬", style = MaterialTheme.typography.titleMedium)
                                                    }
                                                }
                                                Text(
                                                    text = pa.label.take(14),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isCurrentOnLayer) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (isCurrentOnLayer) "✓ On Layer" else paRoleTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isCurrentOnLayer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "No assets match this role filter — tap All to view every asset.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Single compact Scene Picker Strip (no duplicate scene row!)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                itemsIndexed(ui.scenes) { idx, sc ->
                    val durSec = (sc.endMs - sc.startMs).coerceAtLeast(500L) / 1000.0
                    val isLong = durSec > 10.0
                    val mark = if (sc.approved) "✓" else if (isLong) "!" else ""
                    val chipLabel = "S${sc.id} ${String.format("%.1f", durSec)}s$mark"
                    val isSel = idx == ui.activeSceneIndex
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isLong && !isSel) MaterialTheme.colorScheme.error.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.clickable { onSelectScene(idx) }
                    ) {
                        Text(
                            text = chipLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // v11.2 CapCut-Style Visual Multi-Scene Filmstrip Timeline + Draggable Cut Handles
            if (ui.scenes.isNotEmpty()) {
                VisualTimelineStrip(
                    scenes = ui.scenes,
                    activeSceneIndex = ui.activeSceneIndex,
                    activeSceneProgress = ui.previewProgress,
                    waveformBars = ui.waveformBars,
                    onSelectScene = onSelectScene,
                    onDragBoundary = onDragSceneBoundary,
                    onScrubFraction = onScrubTimeline
                )
            }

            // v10.45 1-TAP CAMERA MOTION BAR (right under the pinned live preview)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Text(
                        "🎥 Camera:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(CameraMotionPreset.entries) { cam ->
                    val shortLabel = when (cam) {
                        CameraMotionPreset.ZOOM_IN -> "Zoom In"
                        CameraMotionPreset.ZOOM_OUT -> "Zoom Out"
                        CameraMotionPreset.PAN_LEFT_RIGHT -> "Pan L→R"
                        CameraMotionPreset.PAN_RIGHT_LEFT -> "Pan R→L"
                        CameraMotionPreset.STATIC_LOCK -> "Static Lock"
                    }
                    FilterChip(
                        selected = scene.cameraMotion == cam,
                        onClick = { onSetCameraMotion(cam) },
                        label = { Text(shortLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // v10.46 1-TAP TRANSITION QUICK-BAR (right under Camera bar)
            val quickTransitions = listOf(
                SceneTransitionType.TORN_PAPER_CENTER_RIP to "Center Rip",
                SceneTransitionType.PAPER_WIPE to "Paper Rip",
                SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR to "Diagonal Peel",
                SceneTransitionType.TORN_PAPER_PAGE_PEEL to "Page Curl",
                SceneTransitionType.WHIP_PAN_SLIDE to "Whip Pan",
                SceneTransitionType.CROSSFADE to "Crossfade",
                SceneTransitionType.HARD_CUT to "Hard Cut"
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Text(
                        "🎞️ Cut:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(quickTransitions) { (trans, label) ->
                    FilterChip(
                        selected = scene.transitionType == trans,
                        onClick = { onSetTransition(trans) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // v10.41 PRO NLE TIMELINE, CUT & AUDIO-SYNC EDITOR
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎬 Timeline Cut & Audio Sync", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !rippleEditMode,
                                onClick = { rippleEditMode = false },
                                label = { Text("🔒 Audio Sync") }
                            )
                            FilterChip(
                                selected = rippleEditMode,
                                onClick = { rippleEditMode = true },
                                label = { Text("🌊 Ripple") }
                            )
                        }
                    }
                    Text(
                        if (!rippleEditMode)
                            "Audio-Sync Roll: Moving cuts rolls the adjacent scene so the rest of your voiceover never drifts."
                        else
                            "Ripple Mode: Expanding, inserting, or deleting shifts all following scenes on the timeline.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    // Row 1: Cut, Insert Before/After, Merge, Delete
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = onSplitAtPlayhead, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("✂️ Cut Here")
                        }
                        OutlinedButton(onClick = { onInsertSceneRelative(false, rippleEditMode) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("+ Before")
                        }
                        OutlinedButton(onClick = { onInsertSceneRelative(true, rippleEditMode) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("+ After")
                        }
                        OutlinedButton(
                            onClick = onMergeWithNext,
                            enabled = ui.activeSceneIndex + 1 < ui.scenes.size,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Merge Next")
                        }
                        OutlinedButton(
                            onClick = { onDeleteScene(rippleEditMode) },
                            enabled = ui.scenes.size > 1,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("🗑 Delete")
                        }
                        OutlinedButton(
                            onClick = { onMoveScene(-1) },
                            enabled = ui.activeSceneIndex > 0,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("◀ Move")
                        }
                        OutlinedButton(
                            onClick = { onMoveScene(1) },
                            enabled = ui.activeSceneIndex + 1 < ui.scenes.size,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Move ▶")
                        }
                        OutlinedButton(
                            onClick = onDuplicateScene,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("📋 Clone")
                        }
                    }

                    // v10.46 LIVE PACING READOUT + 1-TAP PRO STUDIO ADDONS
                    val avgSec = if (ui.scenes.isNotEmpty()) {
                        ui.scenes.map { (it.endMs - it.startMs).coerceAtLeast(500L) / 1000.0 }.average()
                    } else 0.0
                    val longSceneCount = ui.scenes.count { (it.endMs - it.startMs) > 10_000L }
                    val hookSec = ui.scenes.firstOrNull()?.let { (it.endMs - it.startMs) / 1000.0 } ?: 0.0
                    Text(
                        "⏱ Pace: Avg ${String.format("%.1f", avgSec)}s/scene • Hook ${String.format("%.1f", hookSec)}s • " +
                            if (longSceneCount > 0) "$longSceneCount scene(s) >10s ⚠️" else "All scenes ≤10s ✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (longSceneCount > 0) Color(0xFFD84315) else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = onAutoSplitLongScenes,
                            enabled = longSceneCount > 0,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("✂️ Split All >10s ($longSceneCount)")
                        }
                        FilledTonalButton(
                            onClick = onAutoDirectFlow,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("🎲 Auto-Direct Flow")
                        }
                        OutlinedButton(
                            onClick = onExportThumbnailPng,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("🖼️ 1080p Paper Thumb")
                        }
                    }

                    // Row 2: Snap Start/End Directly to Current Playhead
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { onSnapEdgeToPlayhead(true) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("⏮ Start = Playhead", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { onSnapEdgeToPlayhead(false) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("⏭ End = Playhead", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Row 3: Expand / Shrink Scene Duration
                    Text(
                        "Expand / Reduce Scene ${scene.id} (${String.format("%.2f", sceneDurSec)}s):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onNudgeAudioBoundary(0L, -1000L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) { Text("-1.0s") }
                        OutlinedButton(onClick = { onNudgeAudioBoundary(0L, -250L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) { Text("-0.25s") }
                        OutlinedButton(onClick = { onNudgeAudioBoundary(0L, 250L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) { Text("+0.25s") }
                        OutlinedButton(onClick = { onNudgeAudioBoundary(0L, 1000L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) { Text("+1.0s") }
                    }

                    // Row 4: Fine Trim Scene Start / End Audio Boundary
                    Text(
                        "Trim Audio Window (${String.format("%.2f", scene.startMs / 1000.0)}s → ${String.format("%.2f", scene.endMs / 1000.0)}s):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onNudgeAudioBoundary(-250L, 0L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)) { Text("In -0.25s", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(onClick = { onNudgeAudioBoundary(250L, 0L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)) { Text("In +0.25s", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(onClick = { onNudgeAudioBoundary(0L, -250L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)) { Text("Out -0.25s", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(onClick = { onNudgeAudioBoundary(0L, 250L, rippleEditMode) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)) { Text("Out +0.25s", style = MaterialTheme.typography.labelSmall) }
                    }

                    // Row 5: Import/Swap Voiceover + Auto-Arrange Toggle + Re-Sync + Hide Source Badges
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = onSwapVoiceover, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("🎙 Import / Swap VO")
                        }
                        FilterChip(
                            selected = ui.autoSyncScenesOnVoiceoverImport,
                            onClick = { onToggleAutoSyncOnVoImport(!ui.autoSyncScenesOnVoiceoverImport) },
                            label = {
                                Text(
                                    if (ui.autoSyncScenesOnVoiceoverImport) "⚡ Auto-Arrange VO: ON" else "⚡ Auto-Arrange VO: OFF",
                                    maxLines = 1
                                )
                            }
                        )
                        OutlinedButton(
                            onClick = onResyncToAudio,
                            enabled = ui.voiceoverUri != null,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("🔄 Re-Sync Now")
                        }
                        OutlinedButton(onClick = onClearAllCitations, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("🏷️ Hide Sources")
                        }
                        FilterChip(
                            selected = ui.enableAutoSfx,
                            onClick = { onToggleAutoSfx(!ui.enableAutoSfx) },
                            label = { Text(if (ui.enableAutoSfx) "🔊 SFX ON" else "🔇 SFX OFF") }
                        )
                    }

                    // Row 5b: v11.1 Universal Creator Power Tools (Auto BGM, Silence Trim, Video->Audio, Beat-Sync, Auto-Shorts)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        item {
                            FilledTonalButton(
                                onClick = onSyncWordsWithNeuralAsr,
                                enabled = ui.voiceoverUri != null && ui.scenes.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("🎙️ AI Word-Sync", style = MaterialTheme.typography.labelSmall) }
                        }
                        item {
                            FilledTonalButton(
                                onClick = onAutoPickTopicBgm,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("🎵 Auto-Pick BGM", style = MaterialTheme.typography.labelSmall) }
                        }
                        item {
                            OutlinedButton(
                                onClick = onTrimVoiceoverSilence,
                                enabled = ui.voiceoverUri != null,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("✂️ Trim Silence", style = MaterialTheme.typography.labelSmall) }
                        }
                        item {
                            OutlinedButton(
                                onClick = onExtractVideoAudio,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("🎬 Extract Video Audio", style = MaterialTheme.typography.labelSmall) }
                        }
                        item {
                            OutlinedButton(
                                onClick = onBeatSyncCuts,
                                enabled = ui.bgmUri != null && ui.scenes.size >= 2,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("🥁 Beat-Sync Cuts", style = MaterialTheme.typography.labelSmall) }
                        }
                        item {
                            FilledTonalButton(
                                onClick = onDenoiseAndPrecisionAlignVoiceover,
                                enabled = ui.voiceoverUri != null,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("🎙️ Denoise & Exact Sync", style = MaterialTheme.typography.labelSmall) }
                        }
                        item {
                            FilterChip(
                                selected = ui.useMedia3GpuPipeline,
                                onClick = { onToggleMedia3GpuPipeline(!ui.useMedia3GpuPipeline) },
                                label = {
                                    Text(
                                        if (ui.useMedia3GpuPipeline) "⚡ GPU Media3: ON" else "⚡ GPU Media3: OFF",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = onAutoClipViralShort,
                                enabled = ui.scenes.size >= 2,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("⚡ Auto-Clip Short", style = MaterialTheme.typography.labelSmall) }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        item {
                            FilterChip(
                                selected = ui.globalHeadlinesEnabled,
                                onClick = { onToggleGlobalHeadlines(!ui.globalHeadlinesEnabled) },
                                label = { Text(if (ui.globalHeadlinesEnabled) "📰 Headlines ON" else "🚫 Headlines OFF") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = !ui.globalTornEffectsEnabled,
                                onClick = { onToggleGlobalTornEffects(!ui.globalTornEffectsEnabled) },
                                label = { Text(if (ui.globalTornEffectsEnabled) "🧹 Remove Torn FX" else "✂️ Restore Torn FX") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = ui.globalCaptionsEnabled,
                                onClick = { onToggleGlobalCaptions(!ui.globalCaptionsEnabled) },
                                label = { Text(if (ui.globalCaptionsEnabled) "💬 Captions ON" else "🔇 Captions OFF") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onFixDuplicateVisuals,
                                label = { Text("🛡️ No-Repeat Guard") }
                            )
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            Text(
                                "Motion:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(MotionEnergyPreset.entries.size) { mIdx ->
                            val preset = MotionEnergyPreset.entries[mIdx]
                            val icon = when (preset) {
                                MotionEnergyPreset.CALM_DOC -> "🐢"
                                MotionEnergyPreset.BALANCED -> "⚖️"
                                MotionEnergyPreset.PUNCHY -> "⚡"
                            }
                            FilterChip(
                                selected = ui.motionEnergy == preset,
                                onClick = { onSetMotionEnergy(preset) },
                                label = { Text("$icon ${preset.label}", maxLines = 1) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = onUndoEdit, enabled = ui.canUndo, modifier = Modifier.weight(1f)) { Text("↩ Undo") }
                        OutlinedButton(onClick = onRedoEdit, enabled = ui.canRedo, modifier = Modifier.weight(1f)) { Text("↪ Redo") }
                    }
                }
            }

            // Direct Touch Drag Target, Reframe & Style Bake-Off Controls
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        item {
                            FilterChip(selected = touchTarget == "SUBJECT", onClick = { touchTarget = "SUBJECT" }, label = { Text("🎯 Main") })
                        }
                        itemsIndexed(scene.assets.filter { it.importedUri != null }) { aIdx, asset ->
                            val k = "ASSET:${asset.assetId}"
                            val icon = when (asset.mediaKind) {
                                MediaKind.GIF -> "🎞️"
                                MediaKind.VIDEO_CLIP -> "🎬"
                                else -> "🖼️"
                            }
                            val roleTag = when (asset.role) {
                                AssetRole.PROP_OVERLAY -> "Overlay"
                                AssetRole.BACKGROUND -> "BG"
                                else -> "Pic"
                            }
                            FilterChip(
                                selected = touchTarget == k,
                                onClick = { touchTarget = k },
                                label = { Text("$icon $roleTag ${aIdx + 1}", maxLines = 1) }
                            )
                        }
                        item {
                            FilterChip(selected = touchTarget == "HEADLINE", onClick = { touchTarget = "HEADLINE" }, label = { Text("📰 Drag Headline") })
                        }
                        item {
                            FilterChip(selected = touchTarget == "CAPTIONS", onClick = { touchTarget = "CAPTIONS" }, label = { Text("💬 Drag Captions") })
                        }
                        itemsIndexed(scene.customTextOverlays) { idx, ov ->
                            val k = "TXT:${ov.id}"
                            FilterChip(selected = touchTarget == k, onClick = { touchTarget = k }, label = { Text("🏷️ Text #${idx + 1}") })
                        }
                        itemsIndexed(scene.customAnnotations) { idx, ann ->
                            val k = "ANN:${ann.id}"
                            FilterChip(selected = touchTarget == k, onClick = { touchTarget = k }, label = { Text("🖊️ Draw #${idx + 1}") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = onSmartReframe, modifier = Modifier.weight(1f)) {
                            Text(if (ui.aspectFormat == AspectFormat.HORIZONTAL_16_9) "Reframe → 9:16 Shorts" else "Reframe → 16:9 YouTube")
                        }
                        FilterChip(
                            selected = ui.showSafeZones,
                            onClick = { onToggleSafeZones(!ui.showSafeZones) },
                            label = { Text("Safe Zones") }
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenBakeOff,
                        enabled = !ui.isBuildingBakeOff,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (ui.isBuildingBakeOff) "Rendering 4 Styles Side-by-Side..." else "Style Bake-Off: Compare 4 Looks Side-by-Side")
                    }
                    Text("Surroundings: ${scene.surroundings}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    if (scene.techniqueNote.isNotBlank()) {
                        Text("Director Craft: ${scene.techniqueNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            MissingAssetsRequestCard(
                ui = ui,
                onFocusSlot = { sIdx, aIdx ->
                    onSelectScene(sIdx)
                    onSelectAssetSlot(aIdx)
                },
                onPickMedia = onPickMedia,
                onSearchWithQuery = onSearchActiveSlotWithQuery,
                onSkipSlot = onSkipSlot,
                onRetryAutoFill = onBatchAutoFillEmptyScenes,
                onSkipAll = onSkipAllMissingAssets
            )

    // v13.1.0 Pro Tabbed Settings Bar — Every Setting Has Its Own Clean Tab
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(DirectorStudioTab.entries) { tab ->
                val isSelected = ui.directorTab == tab
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectDirectorTab(tab) },
                    label = {
                        Text(
                            tab.label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                )
            }
        }
    }

    if (ui.directorTab == DirectorStudioTab.LAYERS) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Scene ${scene.id} Layers (${scene.assets.count { it.isResolved }}/${scene.assets.size})", fontWeight = FontWeight.Bold)
                TextButton(onClick = onAddManualProp) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Add Prop/GIF")
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                scene.assets.forEachIndexed { idx, req ->
                    val status = when {
                        req.importedUri != null -> "✓ ${req.mediaKind.label}"
                        req.skipped -> "Skipped"
                        else -> "Needed"
                    }
                    FilterChip(
                        selected = idx == ui.activeAssetSlotIndex,
                        onClick = { onSelectAssetSlot(idx) },
                        label = { Text("${idx + 1}. ${req.role.label.substringBefore(" ")} ($status)") }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onAddSubjectLayer) { Text("+ Subject Layer") }
                OutlinedButton(onClick = { onMoveLayer(-1) }, enabled = ui.activeAssetSlotIndex > 0) { Text("◀ Back") }
                OutlinedButton(onClick = { onMoveLayer(1) }, enabled = ui.activeAssetSlotIndex < scene.assets.lastIndex) { Text("Front ▶") }
            }
            Text(
                "Layer order = stack order. First Main Subject is the hero; later subject layers land in front, one by one, with depth parallax.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            activeSlot?.let { slot ->
                Text(slot.role.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(slot.promptToUser, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val recKind = slot.recommendedMediaKind()
                val badgeBg = when (recKind) {
                    MediaKind.VIDEO_CLIP -> Color(0xFF3B2B0A)
                    MediaKind.GIF -> Color(0xFF0E3238)
                    MediaKind.IMAGE -> Color(0xFF2B1F3A)
                }
                val badgeFg = when (recKind) {
                    MediaKind.VIDEO_CLIP -> Color(0xFFFFD54F)
                    MediaKind.GIF -> Color(0xFF4DD0E1)
                    MediaKind.IMAGE -> Color(0xFFCE93D8)
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = slot.recommendedBadgeText(),
                        color = badgeFg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Text("Tip: ${slot.mediaHint} • Also accepts any Photo, GIF, or MP4 Clip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (slot.role != AssetRole.BACKGROUND) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vox Torn-Paper Sticker Border")
                        Switch(checked = slot.useStickerCutout, onCheckedChange = { onToggleCutout(ui.activeAssetSlotIndex, it) })
                    }
                    if (slot.useStickerCutout) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Strip Solid/White Background")
                            Switch(checked = slot.removeLightBackground, onCheckedChange = { onToggleBgRemoval(ui.activeAssetSlotIndex, it) })
                        }
                    }
                }

                if (slot.role != AssetRole.BACKGROUND) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-PNG + Torn Paper on Import / Fetch", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "Automatically converts imported & online-fetched images into transparent Torn Paper PNGs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = ui.autoConvertImportsToTornPng,
                            onCheckedChange = onToggleAutoConvertPng
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Torn Paper Effect on Video Clips & GIFs", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Rips video clips & animated GIFs into jagged paper frames with masking tape",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = ui.applyTornPaperToVideoGif,
                        onCheckedChange = onToggleTornPaperVideoGif
                    )
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    SmotionSlider(
                        label = "Archival Film Grain",
                        value = ui.mediaGrainIntensity,
                        range = 0f..1f,
                        default = 0.55f,
                        valueText = "${(ui.mediaGrainIntensity * 100).toInt()}%",
                        onChange = onUpdateMediaGrain
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPickMedia, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.PermMedia, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (slot.importedUri != null) "Replace Media" else slot.recommendedImportButtonText())
                    }
                    OutlinedButton(onClick = onSkipSlot) {
                        Icon(Icons.Default.SkipNext, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Skip")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSearchFreeMedia,
                        enabled = !ui.isSearchingFreeMedia,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (ui.isSearchingFreeMedia) "Searching Free Media..." else "Auto-Find Free Media")
                    }
                    OutlinedButton(onClick = onOpenVault) {
                        Text("Vault (${ui.vaultAssets.size})")
                    }
                }
                val slotCtx = LocalContext.current
                val defaultSlotHint = slot.promptToUser.ifBlank { scene.headline }
                OutlinedTextField(
                    value = ui.aiImagePromptDraft,
                    onValueChange = onAiImagePromptChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("Torn-Paper Image Prompt (Editable)") },
                    placeholder = {
                        Text(
                            text = defaultSlotHint.ifBlank { "Describe any scene or topic in torn-paper style..." },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = if (ui.aiImagePromptDraft.isNotEmpty()) {
                        {
                            IconButton(onClick = { onAiImagePromptChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear prompt")
                            }
                        }
                    } else null
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEnhanceAiPrompt,
                        enabled = !ui.isEnhancingAiPrompt && !ui.isGeneratingAiImage,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (ui.isEnhancingAiPrompt) "Enhancing..." else "🪄 Enhance (Local AI)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilterChip(
                        selected = ui.aiImageOfflineOnly,
                        onClick = { onToggleAiImageOfflineOnly(!ui.aiImageOfflineOnly) },
                        label = { Text(if (ui.aiImageOfflineOnly) "Offline Local AI" else "Hybrid Auto", maxLines = 1) }
                    )
                }
                Button(
                    onClick = onGenerateAiImage,
                    enabled = !ui.isGeneratingAiImage && !ui.isEnhancingAiPrompt,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (ui.isGeneratingAiImage) "Generating Torn-Paper Art..."
                        else if (ui.aiImageOfflineOnly) "✂️ Generate Offline Torn-Paper Collage (Local AI)"
                        else "✂️ Generate Torn-Paper Art (Hybrid Auto)"
                    )
                }
                OutlinedButton(
                    onClick = {
                        val subject = ui.aiImagePromptDraft.ifBlank { slot.promptToUser.ifBlank { scene.headline } }.trim()
                        val geminiPrompt = "Generate a vintage documentary paper-collage editorial illustration, warm archival parchment tones, crisp ink etching details, clean composition, no text, no watermark: $subject"
                        val cm = slotCtx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Smotion Gemini Prompt", geminiPrompt))
                        android.widget.Toast.makeText(slotCtx, "Prompt copied! Paste in Gemini chat & download image.", android.widget.Toast.LENGTH_LONG).show()
                        val launchIntent = slotCtx.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
                            ?: android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://gemini.google.com/app"))
                        launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { slotCtx.startActivity(launchIntent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("💬 Create Free in Gemini App (Copies Prompt)")
                }
                if (slot.importedUri != null && slot.role != AssetRole.BACKGROUND) {
                    OutlinedButton(
                        onClick = onOpenSlotInAutoPng,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Fine-Tune Cutout / Edges in Auto-PNG Studio")
                    }
                }
                if (scene.assets.size > 1) {
                    TextButton(onClick = { onRemoveSlot(ui.activeAssetSlotIndex) }) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Remove This Layer")
                    }
                }
            }
        }
    }

    } // end LAYERS tab

    if (ui.directorTab == DirectorStudioTab.INTRO) {
    // v11.4.1 Unified Master Cinematic Asset Intro (Khua Style)
    val hasAssetIntro = ui.scenes.any { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
    val harvestedCount = EditorialMontageIntroRenderer.harvestUniqueVideoAssets(ui.scenes, maxAssets = 10).size
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Cinematic Painted Intro (Khua Style)",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                if (harvestedCount > 0) {
                    "Built-in 120 BPM Latin-jazz intro song + beat-synced 9-shot montage using $harvestedCount real assets from this video (auto-mixed in preview & export)."
                } else {
                    "Built-in 120 BPM Latin-jazz intro song ready — import/fetch scene photos or clips and tap Add Intro to sync every beat to your real assets."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
            )
            // v13.3.3 Editable Intro Title directly inside the Intro tab
            val introSceneIdx = ui.scenes.indexOfFirst { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
            if (introSceneIdx >= 0) {
                val isViewingIntro = ui.activeSceneIndex == introSceneIdx
                if (isViewingIntro) {
                    OutlinedTextField(
                        value = scene.headline,
                        onValueChange = { newTitle ->
                            onManualEdit(newTitle, null, null, null, null, null, null, null, null)
                        },
                        label = { Text("Intro Title Text (Full Title)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 3
                    )
                    if (ui.projectTitle.isNotBlank() && scene.headline != ui.projectTitle) {
                        TextButton(
                            onClick = { onManualEdit(ui.projectTitle, null, null, null, null, null, null, null, null) }
                        ) {
                            Text("Reset to Project Title")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelectScene(introSceneIdx) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("✏️ Jump to Intro Scene to Edit Title")
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(15.0f, 30.0f, 45.0f).forEach { sec ->
                    FilterChip(
                        selected = kotlin.math.abs(ui.introDurationSec - sec) < 0.5f,
                        onClick = { onSelectIntroDuration(sec) },
                        label = { Text(if (kotlin.math.abs(sec - 30f) < 0.5f) "30s Song" else "${sec.toInt()}s") }
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = onGenerateOrSyncAssetIntro) {
                    Text(if (hasAssetIntro) "Sync Assets" else "Add Intro", maxLines = 1)
                }
                if (hasAssetIntro) {
                    OutlinedButton(onClick = onRemoveAssetIntro) {
                        Text("Remove", maxLines = 1)
                    }
                }
            }
            val introSongPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri -> if (uri != null) onPickIntroMusic(uri) }
            val introLogoPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri -> if (uri != null) onPickChannelLogo(uri) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { introSongPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (ui.customIntroMusicUri != null) "🎵 ${ui.customIntroMusicLabel?.take(12) ?: "Custom Song"}" else "🎵 Intro Song",
                        maxLines = 1
                    )
                }
                if (ui.customIntroMusicUri != null) {
                    OutlinedButton(onClick = onClearIntroMusic) {
                        Text("Default", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { introLogoPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (ui.hasChannelLogo) "✓ Channel Logo" else "🎨 Channel Logo", maxLines = 1)
                }
            }
            val nonIntroCount = ui.scenes.count { it.graphicOverlay != VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
            val currentPos = ui.scenes.indexOfFirst { it.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO }
                .takeIf { it >= 0 } ?: ui.introAfterSceneIndex.coerceIn(0, nonIntroCount)
            val posText = when (currentPos) {
                0 -> "Start (Before S1)"
                1 -> "After S1 (Video Hook)"
                else -> "After Scene $currentPos"
            }
            Text(
                "Intro Position: $posText",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = currentPos == 0,
                    onClick = { onMoveIntroPosition(0) },
                    label = { Text("Start") }
                )
                if (nonIntroCount >= 1) {
                    FilterChip(
                        selected = currentPos == 1,
                        onClick = { onMoveIntroPosition(1) },
                        label = { Text("After Hook (S1)") }
                    )
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = { onMoveIntroPosition((currentPos - 1).coerceAtLeast(0)) },
                    enabled = currentPos > 0
                ) { Text("◀") }
                OutlinedButton(
                    onClick = { onMoveIntroPosition((currentPos + 1).coerceAtMost(nonIntroCount)) },
                    enabled = currentPos < nonIntroCount
                ) { Text("▶") }
            }
        }
    }

    } // end INTRO tab

    if (ui.directorTab == DirectorStudioTab.BG_TEXT) {
    // v13.2.0 Dedicated Background Text & Watermark Editor Tab
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Background Text & Watermark", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(
                "Edit the giant editorial text drawn behind your cutouts in Scene ${scene.id}, hide it, or apply to every scene.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = scene.style.watermarkText,
                onValueChange = { onUpdateSceneStyle(false) { st -> st.copy(watermarkText = it) } },
                label = { Text("Background Text (blank = auto, NONE = hide)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onUpdateSceneStyle(false) { st -> st.copy(watermarkText = "") } },
                    modifier = Modifier.weight(1f)
                ) { Text("Auto", maxLines = 1) }
                OutlinedButton(
                    onClick = { onUpdateSceneStyle(false) { st -> st.copy(watermarkText = "NONE") } },
                    modifier = Modifier.weight(1f)
                ) { Text("Hide", maxLines = 1) }
                Button(
                    onClick = {
                        val cur = scene.style.watermarkText
                        onUpdateSceneStyle(true) { st -> st.copy(watermarkText = cur) }
                    },
                    modifier = Modifier.weight(1.3f)
                ) { Text("Apply All", maxLines = 1) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Background Atmosphere & Dust", style = MaterialTheme.typography.labelMedium)
                Switch(
                    checked = scene.style.showAtmosphere,
                    onCheckedChange = { v -> onUpdateSceneStyle(false) { st -> st.copy(showAtmosphere = v) } }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Channel Stamp", style = MaterialTheme.typography.labelMedium)
                Switch(checked = ui.showChannelWatermark, onCheckedChange = onToggleChannelWatermark)
            }
            if (ui.showChannelWatermark) {
                OutlinedTextField(
                    value = ui.channelWatermark,
                    onValueChange = onEditChannelWatermark,
                    label = { Text("Channel Stamp Text (All Scenes)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }
    }
    } // end BG_TEXT tab

    if (ui.directorTab == DirectorStudioTab.EDITOR) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Scene ${scene.id} Full Manual Editor", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = onUndoEdit, enabled = ui.canUndo) { Text("↶ Undo") }
                        OutlinedButton(onClick = onRedoEdit, enabled = ui.canRedo) { Text("↷ Redo") }
                    }
                }
                var editorTab by remember { mutableStateOf(0) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tabs = listOf(
                        "✏️ Text & Captions",
                        "🏷️ Custom Text (${scene.customTextOverlays.size})",
                        "🖊️ Draw FX (${scene.customAnnotations.size})",
                        "🎨 Template & Motion",
                        "📐 Layout & Keyframes",
                        "🧩 Extras",
                        "⏱ Timing"
                    )
                    items(tabs.size) { i ->
                        FilterChip(
                            selected = editorTab == i,
                            onClick = { editorTab = i },
                            label = { Text(tabs[i]) }
                        )
                    }
                }
                HorizontalDivider()

                if (editorTab == 0) {
                    val fontCtx = LocalContext.current
                    val bundledFonts = remember { CustomFontManager.listBundledFonts(fontCtx) }
                    if (bundledFonts.isNotEmpty()) {
                        Text("Studio Documentary Font (Bundled Offline)", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            bundledFonts.forEach { bf ->
                                FilterChip(
                                    selected = ui.customFontName == bf.displayName,
                                    onClick = { onSelectBundledFont(bf.fileName, bf.displayName) },
                                    label = { Text(bf.displayName) }
                                )
                            }
                        }
                    }
                    // v12.1.0 Pro Cutout & Motion FX Pack (Pure Cutout, 3D Drop Shadow, Stop-Motion FPS, Highlighter, Scribble, DoF, Dashed Line, Ransom Note, Halftone)
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "✂️ Pro Cutout & Motion FX (v12.1)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pure Cutout Mode (No Arch/Gate/Map)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                                    Text("Floats your cutout directly on clean textured paper with 3D shadow", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = scene.style.pureCutoutMode,
                                    onCheckedChange = { onUpdateSceneStyle(false) { st -> st.copy(pureCutoutMode = it) } }
                                )
                            }
                            SmotionSlider(
                                label = "3D Cutout Drop Shadow",
                                value = scene.style.shadow3dDepth,
                                range = 0.0f..1.5f,
                                default = 0.75f,
                                valueText = "${(scene.style.shadow3dDepth * 100).toInt()}%",
                                onChange = { onUpdateSceneStyle(true) { st -> st.copy(shadow3dDepth = it) } }
                            )
                            Text("Stop-Motion Frame Rate (Posterize Time)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val fpsOpts = listOf(0 to "Smooth", 8 to "8 FPS", 10 to "10 FPS", 12 to "12 FPS")
                                items(fpsOpts) { (fpsVal, fpsLbl) ->
                                    FilterChip(
                                        selected = scene.style.stopMotionFps == fpsVal,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(stopMotionFps = fpsVal) } },
                                        label = { Text(fpsLbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text("Documentary & Collage FX Toggles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = scene.style.highlightSweep,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(highlightSweep = !st.highlightSweep) } },
                                        label = { Text("🖍️ Highlight Sweep", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.scribbleCallout,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(scribbleCallout = !st.scribbleCallout) } },
                                        label = { Text("✏️ Scribble Callout", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.rackFocusDof,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(rackFocusDof = !st.rackFocusDof) } },
                                        label = { Text("🎥 Rack Focus DoF", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.dashedConnector,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(dashedConnector = !st.dashedConnector) } },
                                        label = { Text("┄ Dashed Line", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.ransomNoteHeadline,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(ransomNoteHeadline = !st.ransomNoteHeadline) } },
                                        label = { Text("📰 Ransom Headline", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.halftoneFilmFinish,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(halftoneFilmFinish = !st.halftoneFilmFinish) } },
                                        label = { Text("🎞️ Halftone + Dust", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text("Viral & 2026 Motion FX (v12.3)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = scene.style.textBehindSubject,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(textBehindSubject = !st.textBehindSubject) } },
                                        label = { Text("🔤 Text Behind Subject", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.magnifyingGlassLoupe,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(magnifyingGlassLoupe = !st.magnifyingGlassLoupe) } },
                                        label = { Text("🔍 Magnifying Loupe", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.liquidGlassBento,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(liquidGlassBento = !st.liquidGlassBento) } },
                                        label = { Text("🧊 Liquid Glass Bento", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.rgbChromaticSplit,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(rgbChromaticSplit = !st.rgbChromaticSplit) } },
                                        label = { Text("🌈 RGB Split", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.duochromeWash,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(duochromeWash = !st.duochromeWash) } },
                                        label = { Text("🎨 Duochrome", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.echoFanOut,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(echoFanOut = !st.echoFanOut) } },
                                        label = { Text("👥 Echo Fan-Out", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.maskedWipeHeadline,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(maskedWipeHeadline = !st.maskedWipeHeadline) } },
                                        label = { Text("✨ Masked Wipe Title", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.voiceWaveformOverlay,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(voiceWaveformOverlay = !st.voiceWaveformOverlay) } },
                                        label = { Text("🎙️ Paper Waveform", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text("Pure Paper Craft & Comma/UI FX (v12.5)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = scene.style.isometricPaperStack,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(isometricPaperStack = !st.isometricPaperStack) } },
                                        label = { Text("📚 Iso Paper Stack", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.hoverFloorShadow,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(hoverFloorShadow = !st.hoverFloorShadow) } },
                                        label = { Text("🕳️ Hover Shadow", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.quietMacroPause,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(quietMacroPause = !st.quietMacroPause) } },
                                        label = { Text("☕ Macro Pause", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.paperUiCursorCard,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(paperUiCursorCard = !st.paperUiCursorCard) } },
                                        label = { Text("🖱️ Paper UI Cursor", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.paperShadowboxTunnel,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(paperShadowboxTunnel = !st.paperShadowboxTunnel) } },
                                        label = { Text("🖼️ Shadowbox Tunnel", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.stopMotionPaperCycle,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(stopMotionPaperCycle = !st.stopMotionPaperCycle) } },
                                        label = { Text("📄 Paper Grain Cycle", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text("Paper Book, Stamp & Detective FX (v12.7)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = scene.style.waxSealStamp,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(waxSealStamp = !st.waxSealStamp) } },
                                        label = { Text("🔴 Wax Seal Stamp", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.newspaperClippingPull,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(newspaperClippingPull = !st.newspaperClippingPull) } },
                                        label = { Text("🗞️ News Clipping", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.redactedTapeReveal,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(redactedTapeReveal = !st.redactedTapeReveal) } },
                                        label = { Text("⬛ Redacted Peel", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.polaroidPinboardString,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(polaroidPinboardString = !st.polaroidPinboardString) } },
                                        label = { Text("📌 Pinboard String", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.paperPlaneFlight,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(paperPlaneFlight = !st.paperPlaneFlight) } },
                                        label = { Text("✈️ Paper Plane", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.cinematicAeMode,
                                        onClick = { onUpdateSceneStyle(false) { st ->
                                            val next = !st.cinematicAeMode
                                            st.copy(
                                                cinematicAeMode = next,
                                                aeForegroundBokeh = next,
                                                aeGlowingEditorialType = next,
                                                aeSubjectColorMatch = next,
                                                rackFocusDof = if (next) true else st.rackFocusDof,
                                                stopMotionFps = if (next) 0 else st.stopMotionFps
                                            )
                                        } },
                                        label = { Text("✨ AE Cinematic Mode", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.aeForegroundBokeh,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(aeForegroundBokeh = !st.aeForegroundBokeh) } },
                                        label = { Text("🌸 AE Bokeh Depth", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.aeGlowingEditorialType,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(aeGlowingEditorialType = !st.aeGlowingEditorialType) } },
                                        label = { Text("✍️ AE Glowing Behind-Text", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = scene.style.aeSubjectColorMatch,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(aeSubjectColorMatch = !st.aeSubjectColorMatch) } },
                                        label = { Text("🎨 AE Color Match", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text("2.5D Layered Paper Diorama Scenery", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val dioramaOpts = listOf(
                                    "NONE" to "Blank Paper",
                                    "MOUNTAINS_FOREST" to "🏔️ Mountains",
                                    "CITY_SKYLINE" to "🏙️ Skyline",
                                    "OCEAN_WAVES" to "🌊 Ocean",
                                    "CLOUDS_SUNBURST" to "☁️ Sunburst"
                                )
                                items(dioramaOpts) { (key, lbl) ->
                                    FilterChip(
                                        selected = scene.style.paperDioramaPreset == key,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(paperDioramaPreset = key) } },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text("Cutout Ambient Props", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val propOpts = listOf(
                                    "NONE" to "None",
                                    "STEAM_WISPS" to "☕ Steam",
                                    "SPARKLES" to "✨ Sparkles",
                                    "MOTION_LINES" to "⚡ Lines"
                                )
                                items(propOpts) { (key, lbl) ->
                                    FilterChip(
                                        selected = scene.style.cutoutAmbientProp == key,
                                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(cutoutAmbientProp = key) } },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            SmotionSlider(
                                label = "Auto-Synced Foley SFX Volume",
                                value = scene.style.foleySfxGain,
                                range = 0.0f..1.5f,
                                default = 1.0f,
                                valueText = "${(scene.style.foleySfxGain * 100).toInt()}%",
                                onChange = { onUpdateSceneStyle(true) { st -> st.copy(foleySfxGain = it) } }
                            )
                            var newLookName by remember { mutableStateOf("") }
                            Text("🎨 My Saved Channel Looks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newLookName,
                                    onValueChange = { newLookName = it },
                                    placeholder = { Text("Look name (e.g. Coffee Collage)", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                ElevatedAssistChip(
                                    onClick = {
                                        onSaveCustomStylePreset(newLookName)
                                        newLookName = ""
                                    },
                                    label = { Text("+ Save Look", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            if (ui.customStylePresets.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ui.customStylePresets) { preset ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            ElevatedAssistChip(
                                                onClick = { onApplyCustomStylePreset(preset.id) },
                                                label = { Text("🎨 ${preset.name}", style = MaterialTheme.typography.labelSmall) }
                                            )
                                            TextButton(
                                                onClick = { onDeleteCustomStylePreset(preset.id) },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("×", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Headline
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Headline", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = scene.style.showHeadline,
                            onCheckedChange = { onUpdateSceneStyle(false) { st -> st.copy(showHeadline = it) } }
                        )
                    }
                    OutlinedTextField(
                        value = scene.headline,
                        onValueChange = { onManualEdit(it, null, null, null, null, null, null, null, null) },
                        label = { Text("Headline Text (Top Banner)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (scene.style.showHeadline) {
                        SmotionSlider(
                            label = "Headline Size",
                            value = scene.style.headlineScale,
                            range = 0.6f..1.5f,
                            default = 1.0f,
                            valueText = "${String.format("%.2f", scene.style.headlineScale)}×",
                            onChange = { onUpdateSceneStyle(true) { st -> st.copy(headlineScale = it) } }
                        )
                        SmotionSlider(
                            label = "Headline Up / Down",
                            value = scene.style.headlineOffsetY,
                            range = -0.25f..0.25f,
                            default = 0f,
                            valueText = "${(scene.style.headlineOffsetY * 100).toInt()}%",
                            onChange = { onUpdateSceneStyle(true) { st -> st.copy(headlineOffsetY = it) } }
                        )
                    }

                    HorizontalDivider()

                    // 2. Spoken Line / Captions
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Word-Synced Captions", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = scene.style.showCaptions,
                            onCheckedChange = { onUpdateSceneStyle(false) { st -> st.copy(showCaptions = it) } }
                        )
                    }
                    OutlinedTextField(
                        value = scene.line,
                        onValueChange = { onManualEdit(null, it, null, null, null, null, null, null, null) },
                        label = { Text("Caption / Narration Text") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    if (scene.style.showCaptions) {
                        Text("Caption Style", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CaptionStylePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = ui.captionStyle == preset,
                                    onClick = { onSelectCaptionStyle(preset) },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        SmotionSlider(
                            label = "Caption Size",
                            value = scene.style.captionScale,
                            range = 0.6f..1.5f,
                            default = 1.0f,
                            valueText = "${String.format("%.2f", scene.style.captionScale)}×",
                            onChange = { onUpdateSceneStyle(true) { st -> st.copy(captionScale = it) } }
                        )
                        SmotionSlider(
                            label = "Caption Up / Down",
                            value = scene.style.captionOffsetY,
                            range = -0.35f..0.25f,
                            default = 0f,
                            valueText = "${(scene.style.captionOffsetY * 100).toInt()}%",
                            onChange = { onUpdateSceneStyle(true) { st -> st.copy(captionOffsetY = it) } }
                        )
                        if (scene.words.isNotEmpty()) {
                            val emphSet = scene.style.emphasizedWords
                                .split(",")
                                .map { it.trim().lowercase().replace(Regex("[^a-z0-9]"), "") }
                                .filter { it.isNotEmpty() }
                                .toSet()
                            Text("Tap Words to Emphasize (Crimson Pop + Synced SFX)", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                scene.words.take(24).forEach { wt ->
                                    val clean = wt.word.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
                                    FilterChip(
                                        selected = clean.isNotEmpty() && clean in emphSet,
                                        onClick = { onToggleEmphasizedWord(wt.word) },
                                        label = { Text(wt.word) }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // 3. All Other On-Screen Text Fields (Callout, Watermark, Citation, Chapter, Channel Stamp)
                    OutlinedTextField(
                        value = scene.graphicCalloutText,
                        onValueChange = { onManualEdit(null, null, null, null, it, null, null, null, null) },
                        label = { Text("Overlay Callout / Stat / Theory Labels (use | to separate)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = scene.style.watermarkText,
                        onValueChange = { onUpdateSceneStyle(false) { st -> st.copy(watermarkText = it) } },
                        label = { Text("Giant Background Watermark Word (blank = auto, NONE = hide)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = scene.sourceCitation,
                        onValueChange = onEditCitation,
                        label = { Text("Source Citation Lower-Third (e.g. Source: Roanoke Archive)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = scene.chapterTitle,
                        onValueChange = { onUpdateDocExtras(it, scene.chartDataSpec) },
                        label = { Text("Chapter / Corner HUD Label") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Channel Stamp", style = MaterialTheme.typography.labelMedium)
                        Switch(checked = ui.showChannelWatermark, onCheckedChange = onToggleChannelWatermark)
                    }
                    if (ui.showChannelWatermark) {
                        OutlinedTextField(
                            value = ui.channelWatermark,
                            onValueChange = onEditChannelWatermark,
                            label = { Text("Channel Stamp Text (All Scenes)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }

                if (editorTab == 1) {
                    Text(
                        "Add custom editable text boxes anywhere on this scene (dates, arrows, notes, stamps, callouts).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = onAddTextOverlay, modifier = Modifier.fillMaxWidth()) {
                        Text("+ Add Custom Text Label to Scene ${scene.id}")
                    }
                    scene.customTextOverlays.forEachIndexed { idx, ov ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Text Layer #${idx + 1}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { onRemoveTextOverlay(ov.id) }) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                OutlinedTextField(
                                    value = ov.text,
                                    onValueChange = { txt -> onUpdateTextOverlay(ov.id, false) { it.copy(text = txt) } },
                                    label = { Text("Label Text (multi-line supported)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Style", style = MaterialTheme.typography.labelSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        "TORN_PAPER" to "Torn Paper",
                                        "NEWSPRINT_TAG" to "Newsprint",
                                        "YELLOW_HIGHLIGHT" to "Highlight",
                                        "TYPEWRITER_STAMP" to "Red Stamp",
                                        "CLEAN_OUTLINE" to "Outline"
                                    ).forEach { (k, lbl) ->
                                        FilterChip(
                                            selected = ov.style == k,
                                            onClick = { onUpdateTextOverlay(ov.id, false) { it.copy(style = k) } },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                                Text("Text Color", style = MaterialTheme.typography.labelSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        0xFF14110D.toInt() to "Ink",
                                        0xFFFAF6EE.toInt() to "Cream",
                                        0xFFC62828.toInt() to "Crimson",
                                        0xFFF9A825.toInt() to "Gold",
                                        0xFF1B5E20.toInt() to "Forest"
                                    ).forEach { (hex, lbl) ->
                                        FilterChip(
                                            selected = ov.colorHex == hex,
                                            onClick = { onUpdateTextOverlay(ov.id, false) { it.copy(colorHex = hex) } },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                                SmotionSlider(
                                    label = "Position Left / Right",
                                    value = ov.x,
                                    range = 0.08f..0.92f,
                                    default = 0.5f,
                                    valueText = "${(ov.x * 100).toInt()}%",
                                    onChange = { v -> onUpdateTextOverlay(ov.id, true) { it.copy(x = v) } }
                                )
                                SmotionSlider(
                                    label = "Position Up / Down",
                                    value = ov.y,
                                    range = 0.08f..0.92f,
                                    default = 0.30f,
                                    valueText = "${(ov.y * 100).toInt()}%",
                                    onChange = { v -> onUpdateTextOverlay(ov.id, true) { it.copy(y = v) } }
                                )
                                SmotionSlider(
                                    label = "Text Size",
                                    value = ov.scale,
                                    range = 0.5f..2.2f,
                                    default = 1.0f,
                                    valueText = "${String.format("%.2f", ov.scale)}×",
                                    onChange = { v -> onUpdateTextOverlay(ov.id, true) { it.copy(scale = v) } }
                                )
                                SmotionSlider(
                                    label = "Rotation",
                                    value = ov.rotationDeg,
                                    range = -30f..30f,
                                    default = 0f,
                                    valueText = "${ov.rotationDeg.toInt()}°",
                                    onChange = { v -> onUpdateTextOverlay(ov.id, true) { it.copy(rotationDeg = v) } }
                                )
                            }
                        }
                    }
                }

                if (editorTab == 2) {
                    Text(
                        "Add animated hand-drawn red arrows, marker circles, underlines & yellow highlighter sweeps (drawn live on screen + synced foley).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { onAddAnnotation("ARROW") }) { Text("+ Red Arrow") }
                        Button(onClick = { onAddAnnotation("CIRCLE") }) { Text("+ Circle") }
                        OutlinedButton(onClick = { onAddAnnotation("UNDERLINE") }) { Text("+ Underline") }
                        OutlinedButton(onClick = { onAddAnnotation("HIGHLIGHT_SWEEP") }) { Text("+ Highlighter") }
                    }
                    scene.customAnnotations.forEachIndexed { idx, ann ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Draw #${idx + 1} (${ann.kind})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { onRemoveAnnotation(ann.id) }) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        0xFFD32F2F.toInt() to "Crimson",
                                        0xFFF9C72A.toInt() to "Highlighter",
                                        0xFFFAF6EE.toInt() to "Chalk White",
                                        0xFF14110D.toInt() to "Ink Black",
                                        0xFF00B8D4.toInt() to "Cyan"
                                    ).forEach { (hex, lbl) ->
                                        FilterChip(
                                            selected = ann.colorHex == hex,
                                            onClick = { onUpdateAnnotation(ann.id, false) { it.copy(colorHex = hex) } },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                                SmotionSlider(
                                    label = "Start X",
                                    value = ann.startX,
                                    range = 0.05f..0.95f,
                                    default = 0.30f,
                                    valueText = "${(ann.startX * 100).toInt()}%",
                                    onChange = { v -> onUpdateAnnotation(ann.id, true) { it.copy(startX = v) } }
                                )
                                SmotionSlider(
                                    label = "Start Y",
                                    value = ann.startY,
                                    range = 0.05f..0.95f,
                                    default = 0.38f,
                                    valueText = "${(ann.startY * 100).toInt()}%",
                                    onChange = { v -> onUpdateAnnotation(ann.id, true) { it.copy(startY = v) } }
                                )
                                SmotionSlider(
                                    label = "End X",
                                    value = ann.endX,
                                    range = 0.05f..0.95f,
                                    default = 0.60f,
                                    valueText = "${(ann.endX * 100).toInt()}%",
                                    onChange = { v -> onUpdateAnnotation(ann.id, true) { it.copy(endX = v) } }
                                )
                                SmotionSlider(
                                    label = "End Y",
                                    value = ann.endY,
                                    range = 0.05f..0.95f,
                                    default = 0.54f,
                                    valueText = "${(ann.endY * 100).toInt()}%",
                                    onChange = { v -> onUpdateAnnotation(ann.id, true) { it.copy(endY = v) } }
                                )
                                SmotionSlider(
                                    label = "Stroke Thickness",
                                    value = ann.strokeScale,
                                    range = 0.5f..2.2f,
                                    default = 1.0f,
                                    valueText = "${String.format("%.2f", ann.strokeScale)}×",
                                    onChange = { v -> onUpdateAnnotation(ann.id, true) { it.copy(strokeScale = v) } }
                                )
                            }
                        }
                    }
                }

                if (editorTab == 3) {
                    Text("Scene Frame Template (8 Non-Rectangular Styles)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "AUTO" to "Auto",
                            "ARCHED_FILM_GATE" to "Arched Gate",
                            "CIRCULAR_LENS_SPOTLIGHT" to "Spyglass Lens",
                            "TORN_SCRAPBOOK_COLLAGE" to "Torn Scrapbook",
                            "DIAGONAL_BROADSHEET" to "Broadsheet",
                            "DETECTIVE_PINBOARD_WEB" to "Pinboard Web",
                            "OCTAGON_ARCHIVE_BADGE" to "Octagon Badge",
                            "FILMSTRIP_CONTACT_SHEET" to "35mm Filmstrip",
                            "FOLDED_MAP_FOLIO" to "Map Folio",
                            "MAP_ROUTE_JOURNEY" to "Map Route",
                            "HISTORICAL_TIMELINE" to "Timeline",
                            "SPLIT_SCREEN_COMPARE" to "Split-Screen",
                            "TRIPTYCH_THREE_PANELS" to "3-Panel Triptych",
                            "ANIMATED_DATA_CHART" to "Data Chart",
                            "CINEMA_INTRO_TITLE" to "Cinema Intro",
                            "YOUTUBE_OUTRO_ENDSCREEN" to "YT Outro"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = scene.style.visualTemplate == key,
                                onClick = { onUpdateSceneStyle(false) { st -> st.copy(visualTemplate = key) } },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (scene.style.visualTemplate == "MAP_ROUTE_JOURNEY") {
                        OutlinedTextField(
                            value = scene.style.mapRouteSpec,
                            onValueChange = { onUpdateSceneStyle(false) { st -> st.copy(mapRouteSpec = it) } },
                            label = { Text("Map Route (e.g. England -> Roanoke Island)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    if (scene.style.visualTemplate == "HISTORICAL_TIMELINE") {
                        OutlinedTextField(
                            value = scene.style.timelineSpec,
                            onValueChange = { onUpdateSceneStyle(false) { st -> st.copy(timelineSpec = it) } },
                            label = { Text("Timeline Milestones (e.g. 1587: Founded | 1590: Empty | Today: Mystery)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (scene.style.visualTemplate == "ANIMATED_DATA_CHART") {
                        OutlinedTextField(
                            value = scene.style.dataChartSpec,
                            onValueChange = { onUpdateSceneStyle(false) { st -> st.copy(dataChartSpec = it) } },
                            label = { Text("Animated Chart Data (e.g. 1587: 117 | 1588: 117 | 1590: 0)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text("Offline Overlay Pack (Paper / Ink / 35mm Film)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "AUTO" to "Auto Pack",
                            "CLEAN_ALPHA" to "Clean",
                            "PAPER_GRAIN_VIGNETTE" to "Aged Parchment",
                            "INK_BLEED_BORDER" to "Ink Deckle",
                            "FILM_35MM_DUST" to "35mm Cinema",
                            "HALFTONE_PRESS" to "Halftone Press",
                            "ARCHIVAL_GRID_BLUEPRINT" to "Blueprint Grid"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = scene.style.offlineOverlayPack == key,
                                onClick = { onUpdateSceneStyle(false) { st -> st.copy(offlineOverlayPack = key) } },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("Offline Documentary Vector Emblem", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "AUTO" to "Auto Emblem",
                            "NONE" to "None",
                            "COMPASS" to "Compass",
                            "MAGNIFIER" to "Magnifier",
                            "WAX_SEAL" to "Wax Seal",
                            "SHIP" to "Ship",
                            "SCROLL" to "Scroll",
                            "PYRAMID" to "Pyramid",
                            "CROWN" to "Crown",
                            "HOURGLASS" to "Hourglass",
                            "FINGERPRINT" to "Fingerprint",
                            "REDACTED" to "Classified",
                            "SWORDS" to "Conflict",
                            "GLOBE" to "Globe",
                            "ATOM" to "Atom",
                            "DNA" to "DNA",
                            "PLANET" to "Planet",
                            "LIGHTNING" to "Lightning",
                            "BRAIN" to "Mind",
                            "SCALES" to "Scales",
                            "FILM_REEL" to "Film Reel",
                            "QUESTION_SEAL" to "Mystery ?"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = scene.style.offlineSymbolId == key,
                                onClick = { onUpdateSceneStyle(false) { st -> st.copy(offlineSymbolId = key) } },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedButton(onClick = onApplyStyleToAll, modifier = Modifier.fillMaxWidth()) {
                        Text("📋 Apply This Scene's Look & Text Style to All Scenes")
                    }
                    Text("Quick Episode Structure Cards", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onInsertIntro) { Text("🎬 + Intro") }
                        OutlinedButton(onClick = onInsertChapter) { Text("📑 + Chapter") }
                        OutlinedButton(onClick = onAppendOutro) { Text("📺 + YT Outro") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Background Atmosphere (Watermark & Dust)", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = scene.style.showAtmosphere,
                            onCheckedChange = { onUpdateSceneStyle(false) { st -> st.copy(showAtmosphere = it) } }
                        )
                    }
                    if (ui.collageKitEnabled) {
                        Text("Paper Collage Backdrop Look", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("AUTO" to "Auto", "DIORAMA" to "Diorama", "NEWSPRINT_POSTER" to "Red Poster", "TITLE_CARD" to "Title Card", "RIBBON" to "Ribbon").forEach { (key, label) ->
                                FilterChip(
                                    selected = scene.style.collageLook == key,
                                    onClick = { onSetSceneLook(key) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    Text("Motion Technique", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MotionPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = scene.animation == preset,
                                onClick = { onManualEdit(null, null, preset, null, null, null, null, null, null) },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Text("Camera Motion", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CameraMotionPreset.entries.forEach { cam ->
                            FilterChip(
                                selected = scene.cameraMotion == cam,
                                onClick = { onSelectCameraMotion(cam) },
                                label = { Text(cam.label) }
                            )
                        }
                    }
                    Text("Scene Transition", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SceneTransitionType.entries.forEach { tr ->
                            FilterChip(
                                selected = scene.transitionType == tr,
                                onClick = { onSelectSceneTransition(tr) },
                                label = { Text(tr.label) }
                            )
                        }
                    }
                    Text("Vox Graphic Overlay", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoxGraphicOverlay.entries.forEach { g ->
                            FilterChip(
                                selected = scene.graphicOverlay == g,
                                onClick = { onManualEdit(null, null, null, g, null, null, null, null, null) },
                                label = { Text(g.label) }
                            )
                        }
                    }
                }

                if (editorTab == 4) {
                    SmotionSlider(
                        label = "Background Dim",
                        value = scene.style.backgroundDim,
                        range = 0f..0.75f,
                        default = 0.25f,
                        valueText = "${(scene.style.backgroundDim * 100).toInt()}%",
                        onChange = { onManualEdit(null, null, null, null, null, it, null, null, null) }
                    )
                    SmotionSlider(
                        label = "Main Subject Size",
                        value = scene.style.subjectScale,
                        range = 0.5f..1.6f,
                        default = 1f,
                        valueText = "${String.format("%.2f", scene.style.subjectScale)}× · ${changeVsNormal(scene.style.subjectScale, "bigger", "smaller")}",
                        onChange = { onManualEdit(null, null, null, null, null, null, it, null, null) }
                    )
                    SmotionSlider(
                        label = "Subject Left / Right",
                        value = scene.style.subjectOffsetX,
                        range = -0.5f..0.5f,
                        default = 0f,
                        valueText = when {
                            scene.style.subjectOffsetX > 0.005f -> "${(scene.style.subjectOffsetX * 100).toInt()}% right"
                            scene.style.subjectOffsetX < -0.005f -> "${(-scene.style.subjectOffsetX * 100).toInt()}% left"
                            else -> "centered"
                        },
                        onChange = { onUpdateSceneStyle(true) { st -> st.copy(subjectOffsetX = it) } }
                    )
                    SmotionSlider(
                        label = "Subject Up / Down",
                        value = scene.style.subjectOffsetY,
                        range = -0.5f..0.5f,
                        default = 0f,
                        valueText = when {
                            scene.style.subjectOffsetY > 0.005f -> "${(scene.style.subjectOffsetY * 100).toInt()}% down"
                            scene.style.subjectOffsetY < -0.005f -> "${(-scene.style.subjectOffsetY * 100).toInt()}% up"
                            else -> "centered"
                        },
                        onChange = { onManualEdit(null, null, null, null, null, null, null, it, null) }
                    )
                    SmotionSlider(
                        label = "Subject Rotation / Tilt",
                        value = scene.style.subjectRotationDeg,
                        range = -30f..30f,
                        default = 0f,
                        valueText = "${scene.style.subjectRotationDeg.toInt()}°",
                        onChange = { onUpdateSceneStyle(true) { st -> st.copy(subjectRotationDeg = it) } }
                    )
                    SmotionSlider(
                        label = "Supporting Prop Size",
                        value = scene.style.propScale,
                        range = 0.20f..0.55f,
                        default = 0.42f,
                        valueText = "${String.format("%.2f", scene.style.propScale)}×",
                        onChange = { onUpdateSceneStyle(true) { st -> st.copy(propScale = it) } }
                    )
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("2-Point Keyframe Motion (Smooth Pan/Zoom)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = scene.style.useKeyframes,
                            onCheckedChange = { onUpdateSceneStyle(false) { st -> st.copy(useKeyframes = it) } }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onSetKeyframeStart, modifier = Modifier.weight(1f)) {
                            Text("Set Start Pose")
                        }
                        OutlinedButton(onClick = onSetKeyframeEnd, modifier = Modifier.weight(1f)) {
                            Text("Set End Pose")
                        }
                    }
                    if (scene.style.useKeyframes) {
                        Text(
                            "Start: ${String.format("%.2f", scene.style.kfStartScale)}× (${(scene.style.kfStartX * 100).toInt()}%, ${(scene.style.kfStartY * 100).toInt()}%) → End: ${String.format("%.2f", scene.style.kfEndScale)}× (${(scene.style.kfEndX * 100).toInt()}%, ${(scene.style.kfEndY * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(onClick = onResetSceneLayout, modifier = Modifier.fillMaxWidth()) {
                        Text("Reset All Layout & Text Positions")
                    }
                }

                if (editorTab == 5) {
                    Text("Live Blackboard / Whiteboard Writer", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoardSurface.entries.forEach { surf ->
                            FilterChip(
                                selected = scene.boardSurface == surf,
                                onClick = { onEditBoardAndDiagram(surf, null, null, null, null) },
                                label = { Text(surf.label) }
                            )
                        }
                    }
                    if (scene.boardSurface != BoardSurface.NONE) {
                        OutlinedTextField(
                            value = scene.boardLines.joinToString("\n"),
                            onValueChange = { onEditBoardAndDiagram(null, it, null, null, null) },
                            label = { Text("Lines Written Live on Board (1 per line)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                    Text("Animated Science Diagram", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScienceDiagramType.entries.forEach { diag ->
                            FilterChip(
                                selected = scene.scienceDiagram == diag,
                                onClick = { onEditBoardAndDiagram(null, null, diag, null, null) },
                                label = { Text(diag.label) }
                            )
                        }
                    }
                    Text("Particles Preset", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SceneParticlePreset.entries.forEach { pr ->
                            FilterChip(
                                selected = scene.particlePreset == pr,
                                onClick = { onSetParticlePreset(pr) },
                                label = { Text(pr.label) }
                            )
                        }
                    }
                    Text("VFX Overlay Preset", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SceneVfxPreset.entries.forEach { vfx ->
                            FilterChip(
                                selected = scene.vfxPreset == vfx,
                                onClick = { onSetVfxPreset(vfx) },
                                label = { Text(vfx.label) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Impact Shake on Scene Cut", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = scene.enableImpactShake, onCheckedChange = onToggleImpactShake)
                    }
                    Text("3-Act Documentary Bumper (WHAT / IF / WHY)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StoryAct.entries.forEach { act ->
                            FilterChip(
                                selected = scene.storyAct == act,
                                onClick = { onEditBoardAndDiagram(null, null, null, act, act != StoryAct.NONE) },
                                label = { Text(act.label) }
                            )
                        }
                    }
                    if (scene.storyAct != StoryAct.NONE) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Show 1s Full-Screen Act Bumper", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = scene.showActBumper, onCheckedChange = { onEditBoardAndDiagram(null, null, null, null, it) })
                        }
                    }
                    Text("Scene SFX Cue", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SceneSfxCue.entries.forEach { cue ->
                            FilterChip(
                                selected = scene.sfxCue == cue,
                                onClick = { onEditSfx(cue) },
                                label = { Text(cue.label) }
                            )
                        }
                    }
                }

                if (editorTab == 6) {
                    val sceneDurMs = (scene.endMs - scene.startMs).coerceAtLeast(1000L)
                    Text(
                        "Scene Timing: ${String.format("%.1f", scene.startMs / 1000f)}s → ${String.format("%.1f", scene.endMs / 1000f)}s (${String.format("%.1f", sceneDurMs / 1000f)}s)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    SmotionSlider(
                        label = "Scene Duration",
                        value = (sceneDurMs / 1000f).coerceIn(1f, 20f),
                        range = 1f..20f,
                        default = 4f,
                        valueText = "${String.format("%.1f", sceneDurMs / 1000f)}s",
                        onChange = { sec -> onSetExactDuration((sec * 1000f).toLong()) }
                    )
                    if (scene.customTextOverlays.isNotEmpty() || scene.customAnnotations.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Multi-Layer Reveal Timing (Sync to Exact Spoken Word)", style = MaterialTheme.typography.labelMedium)
                        val maxDelaySec = (sceneDurMs / 1000f).coerceAtLeast(1f)
                        scene.customTextOverlays.forEachIndexed { idx, ov ->
                            SmotionSlider(
                                label = "🏷️ Text #${idx + 1}: ${ov.text.take(14)}",
                                value = (ov.appearDelayMs / 1000f).coerceIn(0f, maxDelaySec),
                                range = 0f..maxDelaySec,
                                default = 0f,
                                valueText = "+${String.format("%.2f", ov.appearDelayMs / 1000f)}s",
                                onChange = { sec -> onUpdateTextOverlay(ov.id, true) { it.copy(appearDelayMs = (sec * 1000f).toLong()) } }
                            )
                        }
                        scene.customAnnotations.forEachIndexed { idx, ann ->
                            SmotionSlider(
                                label = "🖊️ Draw #${idx + 1} (${ann.kind})",
                                value = (ann.delayMs / 1000f).coerceIn(0f, maxDelaySec),
                                range = 0f..maxDelaySec,
                                default = 0.22f,
                                valueText = "+${String.format("%.2f", ann.delayMs / 1000f)}s",
                                onChange = { sec -> onUpdateAnnotation(ann.id, true) { it.copy(delayMs = (sec * 1000f).toLong()) } }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onTrimTiming(-500L, 0L) }, modifier = Modifier.weight(1f)) {
                            Text("Start -0.5s")
                        }
                        OutlinedButton(onClick = { onTrimTiming(500L, 0L) }, modifier = Modifier.weight(1f)) {
                            Text("Start +0.5s")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onTrimTiming(0L, -500L) }, modifier = Modifier.weight(1f)) {
                            Text("End -0.5s")
                        }
                        OutlinedButton(onClick = { onTrimTiming(0L, 500L) }, modifier = Modifier.weight(1f)) {
                            Text("End +0.5s")
                        }
                    }
                }
            }
        }
    } // end EDITOR tab

    if (ui.directorTab == DirectorStudioTab.AI_FIX) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("Ask AI to Fix Only Scene ${scene.id}", fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
                value = fixFeedback,
                onValueChange = { fixFeedback = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("e.g. Add a rolling stat counter, make background darker, ask for a laptop...") }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = saveAsLesson, onCheckedChange = { saveAsLesson = it })
                Text("Save to AI Memory so it learns for future scenes", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(
                onClick = {
                    onAiFixScene(fixFeedback, saveAsLesson)
                    fixFeedback = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = fixFeedback.isNotBlank() && !ui.isFixingScene
            ) {
                if (ui.isFixingScene) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp).width(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Fixing Scene ${scene.id}...")
                } else {
                    Text("Fix Scene ${scene.id} with Local AI")
                }
            }
        }
    }

    } // end AI_FIX tab

    if (ui.directorTab == DirectorStudioTab.TIMELINE) {
    // v9.2 Timeline Tools: Move Up / Move Down / Split / Duplicate
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Timeline Scene Controls (v9.2)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onMoveSceneUp,
                    enabled = ui.activeSceneIndex > 0,
                    modifier = Modifier.weight(1f)
                ) { Text("↑ Up", maxLines = 1) }
                OutlinedButton(
                    onClick = onMoveSceneDown,
                    enabled = ui.activeSceneIndex < ui.scenes.size - 1,
                    modifier = Modifier.weight(1f)
                ) { Text("↓ Down", maxLines = 1) }
                OutlinedButton(
                    onClick = onSplitScene,
                    modifier = Modifier.weight(1f)
                ) { Text("Split", maxLines = 1) }
                OutlinedButton(
                    onClick = onDuplicateScene,
                    modifier = Modifier.weight(1f)
                ) { Text("Dup", maxLines = 1) }
            }
        }
    }

    } // end TIMELINE tab

    if (ui.directorTab == DirectorStudioTab.VFX) {
    // v9.2 AI Auto-VFX & Procedural Particle Director Card
    val autoResolved = AutoVfxDirector.resolveForScene(
        scene = scene,
        sceneIndex = ui.activeSceneIndex,
        autoEnabled = ui.autoVfxDirectorEnabled
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Auto-VFX & Particle Director (v9.2)", fontWeight = FontWeight.Bold)
                    Text(
                        autoResolved.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(
                    checked = ui.autoVfxDirectorEnabled,
                    onCheckedChange = onToggleAutoVfxDirector
                )
            }

            Text("Particles (Active: ${autoResolved.particle.label})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SceneParticlePreset.entries) { preset ->
                    FilterChip(
                        selected = scene.particlePreset == preset,
                        onClick = { onSetParticlePreset(preset) },
                        label = { Text(preset.label, maxLines = 1) }
                    )
                }
            }

            Text("Visual FX / Transition (Active: ${autoResolved.vfx.label})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SceneVfxPreset.entries) { preset ->
                    FilterChip(
                        selected = scene.vfxPreset == preset,
                        onClick = { onSetVfxPreset(preset) },
                        label = { Text(preset.label, maxLines = 1) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Impact Camera Shake on Beat Hit", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = scene.enableImpactShake || autoResolved.impactShake,
                    onCheckedChange = onToggleImpactShake
                )
            }
        }
    }

    } // end VFX tab

    if (ui.directorTab == DirectorStudioTab.POLISH) {
    // v9.6 Cinema Polish, Captions, Transitions, Camera Motion, Pacing & Batch Auto-Fill
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cinema Polish, Style Presets & Torn-Paper Studio", fontWeight = FontWeight.Bold)
            Text("1-Tap Episode Style Presets", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EpisodeStylePreset.entries) { preset ->
                    ElevatedAssistChip(
                        onClick = { onApplyStylePreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }
            Text("Global Color Grade (6 Cinema LUTs)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CinemaColorGrade.entries) { grade ->
                    FilterChip(
                        selected = ui.colorGrade == grade,
                        onClick = { onSelectColorGrade(grade) },
                        label = { Text(grade.label) }
                    )
                }
            }
            Text("Viral Caption Style & Vertical Position", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CaptionStylePreset.entries) { cap ->
                    FilterChip(
                        selected = ui.captionStyle == cap,
                        onClick = { onSelectCaptionStyle(cap) },
                        label = { Text(cap.label) }
                    )
                }
            }
            SmotionSlider(
                label = "Caption Position",
                value = ui.captionVerticalPos,
                range = 0f..1f,
                default = 0f,
                valueText = if (ui.captionVerticalPos < 0.005f) "auto (bottom)" else "${(ui.captionVerticalPos * 100).toInt()}% from top",
                onChange = onCaptionVerticalPosChange
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Scene ${scene.id} Cut Transition", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = onPreviewTransition,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("▶ Live Preview (1.5s)", style = MaterialTheme.typography.labelSmall)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SceneTransitionType.entries) { tr ->
                    FilterChip(
                        selected = scene.transitionType == tr,
                        onClick = { onSelectSceneTransition(tr) },
                        label = { Text(tr.label) }
                    )
                }
            }
            Text("Scene ${scene.id} Camera Motion", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CameraMotionPreset.entries) { cam ->
                    FilterChip(
                        selected = scene.cameraMotion == cam,
                        onClick = { onSelectCameraMotion(cam) },
                        label = { Text(cam.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("2.35:1 Anamorphic Cinema Letterbox Bars", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Switch(checked = ui.letterbox235, onCheckedChange = onToggleLetterbox235)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Board Paper-Tear Reveal (v9.7)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Paper rips apart jaggedly to reveal the chalkboard/whiteboard below.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(checked = ui.enableBoardPaperTear, onCheckedChange = onToggleBoardPaperTear)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Smart Non-Repetitive Paper Foley SFX (v9.7)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Auto-places paper tear, sticker pop, slide, tape & fold sounds only at best moments.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(checked = ui.smartPaperFoleyEnabled, onCheckedChange = onToggleSmartPaperFoley)
            }
            Text("Global Pacing Speed (${String.format("%.2fx", ui.pacingMultiplier)})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onApplyPacingMultiplier(0.85f) }, modifier = Modifier.weight(1f)) {
                    Text("0.85× Shorts", maxLines = 1)
                }
                OutlinedButton(onClick = { onApplyPacingMultiplier(1.0f) }, modifier = Modifier.weight(1f)) {
                    Text("1.0× Std", maxLines = 1)
                }
                OutlinedButton(onClick = { onApplyPacingMultiplier(1.15f) }, modifier = Modifier.weight(1f)) {
                    Text("1.15× Doc", maxLines = 1)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Prefer Free Cloudflare AI Art in Auto-Pilot", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Generates cohesive domain-styled illustrations for every main scene instead of stock photos.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(checked = ui.preferAiArtInAutoPilot, onCheckedChange = onTogglePreferAiArtInAutoPilot)
            }
            Button(
                onClick = onBatchAutoFillEmptyScenes,
                enabled = !ui.isBatchAutoFilling,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ui.isBatchAutoFilling) "Auto-Filling Empty Scenes..." else "1-Tap Batch Auto-Fill All Empty Scenes")
            }
            OutlinedButton(
                onClick = onBatchGenerateAiArt,
                enabled = !ui.isBatchAutoFilling && !ui.isGeneratingAiImage,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ui.isGeneratingAiImage) "Generating Cohesive AI Art..." else "✨ 1-Tap AI Illustrate All Empty Scenes (Free Cloudflare)")
            }
            ui.generalToolStatus?.let { status ->
                Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    } // end POLISH tab

    if (ui.directorTab == DirectorStudioTab.SCIENCE_DOCS) {
    // v9.3 Research Paper, Science Data, PDF Paper Importer, Scientist Dossier & Chapter Studio
    var paperQuery by remember { mutableStateOf("") }
    var wbCountry by remember { mutableStateOf("IND") }
    var bioQuery by remember { mutableStateOf("") }
    var chapterDraft by remember(scene.id) { mutableStateOf(scene.chapterTitle) }
    var chartDraft by remember(scene.id) { mutableStateOf(scene.chartDataSpec) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Research Papers, Science Data & Documentary Lab (v9.3)", fontWeight = FontWeight.Bold)

            ui.scienceToolStatus?.let { status ->
                Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            // 1. Live Research Paper Search (OpenAlex / arXiv / PubMed)
            Text("1. Free Research Paper Finder (No Key)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ResearchPaperAndScienceClient.PaperRepo.entries) { repo ->
                    FilterChip(
                        selected = ui.selectedPaperRepo == repo,
                        onClick = { onSelectPaperRepo(repo) },
                        label = { Text(repo.label, maxLines = 1) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = paperQuery,
                    onValueChange = { paperQuery = it },
                    placeholder = { Text("black hole entropy, CRISPR, sleep...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onSearchPapers(paperQuery) },
                    enabled = !ui.isSearchingPapers
                ) { Text(if (ui.isSearchingPapers) "..." else "Find") }
            }
            if (ui.researchPapers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ui.researchPapers.take(4).forEach { paper ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(paper.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${paper.authors} • ${paper.year} • ${paper.journal} (${paper.citationCount} cites)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { onApplyPaperToScene(paper) }, modifier = Modifier.weight(1f)) {
                                        Text("Highlight in Scene", maxLines = 1)
                                    }
                                    OutlinedButton(onClick = { onBuildScriptFromPaper(paper) }, modifier = Modifier.weight(1f)) {
                                        Text("Paper → 3-Act Script", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Real PDF Research Paper Importer (On-Device PdfRenderer)
            Text("2. Import PDF Research Paper Page (Offline)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onPickPdfPaper, modifier = Modifier.weight(1f)) {
                    Text("Pick .PDF Research Paper")
                }
                if (ui.pdfTotalPages > 1) {
                    OutlinedButton(
                        onClick = { onImportPdfPage((ui.pdfSelectedPage - 1).coerceAtLeast(0)) },
                        enabled = ui.pdfSelectedPage > 0
                    ) { Text("Prev") }
                    Text("P.${ui.pdfSelectedPage + 1}/${ui.pdfTotalPages}", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(
                        onClick = { onImportPdfPage((ui.pdfSelectedPage + 1).coerceAtMost(ui.pdfTotalPages - 1)) },
                        enabled = ui.pdfSelectedPage < ui.pdfTotalPages - 1
                    ) { Text("Next") }
                }
            }

            // 3. World Bank Live Data-to-Chart
            Text("3. Live World Bank Data → Animated Chart", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = wbCountry,
                onValueChange = { wbCountry = it.uppercase().take(3) },
                label = { Text("Country ISO (IND, USA, CHN, WLD...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ResearchPaperAndScienceClient.WORLD_BANK_PRESETS) { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onFetchWorldBank(wbCountry, preset) },
                        label = { Text(preset.label, maxLines = 1) }
                    )
                }
            }

            // 4. Scientist / Historical Figure Bio Dossier (Wikipedia REST)
            Text("4. 1-Tap Scientist / Subject Bio Dossier", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = bioQuery,
                    onValueChange = { bioQuery = it },
                    placeholder = { Text("Nikola Tesla, Marie Curie, Ramanujan...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onFetchScientistDossier(bioQuery) },
                    enabled = !ui.isFetchingScienceData
                ) { Text("Load Bio") }
            }

            // 5. Documentary Chapter Title & Custom Chart Data
            Text("5. Chapter Title Card & Custom Chart Rows", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = chapterDraft,
                onValueChange = { chapterDraft = it },
                label = { Text("Chapter Title Card (e.g. THE ANOMALY — optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = chartDraft,
                onValueChange = { chartDraft = it },
                label = { Text("Chart Data Rows (Label: Value per line)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = { onUpdateDocExtras(chapterDraft, chartDraft) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Chapter Card & Chart Data to Scene ${scene.id}")
            }
        }
    }

    } // end SCIENCE_DOCS tab

    if (ui.directorTab == DirectorStudioTab.MYTHOLOGY) {
    // v9.4 Mythology, Ancient Lore & CC0 Museum Art Studio
    var mythArtQuery by remember { mutableStateOf("") }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Mythology, Ancient Lore & CC0 Museum Studio (v9.4)", fontWeight = FontWeight.Bold)
            ui.mythToolStatus?.let { st ->
                Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            Text("Pantheon Lore Pack", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MythologyArchiveAndLoreLibrary.Pantheon.entries) { p ->
                    FilterChip(
                        selected = ui.selectedPantheon == p,
                        onClick = { comicMythVm.selectPantheon(p) },
                        label = { Text(p.label, maxLines = 1) }
                    )
                }
            }

            Text("1-Tap Mythology Visualizers (Auto-Fills Lore + Myth SFX)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            val mythOverlays = listOf(
                VoxGraphicOverlay.MYTH_FAMILY_TREE,
                VoxGraphicOverlay.DEITY_LORE_CODEX,
                VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL,
                VoxGraphicOverlay.MYTH_REALMS_MAP,
                VoxGraphicOverlay.MYTH_ARTIFACT_COMPARE,
                VoxGraphicOverlay.ANCIENT_ODYSSEY_MAP,
                VoxGraphicOverlay.MYTH_CONSTELLATION_SKY,
                VoxGraphicOverlay.ANCIENT_SCRIPT_MORPH,
                VoxGraphicOverlay.PARALLEL_MYTH_COMPARE
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(mythOverlays) { ov ->
                    FilterChip(
                        selected = scene.graphicOverlay == ov,
                        onClick = { comicMythVm.applyMythOverlayPresetToActiveScene(ov) },
                        label = { Text(ov.label, maxLines = 1) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = mythArtQuery,
                    onValueChange = { mythArtQuery = it },
                    placeholder = { Text("Zeus, Hades, Medusa, Shiva, Anubis...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { comicMythVm.searchMuseumMythArtForActiveScene(mythArtQuery) },
                    enabled = !ui.isSearchingFreeMedia
                ) { Text("CC0 Art") }
            }

            OutlinedButton(onClick = { comicMythVm.loadMythVsScienceScriptTemplate() }, modifier = Modifier.fillMaxWidth()) {
                Text("Load ${ui.selectedPantheon.label} Myth vs. Science 3-Act Script")
            }
        }
    }

    } // end MYTHOLOGY tab

    if (ui.directorTab == DirectorStudioTab.COMICS) {
    // v9.5 Comic Book Page Generator, Superhero & Manga Studio
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Comic Book, Superhero & Manga Studio (v9.5)", fontWeight = FontWeight.Bold)
            ui.comicToolStatus?.let { st ->
                Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            Button(
                onClick = { comicMythVm.generateFullComicPageForActiveScene() },
                enabled = !ui.isGeneratingComicPage,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ui.isGeneratingComicPage) "Generating 4-Panel Comic Page..." else "Generate Full 4-Panel Comic Page (HD PNG)")
            }

            // v14.7.0 1-Tap Channel Profile Presets
            Text("1-Tap Channel Presets", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(com.sarim.smotion.model.ChannelProfilePreset.entries) { cp ->
                    ElevatedAssistChip(
                        onClick = { comicMythVm.applyChannelProfilePreset(cp) },
                        label = { Text(cp.label, maxLines = 1) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Guided-View Panel Camera & 3D Pop-Out", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text("Auto-detects comic panels and pops each panel synced to your voiceover.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(
                    checked = scene.guidedComicPanelPan,
                    onCheckedChange = { comicMythVm.toggleGuidedComicPanelPan(it) }
                )
            }

            // v14.7.0 Interactive Panel Guides, Manga R->L, Per-Panel Auto-SFX & Custom Panel Order
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = scene.style.showComicPanelGuides,
                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(showComicPanelGuides = !st.showComicPanelGuides) } },
                        label = { Text("Show Panel Boxes (1-2-3)", maxLines = 1) }
                    )
                }
                item {
                    FilterChip(
                        selected = scene.style.comicMangaRightToLeft,
                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(comicMangaRightToLeft = !st.comicMangaRightToLeft) } },
                        label = { Text("Manga (R → L)", maxLines = 1) }
                    )
                }
                item {
                    FilterChip(
                        selected = scene.style.comicPanelSwitchSfx,
                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(comicPanelSwitchSfx = !st.comicPanelSwitchSfx) } },
                        label = { Text("Per-Panel Auto-SFX", maxLines = 1) }
                    )
                }
            }

            var panelOrderDraft by remember(scene.id, scene.style.comicPanelOrderCsv) { mutableStateOf(scene.style.comicPanelOrderCsv) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = panelOrderDraft,
                    onValueChange = { v ->
                        panelOrderDraft = v
                        onUpdateSceneStyle(false) { st -> st.copy(comicPanelOrderCsv = v) }
                    },
                    label = { Text("Custom Panel Order (e.g. 1,2,3 or 3,1,2)", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val rev = "3,2,1"
                        panelOrderDraft = rev
                        onUpdateSceneStyle(false) { st -> st.copy(comicPanelOrderCsv = rev) }
                    }
                ) { Text("Rev") }
                OutlinedButton(
                    onClick = {
                        panelOrderDraft = ""
                        onUpdateSceneStyle(false) { st -> st.copy(comicPanelOrderCsv = "") }
                    }
                ) { Text("Auto") }
            }

            // v14.7.0 Editable Comic Speech Bubble Text & Narrator Box
            Text("Comic Speech Bubble Editor", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            var bubbleTextDraft by remember(scene.id, scene.style.comicBubbleText) { mutableStateOf(scene.style.comicBubbleText) }
            var narratorDraft by remember(scene.id, scene.style.comicBubbleNarratorLabel) { mutableStateOf(scene.style.comicBubbleNarratorLabel) }
            OutlinedTextField(
                value = bubbleTextDraft,
                onValueChange = { v ->
                    bubbleTextDraft = v
                    onUpdateSceneStyle(false) { st -> st.copy(comicBubbleText = v) }
                },
                label = { Text("Speech Bubble Text (use | for Panel 1 | Panel 2 | Panel 3)", style = MaterialTheme.typography.labelSmall) },
                placeholder = { Text("e.g. WHERE IS HE? | RIGHT BEHIND YOU. | NOT TODAY!") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            OutlinedTextField(
                value = narratorDraft,
                onValueChange = { v ->
                    narratorDraft = v
                    onUpdateSceneStyle(false) { st -> st.copy(comicBubbleNarratorLabel = v) }
                },
                label = { Text("Yellow Narrator Box (e.g. MEANWHILE... or NONE)", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("LEFT" to "Tail Left", "RIGHT" to "Tail Right", "NONE" to "No Tail")) { (key, lbl) ->
                    FilterChip(
                        selected = scene.style.comicBubbleTailSide.equals(key, ignoreCase = true),
                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(comicBubbleTailSide = key) } },
                        label = { Text(lbl, maxLines = 1) }
                    )
                }
                item {
                    FilterChip(
                        selected = scene.style.comicAutoQuoteBubble,
                        onClick = { onUpdateSceneStyle(false) { st -> st.copy(comicAutoQuoteBubble = !st.comicAutoQuoteBubble) } },
                        label = { Text("Auto Quotes", maxLines = 1) }
                    )
                }
                item {
                    ElevatedAssistChip(
                        onClick = {
                            onUpdateSceneStyle(false) { st -> st.copy(comicBubbleOffsetX = 0f, comicBubbleOffsetY = 0f, comicBubbleScale = 1f) }
                        },
                        label = { Text("Reset Pos", maxLines = 1) }
                    )
                }
                item {
                    ElevatedAssistChip(
                        onClick = {
                            bubbleTextDraft = ""
                            onUpdateSceneStyle(false) { st -> st.copy(comicBubbleText = "", comicAutoQuoteBubble = false) }
                        },
                        label = { Text("Clear Bubble", maxLines = 1) }
                    )
                }
            }

            // v14.7.0 Shorts Retention Engine (Seamless Loop & 1.5s Climax Teaser Hook)
            Text("Shorts Retention Engine", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = scene.style.shortsSeamlessLoop,
                        onClick = { onUpdateSceneStyle(true) { st -> st.copy(shortsSeamlessLoop = !st.shortsSeamlessLoop) } },
                        label = { Text("Seamless Shorts Loop", maxLines = 1) }
                    )
                }
                item {
                    FilterChip(
                        selected = scene.style.shortsClimaxTeaserHook,
                        onClick = { onUpdateSceneStyle(true) { st -> st.copy(shortsClimaxTeaserHook = !st.shortsClimaxTeaserHook) } },
                        label = { Text("1.5s Climax Teaser Hook", maxLines = 1) }
                    )
                }
            }

            Text("1-Tap Comic & Manga Visualizers (Auto-Adds Comic SFX)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            val comicOverlays = listOf(
                VoxGraphicOverlay.COMIC_SPEECH_BUBBLE,
                VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA,
                VoxGraphicOverlay.SUPERHERO_POWER_GRID,
                VoxGraphicOverlay.COMIC_ISSUE_COVER_CARD,
                VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP,
                VoxGraphicOverlay.COMIC_VS_MOVIE_CARD,
                VoxGraphicOverlay.HERO_ALIGNMENT_CARD,
                VoxGraphicOverlay.COMIC_ARC_TIMELINE,
                VoxGraphicOverlay.COMIC_PAGE_LAYOUT_PREVIEW,
                VoxGraphicOverlay.COMIC_GUIDED_PANEL_PAN
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(comicOverlays) { ov ->
                    FilterChip(
                        selected = scene.graphicOverlay == ov,
                        onClick = { comicMythVm.applyComicOverlayToActiveScene(ov) },
                        label = { Text(ov.label, maxLines = 1) }
                    )
                }
            }

            Text("What-If? & Comic Breakdown 3-Act Script Starters", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ComicAndMangaOverlaysRenderer.ComicScriptTemplate.entries) { tmpl ->
                    FilterChip(
                        selected = false,
                        onClick = { comicMythVm.loadComicScriptTemplate(tmpl) },
                        label = { Text(tmpl.label, maxLines = 1) }
                    )
                }
            }
        }
    }

    } // end COMICS tab

    Button(onClick = onApproveNext, modifier = Modifier.fillMaxWidth().height(54.dp)) {
        Icon(Icons.Default.CheckCircle, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            if (ui.activeSceneIndex + 1 < ui.scenes.size) "Approve Scene ${scene.id} & Next Scene →"
            else "Approve Final Scene & Export Video →",
            fontWeight = FontWeight.Bold
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onBackSetup) { Text("← Script Setup") }
        TextButton(onClick = onGoExport) { Text("Jump to Render →") }
    }
        }
    }
}

/**
 * Human-in-the-loop ONLY where online auto-fill failed: lists each scene/slot that still has no
 * background or main-subject visual, with 1-tap Gallery / custom-keyword Search / Skip-to-paper-prop.
 */
@Composable
private fun MissingAssetsRequestCard(
    ui: SmotionUiState,
    onFocusSlot: (Int, Int) -> Unit,
    onPickMedia: () -> Unit,
    onSearchWithQuery: (String) -> Unit,
    onSkipSlot: () -> Unit,
    onRetryAutoFill: () -> Unit,
    onSkipAll: () -> Unit
) {
    val missing = remember(ui.scenes) {
        ui.scenes.flatMapIndexed { sIdx, sc ->
            sc.assets.mapIndexedNotNull { aIdx, a ->
                if (!a.isResolved && a.role != AssetRole.PROP_OVERLAY) Triple(sIdx, aIdx, a) else null
            }
        }
    }
    if (missing.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) missing else missing.take(4)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${missing.size} visual(s) not found online — your pick needed",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                "Everything else was auto-filled. Supply only these, or skip them to built-in paper props.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            shown.forEach { (sIdx, aIdx, slot) ->
                val sceneId = ui.scenes.getOrNull(sIdx)?.id ?: (sIdx + 1)
                var query by remember(slot.assetId) { mutableStateOf(slot.promptToUser.take(48)) }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Scene $sceneId • ${slot.role.label}", fontWeight = FontWeight.SemiBold)
                        Text("Needs: ${slot.promptToUser}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            label = { Text("Search keyword") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = { onFocusSlot(sIdx, aIdx); onPickMedia() }, modifier = Modifier.weight(1f)) {
                                Text("Gallery")
                            }
                            OutlinedButton(
                                onClick = { onFocusSlot(sIdx, aIdx); onSearchWithQuery(query) },
                                enabled = !ui.isSearchingFreeMedia && query.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (ui.isSearchingFreeMedia) "Searching..." else "Search")
                            }
                            TextButton(onClick = { onFocusSlot(sIdx, aIdx); onSkipSlot() }) {
                                Text("Skip")
                            }
                        }
                    }
                }
            }
            if (missing.size > 4) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Show fewer" else "Show all ${missing.size}")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRetryAutoFill, enabled = !ui.isBatchAutoFilling, modifier = Modifier.weight(1f)) {
                    Text(if (ui.isBatchAutoFilling) "Retrying..." else "Retry Online Auto-Fill")
                }
                TextButton(onClick = onSkipAll) {
                    Text("Skip All → Paper Props")
                }
            }
        }
    }
}

@Composable
private fun FinalExportStage(
    ui: SmotionUiState,
    onJumpToScene: (Int) -> Unit,
    onBackToDirector: () -> Unit,
    onGeneratePackaging: () -> Unit,
    onRender: () -> Unit,
    onReframeShorts: () -> Unit,
    onExportChaptersSrt: () -> Unit,
    onExportSrtOnly: () -> Unit,
    onResyncCaptions: () -> Unit,
    onSearchFreeSfx: (String) -> Unit,
    onDownloadFreeSfx: (FreeSfxArchiveFetcher.SfxCandidate) -> Unit,
    onRunRetentionAudit: () -> Unit,
    onToggleEndScreenOutro: (Boolean) -> Unit,
    onGenerateBibliography: () -> Unit,
    onSelectExportProfile: (ExportQualityProfile) -> Unit,
    onAudioMixChange: (Float, Float, Float) -> Unit,
    onSaveBrandKit: () -> Unit,
    onExportProjectBackup: () -> Unit,
    onImportProjectBackup: () -> Unit,
    onPickCustomIntro: () -> Unit,
    onClearCustomIntro: () -> Unit,
    onPickCustomOutro: () -> Unit,
    onClearCustomOutro: () -> Unit,
    onExportShortsClip: (Int, Int) -> Unit,
    onOpenPostRenderStudio: () -> Unit,
    onPickExistingVideoForStudio: () -> Unit,
    onToggleRenderCleanForPostCaptions: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var sfxQuery by remember { mutableStateOf("thunder") }

    // v9.6 Export Quality Profiles, Audio Mix Sliders, Brand Kit & Project Backup
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Export Quality, Audio Mix & Brand Kit (v9.6)", fontWeight = FontWeight.Bold)
            Text("Export Quality Profile", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ExportQualityProfile.entries) { prof ->
                    FilterChip(
                        selected = ui.exportProfile == prof,
                        onClick = { onSelectExportProfile(prof) },
                        label = { Text(prof.label) }
                    )
                }
            }
            Text(
                text = BrandKitAndBackupStore.estimateExportStats(ui.scenes, ui.exportProfile),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text("Independent Audio Mix Sliders", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            SmotionSlider(
                label = "Voiceover Volume",
                value = ui.voiceGain,
                range = 0f..2f,
                default = 1f,
                valueText = "${(ui.voiceGain * 100).toInt()}% · ${changeVsNormal(ui.voiceGain, "louder", "quieter")}",
                onChange = { onAudioMixChange(it, ui.bgmGain, ui.sfxGain) }
            )
            SmotionSlider(
                label = "BGM Volume",
                value = ui.bgmGain,
                range = 0f..2f,
                default = 1f,
                valueText = "${(ui.bgmGain * 100).toInt()}% · ${changeVsNormal(ui.bgmGain, "louder", "quieter")}",
                onChange = { onAudioMixChange(ui.voiceGain, it, ui.sfxGain) }
            )
            SmotionSlider(
                label = "SFX Volume",
                value = ui.sfxGain,
                range = 0f..2f,
                default = 1f,
                valueText = "${(ui.sfxGain * 100).toInt()}% · ${changeVsNormal(ui.sfxGain, "louder", "quieter")}",
                onChange = { onAudioMixChange(ui.voiceGain, ui.bgmGain, it) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onSaveBrandKit, modifier = Modifier.weight(1f)) {
                    Text("🔒 Save Preset", maxLines = 1)
                }
                OutlinedButton(onClick = onExportProjectBackup, modifier = Modifier.weight(1f)) {
                    Text("Backup JSON", maxLines = 1)
                }
                OutlinedButton(onClick = onImportProjectBackup, modifier = Modifier.weight(1f)) {
                    Text("Restore JSON", maxLines = 1)
                }
            }
            Text(
                "Screen stays awake automatically during MP4 export so Android won't kill your render.",
                style = MaterialTheme.typography.labelSmall
            )
            ui.generalToolStatus?.let { status ->
                Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    // v10.45 CUSTOM INTRO & OUTRO VIDEO CLIP STITCHER
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🎬 Custom Intro & Outro Stitcher (MP4)", fontWeight = FontWeight.Bold)
            Text(
                "Attach your channel Intro or Outro MP4 (up to 15s each). Smotion auto-matches resolution, fps & audio and stitches them seamlessly on export.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onPickCustomIntro, modifier = Modifier.weight(1f)) {
                    Text(
                        if (ui.customIntroVideoName != null) "Intro: ${ui.customIntroVideoName.take(18)}" else "+ Attach Intro MP4",
                        maxLines = 1
                    )
                }
                if (ui.customIntroVideoUri != null) {
                    TextButton(onClick = onClearCustomIntro) { Text("Clear") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onPickCustomOutro, modifier = Modifier.weight(1f)) {
                    Text(
                        if (ui.customOutroVideoName != null) "Outro: ${ui.customOutroVideoName.take(18)}" else "+ Attach Outro MP4",
                        maxLines = 1
                    )
                }
                if (ui.customOutroVideoUri != null) {
                    TextButton(onClick = onClearCustomOutro) { Text("Clear") }
                }
            }
        }
    }

    // v10.45 1-TAP YOUTUBE SHORTS CLIPPER (9:16 HIGHLIGHT EXPORT)
    if (ui.scenes.isNotEmpty()) {
        val maxIdx = (ui.scenes.size - 1).coerceAtLeast(0)
        var shortStartIdx by remember(ui.scenes.size) { mutableStateOf(0) }
        var shortEndIdx by remember(ui.scenes.size) { mutableStateOf(minOf(2, maxIdx)) }
        val safeStart = shortStartIdx.coerceIn(0, maxIdx)
        val safeEnd = shortEndIdx.coerceIn(safeStart, maxIdx)
        val clipDurSec = ((ui.scenes[safeEnd].endMs - ui.scenes[safeStart].startMs).coerceAtLeast(500L)) / 1000.0

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("📱 1-Tap YouTube Shorts Clipper (9:16)", fontWeight = FontWeight.Bold)
                Text(
                    "Export a vertical 9:16 highlight Short from any scene range with synced voiceover — your main 16:9 documentary stays untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Start: Scene ${safeStart + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { shortStartIdx = (safeStart - 1).coerceAtLeast(0) },
                                enabled = safeStart > 0
                            ) { Text("−") }
                            OutlinedButton(
                                onClick = {
                                    val next = (safeStart + 1).coerceAtMost(maxIdx)
                                    shortStartIdx = next
                                    if (shortEndIdx < next) shortEndIdx = next
                                },
                                enabled = safeStart < maxIdx
                            ) { Text("+") }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("End: Scene ${safeEnd + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { shortEndIdx = (safeEnd - 1).coerceAtLeast(safeStart) },
                                enabled = safeEnd > safeStart
                            ) { Text("−") }
                            OutlinedButton(
                                onClick = { shortEndIdx = (safeEnd + 1).coerceAtMost(maxIdx) },
                                enabled = safeEnd < maxIdx
                            ) { Text("+") }
                        }
                    }
                }
                val durHint = if (clipDurSec <= 59.0) "Ideal for YouTube Shorts (<60s)" else "Over 60s — trim 1 scene for Shorts"
                Text(
                    "Selected: Scenes ${safeStart + 1}–${safeEnd + 1} • ${String.format("%.1f", clipDurSec)}s ($durHint)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (clipDurSec <= 59.0) MaterialTheme.colorScheme.primary else Color(0xFFD84315),
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = { onExportShortsClip(safeStart, safeEnd) },
                    enabled = !ui.isRendering,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (ui.isRendering) "Rendering..." else "Export 9:16 Short to Movies/Smotion")
                }
            }
        }
    }

    // v9.2 Retention Pacing Audit ("What, If and Why?" Check) & End-Screen Outro
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Retention Pacing Audit & End-Screen Outro (v9.2)", fontWeight = FontWeight.Bold)
            Button(onClick = onRunRetentionAudit, modifier = Modifier.fillMaxWidth()) {
                Text("Run Retention + Fact-Check Citation Audit (0–100%)")
            }
            OutlinedButton(onClick = onGenerateBibliography, modifier = Modifier.fillMaxWidth()) {
                Text("Generate YouTube Sources & Research Bibliography")
            }
            ui.bibliographyText?.let { bib ->
                OutlinedTextField(
                    value = bib,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Sources & Research Papers (Copy-Paste to YouTube)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            ui.retentionAuditReport?.let { report ->
                Text(
                    "Retention Score: ${report.score}%",
                    fontWeight = FontWeight.Black,
                    color = if (report.score >= 80) Color(0xFF2E7D32) else Color(0xFFD84315)
                )
                report.findings.forEach { finding ->
                    Text("• $finding", style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("YouTube End-Screen Outro Card (Last 8s)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Adds paper-collage Watch Next boxes & circular channel subscribe ring aligned to YouTube Studio.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Switch(
                    checked = ui.enableEndScreenOutro,
                    onCheckedChange = onToggleEndScreenOutro
                )
            }
        }
    }

    // v9.0 YouTube Studio, Captions & Free CC0 SFX Power Tools
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("YouTube Studio & Audio Power Tools (v9.0)", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onReframeShorts, modifier = Modifier.weight(1f)) {
                    Text("9:16 Shorts Reframe", maxLines = 1)
                }
                OutlinedButton(onClick = onResyncCaptions, modifier = Modifier.weight(1f)) {
                    Text("Snap Captions", maxLines = 1)
                }
            }
            val uploadPackClipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            var chaptersCopied by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onExportSrtOnly,
                    enabled = ui.scenes.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("📄 Export .SRT", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val chapters = ui.lastChaptersOnlyText
                            ?: YouTubeExportHelper.buildYouTubeChaptersOnly(ui.scenes)
                        uploadPackClipboard.setText(androidx.compose.ui.text.AnnotatedString(chapters))
                        chaptersCopied = true
                    },
                    enabled = ui.scenes.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (chaptersCopied) "✓ Copied!" else "📑 Copy Chapters", maxLines = 1)
                }
            }
            Button(onClick = onExportChaptersSrt, modifier = Modifier.fillMaxWidth()) {
                Text("Export Full YouTube Pack + .SRT Subtitles")
            }
            ui.lastSrtExportPath?.let { path ->
                Text("Saved SRT: $path", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            ui.lastChaptersText?.let { ch ->
                OutlinedTextField(
                    value = ch,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("YouTube Upload Pack (Title, Chapters, Pinned Comment, Tags)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8
                )
                OutlinedButton(
                    onClick = { uploadPackClipboard.setText(androidx.compose.ui.text.AnnotatedString(ch)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📋 1-Tap Copy Full YouTube Upload Pack")
                }
            }
            Text("Free CC0 Sound Effects (Internet Archive)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = sfxQuery,
                    onValueChange = { sfxQuery = it },
                    placeholder = { Text("thunder, crowd, radio, sword...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onSearchFreeSfx(sfxQuery) },
                    enabled = !ui.isSearchingSfx
                ) {
                    Text(if (ui.isSearchingSfx) "..." else "Find SFX")
                }
            }
            if (ui.freeSfxCandidates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ui.freeSfxCandidates.take(4).forEach { cand ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cand.title,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onDownloadFreeSfx(cand) }) {
                                Text("Save & Load")
                            }
                        }
                    }
                }
            }
        }
    }

    ui.scenes.forEachIndexed { idx, scene ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Scene ${scene.id}: ${scene.headline}", fontWeight = FontWeight.Bold)
                    Text(scene.line, style = MaterialTheme.typography.bodySmall)
                    val importedCount = scene.assets.count { it.importedUri != null }
                    val gLabel = if (scene.graphicOverlay != VoxGraphicOverlay.NONE) " • ${scene.graphicOverlay.label}" else ""
                    Text(
                        "${String.format("%.1f", scene.startMs / 1000.0)}s – ${String.format("%.1f", scene.endMs / 1000.0)}s • $importedCount layer(s) • ${scene.animation.label}$gLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = { onJumpToScene(idx) }) { Text("Edit") }
            }
        }
    }

    if (ui.isRendering) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(progress = { ui.renderProgress }, modifier = Modifier.fillMaxWidth())
                Text(ui.renderStatus ?: "Rendering...", fontWeight = FontWeight.Medium)
            }
        }
    }

    ui.exportedVideoUri?.let { uri ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Video Saved to Movies/Smotion!", fontWeight = FontWeight.Bold)
                }
                ui.exportedVideoNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = onOpenPostRenderStudio,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Auto-Caption Editor & Direct YouTube Upload", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "video/mp4")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Play Smotion Video"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Video in Player")
                }
            }
        }
    }

    OutlinedButton(
        onClick = onPickExistingVideoForStudio,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Upload / Edit Already Exported Video (.mp4)", fontWeight = FontWeight.SemiBold)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (ui.useMedia3GpuPipeline) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = if (ui.useMedia3GpuPipeline) {
                "⚡ Media3 GPU Turbo Pipeline: ON (Hardware H.264/AAC + GPU contrast polish)"
            } else {
                "Standard MediaMuxer Export (Toggle ⚡ GPU Media3 in Direct tab to enable GPU pass)"
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (ui.useMedia3GpuPipeline) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    "Render Clean for Post-Render Captions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Skips in-render captions so Sherpa-ONNX Auto-Caption Studio won't double-caption",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = ui.renderCleanForPostCaptions,
                onCheckedChange = onToggleRenderCleanForPostCaptions,
                enabled = !ui.isRendering
            )
        }
    }

    Button(
        onClick = onRender,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        enabled = !ui.isRendering
    ) {
        Icon(Icons.Default.Movie, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            if (ui.isRendering) "Rendering Complete MP4..." else "Combine All Scenes & Generate Video",
            fontWeight = FontWeight.Bold
        )
    }

    OutlinedButton(
        onClick = onBackToDirector,
        modifier = Modifier.fillMaxWidth(),
        enabled = !ui.isRendering
    ) {
        Text("← Back to Scene-by-Scene Editor")
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("YouTube Packaging & Chapters (What, If and Why?)", fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = onGeneratePackaging, modifier = Modifier.fillMaxWidth()) {
                Text("Generate Titles, Thumbnail Idea & Chapters")
            }
            ui.packaging?.let { pkg ->
                Text("Curiosity-Gap Titles:", style = MaterialTheme.typography.labelMedium)
                pkg.titles.forEach { t -> Text("• $t", style = MaterialTheme.typography.bodySmall) }
                Text("Thumbnail Concept:", style = MaterialTheme.typography.labelMedium)
                Text(pkg.thumbnailConcept, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                if (pkg.chaptersText.isNotBlank()) {
                    Text("YouTube Description Chapters:", style = MaterialTheme.typography.labelMedium)
                    Text(pkg.chaptersText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AiMemoryDialog(
    ui: SmotionUiState,
    onAddRule: (String) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onOpenPlaybookStudio: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var newRule by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Learned AI Director Rules") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Smotion combines its v15.4.0 Master Director Playbook (6 Modes, 60 Overlays, 0-100 Audit) with your personal learned rules below.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = onOpenPlaybookStudio,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Full Playbook Studio & Feature Guide")
                }
                OutlinedTextField(
                    value = newRule,
                    onValueChange = { newRule = it },
                    placeholder = { Text("Add a permanent rule (e.g. Always keep headlines under 3 words)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onAddRule(newRule)
                        newRule = ""
                    },
                    enabled = newRule.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Rule to AI Memory")
                }
                if (ui.lessons.isEmpty()) {
                    Text("No custom rules yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    ui.lessons.forEach { lesson ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("• ${lesson.ruleText}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { onDeleteRule(lesson.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Rule")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}


@Composable
private fun AssetVaultDialog(
    vault: List<VaultAsset>,
    onSelectAsset: (VaultAsset) -> Unit,
    onDeleteAsset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Smart Asset Vault (${vault.size})") },
        text = {
            if (vault.isEmpty()) {
                Text("Assets you import into any scene are automatically saved here so future What, If and Why? videos can reuse them in one tap.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vault.take(30).forEach { asset ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(asset.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${asset.role.label} • ${asset.mediaKind.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { onSelectAsset(asset) }) { Text("Use") }
                                    IconButton(onClick = { onDeleteAsset(asset.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete from Vault")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}


@Composable
private fun FreeMediaPickerDialog(
    results: List<FreeMediaCandidate>,
    onSelect: (FreeMediaCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Free Documentary Media (${results.size})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Copyright-free matches from Wikimedia Commons, Internet Archive & Pexels. Tap any match to download & attach:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                results.forEach { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${item.sourceName} • ${item.licenseLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(onClick = { onSelect(item) }) { Text("Use") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun StyleBakeOffDialog(
    items: List<StyleBakeOffItem>,
    onPickPreset: (CreatorStylePreset) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Style Bake-Off: Pick Your Look") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Image(
                                bitmap = item.previewBitmap.asImageBitmap(),
                                contentDescription = item.preset.label,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.preset.label, fontWeight = FontWeight.Bold)
                                    Text(item.preset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                Button(onClick = { onPickPreset(item.preset) }) { Text("Pick") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun WaveformTimelineBar(
    bars: List<Float>,
    scenes: List<SceneBeat>,
    activeSceneIndex: Int,
    activeSceneProgress: Float,
    onScrubFraction: (Float) -> Unit
) {
    val totalMs = scenes.maxOfOrNull { it.endMs }?.coerceAtLeast(1000L) ?: 1000L
    val activeScene = scenes.getOrNull(activeSceneIndex)
    val playheadMs = if (activeScene != null) {
        activeScene.startMs + ((activeScene.endMs - activeScene.startMs) * activeSceneProgress).toLong()
    } else 0L
    val playheadFrac = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val displayBars = if (bars.isNotEmpty()) bars else List(96) { i -> 0.28f + 0.45f * ((i * 37) % 11) / 11f }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F172A))
            .pointerInput(scenes.size, totalMs) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onScrubFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Active scene shaded band
            if (activeScene != null) {
                val x1 = (activeScene.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                val x2 = (activeScene.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                drawRect(
                    color = Color(0x33FACC15),
                    topLeft = Offset(x1, 0f),
                    size = Size((x2 - x1).coerceAtLeast(4f), h)
                )
            }

            // 96-bar voiceover RMS waveform
            val count = displayBars.size.coerceAtLeast(1)
            val barStep = w / count.toFloat()
            val barW = (barStep * 0.62f).coerceAtLeast(2f)
            displayBars.forEachIndexed { idx, amp ->
                val frac = idx.toFloat() / count.toFloat()
                val inActive = activeScene != null &&
                    frac >= activeScene.startMs.toFloat() / totalMs.toFloat() &&
                    frac <= activeScene.endMs.toFloat() / totalMs.toFloat()
                val barH = (h * 0.78f * amp.coerceIn(0.1f, 1f)).coerceAtLeast(4f)
                val bx = idx * barStep
                val by = (h - barH) / 2f
                drawRect(
                    color = if (inActive) Color(0xFFFACC15) else Color(0xFF475569),
                    topLeft = Offset(bx, by),
                    size = Size(barW, barH)
                )
            }

            // Scene cut pins (yellow), >10s long-scene top highlight (amber), & SFX cue dots (cyan)
            scenes.forEachIndexed { idx, sc ->
                val sx = (sc.startMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                val ex = (sc.endMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) * w
                if (sc.endMs - sc.startMs > 10_000L) {
                    drawRect(
                        color = Color(0xCCFB923C),
                        topLeft = Offset(sx, 0f),
                        size = Size((ex - sx).coerceAtLeast(3f), 4f)
                    )
                }
                if (idx > 0) {
                    drawLine(
                        color = Color(0xCCFFE135),
                        start = Offset(sx, 0f),
                        end = Offset(sx, h),
                        strokeWidth = 2f
                    )
                }
                if (sc.sfxCue != SceneSfxCue.NONE) {
                    drawCircle(
                        color = Color(0xFF38BDF8),
                        radius = 4.5f,
                        center = Offset((sx + 8f).coerceAtMost(w - 5f), 7f)
                    )
                }
            }

            // Live playhead needle (white)
            val px = playheadFrac * w
            drawLine(
                color = Color.White,
                start = Offset(px, 0f),
                end = Offset(px, h),
                strokeWidth = 3f
            )
        }
    }
}


@Composable
private fun ApiKeyLinkInputField(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visualTransformation: VisualTransformation,
    onOpenLink: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = onOpenLink,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text(
                    text = "Get Key ↗",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            visualTransformation = visualTransformation,
            modifier = Modifier.fillMaxWidth()
        )
    }
}


/** Small vault thumbnail, decoded off the main thread at 160 px (cheap on 6 GB RAM). */
@Composable
private fun VaultThumb(uriString: String, size: Dp = 56.dp) {
    val ctx = LocalContext.current
    val bmp by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, uriString) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.sarim.smotion.render.MediaLayerDecoder.decodeScaledBitmap(ctx, android.net.Uri.parse(uriString), 160) }.getOrNull()
        }
    }
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(if (size < 32.dp) 5.dp else 8.dp))
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        bmp?.let {
            Image(bitmap = it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}


/** Slider with a live value readout and a one-tap Reset back to the app default. */
@Composable
private fun SmotionSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    valueText: String,
    onChange: (Float) -> Unit,
    hint: String? = null
) {
    val moved = kotlin.math.abs(value - default) > (range.endInclusive - range.start) * 0.004f
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            TextButton(
                onClick = { onChange(default) },
                enabled = moved,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) { Text("↺ Reset", style = MaterialTheme.typography.labelMedium) }
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "12% faster" / "8% slower" / "normal" relative to 1.0. */
private fun changeVsNormal(v: Float, up: String, down: String): String {
    val pct = kotlin.math.round((v - 1f) * 100f).toInt()
    return when {
        pct > 0 -> "$pct% $up"
        pct < 0 -> "${-pct}% $down"
        else -> "normal"
    }
}

/** Pitch ratio as musical semitones, e.g. 0.92× = "−1.4 semitones". */
private fun semitones(ratio: Float): String {
    val st = 12.0 * kotlin.math.ln(ratio.toDouble()) / kotlin.math.ln(2.0)
    return if (kotlin.math.abs(st) < 0.05) "0 semitones" else String.format("%+.1f semitones", st).replace("-", "−")
}


@Composable
private fun ProjectsHubStage(
    ui: SmotionUiState,
    onCreateProject: (String) -> Unit,
    onCreateAndImportZip: (String) -> Unit,
    onImportZipForProject: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onContinueActive: () -> Unit,
    onResumeLast: () -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onClearActiveAssetsZip: () -> Unit,
    onRenameProjectAsset: (VaultAsset) -> Unit
) {
    var newTitle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Create New Project Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "🎬 Start a New Episode Project",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "Create a dedicated project, then import its assets.zip (named to match your script). Local AI automatically detects & binds every asset to the right scene.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Episode / Project Title (e.g. D.B. Cooper Mystery)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onCreateAndImportZip(newTitle.ifBlank { "New Documentary" })
                            newTitle = ""
                        },
                        enabled = !ui.isImportingAssetsZip,
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(if (ui.isImportingAssetsZip) "Unpacking..." else "📦 Create + Import assets.zip", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            onCreateProject(newTitle.ifBlank { "New Documentary" })
                            newTitle = ""
                        },
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text("+ Blank Project", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Active Workspace Quick Resume + assets.zip Status
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Workspace", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(ui.projectTitle.ifBlank { "Untitled Project" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${ui.scenes.size} scene(s) • ${ui.projectAssets.size} project assets.zip file(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(onClick = onContinueActive) {
                        Text("Open Script →")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onImportZipForProject(ui.activeProjectId) },
                        enabled = !ui.isImportingAssetsZip,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("📦 Import assets.zip", maxLines = 1)
                    }
                    if (ui.hasSavedProject) {
                        OutlinedButton(
                            onClick = onResumeLast,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("↺ Resume Auto-Save", maxLines = 1)
                        }
                    }
                    if (ui.projectAssets.isNotEmpty()) {
                        TextButton(onClick = onClearActiveAssetsZip) {
                            Text("Clear ZIP")
                        }
                    }
                }
                ui.plannerStatus?.let { st ->
                    Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (ui.projectAssets.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ui.projectAssets) { pa ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { onRenameProjectAsset(pa) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (pa.mediaKind == MediaKind.IMAGE) {
                                        VaultThumb(pa.uriString)
                                    }
                                    Column {
                                        Text(pa.label.take(20), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text("${pa.role.label} • Rename", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Projects List
        Text(
            "📁 Your Projects (${ui.savedProjects.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        if (ui.savedProjects.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No saved projects yet. Type a title above and tap 'Create + Import assets.zip' to launch your first episode!",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            ui.savedProjects.forEach { proj ->
                val assetCount = ui.projectAssetCounts[proj.id] ?: 0
                val isCurrent = proj.id == ui.activeProjectId
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isCurrent) "${proj.title} (Active)" else proj.title,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "${proj.sceneCount} scenes • $assetCount ZIP assets • ${proj.themeName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onOpenProject(proj.id) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Open")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onImportZipForProject(proj.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("📦 Import assets.zip", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { onDuplicateProject(proj.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Clone", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                onClick = { onDeleteProject(proj.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun SceneDirectorStageHost(
    ui: SmotionUiState,
    viewModel: SmotionViewModel,
    onPickMedia: () -> Unit,
    onPickPdfPaper: () -> Unit,
    onSwapVoiceover: () -> Unit,
    onExtractVideoAudio: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenAutoPng: () -> Unit
) {

                    SceneDirectorStage(
                    ui = ui,
                    onSelectScene = viewModel::selectScene,
                    onSelectAssetSlot = viewModel::selectAssetSlot,
                    onPickMedia = onPickMedia,
                    onSkipSlot = viewModel::skipActiveSlot,
                    onToggleCutout = viewModel::toggleSlotCutout,
                    onToggleBgRemoval = viewModel::toggleSlotBgRemoval,
                    onAddManualProp = viewModel::addManualPropSlot,
                    onAddSubjectLayer = viewModel::addSubjectLayerSlot,
                    onMoveLayer = viewModel::moveActiveSlot,
                    onSetSceneLook = viewModel::setActiveSceneLook,
                    onRemoveSlot = viewModel::removeAssetSlot,
                    onScrubPreview = viewModel::updatePreviewScrub,
                    onScrubTimeline = viewModel::scrubTimelineByFraction,
                    onTogglePlayPreview = viewModel::toggleLivePreviewPlayback,
                    onAiFixScene = viewModel::askAiToFixActiveScene,
                    onManualEdit = { h, l, m, g, c, bg, sc, oy, d ->
                        viewModel.editActiveScene(h, l, m, g, c, null, null, bg, sc, oy, d)
                    },
                    onEditCitation = { cite -> viewModel.editActiveScene(sourceCitation = cite) },
                    onEditSfx = { sfx -> viewModel.editActiveScene(sfxCue = sfx) },
                    onEditBoardAndDiagram = viewModel::editActiveBoardAndDiagram,
                    onTrimTiming = viewModel::trimActiveSceneTiming,
                    onCanvasTransform = viewModel::nudgeActiveSceneCanvas,
                    onSmartReframe = viewModel::smartReframeAspect,
                    onToggleSafeZones = viewModel::toggleSafeZones,
                    onOpenVault = onOpenVault,
                    onSearchFreeMedia = { viewModel.searchFreeMediaForActiveSlot() },
                    onSearchActiveSlotWithQuery = { q -> viewModel.searchFreeMediaForActiveSlot(q) },
                    onSkipAllMissingAssets = viewModel::skipAllMissingAssets,
                    onToggleAutoConvertPng = viewModel::toggleAutoConvertImportsToTornPng,
                    onToggleTornPaperVideoGif = viewModel::toggleTornPaperVideoGif,
                    onUpdateMediaGrain = viewModel::updateMediaGrainIntensity,
                    onToggleAutoVfxDirector = viewModel::toggleAutoVfxDirector,
                    onSetParticlePreset = viewModel::setSceneParticlePreset,
                    onSetVfxPreset = viewModel::setSceneVfxPreset,
                    onToggleImpactShake = viewModel::toggleSceneImpactShake,
                    onSelectIntroStyle = viewModel::setEditorialIntroStyle,
                    onSelectIntroDuration = viewModel::setEditorialIntroDuration,
                    onGenerateOrSyncAssetIntro = { viewModel.generateOrUpdateAssetMontageIntro() },
                    onRemoveAssetIntro = viewModel::removeAssetMontageIntro,
                    onMoveIntroPosition = viewModel::moveEditorialIntroPosition,
                    onPickIntroMusic = { uri -> viewModel.setCustomIntroMusic(uri) },
                    onClearIntroMusic = { viewModel.setCustomIntroMusic(null) },
                    onPickChannelLogo = { uri -> viewModel.importChannelLogo(uri) },
                    onMoveSceneUp = viewModel::moveActiveSceneUp,
                    onMoveSceneDown = viewModel::moveActiveSceneDown,
                    onSplitScene = viewModel::splitActiveScene,
                    onDuplicateScene = viewModel::duplicateActiveScene,
                    onSelectPaperRepo = viewModel::selectPaperRepo,
                    onSearchPapers = viewModel::searchResearchPapers,
                    onApplyPaperToScene = viewModel::applyResearchPaperToActiveScene,
                    onBuildScriptFromPaper = viewModel::buildScriptFromResearchPaper,
                    onFetchWorldBank = viewModel::fetchWorldBankChartForActiveScene,
                    onFetchScientistDossier = viewModel::fetchScientistDossierForActiveScene,
                    onPickPdfPaper = onPickPdfPaper,
                    onImportPdfPage = viewModel::importSelectedPdfPage,
                    onUpdateDocExtras = viewModel::updateActiveSceneDocExtras,
                    comicMythVm = viewModel,
                    onSelectDirectorTab = viewModel::setDirectorTab,
                    onSelectColorGrade = viewModel::setColorGrade,
                    onSelectCaptionStyle = viewModel::setCaptionStyle,
                    onCaptionVerticalPosChange = viewModel::setCaptionVerticalPos,
                    onToggleLetterbox235 = viewModel::toggleLetterbox235,
                    onToggleBoardPaperTear = viewModel::toggleBoardPaperTear,
                    onToggleSmartPaperFoley = viewModel::toggleSmartPaperFoley,
                    onSelectSceneTransition = viewModel::setActiveSceneTransition,
                    onPreviewTransition = viewModel::previewActiveSceneTransition,
                    onApplyStylePreset = viewModel::applyEpisodeStylePreset,
                    onSelectCameraMotion = viewModel::setActiveSceneCameraMotion,
                    onApplyPacingMultiplier = viewModel::applyGlobalPacingMultiplier,
                    onBatchAutoFillEmptyScenes = viewModel::batchAutoFillEmptyScenes,
                    onBatchGenerateAiArt = viewModel::batchGenerateAllMissingAiArt,
                    onTogglePreferAiArtInAutoPilot = viewModel::togglePreferAiArtInAutoPilot,
                    onOpenSlotInAutoPng = onOpenAutoPng,
                    onOpenBakeOff = viewModel::generateStyleBakeOff,
                    onApproveNext = viewModel::approveActiveSceneAndNext,
                    onGoExport = { viewModel.goToStage(WorkflowStage.FINAL_EXPORT) },
                    onUpdateSceneStyle = { cont, fn -> viewModel.updateActiveSceneStyle(cont, fn) },
                    onAddTextOverlay = viewModel::addCustomTextOverlay,
                    onUpdateTextOverlay = { id, cont, fn -> viewModel.updateCustomTextOverlay(id, cont, fn) },
                    onRemoveTextOverlay = viewModel::removeCustomTextOverlay,
                    onResetSceneLayout = viewModel::resetActiveSceneLayout,
                    onEditChannelWatermark = viewModel::updateChannelWatermark,
                    onToggleChannelWatermark = viewModel::toggleChannelWatermark,
                    onAddAnnotation = viewModel::addCustomAnnotation,
                    onUpdateAnnotation = { id, cont, fn -> viewModel.updateCustomAnnotation(id, cont, fn) },
                    onRemoveAnnotation = viewModel::removeCustomAnnotation,
                    onToggleEmphasizedWord = viewModel::toggleEmphasizedWord,
                    onSetKeyframeStart = viewModel::setKeyframeStartFromCurrent,
                    onSetKeyframeEnd = viewModel::setKeyframeEndFromCurrent,
                    onTouchTargetTransform = viewModel::nudgeTouchTarget,
                    onSetAssetTiming = viewModel::setAssetTiming,
                    onRemoveBgForAsset = viewModel::removeBgForSceneAsset,
                    onSetAssetEdgeStyle = viewModel::setAssetCutoutEdgeStyle,
                    onSetAssetAnimation = viewModel::setAssetAnimation,
                    onAddAltPoseFrame = viewModel::addAltPoseFrameForAsset,
                    onClearAltPoseFrames = viewModel::clearAltPoseFramesForAsset,
                    onSaveCustomStylePreset = viewModel::saveCurrentStyleAsPreset,
                    onApplyCustomStylePreset = viewModel::applyCustomStylePreset,
                    onDeleteCustomStylePreset = viewModel::deleteCustomStylePreset,
                    onAutoDirectAllScenes = viewModel::autoDirectAllScenesWithPaperAi,
                    onToggleWholeProjectAeMode = viewModel::toggleWholeProjectCinematicAeMode,
                    onGenerateAiImage = viewModel::generateAiImageForActiveSlot,
                    onAiImagePromptChange = viewModel::updateAiImagePromptDraft,
                    onEnhanceAiPrompt = viewModel::enhanceAiImagePromptWithLocalAi,
                    onToggleAiImageOfflineOnly = viewModel::toggleAiImageOfflineOnly,
                    onApplyStyleToAll = viewModel::applyActiveSceneStyleToAll,
                    onInsertIntro = viewModel::insertCinemaIntroScene,
                    onInsertChapter = viewModel::insertChapterDividerScene,
                    onAppendOutro = viewModel::appendYouTubeOutroScene,
                    onSetExactDuration = viewModel::setActiveSceneExactDuration,
                    onUndoEdit = viewModel::undoScenes,
                    onRedoEdit = viewModel::redoScenes,
                    onSelectBundledFont = viewModel::selectBundledStudioFont,
                    onSplitAtPlayhead = viewModel::splitActiveSceneAtPlayhead,
                    onInsertSceneRelative = viewModel::insertNewSceneRelative,
                    onDeleteScene = viewModel::deleteActiveScene,
                    onMergeWithNext = viewModel::mergeActiveSceneWithNext,
                    onNudgeAudioBoundary = viewModel::nudgeActiveSceneAudioBoundary,
                    onSnapEdgeToPlayhead = viewModel::snapActiveSceneEdgeToPlayhead,
                    onToggleGlobalCaptions = viewModel::toggleGlobalCaptions,
                    onToggleGlobalHeadlines = viewModel::toggleGlobalHeadlines,
                    onToggleGlobalTornEffects = viewModel::toggleGlobalTornEffects,
                    onSetMotionEnergy = viewModel::setMotionEnergy,
                    onFixDuplicateVisuals = viewModel::fixConsecutiveDuplicateVisuals,
                    onSwapVoiceover = onSwapVoiceover,
                    onToggleAutoSyncOnVoImport = viewModel::toggleAutoSyncOnVoiceoverImport,
                    onResyncToAudio = viewModel::resyncExistingScenesToCurrentVoiceover,
                    onTrimVoiceoverSilence = viewModel::trimVoiceoverDeadAir,
                    onSyncWordsWithNeuralAsr = { viewModel.syncTimelineWordsWithNeuralAsr(allowDownload = true) },
                    onExtractVideoAudio = onExtractVideoAudio,
                    onBeatSyncCuts = viewModel::snapScenesToBgmBeats,
                    onAutoClipViralShort = viewModel::autoClipBestViralShort,
                    onAutoPickTopicBgm = viewModel::autoPickTopicBgm,
                    onDragSceneBoundary = viewModel::dragSceneBoundary,
                    onDenoiseAndPrecisionAlignVoiceover = viewModel::denoiseAndPrecisionAlignVoiceover,
                    onToggleMedia3GpuPipeline = viewModel::toggleMedia3GpuPipeline,
                    onClearAllCitations = viewModel::clearAllSourceCitations,
                    onToggleAutoSfx = viewModel::toggleAutoSfx,
                    onSetCameraMotion = viewModel::setActiveSceneCameraMotion,
                    onSetTransition = viewModel::setActiveSceneTransition,
                    onAutoSplitLongScenes = viewModel::autoSplitLongScenes,
                    onAutoDirectFlow = viewModel::autoDirectVarietyFlow,
                    onMoveScene = viewModel::moveActiveScene,
                    onExportThumbnailPng = viewModel::exportActiveSceneThumbnailPng,
                    onApplyProjectZipAsset = viewModel::applyVaultAssetToActiveSlot,
                    onRematchProjectZip = viewModel::rematchAllScenesFromProjectZip,
                    onBackSetup = { viewModel.goToStage(WorkflowStage.SETUP) }
                )
                
}

// v12.0.0 Editor-only Preview Layer Hit-Testing & CapCut-style Selection Bounding Box
private data class PreviewLayerBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    fun contains(x: Float, y: Float, pad: Float = 10f): Boolean =
        x >= left - pad && x <= left + width + pad && y >= top - pad && y <= top + height + pad
}

private fun previewVideoRect(boxW: Float, boxH: Float, videoAspect: Float): PreviewLayerBox {
    if (boxW <= 1f || boxH <= 1f) return PreviewLayerBox(0f, 0f, boxW, boxH)
    val boxAspect = boxW / boxH
    return if (boxAspect > videoAspect) {
        val w = boxH * videoAspect
        PreviewLayerBox((boxW - w) * 0.5f, 0f, w, boxH)
    } else {
        val h = boxW / videoAspect
        PreviewLayerBox(0f, (boxH - h) * 0.5f, boxW, h)
    }
}

private fun computePreviewLayerBox(
    targetKey: String,
    boxW: Float,
    boxH: Float,
    videoAspect: Float,
    scene: SceneBeat
): PreviewLayerBox? {
    val vr = previewVideoRect(boxW, boxH, videoAspect)
    val vw = vr.width
    val vh = vr.height
    fun boxAround(cxNorm: Float, cyNorm: Float, wNorm: Float, hNorm: Float): PreviewLayerBox {
        val bw = (wNorm * vw).coerceIn(28f, vw * 0.96f)
        val bh = (hNorm * vh).coerceIn(22f, vh * 0.94f)
        val cx = vr.left + cxNorm.coerceIn(0.05f, 0.95f) * vw
        val cy = vr.top + cyNorm.coerceIn(0.05f, 0.95f) * vh
        return PreviewLayerBox(
            left = (cx - bw * 0.5f).coerceIn(vr.left + 2f, (vr.left + vw - bw - 2f).coerceAtLeast(vr.left + 2f)),
            top = (cy - bh * 0.5f).coerceIn(vr.top + 2f, (vr.top + vh - bh - 2f).coerceAtLeast(vr.top + 2f)),
            width = bw,
            height = bh
        )
    }

    val imported = scene.assets.filter { it.importedUri != null }
    val primaryMain = imported.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }

    return when {
        targetKey == "COMIC_BUBBLE" -> {
            val s = scene.style.comicBubbleScale.coerceIn(0.55f, 1.65f)
            val cx = (0.5f + scene.style.comicBubbleOffsetX.coerceIn(-0.42f, 0.42f))
            val cy = (0.21f + scene.style.comicBubbleOffsetY.coerceIn(-0.14f, 0.68f))
            boxAround(cx, cy, 0.80f * s, 0.16f * s)
        }
        targetKey == "HEADLINE" -> {
            val cy = (0.14f + scene.style.headlineOffsetY * 0.35f).coerceIn(0.08f, 0.45f)
            val s = scene.style.headlineScale.coerceIn(0.6f, 1.5f)
            boxAround(0.5f, cy, 0.72f * s, 0.14f * s)
        }
        targetKey == "CAPTIONS" -> {
            val cy = (0.84f + scene.style.captionOffsetY * 0.35f).coerceIn(0.42f, 0.94f)
            val s = scene.style.captionScale.coerceIn(0.6f, 1.5f)
            boxAround(0.5f, cy, 0.76f * s, 0.15f * s)
        }
        targetKey.startsWith("TXT:") -> {
            val id = targetKey.removePrefix("TXT:")
            val ov = scene.customTextOverlays.firstOrNull { it.id == id } ?: return null
            val s = ov.scale.coerceIn(0.5f, 2.2f)
            boxAround(ov.x, ov.y, 0.34f * s, 0.12f * s)
        }
        targetKey.startsWith("ANN:") -> {
            val id = targetKey.removePrefix("ANN:")
            val ann = scene.customAnnotations.firstOrNull { it.id == id } ?: return null
            val minX = minOf(ann.startX, ann.endX)
            val maxX = maxOf(ann.startX, ann.endX)
            val minY = minOf(ann.startY, ann.endY)
            val maxY = maxOf(ann.startY, ann.endY)
            boxAround((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (maxX - minX).coerceAtLeast(0.14f), (maxY - minY).coerceAtLeast(0.12f))
        }
        targetKey == "SUBJECT" || (targetKey.startsWith("ASSET:") && targetKey.removePrefix("ASSET:") == primaryMain?.assetId) -> {
            val cx = 0.5f + scene.style.subjectOffsetX * 0.45f
            val cy = 0.52f + scene.style.subjectOffsetY * 0.45f
            val s = scene.style.subjectScale.coerceIn(0.4f, 2.2f)
            boxAround(cx, cy, 0.44f * s, 0.48f * s)
        }
        targetKey.startsWith("ASSET:") -> {
            val aid = targetKey.removePrefix("ASSET:")
            val asset = imported.firstOrNull { it.assetId == aid } ?: return null
            val idx = imported.indexOfFirst { it.assetId == aid }.coerceAtLeast(1)
            val propIdx = imported.filter { it.role == AssetRole.PROP_OVERLAY }
                .indexOfFirst { it.assetId == aid }.coerceAtLeast(0)
            val quad = propIdx % 4
            val isHeroRelay = asset.role == AssetRole.MAIN_SUBJECT && (
                (primaryMain?.exitAtMs ?: -1L) > 0L || asset.exitAtMs > 0L
                )
            val defaultCx = when {
                isHeroRelay -> 0.50f
                asset.role == AssetRole.PROP_OVERLAY -> if (quad == 0 || quad == 3) 0.76f else 0.24f
                else -> when (idx % 3) {
                    1 -> 0.74f
                    2 -> 0.26f
                    else -> 0.52f
                }
            }
            val defaultCy = when {
                isHeroRelay -> 0.52f
                asset.role == AssetRole.PROP_OVERLAY -> if (quad == 0 || quad == 2) 0.30f else 0.70f
                else -> 0.56f
            }
            val cx = defaultCx + asset.offsetX * 0.45f
            val cy = defaultCy + asset.offsetY * 0.45f
            val s = asset.scale.coerceIn(0.25f, 3.0f)
            if (isHeroRelay) boxAround(cx, cy, 0.44f * s, 0.48f * s)
            else boxAround(cx, cy, 0.26f * s, 0.28f * s)
        }
        else -> null
    }
}

private fun hitTestPreviewLayer(
    tapX: Float,
    tapY: Float,
    boxW: Float,
    boxH: Float,
    videoAspect: Float,
    scene: SceneBeat,
    elapsedMs: Long = 0L
): String? {
    // v16.0.2 Playhead-aware hit-test: only select assets actually visible at elapsedMs (critical for Hero & Prop Relay!)
    val candidates = mutableListOf<String>()
    scene.customTextOverlays.asReversed().forEach { candidates.add("TXT:${it.id}") }
    scene.customAnnotations.asReversed().forEach { candidates.add("ANN:${it.id}") }
    if (scene.style.comicBubbleText.isNotBlank() ||
        scene.graphicOverlay == VoxGraphicOverlay.COMIC_SPEECH_BUBBLE ||
        (scene.guidedComicPanelPan && scene.style.comicAutoQuoteBubble)
    ) {
        candidates.add("COMIC_BUBBLE")
    }
    val imported = scene.assets.filter { it.importedUri != null && !it.skipped }
    fun isVisibleNow(a: com.sarim.smotion.model.AssetRequirement): Boolean {
        if (a.role == AssetRole.BACKGROUND) return false
        val enterAt = a.enterDelayMs.takeIf { it >= 0L } ?: 0L
        val exitAt = a.exitAtMs
        return elapsedMs >= enterAt && (exitAt <= enterAt || elapsedMs <= exitAt)
    }
    val visibleAssets = imported.filter { isVisibleNow(it) }
    val primaryMain = imported.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }
    val primaryMainId = primaryMain?.assetId
    // Check visible props first, then visible secondary heroes, then visible primary hero
    visibleAssets.filter { it.role == AssetRole.PROP_OVERLAY }.asReversed().forEach { candidates.add("ASSET:${it.assetId}") }
    visibleAssets.filter { it.role == AssetRole.MAIN_SUBJECT && it.assetId != primaryMainId }.asReversed().forEach { candidates.add("ASSET:${it.assetId}") }
    if (scene.style.showHeadline) candidates.add("HEADLINE")
    if (scene.style.showCaptions && scene.words.isNotEmpty()) candidates.add("CAPTIONS")
    if (primaryMain != null && isVisibleNow(primaryMain)) {
        candidates.add("ASSET:${primaryMain.assetId}")
    } else if (visibleAssets.isEmpty()) {
        candidates.add(primaryMainId?.let { "ASSET:$it" } ?: "SUBJECT")
    }
    for (key in candidates) {
        val box = computePreviewLayerBox(key, boxW, boxH, videoAspect, scene) ?: continue
        if (box.contains(tapX, tapY)) return key
    }
    val fallbackVisibleHero = visibleAssets.lastOrNull { it.role == AssetRole.MAIN_SUBJECT }
    return fallbackVisibleHero?.let { "ASSET:${it.assetId}" } ?: primaryMainId?.let { "ASSET:$it" } ?: "SUBJECT"
}
