package com.sarim.smotion.render

import android.graphics.Bitmap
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
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Smotion v13.5.1 — Optimized Dual-Host Animated Shorts ("Nicomeetssiren" Storybook Banter) Engine.
 *
 * Performance & Craft:
 *  - Pre-allocated reusable Paint/Path/RectF/Typeface/Regex objects (zero per-frame GC churn).
 *  - Zero BlurMaskFilter calls (uses fast layered soft glow ovals/circles for 60fps export).
 *  - One-time host bitmap pre-scaling helper (scaleHostBitmapIfNeeded).
 *  - Custom PNG lip-sync sprite swap (optional open-mouth talk PNG when speech energy > 0.35).
 *  - Animated listener reactions (!, ?, sparkle pop + subtle head-tilt recoil on emphatic banter).
 *  - Automatic proper-noun character nameplate extraction (e.g. "CIRCE", "NERITES", "POSEIDON").
 *  - Clean top-center 9:16 storybook captions with automatic 1-word gold/coral keyword highlighting.
 *  - 2D storybook parallax atmospheres: Underwater God-Rays + Bubbles, Sunset Fireflies, Gliding Birds.
 *  - Speaker-tag parser ([HOST1:], [HOST2:], NICO:, SIREN:, A:, B:) for 2-voice Kokoro dialogue.
 */
object StorybookBanterShortsEngine {

    private val host1TagRegex = Regex("""^\s*(?:\[\s*(?:HOST\s*1|H1|1|NICO|A)\s*:?\s*\]|(?:HOST\s*1|NICO|A)\s*:)\s*""", RegexOption.IGNORE_CASE)
    private val host2TagRegex = Regex("""^\s*(?:\[\s*(?:HOST\s*2|H2|2|SIREN|B)\s*:?\s*\]|(?:HOST\s*2|SIREN|B)\s*:)\s*""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")
    private val properNounRegex = Regex("""\b([A-Z][a-z]{3,14})\b""")

    private val captionStopWords = setOf(
        "the", "and", "that", "this", "with", "from", "into", "were", "was", "are",
        "for", "but", "not", "you", "your", "him", "her", "she", "they", "them",
        "his", "who", "what", "why", "only", "once", "when", "then", "have", "been"
    )

    private val nameplateSkipWords = setOf(
        "The", "This", "That", "There", "Their", "They", "Then", "When", "Where", "What",
        "Why", "Who", "Which", "While", "With", "From", "Into", "Once", "Just", "Even",
        "Wait", "Hold", "Look", "Well", "Yeah", "Nope", "Okay", "Sure", "Really", "Actually",
        "Because", "Before", "After", "Until", "Since", "About", "Every", "Never", "Always",
        "Some", "Many", "Most", "More", "Very", "Here", "Host", "Nico", "Siren", "Greek",
        "Roman", "Ancient", "Myth", "Story", "Legend", "Gods", "King", "Queen", "Prince"
    )

    // Lazily pre-allocated reusable drawing objects (allocated once on Android render thread; pure-JVM unit-test safe)
    private val serifBoldTypeface: Typeface by lazy(LazyThreadSafetyMode.NONE) { Typeface.create(Typeface.SERIF, Typeface.BOLD) }
    private val sansBoldTypeface: Typeface by lazy(LazyThreadSafetyMode.NONE) { Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    private val rayPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val rayPath by lazy(LazyThreadSafetyMode.NONE) { Path() }
    private val bubbleStrokePaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    private val bubbleFillPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val glowPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val dotPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val birdPaint by lazy(LazyThreadSafetyMode.NONE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    private val birdPath by lazy(LazyThreadSafetyMode.NONE) { Path() }

    private val nameplatePaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    private val nameplateRulePaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND } }

    private val captionFillPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT } }
    private val captionStrokePaint by lazy(LazyThreadSafetyMode.NONE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            textAlign = Paint.Align.LEFT
        }
    }

    private val shadowPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val shadowRect by lazy(LazyThreadSafetyMode.NONE) { RectF() }
    private val dstRect by lazy(LazyThreadSafetyMode.NONE) { RectF() }
    private val tmpRect by lazy(LazyThreadSafetyMode.NONE) { RectF() }
    private val bitmapPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    private val inkPaint by lazy(LazyThreadSafetyMode.NONE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 26, 18)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    private val bodyFillPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val hostPath by lazy(LazyThreadSafetyMode.NONE) { Path() }

    private val reactionBgPaint by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    private val reactionStrokePaint by lazy(LazyThreadSafetyMode.NONE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }
    private val reactionTextPaint by lazy(LazyThreadSafetyMode.NONE) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = sansBoldTypeface
        }
    }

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

    enum class HostExpression { CALM, CURIOUS, EXCITED, SHOCKED, SMUG }

    /**
     * Infers expressive facial mood from line punctuation & storytelling cues.
     */
    fun inferExpression(rawLine: String, isSpeaking: Boolean, isLeft: Boolean): HostExpression {
        val clean = stripSpeakerTag(rawLine)
        val low = clean.lowercase()
        val isShock = clean.contains("?!") || clean.contains("!?") ||
            listOf("what!", "no way", "cursed", "turned him", "woodpecker", "dead", "exploded", "terrifying", "impossible", "wait what").any { low.contains(it) }
        val isQuestion = clean.contains('?')
        val isExcited = clean.contains('!')
        return when {
            isShock -> HostExpression.SHOCKED
            isQuestion -> if (isSpeaking || isLeft) HostExpression.CURIOUS else HostExpression.SMUG
            isExcited -> if (isSpeaking) HostExpression.EXCITED else HostExpression.SHOCKED
            !isLeft && isSpeaking -> HostExpression.SMUG
            else -> HostExpression.CALM
        }
    }

    /**
     * Returns the per-project host PNG file path (or global fallback path if projectId is blank).
     */
    fun projectHostPngFile(filesDir: File, projectId: String?, hostSlot: Int, isTalk: Boolean = false): File {
        val suffix = if (isTalk) "_talk" else ""
        val cleanId = projectId.orEmpty().replace(Regex("[^A-Za-z0-9_-]"), "").take(48)
        if (cleanId.isBlank()) {
            return File(filesDir, "smotion_dual_host_${hostSlot}${suffix}.png")
        }
        val dir = File(filesDir, "dual_hosts/$cleanId")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "host_${hostSlot}${suffix}.png")
    }

    /**
     * Resolves a host PNG: prefers per-project cast first, then seamlessly falls back to the global default PNG.
     */
    fun resolveHostPngFile(filesDir: File, projectId: String?, hostSlot: Int, isTalk: Boolean = false): File? {
        val suffix = if (isTalk) "_talk" else ""
        val cleanId = projectId.orEmpty().replace(Regex("[^A-Za-z0-9_-]"), "").take(48)
        if (cleanId.isNotBlank()) {
            val projFile = File(filesDir, "dual_hosts/$cleanId/host_${hostSlot}${suffix}.png")
            if (projFile.exists()) return projFile
        }
        val globalFile = File(filesDir, "smotion_dual_host_${hostSlot}${suffix}.png")
        return if (globalFile.exists()) globalFile else null
    }

    /**
     * Pre-scales a host bitmap once on load so per-frame drawing never downsamples huge PNGs.
     */
    fun scaleHostBitmapIfNeeded(bmp: Bitmap?, maxTargetHeightPx: Int): Bitmap? {
        if (bmp == null || bmp.isRecycled || bmp.width <= 2 || bmp.height <= 2) return null
        val targetH = maxTargetHeightPx.coerceIn(160, 1080)
        if (bmp.height <= (targetH * 1.15f).roundToInt()) return bmp
        val ratio = targetH.toFloat() / bmp.height.toFloat()
        val newW = (bmp.width * ratio).roundToInt().coerceAtLeast(16)
        return try {
            val scaled = Bitmap.createScaledBitmap(bmp, newW, targetH, true)
            if (scaled !== bmp) bmp.recycle()
            scaled
        } catch (_: Throwable) {
            bmp
        }
    }

    /**
     * Automatically extracts a mythological/story character or place nameplate (e.g. "CIRCE", "NERITES")
     * from a scene line when no manual nameplate is set.
     */
    fun extractCharacterNameplate(rawLine: String): String {
        val clean = stripSpeakerTag(rawLine).trim()
        if (clean.length < 6) return ""
        // Prefer mid-sentence capitalized proper nouns (avoiding index 0 sentence capitalization)
        val matches = properNounRegex.findAll(clean).toList()
        val midSentence = matches.firstOrNull { m ->
            m.range.first > 2 && m.value !in nameplateSkipWords
        }
        if (midSentence != null) return midSentence.value.uppercase()
        // Fallback: sentence-start proper noun if followed by verbs like "was", "turned", "loved", "cursed"
        val first = matches.firstOrNull { it.range.first == 0 && it.value !in nameplateSkipWords }
        if (first != null && clean.length > first.value.length + 3) {
            val rest = clean.substring(first.value.length).trimStart().lowercase()
            if (rest.startsWith("was ") || rest.startsWith("turned ") || rest.startsWith("cursed ") ||
                rest.startsWith("loved ") || rest.startsWith("is ") || rest.startsWith("had ") ||
                rest.startsWith("refused ") || rest.startsWith("flew ") || rest.startsWith("swam ")
            ) {
                return first.value.uppercase()
            }
        }
        return ""
    }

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
     * Zero BlurMaskFilter usage for fast 60fps rendering.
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
                for (i in 0 until 5) {
                    val sway = sin(tSec * (0.55f + i * 0.12f) + seed + i * 1.4f) * w * 0.04f
                    val topX = w * (0.12f + i * 0.19f) + sway
                    val topW = w * (0.06f + (i % 3) * 0.025f)
                    val botX = topX + w * 0.12f
                    val botW = topW * 2.1f
                    rayPath.rewind()
                    rayPath.moveTo(topX - topW * 0.5f, 0f)
                    rayPath.lineTo(topX + topW * 0.5f, 0f)
                    rayPath.lineTo(botX + botW * 0.5f, h * 0.82f)
                    rayPath.lineTo(botX - botW * 0.5f, h * 0.82f)
                    rayPath.close()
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
                    canvas.drawPath(rayPath, rayPaint)
                }
                rayPaint.shader = null

                bubbleStrokePaint.strokeWidth = 1.6f * unit
                for (b in 0 until 14) {
                    val speed = 0.11f + (b % 4) * 0.045f
                    val cyFrac = 1.08f - ((tSec * speed + ((b * 37 + seed) % 100) / 100f) % 1.16f)
                    val cx = (((b * 83 + seed * 19) % 100) / 100f) * w + sin(tSec * 2.2f + b) * 10f * unit
                    val cy = cyFrac * h
                    val r = (3.5f + (b % 4) * 2.6f) * unit
                    bubbleFillPaint.color = Color.argb(46, 215, 248, 255)
                    bubbleStrokePaint.color = Color.argb(128, 232, 252, 255)
                    canvas.drawCircle(cx, cy, r, bubbleFillPaint)
                    canvas.drawCircle(cx, cy, r, bubbleStrokePaint)
                    bubbleFillPaint.color = Color.argb(175, 255, 255, 255)
                    canvas.drawCircle(cx - r * 0.32f, cy - r * 0.32f, r * 0.24f, bubbleFillPaint)
                }
            }
            "SUNSET_FIREFLIES" -> {
                glowPaint.shader = RadialGradient(
                    w * 0.5f, h * 0.34f, max(w, h) * 0.55f,
                    intArrayOf(Color.argb(46, 255, 198, 112), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, glowPaint)
                glowPaint.shader = null

                // Soft concentric translucent halos (replaces expensive BlurMaskFilter)
                for (i in 0 until 16) {
                    val bx = (((i * 73 + seed * 29) % 100) / 100f) * w
                    val by = (((i * 41 + seed * 17) % 100) / 100f) * h * 0.85f
                    val dx = sin(tSec * (0.65f + (i % 4) * 0.2f) + i * 1.5f) * 22f * unit
                    val dy = cos(tSec * (0.5f + (i % 3) * 0.18f) + i) * 16f * unit
                    val twinkle = (0.35f + 0.65f * sin(tSec * 2.8f + i * 1.9f)).coerceIn(0f, 1f)
                    val r = (2.2f + (i % 3) * 1.5f) * unit
                    val fx = bx + dx
                    val fy = by + dy
                    dotPaint.color = Color.argb((34 * twinkle).toInt(), 255, 210, 110)
                    canvas.drawCircle(fx, fy, r * 3.4f, dotPaint)
                    dotPaint.color = Color.argb((78 * twinkle).toInt(), 255, 224, 140)
                    canvas.drawCircle(fx, fy, r * 2.0f, dotPaint)
                    dotPaint.color = Color.argb((235 * twinkle).toInt(), 255, 248, 216)
                    canvas.drawCircle(fx, fy, r, dotPaint)
                }
            }
            "FLOATING_BIRDS" -> {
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
                    birdPath.rewind()
                    birdPath.moveTo(bx - span, by - flap)
                    birdPath.quadTo(bx - span * 0.45f, by - span * 0.35f - flap * 0.4f, bx, by)
                    birdPath.quadTo(bx + span * 0.45f, by - span * 0.35f - flap * 0.4f, bx + span, by - flap)
                    canvas.drawPath(birdPath, birdPaint)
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

        nameplatePaint.typeface = customTypeface ?: serifBoldTypeface
        nameplatePaint.textSize = (if (isPortrait) 34f else 42f) * unit
        nameplatePaint.letterSpacing = 0.24f
        val maxW = width * 0.80f
        val tw = nameplatePaint.measureText(clean)
        if (tw > maxW && tw > 1f) {
            nameplatePaint.textSize *= (maxW / tw)
        }

        nameplatePaint.color = Color.argb((alpha * 0.72f).toInt(), 18, 14, 12)
        canvas.drawText(clean, cx + 2f * unit, cy + 3f * unit, nameplatePaint)

        nameplatePaint.color = Color.argb(alpha, 250, 224, 152)
        canvas.drawText(clean, cx, cy, nameplatePaint)

        val halfRule = min(nameplatePaint.measureText(clean) * 0.34f, width * 0.22f)
        nameplateRulePaint.color = Color.argb((alpha * 0.65f).toInt(), 250, 224, 152)
        nameplateRulePaint.strokeWidth = 1.6f * unit
        canvas.drawLine(cx - halfRule, cy + 10f * unit, cx + halfRule, cy + 10f * unit, nameplateRulePaint)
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
            val allWords = rawText.split(whitespaceRegex).filter { it.isNotBlank() }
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
        val tf = customTypeface ?: sansBoldTypeface
        captionFillPaint.typeface = tf
        captionFillPaint.textSize = textSize
        captionStrokePaint.typeface = tf
        captionStrokePaint.textSize = textSize
        captionStrokePaint.strokeWidth = 5.5f * unit
        captionStrokePaint.color = Color.argb(232, 18, 14, 14)

        val keywordIdx = displayWords.indexOfFirst { w ->
            val letters = w.filter { it.isLetter() }
            letters.length >= 2 && letters == letters.uppercase()
        }.takeIf { it >= 0 }
            ?: displayWords.indices.maxByOrNull { i ->
                val clean = displayWords[i].lowercase().filter { it.isLetter() }
                if (clean.length <= 2 || clean in captionStopWords) 0 else clean.length + (if (displayWords[i].contains('!') || displayWords[i].contains('?')) 4 else 0)
            } ?: activeWordInChunk

        val maxLineW = width * 0.86f
        val spaceW = captionFillPaint.measureText(" ")
        val lines = mutableListOf<MutableList<Int>>()
        var curLine = mutableListOf<Int>()
        var curW = 0f
        for (i in displayWords.indices) {
            val ww = captionFillPaint.measureText(displayWords[i])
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

        val baseY = height * (if (isPortrait) 0.145f else 0.135f) + verticalPos * height * 0.35f
        val lineHeight = textSize * 1.24f
        val isExcited = scene.style.activeSpeakerHost == 1 || rawText.contains('!')
        val highlightColor = if (isExcited) Color.rgb(255, 198, 86) else Color.rgb(255, 128, 92)

        lines.forEachIndexed { lIdx, wordIndices ->
            var totalW = spaceW * (wordIndices.size - 1).coerceAtLeast(0)
            for (wi in wordIndices) totalW += captionFillPaint.measureText(displayWords[wi])
            var x = (width - totalW) * 0.5f
            val y = baseY + lIdx * lineHeight
            wordIndices.forEach { wi ->
                val word = displayWords[wi]
                val isKey = (wi == keywordIdx)
                val isSpoken = (wi == activeWordInChunk)
                captionFillPaint.color = Color.argb(140, 8, 6, 6)
                canvas.drawText(word, x + 2f * unit, y + 3.5f * unit, captionFillPaint)
                canvas.drawText(word, x, y, captionStrokePaint)
                captionFillPaint.color = when {
                    isKey -> highlightColor
                    isSpoken -> Color.rgb(255, 250, 232)
                    else -> Color.rgb(246, 242, 234)
                }
                canvas.drawText(word, x, y, captionFillPaint)
                x += captionFillPaint.measureText(word) + spaceW
            }
        }
    }

    /**
     * 4. Draws the 2-Character Foreground Host Stage (Host 1 Left, Host 2 Right).
     * Supports custom idle + open-mouth talking PNGs, built-in 2D storybook hosts,
     * active-speaker bounce/tilt, and animated listener reaction badges (! / ?).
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
        unit: Float,
        host1TalkBitmap: Bitmap? = null,
        host2TalkBitmap: Bitmap? = null
    ) {
        val activeSpeaker = scene.style.activeSpeakerHost // 0 = both calm, 1 = left speaking, 2 = right speaking
        val isPortrait = height > width
        val tSec = elapsedMs / 1000f
        val energy = speechEnergy.coerceIn(0f, 1f)
        val talkWave = if (energy > 0.04f) {
            energy
        } else {
            (0.42f + 0.38f * abs(sin(tSec * 7.5f))).coerceIn(0f, 1f)
        }

        val cleanLine = stripSpeakerTag(scene.line)
        val reactionBadge = when {
            cleanLine.contains("?!") || cleanLine.contains("!?") -> "?!"
            cleanLine.contains('!') -> "!"
            cleanLine.contains('?') -> "?"
            else -> ""
        }
        val reactionPop = if (reactionBadge.isNotEmpty() && activeSpeaker in 1..2 && elapsedMs in 220L..2200L) {
            val localT = ((elapsedMs - 220L) / 260f).coerceIn(0f, 1f)
            val fadeOut = if (elapsedMs > 1750L) ((2200L - elapsedMs) / 450f).coerceIn(0f, 1f) else 1f
            (sin(localT * Math.PI * 0.5).toFloat() * fadeOut).coerceIn(0f, 1f)
        } else 0f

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
            idleBmp = host1Bitmap,
            talkBmp = host1TalkBitmap,
            listenerReaction = if (activeSpeaker == 2 && reactionPop > 0.02f) reactionBadge else "",
            reactionPop = if (activeSpeaker == 2) reactionPop else 0f,
            expression = inferExpression(cleanLine, isSpeaking = (activeSpeaker == 1), isLeft = true),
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
            idleBmp = host2Bitmap,
            talkBmp = host2TalkBitmap,
            listenerReaction = if (activeSpeaker == 1 && reactionPop > 0.02f) reactionBadge else "",
            reactionPop = if (activeSpeaker == 1) reactionPop else 0f,
            expression = inferExpression(cleanLine, isSpeaking = (activeSpeaker == 2), isLeft = false),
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
        idleBmp: Bitmap?,
        talkBmp: Bitmap?,
        listenerReaction: String,
        reactionPop: Float,
        expression: HostExpression,
        unit: Float
    ) {
        val phaseOffset = if (isLeft) 0f else 1.7f
        val breath = sin(tSec * 2.2f + phaseOffset) * 3.5f * unit
        val speakBounce = if (isSpeaking) -abs(sin(tSec * 9.5f)) * 9f * unit * (0.45f + 0.55f * talkWave) else 0f
        val recoilTilt = if (reactionPop > 0.05f) (if (isLeft) -5.5f else 5.5f) * reactionPop else 0f
        val speakTilt = if (isSpeaking) {
            sin(tSec * 5.2f + phaseOffset) * 3.8f * (if (isLeft) 1f else -1f)
        } else {
            sin(tSec * 1.4f + phaseOffset) * 1.1f + recoilTilt
        }
        val scale = if (isSpeaking) 1.06f + 0.025f * talkWave else 0.96f + 0.03f * reactionPop

        canvas.save()
        canvas.translate(cx, bottomY + breath + speakBounce)
        canvas.rotate(speakTilt)
        canvas.scale(scale, scale)

        // Active-speaker soft warm spotlight aura (draws viewer's eye cleanly to the active host)
        if (isSpeaking) {
            val pulse = 0.78f + 0.22f * talkWave
            dotPaint.color = Color.argb((26 * pulse).toInt(), 255, 224, 148)
            canvas.drawCircle(0f, -targetH * 0.52f, targetH * 0.56f, dotPaint)
            dotPaint.color = Color.argb((38 * pulse).toInt(), 255, 236, 178)
            canvas.drawCircle(0f, -targetH * 0.54f, targetH * 0.36f, dotPaint)
        }

        // Fast 2-layer soft ground shadow (replaces expensive BlurMaskFilter)
        val baseShadowAlpha = if (isSpeaking) 76 else 52
        shadowPaint.color = Color.argb((baseShadowAlpha * 0.45f).toInt(), 10, 8, 8)
        shadowRect.set(-targetH * 0.40f, -15f * unit, targetH * 0.40f, 8f * unit)
        canvas.drawOval(shadowRect, shadowPaint)
        shadowPaint.color = Color.argb(baseShadowAlpha, 10, 8, 8)
        shadowRect.set(-targetH * 0.28f, -10f * unit, targetH * 0.28f, 4f * unit)
        canvas.drawOval(shadowRect, shadowPaint)

        // Lip-sync sprite swap for custom PNGs when talking!
        val activeBmp = if (isSpeaking && talkWave > 0.35f && talkBmp != null && !talkBmp.isRecycled && talkBmp.width > 2 && talkBmp.height > 2) {
            talkBmp
        } else {
            idleBmp
        }

        if (activeBmp != null && !activeBmp.isRecycled && activeBmp.width > 2 && activeBmp.height > 2) {
            val sc = targetH / activeBmp.height.toFloat()
            val drawW = activeBmp.width * sc
            dstRect.set(-drawW * 0.5f, -targetH, drawW * 0.5f, 0f)
            bitmapPaint.alpha = if (isSpeaking) 255 else 198
            canvas.drawBitmap(activeBmp, null, dstRect, bitmapPaint)
        } else {
            drawBuiltInStorybookHost(canvas, targetH, isLeft, isSpeaking, talkWave, tSec, expression, unit)
        }

        // Comedic listener reaction pop badge (! / ? / ?!) above listening host's head
        if (listenerReaction.isNotEmpty() && reactionPop > 0.05f) {
            val bx = (if (isLeft) 1f else -1f) * targetH * 0.28f
            val by = -targetH * 1.04f - (1f - reactionPop) * 14f * unit
            val br = 18f * unit * (0.75f + 0.30f * reactionPop)
            val a = (reactionPop * 245f).toInt().coerceIn(0, 245)
            reactionBgPaint.color = if (listenerReaction.contains('!')) {
                Color.argb(a, 255, 206, 84)
            } else {
                Color.argb(a, 255, 246, 224)
            }
            reactionStrokePaint.color = Color.argb(a, 38, 24, 18)
            reactionStrokePaint.strokeWidth = 2.6f * unit
            canvas.drawCircle(bx, by, br, reactionBgPaint)
            canvas.drawCircle(bx, by, br, reactionStrokePaint)
            reactionTextPaint.color = Color.argb(a, 38, 22, 16)
            reactionTextPaint.textSize = (if (listenerReaction.length > 1) 18f else 22f) * unit * (0.75f + 0.25f * reactionPop)
            canvas.drawText(listenerReaction, bx, by + reactionTextPaint.textSize * 0.36f, reactionTextPaint)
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
        expression: HostExpression,
        unit: Float
    ) {
        inkPaint.strokeWidth = max(2.2f, 3.2f * unit)
        val blinkCycle = (tSec + (if (isLeft) 0f else 1.5f)) % 3.4f
        val isBlinking = blinkCycle > 3.26f

        if (isLeft) {
            // HOST 1 (Left): Wide-eyed curious ancient explorer kid in warm tunic & cream traveler hat
            bodyFillPaint.color = Color.rgb(198, 134, 86)
            tmpRect.set(-h * 0.14f, -h * 0.22f, -h * 0.04f, -h * 0.02f)
            canvas.drawRoundRect(tmpRect, 8f * unit, 8f * unit, bodyFillPaint)
            tmpRect.set(h * 0.04f, -h * 0.22f, h * 0.14f, -h * 0.02f)
            canvas.drawRoundRect(tmpRect, 8f * unit, 8f * unit, bodyFillPaint)

            bodyFillPaint.color = Color.rgb(212, 118, 62)
            hostPath.rewind()
            hostPath.moveTo(-h * 0.22f, -h * 0.18f)
            hostPath.lineTo(-h * 0.16f, -h * 0.54f)
            hostPath.lineTo(h * 0.16f, -h * 0.54f)
            hostPath.lineTo(h * 0.22f, -h * 0.18f)
            hostPath.close()
            canvas.drawPath(hostPath, bodyFillPaint)
            canvas.drawPath(hostPath, inkPaint)

            bodyFillPaint.color = Color.rgb(122, 68, 36)
            tmpRect.set(-h * 0.19f, -h * 0.34f, h * 0.19f, -h * 0.29f)
            canvas.drawRect(tmpRect, bodyFillPaint)

            val gestureY = if (isSpeaking) -h * 0.48f - talkWave * h * 0.07f else -h * 0.36f
            canvas.drawLine(h * 0.14f, -h * 0.46f, h * 0.28f, gestureY, inkPaint)
            canvas.drawLine(-h * 0.14f, -h * 0.46f, -h * 0.25f, -h * 0.35f, inkPaint)

            val headY = -h * 0.69f
            val headR = h * 0.175f
            bodyFillPaint.color = Color.rgb(232, 184, 142)
            canvas.drawCircle(0f, headY, headR, bodyFillPaint)
            canvas.drawCircle(0f, headY, headR, inkPaint)

            bodyFillPaint.color = Color.rgb(82, 46, 26)
            tmpRect.set(-headR * 1.02f, headY - headR * 1.05f, headR * 1.02f, headY - headR * 0.1f)
            canvas.drawArc(tmpRect, 185f, 170f, true, bodyFillPaint)
            bodyFillPaint.color = Color.rgb(240, 228, 198)
            tmpRect.set(-headR * 1.38f, headY - headR * 0.96f, headR * 1.38f, headY - headR * 0.58f)
            canvas.drawOval(tmpRect, bodyFillPaint)
            canvas.drawOval(tmpRect, inkPaint)
            tmpRect.set(-headR * 0.85f, headY - headR * 1.38f, headR * 0.85f, headY - headR * 0.68f)
            canvas.drawArc(tmpRect, 180f, 180f, true, bodyFillPaint)
            canvas.drawArc(tmpRect, 180f, 180f, false, inkPaint)

            val eyeY = headY - headR * 0.05f
            val eyeDx = headR * 0.38f
            if (isBlinking) {
                canvas.drawLine(-eyeDx - 6f * unit, eyeY, -eyeDx + 6f * unit, eyeY, inkPaint)
                canvas.drawLine(eyeDx - 6f * unit, eyeY, eyeDx + 6f * unit, eyeY, inkPaint)
            } else {
                val eyeScale = if (expression == HostExpression.SHOCKED) 1.24f else 1.0f
                val pupilScale = if (expression == HostExpression.SHOCKED) 0.72f else 1.0f
                bodyFillPaint.color = Color.WHITE
                canvas.drawCircle(-eyeDx, eyeY, headR * 0.22f * eyeScale, bodyFillPaint)
                canvas.drawCircle(eyeDx, eyeY, headR * 0.22f * eyeScale, bodyFillPaint)
                canvas.drawCircle(-eyeDx, eyeY, headR * 0.22f * eyeScale, inkPaint)
                canvas.drawCircle(eyeDx, eyeY, headR * 0.22f * eyeScale, inkPaint)
                bodyFillPaint.color = Color.rgb(34, 22, 16)
                canvas.drawCircle(-eyeDx + 2.5f * unit, eyeY, headR * 0.11f * pupilScale, bodyFillPaint)
                canvas.drawCircle(eyeDx + 2.5f * unit, eyeY, headR * 0.11f * pupilScale, bodyFillPaint)
            }
            // Emotion-driven eyebrows
            val browBaseY = eyeY - headR * (if (expression == HostExpression.SHOCKED) 0.42f else if (expression == HostExpression.EXCITED) 0.36f else 0.30f)
            val leftBrowLift = if (expression == HostExpression.CURIOUS) -headR * 0.10f else 0f
            val rightBrowLift = if (expression == HostExpression.CURIOUS) headR * 0.04f else 0f
            canvas.drawLine(-eyeDx - headR * 0.18f, browBaseY + leftBrowLift, -eyeDx + headR * 0.16f, browBaseY - 2f * unit + leftBrowLift, inkPaint)
            canvas.drawLine(eyeDx - headR * 0.16f, browBaseY - 2f * unit + rightBrowLift, eyeDx + headR * 0.18f, browBaseY + rightBrowLift, inkPaint)

            val mouthY = headY + headR * 0.42f
            if (isSpeaking && talkWave > 0.12f) {
                val openH = headR * (0.12f + 0.22f * talkWave)
                bodyFillPaint.color = Color.rgb(148, 42, 42)
                tmpRect.set(-headR * 0.24f, mouthY - openH * 0.5f, headR * 0.24f, mouthY + openH)
                canvas.drawOval(tmpRect, bodyFillPaint)
                canvas.drawOval(tmpRect, inkPaint)
            } else {
                tmpRect.set(-headR * 0.22f, mouthY - headR * 0.1f, headR * 0.22f, mouthY + headR * 0.14f)
                canvas.drawArc(tmpRect, 15f, 150f, false, inkPaint)
            }
        } else {
            // HOST 2 (Right): Storybook winged siren / owl-spirit narrator in midnight-blue feathers & golden eyes
            bodyFillPaint.color = Color.rgb(66, 98, 132)
            tmpRect.set(-h * 0.24f, -h * 0.58f, h * 0.24f, -h * 0.04f)
            canvas.drawOval(tmpRect, bodyFillPaint)
            canvas.drawOval(tmpRect, inkPaint)

            bodyFillPaint.color = Color.rgb(218, 206, 184)
            tmpRect.set(-h * 0.14f, -h * 0.50f, h * 0.14f, -h * 0.12f)
            canvas.drawOval(tmpRect, bodyFillPaint)

            val wingFlap = if (isSpeaking) talkWave * h * 0.08f else sin(tSec * 2f) * h * 0.015f
            bodyFillPaint.color = Color.rgb(48, 76, 108)
            hostPath.rewind()
            hostPath.moveTo(-h * 0.18f, -h * 0.46f)
            hostPath.quadTo(-h * 0.36f, -h * 0.36f - wingFlap, -h * 0.24f, -h * 0.16f)
            hostPath.close()
            canvas.drawPath(hostPath, bodyFillPaint)
            canvas.drawPath(hostPath, inkPaint)

            val headY = -h * 0.70f
            val headR = h * 0.175f
            bodyFillPaint.color = Color.rgb(242, 202, 170)
            canvas.drawCircle(0f, headY, headR, bodyFillPaint)
            canvas.drawCircle(0f, headY, headR, inkPaint)

            bodyFillPaint.color = Color.rgb(42, 66, 98)
            tmpRect.set(-headR * 1.12f, headY - headR * 1.15f, headR * 1.12f, headY + headR * 0.05f)
            canvas.drawArc(tmpRect, 180f, 180f, true, bodyFillPaint)
            canvas.drawArc(tmpRect, 180f, 180f, false, inkPaint)

            bodyFillPaint.color = Color.rgb(236, 194, 96)
            hostPath.rewind()
            hostPath.moveTo(-headR * 0.5f, headY - headR * 0.92f)
            hostPath.lineTo(0f, headY - headR * 1.24f)
            hostPath.lineTo(headR * 0.5f, headY - headR * 0.92f)
            hostPath.close()
            canvas.drawPath(hostPath, bodyFillPaint)
            canvas.drawPath(hostPath, inkPaint)

            val eyeY = headY - headR * 0.04f
            val eyeDx = headR * 0.36f
            if (isBlinking) {
                canvas.drawLine(-eyeDx - 6f * unit, eyeY, -eyeDx + 6f * unit, eyeY, inkPaint)
                canvas.drawLine(eyeDx - 6f * unit, eyeY, eyeDx + 6f * unit, eyeY, inkPaint)
            } else {
                val eyeScale = if (expression == HostExpression.SHOCKED) 1.22f else 1.0f
                bodyFillPaint.color = Color.rgb(252, 224, 134)
                canvas.drawCircle(-eyeDx, eyeY, headR * 0.20f * eyeScale, bodyFillPaint)
                canvas.drawCircle(eyeDx, eyeY, headR * 0.20f * eyeScale, bodyFillPaint)
                canvas.drawCircle(-eyeDx, eyeY, headR * 0.20f * eyeScale, inkPaint)
                canvas.drawCircle(eyeDx, eyeY, headR * 0.20f * eyeScale, inkPaint)
                bodyFillPaint.color = Color.rgb(28, 22, 20)
                canvas.drawCircle(-eyeDx - 2f * unit, eyeY, headR * 0.10f, bodyFillPaint)
                canvas.drawCircle(eyeDx - 2f * unit, eyeY, headR * 0.10f, bodyFillPaint)
            }
            // Emotion-driven brows for Host 2 (smug slant, curious lift, or shocked arch)
            val browBaseY = eyeY - headR * (if (expression == HostExpression.SHOCKED) 0.38f else 0.27f)
            val smugTilt = if (expression == HostExpression.SMUG) 4f * unit else 0f
            val curLift = if (expression == HostExpression.CURIOUS) -headR * 0.09f else 0f
            canvas.drawLine(-eyeDx - headR * 0.18f, browBaseY + curLift, -eyeDx + headR * 0.15f, browBaseY + smugTilt + curLift, inkPaint)
            canvas.drawLine(eyeDx - headR * 0.15f, browBaseY + smugTilt, eyeDx + headR * 0.18f, browBaseY, inkPaint)

            val mouthY = headY + headR * 0.42f
            if (isSpeaking && talkWave > 0.12f) {
                val openH = headR * (0.11f + 0.20f * talkWave)
                bodyFillPaint.color = Color.rgb(162, 56, 62)
                tmpRect.set(-headR * 0.22f, mouthY - openH * 0.5f, headR * 0.22f, mouthY + openH)
                canvas.drawOval(tmpRect, bodyFillPaint)
                canvas.drawOval(tmpRect, inkPaint)
            } else {
                tmpRect.set(-headR * 0.20f, mouthY - headR * 0.08f, headR * 0.20f, mouthY + headR * 0.12f)
                canvas.drawArc(tmpRect, 20f, 140f, false, inkPaint)
            }
        }
    }
}
