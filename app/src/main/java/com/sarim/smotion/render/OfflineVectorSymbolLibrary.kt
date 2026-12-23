package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.VoxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.25 100% Offline Historical, Science & Documentary Vector Symbol Library.
 * 20 crisp, hand-inked archival emblems drawn natively on Android Canvas (zero external files,
 * 4K-sharp at any resolution, domain-gated auto-matching + manual picker).
 */
object OfflineVectorSymbolLibrary {

    enum class SymbolId(val key: String, val label: String) {
        AUTO("AUTO", "Auto Emblem"),
        NONE("NONE", "None"),
        COMPASS("COMPASS", "Compass Rose"),
        MAGNIFIER("MAGNIFIER", "Magnifier"),
        WAX_SEAL("WAX_SEAL", "Wax Seal"),
        SHIP("SHIP", "Voyage Ship"),
        SCROLL("SCROLL", "Ancient Scroll"),
        PYRAMID("PYRAMID", "Pyramid"),
        CROWN("CROWN", "Crown"),
        HOURGLASS("HOURGLASS", "Hourglass"),
        FINGERPRINT("FINGERPRINT", "Fingerprint"),
        REDACTED("REDACTED", "Classified"),
        SWORDS("SWORDS", "Conflict"),
        GLOBE("GLOBE", "Globe"),
        ATOM("ATOM", "Atom Orbit"),
        DNA("DNA", "DNA Helix"),
        PLANET("PLANET", "Planet"),
        LIGHTNING("LIGHTNING", "Lightning"),
        BRAIN("BRAIN", "Human Mind"),
        SCALES("SCALES", "Justice Scales"),
        FILM_REEL("FILM_REEL", "Film Reel"),
        QUESTION_SEAL("QUESTION_SEAL", "Mystery Seal");

        companion object {
            fun fromKey(raw: String): SymbolId =
                entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
        }
    }

    fun inferSymbolForScene(scene: SceneBeat): SymbolId {
        val explicit = SymbolId.fromKey(scene.style.offlineSymbolId)
        if (explicit != SymbolId.AUTO) return explicit

        val text = "${scene.headline} ${scene.line}".lowercase()
        val isScienceAllowed = scene.scienceDiagram.key != "none" ||
            Regex("\\b(quantum|atom|electron|dna|genome|planet|galaxy|orbit|gravity|brain|neuron|psychology)\\b").containsMatchIn(text)

        return when {
            text.contains("sail") || text.contains("ship") || text.contains("voyage") || text.contains("ocean") || text.contains("sea") -> SymbolId.SHIP
            text.contains("map") || text.contains("route") || text.contains("island") || text.contains("journey") || text.contains("expedition") -> SymbolId.COMPASS
            text.contains("clue") || text.contains("evidence") || text.contains("search") || text.contains("investigat") || text.contains("detect") -> SymbolId.QUESTION_SEAL
            text.contains("carved") || text.contains("secret") || text.contains("classified") || text.contains("hidden") || text.contains("file") -> SymbolId.REDACTED
            text.contains("war") || text.contains("battle") || text.contains("attack") || text.contains("army") || text.contains("conquer") -> SymbolId.SWORDS
            text.contains("king") || text.contains("queen") || text.contains("empire") || text.contains("pharaoh") || text.contains("throne") -> SymbolId.CROWN
            text.contains("egypt") || text.contains("pyramid") || text.contains("ancient") || text.contains("temple") || text.contains("ruin") -> SymbolId.PYRAMID
            text.contains("scroll") || text.contains("myth") || text.contains("prophecy") || text.contains("legend") || text.contains("archive") -> SymbolId.SCROLL
            text.contains("year") || text.contains("century") || text.contains("delayed") || text.contains("time") || text.contains("ago") -> SymbolId.HOURGLASS
            text.contains("suspect") || text.contains("crime") || text.contains("identity") || text.contains("witness") -> SymbolId.FINGERPRINT
            text.contains("law") || text.contains("trial") || text.contains("versus") || text.contains(" vs ") || text.contains("justice") -> SymbolId.SCALES
            isScienceAllowed && (text.contains("dna") || text.contains("gene") || text.contains("evolution")) -> SymbolId.DNA
            isScienceAllowed && (text.contains("atom") || text.contains("quantum") || text.contains("electron")) -> SymbolId.ATOM
            isScienceAllowed && (text.contains("planet") || text.contains("space") || text.contains("orbit") || text.contains("earth")) -> SymbolId.PLANET
            text.contains("brain") || text.contains("mind") || text.contains("psychology") || text.contains("memory") -> SymbolId.BRAIN
            text.contains("zeus") || text.contains("thunder") || text.contains("storm") || text.contains("energy") -> SymbolId.LIGHTNING
            text.contains("world") || text.contains("global") || text.contains("nation") || text.contains("country") -> SymbolId.GLOBE
            text.contains("?") || text.contains("what if") || text.contains("mystery") || text.contains("vanish") -> SymbolId.QUESTION_SEAL
            else -> SymbolId.WAX_SEAL
        }
    }

    /**
     * Draws an archival documentary corner emblem stamp with smooth spring pop-in & gentle float.
     * Positioned in the upper-right safe zone so it never overlaps headlines or captions.
     */
    fun drawSceneEmblem(
        canvas: Canvas,
        width: Int,
        height: Int,
        theme: VoxTheme,
        scene: SceneBeat,
        elapsedMs: Long,
        unit: Float
    ) {
        if (!scene.style.showAtmosphere) return
        val sym = inferSymbolForScene(scene)
        if (sym == SymbolId.NONE) return

        // Smooth ease-out pop-in over first 380ms
        val popT = ((elapsedMs - 140L).coerceAtLeast(0L) / 380f).coerceIn(0f, 1f)
        val eased = 1f - (1f - popT) * (1f - popT) * (1f - popT)
        if (eased <= 0.01f) return

        val radius = 34f * unit
        val cx = width - 54f * unit
        val cy = (if (height > width) height * 0.22f else height * 0.23f) + sin(elapsedMs / 950.0).toFloat() * 3.5f * unit

        val inkColor = if (theme.isLight) Color.rgb(34, 24, 18) else Color.rgb(236, 212, 152)
        val accentColor = Color.rgb(196, 52, 42)
        val badgeFill = if (theme.isLight) Color.argb(215, 246, 236, 214) else Color.argb(195, 22, 20, 18)

        canvas.save()
        canvas.translate(cx, cy)
        val sc = 0.72f + 0.28f * eased
        canvas.scale(sc, sc)

        // Subtle archival medallion backing
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeFill
            style = Paint.Style.FILL
            alpha = (210 * eased).toInt()
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * unit
            alpha = (205 * eased).toInt()
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * unit
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            alpha = (225 * eased).toInt()
        }
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * unit
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            alpha = (230 * eased).toInt()
        }

        canvas.drawCircle(0f, 0f, radius, bgPaint)
        canvas.drawCircle(0f, 0f, radius, ringPaint)
        canvas.drawCircle(0f, 0f, radius - 4f * unit, Paint(ringPaint).apply {
            strokeWidth = 1.0f * unit
            alpha = (115 * eased).toInt()
        })

        val r = radius * 0.56f
        when (sym) {
            SymbolId.COMPASS -> {
                canvas.drawCircle(0f, 0f, r * 0.9f, inkPaint)
                val needle = Path().apply {
                    moveTo(0f, -r)
                    lineTo(r * 0.26f, 0f)
                    lineTo(0f, r)
                    lineTo(-r * 0.26f, 0f)
                    close()
                }
                canvas.drawPath(needle, accentPaint)
                canvas.drawLine(-r * 0.85f, 0f, r * 0.85f, 0f, inkPaint)
            }
            SymbolId.MAGNIFIER -> {
                canvas.drawCircle(-r * 0.18f, -r * 0.18f, r * 0.58f, inkPaint)
                canvas.drawLine(r * 0.24f, r * 0.24f, r * 0.88f, r * 0.88f, accentPaint)
            }
            SymbolId.WAX_SEAL -> {
                val fill = Paint(accentPaint).apply { style = Paint.Style.FILL; alpha = (180 * eased).toInt() }
                canvas.drawCircle(0f, 0f, r * 0.85f, fill)
                canvas.drawCircle(0f, 0f, r * 0.58f, inkPaint)
            }
            SymbolId.SHIP -> {
                val hull = Path().apply {
                    moveTo(-r * 0.85f, r * 0.25f)
                    lineTo(r * 0.85f, r * 0.25f)
                    lineTo(r * 0.55f, r * 0.72f)
                    lineTo(-r * 0.55f, r * 0.72f)
                    close()
                }
                canvas.drawPath(hull, inkPaint)
                canvas.drawLine(0f, r * 0.25f, 0f, -r * 0.88f, inkPaint)
                val sail = Path().apply {
                    moveTo(0f, -r * 0.80f)
                    lineTo(r * 0.68f, r * 0.08f)
                    lineTo(0f, r * 0.08f)
                    close()
                }
                canvas.drawPath(sail, accentPaint)
            }
            SymbolId.SCROLL -> {
                canvas.drawRoundRect(RectF(-r * 0.65f, -r * 0.75f, r * 0.65f, r * 0.75f), 4f * unit, 4f * unit, inkPaint)
                canvas.drawLine(-r * 0.35f, -r * 0.30f, r * 0.35f, -r * 0.30f, accentPaint)
                canvas.drawLine(-r * 0.35f, 0f, r * 0.35f, 0f, inkPaint)
                canvas.drawLine(-r * 0.35f, r * 0.30f, r * 0.22f, r * 0.30f, inkPaint)
            }
            SymbolId.PYRAMID -> {
                val p = Path().apply {
                    moveTo(0f, -r * 0.85f)
                    lineTo(r * 0.90f, r * 0.68f)
                    lineTo(-r * 0.90f, r * 0.68f)
                    close()
                }
                canvas.drawPath(p, inkPaint)
                canvas.drawLine(0f, -r * 0.85f, r * 0.18f, r * 0.68f, accentPaint)
            }
            SymbolId.CROWN -> {
                val p = Path().apply {
                    moveTo(-r * 0.80f, r * 0.55f)
                    lineTo(-r * 0.80f, -r * 0.35f)
                    lineTo(-r * 0.32f, r * 0.05f)
                    lineTo(0f, -r * 0.65f)
                    lineTo(r * 0.32f, r * 0.05f)
                    lineTo(r * 0.80f, -r * 0.35f)
                    lineTo(r * 0.80f, r * 0.55f)
                    close()
                }
                canvas.drawPath(p, accentPaint)
            }
            SymbolId.HOURGLASS -> {
                canvas.drawLine(-r * 0.65f, -r * 0.80f, r * 0.65f, -r * 0.80f, inkPaint)
                canvas.drawLine(-r * 0.65f, r * 0.80f, r * 0.65f, r * 0.80f, inkPaint)
                val p = Path().apply {
                    moveTo(-r * 0.55f, -r * 0.80f)
                    lineTo(r * 0.55f, r * 0.80f)
                    lineTo(-r * 0.55f, r * 0.80f)
                    lineTo(r * 0.55f, -r * 0.80f)
                    close()
                }
                canvas.drawPath(p, accentPaint)
            }
            SymbolId.FINGERPRINT -> {
                for (i in 1..4) {
                    val rr = r * (0.22f * i)
                    canvas.drawArc(RectF(-rr, -rr * 1.15f, rr, rr * 1.15f), -160f, 260f, false, if (i % 2 == 0) accentPaint else inkPaint)
                }
            }
            SymbolId.REDACTED -> {
                canvas.drawRect(-r * 0.82f, -r * 0.55f, r * 0.82f, -r * 0.15f, Paint(accentPaint).apply { style = Paint.Style.FILL })
                canvas.drawRect(-r * 0.82f, r * 0.08f, r * 0.52f, r * 0.45f, Paint(inkPaint).apply { style = Paint.Style.FILL })
            }
            SymbolId.SWORDS -> {
                canvas.drawLine(-r * 0.72f, -r * 0.72f, r * 0.72f, r * 0.72f, inkPaint)
                canvas.drawLine(r * 0.72f, -r * 0.72f, -r * 0.72f, r * 0.72f, accentPaint)
                canvas.drawLine(-r * 0.65f, r * 0.25f, -r * 0.25f, r * 0.65f, inkPaint)
                canvas.drawLine(r * 0.65f, r * 0.25f, r * 0.25f, r * 0.65f, inkPaint)
            }
            SymbolId.GLOBE -> {
                canvas.drawCircle(0f, 0f, r * 0.85f, inkPaint)
                canvas.drawOval(RectF(-r * 0.42f, -r * 0.85f, r * 0.42f, r * 0.85f), accentPaint)
                canvas.drawLine(-r * 0.85f, 0f, r * 0.85f, 0f, inkPaint)
            }
            SymbolId.ATOM -> {
                canvas.drawCircle(0f, 0f, r * 0.18f, Paint(accentPaint).apply { style = Paint.Style.FILL })
                for (deg in listOf(0f, 60f, -60f)) {
                    canvas.save()
                    canvas.rotate(deg)
                    canvas.drawOval(RectF(-r * 0.92f, -r * 0.34f, r * 0.92f, r * 0.34f), inkPaint)
                    canvas.restore()
                }
            }
            SymbolId.DNA -> {
                val p1 = Path()
                val p2 = Path()
                for (i in 0..12) {
                    val f = i / 12f
                    val yy = -r * 0.85f + f * r * 1.70f
                    val xx = sin(f * PI * 2.0).toFloat() * r * 0.46f
                    if (i == 0) {
                        p1.moveTo(xx, yy); p2.moveTo(-xx, yy)
                    } else {
                        p1.lineTo(xx, yy); p2.lineTo(-xx, yy)
                    }
                    if (i % 3 == 1) canvas.drawLine(xx, yy, -xx, yy, inkPaint)
                }
                canvas.drawPath(p1, accentPaint)
                canvas.drawPath(p2, inkPaint)
            }
            SymbolId.PLANET -> {
                canvas.drawCircle(0f, 0f, r * 0.56f, inkPaint)
                canvas.save()
                canvas.rotate(-24f)
                canvas.drawOval(RectF(-r * 0.98f, -r * 0.26f, r * 0.98f, r * 0.26f), accentPaint)
                canvas.restore()
            }
            SymbolId.LIGHTNING -> {
                val p = Path().apply {
                    moveTo(r * 0.15f, -r * 0.90f)
                    lineTo(-r * 0.42f, r * 0.05f)
                    lineTo(r * 0.08f, r * 0.05f)
                    lineTo(-r * 0.18f, r * 0.90f)
                    lineTo(r * 0.46f, -r * 0.12f)
                    lineTo(-r * 0.02f, -r * 0.12f)
                    close()
                }
                canvas.drawPath(p, accentPaint)
            }
            SymbolId.BRAIN -> {
                canvas.drawArc(RectF(-r * 0.78f, -r * 0.65f, 0f, r * 0.65f), 90f, 180f, false, inkPaint)
                canvas.drawArc(RectF(0f, -r * 0.65f, r * 0.78f, r * 0.65f), -90f, 180f, false, accentPaint)
                canvas.drawLine(0f, -r * 0.65f, 0f, r * 0.65f, inkPaint)
            }
            SymbolId.SCALES -> {
                canvas.drawLine(0f, -r * 0.72f, 0f, r * 0.72f, inkPaint)
                canvas.drawLine(-r * 0.72f, -r * 0.35f, r * 0.72f, -r * 0.35f, accentPaint)
                canvas.drawArc(RectF(-r * 0.92f, -r * 0.10f, -r * 0.44f, r * 0.28f), 0f, 180f, false, inkPaint)
                canvas.drawArc(RectF(r * 0.44f, -r * 0.10f, r * 0.92f, r * 0.28f), 0f, 180f, false, inkPaint)
            }
            SymbolId.FILM_REEL -> {
                canvas.drawCircle(0f, 0f, r * 0.85f, inkPaint)
                for (a in 0 until 4) {
                    val ang = a * (PI / 2.0)
                    canvas.drawCircle((cos(ang) * r * 0.42f).toFloat(), (sin(ang) * r * 0.42f).toFloat(), r * 0.18f, accentPaint)
                }
            }
            else -> {
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    textSize = radius * 1.05f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    alpha = (235 * eased).toInt()
                }
                canvas.drawText("?", 0f, radius * 0.36f, tp)
            }
        }
        canvas.restore()
    }
}
