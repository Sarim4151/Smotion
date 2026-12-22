package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * v14.0.0 Pro Per-Asset Animation Engine for Smotion Paper Style Shorts.
 * 16 distinct 3-phase Paper Style animations (Entrance -> Continuous Retention Idle -> Clean Exit)
 * plus tactile paper-craft hardware accents (masking tape, 3D push-pin, landing impact burst).
 */
object AssetAnimationEngine {

    data class AssetMotionPose(
        val tx: Float = 0f,
        val ty: Float = 0f,
        val scaleX: Float = 1f,
        val scaleY: Float = 1f,
        val rotDeg: Float = 0f,
        val zLift: Float = 0.28f,
        val alpha: Float = 1f,
        val effectiveStyle: String = "ELASTIC_POP"
    )

    private val autoExtraPool = listOf(
        "SLAP_DOWN",
        "TORN_UNROLL",
        "CARD_FLIP",
        "PEEL_SLIDE",
        "ZOOM_WHIP",
        "SPRING_DROP",
        "TAPE_PEEL_CORNER",
        "STAMP_SLAM",
        "PENDULUM_SWING",
        "FLOAT_BREATHE"
    )

    private val autoPropPool = listOf(
        "ELASTIC_POP",
        "HEARTBEAT_PULSE",
        "FLOAT_BREATHE",
        "SPIRAL_SPIN_IN",
        "PENDULUM_SWING",
        "ORBIT_SWAY",
        "ZOOM_WHIP",
        "TAPE_PEEL_CORNER",
        "SPRING_DROP",
        "IMPACT_SHAKE"
    )

    fun resolveEffectiveStyle(
        requested: String,
        role: AssetRole,
        mediaKind: MediaKind,
        sceneIndex: Int,
        assetIndex: Int
    ): String {
        val clean = requested.trim().uppercase()
        if (clean.isNotEmpty() && clean != "AUTO") return clean
        return when {
            mediaKind == MediaKind.GIF -> when ((sceneIndex + assetIndex) % 6) {
                0 -> "ELASTIC_POP"
                1 -> "HEARTBEAT_PULSE"
                2 -> "FLOAT_BREATHE"
                3 -> "ORBIT_SWAY"
                4 -> "ZOOM_WHIP"
                else -> "SPIRAL_SPIN_IN"
            }
            role == AssetRole.PROP_OVERLAY -> autoPropPool[(sceneIndex * 3 + assetIndex) % autoPropPool.size]
            else -> autoExtraPool[(sceneIndex * 2 + assetIndex) % autoExtraPool.size]
        }
    }

    fun computePose(
        styleKey: String,
        role: AssetRole,
        mediaKind: MediaKind,
        assetElapsedMs: Long,
        progress: Float,
        timeSec: Double,
        exitFactor: Float,
        sideSign: Float,
        sceneIndex: Int,
        assetIndex: Int,
        speechEnergy: Float,
        beatPulse: Float,
        unit: Float
    ): AssetMotionPose {
        val effStyle = resolveEffectiveStyle(styleKey, role, mediaKind, sceneIndex, assetIndex)
        val t420 = ((assetElapsedMs + 60L) / 420f).coerceIn(0f, 1f)
        val t340 = ((assetElapsedMs + 50L) / 340f).coerceIn(0f, 1f)
        val ease = easeOutCubic(t420)
        val spring = springOvershoot(t420)
        val landing = (1f - ease).coerceIn(0f, 1f)
        val exitScale = if (role == AssetRole.PROP_OVERLAY) {
            (0.88f + 0.12f * exitFactor).coerceIn(0.10f, 1f)
        } else {
            (0.72f + 0.28f * exitFactor).coerceIn(0.05f, 1f)
        }
        val exitSlide = if (role == AssetRole.PROP_OVERLAY) {
            (1f - exitFactor).coerceIn(0f, 1f) * 18f * unit * sideSign
        } else {
            (1f - exitFactor).coerceIn(0f, 1f) * 52f * unit * sideSign
        }
        val phase = assetIndex * 1.65 + sceneIndex * 0.9
        val voiceBoost = 1f + speechEnergy * 0.032f + beatPulse * 0.028f

        var tx = exitSlide
        var ty = 0f
        var sx = 1f
        var sy = 1f
        var rot = 0f
        var zLift = 0.28f
        var alpha = exitFactor.coerceIn(0f, 1f)

        when (effStyle) {
            "SLAP_DOWN" -> {
                val stepT = TornPaperMotionRenderer.stopMotionEase(t340, steps = 5)
                val slapScale = 1.48f - 0.48f * stepT
                val impactSquash = if (assetElapsedMs in 140L..340L) {
                    sin(((assetElapsedMs - 140L) / 200f) * PI).toFloat() * 0.095f
                } else 0f
                sx = slapScale * (1f + impactSquash) * voiceBoost
                sy = slapScale * (1f - impactSquash) * voiceBoost
                ty = -landing * 46f * unit + sin(timeSec * 1.45 + phase).toFloat() * 4.5f * unit
                rot = sideSign * 14f * (1f - stepT) + sin(timeSec * 1.1 + phase).toFloat() * 1.6f
                zLift = 0.25f + (1f - stepT) * 1.35f + speechEnergy * 0.14f
                alpha *= (0.35f + 0.65f * stepT)
            }
            "PEEL_SLIDE" -> {
                val slide = easeOutCubic(t420)
                tx += sideSign * (1f - slide) * 145f * unit + (progress - 0.5f) * 36f * unit * sideSign
                ty += (1f - slide) * 44f * unit + sin(timeSec * 1.35 + phase).toFloat() * 5.5f * unit
                sx = (0.84f + 0.16f * slide) * voiceBoost
                sy = (0.88f + 0.12f * slide) * voiceBoost
                rot = sideSign * 12f * (1f - slide) + cos(timeSec * 1.2 + phase).toFloat() * 1.8f
                zLift = 0.26f + (1f - slide) * 0.95f + speechEnergy * 0.12f
                alpha *= (0.25f + 0.75f * slide)
            }
            "STAMP_SLAM" -> {
                val slamT = easeOutCubic((assetElapsedMs / 240f).coerceIn(0f, 1f))
                val slamScale = 1.68f - 0.68f * slamT
                val shake = if (assetElapsedMs in 190L..430L) {
                    val decay = exp(-(assetElapsedMs - 190f) / 75f).toFloat()
                    sin((assetElapsedMs - 190f) * 0.09f) * 11f * unit * decay
                } else 0f
                tx += shake
                ty += -((1f - slamT) * 32f * unit) + abs(shake) * 0.35f
                sx = slamScale * (1f + beatPulse * 0.035f)
                sy = slamScale * (1f + beatPulse * 0.035f)
                rot = -sideSign * 8f * (1f - slamT) + sin(timeSec * 0.9 + phase).toFloat() * 1.1f
                zLift = 0.22f + (1f - slamT) * 1.55f
                alpha *= (0.35f + 0.65f * slamT)
            }
            "CARD_FLIP" -> {
                val flipT = TornPaperMotionRenderer.stopMotionEase(t420, steps = 6)
                val flipCos = abs(flipT * 2f - 1f).coerceAtLeast(0.12f)
                val cardScale = (0.78f + 0.22f * flipT) * voiceBoost
                sx = cardScale * flipCos
                sy = cardScale
                ty = -(1f - flipT) * 28f * unit + sin(timeSec * 1.3 + phase).toFloat() * 5f * unit
                rot = (1f - flipT) * 7f * sideSign + sin(timeSec * 1.15 + phase).toFloat() * 1.8f
                zLift = 0.30f + (1f - flipT) * 1.05f + speechEnergy * 0.14f
            }
            "PENDULUM_SWING" -> {
                val drop = springOvershoot(t420)
                val dampedSwing = exp(-(assetElapsedMs / 1000f) * 0.85f).toFloat() *
                    sin((assetElapsedMs / 1000f) * 6.4f + phase.toFloat()) * 11.5f
                val idleSway = sin(timeSec * 2.1 + phase).toFloat() * 3.4f
                ty = -(1f - drop) * 95f * unit + abs(idleSway) * 1.1f * unit
                tx += sin(timeSec * 2.1 + phase).toFloat() * 7.5f * unit
                sx = (0.65f + 0.35f * drop) * voiceBoost
                sy = (0.65f + 0.35f * drop) * voiceBoost
                rot = (dampedSwing + idleSway) * sideSign
                zLift = 0.32f + (1f - ease) * 0.85f + speechEnergy * 0.12f
            }
            "FLOAT_BREATHE" -> {
                val rise = easeOutCubic(t420)
                val fig8X = sin(timeSec * 1.35 + phase).toFloat() * 11f * unit
                val fig8Y = sin(timeSec * 2.7 + phase).toFloat() * 7.5f * unit
                tx += fig8X + (progress - 0.5f) * 26f * unit * sideSign
                ty += (1f - rise) * 64f * unit + fig8Y
                val breathe = 1f + sin(timeSec * 2.2 + phase).toFloat() * 0.032f
                sx = (0.72f + 0.28f * rise) * breathe * voiceBoost
                sy = (0.72f + 0.28f * rise) * breathe * voiceBoost
                rot = sin(timeSec * 1.1 + phase).toFloat() * 2.8f + (1f - rise) * 5f * sideSign
                zLift = 0.42f + (1f - rise) * 0.7f + sin(timeSec * 2.2 + phase).toFloat() * 0.14f + speechEnergy * 0.16f
                alpha *= (0.20f + 0.80f * rise)
            }
            "ORBIT_SWAY" -> {
                val arcT = springOvershoot(t420)
                val orbitAngle = timeSec * 1.85 + phase
                tx += (1f - arcT) * 90f * unit * sideSign + cos(orbitAngle).toFloat() * 14f * unit + (progress - 0.5f) * 34f * unit * sideSign
                ty += -(1f - arcT) * 48f * unit + sin(orbitAngle).toFloat() * 9.5f * unit
                sx = (0.48f + 0.52f * arcT) * voiceBoost
                sy = (0.48f + 0.52f * arcT) * voiceBoost
                rot = cos(orbitAngle).toFloat() * 4.2f + (1f - ease) * 9f * sideSign
                zLift = 0.36f + (1f - ease) * 0.9f + beatPulse * 0.18f
            }
            "IMPACT_SHAKE" -> {
                val pop = springOvershoot(t340)
                val shake = if (assetElapsedMs in 90L..420L) {
                    val decay = exp(-(assetElapsedMs - 90f) / 95f).toFloat()
                    sin((assetElapsedMs - 90f) * 0.11f) * 12f * unit * decay
                } else 0f
                val sq = sin(t340 * PI).toFloat() * 0.12f
                tx += shake
                ty += (1f - pop) * 32f * unit + sin(timeSec * 1.9 + phase).toFloat() * 4.5f * unit
                sx = (0.35f + 0.65f * pop) * (1f + sq) * (1f + speechEnergy * 0.045f + beatPulse * 0.04f)
                sy = (0.35f + 0.65f * pop) * (1f - sq) * (1f + speechEnergy * 0.045f + beatPulse * 0.04f)
                rot = (shake / unit.coerceAtLeast(0.1f)) * 0.45f + sin(timeSec * 1.6 + phase).toFloat() * 2.1f
                zLift = 0.30f + (1f - ease) * 1.15f + speechEnergy * 0.22f
            }
            "SPRING_DROP" -> {
                val dropT = (assetElapsedMs / 520f).coerceIn(0f, 1f)
                val bounce = easeOutBounce(dropT)
                val sq = if (dropT in 0.34f..0.75f) sin(((dropT - 0.34f) / 0.41f) * PI).toFloat() * 0.11f else 0f
                ty += -(1f - bounce) * 175f * unit + sin(timeSec * 1.5 + phase).toFloat() * 4f * unit
                sx = (0.86f + 0.14f * bounce) * (1f + sq) * voiceBoost
                sy = (0.86f + 0.14f * bounce) * (1f - sq) * voiceBoost
                rot = (1f - bounce) * 10f * sideSign + sin(timeSec * 1.2 + phase).toFloat() * 1.5f
                zLift = 0.24f + (1f - bounce) * 1.45f + speechEnergy * 0.14f
                alpha *= (0.30f + 0.70f * (dropT * 3f).coerceIn(0f, 1f))
            }
            "TORN_UNROLL" -> {
                val rollT = TornPaperMotionRenderer.stopMotionEase((assetElapsedMs / 460f).coerceIn(0f, 1f), steps = 6)
                sx = (0.94f + 0.06f * rollT) * voiceBoost
                sy = (0.14f + 0.86f * rollT) * voiceBoost
                ty += -(1f - rollT) * 52f * unit + sin(timeSec * 1.15 + phase).toFloat() * 3.8f * unit
                rot = (1f - rollT) * 4.5f * sideSign + sin(timeSec * 0.95 + phase).toFloat() * 1.2f
                zLift = 0.22f + (1f - rollT) * 0.75f + speechEnergy * 0.10f
            }
            "ZOOM_WHIP" -> {
                val whipT = (assetElapsedMs / 290f).coerceIn(0f, 1f)
                val whipSpring = springOvershoot(whipT)
                val sc = (0.14f + 0.86f * whipSpring) * voiceBoost
                sx = sc
                sy = sc
                tx += (1f - easeOutCubic(whipT)) * 68f * unit * sideSign
                ty += sin(timeSec * 1.7 + phase).toFloat() * 5.5f * unit
                rot = (1f - easeOutCubic(whipT)) * -18f * sideSign + sin(timeSec * 1.35 + phase).toFloat() * 2.0f
                zLift = 0.34f + (1f - easeOutCubic(whipT)) * 1.3f + beatPulse * 0.2f
            }
            "TAPE_PEEL_CORNER" -> {
                val peelT = easeOutCubic((assetElapsedMs / 440f).coerceIn(0f, 1f))
                val cornerArc = 1f - peelT
                tx += -cornerArc * 56f * unit * sideSign
                ty += -cornerArc * 42f * unit + sin(timeSec * 1.2 + phase).toFloat() * 3.5f * unit
                sx = (0.76f + 0.24f * peelT) * voiceBoost
                sy = (0.82f + 0.18f * peelT) * voiceBoost
                rot = -cornerArc * 22f * sideSign + sin(timeSec * 1.0 + phase).toFloat() * 1.3f
                zLift = 0.20f + cornerArc * 1.1f + speechEnergy * 0.10f
            }
            "HEARTBEAT_PULSE" -> {
                val pop = springOvershoot(t340)
                val cycle = ((timeSec * 1.35 + phase * 0.2) % 1.0).toFloat()
                val lub = exp(-((cycle - 0.15f) * (cycle - 0.15f)) / 0.004f).toFloat() * 0.085f
                val dub = exp(-((cycle - 0.32f) * (cycle - 0.32f)) / 0.005f).toFloat() * 0.055f
                val hb = 1f + lub + dub + speechEnergy * 0.035f + beatPulse * 0.04f
                sx = (0.35f + 0.65f * pop) * hb
                sy = (0.35f + 0.65f * pop) * hb
                ty += sin(timeSec * 1.8 + phase).toFloat() * 5f * unit
                rot = sin(timeSec * 1.4 + phase).toFloat() * 2.2f
                zLift = 0.32f + (lub + dub) * 2.6f + landing * 0.85f
            }
            "SPIRAL_SPIN_IN" -> {
                val spinT = easeOutCubic((assetElapsedMs / 460f).coerceIn(0f, 1f))
                val sc = (0.18f + 0.82f * springOvershoot(spinT)) * voiceBoost
                sx = sc
                sy = sc
                ty += (1f - spinT) * 48f * unit + sin(timeSec * 1.55 + phase).toFloat() * 5.5f * unit
                rot = (1f - spinT) * 180f * sideSign + sin(timeSec * 1.2 + phase).toFloat() * 2.4f
                zLift = 0.34f + (1f - spinT) * 1.15f + speechEnergy * 0.14f
            }
            else -> { // "ELASTIC_POP"
                val sq = sin(t420 * PI).toFloat() * 0.11f
                tx += sideSign * landing * 58f * unit + (progress - 0.5f) * 30f * unit * sideSign
                ty += landing * 30f * unit + sin(timeSec * 1.6 + phase).toFloat() * 6f * unit
                sx = (0.24f + 0.76f * spring) * (1f + sq) * voiceBoost
                sy = (0.24f + 0.76f * spring) * (1f - sq) * voiceBoost
                rot = sideSign * 7f * landing + sin(timeSec * 1.3 + phase).toFloat() * 2.2f
                zLift = 0.28f + landing * 0.95f + speechEnergy * 0.16f
            }
        }

        return AssetMotionPose(
            tx = tx,
            ty = ty,
            scaleX = (sx * exitScale).coerceAtLeast(0.06f),
            scaleY = (sy * exitScale).coerceAtLeast(0.06f),
            rotDeg = rot,
            zLift = zLift.coerceIn(0.08f, 1.85f),
            alpha = alpha.coerceIn(0f, 1f),
            effectiveStyle = effStyle
        )
    }

    /**
     * v14.0.0 Tactile Paper-Craft Hardware Accents drawn in the asset's local bitmap space
     * (centered at 0,0 with bounds -halfW..halfW, -halfH..halfH):
     * - Masking tape strip on PEEL_SLIDE / TAPE_PEEL_CORNER
     * - 3D editorial push-pin on PENDULUM_SWING
     * - 220ms hand-drawn impact burst lines on STAMP_SLAM / SLAP_DOWN / ZOOM_WHIP / IMPACT_SHAKE
     */
    fun drawAssetHardwareAccent(
        canvas: Canvas,
        effectiveStyle: String,
        halfW: Float,
        halfH: Float,
        assetElapsedMs: Long,
        accentHex: Int,
        localUnit: Float,
        mediaKind: MediaKind = MediaKind.IMAGE
    ) {
        when (effectiveStyle) {
            "PEEL_SLIDE", "TAPE_PEEL_CORNER" -> {
                if (mediaKind == MediaKind.GIF) return
                val tapeW = (halfW * 0.52f).coerceIn(28f * localUnit, 90f * localUnit)
                val tapeH = (16f * localUnit).coerceAtLeast(10f * localUnit)
                val tapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xCCEFE4C8.toInt()
                    style = Paint.Style.FILL
                }
                val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x55A89672
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f * localUnit
                }
                canvas.save()
                canvas.translate(0f, -halfH + tapeH * 0.18f)
                canvas.rotate(if (effectiveStyle == "TAPE_PEEL_CORNER") -14f else -4.5f)
                val rect = RectF(-tapeW * 0.5f, -tapeH * 0.5f, tapeW * 0.5f, tapeH * 0.5f)
                canvas.drawRect(rect, tapePaint)
                canvas.drawRect(rect, edgePaint)
                canvas.restore()
            }
            "PENDULUM_SWING" -> {
                if (mediaKind == MediaKind.GIF) return
                val pinR = (9f * localUnit).coerceIn(6f * localUnit, 14f * localUnit)
                val py = -halfH + pinR * 1.15f
                val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
                val headP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD93B30.toInt() }
                val specP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt() }
                canvas.drawCircle(pinR * 0.35f, py + pinR * 0.45f, pinR * 0.92f, shadowP)
                canvas.drawCircle(0f, py, pinR, headP)
                canvas.drawCircle(-pinR * 0.28f, py - pinR * 0.28f, pinR * 0.34f, specP)
            }
            "STAMP_SLAM", "SLAP_DOWN", "ZOOM_WHIP", "IMPACT_SHAKE" -> {
                if (assetElapsedMs in 150L..390L) {
                    val burstT = ((assetElapsedMs - 150f) / 240f).coerceIn(0f, 1f)
                    val burstAlpha = ((1f - burstT) * 210f).toInt().coerceIn(0, 210)
                    val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(burstAlpha, Color.red(accentHex), Color.green(accentHex), Color.blue(accentHex))
                        style = Paint.Style.STROKE
                        strokeWidth = (3.4f * localUnit * (1f - burstT * 0.4f)).coerceAtLeast(1.5f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    val baseR = kotlin.math.max(halfW, halfH) * (0.96f + burstT * 0.20f)
                    val rayLen = 18f * localUnit * (1f - burstT * 0.35f)
                    for (k in 0 until 8) {
                        val ang = (k * 45.0 + 22.5) * PI / 180.0
                        val c = cos(ang).toFloat()
                        val s = sin(ang).toFloat()
                        canvas.drawLine(c * baseR, s * baseR, c * (baseR + rayLen), s * (baseR + rayLen), rayPaint)
                    }
                }
            }
        }
    }

    private fun easeOutCubic(t: Float): Float {
        val u = (1f - t).coerceIn(0f, 1f)
        return 1f - u * u * u
    }

    private fun easeOutBounce(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        val n1 = 7.5625f
        val d1 = 2.75f
        return when {
            t < 1f / d1 -> n1 * t * t
            t < 2f / d1 -> { val u = t - 1.5f / d1; n1 * u * u + 0.75f }
            t < 2.5f / d1 -> { val u = t - 2.25f / d1; n1 * u * u + 0.9375f }
            else -> { val u = t - 2.625f / d1; n1 * u * u + 0.984375f }
        }
    }

    private fun springOvershoot(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val u = c - 1f
        return 1f + c3 * u * u * u + c1 * u * u
    }
}
