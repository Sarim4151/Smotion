package com.sarim.smotion.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sarim.smotion.model.AspectFormat
import com.sarim.smotion.model.VoxTheme
import com.sarim.smotion.model.WorkflowStage
import com.sarim.smotion.viewmodel.SmotionUiState
import com.sarim.smotion.viewmodel.SmotionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmotionApp(viewModel: SmotionViewModel) {
    val ui by viewModel.ui.collectAsState()

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importLocalModel(it) } }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importVoiceover(it) } }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.attachImageToCurrentScene(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Smotion", fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = when (ui.stage) {
                                WorkflowStage.SETUP -> "1. Script, Voiceover & Local AI"
                                WorkflowStage.ASSET_QUEUE -> "2. Import Requested Assets"
                                WorkflowStage.REVIEW_AND_RENDER -> "3. Render Vox Video"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ui.errorMessage?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = err,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            when (ui.stage) {
                WorkflowStage.SETUP -> SetupStage(
                    ui = ui,
                    onScriptChange = viewModel::updateScript,
                    onLoadDemo = viewModel::loadDemoScript,
                    onPickModel = { modelPicker.launch(arrayOf("*/*")) },
                    onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    onSelectFormat = viewModel::selectFormat,
                    onSelectTheme = viewModel::selectTheme,
                    onStart = viewModel::analyzeScriptAndStartQueue
                )

                WorkflowStage.ASSET_QUEUE -> AssetQueueStage(
                    ui = ui,
                    onPickImage = { imagePicker.launch("image/*") },
                    onToggleCutout = viewModel::toggleCurrentCutout,
                    onToggleBgRemoval = viewModel::toggleCurrentBgRemoval,
                    onSkip = viewModel::skipCurrentAsset,
                    onBack = { viewModel.goToStage(WorkflowStage.SETUP) }
                )

                WorkflowStage.REVIEW_AND_RENDER -> ReviewRenderStage(
                    ui = ui,
                    onEditSceneAsset = viewModel::jumpToAssetScene,
                    onBackToSetup = { viewModel.goToStage(WorkflowStage.SETUP) },
                    onRender = viewModel::renderFinalVideo
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStage(
    ui: SmotionUiState,
    onScriptChange: (String) -> Unit,
    onLoadDemo: () -> Unit,
    onPickModel: () -> Unit,
    onPickAudio: () -> Unit,
    onSelectFormat: (AspectFormat) -> Unit,
    onSelectTheme: (VoxTheme) -> Unit,
    onStart: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Video Script", fontWeight = FontWeight.Bold)
                TextButton(onClick = onLoadDemo) { Text("Load Demo Script") }
            }
            OutlinedTextField(
                value = ui.scriptText,
                onValueChange = onScriptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                placeholder = {
                    Text("Paste your script here. One sentence per scene works best...")
                }
            )
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Voiceover & Local AI Model", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onPickAudio,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (ui.voiceoverUri != null) "Change Audio" else "Import Voiceover")
                }
                OutlinedButton(
                    onClick = onPickModel,
                    modifier = Modifier.weight(1f),
                    enabled = !ui.isCopyingModel
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (ui.localModelPath != null) "Change Model" else "Import .litertlm")
                }
            }

            if (ui.voiceoverName != null) {
                val sec = (ui.voiceoverDurationMs ?: 0L) / 1000.0
                Text(
                    "Voiceover: ${ui.voiceoverName} (${String.format("%.1f", sec)}s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Text(
                    "Tip: Import an .m4a/.aac voiceover to auto-sync every line and mux audio directly.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (ui.isCopyingModel) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Copying local .litertlm model to private storage...", style = MaterialTheme.typography.bodySmall)
            } else if (ui.localModelName != null) {
                Text(
                    "Local AI Ready: ${ui.localModelName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    "No .litertlm imported yet — built-in offline script analyzer will run automatically.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Format & Vox Collage Style", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = ui.aspectFormat == fmt,
                        onClick = { onSelectFormat(fmt) },
                        label = { Text(fmt.label) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoxTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = ui.theme == theme,
                        onClick = { onSelectTheme(theme) },
                        label = { Text(theme.label) }
                    )
                }
            }
        }
    }

    Button(
        onClick = onStart,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        enabled = !ui.isPlanning && !ui.isCopyingModel
    ) {
        if (ui.isPlanning) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(20.dp).width(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Analyzing Script...")
        } else {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Understand Script & Ask for Assets", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AssetQueueStage(
    ui: SmotionUiState,
    onPickImage: () -> Unit,
    onToggleCutout: (Boolean) -> Unit,
    onToggleBgRemoval: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit
) {
    val scene = ui.scenes.getOrNull(ui.currentAssetIndex) ?: return
    val req = scene.assetRequirement ?: return

    val progress = (ui.currentAssetIndex + 1).toFloat() / ui.scenes.size.coerceAtLeast(1)
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    Text(
        "Scene ${ui.currentAssetIndex + 1} of ${ui.scenes.size} • ${(scene.startMs / 1000.0)}s – ${(scene.endMs / 1000.0)}s",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "NEEDED FOR THIS SCENE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = req.promptToUser,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = ""${scene.line}"",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Vox Torn-Paper Sticker Border")
                Switch(checked = req.useStickerCutout, onCheckedChange = onToggleCutout)
            }
            if (req.useStickerCutout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Strip Solid/White Background")
                    Switch(checked = req.removeLightBackground, onCheckedChange = onToggleBgRemoval)
                }
            }

            Button(
                onClick = onPickImage,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Default.Image, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import Image & Continue", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onBack) { Text("Back to Script") }
                OutlinedButton(onClick = onSkip) {
                    Icon(Icons.Default.SkipNext, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Skip (Text Card)")
                }
            }
        }
    }
}

@Composable
private fun ReviewRenderStage(
    ui: SmotionUiState,
    onEditSceneAsset: (Int) -> Unit,
    onBackToSetup: () -> Unit,
    onRender: () -> Unit
) {
    val context = LocalContext.current

    ui.plannerStatus?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }

    ui.scenes.forEachIndexed { idx, scene ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Scene ${scene.id}: ${scene.headline}",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        scene.line,
                        style = MaterialTheme.typography.bodySmall
                    )
                    val assetState = when {
                        scene.assetRequirement?.importedUri != null -> "Image attached (${scene.animation.label})"
                        else -> "Typography card (${scene.animation.label})"
                    }
                    Text(
                        "${String.format("%.1f", scene.startMs / 1000.0)}s – ${String.format("%.1f", scene.endMs / 1000.0)}s • $assetState",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = { onEditSceneAsset(idx) }) {
                    Text("Edit")
                }
            }
        }
    }

    if (ui.isRendering) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { ui.renderProgress },
                    modifier = Modifier.fillMaxWidth()
                )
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
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Video Saved to Movies/Smotion!", fontWeight = FontWeight.Bold)
                }
                ui.exportedVideoNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Button(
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

    Button(
        onClick = onRender,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        enabled = !ui.isRendering
    ) {
        Icon(Icons.Default.Movie, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            if (ui.isRendering) "Rendering MP4..." else "Combine & Generate Complete Video",
            fontWeight = FontWeight.Bold
        )
    }

    OutlinedButton(
        onClick = onBackToSetup,
        modifier = Modifier.fillMaxWidth(),
        enabled = !ui.isRendering
    ) {
        Text("Back to Script Setup")
    }
}
