package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.sarim.smotion.model.HostPuppetPersona
import kotlin.math.sin

/**
 * 100% On-Device Lip-Synced Paper-Cutout Host Puppet Renderer:
 * Draws an expressive paper-collage narrator in the bottom-left corner whose mouth shapes,
 * natural eye blinks, and subtle 12fps head bob react directly to the voiceover's audio amplitude.
 * Supports 4 channel personas: Documentary Host, Mythology Sage, Comic Hero, and Mystery Detective.
 */
object PaperHostPuppetRenderer {

    fun drawHostPuppet(
        canvas: Canvas,
        width: Int,
        height: Int,
        persona: HostPuppetPersona,
        timeMs: Long,
        audioAmplitude: Float,
        posterStep: Int,
        unit: Float
    ) {
        if (persona == HostPuppetPersona.NONE) return

        val isPortrait = height > width
        val size = (if (isPortrait) 155f else 175f) * unit
        val cx = (if (isPortrait) width * 0.145f else width * 0.105f)
        val cy = height - (if (isPortrait) 290f else 180f) * unit

        val speaking = audioAmplitude > 0.14f
        val headBob = if (speaking) sin(posterStep * 1.4).toFloat() * 5.5f * unit else sin(posterStep * 0.35).toFloat() * 2f * unit
        val tilt = if (speaking) sin(posterStep * 0.9).toFloat() * 3.2f else 0f

        canvas.save()
        canvas.translate(cx, cy + headBob)
        canvas.rotate(tilt)

        // 1. White torn-paper sticker backing + drop shadow
        canvas.drawCircle(7f * unit, 9f * unit, size * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 })
        canvas.drawCircle(0f, 0f, size * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF6EC.toInt() })

        // Inner badge background per persona
        val bgHex = when (persona) {
            HostPuppetPersona.DOCUMENTARY_HOST -> 0xFF0E7490.toInt()
            HostPuppetPersona.MYTH_SAGE -> 0xFFB45309.toInt()
            HostPuppetPersona.COMIC_HERO -> 0xFFDC2626.toInt()
            HostPuppetPersona.DETECTIVE -> 0xFF1E293B.toInt()
            HostPuppetPersona.NONE -> 0xFF0E7490.toInt()
        }
        canvas.drawCircle(0f, 0f, size * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgHex })

        // Clip inside circular portrait badge
        val clip = Path().apply { addCircle(0f, 0f, size * 0.48f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        // 2. Shoulders / Torso
        val outfitColor = when (persona) {
            HostPuppetPersona.DOCUMENTARY_HOST -> 0xFF1E293B.toInt()
            HostPuppetPersona.MYTH_SAGE -> 0xFFFDE68A.toInt()
            HostPuppetPersona.COMIC_HERO -> 0xFF1D4ED8.toInt()
            HostPuppetPersona.DETECTIVE -> 0xFF78350F.toInt()
            HostPuppetPersona.NONE -> 0xFF1E293B.toInt()
        }
        canvas.drawOval(RectF(-size * 0.38f, size * 0.14f, size * 0.38f, size * 0.62f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = outfitColor })

        // 3. Head
        val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF3C69F.toInt() }
        canvas.drawOval(RectF(-size * 0.24f, -size * 0.30f, size * 0.24f, size * 0.22f), skinPaint)

        // 4. Persona Headgear / Hair / Accessories
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF18181B.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f * unit }
        when (persona) {
            HostPuppetPersona.DOCUMENTARY_HOST -> {
                // Dark swept hair + editorial glasses
                val hair = Path().apply {
                    moveTo(-size * 0.25f, -size * 0.12f)
                    quadTo(-size * 0.22f, -size * 0.38f, 0f, -size * 0.35f)
                    quadTo(size * 0.26f, -size * 0.36f, size * 0.25f, -size * 0.10f)
                    quadTo(0f, -size * 0.22f, -size * 0.25f, -size * 0.12f)
                    close()
                }
                canvas.drawPath(hair, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1C1917.toInt() })
                canvas.drawRect(-size * 0.20f, -size * 0.10f, -size * 0.03f, size * 0.01f, inkPaint)
                canvas.drawRect(size * 0.03f, -size * 0.10f, size * 0.20f, size * 0.01f, inkPaint)
                canvas.drawLine(-size * 0.03f, -size * 0.05f, size * 0.03f, -size * 0.05f, inkPaint)
            }
            HostPuppetPersona.MYTH_SAGE -> {
                // Golden Greek laurel crown + white sage beard
                val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt(); style = Paint.Style.STROKE; strokeWidth = 6f * unit }
                canvas.drawArc(RectF(-size * 0.26f, -size * 0.34f, size * 0.26f, -size * 0.10f), 190f, 160f, false, gold)
                val beard = Path().apply {
                    moveTo(-size * 0.22f, size * 0.06f)
                    quadTo(0f, size * 0.34f, size * 0.22f, size * 0.06f)
                    lineTo(size * 0.16f, size * 0.16f)
                    lineTo(-size * 0.16f, size * 0.16f)
                    close()
                }
                canvas.drawPath(beard, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF1F5F9.toInt() })
            }
            HostPuppetPersona.COMIC_HERO -> {
                // Bold superhero domino mask
                canvas.drawRoundRect(
                    RectF(-size * 0.25f, -size * 0.12f, size * 0.25f, size * 0.02f),
                    8f * unit, 8f * unit,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111827.toInt() }
                )
            }
            HostPuppetPersona.DETECTIVE -> {
                // Noir fedora hat
                val hat = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt() }
                canvas.drawOval(RectF(-size * 0.36f, -size * 0.24f, size * 0.36f, -size * 0.12f), hat)
                canvas.drawRoundRect(RectF(-size * 0.22f, -size * 0.40f, size * 0.22f, -size * 0.16f), 8f * unit, 8f * unit, hat)
            }
            HostPuppetPersona.NONE -> Unit
        }

        // 5. Eyes with natural blink every ~3.4s
        val blink = (timeMs % 3400L) in 3220L..3360L
        val eyeColor = if (persona == HostPuppetPersona.COMIC_HERO) Color.WHITE else 0xFF18181B.toInt()
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = eyeColor; strokeWidth = 4f * unit; strokeCap = Paint.Cap.ROUND }
        if (blink) {
            canvas.drawLine(-size * 0.14f, -size * 0.05f, -size * 0.06f, -size * 0.05f, eyePaint)
            canvas.drawLine(size * 0.06f, -size * 0.05f, size * 0.14f, -size * 0.05f, eyePaint)
        } else {
            canvas.drawCircle(-size * 0.10f, -size * 0.05f, size * 0.032f, eyePaint)
            canvas.drawCircle(size * 0.10f, -size * 0.05f, size * 0.032f, eyePaint)
        }

        // 6. Audio-Driven Lip-Sync Mouth (4 dynamic shapes)
        val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7F1D1D.toInt() }
        val mouthY = size * 0.09f
        when {
            audioAmplitude > 0.58f -> {
                // Wide expressive talking mouth
                canvas.drawOval(RectF(-size * 0.10f, mouthY - size * 0.05f, size * 0.10f, mouthY + size * 0.07f), mouthPaint)
                canvas.drawRect(-size * 0.06f, mouthY - size * 0.045f, size * 0.06f, mouthY - size * 0.015f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
            audioAmplitude > 0.30f -> {
                // Mid open vowel "O"
                canvas.drawOval(RectF(-size * 0.075f, mouthY - size * 0.035f, size * 0.075f, mouthY + size * 0.045f), mouthPaint)
            }
            audioAmplitude > 0.14f -> {
                // Subtle speech movement
                canvas.drawRoundRect(RectF(-size * 0.08f, mouthY - size * 0.018f, size * 0.08f, mouthY + size * 0.022f), 4f * unit, 4f * unit, mouthPaint)
            }
            else -> {
                // Calm confident smile during breath pause
                canvas.drawArc(
                    RectF(-size * 0.08f, mouthY - size * 0.03f, size * 0.08f, mouthY + size * 0.03f),
                    15f, 150f, false,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF18181B.toInt(); style = Paint.Style.STROKE; strokeWidth = 3.5f * unit; strokeCap = Paint.Cap.ROUND }
                )
            }
        }

        canvas.restore()

        // Crisp outer sticker border ring
        canvas.drawCircle(0f, 0f, size * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF18181B.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4.5f * unit
        })
        canvas.restore()
    }
}
