package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneTransitionType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.6 General Cinema Polish, Color Grading, 2.35:1 Anamorphic Letterbox,
 * Scene Cut Transitions, Per-Scene Camera Motion Presets & 4 Viral Caption Styles.
 */
object CinemaPolishAndTransitionsRenderer {

    /**
     * Applies per-scene Ken Burns / Camera Direction preset cleanly to the active Canvas.
     */
    fun applyCameraMotionPreset(
        canvas: Canvas,
        width: Int,
        height: Int,
        preset: CameraMotionPreset,
        progress: Float,
        energyScale: Float = 1.0f
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val p = progress.coerceIn(0f, 1f)
        val ease = p * p * (3f - 2f * p)
        val energy = energyScale.coerceIn(0.35f, 2.0f)
        when (preset) {
            CameraMotionPreset.STATIC_LOCK -> Unit
            CameraMotionPreset.ZOOM_IN -> {
                val sc = 1.0f + ease * (0.030f * energy)
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
            }
            CameraMotionPreset.ZOOM_OUT -> {
                val delta = 0.032f * energy
                val sc = (1.0f + delta) - ease * delta
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
            }
            CameraMotionPreset.PAN_LEFT_RIGHT -> {
                val panFrac = 0.028f * energy
                val sc = 1.0f + panFrac * 1.25f
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
                canvas.translate((0.5f - ease) * w * panFrac, 0f)
            }
            CameraMotionPreset.PAN_RIGHT_LEFT -> {
                val panFrac = 0.028f * energy
                val sc = 1.0f + panFrac * 1.25f
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
                canvas.translate((ease - 0.5f) * w * panFrac, 0f)
            }
        }
    }

    /**
     * Renders scene entry cut transitions (380ms for standard cuts, 520ms for stop-motion torn-paper rips).
     */
    fun drawSceneTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        transition: SceneTransitionType,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        sceneSeed: Int = 1,
        prevBackgroundBmp: Bitmap? = null
    ) {
        if (transition == SceneTransitionType.PAPER_PORTAL_ZOOM ||
            transition == SceneTransitionType.TORN_WINDOW_PEEK ||
            transition == SceneTransitionType.SPIRAL_NOTEBOOK_CURL
        ) {
            MotionGraphicsFxEngine.drawPaperStyleTransition(
                canvas = canvas,
                width = width,
                height = height,
                transitionKey = transition.key,
                elapsedMs = elapsedMs,
                accentHex = accentHex,
                unit = unit,
                sceneSeed = sceneSeed
            )
            return
        }
        if (transition == SceneTransitionType.LIQUID_INK_SPLASH || transition == SceneTransitionType.BURNING_PAPER_EMBER) {
            MotionGraphicsFxEngine.drawProTransition(
                canvas = canvas,
                width = width,
                height = height,
                transitionKey = transition.key,
                elapsedMs = elapsedMs,
                accentHex = accentHex,
                unit = unit,
                sceneSeed = sceneSeed
            )
            return
        }
        if (TornPaperMotionRenderer.isTornTransition(transition)) {
            TornPaperMotionRenderer.drawTornTransition(
                canvas = canvas,
                width = width,
                height = height,
                transition = transition,
                elapsedMs = elapsedMs,
                accentHex = accentHex,
                unit = unit,
                sceneSeed = sceneSeed
            )
            return
        }
        when (transition) {
            SceneTransitionType.AE_LIGHT_LEAK_WIPE -> {
                if (elapsedMs in 0L..500L) {
                    CinematicEditorialAeEngine.drawAnamorphicLightLeakWipe(canvas, width, height, elapsedMs, unit)
                }
                return
            }
            SceneTransitionType.AE_RADIAL_SPIN_BLUR -> {
                if (elapsedMs in 0L..440L) {
                    CinematicEditorialAeEngine.drawRadialSpinBlurTransition(canvas, width, height, elapsedMs, accentHex, unit)
                }
                return
            }
            SceneTransitionType.AE_PETAL_FOREGROUND_WIPE -> {
                if (elapsedMs in 0L..520L) {
                    CinematicEditorialAeEngine.drawForegroundPetalWipe(canvas, width, height, elapsedMs, unit)
                }
                return
            }
            SceneTransitionType.AE_WHIP_BLUR_PAN -> {
                if (elapsedMs in 0L..380L) {
                    CinematicEditorialAeEngine.drawWhipBlurPanTransition(canvas, width, height, elapsedMs, accentHex, unit)
                }
                return
            }
            SceneTransitionType.GLOWING_LASER_WIPE -> {
                if (elapsedMs in 0L..580L) {
                    drawGlowingLaserWipe(canvas, width, height, elapsedMs, accentHex, unit, sceneSeed, prevBackgroundBmp)
                }
                return
            }
            SceneTransitionType.BEFORE_AFTER_SPLIT_COMPARE -> {
                if (elapsedMs in 0L..1800L) {
                    drawBeforeAfterSplitCompare(canvas, width, height, elapsedMs, accentHex, unit, prevBackgroundBmp)
                }
                return
            }
            else -> Unit
        }
        if (elapsedMs < 0L || elapsedMs > 380L) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (elapsedMs <= 130L && (transition == SceneTransitionType.WHIP_PAN_SLIDE || transition == SceneTransitionType.HARD_CUT)) {
            val blurFrac = (1f - elapsedMs / 130f).coerceIn(0f, 1f)
            val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((44 * blurFrac).toInt(), 245, 240, 228)
                strokeWidth = 3.5f * unit
            }
            for (row in 0..9) {
                val y = h * (0.08f + row * 0.09f)
                val xOff = ((row % 3) * 0.12f) * w * blurFrac
                canvas.drawLine(xOff, y, xOff + w * 0.65f * blurFrac, y, streakPaint)
            }
        }
        if (transition == SceneTransitionType.HARD_CUT) return
        val frac = (1f - elapsedMs / 380f).coerceIn(0f, 1f)

        when (transition) {
            SceneTransitionType.CROSSFADE -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply {
                    color = Color.argb((170 * frac).toInt(), 18, 20, 26)
                })
            }
            SceneTransitionType.DIP_TO_BLACK -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply {
                    color = Color.argb((255 * frac).toInt(), 0, 0, 0)
                })
            }
            SceneTransitionType.FLASH_WHITE -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply {
                    color = Color.argb((235 * frac).toInt(), 255, 255, 255)
                })
            }
            SceneTransitionType.WHIP_PAN_SLIDE -> {
                val barW = w * frac
                canvas.drawRect(0f, 0f, barW, h, Paint().apply {
                    color = Color.argb((215 * frac).toInt(), 16, 18, 24)
                })
                canvas.drawLine(barW, 0f, barW, h, Paint().apply {
                    color = accentHex
                    strokeWidth = 8f * unit
                })
            }
            else -> Unit
        }
    }

    /**
     * Global Cinema Color Grading overlay applied uniformly across the frame.
     */
    fun applyGlobalColorGrade(
        canvas: Canvas,
        width: Int,
        height: Int,
        grade: CinemaColorGrade
    ) {
        if (grade == CinemaColorGrade.ORIGINAL) return
        val w = width.toFloat()
        val h = height.toFloat()
        when (grade) {
            CinemaColorGrade.TEAL_ORANGE_CINEMA -> {
                canvas.drawRect(0f, 0f, w, h * 0.55f, Paint().apply { color = Color.argb(34, 16, 132, 152) })
                canvas.drawRect(0f, h * 0.45f, w, h, Paint().apply { color = Color.argb(32, 235, 118, 36) })
            }
            CinemaColorGrade.NOIR_BW -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(88, 18, 18, 22) })
            }
            CinemaColorGrade.WARM_1970S_ARCHIVAL -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(48, 204, 148, 66) })
            }
            CinemaColorGrade.COLD_NORDIC_MYSTERY -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(52, 32, 78, 134) })
            }
            CinemaColorGrade.VIBRANT_COMIC_POP -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(26, 255, 62, 132) })
            }
            CinemaColorGrade.ORIGINAL -> Unit
        }
    }

    /**
     * Optional 2.35:1 Anamorphic Cinema Letterbox Bars.
     */
    fun drawAnamorphicLetterbox(canvas: Canvas, width: Int, height: Int, enabled: Boolean) {
        if (!enabled) return
        val barH = if (width > height) height * 0.115f else height * 0.075f
        val barP = Paint().apply { color = Color.BLACK }
        canvas.drawRect(0f, 0f, width.toFloat(), barH, barP)
        canvas.drawRect(0f, height - barH, width.toFloat(), height.toFloat(), barP)
    }

    /**
     * Renders word-synced captions in 4 viral styles (Hormozi Pop, Documentary Minimal, Comic Ink)
     * with adjustable vertical position. Returns true if it handled rendering (so Vox Classic stays default).
     */
    fun drawCustomStyleCaptionsIfSelected(
        canvas: Canvas,
        width: Int,
        height: Int,
        marginX: Float,
        defaultBaselineY: Float,
        timeMs: Long,
        scene: SceneBeat,
        style: CaptionStylePreset,
        verticalPos: Float,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ): Boolean {
        if (style == CaptionStylePreset.VOX_CLASSIC_BAR && verticalPos <= 0.05f) return false
        val words = scene.words
        if (words.isEmpty()) return true

        val activeIdx = words.indexOfFirst { timeMs in it.startMs..it.endMs }
            .let { if (it >= 0) it else words.indexOfLast { w -> w.startMs <= timeMs }.coerceAtLeast(0) }
        val chunkSize = when (style) {
            CaptionStylePreset.HORMOZI_BOLD_POP -> 4
            CaptionStylePreset.TORN_PAPER_ALPHABETS -> 5
            else -> 6
        }
        // Balanced chunking so a lonely 1-word tail ("EMPTY." / "YEARS.") doesn't flash briefly by itself
        val rawStart = (activeIdx / chunkSize) * chunkSize
        val remainingAfter = words.size - (rawStart + chunkSize)
        val (chunkStart, chunkEnd) = when {
            remainingAfter == 1 && chunkSize >= 4 -> rawStart to words.size
            rawStart > 0 && (words.size - rawStart) == 1 -> max(0, rawStart - chunkSize) to words.size
            else -> rawStart to min(words.size, rawStart + chunkSize)
        }
        val chunk = words.subList(chunkStart, chunkEnd)
        val text = chunk.joinToString(" ") { it.word }.trim()
        if (text.isBlank()) return true

        val shiftedY = defaultBaselineY - (verticalPos.coerceIn(0f, 1f) * height * 0.34f)
        val maxW = (width - marginX * 2f).coerceAtLeast(140f)

        when (style) {
            CaptionStylePreset.HORMOZI_BOLD_POP -> {
                val baseSize = (52f * unit).coerceIn(26f, 64f)
                val measureP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = baseSize
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val upperWords = chunk.map { it.word.trim().uppercase() }
                val joinedUpper = upperWords.joinToString(" ")
                val fitted = FrameLayoutEngine.fitTextSize(measureP, joinedUpper, maxW, baseSize, 22f * unit)
                val whiteFill = Paint(measureP).apply {
                    textSize = fitted
                    color = Color.WHITE
                }
                val activeFill = Paint(whiteFill).apply { color = accentHex }
                val powerFill = Paint(whiteFill).apply { color = Color.rgb(255, 212, 59) }
                val strokeP = Paint(whiteFill).apply {
                    color = Color.BLACK
                    this.style = Paint.Style.STROKE
                    strokeWidth = 9.5f * unit
                    strokeJoin = Paint.Join.ROUND
                }
                val emphSet = scene.style.emphasizedWords
                    .split(',', ';', '|')
                    .map { it.trim().lowercase().replace(Regex("""[^\p{L}\p{N}%]"""), "") }
                    .filter { it.length >= 2 }
                    .toSet()
                val spaceW = whiteFill.measureText(" ")
                val widths = upperWords.map { whiteFill.measureText(it) }
                val totalW = widths.sum() + spaceW * max(0, upperWords.size - 1)
                var wx = width * 0.5f - totalW * 0.5f
                chunk.forEachIndexed { localIdx, cw ->
                    val wStr = upperWords[localIdx]
                    val wW = widths[localIdx]
                    val isCur = (chunkStart + localIdx) == activeIdx
                    val clean = cw.word.lowercase().replace(Regex("""[^\p{L}\p{N}%]"""), "")
                    val isEmph = clean in emphSet
                    val wt = ((timeMs - cw.startMs) / 200f).coerceIn(0f, 1f)
                    val pop = if (isCur) 1f + (if (isEmph) 0.22f else 0.14f) * (1f - wt * wt) else 1f
                    canvas.save()
                    if (pop != 1f) canvas.scale(pop, pop, wx + wW * 0.5f, shiftedY - fitted * 0.3f)
                    canvas.drawText(wStr, wx, shiftedY, strokeP)
                    canvas.drawText(wStr, wx, shiftedY, when {
                        isCur && isEmph -> powerFill
                        isCur -> activeFill
                        isEmph -> powerFill
                        else -> whiteFill
                    })
                    canvas.restore()
                    wx += wW + spaceW
                }
            }

            CaptionStylePreset.DOCUMENTARY_MINIMAL -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (34f * unit).coerceIn(20f, 44f)
                    typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(6f * unit, 0f, 2f * unit, Color.BLACK)
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(p, text, maxW)
                canvas.drawText(safe, width * 0.5f, shiftedY, p)
            }

            CaptionStylePreset.COMIC_INK -> {
                // v14.3.0 Comicz-Style Motion-Comic Captions: 1-2 bold ALL-CAPS words, heavy black ink outline,
                // dynamic color-pop cycling (Yellow / Green / Red / Cyan) with zero boxy pill covering the art!
                val activeWord = scene.words.getOrNull(activeIdx)?.word?.trim().orEmpty()
                val nextWord = scene.words.getOrNull(activeIdx + 1)?.word?.trim().orEmpty()
                val comicPhrase = when {
                    activeWord.isBlank() -> text.uppercase()
                    activeWord.length <= 4 && nextWord.isNotBlank() && (activeWord.length + nextWord.length) <= 12 ->
                        "${activeWord.uppercase()} ${nextWord.uppercase()}"
                    else -> activeWord.uppercase()
                }
                val wordStart = scene.words.getOrNull(activeIdx)?.startMs ?: timeMs
                val popT = ((timeMs - wordStart).coerceAtLeast(0L) / 140f).coerceIn(0f, 1f)
                val popScale = 1f + 0.16f * (1f - popT) * (1f - popT)
                val comicPalette = intArrayOf(
                    Color.rgb(255, 224, 51),  // Electric Comic Yellow
                    Color.rgb(54, 232, 112),  // Hero Green
                    Color.rgb(255, 72, 72),   // Action Red
                    Color.rgb(56, 214, 255)   // Spider Cyan
                )
                val fillColor = comicPalette[activeIdx % comicPalette.size]
                val textSizePx = (52f * unit).coerceIn(30f, 68f)
                val comicTf = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = textSizePx
                    typeface = comicTf
                    textAlign = Paint.Align.CENTER
                    this.style = Paint.Style.STROKE
                    strokeWidth = (11f * unit).coerceAtLeast(6f)
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    setShadowLayer(8f * unit, 0f, 4f * unit, Color.argb(215, 0, 0, 0))
                }
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fillColor
                    textSize = textSizePx
                    typeface = comicTf
                    textAlign = Paint.Align.CENTER
                    this.style = Paint.Style.FILL
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(fillPaint, comicPhrase, maxW - 24f * unit)
                val comicY = (height * 0.62f + scene.style.captionOffsetY * height * 0.25f)
                    .coerceIn(height * 0.24f, height * 0.84f)
                canvas.save()
                canvas.scale(popScale, popScale, width * 0.5f, comicY - textSizePx * 0.3f)
                canvas.drawText(safe, width * 0.5f, comicY, strokePaint)
                canvas.drawText(safe, width * 0.5f, comicY, fillPaint)
                canvas.restore()
            }

            CaptionStylePreset.VOX_CLASSIC_BAR -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (38f * unit).coerceIn(22f, 48f)
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(p, text, maxW - 32f * unit)
                val tw = p.measureText(safe)
                val bg = RectF(width * 0.5f - tw * 0.5f - 16f * unit, shiftedY - 38f * unit, width * 0.5f + tw * 0.5f + 16f * unit, shiftedY + 14f * unit)
                canvas.drawRoundRect(bg, 10f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 16, 18, 22) })
                canvas.drawText(safe, width * 0.5f, shiftedY, p)
            }

            CaptionStylePreset.TORN_PAPER_ALPHABETS -> {
                drawTornPaperAlphabetCaption(
                    canvas = canvas,
                    centerX = width * 0.5f,
                    baselineY = shiftedY,
                    maxWidth = maxW,
                    chunk = chunk,
                    activeGlobalIndex = activeIdx,
                    chunkStart = chunkStart,
                    accentHex = accentHex,
                    unit = unit,
                    customTypeface = customTypeface,
                    emphasizedWordsCsv = scene.style.emphasizedWords
                )
            }
        }
        return true
    }

    /**
     * v10.19 Torn-Paper Cutout Alphabet Captions:
     * Renders every spoken letter on an individual hand-torn paper scrap (ransom/collage aesthetic)
     * with organic deterministic tilt, subtle drop shadow, and active spoken word highlight pop.
     */
    private fun drawTornPaperAlphabetCaption(
        canvas: Canvas,
        centerX: Float,
        baselineY: Float,
        maxWidth: Float,
        chunk: List<com.sarim.smotion.model.CaptionWord>,
        activeGlobalIndex: Int,
        chunkStart: Int,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?,
        emphasizedWordsCsv: String = ""
    ) {
        val fullText = chunk.joinToString(" ") { it.word.trim() }.uppercase()
        if (fullText.isBlank()) return

        val emphasizedSet = emphasizedWordsCsv
            .split(",")
            .map { it.trim().lowercase().replace(Regex("[^a-z0-9]"), "") }
            .filter { it.isNotEmpty() }
            .toSet()
        val isCharActive = BooleanArray(fullText.length)
        val isCharEmphasized = BooleanArray(fullText.length)
        var cursor = 0
        chunk.forEachIndexed { localIdx, wt ->
            val wUpper = wt.word.trim().uppercase()
            val wClean = wUpper.lowercase().replace(Regex("[^a-z0-9]"), "")
            val active = (chunkStart + localIdx) == activeGlobalIndex
            val emph = wClean.isNotEmpty() && wClean in emphasizedSet
            for (k in wUpper.indices) {
                if (cursor + k < isCharActive.size) {
                    isCharActive[cursor + k] = active
                    isCharEmphasized[cursor + k] = emph
                }
            }
            cursor += wUpper.length + 1
        }

        val letterCount = fullText.count { it != ' ' }.coerceAtLeast(1)
        val spaceCount = fullText.count { it == ' ' }
        val baseTileW = ((maxWidth - spaceCount * 22f * unit) / (letterCount * 1.10f)).coerceIn(19f * unit, 42f * unit)
        val tileH = baseTileW * 1.24f
        val gapX = (baseTileW * 0.10f).coerceAtLeast(2.2f * unit)
        val wordGap = (baseTileW * 0.64f).coerceAtLeast(15f * unit)

        var totalW = 0f
        fullText.forEachIndexed { i, ch ->
            totalW += if (ch == ' ') wordGap else baseTileW + (if (i < fullText.lastIndex && fullText[i + 1] != ' ') gapX else 0f)
        }

        val paperPalette = intArrayOf(
            Color.rgb(246, 239, 223),
            Color.rgb(236, 224, 198),
            Color.rgb(250, 245, 234),
            Color.rgb(228, 212, 184)
        )
        val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        val sansBold = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 12, 10, 8) }
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.4f * unit).coerceAtLeast(1f)
            color = Color.argb(75, 65, 50, 35)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = baseTileW * 0.78f
        }

        var x = centerX - totalW * 0.5f
        val cyBase = baselineY - tileH * 0.34f
        fullText.forEachIndexed { idx, ch ->
            if (ch == ' ') {
                x += wordGap
                return@forEachIndexed
            }
            val active = isCharActive[idx]
            val emphasized = isCharEmphasized[idx]
            val scale = when {
                active && emphasized -> 1.19f
                active || emphasized -> 1.13f
                else -> 1.0f
            }
            val h = (idx * 31 + ch.code * 17)
            val rotDeg = (((h % 9) - 4) * 0.85f)
            val dy = (((h / 9) % 5) - 2) * 1.4f * unit + (if (active) -5f * unit else 0f)
            val cx = x + baseTileW * 0.5f
            val cy = cyBase + dy
            val halfW = (baseTileW * 0.52f) * scale
            val halfH = (tileH * 0.50f) * scale

            val torn = android.graphics.Path().apply {
                val jag = 2.6f * unit
                fun j(s: Int): Float = ((((h + s * 53) and 7) - 3.5f) / 3.5f) * jag
                moveTo(-halfW + j(1), -halfH + j(2))
                lineTo(0f + j(3), -halfH - jag * 0.45f + j(4))
                lineTo(halfW + j(5), -halfH + j(6))
                lineTo(halfW + jag * 0.4f + j(7), 0f + j(8))
                lineTo(halfW + j(9), halfH + j(10))
                lineTo(0f + j(11), halfH + jag * 0.45f + j(12))
                lineTo(-halfW + j(13), halfH + j(14))
                lineTo(-halfW - jag * 0.4f + j(15), 0f + j(16))
                close()
            }

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(rotDeg)

            canvas.save()
            canvas.translate(2.5f * unit, 4f * unit)
            canvas.drawPath(torn, shadowPaint)
            canvas.restore()

            tilePaint.color = when { emphasized -> Color.rgb(188, 32, 32); active -> accentHex; else -> paperPalette[kotlin.math.abs(h) % paperPalette.size] }
            canvas.drawPath(torn, tilePaint)
            canvas.drawPath(torn, edgePaint)

            textPaint.typeface = if (idx % 3 == 0) serifBold else sansBold
            textPaint.textSize = baseTileW * (if (active) 0.86f else 0.78f)
            textPaint.color = when { emphasized -> Color.WHITE; active -> Color.rgb(18, 16, 14); else -> Color.rgb(28, 24, 20) }
            val textBaseline = -(textPaint.ascent() + textPaint.descent()) * 0.5f
            canvas.drawText(ch.toString(), 0f, textBaseline, textPaint)

            canvas.restore()
            x += baseTileW + (if (idx < fullText.lastIndex && fullText[idx + 1] != ' ') gapX else 0f)
        }
    }

    /**
     * v10.31 Universal Cinema Depth Vignette + Bottom Caption Contrast Scrim:
     * Gently frames the edges and deepens the bottom caption band so every caption style pops cleanly.
     */
    private var cachedVigW: Int = -1
    private var cachedVigH: Int = -1
    private var cachedVigPaint: Paint? = null
    private var cachedScrimPaint: Paint? = null

    fun drawCinemaDepthVignette(
        canvas: Canvas,
        width: Int,
        height: Int,
        showCaptionScrim: Boolean
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (cachedVigW != width || cachedVigH != height || cachedVigPaint == null || cachedScrimPaint == null) {
            cachedVigW = width
            cachedVigH = height
            cachedVigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.5f, h * 0.46f, max(w, h) * 0.78f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(26, 8, 8, 10), Color.argb(118, 6, 6, 8)),
                    floatArrayOf(0.45f, 0.78f, 1.0f),
                    Shader.TileMode.CLAMP
                )
            }
            cachedScrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h * 0.76f, 0f, h,
                    intArrayOf(Color.TRANSPARENT, Color.argb(145, 8, 8, 10)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
        cachedVigPaint?.let { canvas.drawRect(0f, 0f, w, h, it) }
        if (showCaptionScrim) {
            cachedScrimPaint?.let { canvas.drawRect(0f, h * 0.76f, w, h, it) }
        }
    }

    /**
     * v16.3.0 Center-crop helper for drawing a previous scene bitmap inside a clipped transition region.
     */
    private fun drawCenterCroppedBitmap(canvas: Canvas, bmp: Bitmap, width: Int, height: Int, alpha: Int = 255) {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val scale = max(width / bw, height / bh)
        val sw = width / scale
        val sh = height / scale
        val left = ((bw - sw) * 0.5f).toInt().coerceAtLeast(0)
        val top = ((bh - sh) * 0.5f).toInt().coerceAtLeast(0)
        val src = Rect(left, top, (left + sw).toInt().coerceAtMost(bmp.width), (top + sh).toInt().coerceAtMost(bmp.height))
        val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha.coerceIn(0, 255) }
        canvas.drawBitmap(bmp, src, dst, p)
    }

    /**
     * v16.3.0 Glowing Laser Split-Wipe (viral Step-by-Step AI Upgrade reveal beam).
     */
    private fun drawGlowingLaserWipe(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        sceneSeed: Int,
        prevBackgroundBmp: Bitmap?
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val rawT = (elapsedMs / 580f).coerceIn(0f, 1f)
        // Smooth cubic ease-in-out
        val t = if (rawT < 0.5f) 4f * rawT * rawT * rawT else 1f - (-2f * rawT + 2f) * (-2f * rawT + 2f) * (-2f * rawT + 2f) / 2f
        val slant = if (sceneSeed % 2 == 0) w * 0.10f else -w * 0.08f
        val beamXTop = -slant + (w + kotlin.math.abs(slant) * 2f) * t
        val beamXBot = beamXTop + slant

        // Retreating right side (previous scene or atmospheric veil)
        val rightPath = Path().apply {
            moveTo(beamXTop, 0f)
            lineTo(w + 20f, 0f)
            lineTo(w + 20f, h)
            lineTo(beamXBot, h)
            close()
        }
        canvas.save()
        canvas.clipPath(rightPath)
        if (prevBackgroundBmp != null && !prevBackgroundBmp.isRecycled) {
            drawCenterCroppedBitmap(canvas, prevBackgroundBmp, width, height, 255)
            canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(42, 8, 10, 16) })
        } else {
            val veilAlpha = ((1f - rawT) * 185f).toInt().coerceIn(0, 190)
            canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(veilAlpha, 10, 12, 20) })
        }
        canvas.restore()

        // Beam intensity envelope (fades cleanly at very start and end)
        val env = (sin(rawT * PI).toFloat()).coerceIn(0f, 1f)
        val glowHalfW = 74f * unit
        val midX = (beamXTop + beamXBot) * 0.5f
        val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                midX - glowHalfW, h * 0.5f,
                midX + glowHalfW, h * 0.5f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((125 * env).toInt(), 255, 190, 76),
                    Color.argb((220 * env).toInt(), 255, 244, 210),
                    Color.argb((125 * env).toInt(), 255, 190, 76),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.34f, 0.5f, 0.66f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val beamQuad = Path().apply {
            moveTo(beamXTop - glowHalfW, 0f)
            lineTo(beamXTop + glowHalfW, 0f)
            lineTo(beamXBot + glowHalfW, h)
            lineTo(beamXBot - glowHalfW, h)
            close()
        }
        canvas.drawPath(beamQuad, bloomPaint)

        // Inner warm halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((195 * env).toInt(), 255, 224, 138)
            strokeWidth = 14f * unit
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(beamXTop, 0f, beamXBot, h, haloPaint)

        // Hot white laser core
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((255 * env).toInt(), 255, 255, 255)
            strokeWidth = 4.5f * unit
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(beamXTop, 0f, beamXBot, h, corePaint)

        // Subtle luminous sparks along the sweep edge
        val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 12) {
            val fracY = ((i * 0.083f + rawT * 0.35f) % 1f)
            val sx = beamXTop + (beamXBot - beamXTop) * fracY + sin(i * 2.1 + rawT * 12.0).toFloat() * 14f * unit
            val sy = fracY * h
            val sr = (2.2f + (i % 3) * 1.4f) * unit * env
            sparkPaint.color = Color.argb((210 * env).toInt(), 255, 242, 198)
            canvas.drawCircle(sx, sy, sr, sparkPaint)
        }
    }

    /**
     * v16.3.0 Before / After Split-Screen Comparison Sweep (iconic finale wipe with AFTER | BEFORE pills).
     */
    private fun drawBeforeAfterSplitCompare(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        prevBackgroundBmp: Bitmap?
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = (elapsedMs / 1800f).coerceIn(0f, 1f)
        // Sweep from 0.14 -> 0.84 -> 0.50 -> exit right cleanly
        val splitFrac = when {
            t < 0.45f -> 0.14f + (t / 0.45f) * 0.70f
            t < 0.78f -> 0.84f - ((t - 0.45f) / 0.33f) * 0.34f
            else -> 0.50f + ((t - 0.78f) / 0.22f) * 0.56f
        }.coerceIn(0f, 1.06f)
        val fadeOut = if (t > 0.82f) (1f - (t - 0.82f) / 0.18f).coerceIn(0f, 1f) else 1f
        val splitX = w * splitFrac

        // Right side = "BEFORE" (retreating baseline frame)
        if (splitX < w) {
            canvas.save()
            canvas.clipRect(splitX, 0f, w, h)
            if (prevBackgroundBmp != null && !prevBackgroundBmp.isRecycled) {
                drawCenterCroppedBitmap(canvas, prevBackgroundBmp, width, height, (255 * fadeOut).toInt())
                // Slight muted cool baseline tint so upgraded left side pops
                canvas.drawRect(splitX, 0f, w, h, Paint().apply { color = Color.argb((65 * fadeOut).toInt(), 28, 34, 46) })
            } else {
                canvas.drawRect(splitX, 0f, w, h, Paint().apply { color = Color.argb((120 * fadeOut).toInt(), 22, 26, 34) })
            }
            canvas.restore()
        }

        // Glowing vertical divider
        val glowW = 24f * unit
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                splitX - glowW, 0f, splitX + glowW, 0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((150 * fadeOut).toInt(), 255, 224, 148),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(splitX - glowW, 0f, splitX + glowW, h, glowPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * fadeOut).toInt(), 255, 255, 255)
            strokeWidth = 3.5f * unit
        }
        canvas.drawLine(splitX, 0f, splitX, h, linePaint)

        // Center circular handle badge
        val handleCy = h * 0.52f
        val handleR = 24f * unit
        canvas.drawCircle(splitX, handleCy, handleR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((215 * fadeOut).toInt(), 16, 18, 26)
        })
        canvas.drawCircle(splitX, handleCy, handleR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * unit
            color = Color.argb((235 * fadeOut).toInt(), 255, 255, 255)
        })
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * fadeOut).toInt(), 255, 255, 255)
            textSize = 16f * unit
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("◀ ▶", splitX, handleCy + 6f * unit, arrowPaint)

        // Sleek frosted "AFTER" (left) and "BEFORE" (right) pill labels
        val pillY = h * 0.22f
        val pillW = 112f * unit
        val pillH = 38f * unit
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((205 * fadeOut).toInt(), 14, 16, 22) }
        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * unit
            color = Color.argb((110 * fadeOut).toInt(), 255, 255, 255)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * fadeOut).toInt(), 255, 255, 255)
            textSize = (18f * unit).coerceIn(13f, 26f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val afterRect = RectF(splitX - pillW - 14f * unit, pillY, splitX - 14f * unit, pillY + pillH)
        val beforeRect = RectF(splitX + 14f * unit, pillY, splitX + pillW + 14f * unit, pillY + pillH)
        if (afterRect.left > 8f * unit) {
            canvas.drawRoundRect(afterRect, 10f * unit, 10f * unit, pillBg)
            canvas.drawRoundRect(afterRect, 10f * unit, 10f * unit, pillBorder)
            canvas.drawText("AFTER", afterRect.centerX(), afterRect.centerY() + 6f * unit, labelPaint)
        }
        if (beforeRect.right < w - 8f * unit) {
            canvas.drawRoundRect(beforeRect, 10f * unit, 10f * unit, pillBg)
            canvas.drawRoundRect(beforeRect, 10f * unit, 10f * unit, pillBorder)
            canvas.drawText("BEFORE", beforeRect.centerX(), beforeRect.centerY() + 6f * unit, labelPaint)
        }
    }

    /**
     * v16.3.0 Floating Dark Frosted-Glass Step-by-Step Upgrade HUD Card
     * ("STEP 01 / 10" + glowing segmented pill progress bar + bold title + crisp subtitle).
     */
    fun drawStepProgressHud(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        totalScenes: Int,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val safeTotal = totalScenes.coerceAtLeast(1)
        val stepNum = (sceneIndex + 1).coerceIn(1, safeTotal)

        // Smooth ease-out slide-in during first 340ms
        val enterT = (elapsedMs / 340f).coerceIn(0f, 1f)
        val easeOut = 1f - (1f - enterT) * (1f - enterT) * (1f - enterT)
        val slideY = (1f - easeOut) * (-28f * unit)

        val isLandscape = width > height
        val cardW = if (isLandscape) (w * 0.40f).coerceIn(360f * unit, 640f * unit) else (w * 0.86f).coerceIn(280f * unit, w - 40f * unit)
        val padX = 24f * unit
        val padY = 18f * unit

        val titleText = scene.headline.trim()
            .ifBlank { scene.graphicCalloutText.trim() }
            .ifBlank { scene.line.trim().take(42) }
            .ifBlank { "Step $stepNum Upgrade" }
        val subtitleText = when {
            scene.graphicCalloutText.isNotBlank() && !scene.graphicCalloutText.equals(titleText, ignoreCase = true) ->
                scene.graphicCalloutText.trim()
            scene.line.isNotBlank() && !scene.line.equals(titleText, ignoreCase = true) ->
                scene.line.trim().take(64)
            else -> ""
        }
        val hasSubtitle = subtitleText.isNotBlank()
        val cardH = if (hasSubtitle) 144f * unit else 112f * unit

        val left = if (isLandscape) 42f * unit else (w - cardW) * 0.5f
        val top = (if (isLandscape) h * 0.06f else h * 0.055f) + slideY
        val cardRect = RectF(left, top, left + cardW, top + cardH)
        val cornerR = 18f * unit

        canvas.save()
        // Soft drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((110 * easeOut).toInt(), 0, 0, 0)
        }
        canvas.drawRoundRect(
            RectF(cardRect.left, cardRect.top + 6f * unit, cardRect.right, cardRect.bottom + 8f * unit),
            cornerR, cornerR, shadowPaint
        )

        // Dark frosted-glass base gradient
        val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.left, cardRect.bottom,
                intArrayOf(
                    Color.argb((212 * easeOut).toInt(), 18, 22, 32),
                    Color.argb((224 * easeOut).toInt(), 10, 12, 18)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, glassPaint)

        // Luminous glass rim border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * unit
            color = Color.argb((88 * easeOut).toInt(), 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, borderPaint)

        // Row 1: "STEP 01 / 10" badge + subtle live pulse dot
        val stepStr = "STEP %02d / %02d".format(stepNum, safeTotal)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * easeOut).toInt(), 255, 206, 92)
            textSize = (18f * unit).coerceIn(13f, 24f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val row1Y = cardRect.top + padY + 16f * unit
        canvas.drawText(stepStr, cardRect.left + padX, row1Y, badgePaint)

        val pulse = 0.65f + 0.35f * sin(elapsedMs / 240.0).toFloat()
        canvas.drawCircle(
            cardRect.right - padX - 6f * unit,
            row1Y - 6f * unit,
            5f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((230 * easeOut * pulse).toInt(), 94, 234, 212)
            }
        )

        // Row 2: Segmented glowing pill progress bar
        val segCount = safeTotal.coerceIn(2, 16)
        val filledCount = ((stepNum.toFloat() / safeTotal.toFloat()) * segCount).toInt().coerceIn(1, segCount)
        val barTop = row1Y + 12f * unit
        val barH = 7f * unit
        val gap = 5f * unit
        val availW = cardW - padX * 2f
        val segW = ((availW - gap * (segCount - 1)) / segCount).coerceAtLeast(6f * unit)
        val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((245 * easeOut).toInt(), 255, 204, 82)
        }
        val glowSegPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((70 * easeOut).toInt(), 255, 204, 82)
        }
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((54 * easeOut).toInt(), 255, 255, 255)
        }
        for (i in 0 until segCount) {
            val sx = cardRect.left + padX + i * (segW + gap)
            val segRect = RectF(sx, barTop, sx + segW, barTop + barH)
            if (i < filledCount) {
                canvas.drawRoundRect(
                    RectF(sx - 1.5f * unit, barTop - 2f * unit, sx + segW + 1.5f * unit, barTop + barH + 2f * unit),
                    barH, barH, glowSegPaint
                )
                canvas.drawRoundRect(segRect, barH * 0.5f, barH * 0.5f, filledPaint)
            } else {
                canvas.drawRoundRect(segRect, barH * 0.5f, barH * 0.5f, emptyPaint)
            }
        }

        // Row 3: Bold keyword title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((252 * easeOut).toInt(), 255, 255, 255)
            typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        FrameLayoutEngine.fitTextSize(titlePaint, titleText, availW, 30f * unit, 18f * unit)
        val safeTitle = FrameLayoutEngine.ellipsizeToFit(titlePaint, titleText, availW)
        val titleY = barTop + barH + 34f * unit
        canvas.drawText(safeTitle, cardRect.left + padX, titleY, titlePaint)

        // Row 4: Optional crisp subtitle
        if (hasSubtitle) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((205 * easeOut).toInt(), 206, 216, 232)
                typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            FrameLayoutEngine.fitTextSize(subPaint, subtitleText, availW, 19f * unit, 13f * unit)
            val safeSub = FrameLayoutEngine.ellipsizeToFit(subPaint, subtitleText, availW)
            canvas.drawText(safeSub, cardRect.left + padX, titleY + 26f * unit, subPaint)
        }
        canvas.restore()
    }
}
