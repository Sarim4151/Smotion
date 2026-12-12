package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * v10.9 Cinema Documentary Motion-Graphics Kit (inspired by premium Netflix/Lemmino/Roanoke documentaries):
 * - Subtle corner documentary HUD (replaces jarring black full-screen chapter interstitials)
 * - Big tracked display typography & rolling stat counters with thin gold accent rule
 * - Minimalist dark glass route card (ORIGIN ---> DESTINATION)
 * - Clean hairline pointer callouts with glowing anchor dots
 * - Horizontal animated gold milestone timeline (1587 - 1588 - 1589 - 1590)
 * - Staggered dash-bullet reveals (— NO BODIES / — NO GRAVES / — NO STRUGGLE)
 * - 3-Card numbered theory row (01 STARVED? | 02 TAKEN? | 03 WALKED AWAY?)
 */
object CinemaEditorialKit {

    private const val GOLD = 0xFFE2B34B.toInt()
    private const val GOLD_DIM = 0x99E2B34B.toInt()
    private const val GLASS_BG = 0xCC0D1117.toInt()
    private const val GLASS_BORDER = 0x55E2B34B.toInt()

    private fun easeOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val inv = 1f - c
        return 1f - inv * inv * inv
    }

    /**
     * Subtle non-intrusive Corner HUD (top-left chapter/title, top-right tag, bottom-right 01 / 08).
     * Never interrupts clips with a black screen.
     */
    fun drawDocumentaryCornerHud(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneBeat,
        sceneIndex: Int,
        totalScenes: Int,
        channelWatermark: String,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val padX = width * 0.045f
        val topY = height * 0.042f

        val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCECE8DF.toInt()
            textSize = 20f * unit
            letterSpacing = 0.14f
            typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f * unit, 0f, 1.5f * unit, 0xAA000000.toInt())
        }

        val leftLabel = scene.chapterTitle.trim()
            .ifBlank { channelWatermark.trim().ifBlank { "WHAT, IF AND WHY?" } }
            .uppercase()
            .take(34)

        canvas.drawText(leftLabel, padX, topY + 20f * unit, hudPaint)

        // Subtle gold underline below top-left label
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            strokeWidth = 2.2f * unit
            strokeCap = Paint.Cap.ROUND
        }
        val ruleW = min(hudPaint.measureText(leftLabel) * 0.42f, 120f * unit)
        canvas.drawLine(padX, topY + 30f * unit, padX + ruleW, topY + 30f * unit, rulePaint)

        // v10.31: Top-right kept clean for the circular channel seal without duplicate headline clutter.

        // Bottom-right crisp scene counter: 01 / 08
        val counterText = String.format("%02d / %02d", sceneIndex + 1, max(1, totalScenes))
        val counterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xBBECE8DF.toInt()
            textSize = 20f * unit
            letterSpacing = 0.12f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f * unit, 0f, 1.5f * unit, 0xAA000000.toInt())
        }
        val counterY = if (height > width) height * 0.795f else height - height * 0.032f
        canvas.drawText(counterText, width - padX, counterY, counterPaint)
    }

    /**
     * Big Centered Rolling Stat / Year / Keyword Reveal with thin gold horizontal rule
     * (e.g., "1587", "117 PEOPLE", "400+ YEARS UNSOLVED", "CROATOAN").
     */
    fun drawBigStatReveal(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        headline: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val enterT = easeOutCubic(elapsedMs / 480f)
        val countT = easeOutCubic(((elapsedMs - 80L) / 950f).coerceIn(0f, 1f))
        val raw = calloutText.trim().ifBlank { headline.trim().ifBlank { "100%" } }

        // Split numeric hero vs subtitle label if possible (e.g. "117 PEOPLE" -> "117" + "PEOPLE")
        val numMatch = Regex("""^([\$€£₹]?\s*\d[\d,\.]*\s*[+%]?(?:\s*(?:BILLION|MILLION|THOUSAND|K|M|B))?)\s*(.*)$""", RegexOption.IGNORE_CASE).find(raw)
        val heroRaw = numMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() } ?: raw.substringBefore("|").trim()
        val subRaw = numMatch?.groupValues?.get(2)?.trim()?.takeIf { it.isNotBlank() }
            ?: raw.substringAfter("|", "").trim().ifBlank {
                if (numMatch != null) trimToWordBoundary(headline, 28).uppercase() else ""
            }

        // v10.29 Smart Year vs. Quantity formatting: years (1000..2099 without currency/unit) NEVER get commas
        val displayHero = Regex("""\d[\d,]*""").find(heroRaw)?.let { m ->
            val cleanNum = m.value.replace(",", "").toLongOrNull()
            if (cleanNum != null && cleanNum in 5..999_999_999L) {
                val isYear = isLikelyCalendarYear(cleanNum, heroRaw, subRaw)
                val isStaticId = isStaticIdentifierOrDate(cleanNum, heroRaw, subRaw)
                val formatted = when {
                    isYear || isStaticId -> cleanNum.toString()
                    else -> {
                        val cur = (cleanNum * countT).toLong().coerceAtLeast(1L)
                        if (cleanNum >= 1000L || m.value.contains(",")) String.format(java.util.Locale.US, "%,d", cur) else cur.toString()
                    }
                }
                heroRaw.replaceRange(m.range, formatted)
            } else heroRaw
        } ?: heroRaw

        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val slideY = (1f - enterT) * 26f * unit
        val alphaInt = (enterT * 255f).toInt().coerceIn(0, 255)

        // Subtle dark radial scrim behind typography for crisp legibility
        val scrimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alphaInt * 0.48f).toInt(), 8, 10, 14)
        }
        val pillW = min(bounds.width() * 0.92f, max(320f * unit, bounds.width() * 0.68f))
        val pillH = min(bounds.height() * 0.72f, 210f * unit)
        canvas.drawRoundRect(
            RectF(cx - pillW / 2f, cy - pillH / 2f + slideY, cx + pillW / 2f, cy + pillH / 2f + slideY),
            16f * unit, 16f * unit, scrimP
        )

        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, 248, 246, 240)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(12f * unit, 0f, 4f * unit, 0xCC000000.toInt())
        }
        FrameLayoutEngine.fitTextSize(heroPaint, displayHero.uppercase(), pillW * 0.88f, 96f * unit, 34f * unit)
        val heroY = cy - 6f * unit + slideY
        canvas.drawText(displayHero.uppercase(), cx, heroY, heroPaint)

        // Thin gold accent horizontal divider
        val ruleHalf = min(pillW * 0.24f, 110f * unit) * enterT
        val ruleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, 226, 179, 75)
            strokeWidth = 3.5f * unit
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx - ruleHalf, heroY + 20f * unit, cx + ruleHalf, heroY + 20f * unit, ruleP)

        if (subRaw.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alphaInt, 226, 179, 75)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.22f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setShadowLayer(6f * unit, 0f, 2f * unit, 0xAA000000.toInt())
            }
            FrameLayoutEngine.fitTextSize(subPaint, subRaw.uppercase(), pillW * 0.86f, 26f * unit, 13f * unit)
            canvas.drawText(subRaw.uppercase(), cx, heroY + 58f * unit, subPaint)
        }
    }

    /**
     * Minimalist Dark Glass Route Card (ENGLAND 1587 ---> ROANOKE 1587 over ATLANTIC OCEAN).
     */
    fun drawGlassRouteCard(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val enterT = easeOutCubic(elapsedMs / 420f)
        val routeT = easeOutCubic(((progress - 0.08f) / 0.62f).coerceIn(0f, 1f))
        val parts = calloutText.split("->", "→", "|", " to ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val origin = (parts.firstOrNull() ?: "ORIGIN").uppercase().take(18)
        val dest = (parts.lastOrNull()?.takeIf { parts.size >= 2 } ?: "DESTINATION").uppercase().take(18)
        val midLabel = if (parts.size >= 3) parts[1].uppercase().take(18) else "ROUTE"

        val cardW = min(bounds.width() * 0.92f, 680f * unit)
        val cardH = min(bounds.height() * 0.68f, 210f * unit)
        val card = RectF(
            bounds.centerX() - cardW / 2f,
            bounds.centerY() - cardH / 2f + (1f - enterT) * 24f * unit,
            bounds.centerX() + cardW / 2f,
            bounds.centerY() + cardH / 2f + (1f - enterT) * 24f * unit
        )

        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GLASS_BG }
        val brdP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GLASS_BORDER; style = Paint.Style.STROKE; strokeWidth = 1.8f * unit
        }
        canvas.drawRoundRect(card, 14f * unit, 14f * unit, bgP)

        // Subtle coordinate grid inside glass card
        canvas.save()
        val clipPath = Path().apply { addRoundRect(card, 14f * unit, 14f * unit, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x18FFFFFF; strokeWidth = 1f * unit }
        val step = 34f * unit
        var gx = card.left + step
        while (gx < card.right) { canvas.drawLine(gx, card.top, gx, card.bottom, gridP); gx += step }
        var gy = card.top + step
        while (gy < card.bottom) { canvas.drawLine(card.left, gy, card.right, gy, gridP); gy += step }
        canvas.restore()
        canvas.drawRoundRect(card, 14f * unit, 14f * unit, brdP)

        val p1x = card.left + cardW * 0.20f
        val p2x = card.right - cardW * 0.20f
        val py = card.centerY() + 6f * unit
        val ctrlX = card.centerX()
        val ctrlY = card.top + cardH * 0.16f

        // Animated dashed gold arc
        val arcPath = Path().apply {
            moveTo(p1x, py)
            val segs = 24
            for (k in 1..segs) {
                val ft = (k / segs.toFloat()) * routeT
                val inv = 1f - ft
                val sx = inv * inv * p1x + 2f * inv * ft * ctrlX + ft * ft * p2x
                val sy = inv * inv * py + 2f * inv * ft * ctrlY + ft * ft * py
                lineTo(sx, sy)
            }
        }
        val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            style = Paint.Style.STROKE
            strokeWidth = 3f * unit
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(10f * unit, 7f * unit), 0f)
        }
        canvas.drawPath(arcPath, dashP)

        // Moving gold dot along arc
        val invT = 1f - routeT
        val dotX = invT * invT * p1x + 2f * invT * routeT * ctrlX + routeT * routeT * p2x
        val dotY = invT * invT * py + 2f * invT * routeT * ctrlY + routeT * routeT * py
        canvas.drawCircle(dotX, dotY, 5.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD })

        // Endpoint rings
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2.6f * unit
        }
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GLASS_BG }
        for (px in listOf(p1x, p2x)) {
            canvas.drawCircle(px, py, 9f * unit, fillP)
            canvas.drawCircle(px, py, 9f * unit, ringP)
            canvas.drawCircle(px, py, 3.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD })
        }

        // Labels
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
            typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        FrameLayoutEngine.fitTextSize(lblP, origin, cardW * 0.34f, 24f * unit, 13f * unit)
        canvas.drawText(origin, p1x, py + 36f * unit, lblP)
        FrameLayoutEngine.fitTextSize(lblP, dest, cardW * 0.34f, 24f * unit, 13f * unit)
        canvas.drawText(dest, p2x, py + 36f * unit, lblP)

        val midP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88ECE8DF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = 15f * unit
            letterSpacing = 0.24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(midLabel, card.centerX(), py + 24f * unit, midP)
    }

    /**
     * Clean Hairline Pointer Callout (dot anchor + crisp angled leader line + sleek dark tag box).
     */
    fun drawPointerCallout(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val t = easeOutCubic(elapsedMs / 520f)
        val labels = calloutText.split("|").map { it.trim() }.filter { it.isNotEmpty() }.take(2)
            .ifEmpty { listOf("KEY DETAIL") }

        labels.forEachIndexed { idx, rawLabel ->
            val label = rawLabel.uppercase().take(28)
            val fromLeft = idx % 2 == 0
            val anchorX = if (fromLeft) bounds.centerX() - bounds.width() * 0.08f else bounds.centerX() + bounds.width() * 0.10f
            val anchorY = if (idx == 0) bounds.centerY() + bounds.height() * 0.05f else bounds.centerY() - bounds.height() * 0.12f
            val boxCx = if (fromLeft) bounds.left + bounds.width() * 0.24f else bounds.right - bounds.width() * 0.24f
            val boxCy = if (idx == 0) bounds.top + bounds.height() * 0.24f else bounds.bottom - bounds.height() * 0.24f

            val curX = anchorX + (boxCx - anchorX) * t
            val curY = anchorY + (boxCy - anchorY) * t

            // Hairline leader line
            val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xDDECE8DF.toInt()
                strokeWidth = 2.2f * unit
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(anchorX, anchorY, curX, curY, lineP)

            // Pinpoint anchor dot with subtle halo
            canvas.drawCircle(anchorX, anchorY, 8f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD_DIM })
            canvas.drawCircle(anchorX, anchorY, 4f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            if (t > 0.35f) {
                val boxAlpha = (((t - 0.35f) / 0.65f).coerceIn(0f, 1f) * 255f).toInt()
                val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(boxAlpha, 248, 246, 240)
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.12f
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                FrameLayoutEngine.fitTextSize(txtP, label, bounds.width() * 0.42f, 22f * unit, 13f * unit)
                val tw = txtP.measureText(label) + 28f * unit
                val th = 40f * unit
                val tagRect = RectF(boxCx - tw / 2f, boxCy - th / 2f, boxCx + tw / 2f, boxCy + th / 2f)
                canvas.drawRoundRect(tagRect, 6f * unit, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((boxAlpha * 0.86f).toInt(), 12, 15, 20)
                })
                canvas.drawRoundRect(tagRect, 6f * unit, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((boxAlpha * 0.65f).toInt(), 226, 179, 75)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f * unit
                })
                val fm = txtP.fontMetrics
                canvas.drawText(label, boxCx, boxCy - (fm.ascent + fm.descent) / 2f, txtP)
            }
        }
    }

    /**
     * Horizontal Animated Gold Milestone Timeline (3 YEARS -> 1587 • 1588 • 1589 • 1590).
     */
    fun drawGoldMilestoneTimeline(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        headline: String,
        progress: Float,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val items = calloutText.split("|", "->", "—").map { it.trim() }.filter { it.isNotEmpty() }.take(4)
            .ifEmpty { listOf("PAST", "DISCOVERY", "TODAY") }
        val fillT = easeOutCubic((progress / 0.72f).coerceIn(0f, 1f))
        val cx = bounds.centerX()
        val cy = bounds.centerY()

        // Scrim card
        val cardW = min(bounds.width() * 0.94f, 760f * unit)
        val cardH = min(bounds.height() * 0.76f, 240f * unit)
        val card = RectF(cx - cardW / 2f, cy - cardH / 2f, cx + cardW / 2f, cy + cardH / 2f)
        canvas.drawRoundRect(card, 14f * unit, 14f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GLASS_BG })
        canvas.drawRoundRect(card, 14f * unit, 14f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GLASS_BORDER; style = Paint.Style.STROKE; strokeWidth = 1.6f * unit
        })

        // Top headline
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleText = headline.ifBlank { "TIMELINE" }.uppercase().take(24)
        FrameLayoutEngine.fitTextSize(titleP, titleText, cardW * 0.86f, 44f * unit, 20f * unit)
        canvas.drawText(titleText, cx, card.top + 60f * unit, titleP)

        // Track & animated gold bar
        val barLeft = card.left + 54f * unit
        val barRight = card.right - 54f * unit
        val barY = card.centerY() + 18f * unit
        val trackP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF; strokeWidth = 4.5f * unit; strokeCap = Paint.Cap.ROUND }
        val goldP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; strokeWidth = 5f * unit; strokeCap = Paint.Cap.ROUND }
        canvas.drawLine(barLeft, barY, barRight, barY, trackP)
        canvas.drawLine(barLeft, barY, barLeft + (barRight - barLeft) * fillT, barY, goldP)

        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xDDECE8DF.toInt()
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val count = items.size
        items.forEachIndexed { idx, label ->
            val frac = if (count <= 1) 0.5f else idx.toFloat() / (count - 1).toFloat()
            val x = barLeft + (barRight - barLeft) * frac
            val reached = fillT >= frac - 0.04f
            canvas.drawCircle(x, barY, if (reached) 8.5f * unit else 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (reached) GOLD else 0x88CCCCCC.toInt()
            })
            if (reached) {
                canvas.drawCircle(x, barY, 3.5f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
            FrameLayoutEngine.fitTextSize(lblP, label.uppercase(), (cardW / count) * 0.85f, 22f * unit, 12f * unit)
            canvas.drawText(label.uppercase(), x, barY + 38f * unit, lblP)
        }
    }

    /**
     * Staggered Dash-Bullet Reveal (— NO BODIES / — NO GRAVES / — NO STRUGGLE).
     */
    fun drawStaggeredDashBullets(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        line: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val sourceText = if (calloutText.contains("|")) calloutText else line.ifBlank { calloutText }
        val noMatches = Regex("""\bno\s+[a-z0-9\s'-]{2,26}""", RegexOption.IGNORE_CASE)
            .findAll(sourceText)
            .map { it.value.trim().trimEnd('.', ',', ';', '!', '?') }
            .toList()
        val items = when {
            calloutText.contains("|") -> calloutText.split("|").map { it.trim() }.filter { it.length >= 2 }.take(4)
            noMatches.size >= 2 -> noMatches.take(4)
            else -> sourceText.split(Regex("""[,;.]|\band\b""", RegexOption.IGNORE_CASE))
                .map { it.trim() }
                .filter { it.length in 3..34 }
                .take(3)
                .ifEmpty { listOf(calloutText.ifBlank { "KEY EVIDENCE" }) }
        }

        val cx = bounds.centerX()
        val rowH = 54f * unit
        val totalH = items.size * rowH
        val startY = bounds.centerY() - totalH / 2f + rowH * 0.5f

        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            letterSpacing = 0.14f
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(8f * unit, 0f, 3f * unit, 0xCC000000.toInt())
        }
        val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 3.5f * unit
            strokeCap = Paint.Cap.ROUND
        }

        items.forEachIndexed { idx, item ->
            val delay = idx * 380L
            val t = easeOutCubic(((elapsedMs - delay) / 360f).coerceIn(0f, 1f))
            if (t <= 0.01f) return@forEachIndexed
            val alpha = (t * 255f).toInt().coerceIn(0, 255)
            val y = startY + idx * rowH + (1f - t) * 16f * unit
            val txt = item.uppercase().take(28)
            FrameLayoutEngine.fitTextSize(textP, txt, bounds.width() * 0.72f, 34f * unit, 18f * unit)
            val tw = textP.measureText(txt)
            val dashW = 24f * unit
            val gap = 14f * unit
            val leftX = cx - (dashW + gap + tw) / 2f

            // Subtle dark pill behind each bullet
            canvas.drawRoundRect(
                RectF(leftX - 18f * unit, y - 28f * unit, leftX + dashW + gap + tw + 18f * unit, y + 14f * unit),
                8f * unit, 8f * unit,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((alpha * 0.65f).toInt(), 10, 13, 18) }
            )

            dashP.color = Color.argb(alpha, 226, 179, 75)
            canvas.drawLine(leftX, y - 8f * unit, leftX + dashW, y - 8f * unit, dashP)

            textP.color = Color.argb(alpha, 248, 246, 240)
            canvas.drawText(txt, leftX + dashW + gap, y, textP)
        }
    }

    /**
     * 3-Card Numbered Theory Row (01 STARVED? | 02 TAKEN? | 03 WALKED AWAY?).
     */
    fun drawNumberedTheoryCards(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        line: String,
        elapsedMs: Long,
        unit: Float,
        customTypeface: Typeface? = null
    ) {
        val rawItems = calloutText.split("|", ";", "/").map { it.trim() }.filter { it.isNotEmpty() }
        val items = if (rawItems.size >= 2) {
            rawItems.take(3)
        } else {
            line.split(Regex("""\?|\bor\b|,""", RegexOption.IGNORE_CASE))
                .map { it.trim().trimEnd('.', '?', '!') }
                .filter { it.length in 3..26 }
                .take(3)
                .ifEmpty { listOf("THEORY ONE", "THEORY TWO", "THEORY THREE") }
        }

        val count = items.size.coerceIn(2, 3)
        val gap = 16f * unit
        val totalW = min(bounds.width() * 0.94f, 820f * unit)
        val cardW = (totalW - gap * (count - 1)) / count
        val cardH = min(bounds.height() * 0.56f, 136f * unit)
        val startX = bounds.centerX() - totalW / 2f
        val topY = bounds.centerY() - cardH / 2f

        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 20f * unit
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        items.take(count).forEachIndexed { idx, label ->
            val delay = idx * 340L
            val t = easeOutCubic(((elapsedMs - delay) / 360f).coerceIn(0f, 1f))
            if (t <= 0.01f) return@forEachIndexed
            val alpha = (t * 255f).toInt().coerceIn(0, 255)
            val x = startX + idx * (cardW + gap)
            val yOff = (1f - t) * 20f * unit
            val r = RectF(x, topY + yOff, x + cardW, topY + cardH + yOff)

            canvas.drawRoundRect(r, 12f * unit, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((alpha * 0.88f).toInt(), 12, 16, 22)
            })
            canvas.drawRoundRect(r, 12f * unit, 12f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((alpha * 0.78f).toInt(), 226, 179, 75)
                style = Paint.Style.STROKE
                strokeWidth = 2f * unit
            })

            numP.color = Color.argb(alpha, 226, 179, 75)
            canvas.drawText(String.format("%02d", idx + 1), r.centerX(), r.top + 38f * unit, numP)

            val txt = trimToWordBoundary(label, 34).uppercase()
            titleP.color = Color.argb(alpha, 248, 246, 240)
            FrameLayoutEngine.drawWrappedCenteredText(
                canvas = canvas,
                text = txt,
                cx = r.centerX(),
                centerY = r.centerY() + 18f * unit,
                maxWidth = cardW * 0.88f,
                paint = titleP,
                idealSize = 21f * unit,
                minSize = 11f * unit,
                maxLines = 2
            )
        }
    }

    /** Translucent masking-tape strips pinning top corners of paper cutouts (Vox / Johnny Harris look). */
    fun drawMaskingTapeCornerStrips(
        canvas: Canvas,
        bmpWidth: Float,
        bmpHeight: Float,
        unit: Float,
        elapsedMs: Long
    ) {
        val alphaFrac = ((elapsedMs - 140L) / 220f).coerceIn(0f, 1f)
        if (alphaFrac <= 0.02f) return
        val tapeW = (bmpWidth * 0.24f).coerceIn(28f, 90f)
        val tapeH = (tapeW * 0.34f).coerceIn(10f, 30f)
        val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((185 * alphaFrac).toInt(), 238, 224, 186)
        }
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = Color.argb((110 * alphaFrac).toInt(), 150, 130, 95)
        }
        canvas.save()
        canvas.translate(-bmpWidth * 0.42f, -bmpHeight * 0.44f)
        canvas.rotate(-32f)
        val rL = RectF(-tapeW * 0.5f, -tapeH * 0.5f, tapeW * 0.5f, tapeH * 0.5f)
        canvas.drawRect(rL, tapePaint)
        canvas.drawRect(rL, edgePaint)
        canvas.restore()

        canvas.save()
        canvas.translate(bmpWidth * 0.42f, -bmpHeight * 0.44f)
        canvas.rotate(29f)
        val rR = RectF(-tapeW * 0.5f, -tapeH * 0.5f, tapeW * 0.5f, tapeH * 0.5f)
        canvas.drawRect(rR, tapePaint)
        canvas.drawRect(rR, edgePaint)
        canvas.restore()
    }

    /** Johnny Harris style translucent angled highlighter marker sweep under/over key text. */
    fun drawHighlighterSweep(
        canvas: Canvas,
        rect: RectF,
        progress: Float,
        colorHex: Int = 0xFFFFD54F.toInt()
    ) {
        val sweep = (progress / 0.42f).coerceIn(0f, 1f)
        if (sweep <= 0.01f) return
        val ease = 1f - (1f - sweep) * (1f - sweep)
        val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(128, Color.red(colorHex), Color.green(colorHex), Color.blue(colorHex))
        }
        canvas.save()
        canvas.skew(-0.14f, 0f)
        val endX = rect.left + rect.width() * ease
        canvas.drawRect(rect.left, rect.top, endX, rect.bottom, hlPaint)
        canvas.restore()
    }

    /**
     * Distinguishes calendar years (e.g., 1587, 1969, 2024) from countable quantities (e.g., 1,500 people, $1,587).
     */
    fun isLikelyCalendarYear(num: Long, heroText: String, contextText: String = ""): Boolean {
        if (num !in 1000L..2099L) return false
        val combined = "$heroText $contextText".lowercase()
        if (heroText.contains("$") || heroText.contains("€") || heroText.contains("£") || heroText.contains("₹") || heroText.contains("%") || heroText.contains("+")) {
            return false
        }
        val quantityUnits = Regex("\\b(people|settlers|colonists|soldiers|men|women|victims|deaths|ships|miles|km|kilometers|meters|feet|tons|kg|pounds|dollars|rupees|euros|views|subscribers|species|times|percent|million|billion|thousand|years\\s+(?:ago|later|old|long|unsolved))\\b")
        if (quantityUnits.containsMatchIn(heroText.lowercase())) return false
        if (Regex("\\b(in|by|since|from|circa|around|year|january|february|march|april|may|june|july|august|september|october|november|december)\\s+$num\\b").containsMatchIn(combined)) {
            return true
        }
        return !quantityUnits.containsMatchIn(combined)
    }

    /**
     * v10.44 Prevents flight numbers (Flight 305), aircraft models (Boeing 727), calendar dates (Nov 24),
     * and case/file numbers from counting up awkwardly like stat counters.
     */
    fun isStaticIdentifierOrDate(num: Long, heroText: String, contextText: String = ""): Boolean {
        val combined = "$heroText $contextText".lowercase()
        if (heroText.contains("$") || heroText.contains("€") || heroText.contains("£") || heroText.contains("₹") || heroText.contains("%") || heroText.contains("+")) {
            return false
        }
        val idPatterns = Regex(
            "\\b(flight|boeing|airbus|jet|plane|model|case|file|archive|chapter|part|act|room|seat|gate|route|highway|january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|oct|nov|dec)\\b"
        )
        if (idPatterns.containsMatchIn(combined)) return true
        return false
    }

    /** Trims text cleanly at a word boundary without slicing words in half. */
    fun trimToWordBoundary(text: String, maxChars: Int): String {
        val clean = text.trim()
        if (clean.length <= maxChars) return clean
        val cut = clean.substring(0, maxChars)
        val lastSpace = cut.lastIndexOf(' ')
        return if (lastSpace >= maxChars / 2) cut.substring(0, lastSpace).trimEnd(',', ';', ':', '-') else cut
    }
}
