package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v16.1.0 Native Android Canvas Explainer Style Engine.
 * Ports 8 signature 2D/2.5D motion-graphics visual aesthetics inspired by doorlessai/explainer-video
 * (Kurzgesagt Cosmos, LEMMiNO Dossier, MagnatesMedia Evidence Board, 3Blue1Brown Math Matrix,
 * Swiss Grid Stomp, Industrial Glitch HUD, TED-Ed Storybook Paper-Cut, and Wendover/Johnny Harris
 * Dark Topographic Spotlight Map) directly into Smotion's 60fps Canvas renderer.
 */
object ExplainerStyleBackdropRenderer {

    fun isExplainerTheme(theme: VoxTheme): Boolean = when (theme) {
        VoxTheme.KURZGESAGT_COSMOS,
        VoxTheme.LEMMINO_DOSSIER,
        VoxTheme.EVIDENCE_BOARD,
        VoxTheme.MATH_MATRIX_3B1B,
        VoxTheme.SWISS_GRID_STOMP,
        VoxTheme.INDUSTRIAL_GLITCH_HUD,
        VoxTheme.STORYBOOK_PAPERCUT,
        VoxTheme.TOPO_SPOTLIGHT_MAP -> true
        else -> false
    }

    fun isSmoothDigitalExplainer(theme: VoxTheme): Boolean = when (theme) {
        VoxTheme.KURZGESAGT_COSMOS,
        VoxTheme.MATH_MATRIX_3B1B,
        VoxTheme.SWISS_GRID_STOMP,
        VoxTheme.INDUSTRIAL_GLITCH_HUD -> true
        else -> false
    }

    fun drawBackdrop(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        when (theme) {
            VoxTheme.KURZGESAGT_COSMOS -> drawKurzgesagtCosmos(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.LEMMINO_DOSSIER -> drawLemminoDossier(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.EVIDENCE_BOARD -> drawEvidenceBoard(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.MATH_MATRIX_3B1B -> drawMathMatrix3b1b(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.SWISS_GRID_STOMP -> drawSwissGridStomp(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.INDUSTRIAL_GLITCH_HUD -> drawIndustrialGlitchHud(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.STORYBOOK_PAPERCUT -> drawStorybookPapercut(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            VoxTheme.TOPO_SPOTLIGHT_MAP -> drawTopoSpotlightMap(canvas, width, height, scene, sceneIndex, progress, elapsedMs, unit)
            else -> canvas.drawColor(theme.bgHex)
        }
    }

    /**
     * Subtle non-intrusive framing / HUD / spotlight accent drawn over any backdrop (including custom bgBitmap)
     * so each Explainer style keeps its unmistakable visual identity without obscuring Heroes or Props.
     */
    fun drawStyleFrameAccent(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sec = elapsedMs / 1000f
        when (theme) {
            VoxTheme.LEMMINO_DOSSIER -> {
                val pad = 34f * unit
                val arm = 26f * unit
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x88E11D48.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f * unit
                }
                // Corner archival dossier brackets
                canvas.drawLine(pad, pad, pad + arm, pad, p)
                canvas.drawLine(pad, pad, pad, pad + arm, p)
                canvas.drawLine(w - pad, pad, w - pad - arm, pad, p)
                canvas.drawLine(w - pad, pad, w - pad, pad + arm, p)
                canvas.drawLine(pad, h - pad, pad + arm, h - pad, p)
                canvas.drawLine(pad, h - pad, pad, h - pad - arm, p)
                canvas.drawLine(w - pad, h - pad, w - pad - arm, h - pad, p)
                canvas.drawLine(w - pad, h - pad, w - pad, h - pad - arm, p)
                // Subtle top crimson timeline progress rule
                val barP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAE11D48.toInt() }
                canvas.drawRect(pad, pad - 8f * unit, pad + (w - pad * 2f) * progress.coerceIn(0f, 1f), pad - 5f * unit, barP)
            }
            VoxTheme.INDUSTRIAL_GLITCH_HUD -> {
                val pad = 28f * unit
                val cut = 22f * unit
                val framePath = Path().apply {
                    moveTo(pad + cut, pad)
                    lineTo(w - pad - cut, pad)
                    lineTo(w - pad, pad + cut)
                    lineTo(w - pad, h - pad - cut)
                    lineTo(w - pad - cut, h - pad)
                    lineTo(pad + cut, h - pad)
                    lineTo(pad, h - pad - cut)
                    lineTo(pad, pad + cut)
                    close()
                }
                val frameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x66FACC15.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f * unit
                }
                canvas.drawPath(framePath, frameP)
                // Crisp subtle scanlines
                val scanP = Paint().apply { color = 0x0EFFFFFF }
                val step = (8f * unit).coerceAtLeast(5f)
                var y = 0f
                while (y < h) {
                    canvas.drawRect(0f, y, w, y + 1.5f * unit, scanP)
                    y += step
                }
                // Telemetry corner pulse dot
                val pulse = (0.45f + 0.55f * sin(sec * 5.0f)).coerceIn(0f, 1f)
                val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((pulse * 220).toInt(), 250, 204, 21)
                }
                canvas.drawCircle(pad + 18f * unit, pad + 18f * unit, 5f * unit, dotP)
            }
            VoxTheme.SWISS_GRID_STOMP -> {
                val pad = 28f * unit
                val accentP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF4500.toInt() }
                val slideIn = (elapsedMs / 260f).coerceIn(0f, 1f)
                val eased = 1f - (1f - slideIn) * (1f - slideIn) * (1f - slideIn)
                val barW = w * 0.24f * eased
                canvas.drawRect(pad, pad, pad + barW, pad + 8f * unit, accentP)
                // Registration crosshair top-right
                val cx = w - pad - 14f * unit
                val cy = pad + 14f * unit
                val regP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x88111111.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.8f * unit
                }
                canvas.drawCircle(cx, cy, 8f * unit, regP)
                canvas.drawLine(cx - 13f * unit, cy, cx + 13f * unit, cy, regP)
                canvas.drawLine(cx, cy - 13f * unit, cx, cy + 13f * unit, regP)
            }
            VoxTheme.TOPO_SPOTLIGHT_MAP -> {
                // Subtle golden vignette & moving spotlight sheen
                val spotX = w * (0.30f + 0.40f * progress)
                val spotY = h * (0.38f + 0.10f * sin(sec * 0.8f))
                val spotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        spotX, spotY, min(w, h) * 0.52f,
                        0x26F59E0B, 0x00000000, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, spotP)
            }
            VoxTheme.EVIDENCE_BOARD -> {
                // Deep tungsten vignette around edges
                val vigP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.50f, h * 0.45f, max(w, h) * 0.72f,
                        0x00000000, 0x72000000, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, vigP)
            }
            else -> Unit
        }
    }

    private fun drawKurzgesagtCosmos(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sec = elapsedMs / 1000f

        // 1. Deep space indigo-to-violet gradient
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.3f, h,
                intArrayOf(0xFF0A0826.toInt(), 0xFF1A1147.toInt(), 0xFF281259.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgP)

        // 2. Soft flat-vector nebula glow blobs (Kurzgesagt signature)
        val drift = (progress - 0.5f) * 60f * unit
        val blob1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.22f + drift, h * 0.26f, min(w, h) * 0.52f,
                0x4400E5FF, 0x0000E5FF, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(w * 0.22f + drift, h * 0.26f, min(w, h) * 0.52f, blob1)

        val blob2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.80f - drift, h * 0.72f, min(w, h) * 0.56f,
                0x42FF5E7E, 0x00FF5E7E, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(w * 0.80f - drift, h * 0.72f, min(w, h) * 0.56f, blob2)

        // 3. Concentric flat-vector orbital rings
        val cx = w * 0.5f
        val cy = h * 0.44f
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * unit
        }
        val baseR = min(w, h) * 0.28f
        for (i in 0 until 3) {
            ringP.color = when (i) {
                0 -> 0x3000E5FF
                1 -> 0x26FF5E7E
                else -> 0x24FFD166
            }
            val r = baseR + i * min(w, h) * 0.14f
            canvas.drawCircle(cx, cy, r, ringP)
            // Tiny orbiting vector moon
            val angle = sec * (0.28f + i * 0.14f) + sceneIndex * 1.4f + i * 2.1f
            val mx = cx + cos(angle) * r
            val my = cy + sin(angle) * r
            val moonP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when (i) {
                    0 -> 0xFF00E5FF.toInt()
                    1 -> 0xFFFF5E7E.toInt()
                    else -> 0xFFFFD166.toInt()
                }
            }
            canvas.drawCircle(mx, my, (6.5f - i * 1.1f) * unit, moonP)
        }

        // 4. Crisp twinkling vector starfield
        val starP = Paint(Paint.ANTI_ALIAS_FLAG)
        var seed = (scene.id * 7919 + sceneIndex * 97 + 17)
        for (i in 0 until 65) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val sx = (seed % width).toFloat()
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val sy = (seed % height).toFloat()
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(sec * 2.6f + i * 0.9f))
            starP.color = Color.argb((twinkle * 210).toInt().coerceIn(25, 230), 255, 255, 255)
            val sr = (1.6f + (i % 3) * 1.1f) * unit
            canvas.drawCircle(sx, sy, sr, starP)
        }
    }

    private fun drawLemminoDossier(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sec = elapsedMs / 1000f

        // 1. Matte obsidian radial gradient
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.50f, h * 0.44f, max(w, h) * 0.78f,
                0xFF141820.toInt(), 0xFF06080B.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgP)

        // 2. Ultra-clean subtle dossier grid
        val gridP = Paint().apply {
            color = 0x16FFFFFF
            strokeWidth = 1.1f * unit
        }
        val step = (72f * unit).coerceAtLeast(36f)
        var gx = 0f
        while (gx < w) {
            canvas.drawLine(gx, 0f, gx, h, gridP)
            gx += step
        }
        var gy = 0f
        while (gy < h) {
            canvas.drawLine(0f, gy, w, gy, gridP)
            gy += step
        }

        // 3. Minimalist crimson horizontal pulse line
        val scanY = h * (0.16f + 0.68f * ((progress * 0.45f + (sceneIndex % 3) * 0.22f) % 1f))
        val crimsonLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, scanY, w, scanY,
                intArrayOf(0x00E11D48, 0x55E11D48, 0x00E11D48),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            strokeWidth = 2f * unit
        }
        canvas.drawLine(0f, scanY, w, scanY, crimsonLine)

        // 4. Slow drifting atmospheric dust specks
        val dustP = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 24) {
            val px = ((i * 173 + scene.id * 41) % width).toFloat() + sin(sec * 0.4f + i) * 14f * unit
            val py = ((i * 251 + sceneIndex * 83) % height).toFloat() - sec * (6f + (i % 4) * 2f) * unit
            val wy = ((py % h) + h) % h
            dustP.color = Color.argb(42 + (i % 3) * 18, 226, 232, 240)
            canvas.drawCircle(px, wy, (1.5f + (i % 2) * 1.0f) * unit, dustP)
        }
    }

    private fun drawEvidenceBoard(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sec = elapsedMs / 1000f

        // 1. Dark corkboard / dossier slate base
        canvas.drawColor(0xFF1A1410.toInt())

        // Subtle cork speckles
        val speckDark = Paint().apply { color = 0x22000000 }
        val speckWarm = Paint().apply { color = 0x18D9A066 }
        var seed = scene.id * 5381 + 19
        for (i in 0 until 140) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val sx = (seed % width).toFloat()
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val sy = (seed % height).toFloat()
            canvas.drawCircle(sx, sy, (1.6f + (i % 3) * 0.9f) * unit, if (i % 2 == 0) speckDark else speckWarm)
        }

        // 2. Sweeping warm tungsten lamp spotlight cone
        val lampX = w * (0.35f + 0.30f * sin(sec * 0.55f + sceneIndex))
        val lampY = h * 0.30f
        val lampP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                lampX, lampY, max(w, h) * 0.68f,
                0x4AF5C26B, 0x001A1410, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, lampP)

        // 3. Pinned background evidence card silhouettes in corners
        val cardP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x24F5EFE0 }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33000000
            style = Paint.Style.STROKE
            strokeWidth = 2f * unit
        }
        val pins = listOf(
            w * 0.14f to h * 0.18f,
            w * 0.86f to h * 0.22f,
            w * 0.18f to h * 0.78f,
            w * 0.84f to h * 0.74f
        )
        pins.forEachIndexed { idx, (px, py) ->
            canvas.save()
            canvas.rotate(if (idx % 2 == 0) -6f else 5f, px, py)
            val r = RectF(px - 68f * unit, py - 14f * unit, px + 68f * unit, py + 82f * unit)
            canvas.drawRect(r, cardP)
            canvas.drawRect(r, cardBorder)
            canvas.restore()
        }

        // 4. Crimson evidence threads connecting pins
        val threadP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99DC2626.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * unit
        }
        val path = Path().apply {
            moveTo(pins[0].first, pins[0].second)
            quadTo(w * 0.50f, h * 0.25f + 12f * unit * sin(sec), pins[1].first, pins[1].second)
            moveTo(pins[0].first, pins[0].second)
            quadTo(w * 0.26f, h * 0.50f, pins[2].first, pins[2].second)
            moveTo(pins[1].first, pins[1].second)
            quadTo(w * 0.74f, h * 0.50f, pins[3].first, pins[3].second)
        }
        canvas.drawPath(path, threadP)

        // Red pushpin heads
        val pinHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() }
        val pinGloss = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt() }
        pins.forEach { (px, py) ->
            canvas.drawCircle(px, py, 6.5f * unit, pinHead)
            canvas.drawCircle(px - 2f * unit, py - 2f * unit, 2f * unit, pinGloss)
        }
    }

    private fun drawMathMatrix3b1b(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sec = elapsedMs / 1000f
        val cx = w * 0.50f
        val cy = h * 0.50f

        // 1. Deep 3Blue1Brown blackboard gradient
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, max(w, h) * 0.75f,
                0xFF111827.toInt(), 0xFF070A10.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgP)

        // 2. Crisp glowing Cartesian grid
        val step = (64f * unit).coerceAtLeast(32f)
        val minorP = Paint().apply {
            color = 0x2258C4DD
            strokeWidth = 1.2f * unit
        }
        val axisP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x5558C4DD
            strokeWidth = 2.4f * unit
        }
        var dx = step
        while (cx + dx < w || cx - dx > 0f) {
            if (cx + dx < w) canvas.drawLine(cx + dx, 0f, cx + dx, h, minorP)
            if (cx - dx > 0f) canvas.drawLine(cx - dx, 0f, cx - dx, h, minorP)
            dx += step
        }
        var dy = step
        while (cy + dy < h || cy - dy > 0f) {
            if (cy + dy < h) canvas.drawLine(0f, cy + dy, w, cy + dy, minorP)
            if (cy - dy > 0f) canvas.drawLine(0f, cy - dy, w, cy - dy, minorP)
            dy += step
        }
        // Main axes
        canvas.drawLine(0f, cy, w, cy, axisP)
        canvas.drawLine(cx, 0f, cx, h, axisP)

        // 3. Subtle animated sine wave in signature 3B1B gold
        val waveP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55F0AC5F
            style = Paint.Style.STROKE
            strokeWidth = 3f * unit
        }
        val wavePath = Path()
        val amp = min(w, h) * 0.11f
        val samples = 60
        for (i in 0..samples) {
            val t = i / samples.toFloat()
            val x = t * w
            val y = cy + sin((t * 2.5f * PI + sec * 0.9f + sceneIndex).toDouble()).toFloat() * amp
            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
        }
        canvas.drawPath(wavePath, waveP)

        // 4. Subtle unit circle at center
        val circleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3358C4DD
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * unit
        }
        canvas.drawCircle(cx, cy, min(w, h) * 0.24f, circleP)
    }

    private fun drawSwissGridStomp(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Clean archival Swiss off-white background
        canvas.drawColor(0xFFF2F0EA.toInt())

        // 2. Exposed Swiss modular 6-column / 8-row hairline grid
        val pad = 28f * unit
        val gridP = Paint().apply {
            color = 0x30111111
            strokeWidth = 1.2f * unit
        }
        val cols = 6
        val rows = 8
        for (c in 0..cols) {
            val x = pad + (w - pad * 2f) * (c / cols.toFloat())
            canvas.drawLine(x, pad, x, h - pad, gridP)
        }
        for (r in 0..rows) {
            val y = pad + (h - pad * 2f) * (r / rows.toFloat())
            canvas.drawLine(pad, y, w - pad, y, gridP)
        }

        // 3. Architectural International Orange geometric slab (alternating edge per scene)
        val slide = (elapsedMs / 320f).coerceIn(0f, 1f)
        val eased = 1f - (1f - slide) * (1f - slide) * (1f - slide)
        val slabP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FF4500 }
        if (sceneIndex % 2 == 0) {
            canvas.drawRect(0f, h * 0.78f, w * eased, h, slabP)
        } else {
            canvas.drawRect(w * (1f - 0.16f * eased), 0f, w, h, slabP)
        }
    }

    private fun drawIndustrialGlitchHud(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Deep carbon-black tech gradient
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                0xFF0B0E14.toInt(), 0xFF05070A.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgP)

        // 2. Subtle tech dot-matrix grid
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2238BDF8 }
        val step = (46f * unit).coerceAtLeast(24f)
        var y = step
        while (y < h) {
            var x = step
            while (x < w) {
                canvas.drawCircle(x, y, 1.8f * unit, dotP)
                x += step
            }
            y += step
        }

        // 3. Diagonal hazard-accent stripes at bottom-left corner
        val stripeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x28FACC15
            strokeWidth = 6f * unit
        }
        for (i in 0 until 6) {
            val ox = (36f + i * 18f) * unit
            canvas.drawLine(ox, h - 36f * unit, ox + 16f * unit, h - 56f * unit, stripeP)
        }
    }

    private fun drawStorybookPapercut(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sec = elapsedMs / 1000f

        // 1. Warm sunlit cream-to-apricot storybook gradient
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(0xFFFBF3E4.toInt(), 0xFFF3DEC0.toInt(), 0xFFE8C8A0.toInt()),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgP)

        // 2. Soft sunlit paper orb
        val sunP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55F2CC8F }
        canvas.drawCircle(w * 0.74f, h * 0.22f, min(w, h) * 0.16f, sunP)

        // 3. Three gentle layered paper-cut rolling hill bands with soft drop shadows
        val drift = (progress - 0.5f) * 44f * unit
        val hills = listOf(
            Triple(0.76f, 0xFF81B29A.toInt(), drift * 0.45f),
            Triple(0.84f, 0xFF3D405B.toInt(), drift * 0.80f),
            Triple(0.92f, 0xFF2B2D42.toInt(), drift * 1.15f)
        )
        hills.forEachIndexed { idx, (baseFrac, fillHex, ox) ->
            val hillPath = Path().apply {
                val baseY = h * baseFrac
                moveTo(-40f * unit, h + 20f * unit)
                lineTo(-40f * unit, baseY)
                val segs = 4
                for (s in 0 until segs) {
                    val x1 = -40f * unit + (w + 80f * unit) * ((s + 0.5f) / segs) + ox
                    val x2 = -40f * unit + (w + 80f * unit) * ((s + 1f) / segs) + ox
                    val bump = if ((s + idx) % 2 == 0) -34f * unit else 22f * unit
                    quadTo(x1, baseY + bump, x2, baseY)
                }
                lineTo(w + 40f * unit, h + 20f * unit)
                close()
            }
            val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26000000 }
            canvas.save()
            canvas.translate(0f, -6f * unit)
            canvas.drawPath(hillPath, shadowP)
            canvas.restore()

            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillHex }
            canvas.drawPath(hillPath, fillP)
        }

        // 4. Drifting warm dandelion/pollen specks
        val pollenP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFDF7.toInt() }
        for (i in 0 until 22) {
            val px = ((i * 157 + scene.id * 29) % width).toFloat() + sin(sec * 0.9f + i) * 18f * unit
            val py = ((i * 211 + sceneIndex * 61) % (height * 0.72f).toInt().coerceAtLeast(1)).toFloat() + cos(sec * 0.7f + i) * 10f * unit
            canvas.drawCircle(px, py, (2.2f + (i % 3) * 1.0f) * unit, pollenP)
        }
    }

    private fun drawTopoSpotlightMap(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        progress: Float,
        elapsedMs: Long,
        unit: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Dark cartographic slate base
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.48f, max(w, h) * 0.80f,
                0xFF14212E.toInt(), 0xFF080E14.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgP)

        // 2. Layered topographic elevation contour rings
        val contourP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x2638BDF8
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * unit
        }
        val centers = listOf(
            w * 0.28f to h * 0.34f,
            w * 0.74f to h * 0.62f
        )
        centers.forEachIndexed { cIdx, (cx, cy) ->
            for (ring in 1..6) {
                val rx = ring * min(w, h) * 0.085f
                val ry = ring * min(w, h) * 0.062f
                val path = Path()
                val pts = 36
                for (p in 0..pts) {
                    val ang = (p.toFloat() / pts) * (2.0 * PI)
                    val wobble = 1f + 0.12f * sin(ang * 3.0 + ring + cIdx * 2 + sceneIndex).toFloat()
                    val px = cx + cos(ang).toFloat() * rx * wobble
                    val py = cy + sin(ang).toFloat() * ry * wobble
                    if (p == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, contourP)
            }
        }

        // 3. Animated dashed amber route arc between two map waypoints
        val routeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xBBF59E0B.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * unit
            pathEffect = DashPathEffect(floatArrayOf(12f * unit, 9f * unit), -progress * 90f * unit)
        }
        val routePath = Path().apply {
            moveTo(w * 0.18f, h * 0.68f)
            quadTo(w * 0.50f, h * 0.30f, w * 0.82f, h * 0.36f)
        }
        canvas.drawPath(routePath, routeP)

        val pinP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF59E0B.toInt() }
        canvas.drawCircle(w * 0.18f, h * 0.68f, 6f * unit, pinP)
        canvas.drawCircle(w * 0.82f, h * 0.36f, 6f * unit, pinP)
    }
}
