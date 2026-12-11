package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.35 Mega Torn-Paper Stop-Motion Animation Engine.
 * Inspired by Envato Elements, Vecteezy, and Storyblocks torn-paper templates:
 * - 13 Full-Screen Torn-Paper Transitions:
 *   1. PAPER_WIPE (Archival Edge Rip Wipe)
 *   2. TORN_PAPER_CENTER_RIP (Horizontal Center Split Tear)
 *   3. TORN_PAPER_STRIPS (6-Ribbon Horizontal Collage Tear)
 *   4. TORN_PAPER_CRUMPLE (Polygonal Crumpled Paper Unfold)
 *   5. TORN_PAPER_DIAGONAL_TEAR (Diagonal Corner Paper Curl Peel)
 *   6. TORN_PAPER_VERTICAL_RIP (Top/Bottom Curtain Rip)
 *   7. TORN_PAPER_COLLAGE_BURST (10-Scrap Stop-Motion Collage Burst)
 *   8. TORN_PAPER_QUAD_SHUTTER (4-Corner Quadrant Paper Rip)
 *   9. TORN_PAPER_PAGE_PEEL (Spiral Notebook Page Curl)
 *   10. TORN_PAPER_ZIGZAG_SHRED (8-Strip Vertical Paper Shredder)
 *   11. TORN_PAPER_BURNT_PARCHMENT (Scorched Paper Ember Burn Tear)
 *   12. TORN_PAPER_TAPE_UNPEEL (5-Strip Masking Tape Rip-Off)
 *   13. TORN_PAPER_PINHOLE_TEAR (Pinhole Poke-Through Star Tear)
 * - 5 Torn-Paper Hero Subject Motion Accents (Unfold, Slap & Tape, Accordion Fold, Card Flip, Cutout Boil)
 * - 2 Torn-Paper Animated Overlays (Torn Paper Title Strip Lower-Third & Torn Sticky Note Callout)
 * 100% offline, deterministic per scene, zero bitmap allocations per frame.
 */
object TornPaperMotionRenderer {

    const val TORN_TRANSITION_DURATION_MS = 520L

    // Lazily cached Paints for per-frame stop-motion grain & dust pass (zero GC on Android, JVM unit-test safe)
    private val grainDarkPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 28, 22, 16) } }
    private val grainLightPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(20, 255, 250, 238) } }
    private val ambientDustPaint by lazy { Paint(Paint.ANTI_ALIAS_FLAG) }

    fun isTornTransition(transition: SceneTransitionType): Boolean = when (transition) {
        SceneTransitionType.PAPER_WIPE,
        SceneTransitionType.TORN_PAPER_CENTER_RIP,
        SceneTransitionType.TORN_PAPER_STRIPS,
        SceneTransitionType.TORN_PAPER_CRUMPLE,
        SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR,
        SceneTransitionType.TORN_PAPER_VERTICAL_RIP,
        SceneTransitionType.TORN_PAPER_COLLAGE_BURST,
        SceneTransitionType.TORN_PAPER_QUAD_SHUTTER,
        SceneTransitionType.TORN_PAPER_PAGE_PEEL,
        SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED,
        SceneTransitionType.TORN_PAPER_BURNT_PARCHMENT,
        SceneTransitionType.TORN_PAPER_TAPE_UNPEEL,
        SceneTransitionType.TORN_PAPER_PINHOLE_TEAR -> true
        else -> false
    }

    fun isTornOverlay(overlay: VoxGraphicOverlay): Boolean = when (overlay) {
        VoxGraphicOverlay.TORN_PAPER_LOWER_THIRD,
        VoxGraphicOverlay.TORN_PAPER_NOTE_STAMP -> true
        else -> false
    }

    /**
     * Quantizes linear progress [0..1] into crisp stop-motion paper steps (~13 fps feel)
     * with a subtle smooth blend so motion feels tactile and snappy.
     */
    fun stopMotionEase(rawProgress: Float, steps: Int = 7): Float {
        val p = rawProgress.coerceIn(0f, 1f)
        val eased = 1f - (1f - p) * (1f - p) * (1f - p)
        val stepped = floor(eased * steps) / steps.toFloat()
        return (stepped * 0.80f + eased * 0.20f).coerceIn(0f, 1f)
    }

    /**
     * Deterministic multi-octave jagged paper tear offset in pixels.
     */
    fun jaggedOffset(index: Int, seed: Int, amplitude: Float): Float {
        val t = index.toFloat()
        val s = seed * 1.73f
        val low = sin(t * 0.62f + s) * 0.50f
        val mid = cos(t * 1.85f + s * 2.1f) * 0.32f
        val high = sin(t * 4.35f + s * 3.7f) * 0.18f
        return (low + mid + high) * amplitude
    }

    /**
     * Dispatches any of the 13 torn-paper transitions cleanly during the first 520ms of a scene beat.
     */
    fun drawTornTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        transition: SceneTransitionType,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        sceneSeed: Int = 1
    ) {
        if (elapsedMs < 0L || elapsedMs > TORN_TRANSITION_DURATION_MS) return
        val rawT = (elapsedMs.toFloat() / TORN_TRANSITION_DURATION_MS.toFloat()).coerceIn(0f, 1f)
        val t = stopMotionEase(rawT, steps = 7)
        val fadeAlpha = ((1f - ((rawT - 0.78f) / 0.22f).coerceIn(0f, 1f)) * 255f).toInt().coerceIn(0, 255)
        if (fadeAlpha <= 4) return

        when (transition) {
            SceneTransitionType.PAPER_WIPE -> drawPaperWipeRip(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_CENTER_RIP -> drawCenterSplitRip(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_STRIPS -> drawMultiStripTear(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_CRUMPLE -> drawCrumpledPaperUnfold(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR -> drawDiagonalPaperPeel(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_VERTICAL_RIP -> drawVerticalCurtainRip(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_COLLAGE_BURST -> drawCollageBurst(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_QUAD_SHUTTER -> drawQuadShutterRip(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_PAGE_PEEL -> drawNotebookPagePeel(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED -> drawVerticalShredRibbons(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_BURNT_PARCHMENT -> drawBurntParchmentTear(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_TAPE_UNPEEL -> drawMaskingTapeUnpeel(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            SceneTransitionType.TORN_PAPER_PINHOLE_TEAR -> drawPinholePokeTear(canvas, width, height, t, fadeAlpha, accentHex, unit, sceneSeed)
            else -> Unit
        }
    }

    // -------------------------------------------------------------------------
    // 1. PAPER_WIPE: Archival Edge Rip Wipe
    // -------------------------------------------------------------------------
    private fun drawPaperWipeRip(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val leftToRight = (seed % 2 == 0)
        val edgeX = if (leftToRight) w * t else w * (1f - t)
        val steps = 30
        val stepH = h / steps
        val seamPoints = FloatArray(steps + 1) { i -> edgeX + jaggedOffset(i, seed + 13, 16f * unit) }

        val sheetPath = Path().apply {
            if (leftToRight) {
                moveTo(seamPoints[0], -20f * unit)
                for (i in 1..steps) lineTo(seamPoints[i], i * stepH)
                lineTo(w + 40f * unit, h + 20f * unit)
                lineTo(w + 40f * unit, -20f * unit)
            } else {
                moveTo(-40f * unit, -20f * unit)
                lineTo(seamPoints[0], -20f * unit)
                for (i in 1..steps) lineTo(seamPoints[i], i * stepH)
                lineTo(-40f * unit, h + 20f * unit)
            }
            close()
        }

        val fiberShift = if (leftToRight) -10f * unit else 10f * unit
        val fiberPath = Path().apply {
            moveTo(seamPoints[0] + fiberShift, -20f * unit)
            for (i in 1..steps) lineTo(seamPoints[i] + fiberShift + jaggedOffset(i, seed + 71, 6f * unit), i * stepH)
            for (i in steps downTo 0) lineTo(seamPoints[i] - fiberShift * 0.45f, i * stepH)
            close()
        }

        val seamPath = Path().apply {
            moveTo(seamPoints[0], 0f)
            for (i in 1..steps) lineTo(seamPoints[i], i * stepH)
        }

        canvas.save()
        canvas.translate(if (leftToRight) -8f * unit else 8f * unit, 4f * unit)
        canvas.drawPath(seamPath, strokeShadowPaint(fadeAlpha, 22f * unit))
        canvas.restore()

        canvas.drawPath(fiberPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 253, 250, 243) })
        canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 232, 221, 198) })

        canvas.save()
        canvas.clipPath(sheetPath)
        drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed)
        canvas.save()
        canvas.translate(if (leftToRight) 10f * unit else -10f * unit, 0f)
        canvas.drawPath(seamPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.35f).toInt(), Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
        })
        canvas.restore()
        canvas.restore()

        drawFlyingPaperScraps(canvas, edgeX, h, t, fadeAlpha, unit, seed, count = 8)
    }

    // -------------------------------------------------------------------------
    // 2. TORN_PAPER_CENTER_RIP: Horizontal Center Split Tear
    // -------------------------------------------------------------------------
    private fun drawCenterSplitRip(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val midX = w * 0.5f
        val steps = 32
        val stepH = h / steps
        val seam = FloatArray(steps + 1) { i -> midX + jaggedOffset(i, seed + 29, 18f * unit) }
        val splitDx = w * 0.58f * t
        val rotDeg = 9.5f * t

        val fiberPaint = whiteFiberStrokePaint(fadeAlpha, 11f * unit)
        val shadowPaint = strokeShadowPaint(fadeAlpha, 20f * unit)

        val seamPath = Path().apply {
            moveTo(seam[0], -24f * unit)
            for (i in 1..steps) lineTo(seam[i], i * stepH)
            lineTo(seam[steps], h + 24f * unit)
        }
        val leftPath = Path().apply {
            moveTo(-60f * unit, -30f * unit); lineTo(seam[0], -30f * unit)
            for (i in 1..steps) lineTo(seam[i], i * stepH)
            lineTo(-60f * unit, h + 30f * unit); close()
        }
        val rightPath = Path().apply {
            moveTo(seam[0], -30f * unit); lineTo(w + 60f * unit, -30f * unit)
            lineTo(w + 60f * unit, h + 30f * unit); lineTo(seam[steps], h + 30f * unit)
            for (i in steps - 1 downTo 0) lineTo(seam[i], i * stepH)
            close()
        }

        canvas.save()
        canvas.translate(-splitDx, 0f); canvas.rotate(-rotDeg, 0f, h * 0.55f)
        canvas.save(); canvas.translate(8f * unit, 6f * unit); canvas.drawPath(seamPath, shadowPaint); canvas.restore()
        canvas.drawPath(seamPath, fiberPaint)
        canvas.drawPath(leftPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 236, 226, 205) })
        canvas.save(); canvas.clipPath(leftPath); drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 1); canvas.restore()
        canvas.restore()

        canvas.save()
        canvas.translate(splitDx, 0f); canvas.rotate(rotDeg, w, h * 0.45f)
        canvas.save(); canvas.translate(-8f * unit, 6f * unit); canvas.drawPath(seamPath, shadowPaint); canvas.restore()
        canvas.drawPath(seamPath, fiberPaint)
        canvas.drawPath(rightPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 214, 198, 170) })
        canvas.save(); canvas.clipPath(rightPath); drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 2); canvas.restore()
        canvas.restore()

        if (t < 0.35f) {
            val flashAlpha = ((1f - t / 0.35f) * 90f).toInt().coerceIn(0, 90)
            canvas.drawPath(seamPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(flashAlpha, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                style = Paint.Style.STROKE; strokeWidth = 6f * unit
            })
        }
        drawFlyingPaperScraps(canvas, midX, h, t, fadeAlpha, unit, seed + 5, count = 10)
    }

    // -------------------------------------------------------------------------
    // 3. TORN_PAPER_STRIPS: 6-Ribbon Horizontal Collage Tear
    // -------------------------------------------------------------------------
    private fun drawMultiStripTear(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val stripCount = 6; val stripH = h / stripCount
        val hSteps = 22; val stepW = w / hSteps; val amp = 11f * unit
        val palette = intArrayOf(
            Color.rgb(242, 234, 216), Color.rgb(212, 194, 164), Color.rgb(228, 224, 214),
            Color.rgb(46, 44, 42), Color.rgb(235, 223, 198), Color.rgb(198, 178, 148)
        )
        val fiberPaint = whiteFiberStrokePaint(fadeAlpha, 9f * unit)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.42f).toInt(), 0, 0, 0) }

        for (row in 0 until stripCount) {
            val stagger = row * 0.085f
            val localT = ((t - stagger) / (1f - stagger * 0.65f)).coerceIn(0f, 1f)
            if (localT >= 0.99f) continue
            val dir = if ((row + seed) % 2 == 0) 1f else -1f
            val topY = row * stripH - 10f * unit
            val botY = (row + 1) * stripH + 10f * unit
            val stripPath = Path().apply {
                moveTo(-30f * unit, topY + jaggedOffset(0, seed + row * 17, amp))
                for (i in 1..hSteps) lineTo(i * stepW, topY + jaggedOffset(i, seed + row * 17, amp))
                lineTo(w + 30f * unit, botY + jaggedOffset(hSteps, seed + row * 31 + 7, amp))
                for (i in hSteps - 1 downTo 0) lineTo(i * stepW, botY + jaggedOffset(i, seed + row * 31 + 7, amp))
                close()
            }
            val c = palette[(row + seed) % palette.size]
            canvas.save()
            canvas.translate(dir * w * 1.12f * localT, 0f)
            canvas.rotate(dir * 4.2f * localT, w * 0.5f, (topY + botY) * 0.5f)
            canvas.save(); canvas.translate(0f, 7f * unit); canvas.drawPath(stripPath, shadowPaint); canvas.restore()
            canvas.drawPath(stripPath, fiberPaint)
            canvas.drawPath(stripPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, Color.red(c), Color.green(c), Color.blue(c)) })
            if (row == 2) {
                canvas.drawRect(0f, topY + 14f * unit, w, topY + 22f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((fadeAlpha * 0.55f).toInt(), Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                })
            }
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // 4. TORN_PAPER_CRUMPLE: Polygonal Crumpled Paper Unfold
    // -------------------------------------------------------------------------
    private fun drawCrumpledPaperUnfold(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w * 0.5f; val cy = h * 0.5f
        val holeRadius = max(w, h) * 0.88f * t
        val outerRadius = max(w, h) * 0.95f
        val facets = 10
        val innerPtsX = FloatArray(facets); val innerPtsY = FloatArray(facets)
        val outerPtsX = FloatArray(facets); val outerPtsY = FloatArray(facets)
        for (i in 0 until facets) {
            val angle = (i.toFloat() / facets) * (2f * PI.toFloat()) + (seed % 5) * 0.21f
            val rIn = (holeRadius * (1f + jaggedOffset(i, seed + 41, 0.22f))).coerceAtLeast(0f)
            innerPtsX[i] = cx + cos(angle) * rIn; innerPtsY[i] = cy + sin(angle) * rIn
            outerPtsX[i] = cx + cos(angle) * outerRadius; outerPtsY[i] = cy + sin(angle) * outerRadius
        }
        val innerRingPath = Path().apply {
            moveTo(innerPtsX[0], innerPtsY[0])
            for (i in 1 until facets) lineTo(innerPtsX[i], innerPtsY[i])
            close()
        }
        canvas.drawPath(innerRingPath, strokeShadowPaint(fadeAlpha, 18f * unit))
        canvas.drawPath(innerRingPath, whiteFiberStrokePaint(fadeAlpha, 10f * unit))
        val creaseLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.65f).toInt(), 255, 252, 245)
            style = Paint.Style.STROKE; strokeWidth = 3.2f * unit
        }
        for (i in 0 until facets) {
            val nxt = (i + 1) % facets
            val shade = when ((i + seed) % 4) {
                0 -> Color.rgb(238, 228, 208); 1 -> Color.rgb(218, 204, 178)
                2 -> Color.rgb(245, 238, 222); else -> Color.rgb(202, 186, 158)
            }
            val facetPath = Path().apply {
                moveTo(innerPtsX[i], innerPtsY[i]); lineTo(outerPtsX[i], outerPtsY[i])
                lineTo(outerPtsX[nxt], outerPtsY[nxt]); lineTo(innerPtsX[nxt], innerPtsY[nxt]); close()
            }
            canvas.drawPath(facetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(fadeAlpha, Color.red(shade), Color.green(shade), Color.blue(shade))
            })
            canvas.drawLine(innerPtsX[i], innerPtsY[i], outerPtsX[i], outerPtsY[i], creaseLinePaint)
        }
        if (t < 0.45f) {
            val a = ((1f - t / 0.45f) * 80f).toInt().coerceIn(0, 80)
            canvas.drawPath(innerRingPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(a, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                style = Paint.Style.STROKE; strokeWidth = 4f * unit
            })
        }
    }

    // -------------------------------------------------------------------------
    // 5. TORN_PAPER_DIAGONAL_TEAR: Diagonal Corner Paper Curl Peel
    // -------------------------------------------------------------------------
    private fun drawDiagonalPaperPeel(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val sweep = t * 1.35f
        val xTop = w * (sweep * 1.15f); val yLeft = h * (sweep * 1.15f)
        val steps = 26; val seamX = FloatArray(steps + 1); val seamY = FloatArray(steps + 1)
        for (i in 0..steps) {
            val f = i.toFloat() / steps
            val jag = jaggedOffset(i, seed + 53, 14f * unit)
            seamX[i] = xTop * (1f - f) + jag * 0.707f
            seamY[i] = yLeft * f + jag * 0.707f
        }
        val sheetPath = Path().apply {
            moveTo(seamX[0], seamY[0])
            for (i in 1..steps) lineTo(seamX[i], seamY[i])
            lineTo(-40f * unit, h + 40f * unit); lineTo(w + 40f * unit, h + 40f * unit); lineTo(w + 40f * unit, -40f * unit)
            close()
        }
        val seamPath = Path().apply {
            moveTo(seamX[0], seamY[0]); for (i in 1..steps) lineTo(seamX[i], seamY[i])
        }
        canvas.save(); canvas.translate(-10f * unit, -10f * unit)
        canvas.drawPath(seamPath, strokeShadowPaint(fadeAlpha, 24f * unit)); canvas.restore()
        canvas.drawPath(seamPath, whiteFiberStrokePaint(fadeAlpha, 12f * unit))
        canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 232, 222, 200) })
        canvas.save(); canvas.clipPath(sheetPath); drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 9); canvas.restore()

        val curlDepth = (44f + 26f * sin(t * PI).toFloat()) * unit
        val curlPath = Path().apply {
            moveTo(seamX[0], seamY[0])
            for (i in 1..steps) lineTo(seamX[i], seamY[i])
            for (i in steps downTo 0) lineTo(seamX[i] + curlDepth * 0.72f, seamY[i] + curlDepth * 0.72f)
            close()
        }
        canvas.drawPath(curlPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                seamX[steps / 2], seamY[steps / 2],
                seamX[steps / 2] + curlDepth, seamY[steps / 2] + curlDepth,
                intArrayOf(Color.argb(fadeAlpha, 252, 248, 238), Color.argb(fadeAlpha, 210, 196, 170), Color.argb((fadeAlpha * 0.85f).toInt(), 168, 152, 126)),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
            )
        })
    }

    // -------------------------------------------------------------------------
    // 6. TORN_PAPER_VERTICAL_RIP: Horizontal Seam, Top & Bottom Curtain Tear
    // -------------------------------------------------------------------------
    private fun drawVerticalCurtainRip(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val midY = h * 0.5f
        val steps = 28; val stepW = w / steps
        val seam = FloatArray(steps + 1) { i -> midY + jaggedOffset(i, seed + 61, 17f * unit) }
        val splitDy = h * 0.58f * t
        val tiltDeg = 7.5f * t

        val seamPath = Path().apply {
            moveTo(-30f * unit, seam[0])
            for (i in 1..steps) lineTo(i * stepW, seam[i])
            lineTo(w + 30f * unit, seam[steps])
        }
        val topPath = Path().apply {
            moveTo(-40f * unit, -60f * unit); lineTo(w + 40f * unit, -60f * unit)
            lineTo(w + 40f * unit, seam[steps])
            for (i in steps downTo 0) lineTo(i * stepW, seam[i])
            close()
        }
        val botPath = Path().apply {
            moveTo(-40f * unit, seam[0])
            for (i in 1..steps) lineTo(i * stepW, seam[i])
            lineTo(w + 40f * unit, h + 60f * unit); lineTo(-40f * unit, h + 60f * unit)
            close()
        }
        val fiberP = whiteFiberStrokePaint(fadeAlpha, 11f * unit)
        val shadowP = strokeShadowPaint(fadeAlpha, 20f * unit)

        // Top half tears upward
        canvas.save()
        canvas.translate(0f, -splitDy); canvas.rotate(-tiltDeg, w * 0.5f, 0f)
        canvas.save(); canvas.translate(0f, 8f * unit); canvas.drawPath(seamPath, shadowP); canvas.restore()
        canvas.drawPath(seamPath, fiberP)
        canvas.drawPath(topPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 238, 229, 210) })
        canvas.save(); canvas.clipPath(topPath); drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 11); canvas.restore()
        canvas.restore()

        // Bottom half drops downward
        canvas.save()
        canvas.translate(0f, splitDy); canvas.rotate(tiltDeg, w * 0.5f, h)
        canvas.save(); canvas.translate(0f, -8f * unit); canvas.drawPath(seamPath, shadowP); canvas.restore()
        canvas.drawPath(seamPath, fiberP)
        canvas.drawPath(botPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 216, 201, 174) })
        canvas.save(); canvas.clipPath(botPath); drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 12); canvas.restore()
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // 7. TORN_PAPER_COLLAGE_BURST: 10-Scrap Stop-Motion Scrapbook Explosion
    // -------------------------------------------------------------------------
    private fun drawCollageBurst(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w * 0.5f; val cy = h * 0.5f
        val scrapColors = intArrayOf(
            Color.rgb(242, 234, 216), Color.rgb(206, 184, 150), Color.rgb(42, 40, 38),
            Color.rgb(230, 224, 212), Color.rgb(190, 165, 132), Color.rgb(248, 242, 228)
        )
        val fiberP = whiteFiberStrokePaint(fadeAlpha, 8f * unit)
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.38f).toInt(), 0, 0, 0) }
        val scrapCount = 10

        for (k in 0 until scrapCount) {
            val angle = (k.toFloat() / scrapCount) * (2f * PI.toFloat()) + (seed % 7) * 0.35f
            val dist = max(w, h) * (0.08f + 0.92f * t) * (0.85f + (k % 3) * 0.14f)
            val sx = cx + cos(angle) * dist
            val sy = cy + sin(angle) * dist
            val rw = w * (0.24f + (k % 3) * 0.08f)
            val rh = h * (0.18f + ((k + 1) % 3) * 0.07f)
            val rect = RectF(-rw * 0.5f, -rh * 0.5f, rw * 0.5f, rh * 0.5f)
            val path = buildJaggedRectPath(rect, seed + k * 19, 10f * unit)
            val c = if (k == 4) accentHex else scrapColors[(k + seed) % scrapColors.size]

            canvas.save()
            canvas.translate(sx, sy)
            canvas.rotate((k * 27f - 45f) + t * (if (k % 2 == 0) 32f else -28f))
            canvas.save(); canvas.translate(7f * unit, 9f * unit); canvas.drawPath(path, shadowP); canvas.restore()
            canvas.drawPath(path, fiberP)
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(fadeAlpha, Color.red(c), Color.green(c), Color.blue(c))
            })
            // Subtle newsprint columns on even scraps
            if (k % 2 == 0) {
                val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((fadeAlpha * 0.20f).toInt(), 60, 52, 42); strokeWidth = 2f * unit
                }
                for (r in -2..2) {
                    canvas.drawLine(-rw * 0.34f, r * 14f * unit, rw * 0.34f, r * 14f * unit, lineP)
                }
            }
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // 8. TORN_PAPER_QUAD_SHUTTER: 4-Corner Quadrant Paper Rip
    // -------------------------------------------------------------------------
    private fun drawQuadShutterRip(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val halfW = w * 0.5f; val halfH = h * 0.5f
        val fiberP = whiteFiberStrokePaint(fadeAlpha, 10f * unit)
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.40f).toInt(), 0, 0, 0) }
        val colors = intArrayOf(
            Color.rgb(238, 229, 210), Color.rgb(218, 202, 175),
            Color.rgb(226, 218, 200), Color.rgb(208, 190, 162)
        )
        val dx = arrayOf(-1f, 1f, -1f, 1f)
        val dy = arrayOf(-1f, -1f, 1f, 1f)
        val rects = arrayOf(
            RectF(-20f * unit, -20f * unit, halfW + 12f * unit, halfH + 12f * unit),
            RectF(halfW - 12f * unit, -20f * unit, w + 20f * unit, halfH + 12f * unit),
            RectF(-20f * unit, halfH - 12f * unit, halfW + 12f * unit, h + 20f * unit),
            RectF(halfW - 12f * unit, halfH - 12f * unit, w + 20f * unit, h + 20f * unit)
        )
        for (q in 0..3) {
            val path = buildJaggedRectPath(rects[q], seed + q * 23, 12f * unit)
            val c = colors[q]
            canvas.save()
            canvas.translate(dx[q] * w * 0.62f * t, dy[q] * h * 0.62f * t)
            canvas.rotate(dx[q] * dy[q] * 10f * t, rects[q].centerX(), rects[q].centerY())
            canvas.save(); canvas.translate(6f * unit, 8f * unit); canvas.drawPath(path, shadowP); canvas.restore()
            canvas.drawPath(path, fiberP)
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, Color.red(c), Color.green(c), Color.blue(c)) })
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // 9. TORN_PAPER_PAGE_PEEL: Spiral Notebook Page Curl
    // -------------------------------------------------------------------------
    private fun drawNotebookPagePeel(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val peelX = w * (1f - t * 1.15f)
        val steps = 28; val stepH = h / steps
        val seam = FloatArray(steps + 1) { i -> peelX + jaggedOffset(i, seed + 83, 12f * unit) }

        val pagePath = Path().apply {
            moveTo(-40f * unit, -20f * unit)
            lineTo(seam[0], -20f * unit)
            for (i in 1..steps) lineTo(seam[i], i * stepH)
            lineTo(-40f * unit, h + 20f * unit)
            close()
        }
        val seamPath = Path().apply {
            moveTo(seam[0], 0f); for (i in 1..steps) lineTo(seam[i], i * stepH)
        }

        // Page cast shadow
        canvas.save(); canvas.translate(12f * unit, 4f * unit)
        canvas.drawPath(seamPath, strokeShadowPaint(fadeAlpha, 26f * unit)); canvas.restore()
        canvas.drawPath(seamPath, whiteFiberStrokePaint(fadeAlpha, 10f * unit))
        canvas.drawPath(pagePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 248, 244, 234) })

        // Clipped notebook ruled lines, pink margin line, and spiral punch holes
        canvas.save()
        canvas.clipPath(pagePath)
        val blueRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.24f).toInt(), 70, 125, 195); strokeWidth = 1.6f * unit
        }
        var ry = 54f * unit
        while (ry < h) {
            canvas.drawLine(0f, ry, w, ry, blueRule)
            ry += 44f * unit
        }
        val marginLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.34f).toInt(), 215, 78, 86); strokeWidth = 2.4f * unit
        }
        canvas.drawLine(w * 0.12f, 0f, w * 0.12f, h, marginLine)
        val holeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.65f).toInt(), 36, 34, 32) }
        var hy = 60f * unit
        while (hy < h - 40f * unit) {
            canvas.drawCircle(w * 0.055f, hy, 11f * unit, holeP)
            hy += 84f * unit
        }
        canvas.restore()

        // Shaded 3D page-curl spine along the peeling edge
        val curlW = (52f + 22f * sin(t * PI).toFloat()) * unit
        val curlRect = RectF(peelX - curlW, 0f, peelX + 10f * unit, h)
        canvas.drawRect(curlRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                curlRect.left, 0f, curlRect.right, 0f,
                intArrayOf(Color.argb(0, 240, 232, 215), Color.argb((fadeAlpha * 0.55f).toInt(), 140, 128, 110), Color.argb((fadeAlpha * 0.9f).toInt(), 252, 248, 240)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        })
    }

    // -------------------------------------------------------------------------
    // 10. TORN_PAPER_ZIGZAG_SHRED: 8-Strip Vertical Paper Shredder
    // -------------------------------------------------------------------------
    private fun drawVerticalShredRibbons(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val cols = 8; val colW = w / cols
        val vSteps = 20; val stepH = h / vSteps; val amp = 9f * unit
        val palette = intArrayOf(
            Color.rgb(240, 232, 214), Color.rgb(214, 196, 166), Color.rgb(52, 48, 44), Color.rgb(230, 224, 210)
        )
        val fiberP = whiteFiberStrokePaint(fadeAlpha, 8f * unit)
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.36f).toInt(), 0, 0, 0) }

        for (c in 0 until cols) {
            val stagger = c * 0.065f
            val localT = ((t - stagger) / (1f - stagger * 0.6f)).coerceIn(0f, 1f)
            if (localT >= 0.99f) continue
            val dir = if ((c + seed) % 2 == 0) -1f else 1f
            val leftX = c * colW - 8f * unit
            val rightX = (c + 1) * colW + 8f * unit
            val path = Path().apply {
                moveTo(leftX + jaggedOffset(0, seed + c * 13, amp), -30f * unit)
                for (i in 1..vSteps) lineTo(leftX + jaggedOffset(i, seed + c * 13, amp), i * stepH)
                lineTo(rightX + jaggedOffset(vSteps, seed + c * 29 + 5, amp), h + 30f * unit)
                for (i in vSteps - 1 downTo 0) lineTo(rightX + jaggedOffset(i, seed + c * 29 + 5, amp), i * stepH)
                close()
            }
            val col = palette[(c + seed) % palette.size]
            canvas.save()
            canvas.translate(0f, dir * h * 1.15f * localT)
            canvas.rotate(dir * 3.5f * localT, (leftX + rightX) * 0.5f, h * 0.5f)
            canvas.save(); canvas.translate(6f * unit, 0f); canvas.drawPath(path, shadowP); canvas.restore()
            canvas.drawPath(path, fiberP)
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, Color.red(col), Color.green(col), Color.blue(col)) })
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // 11. TORN_PAPER_BURNT_PARCHMENT: Scorched Paper Ember Burn Tear
    // -------------------------------------------------------------------------
    private fun drawBurntParchmentTear(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w * 0.5f; val cy = h * 0.5f
        val rHole = max(w, h) * 0.85f * t
        val segs = 28
        val holePath = Path()
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2f * PI.toFloat())
            val r = (rHole * (1f + jaggedOffset(i, seed + 97, 0.16f))).coerceAtLeast(1f)
            val px = cx + cos(a) * r; val py = cy + sin(a) * r
            if (i == 0) holePath.moveTo(px, py) else holePath.lineTo(px, py)
        }
        holePath.close()

        // Outer parchment with even-odd cutout for the burning hole
        val coverPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(-20f * unit, -20f * unit, w + 20f * unit, h + 20f * unit, Path.Direction.CW)
            addPath(holePath)
        }
        canvas.drawPath(coverPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 218, 198, 162) })
        // Charred dark soot rim
        canvas.drawPath(holePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 28, 22, 18)
            style = Paint.Style.STROKE; strokeWidth = 22f * unit; strokeJoin = Paint.Join.ROUND
        })
        // Glowing ember orange inner burn edge
        canvas.drawPath(holePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.92f).toInt(), 255, 118, 28)
            style = Paint.Style.STROKE; strokeWidth = 8.5f * unit; strokeJoin = Paint.Join.ROUND
        })
        // Bright hot-gold core spark rim
        canvas.drawPath(holePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.85f).toInt(), 255, 224, 112)
            style = Paint.Style.STROKE; strokeWidth = 3f * unit
        })
    }

    // -------------------------------------------------------------------------
    // 12. TORN_PAPER_TAPE_UNPEEL: 5-Strip Masking Tape Rip-Off
    // -------------------------------------------------------------------------
    private fun drawMaskingTapeUnpeel(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val tapeCount = 5
        val angles = floatArrayOf(-14f, 11f, -9f, 16f, -12f)
        val tapeColors = intArrayOf(
            Color.rgb(236, 224, 184), Color.rgb(224, 208, 162),
            Color.rgb(242, 232, 198), Color.rgb(218, 202, 156), Color.rgb(232, 220, 182)
        )
        val diagLen = max(w, h) * 1.45f
        val tapeH = h * 0.25f

        for (i in 0 until tapeCount) {
            val stagger = i * 0.11f
            val localT = ((t - stagger) / (1f - stagger * 0.6f)).coerceIn(0f, 1f)
            if (localT >= 0.99f) continue
            val dir = if ((i + seed) % 2 == 0) 1f else -1f
            val cy = h * ((i + 0.5f) / tapeCount)
            val rect = RectF(-diagLen * 0.5f, -tapeH * 0.5f, diagLen * 0.5f, tapeH * 0.5f)
            val path = buildJaggedRectPath(rect, seed + i * 37, 9f * unit)
            val c = tapeColors[i % tapeColors.size]

            canvas.save()
            canvas.translate(w * 0.5f + dir * diagLen * localT, cy)
            canvas.rotate(angles[i % angles.size])
            canvas.save(); canvas.translate(0f, 7f * unit)
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.30f).toInt(), 0, 0, 0) })
            canvas.restore()
            canvas.drawPath(path, whiteFiberStrokePaint((fadeAlpha * 0.9f).toInt(), 6f * unit))
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((fadeAlpha * 0.90f).toInt(), Color.red(c), Color.green(c), Color.blue(c))
            })
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // 13. TORN_PAPER_PINHOLE_TEAR: Pinhole Poke-Through Star Burst Tear
    // -------------------------------------------------------------------------
    private fun drawPinholePokeTear(
        canvas: Canvas, width: Int, height: Int, t: Float, fadeAlpha: Int, accentHex: Int, unit: Float, seed: Int
    ) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w * 0.5f; val cy = h * 0.5f
        val maxR = max(w, h) * 0.92f
        val rOpen = maxR * (0.04f + 0.96f * t)
        val flaps = 8
        val stepA = (2f * PI.toFloat()) / flaps

        // Remaining uncut kraft background outside the expanding burst ring
        val ringPath = Path()
        for (i in 0 until flaps) {
            val a = i * stepA + (seed % 4) * 0.18f
            val px = cx + cos(a) * rOpen
            val py = cy + sin(a) * rOpen
            if (i == 0) ringPath.moveTo(px, py) else ringPath.lineTo(px, py)
        }
        ringPath.close()

        val outerCover = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(-20f * unit, -20f * unit, w + 20f * unit, h + 20f * unit, Path.Direction.CW)
            addPath(ringPath)
        }
        canvas.drawPath(outerCover, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 216, 198, 166) })
        canvas.drawPath(ringPath, strokeShadowPaint(fadeAlpha, 18f * unit))
        canvas.drawPath(ringPath, whiteFiberStrokePaint(fadeAlpha, 10f * unit))

        // Folded-back triangular torn paper flaps curling outward around the hole!
        val flapOut = rOpen * (0.28f + 0.18f * sin(t * PI).toFloat())
        for (i in 0 until flaps) {
            val a1 = i * stepA + (seed % 4) * 0.18f
            val a2 = (i + 1) * stepA + (seed % 4) * 0.18f
            val aMid = (a1 + a2) * 0.5f
            val x1 = cx + cos(a1) * rOpen; val y1 = cy + sin(a1) * rOpen
            val x2 = cx + cos(a2) * rOpen; val y2 = cy + sin(a2) * rOpen
            val tipX = cx + cos(aMid) * (rOpen + flapOut)
            val tipY = cy + sin(aMid) * (rOpen + flapOut)
            val flapPath = Path().apply { moveTo(x1, y1); lineTo(tipX, tipY); lineTo(x2, y2); close() }
            canvas.drawPath(flapPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(fadeAlpha, 248, 242, 228) })
            canvas.drawPath(flapPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((fadeAlpha * 0.35f).toInt(), 90, 76, 58)
                style = Paint.Style.STROKE; strokeWidth = 2.5f * unit
            })
        }
    }

    // -------------------------------------------------------------------------
    // HERO SUBJECT TORN-PAPER MOTION ACCENTS (for MotionPreset.TORN_PAPER_*)
    // -------------------------------------------------------------------------
    fun drawHeroMotionAccent(
        canvas: Canvas,
        preset: MotionPreset,
        halfW: Float,
        halfH: Float,
        elapsedMs: Long,
        unit: Float,
        seed: Int
    ) {
        when (preset) {
            MotionPreset.TORN_PAPER_REVEAL -> drawHeroTornRevealAccent(canvas, halfW, halfH, elapsedMs, unit, seed)
            MotionPreset.TORN_PAPER_SLAP_DOWN -> drawHeroSlapTapeAccent(canvas, halfW, halfH, elapsedMs, unit)
            MotionPreset.TORN_PAPER_ACCORDION_FOLD -> drawHeroAccordionCreases(canvas, halfW, halfH, elapsedMs, unit)
            MotionPreset.TORN_PAPER_FLIP_IN -> drawHeroCardFlipBack(canvas, halfW, halfH, elapsedMs, unit)
            MotionPreset.TORN_PAPER_CUTOUT_JITTER -> drawHeroDeckleHalo(canvas, halfW, halfH, elapsedMs, unit, seed)
            else -> Unit
        }
    }

    fun drawHeroTornRevealAccent(
        canvas: Canvas, halfW: Float, halfH: Float, elapsedMs: Long, unit: Float, seed: Int
    ) {
        if (elapsedMs < 0L || elapsedMs > 540L) return
        val t = stopMotionEase((elapsedMs / 540f).coerceIn(0f, 1f), steps = 5)
        val alpha = ((1f - t) * 210f).toInt().coerceIn(0, 210)
        if (alpha <= 6) return
        val creaseP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.75f).toInt(), 255, 252, 244); style = Paint.Style.STROKE; strokeWidth = 3.5f * unit
        }
        val shadowCreaseP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.32f).toInt(), 20, 16, 12); style = Paint.Style.STROKE; strokeWidth = 6f * unit
        }
        canvas.drawLine(-halfW, -halfH * 0.25f, halfW, halfH * 0.35f, shadowCreaseP)
        canvas.drawLine(-halfW, -halfH * 0.25f, halfW, halfH * 0.35f, creaseP)
        canvas.drawLine(-halfW * 0.15f, -halfH, halfW * 0.20f, halfH, shadowCreaseP)
        canvas.drawLine(-halfW * 0.15f, -halfH, halfW * 0.20f, halfH, creaseP)

        val speckP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, 252, 248, 238) }
        for (k in 0 until 6) {
            val angle = (k * 60f + (seed * 23) % 45) * (PI.toFloat() / 180f)
            val dist = (0.85f + t * 0.32f) * max(halfW, halfH)
            val sx = cos(angle) * dist; val sy = sin(angle) * dist
            canvas.save(); canvas.rotate(k * 37f + t * 65f, sx, sy)
            canvas.drawRect(sx - 7f * unit, sy - 4f * unit, sx + 7f * unit, sy + 4f * unit, speckP)
            canvas.restore()
        }
    }

    private fun drawHeroSlapTapeAccent(canvas: Canvas, halfW: Float, halfH: Float, elapsedMs: Long, unit: Float) {
        // 2 translucent masking-tape strips slap onto top-left and bottom-right corners right after the slap impact
        if (elapsedMs < 180L) return
        val t = stopMotionEase(((elapsedMs - 180L) / 260f).coerceIn(0f, 1f), steps = 4)
        val tapeW = min(halfW * 0.52f, 110f * unit)
        val tapeH = 26f * unit
        val tapeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((195 * t).toInt(), 238, 224, 176) }
        val edgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((120 * t).toInt(), 255, 250, 236); style = Paint.Style.STROKE; strokeWidth = 2f * unit
        }
        // Top-left tape
        canvas.save()
        canvas.translate(-halfW * 0.78f, -halfH * 0.82f)
        canvas.rotate(-34f)
        canvas.scale(0.8f + 0.2f * t, 0.8f + 0.2f * t)
        val r = RectF(-tapeW * 0.5f, -tapeH * 0.5f, tapeW * 0.5f, tapeH * 0.5f)
        canvas.drawRect(r, tapeP); canvas.drawRect(r, edgeP)
        canvas.restore()
        // Bottom-right tape
        canvas.save()
        canvas.translate(halfW * 0.78f, halfH * 0.82f)
        canvas.rotate(-32f)
        canvas.scale(0.8f + 0.2f * t, 0.8f + 0.2f * t)
        canvas.drawRect(r, tapeP); canvas.drawRect(r, edgeP)
        canvas.restore()
    }

    private fun drawHeroAccordionCreases(canvas: Canvas, halfW: Float, halfH: Float, elapsedMs: Long, unit: Float) {
        if (elapsedMs < 0L || elapsedMs > 620L) return
        val t = stopMotionEase((elapsedMs / 620f).coerceIn(0f, 1f), steps = 6)
        val alpha = ((1f - t) * 185f).toInt().coerceIn(0, 185)
        if (alpha <= 5) return
        // Two vertical 3-panel brochure fold shadows + highlights
        val thirdW = halfW * 0.34f
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.5f).toInt(), 12, 10, 8); strokeWidth = 10f * unit
        }
        val lightP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.8f).toInt(), 255, 252, 245); strokeWidth = 3f * unit
        }
        canvas.drawLine(-thirdW, -halfH, -thirdW, halfH, shadowP)
        canvas.drawLine(-thirdW + 4f * unit, -halfH, -thirdW + 4f * unit, halfH, lightP)
        canvas.drawLine(thirdW, -halfH, thirdW, halfH, shadowP)
        canvas.drawLine(thirdW + 4f * unit, -halfH, thirdW + 4f * unit, halfH, lightP)
    }

    private fun drawHeroCardFlipBack(canvas: Canvas, halfW: Float, halfH: Float, elapsedMs: Long, unit: Float) {
        // During first 220ms of card flip, show kraft paper back-side before snapping to front image
        if (elapsedMs < 0L || elapsedMs >= 220L) return
        val rect = RectF(-halfW, -halfH, halfW, halfH)
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 212, 184) })
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 248, 240); style = Paint.Style.STROKE; strokeWidth = 8f * unit
        })
    }

    private fun drawHeroDeckleHalo(canvas: Canvas, halfW: Float, halfH: Float, elapsedMs: Long, unit: Float, seed: Int) {
        // Persistent animated 8fps hand-cut white deckled paper halo around the hero
        val step = (elapsedMs / 125L).toInt()
        val rect = RectF(-halfW - 6f * unit, -halfH - 6f * unit, halfW + 6f * unit, halfH + 6f * unit)
        val path = buildJaggedRectPath(rect, seed + (step % 3) * 11, 7f * unit)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 253, 250, 243)
            style = Paint.Style.STROKE; strokeWidth = 5.5f * unit; strokeJoin = Paint.Join.ROUND
        })
    }

    // -------------------------------------------------------------------------
    // 2 TORN-PAPER GRAPHIC OVERLAYS (TORN_PAPER_LOWER_THIRD & TORN_PAPER_NOTE_STAMP)
    // -------------------------------------------------------------------------
    fun drawOverlay(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        overlay: VoxGraphicOverlay,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        when (overlay) {
            VoxGraphicOverlay.TORN_PAPER_LOWER_THIRD ->
                drawTornPaperLowerThird(canvas, bounds, scene, elapsedMs, accentHex, unit, customTypeface)
            VoxGraphicOverlay.TORN_PAPER_NOTE_STAMP ->
                drawTornStickyNoteStamp(canvas, bounds, scene, elapsedMs, accentHex, unit, customTypeface)
            else -> Unit
        }
    }

    private fun drawTornPaperLowerThird(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val rawT = ((elapsedMs - 140L).coerceAtLeast(0L) / 480f).coerceIn(0f, 1f)
        val t = stopMotionEase(rawT, steps = 6)
        if (t <= 0.02f) return

        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val title = scene.graphicCalloutText.ifBlank { scene.headline }.ifBlank { scene.line.take(28) }.uppercase()
        val subtitle = scene.sourceCitation.ifBlank { scene.chapterTitle }.take(36)

        val stripW = (bounds.width() * 0.84f).coerceAtMost(640f * u)
        val stripH = if (subtitle.isNotBlank()) 92f * u else 68f * u
        val left = bounds.left + 14f * u
        val bottom = bounds.bottom - 18f * u
        val rect = RectF(left, bottom - stripH, left + stripW, bottom)

        canvas.save()
        canvas.clipRect(RectF(left - 18f * u, rect.top - 18f * u, left + stripW * t + 24f * u, rect.bottom + 24f * u))

        val path = buildJaggedRectPath(rect, scene.id + 401, 7.5f * u)
        // Drop shadow
        canvas.save(); canvas.translate(6f * u, 8f * u)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) })
        canvas.restore()
        // White raw fiber deckle + archival cream strip
        canvas.drawPath(path, whiteFiberStrokePaint(255, 7f * u))
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 238, 222) })
        // Bold accent vertical bar on left edge
        canvas.drawRect(rect.left + 8f * u, rect.top + 10f * u, rect.left + 17f * u, rect.bottom - 10f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
        })

        // Masking tape strip holding the right corner
        canvas.save()
        canvas.translate(rect.right - 22f * u, rect.top + 6f * u)
        canvas.rotate(24f)
        canvas.drawRect(-28f * u, -10f * u, 28f * u, 10f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 234, 218, 170)
        })
        canvas.restore()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 22, 20)
            textSize = 27f * u
            typeface = customTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val fitTitle = trimForWidth(title, titlePaint, stripW - 44f * u)
        val titleY = if (subtitle.isNotBlank()) rect.top + 38f * u else rect.centerY() + 9f * u
        canvas.drawText(fitTitle, rect.left + 28f * u, titleY, titlePaint)

        if (subtitle.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(92, 82, 68)
                textSize = 18f * u
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(trimForWidth(subtitle, subPaint, stripW - 44f * u), rect.left + 28f * u, rect.top + 68f * u, subPaint)
        }
        canvas.restore()
    }

    private fun drawTornStickyNoteStamp(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val rawT = ((elapsedMs - 160L).coerceAtLeast(0L) / 420f).coerceIn(0f, 1f)
        val t = stopMotionEase(rawT, steps = 5)
        if (t <= 0.02f) return

        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val noteW = min(bounds.width() * 0.44f, 270f * u)
        val noteH = 128f * u
        val cx = bounds.right - noteW * 0.56f
        val cy = bounds.top + noteH * 0.65f
        val rect = RectF(-noteW * 0.5f, -noteH * 0.5f, noteW * 0.5f, noteH * 0.5f)
        val path = buildJaggedRectPath(rect, scene.id + 509, 7f * u)

        canvas.save()
        canvas.translate(cx, cy - (1f - t) * 28f * u)
        canvas.rotate(-5.5f + (1f - t) * 14f)
        canvas.scale(0.84f + 0.16f * t, 0.84f + 0.16f * t)

        // Shadow + torn white deckle + warm sticky parchment
        canvas.save(); canvas.translate(7f * u, 9f * u)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) })
        canvas.restore()
        canvas.drawPath(path, whiteFiberStrokePaint(255, 6.5f * u))
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(252, 238, 178) })

        // Top masking tape strip
        canvas.drawRect(-38f * u, -noteH * 0.5f - 10f * u, 38f * u, -noteH * 0.5f + 12f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, 232, 222, 194)
        })

        // Accent header tag + wrapped note text
        val label = scene.graphicCalloutText.ifBlank { scene.headline }.ifBlank { "KEY CLUE" }.uppercase()
        val headP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 22, 18)
            textSize = 23f * u
            textAlign = Paint.Align.CENTER
            typeface = customTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        FrameLayoutEngine.drawWrappedCenteredText(
            canvas = canvas,
            text = label,
            cx = 0f,
            centerY = 8f * u,
            maxWidth = noteW - 30f * u,
            paint = headP,
            idealSize = 23f * u,
            minSize = 15f * u,
            maxLines = 2
        )
        // Small red/accent pin dot at top center
        canvas.drawCircle(0f, -noteH * 0.5f + 2f * u, 6.5f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // SHARED PROCEDURAL HELPERS
    // -------------------------------------------------------------------------
    fun buildJaggedRectPath(rect: RectF, seed: Int, amp: Float): Path {
        val hSteps = 14
        val vSteps = 10
        val dx = rect.width() / hSteps
        val dy = rect.height() / vSteps
        return Path().apply {
            moveTo(rect.left + jaggedOffset(0, seed, amp), rect.top + jaggedOffset(0, seed + 3, amp))
            for (i in 1..hSteps) lineTo(rect.left + i * dx, rect.top + jaggedOffset(i, seed + 3, amp))
            for (i in 1..vSteps) lineTo(rect.right + jaggedOffset(i, seed + 17, amp), rect.top + i * dy)
            for (i in hSteps - 1 downTo 0) lineTo(rect.left + i * dx, rect.bottom + jaggedOffset(i, seed + 31, amp))
            for (i in vSteps - 1 downTo 1) lineTo(rect.left + jaggedOffset(i, seed + 47, amp), rect.top + i * dy)
            close()
        }
    }

    private fun whiteFiberStrokePaint(alpha: Int, strokeW: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(alpha.coerceIn(0, 255), 253, 250, 243)
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        strokeJoin = Paint.Join.ROUND
    }

    private fun strokeShadowPaint(alpha: Int, strokeW: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb((alpha * 0.45f).toInt().coerceIn(0, 255), 10, 8, 6)
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        strokeJoin = Paint.Join.ROUND
    }

    private fun trimForWidth(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var s = text
        while (s.length > 4 && paint.measureText("$s…") > maxW) s = s.dropLast(1)
        return "$s…"
    }

    private fun drawPaperTextureDetails(canvas: Canvas, w: Float, h: Float, fadeAlpha: Int, unit: Float, seed: Int) {
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.12f).toInt(), 105, 90, 72)
            strokeWidth = 1.4f * unit
        }
        val spacing = 42f * unit
        var y = spacing
        while (y < h) {
            canvas.drawLine(0f, y, w, y, rulePaint)
            y += spacing
        }
        val creaseLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.22f).toInt(), 255, 252, 246); strokeWidth = 3f * unit
        }
        val creaseDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.10f).toInt(), 65, 52, 38); strokeWidth = 4f * unit
        }
        val off = ((seed * 97) % 100) / 100f
        canvas.drawLine(w * (0.15f + off * 0.25f), 0f, w * (0.65f - off * 0.2f), h, creaseDark)
        canvas.drawLine(w * (0.15f + off * 0.25f) + 3f * unit, 0f, w * (0.65f - off * 0.2f) + 3f * unit, h, creaseLight)
    }

    private fun drawFlyingPaperScraps(
        canvas: Canvas, seamX: Float, h: Float, t: Float, fadeAlpha: Int, unit: Float, seed: Int, count: Int
    ) {
        if (t !in 0.06f..0.92f) return
        val scrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.92f).toInt(), 252, 248, 238) }
        val kraftScrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((fadeAlpha * 0.88f).toInt(), 218, 202, 174) }
        for (k in 0 until count) {
            val dir = if ((k + seed) % 2 == 0) -1f else 1f
            val sx = seamX + dir * (16f * unit + t * (64f + k * 14f) * unit)
            val sy = h * ((k + 0.7f) / (count + 0.5f)) + t * (24f * unit)
            val sw = (6f + (k % 3) * 3.5f) * unit; val sh = (3.5f + (k % 2) * 3f) * unit
            canvas.save()
            canvas.rotate(dir * (20f + t * 125f + k * 23f), sx, sy)
            canvas.drawRect(sx - sw, sy - sh, sx + sw, sy + sh, if (k % 3 == 0) kraftScrapPaint else scrapPaint)
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // v10.36 UPGRADE #2: STOP-MOTION PAPER GRAIN BOIL & AMBIENT DESK DUST
    // -------------------------------------------------------------------------
    fun drawStopMotionPaperGrainAndDust(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        unit: Float,
        seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        // ~7 fps stop-motion paper boil cadence
        val boilStep = (timeMs / 145L).toInt()
        grainDarkPaint.strokeWidth = 1.6f * unit
        grainLightPaint.strokeWidth = 1.4f * unit

        // 18 tiny shifting cotton-paper fibers across the desk
        var s = (boilStep * 1103515 + seed * 7919 + 41) and 0x7fffffff
        for (i in 0 until 18) {
            s = (s * 1103515245 + 12345) and 0x7fffffff
            val fx = (s % 1000) / 1000f * w
            s = (s * 1103515245 + 12345) and 0x7fffffff
            val fy = (s % 1000) / 1000f * h
            val len = (10f + (i % 4) * 7f) * unit
            val ang = ((i * 47 + boilStep * 19) % 180) * (PI.toFloat() / 180f)
            val dx = cos(ang) * len
            val dy = sin(ang) * len
            canvas.drawLine(fx, fy, fx + dx, fy + dy, if (i % 2 == 0) grainDarkPaint else grainLightPaint)
        }

        // 14 soft floating ambient dust motes drifting slowly under desk lamp
        val timeSec = timeMs / 1000f
        for (d in 0 until 14) {
            val bx = (((d * 173 + seed * 37) % 1000) / 1000f) * w
            val by = (((d * 281 + seed * 53) % 1000) / 1000f) * h
            val dx = sin(timeSec * (0.45f + (d % 4) * 0.14f) + d * 1.3f) * 24f * unit
            val dy = ((timeSec * (11f + (d % 3) * 5f) * unit) + d * 41f) % h
            val yPos = (by - dy + h) % h
            val alpha = (14 + (sin(timeSec * 1.8f + d) * 10f).toInt()).coerceIn(6, 28)
            ambientDustPaint.color = Color.argb(alpha, 255, 248, 232)
            canvas.drawCircle((bx + dx + w) % w, yPos, (1.8f + (d % 3) * 1.1f) * unit, ambientDustPaint)
        }
    }

    // -------------------------------------------------------------------------
    // v10.36 UPGRADE #3: WORD-SYNCED HAND-DRAWN HIGHLIGHTER & RED-PEN CIRCLE
    // -------------------------------------------------------------------------
    fun isHighlightWorthyWord(word: String): Boolean {
        val clean = word.trim().replace(Regex("[^A-Za-z0-9%$]"), "")
        if (clean.isEmpty()) return false
        if (clean.any { it.isDigit() }) return true
        val lower = clean.lowercase()
        return lower in setOf(
            "secret", "mystery", "vanished", "disappeared", "truth", "never",
            "impossible", "ancient", "hidden", "discovered", "proof", "warning",
            "billion", "million", "thousand", "zero", "dead", "cursed", "banned",
            "lost", "myth", "secretly", "shocking", "finally", "first", "last"
        )
    }

    fun drawWordSyncedEditorialMarks(
        canvas: Canvas,
        width: Int,
        headerTop: Float,
        timeMs: Long,
        scene: SceneBeat,
        accentHex: Int,
        unit: Float
    ) {
        if (scene.words.isEmpty()) return
        // Find most recent highlight-worthy spoken word within the last 720ms
        val activeHit = scene.words.lastOrNull { wt ->
            timeMs >= wt.startMs && (timeMs - wt.startMs) <= 720L && isHighlightWorthyWord(wt.word)
        } ?: return

        val elapsedMark = (timeMs - activeHit.startMs).coerceAtLeast(0L)
        val drawT = stopMotionEase((elapsedMark / 320f).coerceIn(0f, 1f), steps = 5)
        val fadeOut = (1f - ((elapsedMark - 520L).coerceAtLeast(0L) / 200f).coerceIn(0f, 1f))
        if (drawT <= 0.02f || fadeOut <= 0.02f) return

        val w = width.toFloat()
        val isNumeric = activeHit.word.any { it.isDigit() }
        val cx = w * 0.5f
        val cy = headerTop + 44f * unit
        val spanW = min(w * 0.62f, 440f * unit)

        if (isNumeric) {
            // Translucent yellow highlighter marker sweep across the headline zone
            val hlAlpha = (82f * fadeOut).toInt().coerceIn(0, 90)
            val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(hlAlpha, 255, 224, 52)
                style = Paint.Style.FILL
            }
            val left = cx - spanW * 0.5f
            val right = left + spanW * drawT
            val top = cy - 22f * unit
            val bot = cy + 16f * unit
            val markerPath = Path().apply {
                moveTo(left, top + 3f * unit)
                lineTo(right, top - 2f * unit)
                lineTo(right - 8f * unit, bot + 2f * unit)
                lineTo(left - 6f * unit, bot - 2f * unit)
                close()
            }
            canvas.drawPath(markerPath, hlPaint)
        } else {
            // Hand-drawn crimson red-pen double-underline + partial loop accent under headline
            val inkAlpha = (210f * fadeOut).toInt().coerceIn(0, 215)
            val redPen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(inkAlpha, 218, 42, 42)
                style = Paint.Style.STROKE
                strokeWidth = 4.2f * unit
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val startX = cx - spanW * 0.44f
            val endX = startX + spanW * 0.88f * drawT
            val baseY = cy + 28f * unit
            val strokePath = Path().apply {
                moveTo(startX, baseY + 2f * unit)
                quadTo(cx, baseY - 5f * unit, endX, baseY + 1f * unit)
            }
            canvas.drawPath(strokePath, redPen)
            if (drawT > 0.55f) {
                val subT = ((drawT - 0.55f) / 0.45f).coerceIn(0f, 1f)
                val subEnd = startX + spanW * 0.65f * subT
                canvas.drawLine(startX + 14f * unit, baseY + 9f * unit, subEnd, baseY + 7f * unit, Paint(redPen).apply {
                    strokeWidth = 2.6f * unit
                })
            }
        }
    }

    // -------------------------------------------------------------------------
    // v10.36 UPGRADE #4: 3-SECOND HOOK PATTERN INTERRUPT OPENER (SCENE 1)
    // -------------------------------------------------------------------------
    fun drawHookPatternInterrupt(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float
    ) {
        if (elapsedMs < 0L || elapsedMs > 2600L) return
        val w = width.toFloat()
        val h = height.toFloat()

        // 0..420ms: Quick corner kraft-paper rip flash in top-right to grab attention on frame 1
        if (elapsedMs <= 420L) {
            val t = stopMotionEase(elapsedMs / 420f, steps = 5)
            val alpha = ((1f - t) * 225f).toInt().coerceIn(0, 225)
            if (alpha > 8) {
                val cornerW = w * (0.48f * (1f - t * 0.7f))
                val cornerH = h * (0.28f * (1f - t * 0.7f))
                val path = Path().apply {
                    moveTo(w + 20f * unit, -20f * unit)
                    lineTo(w - cornerW, -20f * unit)
                    for (i in 1..8) {
                        val f = i / 8f
                        val px = (w - cornerW) + cornerW * f + jaggedOffset(i, 77, 10f * unit)
                        val py = cornerH * f + jaggedOffset(i, 89, 8f * unit)
                        lineTo(px, py)
                    }
                    lineTo(w + 20f * unit, cornerH)
                    close()
                }
                canvas.drawPath(path, whiteFiberStrokePaint(alpha, 9f * unit))
                canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, 234, 222, 198) })
            }
        }

        // 160..1450ms: Crisp animated editorial corner focus brackets snapping onto frame
        if (elapsedMs in 160L..1450L) {
            val inT = stopMotionEase(((elapsedMs - 160L) / 260f).coerceIn(0f, 1f), steps = 4)
            val outFade = 1f - ((elapsedMs - 1050L).coerceAtLeast(0L) / 400f).coerceIn(0f, 1f)
            val a = (195f * inT * outFade).toInt().coerceIn(0, 200)
            if (a > 6) {
                val pad = (34f + (1f - inT) * 28f) * unit
                val arm = 42f * unit
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(a, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                    style = Paint.Style.STROKE
                    strokeWidth = 4.5f * unit
                    strokeCap = Paint.Cap.SQUARE
                }
                // Top-left & bottom-right cinematic hook lock brackets
                canvas.drawLine(pad, pad, pad + arm, pad, bp)
                canvas.drawLine(pad, pad, pad, pad + arm, bp)
                canvas.drawLine(w - pad, h - pad, w - pad - arm, h - pad, bp)
                canvas.drawLine(w - pad, h - pad, w - pad, h - pad - arm, bp)
            }
        }
    }
}
