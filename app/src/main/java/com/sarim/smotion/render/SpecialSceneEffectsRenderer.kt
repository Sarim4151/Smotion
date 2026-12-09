package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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
        unit: Float
    ) {
        val barH = 9f * unit
        canvas.drawRect(0f, 0f, width.toFloat(), barH, Paint().apply { color = 0x55000000 })
        val fillW = (width * overallProgress.coerceIn(0f, 1f))
        canvas.drawRect(0f, 0f, fillW, barH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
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
}
