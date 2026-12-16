package com.sarim.smotion.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sarim.smotion.audio.PostRenderAutoCaptionEngine
import com.sarim.smotion.audio.PostRenderAutoCaptionEngine.EditableCaptionCue
import com.sarim.smotion.audio.PostRenderAutoCaptionEngine.PostCaptionStyle
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.render.Media3GpuExportPipeline
import com.sarim.smotion.storage.YouTubeDirectUploader
import com.sarim.smotion.storage.YouTubeDirectUploader.YouTubeOAuthConfig
import com.sarim.smotion.storage.YouTubeDirectUploader.YouTubePrivacy
import com.sarim.smotion.storage.YouTubeExportHelper
import kotlinx.coroutines.launch

/**
 * v15.1 Post-Render Auto-Caption & Direct YouTube Upload Studio.
 *
 * Automatically opens after a video finishes rendering so the user can:
 * 1. Run offline Sherpa-ONNX neural speech-to-text on the rendered MP4 for accurate captions
 * 2. Edit every caption cue's text, timing, style, and vertical position
 * 3. Burn the edited captions onto the MP4 on GPU (Media3 Transformer) or save .SRT
 * 4. Upload directly to their YouTube channel (1-Tap YouTube App or Direct YouTube Data API v3)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostRenderStudioDialog(
    videoUri: Uri,
    projectTitle: String,
    channelName: String,
    scriptText: String,
    scenes: List<SceneBeat>,
    aspectFormat: AspectFormat,
    onVideoUpdated: (Uri, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Auto-Caption, 1 = YouTube Upload
    var activeVideoUri by remember(videoUri) { mutableStateOf(videoUri) }
    var captionsBurned by remember(videoUri) { mutableStateOf(false) }

    // --- Auto-Caption State ---
    var cues by remember(videoUri) {
        mutableStateOf(PostRenderAutoCaptionEngine.buildInitialCuesFromScenes(scenes))
    }
    var selectedStyle by remember { mutableStateOf(PostCaptionStyle.SHORTS_YELLOW) }
    var verticalPosition by remember { mutableFloatStateOf(0.78f) }
    var wordsPerCue by remember { mutableIntStateOf(4) }
    var isTranscribing by remember { mutableStateOf(false) }
    var isBurning by remember { mutableStateOf(false) }
    var captionProgress by remember { mutableFloatStateOf(0f) }
    var captionStatus by remember {
        mutableStateOf(
            if (PostRenderAutoCaptionEngine.isModelReady(context)) {
                "Sherpa-ONNX offline AI model is ready. Tap below to auto-caption from audio."
            } else {
                "First AI auto-caption downloads the ~70 MB Sherpa-ONNX English model (saved offline)."
            }
        )
    }

    // --- YouTube Upload State ---
    val defaultTitle = remember(projectTitle, scenes) {
        projectTitle.trim().ifBlank {
            scenes.firstOrNull()?.headline?.trim().orEmpty().ifBlank { "New Smotion Video" }
        }.take(100)
    }
    val defaultDesc = remember(defaultTitle, channelName, scriptText, scenes, aspectFormat) {
        val hook = scenes.firstOrNull()?.line?.trim().orEmpty().ifBlank { scriptText.trim().take(180) }
        val chapters = if (scenes.size >= 3 && aspectFormat != AspectFormat.VERTICAL_9_16) {
            "\n\nChapters:\n" + YouTubeExportHelper.buildYouTubeChaptersOnly(scenes)
        } else {
            ""
        }
        val shortsTag = if (aspectFormat == AspectFormat.VERTICAL_9_16) "#Shorts " else ""
        val chTag = channelName.trim().replace(Regex("[^A-Za-z0-9]"), "")
        val extraTag = if (chTag.isNotBlank()) "#$chTag" else "#Smotion"
        "$hook$chapters\n\n${shortsTag}#story #animation $extraTag".trim()
    }
    val defaultTags = remember(defaultTitle, aspectFormat) {
        val base = mutableListOf(defaultTitle, "smotion")
        if (aspectFormat == AspectFormat.VERTICAL_9_16) {
            base += listOf("shorts", "youtubeshorts")
        }
        base.joinToString(", ")
    }

    var ytTitle by remember { mutableStateOf(defaultTitle) }
    var ytDescription by remember { mutableStateOf(defaultDesc) }
    var ytTags by remember { mutableStateOf(defaultTags) }
    var ytPrivacy by remember { mutableStateOf(YouTubePrivacy.UNLISTED) }
    var ytMadeForKids by remember { mutableStateOf(false) }

    var savedOAuth by remember { mutableStateOf(YouTubeDirectUploader.loadOAuthConfig(context)) }
    var showApiSettings by remember { mutableStateOf(!savedOAuth.hasAnyCredential()) }
    var accessTokenInput by remember { mutableStateOf(savedOAuth.accessToken) }
    var refreshTokenInput by remember { mutableStateOf(savedOAuth.refreshToken) }
    var clientIdInput by remember { mutableStateOf(savedOAuth.clientId) }
    var clientSecretInput by remember { mutableStateOf(savedOAuth.clientSecret) }

    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var uploadStatus by remember { mutableStateOf<String?>(null) }
    var uploadedWatchUrl by remember { mutableStateOf<String?>(null) }

    val isBusy = isTranscribing || isBurning || isUploading

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Post-Render Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (captionsBurned) {
                                        "Captioned MP4 ready in Movies/Smotion"
                                    } else {
                                        "Rendered MP4 ready • Auto-Caption & Publish"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (captionsBurned) {
                                        Color(0xFF4CAF50)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            IconButton(
                                onClick = {
                                    val playIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(activeVideoUri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(playIntent, "Preview Video"))
                                    }
                                },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Preview Video")
                            }
                            IconButton(onClick = onDismiss, enabled = !isBusy) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { if (!isBusy) selectedTab = 0 },
                                text = { Text("1. Auto-Caption (${cues.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Default.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { if (!isBusy) selectedTab = 1 },
                                text = { Text("2. Upload YouTube", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                },
                bottomBar = {
                    if (selectedTab == 0) {
                        Surface(
                            tonalElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            isBurning = true
                                            captionProgress = 0.05f
                                            captionStatus = "Burning ${cues.size} edited captions onto MP4 on GPU..."
                                            scope.launch {
                                                val res = Media3GpuExportPipeline.burnCaptionsWithMedia3Gpu(
                                                    context = context,
                                                    inputUri = videoUri,
                                                    projectTitle = projectTitle,
                                                    cues = cues,
                                                    style = selectedStyle,
                                                    verticalPosition = verticalPosition,
                                                    onProgress = { p -> captionProgress = p }
                                                )
                                                isBurning = false
                                                if (res.success && res.savedUri != null) {
                                                    activeVideoUri = res.savedUri
                                                    captionsBurned = true
                                                    captionStatus = res.note
                                                    onVideoUpdated(res.savedUri, res.note)
                                                } else {
                                                    captionStatus = res.note
                                                }
                                            }
                                        },
                                        enabled = !isBusy && cues.any { it.text.isNotBlank() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            if (isBurning) "Burning on GPU..." else "Burn Captions onto Video",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { selectedTab = 1 },
                                        enabled = !isBusy
                                    ) {
                                        Text("YouTube →")
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                if (selectedTab == 0) {
                    AutoCaptionStudioTab(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        cues = cues,
                        selectedStyle = selectedStyle,
                        verticalPosition = verticalPosition,
                        wordsPerCue = wordsPerCue,
                        isBusy = isBusy,
                        isTranscribing = isTranscribing,
                        isBurning = isBurning,
                        progress = captionProgress,
                        statusText = captionStatus,
                        captionsBurned = captionsBurned,
                        onWordsPerCueChange = { wordsPerCue = it },
                        onStyleChange = { selectedStyle = it },
                        onVerticalPosChange = { verticalPosition = it },
                        onRunAsr = {
                            isTranscribing = true
                            captionProgress = 0.02f
                            captionStatus = "Starting Sherpa-ONNX offline speech recognition..."
                            scope.launch {
                                val res = PostRenderAutoCaptionEngine.transcribeRenderedVideo(
                                    context = context,
                                    videoUri = videoUri,
                                    wordsPerCue = wordsPerCue,
                                    onProgress = { p, msg ->
                                        captionProgress = p
                                        captionStatus = msg
                                    }
                                )
                                isTranscribing = false
                                if (res.cues.isNotEmpty()) {
                                    cues = res.cues
                                    captionStatus = "${res.engineLabel}: generated ${res.cues.size} synced caption cues. Edit any line below!"
                                } else {
                                    captionStatus = res.error ?: "No speech detected in audio."
                                }
                            }
                        },
                        onSaveSrt = {
                            val savedPath = PostRenderAutoCaptionEngine.saveCuesSrtToDownloads(
                                context = context,
                                projectTitle = projectTitle,
                                cues = cues
                            )
                            captionStatus = if (savedPath != null) {
                                "Saved edited captions to $savedPath"
                            } else {
                                "Could not save .SRT file."
                            }
                        },
                        onAddCue = {
                            val lastEnd = cues.lastOrNull()?.endMs ?: 0L
                            cues = cues + EditableCaptionCue(
                                startMs = lastEnd + 100L,
                                endMs = lastEnd + 1600L,
                                text = "New caption"
                            )
                        },
                        onUpdateCue = { idx, updated ->
                            cues = cues.toMutableList().also { it[idx] = updated }
                        },
                        onSplitCue = { idx ->
                            val target = cues.getOrNull(idx) ?: return@AutoCaptionStudioTab
                            val words = target.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                            val midMs = ((target.startMs + target.endMs) / 2L).coerceAtLeast(target.startMs + 200L)
                            val splitIdx = (words.size / 2).coerceAtLeast(1)
                            val firstText = if (words.size >= 2) words.take(splitIdx).joinToString(" ") else target.text
                            val secondText = if (words.size >= 2) words.drop(splitIdx).joinToString(" ") else target.text
                            val list = cues.toMutableList()
                            list[idx] = target.copy(endMs = midMs, text = firstText)
                            list.add(
                                idx + 1,
                                EditableCaptionCue(
                                    startMs = midMs,
                                    endMs = target.endMs.coerceAtLeast(midMs + 300L),
                                    text = secondText
                                )
                            )
                            cues = list
                        },
                        onDeleteCue = { idx ->
                            cues = cues.toMutableList().also { if (idx in it.indices) it.removeAt(idx) }
                        }
                    )
                } else {
                    YouTubeUploadTab(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        captionsBurned = captionsBurned,
                        title = ytTitle,
                        description = ytDescription,
                        tags = ytTags,
                        privacy = ytPrivacy,
                        madeForKids = ytMadeForKids,
                        showApiSettings = showApiSettings,
                        accessToken = accessTokenInput,
                        refreshToken = refreshTokenInput,
                        clientId = clientIdInput,
                        clientSecret = clientSecretInput,
                        isUploading = isUploading,
                        uploadProgress = uploadProgress,
                        uploadStatus = uploadStatus,
                        uploadedWatchUrl = uploadedWatchUrl,
                        onTitleChange = { ytTitle = it.take(100) },
                        onDescriptionChange = { ytDescription = it },
                        onTagsChange = { ytTags = it },
                        onPrivacyChange = { ytPrivacy = it },
                        onMadeForKidsChange = { ytMadeForKids = it },
                        onToggleApiSettings = { showApiSettings = !showApiSettings },
                        onAccessTokenChange = { accessTokenInput = it },
                        onRefreshTokenChange = { refreshTokenInput = it },
                        onClientIdChange = { clientIdInput = it },
                        onClientSecretChange = { clientSecretInput = it },
                        onSaveOAuth = {
                            val cfg = YouTubeOAuthConfig(
                                accessToken = accessTokenInput.trim(),
                                refreshToken = refreshTokenInput.trim(),
                                clientId = clientIdInput.trim(),
                                clientSecret = clientSecretInput.trim()
                            )
                            YouTubeDirectUploader.saveOAuthConfig(context, cfg)
                            savedOAuth = cfg
                            uploadStatus = "Saved YouTube API credentials locally on device."
                        },
                        onLaunchYouTubeApp = {
                            val ok = YouTubeDirectUploader.launchYouTubeAppUpload(
                                context = context,
                                videoUri = activeVideoUri,
                                title = ytTitle,
                                description = ytDescription
                            )
                            uploadStatus = if (ok) {
                                "Opened YouTube upload screen! Title & description copied to clipboard."
                            } else {
                                "Could not open YouTube app."
                            }
                        },
                        onDirectApiUpload = {
                            val cfg = YouTubeOAuthConfig(
                                accessToken = accessTokenInput.trim(),
                                refreshToken = refreshTokenInput.trim(),
                                clientId = clientIdInput.trim(),
                                clientSecret = clientSecretInput.trim()
                            )
                            YouTubeDirectUploader.saveOAuthConfig(context, cfg)
                            savedOAuth = cfg
                            isUploading = true
                            uploadProgress = 0.02f
                            uploadedWatchUrl = null
                            uploadStatus = "Connecting to YouTube Data API v3..."
                            scope.launch {
                                val res = YouTubeDirectUploader.uploadVideoResumable(
                                    context = context,
                                    videoUri = activeVideoUri,
                                    title = ytTitle,
                                    description = ytDescription,
                                    tagsCsv = ytTags,
                                    privacy = ytPrivacy,
                                    madeForKids = ytMadeForKids,
                                    config = cfg,
                                    onProgress = { p, msg ->
                                        uploadProgress = p
                                        uploadStatus = msg
                                    }
                                )
                                isUploading = false
                                uploadStatus = res.message
                                uploadedWatchUrl = res.watchUrl
                            }
                        },
                        onOpenUploadedUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoCaptionStudioTab(
    modifier: Modifier,
    cues: List<EditableCaptionCue>,
    selectedStyle: PostCaptionStyle,
    verticalPosition: Float,
    wordsPerCue: Int,
    isBusy: Boolean,
    isTranscribing: Boolean,
    isBurning: Boolean,
    progress: Float,
    statusText: String,
    captionsBurned: Boolean,
    onWordsPerCueChange: (Int) -> Unit,
    onStyleChange: (PostCaptionStyle) -> Unit,
    onVerticalPosChange: (Float) -> Unit,
    onRunAsr: () -> Unit,
    onSaveSrt: () -> Unit,
    onAddCue: () -> Unit,
    onUpdateCue: (Int, EditableCaptionCue) -> Unit,
    onSplitCue: (Int) -> Unit,
    onDeleteCue: (Int) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Offline AI Auto-Caption (Sherpa-ONNX Zipformer)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (captionsBurned) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isTranscribing || isBurning) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Words/caption:", style = MaterialTheme.typography.labelMedium)
                        listOf(3, 4, 5).forEach { count ->
                            FilterChip(
                                selected = wordsPerCue == count,
                                onClick = { onWordsPerCueChange(count) },
                                enabled = !isBusy,
                                label = { Text("$count") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRunAsr,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isTranscribing) "Transcribing..." else "Auto-Caption from Audio")
                        }
                        OutlinedButton(onClick = onSaveSrt, enabled = !isBusy && cues.isNotEmpty()) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(".SRT")
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Burn-In Caption Style & Position", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PostCaptionStyle.entries.forEach { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { onStyleChange(style) },
                                enabled = !isBusy,
                                label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Vertical Pos: ${(verticalPosition * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(116.dp)
                        )
                        Slider(
                            value = verticalPosition,
                            onValueChange = onVerticalPosChange,
                            valueRange = 0.18f..0.86f,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Edit Captions (${cues.size} cues)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onAddCue, enabled = !isBusy) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Cue")
                }
            }
        }

        if (cues.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No captions yet. Tap 'Auto-Caption from Audio' or '+ Add Cue'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(cues, key = { _, cue -> cue.id }) { idx, cue ->
                CaptionCueEditorCard(
                    index = idx,
                    cue = cue,
                    enabled = !isBusy,
                    onUpdate = { onUpdateCue(idx, it) },
                    onSplit = { onSplitCue(idx) },
                    onDelete = { onDeleteCue(idx) }
                )
            }
        }
    }
}

@Composable
private fun CaptionCueEditorCard(
    index: Int,
    cue: EditableCaptionCue,
    enabled: Boolean,
    onUpdate: (EditableCaptionCue) -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${index + 1}  ${PostRenderAutoCaptionEngine.formatTimeShort(cue.startMs)} → ${PostRenderAutoCaptionEngine.formatTimeShort(cue.endMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSplit,
                    enabled = enabled,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Split Cue", modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = onDelete,
                    enabled = enabled,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Cue",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            OutlinedTextField(
                value = cue.text,
                onValueChange = { onUpdate(cue.copy(text = it)) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Start:", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(
                        onClick = {
                            val newStart = (cue.startMs - 100L).coerceAtLeast(0L)
                            onUpdate(cue.copy(startMs = newStart))
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("-0.1s", style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = {
                            val newStart = (cue.startMs + 100L).coerceAtMost((cue.endMs - 200L).coerceAtLeast(0L))
                            onUpdate(cue.copy(startMs = newStart))
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("+0.1s", style = MaterialTheme.typography.labelSmall) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("End:", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(
                        onClick = {
                            val newEnd = (cue.endMs - 100L).coerceAtLeast(cue.startMs + 200L)
                            onUpdate(cue.copy(endMs = newEnd))
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("-0.1s", style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = {
                            onUpdate(cue.copy(endMs = cue.endMs + 100L))
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("+0.1s", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YouTubeUploadTab(
    modifier: Modifier,
    captionsBurned: Boolean,
    title: String,
    description: String,
    tags: String,
    privacy: YouTubePrivacy,
    madeForKids: Boolean,
    showApiSettings: Boolean,
    accessToken: String,
    refreshToken: String,
    clientId: String,
    clientSecret: String,
    isUploading: Boolean,
    uploadProgress: Float,
    uploadStatus: String?,
    uploadedWatchUrl: String?,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onPrivacyChange: (YouTubePrivacy) -> Unit,
    onMadeForKidsChange: (Boolean) -> Unit,
    onToggleApiSettings: () -> Unit,
    onAccessTokenChange: (String) -> Unit,
    onRefreshTokenChange: (String) -> Unit,
    onClientIdChange: (String) -> Unit,
    onClientSecretChange: (String) -> Unit,
    onSaveOAuth: () -> Unit,
    onLaunchYouTubeApp: () -> Unit,
    onDirectApiUpload: () -> Unit,
    onOpenUploadedUrl: (String) -> Unit
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (captionsBurned) Color(0x264CAF50) else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (captionsBurned) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (captionsBurned) {
                        "Uploading your NEW Captioned MP4 (with burned-in captions)"
                    } else {
                        "Uploading rendered MP4 (switch to Tab 1 to burn captions first)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Video Metadata Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Video Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Title (${title.length}/100)") },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Description & Hashtags") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = onTagsChange,
                    label = { Text("Tags (comma-separated)") },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Visibility:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YouTubePrivacy.entries.forEach { p ->
                        FilterChip(
                            selected = privacy == p,
                            onClick = { onPrivacyChange(p) },
                            enabled = !isUploading,
                            label = { Text(p.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Made for Kids", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = madeForKids, onCheckedChange = onMadeForKidsChange, enabled = !isUploading)
                }
            }
        }

        // Option A: 1-Tap Instant Upload via YouTube App
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0x1FFF0000)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Option 1: 1-Tap Upload via YouTube App (No API Setup)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Copies your Title & Description to clipboard and opens the YouTube app upload screen with your MP4 ready to post.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onLaunchYouTubeApp,
                    enabled = !isUploading,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0000), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload in YouTube App (1-Tap)", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Option B: Direct API v3 Channel Upload
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Option 2: Direct API Upload to Channel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onToggleApiSettings, enabled = !isUploading) {
                        Text(if (showApiSettings) "Hide OAuth" else "OAuth Setup")
                    }
                }
                Text(
                    "Uploads directly to your YouTube channel in-app via YouTube Data API v3 (scope: youtube.upload).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showApiSettings) {
                    OutlinedTextField(
                        value = accessToken,
                        onValueChange = onAccessTokenChange,
                        label = { Text("OAuth Access Token (Bearer)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = refreshToken,
                        onValueChange = onRefreshTokenChange,
                        label = { Text("OAuth Refresh Token (Optional, auto-renews)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = clientId,
                        onValueChange = onClientIdChange,
                        label = { Text("Google OAuth Client ID (Optional)") },
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = clientSecret,
                        onValueChange = onClientSecretChange,
                        label = { Text("Google OAuth Client Secret (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = onSaveOAuth,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save OAuth Credentials on Device")
                    }
                }

                if (isUploading) {
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = onDirectApiUpload,
                    enabled = !isUploading && (accessToken.isNotBlank() || (refreshToken.isNotBlank() && clientId.isNotBlank())),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isUploading) "Uploading ${(uploadProgress * 100).toInt()}%..." else "Upload Directly to YouTube Channel",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (!uploadStatus.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (uploadedWatchUrl != null) {
                        Color(0x264CAF50)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(uploadStatus, style = MaterialTheme.typography.bodySmall)
                    if (!uploadedWatchUrl.isNullOrBlank()) {
                        Button(
                            onClick = { onOpenUploadedUrl(uploadedWatchUrl) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Uploaded Video on YouTube")
                        }
                    }
                }
            }
        }
    }
}
