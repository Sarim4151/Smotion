package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Smotion v13.5.0 — Dual-Host Animated Shorts ("Nicomeetssiren" Storybook Banter) Engine.
 *
 * Delivers:
 *  - 2-character foreground host stage (custom uploaded cutout PNGs OR expressive built-in 2D hosts)
 *    with active-speaker bounce, tilt, speech-envelope mouth animation & idle blink/breathing.
 *  - Clean top-center 9:16 storybook captions with automatic 1-word gold/coral keyword highlighting.
 *  - Floating classical serif character nameplates (e.g. "CANENS", "NERITES").
 *  - 2D storybook parallax atmospheres: Underwater God-Rays + Bubbles, Sunset Fireflies, Gliding Birds.
 *  - Speaker-tag parser ([HOST1:], [HOST2:], NICO:, SIREN:, A:, B:) for 2-voice Kokoro dialogue.
 */
object StorybookBanterShortsEngine {

    private val host1TagRegex = Regex("""^\s*(?:\[\s*(?:HOST\s*1|H1|1|NICO|A)\s*:?\s*\]|(?:HOST\s*1|NICO|A)\s*:)\s*""", RegexOption.IGNORE_CASE)
    private val host2TagRegex = Regex("""^\s*(?:\[\s*(?:HOST\s*2|H2|2|SIREN|B)\s*:?\s*\]|(?:HOST\s*2|SIREN|B)\s*:)\s*""", RegexOption.IGNORE_CASE)

    /**
     * Parses a speaker prefix from a script line.
     * Returns Pair(speakerHost: 1 | 2 | 0, cleanedTextWithoutPrefix).
     */
    fun parseSpeakerTag(rawLine: String): Pair<Int, String> {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) return 0 to ""
        host1TagRegex.find(trimmed)?.let { m ->
            return 1 to trimmed.removeRange(m.range).trim()
        }
        host2TagRegex.find(trimmed)?.let { m ->
            return 2 to trimmed.removeRange(m.range).trim()
        }
        return 0 to trimmed
    }

    /**
     * Strips any [HOST1:] / [HOST2:] / NICO: / SIREN: prefix for clean captions or TTS.
     */
    fun stripSpeakerTag(rawLine: String): String = parseSpeakerTag(rawLine).second

    /**
     * Infers a fitting 2D storybook atmosphere from narration keywords.
     */
    fun inferAtmosphereForText(text: String): String {
        val low = text.lowercase()
        return when {
            listOf("sea", "ocean", "underwater", "river", "wave", "swim", "poseidon", "nereus", "island", "water", "deep", "shell", "ship").any { low.contains(it) } ->
                "UNDERWATER_RAYS"
            listOf("bird", "wing", "fly", "sky", "cliff", "mountain", "wind", "woodpecker", "eagle", "hawk", "cloud", "heaven").any { low.contains(it) } ->
                "FLOATING_BIRDS"
            listOf("forest", "wood", "tree", "night", "magic", "wand", "spell", "circe", "fire", "torch", "sunset", "dusk", "glow", "fog").any { low.contains(it) } ->
                "SUNSET_FIREFLIES"
            else -> "SUNSET_FIREFLIES"
        }
    }

    /**
     * 1. Draws layered 2D storybook atmospheric effects (god-rays + bubbles, sunset fireflies, or gliding birds).
     */
    fun drawStorybookAtmosphere(
        canvas: Canvas,
        width: Int,
        height: Int,
        preset: String,
        elapsedMs: Long,
        unit: Float,
        seed: Int
    ) {
        if (preset.isBlank() || preset == "NONE") return
        val w = width.toFloat()
        val h = height.toFloat()
        val tSec = elapsedMs / 1000f

        when (preset) {
            "UNDERWATER_RAYS" -> {
                // Soft diagonal sunlit underwater god-rays drifting from top
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 5) {
                    val sway = sin(tSec * (0.55f + i * 0.12f) + seed + i * 1.4f) * w * 0.04f
                    val topX = w * (0.12f + i * 0.19f) + sway
                    val topW = w * (0.06f + (i % 3) * 0.025f)
                    val botX = topX + w * 0.12f
                    val botW = topW * 2.1f
                    val path = Path().apply {
                        moveTo(topX - topW * 0.5f, 0f)
                        lineTo(topX + topW * 0.5f, 0f)
                        lineTo(botX + botW * 0.5f, h * 0.82f)
                        lineTo(botX - botW * 0.5f, h * 0.82f)
                        close()
                    }
                    val pulse = 0.65f + 0.35f * sin(tSec * 1.1f + i * 1.7f)
                    rayPaint.shader = LinearGradient(
                        topX, 0f, botX, h * 0.82f,
                        intArrayOf(
                            Color.argb((54 * pulse).toInt(), 210, 246, 255),
                            Color.argb((22 * pulse).toInt(), 150, 224, 244),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawPath(path, rayPaint)
                }
                // Rising translucent water bubbles
                val bubbleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f * unit
                }
                val bubbleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                }
                for (b in 0 until 14) {
                    val speed = 0.11f + (b % 4) * 0.045f
                    val cyFrac = 1.08f - ((tSec * speed + ((b * 37 + seed) % 100) / 100f) % 1.16f)
                    val cx = (((b * 83 + seed * 19) % 100) / 100f) * w + sin(tSec * 2.2f + b) * 10f * unit
                    val cy = cyFrac * h
                    val r = (3.5f + (b % 4) * 2.6f) * unit
                    bubbleFill.color = Color.argb(46, 215, 248, 255)
                    bubbleStroke.color = Color.argb(128, 232, 252, 255)
                    canvas.drawCircle(cx, cy, r, bubbleFill)
                    canvas.drawCircle(cx, cy, r, bubbleStroke)
                    // Specular bubble highlight dot
                    bubbleFill.color = Color.argb(175, 255, 255, 255)
                    canvas.drawCircle(cx - r * 0.32f, cy - r * 0.32f, r * 0.24f, bubbleFill)
                }
            }
            "SUNSET_FIREFLIES" -> {
                // Warm golden sunset mist at upper horizon
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.5f, h * 0.34f, max(w, h) * 0.55f,
                        intArrayOf(Color.argb(46, 255, 198, 112), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, glowPaint)

                // Drifting golden fireflies & storybook sparkles
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    maskFilter = BlurMaskFilter(max(3f, 8f * unit), BlurMaskFilter.Blur.NORMAL)
                }
                for (i in 0 until 16) {
                    val bx = (((i * 73 + seed * 29) % 100) / 100f) * w
                    val by = (((i * 41 + seed * 17) % 100) / 100f) * h * 0.85f
                    val dx = sin(tSec * (0.65f + (i % 4) * 0.2f) + i * 1.5f) * 22f * unit
                    val dy = cos(tSec * (0.5f + (i % 3) * 0.18f) + i) * 16f * unit
                    val twinkle = (0.35f + 0.65f * sin(tSec * 2.8f + i * 1.9f)).coerceIn(0f, 1f)
                    val r = (2.2f + (i % 3) * 1.5f) * unit
                    haloPaint.color = Color.argb((120 * twinkle).toInt(), 255, 214, 118)
                    dotPaint.color = Color.argb((235 * twinkle).toInt(), 255, 246, 212)
                    canvas.drawCircle(bx + dx, by + dy, r * 2.2f, haloPaint)
                    canvas.drawCircle(bx + dx, by + dy, r, dotPaint)
                }
            }
            "FLOATING_BIRDS" -> {
                // Silhouetted 2D storybook birds gliding smoothly across the sky
                val birdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                for (i in 0 until 6) {
                    val dir = if (i % 2 == 0) 1f else -1f
                    val speed = 0.075f + (i % 3) * 0.032f
                    val phase = ((tSec * speed + (i * 0.23f)) % 1.3f) - 0.15f
                    val bx = if (dir > 0f) phase * w else (1f - phase) * w
                    val by = h * (0.14f + (i % 4) * 0.085f) + sin(tSec * 2.1f + i * 1.6f) * 12f * unit
                    val span = (13f + (i % 3) * 6f) * unit
                    val flap = sin(tSec * (6.2f + (i % 3) * 1.1f) + i * 2f) * span * 0.42f
                    birdPaint.color = Color.argb(165, 36, 30, 28)
                    birdPaint.strokeWidth = (2.2f + (i % 2) * 0.8f) * unit
                    val p = Path().apply {
                        moveTo(bx - span, by - flap)
                        quadTo(bx - span * 0.45f, by - span * 0.35f - flap * 0.4f, bx, by)
                        quadTo(bx + span * 0.45f, by - span * 0.35f - flap * 0.4f, bx + span, by - flap)
                    }
                    canvas.drawPath(p, birdPaint)
                }
            }
        }
    }

    /**
     * 2. Draws a floating classical serif character/place nameplate (e.g. "CANENS", "NERITES").
     */
    fun drawFloatingCharacterNameplate(
        canvas: Canvas,
        width: Int,
        height: Int,
        nameplate: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val clean = nameplate.trim().uppercase()
        if (clean.isEmpty()) return
        val reveal = (elapsedMs / 360f).coerceIn(0f, 1f)
        val alpha = (reveal * 245f).toInt().coerceIn(0, 245)
        if (alpha <= 4) return

        val cx = width * 0.5f
        val isPortrait = height > width
        val cy = height * (if (isPortrait) 0.24f else 0.22f) + (1f - reveal) * 10f * unit

        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = (if (isPortrait) 34f else 42f) * unit
            letterSpacing = 0.24f
        }
        val maxW = width * 0.80f
        val tw = textP.measureText(clean)
        if (tw > maxW && tw > 1f) {
            textP.textSize *= (maxW / tw)
        }

        // Soft warm dark shadow for legibility over bright skies/water
        textP.color = Color.argb((alpha * 0.72f).toInt(), 18, 14, 12)
        canvas.drawText(clean, cx + 2f * unit, cy + 3f * unit, textP)

        // Warm champagne-gold serif lettering
        textP.color = Color.argb(alpha, 250, 224, 152)
        canvas.drawText(clean, cx, cy, textP)

        // Subtle delicate underline accent
        val halfRule = min(textP.measureText(clean) * 0.34f, width * 0.22f)
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.65f).toInt(), 250, 224, 152)
            strokeWidth = 1.6f * unit
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx - halfRule, cy + 10f * unit, cx + halfRule, cy + 10f * unit, rulePaint)
    }

    /**
     * 3. Draws Nicomeetssiren-style clean top-center single/two-line storybook captions
     * with crisp dark outline + automatic 1-word warm gold/coral keyword highlight.
     */
    fun drawStorybookTopKeywordCaption(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        scene: SceneBeat,
        verticalPos: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val rawText = stripSpeakerTag(scene.line).ifBlank { stripSpeakerTag(scene.headline) }.trim()
        if (rawText.isEmpty()) return

        // Determine active chunk (up to 6 words synced to spoken timestamps, or full short line)
        val displayWords: List<String>
        val activeWordInChunk: Int
        if (scene.words.isNotEmpty()) {
            val activeIdx = scene.words.indexOfLast { timeMs >= it.startMs }.coerceAtLeast(0)
            val chunkSize = 6
            val chunkStart = (activeIdx / chunkSize) * chunkSize
            val chunkEnd = min(scene.words.size, chunkStart + chunkSize)
            displayWords = scene.words.subList(chunkStart, chunkEnd).map { it.word }
            activeWordInChunk = (activeIdx - chunkStart).coerceIn(0, displayWords.lastIndex)
        } else {
            val allWords = rawText.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (allWords.isEmpty()) return
            val dur = (scene.endMs - scene.startMs).coerceAtLeast(1000L)
            val prog = ((timeMs - scene.startMs).toFloat() / dur.toFloat()).coerceIn(0f, 0.999f)
            val activeIdx = (prog * allWords.size).toInt().coerceIn(0, allWords.lastIndex)
            val chunkSize = 6
            val chunkStart = (activeIdx / chunkSize) * chunkSize
            val chunkEnd = min(allWords.size, chunkStart + chunkSize)
            displayWords = allWords.subList(chunkStart, chunkEnd)
            activeWordInChunk = (activeIdx - chunkStart).coerceIn(0, displayWords.lastIndex)
        }
        if (displayWords.isEmpty()) return

        val isPortrait = height > width
        val textSize = (if (isPortrait) 32f else 38f) * unit
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            this.textSize = textSize
            textAlign = Paint.Align.LEFT
        }
        val strokePaint = Paint(fillPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f * unit
            strokeJoin = Paint.Join.ROUND
            color = Color.argb(232, 18, 14, 14)
        }

        // Pick punch keyword: prioritize ALL-CAPS word, exclamation word, or longest meaningful word
        val stopWords = setOf("the", "and", "that", "this", "with", "from", "into", "were", "was", "are", "for", "but", "not", "you", "your", "him", "her", "she", "they", "them", "his", "who", "what", "why", "only", "once")
        val keywordIdx = displayWords.indexOfFirst { w ->
            val letters = w.filter { it.isLetter() }
            letters.length >= 2 && letters == letters.uppercase()
        }.takeIf { it >= 0 }
            ?: displayWords.indices.maxByOrNull { i ->
                val clean = displayWords[i].lowercase().filter { it.isLetter() }
                if (clean.length <= 2 || clean in stopWords) 0 else clean.length + (if (displayWords[i].contains('!') || displayWords[i].contains('?')) 4 else 0)
            } ?: activeWordInChunk

        // Wrap into at most 2 centered lines
        val maxLineW = width * 0.86f
        val spaceW = fillPaint.measureText(" ")
        val lines = mutableListOf<MutableList<Int>>()
        var curLine = mutableListOf<Int>()
        var curW = 0f
        for (i in displayWords.indices) {
            val ww = fillPaint.measureText(displayWords[i])
            if (curLine.isNotEmpty() && curW + spaceW + ww > maxLineW && lines.size < 1) {
                lines.add(curLine)
                curLine = mutableListOf(i)
                curW = ww
            } else {
                curLine.add(i)
                curW += (if (curLine.size > 1) spaceW else 0f) + ww
            }
        }
        if (curLine.isNotEmpty()) lines.add(curLine)

        // Position near top-center (matching Nicomeetssiren Shorts) with user vertical offset support
        val baseY = height * (if (isPortrait) 0.145f else 0.135f) + verticalPos * height * 0.35f
        val lineHeight = textSize * 1.24f
        val isExcited = scene.style.activeSpeakerHost == 1 || rawText.contains('!')
        val highlightColor = if (isExcited) Color.rgb(255, 198, 86) else Color.rgb(255, 128, 92)

        lines.forEachIndexed { lIdx, wordIndices ->
            val totalW = wordIndices.sumOf { fillPaint.measureText(displayWords[it]).toDouble() }.toFloat() +
                spaceW * (wordIndices.size - 1).coerceAtLeast(0)
            var x = (width - totalW) * 0.5f
            val y = baseY + lIdx * lineHeight
            wordIndices.forEach { wi ->
                val word = displayWords[wi]
                val isKey = (wi == keywordIdx)
                val isSpoken = (wi == activeWordInChunk)
                // Soft drop shadow
                fillPaint.color = Color.argb(140, 8, 6, 6)
                canvas.drawText(word, x + 2f * unit, y + 3.5f * unit, fillPaint)
                // Crisp dark ink outline
                canvas.drawText(word, x, y, strokePaint)
                // Foreground fill (highlight keyword in warm gold/coral, active spoken word crisp ivory)
                fillPaint.color = when {
                    isKey -> highlightColor
                    isSpoken -> Color.rgb(255, 250, 232)
                    else -> Color.rgb(246, 242, 234)
                }
                canvas.drawText(word, x, y, fillPaint)
                x += fillPaint.measureText(word) + spaceW
            }
        }
    }

    /**
     * 4. Draws the 2-Character Foreground Host Stage (Host 1 Left, Host 2 Right).
     * Active speaker bounces, tilts, scales up slightly, and animates mouth synced to speech energy!
     */
    fun drawDualHostForegroundStage(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        scene: SceneBeat,
        speechEnergy: Float,
        host1Bitmap: Bitmap?,
        host2Bitmap: Bitmap?,
        unit: Float
    ) {
        val activeSpeaker = scene.style.activeSpeakerHost // 0 = both calm, 1 = left speaking, 2 = right speaking
        val isPortrait = height > width
        val tSec = elapsedMs / 1000f
        val energy = speechEnergy.coerceIn(0f, 1f)
        // Smooth organic speech pulse (even in static preview when speechEnergy is 0, active speaker has lively posture)
        val talkWave = if (energy > 0.04f) {
            energy
        } else {
            (0.42f + 0.38f * abs(sin(tSec * 7.5f))).coerceIn(0f, 1f)
        }

        val hostH = height * (if (isPortrait) 0.25f else 0.34f)
        val baseY = height * (if (isPortrait) 0.96f else 0.97f)
        val leftX = width * (if (isPortrait) 0.24f else 0.16f)
        val rightX = width * (if (isPortrait) 0.76f else 0.84f)

        drawSingleHostSlot(
            canvas = canvas,
            cx = leftX,
            bottomY = baseY,
            targetH = hostH,
            isLeft = true,
            isSpeaking = (activeSpeaker == 1),
            talkWave = if (activeSpeaker == 1) talkWave else 0f,
            tSec = tSec,
            bmp = host1Bitmap,
            unit = unit
        )
        drawSingleHostSlot(
            canvas = canvas,
            cx = rightX,
            bottomY = baseY,
            targetH = hostH,
            isLeft = false,
            isSpeaking = (activeSpeaker == 2),
            talkWave = if (activeSpeaker == 2) talkWave else 0f,
            tSec = tSec,
            bmp = host2Bitmap,
            unit = unit
        )
    }

    private fun drawSingleHostSlot(
        canvas: Canvas,
        cx: Float,
        bottomY: Float,
        targetH: Float,
        isLeft: Boolean,
        isSpeaking: Boolean,
        talkWave: Float,
        tSec: Float,
        bmp: Bitmap?,
        unit: Float
    ) {
        val phaseOffset = if (isLeft) 0f else 1.7f
        val breath = sin(tSec * 2.2f + phaseOffset) * 3.5f * unit
        val speakBounce = if (isSpeaking) -abs(sin(tSec * 9.5f)) * 9f * unit * (0.45f + 0.55f * talkWave) else 0f
        val speakTilt = if (isSpeaking) {
            sin(tSec * 5.2f + phaseOffset) * 3.8f * (if (isLeft) 1f else -1f)
        } else {
            sin(tSec * 1.4f + phaseOffset) * 1.1f
        }
        val scale = if (isSpeaking) 1.06f + 0.025f * talkWave else 0.96f

        canvas.save()
        canvas.translate(cx, bottomY + breath + speakBounce)
        canvas.rotate(speakTilt)
        canvas.scale(scale, scale)

        // Subtle soft ground shadow under the host
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isSpeaking) 105 else 72, 10, 8, 8)
            maskFilter = BlurMaskFilter(max(3f, 9f * unit), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawOval(RectF(-targetH * 0.34f, -12f * unit, targetH * 0.34f, 6f * unit), shadowP)

        if (bmp != null && !bmp.isRecycled && bmp.width > 2 && bmp.height > 2) {
            val sc = targetH / bmp.height.toFloat()
            val drawW = bmp.width * sc
            val dst = RectF(-drawW * 0.5f, -targetH, drawW * 0.5f, 0f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = if (isSpeaking) 255 else 222
            }
            canvas.drawBitmap(bmp, null, dst, paint)
        } else {
            // Built-in expressive 2D storybook cartoon hosts so Dual-Host Mode looks great right out of the box!
            drawBuiltInStorybookHost(canvas, targetH, isLeft, isSpeaking, talkWave, tSec, unit)
        }
        canvas.restore()
    }

    private fun drawBuiltInStorybookHost(
        canvas: Canvas,
        h: Float,
        isLeft: Boolean,
        isSpeaking: Boolean,
        talkWave: Float,
        tSec: Float,
        unit: Float
    ) {
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 26, 18)
            style = Paint.Style.STROKE
            strokeWidth = max(2.2f, 3.2f * unit)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        // Periodic blink every ~3.4s
        val blinkCycle = (tSec + (if (isLeft) 0f else 1.5f)) % 3.4f
        val isBlinking = blinkCycle > 3.26f

        if (isLeft) {
            // HOST 1 (Left): Wide-eyed curious ancient explorer kid in warm tunic & cream traveler hat
            // Legs
            fill.color = Color.rgb(198, 134, 86)
            val legW = h * 0.085f
            canvas.drawRoundRect(RectF(-h * 0.14f, -h * 0.24f, -h * 0.14f + legW, -h * 0.02f), 4f * unit, 4f * unit, fill)
            canvas.drawRoundRect(RectF(h * 0.05f, -h * 0.24f, h * 0.05f + legW, -h * 0.02f), 4f * unit, 4f * unit, fill)
            canvas.drawRoundRect(RectF(-h * 0.14f, -h * 0.24f, -h * 0.14f + legW, -h * 0.02f), 4f * unit, 4f * unit, ink)
            canvas.drawRoundRect(RectF(h * 0.05f, -h * 0.24f, h * 0.05f + legW, -h * 0.02f), 4f * unit, 4f * unit, ink)

            // Tunic body
            val tunic = Path().apply {
                moveTo(-h * 0.17f, -h * 0.50f)
                lineTo(h * 0.17f, -h * 0.50f)
                lineTo(h * 0.22f, -h * 0.21f)
                lineTo(-h * 0.22f, -h * 0.21f)
                close()
            }
            fill.color = Color.rgb(192, 114, 62)
            canvas.drawPath(tunic, fill)
            canvas.drawPath(tunic, ink)
            // Belt
            fill.color = Color.rgb(122, 66, 36)
            canvas.drawRect(-h * 0.19f, -h * 0.36f, h * 0.19f, -h * 0.31f, fill)
            canvas.drawRect(-h * 0.19f, -h * 0.36f, h * 0.19f, -h * 0.31f, ink)

            // Expressive gesturing right arm when speaking
            val armAng = if (isSpeaking) -32f - 18f * sin(tSec * 8f) else 12f
            canvas.save()
            canvas.translate(h * 0.16f, -h * 0.45f)
            canvas.rotate(armAng)
            fill.color = Color.rgb(214, 148, 98)
            val armR = RectF(0f, -h * 0.045f, h * 0.22f, h * 0.045f)
            canvas.drawRoundRect(armR, 8f * unit, 8f * unit, fill)
            canvas.drawRoundRect(armR, 8f * unit, 8f * unit, ink)
            canvas.restore()

            // Head
            val headCy = -h * 0.66f
            val headR = h * 0.19f
            fill.color = Color.rgb(218, 152, 102)
            canvas.drawCircle(0f, headCy, headR, fill)
            canvas.drawCircle(0f, headCy, headR, ink)

            // Cream pointed traveler cap
            val hat = Path().apply {
                moveTo(-headR * 1.05f, headCy - headR * 0.32f)
                quadTo(0f, headCy - headR * 1.95f, headR * 1.05f, headCy - headR * 0.32f)
                quadTo(0f, headCy - headR * 0.10f, -headR * 1.05f, headCy - headR * 0.32f)
                close()
            }
            fill.color = Color.rgb(242, 232, 210)
            canvas.drawPath(hat, fill)
            canvas.drawPath(hat, ink)

            // Wide expressive eyes (looking right toward Host 2)
            val eyeY = headCy - headR * 0.06f
            val eyeR = headR * 0.24f
            for (ex in floatArrayOf(-headR * 0.22f, headR * 0.34f)) {
                if (isBlinking) {
                    canvas.drawLine(ex - eyeR * 0.7f, eyeY, ex + eyeR * 0.7f, eyeY, ink)
                } else {
                    fill.color = Color.WHITE
                    canvas.drawCircle(ex, eyeY, eyeR, fill)
                    canvas.drawCircle(ex, eyeY, eyeR, ink)
                    fill.color = Color.rgb(34, 24, 18)
                    canvas.drawCircle(ex + eyeR * 0.24f, eyeY, eyeR * 0.46f, fill)
                }
            }

            // Animated mouth synced to talkWave
            val mouthY = headCy + headR * 0.44f
            if (isSpeaking && talkWave > 0.15f) {
                val mh = headR * (0.14f + 0.22f * talkWave)
                val mw = headR * 0.30f
                fill.color = Color.rgb(122, 34, 34)
                canvas.drawOval(RectF(headR * 0.05f - mw, mouthY - mh, headR * 0.05f + mw, mouthY + mh), fill)
                canvas.drawOval(RectF(headR * 0.05f - mw, mouthY - mh, headR * 0.05f + mw, mouthY + mh), ink)
            } else {
                canvas.drawArc(RectF(-headR * 0.12f, mouthY - headR * 0.12f, headR * 0.24f, mouthY + headR * 0.14f), 15f, 150f, false, ink)
            }
        } else {
            // HOST 2 (Right): Deadpan winged storyteller owl/siren perched with golden lyre accent
            // Feathered body
            val body = RectF(-h * 0.24f, -h * 0.54f, h * 0.24f, -h * 0.05f)
            fill.color = Color.rgb(174, 118, 66)
            canvas.drawOval(body, fill)
            canvas.drawOval(body, ink)

            // Wing (flutters gently when speaking)
            val wingLift = if (isSpeaking) sin(tSec * 9f) * 8f else 0f
            canvas.save()
            canvas.translate(h * 0.14f, -h * 0.40f)
            canvas.rotate(14f + wingLift)
            fill.color = Color.rgb(142, 90, 46)
            val wing = RectF(-h * 0.08f, -h * 0.04f, h * 0.16f, h * 0.26f)
            canvas.drawOval(wing, fill)
            canvas.drawOval(wing, ink)
            canvas.restore()

            // Head
            val headCy = -h * 0.68f
            val headR = h * 0.185f
            fill.color = Color.rgb(212, 152, 102)
            canvas.drawCircle(0f, headCy, headR, fill)
            canvas.drawCircle(0f, headCy, headR, ink)

            // Hair bun + classical white headband
            fill.color = Color.rgb(92, 54, 34)
            canvas.drawCircle(headR * 0.25f, headCy - headR * 0.92f, headR * 0.44f, fill)
            canvas.drawCircle(headR * 0.25f, headCy - headR * 0.92f, headR * 0.44f, ink)
            fill.color = Color.rgb(248, 240, 222)
            canvas.drawRect(-headR * 0.92f, headCy - headR * 0.56f, headR * 0.92f, headCy - headR * 0.36f, fill)
            canvas.drawRect(-headR * 0.92f, headCy - headR * 0.56f, headR * 0.92f, headCy - headR * 0.36f, ink)

            // Deadpan half-lidded expressive eyes (looking left toward Host 1)
            val eyeY = headCy - headR * 0.06f
            val eyeR = headR * 0.22f
            for (ex in floatArrayOf(-headR * 0.34f, headR * 0.18f)) {
                if (isBlinking) {
                    canvas.drawLine(ex - eyeR * 0.7f, eyeY, ex + eyeR * 0.7f, eyeY, ink)
                } else {
                    fill.color = Color.WHITE
                    canvas.drawCircle(ex, eyeY, eyeR, fill)
                    canvas.drawCircle(ex, eyeY, eyeR, ink)
                    fill.color = Color.rgb(34, 24, 18)
                    canvas.drawCircle(ex - eyeR * 0.22f, eyeY + eyeR * 0.08f, eyeR * 0.42f, fill)
                    // Deadpan upper eyelid line
                    canvas.drawLine(ex - eyeR * 1.05f, eyeY - eyeR * 0.28f, ex + eyeR * 1.05f, eyeY - eyeR * 0.28f, ink)
                }
            }

            // Animated mouth synced to talkWave
            val mouthY = headCy + headR * 0.42f
            if (isSpeaking && talkWave > 0.15f) {
                val mh = headR * (0.12f + 0.20f * talkWave)
                val mw = headR * 0.28f
                fill.color = Color.rgb(122, 34, 34)
                canvas.drawOval(RectF(-headR * 0.06f - mw, mouthY - mh, -headR * 0.06f + mw, mouthY + mh), fill)
                canvas.drawOval(RectF(-headR * 0.06f - mw, mouthY - mh, -headR * 0.06f + mw, mouthY + mh), ink)
            } else {
                canvas.drawLine(-headR * 0.24f, mouthY, headR * 0.12f, mouthY, ink)
            }
        }
    }
}
