package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxGraphicOverlay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v11.0 Universal All-Genre Motion-Graphics Renderer:
 * Brings 9 high-craft, 100% offline procedural motion overlays covering:
 * - Documentary / Editorial: Yellow Highlighter Sweep
 * - Finance & Business: Animated Candlestick Chart & Revenue Counter
 * - Commentary & Viral Social: X/Reddit Social Post Card, iMessage/WhatsApp Chat Thread
 * - Tech, AI & Coding: 3D Device Mockup + Cursor Zoom, Live Typing Code/Prompt Terminal
 * - Reviews & Comparisons: Before/After Wipe & Stat Battle Card
 * - Podcasts, Gaming & Education: Live Audio Spectrum, PNGTuber Reactive Avatar, Whiteboard Flowchart
 */
object AllGenreMotionOverlaysRenderer {

    fun isAllGenreOverlay(overlay: VoxGraphicOverlay): Boolean = when (overlay) {
        VoxGraphicOverlay.YELLOW_HIGHLIGHTER_SWEEP,
        VoxGraphicOverlay.SOCIAL_POST_CARD,
        VoxGraphicOverlay.CHAT_BUBBLE_THREAD,
        VoxGraphicOverlay.DEVICE_MOCKUP_CURSOR,
        VoxGraphicOverlay.TYPING_CODE_TERMINAL,
        VoxGraphicOverlay.FINANCE_CANDLESTICK_TICKER,
        VoxGraphicOverlay.BEFORE_AFTER_WIPE,
        VoxGraphicOverlay.AUDIO_SPECTRUM_PULSE,
        VoxGraphicOverlay.PNGTUBER_TALKING_AVATAR,
        VoxGraphicOverlay.WHITEBOARD_FLOWCHART -> true
        else -> false
    }

    fun drawOverlay(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        overlay: VoxGraphicOverlay,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float,
        speechEnergy: Float = 0.5f,
        customTypeface: Typeface? = null
    ) {
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        when (overlay) {
            VoxGraphicOverlay.YELLOW_HIGHLIGHTER_SWEEP -> drawYellowHighlighterSweep(canvas, bounds, scene, progress, u, customTypeface)
            VoxGraphicOverlay.SOCIAL_POST_CARD -> drawSocialPostCard(canvas, bounds, scene, progress, accentHex, u)
            VoxGraphicOverlay.CHAT_BUBBLE_THREAD -> drawChatBubbleThread(canvas, bounds, scene, progress, u)
            VoxGraphicOverlay.DEVICE_MOCKUP_CURSOR -> drawDeviceMockupCursor(canvas, bounds, scene, progress, accentHex, u)
            VoxGraphicOverlay.TYPING_CODE_TERMINAL -> drawTypingCodeTerminal(canvas, bounds, scene, elapsedMs, progress, u)
            VoxGraphicOverlay.FINANCE_CANDLESTICK_TICKER -> drawFinanceCandlestickTicker(canvas, bounds, scene, progress, u)
            VoxGraphicOverlay.BEFORE_AFTER_WIPE -> drawBeforeAfterWipe(canvas, bounds, scene, progress, accentHex, u)
            VoxGraphicOverlay.AUDIO_SPECTRUM_PULSE -> drawAudioSpectrumPulse(canvas, bounds, scene, elapsedMs, accentHex, u, speechEnergy)
            VoxGraphicOverlay.PNGTUBER_TALKING_AVATAR -> drawPngTuberAvatar(canvas, bounds, scene, elapsedMs, accentHex, u, speechEnergy)
            VoxGraphicOverlay.WHITEBOARD_FLOWCHART -> drawWhiteboardFlowchart(canvas, bounds, scene, progress, accentHex, u)
            else -> Unit
        }
    }

    private fun easeOutCubic(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun drawCardShadow(canvas: Canvas, rect: RectF, r: Float, u: Float) {
        canvas.save()
        canvas.translate(5f * u, 9f * u)
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x52000000 })
        canvas.restore()
    }

    /**
     * 1. Vox-style archival paper clipping with animated translucent yellow highlighter sweep.
     */
    private fun drawYellowHighlighterSweep(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        u: Float,
        customTypeface: Typeface?
    ) {
        val card = RectF(bounds.left + 12f * u, bounds.top + 14f * u, bounds.right - 12f * u, bounds.bottom - 14f * u)
        drawCardShadow(canvas, card, 6f * u, u)
        canvas.drawRoundRect(card, 6f * u, 6f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7EED7.toInt() })
        canvas.drawRoundRect(card, 6f * u, 6f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * u; color = 0xFF8C6B3F.toInt()
        })

        // Faint ruled paper lines
        val ruleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1E5E4220; strokeWidth = 1f * u }
        var ly = card.top + 38f * u
        while (ly < card.bottom - 14f * u) {
            canvas.drawLine(card.left + 14f * u, ly, card.right - 14f * u, ly, ruleP)
            ly += 24f * u
        }

        val headerP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7A3E1D.toInt()
            textSize = 12f * u
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("ARCHIVAL EXCERPT  •  HIGHLIGHTED", card.left + 18f * u, card.top + 26f * u, headerP)

        val quote = scene.graphicCalloutText.ifBlank { scene.line.ifBlank { scene.headline } }.trim().take(120)
        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1612.toInt()
            textSize = 20f * u
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val maxW = card.width() - 40f * u
        val words = quote.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val lines = mutableListOf<String>()
        var cur = ""
        for (w in words) {
            val cand = if (cur.isEmpty()) w else "$cur $w"
            if (textP.measureText(cand) <= maxW) cur = cand else {
                if (cur.isNotEmpty()) lines.add(cur)
                cur = w
            }
            if (lines.size >= 4) break
        }
        if (cur.isNotEmpty() && lines.size < 4) lines.add(cur)

        val sweep = easeOutCubic(((progress - 0.10f) / 0.72f).coerceIn(0f, 1f))
        val totalChars = max(1, lines.sumOf { it.length })
        var charsSoFar = 0
        val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8FACC15.toInt() }

        val startY = card.top + 66f * u
        val lineStep = 30f * u
        lines.forEachIndexed { idx, line ->
            val y = startY + idx * lineStep
            val lineStartFrac = charsSoFar.toFloat() / totalChars
            val lineEndFrac = (charsSoFar + line.length).toFloat() / totalChars
            val lineProg = ((sweep - lineStartFrac) / max(0.01f, lineEndFrac - lineStartFrac)).coerceIn(0f, 1f)
            if (lineProg > 0f) {
                val lw = textP.measureText(line) * lineProg
                val hlRect = RectF(card.left + 16f * u, y - 20f * u, card.left + 22f * u + lw, y + 6f * u)
                canvas.drawRoundRect(hlRect, 3f * u, 3f * u, hlPaint)
            }
            canvas.drawText(line, card.left + 20f * u, y, textP)
            charsSoFar += line.length
        }
    }

    /**
     * 2. Social Post Card (X / Reddit / Breaking Post style) for commentary, finance & tech.
     */
    private fun drawSocialPostCard(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        u: Float
    ) {
        val enter = easeOutCubic((progress / 0.28f).coerceIn(0f, 1f))
        val slideY = (1f - enter) * 28f * u
        val card = RectF(bounds.left + 14f * u, bounds.top + 16f * u + slideY, bounds.right - 14f * u, bounds.bottom - 16f * u + slideY)
        drawCardShadow(canvas, card, 14f * u, u)
        canvas.drawRoundRect(card, 14f * u, 14f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF5111827.toInt() })
        canvas.drawRoundRect(card, 14f * u, 14f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f * u; color = 0x5594A3B8
        })

        // Avatar circle + handle + verified badge
        val avX = card.left + 34f * u
        val avY = card.top + 34f * u
        canvas.drawCircle(avX, avY, 17f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16f * u; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val handleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF94A3B8.toInt(); textSize = 12.5f * u }
        val author = scene.headline.ifBlank { "TRENDING POST" }.take(22)
        canvas.drawText(author, avX + 26f * u, avY - 1f * u, nameP)
        // Blue verified dot
        val vX = avX + 26f * u + nameP.measureText(author) + 12f * u
        canvas.drawCircle(vX, avY - 6f * u, 7f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() })
        canvas.drawText("@${author.lowercase().replace(Regex("[^a-z0-9]"), "").take(14)}  •  Just now", avX + 26f * u, avY + 15f * u, handleP)

        // Post body
        val body = scene.graphicCalloutText.ifBlank { scene.line }.trim().take(125)
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF1F5F9.toInt(); textSize = 17f * u }
        drawWrappedText(canvas, body, card.left + 20f * u, avY + 42f * u, card.width() - 40f * u, 24f * u, 3, bodyP)

        // Live-ticking engagement footer
        val likes = (1240 + (progress * 8420).toInt())
        val reposts = (310 + (progress * 2190).toInt())
        val statP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt(); textSize = 13f * u; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawLine(card.left + 18f * u, card.bottom - 36f * u, card.right - 18f * u, card.bottom - 36f * u, Paint().apply { color = 0x26FFFFFF })
        canvas.drawText("♥ $likes    ↻ $reposts    💬 ${reposts / 3}", card.left + 20f * u, card.bottom - 14f * u, statP)
    }

    /**
     * 3. Animated iMessage / WhatsApp style chat thread.
     */
    private fun drawChatBubbleThread(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, u: Float) {
        val card = RectF(bounds.left + 14f * u, bounds.top + 12f * u, bounds.right - 14f * u, bounds.bottom - 12f * u)
        drawCardShadow(canvas, card, 16f * u, u)
        canvas.drawRoundRect(card, 16f * u, 16f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF20F172A.toInt() })

        val raw = scene.graphicCalloutText.ifBlank { scene.line }
        val msgs = raw.split("|", ".", "?").map { it.trim() }.filter { it.length >= 3 }.take(3).ifEmpty {
            listOf(scene.headline.ifBlank { "Wait... did you see this?" }, "Yes, nobody expected it.")
        }
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 15.5f * u }
        var curY = card.top + 22f * u
        msgs.forEachIndexed { idx, msg ->
            val appear = ((progress - idx * 0.25f) / 0.22f).coerceIn(0f, 1f)
            if (appear <= 0f) return@forEachIndexed
            val isOutgoing = idx % 2 == 1
            val text = msg.take(46)
            val tw = min(card.width() * 0.72f, txtP.measureText(text) + 28f * u)
            val bh = 38f * u
            val left = if (isOutgoing) card.right - 18f * u - tw else card.left + 18f * u
            val rect = RectF(left, curY, left + tw, curY + bh)
            val scale = 0.85f + 0.15f * easeOutCubic(appear)
            canvas.save()
            canvas.scale(scale, scale, rect.centerX(), rect.centerY())
            canvas.drawRoundRect(rect, 16f * u, 16f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isOutgoing) 0xFF2563EB.toInt() else 0xFF334155.toInt()
                alpha = (appear * 255).toInt()
            })
            canvas.drawText(text, rect.left + 14f * u, rect.centerY() + 5.5f * u, Paint(txtP).apply { alpha = (appear * 255).toInt() })
            canvas.restore()
            curY += bh + 12f * u
        }
    }

    /**
     * 4. Sleek Tech / App Device Frame with Animated Cursor Glide + Click Ripple.
     */
    private fun drawDeviceMockupCursor(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        progress: Float,
        accentHex: Int,
        u: Float
    ) {
        val frame = RectF(bounds.left + 16f * u, bounds.top + 14f * u, bounds.right - 16f * u, bounds.bottom - 14f * u)
        drawCardShadow(canvas, frame, 16f * u, u)
        canvas.drawRoundRect(frame, 16f * u, 16f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B1120.toInt() })
        canvas.drawRoundRect(frame, 16f * u, 16f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f * u; color = 0xFF475569.toInt()
        })

        // Top browser/app bar
        val barH = 26f * u
        canvas.drawLine(frame.left + 12f * u, frame.top + barH, frame.right - 12f * u, frame.top + barH, Paint().apply { color = 0x33FFFFFF })
        val urlP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF94A3B8.toInt(); textSize = 11.5f * u; typeface = Typeface.MONOSPACE }
        canvas.drawText("https://app.preview/${scene.headline.lowercase().replace(" ", "-").take(18)}", frame.left + 18f * u, frame.top + 18f * u, urlP)

        // Hero UI button target inside screen
        val btn = RectF(frame.centerX() - 88f * u, frame.centerY() + 8f * u, frame.centerX() + 88f * u, frame.centerY() + 48f * u)
        val clicked = progress > 0.62f
        canvas.drawRoundRect(btn, 10f * u, 10f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (clicked) 0xFF22C55E.toInt() else accentHex
        })
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 15f * u; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(scene.headline.ifBlank { "LAUNCH FEATURE" }.take(24), frame.centerX(), frame.top + barH + 34f * u, lblP)
        canvas.drawText(if (clicked) "✓ ACTIVATED" else "TRY NOW →", btn.centerX(), btn.centerY() + 5.5f * u, Paint(lblP).apply { color = 0xFF0B1120.toInt() })

        // Animated cursor gliding to button + click ripple
        val moveT = easeOutCubic((progress / 0.58f).coerceIn(0f, 1f))
        val cx = frame.left + 36f * u + (btn.centerX() - (frame.left + 36f * u)) * moveT
        val cy = frame.bottom - 26f * u + (btn.centerY() - (frame.bottom - 26f * u)) * moveT
        if (clicked) {
            val rip = ((progress - 0.62f) / 0.28f).coerceIn(0f, 1f)
            canvas.drawCircle(cx, cy, (10f + rip * 26f) * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.5f * u; color = Color.argb(((1f - rip) * 220).toInt(), 255, 255, 255)
            })
        }
        val cursor = Path().apply {
            moveTo(cx, cy)
            lineTo(cx, cy + 20f * u)
            lineTo(cx + 6f * u, cy + 15f * u)
            lineTo(cx + 14f * u, cy + 15f * u)
            close()
        }
        canvas.drawPath(cursor, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawPath(cursor, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * u; color = Color.BLACK })
    }

    /**
     * 5. Live Typing Code / AI Prompt Terminal window.
     */
    private fun drawTypingCodeTerminal(canvas: Canvas, bounds: RectF, scene: SceneBeat, elapsedMs: Long, progress: Float, u: Float) {
        val box = RectF(bounds.left + 12f * u, bounds.top + 12f * u, bounds.right - 12f * u, bounds.bottom - 12f * u)
        drawCardShadow(canvas, box, 12f * u, u)
        canvas.drawRoundRect(box, 12f * u, 12f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF50D1117.toInt() })
        canvas.drawRoundRect(box, 12f * u, 12f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f * u; color = 0xFF30363D.toInt()
        })

        // Traffic lights
        val dots = intArrayOf(0xFFFF5F56.toInt(), 0xFFFFBD2E.toInt(), 0xFF27C93F.toInt())
        dots.forEachIndexed { idx, col ->
            canvas.drawCircle(box.left + (20f + idx * 16f) * u, box.top + 18f * u, 5f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        }

        val fullText = scene.graphicCalloutText.ifBlank {
            "$ run --topic \"${scene.headline.ifBlank { "ai_pipeline" }}\"\n> Analyzing ${scene.line.take(36)}...\n✓ Status: 100% READY"
        }
        val visibleCount = (fullText.length * progress.coerceIn(0f, 1f)).toInt().coerceAtLeast(1)
        val typed = fullText.take(visibleCount)
        val blink = ((elapsedMs / 360L) % 2L) == 0L
        val codeLines = (typed + if (blink) "▋" else "").lines().take(5)

        val codeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 14f * u
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        codeLines.forEachIndexed { idx, ln ->
            codeP.color = when {
                ln.startsWith("$") -> 0xFF38BDF8.toInt()
                ln.startsWith("✓") -> 0xFF4ADE80.toInt()
                ln.startsWith(">") -> 0xFFFACC15.toInt()
                else -> 0xFFE2E8F0.toInt()
            }
            canvas.drawText(ln.take(44), box.left + 16f * u, box.top + (46f + idx * 22f) * u, codeP)
        }
    }

    /**
     * 6. Finance Candlestick Chart & Rolling Revenue / Number Ticker.
     */
    private fun drawFinanceCandlestickTicker(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, u: Float) {
        val card = RectF(bounds.left + 12f * u, bounds.top + 12f * u, bounds.right - 12f * u, bounds.bottom - 12f * u)
        drawCardShadow(canvas, card, 14f * u, u)
        canvas.drawRoundRect(card, 14f * u, 14f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF50B1320.toInt() })

        // Parse first numeric figure from scene for rolling counter
        val numMatch = Regex("""(\$|€|£|₹)?(\d+(?:[.,]\d+)?)\s*(%|[BMKbm k])?""").find("${scene.graphicCalloutText} ${scene.line}")
        val prefix = numMatch?.groupValues?.getOrNull(1).orEmpty().ifBlank { "$" }
        val targetVal = numMatch?.groupValues?.getOrNull(2)?.replace(",", "")?.toFloatOrNull() ?: 248.5f
        val suffix = numMatch?.groupValues?.getOrNull(3).orEmpty().trim().uppercase().ifBlank { "M" }
        val curVal = targetVal * easeOutCubic(progress)
        val formatted = if (targetVal >= 100f) "${prefix}${curVal.toInt()}$suffix" else "${prefix}${"%.1f".format(curVal)}$suffix"

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4ADE80.toInt(); textSize = 24f * u; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("$formatted  ▲", card.left + 18f * u, card.top + 34f * u, hdrP)
        canvas.drawText(scene.headline.ifBlank { "MARKET GROWTH" }.take(24), card.left + 18f * u, card.top + 54f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt(); textSize = 12f * u
        })

        // Animated candlesticks
        val chartTop = card.top + 66f * u
        val chartBottom = card.bottom - 16f * u
        val chartH = max(20f, chartBottom - chartTop)
        val count = 10
        val stepW = (card.width() - 36f * u) / count
        val candles = listOf(0.28f, 0.36f, 0.31f, 0.48f, 0.44f, 0.62f, 0.58f, 0.74f, 0.81f, 0.94f)
        val wickP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f * u }
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until count) {
            val reveal = ((progress * count) - i).coerceIn(0f, 1f)
            if (reveal <= 0f) continue
            val prev = if (i == 0) 0.22f else candles[i - 1]
            val cur = candles[i]
            val isUp = cur >= prev
            val col = if (isUp) 0xFF22C55E.toInt() else 0xFFEF4444.toInt()
            val cx = card.left + 18f * u + stepW * (i + 0.5f)
            val y1 = chartBottom - prev * chartH * reveal
            val y2 = chartBottom - cur * chartH * reveal
            wickP.color = col; bodyP.color = col
            canvas.drawLine(cx, min(y1, y2) - 8f * u, cx, max(y1, y2) + 8f * u, wickP)
            canvas.drawRoundRect(RectF(cx - stepW * 0.28f, min(y1, y2), cx + stepW * 0.28f, max(y1, y2).coerceAtLeast(min(y1, y2) + 5f * u)), 2f * u, 2f * u, bodyP)
        }
    }

    /**
     * 7. Before / After Wipe & Spec Battle Comparison Card.
     */
    private fun drawBeforeAfterWipe(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, u: Float) {
        val card = RectF(bounds.left + 12f * u, bounds.top + 12f * u, bounds.right - 12f * u, bounds.bottom - 12f * u)
        drawCardShadow(canvas, card, 12f * u, u)
        val parts = scene.graphicCalloutText.split(" vs ", "|", "->").map { it.trim() }.filter { it.isNotEmpty() }
        val leftLabel = parts.getOrElse(0) { "BEFORE" }.take(16).uppercase()
        val rightLabel = parts.getOrElse(1) { "AFTER" }.take(16).uppercase()

        val wipeX = card.left + card.width() * (0.18f + 0.64f * easeOutCubic(progress))
        canvas.save()
        canvas.clipRect(card)
        // Left panel
        canvas.drawRect(card.left, card.top, wipeX, card.bottom, Paint().apply { color = 0xF21E293B.toInt() })
        // Right panel
        canvas.drawRect(wipeX, card.top, card.right, card.bottom, Paint().apply { color = 0xF2064E3B.toInt() })
        // Glowing divider bar
        canvas.drawLine(wipeX, card.top, wipeX, card.bottom, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 3.5f * u })
        canvas.drawCircle(wipeX, card.centerY(), 14f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        canvas.drawText("⇄", wipeX, card.centerY() + 5f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 15f * u; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
        })
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 15f * u; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText(leftLabel, card.left + 16f * u, card.top + 28f * u, lblP)
        canvas.drawText(rightLabel, card.right - 16f * u - lblP.measureText(rightLabel), card.top + 28f * u, lblP)
        canvas.restore()
    }

    /**
     * 8. Live Reactive Audio Spectrum Visualizer (Podcast / Music / Commentary).
     */
    private fun drawAudioSpectrumPulse(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        elapsedMs: Long,
        accentHex: Int,
        u: Float,
        speechEnergy: Float
    ) {
        val card = RectF(bounds.left + 12f * u, bounds.top + 16f * u, bounds.right - 12f * u, bounds.bottom - 16f * u)
        canvas.drawRoundRect(card, 14f * u, 14f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD90B1120.toInt() })
        val bars = 24
        val barSpace = (card.width() - 32f * u) / bars
        val t = elapsedMs / 1000f
        val energy = (0.28f + speechEnergy.coerceIn(0f, 1f) * 0.72f)
        val barP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(card.left, card.top, card.right, card.bottom, accentHex, 0xFF38BDF8.toInt(), Shader.TileMode.CLAMP)
        }
        for (i in 0 until bars) {
            val wave = abs(sin(t * 7.5f + i * 0.65f) * cos(t * 3.1f + i * 0.35f))
            val h = max(8f * u, (card.height() * 0.68f) * wave * energy)
            val bx = card.left + 16f * u + i * barSpace
            canvas.drawRoundRect(RectF(bx, card.centerY() - h / 2f, bx + barSpace * 0.62f, card.centerY() + h / 2f), 4f * u, 4f * u, barP)
        }
    }

    /**
     * 9. PNGTuber / Reactive Talking Host Avatar synced to voiceover energy.
     */
    private fun drawPngTuberAvatar(
        canvas: Canvas,
        bounds: RectF,
        scene: SceneBeat,
        elapsedMs: Long,
        accentHex: Int,
        u: Float,
        speechEnergy: Float
    ) {
        val talking = speechEnergy > 0.14f
        val bounceY = if (talking) -abs(sin(elapsedMs / 95.0).toFloat()) * 11f * u else 0f
        val cx = bounds.centerX()
        val cy = bounds.centerY() + bounceY
        val r = min(bounds.width(), bounds.height()) * 0.34f

        // Halo ring pulses with voice
        canvas.drawCircle(cx, cy, r * (1.12f + speechEnergy * 0.16f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f * u; color = accentHex; alpha = if (talking) 220 else 90
        })
        // Avatar head badge
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt() })
        canvas.drawCircle(cx, cy, r * 0.88f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE68A.toInt() })
        // Eyes
        val eyeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
        canvas.drawCircle(cx - r * 0.28f, cy - r * 0.14f, r * 0.11f, eyeP)
        canvas.drawCircle(cx + r * 0.28f, cy - r * 0.14f, r * 0.11f, eyeP)
        // Animated mouth synced to speech energy
        val mouthOpen = if (talking) r * (0.14f + speechEnergy * 0.26f) else r * 0.04f
        canvas.drawOval(RectF(cx - r * 0.24f, cy + r * 0.18f - mouthOpen / 2f, cx + r * 0.24f, cy + r * 0.18f + mouthOpen), eyeP)
    }

    /**
     * 10. Education / Science Whiteboard Step-by-Step Flowchart.
     */
    private fun drawWhiteboardFlowchart(canvas: Canvas, bounds: RectF, scene: SceneBeat, progress: Float, accentHex: Int, u: Float) {
        val board = RectF(bounds.left + 10f * u, bounds.top + 12f * u, bounds.right - 10f * u, bounds.bottom - 12f * u)
        drawCardShadow(canvas, board, 10f * u, u)
        canvas.drawRoundRect(board, 10f * u, 10f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8FAFC.toInt() })
        canvas.drawRoundRect(board, 10f * u, 10f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f * u; color = 0xFF334155.toInt()
        })

        val steps = scene.graphicCalloutText.split("->", "|", ",").map { it.trim() }.filter { it.isNotEmpty() }.take(3).ifEmpty {
            listOf("1. CAUSE", "2. MECHANISM", "3. RESULT")
        }
        val boxW = (board.width() - 56f * u) / steps.size
        val boxH = 54f * u
        val cy = board.centerY()
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt(); textSize = 13.5f * u; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
        }
        steps.forEachIndexed { idx, step ->
            val appear = ((progress * steps.size) - idx).coerceIn(0f, 1f)
            if (appear <= 0f) return@forEachIndexed
            val left = board.left + 16f * u + idx * (boxW + 12f * u)
            val r = RectF(left, cy - boxH / 2f, left + boxW, cy + boxH / 2f)
            canvas.drawRoundRect(r, 8f * u, 8f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (idx == steps.lastIndex) accentHex else 0xFFE2E8F0.toInt() })
            canvas.drawRoundRect(r, 8f * u, 8f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * u; color = 0xFF0F172A.toInt() })
            canvas.drawText(step.take(16), r.centerX(), r.centerY() + 5f * u, txtP)
            if (idx < steps.lastIndex && appear > 0.6f) {
                canvas.drawLine(r.right + 2f * u, cy, r.right + 10f * u, cy, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt(); strokeWidth = 2.5f * u })
            }
        }
    }

    private fun drawWrappedText(canvas: Canvas, text: String, x: Float, startY: Float, maxW: Float, stepY: Float, maxLines: Int, paint: Paint) {
        var cur = ""
        var lineIdx = 0
        for (w in text.split(Regex("\\s+"))) {
            val cand = if (cur.isEmpty()) w else "$cur $w"
            if (paint.measureText(cand) <= maxW) {
                cur = cand
            } else {
                canvas.drawText(cur, x, startY + lineIdx * stepY, paint)
                lineIdx++
                if (lineIdx >= maxLines) return
                cur = w
            }
        }
        if (cur.isNotEmpty() && lineIdx < maxLines) {
            canvas.drawText(cur, x, startY + lineIdx * stepY, paint)
        }
    }
}
