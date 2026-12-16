package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneTransitionType
import kotlin.math.max
import kotlin.math.min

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
        sceneSeed: Int = 1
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
}
