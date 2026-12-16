package com.sarim.smotion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sarim.smotion.ai.VoxDirectorPlaybook
import com.sarim.smotion.model.AssetAnimationStyle
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.DirectorLesson
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.VoxGraphicOverlay

private data class PlaybookFeatureSection(
    val title: String,
    val badge: String,
    val summary: String,
    val highlights: List<String>
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybookStudioDialog(
    scenes: List<SceneBeat>,
    scriptText: String,
    selectedMode: VoxDirectorPlaybook.PlaybookDirectorMode,
    lessons: List<DirectorLesson>,
    onSelectMode: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit,
    onApplyPlaybookToTimeline: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit,
    onAuditAndAutoFixAll: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit,
    onJumpToScene: (Int) -> Unit,
    onAddRule: (String) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var featureSearch by remember { mutableStateOf("") }
    var newRuleDraft by remember { mutableStateOf("") }

    val auditReport = remember(scenes, scriptText) {
        VoxDirectorPlaybook.auditTimelineWithPlaybook(scenes, scriptText)
    }

    val featureCatalog = remember {
        listOf(
            PlaybookFeatureSection(
                title = "Master Motion-Graphics Playbook v15.4",
                badge = "6 MODES • 9 DOMAINS",
                summary = "Whole-script semantic intelligence that classifies your genre, emotional pacing arc, and narrative intent before directing every scene.",
                highlights = listOf(
                    "6 Director Modes: Auto-Smart, Viral Shorts Hyper, Comic & Action Pro, Vox Deep-Dive, Mystery Noir, Cinematic AE 30fps",
                    "9 Script Domains: Historical Mystery, Mythology, Deep Science, Psychology, Geopolitics/Finance, Tech/AI, Comics/Superheroes, True Crime, General Doc",
                    "2-Scene Anti-Repetition Memory: blocks back-to-back repeats AND A-B-A-B ping-pong across motion, transitions, camera, and SFX",
                    "7-Stage Pacing Arc: 0-3s Hook -> Setup -> Escalation -> Mid Re-Hook -> Twist -> Climax -> Loopable Payoff"
                )
            ),
            PlaybookFeatureSection(
                title = "Motion Presets & Per-Asset Choreography",
                badge = "${MotionPreset.entries.size} MOTIONS • ${AssetAnimationStyle.entries.size} ASSET FX",
                summary = "Every hero cutout and prop/GIF gets its own staggered entrance animation (170-330ms delay) with zero duplicates per scene.",
                highlights = listOf(
                    "Paper & Documentary: 3D Paper Unfold, Kraft Envelope, Pop-Up Book, Origami Diamond, Pull-Tab, Crumpled Paper, Ink Bleed, 3D Grid Shatter",
                    "Per-Asset Choreography: Slap Down, Peel Slide, Elastic Pop, Stamp Slam, 3D Card Flip, Pendulum Swing, Float Breathe, Orbit Sway, Impact Shake, Whip Zoom, Heartbeat Pulse, Spin-In",
                    "Clean Clutter Cap: keeps 1 hero cutout + 1 animated prop + max 1 editorial overlay & 2-3 complementary FX per 9:16 frame"
                )
            ),
            PlaybookFeatureSection(
                title = "Transitions & Camera Cinematography",
                badge = "${SceneTransitionType.entries.size} TRANSITIONS • ${CameraMotionPreset.entries.size} CAMERAS",
                summary = "Script-meaning transitions paired with 3D parallax camera motion and guided comic panel pans.",
                highlights = listOf(
                    "13 Torn-Paper Transitions: Center Rip, Collage Burst, Multi-Strip, Diagonal Tear, Vertical Curtain, Page Peel, Pinhole Tear, Tape Unpeel, Burnt Parchment",
                    "4 Pro After-Effects Transitions: Anamorphic Light Leak, Radial Spin-Zoom Blur, Light Sweep Wipe, Whip-Pan Motion Blur",
                    "Camera Engine: Zoom In, Zoom Out, Pan L->R, Pan R->L, Static Lock (auto-locked on maps/charts/boards for crisp legibility)"
                )
            ),
            PlaybookFeatureSection(
                title = "Editorial, Science, Tech & Comic Overlays",
                badge = "${VoxGraphicOverlay.entries.size} OVERLAYS",
                summary = "Domain-gated motion graphics that never leak science diagrams into comics or paper FX into superhero scenes.",
                highlights = listOf(
                    "Documentary & Data: Rolling Stat Counter, Bar/Line/Donut Charts, World Map Route, Geo Flight Path, History Timeline, Academic Paper Highlight, Verdict Stamp",
                    "Tech, Finance & Social: Live Typing Code Terminal, 3D Phone/Browser Cursor Zoom, Finance Candlestick Ticker, Social Post Card (X/Reddit), Chat Bubble Thread",
                    "Mystery & True Crime: CIA Redaction Censor, Red-String Detective Board, Magnifier Loupe, Claim vs Evidence Matrix",
                    "Comic & Superhero: Guided 3-Panel Zoom (with R->L Manga toggle), Comic Speech Bubble (draggable/resizable), Action Pop (BAM/ZAP), Hero Power Grid, Comic vs Movie Split, Multiverse Branch"
                )
            ),
            PlaybookFeatureSection(
                title = "Boards, Science Diagrams, Particles & VFX",
                badge = "${BoardSurface.entries.size - 1} BOARDS • ${ScienceDiagramType.entries.size - 1} DIAGRAMS",
                summary = "Live handwriting boards, 3b1b-style animated physics/math visuals, and clutter-free atmospheric particles.",
                highlights = listOf(
                    "4 Writing Surfaces: Green Blackboard, Lab Whiteboard, Blueprint Grid, Archival Notebook",
                    "8 Animated Science Diagrams: Orbit & Gravity, Atom Particles, DNA Double Helix, Wave Oscilloscope, Cause->Effect Flow, 2D Graph, Equation Morph, Vector Field",
                    "${SceneParticlePreset.entries.size - 2} Particles & ${SceneVfxPreset.entries.size - 2} VFX Shaders: Kirby Krackle, Comic Speedlines, Rain/Lightning, Fire Embers, Space Starfield, Digital Data Rain, Floating Currency, Divine God-Rays + ${CinemaColorGrade.entries.size} Cinema Color Grades"
                )
            ),
            PlaybookFeatureSection(
                title = "Synthesized SFX, Neural Voice & Auto-BGM",
                badge = "${SceneSfxCue.entries.size - 2} SFX CUES • KOKORO-82M TTS",
                summary = "Zero-copyright on-device audio pipeline with procedural foley, neural voiceover, and mood-matched background music.",
                highlights = listOf(
                    "Offline Kokoro-82M Neural TTS with emotion-adaptive pacing and forced word-level alignment",
                    "29 Foley & Comic SFX: Paper Rip, Typewriter Ding, Dramatic Boom, Clock Ticking, Tense Heartbeat, Comic Punch Impact, Laser Blast, Glitch Static, Reveal Chord",
                    "Auto-BGM Synth Engine: matches domain mood (Curious Science, Mystery Pulse, Finance Momentum, Gaming/Anime Hype, Chill Lofi)"
                )
            ),
            PlaybookFeatureSection(
                title = "Post-Render Auto-Caption Studio & YouTube Upload",
                badge = "SHERPA-ONNX ASR • MEDIA3 GPU • YT API",
                summary = "Complete post-render finishing studio with offline speech recognition, live karaoke preview, and direct YouTube publishing.",
                highlights = listOf(
                    "Sherpa-ONNX Zipformer GigaSpeech (int8) offline ASR — prioritizes clean isolated voiceover track for higher word accuracy",
                    "Interactive Caption Editor: inline VideoView karaoke preview, tap-a-cue-to-seek, global ±0.2s sync shift, overlap clamping, smart capitalization, .SRT export",
                    "Media3 Transformer GPU Burn-In with active word-by-word karaoke highlighting + Double-Caption Guard",
                    "Direct YouTube Publish: 1-Tap YouTube App Share OR 1-Tap Google OAuth PKCE Resumable Upload API with Custom Thumbnail & Scheduled Publishing"
                )
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    "Director Playbook Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    "v15.4.0 • ${auditReport.detectedDomain.label} • Score ${auditReport.totalScore}/100 (${auditReport.grade})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close Playbook Studio")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val tabs = listOf(
                    "Modes",
                    "Audit (${auditReport.totalScore})",
                    "Blueprint (${scenes.size})",
                    "Features"
                )
                TabRow(selectedTabIndex = activeTab) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            text = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                when (activeTab) {
                    0 -> PlaybookModesTab(
                        auditReport = auditReport,
                        selectedMode = selectedMode,
                        hasScenes = scenes.isNotEmpty(),
                        onSelectMode = onSelectMode,
                        onApplyPlaybookToTimeline = onApplyPlaybookToTimeline,
                        onAuditAndAutoFixAll = onAuditAndAutoFixAll
                    )
                    1 -> PlaybookAuditTab(
                        auditReport = auditReport,
                        selectedMode = selectedMode,
                        hasScenes = scenes.isNotEmpty(),
                        onAuditAndAutoFixAll = onAuditAndAutoFixAll
                    )
                    2 -> PlaybookBlueprintTab(
                        blueprints = auditReport.blueprints,
                        onJumpToScene = { idx ->
                            onJumpToScene(idx)
                            onDismiss()
                        }
                    )
                    else -> PlaybookFeaturesTab(
                        catalog = featureCatalog,
                        searchQuery = featureSearch,
                        onSearchChange = { featureSearch = it },
                        lessons = lessons,
                        newRuleDraft = newRuleDraft,
                        onNewRuleDraftChange = { newRuleDraft = it },
                        onAddRule = {
                            if (newRuleDraft.isNotBlank()) {
                                onAddRule(newRuleDraft.trim())
                                newRuleDraft = ""
                            }
                        },
                        onDeleteRule = onDeleteRule
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybookModesTab(
    auditReport: VoxDirectorPlaybook.PlaybookAuditReport,
    selectedMode: VoxDirectorPlaybook.PlaybookDirectorMode,
    hasScenes: Boolean,
    onSelectMode: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit,
    onApplyPlaybookToTimeline: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit,
    onAuditAndAutoFixAll: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Live Script Brain Analysis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "${auditReport.domainConfidence}% match",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Text(
                        "Detected Domain: ${auditReport.detectedDomain.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Visual Era: ${auditReport.eraHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InfoPill(
                            text = if (auditReport.allowsScienceDiagrams) "Science Diagrams: ON" else "Science Diagrams: GATED OFF",
                            highlight = auditReport.allowsScienceDiagrams
                        )
                        if (auditReport.timelineYears.isNotEmpty()) {
                            InfoPill(text = "Years: ${auditReport.timelineYears.take(4).joinToString(" → ")}")
                        }
                        if (auditReport.keyEntities.isNotEmpty()) {
                            InfoPill(text = "Entities: ${auditReport.keyEntities.take(3).joinToString(", ")}")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Choose Playbook Director Personality",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(VoxDirectorPlaybook.PlaybookDirectorMode.entries) { mode ->
            val isSelected = mode == selectedMode
            Card(
                onClick = { onSelectMode(mode) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                mode.badge,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        mode.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onApplyPlaybookToTimeline(selectedMode) },
                enabled = hasScenes,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (hasScenes) "Direct Entire Timeline (${selectedMode.label})" else "Build Scenes First to Run Playbook",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onAuditAndAutoFixAll(selectedMode) },
                enabled = hasScenes,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("1-Tap Audit & Auto-Fix Shots + Playbook Upgrade")
            }
        }
    }
}

@Composable
private fun PlaybookAuditTab(
    auditReport: VoxDirectorPlaybook.PlaybookAuditReport,
    selectedMode: VoxDirectorPlaybook.PlaybookDirectorMode,
    hasScenes: Boolean,
    onAuditAndAutoFixAll: (VoxDirectorPlaybook.PlaybookDirectorMode) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val scoreColor = when {
                auditReport.totalScore >= 85 -> Color(0xFF16A34A)
                auditReport.totalScore >= 65 -> Color(0xFFD97706)
                else -> Color(0xFFDC2626)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Playbook Director Score",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "Evaluates Hook Punch, 2-Scene Anti-Repetition, Pacing Rhythm, Genre Consistency, SFX/Emphasis & Assets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = scoreColor.copy(alpha = 0.16f),
                        border = BorderStroke(2.dp, scoreColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${auditReport.totalScore}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = scoreColor
                            )
                            Text(
                                text = "GRADE ${auditReport.grade}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = scoreColor
                            )
                        }
                    }
                }
            }
        }

        items(auditReport.metrics) { metric ->
            val fraction = if (metric.maxScore > 0) metric.score.toFloat() / metric.maxScore.toFloat() else 0f
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(metric.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${metric.score} / ${metric.maxScore}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp)
                    )
                    Text(
                        metric.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                "Actionable Diagnostics (${auditReport.findings.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(auditReport.findings) { finding ->
            val isPass = finding.startsWith("Studio-grade")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isPass) Color(0xFF16A34A).copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isPass) Icons.Default.Verified else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isPass) Color(0xFF16A34A) else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(finding, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (hasScenes) {
            item {
                Button(
                    onClick = { onAuditAndAutoFixAll(selectedMode) },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Fix All & Upgrade Timeline (${selectedMode.badge})", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybookBlueprintTab(
    blueprints: List<VoxDirectorPlaybook.PlaybookSceneBlueprint>,
    onJumpToScene: (Int) -> Unit
) {
    if (blueprints.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "No scenes in timeline yet.",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Generate or import scenes from Setup to inspect the Playbook's scene-by-scene blueprint.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(blueprints, key = { "${it.sceneIndex}_${it.sceneId}" }) { bp ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    "S${bp.sceneIndex + 1}",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    bp.pacingRole.badge,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "${String.format("%.1f", bp.durationSec)}s • E${bp.intensityScore}/10",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { onJumpToScene(bp.sceneIndex) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Edit", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Text(
                        bp.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (bp.linePreview.isNotBlank()) {
                        Text(
                            bp.linePreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        InfoPill(text = "Intent: ${bp.intentLabel}")
                        InfoPill(text = "Motion: ${bp.motionLabel}")
                        InfoPill(text = "Cam: ${bp.cameraLabel}")
                        InfoPill(text = "Cut: ${bp.transitionLabel}")
                        if (bp.overlayLabel != "None") {
                            InfoPill(text = "Overlay: ${bp.overlayLabel}", highlight = true)
                        }
                        InfoPill(text = "SFX: ${bp.sfxLabel}")
                        if (bp.emphasizedWords.isNotBlank()) {
                            InfoPill(text = "Power Words: ${bp.emphasizedWords}", highlight = true)
                        }
                        if (!bp.hasMedia) {
                            InfoPill(text = "Needs Media")
                        }
                    }

                    Text(
                        bp.rationale,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybookFeaturesTab(
    catalog: List<PlaybookFeatureSection>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    lessons: List<DirectorLesson>,
    newRuleDraft: String,
    onNewRuleDraftChange: (String) -> Unit,
    onAddRule: () -> Unit,
    onDeleteRule: (Long) -> Unit
) {
    val q = searchQuery.trim().lowercase()
    val filtered = remember(catalog, q) {
        if (q.isEmpty()) catalog
        else catalog.filter { sec ->
            sec.title.lowercase().contains(q) ||
                sec.badge.lowercase().contains(q) ||
                sec.summary.lowercase().contains(q) ||
                sec.highlights.any { it.lowercase().contains(q) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search Smotion features, overlays, SFX, comic mode, YouTube...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered) { sec ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            sec.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                sec.badge,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        sec.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sec.highlights.forEach { bullet ->
                        Text(
                            "• $bullet",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Inline Custom Playbook Rules (AI Memory)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Your Permanent Playbook Rules (${lessons.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "Add custom channel rules — Smotion injects these into every AI planning & revision pass alongside the built-in v15.4 Playbook.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newRuleDraft,
                            onValueChange = onNewRuleDraftChange,
                            placeholder = { Text("e.g. Never use popping sounds on quiet scenes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onAddRule,
                            enabled = newRuleDraft.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Rule")
                        }
                    }
                    if (lessons.isEmpty()) {
                        Text(
                            "No custom rules saved yet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        lessons.forEach { lesson ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "• ${lesson.ruleText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteRule(lesson.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Rule",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPill(
    text: String,
    highlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
