package com.sarim.smotion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * v11.2.4 CapCut-Style Visual Multi-Scene Filmstrip Timeline.
 *
 * Shows proportional scene blocks with headlines, duration badges, active highlight, live playhead
 * needle synced across both filmstrip & waveform tracks, smooth auto-scroll to the active scene,
 * exact clip-mapped tap-to-scrub audio waveform, and draggable gold cut handles between scenes.
 */
@Composable
fun VisualTimelineStrip(
    scenes: List<SceneBeat>,
    activeSceneIndex: Int,
    activeSceneProgress: Float,
    waveformBars: List<Float>,
    onSelectScene: (Int) -> Unit,
    onDragBoundary: (boundaryIndex: Int, deltaMs: Long) -> Unit,
    onScrubFraction: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (scenes.isEmpty()) return

    val totalMs = scenes.maxOfOrNull { it.endMs }?.coerceAtLeast(1000L) ?: 1000L
    val dpPerSecond = 26f
    val density = LocalDensity.current
    val pxPerSecond = with(density) { dpPerSecond.dp.toPx() }.coerceAtLeast(1f)
    val scrollState = rememberScrollState()

    val sceneWidths: List<Dp> = scenes.map { sc ->
        val durSec = (sc.endMs - sc.startMs).coerceAtLeast(500L) / 1000f
        (durSec * dpPerSecond).coerceIn(72f, 260f).dp
    }
    val handleWidthDp = 12.dp
    val handleWidthPx = with(density) { handleWidthDp.toPx() }
    val sceneWidthsPx = sceneWidths.map { with(density) { it.toPx() } }

    // Exact X pixel range for every clip so waveform tap-to-scrub & playhead stay 100% synced
    val clipStartPx = FloatArray(scenes.size)
    val clipEndPx = FloatArray(scenes.size)
    var cursorPx = 0f
    for (i in scenes.indices) {
        clipStartPx[i] = cursorPx
        cursorPx += sceneWidthsPx[i]
        clipEndPx[i] = cursorPx
        if (i < scenes.lastIndex) cursorPx += handleWidthPx
    }

    val totalTrackWidthDp = sceneWidths.fold(0.dp) { acc, w -> acc + w } +
        handleWidthDp * (scenes.size - 1).coerceAtLeast(0)

    val safeActiveIdx = activeSceneIndex.coerceIn(0, scenes.lastIndex)
    val activePlayheadPx = clipStartPx[safeActiveIdx] +
        (clipEndPx[safeActiveIdx] - clipStartPx[safeActiveIdx]) * activeSceneProgress.coerceIn(0f, 1f)

    // Smoothly auto-scroll to keep the active scene visible when switching scenes
    LaunchedEffect(activeSceneIndex, scenes.size) {
        val safeIdx = activeSceneIndex.coerceIn(0, scenes.lastIndex)
        var offsetDp = 0.dp
        for (i in 0 until safeIdx) {
            offsetDp += sceneWidths[i] + handleWidthDp
        }
        val targetPx = with(density) { (offsetDp - 36.dp).coerceAtLeast(0.dp).toPx() }.roundToInt()
        scrollState.animateScrollTo(targetPx.coerceIn(0, scrollState.maxValue.coerceAtLeast(0)))
    }

    val sceneAccents = remember {
        listOf(
            Color(0xFFF5B82E), // Vox Gold
            Color(0xFF4CC9F0), // Editorial Cyan
            Color(0xFFEF476F), // Documentary Crimson
            Color(0xFF06D6A0), // Emerald
            Color(0xFFA78BFA), // Violet
            Color(0xFFFB923C)  // Amber
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF10131C),
        border = BorderStroke(1.dp, Color(0xFF283044))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🎞️ Multi-Scene Timeline (${scenes.size} clips • ${formatTimelineSec(totalMs)})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF5B82E)
                )
                Text(
                    text = "Drag ┃ handles to trim",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Track 1: Proportional Scene Filmstrip Clips + Draggable Cut Handles
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(54.dp)
                ) {
                    scenes.forEachIndexed { idx, sc ->
                        val isActive = idx == activeSceneIndex
                        val durMs = (sc.endMs - sc.startMs).coerceAtLeast(500L)
                        val durSec = durMs / 1000.0
                        val accent = sceneAccents[idx % sceneAccents.size]
                        val blockW = sceneWidths[idx]

                        Box(
                            modifier = Modifier
                                .width(blockW)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    when {
                                        sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO && isActive -> Color(0xFF3A2D12)
                                        sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO -> Color(0xFF282012)
                                        isActive -> Color(0xFF232B3E)
                                        else -> Color(0xFF181D2B)
                                    }
                                )
                                .clickable { onSelectScene(idx) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isActive) 4.dp else 2.5.dp)
                                    .background(if (isActive) Color(0xFFF5B82E) else accent.copy(alpha = 0.75f))
                                    .align(Alignment.TopStart)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isIntro = sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
                                    Text(
                                        text = if (isIntro) "★ INTRO" else "S${sc.id}${if (sc.approved) "✓" else ""}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isIntro || isActive) Color(0xFFF5B82E) else Color(0xFFE2E8F0)
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1fs", durSec),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                Text(
                                    text = sc.headline.ifBlank { sc.line }.trim(),
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isActive) Color.White else Color(0xFFCBD5E1)
                                )
                            }

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                if (isActive) {
                                    val needleX = (size.width * activeSceneProgress.coerceIn(0f, 1f))
                                        .coerceIn(2f, size.width - 2f)
                                    drawLine(
                                        color = Color(0xFFEF476F),
                                        start = Offset(needleX, 0f),
                                        end = Offset(needleX, size.height),
                                        strokeWidth = 3f
                                    )
                                    drawCircle(
                                        color = Color(0xFFEF476F),
                                        radius = 4.5f,
                                        center = Offset(needleX, 5f)
                                    )
                                }
                            }
                        }

                        if (idx < scenes.lastIndex) {
                            var pendingDragPx by remember(idx) { mutableFloatStateOf(0f) }
                            Box(
                                modifier = Modifier
                                    .width(handleWidthDp)
                                    .fillMaxHeight()
                                    .pointerInput(idx, pxPerSecond) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { pendingDragPx = 0f },
                                            onDragEnd = { pendingDragPx = 0f },
                                            onDragCancel = { pendingDragPx = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                pendingDragPx += dragAmount
                                                val deltaMs = ((pendingDragPx / pxPerSecond) * 1000f).roundToLong()
                                                if (kotlin.math.abs(deltaMs) >= 120L) {
                                                    onDragBoundary(idx, deltaMs)
                                                    pendingDragPx = 0f
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0xFFF5B82E).copy(alpha = 0.85f))
                                )
                            }
                        }
                    }
                }

                // Track 2: Exact Clip-Mapped Tap-to-Scrub Voiceover Waveform + Synced Playhead
                Box(
                    modifier = Modifier
                        .width(totalTrackWidthDp.coerceAtLeast(240.dp))
                        .height(24.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF141926))
                        .pointerInput(scenes, totalMs) {
                            detectTapGestures { offset ->
                                val tapX = offset.x
                                var mappedMs = ((tapX / size.width.toFloat().coerceAtLeast(1f)) * totalMs).roundToLong()
                                for (i in scenes.indices) {
                                    if (tapX <= clipEndPx[i] || i == scenes.lastIndex) {
                                        val spanPx = (clipEndPx[i] - clipStartPx[i]).coerceAtLeast(1f)
                                        val localFrac = ((tapX - clipStartPx[i]) / spanPx).coerceIn(0f, 1f)
                                        val sc = scenes[i]
                                        mappedMs = sc.startMs + ((sc.endMs - sc.startMs).coerceAtLeast(1L) * localFrac).roundToLong()
                                        break
                                    }
                                }
                                onScrubFraction((mappedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bars = if (waveformBars.isNotEmpty()) waveformBars else List(48) { 0.14f }
                        val barCount = bars.size.coerceAtLeast(1)
                        val step = size.width / barCount.toFloat()
                        val barW = (step * 0.62f).coerceIn(1.5f, 4.5f)
                        val midY = size.height / 2f
                        for (i in 0 until barCount) {
                            val amp = bars[i].coerceIn(0.08f, 1f)
                            val h = (amp * size.height * 0.82f).coerceAtLeast(2f)
                            val x = i * step + (step - barW) * 0.5f
                            drawRoundRect(
                                color = if (amp > 0.35f) Color(0xFF38BDF8) else Color(0xFF475569),
                                topLeft = Offset(x, midY - h / 2f),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                        // Synced vertical playhead needle directly beneath active clip playhead
                        val wfNeedleX = activePlayheadPx.coerceIn(2f, size.width - 2f)
                        drawLine(
                            color = Color(0xFFEF476F),
                            start = Offset(wfNeedleX, 0f),
                            end = Offset(wfNeedleX, size.height),
                            strokeWidth = 3f
                        )
                    }
                }
            }
        }
    }
}

private fun formatTimelineSec(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", m, s)
}
