package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneTransitionType
import kotlin.math.max
import kotlin.math.min

/**
 * v9.6 General Cinema Polish, Color Grading, 2.35:1 Anamorphic Letterbox,
 * Scene Cut Transitions, Per-Scene Camera Motion Presets & 4 Viral Caption Styles.
 */
object CinemaPolishAndTransitionsRenderer {

    /**
     * Applies per-scene Ken Burns / Camera Direction preset cleanly to the active Canvas.
     */
    fun applyCameraMotionPreset(
        canvas: Canvas,
        width: Int,
        height: Int,
        preset: CameraMotionPreset,
        progress: Float
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val p = progress.coerceIn(0f, 1f)
        val ease = p * p * (3f - 2f * p)
        when (preset) {
            CameraMotionPreset.STATIC_LOCK -> Unit
            CameraMotionPreset.ZOOM_IN -> {
                val sc = 1.0f + ease * 0.030f
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
            }
            CameraMotionPreset.ZOOM_OUT -> {
                val sc = 1.032f - ease * 0.032f
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
            }
            CameraMotionPreset.PAN_LEFT_RIGHT -> {
                val sc = 1.035f
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
                canvas.translate((0.5f - ease) * w * 0.028f, 0f)
            }
            CameraMotionPreset.PAN_RIGHT_LEFT -> {
                val sc = 1.035f
                canvas.scale(sc, sc, w * 0.5f, h * 0.5f)
                canvas.translate((ease - 0.5f) * w * 0.028f, 0f)
            }
        }
    }

    /**
     * Renders scene entry cut transitions during the first 360ms of a beat.
     */
    fun drawSceneTransition(
        canvas: Canvas,
        width: Int,
        height: Int,
        transition: SceneTransitionType,
        elapsedMs: Long,
        accentHex: Int,
        unit: Float
    ) {
        if (elapsedMs < 0L || elapsedMs > 380L) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (elapsedMs <= 130L && (transition == SceneTransitionType.WHIP_PAN_SLIDE || transition == SceneTransitionType.PAPER_WIPE || transition == SceneTransitionType.HARD_CUT)) {
            val blurFrac = (1f - elapsedMs / 130f).coerceIn(0f, 1f)
            val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((44 * blurFrac).toInt(), 245, 240, 228)
                strokeWidth = 3.5f * unit
            }
            for (row in 0..9) {
                val y = h * (0.08f + row * 0.09f)
                val xOff = ((row % 3) * 0.12f) * w * blurFrac
                canvas.drawLine(xOff, y, xOff + w * 0.65f * blurFrac, y, streakPaint)
            }
        }
        if (transition == SceneTransitionType.HARD_CUT) return
        val frac = (1f - elapsedMs / 380f).coerceIn(0f, 1f)

        when (transition) {
            SceneTransitionType.CROSSFADE -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply {
                    color = Color.argb((170 * frac).toInt(), 18, 20, 26)
                })
            }
            SceneTransitionType.DIP_TO_BLACK -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply {
                    color = Color.argb((255 * frac).toInt(), 0, 0, 0)
                })
            }
            SceneTransitionType.FLASH_WHITE -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply {
                    color = Color.argb((235 * frac).toInt(), 255, 255, 255)
                })
            }
            SceneTransitionType.WHIP_PAN_SLIDE -> {
                val barW = w * frac
                canvas.drawRect(0f, 0f, barW, h, Paint().apply {
                    color = Color.argb((215 * frac).toInt(), 16, 18, 24)
                })
                canvas.drawLine(barW, 0f, barW, h, Paint().apply {
                    color = accentHex
                    strokeWidth = 8f * unit
                })
            }
            SceneTransitionType.PAPER_WIPE -> {
                val edgeX = w * frac
                canvas.drawRect(0f, 0f, edgeX, h, Paint().apply {
                    color = Color.argb((235 * frac).toInt(), 246, 239, 224)
                })
            }
            SceneTransitionType.HARD_CUT -> Unit
        }
    }

    /**
     * Global Cinema Color Grading overlay applied uniformly across the frame.
     */
    fun applyGlobalColorGrade(
        canvas: Canvas,
        width: Int,
        height: Int,
        grade: CinemaColorGrade
    ) {
        if (grade == CinemaColorGrade.ORIGINAL) return
        val w = width.toFloat()
        val h = height.toFloat()
        when (grade) {
            CinemaColorGrade.TEAL_ORANGE_CINEMA -> {
                canvas.drawRect(0f, 0f, w, h * 0.55f, Paint().apply { color = Color.argb(34, 16, 132, 152) })
                canvas.drawRect(0f, h * 0.45f, w, h, Paint().apply { color = Color.argb(32, 235, 118, 36) })
            }
            CinemaColorGrade.NOIR_BW -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(88, 18, 18, 22) })
            }
            CinemaColorGrade.WARM_1970S_ARCHIVAL -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(48, 204, 148, 66) })
            }
            CinemaColorGrade.COLD_NORDIC_MYSTERY -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(52, 32, 78, 134) })
            }
            CinemaColorGrade.VIBRANT_COMIC_POP -> {
                canvas.drawRect(0f, 0f, w, h, Paint().apply { color = Color.argb(26, 255, 62, 132) })
            }
            CinemaColorGrade.ORIGINAL -> Unit
        }
    }

    /**
     * Optional 2.35:1 Anamorphic Cinema Letterbox Bars.
     */
    fun drawAnamorphicLetterbox(canvas: Canvas, width: Int, height: Int, enabled: Boolean) {
        if (!enabled) return
        val barH = if (width > height) height * 0.115f else height * 0.075f
        val barP = Paint().apply { color = Color.BLACK }
        canvas.drawRect(0f, 0f, width.toFloat(), barH, barP)
        canvas.drawRect(0f, height - barH, width.toFloat(), height.toFloat(), barP)
    }

    /**
     * Renders word-synced captions in 4 viral styles (Hormozi Pop, Documentary Minimal, Comic Ink)
     * with adjustable vertical position. Returns true if it handled rendering (so Vox Classic stays default).
     */
    fun drawCustomStyleCaptionsIfSelected(
        canvas: Canvas,
        width: Int,
        height: Int,
        marginX: Float,
        defaultBaselineY: Float,
        timeMs: Long,
        scene: SceneBeat,
        style: CaptionStylePreset,
        verticalPos: Float,
        accentHex: Int,
        unit: Float,
        customTypeface: Typeface?
    ): Boolean {
        if (style == CaptionStylePreset.VOX_CLASSIC_BAR && verticalPos <= 0.05f) return false
        val words = scene.words
        if (words.isEmpty()) return true

        val activeIdx = words.indexOfFirst { timeMs in it.startMs..it.endMs }
            .let { if (it >= 0) it else words.indexOfLast { w -> w.startMs <= timeMs }.coerceAtLeast(0) }
        val chunkSize = if (style == CaptionStylePreset.HORMOZI_BOLD_POP) 4 else 6
        val chunkStart = (activeIdx / chunkSize) * chunkSize
        val chunk = words.subList(chunkStart, min(words.size, chunkStart + chunkSize))
        val text = chunk.joinToString(" ") { it.word }.trim()
        if (text.isBlank()) return true

        val shiftedY = defaultBaselineY - (verticalPos.coerceIn(0f, 1f) * height * 0.34f)
        val maxW = (width - marginX * 2f).coerceAtLeast(140f)

        when (style) {
            CaptionStylePreset.HORMOZI_BOLD_POP -> {
                val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentHex
                    textSize = (54f * unit).coerceIn(28f, 68f)
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val strokeP = Paint(fillP).apply {
                    color = Color.BLACK
                    this.style = Paint.Style.STROKE
                    strokeWidth = 10f * unit
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(fillP, text.uppercase(), maxW)
                canvas.drawText(safe, width * 0.5f, shiftedY, strokeP)
                canvas.drawText(safe, width * 0.5f, shiftedY, fillP)
            }

            CaptionStylePreset.DOCUMENTARY_MINIMAL -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (34f * unit).coerceIn(20f, 44f)
                    typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(6f * unit, 0f, 2f * unit, Color.BLACK)
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(p, text, maxW)
                canvas.drawText(safe, width * 0.5f, shiftedY, p)
            }

            CaptionStylePreset.COMIC_INK -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = (38f * unit).coerceIn(22f, 48f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(p, text.uppercase(), maxW - 36f * unit)
                val tw = p.measureText(safe)
                val box = RectF(width * 0.5f - tw * 0.5f - 18f * unit, shiftedY - 38f * unit, width * 0.5f + tw * 0.5f + 18f * unit, shiftedY + 14f * unit)
                canvas.drawRect(box, Paint().apply { color = Color.rgb(255, 228, 72) })
                canvas.drawRect(box, Paint().apply { color = Color.BLACK; this.style = Paint.Style.STROKE; strokeWidth = 4.5f * unit })
                canvas.drawText(safe, width * 0.5f, shiftedY, p)
            }

            CaptionStylePreset.VOX_CLASSIC_BAR -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (38f * unit).coerceIn(22f, 48f)
                    typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val safe = FrameLayoutEngine.ellipsizeToFit(p, text, maxW - 32f * unit)
                val tw = p.measureText(safe)
                val bg = RectF(width * 0.5f - tw * 0.5f - 16f * unit, shiftedY - 38f * unit, width * 0.5f + tw * 0.5f + 16f * unit, shiftedY + 14f * unit)
                canvas.drawRoundRect(bg, 10f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 16, 18, 22) })
                canvas.drawText(safe, width * 0.5f, shiftedY, p)
            }
        }
        return true
    }
}
