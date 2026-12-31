package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.ai.AutoVfxDirector
import com.sarim.smotion.audio.BeatGrid
import com.sarim.smotion.audio.VoiceoverWaveformExtractor
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pro Vox Paper-Collage Frame Painter (shared by live playback preview & 30 fps MP4 export):
 * - Powered by FrameLayoutEngine: every header, headline, subject, science diagram,
 *   blackboard, Vox overlay, citation, and caption gets its own non-overlapping screen boundary.
 * - Auto-fits all text inside its container so nothing ever overlaps or clips off-screen on
 *   either 9:16 Vertical Shorts or 16:9 Horizontal YouTube.
 */
class VoxFramePainter(
    private val theme: VoxTheme,
    private val posterize12Fps: Boolean = true,
    private val filmGrainVignette: Boolean = true,
    private val channelWatermark: String = "WHAT, IF AND WHY?",
    private val showChannelWatermark: Boolean = true,
    private val customTypeface: Typeface? = null,
    private val hostPersona: HostPuppetPersona = HostPuppetPersona.NONE,
    private val speechEnvelope: List<Float> = emptyList(),
    private val envelopeBinMs: Int = 100,
    private val channelLogoBitmap: Bitmap? = null,
    private val introAudioEnvelope: FloatArray? = null,
    private val showRetentionBar: Boolean = true,
    private val enablePaperTearHook: Boolean = true,
    private val showSubscribeStamp: Boolean = true,
    private val totalVideoDurationMs: Long = 0L,
    private val autoVfxDirectorEnabled: Boolean = true,
    private val enableEndScreenOutro: Boolean = false,
    private val colorGrade: CinemaColorGrade = CinemaColorGrade.ORIGINAL,
    private val captionStyle: CaptionStylePreset = CaptionStylePreset.VOX_CLASSIC_BAR,
    private val captionVerticalPos: Float = 0.0f,
    private val letterbox235: Boolean = false,
    private val enableBoardPaperTear: Boolean = true,
    private val collageKitEnabled: Boolean = true,
    /** Pacing punch-ins, hook slam, exits, auto map/stat/pointer, key-word captions. */
    private val retentionMotion: Boolean = true,
    private val beatGrid: BeatGrid.Grid? = null,
    private val motionEnergyScale: Float = 1.0f,
    private val isPreviewMode: Boolean = false
) {

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.paperGridHex
        strokeWidth = 1.5f
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accentHex
        style = Paint.Style.FILL
    }
    private val dimPaint = Paint().apply { color = Color.BLACK }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.inkHex
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        alpha = 185
    }
    private val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (!theme.isLight) Color.BLACK else theme.inkHex
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 0, 0, 0) }
    private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(252, 250, 245) }
    private val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(24, 24, 24)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val redPenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(225, 42, 42)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accentHex
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val statTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(18, 18, 18)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(22, 22, 22)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    private val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.captionBgHex
        alpha = 230
    }
    private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val captionActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private var blurBmp: Bitmap? = null
    private var blurCanvas: Canvas? = null
    private val liftShadowPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(0x47000000, PorterDuff.Mode.SRC_IN)
    }

    init {
        customTypeface?.let { tf ->
            val boldTf = Typeface.create(tf, Typeface.BOLD)
            headlinePaint.typeface = boldTf
            badgePaint.typeface = boldTf
            captionPaint.typeface = boldTf
            captionActivePaint.typeface = boldTf
            quotePaint.typeface = boldTf
            statTextPaint.typeface = boldTf
        }
    }

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        scene: SceneBeat,
        sceneIndex: Int,
        totalScenes: Int,
        layers: List<DecodedMediaLayer>,
        prevBackgroundBmp: Bitmap? = null
    ) {
        val unit = min(width, height) / 1080f
        val sceneDur = max(1L, scene.endMs - scene.startMs).toFloat()
        val elapsed = (timeMs - scene.startMs).coerceAtLeast(0L)
        val progress = (elapsed / sceneDur).coerceIn(0f, 1f)

        // v11.4.0 Full-bleed Asset Montage Intro (Khua-style kinetic intro built from video's real assets)
        if (scene.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
            EditorialMontageIntroRenderer.drawIntroFrame(
                canvas = canvas,
                width = width,
                height = height,
                elapsedMs = elapsed,
                sceneDurationMs = sceneDur.toLong(),
                progress = progress,
                theme = theme,
                scene = scene,
                layers = layers,
                customTypeface = customTypeface,
                channelWatermark = channelWatermark,
                channelLogoBitmap = channelLogoBitmap,
                audioEnergyEnvelope = introAudioEnvelope
            )
            if (filmGrainVignette) {
                CinemaPolishAndTransitionsRenderer.applyGlobalColorGrade(canvas, width, height, colorGrade)
            }
            if (letterbox235) {
                CinemaPolishAndTransitionsRenderer.drawAnamorphicLetterbox(canvas, width, height, true)
            }
            return
        }

        badgePaint.textSize = 28f * unit
        headlinePaint.textSize = 58f * unit
        quotePaint.textSize = 38f * unit
        statTextPaint.textSize = 50f * unit
        captionPaint.textSize = 42f * unit
        captionActivePaint.textSize = 42f * unit
        redPenPaint.strokeWidth = 8f * unit
        arrowPaint.strokeWidth = 7f * unit
        arrowPaint.pathEffect = DashPathEffect(floatArrayOf(16f * unit, 10f * unit), 0f)

        val posterStep = if (posterize12Fps && !scene.style.cinematicAeMode) floor(timeMs / 83.33).toInt() else (timeMs / 33).toInt()
        // v10.19: Butter-smooth slow documentary breathing (never 60Hz seizure shaking)
        val timeSec = timeMs / 1000.0
        val wiggleDeg = sin(timeSec * 0.85).toFloat() * 0.35f

        // v10.9 Seamless clip flow: no black chapter cards between clips (corner HUD drawn cleanly below).

        // v9.2 AI Auto-VFX Director resolution + Impact Camera Shake + 3D Parallax Drift
        val resolvedVfx = AutoVfxDirector.resolveForScene(
            scene = scene,
            sceneIndex = sceneIndex,
            autoEnabled = autoVfxDirectorEnabled
        )
        val (shakeDx, shakeDy) = ViralParticlesAndVfxRenderer.computeImpactShakeOffset(
            elapsedMs = elapsed,
            enabled = resolvedVfx.impactShake,
            unit = unit
        )
        val (parallaxDx, parallaxDy) = if (resolvedVfx.parallax3D) {
            ViralParticlesAndVfxRenderer.computeParallaxDrift(progress, unit)
        } else {
            0f to 0f
        }
        // 1. Resolve background bitmap up front so Guided-View Panel Detector can segment real comic panels
        val bgLayer = layers.firstOrNull { it.role == AssetRole.BACKGROUND }
        val bgBitmap = bgLayer?.frameAt(elapsed)
        val guidedPanelState = if (scene.guidedComicPanelPan && bgBitmap != null) {
            ComicPanelDetector.computeGuidedState(
                bitmap = bgBitmap,
                scene = scene,
                timeMs = timeMs,
                progress = progress,
                canvasWidth = width,
                canvasHeight = height
            )
        } else null

        val cameraSaved = canvas.save()
        val isAeMode = scene.style.cinematicAeMode
        if (scene.guidedComicPanelPan) {
            if (guidedPanelState != null) {
                ComicAndMangaOverlaysRenderer.applyGuidedPanelCamera(canvas, width, height, guidedPanelState)
            } else {
                ComicAndMangaOverlaysRenderer.applyGuidedPanelCamera(canvas, width, height, progress, sceneIndex)
            }
            if (elapsed in 0L..210L && ComicAndMangaOverlaysRenderer.detectComicImpactKind(scene.line) != "NONE") {
                val decay = 1f - (elapsed / 210f).coerceIn(0f, 1f)
                val sx = kotlin.math.sin(elapsed * 0.095).toFloat() * 14f * unit * decay
                val sy = kotlin.math.cos(elapsed * 0.12).toFloat() * 10f * unit * decay
                canvas.translate(sx, sy)
            }
        } else if (isAeMode) {
            CinematicEditorialAeEngine.applyAeSpeedRampedCamera(
                canvas = canvas,
                width = width,
                height = height,
                preset = scene.cameraMotion,
                progress = progress,
                elapsedMs = elapsed,
                energyScale = motionEnergyScale
            )
            if (shakeDx != 0f || shakeDy != 0f) {
                canvas.translate(shakeDx * 0.4f, shakeDy * 0.4f)
            }
        } else {
            CinemaPolishAndTransitionsRenderer.applyCameraMotionPreset(
                canvas = canvas,
                width = width,
                height = height,
                preset = scene.cameraMotion,
                progress = progress,
                energyScale = motionEnergyScale
            )
            if (shakeDx != 0f || shakeDy != 0f || parallaxDx != 0f || parallaxDy != 0f) {
                val pScale = 0.35f * motionEnergyScale.coerceIn(0.35f, 2.0f)
                canvas.translate(shakeDx + parallaxDx * pScale, shakeDy + parallaxDy * pScale)
            }
        }
        if (retentionMotion && guidedPanelState == null) {
            val punch = RetentionMotionKit.hookSlamScale(sceneIndex, elapsed) *
                RetentionMotionKit.pacingPunchScale(scene.startMs, elapsed, sceneDur.toLong(), beatGrid)
            if (punch != 1f) canvas.scale(punch, punch, width / 2f, height / 2f)
        }

        val collageLook = if (collageKitEnabled) CollageMotionKit.lookFor(scene, sceneIndex) else null
        val visualTemplate = DynamicSceneTemplatesRenderer.templateForScene(sceneIndex, scene)
        val isComicStoryMode = theme == VoxTheme.COMIC_POP ||
            scene.guidedComicPanelPan ||
            scene.graphicOverlay == VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA ||
            scene.graphicOverlay == VoxGraphicOverlay.COMIC_PANEL_PAN ||
            scene.graphicOverlay == VoxGraphicOverlay.COMIC_SPEECH_BUBBLE
        val pureCutout = !isComicStoryMode && (scene.style.pureCutoutMode || isAeMode)
        val smFps = if (isAeMode || isComicStoryMode || ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(theme)) 0 else scene.style.stopMotionFps
        val effElapsed = MotionGraphicsFxEngine.posterizeTimeMs(elapsed, smFps)
        fun drawBackgroundTo(target: Canvas) {
        if (bgBitmap != null) {
            target.drawColor(theme.bgHex)
            val bmpRatio = bgBitmap.width.toFloat() / bgBitmap.height.coerceAtLeast(1).toFloat()
            val canvasRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
            if (guidedPanelState != null && guidedPanelState.hasDetectedPanels) {
                // v14.6.0 Real Multi-Panel Guided View: exact cover-fit comic page + voice-synced 3D panel pop-out spotlight
                val coverScale = max(width.toFloat() / bgBitmap.width.coerceAtLeast(1), height.toFloat() / bgBitmap.height.coerceAtLeast(1))
                val drawW = bgBitmap.width * coverScale
                val drawH = bgBitmap.height * coverScale
                val pageRect = RectF(
                    (width - drawW) * 0.5f,
                    (height - drawH) * 0.5f,
                    (width + drawW) * 0.5f,
                    (height + drawH) * 0.5f
                )
                target.drawBitmap(bgBitmap, null, pageRect, bitmapPaint)
                val panelActionBeat = ComicAndMangaOverlaysRenderer.detectComicImpactKind(scene.line) != "NONE"
                ComicAndMangaOverlaysRenderer.drawGuidedPanelPopSpotlight(
                    canvas = target,
                    bgBitmap = bgBitmap,
                    pageRect = pageRect,
                    state = guidedPanelState,
                    unit = unit,
                    bitmapPaint = bitmapPaint,
                    speechEnergy = sampleSpeechEnergy(timeMs),
                    isActionBeat = panelActionBeat
                )
                if (isPreviewMode && scene.style.showComicPanelGuides) {
                    ComicAndMangaOverlaysRenderer.drawComicPanelGuidesOverlay(
                        canvas = target,
                        pageRect = pageRect,
                        state = guidedPanelState,
                        unit = unit
                    )
                }
            } else if (isComicStoryMode && bmpRatio > canvasRatio * 1.15f) {
                // v14.3.0 Comicz-Style 9:16 Panel Framing: soft darkened zoomed comic backdrop + crisp ink-bordered panel center!
                drawCoverParallax(target, bgBitmap, width, height, progress)
                val blurVeil = Paint().apply { color = Color.argb(150, 12, 14, 20) }
                target.drawRect(0f, 0f, width.toFloat(), height.toFloat(), blurVeil)
                val panelW = width * 0.94f
                val panelH = (panelW / bmpRatio).coerceIn(height * 0.28f, height * 0.72f)
                val left = (width - panelW) * 0.5f
                val top = (height - panelH) * 0.44f
                val panelRect = RectF(left, top, left + panelW, top + panelH)
                val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(175, 0, 0, 0)
                }
                target.drawRect(RectF(left + 8f * unit, top + 10f * unit, panelRect.right + 8f * unit, panelRect.bottom + 10f * unit), shadowP)
                target.drawBitmap(bgBitmap, null, panelRect, bitmapPaint)
                val gutterBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    style = Paint.Style.STROKE
                    strokeWidth = (6f * unit).coerceAtLeast(3.5f)
                }
                target.drawRect(panelRect, gutterBorder)
            } else {
                drawCoverParallax(target, bgBitmap, width, height, progress)
            }
            if (isAeMode && !isComicStoryMode) {
                CinematicEditorialAeEngine.drawBackdropColorWash(target, width, height, sceneIndex)
            } else if (scene.style.backgroundDim > 0.01f) {
                dimPaint.alpha = (scene.style.backgroundDim.coerceIn(0f, 0.85f) * 255).toInt()
                target.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
            }
        } else if (isComicStoryMode) {
            // v14.5.1 Clean dark comic ink halftone backdrop when no panel image is attached yet (never paper desk!)
            target.drawColor(Color.rgb(16, 18, 26))
            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 255, 224, 51) }
            val step = (28f * unit).coerceAtLeast(18f)
            var y = step * 0.5f
            while (y < height) {
                var x = step * 0.5f
                while (x < width) {
                    target.drawCircle(x, y, (2.2f * unit).coerceAtLeast(1.3f), dotP)
                    x += step
                }
                y += step
            }
        } else if (ExplainerStyleBackdropRenderer.isExplainerTheme(theme)) {
            ExplainerStyleBackdropRenderer.drawBackdrop(
                canvas = target,
                width = width,
                height = height,
                theme = theme,
                scene = scene,
                sceneIndex = sceneIndex,
                progress = progress,
                elapsedMs = effElapsed,
                unit = unit
            )
        } else if (isAeMode) {
            CinematicEditorialAeEngine.drawCinemaEditorialBackdrop(
                canvas = target,
                width = width,
                height = height,
                sceneIndex = sceneIndex,
                progress = progress,
                elapsedMs = elapsed,
                unit = unit
            )
        } else if (pureCutout) {
            // v12.1.0 Pure Cutout Stage: clean warm textured paper desk, zero arch/gate/map clutter
            MotionGraphicsFxEngine.drawCleanPaperDesk(
                canvas = target,
                width = width,
                height = height,
                theme = theme,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit,
                seed = scene.id + sceneIndex * 13
            )
            if (scene.style.paperDioramaPreset != "NONE") {
                MotionGraphicsFxEngine.drawPaperDioramaLayers(
                    canvas = target,
                    width = width,
                    height = height,
                    preset = scene.style.paperDioramaPreset,
                    theme = theme,
                    progress = progress,
                    elapsedMs = effElapsed,
                    stopMotionFps = smFps,
                    unit = unit,
                    seed = scene.id + sceneIndex * 17
                )
            }
        } else if (collageLook != null && collageLook != CollageMotionKit.Look.DIORAMA) {
            CollageMotionKit.drawBackground(target, width, height, theme, scene, sceneIndex, collageLook, progress, posterStep, elapsed, unit)
        } else {
            // v14.1.2 Clean Paper Desk backdrop (no forced cartoon snow mountains or pine trees unless user picks a Diorama preset!)
            MotionGraphicsFxEngine.drawCleanPaperDesk(
                canvas = target,
                width = width,
                height = height,
                theme = theme,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit,
                seed = scene.id + sceneIndex * 13
            )
        }
        }
        if ((scene.style.rackFocusDof && (bgBitmap != null || !isAeMode)) || (retentionMotion && !isAeMode && collageLook == CollageMotionKit.Look.DIORAMA)) {
            // Miniature-set depth of field: background drawn at 1/4 size and scaled up (soft blur), cutouts stay sharp.
            val bw = max(1, width / 4)
            val bh = max(1, height / 4)
            val bmp = blurBmp?.takeIf { it.width == bw && it.height == bh && !it.isRecycled }
                ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { blurBmp?.recycle(); blurBmp = it; blurCanvas = Canvas(it) }
            val bc = blurCanvas ?: Canvas(bmp).also { blurCanvas = it }
            bc.save()
            bc.scale(bw / width.toFloat(), bh / height.toFloat())
            drawBackgroundTo(bc)
            bc.restore()
            canvas.drawBitmap(bmp, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), bitmapPaint)
        } else {
            drawBackgroundTo(canvas)
        }

        // v10.33 Continuous desk cross-dissolve: softly fades previous scene's background out over 320ms
        if (sceneIndex > 0 && elapsed < 320L && prevBackgroundBmp != null && !prevBackgroundBmp.isRecycled) {
            val fadeAlpha = ((1f - (elapsed / 320f).coerceIn(0f, 1f)) * 255f).toInt().coerceIn(0, 255)
            if (fadeAlpha > 4) {
                val dissolvePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = fadeAlpha }
                canvas.drawBitmap(prevBackgroundBmp, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), dissolvePaint)
            }
        }

        val isExplainer = ExplainerStyleBackdropRenderer.isExplainerTheme(theme)
        val isSmoothExplainer = ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(theme)

        // v13.7.0 Fixed layer order: draw tactile paper cycle, shadowbox tunnel & diorama ABOVE backdrop so they are never overwritten!
        // v16.1.3 Skip paper cycle & diorama clutter on smooth digital / Explainer themes so procedural styles stay crisp.
        if (scene.style.stopMotionPaperCycle && !isSmoothExplainer) {
            MotionGraphicsFxEngine.drawStopMotionPaperCycle(
                canvas = canvas,
                width = width,
                height = height,
                elapsedMs = elapsed,
                stopMotionFps = smFps,
                unit = unit,
                seed = scene.id + sceneIndex * 11
            )
        }
        if (scene.style.paperShadowboxTunnel && !isSmoothExplainer) {
            MotionGraphicsFxEngine.drawPaperShadowboxTunnel(
                canvas = canvas,
                width = width,
                height = height,
                progress = progress,
                accentHex = theme.accentHex,
                unit = unit
            )
        }
        if (bgBitmap == null && !pureCutout && !isExplainer && scene.style.paperDioramaPreset != "NONE") {
            MotionGraphicsFxEngine.drawPaperDioramaLayers(
                canvas = canvas,
                width = width,
                height = height,
                preset = scene.style.paperDioramaPreset,
                theme = theme,
                progress = progress,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit,
                seed = scene.id + sceneIndex * 17
            )
        }

        // v10.20 Rich multi-template ambient documentary atmosphere (skipped in Pure Cutout & Explainer modes)
        if (!pureCutout && !isExplainer) {
            DynamicSceneTemplatesRenderer.drawSceneAtmosphere(
                canvas = canvas,
                width = width,
                height = height,
                theme = theme,
                scene = scene,
                sceneIndex = sceneIndex,
                template = visualTemplate,
                elapsedMs = elapsed,
                progress = progress,
                unit = unit,
                customTypeface = customTypeface
            )
        }

        // v10.25 Offline animated paper, ink & 35mm film overlay texture pack (skipped on crisp digital Explainer styles)
        if (!isSmoothExplainer) {
            OfflineOverlayTextureEngine.drawOverlay(
                canvas = canvas,
                width = width,
                height = height,
                theme = theme,
                scene = scene,
                template = visualTemplate,
                elapsedMs = elapsed,
                unit = unit
            )
        }

        // v16.1.0 Explainer Style signature framing/HUD/spotlight accent (works with or without custom bgBitmap)
        if (ExplainerStyleBackdropRenderer.isExplainerTheme(theme)) {
            ExplainerStyleBackdropRenderer.drawStyleFrameAccent(
                canvas = canvas,
                width = width,
                height = height,
                theme = theme,
                scene = scene,
                sceneIndex = sceneIndex,
                progress = progress,
                elapsedMs = elapsed,
                unit = unit
            )
        }

        // v10.36 Stop-Motion Paper Grain Boil (~7 fps) & Ambient Desk Dust Motes (skipped in smooth AE & digital explainer modes)
        if (!isAeMode && !isComicStoryMode && !ExplainerStyleBackdropRenderer.isSmoothDigitalExplainer(theme)) TornPaperMotionRenderer.drawStopMotionPaperGrainAndDust(
            canvas = canvas,
            width = width,
            height = height,
            timeMs = timeMs,
            unit = unit,
            seed = scene.id + sceneIndex * 19
        )

        // v10.25 Offline historical, science & documentary vector emblem stamp (skipped in Pure Cutout & Explainer modes)
        if (!pureCutout && !isExplainer) {
            OfflineVectorSymbolLibrary.drawSceneEmblem(
                canvas = canvas,
                width = width,
                height = height,
                theme = theme,
                scene = scene,
                elapsedMs = elapsed,
                unit = unit
            )
        }

        // v9.2 Procedural Particle System layer (ambient behind foreground cutouts & overlays)
        ViralParticlesAndVfxRenderer.drawParticles(
            canvas = canvas,
            preset = resolvedVfx.particle,
            width = width,
            height = height,
            elapsedMs = elapsed,
            unit = unit
        )

        // Determine active non-overlapping middle-stage slots
        val mainLayer = layers.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }
        val rawMainBmp = mainLayer?.frameAt(elapsed)
        val mainAssetCfg = mainLayer?.let { ml -> scene.assets.firstOrNull { it.assetId == ml.assetId } }
            ?: scene.assets.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }
        val useCutout = mainAssetCfg?.useStickerCutout ?: true
        val mainEdgeStyle = mainAssetCfg?.cutoutEdgeStyle ?: "TORN_PAPER"
        val isCleanAlphaHero = !useCutout || mainEdgeStyle == "CLEAN_ALPHA" || mainEdgeStyle == "NONE"
        val isThinWhiteHero = mainEdgeStyle == "THIN_WHITE_DIECUT"
        // v13.3.1: MediaLayerDecoder already applies TORN_PAPER / THIN_WHITE_DIECUT / CLEAN_ALPHA once at decode time;
        // skipping redundant per-frame makeVoxSticker() prevents double paper borders and cuts preview/export RAM & CPU.
        val mainBmp = rawMainBmp

        val hasBoard = scene.boardSurface != BoardSurface.NONE
        val hasDiagram = scene.scienceDiagram != ScienceDiagramType.NONE
        // Prevent drawing two blackboards on top of each other when live board is active
        val effectiveOverlay = if (hasBoard && scene.graphicOverlay == VoxGraphicOverlay.FORMULA_BLACKBOARD) {
            VoxGraphicOverlay.NONE
        } else {
            scene.graphicOverlay
        }
        // Auto paper-map zoom when the line names a place and nothing else claims the overlay slot.
        val autoMapPlace = if (retentionMotion) RetentionMotionKit.autoMapPlace(scene) else null
        val isStepHudOverlay = effectiveOverlay == VoxGraphicOverlay.STEP_PROGRESS_HUD
        val hasOverlay = (effectiveOverlay != VoxGraphicOverlay.NONE && !isStepHudOverlay) || autoMapPlace != null
        // v14.5.2 Never stamp procedural paper-cutout icons (e.g. vintage camera) over real backgrounds or Comic Story Mode
        val showProceduralProp = mainBmp == null && bgBitmap == null && !hasBoard && !hasDiagram && !scene.style.hideAutoProp && !isComicStoryMode
        val hasHero = mainBmp != null || showProceduralProp

        // v10.19: Alternate left/right editorial composition on odd scenes in landscape so scenes feel dynamic
        val flipEditorialSides = width > height && sceneIndex % 2 == 1
        val activeSlots = buildList {
            if (flipEditorialSides) {
                if (hasDiagram) add(FrameLayoutEngine.SlotType.DIAGRAM)
                if (hasBoard) add(FrameLayoutEngine.SlotType.BOARD)
                if (hasOverlay) add(FrameLayoutEngine.SlotType.OVERLAY)
                if (hasHero) add(FrameLayoutEngine.SlotType.HERO)
            } else {
                if (hasHero) add(FrameLayoutEngine.SlotType.HERO)
                if (hasDiagram) add(FrameLayoutEngine.SlotType.DIAGRAM)
                if (hasBoard) add(FrameLayoutEngine.SlotType.BOARD)
                if (hasOverlay) add(FrameLayoutEngine.SlotType.OVERLAY)
            }
        }

        val layout = FrameLayoutEngine.compute(
            width = width,
            height = height,
            unit = unit,
            showHeadline = scene.style.showHeadline,
            showCaptions = scene.style.showCaptions && scene.words.isNotEmpty(),
            hasCitation = scene.sourceCitation.isNotBlank(),
            activeSlots = activeSlots
        )
        val marginX = layout.marginX

        // 2 & 3. Vintage Torn-Newspaper Masthead Headline + Top-Right Circular Channel Seal (NO debug "SCENE X/Y"!)
        val titleSheetHero = scene.style.showHeadline && collageLook == CollageMotionKit.Look.TITLE_CARD && mainBmp == null && showProceduralProp
        if (scene.style.showHeadline && (isAeMode || scene.style.aeGlowingEditorialType)) {
            CinematicEditorialAeEngine.drawAeBehindSubjectTypography(
                canvas = canvas,
                rawText = scene.headline.ifBlank { scene.line.take(36) },
                width = width,
                height = height,
                sceneIndex = sceneIndex,
                elapsedMs = elapsed,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (scene.style.showHeadline && !titleSheetHero && !(isAeMode || scene.style.aeGlowingEditorialType)) {
            val hText = scene.headline.ifBlank { channelWatermark }
            if (sceneIndex == 0 && elapsed <= 300L) {
                ProPaperMotionKit.drawMatchCutTextFlash(canvas, width, height, hText, elapsed, unit, theme.accentHex, customTypeface)
            }
            val hScale = scene.style.headlineScale.coerceIn(0.6f, 1.5f)
            val hOffsetPx = scene.style.headlineOffsetY.coerceIn(-0.25f, 0.25f) * height * 0.35f
            canvas.save()
            canvas.translate(0f, hOffsetPx)
            if (hScale != 1.0f) {
                canvas.scale(hScale, hScale, width * 0.5f, layout.headerTop + 36f * unit)
            }
            if (scene.style.maskedWipeHeadline) {
                MotionGraphicsFxEngine.drawMaskedWipeHeadline(
                    canvas = canvas,
                    rawText = hText,
                    centerX = width * 0.5f,
                    centerY = layout.headerTop + 38f * unit,
                    maxWidth = width - marginX * 2f,
                    elapsedMs = effElapsed,
                    stopMotionFps = smFps,
                    accentHex = theme.accentHex,
                    unit = unit,
                    customTypeface = customTypeface
                )
            } else if (scene.style.ransomNoteHeadline) {
                MotionGraphicsFxEngine.drawRansomNoteHeadline(
                    canvas = canvas,
                    rawText = hText,
                    centerX = width * 0.5f,
                    centerY = layout.headerTop + 38f * unit,
                    maxWidth = width - marginX * 2f,
                    elapsedMs = effElapsed,
                    stopMotionFps = smFps,
                    accentHex = theme.accentHex,
                    unit = unit,
                    seed = scene.id + sceneIndex * 7,
                    customTypeface = customTypeface
                )
            } else when (scene.animation) {
                MotionPreset.TILT_WIGGLE -> ProPaperMotionKit.drawCutLetterPaperTitle(
                    canvas, hText, width * 0.5f, layout.headerTop + 34f * unit, width - marginX * 2f,
                    elapsed, unit, theme.accentHex, customTypeface
                )
                MotionPreset.POP_IN, MotionPreset.COLLAGE_BURST -> ProPaperMotionKit.drawKineticLetterHeadline(
                    canvas, hText, width * 0.5f, layout.headerTop + 44f * unit, width - marginX * 2f,
                    elapsed, unit, theme.accentHex, customTypeface
                )
                else -> PaperCollageSceneryRenderer.drawTornNewspaperMasthead(
                    canvas = canvas,
                    width = width,
                    topY = layout.headerTop,
                    headline = hText,
                    elapsedMs = elapsed,
                    unit = unit,
                    customTypeface = customTypeface,
                    typewriter = retentionMotion && RetentionMotionKit.wantsTypewriter(scene)
                )
            }
            canvas.restore()
            // v16.2.1: Red-pen scribble editorial marks disabled for clean frames
            if (false) TornPaperMotionRenderer.drawWordSyncedEditorialMarks(
                canvas = canvas,
                width = width,
                headerTop = layout.headerTop,
                timeMs = timeMs,
                scene = scene,
                accentHex = theme.accentHex,
                unit = unit
            )
        }
        if (showChannelWatermark && channelWatermark.isNotBlank()) {
            PaperCollageSceneryRenderer.drawChannelStampBadge(
                canvas = canvas,
                width = width,
                topY = layout.headerTop,
                channelName = channelWatermark,
                wiggleDeg = wiggleDeg,
                accentHex = theme.accentHex,
                unit = unit,
                channelLogoBitmap = channelLogoBitmap
            )
        }

        // 4. Hero Slot: Main Subject OR Fallback Typography Card (strictly inside heroRect)
        val heroRect = layout.slots[FrameLayoutEngine.SlotType.HERO]
        // Exit move: hero, layers, props, stat card and pen marks leave together before the cut.
        val exitPose = if (retentionMotion) RetentionMotionKit.exitPose(elapsed, sceneDur.toLong(), sceneIndex, totalScenes, width, height) else null
        val exitSaved = canvas.save()
        if (exitPose != null) {
            val sc = layout.stageRect
            canvas.translate(exitPose.dx, exitPose.dy)
            canvas.rotate(exitPose.rotDeg, sc.centerX(), sc.centerY())
            canvas.scale(exitPose.scale, exitPose.scale, sc.centerX(), sc.centerY())
        }
        var heroDrawn: RectF? = null
        if (heroRect != null) {
            // v13.2.2: Primary Hero (#1) respects spoken-word enterDelayMs & manual In/Out timing
            val primaryHeroLayer = layers.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }
            val primaryHeroCfg = primaryHeroLayer?.let { l -> scene.assets.firstOrNull { it.assetId == l.assetId } }
            val heroEnterAt = primaryHeroCfg?.enterDelayMs?.takeIf { it >= 0L } ?: 0L
            val heroExitAt = primaryHeroCfg?.exitAtMs ?: -1L
            // v16.2.0: exitAtMs is the exact start of a slow 900ms background dissolve while incoming hero pops ABOVE
            val heroBgFadeMs = 900L
            val heroVisible = elapsed >= heroEnterAt && (heroExitAt <= heroEnterAt || elapsed <= heroExitAt + heroBgFadeMs)
            val heroExitFactor = if (heroExitAt > heroEnterAt && elapsed > heroExitAt) {
                val rawT = (1f - ((elapsed - heroExitAt).toFloat() / heroBgFadeMs.toFloat())).coerceIn(0f, 1f)
                rawT * rawT * (3f - 2f * rawT)
            } else 1f
            val heroElapsed = (elapsed - heroEnterAt).coerceAtLeast(0L)
            if (mainBmp != null && heroVisible && heroExitFactor > 0.01f) {
                val kfT = progress * progress * (3f - 2f * progress)
                val effSubjectScale = if (scene.style.useKeyframes) {
                    scene.style.kfStartScale + (scene.style.kfEndScale - scene.style.kfStartScale) * kfT
                } else scene.style.subjectScale
                val effOffsetX = if (scene.style.useKeyframes) {
                    scene.style.kfStartX + (scene.style.kfEndX - scene.style.kfStartX) * kfT
                } else scene.style.subjectOffsetX
                val effOffsetY = if (scene.style.useKeyframes) {
                    scene.style.kfStartY + (scene.style.kfEndY - scene.style.kfStartY) * kfT
                } else scene.style.subjectOffsetY
                val effRotDeg = if (scene.style.useKeyframes) {
                    scene.style.kfStartRot + (scene.style.kfEndRot - scene.style.kfStartRot) * kfT
                } else scene.style.subjectRotationDeg

                val maxW = heroRect.width() * 0.92f * effSubjectScale
                val maxH = heroRect.height() * 0.92f * effSubjectScale
                val baseScale = min(maxW / mainBmp.width, maxH / mainBmp.height)

                var scale = baseScale
                var squash = 0f // squash & stretch: +x wider/shorter, -x taller/thinner
                var tx = 0f
                var ty = 0f
                var rot = wiggleDeg

                val anim = scene.animation
                val smoothEase = progress * progress * (3f - 2f * progress)
                val speechPulse = sampleSpeechEnergy(timeMs)
                val heroBeatPulse = RetentionMotionKit.beatPulse(timeMs, beatGrid)
                val driftScale = (1f + 0.072f * smoothEase) * (1f + speechPulse * 0.028f + heroBeatPulse * 0.022f)
                var landingLift = 0f
                // v13.7.0 Livelier 2.5D foreground counter-parallax so cutouts float over the paper desk
                if (!scene.style.useKeyframes) {
                    val pDir = if (sceneIndex % 2 == 0) -1f else 1f
                    tx += (smoothEase - 0.5f) * 34f * unit * pDir
                    ty += sin(progress * PI).toFloat() * -11f * unit
                }
                when (anim) {
                    MotionPreset.POP_IN -> {
                        val t = (heroElapsed / 460f).coerceIn(0f, 1f)
                        val spring = springOvershoot(t)
                        landingLift = (1f - easeOutCubic(t)).coerceIn(0f, 1f)
                        scale = baseScale * (0.62f + 0.38f * spring) * driftScale
                        squash = sin(t * PI).toFloat() * 0.085f
                        rot = (-4.5f * (1f - t)) + wiggleDeg * 1.4f + speechPulse * 0.9f
                        ty += (1f - spring) * 32f * unit + sin(timeSec * 1.35).toFloat() * 6f * unit
                    }
                    MotionPreset.KEN_BURNS -> {
                        val dir = if (sceneIndex % 2 == 0) 1f else -1f
                        val tIn = easeOutCubic((heroElapsed / 380f).coerceIn(0f, 1f))
                        landingLift = (1f - tIn) * 0.45f
                        scale = baseScale * (0.95f + 0.12f * smoothEase) * (1f + speechPulse * 0.018f)
                        tx = (smoothEase - 0.5f) * 38f * unit * dir
                        ty = (smoothEase - 0.5f) * -14f * unit
                        rot = (smoothEase - 0.5f) * 1.8f * dir
                    }
                    MotionPreset.SLIDE_TAPE -> {
                        val t = (heroElapsed / 480f).coerceIn(0f, 1f)
                        val slide = springOvershoot(t)
                        landingLift = (1f - easeOutCubic(t)).coerceIn(0f, 1f)
                        val sideDir = if (sceneIndex % 2 == 0) -1f else 1f
                        tx += (1f - slide) * heroRect.width() * 0.14f * sideDir
                        ty += (1f - slide) * min(185f * unit, heroRect.height() * 0.38f) + sin(timeSec * 1.2).toFloat() * 5.5f * unit
                        scale = baseScale * (0.90f + 0.10f * slide) * driftScale
                        rot = (4.2f * (1f - t) * sideDir) + wiggleDeg * 1.2f
                    }
                    MotionPreset.TILT_WIGGLE -> {
                        val t = (heroElapsed / 440f).coerceIn(0f, 1f)
                        val spring = springOvershoot(t)
                        landingLift = (1f - easeOutCubic(t)).coerceIn(0f, 1f)
                        scale = baseScale * (0.72f + 0.28f * spring) * driftScale
                        squash = sin(t * PI).toFloat() * 0.06f
                        rot = sin(timeSec * 1.55).toFloat() * 2.4f + speechPulse * 1.1f
                        ty += sin(timeSec * 1.6).toFloat() * 7.5f * unit
                    }
                    MotionPreset.PAPER_WIPE -> {
                        val t = (heroElapsed / 440f).coerceIn(0f, 1f)
                        val slide = easeOutCubic(t)
                        landingLift = (1f - slide) * 0.85f
                        val fromSide = if (sceneIndex % 2 == 0) -1f else 1f
                        tx += (1f - slide) * heroRect.width() * 0.48f * fromSide
                        scale = baseScale * (0.94f + 0.06f * slide) * driftScale
                        rot = (1f - slide) * 9.5f * fromSide + wiggleDeg * 1.2f
                    }
                    MotionPreset.COLLAGE_BURST -> {
                        val t = (heroElapsed / 420f).coerceIn(0f, 1f)
                        val spring = springOvershoot(t)
                        landingLift = (1f - easeOutCubic(t)).coerceIn(0f, 1f)
                        scale = baseScale * (0.56f + 0.44f * spring) * driftScale
                        squash = sin(t * PI).toFloat() * 0.095f
                        rot = (-4.0f * (1f - t)) + sin(timeSec * 1.25).toFloat() * 1.4f
                        ty += sin(timeSec * 1.4).toFloat() * 6.5f * unit
                    }
                    MotionPreset.TORN_PAPER_REVEAL -> {
                        val rawT = (heroElapsed / 460f).coerceIn(0f, 1f)
                        val stepT = TornPaperMotionRenderer.stopMotionEase(rawT, steps = 6)
                        landingLift = (1f - stepT).coerceIn(0f, 1f)
                        scale = baseScale * (0.64f + 0.36f * stepT) * driftScale
                        squash = sin(stepT * PI).toFloat() * 0.085f
                        rot = ((if (sceneIndex % 2 == 0) -8.5f else 8.5f) * (1f - stepT)) + wiggleDeg * 1.2f
                        ty += (1f - stepT) * 58f * unit + sin(timeSec * 1.3).toFloat() * 5.5f * unit
                    }
                    MotionPreset.TORN_PAPER_SLAP_DOWN -> {
                        val rawT = (heroElapsed / 310f).coerceIn(0f, 1f)
                        val stepT = TornPaperMotionRenderer.stopMotionEase(rawT, steps = 5)
                        landingLift = (1f - stepT).coerceIn(0f, 1f) * 1.35f
                        scale = baseScale * (1.42f - 0.42f * stepT) * driftScale
                        squash = if (heroElapsed in 150L..340L) -0.09f * sin(((heroElapsed - 150L) / 190f) * PI).toFloat() else 0f
                        rot = ((if (sceneIndex % 2 == 0) 13f else -13f) * (1f - stepT)) + wiggleDeg * 0.8f
                    }
                    MotionPreset.TORN_PAPER_ACCORDION_FOLD -> {
                        val stepT = TornPaperMotionRenderer.stopMotionEase((heroElapsed / 560f).coerceIn(0f, 1f), steps = 6)
                        scale = baseScale * (0.86f + 0.14f * stepT) * driftScale
                        squash = -(1f - stepT) * 0.58f
                        rot = wiggleDeg * 0.7f
                    }
                    MotionPreset.TORN_PAPER_FLIP_IN -> {
                        val stepT = TornPaperMotionRenderer.stopMotionEase((heroElapsed / 480f).coerceIn(0f, 1f), steps = 6)
                        scale = baseScale * (0.90f + 0.10f * stepT) * driftScale
                        val flipMag = kotlin.math.abs(stepT * 2f - 1f).coerceAtLeast(0.08f)
                        squash = -(1f - flipMag) * 0.88f
                        rot = (1f - stepT) * 5.5f + wiggleDeg * 0.5f
                    }
                    MotionPreset.TORN_PAPER_CUTOUT_JITTER -> {
                        val step = (effElapsed / 125L).toInt()
                        val jx = TornPaperMotionRenderer.jaggedOffset(step, scene.id + 3, 5.5f * unit)
                        val jy = TornPaperMotionRenderer.jaggedOffset(step, scene.id + 17, 4.5f * unit)
                        val jr = TornPaperMotionRenderer.jaggedOffset(step, scene.id + 31, 2.2f)
                        scale = baseScale * driftScale
                        tx = jx
                        ty = jy
                        rot = jr
                    }
                    MotionPreset.PAPER_UNFOLD_3D -> {
                        val t = easeOutCubic((effElapsed / 620f).coerceIn(0f, 1f))
                        scale = baseScale * (0.86f + 0.14f * t) * driftScale
                        rot = (1f - t) * 4.5f + wiggleDeg * 0.7f
                        ty = sin(effElapsed / 1000.0 * 1.35).toFloat() * 4.5f * unit
                    }
                    MotionPreset.INK_BLEED_REVEAL -> {
                        val t = easeOutCubic((effElapsed / 760f).coerceIn(0f, 1f))
                        scale = baseScale * (0.92f + 0.08f * t) * driftScale
                        rot = wiggleDeg * 0.6f
                        ty = sin(effElapsed / 1000.0 * 1.15).toFloat() * 4f * unit
                    }
                    MotionPreset.GRID_SHATTER_3D -> {
                        val t = easeOutCubic((effElapsed / 680f).coerceIn(0f, 1f))
                        scale = baseScale * (0.90f + 0.10f * t) * driftScale
                        rot = wiggleDeg * 0.5f
                        ty = sin(effElapsed / 1000.0 * 1.25).toFloat() * 3.5f * unit
                    }
                    MotionPreset.ORIGAMI_DIAMOND_FOLD,
                    MotionPreset.CRUMPLED_PAPER_UNFOLD,
                    MotionPreset.KRAFT_ENVELOPE_REVEAL,
                    MotionPreset.POPUP_BOOK_FOLD,
                    MotionPreset.PULL_TAB_REVEAL -> {
                        val t = easeOutCubic((effElapsed / 620f).coerceIn(0f, 1f))
                        scale = baseScale * (0.92f + 0.08f * t) * driftScale
                        rot = wiggleDeg * 0.65f
                        ty = sin(effElapsed / 1000.0 * 1.2).toFloat() * 4f * unit
                    }
                }

                // v14.1.0 Primary Hero per-asset animation: drive cleanly without double-multiplying MotionPreset entrance scale!
                val is3dShaderOrFoldReveal = anim == MotionPreset.GRID_SHATTER_3D ||
                    anim == MotionPreset.PAPER_UNFOLD_3D ||
                    anim == MotionPreset.INK_BLEED_REVEAL ||
                    anim == MotionPreset.ORIGAMI_DIAMOND_FOLD ||
                    anim == MotionPreset.CRUMPLED_PAPER_UNFOLD ||
                    anim == MotionPreset.KRAFT_ENVELOPE_REVEAL ||
                    anim == MotionPreset.POPUP_BOOK_FOLD ||
                    anim == MotionPreset.PULL_TAB_REVEAL
                val primaryAssetAnimKey = primaryHeroCfg?.assetAnimation?.trim()?.uppercase() ?: "AUTO"
                val primaryAssetPose = if (primaryAssetAnimKey.isNotEmpty() && primaryAssetAnimKey != "AUTO") {
                    AssetAnimationEngine.computePose(
                        styleKey = primaryAssetAnimKey,
                        role = AssetRole.MAIN_SUBJECT,
                        mediaKind = primaryHeroCfg?.mediaKind ?: MediaKind.IMAGE,
                        assetElapsedMs = heroElapsed,
                        progress = progress,
                        timeSec = timeSec,
                        exitFactor = heroExitFactor,
                        sideSign = if (sceneIndex % 2 == 0) -1f else 1f,
                        sceneIndex = sceneIndex,
                        assetIndex = 0,
                        speechEnergy = speechPulse,
                        beatPulse = heroBeatPulse,
                        unit = unit
                    )
                } else null
                var primaryPoseScaleX = 1f
                var primaryPoseScaleY = 1f
                if (primaryAssetPose != null) {
                    if (!is3dShaderOrFoldReveal) {
                        // Replace MotionPreset entrance transform cleanly so hero never double-scales (e.g. 1.42x * 1.48x)
                        scale = baseScale * driftScale
                        squash = 0f
                        tx = primaryAssetPose.tx
                        ty = primaryAssetPose.ty
                        rot = primaryAssetPose.rotDeg + wiggleDeg * 0.8f
                        primaryPoseScaleX = primaryAssetPose.scaleX
                        primaryPoseScaleY = primaryAssetPose.scaleY
                    } else {
                        // Keep 3D fold/shatter entrance intact and add only subtle idle motion
                        tx += primaryAssetPose.tx * 0.25f
                        ty += primaryAssetPose.ty * 0.25f
                        rot += primaryAssetPose.rotDeg * 0.30f
                    }
                    landingLift = max(landingLift, (primaryAssetPose.zLift - 0.25f).coerceIn(0f, 1.4f))
                }
                // v14.9.0 Living Character Idle Animation: subtle breathing squash/stretch, head-bob sway & voice-reactive pop
                val breathWave = sin(timeSec * 2.6f + scene.id).toFloat()
                val bobWave = sin(timeSec * 1.85f + scene.id * 1.7f).toFloat()
                val voiceKick = speechPulse.coerceIn(0f, 1f) * 0.032f
                primaryPoseScaleX *= (1f - breathWave * 0.010f + voiceKick * 0.6f)
                primaryPoseScaleY *= (1f + breathWave * 0.015f + voiceKick)
                rot += bobWave * 1.35f
                ty += sin(timeSec * 2.1f + scene.id).toFloat() * 3.2f * unit

                val cx = (heroRect.centerX() + effOffsetX * layout.stageRect.width() * 0.35f)
                    .coerceIn(layout.stageRect.left + 40f * unit, layout.stageRect.right - 40f * unit)
                val cy = (heroRect.centerY() + effOffsetY * layout.stageRect.height() * 0.25f)
                    .coerceIn(layout.stageRect.top + 40f * unit, layout.stageRect.bottom - 40f * unit)

                val halfW = mainBmp.width * scale / 2f
                val halfH = mainBmp.height * scale / 2f
                heroDrawn = RectF(cx + tx - halfW, cy + ty - halfH, cx + tx + halfW, cy + ty + halfH)
                val (bx, by, br) = if (isAeMode) {
                    Triple(0f, 0f, 0f)
                } else if (smFps > 0) {
                    MotionGraphicsFxEngine.computeStopMotionBoil(elapsed, smFps, scene.id, unit)
                } else if (retentionMotion) {
                    RetentionMotionKit.boil(posterStep, scene.id, unit)
                } else Triple(0f, 0f, 0f)
                // v12.3.0 Text Behind Subject (AE Glowing Behind-Subject Typography is drawn earlier so it works with or without hero)
                if (scene.style.showHeadline && !isAeMode && !scene.style.aeGlowingEditorialType && scene.style.textBehindSubject) {
                    MotionGraphicsFxEngine.drawTextBehindSubject(
                        canvas = canvas,
                        rawText = scene.headline.ifBlank { scene.line.take(26) },
                        width = width,
                        height = height,
                        elapsedMs = effElapsed,
                        stopMotionFps = smFps,
                        accentHex = theme.accentHex,
                        unit = unit,
                        customTypeface = customTypeface
                    )
                }
                canvas.save()
                canvas.clipRect(layout.stageRect)
                canvas.translate(cx + tx + bx, cy + ty + by)
                canvas.rotate(rot + br + effRotDeg)
                val isHorizontalOnlyFold = scene.animation == MotionPreset.TORN_PAPER_ACCORDION_FOLD ||
                    scene.animation == MotionPreset.TORN_PAPER_FLIP_IN
                val exitScale = 0.65f + 0.35f * heroExitFactor
                val sx = scale * exitScale * (1f + squash).coerceAtLeast(0.08f) * primaryPoseScaleX
                val sy = (if (isHorizontalOnlyFold) scale else scale * (1f - squash).coerceAtLeast(0.5f)) * exitScale * primaryPoseScaleY
                canvas.scale(sx, sy)
                val localUnit = unit / scale.coerceAtLeast(0.25f)
                if (scene.style.echoFanOut) {
                    MotionGraphicsFxEngine.drawEchoFanOut(canvas, mainBmp, effElapsed, localUnit)
                }
                if (scene.style.rgbChromaticSplit) {
                    MotionGraphicsFxEngine.drawRgbChromaticSplit(canvas, mainBmp, effElapsed, localUnit)
                }
                if (scene.style.isometricPaperStack) {
                    MotionGraphicsFxEngine.drawIsometricPaperStack(canvas, mainBmp, localUnit)
                }
                val isSpecialPaperReveal = scene.animation == MotionPreset.ORIGAMI_DIAMOND_FOLD ||
                    scene.animation == MotionPreset.CRUMPLED_PAPER_UNFOLD ||
                    scene.animation == MotionPreset.KRAFT_ENVELOPE_REVEAL ||
                    scene.animation == MotionPreset.POPUP_BOOK_FOLD ||
                    scene.animation == MotionPreset.PULL_TAB_REVEAL
                val use3dPureCutout = pureCutout ||
                    isComicStoryMode ||
                    isCleanAlphaHero ||
                    isThinWhiteHero ||
                    scene.animation == MotionPreset.PAPER_UNFOLD_3D ||
                    scene.animation == MotionPreset.INK_BLEED_REVEAL ||
                    isSpecialPaperReveal
                if (isComicStoryMode) {
                    // v14.4.0 2.5D Comic Character Pop-Out Parallax: foreground hero drifts subtly faster than panel backdrop
                    val px = (progress - 0.5f) * 26f * unit
                    val py = -kotlin.math.sin(progress * kotlin.math.PI).toFloat() * 9f * unit
                    val pScale = 1f + progress * 0.045f
                    canvas.translate(px, py)
                    canvas.scale(pScale, pScale)
                }
                // v16.2.0: Gently recede Primary Hero into background during slow dissolve
                if (heroExitFactor < 0.999f) {
                    val recedeScale = 0.86f + 0.14f * heroExitFactor
                    val recedeDy = (1f - heroExitFactor) * 14f * unit
                    canvas.translate(0f, recedeDy)
                    canvas.scale(recedeScale, recedeScale)
                }
                val heroDrawPaint = (if (isAeMode || scene.style.aeSubjectColorMatch) {
                    CinematicEditorialAeEngine.createSubjectCohesionPaint(sceneIndex)
                } else {
                    Paint(bitmapPaint)
                }).apply {
                    alpha = (heroExitFactor * 255f).toInt().coerceIn(0, 255)
                }
                if (scene.animation == MotionPreset.GRID_SHATTER_3D) {
                    MotionGraphicsFxEngine.draw3dGridShatter(
                        canvas = canvas,
                        bmp = mainBmp,
                        elapsedMs = effElapsed,
                        shadowDepth = scene.style.shadow3dDepth,
                        unit = localUnit,
                        seed = scene.id + sceneIndex * 11,
                        basePaint = heroDrawPaint
                    )
                } else if (isSpecialPaperReveal) {
                    MotionGraphicsFxEngine.drawSpecialPaperCutoutReveal(
                        canvas = canvas,
                        bmp = mainBmp,
                        shadowDepth = scene.style.shadow3dDepth,
                        motionPreset = scene.animation,
                        elapsedMs = effElapsed,
                        unit = localUnit,
                        seed = scene.id + sceneIndex * 11,
                        basePaint = heroDrawPaint
                    )
                } else if (use3dPureCutout) {
                    val zLift = (0.28f + landingLift * 1.15f + 0.18f * sin(effElapsed / 1000.0 * 1.45).toFloat() + speechPulse * 0.18f).coerceIn(0.08f, 1.85f)
                    MotionGraphicsFxEngine.draw3dCutoutWithShadow(
                        canvas = canvas,
                        bmp = mainBmp,
                        shadowDepth = scene.style.shadow3dDepth,
                        zLift = zLift,
                        motionPreset = scene.animation,
                        elapsedMs = effElapsed,
                        unit = localUnit,
                        seed = scene.id + sceneIndex * 11,
                        basePaint = heroDrawPaint
                    )
                } else {
                    DynamicSceneTemplatesRenderer.drawFramedHero(
                        canvas = canvas,
                        bmp = mainBmp,
                        template = visualTemplate,
                        sceneIndex = sceneIndex,
                        elapsedMs = elapsed,
                        progress = progress,
                        accentHex = theme.accentHex,
                        unit = unit,
                        basePaint = heroDrawPaint,
                        shadowPaint = liftShadowPaint,
                        extraBitmaps = layers.filter { it.role == AssetRole.PROP_OVERLAY }.mapNotNull { it.frameAt(elapsed) },
                        calloutText = scene.graphicCalloutText
                    )
                }
                if (!isComicStoryMode) TornPaperMotionRenderer.drawHeroMotionAccent(
                    canvas = canvas,
                    preset = scene.animation,
                    halfW = mainBmp.width * 0.5f,
                    halfH = mainBmp.height * 0.5f,
                    elapsedMs = elapsed,
                    unit = unit / scale.coerceAtLeast(0.25f),
                    seed = scene.id + sceneIndex * 11
                )
                if (primaryAssetPose != null) {
                    if (!isComicStoryMode) AssetAnimationEngine.drawAssetHardwareAccent(
                        canvas = canvas,
                        effectiveStyle = primaryAssetPose.effectiveStyle,
                        halfW = mainBmp.width * 0.5f,
                        halfH = mainBmp.height * 0.5f,
                        assetElapsedMs = heroElapsed,
                        accentHex = theme.accentHex,
                        localUnit = localUnit,
                        mediaKind = primaryHeroCfg?.mediaKind ?: MediaKind.IMAGE
                    )
                }
                canvas.restore()
            } else if (mainBmp != null) {
                // Hero asset is assigned but waiting for its spoken-word enterDelayMs or exited
            } else if (titleSheetHero) {
                CollageMotionKit.drawTitleSheet(canvas, heroRect, scene.headline.ifBlank { scene.line.take(40) }, elapsed, progress, unit, customTypeface)
            } else if (showProceduralProp) {
                heroDrawn = RectF(heroRect).apply { inset(heroRect.width() * 0.18f, heroRect.height() * 0.18f) }
                val propKind = PaperCutoutPropLibrary.resolvePropForScene(scene, theme)
                PaperCutoutPropLibrary.drawPropCutout(
                    canvas = canvas,
                    bounds = heroRect,
                    prop = propKind,
                    progress = progress,
                    wiggleDeg = wiggleDeg,
                    unit = unit,
                    accentHex = theme.accentHex
                )
            }
        }

        // 4B. Layer stack: supports BOTH Automatic Multi-Hero Relay (v16.0.0 — each incoming hero takes
        // full center stage as the previous hero exits!) AND classic staggered side-by-side stacking.
        if (heroRect != null) {
            val allMainLayers = layers.filter { it.role == AssetRole.MAIN_SUBJECT }
            val extras = allMainLayers.drop(1)
            val firstHeroCfg = allMainLayers.firstOrNull()?.let { l -> scene.assets.firstOrNull { it.assetId == l.assetId } }
            val isHeroRelay = extras.isNotEmpty() && (
                (firstHeroCfg?.exitAtMs ?: -1L) > 0L ||
                    extras.any { l -> (scene.assets.firstOrNull { it.assetId == l.assetId }?.exitAtMs ?: -1L) > 0L }
                )
            val spots = listOf(
                0.20f to 0.66f, 0.80f to 0.66f, 0.22f to 0.30f, 0.78f to 0.30f,
                0.50f to 0.24f, 0.50f to 0.76f, 0.14f to 0.48f, 0.86f to 0.48f
            )
            val scaleFactor = if (isHeroRelay) {
                0.90f
            } else {
                when {
                    extras.size <= 2 -> 0.52f
                    extras.size <= 5 -> 0.42f
                    else -> 0.34f
                }
            }
            val extraBgFadeMs = 900L
            // v16.2.0 Strict Z-Order: exiting heroes ALWAYS draw first (receding slowly in background),
            // active/incoming heroes ALWAYS draw ABOVE at the exact spoken word!
            val orderedExtras = extras.mapIndexed { idxOrig, layer -> idxOrig to layer }
                .sortedWith(compareBy<Pair<Int, DecodedMediaLayer>> { (idxOrig, layer) ->
                    val cfg = scene.assets.firstOrNull { it.assetId == layer.assetId }
                    val ent = if (cfg != null && cfg.enterDelayMs >= 0L) cfg.enterDelayMs else 220L * ((idxOrig % 6) + 1)
                    val ext = cfg?.exitAtMs ?: -1L
                    val isExiting = ext > ent && elapsed > ext
                    if (isExiting) 0 else 1
                }.thenBy { it.first })
            orderedExtras.forEach { (i, layer) ->
                val assetCfg = scene.assets.firstOrNull { it.assetId == layer.assetId }
                val defaultEnterAt = if (retentionMotion) RetentionMotionKit.onBeat(scene.startMs, 220L * ((i % 6) + 1), beatGrid) else 220L * ((i % 6) + 1)
                val enterAt = if (assetCfg != null && assetCfg.enterDelayMs >= 0L) assetCfg.enterDelayMs else defaultEnterAt
                val exitAt = assetCfg?.exitAtMs ?: -1L
                if (elapsed < enterAt) return@forEach
                if (exitAt > enterAt && elapsed > exitAt + extraBgFadeMs) return@forEach
                val exitFactor = if (exitAt > enterAt && elapsed > exitAt) {
                    val rawT = (1f - ((elapsed - exitAt).toFloat() / extraBgFadeMs.toFloat())).coerceIn(0f, 1f)
                    rawT * rawT * (3f - 2f * rawT)
                } else 1f
                if (exitFactor <= 0.01f) return@forEach
                val extraElapsed = (elapsed - enterAt).coerceAtLeast(0L)
                // v16.0.2: Sample GIF Hero frames using extraElapsed so animated GIF Heroes start cleanly from frame 0 on entry
                val bmp = layer.frameAt(extraElapsed) ?: return@forEach
                val extraSpeech = sampleSpeechEnergy(timeMs)
                val extraBeat = RetentionMotionKit.beatPulse(timeMs, beatGrid)
                val target = min(heroRect.width(), heroRect.height()) * scaleFactor
                val userScale = (assetCfg?.scale ?: 1f).coerceIn(0.25f, 3.0f)
                val userDx = (assetCfg?.offsetX ?: 0f) * layout.stageRect.width()
                val userDy = (assetCfg?.offsetY ?: 0f) * layout.stageRect.height()
                val userRot = assetCfg?.rotationDeg ?: 0f
                val baseSpot = spots[i % spots.size]
                val ring = i / spots.size
                val fx = if (isHeroRelay) 0.50f else (baseSpot.first + (if (ring % 2 == 1) 0.06f else -0.04f) * ring).coerceIn(0.10f, 0.90f)
                val fy = if (isHeroRelay) 0.50f else (baseSpot.second + (if (ring % 2 == 1) -0.05f else 0.05f) * ring).coerceIn(0.18f, 0.84f)
                val sideSign = if (isHeroRelay) (if (i % 2 == 0) 1f else -1f) else (if (fx < 0.5f) -1f else 1f)
                val pose = AssetAnimationEngine.computePose(
                    styleKey = assetCfg?.assetAnimation ?: "AUTO",
                    role = AssetRole.MAIN_SUBJECT,
                    mediaKind = assetCfg?.mediaKind ?: MediaKind.IMAGE,
                    assetElapsedMs = extraElapsed,
                    progress = progress,
                    timeSec = timeSec,
                    exitFactor = exitFactor,
                    sideSign = sideSign,
                    sceneIndex = sceneIndex,
                    assetIndex = i + 1,
                    speechEnergy = extraSpeech,
                    beatPulse = extraBeat,
                    unit = unit
                )
                val baseSc = min(target / bmp.width.coerceAtLeast(1), target / bmp.height.coerceAtLeast(1)) * userScale
                val scX = (baseSc * pose.scaleX).coerceAtLeast(0.05f)
                val scY = (baseSc * pose.scaleY).coerceAtLeast(0.05f)
                val scRef = min(scX, scY).coerceAtLeast(0.25f)
                val depth = if (isHeroRelay) 0f else (progress - 0.5f) * (28f + 16f * i) * unit
                val (bx, by, br) = if (retentionMotion && !isAeMode) RetentionMotionKit.boil(posterStep, scene.id * 7 + i + 1, unit) else Triple(0f, 0f, 0f)
                canvas.save()
                canvas.clipRect(layout.stageRect)
                canvas.translate(
                    heroRect.left + heroRect.width() * fx + depth + bx + userDx + pose.tx,
                    heroRect.top + heroRect.height() * fy + by + userDy + pose.ty
                )
                val baseTilt = if (isHeroRelay) 0f else (if (i % 2 == 0) -4f else 4f)
                canvas.rotate(baseTilt + pose.rotDeg + wiggleDeg * (if (isHeroRelay) 0.7f else 1.1f) + br + userRot)
                canvas.scale(scX, scY)
                val drawPaint = (if (isAeMode || scene.style.aeSubjectColorMatch) CinematicEditorialAeEngine.createSubjectCohesionPaint(sceneIndex) else Paint(bitmapPaint)).apply {
                    alpha = (pose.alpha * 255f).toInt().coerceIn(0, 255)
                }
                if (pureCutout || scene.style.shadow3dDepth > 0.05f) {
                    MotionGraphicsFxEngine.draw3dCutoutWithShadow(
                        canvas = canvas,
                        bmp = bmp,
                        shadowDepth = scene.style.shadow3dDepth,
                        zLift = pose.zLift,
                        motionPreset = MotionPreset.POP_IN,
                        elapsedMs = effElapsed,
                        unit = unit / scRef,
                        seed = scene.id * 17 + i,
                        basePaint = drawPaint
                    )
                } else {
                    if (retentionMotion) {
                        canvas.drawBitmap(bmp, -bmp.width / 2f + 10f * unit / scRef, -bmp.height / 2f + 14f * unit / scRef, liftShadowPaint)
                    }
                    canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, drawPaint)
                }
                if (!isComicStoryMode) AssetAnimationEngine.drawAssetHardwareAccent(
                    canvas = canvas,
                    effectiveStyle = pose.effectiveStyle,
                    halfW = bmp.width * 0.5f,
                    halfH = bmp.height * 0.5f,
                    assetElapsedMs = extraElapsed,
                    accentHex = theme.accentHex,
                    localUnit = unit / scRef,
                    mediaKind = assetCfg?.mediaKind ?: MediaKind.IMAGE
                )
                canvas.restore()
                val hd = heroDrawn
                if (i == 0 && scene.style.dashedConnector && hd != null) {
                    MotionGraphicsFxEngine.drawDashedConnector(
                        canvas = canvas,
                        fromX = hd.centerX(),
                        fromY = hd.centerY(),
                        toX = heroRect.left + heroRect.width() * fx + depth + bx + userDx + pose.tx,
                        toY = heroRect.top + heroRect.height() * fy + by + userDy + pose.ty,
                        elapsedMs = effElapsed,
                        stopMotionFps = smFps,
                        accentHex = theme.accentHex,
                        unit = unit
                    )
                }
            }
        }

        // v10.19: Removed random spinning prop scatter (e.g. unrelated green globes around documentary photos).
        if (collageLook != null && !pureCutout) {
            CollageMotionKit.drawForeground(canvas, width, height, scene, collageLook, elapsed, posterStep, unit)
        }

        // 5. Supporting Prop / Motion GIF Overlays (v13.4.6: always visible on entry frame, never clipped off-stage)
        val propLayers = layers.filter { it.role == AssetRole.PROP_OVERLAY }
        val propAssets = scene.assets.filter { it.role == AssetRole.PROP_OVERLAY }
        val propContainer = heroRect ?: layout.stageRect
        val propBgFadeMs = 900L
        val orderedProps = propLayers.mapIndexed { idxOrig, layer -> idxOrig to layer }
            .sortedWith(compareBy<Pair<Int, DecodedMediaLayer>> { (idxOrig, layer) ->
                val cfg = scene.assets.firstOrNull { it.assetId == layer.assetId } ?: propAssets.getOrNull(idxOrig)
                val del = if (cfg != null && cfg.enterDelayMs >= 0L) cfg.enterDelayMs else 0L
                val ext = cfg?.exitAtMs ?: -1L
                val isExiting = ext > del && elapsed > ext
                if (isExiting) 0 else 1
            }.thenBy { it.first })
        orderedProps.forEach { (idx, propLayer) ->
            val propCfg = scene.assets.firstOrNull { it.assetId == propLayer.assetId } ?: propAssets.getOrNull(idx)
            val propDelay = if (propCfg != null && propCfg.enterDelayMs >= 0L) propCfg.enterDelayMs else 0L
            val propExitAt = propCfg?.exitAtMs ?: -1L
            if (elapsed < propDelay) return@forEach
            if (propExitAt > propDelay && elapsed > propExitAt + propBgFadeMs) return@forEach
            // v16.2.0: Slow 900ms background dissolve AFTER propExitAt while newer props arrive ABOVE
            val propExitFactor = if (propExitAt > propDelay && elapsed > propExitAt) {
                val rawT = (1f - ((elapsed - propExitAt).toFloat() / propBgFadeMs.toFloat())).coerceIn(0f, 1f)
                rawT * rawT * (3f - 2f * rawT)
            } else 1f
            if (propExitFactor <= 0.01f) return@forEach
            val propElapsed = (elapsed - propDelay).coerceAtLeast(0L)
            val propBmp = propLayer.frameAt(propElapsed) ?: return@forEach
            val propSpeech = sampleSpeechEnergy(timeMs)
            val propBeat = RetentionMotionKit.beatPulse(timeMs, beatGrid)
            val targetProp = min(propContainer.width(), propContainer.height()) *
                scene.style.propScale.coerceIn(0.24f, 0.48f)
            val pUserScale = (propCfg?.scale ?: 1f).coerceIn(0.25f, 3.0f)
            val pUserDx = (propCfg?.offsetX ?: 0f) * layout.stageRect.width()
            val pUserDy = (propCfg?.offsetY ?: 0f) * layout.stageRect.height()
            val pUserRot = propCfg?.rotationDeg ?: 0f
            val propSide = if (idx % 2 == 0) 1f else -1f
            val propPose = AssetAnimationEngine.computePose(
                styleKey = propCfg?.assetAnimation ?: "AUTO",
                role = AssetRole.PROP_OVERLAY,
                mediaKind = propCfg?.mediaKind ?: MediaKind.GIF,
                assetElapsedMs = propElapsed,
                progress = progress,
                timeSec = timeSec,
                exitFactor = propExitFactor,
                sideSign = propSide,
                sceneIndex = sceneIndex,
                assetIndex = idx,
                speechEnergy = propSpeech,
                beatPulse = propBeat,
                unit = unit
            )
            val basePScale = min(targetProp / propBmp.width.coerceAtLeast(1), targetProp / propBmp.height.coerceAtLeast(1)) * pUserScale
            val pScaleX = (basePScale * propPose.scaleX).coerceAtLeast(0.05f)
            val pScaleY = (basePScale * propPose.scaleY).coerceAtLeast(0.05f)
            val pScaleRef = min(pScaleX, pScaleY).coerceAtLeast(0.25f)
            // v15.9.1: 4-corner quadrant alternation (TR -> BL -> TL -> BR) so multi-prop beats stay balanced
            val quad = idx % 4
            val isRightSide = (quad == 0 || quad == 3)
            val isTopSide = (quad == 0 || quad == 2)
            val anchorX = (if (isRightSide) propContainer.right - targetProp * 0.45f else propContainer.left + targetProp * 0.45f) + pUserDx + propPose.tx
            val anchorY = (if (isTopSide) propContainer.top + targetProp * 0.45f else propContainer.bottom - targetProp * 0.45f) + pUserDy + propPose.ty
            val pRot = (if (isRightSide) 5f else -6f) + propPose.rotDeg + wiggleDeg * 1.25f + pUserRot

            val (bx, by, br) = if (retentionMotion && !isAeMode) RetentionMotionKit.boil(posterStep, scene.id * 13 + idx + 5, unit) else Triple(0f, 0f, 0f)
            canvas.save()
            canvas.translate(anchorX + bx, anchorY + by)
            canvas.rotate(pRot + br)
            canvas.scale(pScaleX, pScaleY)
            val propPaint = (if (isAeMode || scene.style.aeSubjectColorMatch) CinematicEditorialAeEngine.createSubjectCohesionPaint(sceneIndex) else Paint(bitmapPaint)).apply {
                alpha = (propPose.alpha * 255f).toInt().coerceIn(0, 255)
            }
            if (pureCutout || scene.style.shadow3dDepth > 0.05f) {
                MotionGraphicsFxEngine.draw3dCutoutWithShadow(
                    canvas = canvas,
                    bmp = propBmp,
                    shadowDepth = scene.style.shadow3dDepth * 0.92f,
                    zLift = propPose.zLift,
                    motionPreset = MotionPreset.POP_IN,
                    elapsedMs = effElapsed,
                    unit = unit / pScaleRef,
                    seed = scene.id * 23 + idx,
                    basePaint = propPaint
                )
            } else {
                canvas.drawBitmap(propBmp, -propBmp.width / 2f, -propBmp.height / 2f, propPaint)
            }
            if (!isComicStoryMode) AssetAnimationEngine.drawAssetHardwareAccent(
                canvas = canvas,
                effectiveStyle = propPose.effectiveStyle,
                halfW = propBmp.width * 0.5f,
                halfH = propBmp.height * 0.5f,
                assetElapsedMs = propElapsed,
                accentHex = theme.accentHex,
                localUnit = unit / pScaleRef,
                mediaKind = propCfg?.mediaKind ?: MediaKind.GIF
            )
            canvas.restore()
            val hdProp = heroDrawn
            if (idx == 0 && scene.style.dashedConnector && hdProp != null && layers.count { it.role == AssetRole.MAIN_SUBJECT } <= 1) {
                MotionGraphicsFxEngine.drawDashedConnector(
                    canvas = canvas,
                    fromX = hdProp.centerX(),
                    fromY = hdProp.centerY(),
                    toX = anchorX + bx,
                    toY = anchorY + by,
                    elapsedMs = effElapsed,
                    stopMotionFps = smFps,
                    accentHex = theme.accentHex,
                    unit = unit
                )
            }
        }

        // v16.2.1: Scribble callouts disabled globally; keep clean highlighter sweep only when enabled
        if (scene.style.highlightSweep) {
            MotionGraphicsFxEngine.drawHighlighterAndScribble(
                canvas = canvas,
                width = width,
                height = height,
                heroRect = heroDrawn ?: heroRect,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                accentHex = theme.accentHex,
                highlightSweep = scene.style.highlightSweep,
                scribbleCallout = false,
                unit = unit,
                seed = scene.id + sceneIndex * 19
            )
        }
        if (scene.style.cutoutAmbientProp != "NONE") {
            MotionGraphicsFxEngine.drawCutoutAmbientProp(
                canvas = canvas,
                width = width,
                height = height,
                heroRect = heroDrawn ?: heroRect,
                propPreset = scene.style.cutoutAmbientProp,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                accentHex = theme.accentHex,
                unit = unit,
                seed = scene.id + sceneIndex * 23
            )
        }
        // v16.2.1: Magnifying glass loupe disabled globally for distraction-free frames
        if (false && scene.style.magnifyingGlassLoupe) {
            MotionGraphicsFxEngine.drawMagnifyingGlassLoupe(
                canvas = canvas,
                heroBmp = mainBmp,
                heroRect = heroDrawn ?: heroRect,
                width = width,
                height = height,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit
            )
        }
        if (scene.style.liquidGlassBento) {
            MotionGraphicsFxEngine.drawLiquidGlassBento(
                canvas = canvas,
                width = width,
                height = height,
                sceneIndex = sceneIndex,
                headline = scene.headline,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (scene.style.hoverFloorShadow) {
            MotionGraphicsFxEngine.drawHoverFloorShadow(
                canvas = canvas,
                heroRect = heroDrawn ?: heroRect,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit
            )
        }
        if (scene.style.paperUiCursorCard) {
            MotionGraphicsFxEngine.drawPaperUiCursorCard(
                canvas = canvas,
                width = width,
                height = height,
                headline = scene.headline,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (scene.style.quietMacroPause) {
            MotionGraphicsFxEngine.drawQuietMacroPause(
                canvas = canvas,
                width = width,
                height = height,
                line = scene.line,
                elapsedMs = effElapsed,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (scene.style.polaroidPinboardString) {
            MotionGraphicsFxEngine.drawPolaroidPinboardString(
                canvas = canvas,
                width = width,
                height = height,
                heroRect = heroDrawn ?: heroRect,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit
            )
        }
        if (scene.style.newspaperClippingPull) {
            MotionGraphicsFxEngine.drawNewspaperClippingPull(
                canvas = canvas,
                width = width,
                height = height,
                headline = scene.headline,
                line = scene.line,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (scene.style.redactedTapeReveal) {
            MotionGraphicsFxEngine.drawRedactedTapeReveal(
                canvas = canvas,
                width = width,
                height = height,
                headline = scene.headline,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (scene.style.waxSealStamp) {
            MotionGraphicsFxEngine.drawWaxSealAndRubberStamp(
                canvas = canvas,
                width = width,
                height = height,
                line = scene.line,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit
            )
        }
        if (scene.style.paperPlaneFlight) {
            MotionGraphicsFxEngine.drawOrigamiPaperPlane(
                canvas = canvas,
                width = width,
                height = height,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                accentHex = theme.accentHex,
                unit = unit
            )
        }
        if (scene.style.voiceWaveformOverlay) {
            MotionGraphicsFxEngine.drawPaperVoiceWaveform(
                canvas = canvas,
                width = width,
                height = height,
                timeMs = timeMs,
                words = scene.words,
                stopMotionFps = smFps,
                accentHex = theme.accentHex,
                unit = unit,
                seed = scene.id + sceneIndex * 31
            )
        }
        if (scene.style.duochromeWash) {
            MotionGraphicsFxEngine.drawDuochromeWash(canvas, width, height, theme.accentHex)
        }
        if (scene.style.halftoneFilmFinish) {
            MotionGraphicsFxEngine.drawHalftoneAndFilmDust(
                canvas = canvas,
                width = width,
                height = height,
                elapsedMs = effElapsed,
                stopMotionFps = smFps,
                unit = unit,
                seed = scene.id + sceneIndex * 29
            )
        }

        // 5B. Auto stat counter card + draw-on arrow/circle (retention pack)
        if (retentionMotion) {
            RetentionMotionKit.autoStat(scene)?.let { stat ->
                val (bx, by, br) = RetentionMotionKit.boil(posterStep, scene.id * 17 + 3, unit)
                val box = heroRect ?: layout.stageRect
                canvas.save()
                canvas.translate(bx, by)
                canvas.rotate(br, box.centerX(), box.centerY())
                RetentionMotionKit.drawStatCard(
                    canvas, box, stat, elapsed,
                    RetentionMotionKit.onBeat(scene.startMs, RetentionMotionKit.STAT_AT_MS, beatGrid), unit, theme.accentHex, customTypeface,
                    onLeft = sceneIndex % 2 == 0
                )
                canvas.restore()
            }
            val target = heroDrawn
            if (target != null && !titleSheetHero && RetentionMotionKit.wantsPointer(scene.line)) {
                RetentionMotionKit.drawPointerMarks(
                    canvas, target, layout.stageRect, elapsed,
                    RetentionMotionKit.onBeat(scene.startMs, RetentionMotionKit.POINTER_AT_MS, beatGrid), unit, scene.id
                )
            }
        }
        if (isAeMode || scene.style.aeForegroundBokeh) {
            CinematicEditorialAeEngine.drawForegroundBokehFraming(
                canvas = canvas,
                width = width,
                height = height,
                sceneIndex = sceneIndex,
                progress = progress,
                elapsedMs = elapsed,
                unit = unit
            )
        }
        canvas.restoreToCount(exitSaved)

        // 6A. Built-In Animated Science Diagram / Manim Primitive (strictly inside diagramRect)
        layout.slots[FrameLayoutEngine.SlotType.DIAGRAM]?.let { diagRect ->
            ScienceDiagramRenderer.drawScienceDiagram(
                canvas = canvas,
                bounds = diagRect,
                type = scene.scienceDiagram,
                calloutText = scene.graphicCalloutText.ifBlank { scene.headline },
                elapsedMs = elapsed,
                progress = progress,
                unit = unit,
                accentHex = theme.accentHex
            )
        }

        // 6B. Live Script-Driven Blackboard / Whiteboard / Blueprint / Notebook Writer (strictly inside boardRect)
        layout.slots[FrameLayoutEngine.SlotType.BOARD]?.let { boardRect ->
            BoardWriterRenderer.drawLiveBoard(
                canvas = canvas,
                bounds = boardRect,
                surface = scene.boardSurface,
                rawLines = scene.boardLines,
                fallbackText = scene.graphicCalloutText.ifBlank { scene.line },
                progress = progress,
                unit = unit,
                accentHex = theme.accentHex,
                enableBoardPaperTear = enableBoardPaperTear
            )
        }

        // 6C. Signature Vox Motion Graphics Overlay (strictly inside overlayRect)
        layout.slots[FrameLayoutEngine.SlotType.OVERLAY]?.let { overlayRect ->
            if (autoMapPlace != null) {
                val autoRoute = OfflineGeoMapRenderer.detectRouteBetweenPlaces("${scene.style.mapRouteSpec} ${scene.line}")
                if (autoRoute != null) {
                    OfflineGeoMapRenderer.drawRealWorldMap(canvas, overlayRect, autoRoute, elapsed, progress, unit, theme.accentHex, customTypeface)
                } else {
                    OfflineGeoMapRenderer.drawPaperCountryZoom(canvas, overlayRect, autoMapPlace, elapsed, progress, unit, theme.accentHex, customTypeface)
                }
            } else {
                drawVoxGraphicOverlay(canvas, overlayRect, elapsed, scene, effectiveOverlay, wiggleDeg, unit, activePanelIndex = guidedPanelState?.activeIndex ?: 0)
                if (effectiveOverlay == VoxGraphicOverlay.STAT_COUNTER || effectiveOverlay == VoxGraphicOverlay.TIMELINE_ERAS || scene.scienceDiagram != ScienceDiagramType.NONE) {
                    ProPaperMotionKit.drawTrimPathGeometryAccent(canvas, overlayRect, progress, theme.accentHex, unit)
                }
            }
        }

        // 6D. Scanned-paper finish + cycling archival halftone texture (360ms stop-motion texture shift)
        if (retentionMotion) {
            RetentionMotionKit.drawPaperFinish(canvas, width, height, unit)
            ProPaperMotionKit.drawCyclingArchivalTexture(canvas, width, height, timeMs)
        }

        // 7. Jagged-mask offset lower third for source citations
        if (scene.sourceCitation.isNotBlank()) {
            ProPaperMotionKit.drawJaggedLowerThird(
                canvas = canvas,
                width = width,
                height = height,
                label = scene.sourceCitation,
                elapsedMs = elapsed,
                unit = unit,
                accentHex = theme.accentHex,
                customTypeface = customTypeface
            )
        }

        // 7b. v10.31 Universal cinema depth vignette + bottom caption contrast scrim
        CinemaPolishAndTransitionsRenderer.drawCinemaDepthVignette(canvas, width, height, scene.style.showCaptions)

        // 8. Word-synced captions (all styles + per-scene scale & vertical offset)
        if (scene.style.showCaptions) {
            val cScale = scene.style.captionScale.coerceIn(0.6f, 1.5f)
            val effVerticalPos = (captionVerticalPos + scene.style.captionOffsetY).coerceIn(-0.45f, 0.35f)
            val capAnchorY = layout.captionBaselineY + scene.style.captionOffsetY * height * 0.35f
            canvas.save()
            if (cScale != 1.0f) {
                canvas.scale(cScale, cScale, width * 0.5f, capAnchorY)
            }
            val handledCustom = CinemaPolishAndTransitionsRenderer.drawCustomStyleCaptionsIfSelected(
                canvas = canvas,
                width = width,
                height = height,
                marginX = marginX,
                defaultBaselineY = layout.captionBaselineY,
                timeMs = timeMs,
                scene = scene,
                style = captionStyle,
                verticalPos = effVerticalPos,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
            if (!handledCustom) {
                drawSyncedCaptions(canvas, width, marginX, capAnchorY, timeMs, scene, unit)
            }
            canvas.restore()
        }

        // 8a. v10.22 Animated hand-drawn arrows, circles, underlines & highlighter sweeps
        if (scene.customAnnotations.isNotEmpty()) {
            DynamicSceneTemplatesRenderer.drawCustomAnnotations(
                canvas = canvas,
                width = width,
                height = height,
                annotations = scene.customAnnotations,
                elapsedMs = elapsed,
                unit = unit
            )
        }

        // 8b. v10.21 User-editable custom on-screen text labels / stickers
        if (scene.customTextOverlays.isNotEmpty()) {
            DynamicSceneTemplatesRenderer.drawCustomTextOverlays(
                canvas = canvas,
                width = width,
                height = height,
                overlays = scene.customTextOverlays,
                elapsedMs = elapsed,
                unit = unit,
                customTypeface = customTypeface
            )
        }

        // 9. v10.9 Cinema Documentary Corner HUD (replaces full-screen chapter cards & removes cartoon puppet)
        CinemaEditorialKit.drawDocumentaryCornerHud(
            canvas = canvas,
            width = width,
            height = height,
            scene = scene,
            sceneIndex = sceneIndex,
            totalScenes = totalScenes,
            channelWatermark = channelWatermark,
            unit = unit,
            customTypeface = customTypeface
        )

        if (showRetentionBar) {
            val denom = if (totalVideoDurationMs > 0L) totalVideoDurationMs.toFloat() else max(1L, scene.endMs).toFloat()
            val overall = (timeMs / denom).coerceIn(0f, 1f)
            SpecialSceneEffectsRenderer.drawRetentionProgressBar(canvas, width, overall, theme.accentHex, unit, totalScenes)
        }
        if (showSubscribeStamp && sceneIndex == totalScenes - 1) {
            val remaining = (scene.endMs - timeMs).coerceAtLeast(0L)
            SpecialSceneEffectsRenderer.drawSubscribeCtaStamp(
                canvas = canvas,
                width = width,
                height = height,
                remainingMs = remaining,
                channelName = channelWatermark,
                wiggleDeg = wiggleDeg,
                unit = unit,
                customTypeface = customTypeface
            )
        }
        if (enablePaperTearHook && !isComicStoryMode && sceneIndex == 0 && elapsed <= 650L) {
            SpecialSceneEffectsRenderer.drawPaperTearHookOpener(canvas, width, height, elapsed, unit)
        }

        // v9.2 Viral Documentary Visual FX & Transitions (Film Burn, Ink-Bleed, CRT Glitch, Spotlight, Radar, Halftone, Before/After Wipe)
        ViralParticlesAndVfxRenderer.drawVfxOverlay(
            canvas = canvas,
            preset = resolvedVfx.vfx,
            width = width,
            height = height,
            progress = progress,
            elapsedMs = elapsed,
            unit = unit
        )

        canvas.restoreToCount(cameraSaved)

        if (isComicStoryMode) {
            // v14.7.0 Quote-Aware & Editable Comic Speech Bubble Auto-Pop
            val wantsBubble = effectiveOverlay == VoxGraphicOverlay.NONE && (
                scene.style.comicBubbleText.isNotBlank() ||
                    (scene.style.comicAutoQuoteBubble && ComicAndMangaOverlaysRenderer.extractQuotedDialogue(scene.line).isNotBlank())
                )
            if (wantsBubble) {
                val bScale = scene.style.comicBubbleScale.coerceIn(0.55f, 1.65f)
                val bubW = (width * 0.80f * bScale).coerceIn(width * 0.36f, width - 20f * unit)
                val bubH = (height * 0.16f * bScale).coerceIn(88f * unit, height * 0.34f)
                val cx = width * (0.5f + scene.style.comicBubbleOffsetX.coerceIn(-0.42f, 0.42f))
                val cy = height * (0.21f + scene.style.comicBubbleOffsetY.coerceIn(-0.14f, 0.68f))
                val bubLeft = (cx - bubW * 0.5f).coerceIn(10f * unit, (width - bubW - 10f * unit).coerceAtLeast(10f * unit))
                val bubTop = (cy - bubH * 0.5f).coerceIn(10f * unit, (height - bubH - 10f * unit).coerceAtLeast(10f * unit))
                ComicAndMangaOverlaysRenderer.drawComicSpeechBubble(
                    canvas = canvas,
                    bounds = RectF(bubLeft, bubTop, bubLeft + bubW, bubTop + bubH),
                    scene = scene,
                    progress = guidedPanelState?.localProgress ?: progress,
                    unit = unit,
                    activePanelIndex = guidedPanelState?.activeIndex ?: 0
                )
            }
            ComicAndMangaOverlaysRenderer.drawComicNarratorBoxAndActionSfx(
                canvas = canvas,
                width = width,
                height = height,
                scene = scene,
                elapsedMs = elapsed,
                progress = progress,
                unit = unit
            )
            ComicAndMangaOverlaysRenderer.drawComicImpactFlash(
                canvas = canvas,
                width = width,
                height = height,
                scene = scene,
                elapsedMs = elapsed
            )
        }

        ProPaperMotionKit.drawDirectionalSceneLight(canvas, width, height, sceneIndex, theme.accentHex)
        ProPaperMotionKit.drawAgslLensBeatPass(canvas, width, height, RetentionMotionKit.beatPulse(timeMs, beatGrid))
        ProPaperMotionKit.drawViewfinderHud(canvas, width, height, timeMs, max(totalVideoDurationMs, scene.endMs), unit)

        // v16.3.0 Floating Step-by-Step Upgrade HUD Card (drawn above scene/VFX, cleanly beneath transitions)
        if (isStepHudOverlay) {
            CinemaPolishAndTransitionsRenderer.drawStepProgressHud(
                canvas = canvas,
                width = width,
                height = height,
                scene = scene,
                sceneIndex = sceneIndex,
                totalScenes = totalScenes,
                elapsedMs = elapsed,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
        }

        // v10.34 Scene Cut Transitions (including 13 stop-motion Torn-Paper rips & v16.3.0 Laser/Split wipes), Global Color Grade & Letterbox
        CinemaPolishAndTransitionsRenderer.drawSceneTransition(
            canvas = canvas,
            width = width,
            height = height,
            transition = scene.transitionType,
            elapsedMs = elapsed,
            accentHex = theme.accentHex,
            unit = unit,
            sceneSeed = scene.id + sceneIndex * 7,
            prevBackgroundBmp = prevBackgroundBmp
        )

        // v10.36.3 3-Second Hook Pattern Interrupt Opener drawn ABOVE Scene 1 cut transition so it is never hidden by DIP_TO_BLACK
        // v14.7.0 1.5s Climax Teaser Flash Hook on Scene 1
        if (sceneIndex == 0 && scene.style.shortsClimaxTeaserHook && elapsed <= 1450L) {
            ComicAndMangaOverlaysRenderer.drawShortsClimaxTeaserHook(canvas, width, height, elapsed, unit)
        }
        // v14.7.0 Seamless Shorts Loop visual wrap-bridge on final 300ms
        if (scene.style.shortsSeamlessLoop && sceneIndex == totalScenes - 1 && progress >= 0.90f) {
            val bridgeAlpha = (((progress - 0.90f) / 0.10f).coerceIn(0f, 1f) * 85f).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.argb(bridgeAlpha, 10, 12, 18) })
        }
        if (sceneIndex == 0 && enablePaperTearHook && !isComicStoryMode && elapsed < 2600L) {
            TornPaperMotionRenderer.drawHookPatternInterrupt(
                canvas = canvas,
                width = width,
                height = height,
                elapsedMs = elapsed,
                accentHex = theme.accentHex,
                unit = unit
            )
        }
        CinemaPolishAndTransitionsRenderer.applyGlobalColorGrade(canvas, width, height, colorGrade)
        CinemaPolishAndTransitionsRenderer.drawAnamorphicLetterbox(canvas, width, height, letterbox235)

        // v9.2 YouTube End-Screen Outro Card (Last 8s of full video)
        if (enableEndScreenOutro && totalVideoDurationMs > 10_000L) {
            val outroStartMs = totalVideoDurationMs - 8_000L
            if (timeMs >= outroStartMs) {
                val outroProg = ((timeMs - outroStartMs) / 8_000f).coerceIn(0f, 1f)
                ViralParticlesAndVfxRenderer.drawYouTubeEndScreenOutro(
                    canvas = canvas,
                    width = width,
                    height = height,
                    outroProgress = outroProg,
                    channelName = channelWatermark,
                    channelLogoBitmap = channelLogoBitmap,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }
        }

        if (filmGrainVignette) {
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width / 2f, height / 2f, max(width, height) * 0.72f,
                    intArrayOf(0x00000000, 0x00000000, 0x55000000),
                    floatArrayOf(0f, 0.62f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vigPaint)

            val htPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x18FFFFFF }
            for (hr in 0 until 5) {
                for (hc in 0 until 7) {
                    canvas.drawCircle(
                        width - (70f + hc * 22f) * unit,
                        (120f + hr * 22f) * unit,
                        (3.2f - hr * 0.4f).coerceAtLeast(1.2f) * unit,
                        htPaint
                    )
                }
            }
            val grainPaint = Paint().apply { color = 0x1AFFFFFF }
            var gSeed = posterStep * 7919 + 13
            for (g in 0 until 28) {
                gSeed = (gSeed * 1103515245 + 12345) and 0x7fffffff
                val gx = (gSeed % width).toFloat()
                gSeed = (gSeed * 1103515245 + 12345) and 0x7fffffff
                val gy = (gSeed % height).toFloat()
                canvas.drawCircle(gx, gy, 1.8f * unit, grainPaint)
            }
        }

        // 11. Fallback torn-paper rip when legacy paperWipeTransition flag is enabled on a HARD_CUT beat
        if (scene.style.paperWipeTransition && sceneIndex > 0 && scene.transitionType == SceneTransitionType.HARD_CUT && elapsed < TornPaperMotionRenderer.TORN_TRANSITION_DURATION_MS) {
            TornPaperMotionRenderer.drawTornTransition(
                canvas = canvas,
                width = width,
                height = height,
                transition = SceneTransitionType.PAPER_WIPE,
                elapsedMs = elapsed,
                accentHex = theme.accentHex,
                unit = unit,
                sceneSeed = scene.id + sceneIndex * 7
            )
        }
    }

    private fun drawVoxGraphicOverlay(
        canvas: Canvas,
        bounds: RectF,
        elapsedMs: Long,
        scene: SceneBeat,
        overlayType: VoxGraphicOverlay,
        wiggleDeg: Float,
        unit: Float,
        activePanelIndex: Int = 0
    ) {
        val t = easeOutCubic(((elapsedMs - 160L).coerceAtLeast(0L) / 650f).coerceIn(0f, 1f))
        if (t <= 0.01f) return
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val label = scene.graphicCalloutText.ifBlank { scene.headline }.take(28)

        if (TornPaperMotionRenderer.isTornOverlay(overlayType)) {
            TornPaperMotionRenderer.drawOverlay(
                canvas = canvas,
                bounds = bounds,
                scene = scene,
                overlay = overlayType,
                elapsedMs = elapsedMs,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
            return
        }

        if (ComicAndMangaOverlaysRenderer.isComicOverlay(overlayType)) {
            val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
            val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
            ComicAndMangaOverlaysRenderer.drawOverlay(
                canvas = canvas,
                bounds = bounds,
                scene = scene,
                overlay = overlayType,
                elapsedMs = elapsedMs,
                progress = ovProgress,
                accentHex = theme.accentHex,
                unit = unit,
                activePanelIndex = activePanelIndex
            )
            return
        }

        if (MythologyOverlaysAndVfxRenderer.isMythologyOverlay(overlayType)) {
            val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
            val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
            MythologyOverlaysAndVfxRenderer.drawOverlay(
                canvas = canvas,
                bounds = bounds,
                scene = scene,
                overlay = overlayType,
                elapsedMs = elapsedMs,
                progress = ovProgress,
                accentHex = theme.accentHex,
                unit = unit
            )
            return
        }

        if (ScienceDocumentaryOverlaysRenderer.isScienceDocOverlay(overlayType)) {
            val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
            val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
            ScienceDocumentaryOverlaysRenderer.drawOverlay(
                canvas = canvas,
                bounds = bounds,
                scene = scene,
                overlay = overlayType,
                elapsedMs = elapsedMs,
                progress = ovProgress,
                accentHex = theme.accentHex,
                unit = unit
            )
            return
        }

        if (AllGenreMotionOverlaysRenderer.isAllGenreOverlay(overlayType)) {
            val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
            val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
            val absMs = scene.startMs + elapsedMs
            val binIdx = (absMs / max(1, envelopeBinMs)).toInt()
            val envEnergy = speechEnvelope.getOrNull(binIdx) ?: (0.35f + 0.35f * kotlin.math.abs(kotlin.math.sin(elapsedMs / 160.0)).toFloat())
            AllGenreMotionOverlaysRenderer.drawOverlay(
                canvas = canvas,
                bounds = bounds,
                scene = scene,
                overlay = overlayType,
                elapsedMs = elapsedMs,
                progress = ovProgress,
                accentHex = theme.accentHex,
                unit = unit,
                speechEnergy = envEnergy,
                customTypeface = customTypeface
            )
            return
        }

        when (overlayType) {
            VoxGraphicOverlay.NONE -> Unit

            VoxGraphicOverlay.VS_SPLIT_SCREEN -> {
                val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
                val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
                SpecialSceneEffectsRenderer.drawVsSplitScreen(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    headline = scene.headline,
                    progress = ovProgress,
                    wiggleDeg = wiggleDeg,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.COMIC_PANEL_PAN -> {
                val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
                val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
                SpecialSceneEffectsRenderer.drawComicPanelPan(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    line = scene.line,
                    progress = ovProgress,
                    wiggleDeg = wiggleDeg,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.RED_STRING_BOARD -> {
                val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
                val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
                SpecialSceneEffectsRenderer.drawRedStringBoard(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    headline = scene.headline,
                    progress = ovProgress,
                    wiggleDeg = wiggleDeg,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.REDACTION_CENSOR -> {
                val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
                val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
                SpecialSceneEffectsRenderer.drawRedactionCensor(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    headline = scene.headline,
                    progress = ovProgress,
                    wiggleDeg = wiggleDeg,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.GEO_FLIGHT_PATH -> {
                val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
                val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
                CinemaEditorialKit.drawGlassRouteCard(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    elapsedMs = elapsedMs,
                    progress = ovProgress,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.STAT_COUNTER -> {
                CinemaEditorialKit.drawBigStatReveal(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    headline = scene.headline,
                    elapsedMs = elapsedMs,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.BAR_CHART -> {
                val boxW = min(bounds.width() * 0.92f, 520f * unit)
                val boxH = min(bounds.height() * 0.90f, 260f * unit)
                val left = bounds.centerX() - boxW / 2f
                val top = bounds.centerY() - boxH / 2f
                val rect = RectF(left, top, left + boxW, top + boxH)
                canvas.save()
                canvas.clipRect(bounds)
                canvas.drawRoundRect(rect, 14f * u, 14f * u, cardFillPaint)
                canvas.drawRoundRect(rect, 14f * u, 14f * u, cardStrokePaint)
                val heights = listOf(0.35f, 0.62f, 0.92f)
                val barW = boxW * 0.16f
                val gap = (boxW - barW * 3f) / 4f
                val baseY = rect.bottom - 22f * u
                val maxBarH = (boxH - 72f * u).coerceAtLeast(24f)
                heights.forEachIndexed { idx, hRatio ->
                    val bx = rect.left + gap + idx * (barW + gap)
                    val bh = maxBarH * hRatio * t
                    val barPaint = if (idx == 2) accentPaint else cardStrokePaint
                    canvas.drawRect(RectF(bx, baseY - bh, bx + barW, baseY), barPaint)
                }
                FrameLayoutEngine.fitTextSize(badgePaint, label, boxW - 32f * u, 24f * u, 14f * u)
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(badgePaint, label, boxW - 32f * u), rect.left + 16f * u, rect.top + 32f * u, badgePaint)
                canvas.restore()
            }

            VoxGraphicOverlay.HIGHLIGHT_CIRCLE,
            VoxGraphicOverlay.CALLOUT_ARROW -> {
                CinemaEditorialKit.drawPointerCallout(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    elapsedMs = elapsedMs,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.NEWSPAPER_QUOTE -> {
                drawTypographyCardInBounds(canvas, scene.line, bounds, wiggleDeg, unit)
                val hlBand = RectF(bounds.left + 26f * u, bounds.centerY() - 12f * u, bounds.right - 26f * u, bounds.centerY() + 14f * u)
                CinemaEditorialKit.drawHighlighterSweep(canvas, hlBand, t, theme.accentHex)
            }

            VoxGraphicOverlay.WORLD_MAP_ROUTE -> {
                OfflineGeoMapRenderer.drawRealWorldMap(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = scene.graphicCalloutText.ifBlank { scene.headline },
                    elapsedMs = elapsedMs,
                    progress = t,
                    unit = unit,
                    accentHex = theme.accentHex,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.TIMELINE_ERAS -> {
                val sceneDurMs = max(1L, scene.endMs - scene.startMs).toFloat()
                val ovProgress = (elapsedMs / sceneDurMs).coerceIn(0f, 1f)
                CinemaEditorialKit.drawGoldMilestoneTimeline(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = scene.graphicCalloutText,
                    headline = scene.headline,
                    progress = ovProgress,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.FORMULA_BLACKBOARD -> {
                val parts = scene.graphicCalloutText.split("|").map { it.trim() }
                val formula = parts.getOrElse(0) { "E = mc²" }.ifBlank { "E = mc²" }
                val meaning = parts.getOrElse(1) { "SCIENTIFIC PRINCIPLE" }
                val boxW = bounds.width()
                val boxH = min(bounds.height(), 210f * unit)
                val left = bounds.left
                val top = bounds.centerY() - boxH / 2f
                canvas.save()
                canvas.clipRect(bounds)
                val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF00F2420.toInt() }
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 5f * u; color = 0xFFD4A373.toInt()
                }
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 14f * u, 14f * u, boardPaint)
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 14f * u, 14f * u, framePaint)

                val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFAF8F0.toInt()
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                    textAlign = Paint.Align.CENTER
                }
                FrameLayoutEngine.fitTextSize(eqPaint, formula, boxW - 44f * u, 50f * u, 20f * u)
                val safeFormula = FrameLayoutEngine.ellipsizeToFit(eqPaint, formula, boxW - 44f * u)
                val eqY = top + boxH * 0.48f
                canvas.drawText(safeFormula, bounds.centerX(), eqY, eqPaint)

                val ulW = eqPaint.measureText(safeFormula).coerceAtMost(boxW - 48f * u) * t
                val ulPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex; strokeWidth = 4f * u }
                canvas.drawLine(bounds.centerX() - ulW / 2f, eqY + 14f * u, bounds.centerX() + ulW / 2f, eqY + 14f * u, ulPaint)

                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.accentHex
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                FrameLayoutEngine.fitTextSize(subPaint, meaning.uppercase(), boxW - 40f * u, 24f * u, 13f * u)
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(subPaint, meaning.uppercase(), boxW - 40f * u), bounds.centerX(), top + boxH * 0.80f, subPaint)
                canvas.restore()
            }

            VoxGraphicOverlay.HYPOTHESIS_SPLIT -> {
                CinemaEditorialKit.drawBigStatReveal(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = scene.headline.ifBlank { label.substringBefore("|") },
                    headline = scene.headline,
                    elapsedMs = elapsedMs,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.CINEMA_DASH_BULLETS -> {
                CinemaEditorialKit.drawStaggeredDashBullets(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = scene.graphicCalloutText,
                    line = scene.line,
                    elapsedMs = elapsedMs,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.CINEMA_THEORY_CARDS -> {
                if (scene.style.visualTemplate == "TRIPTYCH_THREE_PANELS") return
                CinemaEditorialKit.drawNumberedTheoryCards(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = scene.graphicCalloutText,
                    line = scene.line,
                    elapsedMs = elapsedMs,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.KINETIC_HIGHLIGHT -> {
                val phrase = scene.graphicCalloutText.ifBlank { scene.headline.ifBlank { "WHY DOES THIS HAPPEN?" } }
                val kpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111111.toInt()
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val maxW = (bounds.width() - 48f * u).coerceAtLeast(80f)
                FrameLayoutEngine.fitTextSize(kpPaint, phrase, maxW, 42f * u, 18f * u)
                val safePhrase = FrameLayoutEngine.ellipsizeToFit(kpPaint, phrase, maxW)
                val tw = kpPaint.measureText(safePhrase)
                val fm = kpPaint.fontMetrics
                val cy = bounds.centerY() - (fm.ascent + fm.descent) / 2f
                val padX = 22f * u
                val hlLeft = bounds.centerX() - tw / 2f - padX
                val hlRight = hlLeft + (tw + padX * 2f) * t
                canvas.save()
                canvas.clipRect(bounds)
                canvas.drawRoundRect(
                    RectF(hlLeft, cy + fm.ascent - 10f * u, hlRight, cy + fm.descent + 10f * u),
                    10f * u,
                    10f * u,
                    accentPaint
                )
                canvas.drawText(safePhrase, bounds.centerX(), cy, kpPaint)
                canvas.restore()
            }

            else -> Unit
        }
    }

    private fun animateNumericLabel(label: String, progress: Float): String {
        val m = Regex("""(\d+)""").find(label) ?: return label
        val target = m.groupValues[1].toIntOrNull() ?: return label
        val current = max(1, (target * progress).toInt())
        return label.replaceRange(m.range, current.toString())
    }

    private fun drawCoverParallax(canvas: Canvas, bmp: Bitmap, width: Int, height: Int, progress: Float) {
        val ease = progress * progress * (3f - 2f * progress)
        val zoom = 1.02f + 0.02f * ease
        val scale = max(width.toFloat() / bmp.width, height.toFloat() / bmp.height) * zoom
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val dx = (width - drawW) / 2f + (progress - 0.5f) * (drawW - width) * 0.35f
        val dy = (height - drawH) / 2f
        canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(dx, dy, dx + drawW, dy + drawH), bitmapPaint)
    }

    private fun drawTypographyCardInBounds(
        canvas: Canvas,
        line: String,
        bounds: RectF,
        wiggleDeg: Float,
        unit: Float
    ) {
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val cardW = bounds.width() * 0.96f
        val cardH = min(bounds.height() * 0.90f, 340f * unit)
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val cardRect = RectF(cx - cardW / 2f, cy - cardH / 2f, cx + cardW / 2f, cy + cardH / 2f)
        canvas.save()
        canvas.clipRect(bounds)
        canvas.rotate(wiggleDeg * 0.5f, cx, cy)
        canvas.drawRoundRect(
            RectF(cardRect.left + 8f * u, cardRect.top + 10f * u, cardRect.right + 8f * u, cardRect.bottom + 10f * u),
            16f * u,
            16f * u,
            shadowPaint
        )
        canvas.drawRoundRect(cardRect, 16f * u, 16f * u, cardFillPaint)
        canvas.drawRoundRect(cardRect, 16f * u, 16f * u, cardStrokePaint)

        // Auto-fit quote font size so wrapped lines fit cleanly inside cardH
        val maxTextW = (cardW - 56f * u).coerceAtLeast(80f)
        var qSize = 38f * u
        quotePaint.textSize = qSize
        var lines = wrapText(line, maxTextW, quotePaint)
        while ((lines.size * qSize * 1.28f > cardH - 36f * u) && qSize > 16f * u) {
            qSize -= 2f * u
            quotePaint.textSize = qSize
            lines = wrapText(line, maxTextW, quotePaint)
        }
        val lineH = qSize * 1.25f
        val maxLines = max(1, ((cardH - 28f * u) / lineH).toInt())
        val shown = lines.take(maxLines)
        val startY = cy - ((shown.size - 1) * lineH) / 2f + qSize * 0.34f
        shown.forEachIndexed { i, ln ->
            canvas.drawText(ln, cx, startY + i * lineH, quotePaint)
        }
        canvas.restore()
    }

    private fun drawSyncedCaptions(
        canvas: Canvas,
        width: Int,
        marginX: Float,
        bottomY: Float,
        timeMs: Long,
        scene: SceneBeat,
        unit: Float
    ) {
        if (scene.words.isEmpty()) return
        val activeIdx = scene.words.indexOfLast { timeMs >= it.startMs }.coerceAtLeast(0)
        val chunkSize = if (width < 1100) 4 else 6
        val chunkStart = (activeIdx / chunkSize) * chunkSize
        val chunk = scene.words.subList(chunkStart, min(scene.words.size, chunkStart + chunkSize))

        val fullChunkStr = chunk.joinToString(" ") { it.word }
        val maxCaptionW = (width - marginX * 2f - 24f * unit).coerceAtLeast(120f)
        val fittedSize = FrameLayoutEngine.fitTextSize(captionPaint, fullChunkStr, maxCaptionW, 44f * unit, 22f * unit)

        val outlinePaint = Paint(captionPaint).apply {
            textSize = fittedSize
            color = 0xEE0B0E14.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 7f * unit
            strokeJoin = Paint.Join.ROUND
        }
        val normalFill = Paint(captionPaint).apply {
            textSize = fittedSize
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(8f * unit, 0f, 3f * unit, 0xCC000000.toInt())
        }
        val activeFill = Paint(normalFill).apply {
            color = theme.accentHex
        }

        val spaceW = normalFill.measureText(" ")
        val wordWidths = chunk.map { normalFill.measureText(it.word) }
        val totalW = wordWidths.sum() + spaceW * max(0, chunk.size - 1)

        val emphSet = scene.style.emphasizedWords
            .split(',', ';', '|')
            .map { it.trim().lowercase().replace(Regex("""[^\p{L}\p{N}%]"""), "") }
            .filter { it.length >= 2 }
            .toSet()
        val keyFill = Paint(normalFill).apply { color = 0xFFFFD43B.toInt() }
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFD43B.toInt()
            style = Paint.Style.FILL
        }
        val darkTextFill = Paint(normalFill).apply {
            color = 0xFF111318.toInt()
            clearShadowLayer()
        }
        var x = (width - totalW) / 2f
        chunk.forEachIndexed { idx, cw ->
            val isCurrent = (chunkStart + idx) == activeIdx
            val cleanWord = cw.word.lowercase().replace(Regex("""[^\p{L}\p{N}%]"""), "")
            val isKey = (cleanWord in emphSet) || (retentionMotion && RetentionMotionKit.isKeyWord(cw.word, chunkStart + idx))
            val w = wordWidths[idx]
            val wordT = ((timeMs - cw.startMs) / 220f).coerceIn(0f, 1f)
            // v14.0.0 Viral Shorts captions: power words get a 22% spring pop + paper highlighter pill; active words bounce 10%!
            val pop = when {
                isKey && isCurrent -> 1f + 0.22f * (1f - easeOutCubic(wordT))
                isCurrent -> 1f + 0.10f * (1f - easeOutCubic(wordT))
                else -> 1f
            }
            canvas.save()
            if (pop != 1f) canvas.scale(pop, pop, x + w / 2f, bottomY - fittedSize * 0.3f)
            if (isKey && isCurrent) {
                val padX = 9f * unit
                val pillRect = RectF(x - padX, bottomY - fittedSize * 0.92f, x + w + padX, bottomY + fittedSize * 0.22f)
                canvas.drawRoundRect(pillRect, 10f * unit, 10f * unit, pillPaint)
                canvas.drawText(cw.word, x, bottomY, darkTextFill)
            } else {
                canvas.drawText(cw.word, x, bottomY, outlinePaint)
                canvas.drawText(cw.word, x, bottomY, if (isCurrent) activeFill else if (isKey) keyFill else normalFill)
            }
            canvas.restore()
            x += w + spaceW
        }
    }

    private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    /** v13.7.0 Smooth voice-envelope sampler (0..1) so paper cutouts subtly breathe with narration. */
    private fun sampleSpeechEnergy(timeMs: Long): Float {
        if (speechEnvelope.isEmpty() || envelopeBinMs <= 0) return 0f
        val pos = (timeMs.coerceAtLeast(0L).toFloat() / envelopeBinMs.toFloat())
        val idx0 = pos.toInt().coerceIn(0, speechEnvelope.lastIndex)
        val idx1 = (idx0 + 1).coerceIn(0, speechEnvelope.lastIndex)
        val frac = (pos - idx0).coerceIn(0f, 1f)
        val v = speechEnvelope[idx0] * (1f - frac) + speechEnvelope[idx1] * frac
        return v.coerceIn(0f, 1f)
    }

    private fun springOvershoot(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        return (1.0 - exp(-6.0 * t) * cos(10.0 * t)).toFloat()
    }
}
