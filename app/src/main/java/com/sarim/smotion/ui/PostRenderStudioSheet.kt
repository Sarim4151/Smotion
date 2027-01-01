package com.sarim.smotion.ui

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * v15.2 Post-Render Auto-Caption & Direct YouTube Upload Studio.
 *
 * Includes:
 * - Embedded inline video preview with live styled karaoke caption overlay + tap-a-cue-to-seek
 * - Offline Sherpa-ONNX Zipformer speech-to-text with per-word timestamps
 * - Double-caption guard warning banner
 * - GPU caption burn-in with active word-by-word karaoke highlighting + .SRT export
 * - Direct YouTube upload with 1-Tap Google OAuth PKCE Sign-In, Custom Thumbnail picker,
 *   Scheduled Publish (`publishAt`), and 1-Tap YouTube App upload
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostRenderStudioDialog(
    videoUri: Uri,
    cleanVoiceoverUri: Uri? = null,
    voiceoverOffsetMs: Long = 0L,
    projectTitle: String,
    channelName: String,
    scriptText: String,
    scenes: List<SceneBeat>,
    aspectFormat: AspectFormat,
    inRenderCaptionsWereBaked: Boolean,
    onVideoUpdated: (Uri, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Pin the original clean rendered MP4 for this studio session so burning captions
    // (which updates exportedVideoUri via onVideoUpdated) never wipes edited cues or
    // causes double-captions if the user tweaks cues and burns again.
    val sourceVideoUri = remember { videoUri }

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeVideoUri by remember { mutableStateOf(videoUri) }
    var captionsBurned by remember { mutableStateOf(false) }
    var previewBurnedResult by remember { mutableStateOf(false) }

    // --- Auto-Caption State ---
    var cues by remember {
        mutableStateOf(PostRenderAutoCaptionEngine.buildInitialCuesFromScenes(scenes))
    }
    val captionPrefs = remember(context) {
        context.getSharedPreferences("smotion_post_caption_prefs", android.content.Context.MODE_PRIVATE)
    }
    var selectedStyle by remember {
        val savedName = captionPrefs.getString("style", PostCaptionStyle.SHORTS_YELLOW.name)
        val parsed = PostCaptionStyle.entries.firstOrNull { it.name == savedName } ?: PostCaptionStyle.SHORTS_YELLOW
        mutableStateOf(parsed)
    }
    var verticalPosition by remember {
        mutableFloatStateOf(captionPrefs.getFloat("vertical_pos", 0.78f).coerceIn(0.18f, 0.86f))
    }
    var captionSizeScale by remember {
        mutableFloatStateOf(captionPrefs.getFloat("size_scale", 1.0f).coerceIn(0.55f, 1.60f))
    }
    var highlightActiveWord by remember {
        mutableStateOf(captionPrefs.getBoolean("highlight_word", true))
    }
    var wordsPerCue by remember {
        mutableIntStateOf(captionPrefs.getInt("words_per_cue", 4).coerceIn(3, 5))
    }
    LaunchedEffect(selectedStyle, verticalPosition, captionSizeScale, highlightActiveWord, wordsPerCue) {
        captionPrefs.edit()
            .putString("style", selectedStyle.name)
            .putFloat("vertical_pos", verticalPosition)
            .putFloat("size_scale", captionSizeScale)
            .putBoolean("highlight_word", highlightActiveWord)
            .putInt("words_per_cue", wordsPerCue)
            .apply()
    }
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

    // --- Inline Preview Playback State ---
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPositionMs by remember { mutableLongStateOf(0L) }
    var previewDurationMs by remember { mutableLongStateOf(1_000L) }

    LaunchedEffect(isPreviewPlaying, videoViewRef, selectedTab) {
        if (selectedTab != 0) {
            runCatching { videoViewRef?.pause() }
            isPreviewPlaying = false
            return@LaunchedEffect
        }
        while (isPreviewPlaying) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    previewPositionMs = vv.currentPosition.toLong().coerceAtLeast(0L)
                    if (vv.duration > 0) previewDurationMs = vv.duration.toLong()
                    if (!vv.isPlaying) isPreviewPlaying = false
                }
            }
            delay(55L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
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

    val metadataPack = remember(projectTitle, scriptText, scenes, channelName, aspectFormat) {
        com.sarim.smotion.ai.VoxDirectorPlaybook.generateYouTubeMetadataPack(
            projectTitle = projectTitle,
            scriptText = scriptText,
            scenes = scenes,
            channelName = channelName,
            isVerticalShorts = aspectFormat == AspectFormat.VERTICAL_9_16
        )
    }
    var ytTitle by remember { mutableStateOf(defaultTitle) }
    var ytDescription by remember { mutableStateOf(defaultDesc) }
    var ytTags by remember { mutableStateOf(defaultTags) }
    var ytPrivacy by remember { mutableStateOf(YouTubePrivacy.UNLISTED) }
    var ytMadeForKids by remember { mutableStateOf(false) }

    // Custom Thumbnail + Schedule Publish
    var thumbnailUri by remember { mutableStateOf<Uri?>(null) }
    val thumbnailPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) thumbnailUri = uri
    }
    val defaultTomorrowDate = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    var scheduleEnabled by remember { mutableStateOf(false) }
    var scheduleDateYmd by remember { mutableStateOf(defaultTomorrowDate) }
    var scheduleTimeHm by remember { mutableStateOf("18:00") }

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

    // Refresh OAuth inputs automatically when Google PKCE browser login completes!
    LaunchedEffect(Unit) {
        YouTubeDirectUploader.oauthEvents.collect { msg ->
            val updated = YouTubeDirectUploader.loadOAuthConfig(context)
            savedOAuth = updated
            accessTokenInput = updated.accessToken
            refreshTokenInput = updated.refreshToken
            clientIdInput = updated.clientId
            clientSecretInput = updated.clientSecret
            uploadStatus = msg
            if (updated.hasAnyCredential()) {
                showApiSettings = false
            }
        }
    }

    val isBusy = isTranscribing || isBurning || isUploading

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                                        context.startActivity(Intent.createChooser(playIntent, "External Video Player"))
                                    }
                                },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in External Player")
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
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        runCatching { videoViewRef?.pause() }
                                        isPreviewPlaying = false
                                        isBurning = true
                                        captionProgress = 0.05f
                                        captionStatus = "Burning ${cues.size} edited captions onto MP4 on GPU..."
                                        scope.launch {
                                            val res = Media3GpuExportPipeline.burnCaptionsWithMedia3Gpu(
                                                context = context,
                                                inputUri = sourceVideoUri,
                                                projectTitle = projectTitle,
                                                cues = cues,
                                                style = selectedStyle,
                                                verticalPosition = verticalPosition,
                                                captionSizeScale = captionSizeScale,
                                                highlightActiveWord = highlightActiveWord,
                                                onProgress = { p -> captionProgress = p }
                                            )
                                            isBurning = false
                                            if (res.success && res.savedUri != null) {
                                                activeVideoUri = res.savedUri
                                                captionsBurned = true
                                                previewBurnedResult = true
                                                previewPositionMs = 0L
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
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
            ) { innerPadding ->
                if (selectedTab == 0) {
                    AutoCaptionStudioTab(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        previewUri = if (previewBurnedResult && captionsBurned) activeVideoUri else sourceVideoUri,
                        showingBurnedMp4 = previewBurnedResult && captionsBurned,
                        onTogglePreviewSource = {
                            runCatching { videoViewRef?.pause() }
                            isPreviewPlaying = false
                            previewPositionMs = 0L
                            previewBurnedResult = !previewBurnedResult
                        },
                        aspectFormat = aspectFormat,
                        cues = cues,
                        selectedStyle = selectedStyle,
                        verticalPosition = verticalPosition,
                        captionSizeScale = captionSizeScale,
                        highlightActiveWord = highlightActiveWord,
                        wordsPerCue = wordsPerCue,
                        inRenderCaptionsWereBaked = inRenderCaptionsWereBaked,
                        isBusy = isBusy,
                        isTranscribing = isTranscribing,
                        isBurning = isBurning,
                        progress = captionProgress,
                        statusText = captionStatus,
                        captionsBurned = captionsBurned,
                        isPreviewPlaying = isPreviewPlaying,
                        previewPositionMs = previewPositionMs,
                        previewDurationMs = previewDurationMs,
                        onVideoViewReady = { vv -> videoViewRef = vv },
                        onPreviewPrepared = { durMs ->
                            previewDurationMs = durMs.coerceAtLeast(1_000L)
                        },
                        onPreviewCompleted = { isPreviewPlaying = false },
                        onTogglePlay = {
                            val vv = videoViewRef
                            if (vv != null) {
                                if (isPreviewPlaying) {
                                    runCatching { vv.pause() }
                                    isPreviewPlaying = false
                                } else {
                                    runCatching {
                                        if (previewPositionMs >= previewDurationMs - 150L) {
                                            vv.seekTo(0)
                                            previewPositionMs = 0L
                                        }
                                        vv.start()
                                    }
                                    isPreviewPlaying = true
                                }
                            }
                        },
                        onSeekToMs = { targetMs ->
                            val clamped = targetMs.coerceIn(0L, previewDurationMs)
                            previewPositionMs = clamped
                            runCatching { videoViewRef?.seekTo(clamped.toInt()) }
                        },
                        onTapCueSeek = { cue ->
                            val target = cue.startMs.coerceIn(0L, previewDurationMs)
                            previewPositionMs = target
                            runCatching {
                                videoViewRef?.seekTo(target.toInt())
                                videoViewRef?.start()
                            }
                            isPreviewPlaying = true
                        },
                        onWordsPerCueChange = { wordsPerCue = it },
                        onStyleChange = { selectedStyle = it },
                        onVerticalPosChange = { verticalPosition = it },
                        onCaptionSizeScaleChange = { captionSizeScale = it },
                        onHighlightWordChange = { highlightActiveWord = it },
                        onRunAsr = {
                            runCatching { videoViewRef?.pause() }
                            isPreviewPlaying = false
                            isTranscribing = true
                            captionProgress = 0.02f
                            captionStatus = "Starting Sherpa-ONNX offline speech recognition..."
                            scope.launch {
                                val res = PostRenderAutoCaptionEngine.transcribeRenderedVideo(
                                    context = context,
                                    videoUri = sourceVideoUri,
                                    cleanVoiceoverUri = cleanVoiceoverUri,
                                    scenes = scenes,
                                    voiceoverOffsetMs = voiceoverOffsetMs,
                                    wordsPerCue = wordsPerCue,
                                    onProgress = { p, msg ->
                                        captionProgress = p
                                        captionStatus = msg
                                    }
                                )
                                isTranscribing = false
                                if (res.cues.isNotEmpty()) {
                                    cues = res.cues
                                    captionStatus = "${res.engineLabel}: generated ${res.cues.size} synced caption cues. Tap any cue to preview!"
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
                            val newCue = PostRenderAutoCaptionEngine.syncWordsWithEditedText(
                                EditableCaptionCue(
                                    startMs = lastEnd + 100L,
                                    endMs = lastEnd + 1600L,
                                    text = "New caption"
                                ),
                                "New caption"
                            )
                            cues = cues + newCue
                        },
                        onUpdateCue = { idx, updated ->
                            cues = cues.toMutableList().also { it[idx] = updated }
                        },
                        onSplitCue = { idx ->
                            val target = cues.getOrNull(idx)
                            if (target != null) {
                                val (firstCue, secondCue) = PostRenderAutoCaptionEngine.splitCue(target)
                                val list = cues.toMutableList()
                                list[idx] = firstCue
                                list.add(idx + 1, secondCue)
                                cues = list
                            }
                        },
                        onShiftAllCues = { deltaMs ->
                            cues = PostRenderAutoCaptionEngine.shiftAllCues(cues, deltaMs)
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
                        metadataPack = metadataPack,
                        onAutoFillSeo = {
                            ytDescription = metadataPack.description
                            ytTags = metadataPack.tagsCsv
                            uploadStatus = "Filled SEO description, chapters & ${metadataPack.domainLabel} tags!"
                        },
                        title = ytTitle,
                        description = ytDescription,
                        tags = ytTags,
                        privacy = ytPrivacy,
                        madeForKids = ytMadeForKids,
                        thumbnailUri = thumbnailUri,
                        scheduleEnabled = scheduleEnabled,
                        scheduleDateYmd = scheduleDateYmd,
                        scheduleTimeHm = scheduleTimeHm,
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
                        onPickThumbnail = { thumbnailPicker.launch("image/*") },
                        onClearThumbnail = { thumbnailUri = null },
                        onScheduleToggle = { scheduleEnabled = it },
                        onScheduleDateChange = { scheduleDateYmd = it },
                        onScheduleTimeChange = { scheduleTimeHm = it },
                        onToggleApiSettings = { showApiSettings = !showApiSettings },
                        onAccessTokenChange = { accessTokenInput = it },
                        onRefreshTokenChange = { refreshTokenInput = it },
                        onClientIdChange = { clientIdInput = it },
                        onClientSecretChange = { clientSecretInput = it },
                        onStartGoogleSignIn = {
                            val (_, msg) = YouTubeDirectUploader.startGoogleOAuthLogin(
                                context = context,
                                clientId = clientIdInput,
                                clientSecret = clientSecretInput
                            )
                            uploadStatus = msg
                        },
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
                            val (publishAtIso, scheduleErr) = if (scheduleEnabled) {
                                YouTubeDirectUploader.parseLocalScheduleToUtcIso(
                                    scheduleDateYmd,
                                    scheduleTimeHm
                                )
                            } else {
                                null to null
                            }
                            if (scheduleEnabled && scheduleErr != null) {
                                uploadStatus = scheduleErr
                            } else {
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
                                        publishAtIso = publishAtIso,
                                        thumbnailUri = thumbnailUri,
                                        onProgress = { p, msg ->
                                            uploadProgress = p
                                            uploadStatus = msg
                                        }
                                    )
                                    isUploading = false
                                    uploadStatus = res.message
                                    uploadedWatchUrl = res.watchUrl
                                }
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
    previewUri: Uri,
    showingBurnedMp4: Boolean,
    onTogglePreviewSource: () -> Unit,
    aspectFormat: AspectFormat,
    cues: List<EditableCaptionCue>,
    selectedStyle: PostCaptionStyle,
    verticalPosition: Float,
    captionSizeScale: Float,
    highlightActiveWord: Boolean,
    wordsPerCue: Int,
    inRenderCaptionsWereBaked: Boolean,
    isBusy: Boolean,
    isTranscribing: Boolean,
    isBurning: Boolean,
    progress: Float,
    statusText: String,
    captionsBurned: Boolean,
    isPreviewPlaying: Boolean,
    previewPositionMs: Long,
    previewDurationMs: Long,
    onVideoViewReady: (VideoView) -> Unit,
    onPreviewPrepared: (Long) -> Unit,
    onPreviewCompleted: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onTapCueSeek: (EditableCaptionCue) -> Unit,
    onWordsPerCueChange: (Int) -> Unit,
    onStyleChange: (PostCaptionStyle) -> Unit,
    onVerticalPosChange: (Float) -> Unit,
    onCaptionSizeScaleChange: (Float) -> Unit,
    onHighlightWordChange: (Boolean) -> Unit,
    onRunAsr: () -> Unit,
    onSaveSrt: () -> Unit,
    onAddCue: () -> Unit,
    onUpdateCue: (Int, EditableCaptionCue) -> Unit,
    onSplitCue: (Int) -> Unit,
    onShiftAllCues: (Long) -> Unit,
    onDeleteCue: (Int) -> Unit
) {
    val activeCue = remember(cues, previewPositionMs) {
        cues.firstOrNull { previewPositionMs in it.startMs..it.endMs }
    }
    val activeWordIdx = remember(activeCue, previewPositionMs, highlightActiveWord) {
        if (activeCue != null && highlightActiveWord) {
            PostRenderAutoCaptionEngine.resolveActiveWordIndex(activeCue, previewPositionMs)
        } else {
            -1
        }
    }

    var showVideoPreview by remember { mutableStateOf(true) }

    Column(modifier = modifier) {
        // Pinned Inline Video Preview ABOVE LazyColumn (prevents SurfaceView scroll clipping!)
        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showVideoPreview) {
                    val previewModifier = if (aspectFormat == AspectFormat.VERTICAL_9_16) {
                        Modifier
                            .height(210.dp)
                            .aspectRatio(9f / 16f)
                            .align(Alignment.CenterHorizontally)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    }

                    BoxWithConstraints(
                        modifier = previewModifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                            .clickable(enabled = !isBusy) { onTogglePlay() }
                    ) {
                        val boxWidth = maxWidth
                        val boxHeight = maxHeight
                        key(previewUri) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(previewUri)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = false
                                            onPreviewPrepared(mp.duration.toLong())
                                            seekTo(1)
                                        }
                                        setOnCompletionListener {
                                            onPreviewCompleted()
                                        }
                                        onVideoViewReady(this)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Hide draft Compose overlay when previewing the real GPU-burned MP4!
                        if (!showingBurnedMp4 && activeCue != null && activeCue.text.isNotBlank()) {
                            val estChipHeight = 36.dp * captionSizeScale.coerceIn(0.8f, 1.45f)
                            val topOffset = (boxHeight * verticalPosition - estChipHeight * 0.55f)
                                .coerceIn(6.dp, (boxHeight - estChipHeight - 6.dp).coerceAtLeast(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = topOffset, start = 6.dp, end = 6.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                LiveCaptionPreviewChip(
                                    cue = activeCue,
                                    activeWordIdx = activeWordIdx,
                                    style = selectedStyle,
                                    highlightActiveWord = highlightActiveWord,
                                    captionSizeScale = captionSizeScale,
                                    maxBoxWidth = boxWidth
                                )
                            }
                        }
                    }
                }

                // Play/Pause + Scrubber + Collapse Preview toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onTogglePlay, enabled = !isBusy, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPreviewPlaying) "Pause" else "Play"
                        )
                    }
                    Text(
                        PostRenderAutoCaptionEngine.formatTimeShort(previewPositionMs),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(42.dp)
                    )
                    Slider(
                        value = previewPositionMs.toFloat().coerceIn(0f, previewDurationMs.toFloat()),
                        onValueChange = { onSeekToMs(it.toLong()) },
                        valueRange = 0f..previewDurationMs.toFloat().coerceAtLeast(1000f),
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                    if (captionsBurned) {
                        TextButton(
                            onClick = onTogglePreviewSource,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                if (showingBurnedMp4) "Burned" else "Draft",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TextButton(
                        onClick = { showVideoPreview = !showVideoPreview },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text(if (showVideoPreview) "Hide" else "Preview", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Double-caption guard warning banner
            if (inRenderCaptionsWereBaked) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x33FFB300),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "In-render captions were ON during export. Burning captions here will layer on top of them—turn on 'Render Clean for Post-Render Captions' on the Export screen to avoid double subtitles.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

        // Sherpa-ONNX ASR Controls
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

        // Caption Style, Karaoke Toggle & Position
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Burn-In Caption Style & Karaoke Highlight", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Active Word-by-Word Karaoke Highlight", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Switch(
                            checked = highlightActiveWord,
                            onCheckedChange = onHighlightWordChange,
                            enabled = !isBusy
                        )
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Caption Size: ${(captionSizeScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(116.dp)
                        )
                        Slider(
                            value = captionSizeScale,
                            onValueChange = onCaptionSizeScaleChange,
                            valueRange = 0.55f..1.60f,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Edit Captions (${cues.size} cues • Tap time to seek)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onAddCue, enabled = !isBusy) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Cue")
                    }
                }
                if (cues.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Shift All:", style = MaterialTheme.typography.labelSmall)
                        OutlinedButton(
                            onClick = { onShiftAllCues(-200L) },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) { Text("-0.2s", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { onShiftAllCues(200L) },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) { Text("+0.2s", style = MaterialTheme.typography.labelSmall) }
                    }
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
                val isCurrentlyPlaying = activeCue?.id == cue.id
                CaptionCueEditorCard(
                    index = idx,
                    cue = cue,
                    isActive = isCurrentlyPlaying,
                    enabled = !isBusy,
                    onSeekHere = { onTapCueSeek(cue) },
                    onUpdate = { onUpdateCue(idx, it) },
                    onSplit = { onSplitCue(idx) },
                    onDelete = { onDeleteCue(idx) }
                )
            }
        }
        }
    }
}

@Composable
private fun LiveCaptionPreviewChip(
    cue: EditableCaptionCue,
    activeWordIdx: Int,
    style: PostCaptionStyle,
    highlightActiveWord: Boolean,
    captionSizeScale: Float,
    maxBoxWidth: Dp
) {
    val words = cue.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return
    val upper = style == PostCaptionStyle.SHORTS_YELLOW || style == PostCaptionStyle.COMIC_BOLD
    val displayWords = words.map { if (upper) it.uppercase() else it }
    val baseColor = when {
        highlightActiveWord && style == PostCaptionStyle.SHORTS_YELLOW -> Color.White
        style == PostCaptionStyle.SHORTS_YELLOW -> Color(0xFFFFE600)
        else -> Color.White
    }
    val activeColor = when (style) {
        PostCaptionStyle.SHORTS_YELLOW -> Color(0xFFFFE600)
        PostCaptionStyle.COMIC_BOLD -> Color(0xFFFFD600)
        PostCaptionStyle.DARK_PILL -> Color(0xFF00FF88)
        PostCaptionStyle.MINIMAL_WHITE -> Color(0xFFFFE600)
    }

    // Wrap strictly on word boundaries (max 2 balanced lines) so a single word is NEVER split mid-word.
    val availWidthDp = (maxBoxWidth.value - 22f).coerceAtLeast(64f)
    val styleRatio = when (style) {
        PostCaptionStyle.SHORTS_YELLOW -> 0.088f
        PostCaptionStyle.COMIC_BOLD -> 0.080f
        PostCaptionStyle.DARK_PILL -> 0.074f
        PostCaptionStyle.MINIMAL_WHITE -> 0.078f
    }
    val desiredSp = (maxBoxWidth.value * styleRatio * captionSizeScale.coerceIn(0.55f, 1.60f)).coerceIn(6.5f, 22f)
    val charWidthFactor = if (upper) 0.68f else 0.58f

    val wrappedLines: List<List<Int>> = remember(displayWords, availWidthDp, desiredSp) {
        val allIndices = displayWords.indices.toList()
        val totalChars = displayWords.sumOf { it.length } + (displayWords.size - 1).coerceAtLeast(0)
        if (displayWords.size <= 1 || totalChars * desiredSp * charWidthFactor <= availWidthDp * 0.94f) {
            listOf(allIndices)
        } else {
            var bestSplit = 1
            var bestMaxLen = Int.MAX_VALUE
            for (split in 1 until displayWords.size) {
                val leftLen = (0 until split).sumOf { displayWords[it].length } + (split - 1).coerceAtLeast(0)
                val rightLen = (split until displayWords.size).sumOf { displayWords[it].length } +
                    (displayWords.size - split - 1).coerceAtLeast(0)
                val maxLen = maxOf(leftLen, rightLen)
                if (maxLen < bestMaxLen) {
                    bestMaxLen = maxLen
                    bestSplit = split
                }
            }
            listOf((0 until bestSplit).toList(), (bestSplit until displayWords.size).toList())
        }
    }

    val widestLineChars = wrappedLines.maxOfOrNull { line ->
        line.sumOf { displayWords[it].length } + (line.size - 1).coerceAtLeast(0)
    }?.coerceAtLeast(1) ?: 1
    val longestWordChars = displayWords.maxOf { it.length }.coerceAtLeast(1)
    val maxAllowedSpForLine = (availWidthDp * 0.94f) / (widestLineChars * charWidthFactor)
    val maxAllowedSpForWord = (availWidthDp * 0.92f) / (longestWordChars * charWidthFactor * 1.10f)
    val baseSp = minOf(desiredSp, maxAllowedSpForLine, maxAllowedSpForWord).coerceIn(6.0f, 22f)
    val activeSp = (baseSp * 1.10f).coerceAtMost(24f)

    val boxModifier = when (style) {
        PostCaptionStyle.COMIC_BOLD -> Modifier
            .background(Color(0xE810121C), RoundedCornerShape(6.dp))
            .border(1.5.dp, Color(0xFFFFD600), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
        PostCaptionStyle.DARK_PILL -> Modifier
            .background(Color(0xC60C0E16), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
        else -> Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    }

    Box(modifier = boxModifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            wrappedLines.forEach { lineIndices ->
                val lineAnnotated = buildAnnotatedString {
                    lineIndices.forEachIndexed { pos, wordIdx ->
                        val isAct = highlightActiveWord && wordIdx == activeWordIdx
                        withStyle(
                            SpanStyle(
                                color = if (isAct) activeColor else baseColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isAct) activeSp.sp else baseSp.sp
                            )
                        ) {
                            append(displayWords[wordIdx])
                        }
                        if (pos < lineIndices.lastIndex) append(" ")
                    }
                }
                Text(
                    text = lineAnnotated,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    style = TextStyle(
                        lineHeight = (activeSp * 1.15f).sp,
                        shadow = Shadow(color = Color.Black, offset = Offset(1.5f, 1.5f), blurRadius = 4f)
                    )
                )
            }
        }
    }
}

@Composable
private fun CaptionCueEditorCard(
    index: Int,
    cue: EditableCaptionCue,
    isActive: Boolean,
    enabled: Boolean,
    onSeekHere: () -> Unit,
    onUpdate: (EditableCaptionCue) -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit
) {
    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = enabled) { onSeekHere() }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Jump to cue",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "#${index + 1}  ${PostRenderAutoCaptionEngine.formatTimeShort(cue.startMs)} → ${PostRenderAutoCaptionEngine.formatTimeShort(cue.endMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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
                onValueChange = { newText ->
                    onUpdate(PostRenderAutoCaptionEngine.syncWordsWithEditedText(cue, newText))
                },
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
                            onUpdate(PostRenderAutoCaptionEngine.rescaleCueWords(cue, newStart, cue.endMs))
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("-0.1s", style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = {
                            val newStart = (cue.startMs + 100L).coerceAtMost((cue.endMs - 200L).coerceAtLeast(0L))
                            onUpdate(PostRenderAutoCaptionEngine.rescaleCueWords(cue, newStart, cue.endMs))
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
                            onUpdate(PostRenderAutoCaptionEngine.rescaleCueWords(cue, cue.startMs, newEnd))
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) { Text("-0.1s", style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = {
                            onUpdate(PostRenderAutoCaptionEngine.rescaleCueWords(cue, cue.startMs, cue.endMs + 100L))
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
    metadataPack: com.sarim.smotion.ai.VoxDirectorPlaybook.YouTubeMetadataPack,
    onAutoFillSeo: () -> Unit,
    title: String,
    description: String,
    tags: String,
    privacy: YouTubePrivacy,
    madeForKids: Boolean,
    thumbnailUri: Uri?,
    scheduleEnabled: Boolean,
    scheduleDateYmd: String,
    scheduleTimeHm: String,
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
    onPickThumbnail: () -> Unit,
    onClearThumbnail: () -> Unit,
    onScheduleToggle: (Boolean) -> Unit,
    onScheduleDateChange: (String) -> Unit,
    onScheduleTimeChange: (String) -> Unit,
    onToggleApiSettings: () -> Unit,
    onAccessTokenChange: (String) -> Unit,
    onRefreshTokenChange: (String) -> Unit,
    onClientIdChange: (String) -> Unit,
    onClientSecretChange: (String) -> Unit,
    onStartGoogleSignIn: () -> Unit,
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

        // Video Metadata + Thumbnail + Schedule Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Video Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = onAutoFillSeo,
                        enabled = !isUploading,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("1-Tap Fill SEO & Tags", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (metadataPack.hookTitles.isNotEmpty()) {
                    Text(
                        "Playbook Hook Titles (${metadataPack.domainLabel} • Tap to use):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        metadataPack.hookTitles.forEach { hookTitle ->
                            FilterChip(
                                selected = title == hookTitle,
                                onClick = { onTitleChange(hookTitle) },
                                enabled = !isUploading,
                                label = {
                                    Text(
                                        hookTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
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

                // Custom Thumbnail Picker (YouTube Data API thumbnails.set)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickThumbnail,
                        enabled = !isUploading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (thumbnailUri != null) "Custom Thumbnail Selected" else "Pick Custom Thumbnail (Optional)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (thumbnailUri != null) {
                        IconButton(onClick = onClearThumbnail, enabled = !isUploading) {
                            Icon(Icons.Default.Close, contentDescription = "Remove Thumbnail")
                        }
                    }
                }

                // Schedule Publish Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Schedule Publish Time", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = scheduleEnabled, onCheckedChange = onScheduleToggle, enabled = !isUploading)
                }

                if (scheduleEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = scheduleDateYmd,
                            onValueChange = onScheduleDateChange,
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = scheduleTimeHm,
                            onValueChange = onScheduleTimeChange,
                            label = { Text("Local Time (HH:MM)") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "Scheduled uploads are automatically set to Private until your chosen time.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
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

        // Option 1: 1-Tap Instant Upload via YouTube App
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

        // Option 2: Direct API v3 Channel Upload with 1-Tap Google PKCE Login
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
                    "Uploads directly to your channel (with custom thumbnail & schedule) via YouTube Data API v3.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showApiSettings) {
                    OutlinedTextField(
                        value = clientId,
                        onValueChange = onClientIdChange,
                        label = { Text("Google OAuth Client ID (Android/Desktop)") },
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = onStartGoogleSignIn,
                        enabled = !isUploading && clientId.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("1-Tap Sign in with Google (PKCE)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Redirect URI: ${YouTubeDirectUploader.OAUTH_REDIRECT_URI} — or paste tokens manually below:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = accessToken,
                        onValueChange = onAccessTokenChange,
                        label = { Text("OAuth Access Token (Auto-filled by Sign-In)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = refreshToken,
                        onValueChange = onRefreshTokenChange,
                        label = { Text("OAuth Refresh Token (Auto-renews)") },
                        visualTransformation = PasswordVisualTransformation(),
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
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Uploaded Video on YouTube")
                        }
                    }
                }
            }
        }
    }
}
