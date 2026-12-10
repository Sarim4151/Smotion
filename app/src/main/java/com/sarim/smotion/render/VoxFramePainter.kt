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
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.HostPuppetPersona
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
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
    private val beatGrid: BeatGrid.Grid? = null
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
        color = if (theme == VoxTheme.EDITORIAL_DARK) Color.BLACK else theme.inkHex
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
        layers: List<DecodedMediaLayer>
    ) {
        val unit = min(width, height) / 1080f
        val sceneDur = max(1L, scene.endMs - scene.startMs).toFloat()
        val elapsed = (timeMs - scene.startMs).coerceAtLeast(0L)
        val progress = (elapsed / sceneDur).coerceIn(0f, 1f)

        badgePaint.textSize = 28f * unit
        headlinePaint.textSize = 58f * unit
        quotePaint.textSize = 38f * unit
        statTextPaint.textSize = 50f * unit
        captionPaint.textSize = 42f * unit
        captionActivePaint.textSize = 42f * unit
        redPenPaint.strokeWidth = 8f * unit
        arrowPaint.strokeWidth = 7f * unit
        arrowPaint.pathEffect = DashPathEffect(floatArrayOf(16f * unit, 10f * unit), 0f)

        val posterStep = if (posterize12Fps) floor(timeMs / 83.33).toInt() else (timeMs / 16).toInt()
        val wiggleDeg = sin(posterStep * 2.1).toFloat() * 1.4f

        // 0A. v9.3 Lemmino / Johnny Harris Full-Screen Documentary Chapter Title Card (first 1,100ms)
        if (ScienceDocumentaryOverlaysRenderer.drawDocumentaryChapterCard(
                canvas = canvas,
                width = width,
                height = height,
                scene = scene,
                sceneIndex = sceneIndex,
                elapsedMs = elapsed,
                channelWatermark = channelWatermark,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
        ) {
            return
        }

        // 0B. If the full-screen WHAT / IF / WHY Act Bumper is active (first 850ms), render it cleanly alone
        if (ScienceDiagramRenderer.drawActBumperIfActive(
                canvas = canvas,
                width = width,
                height = height,
                act = scene.storyAct,
                showActBumper = scene.showActBumper,
                elapsedMs = elapsed,
                headline = scene.headline,
                channelWatermark = channelWatermark,
                unit = unit,
                accentHex = theme.accentHex
            )
        ) {
            return
        }

        // v9.2 AI Auto-VFX Director resolution + Impact Camera Shake + 3D Parallax Drift
        val resolvedVfx = AutoVfxDirector.resolveForScene(
            scene = scene,
            sceneIndex = sceneIndex,
            autoEnabled = autoVfxDirectorEnabled
        )
        val (shakeDx, shakeDy) = ViralParticlesAndVfxRenderer.computeImpactShakeOffset(
            elapsedMs = elapsed,
            enabled = resolvedVfx.impactShake || (retentionMotion && sceneIndex == 0),
            unit = unit
        )
        val (parallaxDx, parallaxDy) = if (resolvedVfx.parallax3D) {
            ViralParticlesAndVfxRenderer.computeParallaxDrift(progress, unit)
        } else {
            0f to 0f
        }
        val cameraSaved = canvas.save()
        if (scene.guidedComicPanelPan) {
            ComicAndMangaOverlaysRenderer.applyGuidedPanelCamera(canvas, width, height, progress)
        } else {
            CinemaPolishAndTransitionsRenderer.applyCameraMotionPreset(canvas, width, height, scene.cameraMotion, progress)
            if (shakeDx != 0f || shakeDy != 0f || parallaxDx != 0f || parallaxDy != 0f) {
                canvas.translate(shakeDx + parallaxDx * 0.35f, shakeDy + parallaxDy * 0.35f)
            }
        }
        if (retentionMotion) {
            val punch = RetentionMotionKit.hookSlamScale(sceneIndex, elapsed) *
                RetentionMotionKit.pacingPunchScale(scene.startMs, elapsed, sceneDur.toLong(), beatGrid)
            if (punch != 1f) canvas.scale(punch, punch, width / 2f, height / 2f)
        }

        val collageLook = if (collageKitEnabled) CollageMotionKit.lookFor(scene, sceneIndex) else null
        // 1. Tactile Paper-Cutout Collage World OR imported background photo/video/GIF
        val bgLayer = layers.firstOrNull { it.role == AssetRole.BACKGROUND }
        val bgBitmap = bgLayer?.frameAt(elapsed)
        fun drawBackgroundTo(target: Canvas) {
        if (bgBitmap != null) {
            target.drawColor(theme.bgHex)
            drawCoverParallax(target, bgBitmap, width, height, progress)
            if (scene.style.backgroundDim > 0.01f) {
                dimPaint.alpha = (scene.style.backgroundDim.coerceIn(0f, 0.85f) * 255).toInt()
                target.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
            }
        } else if (collageLook != null) {
            CollageMotionKit.drawBackground(target, width, height, theme, scene, sceneIndex, collageLook, progress, posterStep, elapsed, unit)
        } else {
            PaperCollageSceneryRenderer.drawPaperCollageWorld(
                canvas = target,
                width = width,
                height = height,
                theme = theme,
                scene = scene,
                sceneIndex = sceneIndex,
                progress = progress,
                posterStep = posterStep,
                unit = unit
            )
        }
        }
        if (retentionMotion && collageLook == CollageMotionKit.Look.DIORAMA) {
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
        val useCutout = scene.assets.firstOrNull { it.role == AssetRole.MAIN_SUBJECT }?.useStickerCutout ?: true
        val mainBmp = if (rawMainBmp != null && useCutout) {
            StickerCutoutProcessor.makeVoxSticker(rawMainBmp, seed = scene.id)
        } else {
            rawMainBmp
        }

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
        val hasOverlay = effectiveOverlay != VoxGraphicOverlay.NONE || autoMapPlace != null
        val showProceduralProp = mainBmp == null && !hasBoard && !hasDiagram
        val hasHero = mainBmp != null || showProceduralProp

        val activeSlots = buildList {
            if (hasHero) add(FrameLayoutEngine.SlotType.HERO)
            if (hasDiagram) add(FrameLayoutEngine.SlotType.DIAGRAM)
            if (hasBoard) add(FrameLayoutEngine.SlotType.BOARD)
            if (hasOverlay) add(FrameLayoutEngine.SlotType.OVERLAY)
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
        val titleSheetHero = collageLook == CollageMotionKit.Look.TITLE_CARD && mainBmp == null && showProceduralProp
        if (scene.style.showHeadline && collageLook == CollageMotionKit.Look.RIBBON) {
            CollageMotionKit.drawRibbonBanner(canvas, width, layout.headerTop, scene.headline.ifBlank { channelWatermark }, elapsed, unit, customTypeface, typewriter = retentionMotion && RetentionMotionKit.wantsTypewriter(scene))
        } else if (scene.style.showHeadline && !titleSheetHero) {
            PaperCollageSceneryRenderer.drawTornNewspaperMasthead(
                canvas = canvas,
                width = width,
                topY = layout.headerTop,
                headline = scene.headline.ifBlank { channelWatermark },
                elapsedMs = elapsed,
                unit = unit,
                customTypeface = customTypeface,
                typewriter = retentionMotion && RetentionMotionKit.wantsTypewriter(scene)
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
            if (mainBmp != null) {
                val maxW = heroRect.width() * 0.92f * scene.style.subjectScale
                val maxH = heroRect.height() * 0.92f * scene.style.subjectScale
                val baseScale = min(maxW / mainBmp.width, maxH / mainBmp.height)

                var scale = baseScale
                var squash = 0f // squash & stretch: +x wider/shorter, -x taller/thinner
                var tx = 0f
                var ty = 0f
                var rot = wiggleDeg

                val anim = if (retentionMotion && sceneIndex == 0) MotionPreset.COLLAGE_BURST else scene.animation
                when (anim) {
                    MotionPreset.POP_IN -> {
                        val t = (elapsed / 500f).coerceIn(0f, 1f)
                        val spring = springOvershoot(t)
                        scale = baseScale * (0.2f + 0.8f * spring)
                        squash = sin(t * PI).toFloat() * 0.10f
                        rot = -3.2f + wiggleDeg
                    }
                    MotionPreset.KEN_BURNS -> {
                        scale = baseScale * (0.94f + 0.12f * progress)
                        tx = (progress - 0.5f) * 32f * unit
                    }
                    MotionPreset.SLIDE_TAPE -> {
                        val slide = easeOutCubic((elapsed / 460f).coerceIn(0f, 1f))
                        ty = (1f - slide) * min(180f * unit, heroRect.height() * 0.4f)
                        rot = 2.5f + wiggleDeg
                    }
                    MotionPreset.TILT_WIGGLE -> {
                        val spring = springOvershoot((elapsed / 420f).coerceIn(0f, 1f))
                        scale = baseScale * (0.65f + 0.35f * spring)
                        rot = sin(posterStep * 1.7).toFloat() * 4.5f
                    }
                    MotionPreset.PAPER_WIPE -> {
                        val slide = easeOutCubic((elapsed / 380f).coerceIn(0f, 1f))
                        tx = (1f - slide) * -heroRect.width() * 0.45f
                        rot = (1f - slide) * -10f + wiggleDeg
                    }
                    MotionPreset.COLLAGE_BURST -> {
                        val t = (elapsed / 360f).coerceIn(0f, 1f)
                        val spring = springOvershoot(t)
                        scale = baseScale * (0.1f + 0.92f * spring)
                        squash = sin(t * PI).toFloat() * 0.12f
                        rot = sin(posterStep * 2.4).toFloat() * 3.2f
                    }
                }

                val cx = (heroRect.centerX() + scene.style.subjectOffsetX * layout.stageRect.width() * 0.35f)
                    .coerceIn(layout.stageRect.left + 40f * unit, layout.stageRect.right - 40f * unit)
                val cy = (heroRect.centerY() + scene.style.subjectOffsetY * layout.stageRect.height() * 0.25f)
                    .coerceIn(layout.stageRect.top + 40f * unit, layout.stageRect.bottom - 40f * unit)

                if (retentionMotion) scale *= 1f + 0.03f * RetentionMotionKit.beatPulse(timeMs, beatGrid)
                val halfW = mainBmp.width * scale / 2f
                val halfH = mainBmp.height * scale / 2f
                heroDrawn = RectF(cx + tx - halfW, cy + ty - halfH, cx + tx + halfW, cy + ty + halfH)
                val (bx, by, br) = if (retentionMotion) RetentionMotionKit.boil(posterStep, scene.id, unit) else Triple(0f, 0f, 0f)
                canvas.save()
                canvas.clipRect(layout.stageRect)
                canvas.translate(cx + tx + bx, cy + ty + by)
                canvas.rotate(rot + br + scene.style.subjectRotationDeg)
                canvas.scale(scale * (1f + squash), scale * (1f - squash))
                if (retentionMotion) {
                    // Lift shadow: the cutout floats above the paper set.
                    canvas.drawBitmap(mainBmp, -mainBmp.width / 2f + 12f * unit / scale, -mainBmp.height / 2f + 16f * unit / scale, liftShadowPaint)
                }
                canvas.drawBitmap(mainBmp, -mainBmp.width / 2f, -mainBmp.height / 2f, bitmapPaint)
                canvas.restore()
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

        // 4B. Layer stack: every extra MAIN_SUBJECT layer (slot order = z-order) lands in front of the hero,
        // staggered, with its own depth parallax and bob — e.g. "Zeus vs Poseidon" or person + object.
        if (heroRect != null && mainBmp != null) {
            val extras = layers.filter { it.role == AssetRole.MAIN_SUBJECT }.drop(1).take(MAX_SUBJECT_LAYERS - 1)
            val spots = listOf(0.20f to 0.66f, 0.80f to 0.66f, 0.50f to 0.30f)
            extras.forEachIndexed { i, layer ->
                val raw = layer.frameAt(elapsed) ?: return@forEachIndexed
                val bmp = if (useCutout) StickerCutoutProcessor.makeVoxSticker(raw, seed = scene.id * 31 + i) else raw
                val enterAt = if (retentionMotion) RetentionMotionKit.onBeat(scene.startMs, 260L * (i + 1), beatGrid) else 260L * (i + 1)
                val t = ((elapsed - enterAt) / 420f).coerceIn(0f, 1f)
                if (t <= 0f) return@forEachIndexed
                val spring = springOvershoot(t)
                val squash = sin(t * PI).toFloat() * 0.10f
                val target = min(heroRect.width(), heroRect.height()) * 0.52f
                val sc = min(target / bmp.width, target / bmp.height) * spring
                val (fx, fy) = spots[i]
                val depth = (progress - 0.5f) * (26f + 18f * i) * unit
                val bob = sin(posterStep * 0.5 + i).toFloat() * 3f * unit
                val (bx, by, br) = if (retentionMotion) RetentionMotionKit.boil(posterStep, scene.id * 7 + i + 1, unit) else Triple(0f, 0f, 0f)
                canvas.save()
                canvas.clipRect(layout.stageRect)
                canvas.translate(heroRect.left + heroRect.width() * fx + depth + bx, heroRect.top + heroRect.height() * fy + bob + by)
                canvas.rotate((if (i % 2 == 0) -5f else 5f) + wiggleDeg + br)
                canvas.scale(sc * (1f + squash), sc * (1f - squash))
                if (retentionMotion) {
                    canvas.drawBitmap(bmp, -bmp.width / 2f + 10f * unit / sc, -bmp.height / 2f + 14f * unit / sc, liftShadowPaint)
                }
                canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, bitmapPaint)
                canvas.restore()
            }
        }

        if (collageLook == CollageMotionKit.Look.NEWSPRINT_POSTER && heroRect != null && !titleSheetHero) {
            CollageMotionKit.drawPropScatter(canvas, heroRect, scene, theme, elapsed, posterStep, unit)
        }
        if (collageLook != null) {
            CollageMotionKit.drawForeground(canvas, width, height, scene, collageLook, elapsed, posterStep, unit)
        }

        // 5. Supporting Prop / Motion GIF Overlays (anchored neatly inside stage corners, never covering headline/captions)
        val propLayers = layers.filter { it.role == AssetRole.PROP_OVERLAY }
        val propContainer = heroRect ?: layout.stageRect
        propLayers.forEachIndexed { idx, propLayer ->
            val propBmp = propLayer.frameAt(elapsed) ?: return@forEachIndexed
            val propDelay = 280L + idx * 180L
            val propElapsed = (elapsed - propDelay).coerceAtLeast(0L)
            val spring = springOvershoot((propElapsed / 420f).coerceIn(0f, 1f))
            if (spring <= 0.02f) return@forEachIndexed

            val targetProp = min(propContainer.width(), propContainer.height()) *
                scene.style.propScale.coerceIn(0.20f, 0.38f)
            val pScale = min(targetProp / propBmp.width, targetProp / propBmp.height) * spring
            val anchorX = if (idx % 2 == 0) propContainer.right - targetProp * 0.45f else propContainer.left + targetProp * 0.45f
            val anchorY = if (idx % 2 == 0) propContainer.top + targetProp * 0.45f else propContainer.bottom - targetProp * 0.45f
            val pRot = (if (idx % 2 == 0) 6f else -7f) + wiggleDeg * 1.2f

            val (bx, by, br) = if (retentionMotion) RetentionMotionKit.boil(posterStep, scene.id * 13 + idx + 5, unit) else Triple(0f, 0f, 0f)
            canvas.save()
            canvas.clipRect(layout.stageRect)
            canvas.translate(anchorX + bx, anchorY + by)
            canvas.rotate(pRot + br)
            canvas.scale(pScale, pScale)
            canvas.drawBitmap(propBmp, -propBmp.width / 2f, -propBmp.height / 2f, bitmapPaint)
            canvas.restore()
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
                OfflineGeoMapRenderer.drawPaperCountryZoom(canvas, overlayRect, autoMapPlace, elapsed, progress, unit, theme.accentHex, customTypeface)
            } else {
                drawVoxGraphicOverlay(canvas, overlayRect, elapsed, scene, effectiveOverlay, wiggleDeg, unit)
            }
        }

        // 6D. Scanned-paper finish (fibre grain + fold creases) over the whole set, under text.
        if (retentionMotion) RetentionMotionKit.drawPaperFinish(canvas, width, height, unit)

        // 7. Documentary Source Citation bar (cleanly above captions, never colliding)
        if (scene.sourceCitation.isNotBlank()) {
            val citePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xDDFFFFFF.toInt()
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val maxCiteW = (width - marginX * 2f - 28f * unit).coerceAtLeast(100f)
            FrameLayoutEngine.fitTextSize(citePaint, scene.sourceCitation, maxCiteW, 22f * unit, 13f * unit)
            val safeCite = FrameLayoutEngine.ellipsizeToFit(citePaint, scene.sourceCitation, maxCiteW)
            val cw = citePaint.measureText(safeCite)
            val citeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt() }
            val cy = layout.citationBaselineY
            canvas.drawRoundRect(
                RectF(marginX - 10f * unit, cy - 24f * unit, marginX + cw + 14f * unit, cy + 10f * unit),
                6f * unit,
                6f * unit,
                citeBg
            )
            canvas.drawText(safeCite, marginX, cy, citePaint)
        }

        // 8. Word-synced captions (4 viral styles + custom vertical position)
        if (scene.style.showCaptions) {
            val handledCustom = CinemaPolishAndTransitionsRenderer.drawCustomStyleCaptionsIfSelected(
                canvas = canvas,
                width = width,
                height = height,
                marginX = marginX,
                defaultBaselineY = layout.captionBaselineY,
                timeMs = timeMs,
                scene = scene,
                style = captionStyle,
                verticalPos = captionVerticalPos,
                accentHex = theme.accentHex,
                unit = unit,
                customTypeface = customTypeface
            )
            if (!handledCustom) {
                drawSyncedCaptions(canvas, width, marginX, layout.captionBaselineY, timeMs, scene, unit)
            }
        }

        // 9. Documentary Film Grain, Halftone Accent & Vignette finish
        if (hostPersona != HostPuppetPersona.NONE) {
            val amp = VoiceoverWaveformExtractor.amplitudeAt(speechEnvelope, timeMs, envelopeBinMs)
            PaperHostPuppetRenderer.drawHostPuppet(
                canvas = canvas,
                width = width,
                height = height,
                persona = hostPersona,
                timeMs = timeMs,
                audioAmplitude = amp,
                posterStep = posterStep,
                unit = unit
            )
        }

        if (showRetentionBar) {
            val denom = if (totalVideoDurationMs > 0L) totalVideoDurationMs.toFloat() else max(1L, scene.endMs).toFloat()
            val overall = (timeMs / denom).coerceIn(0f, 1f)
            SpecialSceneEffectsRenderer.drawRetentionProgressBar(canvas, width, overall, theme.accentHex, unit)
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
        if (enablePaperTearHook && sceneIndex == 0 && elapsed <= 650L) {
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

        // v9.6 Scene Cut Transitions, Global Cinema Color Grade & 2.35:1 Anamorphic Letterbox Bars
        CinemaPolishAndTransitionsRenderer.drawSceneTransition(
            canvas = canvas,
            width = width,
            height = height,
            transition = scene.transitionType,
            elapsedMs = elapsed,
            accentHex = theme.accentHex,
            unit = unit
        )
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

        // 11. Paper-wipe transition sweep on scene entry (first 220ms)
        if (scene.style.paperWipeTransition && sceneIndex > 0 && elapsed < 220L) {
            val wipeT = easeOutCubic(elapsed / 220f)
            val edgeX = width * wipeT
            canvas.drawRect(RectF(edgeX, 0f, width.toFloat(), height.toFloat()), cardFillPaint)
            canvas.drawRect(RectF(edgeX - 16f * unit, 0f, edgeX, height.toFloat()), accentPaint)
        }
    }

    private fun drawVoxGraphicOverlay(
        canvas: Canvas,
        bounds: RectF,
        elapsedMs: Long,
        scene: SceneBeat,
        overlayType: VoxGraphicOverlay,
        wiggleDeg: Float,
        unit: Float
    ) {
        val t = easeOutCubic(((elapsedMs - 160L).coerceAtLeast(0L) / 650f).coerceIn(0f, 1f))
        if (t <= 0.01f) return
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val label = scene.graphicCalloutText.ifBlank { scene.headline }.take(28)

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
                unit = unit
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
                SpecialSceneEffectsRenderer.drawGeoFlightPath(
                    canvas = canvas,
                    bounds = bounds,
                    calloutText = label,
                    progress = ovProgress,
                    wiggleDeg = wiggleDeg,
                    unit = unit,
                    customTypeface = customTypeface
                )
            }

            VoxGraphicOverlay.STAT_COUNTER -> {
                val badgeW = min(bounds.width() * 0.90f, 640f * unit)
                val badgeH = min(bounds.height() * 0.72f, 150f * unit)
                val cx = bounds.centerX()
                val cy = bounds.centerY()
                val displayText = animateNumericLabel(label, t)
                canvas.save()
                canvas.clipRect(bounds)
                canvas.translate(cx, cy)
                canvas.rotate(-1.8f + wiggleDeg * 0.5f)
                canvas.scale(0.55f + 0.45f * t, 0.55f + 0.45f * t)
                val rect = RectF(-badgeW / 2f, -badgeH / 2f, badgeW / 2f, badgeH / 2f)
                canvas.drawRoundRect(RectF(rect.left + 8f * u, rect.top + 10f * u, rect.right + 8f * u, rect.bottom + 10f * u), 14f * u, 14f * u, shadowPaint)
                canvas.drawRoundRect(rect, 14f * u, 14f * u, accentPaint)
                canvas.drawRoundRect(rect, 14f * u, 14f * u, cardStrokePaint)
                FrameLayoutEngine.fitTextSize(statTextPaint, displayText, badgeW - 36f * u, 50f * u, 20f * u)
                val safeText = FrameLayoutEngine.ellipsizeToFit(statTextPaint, displayText, badgeW - 36f * u)
                val fm = statTextPaint.fontMetrics
                canvas.drawText(safeText, 0f, -(fm.ascent + fm.descent) / 2f, statTextPaint)
                canvas.restore()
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

            VoxGraphicOverlay.HIGHLIGHT_CIRCLE -> {
                val r = min(bounds.width(), bounds.height()) * 0.36f
                val oval = RectF(bounds.centerX() - r, bounds.centerY() - r, bounds.centerX() + r, bounds.centerY() + r)
                canvas.drawArc(oval, -90f, 360f * t, false, redPenPaint)
            }

            VoxGraphicOverlay.CALLOUT_ARROW -> {
                canvas.save()
                canvas.clipRect(bounds)
                val startX = bounds.left + bounds.width() * 0.14f
                val startY = bounds.top + bounds.height() * 0.62f
                val endX = bounds.left + bounds.width() * 0.72f
                val endY = bounds.top + bounds.height() * 0.28f
                val curX = startX + (endX - startX) * t
                val curY = startY + (endY - startY) * t
                val path = Path().apply {
                    moveTo(startX, startY)
                    quadTo((startX + endX) / 2f, bounds.top + bounds.height() * 0.18f, curX, curY)
                }
                canvas.drawPath(path, arrowPaint)
                val pillW = min(bounds.width() * 0.78f, 380f * u)
                val pillH = min(bounds.height() * 0.36f, 64f * u)
                val pill = RectF(bounds.centerX() - pillW / 2f, bounds.bottom - pillH - 10f * u, bounds.centerX() + pillW / 2f, bounds.bottom - 10f * u)
                canvas.drawRoundRect(pill, 10f * u, 10f * u, accentPaint)
                canvas.drawRoundRect(pill, 10f * u, 10f * u, cardStrokePaint)
                FrameLayoutEngine.fitTextSize(statTextPaint, label, pillW - 24f * u, 26f * u, 14f * u)
                val fm = statTextPaint.fontMetrics
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(statTextPaint, label, pillW - 24f * u), pill.centerX(), pill.centerY() - (fm.ascent + fm.descent) / 2f, statTextPaint)
                canvas.restore()
            }

            VoxGraphicOverlay.NEWSPAPER_QUOTE -> {
                drawTypographyCardInBounds(canvas, scene.line, bounds, wiggleDeg, unit)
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
                val milestones = scene.graphicCalloutText.split("|").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
                    listOf("PAST", "TURNING POINT", "TODAY")
                }.take(4)
                val boxW = bounds.width()
                val boxH = min(bounds.height(), 190f * unit)
                val left = bounds.left
                val top = bounds.centerY() - boxH / 2f
                canvas.save()
                canvas.clipRect(bounds)
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6141821.toInt() }
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 16f * u, 16f * u, bg)

                val railY = top + boxH * 0.42f
                val padX = min(56f * u, boxW * 0.12f)
                val railStart = left + padX
                val railEnd = left + boxW - padX
                val railBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt(); strokeWidth = 7f * u }
                val railFg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex; strokeWidth = 7f * u }
                canvas.drawLine(railStart, railY, railEnd, railY, railBg)
                canvas.drawLine(railStart, railY, railStart + (railEnd - railStart) * t, railY, railFg)

                val slotW = (boxW - padX) / milestones.size.coerceAtLeast(1)
                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                milestones.forEachIndexed { idx, mLabel ->
                    val frac = if (milestones.size == 1) 0.5f else idx.toFloat() / (milestones.size - 1)
                    val nx = railStart + (railEnd - railStart) * frac
                    val active = t >= frac - 0.08f
                    val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (active) theme.accentHex else 0xFF64748B.toInt()
                    }
                    canvas.drawCircle(nx, railY, if (active) 14f * u else 10f * u, nodePaint)
                    FrameLayoutEngine.fitTextSize(lblPaint, mLabel, slotW * 0.90f, 24f * u, 13f * u)
                    canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lblPaint, mLabel, slotW * 0.90f), nx, railY + 46f * u, lblPaint)
                }
                canvas.restore()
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
                val sides = scene.graphicCalloutText.split("|").map { it.trim() }
                val leftSide = sides.getOrElse(0) { "WHAT IF?" }.ifBlank { "WHAT IF?" }
                val rightSide = sides.getOrElse(1) { "REALITY" }.ifBlank { "REALITY" }
                val boxW = bounds.width()
                val boxH = min(bounds.height(), 168f * unit)
                val left = bounds.left
                val top = bounds.centerY() - boxH / 2f
                val halfW = boxW / 2f - 10f * u
                canvas.save()
                canvas.clipRect(bounds)

                val leftBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex }
                val rightBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEE18181B.toInt() }
                canvas.drawRoundRect(RectF(left, top, left + halfW * t, top + boxH), 14f * u, 14f * u, leftBg)
                canvas.drawRoundRect(RectF(bounds.centerX() + 10f * u, top, bounds.centerX() + 10f * u + halfW * t, top + boxH), 14f * u, 14f * u, rightBg)

                val lText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF111111.toInt(); typeface = customTypeface ?: Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                val rText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; typeface = customTypeface ?: Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                FrameLayoutEngine.fitTextSize(lText, leftSide, halfW - 36f * u, 32f * u, 15f * u)
                FrameLayoutEngine.fitTextSize(rText, rightSide, halfW - 36f * u, 32f * u, 15f * u)
                val fmL = lText.fontMetrics
                val textY = top + boxH / 2f - (fmL.ascent + fmL.descent) / 2f
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lText, leftSide, halfW - 36f * u), left + halfW / 2f, textY, lText)
                canvas.drawText(FrameLayoutEngine.ellipsizeToFit(rText, rightSide, halfW - 36f * u), bounds.centerX() + 10f * u + halfW / 2f, textY, rText)

                val vsBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt() }
                canvas.drawCircle(bounds.centerX(), top + boxH / 2f, 28f * u, vsBg)
                val vsTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 22f * u; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                }
                canvas.drawText("VS", bounds.centerX(), top + boxH / 2f + 8f * u, vsTxt)
                canvas.restore()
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
        val zoom = 1.06f + 0.06f * progress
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

        val keyFill = Paint(normalFill).apply { color = 0xFFFFD43B.toInt() }
        var x = (width - totalW) / 2f
        chunk.forEachIndexed { idx, cw ->
            val isCurrent = (chunkStart + idx) == activeIdx
            val isKey = retentionMotion && RetentionMotionKit.isKeyWord(cw.word, chunkStart + idx)
            val w = wordWidths[idx]
            // Key words (numbers, names) pop 18 % when spoken and stay yellow.
            val pop = if (isKey && isCurrent) 1f + 0.18f * (1f - ((timeMs - cw.startMs) / 240f).coerceIn(0f, 1f)) else 1f
            canvas.save()
            if (pop != 1f) canvas.scale(pop, pop, x + w / 2f, bottomY)
            canvas.drawText(cw.word, x, bottomY, outlinePaint)
            canvas.drawText(cw.word, x, bottomY, if (isCurrent) activeFill else if (isKey) keyFill else normalFill)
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

    private fun springOvershoot(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        return (1.0 - exp(-6.0 * t) * cos(10.0 * t)).toFloat()
    }
}
