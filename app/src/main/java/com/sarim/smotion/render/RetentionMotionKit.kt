package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.audio.BeatGrid
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Retention motion pack (all procedural, no extra bitmaps = safe on 6 GB RAM):
 * pacing punch-ins, hook slam, exit moves, beat pulse, draw-on arrow/circle, stat counter card, key-word test.
 */
object RetentionMotionKit {

    private const val PUNCH_EVERY_MS = 2_500L
    private const val EXIT_MS = 300L

    // ---------------------------------------------------------------- camera

    /** Pacing guard: a scene longer than 3 s gets a small punch-in every ~2.5 s (snapped to the beat). */
    fun pacingPunchScale(sceneStartMs: Long, elapsedMs: Long, sceneDurMs: Long, grid: BeatGrid.Grid?): Float {
        if (sceneDurMs <= 3_000L) return 1f
        var scale = 1f
        var k = 1
        while (k <= 3) {
            val raw = sceneStartMs + PUNCH_EVERY_MS * k
            val mark = (grid?.nearestBeat(raw) ?: raw) - sceneStartMs
            if (mark >= sceneDurMs - EXIT_MS - 200L) break
            val t = ((elapsedMs - mark) / 220f).coerceIn(0f, 1f)
            scale += 0.045f * easeOutBack(t)
            k++
        }
        return scale
    }

    /** Hook boost: the first scene slams in from 118 % to 100 %. */
    fun hookSlamScale(sceneIndex: Int, elapsedMs: Long): Float {
        if (sceneIndex != 0) return 1f
        val t = (elapsedMs / 650f).coerceIn(0f, 1f)
        return 1f + 0.18f * (1f - t) * (1f - t) * (1f - t)
    }

    /** 0..1 flash right after each music beat (decays in ~120 ms). */
    fun beatPulse(timeMs: Long, grid: BeatGrid.Grid?): Float {
        if (grid == null) return 0f
        val since = timeMs - grid.prevBeat(timeMs)
        return exp(-since / 90f).coerceIn(0f, 1f)
    }

    /** Delay (relative to scene start) moved later onto the next beat, so pops land on the music. */
    fun onBeat(sceneStartMs: Long, delayMs: Long, grid: BeatGrid.Grid?): Long {
        if (grid == null) return delayMs
        return grid.nextBeat(sceneStartMs + delayMs) - sceneStartMs
    }

    // ---------------------------------------------------------------- exit move

    data class ExitPose(val dx: Float, val dy: Float, val rotDeg: Float, val scale: Float)

    /**
     * Last 300 ms of a scene: subjects fly left, fly right or tear upward (alternates per scene).
     * Null when no exit is running (or it is the last scene).
     */
    fun exitPose(elapsedMs: Long, sceneDurMs: Long, sceneIndex: Int, totalScenes: Int, width: Int, height: Int): ExitPose? {
        if (sceneIndex >= totalScenes - 1 || sceneDurMs < 1_200L) return null
        val t = ((elapsedMs - (sceneDurMs - EXIT_MS)) / EXIT_MS.toFloat()).coerceIn(0f, 1f)
        if (t <= 0f) return null
        val e = t * t * t // ease-in: slow start, whoosh out
        return when (sceneIndex % 3) {
            0 -> ExitPose(-width * 1.1f * e, -height * 0.05f * e, -18f * e, 1f - 0.25f * e)
            1 -> ExitPose(width * 1.1f * e, -height * 0.05f * e, 18f * e, 1f - 0.25f * e)
            else -> ExitPose(width * 0.08f * e, -height * 0.9f * e, 24f * e, 1f + 0.08f * e) // torn away upward
        }
    }

    // ---------------------------------------------------------------- arrow + circle draw-on

    private val pointerRegex = Regex("\\b(look|see|meet|notice|watch|here|spot|behold)\\b|\\bthis (is|was|one|guy|man|woman|thing|place|animal|bird)\\b")

    fun wantsPointer(line: String): Boolean = pointerRegex.containsMatchIn(line.lowercase())

    /** Hand-drawn red-pen ellipse around [target] that draws on, then an arrow that draws on toward it. */
    fun drawPointerMarks(canvas: Canvas, target: RectF, stage: RectF, elapsedMs: Long, startMs: Long, unit: Float, seed: Int) {
        val t = (elapsedMs - startMs).toFloat()
        if (t <= 0f) return
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 36, 36); style = Paint.Style.STROKE
            strokeWidth = 7f * unit; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val circleT = (t / 520f).coerceIn(0f, 1f)
        val rx = target.width() * 0.56f
        val ry = target.height() * 0.56f
        val cx = target.centerX()
        val cy = target.centerY()
        val wobble = Path()
        val steps = 40
        for (i in 0..steps) {
            // 1.12 turns so the pen overshoots its start like a real marker loop.
            val a = (i / steps.toFloat()) * 2.0 * Math.PI * 1.12 - 1.9
            val r = 1f + 0.05f * sin(i * 0.9 + seed).toFloat()
            val x = cx + cos(a).toFloat() * rx * r
            val y = cy + sin(a).toFloat() * ry * r
            if (i == 0) wobble.moveTo(x, y) else wobble.lineTo(x, y)
        }
        drawTrimmed(canvas, wobble, circleT, pen)

        val arrowT = ((t - 420f) / 380f).coerceIn(0f, 1f)
        if (arrowT <= 0f) return
        val fromLeft = seed % 2 == 0
        val sx = if (fromLeft) max(stage.left + 30f * unit, cx - rx - 150f * unit) else min(stage.right - 30f * unit, cx + rx + 150f * unit)
        val sy = max(stage.top + 30f * unit, cy - ry - 110f * unit)
        val ex = if (fromLeft) cx - rx * 0.82f else cx + rx * 0.82f
        val ey = cy - ry * 0.62f
        val shaft = Path().apply {
            moveTo(sx, sy)
            quadTo((sx + ex) / 2f + (if (fromLeft) -20f else 20f) * unit, sy - 30f * unit, ex, ey)
        }
        drawTrimmed(canvas, shaft, arrowT, pen)
        if (arrowT >= 1f) {
            val ang = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val head = 24f * unit
            canvas.drawLine(ex, ey, ex - (cos(ang - 0.5) * head).toFloat(), ey - (sin(ang - 0.5) * head).toFloat(), pen)
            canvas.drawLine(ex, ey, ex - (cos(ang + 0.5) * head).toFloat(), ey - (sin(ang + 0.5) * head).toFloat(), pen)
        }
    }

    private fun drawTrimmed(canvas: Canvas, path: Path, fraction: Float, paint: Paint) {
        if (fraction <= 0f) return
        val pm = PathMeasure(path, false)
        val out = Path()
        pm.getSegment(0f, pm.length * fraction, out, true)
        canvas.drawPath(out, paint)
    }

    // ---------------------------------------------------------------- stat counter card

    data class Stat(val value: Double, val decimals: Int, val prefix: String, val unitWord: String)

    private val statRegex = Regex(
        "(?<![\\w.])(\\$|₹|€|£)?\\s?(\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?)\\s?(%|percent|million|billion|trillion|thousand|lakh|crore|years?|km|kilometers?|miles?|kg|tons?|degrees?|°c|°f|people|species|times)?(?![A-Za-z\\d])",
        RegexOption.IGNORE_CASE
    )

    /** First meaningful number in the line (skips bare years and tiny bare numbers). */
    fun statFor(line: String): Stat? {
        for (m in statRegex.findAll(line)) {
            val prefix = m.groupValues[1]
            val numRaw = m.groupValues[2]
            val word = m.groupValues[3].lowercase()
            val v = numRaw.replace(",", "").toDoubleOrNull() ?: continue
            val bareYear = word.isEmpty() && prefix.isEmpty() && !numRaw.contains(",") && v in 1000.0..2100.0
            if (bareYear) continue
            if (word.isEmpty() && prefix.isEmpty() && v < 100) continue
            val decimals = numRaw.substringAfter('.', "").length
            return Stat(v, decimals, prefix, if (word == "percent") "%" else word)
        }
        return null
    }

    /** Paper card that pops in and counts the number up (ease-out), like a newsprint stat clipping. */
    fun drawStatCard(
        canvas: Canvas, stage: RectF, stat: Stat, elapsedMs: Long, startMs: Long, unit: Float,
        accentHex: Int, tf: Typeface?, onLeft: Boolean
    ) {
        val t = (elapsedMs - startMs).toFloat()
        if (t <= 0f) return
        val pop = easeOutBack((t / 380f).coerceIn(0f, 1f))
        val countT = (t / 1_100f).coerceIn(0f, 1f)
        val eased = 1f - (1f - countT) * (1f - countT) * (1f - countT)
        val shown = stat.value * eased
        val numText = stat.prefix + if (stat.decimals > 0) {
            String.format("%,.${stat.decimals}f", shown)
        } else {
            String.format("%,d", shown.toLong())
        } + if (stat.unitWord == "%") "%" else ""
        val sub = if (stat.unitWord.isNotEmpty() && stat.unitWord != "%") stat.unitWord.uppercase() else ""

        val w = min(stage.width() * 0.42f, 360f * unit)
        val h = if (sub.isEmpty()) 110f * unit else 150f * unit
        val left = if (onLeft) stage.left + 18f * unit else stage.right - w - 18f * unit
        val top = stage.top + 18f * unit
        val card = RectF(left, top, left + w, top + h)

        canvas.save()
        canvas.translate(card.centerX(), card.centerY())
        canvas.rotate(if (onLeft) -3f else 3f)
        canvas.scale(pop, pop)
        canvas.translate(-card.centerX(), -card.centerY())
        canvas.drawRect(RectF(card.left + 6f * unit, card.top + 8f * unit, card.right + 6f * unit, card.bottom + 8f * unit), Paint().apply { color = 0x44000000 })
        canvas.drawRect(card, Paint().apply { color = 0xFFFBF6EA.toInt() })
        canvas.drawRect(RectF(card.left, card.top, card.right, card.top + 10f * unit), Paint().apply { color = accentHex })
        // Masking tape on top.
        canvas.save()
        canvas.rotate(-6f, card.centerX(), card.top)
        canvas.drawRect(RectF(card.centerX() - 46f * unit, card.top - 14f * unit, card.centerX() + 46f * unit, card.top + 12f * unit), Paint().apply { color = 0xB8EADBA8.toInt() })
        canvas.restore()
        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 20, 20); textAlign = Paint.Align.CENTER
            typeface = tf ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        FrameLayoutEngine.fitTextSize(numP, numText, w - 28f * unit, 64f * unit, 22f * unit)
        canvas.drawText(numText, card.centerX(), card.top + 26f * unit + numP.textSize, numP)
        if (sub.isNotEmpty()) {
            val subP = Paint(numP).apply { color = accentHex; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
            FrameLayoutEngine.fitTextSize(subP, sub, w - 28f * unit, 28f * unit, 14f * unit)
            canvas.drawText(sub, card.centerX(), card.bottom - 20f * unit, subP)
        }
        canvas.restore()
    }

    // ---------------------------------------------------------------- captions

    /** Key word = has a digit, or is a Capitalized name that is not the first word of the scene. */
    fun isKeyWord(word: String, indexInScene: Int): Boolean {
        val w = word.trim { !it.isLetterOrDigit() }
        if (w.isEmpty()) return false
        if (w.any { it.isDigit() }) return true
        return indexInScene > 0 && w.length > 2 && w[0].isUpperCase() && w.drop(1).any { it.isLowerCase() }
    }

    private fun easeOutBack(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val x = t - 1f
        return 1f + c3 * x * x * x + c1 * x * x
    }
}
