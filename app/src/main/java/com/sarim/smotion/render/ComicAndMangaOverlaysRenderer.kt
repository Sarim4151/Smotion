package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.5 Comic Book, Superhero & Manga Motion-Graphics Visualizers, Particles, VFX,
 * Guided-View 4-Panel Camera Pan & Offline "What If?" Comic Script Templates.
 */
object ComicAndMangaOverlaysRenderer {

    private val QUOTE_REGEX = Regex("""["“]([^"”]{3,90})["”]""")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val BOLD_SANS: Typeface by lazy { Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    // v15.0.0 Thread-safe scratch graphics objects to avoid per-frame native Camera/Matrix/Rect/Paint allocations
    private val tlCamera = ThreadLocal.withInitial { Camera() }
    private val tlMatrix = ThreadLocal.withInitial { Matrix() }
    private val tlSrcRect = ThreadLocal.withInitial { Rect() }
    private val tlDstRect = ThreadLocal.withInitial { RectF() }
    private val tlShadowRect = ThreadLocal.withInitial { RectF() }
    private val tlSheenPath = ThreadLocal.withInitial { Path() }
    private val tlFillPaint = ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG) }

    enum class ComicScriptTemplate(val label: String, val title: String, val script: String) {
        WHAT_IF_VILLAIN(
            "What If? Hero Turned Villain",
            "What If the Hero Turned Villain?",
            "ACT I — WHAT: Every superhero follows one unbroken moral rule. But in an alternate Earth, a single catastrophic loss shattered that code forever.\nACT II — IF: What if the world's greatest protector decided that peace required total control? With planetary speed and cosmic strength, no army could stop them.\nACT III — WHY: Why do evil-hero storylines captivate comic fans more than ordinary villains? Because they prove power without restraint is only one bad day away from tyranny."
        ),
        POWER_SCALE_VS(
            "Power-Scale VS Breakdown",
            "Ultimate Superhero Power-Scale VS",
            "ACT I — WHAT: Fans have debated this comic showdown for decades — raw cosmic energy versus unmatched tactical genius and speed.\nACT II — IF: When you compare verified comic-canon feats across Strength, Speed, Durability, and Intelligence, one hidden weakness flips the entire battle.\nACT III — WHY: Why do comic power levels shift across eras? Because writers scale heroes to match the stakes of each universe-shattering crossover."
        ),
        COMIC_VS_MOVIE(
            "Comic Canon vs Movie",
            "Comic Canon vs Movie Adaptation",
            "ACT I — WHAT: The blockbuster movie made this character famous worldwide — yet the original comic issue was darker, stranger, and far more powerful.\nACT II — IF: What if studios had adapted the exact comic origin word-for-word? Half the cinematic universe timeline would have collapsed in Act One.\nACT III — WHY: Why do adaptations rewrite iconic comic arcs? Because sixty years of multiverse continuity must fit into two hours on screen."
        ),
        MULTIVERSE_CRISIS(
            "Multiverse Timeline Crisis",
            "How the Multiverse Broke",
            "ACT I — WHAT: One split-second nexus choice fractured the main comic timeline into infinite colliding realities.\nACT II — IF: What happens when two variant universes occupy the exact same space? Incursions erase entire worlds unless one hero pays the ultimate price.\nACT III — WHY: Why did comics invent the multiverse? To let creators ask the wildest What-If questions without erasing classic canon."
        ),
        COMICZ_STORY_RECAP(
            "Comicz-Style Story Recap",
            "The Hero's Worst Day Off",
            "After Spider-Man decides to take one quiet day off at the museum, his spider-sense suddenly screams about an art thief.\nHe swings in expecting a petty crook, only to freeze when he realizes the robber is actually Doctor Doom.\nSpider-Man punches straight through Doom's armor in a panic, knocking off his head and discovering it was just a Doombot decoy.\nRight away Peter races to the city power plant, where an entire army of stronger Doombots blasts him straight through six concrete walls.\nBruised and exhausted in Central Park, a young fan hands him half a sandwich and reminds him that Spider-Man always saves the day.\nFired up again, Peter launches himself into the reactor panel to shut down the army — only to learn the real Doom escaped with the paintings anyway."
        )
    }

    fun isComicOverlay(overlay: VoxGraphicOverlay): Boolean = when (overlay) {
        VoxGraphicOverlay.COMIC_SPEECH_BUBBLE,
        VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA,
        VoxGraphicOverlay.SUPERHERO_POWER_GRID,
        VoxGraphicOverlay.COMIC_ISSUE_COVER_CARD,
        VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP,
        VoxGraphicOverlay.COMIC_GUIDED_PANEL_PAN,
        VoxGraphicOverlay.COMIC_VS_MOVIE_CARD,
        VoxGraphicOverlay.HERO_ALIGNMENT_CARD,
        VoxGraphicOverlay.COMIC_ARC_TIMELINE,
        VoxGraphicOverlay.COMIC_PAGE_LAYOUT_PREVIEW -> true
        else -> false
    }

    /**
     * v14.4.0 Multi-Panel Guided Camera (1 Page -> 3 Cinematic Shots):
     * Steps smoothly across 3 distinct panel zones on a single comic page (establishing -> reaction -> wide reveal)
     * with micro push-in per beat and alternating shot choreography by sceneIndex.
     */
    fun applyGuidedPanelCamera(
        canvas: Canvas,
        width: Int,
        height: Int,
        progress: Float,
        sceneIndex: Int = 0
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val shots = when (sceneIndex % 3) {
            0 -> listOf(
                Triple(0.32f, 0.32f, 1.48f), // Shot 1: Top-Left panel
                Triple(0.68f, 0.34f, 1.56f), // Shot 2: Top-Right reaction
                Triple(0.50f, 0.66f, 1.24f)  // Shot 3: Wide bottom reveal
            )
            1 -> listOf(
                Triple(0.50f, 0.34f, 1.42f), // Shot 1: Top wide beat
                Triple(0.34f, 0.64f, 1.54f), // Shot 2: Bottom-Left closeup
                Triple(0.66f, 0.64f, 1.50f)  // Shot 3: Bottom-Right payoff
            )
            else -> listOf(
                Triple(0.66f, 0.32f, 1.50f), // Shot 1: Top-Right entry
                Triple(0.34f, 0.48f, 1.58f), // Shot 2: Mid-Left action
                Triple(0.50f, 0.54f, 1.18f)  // Shot 3: Full-page pull-out
            )
        }
        val seg = (progress.coerceIn(0f, 1f) * 2.999f).coerceIn(0f, 2.999f)
        val idx = seg.toInt().coerceIn(0, 2)
        val local = seg - idx
        val nextIdx = (idx + 1).coerceAtMost(2)
        val glide = ((local - 0.74f) / 0.26f).coerceIn(0f, 1f)
        val smooth = glide * glide * (3f - 2f * glide)
        val cur = shots[idx]
        val nxt = shots[nextIdx]
        val fx = cur.first + (nxt.first - cur.first) * smooth
        val fy = cur.second + (nxt.second - cur.second) * smooth
        val baseZoom = cur.third + (nxt.third - cur.third) * smooth
        val microPush = 1f + local * 0.055f
        val zoom = baseZoom * microPush

        canvas.translate(w * 0.5f, h * 0.5f)
        canvas.scale(zoom, zoom)
        canvas.translate(-w * fx, -h * fy)
    }

    /**
     * v14.6.0 Real Panel-Aware Guided-View Camera:
     * Glides smoothly to the exact detected comic panel synced to the active spoken clause.
     */
    fun applyGuidedPanelCamera(
        canvas: Canvas,
        width: Int,
        height: Int,
        state: ComicPanelDetector.GuidedPanelState
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.translate(w * 0.5f, h * 0.5f)
        canvas.scale(state.cameraZoom, state.cameraZoom)
        canvas.translate(-w * state.cameraFocusX, -h * state.cameraFocusY)
    }

    /**
     * v14.6.0 Active Panel Pop-Out Spotlight:
     * Dims the surrounding comic page and pops the currently narrated panel forward in 3D
     * with an elastic spring overshoot, soft drop shadow, crisp ink border, and pop-in rim flash.
     */
    fun drawGuidedPanelPopSpotlight(
        canvas: Canvas,
        bgBitmap: Bitmap,
        pageRect: RectF,
        state: ComicPanelDetector.GuidedPanelState,
        unit: Float,
        bitmapPaint: Paint,
        speechEnergy: Float = 0f,
        isActionBeat: Boolean = false
    ) {
        if (!state.hasDetectedPanels) return
        val p = state.activePanelNorm
        val bw = bgBitmap.width.coerceAtLeast(1)
        val bh = bgBitmap.height.coerceAtLeast(1)

        // 1. Dim surrounding page so viewer focus snaps instantly to the narrated panel
        val fillPaint = tlFillPaint.get()!!
        fillPaint.style = Paint.Style.FILL
        val dimAlpha = (156f * (0.65f + 0.35f * state.transitionMix)).toInt().coerceIn(0, 178)
        fillPaint.color = Color.argb(dimAlpha, 6, 8, 14)
        canvas.drawRect(pageRect, fillPaint)

        // 2. Exact source pixel crop & destination rect inside the comic page
        val srcRect = tlSrcRect.get()!!
        srcRect.set(
            (p.left * bw).toInt().coerceIn(0, bw - 1),
            (p.top * bh).toInt().coerceIn(0, bh - 1),
            (p.right * bw).toInt().coerceIn(1, bw),
            (p.bottom * bh).toInt().coerceIn(1, bh)
        )
        if (srcRect.width() < 4 || srcRect.height() < 4) return

        val dstRect = tlDstRect.get()!!
        dstRect.set(
            pageRect.left + p.left * pageRect.width(),
            pageRect.top + p.top * pageRect.height(),
            pageRect.left + p.right * pageRect.width(),
            pageRect.top + p.bottom * pageRect.height()
        )

        // 3. Snappy 3D elastic spring pop-out + subtle living float & voice-reactive punch
        val popT = (state.panelElapsedMs.toFloat() / 320f).coerceIn(0f, 1f)
        val easeOut = 1f - (1f - popT) * (1f - popT) * (1f - popT)
        val overshoot = if (popT < 1f) sin(popT * PI).toFloat() * 0.056f * (1f - popT * 0.25f) else 0f
        val voiceKick = speechEnergy.coerceIn(0f, 1f) * 0.018f
        val springScale = 0.96f + 0.088f * easeOut + overshoot + voiceKick
        val idleFloatY = sin(state.localProgress * PI * 2.2).toFloat() * 2.6f * unit
        val liftY = -6.5f * unit * easeOut + idleFloatY
        val tiltXDeg = if (popT < 1f) -5.8f * (1f - popT) * cos(popT * PI * 1.35).toFloat() else 0f
        val tiltZDeg = if (popT < 1f) {
            val dir = if (state.activeIndex % 2 == 0) -1f else 1f
            dir * 2.4f * (1f - popT) * cos(popT * PI * 1.4).toFloat()
        } else {
            sin(state.localProgress * PI * 1.6).toFloat() * 0.45f
        }

        canvas.save()
        canvas.translate(dstRect.centerX(), dstRect.centerY() + liftY)
        if (tiltXDeg != 0f) {
            val cam = tlCamera.get()!!
            val m = tlMatrix.get()!!
            m.reset()
            cam.save()
            cam.setLocation(0f, 0f, -18f)
            cam.rotateX(tiltXDeg)
            cam.getMatrix(m)
            cam.restore()
            canvas.concat(m)
        }
        canvas.rotate(tiltZDeg)
        canvas.scale(springScale, springScale)
        canvas.translate(-dstRect.centerX(), -dstRect.centerY())

        // 4. Deep multi-pass 3D drop shadow underneath the lifted comic panel
        val shadowRect = tlShadowRect.get()!!
        fillPaint.color = Color.argb(122, 0, 0, 0)
        shadowRect.set(dstRect.left - 5f * unit, dstRect.top + 10f * unit, dstRect.right + 16f * unit, dstRect.bottom + 24f * unit)
        canvas.drawRect(shadowRect, fillPaint)
        fillPaint.color = Color.argb(178, 0, 0, 0)
        shadowRect.set(dstRect.left + 3f * unit, dstRect.top + 6f * unit, dstRect.right + 9f * unit, dstRect.bottom + 12f * unit)
        canvas.drawRect(shadowRect, fillPaint)

        // 5. Crisp full-brightness popped panel artwork WITH subtle living 2.5D character motion inside the frame!
        canvas.save()
        canvas.clipRect(dstRect)
        val internalZoom = 1.025f + state.localProgress * 0.055f + speechEnergy.coerceIn(0f, 1f) * 0.016f
        val internalDriftX = sin(state.localProgress * PI * 1.5 + state.activeIndex).toFloat() * 4.5f * unit
        val internalDriftY = cos(state.localProgress * PI * 1.2 + state.activeIndex).toFloat() * 3.0f * unit
        canvas.translate(dstRect.centerX() + internalDriftX, dstRect.centerY() + internalDriftY)
        canvas.scale(internalZoom, internalZoom)
        canvas.translate(-dstRect.centerX(), -dstRect.centerY())
        canvas.drawBitmap(bgBitmap, srcRect, dstRect, bitmapPaint)

        // 5B. Diagonal specular comic light-glint sweep on pop-in (0..320ms)
        if (state.panelElapsedMs in 0L..320L) {
            val sweepT = state.panelElapsedMs.toFloat() / 320f
            val sweepX = dstRect.left - dstRect.width() * 0.35f + sweepT * dstRect.width() * 1.7f
            val sheenAlpha = ((1f - sweepT) * 78f).toInt().coerceIn(0, 80)
            val sheenPath = tlSheenPath.get()!!
            sheenPath.reset()
            sheenPath.moveTo(sweepX, dstRect.top)
            sheenPath.lineTo(sweepX + dstRect.width() * 0.16f, dstRect.top)
            sheenPath.lineTo(sweepX + dstRect.width() * 0.04f, dstRect.bottom)
            sheenPath.lineTo(sweepX - dstRect.width() * 0.12f, dstRect.bottom)
            sheenPath.close()
            fillPaint.color = Color.argb(sheenAlpha, 255, 252, 232)
            canvas.drawPath(sheenPath, fillPaint)
        }

        // 5C. Subtle comic action speedline bursts in corners on punch/impact beats
        if (isActionBeat && state.panelElapsedMs in 0L..380L) {
            val spFade = (1f - state.panelElapsedMs.toFloat() / 380f).coerceIn(0f, 1f)
            val spPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((spFade * 175f).toInt(), 255, 245, 200)
                strokeWidth = (2.4f * unit).coerceAtLeast(1.4f)
            }
            val cx = dstRect.centerX()
            val cy = dstRect.centerY()
            val diag = max(dstRect.width(), dstRect.height()) * 0.62f
            for (k in 0 until 14) {
                val ang = k * (2.0 * PI / 14.0) + state.activeIndex * 0.35
                val rIn = diag * (0.58f + (k % 3) * 0.06f)
                val rOut = diag * 1.05f
                canvas.drawLine(
                    cx + cos(ang).toFloat() * rIn,
                    cy + sin(ang).toFloat() * rIn,
                    cx + cos(ang).toFloat() * rOut,
                    cy + sin(ang).toFloat() * rOut,
                    spPaint
                )
            }
        }
        canvas.restore()

        // 6. Bold comic ink border + bright pop-in rim highlight flash
        val inkBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = (5.5f * unit).coerceAtLeast(3.2f)
        }
        canvas.drawRect(dstRect, inkBorder)

        val gleamFade = (1f - (state.panelElapsedMs.toFloat() / 240f)).coerceIn(0f, 1f)
        val rimAlpha = (78 + (174f * gleamFade).toInt()).coerceIn(0, 252)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(rimAlpha, 255, 244, 196)
            style = Paint.Style.STROKE
            strokeWidth = (2.8f * unit).coerceAtLeast(1.6f)
        }
        val rimRect = RectF(dstRect).apply { inset(-2.5f * unit, -2.5f * unit) }
        canvas.drawRect(rimRect, rimPaint)
        canvas.restore()
    }

    /** v14.4.0 Detects whether a comic beat should trigger a 2-frame impact/twist flash & micro camera shake. */
    fun detectComicImpactKind(line: String): String {
        val l = line.lowercase()
        return when {
            l.contains("punch") || l.contains("smash") || l.contains("crash") || l.contains("explode") ||
                l.contains("blast") || l.contains("throw") || l.contains("attack") || l.contains("hit ") ||
                l.contains("slam") -> "ACTION"
            l.contains("reveal") || l.contains("secret") || l.contains("actually") || l.contains("betray") ||
                l.contains("kill") || l.contains("dead") || l.contains("shock") || l.contains("twist") ||
                l.contains("trap") || l.contains("discover") -> "TWIST"
            else -> "NONE"
        }
    }

    /** v14.4.0 Picks an authentic hand-lettered comic onomatopoeia word for action/twist beats (or empty). */
    fun inferComicActionSfxWord(line: String): String {
        val l = line.lowercase()
        return when {
            l.contains("crash") || l.contains("wall") || l.contains("shatter") -> "CRASH!"
            l.contains("punch") || l.contains("knock") || l.contains("hit ") -> "BAM!"
            l.contains("explode") || l.contains("boom") || l.contains("blast") -> "KRAKOOM!"
            l.contains("spider-sense") || l.contains("zap") || l.contains("laser") || l.contains("shock") -> "ZZZAP!"
            l.contains("snap") || l.contains("break") || l.contains("crick") -> "SNAP!"
            l.contains("smash") || l.contains("throw") || l.contains("slam") -> "WHAM!"
            l.contains("race") || l.contains("swing") || l.contains("dash") || l.contains("launch") -> "WHOOSH!"
            else -> ""
        }
    }

    /** v14.4.0 Extracts a classic top-corner comic narrator caption box label when time/location/issue cues appear. */
    fun inferComicNarratorBoxLabel(scene: SceneBeat): String {
        val src = scene.sourceCitation.trim()
        if (src.isNotBlank() && scene.id <= 1) return src.take(28).uppercase()
        if (scene.chapterTitle.isNotBlank()) return scene.chapterTitle.trim().take(26).uppercase()
        val l = scene.line.lowercase()
        return when {
            l.contains("meanwhile") -> "MEANWHILE..."
            l.contains("later") || l.contains("next day") -> "LATER..."
            l.contains("right away") || l.contains("suddenly") -> "SUDDENLY!"
            l.contains("years ago") || l.contains("back in") -> "YEARS EARLIER..."
            l.contains("new york") || l.contains("central park") -> "NEW YORK CITY"
            l.contains("museum") -> "THE MUSEUM"
            l.contains("power plant") -> "CITY POWER PLANT"
            l.contains("alternate") || l.contains("multiverse") || l.contains("timeline") -> "ALTERNATE EARTH"
            else -> ""
        }
    }

    /**
     * v14.4.0 Draws a 2-frame (~75ms) white or crimson comic impact flash on fight/twist scene cuts.
     */
    fun drawComicImpactFlash(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        elapsedMs: Long
    ) {
        if (elapsedMs !in 0L..85L) return
        val kind = detectComicImpactKind(scene.line)
        if (kind == "NONE") return
        val fade = 1f - (elapsedMs / 85f).coerceIn(0f, 1f)
        val alpha = (fade * if (kind == "ACTION") 155f else 120f).toInt().coerceIn(0, 180)
        val flashColor = if (kind == "TWIST") Color.argb(alpha, 235, 32, 48) else Color.argb(alpha, 255, 252, 235)
        canvas.drawColor(flashColor)
    }

    /**
     * v14.4.0 Draws authentic classic yellow/cream Comic Narrator Caption Box (top-left)
     * and hand-lettered angled Comic Action SFX burst text (upper-right) without colliding with center captions.
     */
    fun drawComicNarratorBoxAndActionSfx(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        elapsedMs: Long,
        progress: Float,
        unit: Float
    ) {
        val boxLabel = inferComicNarratorBoxLabel(scene)
        if (boxLabel.isNotBlank() && progress <= 0.85f) {
            val enterT = (elapsedMs / 180f).coerceIn(0f, 1f)
            val slideX = (1f - enterT) * (-42f * unit)
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 18, 22)
                textSize = (24f * unit).coerceIn(15f, 32f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            }
            val padX = 16f * unit
            val padY = 10f * unit
            val tw = txtPaint.measureText(boxLabel).coerceAtMost(width * 0.62f)
            val left = 24f * unit + slideX
            val top = height * 0.085f
            val boxRect = RectF(left, top, left + tw + padX * 2f, top + txtPaint.textSize + padY * 2f)
            val shadowRect = RectF(boxRect.left + 5f * unit, boxRect.top + 5f * unit, boxRect.right + 5f * unit, boxRect.bottom + 5f * unit)
            canvas.drawRect(shadowRect, Paint().apply { color = Color.argb(215, 0, 0, 0) })
            canvas.drawRect(boxRect, Paint().apply { color = Color.rgb(255, 232, 92) })
            canvas.drawRect(boxRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = (3.8f * unit).coerceAtLeast(2.4f)
            })
            val safe = FrameLayoutEngine.ellipsizeToFit(txtPaint, boxLabel, width * 0.62f)
            canvas.drawText(safe, boxRect.left + padX, boxRect.bottom - padY - 3f * unit, txtPaint)
        }

        val sfxWord = inferComicActionSfxWord(scene.line)
        if (sfxWord.isNotBlank() && elapsedMs in 80L..1250L) {
            val t = ((elapsedMs - 80f) / 220f).coerceIn(0f, 1f)
            val exitFade = if (elapsedMs > 950L) (1f - (elapsedMs - 950f) / 300f).coerceIn(0f, 1f) else 1f
            val scale = (0.45f + 0.70f * kotlin.math.sin(t * PI * 0.65).toFloat()).coerceIn(0.45f, 1.18f)
            val cx = width * 0.74f
            val cy = height * 0.24f
            val alpha = (exitFade * 255f).toInt().coerceIn(0, 255)
            val sfxSize = (46f * unit).coerceIn(28f, 64f)
            val tf = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            val outlineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, 12, 12, 16)
                textSize = sfxSize
                typeface = tf
                textAlign = Paint.Align.CENTER
                style = Paint.Style.STROKE
                strokeWidth = (10f * unit).coerceAtLeast(5.5f)
                strokeJoin = Paint.Join.ROUND
            }
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, 255, 62, 48)
                textSize = sfxSize
                typeface = tf
                textAlign = Paint.Align.CENTER
                style = Paint.Style.FILL
            }
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(-11f)
            canvas.scale(scale, scale)
            canvas.drawText(sfxWord, 0f, 0f, outlineP)
            canvas.drawText(sfxWord, 0f, 0f, fillP)
            canvas.restore()
        }
    }

    // --- Comic / Manga Particles & VFX ---

    fun drawKirbyKrackleEnergy(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = elapsedMs / 1000f
        val plasmaP = Paint(Paint.ANTI_ALIAS_FLAG)
        val coreP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

        for (i in 0 until 28) {
            val baseX = ((i * 193 + 57) % 1000) / 1000f
            val baseY = ((i * 277 + 89) % 1000) / 1000f
            val x = ((baseX + sin(t * 1.4f + i).toFloat() * 0.04f + 1f) % 1f) * w
            val y = ((baseY + cos(t * 1.1f + i * 0.8f).toFloat() * 0.04f + 1f) % 1f) * h
            val r = (5f + (i % 5) * 3.2f) * unit
            val haloColor = if (i % 2 == 0) Color.argb(175, 255, 58, 198) else Color.argb(175, 52, 224, 255)
            plasmaP.color = haloColor
            canvas.drawCircle(x, y, r + 4.5f * unit, plasmaP)
            canvas.drawCircle(x, y, r, coreP)
        }
    }

    fun drawComicInkSlashWipe(canvas: Canvas, width: Int, height: Int, progress: Float, unit: Float) {
        if (progress > 0.34f) return
        val w = width.toFloat()
        val h = height.toFloat()
        val p = (progress / 0.34f).coerceIn(0f, 1f)
        val alpha = ((1f - p) * 245).toInt().coerceIn(0, 245)

        val slash = Path().apply {
            moveTo(0f, h * 0.68f)
            lineTo(w * (0.25f + p * 0.95f), h * 0.22f)
            lineTo(w * (0.25f + p * 0.95f), h * 0.34f)
            lineTo(0f, h * 0.80f)
            close()
        }
        canvas.drawPath(slash, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, 12, 12, 16) })
        canvas.drawLine(0f, h * 0.74f, w * (0.25f + p * 0.95f), h * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, 255, 255, 255)
            strokeWidth = 7f * unit
        })
    }

    fun drawMangaScreentoneFx(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 0, 0, 0) }
        val step = max(14f, 16f * unit)
        val border = min(w, h) * 0.14f
        var x = step * 0.5f
        while (x < w) {
            var y = step * 0.5f
            while (y < h) {
                if (x < border || x > w - border || y < border || y > h - border) {
                    canvas.drawCircle(x, y, 2.8f * unit, dotP)
                }
                y += step
            }
            x += step
        }
        // Dramatic radial manga ink spikes
        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxR = max(w, h) * 0.78f
        val innerR = min(w, h) * 0.38f
        val spikeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 12, 12, 16)
            strokeWidth = 4f * unit
        }
        val jitter = ((elapsedMs / 90L) % 3L).toInt()
        for (i in 0 until 28) {
            val a = (i * (360.0 / 28.0) + jitter * 2.5) * PI / 180.0
            canvas.drawLine(
                cx + cos(a).toFloat() * innerR,
                cy + sin(a).toFloat() * innerR,
                cx + cos(a).toFloat() * maxR,
                cy + sin(a).toFloat() * maxR,
                spikeP
            )
        }
    }

    // --- 10 Comic & Manga Overlays ---

    fun drawOverlay(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        overlay: VoxGraphicOverlay,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float,
        activePanelIndex: Int = 0
    ) {
        when (overlay) {
            VoxGraphicOverlay.COMIC_SPEECH_BUBBLE -> drawComicSpeechBubble(canvas, bounds, scene, progress, unit, activePanelIndex = activePanelIndex)
            VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA -> drawComicOnomatopoeia(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.SUPERHERO_POWER_GRID -> drawSuperheroPowerGrid(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_ISSUE_COVER_CARD -> drawComicIssueCoverCard(canvas, bounds, scene, accentHex, unit)
            VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP -> drawMultiverseBranchMap(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_GUIDED_PANEL_PAN -> drawGuidedPanelIndicator(canvas, bounds, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_VS_MOVIE_CARD -> drawComicVsMovieCard(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.HERO_ALIGNMENT_CARD -> drawHeroAlignmentCard(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_ARC_TIMELINE -> drawComicArcTimeline(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.COMIC_PAGE_LAYOUT_PREVIEW -> drawComicPageLayoutPreview(canvas, bounds, scene, progress, accentHex, unit)
            else -> Unit
        }
    }

    private fun drawInkCard(canvas: Canvas, bounds: RectF, fill: Int, unit: Float) {
        canvas.drawRect(
            RectF(bounds.left + 8f * unit, bounds.top + 8f * unit, bounds.right + 8f * unit, bounds.bottom + 8f * unit),
            Paint().apply { color = Color.rgb(12, 12, 16) }
        )
        canvas.drawRect(bounds, Paint().apply { color = fill })
        canvas.drawRect(bounds, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 14, 18)
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
        })
    }

    /** v14.7.0 Extracts quoted dialogue ("...") from a comic narration line when present. */
    fun extractQuotedDialogue(line: String): String {
        val m = QUOTE_REGEX.find(line)
        return m?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    /** v14.7.0 Draws numbered cyan/gold panel guide boxes (1, 2, 3...) over detected panels for live verification. */
    fun drawComicPanelGuidesOverlay(
        canvas: Canvas,
        pageRect: RectF,
        state: ComicPanelDetector.GuidedPanelState,
        unit: Float
    ) {
        val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (4f * unit).coerceAtLeast(2.5f)
            pathEffect = DashPathEffect(floatArrayOf(12f * unit, 8f * unit), 0f)
        }
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG)
        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (24f * unit).coerceIn(16f, 34f)
            typeface = BOLD_SANS
            textAlign = Paint.Align.CENTER
        }
        state.panels.forEachIndexed { idx, norm ->
            val isActive = idx == state.activeIndex
            val rect = RectF(
                pageRect.left + norm.left * pageRect.width(),
                pageRect.top + norm.top * pageRect.height(),
                pageRect.left + norm.right * pageRect.width(),
                pageRect.top + norm.bottom * pageRect.height()
            )
            strokeP.color = if (isActive) Color.rgb(255, 224, 51) else Color.rgb(56, 189, 248)
            canvas.drawRect(rect, strokeP)
            val r = (20f * unit).coerceAtLeast(14f)
            val bx = rect.left + r + 10f * unit
            val by = rect.top + r + 10f * unit
            badgeFill.color = if (isActive) Color.rgb(255, 224, 51) else Color.rgb(56, 189, 248)
            canvas.drawCircle(bx, by, r, badgeFill)
            canvas.drawText("${idx + 1}", bx, by + numP.textSize * 0.35f, numP)
        }
    }

    /** v14.7.0 1.5s High-Energy Shorts Climax Teaser Hook banner on Scene 1 (0..1450ms). */
    fun drawShortsClimaxTeaserHook(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        unit: Float
    ) {
        if (elapsedMs !in 0L..1450L) return
        val fadeOut = if (elapsedMs > 1180L) ((1450L - elapsedMs) / 270f).coerceIn(0f, 1f) else 1f
        val popIn = (elapsedMs / 160f).coerceIn(0.3f, 1f)
        val bannerW = width * 0.78f
        val bannerH = (62f * unit).coerceAtLeast(46f)
        val cx = width * 0.5f
        val cy = height * 0.145f
        val rect = RectF(cx - bannerW * 0.5f, cy - bannerH * 0.5f, cx + bannerW * 0.5f, cy + bannerH * 0.5f)
        canvas.save()
        canvas.scale(popIn, popIn, cx, cy)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((240 * fadeOut).toInt(), 220, 38, 38) }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((255 * fadeOut).toInt(), 12, 12, 16)
            style = Paint.Style.STROKE
            strokeWidth = (5f * unit).coerceAtLeast(3f)
        }
        canvas.drawRect(RectF(rect.left + 6f * unit, rect.top + 6f * unit, rect.right + 6f * unit, rect.bottom + 6f * unit), Paint().apply { color = Color.argb((180 * fadeOut).toInt(), 0, 0, 0) })
        canvas.drawRect(rect, bg)
        canvas.drawRect(rect, border)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((255 * fadeOut).toInt(), 255, 232, 66)
            textSize = (24f * unit).coerceIn(16f, 34f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("WAIT FOR THE ENDING ⚡", cx, cy + txt.textSize * 0.34f, txt)
        canvas.restore()
    }

    /** v14.8.0 Resolves per-panel bubble text when separated by '|' (returns empty if current panel is skipped with '-' or blank). */
    fun resolveBubbleTextForPanel(scene: SceneBeat, activePanelIndex: Int): String {
        val raw = scene.style.comicBubbleText.trim()
        if (raw.contains("|")) {
            val parts = raw.split("|")
            val slot = parts.getOrNull(activePanelIndex)?.trim().orEmpty()
            return if (slot.isBlank() || slot == "-") "" else slot
        }
        return raw
            .ifBlank { extractQuotedDialogue(scene.line) }
            .ifBlank { scene.graphicCalloutText.trim() }
            .ifBlank { scene.line }
    }

    fun drawComicSpeechBubble(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        unit: Float,
        activePanelIndex: Int = 0
    ) {
        val resolvedQuote = resolveBubbleTextForPanel(scene, activePanelIndex)
        if (resolvedQuote.isBlank()) return
        // v14.9.0 Elastic overshoot comic bubble pop-in + playful settle tilt + gentle living float
        val popPhase = (progress / 0.16f).coerceIn(0f, 1f)
        val popScale = if (popPhase < 1f) {
            val ease = 1f - (1f - popPhase) * (1f - popPhase)
            val bounce = sin(popPhase * PI).toFloat() * 0.14f
            (0.22f + 0.78f * ease + bounce).coerceIn(0.2f, 1.13f)
        } else {
            1.0f + sin(progress * PI * 4.0).toFloat() * 0.012f
        }
        val tiltDeg = if (popPhase < 1f) -3.4f * (1f - popPhase) * cos(popPhase * PI * 1.4).toFloat() else 0f
        val hoverY = sin(progress * PI * 3.5).toFloat() * 2.8f * unit
        canvas.save()
        canvas.translate(0f, hoverY)
        canvas.rotate(tiltDeg, bounds.centerX(), bounds.centerY())
        canvas.scale(popScale, popScale, bounds.centerX(), bounds.centerY())

        val rawNarrator = scene.style.comicBubbleNarratorLabel.trim()
        val showNarrator = !rawNarrator.equals("NONE", ignoreCase = true)
        val narratorText = when {
            rawNarrator.isNotBlank() -> rawNarrator
            scene.headline.isNotBlank() -> scene.headline
            else -> ""
        }

        val bubbleTop = if (showNarrator && narratorText.isNotBlank()) {
            val narRect = RectF(bounds.left + 12f * unit, bounds.top + 6f * unit, bounds.left + bounds.width() * 0.66f, bounds.top + 44f * unit)
            drawInkCard(canvas, narRect, Color.rgb(255, 226, 66), unit * 0.7f)
            val narP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = (17f * unit).coerceIn(12f, 23f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(
                FrameLayoutEngine.ellipsizeToFit(narP, narratorText.uppercase(), narRect.width() - 16f * unit),
                narRect.left + 10f * unit,
                narRect.centerY() + 6f * unit,
                narP
            )
            bounds.top + 54f * unit
        } else {
            bounds.top + 10f * unit
        }

        // Spoken comic bubble with crisp comic shadow & bold ink outline
        val bub = RectF(bounds.left + 14f * unit, bubbleTop, bounds.right - 14f * unit, bounds.bottom - 24f * unit)
        canvas.drawRoundRect(
            RectF(bub.left + 6f * unit, bub.top + 7f * unit, bub.right + 6f * unit, bub.bottom + 7f * unit),
            30f * unit, 30f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 0, 0, 0) }
        )
        canvas.drawRoundRect(bub, 30f * unit, 30f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(bub, 30f * unit, 30f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = (5f * unit).coerceAtLeast(3f)
        })

        // Tail (LEFT, RIGHT, or NONE)
        val tailMode = scene.style.comicBubbleTailSide.uppercase()
        if (tailMode == "LEFT" || tailMode == "RIGHT") {
            val tail = Path().apply {
                if (tailMode == "RIGHT") {
                    moveTo(bub.right - 54f * unit, bub.bottom - 2f * unit)
                    lineTo(bub.right - 24f * unit, bub.bottom + 24f * unit)
                    lineTo(bub.right - 84f * unit, bub.bottom - 2f * unit)
                } else {
                    moveTo(bub.left + 54f * unit, bub.bottom - 2f * unit)
                    lineTo(bub.left + 24f * unit, bub.bottom + 24f * unit)
                    lineTo(bub.left + 84f * unit, bub.bottom - 2f * unit)
                }
                close()
            }
            canvas.drawPath(tail, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawPath(tail, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = (4f * unit).coerceAtLeast(2.5f) })
        }

        // Editable multi-line wrapped bubble text (supports per-panel '|' dialogue)
        val quote = resolvedQuote.uppercase()

        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 14, 18)
            textSize = (22f * unit).coerceIn(14f, 29f)
            typeface = BOLD_SANS
            textAlign = Paint.Align.CENTER
        }
        val maxLineW = (bub.width() - 34f * unit).coerceAtLeast(60f)
        val allWords = quote.split(WHITESPACE_REGEX).filter { it.isNotBlank() }
        val revealFrac = (progress / 0.28f).coerceIn(0.18f, 1f)
        val visibleCount = (allWords.size * revealFrac).toInt().coerceIn(1, allWords.size.coerceAtLeast(1))
        val words = allWords.take(visibleCount)
        val lines = mutableListOf<String>()
        var cur = ""
        for (w in words) {
            val cand = if (cur.isEmpty()) w else "$cur $w"
            if (txtP.measureText(cand) <= maxLineW || cur.isEmpty()) {
                cur = cand
            } else {
                lines += cur
                cur = w
                if (lines.size >= 3) break
            }
        }
        if (cur.isNotEmpty() && lines.size < 3) lines += cur
        val lineH = txtP.textSize * 1.22f
        val startY = bub.centerY() - ((lines.size - 1) * lineH) * 0.5f + txtP.textSize * 0.34f
        lines.forEachIndexed { i, ln ->
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(txtP, ln, maxLineW), bub.centerX(), startY + i * lineH, txtP)
        }
        canvas.restore()
    }

    private fun drawComicOnomatopoeia(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        val lower = "${scene.graphicCalloutText} ${scene.line} ${scene.headline}".lowercase()
        val word = when {
            lower.contains("explode") || lower.contains("boom") || lower.contains("destroy") -> "KRAKOOM!"
            lower.contains("web") || lower.contains("spider") -> "THWIP!"
            lower.contains("claw") || lower.contains("blade") || lower.contains("slash") -> "SNIKT!"
            lower.contains("laser") || lower.contains("lightning") || lower.contains("zap") -> "ZAP!"
            lower.contains("fast") || lower.contains("speed") || lower.contains("fly") -> "WHOOSH!"
            else -> scene.graphicCalloutText.trim().uppercase().take(12).ifBlank { "BAM!" }
        }
        val pop = (progress * 3.8f).coerceIn(0.25f, 1.06f)
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val rOut = min(bounds.width(), bounds.height()) * 0.44f * pop
        val rIn = rOut * 0.62f

        val star = Path()
        for (i in 0 until 24) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = i * PI / 12.0
            val px = cx + cos(a).toFloat() * r
            val py = cy + sin(a).toFloat() * r * 0.72f
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 48, 42) })
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 6f * unit })

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-10f)
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = (46f * unit * pop).coerceIn(24f, 64f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val outP = Paint(txtP).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 9f * unit }
        canvas.drawText(word, 0f, 14f * unit, outP)
        canvas.drawText(word, 0f, 14f * unit, txtP)
        canvas.restore()
    }

    private fun drawSuperheroPowerGrid(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(16, 20, 32), unit)
        val stats = listOf("STR" to 0.92f, "SPD" to 0.85f, "DUR" to 0.88f, "INT" to 0.78f, "ENG" to 0.95f, "FGT" to 0.82f)
        val cx = bounds.left + bounds.width() * 0.42f
        val cy = bounds.centerY() + 8f * unit
        val maxR = min(bounds.width() * 0.28f, bounds.height() * 0.36f)
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f * unit
        }
        for (ring in 1..3) {
            val r = maxR * ring / 3f
            val hex = Path()
            for (i in 0 until 6) {
                val a = (i * 60.0 - 90.0) * PI / 180.0
                val px = cx + cos(a).toFloat() * r
                val py = cy + sin(a).toFloat() * r
                if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
            }
            hex.close()
            canvas.drawPath(hex, gridP)
        }
        val grow = (progress * 1.6f).coerceIn(0.1f, 1f)
        val poly = Path()
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (15f * unit).coerceIn(11f, 20f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        stats.forEachIndexed { i, (lbl, score) ->
            val a = (i * 60.0 - 90.0) * PI / 180.0
            val px = cx + cos(a).toFloat() * maxR * score * grow
            val py = cy + sin(a).toFloat() * maxR * score * grow
            if (i == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
            canvas.drawText(lbl, cx + cos(a).toFloat() * (maxR + 18f * unit), cy + sin(a).toFloat() * (maxR + 18f * unit) + 5f * unit, lblP)
        }
        poly.close()
        canvas.drawPath(poly, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; alpha = 125 })
        canvas.drawPath(poly, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

        // Tier Badge on right
        val tier = scene.graphicCalloutText.ifBlank { "COSMIC TIER" }.uppercase().take(18)
        val badge = RectF(bounds.right - bounds.width() * 0.34f, bounds.centerY() - 26f * unit, bounds.right - 16f * unit, bounds.centerY() + 26f * unit)
        canvas.drawRoundRect(badge, 8f * unit, 8f * unit, Paint().apply { color = Color.rgb(228, 42, 42) })
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lblP, tier, badge.width() - 12f * unit), badge.centerX(), badge.centerY() + 6f * unit, lblP)
    }

    private fun drawComicIssueCoverCard(canvas: Canvas, bounds: RectF, scene: SceneBeat, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(246, 238, 214), unit)
        val topBar = RectF(bounds.left, bounds.top, bounds.right, bounds.top + 46f * unit)
        canvas.drawRect(topBar, Paint().apply { color = Color.rgb(212, 34, 34) })
        val corner = RectF(bounds.left, bounds.top, bounds.left + 64f * unit, bounds.top + 68f * unit)
        canvas.drawRect(corner, Paint().apply { color = accentHex })
        canvas.drawRect(corner, Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = (24f * unit).coerceIn(15f, 32f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("#${scene.id}", corner.centerX(), corner.centerY() + 8f * unit, numP)

        val mastP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (22f * unit).coerceIn(14f, 28f); typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(mastP, scene.headline.ifBlank { "FIRST APPEARANCE" }.uppercase(), bounds.width() - 88f * unit), corner.right + 14f * unit, topBar.centerY() + 8f * unit, mastP)

        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 20, 24); textSize = (20f * unit).coerceIn(13f, 26f); typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, scene.graphicCalloutText.ifBlank { scene.line }, bounds.width() - 32f * unit), bounds.left + 16f * unit, bounds.bottom - 24f * unit, bodyP)
    }

    private fun drawMultiverseBranchMap(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(12, 14, 26), unit)
        val yMid = bounds.centerY()
        val xStart = bounds.left + 26f * unit
        val xNexus = bounds.left + bounds.width() * 0.44f
        val xEnd = bounds.right - 26f * unit

        val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(86, 232, 255); strokeWidth = 6f * unit }
        val varP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 76, 178); strokeWidth = 5f * unit }
        val drawEnd = xStart + (xEnd - xStart) * (progress * 1.4f).coerceIn(0.1f, 1f)
        canvas.drawLine(xStart, yMid, min(drawEnd, xEnd), yMid, mainP)

        if (drawEnd > xNexus) {
            val branchProg = ((drawEnd - xNexus) / (xEnd - xNexus)).coerceIn(0f, 1f)
            val bx = xNexus + (xEnd - xNexus) * branchProg
            canvas.drawLine(xNexus, yMid, bx, yMid - bounds.height() * 0.28f * branchProg, varP)
            canvas.drawLine(xNexus, yMid, bx, yMid + bounds.height() * 0.28f * branchProg, Paint(varP).apply { color = accentHex })
            canvas.drawCircle(xNexus, yMid, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (16f * unit).coerceIn(11f, 21f); typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("MAIN CANON", xStart, yMid - 14f * unit, lblP)
        canvas.drawText("VARIANT A (WHAT IF?)", xNexus + 12f * unit, bounds.top + 30f * unit, Paint(lblP).apply { color = Color.rgb(255, 118, 206) })
        canvas.drawText("VARIANT B", xNexus + 12f * unit, bounds.bottom - 14f * unit, Paint(lblP).apply { color = accentHex })
    }

    private fun drawGuidedPanelIndicator(canvas: Canvas, bounds: RectF, progress: Float, accentHex: Int, unit: Float) {
        val activePanel = ((progress * 4f).toInt() + 1).coerceIn(1, 4)
        val pill = RectF(bounds.right - 190f * unit, bounds.top + 10f * unit, bounds.right - 12f * unit, bounds.top + 48f * unit)
        drawInkCard(canvas, pill, Color.rgb(255, 224, 66), unit * 0.6f)
        canvas.drawText(
            "GUIDED PANEL $activePanel / 4",
            pill.centerX(),
            pill.centerY() + 6f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK; textSize = (15f * unit).coerceIn(11f, 20f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
            }
        )
    }

    private fun drawComicVsMovieCard(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(22, 24, 32), unit)
        val mid = bounds.centerX()
        // Left: Comic Halftone Yellow/Red header
        canvas.drawRect(bounds.left, bounds.top, mid, bounds.top + 42f * unit, Paint().apply { color = accentHex })
        // Right: Widescreen Cinema Dark Blue header
        canvas.drawRect(mid, bounds.top, bounds.right, bounds.top + 42f * unit, Paint().apply { color = Color.rgb(24, 92, 168) })

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (18f * unit).coerceIn(12f, 24f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("COMIC CANON", (bounds.left + mid) * 0.5f, bounds.top + 28f * unit, Paint(hdrP).apply { color = Color.BLACK })
        canvas.drawText("MOVIE / LIVE-ACTION", (mid + bounds.right) * 0.5f, bounds.top + 28f * unit, Paint(hdrP).apply { color = Color.WHITE })

        val parts = scene.graphicCalloutText.split("vs", "|", ignoreCase = true).map { it.trim() }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (19f * unit).coerceIn(12f, 25f); textAlign = Paint.Align.CENTER
        }
        val colW = bounds.width() * 0.44f
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, parts.getOrElse(0) { "Original Issue Lore" }, colW), (bounds.left + mid) * 0.5f, bounds.centerY() + 18f * unit, bodyP)
        if (progress > 0.25f) {
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, parts.getOrElse(1) { "Big-Screen Rewrite" }, colW), (mid + bounds.right) * 0.5f, bounds.centerY() + 18f * unit, bodyP)
        }
    }

    private fun drawHeroAlignmentCard(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(20, 22, 30), unit)
        val pad = 20f * unit
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex; textSize = (24f * unit).coerceIn(15f, 30f); typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(titleP, scene.headline.ifBlank { "CHARACTER DOSSIER" }.uppercase(), bounds.width() - pad * 2f), bounds.left + pad, bounds.top + 36f * unit, titleP)

        // Alignment meter bar: HERO — ANTI-HERO — VILLAIN
        val barY = bounds.centerY() + 4f * unit
        val barL = bounds.left + pad
        val barR = bounds.right - pad
        val segW = (barR - barL) / 3f
        canvas.drawRect(barL, barY, barL + segW, barY + 14f * unit, Paint().apply { color = Color.rgb(46, 178, 255) })
        canvas.drawRect(barL + segW, barY, barL + segW * 2f, barY + 14f * unit, Paint().apply { color = Color.rgb(255, 196, 46) })
        canvas.drawRect(barL + segW * 2f, barY, barR, barY + 14f * unit, Paint().apply { color = Color.rgb(232, 46, 54) })

        val lower = "${scene.graphicCalloutText} ${scene.line}".lowercase()
        val targetFrac = when {
            lower.contains("villain") || lower.contains("evil") || lower.contains("tyrant") -> 0.86f
            lower.contains("anti") || lower.contains("dark") -> 0.50f
            else -> 0.16f
        }
        val needleX = barL + (barR - barL) * (targetFrac * (progress * 1.6f).coerceIn(0.1f, 1f))
        canvas.drawCircle(needleX, barY + 7f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(225, 228, 236); textSize = (17f * unit).coerceIn(11f, 22f); typeface = Typeface.MONOSPACE
        }
        canvas.drawText("HERO          ANTI-HERO          VILLAIN", barL, barY - 8f * unit, subP)
        canvas.drawText(
            FrameLayoutEngine.ellipsizeToFit(subP, "WEAKNESS: ${scene.graphicCalloutText.ifBlank { "Fatal Flaw / Kryptonite" }}", bounds.width() - pad * 2f),
            barL,
            bounds.bottom - 18f * unit,
            Paint(subP).apply { color = Color.rgb(255, 132, 132) }
        )
    }

    private fun drawComicArcTimeline(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(18, 20, 28), unit)
        val nodes = scene.graphicCalloutText.split(">", "|").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Origin #1", "Key Issue", "Crossover", "Aftermath") }
            .take(4)
        val y = bounds.centerY() + 10f * unit
        val left = bounds.left + 36f * unit
        val right = bounds.right - 36f * unit
        val span = right - left

        canvas.drawLine(left, y, left + span * (progress * 1.4f).coerceIn(0.1f, 1f), y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex; strokeWidth = 5f * unit
        })
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = (15f * unit).coerceIn(11f, 20f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        nodes.forEachIndexed { idx, label ->
            val nx = left + span * (idx.toFloat() / max(1, nodes.size - 1))
            canvas.drawCircle(nx, y, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 44, 44) })
            canvas.drawCircle(nx, y, 5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawText(label.take(12), nx, y - 18f * unit, lblP)
        }
    }

    private fun drawComicPageLayoutPreview(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawInkCard(canvas, bounds, Color.rgb(248, 240, 218), unit)
        val pad = 12f * unit
        val midX = bounds.centerX()
        val midY = bounds.centerY()
        val rects = listOf(
            RectF(bounds.left + pad, bounds.top + pad, midX - 5f * unit, midY - 5f * unit),
            RectF(midX + 5f * unit, bounds.top + pad, bounds.right - pad, midY - 5f * unit),
            RectF(bounds.left + pad, midY + 5f * unit, midX - 5f * unit, bounds.bottom - pad),
            RectF(midX + 5f * unit, midY + 5f * unit, bounds.right - pad, bounds.bottom - pad)
        )
        val activeIdx = (progress * 4f).toInt().coerceIn(0, 3)
        rects.forEachIndexed { idx, r ->
            val fill = if (idx == activeIdx) accentHex else Color.rgb(34, 38, 52)
            canvas.drawRect(r, Paint().apply { color = fill })
            canvas.drawRect(r, Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 3.5f * unit })
            canvas.drawText(
                "PANEL ${idx + 1}",
                r.centerX(),
                r.centerY() + 6f * unit,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (idx == activeIdx) Color.BLACK else Color.WHITE
                    textSize = (16f * unit).coerceIn(11f, 22f)
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
            )
        }
    }
}
