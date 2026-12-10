package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.media.NominatimGeoResolver
import kotlin.math.atan2
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Smotion v8.0 Special Retention & Multi-Genre Visual Effects Renderer (100% On-Device):
 * - VS / Comparison Split-Screen Engine (Zeus vs Thor, Batman vs Iron Man, Myth vs Science)
 * - Comic Book 3-Panel Camera Pan & Popping Action Stamp
 * - Top Retention Progress Bar
 * - 0.65s Paper-Tear Hook Opener on Scene 1
 * - Final 2.0s Tactile Paper-Cutout Subscribe CTA Stamp
 */
object SpecialSceneEffectsRenderer {

    /**
     * Draws a dramatic split-screen VS comparison card with a jagged lightning/paper-tear divider,
     * golden VS medallion, dual contestant headers, and animated comparison stat bars.
     */
    fun drawVsSplitScreen(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        headline: String,
        progress: Float,
        wiggleDeg: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val raw = calloutText.ifBlank { headline }.ifBlank { "MYTH VS SCIENCE" }
        val parts = raw.split(Regex("""\s+vs\.?\s+|\s+/\s+|\s+\|\s+""", RegexOption.IGNORE_CASE))
        val leftName = parts.getOrNull(0)?.trim()?.uppercase()?.ifBlank { "SIDE A" } ?: "SIDE A"
        val rightName = parts.getOrNull(1)?.trim()?.uppercase()?.ifBlank { "SIDE B" } ?: "SIDE B"

        val enter = (progress / 0.18f).coerceIn(0f, 1f)
        val ease = 1f - (1f - enter) * (1f - enter) * (1f - enter)
        val barFill = ((progress - 0.15f) / 0.45f).coerceIn(0f, 1f)

        canvas.save()
        // Outer white paper sticker backing + shadow
        val pad = 12f * unit
        val outer = RectF(bounds.left - pad, bounds.top - pad, bounds.right + pad, bounds.bottom + pad)
        canvas.drawRoundRect(
            RectF(outer.left + 8f * unit, outer.top + 10f * unit, outer.right + 8f * unit, outer.bottom + 10f * unit),
            16f * unit, 16f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        )
        canvas.drawRoundRect(outer, 16f * unit, 16f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF6EC.toInt() })

        val clip = Path().apply { addRoundRect(bounds, 12f * unit, 12f * unit, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        val midX = bounds.centerX()
        val leftRect = RectF(bounds.left, bounds.top, midX, bounds.bottom)
        val rightRect = RectF(midX, bounds.top, bounds.right, bounds.bottom)

        // Left Crimson / Ember half
        canvas.drawRect(
            leftRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    leftRect.left, leftRect.top, leftRect.right, leftRect.bottom,
                    0xFF991B1B.toInt(), 0xFF450A0A.toInt(), Shader.TileMode.CLAMP
                )
            }
        )
        // Right Cobalt / Electric Blue half
        canvas.drawRect(
            rightRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rightRect.left, rightRect.top, rightRect.right, rightRect.bottom,
                    0xFF1E40AF.toInt(), 0xFF0F172A.toInt(), Shader.TileMode.CLAMP
                )
            }
        )

        // Jagged lightning / torn-paper divider down the center
        val bolt = Path().apply {
            moveTo(midX + 6f * unit, bounds.top)
            val steps = 10
            for (i in 1 until steps) {
                val y = bounds.top + bounds.height() * (i / steps.toFloat())
                val jag = (if (i % 2 == 0) 14f else -14f) * unit
                lineTo(midX + jag, y)
            }
            lineTo(midX - 6f * unit, bounds.bottom)
        }
        canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt(); style = Paint.Style.STROKE; strokeWidth = 10f * unit })
        canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

        // Dual Contestant Titles + Animated Power/Stat Bars
        val boldTf = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = boldTf
            textSize = 34f * unit
        }
        FrameLayoutEngine.fitTextSize(titlePaint, leftName, leftRect.width() * 0.84f, 34f * unit, 18f * unit)
        canvas.drawText(leftName.take(18), leftRect.centerX(), bounds.top + 54f * unit, titlePaint)

        FrameLayoutEngine.fitTextSize(titlePaint, rightName, rightRect.width() * 0.84f, 34f * unit, 18f * unit)
        canvas.drawText(rightName.take(18), rightRect.centerX(), bounds.top + 54f * unit, titlePaint)

        // 3 Animated Comparison Stat Bars on each side
        val statLabels = listOf("POWER", "SPEED", "IMPACT")
        val leftScores = listOf(0.88f, 0.74f, 0.92f)
        val rightScores = listOf(0.82f, 0.91f, 0.86f)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 18f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
        val leftFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF97316.toInt() }
        val rightFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() }

        val barStartY = bounds.top + bounds.height() * 0.34f
        val barGap = (bounds.height() * 0.20f).coerceAtLeast(38f * unit)
        val barH = 14f * unit

        statLabels.forEachIndexed { idx, lbl ->
            val y = barStartY + idx * barGap
            val lPad = leftRect.width() * 0.14f
            val lW = leftRect.width() - lPad * 2f
            canvas.drawText(lbl, leftRect.centerX(), y - 8f * unit, labelPaint)
            canvas.drawRoundRect(RectF(leftRect.left + lPad, y, leftRect.right - lPad, y + barH), 7f * unit, 7f * unit, barTrack)
            canvas.drawRoundRect(RectF(leftRect.left + lPad, y, leftRect.left + lPad + lW * leftScores[idx] * barFill, y + barH), 7f * unit, 7f * unit, leftFill)

            val rPad = rightRect.width() * 0.14f
            val rW = rightRect.width() - rPad * 2f
            canvas.drawText(lbl, rightRect.centerX(), y - 8f * unit, labelPaint)
            canvas.drawRoundRect(RectF(rightRect.left + rPad, y, rightRect.right - rPad, y + barH), 7f * unit, 7f * unit, barTrack)
            canvas.drawRoundRect(RectF(rightRect.left + rPad, y, rightRect.left + rPad + rW * rightScores[idx] * barFill, y + barH), 7f * unit, 7f * unit, rightFill)
        }

        canvas.restore() // end inner clip

        // Center Golden "VS" Medallion
        canvas.save()
        canvas.translate(midX, bounds.centerY())
        canvas.rotate(wiggleDeg * 1.5f)
        canvas.scale(0.6f + 0.4f * ease, 0.6f + 0.4f * ease)
        val vsR = min(bounds.width(), bounds.height()) * 0.135f
        canvas.drawCircle(4f * unit, 6f * unit, vsR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x77000000 })
        canvas.drawCircle(0f, 0f, vsR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        canvas.drawCircle(0f, 0f, vsR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 5f * unit })
        val vsTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = vsR * 0.95f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        }
        canvas.drawText("VS", 0f, vsR * 0.34f, vsTxt)
        canvas.restore()

        canvas.restore()
    }

    /**
     * Draws a 3-panel hand-inked comic book page that highlights Panel 1 -> Panel 2 -> Panel 3
     * across the scene's timeline with popping speech bubbles and an ink SFX stamp.
     */
    fun drawComicPanelPan(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        line: String,
        progress: Float,
        wiggleDeg: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val activePanel = when {
            progress < 0.33f -> 0
            progress < 0.66f -> 1
            else -> 2
        }

        // White comic page backing + shadow
        val page = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)
        canvas.drawRect(
            RectF(page.left + 8f * unit, page.top + 10f * unit, page.right + 8f * unit, page.bottom + 10f * unit),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        )
        canvas.drawRect(page, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFBEB.toInt() })
        canvas.drawRect(page, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 6f * unit })

        val gutter = 14f * unit
        val topH = (page.height() - gutter * 3f) * 0.48f
        val botH = (page.height() - gutter * 3f) * 0.52f
        val halfW = (page.width() - gutter * 3f) * 0.5f

        val p1 = RectF(page.left + gutter, page.top + gutter, page.left + gutter + halfW, page.top + gutter + topH)
        val p2 = RectF(p1.right + gutter, page.top + gutter, page.right - gutter, page.top + gutter + topH)
        val p3 = RectF(page.left + gutter, p1.bottom + gutter, page.right - gutter, page.bottom - gutter)

        val panels = listOf(
            Triple(p1, 0xFFEF4444.toInt(), "PANEL 1"),
            Triple(p2, 0xFF2563EB.toInt(), "PANEL 2"),
            Triple(p3, 0xFFFACC15.toInt(), calloutText.ifBlank { line.take(28) }.uppercase())
        )

        val inkBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 5f * unit }
        val activeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt(); style = Paint.Style.STROKE; strokeWidth = 9f * unit }
        val boldTf = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)

        panels.forEachIndexed { idx, (rect, bgCol, label) ->
            val isActive = idx == activePanel
            val scale = if (isActive) 1.03f else 0.98f
            canvas.save()
            canvas.translate(rect.centerX(), rect.centerY())
            canvas.scale(scale, scale)
            val local = RectF(-rect.width() / 2f, -rect.height() / 2f, rect.width() / 2f, rect.height() / 2f)

            canvas.drawRect(local, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgCol; alpha = if (isActive) 255 else 155 })

            // Halftone accent dots inside each panel
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x24000000 }
            var dy = local.top + 16f * unit
            while (dy < local.bottom - 8f * unit) {
                var dx = local.left + 16f * unit
                while (dx < local.right - 8f * unit) {
                    canvas.drawCircle(dx, dy, 4f * unit, dot)
                    dx += 26f * unit
                }
                dy += 26f * unit
            }

            // Comic caption box inside panel
            val capW = local.width() * 0.86f
            val capH = 44f * unit
            val capRect = RectF(-capW / 2f, -capH / 2f, capW / 2f, capH / 2f)
            canvas.drawRect(capRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawRect(capRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 4f * unit })

            val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textAlign = Paint.Align.CENTER
                typeface = boldTf
                textSize = 24f * unit
            }
            FrameLayoutEngine.fitTextSize(txt, label, capW - 16f * unit, 24f * unit, 13f * unit)
            canvas.drawText(label.take(30), 0f, txt.textSize * 0.35f, txt)

            canvas.drawRect(local, if (isActive) activeGlow else inkBorder)
            canvas.drawRect(local, inkBorder)
            canvas.restore()
        }

        // Dynamic comic SFX starburst in top-right corner
        val sfxWord = when (activePanel) {
            0 -> "WHOOSH!"
            1 -> "CRACK!"
            else -> "BOOM!"
        }
        canvas.save()
        canvas.translate(page.right - 64f * unit, page.top + 48f * unit)
        canvas.rotate(12f + wiggleDeg * 2f)
        val star = Path()
        for (i in 0 until 16) {
            val ang = i * PI / 8.0
            val rad = if (i % 2 == 0) 56f * unit else 34f * unit
            val x = cos(ang).toFloat() * rad
            val y = sin(ang).toFloat() * rad
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() })
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 4f * unit })
        val sfxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFACC15.toInt()
            textAlign = Paint.Align.CENTER
            textSize = 22f * unit
            typeface = boldTf
        }
        canvas.drawText(sfxWord, 0f, 8f * unit, sfxPaint)
        canvas.restore()
    }

    /**
     * Draws a sleek YouTube-style animated retention progress bar across the top edge of the frame.
     */
    fun drawRetentionProgressBar(
        canvas: Canvas,
        width: Int,
        overallProgress: Float,
        accentHex: Int,
        unit: Float,
        totalScenes: Int = 1
    ) {
        val barH = 7f * unit
        canvas.drawRect(0f, 0f, width.toFloat(), barH, Paint().apply { color = 0x66000000 })
        val fillW = (width * overallProgress.coerceIn(0f, 1f))
        canvas.drawRect(0f, 0f, fillW, barH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        if (fillW > 4f * unit) {
            canvas.drawCircle(fillW, barH * 0.5f, 4.2f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8F6F0.toInt() })
        }
        // Subtle chapter tick notches across the progress bar
        if (totalScenes in 2..24) {
            val tickP = Paint().apply { color = 0xAA0A0A0C.toInt(); strokeWidth = 2f * unit }
            for (i in 1 until totalScenes) {
                val tx = (width.toFloat() * i) / totalScenes.toFloat()
                canvas.drawLine(tx, 0f, tx, barH, tickP)
            }
        }
    }

    /**
     * Dramatic 0.65-second kraft-paper rip-open hook effect on Scene 1 (first 650ms).
     */
    fun drawPaperTearHookOpener(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        unit: Float
    ) {
        if (elapsedMs !in 0L..650L) return
        val t = (elapsedMs / 650f).coerceIn(0f, 1f)
        val ease = t * t * (3f - 2f * t)
        val w = width.toFloat()
        val h = height.toFloat()
        val split = ease * w * 0.58f

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE7DEC8.toInt() }
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF6EC.toInt(); style = Paint.Style.STROKE; strokeWidth = 10f * unit }

        // Left ripping sheet
        val leftSheet = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.5f - split, 0f)
            for (i in 1..14) {
                val y = h * (i / 14f)
                val jag = (if (i % 2 == 0) 18f else -14f) * unit
                lineTo(w * 0.5f - split + jag, y)
            }
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(leftSheet, paperPaint)
        canvas.drawPath(leftSheet, edgePaint)

        // Right ripping sheet
        val rightSheet = Path().apply {
            moveTo(w, 0f)
            lineTo(w * 0.5f + split, 0f)
            for (i in 1..14) {
                val y = h * (i / 14f)
                val jag = (if (i % 2 == 0) 18f else -14f) * unit
                lineTo(w * 0.5f + split + jag, y)
            }
            lineTo(w, h)
            close()
        }
        canvas.drawPath(rightSheet, paperPaint)
        canvas.drawPath(rightSheet, edgePaint)
    }

    /**
     * Tactile tilted paper-cutout "SUBSCRIBE" CTA stamp that pops in during the final 2.0 seconds of the video.
     */
    fun drawSubscribeCtaStamp(
        canvas: Canvas,
        width: Int,
        height: Int,
        remainingMs: Long,
        channelName: String,
        wiggleDeg: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        if (remainingMs !in 0L..2000L) return
        val pop = ((2000L - remainingMs) / 280f).coerceIn(0f, 1f)
        val scale = 0.5f + 0.5f * (1f - (1f - pop) * (1f - pop))

        val cx = width * 0.5f
        val cy = height * 0.74f
        val pillW = min(width * 0.76f, 520f * unit)
        val pillH = 74f * unit

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-2.2f + wiggleDeg)
        canvas.scale(scale, scale)

        val rect = RectF(-pillW / 2f, -pillH / 2f, pillW / 2f, pillH / 2f)
        canvas.drawRoundRect(
            RectF(rect.left + 6f * unit, rect.top + 8f * unit, rect.right + 6f * unit, rect.bottom + 8f * unit),
            16f * unit, 16f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        )
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF6EC.toInt() })
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit })

        // Red YouTube play badge on left
        val badge = RectF(rect.left + 16f * unit, -20f * unit, rect.left + 72f * unit, 20f * unit)
        canvas.drawRoundRect(badge, 10f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
        val tri = Path().apply {
            moveTo(badge.centerX() - 7f * unit, badge.centerY() - 9f * unit)
            lineTo(badge.centerX() + 11f * unit, badge.centerY())
            lineTo(badge.centerX() - 7f * unit, badge.centerY() + 9f * unit)
            close()
        }
        canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val label = "${channelName.ifBlank { "WHAT, IF & WHY?" }.take(18)} • SUBSCRIBE"
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF18181B.toInt()
            textAlign = Paint.Align.LEFT
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 26f * unit
        }
        FrameLayoutEngine.fitTextSize(txt, label, rect.width() - 102f * unit, 26f * unit, 15f * unit)
        canvas.drawText(label, badge.right + 14f * unit, txt.textSize * 0.35f, txt)
        canvas.restore()
    }

    /**
     * v9.0: Red-String Conspiracy / Investigation Board
     * Pins 3 evidence cards onto a corkboard with red thumbtacks and animates taut crimson yarn
     * connecting them with a stamped CLASSIFIED / CONNECTED seal.
     */
    fun drawRedStringBoard(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        headline: String,
        progress: Float,
        wiggleDeg: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val enter = (progress * 4.5f).coerceIn(0f, 1f)
        val labels = calloutText.split("|", ",", "->", "→")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val card1 = labels.getOrElse(0) { headline.take(18).ifBlank { "EVIDENCE A" } }
        val card2 = labels.getOrElse(1) { "HIDDEN LINK" }
        val card3 = labels.getOrElse(2) { "THE TRUTH" }

        canvas.save()
        canvas.rotate(wiggleDeg * 0.25f, bounds.centerX(), bounds.centerY())

        // Corkboard frame
        val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((235 * enter).toInt(), 110, 74, 46)
        }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f * unit
            color = Color.argb((240 * enter).toInt(), 46, 30, 18)
        }
        canvas.drawRoundRect(bounds, 12f * unit, 12f * unit, boardPaint)
        canvas.drawRoundRect(bounds, 12f * unit, 12f * unit, framePaint)

        // Subtle cork grain dots
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((55 * enter).toInt(), 60, 36, 18)
        }
        for (i in 0..28) {
            val dx = bounds.left + ((i * 73) % 100) / 100f * bounds.width()
            val dy = bounds.top + ((i * 41) % 100) / 100f * bounds.height()
            canvas.drawCircle(dx, dy, 2.2f * unit, dotPaint)
        }

        val cardW = bounds.width() * 0.34f
        val cardH = bounds.height() * 0.34f
        val p1 = Pair(bounds.left + bounds.width() * 0.22f, bounds.top + bounds.height() * 0.32f)
        val p2 = Pair(bounds.left + bounds.width() * 0.76f, bounds.top + bounds.height() * 0.28f)
        val p3 = Pair(bounds.left + bounds.width() * 0.50f, bounds.top + bounds.height() * 0.74f)

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 242, 228) }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 0, 0, 0) }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 22, 26)
            textSize = (18f * unit).coerceIn(13f, 26f)
            typeface = customTypeface ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        val pins = listOf(Triple(p1, card1, -4f), Triple(p2, card2, 3.5f), Triple(p3, card3, -2f))
        pins.forEach { (pt, lbl, tilt) ->
            canvas.save()
            canvas.rotate(tilt, pt.first, pt.second)
            val rect = RectF(pt.first - cardW * 0.5f, pt.second - cardH * 0.3f, pt.first + cardW * 0.5f, pt.second + cardH * 0.7f)
            canvas.drawRect(rect.left + 4f * unit, rect.top + 5f * unit, rect.right + 4f * unit, rect.bottom + 5f * unit, shadowPaint)
            canvas.drawRect(rect, paperPaint)
            // Inner archival photo box
            val photoBox = RectF(rect.left + 6f * unit, rect.top + 10f * unit, rect.right - 6f * unit, rect.bottom - cardH * 0.35f)
            canvas.drawRect(photoBox, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 46, 56) })
            canvas.drawText(lbl.uppercase().take(16), rect.centerX(), rect.bottom - 8f * unit, textPaint)
            canvas.restore()
        }

        // Animated taut red yarn connecting P1 -> P2 -> P3 -> P1
        val yarnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(228, 36, 36)
            strokeWidth = 4.5f * unit
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        fun drawYarn(a: Pair<Float, Float>, b: Pair<Float, Float>, frac: Float) {
            if (frac <= 0f) return
            val f = frac.coerceIn(0f, 1f)
            val ex = a.first + (b.first - a.first) * f
            val ey = a.second + (b.second - a.second) * f
            canvas.drawLine(a.first, a.second, ex, ey, yarnPaint)
        }
        drawYarn(p1, p2, (progress - 0.15f) / 0.25f)
        drawYarn(p2, p3, (progress - 0.35f) / 0.25f)
        drawYarn(p3, p1, (progress - 0.55f) / 0.25f)

        // Red thumbtacks on top of yarn
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 50, 50) }
        val pinHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 255, 220, 220) }
        listOf(p1, p2, p3).forEach { pt ->
            canvas.drawCircle(pt.first, pt.second, 7.5f * unit, pinPaint)
            canvas.drawCircle(pt.first - 2f * unit, pt.second - 2f * unit, 2.5f * unit, pinHighlight)
        }

        // CLASSIFIED red ink stamp
        if (progress > 0.62f) {
            val stampAlpha = (((progress - 0.62f) / 0.2f).coerceIn(0f, 1f) * 230).toInt()
            canvas.save()
            canvas.rotate(-11f, bounds.centerX(), bounds.centerY())
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(stampAlpha, 220, 32, 32)
                style = Paint.Style.STROKE
                strokeWidth = 4f * unit
            }
            val stampRect = RectF(bounds.centerX() - 92f * unit, bounds.centerY() - 24f * unit, bounds.centerX() + 92f * unit, bounds.centerY() + 24f * unit)
            canvas.drawRoundRect(stampRect, 6f * unit, 6f * unit, stampPaint)
            val stampText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(stampAlpha, 220, 32, 32)
                textSize = (24f * unit).coerceIn(16f, 32f)
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("CONNECTED", stampRect.centerX(), stampRect.centerY() + 8f * unit, stampText)
            canvas.restore()
        }

        canvas.restore()
    }

    /**
     * v9.0: CIA Redaction / Declassified Dossier Reveal
     * Draws a classified paper document with thick black censor bars that snap open on beat
     * to reveal the hidden headline/callout text underneath with a crimson marker underline.
     */
    fun drawRedactionCensor(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        headline: String,
        progress: Float,
        wiggleDeg: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val enter = (progress * 5f).coerceIn(0f, 1f)
        val revealText = calloutText.ifBlank { headline }.ifBlank { "DECLASSIFIED TRUTH" }

        canvas.save()
        canvas.rotate(wiggleDeg * 0.2f, bounds.centerX(), bounds.centerY())

        // Aged dossier sheet
        val paperRect = RectF(
            bounds.left + bounds.width() * 0.06f,
            bounds.top + bounds.height() * 0.10f,
            bounds.right - bounds.width() * 0.06f,
            bounds.bottom - bounds.height() * 0.10f
        )
        canvas.drawRoundRect(
            RectF(paperRect.left + 6f * unit, paperRect.top + 8f * unit, paperRect.right + 6f * unit, paperRect.bottom + 8f * unit),
            8f * unit, 8f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((110 * enter).toInt(), 0, 0, 0) }
        )
        canvas.drawRoundRect(
            paperRect, 8f * unit, 8f * unit,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((245 * enter).toInt(), 240, 232, 212) }
        )

        // Header stamp
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 34, 34)
            textSize = (18f * unit).coerceIn(13f, 24f)
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
        canvas.drawText("TOP SECRET // ARCHIVE FILE #409", paperRect.left + 18f * unit, paperRect.top + 32f * unit, headerPaint)

        // Faint body filler lines
        val fillerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(75, 40, 38, 34)
            strokeWidth = 6f * unit
            strokeCap = Paint.Cap.ROUND
        }
        val lineY1 = paperRect.top + paperRect.height() * 0.34f
        val lineY2 = paperRect.top + paperRect.height() * 0.56f
        val lineY3 = paperRect.top + paperRect.height() * 0.78f
        canvas.drawLine(paperRect.left + 18f * unit, lineY1, paperRect.right - 24f * unit, lineY1, fillerPaint)
        canvas.drawLine(paperRect.left + 18f * unit, lineY3, paperRect.right - 54f * unit, lineY3, fillerPaint)

        // Center revealed text
        val revealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 18, 22)
            textSize = (32f * unit).coerceIn(20f, 44f)
            typeface = customTypeface ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(revealText.uppercase().take(26), paperRect.centerX(), lineY2 + 10f * unit, revealPaint)

        // Sweeping crimson marker underline after reveal
        val underlineFrac = ((progress - 0.58f) / 0.25f).coerceIn(0f, 1f)
        if (underlineFrac > 0f) {
            val ulLeft = paperRect.left + paperRect.width() * 0.14f
            val ulRight = paperRect.right - paperRect.width() * 0.14f
            canvas.drawLine(
                ulLeft, lineY2 + 22f * unit,
                ulLeft + (ulRight - ulLeft) * underlineFrac, lineY2 + 22f * unit,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(225, 42, 42)
                    strokeWidth = 5f * unit
                    strokeCap = Paint.Cap.ROUND
                }
            )
        }

        // Black CIA Censor Bar that peels open to the right between 0.25..0.62
        val peel = ((progress - 0.25f) / 0.37f).coerceIn(0f, 1f)
        val barLeft = paperRect.left + paperRect.width() * 0.10f + (paperRect.width() * 0.80f * peel)
        val barRight = paperRect.right - paperRect.width() * 0.10f
        if (barRight > barLeft + 2f) {
            canvas.drawRect(
                barLeft, lineY2 - 24f * unit, barRight, lineY2 + 18f * unit,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 16, 18) }
            )
        }

        canvas.restore()
    }

    /**
     * v9.0: Johnny Harris Geo Flight-Path Zoom
     * Uses NominatimGeoResolver (free OpenStreetMap Nominatim + offline 55-city table) to draw
     * a vintage/dark documentary atlas with pulsing pins, animated dashed crimson route arc,
     * and a rotating airplane silhouette flying from Origin -> Destination.
     */
    fun drawGeoFlightPath(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        progress: Float,
        wiggleDeg: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val (fromPin, toPin) = NominatimGeoResolver.resolveRouteSync(calloutText)
        val enter = (progress * 4.5f).coerceIn(0f, 1f)

        canvas.save()
        canvas.rotate(wiggleDeg * 0.15f, bounds.centerX(), bounds.centerY())

        // Vintage slate-ocean atlas card
        val oceanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((240 * enter).toInt(), 20, 32, 46)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
            color = Color.argb((235 * enter).toInt(), 245, 206, 92)
        }
        canvas.drawRoundRect(bounds, 14f * unit, 14f * unit, oceanPaint)
        canvas.drawRoundRect(bounds, 14f * unit, 14f * unit, borderPaint)

        // Lat/Lon editorial grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 180, 210, 235)
            strokeWidth = 1.4f * unit
        }
        for (i in 1..7) {
            val gx = bounds.left + bounds.width() * i / 8f
            canvas.drawLine(gx, bounds.top, gx, bounds.bottom, gridPaint)
        }
        for (j in 1..4) {
            val gy = bounds.top + bounds.height() * j / 5f
            canvas.drawLine(bounds.left, gy, bounds.right, gy, gridPaint)
        }

        // Equirectangular projection helper inside bounds
        fun proj(lat: Float, lon: Float): Pair<Float, Float> {
            val nx = ((lon + 180f) / 360f).coerceIn(0.06f, 0.94f)
            val ny = ((90f - lat) / 180f).coerceIn(0.10f, 0.90f)
            return (bounds.left + bounds.width() * nx) to (bounds.top + bounds.height() * ny)
        }

        // Subtle stylized landmass blocks for visual context
        val landPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(85, 210, 195, 160) }
        val continents = listOf(
            listOf(62f to -140f, 52f to -65f, 18f to -88f, 30f to -118f), // N America
            listOf(10f to -78f, -5f to -36f, -50f to -68f, -18f to -75f), // S America
            listOf(60f to -8f, 65f to 42f, 37f to 32f, 36f to -8f),       // Europe
            listOf(34f to -12f, 30f to 42f, -34f to 26f, 6f to -15f),     // Africa
            listOf(64f to 44f, 62f to 145f, 10f to 118f, 22f to 62f),     // Asia
            listOf(-12f to 114f, -15f to 152f, -38f to 148f, -34f to 115f)// Australia
        )
        continents.forEach { poly ->
            val path = Path()
            poly.forEachIndexed { idx, (lat, lon) ->
                val (px, py) = proj(lat, lon)
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, landPaint)
        }

        val (x1, y1) = proj(fromPin.lat, fromPin.lon)
        val (x2, y2) = proj(toPin.lat, toPin.lon)
        val cx = (x1 + x2) * 0.5f
        val cy = min(y1, y2) - bounds.height() * 0.22f

        // Progressive quadratic Bezier dashed flight arc
        val routeFrac = ((progress - 0.10f) / 0.72f).coerceIn(0f, 1f)
        val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 76, 76)
            strokeWidth = 4.5f * unit
            style = Paint.Style.STROKE
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f * unit, 9f * unit), 0f)
        }
        val steps = 28
        val maxStep = (steps * routeFrac).toInt().coerceAtLeast(1)
        val routePath = Path()
        var lastX = x1
        var lastY = y1
        var prevX = x1
        var prevY = y1
        for (s in 0..maxStep) {
            val t = s.toFloat() / steps.toFloat()
            val inv = 1f - t
            val px = inv * inv * x1 + 2f * inv * t * cx + t * t * x2
            val py = inv * inv * y1 + 2f * inv * t * cy + t * t * y2
            if (s == 0) routePath.moveTo(px, py) else routePath.lineTo(px, py)
            prevX = lastX
            prevY = lastY
            lastX = px
            lastY = py
        }
        if (routeFrac > 0.02f) {
            canvas.drawPath(routePath, routePaint)
        }

        // Rotating airplane triangle at tip of flight path
        if (routeFrac in 0.04f..0.99f) {
            val angleDeg = Math.toDegrees(atan2((lastY - prevY).toDouble(), (lastX - prevX).toDouble())).toFloat()
            canvas.save()
            canvas.translate(lastX, lastY)
            canvas.rotate(angleDeg)
            val plane = Path().apply {
                moveTo(12f * unit, 0f)
                lineTo(-8f * unit, -8f * unit)
                lineTo(-4f * unit, 0f)
                lineTo(-8f * unit, 8f * unit)
                close()
            }
            canvas.drawPath(plane, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 224, 92) })
            canvas.restore()
        }

        // Pulsing map pins + labels
        val pulse = 1f + 0.25f * sin((progress * 14f).toDouble()).toFloat()
        val pinFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 76, 76) }
        val pinHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 76, 76) }
        val cityText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (17f * unit).coerceIn(13f, 24f)
            typeface = customTypeface ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        listOf(Triple(x1, y1, fromPin.name), Triple(x2, y2, toPin.name)).forEach { (px, py, name) ->
            canvas.drawCircle(px, py, 12f * unit * pulse, pinHalo)
            canvas.drawCircle(px, py, 6f * unit, pinFill)
            canvas.drawText(name.uppercase(), px, py - 12f * unit, cityText)
        }

        // Top-left route badge
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 214, 72)
            textSize = (18f * unit).coerceIn(13f, 24f)
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
        canvas.drawText("ROUTE: ${fromPin.name.uppercase()} -> ${toPin.name.uppercase()}", bounds.left + 16f * unit, bounds.top + 28f * unit, badgeText)

        canvas.restore()
    }

}
