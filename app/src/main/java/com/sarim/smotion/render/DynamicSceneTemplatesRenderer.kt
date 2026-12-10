package com.sarim.smotion.render

import android.graphics.Bitmap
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
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.20 Dynamic Multi-Shape Documentary Template Engine.
 * Eliminates repetitive plain-rectangle layouts by rotating 8 visually rich, non-rectangular
 * documentary motion-graphics templates across scenes — each with its own silhouette mask,
 * tactile framing elements, animated accents, and smooth zero-jitter motion.
 */
object DynamicSceneTemplatesRenderer {

    enum class SceneVisualTemplate {
        ARCHED_FILM_GATE,        // 0: Vintage arched cinema gate with brass corners & film ticks
        CIRCULAR_LENS_SPOTLIGHT, // 1: Circular brass spyglass/porthole medallion + rotating compass ticks
        TORN_SCRAPBOOK_COLLAGE,  // 2: Irregular hand-torn paper mask + masking tape + crimson wax seal
        DIAGONAL_BROADSHEET,     // 3: Angled archival newspaper column backdrop + overlapping hero card
        DETECTIVE_PINBOARD_WEB,  // 4: Red push-pins + animated red detective yarn strings + index tag
        OCTAGON_ARCHIVE_BADGE,   // 5: Chamfered geometric octagon/hex frame + technical reticles
        FILMSTRIP_CONTACT_SHEET, // 6: 35mm cinema filmstrip with sprocket perforations & light leak
        FOLDED_MAP_FOLIO         // 7: Creased tri-fold archival folio + rotating compass rose
    }

    fun templateForScene(sceneIndex: Int, scene: SceneBeat): SceneVisualTemplate {
        val text = "${scene.headline} ${scene.line}".lowercase()
        val base = when {
            sceneIndex == 0 -> SceneVisualTemplate.ARCHED_FILM_GATE
            text.contains("clue") || text.contains("secret") || text.contains("look") || text.contains("hidden") ->
                SceneVisualTemplate.CIRCULAR_LENS_SPOTLIGHT
            text.contains("war") || text.contains("battle") || text.contains("news") || text.contains("headline") ->
                SceneVisualTemplate.DIAGONAL_BROADSHEET
            text.contains("theor") || text.contains("evidence") || text.contains("mystery") || text.contains("suspect") ->
                SceneVisualTemplate.DETECTIVE_PINBOARD_WEB
            text.contains("ship") || text.contains("sail") || text.contains("island") || text.contains("map") ->
                SceneVisualTemplate.FOLDED_MAP_FOLIO
            else -> SceneVisualTemplate.entries[sceneIndex % SceneVisualTemplate.entries.size]
        }
        // Prevent consecutive scenes from ever using the exact same template
        val prevIdx = if (sceneIndex > 0) (sceneIndex - 1) % SceneVisualTemplate.entries.size else -1
        return if (sceneIndex > 0 && base.ordinal == prevIdx) {
            SceneVisualTemplate.entries[(base.ordinal + 1) % SceneVisualTemplate.entries.size]
        } else {
            base
        }
    }

    private fun easeOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val inv = 1f - c
        return 1f - inv * inv * inv
    }

    /**
     * Rich ambient documentary atmosphere drawn behind the hero & overlays so no frame ever feels empty:
     * - Giant ultra-faint drifting editorial watermark typography
     * - Subtle ruler / archival measurement ticks along frame edges
     * - Soft drifting atmospheric dust motes
     * - Template-specific architectural backdrop accents (newspaper rules, pinboard grid, compass rose)
     */
    fun drawSceneAtmosphere(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        sceneIndex: Int,
        template: SceneVisualTemplate,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        customTypeface: Typeface?
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val timeSec = elapsedMs / 1000.0

        // 1. Giant slow-drifting editorial watermark keyword (Vox / MagnatesMedia depth layer)
        val watermarkWord = scene.headline
            .split(Regex("\\s+"))
            .filter { it.length >= 4 }
            .maxByOrNull { it.length }
            ?.uppercase()
            ?: "ARCHIVE"
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(16, 255, 248, 232)
            textSize = min(w, h) * 0.28f
            typeface = customTypeface?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val driftX = (progress - 0.5f) * 90f * unit * (if (sceneIndex % 2 == 0) 1f else -1f)
        canvas.save()
        canvas.rotate(if (sceneIndex % 2 == 0) -4f else 4f, w * 0.5f, h * 0.52f)
        canvas.drawText(watermarkWord, w * 0.5f + driftX, h * 0.62f, wmPaint)
        canvas.restore()

        // 2. Template-specific rich backdrop elements
        when (template) {
            SceneVisualTemplate.DIAGONAL_BROADSHEET -> {
                val colPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 245, 236, 214) }
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(46, 212, 185, 130)
                    strokeWidth = 1.6f * unit
                }
                canvas.save()
                canvas.rotate(-5f, w * 0.5f, h * 0.5f)
                canvas.drawRect(w * 0.04f, h * 0.14f, w * 0.96f, h * 0.86f, colPaint)
                for (i in 0..8) {
                    val ly = h * (0.20f + i * 0.075f)
                    canvas.drawLine(w * 0.08f, ly, w * 0.92f, ly, rulePaint)
                }
                canvas.restore()
            }
            SceneVisualTemplate.DETECTIVE_PINBOARD_WEB -> {
                // Subtle drafting grid + animated red yarn line stretching across the stage
                val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(22, 230, 200, 140)
                    strokeWidth = 1f * unit
                }
                val step = 64f * unit
                var gx = step
                while (gx < w) { canvas.drawLine(gx, 0f, gx, h, gridP); gx += step }
                var gy = step
                while (gy < h) { canvas.drawLine(0f, gy, w, gy, gridP); gy += step }

                val stringT = easeOutCubic((elapsedMs / 850f).coerceIn(0f, 1f))
                val yarnP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(185, 198, 42, 42)
                    strokeWidth = 3.2f * unit
                    style = Paint.Style.STROKE
                }
                val startX = w * 0.16f
                val startY = h * 0.28f
                val endX = startX + (w * 0.68f) * stringT
                val endY = startY + (h * 0.34f) * stringT
                val yarnPath = Path().apply {
                    moveTo(startX, startY)
                    quadTo((startX + endX) * 0.5f, (startY + endY) * 0.5f + 42f * unit, endX, endY)
                }
                canvas.drawPath(yarnPath, yarnP)
                // Red push-pin at anchor
                drawPushPin(canvas, startX, startY, unit)
            }
            SceneVisualTemplate.FOLDED_MAP_FOLIO -> {
                // Rotating vintage compass rose in bottom-right corner
                drawCompassRose(canvas, w * 0.89f, h * 0.74f, 62f * unit, (timeSec * 8.0).toFloat(), theme.accentHex, unit)
            }
            SceneVisualTemplate.OCTAGON_ARCHIVE_BADGE -> {
                // Technical measurement ruler ticks along left & right edges
                val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 226, 179, 75)
                    strokeWidth = 1.6f * unit
                }
                for (i in 0..16) {
                    val ty = h * 0.14f + i * (h * 0.045f)
                    val len = if (i % 4 == 0) 20f * unit else 10f * unit
                    canvas.drawLine(14f * unit, ty, 14f * unit + len, ty, tickP)
                    canvas.drawLine(w - 14f * unit, ty, w - 14f * unit - len, ty, tickP)
                }
            }
            else -> {
                // Subtle corner registration brackets
                val bP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(55, 226, 179, 75)
                    strokeWidth = 2f * unit
                    style = Paint.Style.STROKE
                }
                val m = 24f * unit
                val arm = 26f * unit
                canvas.drawLine(m, m, m + arm, m, bP)
                canvas.drawLine(m, m, m, m + arm, bP)
                canvas.drawLine(w - m, h - m, w - m - arm, h - m, bP)
                canvas.drawLine(w - m, h - m, w - m, h - m - arm, bP)
            }
        }

        // 3. Soft drifting archival dust motes (slow, cinematic, zero jitter)
        val motePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 14) {
            val seed = sceneIndex * 31 + i * 17
            val bx = ((seed * 97) % 1000) / 1000f * w
            val by = ((seed * 193) % 1000) / 1000f * h
            val mx = (bx + (timeSec * (8.0 + (i % 5) * 2.5)).toFloat()) % w
            val my = (by - (timeSec * (5.0 + (i % 4) * 2.0)).toFloat() + h) % h
            val alpha = (26 + ((sin(timeSec * 1.4 + i) + 1.0) * 18.0)).toInt().coerceIn(14, 64)
            motePaint.color = Color.argb(alpha, 255, 240, 200)
            canvas.drawCircle(mx, my, (1.8f + (i % 3) * 1.1f) * unit, motePaint)
        }
    }

    /**
     * Draws the Hero bitmap framed inside the active SceneVisualTemplate's non-rectangular
     * silhouette (circle lens, torn paper, octagon, arched cinema gate, 35mm filmstrip, etc.).
     * Assumes canvas is already translated/rotated/scaled to the hero's center in bitmap-pixel space.
     */
    fun drawFramedHero(
        canvas: Canvas,
        bmp: Bitmap,
        template: SceneVisualTemplate,
        sceneIndex: Int,
        elapsedMs: Long,
        progress: Float,
        accentHex: Int,
        unit: Float,
        basePaint: Paint,
        shadowPaint: Paint
    ) {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val halfW = w * 0.5f
        val halfH = h * 0.5f
        val rect = RectF(-halfW, -halfH, halfW, halfH)
        val strokeUnit = (min(w, h) / 420f).coerceIn(0.6f, 3.0f)

        when (template) {
            SceneVisualTemplate.CIRCULAR_LENS_SPOTLIGHT -> {
                val r = min(halfW, halfH) * 0.94f
                val circle = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }
                // Soft drop shadow
                canvas.save()
                canvas.translate(10f * strokeUnit, 14f * strokeUnit)
                canvas.drawPath(circle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(125, 0, 0, 0) })
                canvas.restore()

                // Clipped circular hero image
                canvas.save()
                canvas.clipPath(circle)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Subtle glass lens sheen sweep
                val sheenX = -r + (progress * 2.4f * r)
                val sheenP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        sheenX - r * 0.25f, -r, sheenX + r * 0.25f, r,
                        intArrayOf(Color.TRANSPARENT, Color.argb(46, 255, 250, 235), Color.TRANSPARENT),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(-r, -r, r, r, sheenP)
                canvas.restore()

                // Double brass spyglass rim + rotating degree ticks
                canvas.drawCircle(0f, 0f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 11f * strokeUnit; color = Color.rgb(212, 168, 78)
                })
                canvas.drawCircle(0f, 0f, r + 9f * strokeUnit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.5f * strokeUnit; color = Color.argb(160, 245, 224, 170)
                    pathEffect = DashPathEffect(floatArrayOf(14f * strokeUnit, 10f * strokeUnit), (elapsedMs / 40f))
                })
            }

            SceneVisualTemplate.OCTAGON_ARCHIVE_BADGE -> {
                val cut = min(w, h) * 0.16f
                val oct = Path().apply {
                    moveTo(-halfW + cut, -halfH)
                    lineTo(halfW - cut, -halfH)
                    lineTo(halfW, -halfH + cut)
                    lineTo(halfW, halfH - cut)
                    lineTo(halfW - cut, halfH)
                    lineTo(-halfW + cut, halfH)
                    lineTo(-halfW, halfH - cut)
                    lineTo(-halfW, -halfH + cut)
                    close()
                }
                canvas.save()
                canvas.translate(9f * strokeUnit, 13f * strokeUnit)
                canvas.drawPath(oct, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) })
                canvas.restore()

                canvas.save()
                canvas.clipPath(oct)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                canvas.restore()

                canvas.drawPath(oct, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 7f * strokeUnit; color = accentHex
                })
                canvas.drawPath(oct, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.2f * strokeUnit; color = Color.rgb(248, 242, 226)
                })
            }

            SceneVisualTemplate.ARCHED_FILM_GATE -> {
                val arch = Path().apply {
                    val archR = halfW * 0.42f
                    moveTo(-halfW, halfH)
                    lineTo(-halfW, -halfH + archR)
                    quadTo(-halfW, -halfH, -halfW + archR, -halfH)
                    lineTo(halfW - archR, -halfH)
                    quadTo(halfW, -halfH, halfW, -halfH + archR)
                    lineTo(halfW, halfH)
                    close()
                }
                canvas.save()
                canvas.translate(10f * strokeUnit, 14f * strokeUnit)
                canvas.drawPath(arch, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(125, 0, 0, 0) })
                canvas.restore()

                canvas.save()
                canvas.clipPath(arch)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                canvas.restore()

                canvas.drawPath(arch, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 8f * strokeUnit; color = Color.rgb(235, 224, 198)
                })
                canvas.drawPath(arch, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.5f * strokeUnit; color = Color.rgb(198, 152, 68)
                })
            }

            SceneVisualTemplate.FILMSTRIP_CONTACT_SHEET -> {
                val padX = 16f * strokeUnit
                val padY = 44f * strokeUnit
                val strip = RectF(-halfW - padX, -halfH - padY, halfW + padX, halfH + padY)
                canvas.drawRoundRect(
                    RectF(strip.left + 8f * strokeUnit, strip.top + 12f * strokeUnit, strip.right + 8f * strokeUnit, strip.bottom + 12f * strokeUnit),
                    8f * strokeUnit, 8f * strokeUnit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(135, 0, 0, 0) }
                )
                canvas.drawRoundRect(strip, 6f * strokeUnit, 6f * strokeUnit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 20, 18) })
                // Top & bottom 35mm sprocket holes
                val holeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(236, 226, 204) }
                val holeW = 18f * strokeUnit
                val holeH = 22f * strokeUnit
                var hx = -halfW + 14f * strokeUnit
                while (hx < halfW - 14f * strokeUnit) {
                    canvas.drawRoundRect(RectF(hx, -halfH - padY + 11f * strokeUnit, hx + holeW, -halfH - padY + 11f * strokeUnit + holeH), 3f * strokeUnit, 3f * strokeUnit, holeP)
                    canvas.drawRoundRect(RectF(hx, halfH + 11f * strokeUnit, hx + holeW, halfH + 11f * strokeUnit + holeH), 3f * strokeUnit, 3f * strokeUnit, holeP)
                    hx += 34f * strokeUnit
                }
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
            }

            SceneVisualTemplate.TORN_SCRAPBOOK_COLLAGE -> {
                val torn = buildTornPath(rect, seed = sceneIndex + 11, jag = 10f * strokeUnit)
                canvas.save()
                canvas.translate(9f * strokeUnit, 12f * strokeUnit)
                canvas.drawPath(torn, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) })
                canvas.restore()

                // Cream paper backing slightly larger than image
                val backing = buildTornPath(
                    RectF(-halfW - 14f * strokeUnit, -halfH - 14f * strokeUnit, halfW + 14f * strokeUnit, halfH + 14f * strokeUnit),
                    seed = sceneIndex + 11, jag = 11f * strokeUnit
                )
                canvas.drawPath(backing, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 239, 222) })

                canvas.save()
                canvas.clipPath(torn)
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                canvas.restore()

                // Masking tape + crimson wax seal in bottom-right corner
                CinemaEditorialKit.drawMaskingTapeCornerStrips(canvas, w, h, strokeUnit, elapsedMs)
                drawWaxSeal(canvas, halfW - 16f * strokeUnit, halfH - 16f * strokeUnit, 24f * strokeUnit)
            }

            SceneVisualTemplate.DETECTIVE_PINBOARD_WEB -> {
                val pad = 16f * strokeUnit
                val card = RectF(-halfW - pad, -halfH - pad, halfW + pad, halfH + pad * 1.4f)
                canvas.drawRect(
                    RectF(card.left + 8f * strokeUnit, card.top + 12f * strokeUnit, card.right + 8f * strokeUnit, card.bottom + 12f * strokeUnit),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) }
                )
                canvas.drawRect(card, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(249, 244, 232) })
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Red detective push-pin at top center
                drawPushPin(canvas, 0f, -halfH - pad * 0.35f, strokeUnit * 1.15f)
            }

            SceneVisualTemplate.FOLDED_MAP_FOLIO -> {
                val pad = 14f * strokeUnit
                val folio = RectF(-halfW - pad, -halfH - pad, halfW + pad, halfH + pad)
                canvas.drawRect(
                    RectF(folio.left + 9f * strokeUnit, folio.top + 12f * strokeUnit, folio.right + 9f * strokeUnit, folio.bottom + 12f * strokeUnit),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) }
                )
                canvas.drawRect(folio, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(238, 226, 198) })
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Subtle vertical tri-fold paper creases over the folio
                val creaseDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(50, 30, 20, 10); strokeWidth = 3f * strokeUnit }
                val creaseLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 250, 235); strokeWidth = 2f * strokeUnit }
                val f1 = -halfW + w * 0.33f
                val f2 = -halfW + w * 0.67f
                canvas.drawLine(f1, -halfH, f1, halfH, creaseDark)
                canvas.drawLine(f1 + 2.5f * strokeUnit, -halfH, f1 + 2.5f * strokeUnit, halfH, creaseLight)
                canvas.drawLine(f2, -halfH, f2, halfH, creaseDark)
                canvas.drawLine(f2 + 2.5f * strokeUnit, -halfH, f2 + 2.5f * strokeUnit, halfH, creaseLight)
            }

            SceneVisualTemplate.DIAGONAL_BROADSHEET -> {
                val pad = 12f * strokeUnit
                val sheet = RectF(-halfW - pad, -halfH - pad, halfW + pad, halfH + pad)
                canvas.drawRect(
                    RectF(sheet.left + 10f * strokeUnit, sheet.top + 14f * strokeUnit, sheet.right + 10f * strokeUnit, sheet.bottom + 14f * strokeUnit),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(130, 0, 0, 0) }
                )
                canvas.drawRect(sheet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 238, 220) })
                ProPaperMotionKit.drawFocusRackBitmap(canvas, bmp, -halfW, -halfH, elapsedMs, basePaint)
                // Crisp ink editorial double-border
                canvas.drawRect(sheet, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f * strokeUnit; color = Color.rgb(34, 28, 22)
                })
                CinemaEditorialKit.drawMaskingTapeCornerStrips(canvas, w, h, strokeUnit, elapsedMs)
            }
        }
    }

    private fun buildTornPath(r: RectF, seed: Int, jag: Float): Path {
        val p = Path()
        val stepsX = 12
        val stepsY = 10
        fun jitter(i: Int, salt: Int): Float {
            val h = ((i * 73 + seed * 31 + salt * 17) and 15) - 7.5f
            return (h / 7.5f) * jag
        }
        p.moveTo(r.left + jitter(0, 1), r.top + jitter(0, 2))
        for (i in 1..stepsX) {
            val x = r.left + r.width() * (i / stepsX.toFloat())
            p.lineTo(x, r.top + jitter(i, 3))
        }
        for (i in 1..stepsY) {
            val y = r.top + r.height() * (i / stepsY.toFloat())
            p.lineTo(r.right + jitter(i, 7), y)
        }
        for (i in stepsX - 1 downTo 0) {
            val x = r.left + r.width() * (i / stepsX.toFloat())
            p.lineTo(x, r.bottom + jitter(i, 11))
        }
        for (i in stepsY - 1 downTo 1) {
            val y = r.top + r.height() * (i / stepsY.toFloat())
            p.lineTo(r.left + jitter(i, 17), y)
        }
        p.close()
        return p
    }

    private fun drawPushPin(canvas: Canvas, x: Float, y: Float, u: Float) {
        canvas.drawCircle(x + 3f * u, y + 4f * u, 11f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) })
        canvas.drawCircle(x, y, 11f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(196, 36, 36) })
        canvas.drawCircle(x - 3f * u, y - 3f * u, 3.8f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 255, 220, 220) })
    }

    private fun drawWaxSeal(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        canvas.drawCircle(cx + 3f, cy + 4f, radius * 1.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) })
        canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(154, 28, 30) })
        canvas.drawCircle(cx, cy, radius * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = radius * 0.12f; color = Color.rgb(112, 18, 20)
        })
        canvas.drawCircle(cx - radius * 0.24f, cy - radius * 0.24f, radius * 0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 255, 200, 195)
        })
    }

    private fun drawCompassRose(canvas: Canvas, cx: Float, cy: Float, r: Float, rotDeg: Float, accentHex: Int, u: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rotDeg)
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * u; color = Color.argb(95, 226, 179, 75)
        }
        canvas.drawCircle(0f, 0f, r, ringP)
        canvas.drawCircle(0f, 0f, r * 0.76f, ringP)
        val starP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 226, 179, 75) }
        for (i in 0 until 4) {
            canvas.save()
            canvas.rotate(i * 90f)
            val tri = Path().apply {
                moveTo(0f, -r * 0.92f)
                lineTo(r * 0.16f, 0f)
                lineTo(-r * 0.16f, 0f)
                close()
            }
            canvas.drawPath(tri, starP)
            canvas.restore()
        }
        canvas.drawCircle(0f, 0f, r * 0.12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        canvas.restore()
    }
}
