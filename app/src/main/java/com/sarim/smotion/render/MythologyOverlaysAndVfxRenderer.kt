package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v9.4 Mythology, Ancient Lore & Dark History Visualizers, Particles & VFX:
 * 100% pure hardware-accelerated Android Canvas (zero external downloads):
 * - 9 Mythology Overlays:
 *   MYTH_FAMILY_TREE, DEITY_LORE_CODEX, PROPHECY_SCROLL_REVEAL, MYTH_REALMS_MAP,
 *   MYTH_ARTIFACT_COMPARE, ANCIENT_ODYSSEY_MAP, MYTH_CONSTELLATION_SKY,
 *   ANCIENT_SCRIPT_MORPH, PARALLEL_MYTH_COMPARE
 * - 2 Mythology Particle Systems: TARTARUS_ASH_FOG, DIVINE_GOD_RAYS
 * - 2 Mythology VFX Overlays: SACRED_RUNE_HALO, BLOOD_MOON_ECLIPSE
 */
object MythologyOverlaysAndVfxRenderer {

    fun isMythologyOverlay(overlay: VoxGraphicOverlay): Boolean = when (overlay) {
        VoxGraphicOverlay.MYTH_FAMILY_TREE,
        VoxGraphicOverlay.DEITY_LORE_CODEX,
        VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL,
        VoxGraphicOverlay.MYTH_REALMS_MAP,
        VoxGraphicOverlay.MYTH_ARTIFACT_COMPARE,
        VoxGraphicOverlay.ANCIENT_ODYSSEY_MAP,
        VoxGraphicOverlay.MYTH_CONSTELLATION_SKY,
        VoxGraphicOverlay.ANCIENT_SCRIPT_MORPH,
        VoxGraphicOverlay.PARALLEL_MYTH_COMPARE -> true
        else -> false
    }

    // --- Mythology Particle Systems ---

    fun drawTartarusAshFog(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = elapsedMs / 1000f

        // Bottom obsidian mist bank
        val fog = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.58f, 0f, h,
                intArrayOf(Color.TRANSPARENT, Color.argb(125, 22, 10, 16), Color.argb(195, 10, 6, 12)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h * 0.55f, w, h, fog)

        // Rising dark crimson ash & embers
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 28) {
            val bx = ((i * 191 + 37) % 1000) / 1000f
            val speed = 0.08f + (i % 5) * 0.025f
            val yFrac = 1f - (((i * 0.17f) + t * speed) % 1f)
            val x = (bx + sin(t * 1.6f + i).toFloat() * 0.04f) * w
            val y = yFrac * h
            val r = (2.5f + (i % 4) * 1.4f) * unit
            val alpha = (yFrac * 180).toInt().coerceIn(25, 185)
            p.color = if (i % 3 == 0) Color.argb(alpha, 235, 68, 42) else Color.argb(alpha, 165, 148, 152)
            canvas.drawCircle(x, y, r, p)
        }
    }

    fun drawDivineGodRays(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val t = elapsedMs / 1000f
        val shimmer = 0.72f + 0.28f * sin(t * 1.8f).toFloat()

        for (i in 0 until 5) {
            val rayX = w * (0.12f + i * 0.18f) + sin(t * 0.6f + i).toFloat() * 18f * unit
            val rayW = (82f + (i % 3) * 34f) * unit
            val path = Path().apply {
                moveTo(rayX, 0f)
                lineTo(rayX + rayW, 0f)
                lineTo(rayX + rayW * 2.1f + w * 0.14f, h)
                lineTo(rayX + w * 0.08f, h)
                close()
            }
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rayX, 0f, rayX + w * 0.12f, h * 0.85f,
                    intArrayOf(
                        Color.argb((68 * shimmer).toInt(), 255, 224, 118),
                        Color.argb((28 * shimmer).toInt(), 255, 206, 86),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(path, rayPaint)
        }
    }

    // --- Mythology VFX Overlays ---

    fun drawSacredRuneHalo(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, unit: Float) {
        val cx = width * 0.5f
        val cy = height * 0.44f
        val rOuter = min(width, height) * 0.34f
        val rInner = rOuter * 0.84f
        val rotDeg = ((elapsedMs / 1000f) * 14f) % 360f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rotDeg)

        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(128, 255, 212, 92)
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * unit
        }
        canvas.drawCircle(0f, 0f, rOuter, ringP)
        canvas.drawCircle(0f, 0f, rInner, Paint(ringP).apply {
            pathEffect = DashPathEffect(floatArrayOf(14f * unit, 10f * unit), 0f)
        })

        // 12 sacred rune / mandala spokes around ring
        val runes = listOf("ᚠ", "ᚢ", "ᚦ", "ᚨ", "ᚱ", "ᚲ", "Ω", "Δ", "Ψ", "☉", "☽", "✦")
        val runeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(155, 255, 224, 120)
            textSize = (22f * unit).coerceIn(14f, 30f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val rMid = (rOuter + rInner) * 0.5f
        for (i in runes.indices) {
            val ang = (i * 30.0) * PI / 180.0
            val rx = cos(ang).toFloat() * rMid
            val ry = sin(ang).toFloat() * rMid + 7f * unit
            canvas.drawText(runes[i], rx, ry, runeP)
        }
        canvas.restore()
    }

    fun drawBloodMoonEclipse(canvas: Canvas, width: Int, height: Int, progress: Float, unit: Float) {
        val w = width.toFloat()
        val h = height.toFloat()

        // Crimson eclipse vignette
        val vig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.44f, max(w, h) * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(65, 145, 14, 22), Color.argb(175, 42, 4, 8)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, vig)

        // Glowing crimson eclipse corona top-right
        val mx = w * 0.84f
        val my = h * 0.16f
        val mr = min(w, h) * 0.068f
        canvas.drawCircle(mx, my, mr * 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                mx, my, mr * 1.45f,
                intArrayOf(Color.argb(195, 255, 58, 38), Color.TRANSPARENT),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        })
        canvas.drawCircle(mx, my, mr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 6, 10) })
    }

    // --- 9 Mythology Overlays ---

    fun drawOverlay(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        overlay: VoxGraphicOverlay,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float
    ) {
        when (overlay) {
            VoxGraphicOverlay.MYTH_FAMILY_TREE -> drawMythFamilyTree(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.DEITY_LORE_CODEX -> drawDeityLoreCodex(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL -> drawProphecyScrollReveal(canvas, bounds, scene, progress, unit)
            VoxGraphicOverlay.MYTH_REALMS_MAP -> drawMythRealmsMap(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.MYTH_ARTIFACT_COMPARE -> drawMythArtifactCompare(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.ANCIENT_ODYSSEY_MAP -> drawAncientOdysseyMap(canvas, bounds, scene, progress, unit)
            VoxGraphicOverlay.MYTH_CONSTELLATION_SKY -> drawMythConstellationSky(canvas, bounds, scene, elapsedMs, progress, unit)
            VoxGraphicOverlay.ANCIENT_SCRIPT_MORPH -> drawAncientScriptMorph(canvas, bounds, scene, progress, accentHex, unit)
            VoxGraphicOverlay.PARALLEL_MYTH_COMPARE -> drawParallelMythCompare(canvas, bounds, scene, progress, accentHex, unit)
            else -> Unit
        }
    }

    private fun drawStoneCard(canvas: Canvas, bounds: RectF, fill: Int, border: Int, unit: Float) {
        canvas.drawRoundRect(
            RectF(bounds.left + 8f * unit, bounds.top + 10f * unit, bounds.right + 8f * unit, bounds.bottom + 10f * unit),
            12f * unit, 12f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(105, 0, 0, 0) }
        )
        canvas.drawRoundRect(bounds, 12f * unit, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        canvas.drawRoundRect(bounds, 12f * unit, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * unit
        })
    }

    private fun drawMythFamilyTree(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(18, 15, 22), Color.rgb(218, 178, 72), unit)
        val spec = scene.graphicCalloutText.ifBlank { "Chaos > Titans > Zeus, Poseidon, Hades" }
        val tiers = spec.split(">").map { it.trim() }.filter { it.isNotBlank() }.take(3)
        val goldP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(240, 198, 78)
            strokeWidth = 3.5f * unit
        }
        val boxP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 28, 42) }
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 244, 220)
            textSize = (18f * unit).coerceIn(12f, 24f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val reveal = (progress * 1.6f).coerceIn(0f, 1f)
        val rowCount = max(1, tiers.size)
        val rowH = bounds.height() / (rowCount + 0.5f)
        val centers = mutableListOf<List<Pair<Float, Float>>>()

        tiers.forEachIndexed { rIdx, tier ->
            val nodes = tier.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(3)
            val y = bounds.top + 36f * unit + rIdx * rowH
            val rowPts = mutableListOf<Pair<Float, Float>>()
            nodes.forEachIndexed { nIdx, name ->
                val x = bounds.left + bounds.width() * ((nIdx + 1f) / (nodes.size + 1f))
                rowPts += (x to y)
            }
            centers += rowPts
        }

        // Draw gold connectors
        for (r in 0 until centers.size - 1) {
            if (reveal >= (r + 0.4f) / centers.size) {
                val parent = centers[r].first()
                for (child in centers[r + 1]) {
                    canvas.drawLine(parent.first, parent.second + 16f * unit, child.first, child.second - 16f * unit, goldP)
                }
            }
        }
        // Draw nodes
        tiers.forEachIndexed { rIdx, tier ->
            if (reveal >= rIdx.toFloat() / max(1, tiers.size)) {
                val nodes = tier.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(3)
                nodes.forEachIndexed { nIdx, name ->
                    val (nx, ny) = centers[rIdx][nIdx]
                    val nw = min(bounds.width() * 0.28f, 148f * unit)
                    val rect = RectF(nx - nw * 0.5f, ny - 18f * unit, nx + nw * 0.5f, ny + 18f * unit)
                    canvas.drawRoundRect(rect, 8f * unit, 8f * unit, boxP)
                    canvas.drawRoundRect(rect, 8f * unit, 8f * unit, Paint(goldP).apply { style = Paint.Style.STROKE; strokeWidth = 2f * unit })
                    canvas.drawText(FrameLayoutEngine.ellipsizeToFit(txtP, name, nw - 12f * unit), nx, ny + 6f * unit, txtP)
                }
            }
        }
    }

    private fun drawDeityLoreCodex(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(26, 22, 20), Color.rgb(214, 174, 68), unit)
        val pad = 22f * unit
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 218, 102)
            textSize = (28f * unit).coerceIn(17f, 36f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(235, 226, 206)
            textSize = (19f * unit).coerceIn(12f, 25f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        canvas.drawText("ANCIENT LORE CODEX", bounds.left + pad, bounds.top + 30f * unit, Paint(labelP).apply { color = accentHex })
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(titleP, scene.headline.ifBlank { "Mythic Deity" }, bounds.width() - pad * 2f), bounds.left + pad, bounds.top + 66f * unit, titleP)
        val details = scene.graphicCalloutText.ifBlank { "Realm: Underworld • Relic: Ancient Artifact" }.split("|", "•").map { it.trim() }.filter { it.isNotBlank() }
        details.take(3).forEachIndexed { idx, line ->
            if (progress >= idx * 0.18f) {
                canvas.drawText(
                    FrameLayoutEngine.ellipsizeToFit(labelP, "✦ $line", bounds.width() - pad * 2f),
                    bounds.left + pad,
                    bounds.top + 102f * unit + idx * 30f * unit,
                    labelP
                )
            }
        }
    }

    private fun drawProphecyScrollReveal(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, unit: Float) {
        val unroll = (progress * 2.2f).coerceIn(0.18f, 1f)
        val curW = bounds.width() * unroll
        val scrollRect = RectF(bounds.centerX() - curW * 0.5f, bounds.top + 8f * unit, bounds.centerX() + curW * 0.5f, bounds.bottom - 8f * unit)
        drawStoneCard(canvas, scrollRect, Color.rgb(242, 228, 194), Color.rgb(122, 78, 34), unit)

        // Wooden scroll rollers on left & right edges
        val rollerP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(92, 54, 24) }
        canvas.drawRoundRect(RectF(scrollRect.left - 8f * unit, scrollRect.top - 6f * unit, scrollRect.left + 8f * unit, scrollRect.bottom + 6f * unit), 6f * unit, 6f * unit, rollerP)
        canvas.drawRoundRect(RectF(scrollRect.right - 8f * unit, scrollRect.top - 6f * unit, scrollRect.right + 8f * unit, scrollRect.bottom + 6f * unit), 6f * unit, 6f * unit, rollerP)

        if (unroll > 0.45f) {
            val text = scene.graphicCalloutText.ifBlank { scene.line }
            val shownChars = (text.length * ((progress - 0.15f) * 1.4f).coerceIn(0f, 1f)).toInt()
            val shown = text.take(shownChars)
            val inkP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(58, 22, 16)
                textSize = (23f * unit).coerceIn(14f, 30f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(inkP, "“$shown”", scrollRect.width() - 40f * unit), scrollRect.centerX(), scrollRect.centerY() + 8f * unit, inkP)
        }
    }

    private fun drawMythRealmsMap(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(14, 16, 24), Color.rgb(196, 158, 62), unit)
        val realms = scene.graphicCalloutText.split("|", ">", ",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Mount Olympus", "Mortal Earth", "Underworld", "Tartarus Abyss") }
            .take(4)
        val rowH = (bounds.height() - 24f * unit) / realms.size
        val activeIdx = (progress * realms.size).toInt().coerceIn(0, realms.lastIndex)

        realms.forEachIndexed { idx, name ->
            val top = bounds.top + 12f * unit + idx * rowH
            val rect = RectF(bounds.left + 18f * unit, top + 4f * unit, bounds.right - 18f * unit, top + rowH - 4f * unit)
            val isActive = idx == activeIdx
            val fill = when {
                isActive -> Color.argb(185, 180, 44, 34)
                idx == 0 -> Color.argb(95, 220, 185, 78)
                idx == realms.lastIndex -> Color.argb(140, 45, 12, 22)
                else -> Color.argb(90, 48, 56, 74)
            }
            canvas.drawRoundRect(rect, 8f * unit, 8f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
            val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isActive) Color.WHITE else Color.rgb(220, 216, 206)
                textSize = (20f * unit).coerceIn(13f, 26f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            canvas.drawText(if (isActive) "▶ $name" else name, rect.left + 16f * unit, rect.centerY() + 7f * unit, txtP)
        }
    }

    private fun drawMythArtifactCompare(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(20, 16, 24), Color.rgb(222, 178, 66), unit)
        val parts = scene.graphicCalloutText.split("vs", "|", ignoreCase = true).map { it.trim() }
        val left = parts.getOrElse(0) { "Mjölnir" }
        val right = parts.getOrElse(1) { "Zeus's Thunderbolt" }
        val mid = bounds.centerX()

        val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (22f * unit).coerceIn(14f, 28f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val colW = bounds.width() * 0.40f
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(nameP, left, colW), (bounds.left + mid) * 0.5f, bounds.top + 48f * unit, nameP)
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(nameP, right, colW), (mid + bounds.right) * 0.5f, bounds.top + 48f * unit, nameP)

        // Glowing VS medallion
        canvas.drawCircle(mid, bounds.centerY(), 24f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(205, 42, 34) })
        canvas.drawText("VS", mid, bounds.centerY() + 8f * unit, Paint(nameP).apply { textSize = (20f * unit).coerceIn(13f, 24f) })

        // Animated mythic power bars
        val fillP = (progress * 1.5f).coerceIn(0f, 1f)
        val barY = bounds.bottom - 42f * unit
        val barW = bounds.width() * 0.34f
        canvas.drawRoundRect(RectF(bounds.left + 20f * unit, barY, bounds.left + 20f * unit + barW * 0.88f * fillP, barY + 14f * unit), 6f * unit, 6f * unit, Paint().apply { color = accentHex })
        canvas.drawRoundRect(RectF(mid + 26f * unit, barY, mid + 26f * unit + barW * 0.94f * fillP, barY + 14f * unit), 6f * unit, 6f * unit, Paint().apply { color = Color.rgb(255, 98, 72) })
    }

    private fun drawAncientOdysseyMap(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(232, 214, 174), Color.rgb(104, 68, 34), unit)
        val gridP = Paint().apply { color = Color.argb(48, 92, 62, 32); strokeWidth = 1.5f * unit }
        val step = 36f * unit
        var x = bounds.left + step
        while (x < bounds.right) { canvas.drawLine(x, bounds.top, x, bounds.bottom, gridP); x += step }
        var y = bounds.top + step
        while (y < bounds.bottom) { canvas.drawLine(bounds.left, y, bounds.right, y, gridP); y += step }

        val waypoints = listOf(
            bounds.left + bounds.width() * 0.16f to bounds.top + bounds.height() * 0.72f,
            bounds.left + bounds.width() * 0.44f to bounds.top + bounds.height() * 0.34f,
            bounds.left + bounds.width() * 0.82f to bounds.top + bounds.height() * 0.62f
        )
        val path = Path().apply {
            moveTo(waypoints[0].first, waypoints[0].second)
            quadTo(bounds.centerX(), bounds.top + 18f * unit, waypoints[1].first, waypoints[1].second)
            quadTo(bounds.left + bounds.width() * 0.68f, bounds.bottom - 18f * unit, waypoints[2].first, waypoints[2].second)
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(176, 32, 24)
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
            pathEffect = DashPathEffect(floatArrayOf(12f * unit, 8f * unit), -progress * 90f * unit)
        })

        // Crimson wax seal pins
        waypoints.forEach { (px, py) ->
            canvas.drawCircle(px, py, 9f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(176, 26, 22) })
            canvas.drawCircle(px, py, 4f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 224, 130) })
        }
    }

    private fun drawMythConstellationSky(canvas: Canvas, bounds: RectF, scene: SceneBeat, elapsedMs: Long, progress: Float, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(9, 13, 28), Color.rgb(130, 178, 255), unit)
        val stars = listOf(
            bounds.left + bounds.width() * 0.18f to bounds.top + bounds.height() * 0.64f,
            bounds.left + bounds.width() * 0.36f to bounds.top + bounds.height() * 0.32f,
            bounds.left + bounds.width() * 0.54f to bounds.top + bounds.height() * 0.48f,
            bounds.left + bounds.width() * 0.72f to bounds.top + bounds.height() * 0.28f,
            bounds.left + bounds.width() * 0.84f to bounds.top + bounds.height() * 0.66f
        )
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 168, 214, 255)
            strokeWidth = 2.8f * unit
        }
        val edges = ((stars.size - 1) * (progress * 1.4f).coerceIn(0f, 1f)).toInt()
        for (i in 0 until edges) {
            canvas.drawLine(stars[i].first, stars[i].second, stars[i + 1].first, stars[i + 1].second, lineP)
        }
        val twinkle = 0.75f + 0.25f * sin(elapsedMs * 0.006).toFloat()
        stars.forEach { (sx, sy) ->
            canvas.drawCircle(sx, sy, 9f * unit * twinkle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 140, 200, 255) })
            canvas.drawCircle(sx, sy, 4.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }
    }

    private fun drawAncientScriptMorph(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(18, 16, 20), Color.rgb(225, 184, 72), unit)
        val parts = scene.graphicCalloutText.split("|", "—", "-").map { it.trim() }.filter { it.isNotBlank() }
        val ancient = parts.getOrElse(0) { "ΤΑΡΤΑΡΟΣ" }
        val meaning = parts.getOrElse(1) { scene.headline.ifBlank { "Ancient Etymology" } }

        val scriptP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 214, 88)
            textSize = (38f * unit).coerceIn(22f, 52f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(scriptP, ancient, bounds.width() - 32f * unit), bounds.centerX(), bounds.top + 58f * unit, scriptP)

        if (progress > 0.22f) {
            val alpha = (((progress - 0.22f) / 0.35f) * 255).toInt().coerceIn(0, 255)
            val engP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, 245, 242, 234)
                textSize = (22f * unit).coerceIn(14f, 28f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(FrameLayoutEngine.ellipsizeToFit(engP, meaning, bounds.width() - 36f * unit), bounds.centerX(), bounds.bottom - 26f * unit, engP)
        }
    }

    private fun drawParallelMythCompare(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, unit: Float) {
        drawStoneCard(canvas, bounds, Color.rgb(16, 18, 26), accentHex, unit)
        val cols = scene.graphicCalloutText.split("|", "•").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Greek: Zeus", "Norse: Thor", "Hindu: Indra") }
            .take(3)
        val colW = bounds.width() / max(1, cols.size)

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            textSize = (16f * unit).coerceIn(11f, 20f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (21f * unit).coerceIn(13f, 26f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SAME MYTH ACROSS CULTURES", bounds.centerX(), bounds.top + 28f * unit, hdrP)

        cols.forEachIndexed { idx, entry ->
            if (progress >= idx * 0.22f) {
                val cx = bounds.left + colW * (idx + 0.5f)
                val pair = entry.split(":", limit = 2).map { it.trim() }
                if (idx > 0) {
                    canvas.drawLine(bounds.left + colW * idx, bounds.top + 40f * unit, bounds.left + colW * idx, bounds.bottom - 14f * unit, Paint().apply {
                        color = Color.argb(85, 255, 255, 255); strokeWidth = 2f * unit
                    })
                }
                if (pair.size == 2) {
                    canvas.drawText(pair[0].uppercase(), cx, bounds.centerY() - 2f * unit, hdrP)
                    canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, pair[1], colW - 14f * unit), cx, bounds.centerY() + 28f * unit, bodyP)
                } else {
                    canvas.drawText(FrameLayoutEngine.ellipsizeToFit(bodyP, entry, colW - 14f * unit), cx, bounds.centerY() + 14f * unit, bodyP)
                }
            }
        }
    }
}
