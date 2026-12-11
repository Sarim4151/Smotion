package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.sarim.smotion.model.SceneTransitionType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * v10.34 Broadcast-Grade Procedural Torn-Paper Stop-Motion Animation Engine.
 * Inspired by Envato Elements, Vecteezy, and Storyblocks torn-paper templates:
 * - Multi-octave jagged deckled paper edges with bright white raw pulp fiber seams
 * - Authentic ~13 fps stop-motion frame stepping blended for snappy tactile feel
 * - 5 full-screen torn-paper scene transitions (Edge Rip, Center Split Rip,
 *   Multi-Strip Collage Tear, Crumpled Paper Unfold, Diagonal Paper Curl Peel)
 * - Reusable torn-paper unfold reveal effect for hero cards & scrapbook cutouts
 * 100% offline, deterministic per scene, zero bitmap allocations per frame.
 */
object TornPaperMotionRenderer {

    const val TORN_TRANSITION_DURATION_MS = 520L

    fun isTornTransition(transition: SceneTransitionType): Boolean = when (transition) {
        SceneTransitionType.PAPER_WIPE,
        SceneTransitionType.TORN_PAPER_CENTER_RIP,
        SceneTransitionType.TORN_PAPER_STRIPS,
        SceneTransitionType.TORN_PAPER_CRUMPLE,
        SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR -> true
        else -> false
    }

    /**
     * Quantizes linear progress [0..1] into crisp stop-motion paper steps (~13 fps feel)
     * with a tiny smooth blend so motion feels tactile and alive without strobing harshly.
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
     * Dispatches any torn-paper transition cleanly for the first 520ms of a scene beat.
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
            else -> Unit
        }
    }

    /**
     * 1. Upgraded PAPER_WIPE: Full textured archival paper sheet ripping across the screen
     * with a jagged white pulp fiber seam, deep curling shadow, and flying scraps.
     */
    private fun drawPaperWipeRip(
        canvas: Canvas,
        width: Int,
        height: Int,
        t: Float,
        fadeAlpha: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val leftToRight = (seed % 2 == 0)
        val edgeX = if (leftToRight) w * t else w * (1f - t)
        val steps = 30
        val stepH = h / steps
        val amp = 16f * unit

        val seamPoints = FloatArray(steps + 1) { i ->
            edgeX + jaggedOffset(i, seed + 13, amp)
        }

        // Paper body path covering the unrevealed side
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

        // White fibrous deckle strip slightly protruding from the torn edge
        val fiberShift = if (leftToRight) -10f * unit else 10f * unit
        val fiberPath = Path().apply {
            moveTo(seamPoints[0] + fiberShift, -20f * unit)
            for (i in 1..steps) {
                val extra = jaggedOffset(i, seed + 71, 6f * unit)
                lineTo(seamPoints[i] + fiberShift + extra, i * stepH)
            }
            for (i in steps downTo 0) {
                lineTo(seamPoints[i] - fiberShift * 0.45f, i * stepH)
            }
            close()
        }

        val seamPath = Path().apply {
            moveTo(seamPoints[0], 0f)
            for (i in 1..steps) lineTo(seamPoints[i], i * stepH)
        }

        // Cast drop shadow onto newly revealed scene
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.44f).toInt(), 12, 10, 8)
            style = Paint.Style.STROKE
            strokeWidth = 22f * unit
            strokeJoin = Paint.Join.ROUND
        }
        canvas.save()
        canvas.translate(if (leftToRight) -8f * unit else 8f * unit, 4f * unit)
        canvas.drawPath(seamPath, shadowPaint)
        canvas.restore()

        // Raw white fibrous paper pulp edge
        val pulpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 253, 250, 243)
            style = Paint.Style.FILL
        }
        canvas.drawPath(fiberPath, pulpPaint)

        // Textured warm archival kraft sheet
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 232, 221, 198)
            style = Paint.Style.FILL
        }
        canvas.drawPath(sheetPath, paperPaint)

        // Subtle paper texture rules + crease shadow clipped inside sheet
        canvas.save()
        canvas.clipPath(sheetPath)
        drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed)
        // Thin accent ink trim inside the torn edge for editorial pop
        val accentEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.35f).toInt(), Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
        }
        canvas.save()
        canvas.translate(if (leftToRight) 10f * unit else -10f * unit, 0f)
        canvas.drawPath(seamPath, accentEdge)
        canvas.restore()
        canvas.restore()

        // Flying torn paper scraps trailing behind the rip
        drawFlyingPaperScraps(canvas, edgeX, h, t, fadeAlpha, unit, seed, count = 8)
    }

    /**
     * 2. TORN_PAPER_CENTER_RIP: Iconic Envato/Vecteezy center vertical rip!
     * A full textured paper sheet tears straight down the middle and both halves
     * peel outward with slight opposing rotation, curling shadows, and flying scraps.
     */
    private fun drawCenterSplitRip(
        canvas: Canvas,
        width: Int,
        height: Int,
        t: Float,
        fadeAlpha: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val midX = w * 0.5f
        val steps = 32
        val stepH = h / steps
        val amp = 18f * unit
        val seam = FloatArray(steps + 1) { i -> midX + jaggedOffset(i, seed + 29, amp) }

        val splitDx = w * 0.58f * t
        val rotDeg = 9.5f * t

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 236, 226, 205)
            style = Paint.Style.FILL
        }
        val kraftBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 214, 198, 170)
            style = Paint.Style.FILL
        }
        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 254, 252, 247)
            style = Paint.Style.STROKE
            strokeWidth = 11f * unit
            strokeJoin = Paint.Join.ROUND
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.48f).toInt(), 10, 8, 6)
            style = Paint.Style.STROKE
            strokeWidth = 20f * unit
            strokeJoin = Paint.Join.ROUND
        }

        val seamPath = Path().apply {
            moveTo(seam[0], -24f * unit)
            for (i in 1..steps) lineTo(seam[i], i * stepH)
            lineTo(seam[steps], h + 24f * unit)
        }

        val leftPath = Path().apply {
            moveTo(-60f * unit, -30f * unit)
            lineTo(seam[0], -30f * unit)
            for (i in 1..steps) lineTo(seam[i], i * stepH)
            lineTo(-60f * unit, h + 30f * unit)
            close()
        }
        val rightPath = Path().apply {
            moveTo(seam[0], -30f * unit)
            lineTo(w + 60f * unit, -30f * unit)
            lineTo(w + 60f * unit, h + 30f * unit)
            lineTo(seam[steps], h + 30f * unit)
            for (i in steps - 1 downTo 0) lineTo(seam[i], i * stepH)
            close()
        }

        // Left peeling half
        canvas.save()
        canvas.translate(-splitDx, 0f)
        canvas.rotate(-rotDeg, 0f, h * 0.55f)
        canvas.save()
        canvas.translate(8f * unit, 6f * unit)
        canvas.drawPath(seamPath, shadowPaint)
        canvas.restore()
        canvas.drawPath(seamPath, fiberPaint)
        canvas.drawPath(leftPath, paperPaint)
        canvas.save()
        canvas.clipPath(leftPath)
        drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 1)
        canvas.restore()
        canvas.restore()

        // Right peeling half (slightly darker kraft tone for tactile depth)
        canvas.save()
        canvas.translate(splitDx, 0f)
        canvas.rotate(rotDeg, w, h * 0.45f)
        canvas.save()
        canvas.translate(-8f * unit, 6f * unit)
        canvas.drawPath(seamPath, shadowPaint)
        canvas.restore()
        canvas.drawPath(seamPath, fiberPaint)
        canvas.drawPath(rightPath, kraftBackPaint)
        canvas.save()
        canvas.clipPath(rightPath)
        drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 2)
        canvas.restore()
        canvas.restore()

        // Subtle accent spark flash along center seam right at tear moment
        if (t < 0.35f) {
            val flashAlpha = ((1f - t / 0.35f) * 90f).toInt().coerceIn(0, 90)
            val glowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(flashAlpha, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                style = Paint.Style.STROKE
                strokeWidth = 6f * unit
            }
            canvas.drawPath(seamPath, glowP)
        }

        drawFlyingPaperScraps(canvas, midX, h, t, fadeAlpha, unit, seed + 5, count = 10)
    }

    /**
     * 3. TORN_PAPER_STRIPS: Storyblocks/Envato horizontal ribbon collage tear!
     * 6 interlocking torn-paper strips rip off sequentially alternating left & right.
     */
    private fun drawMultiStripTear(
        canvas: Canvas,
        width: Int,
        height: Int,
        t: Float,
        fadeAlpha: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val stripCount = 6
        val stripH = h / stripCount
        val hSteps = 22
        val stepW = w / hSteps
        val amp = 11f * unit

        val stripPalette = intArrayOf(
            Color.rgb(242, 234, 216), // archival cream
            Color.rgb(212, 194, 164), // warm kraft paper
            Color.rgb(228, 224, 214), // newsprint gray
            Color.rgb(46, 44, 42),    // charcoal editorial paper
            Color.rgb(235, 223, 198), // parchment
            Color.rgb(198, 178, 148)  // vintage manila
        )

        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 253, 250, 244)
            style = Paint.Style.STROKE
            strokeWidth = 9f * unit
            strokeJoin = Paint.Join.ROUND
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.42f).toInt(), 0, 0, 0)
            style = Paint.Style.FILL
        }

        for (row in 0 until stripCount) {
            // Stagger each strip's rip start so they peel away sequentially like stop-motion collage
            val stagger = row * 0.085f
            val localT = ((t - stagger) / (1f - stagger * 0.65f)).coerceIn(0f, 1f)
            if (localT >= 0.99f) continue

            val dir = if ((row + seed) % 2 == 0) 1f else -1f
            val shiftX = dir * w * 1.12f * localT
            val tiltDeg = dir * 4.2f * localT

            val topY = row * stripH - 10f * unit
            val botY = (row + 1) * stripH + 10f * unit

            val stripPath = Path().apply {
                moveTo(-30f * unit, topY + jaggedOffset(0, seed + row * 17, amp))
                for (i in 1..hSteps) {
                    lineTo(i * stepW, topY + jaggedOffset(i, seed + row * 17, amp))
                }
                lineTo(w + 30f * unit, botY + jaggedOffset(hSteps, seed + row * 31 + 7, amp))
                for (i in hSteps - 1 downTo 0) {
                    lineTo(i * stepW, botY + jaggedOffset(i, seed + row * 31 + 7, amp))
                }
                close()
            }

            val baseColor = stripPalette[(row + seed) % stripPalette.size]
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(fadeAlpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                style = Paint.Style.FILL
            }

            canvas.save()
            canvas.translate(shiftX, 0f)
            canvas.rotate(tiltDeg, w * 0.5f, (topY + botY) * 0.5f)
            // Drop shadow under strip
            canvas.save()
            canvas.translate(0f, 7f * unit)
            canvas.drawPath(stripPath, shadowPaint)
            canvas.restore()
            // White raw fiber edge + strip body
            canvas.drawPath(stripPath, fiberPaint)
            canvas.drawPath(stripPath, fillPaint)
            // Subtle accent stripe on one middle strip for visual signature
            if (row == 2) {
                val trimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((fadeAlpha * 0.55f).toInt(), Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                }
                canvas.drawRect(0f, topY + 14f * unit, w, topY + 22f * unit, trimP)
            }
            canvas.restore()
        }
    }

    /**
     * 4. TORN_PAPER_CRUMPLE: Stop-motion crumpled kraft paper sheet unfolding outward!
     * Renders sharp polygonal paper crease facets with light/shadow planes that snap open.
     */
    private fun drawCrumpledPaperUnfold(
        canvas: Canvas,
        width: Int,
        height: Int,
        t: Float,
        fadeAlpha: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f

        // Expanding central tear hole opens from center outward in crunchy stop-motion steps
        val holeRadius = max(w, h) * 0.88f * t
        val outerRadius = max(w, h) * 0.95f
        val facets = 10

        val creaseLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.65f).toInt(), 255, 252, 245)
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * unit
        }
        val innerFiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 253, 250, 243)
            style = Paint.Style.STROKE
            strokeWidth = 10f * unit
            strokeJoin = Paint.Join.ROUND
        }
        val innerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.45f).toInt(), 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 18f * unit
            strokeJoin = Paint.Join.ROUND
        }

        val innerPtsX = FloatArray(facets)
        val innerPtsY = FloatArray(facets)
        val outerPtsX = FloatArray(facets)
        val outerPtsY = FloatArray(facets)

        for (i in 0 until facets) {
            val angle = (i.toFloat() / facets) * (2f * PI.toFloat()) + (seed % 5) * 0.21f
            val jagIn = 1f + jaggedOffset(i, seed + 41, 0.22f)
            val rIn = (holeRadius * jagIn).coerceAtLeast(0f)
            innerPtsX[i] = cx + cos(angle) * rIn
            innerPtsY[i] = cy + sin(angle) * rIn
            outerPtsX[i] = cx + cos(angle) * outerRadius
            outerPtsY[i] = cy + sin(angle) * outerRadius
        }

        val innerRingPath = Path().apply {
            moveTo(innerPtsX[0], innerPtsY[0])
            for (i in 1 until facets) lineTo(innerPtsX[i], innerPtsY[i])
            close()
        }

        // Draw cast shadow around the unfolding tear opening
        canvas.drawPath(innerRingPath, innerShadowPaint)
        canvas.drawPath(innerRingPath, innerFiberPaint)

        // Draw each crumpled paper facet with alternating sunlit/shadowed kraft tones
        for (i in 0 until facets) {
            val nxt = (i + 1) % facets
            val shade = when ((i + seed) % 4) {
                0 -> Color.rgb(238, 228, 208)
                1 -> Color.rgb(218, 204, 178)
                2 -> Color.rgb(245, 238, 222)
                else -> Color.rgb(202, 186, 158)
            }
            val facetPath = Path().apply {
                moveTo(innerPtsX[i], innerPtsY[i])
                lineTo(outerPtsX[i], outerPtsY[i])
                lineTo(outerPtsX[nxt], outerPtsY[nxt])
                lineTo(innerPtsX[nxt], innerPtsY[nxt])
                close()
            }
            canvas.drawPath(facetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(fadeAlpha, Color.red(shade), Color.green(shade), Color.blue(shade))
                style = Paint.Style.FILL
            })
            // Crisp white paper crease fold line radiating from the tear vertex
            canvas.drawLine(innerPtsX[i], innerPtsY[i], outerPtsX[i], outerPtsY[i], creaseLinePaint)
        }

        // Accent ring highlight during early crunch frames
        if (t < 0.45f) {
            val a = ((1f - t / 0.45f) * 80f).toInt().coerceIn(0, 80)
            canvas.drawPath(innerRingPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(a, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                style = Paint.Style.STROKE
                strokeWidth = 4f * unit
            })
        }
    }

    /**
     * 5. TORN_PAPER_DIAGONAL_TEAR: Corner-to-corner diagonal paper peel with a
     * folded-back curled paper underside flap, deep curl shadow, and deckled white edge.
     */
    private fun drawDiagonalPaperPeel(
        canvas: Canvas,
        width: Int,
        height: Int,
        t: Float,
        fadeAlpha: Int,
        accentHex: Int,
        unit: Float,
        seed: Int
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        // Diagonal sweep parameter: starts covering top-left→bottom-right, peels off toward bottom-right
        val sweep = t * 1.35f
        val xTop = w * (sweep * 1.15f)
        val yLeft = h * (sweep * 1.15f)

        val steps = 26
        val amp = 14f * unit
        val seamX = FloatArray(steps + 1)
        val seamY = FloatArray(steps + 1)
        for (i in 0..steps) {
            val f = i.toFloat() / steps
            val bx = xTop * (1f - f)
            val by = yLeft * f
            val jag = jaggedOffset(i, seed + 53, amp)
            // Normal to diagonal roughly (+0.7, +0.7)
            seamX[i] = bx + jag * 0.707f
            seamY[i] = by + jag * 0.707f
        }

        // Remaining unpeeled paper sheet (bottom-right side of diagonal)
        val sheetPath = Path().apply {
            moveTo(seamX[0], seamY[0])
            for (i in 1..steps) lineTo(seamX[i], seamY[i])
            lineTo(-40f * unit, h + 40f * unit)
            lineTo(w + 40f * unit, h + 40f * unit)
            lineTo(w + 40f * unit, -40f * unit)
            close()
        }

        val seamPath = Path().apply {
            moveTo(seamX[0], seamY[0])
            for (i in 1..steps) lineTo(seamX[i], seamY[i])
        }

        // Cast shadow under the curled tear seam
        canvas.save()
        canvas.translate(-10f * unit, -10f * unit)
        canvas.drawPath(seamPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.45f).toInt(), 8, 6, 4)
            style = Paint.Style.STROKE
            strokeWidth = 24f * unit
            strokeJoin = Paint.Join.ROUND
        })
        canvas.restore()

        // White pulp edge
        canvas.drawPath(seamPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 253, 250, 243)
            style = Paint.Style.STROKE
            strokeWidth = 12f * unit
            strokeJoin = Paint.Join.ROUND
        })

        // Paper sheet fill
        canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 232, 222, 200)
            style = Paint.Style.FILL
        })
        canvas.save()
        canvas.clipPath(sheetPath)
        drawPaperTextureDetails(canvas, w, h, fadeAlpha, unit, seed + 9)
        canvas.restore()

        // Folded-back curled underside paper strip along the diagonal tear!
        val curlDepth = (44f + 26f * sin(t * PI).toFloat()) * unit
        val curlPath = Path().apply {
            moveTo(seamX[0], seamY[0])
            for (i in 1..steps) lineTo(seamX[i], seamY[i])
            for (i in steps downTo 0) {
                lineTo(seamX[i] + curlDepth * 0.72f, seamY[i] + curlDepth * 0.72f)
            }
            close()
        }
        val curlGrad = LinearGradient(
            seamX[steps / 2], seamY[steps / 2],
            seamX[steps / 2] + curlDepth, seamY[steps / 2] + curlDepth,
            intArrayOf(
                Color.argb(fadeAlpha, 252, 248, 238),
                Color.argb(fadeAlpha, 210, 196, 170),
                Color.argb((fadeAlpha * 0.85f).toInt(), 168, 152, 126)
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(curlPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = curlGrad
            style = Paint.Style.FILL
        })
    }

    /**
     * Reusable hero-card torn paper unfold overlay for MotionPreset.TORN_PAPER_REVEAL.
     * Draws a crisp stop-motion white paper crease flash & deckled outer paper edge
     * right as the subject unfolds onto the desk.
     */
    fun drawHeroTornRevealAccent(
        canvas: Canvas,
        halfW: Float,
        halfH: Float,
        elapsedMs: Long,
        unit: Float,
        seed: Int
    ) {
        if (elapsedMs < 0L || elapsedMs > 540L) return
        val rawT = (elapsedMs / 540f).coerceIn(0f, 1f)
        val t = stopMotionEase(rawT, steps = 5)
        val alpha = ((1f - t) * 210f).toInt().coerceIn(0, 210)
        if (alpha <= 6) return

        // Diagonal paper-fold crease lines fading out as the hero card flattens
        val creaseP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.75f).toInt(), 255, 252, 244)
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * unit
        }
        val shadowCreaseP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.32f).toInt(), 20, 16, 12)
            style = Paint.Style.STROKE
            strokeWidth = 6f * unit
        }
        canvas.drawLine(-halfW, -halfH * 0.25f, halfW, halfH * 0.35f, shadowCreaseP)
        canvas.drawLine(-halfW, -halfH * 0.25f, halfW, halfH * 0.35f, creaseP)
        canvas.drawLine(-halfW * 0.15f, -halfH, halfW * 0.20f, halfH, shadowCreaseP)
        canvas.drawLine(-halfW * 0.15f, -halfH, halfW * 0.20f, halfH, creaseP)

        // Tiny flying paper fiber specks around the newly torn hero card
        val speckP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, 252, 248, 238)
        }
        for (k in 0 until 6) {
            val angle = (k * 60f + (seed * 23) % 45) * (PI.toFloat() / 180f)
            val dist = (0.85f + t * 0.32f) * max(halfW, halfH)
            val sx = cos(angle) * dist
            val sy = sin(angle) * dist
            val rw = (6f + (k % 3) * 3f) * unit
            val rh = (3.5f + (k % 2) * 2.5f) * unit
            canvas.save()
            canvas.rotate(k * 37f + t * 65f, sx, sy)
            canvas.drawRect(sx - rw, sy - rh, sx + rw, sy + rh, speckP)
            canvas.restore()
        }
    }

    private fun drawPaperTextureDetails(
        canvas: Canvas,
        w: Float,
        h: Float,
        fadeAlpha: Int,
        unit: Float,
        seed: Int
    ) {
        // Subtle archival horizontal grain lines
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
        // 2 diagonal physical paper-fold crease highlights
        val creaseLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.22f).toInt(), 255, 252, 246)
            strokeWidth = 3f * unit
        }
        val creaseDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.10f).toInt(), 65, 52, 38)
            strokeWidth = 4f * unit
        }
        val off = ((seed * 97) % 100) / 100f
        canvas.drawLine(w * (0.15f + off * 0.25f), 0f, w * (0.65f - off * 0.2f), h, creaseDark)
        canvas.drawLine(w * (0.15f + off * 0.25f) + 3f * unit, 0f, w * (0.65f - off * 0.2f) + 3f * unit, h, creaseLight)
    }

    private fun drawFlyingPaperScraps(
        canvas: Canvas,
        seamX: Float,
        h: Float,
        t: Float,
        fadeAlpha: Int,
        unit: Float,
        seed: Int,
        count: Int
    ) {
        if (t !in 0.06f..0.92f) return
        val scrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.92f).toInt(), 252, 248, 238)
        }
        val kraftScrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.88f).toInt(), 218, 202, 174)
        }
        for (k in 0 until count) {
            val dir = if ((k + seed) % 2 == 0) -1f else 1f
            val sx = seamX + dir * (16f * unit + t * (64f + k * 14f) * unit)
            val sy = h * ((k + 0.7f) / (count + 0.5f)) + t * (24f * unit)
            val sw = (6f + (k % 3) * 3.5f) * unit
            val sh = (3.5f + (k % 2) * 3f) * unit
            canvas.save()
            canvas.rotate(dir * (20f + t * 125f + k * 23f), sx, sy)
            canvas.drawRect(sx - sw, sy - sh, sx + sw, sy + sh, if (k % 3 == 0) kraftScrapPaint else scrapPaint)
            canvas.restore()
        }
    }
}
