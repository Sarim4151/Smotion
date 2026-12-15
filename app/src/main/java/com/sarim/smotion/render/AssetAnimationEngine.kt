package com.sarim.smotion.render

import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * v13.9.0 Pro Per-Asset Animation Engine for Smotion Paper Style Shorts.
 * Gives every asset (extra hero cutouts, research paper plates, stickers, and motion GIFs)
 * its own distinct 3-phase choreography:
 *   1) Tactile Entrance (0..440ms)
 *   2) Continuous Retention Idle (float, pendulum sway, beat micro-punch, voice breathing)
 *   3) Smooth Exit Toss/Scale before cut
 */
object AssetAnimationEngine {

    data class AssetMotionPose(
        val tx: Float = 0f,
        val ty: Float = 0f,
        val scaleX: Float = 1f,
        val scaleY: Float = 1f,
        val rotDeg: Float = 0f,
        val zLift: Float = 0.28f,
        val alpha: Float = 1f
    )

    private val autoExtraPool = listOf(
        "SLAP_DOWN",
        "CARD_FLIP",
        "PEEL_SLIDE",
        "ELASTIC_POP",
        "STAMP_SLAM",
        "PENDULUM_SWING",
        "FLOAT_BREATHE"
    )

    private val autoPropPool = listOf(
        "ELASTIC_POP",
        "FLOAT_BREATHE",
        "PENDULUM_SWING",
        "ORBIT_SWAY",
        "PEEL_SLIDE",
        "SLAP_DOWN",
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
            mediaKind == MediaKind.GIF -> when ((sceneIndex + assetIndex) % 4) {
                0 -> "ELASTIC_POP"
                1 -> "FLOAT_BREATHE"
                2 -> "ORBIT_SWAY"
                else -> "PENDULUM_SWING"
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
        val exitScale = (0.62f + 0.38f * exitFactor).coerceIn(0.05f, 1f)
        val exitSlide = (1f - exitFactor).coerceIn(0f, 1f) * 65f * unit * sideSign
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
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    private fun easeOutCubic(t: Float): Float {
        val u = (1f - t).coerceIn(0f, 1f)
        return 1f - u * u * u
    }

    private fun springOvershoot(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val u = c - 1f
        return 1f + c3 * u * u * u + c1 * u * u
    }
}
