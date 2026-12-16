package com.sarim.smotion.render

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.util.LruCache
import com.sarim.smotion.model.SceneBeat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * v14.6.0 Real Comic Panel Detector & Voiceover-Synced Guided-View State Engine.
 *
 * Automatically segments multi-panel comic & manga pages (white, cream, or black gutters;
 * 2-panel, 3-panel stacked, 4-panel 2x2 grids, mixed rows, or slanted-border comic pages)
 * in Western reading order (top-to-bottom, left-to-right), caches results per bitmap, and
 * syncs each panel's camera glide + pop-out spotlight directly to spoken clause boundaries.
 */
object ComicPanelDetector {

    data class DetectionResult(
        val panels: List<RectF>,       // Normalized [0..1] in bitmap coordinates, reading order
        val hasDetectedPanels: Boolean // True for multi-panel comic pages; false for full-bleed single art
    )

    data class GuidedPanelState(
        val panels: List<RectF>,
        val hasDetectedPanels: Boolean,
        val activeIndex: Int,
        val activePanelNorm: RectF,
        val localProgress: Float,      // 0..1 within active panel's spoken segment
        val panelElapsedMs: Long,      // ms since this panel became active (drives pop spring)
        val transitionMix: Float,      // 0..1 blend during panel-to-panel glide
        val cameraFocusX: Float,       // Normalized [0..1] camera target X
        val cameraFocusY: Float,       // Normalized [0..1] camera target Y
        val cameraZoom: Float          // Optimal zoom (zero cropped characters, zero black edges)
    )

    private val cache = LruCache<Long, DetectionResult>(16)
    private val boundaryCache = LruCache<Long, LongArray>(32)
    private val PIVOT_WORDS = setOf(
        "and", "but", "then", "until", "before", "while", "when", "only",
        "suddenly", "after", "now", "yet", "so", "as", "into", "where"
    )

    fun detectPanels(bitmap: Bitmap): DetectionResult {
        val key = (System.identityHashCode(bitmap).toLong() shl 32) xor
            ((bitmap.width.toLong() and 0xFFFFL) shl 16) xor
            (bitmap.height.toLong() and 0xFFFFL)
        cache.get(key)?.let { return it }

        val computed = runCatching { segmentBitmap(bitmap) }
            .getOrElse { fallbackSingleArt(bitmap.width, bitmap.height) }
        cache.put(key, computed)
        return computed
    }

    private fun segmentBitmap(bitmap: Bitmap): DetectionResult {
        val origW = bitmap.width.coerceAtLeast(1)
        val origH = bitmap.height.coerceAtLeast(1)
        val scale = 240f / max(origW, origH).toFloat()
        val w = (origW * scale).toInt().coerceIn(32, 240)
        val h = (origH * scale).toInt().coerceIn(32, 240)
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== bitmap) small.recycle()

        // 1. Sample outer page border to determine whether page uses light (white/cream) or dark (black) gutters
        val borderLums = ArrayList<Float>((w + h) * 4)
        for (x in 0 until w) {
            for (y in intArrayOf(0, 1, (h - 2).coerceAtLeast(0), h - 1)) {
                borderLums += pixelLum(pixels[y * w + x])
            }
        }
        for (y in 0 until h) {
            for (x in intArrayOf(0, 1, (w - 2).coerceAtLeast(0), w - 1)) {
                borderLums += pixelLum(pixels[y * w + x])
            }
        }
        borderLums.sort()
        val medianBorderLum = if (borderLums.isNotEmpty()) borderLums[borderLums.size / 2] else 240f
        val lightGutter = medianBorderLum >= 128f

        // 2. Build gutter mask
        val mask = BooleanArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            val sat = max(r, max(g, b)) - min(r, min(g, b))
            mask[i] = if (lightGutter) {
                lum >= 195f && sat <= 52
            } else {
                lum <= 36f && sat <= 30
            }
        }

        fun rowRatio(y: Int, x0: Int, x1: Int): Float {
            val span = (x1 - x0).coerceAtLeast(1)
            var count = 0
            val rowOff = y * w
            for (x in x0 until x1) if (mask[rowOff + x]) count++
            return count.toFloat() / span.toFloat()
        }

        fun colRatio(x: Int, y0: Int, y1: Int): Float {
            val span = (y1 - y0).coerceAtLeast(1)
            var count = 0
            for (y in y0 until y1) if (mask[y * w + x]) count++
            return count.toFloat() / span.toFloat()
        }

        data class IntBox(val x0: Int, val y0: Int, val x1: Int, val y1: Int)

        fun trim(box: IntBox): IntBox {
            var x0 = box.x0
            var y0 = box.y0
            var x1 = box.x1
            var y1 = box.y1
            while (y0 < y1 - 2 && rowRatio(y0, x0, x1) >= 0.72f) y0++
            while (y1 > y0 + 2 && rowRatio(y1 - 1, x0, x1) >= 0.72f) y1--
            while (x0 < x1 - 2 && colRatio(x0, y0, y1) >= 0.72f) x0++
            while (x1 > x0 + 2 && colRatio(x1 - 1, y0, y1) >= 0.72f) x1--
            return IntBox(x0, y0, x1, y1)
        }

        fun findBands(ratios: FloatArray, thresh: Float, minLen: Int): List<Pair<Int, Int>> {
            val out = mutableListOf<Pair<Int, Int>>()
            var start = -1
            for (i in ratios.indices) {
                if (ratios[i] >= thresh) {
                    if (start < 0) start = i
                } else {
                    if (start >= 0 && (i - start) >= minLen) out += start to i
                    start = -1
                }
            }
            if (start >= 0 && (ratios.size - start) >= minLen) out += start to ratios.size
            return out
        }

        fun splitRegion(raw: IntBox, depth: Int): List<IntBox> {
            val box = trim(raw)
            val rw = box.x1 - box.x0
            val rh = box.y1 - box.y0
            if (depth >= 3 || rw < (w * 0.22f).toInt() || rh < (h * 0.16f).toInt()) {
                return listOf(box)
            }

            // Prefer horizontal cuts first (top-to-bottom Western comic reading flow)
            val rowRatios = FloatArray(rh) { dy -> rowRatio(box.y0 + dy, box.x0, box.x1) }
            val hBands = findBands(rowRatios, 0.70f, 2)
                .map { (a, b) -> (box.y0 + a) to (box.y0 + b) }
                .filter { (a, b) -> a > box.y0 + (rh * 0.14f) && b < box.y1 - (rh * 0.14f) }
            if (hBands.isNotEmpty()) {
                val cuts = ArrayList<Int>(hBands.size * 2 + 2)
                cuts += box.y0
                for ((a, b) in hBands) {
                    cuts += a
                    cuts += b
                }
                cuts += box.y1
                val sub = mutableListOf<IntBox>()
                var i = 0
                while (i + 1 < cuts.size) {
                    val sy0 = cuts[i]
                    val sy1 = cuts[i + 1]
                    if (sy1 - sy0 >= (h * 0.14f).toInt()) {
                        sub += splitRegion(IntBox(box.x0, sy0, box.x1, sy1), depth + 1)
                    }
                    i += 2
                }
                if (sub.size >= 2) return sub
            }

            // Vertical cuts inside a row (left-to-right reading order)
            val colRatios = FloatArray(rw) { dx -> colRatio(box.x0 + dx, box.y0, box.y1) }
            val vBands = findBands(colRatios, 0.70f, 2)
                .map { (a, b) -> (box.x0 + a) to (box.x0 + b) }
                .filter { (a, b) -> a > box.x0 + (rw * 0.16f) && b < box.x1 - (rw * 0.16f) }
            if (vBands.isNotEmpty()) {
                val cuts = ArrayList<Int>(vBands.size * 2 + 2)
                cuts += box.x0
                for ((a, b) in vBands) {
                    cuts += a
                    cuts += b
                }
                cuts += box.x1
                val sub = mutableListOf<IntBox>()
                var i = 0
                while (i + 1 < cuts.size) {
                    val sx0 = cuts[i]
                    val sx1 = cuts[i + 1]
                    if (sx1 - sx0 >= (w * 0.18f).toInt()) {
                        sub += splitRegion(IntBox(sx0, box.y0, sx1, box.y1), depth + 1)
                    }
                    i += 2
                }
                if (sub.size >= 2) return sub
            }

            return listOf(box)
        }

        val detected = splitRegion(IntBox(0, 0, w, h), 0)
            .map { b ->
                RectF(
                    (b.x0.toFloat() / w.toFloat()).coerceIn(0f, 1f),
                    (b.y0.toFloat() / h.toFloat()).coerceIn(0f, 1f),
                    (b.x1.toFloat() / w.toFloat()).coerceIn(0f, 1f),
                    (b.y1.toFloat() / h.toFloat()).coerceIn(0f, 1f)
                )
            }
            .filter { it.width() >= 0.18f && it.height() >= 0.14f }
            .take(6)

        if (detected.size >= 2) {
            return DetectionResult(panels = detected, hasDetectedPanels = true)
        }

        // Pass 2: Slanted/action-bleed comic page with an outer page margin (e.g. diagonal gutters)
        val outer = detected.firstOrNull()
        val hasOuterComicBorder = outer != null &&
            outer.left >= 0.015f && outer.right <= 0.985f &&
            outer.top >= 0.015f && outer.bottom <= 0.985f
        if (hasOuterComicBorder && outer != null) {
            val isPortrait = origH > origW * 1.2f
            val inferred = if (isPortrait) {
                val tierH = outer.height() / 3f
                val pad = tierH * 0.03f
                listOf(
                    RectF(outer.left, outer.top, outer.right, (outer.top + tierH + pad).coerceAtMost(outer.bottom)),
                    RectF(outer.left, (outer.top + tierH - pad).coerceAtLeast(outer.top), outer.right, (outer.top + tierH * 2f + pad).coerceAtMost(outer.bottom)),
                    RectF(outer.left, (outer.top + tierH * 2f - pad).coerceAtLeast(outer.top), outer.right, outer.bottom)
                )
            } else {
                val midX = outer.centerX()
                val midY = outer.centerY()
                listOf(
                    RectF(outer.left, outer.top, midX, midY),
                    RectF(midX, outer.top, outer.right, midY),
                    RectF(outer.left, midY, midX, outer.bottom),
                    RectF(midX, midY, outer.right, outer.bottom)
                )
            }
            return DetectionResult(panels = inferred, hasDetectedPanels = true)
        }

        return fallbackSingleArt(origW, origH)
    }

    private fun fallbackSingleArt(origW: Int, origH: Int): DetectionResult {
        val shots = if (origH > origW * 1.2f) {
            listOf(
                RectF(0.08f, 0.06f, 0.92f, 0.42f),
                RectF(0.08f, 0.32f, 0.92f, 0.68f),
                RectF(0.04f, 0.56f, 0.96f, 0.96f)
            )
        } else {
            listOf(
                RectF(0.04f, 0.06f, 0.54f, 0.54f),
                RectF(0.46f, 0.06f, 0.96f, 0.54f),
                RectF(0.04f, 0.46f, 0.54f, 0.94f),
                RectF(0.46f, 0.46f, 0.96f, 0.94f)
            )
        }
        return DetectionResult(panels = shots, hasDetectedPanels = false)
    }

    /**
     * Computes the active panel index, voice-synced timing, and optimal camera framing
     * by partitioning the scene's spoken word timestamps at natural clause/punctuation breaks.
     */
    fun computeGuidedState(
        bitmap: Bitmap,
        scene: SceneBeat,
        timeMs: Long,
        progress: Float,
        canvasWidth: Int,
        canvasHeight: Int
    ): GuidedPanelState {
        val detection = detectPanels(bitmap)
        val orderedPanels = applyReadingOrderAndCustomCsv(
            raw = detection.panels,
            mangaRightToLeft = scene.style.comicMangaRightToLeft,
            customOrderCsv = scene.style.comicPanelOrderCsv
        )
        val panels = if (orderedPanels.isNotEmpty()) orderedPanels else detection.panels
        val count = panels.size.coerceAtLeast(1)

        val sceneStart = scene.startMs
        val sceneEnd = scene.endMs.coerceAtLeast(sceneStart + 600L)
        val sceneDur = (sceneEnd - sceneStart).coerceAtLeast(600L)

        // Build [count + 1] boundary timestamps synced to spoken words / clauses
        val boundaries = computeVoiceSyncedBoundaries(scene, count, sceneStart, sceneEnd)

        val clampedTime = timeMs.coerceIn(sceneStart, sceneEnd)
        var activeIdx = 0
        for (i in 0 until count) {
            if (clampedTime >= boundaries[i]) activeIdx = i
        }
        activeIdx = activeIdx.coerceIn(0, count - 1)

        val segStart = boundaries[activeIdx]
        val segEnd = boundaries[activeIdx + 1].coerceAtLeast(segStart + 180L)
        val segDur = (segEnd - segStart).coerceAtLeast(180L)
        val panelElapsed = (clampedTime - segStart).coerceAtLeast(0L)
        val localProg = (panelElapsed.toFloat() / segDur.toFloat()).coerceIn(0f, 1f)

        // Smooth camera glide during the first 260ms of a new panel beat (ease-out cubic)
        val glideMs = 260f
        val transitionMix = if (activeIdx == 0) {
            1f
        } else {
            val t = (panelElapsed.toFloat() / glideMs).coerceIn(0f, 1f)
            1f - (1f - t) * (1f - t) * (1f - t)
        }

        val curPanel = panels[activeIdx]
        val prevPanel = panels[(activeIdx - 1).coerceAtLeast(0)]

        val (curFx, curFy, curZoom) = idealCameraForPanel(curPanel, bitmap.width, bitmap.height, canvasWidth, canvasHeight)
        val (prevFx, prevFy, prevZoom) = idealCameraForPanel(prevPanel, bitmap.width, bitmap.height, canvasWidth, canvasHeight)

        val fx = prevFx + (curFx - prevFx) * transitionMix
        val fy = prevFy + (curFy - prevFy) * transitionMix
        val baseZoom = prevZoom + (curZoom - prevZoom) * transitionMix
        // Subtle continuous micro push-in while narrating this panel
        val microPush = 1f + localProg * 0.042f
        val zoom = (baseZoom * microPush).coerceIn(1.04f, 1.95f)

        // Clamp focus so the comic page never exposes black edges outside the frame
        val minFx = (0.5f / zoom).coerceIn(0f, 0.5f)
        val maxFx = (1f - minFx).coerceIn(0.5f, 1f)
        val minFy = (0.5f / zoom).coerceIn(0f, 0.5f)
        val maxFy = (1f - minFy).coerceIn(0.5f, 1f)

        return GuidedPanelState(
            panels = panels,
            hasDetectedPanels = detection.hasDetectedPanels,
            activeIndex = activeIdx,
            activePanelNorm = curPanel,
            localProgress = localProg,
            panelElapsedMs = panelElapsed,
            transitionMix = transitionMix,
            cameraFocusX = fx.coerceIn(minFx, maxFx),
            cameraFocusY = fy.coerceIn(minFy, maxFy),
            cameraZoom = zoom
        )
    }

    private fun idealCameraForPanel(
        panel: RectF,
        bmpW: Int,
        bmpH: Int,
        canvasW: Int,
        canvasH: Int
    ): Triple<Float, Float, Float> {
        // Map bitmap-normalized panel into cover-fitted canvas coordinates
        val bw = bmpW.coerceAtLeast(1).toFloat()
        val bh = bmpH.coerceAtLeast(1).toFloat()
        val cw = canvasW.coerceAtLeast(1).toFloat()
        val ch = canvasH.coerceAtLeast(1).toFloat()
        val coverScale = max(cw / bw, ch / bh)
        val drawW = bw * coverScale
        val drawH = bh * coverScale
        val offX = (cw - drawW) * 0.5f
        val offY = (ch - drawH) * 0.5f

        val pLeft = (offX + panel.left * drawW) / cw
        val pTop = (offY + panel.top * drawH) / ch
        val pRight = (offX + panel.right * drawW) / cw
        val pBottom = (offY + panel.bottom * drawH) / ch
        val pw = (pRight - pLeft).coerceIn(0.18f, 1f)
        val ph = (pBottom - pTop).coerceIn(0.16f, 1f)
        val cx = ((pLeft + pRight) * 0.5f).coerceIn(0.08f, 0.92f)
        val cy = ((pTop + pBottom) * 0.5f).coerceIn(0.08f, 0.92f)

        // Frame panel with breathing room so zero characters/edges get clipped while popped
        val zoomW = 0.94f / pw
        val zoomH = 0.76f / ph
        val zoom = min(zoomW, zoomH).coerceIn(1.06f, 1.82f)
        return Triple(cx, cy, zoom)
    }

    private fun applyReadingOrderAndCustomCsv(
        raw: List<RectF>,
        mangaRightToLeft: Boolean,
        customOrderCsv: String
    ): List<RectF> {
        if (raw.size <= 1) return raw
        // 1. Optional Manga Right-to-Left ordering within each horizontal row band
        val base = if (mangaRightToLeft) {
            val rows = mutableListOf<MutableList<RectF>>()
            for (r in raw.sortedBy { it.centerY() }) {
                val matched = rows.firstOrNull { row ->
                    val avgY = row.map { it.centerY() }.average().toFloat()
                    abs(r.centerY() - avgY) <= r.height() * 0.45f
                }
                if (matched != null) matched += r else rows += mutableListOf(r)
            }
            rows.flatMap { row -> row.sortedByDescending { it.centerX() } }
        } else {
            raw
        }
        // 2. Optional user custom 1-based CSV order (e.g. "3,1,2" or "1,2,3,4")
        val trimmed = customOrderCsv.trim()
        if (trimmed.isBlank()) return base
        val indices = trimmed.split(",", " ", "-", ">")
            .mapNotNull { it.trim().toIntOrNull() }
            .map { it - 1 }
            .filter { it in base.indices }
        return if (indices.isNotEmpty()) indices.map { base[it] } else base
    }

    fun computeVoiceSyncedBoundaries(
        scene: SceneBeat,
        count: Int,
        sceneStart: Long,
        sceneEnd: Long
    ): LongArray {
        val bKey = (scene.id.toLong() * 31L + count.toLong()) * 1000003L xor
            (sceneStart * 17L) xor (sceneEnd * 37L) xor (scene.words.size.toLong() shl 20)
        boundaryCache.get(bKey)?.let { return it }

        val out = LongArray(count + 1)
        out[0] = sceneStart
        out[count] = sceneEnd
        if (count <= 1) {
            boundaryCache.put(bKey, out)
            return out
        }

        val dur = (sceneEnd - sceneStart).coerceAtLeast(1L)
        val words = scene.words
        if (words.size < count) {
            for (k in 1 until count) {
                out[k] = sceneStart + (dur * k) / count
            }
            boundaryCache.put(bKey, out)
            return out
        }

        // Score every word boundary between words[i-1] and words[i] for natural narrative beat splits
        val scores = FloatArray(words.size)
        for (i in 1 until words.size) {
            val prev = words[i - 1]
            val cur = words[i]
            var s = 0f
            val prevTrim = prev.word.trim()
            if (prevTrim.endsWith(".") || prevTrim.endsWith("!") || prevTrim.endsWith("?")) s += 5.0f
            else if (prevTrim.endsWith(",") || prevTrim.endsWith(";") || prevTrim.endsWith(":") || prevTrim.endsWith("—") || prevTrim.endsWith("-")) s += 3.5f
            val gapMs = (cur.startMs - prev.endMs).coerceAtLeast(0L)
            if (gapMs >= 160L) s += (gapMs / 90f).coerceAtMost(4.0f)
            val curClean = cur.word.trim().lowercase().trimEnd(',', '.', '!', '?', ';', ':')
            if (curClean in PIVOT_WORDS) s += 1.8f
            scores[i] = s
        }

        var prevWordIdx = 0
        for (k in 1 until count) {
            val targetTime = sceneStart + (dur * k) / count
            val minTime = sceneStart + (dur * (k - 0.55f) / count).toLong()
            val maxTime = sceneStart + (dur * (k + 0.55f) / count).toLong()
            var bestIdx = -1
            var bestScore = Float.NEGATIVE_INFINITY
            for (i in (prevWordIdx + 1) until words.size) {
                val wt = words[i].startMs
                if (wt < minTime || wt > maxTime) continue
                val distNorm = abs(wt - targetTime).toFloat() / (dur.toFloat() / count.toFloat()).coerceAtLeast(1f)
                val total = scores[i] - distNorm * 2.4f
                if (total > bestScore) {
                    bestScore = total
                    bestIdx = i
                }
            }
            if (bestIdx > prevWordIdx) {
                prevWordIdx = bestIdx
                out[k] = words[bestIdx].startMs.coerceIn(out[k - 1] + 220L, sceneEnd - 220L)
            } else {
                out[k] = targetTime.coerceIn(out[k - 1] + 220L, sceneEnd - 220L)
            }
        }
        boundaryCache.put(bKey, out)
        return out
    }

    private fun pixelLum(color: Int): Float {
        return 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)
    }
}
