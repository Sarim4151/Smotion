package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/**
 * Screen-Aware Non-Overlapping Layout Engine for Smotion (9:16 Shorts & 16:9 YouTube).
 * Divides every frame into strict disjoint zones (Header, Headline, Dynamic Middle Stage,
 * Source Citation, and Synced Captions) and splits the Middle Stage cleanly among all active
 * visual modules so elements NEVER pile on top of each other or clip outside screen boundaries.
 */
object FrameLayoutEngine {

    enum class SlotType {
        HERO,
        DIAGRAM,
        BOARD,
        OVERLAY
    }

    data class FrameLayout(
        val marginX: Float,
        val headerTop: Float,
        val headerBaselineY: Float,
        val headlineCenterY: Float,
        val stageRect: RectF,
        val citationBaselineY: Float,
        val captionBaselineY: Float,
        val slots: Map<SlotType, RectF>
    )

    fun compute(
        width: Int,
        height: Int,
        unit: Float,
        showHeadline: Boolean,
        showCaptions: Boolean,
        hasCitation: Boolean,
        activeSlots: List<SlotType>
    ): FrameLayout {
        val isPortrait = height > width
        // v10.33 YouTube Shorts 9:16 safe-zone padding: keeps right edge clear of Like/Comment/Share rail
        val marginX = (if (isPortrait) 64f else 64f) * unit
        val gap = (if (isPortrait) 22f else 24f) * unit

        // 1. Header zone (top safe margin)
        val headerTop = height * (if (isPortrait) 0.042f else 0.042f)
        val headerBaselineY = headerTop + 46f * unit
        val headerBottom = headerBaselineY + 14f * unit

        // 2. Headline zone (strictly below header)
        val headlineHeight = if (showHeadline) (if (isPortrait) 88f else 78f) * unit else 0f
        val headlineCenterY = headerBottom + headlineHeight * 0.56f
        val stageTop = headerBottom + headlineHeight + (if (showHeadline) 22f else 14f) * unit

        // 3. Bottom Captions + Citation zone (v10.33: lifted above YouTube Shorts 22% bottom title/audio UI in 9:16)
        val captionBaselineY = height * (if (isPortrait) 0.770f else 0.905f)
        val captionTop = if (showCaptions) captionBaselineY - 58f * unit else height - 36f * unit
        val citationBaselineY = captionTop - 16f * unit
        val citationTop = if (hasCitation) citationBaselineY - 30f * unit else captionTop
        val stageBottom = (citationTop - 18f * unit).coerceAtLeast(stageTop + 140f * unit)

        val stageRect = RectF(marginX, stageTop, width - marginX, stageBottom)
        val slots = allocateStageSlots(stageRect, activeSlots, isPortrait, gap)

        return FrameLayout(
            marginX = marginX,
            headerTop = headerTop,
            headerBaselineY = headerBaselineY,
            headlineCenterY = headlineCenterY,
            stageRect = stageRect,
            citationBaselineY = citationBaselineY,
            captionBaselineY = captionBaselineY,
            slots = slots
        )
    }

    private fun allocateStageSlots(
        stage: RectF,
        active: List<SlotType>,
        isPortrait: Boolean,
        gap: Float
    ): Map<SlotType, RectF> {
        if (active.isEmpty()) return emptyMap()
        val result = LinkedHashMap<SlotType, RectF>()
        val w = stage.width()
        val h = stage.height()

        when (active.size) {
            1 -> {
                // Single active module: centered with balanced vertical padding
                val maxH = if (isPortrait) h * 0.72f else h * 0.92f
                val top = stage.centerY() - maxH / 2f
                result[active[0]] = RectF(stage.left, top, stage.right, top + maxH)
            }
            2 -> {
                if (isPortrait) {
                    // Clean vertical 50/50 split with gap
                    val h1 = (h - gap) * 0.50f
                    val h2 = (h - gap) - h1
                    result[active[0]] = RectF(stage.left, stage.top, stage.right, stage.top + h1)
                    result[active[1]] = RectF(stage.left, stage.top + h1 + gap, stage.right, stage.top + h1 + gap + h2)
                } else {
                    // Clean horizontal side-by-side 50/50 split with gap
                    val w1 = (w - gap) * 0.50f
                    val w2 = (w - gap) - w1
                    result[active[0]] = RectF(stage.left, stage.top, stage.left + w1, stage.bottom)
                    result[active[1]] = RectF(stage.left + w1 + gap, stage.top, stage.left + w1 + gap + w2, stage.bottom)
                }
            }
            3 -> {
                if (isPortrait) {
                    // 3 clean vertical bands (36% / 36% / 28%)
                    val usableH = h - gap * 2f
                    val h0 = usableH * 0.36f
                    val h1 = usableH * 0.36f
                    val h2 = usableH - h0 - h1
                    result[active[0]] = RectF(stage.left, stage.top, stage.right, stage.top + h0)
                    result[active[1]] = RectF(stage.left, stage.top + h0 + gap, stage.right, stage.top + h0 + gap + h1)
                    val t2 = stage.top + h0 + gap + h1 + gap
                    result[active[2]] = RectF(stage.left, t2, stage.right, t2 + h2)
                } else {
                    // Landscape: top-left + top-right (62% height), bottom full-width strip (38% height)
                    val topH = (h - gap) * 0.62f
                    val botH = (h - gap) - topH
                    val halfW = (w - gap) * 0.50f
                    result[active[0]] = RectF(stage.left, stage.top, stage.left + halfW, stage.top + topH)
                    result[active[1]] = RectF(stage.left + halfW + gap, stage.top, stage.right, stage.top + topH)
                    result[active[2]] = RectF(stage.left, stage.top + topH + gap, stage.right, stage.bottom)
                }
            }
            else -> {
                // 4+ modules: 4-band vertical stack in portrait, 2x2 grid in landscape
                val capped = active.take(4)
                if (isPortrait) {
                    val bandH = (h - gap * (capped.size - 1)) / capped.size.toFloat()
                    capped.forEachIndexed { i, slot ->
                        val top = stage.top + i * (bandH + gap)
                        result[slot] = RectF(stage.left, top, stage.right, top + bandH)
                    }
                } else {
                    val halfW = (w - gap) * 0.50f
                    val halfH = (h - gap) * 0.50f
                    result[capped[0]] = RectF(stage.left, stage.top, stage.left + halfW, stage.top + halfH)
                    result[capped[1]] = RectF(stage.left + halfW + gap, stage.top, stage.right, stage.top + halfH)
                    result[capped[2]] = RectF(stage.left, stage.top + halfH + gap, stage.left + halfW, stage.bottom)
                    result[capped[3]] = RectF(stage.left + halfW + gap, stage.top + halfH + gap, stage.right, stage.bottom)
                }
            }
        }
        return result
    }

    /**
     * Auto-scales paint.textSize down until `text` fits comfortably inside `maxWidth`
     * (never below `minSize`). Prevents ANY text from ever clipping off screen edges.
     */
    fun fitTextSize(paint: Paint, text: String, maxWidth: Float, idealSize: Float, minSize: Float): Float {
        if (text.isEmpty() || maxWidth <= 10f) return minSize
        var size = idealSize
        paint.textSize = size
        val measured = paint.measureText(text)
        if (measured > maxWidth) {
            size = max(minSize, idealSize * (maxWidth / measured) * 0.96f)
            paint.textSize = size
        }
        return size
    }

    /**
     * Truncates text with an ellipsis if it still exceeds `maxWidth` even at `minSize`.
     */
    fun ellipsizeToFit(paint: Paint, text: String, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, max(1, end)) + "…"
    }

    /**
     * Computes a compact local scale factor so inner card padding/strokes shrink gracefully
     * when a card is placed inside a smaller split slot.
     */
    fun slotScale(bounds: RectF, unit: Float): Float {
        val refW = 860f * unit
        val refH = 340f * unit
        return min(1.0f, min(bounds.width() / max(1f, refW), bounds.height() / max(1f, refH))).coerceIn(0.55f, 1.0f)
    }

    /**
     * Universal 1-to-2 line word-safe centered text helper for cards, callouts, and labels.
     * Wraps cleanly on word boundaries before shrinking font size so phrases never slice mid-word.
     */
    fun drawWrappedCenteredText(
        canvas: Canvas,
        text: String,
        cx: Float,
        centerY: Float,
        maxWidth: Float,
        paint: Paint,
        idealSize: Float,
        minSize: Float,
        maxLines: Int = 2
    ) {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || maxWidth <= 10f) return
        paint.textSize = idealSize
        val lines = mutableListOf<String>()
        if (maxLines <= 1 || paint.measureText(clean) <= maxWidth) {
            lines.add(clean)
        } else {
            val words = clean.split(' ')
            if (words.size <= 1) {
                lines.add(clean)
            } else {
                // Split into two balanced lines around the midpoint
                var bestIdx = words.size / 2
                var bestDiff = Int.MAX_VALUE
                for (i in 1 until words.size) {
                    val l1 = words.subList(0, i).joinToString(" ")
                    val l2 = words.subList(i, words.size).joinToString(" ")
                    val diff = kotlin.math.abs(l1.length - l2.length)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestIdx = i
                    }
                }
                lines.add(words.subList(0, bestIdx).joinToString(" "))
                lines.add(words.subList(bestIdx, words.size).joinToString(" "))
            }
        }
        val longest = lines.maxByOrNull { it.length } ?: clean
        fitTextSize(paint, longest, maxWidth, idealSize, minSize)
        val lineHeight = paint.textSize * 1.18f
        val fm = paint.fontMetrics
        val blockCenterOffset = -(fm.ascent + fm.descent) * 0.5f
        val startY = centerY - ((lines.size - 1) * lineHeight * 0.5f) + blockCenterOffset
        lines.forEachIndexed { idx, ln ->
            canvas.drawText(ellipsizeToFit(paint, ln, maxWidth), cx, startY + idx * lineHeight, paint)
        }
    }
}
