package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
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
 * 100% On-Device Procedural Paper-Cutout Illustration & Prop Library (38+ High-Detail Vector Cutouts).
 * Covers Science & Space, Myths & Ancient History, Superheroes & Comics, Money & Mysteries.
 * Every prop is rendered with a tactile white sticker border, soft paper drop shadow,
 * rich multi-layer shading, and subtle 12fps stop-motion wiggle — zero external downloads required!
 */
object PaperCutoutPropLibrary {

    enum class PropKind {
        // Science & Space
        EARTH_GLOBE, ROCKET_SHIP, ATOM_CORE, DNA_STRAND, BRAIN_SPARK,
        VOLCANO_ERUPT, AIRPLANE_JET, CLOCK_TIME, BLACK_HOLE, LIGHTNING_BOLT,
        OCEAN_WAVE, MAGNET_FIELD,
        // Myths, Folklore & Ancient History
        GREEK_TEMPLE, POSEIDON_TRIDENT, EGYPT_PYRAMID, EYE_OF_HORUS,
        DRAGON_MYTH, SWORD_SHIELD, ANCIENT_SCROLL, VIKING_SHIP,
        ROYAL_CROWN, MYTH_MASK, LOTUS_CHAKRA,
        // Superheroes, Comics & Pop Culture
        COMIC_POW_BURST, HERO_CAPE_EMBLEM, HERO_SHIELD, COMIC_MASK,
        ENERGY_FIST, CITY_SKYLINE, METEOR_CRYSTAL, COMIC_SPEECH,
        // Money, Geopolitics & Mysteries
        GOLD_COINS, MAGNIFYING_GLASS, SECRET_FILE, CHESS_KING,
        SKULL_MYSTERY, SCALES_JUSTICE, VINTAGE_CAMERA
    }

    /**
     * Automatically matches the best paper-cutout illustration to any scene's narration,
     * headline, surroundings, or theme so every single scene looks richly illustrated.
     */
    fun resolvePropForScene(scene: SceneBeat, theme: VoxTheme): PropKind {
        val text = "${scene.headline} ${scene.line} ${scene.surroundings}".lowercase()
        return when {
            // Superheroes & Comics
            containsAny(text, "superhero", "superman", "batman", "spider", "avengers", "marvel", "dc ", "hero", "cape", "krypton") ->
                if (containsAny(text, "shield", "captain", "vibranium", "armor")) PropKind.HERO_SHIELD
                else if (containsAny(text, "mask", "batman", "spider", "identity", "secret")) PropKind.COMIC_MASK
                else if (containsAny(text, "punch", "power", "strength", "smash", "hulk", "thor", "iron man", "energy")) PropKind.ENERGY_FIST
                else if (containsAny(text, "crystal", "meteor", "kryptonite", "infinity", "stone", "gem")) PropKind.METEOR_CRYSTAL
                else PropKind.HERO_CAPE_EMBLEM
            containsAny(text, "comic", "manga", "anime", "villain", "panel", "pow", "bam", "boom", "fight", "battle") ->
                if (containsAny(text, "city", "gotham", "metropolis", "new york", "tokyo")) PropKind.CITY_SKYLINE
                else PropKind.COMIC_POW_BURST

            // Myths, Gods, Folklore & Ancient History
            containsAny(text, "zeus", "olympus", "greek", "athena", "parthenon", "apollo", "sparta", "rome", "roman", "temple") -> PropKind.GREEK_TEMPLE
            containsAny(text, "poseidon", "atlantis", "trident", "shiva", "trishul", "neptune") -> PropKind.POSEIDON_TRIDENT
            containsAny(text, "egypt", "pharaoh", "pyramid", "giza", "anubis", "ra ", "sphinx") -> PropKind.EGYPT_PYRAMID
            containsAny(text, "horus", "illuminati", "curse", "prophecy", "oracle", "all-seeing", "eye") -> PropKind.EYE_OF_HORUS
            containsAny(text, "dragon", "wyvern", "hydra", "serpent", "beast", "monster", "kraken", "demon") -> PropKind.DRAGON_MYTH
            containsAny(text, "sword", "excalibur", "knight", "warrior", "war", "samurai", "gladiator", "arthur", "achilles") -> PropKind.SWORD_SHIELD
            containsAny(text, "viking", "norse", "odin", "valhalla", "ship", "pirate", "voyage", "sail") -> PropKind.VIKING_SHIP
            containsAny(text, "myth", "legend", "folklore", "ancient", "scroll", "scripture", "book", "story", "epic") -> PropKind.ANCIENT_SCROLL
            containsAny(text, "king", "queen", "emperor", "empire", "dynasty", "throne", "crown", "kingdom") -> PropKind.ROYAL_CROWN
            containsAny(text, "hindu", "mahabharata", "ramayana", "krishna", "vishnu", "buddha", "karma", "chakra", "lotus", "india") -> PropKind.LOTUS_CHAKRA
            containsAny(text, "ghost", "spirit", "haunted", "mask", "oni", "yokai", "vampire", "werewolf") -> PropKind.MYTH_MASK

            // Science, Nature & Space
            containsAny(text, "plane", "flight", "airplane", "jet", "fly", "pilot", "aviation", "lift") -> PropKind.AIRPLANE_JET
            containsAny(text, "rocket", "nasa", "mars", "moon", "launch", "astronaut", "spacecraft") -> PropKind.ROCKET_SHIP
            containsAny(text, "black hole", "singularity", "galaxy", "universe", "cosmos", "event horizon", "wormhole") -> PropKind.BLACK_HOLE
            containsAny(text, "earth", "planet", "gravity", "orbit", "atmosphere", "spin", "rotation", "world", "global") -> PropKind.EARTH_GLOBE
            containsAny(text, "atom", "quantum", "nuclear", "electron", "proton", "physics", "radiation", "fusion") -> PropKind.ATOM_CORE
            containsAny(text, "dna", "gene", "evolution", "virus", "cell", "biology", "human", "body", "mutation") -> PropKind.DNA_STRAND
            containsAny(text, "brain", "mind", "memory", "dream", "sleep", "ai ", "intelligence", "think", "psychology") -> PropKind.BRAIN_SPARK
            containsAny(text, "volcano", "lava", "earthquake", "eruption", "fire", "magma", "mountain", "dinosaur") -> PropKind.VOLCANO_ERUPT
            containsAny(text, "ocean", "sea", "tsunami", "water", "flood", "deep", "shark", "whale", "ice") -> PropKind.OCEAN_WAVE
            containsAny(text, "lightning", "electric", "thunder", "tesla", "volt", "storm", "shock") -> PropKind.LIGHTNING_BOLT
            containsAny(text, "magnet", "pole", "compass", "field", "metal") -> PropKind.MAGNET_FIELD
            containsAny(text, "time", "second", "minute", "hour", "year", "century", "future", "past", "clock", "stop") -> PropKind.CLOCK_TIME

            // Money, Mysteries, Society
            containsAny(text, "money", "dollar", "billion", "million", "rich", "economy", "gold", "bank", "price", "cost", "coffee", "trade") -> PropKind.GOLD_COINS
            containsAny(text, "mystery", "secret", "classified", "cia", "conspiracy", "hidden", "file", "truth", "missing") -> PropKind.SECRET_FILE
            containsAny(text, "clue", "detective", "investigat", "search", "discover", "evidence", "why") -> PropKind.MAGNIFYING_GLASS
            containsAny(text, "chess", "strategy", "game", "trap", "checkmate", "move") -> PropKind.CHESS_KING
            containsAny(text, "death", "dead", "poison", "danger", "extinct", "survive", "skull", "apocalypse") -> PropKind.SKULL_MYSTERY
            containsAny(text, "law", "court", "justice", "crime", "ban", "illegal", "rule") -> PropKind.SCALES_JUSTICE
            containsAny(text, "movie", "film", "camera", "youtube", "media", "photo", "viral") -> PropKind.VINTAGE_CAMERA

            // Theme-aware default fallback
            theme == VoxTheme.MYTHOLOGY_GOLD -> PropKind.ANCIENT_SCROLL
            theme == VoxTheme.COMIC_POP -> PropKind.COMIC_POW_BURST
            theme == VoxTheme.COBALT_ZINE -> PropKind.ATOM_CORE
            else -> PropKind.EARTH_GLOBE
        }
    }

    private fun containsAny(text: String, vararg keys: String): Boolean = keys.any { text.contains(it) }

    /**
     * Draws the chosen paper-cutout illustration centered inside [bounds] with white sticker backing,
     * tactile drop shadow, smooth pop-in scale, and subtle 12fps stop-motion wiggle.
     */
    fun drawPropCutout(
        canvas: Canvas,
        bounds: RectF,
        prop: PropKind,
        progress: Float,
        wiggleDeg: Float,
        unit: Float,
        accentHex: Int
    ) {
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val r = min(bounds.width(), bounds.height()) * 0.42f
        val pop = (progress / 0.16f).coerceIn(0f, 1f)
        val scale = 0.72f + 0.28f * (1f - (1f - pop) * (1f - pop) * (1f - pop))

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(wiggleDeg * 1.1f)
        canvas.scale(scale, scale)

        // Tactile circular/organic white paper sticker backing with drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x52000000 }
        canvas.drawCircle(10f * unit, 14f * unit, r * 1.04f, shadowPaint)

        val backingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF6EC.toInt() }
        canvas.drawCircle(0f, 0f, r * 1.03f, backingPaint)

        // Subtle inner colored badge disc for vibrant pop
        val innerDisc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (prop) {
                PropKind.COMIC_POW_BURST, PropKind.HERO_CAPE_EMBLEM, PropKind.ENERGY_FIST, PropKind.HERO_SHIELD -> 0xFFFFE566.toInt()
                PropKind.GREEK_TEMPLE, PropKind.EGYPT_PYRAMID, PropKind.ANCIENT_SCROLL, PropKind.ROYAL_CROWN, PropKind.EYE_OF_HORUS -> 0xFFF3E2B8.toInt()
                PropKind.BLACK_HOLE, PropKind.ROCKET_SHIP, PropKind.ATOM_CORE, PropKind.CITY_SKYLINE, PropKind.SKULL_MYSTERY -> 0xFF141E30.toInt()
                else -> 0xFF1A3A4A.toInt()
            }
        }
        canvas.drawCircle(0f, 0f, r * 0.90f, innerDisc)

        // Draw the specific detailed vector cutout
        when (prop) {
            PropKind.EARTH_GLOBE -> drawEarthGlobe(canvas, r, progress, unit)
            PropKind.ROCKET_SHIP -> drawRocketShip(canvas, r, progress, unit)
            PropKind.ATOM_CORE -> drawAtomCore(canvas, r, progress, unit, accentHex)
            PropKind.DNA_STRAND -> drawDnaStrand(canvas, r, progress, unit)
            PropKind.BRAIN_SPARK -> drawBrainSpark(canvas, r, progress, unit, accentHex)
            PropKind.VOLCANO_ERUPT -> drawVolcano(canvas, r, progress, unit)
            PropKind.AIRPLANE_JET -> drawAirplane(canvas, r, progress, unit)
            PropKind.CLOCK_TIME -> drawClock(canvas, r, progress, unit)
            PropKind.BLACK_HOLE -> drawBlackHole(canvas, r, progress, unit)
            PropKind.LIGHTNING_BOLT -> drawLightningBolt(canvas, r, progress, unit)
            PropKind.OCEAN_WAVE -> drawOceanWave(canvas, r, progress, unit)
            PropKind.MAGNET_FIELD -> drawMagnet(canvas, r, unit)

            PropKind.GREEK_TEMPLE -> drawGreekTemple(canvas, r, unit)
            PropKind.POSEIDON_TRIDENT -> drawTrident(canvas, r, progress, unit)
            PropKind.EGYPT_PYRAMID -> drawPyramid(canvas, r, unit)
            PropKind.EYE_OF_HORUS -> drawEyeOfHorus(canvas, r, progress, unit)
            PropKind.DRAGON_MYTH -> drawDragonEmblem(canvas, r, progress, unit)
            PropKind.SWORD_SHIELD -> drawSwordAndShield(canvas, r, unit)
            PropKind.ANCIENT_SCROLL -> drawAncientScroll(canvas, r, unit)
            PropKind.VIKING_SHIP -> drawVikingShip(canvas, r, progress, unit)
            PropKind.ROYAL_CROWN -> drawRoyalCrown(canvas, r, unit)
            PropKind.MYTH_MASK -> drawMythMask(canvas, r, unit)
            PropKind.LOTUS_CHAKRA -> drawLotusChakra(canvas, r, progress, unit)

            PropKind.COMIC_POW_BURST -> drawComicPowBurst(canvas, r, progress, unit)
            PropKind.HERO_CAPE_EMBLEM -> drawHeroEmblem(canvas, r, unit)
            PropKind.HERO_SHIELD -> drawHeroShield(canvas, r, unit)
            PropKind.COMIC_MASK -> drawComicMask(canvas, r, unit)
            PropKind.ENERGY_FIST -> drawEnergyAura(canvas, r, progress, unit)
            PropKind.CITY_SKYLINE -> drawCitySkyline(canvas, r, unit)
            PropKind.METEOR_CRYSTAL -> drawCrystal(canvas, r, progress, unit)
            PropKind.COMIC_SPEECH -> drawComicSpeech(canvas, r, unit)

            PropKind.GOLD_COINS -> drawGoldCoins(canvas, r, unit)
            PropKind.MAGNIFYING_GLASS -> drawMagnifyingGlass(canvas, r, unit)
            PropKind.SECRET_FILE -> drawSecretFile(canvas, r, unit)
            PropKind.CHESS_KING -> drawChessKing(canvas, r, unit)
            PropKind.SKULL_MYSTERY -> drawSkull(canvas, r, unit)
            PropKind.SCALES_JUSTICE -> drawScales(canvas, r, progress, unit)
            PropKind.VINTAGE_CAMERA -> drawVintageCamera(canvas, r, unit)
        }

        // Crisp dark ink sticker outline
        val inkRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4.5f * unit
        }
        canvas.drawCircle(0f, 0f, r * 0.90f, inkRing)
        canvas.restore()
    }

    // ==================== SCIENCE & SPACE ====================

    private fun drawEarthGlobe(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val ocean = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(-r * 0.25f, -r * 0.25f, r * 1.1f, 0xFF38BDF8.toInt(), 0xFF0C4A6E.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(0f, 0f, r * 0.72f, ocean)
        val land = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4ADE80.toInt() }
        val shift = (progress - 0.5f) * r * 0.22f
        canvas.save()
        val clip = Path().apply { addCircle(0f, 0f, r * 0.72f, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawOval(RectF(-r * 0.55f + shift, -r * 0.45f, -r * 0.05f + shift, r * 0.12f), land)
        canvas.drawOval(RectF(r * 0.05f + shift, -r * 0.35f, r * 0.62f + shift, r * 0.30f), land)
        canvas.drawOval(RectF(-r * 0.30f + shift, r * 0.22f, r * 0.18f + shift, r * 0.62f), land)
        // Cloud wisp
        val cloud = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt() }
        canvas.drawRoundRect(RectF(-r * 0.45f - shift * 0.5f, -r * 0.12f, r * 0.15f - shift * 0.5f, r * 0.02f), 12f * unit, 12f * unit, cloud)
        canvas.restore()
    }

    private fun drawRocketShip(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        canvas.save()
        canvas.rotate(-32f)
        val flameScale = 0.85f + 0.25f * sin(progress * 28.0).toFloat()
        val flame = Path().apply {
            moveTo(-r * 0.16f, r * 0.34f)
            lineTo(0f, r * (0.34f + 0.42f * flameScale))
            lineTo(r * 0.16f, r * 0.34f)
            close()
        }
        canvas.drawPath(flame, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF97316.toInt() })
        val finPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() }
        val leftFin = Path().apply { moveTo(-r * 0.22f, r * 0.08f); lineTo(-r * 0.46f, r * 0.40f); lineTo(-r * 0.16f, r * 0.34f); close() }
        val rightFin = Path().apply { moveTo(r * 0.22f, r * 0.08f); lineTo(r * 0.46f, r * 0.40f); lineTo(r * 0.16f, r * 0.34f); close() }
        canvas.drawPath(leftFin, finPaint)
        canvas.drawPath(rightFin, finPaint)
        val body = Path().apply {
            moveTo(0f, -r * 0.66f)
            quadTo(r * 0.34f, -r * 0.20f, r * 0.22f, r * 0.34f)
            lineTo(-r * 0.22f, r * 0.34f)
            quadTo(-r * 0.34f, -r * 0.20f, 0f, -r * 0.66f)
            close()
        }
        canvas.drawPath(body, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8FAFC.toInt() })
        canvas.drawCircle(0f, -r * 0.10f, r * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() })
        canvas.drawCircle(0f, -r * 0.10f, r * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit })
        canvas.restore()
    }

    private fun drawAtomCore(canvas: Canvas, r: Float, progress: Float, unit: Float, accentHex: Int) {
        val orbitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF38BDF8.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 5f * unit
        }
        for (deg in listOf(0f, 60f, 120f)) {
            canvas.save()
            canvas.rotate(deg + progress * 35f)
            canvas.drawOval(RectF(-r * 0.72f, -r * 0.26f, r * 0.72f, r * 0.26f), orbitPaint)
            val ang = progress * 2f * PI.toFloat() + deg
            canvas.drawCircle(cos(ang) * r * 0.72f, sin(ang) * r * 0.26f, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
            canvas.restore()
        }
        canvas.drawCircle(0f, 0f, r * 0.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() })
    }

    private fun drawDnaStrand(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val rung = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt(); strokeWidth = 6f * unit }
        val s1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt(); style = Paint.Style.STROKE; strokeWidth = 9f * unit; strokeCap = Paint.Cap.ROUND }
        val s2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF43F5E.toInt(); style = Paint.Style.STROKE; strokeWidth = 9f * unit; strokeCap = Paint.Cap.ROUND }
        val p1 = Path()
        val p2 = Path()
        for (i in 0..16) {
            val t = i / 16f
            val y = -r * 0.65f + t * r * 1.30f
            val x1 = sin(t * 2.5 * PI + progress * 5.0).toFloat() * r * 0.38f
            val x2 = -x1
            if (i == 0) { p1.moveTo(x1, y); p2.moveTo(x2, y) } else { p1.lineTo(x1, y); p2.lineTo(x2, y) }
            if (i % 2 == 1) canvas.drawLine(x1, y, x2, y, rung)
        }
        canvas.drawPath(p1, s1)
        canvas.drawPath(p2, s2)
    }

    private fun drawBrainSpark(canvas: Canvas, r: Float, progress: Float, unit: Float, accentHex: Int) {
        val pink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF472B6.toInt() }
        val darkPink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9D174D.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit }
        canvas.drawCircle(-r * 0.22f, -r * 0.12f, r * 0.34f, pink)
        canvas.drawCircle(r * 0.22f, -r * 0.12f, r * 0.34f, pink)
        canvas.drawCircle(-r * 0.18f, r * 0.18f, r * 0.26f, pink)
        canvas.drawCircle(r * 0.18f, r * 0.18f, r * 0.26f, pink)
        canvas.drawLine(0f, -r * 0.44f, 0f, r * 0.42f, darkPink)
        // Glowing idea sparks
        val pulse = 0.7f + 0.3f * sin(progress * 14.0).toFloat()
        val spark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; strokeWidth = 6f * unit; strokeCap = Paint.Cap.ROUND }
        for (deg in listOf(-60f, -90f, -120f)) {
            val rad = Math.toRadians(deg.toDouble())
            canvas.drawLine(
                cos(rad).toFloat() * r * 0.52f, sin(rad).toFloat() * r * 0.52f,
                cos(rad).toFloat() * r * (0.64f + 0.12f * pulse), sin(rad).toFloat() * r * (0.64f + 0.12f * pulse), spark
            )
        }
    }

    private fun drawVolcano(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val mtn = Path().apply {
            moveTo(-r * 0.72f, r * 0.56f)
            lineTo(-r * 0.20f, -r * 0.32f)
            lineTo(r * 0.20f, -r * 0.32f)
            lineTo(r * 0.72f, r * 0.56f)
            close()
        }
        canvas.drawPath(mtn, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF44403C.toInt() })
        val lava = Path().apply {
            moveTo(-r * 0.20f, -r * 0.32f)
            lineTo(r * 0.20f, -r * 0.32f)
            lineTo(r * 0.30f, r * 0.05f)
            lineTo(r * 0.08f, -r * 0.08f)
            lineTo(-r * 0.05f, r * 0.14f)
            lineTo(-r * 0.26f, -r * 0.06f)
            close()
        }
        canvas.drawPath(lava, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() })
        val smokeY = -r * 0.50f - (progress * 14f * unit)
        canvas.drawCircle(-r * 0.10f, smokeY, r * 0.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt() })
        canvas.drawCircle(r * 0.14f, smokeY - r * 0.08f, r * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8F0.toInt() })
    }

    private fun drawAirplane(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        canvas.save()
        canvas.rotate(-18f + sin(progress * 8.0).toFloat() * 4f)
        val plane = Path().apply {
            moveTo(r * 0.72f, 0f)
            lineTo(r * 0.18f, -r * 0.12f)
            lineTo(-r * 0.18f, -r * 0.62f)
            lineTo(-r * 0.32f, -r * 0.62f)
            lineTo(-r * 0.14f, -r * 0.12f)
            lineTo(-r * 0.54f, -r * 0.10f)
            lineTo(-r * 0.68f, -r * 0.30f)
            lineTo(-r * 0.76f, -r * 0.30f)
            lineTo(-r * 0.66f, 0f)
            lineTo(-r * 0.76f, r * 0.30f)
            lineTo(-r * 0.68f, r * 0.30f)
            lineTo(-r * 0.54f, r * 0.10f)
            lineTo(-r * 0.14f, r * 0.12f)
            lineTo(-r * 0.32f, r * 0.62f)
            lineTo(-r * 0.18f, r * 0.62f)
            lineTo(r * 0.18f, r * 0.12f)
            close()
        }
        canvas.drawPath(plane, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8FAFC.toInt() })
        canvas.drawPath(plane, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f * unit })
        canvas.restore()
    }

    private fun drawClock(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        canvas.drawCircle(0f, 0f, r * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFEF9C3.toInt() })
        canvas.drawCircle(0f, 0f, r * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt(); style = Paint.Style.STROKE; strokeWidth = 8f * unit })
        val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt(); strokeWidth = 8f * unit; strokeCap = Paint.Cap.ROUND }
        val minAng = (progress * 360f - 90f) * PI.toFloat() / 180f
        canvas.drawLine(0f, 0f, cos(minAng) * r * 0.48f, sin(minAng) * r * 0.48f, hand)
        canvas.drawLine(0f, 0f, r * 0.28f, -r * 0.12f, hand)
        canvas.drawCircle(0f, 0f, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() })
    }

    private fun drawBlackHole(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(0f, 0f, r * 0.78f, intArrayOf(0xFF000000.toInt(), 0xFFF97316.toInt(), 0xFFFACC15.toInt(), 0x00000000), floatArrayOf(0.38f, 0.55f, 0.72f, 1f), Shader.TileMode.CLAMP)
        }
        canvas.save()
        canvas.rotate(-16f + progress * 10f)
        canvas.drawOval(RectF(-r * 0.80f, -r * 0.28f, r * 0.80f, r * 0.28f), ring)
        canvas.drawCircle(0f, 0f, r * 0.36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK })
        canvas.drawCircle(0f, 0f, r * 0.38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit })
        canvas.restore()
    }

    private fun drawLightningBolt(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val bolt = Path().apply {
            moveTo(r * 0.14f, -r * 0.70f)
            lineTo(-r * 0.34f, r * 0.06f)
            lineTo(r * 0.04f, r * 0.06f)
            lineTo(-r * 0.18f, r * 0.70f)
            lineTo(r * 0.36f, -r * 0.10f)
            lineTo(-r * 0.02f, -r * 0.10f)
            close()
        }
        canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E1B18.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit })
    }

    private fun drawOceanWave(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val wave = Path().apply {
            moveTo(-r * 0.72f, r * 0.45f)
            quadTo(-r * 0.35f, -r * 0.55f, r * 0.20f, -r * 0.22f)
            quadTo(-r * 0.05f, -r * 0.10f, r * 0.08f, r * 0.10f)
            quadTo(r * 0.42f, -r * 0.12f, r * 0.72f, r * 0.45f)
            close()
        }
        canvas.drawPath(wave, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0284C7.toInt() })
        canvas.drawCircle(r * 0.18f, -r * 0.24f + sin(progress * 10.0).toFloat() * 6f * unit, r * 0.12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawMagnet(canvas: Canvas, r: Float, unit: Float) {
        val uPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt(); style = Paint.Style.STROKE; strokeWidth = r * 0.24f; strokeCap = Paint.Cap.BUTT }
        canvas.drawArc(RectF(-r * 0.42f, -r * 0.42f, r * 0.42f, r * 0.42f), 180f, 180f, false, uPaint)
        canvas.drawLine(-r * 0.42f, 0f, -r * 0.42f, r * 0.44f, uPaint)
        canvas.drawLine(r * 0.42f, 0f, r * 0.42f, r * 0.44f, uPaint)
        val tip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8F0.toInt() }
        canvas.drawRect(-r * 0.54f, r * 0.26f, -r * 0.30f, r * 0.46f, tip)
        canvas.drawRect(r * 0.30f, r * 0.26f, r * 0.54f, r * 0.46f, tip)
    }

    // ==================== MYTHS, FOLKLORE & ANCIENT HISTORY ====================

    private fun drawGreekTemple(canvas: Canvas, r: Float, unit: Float) {
        val marble = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDFBF7.toInt() }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF44403C.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f * unit }
        // Roof pediment
        val roof = Path().apply { moveTo(-r * 0.68f, -r * 0.24f); lineTo(0f, -r * 0.62f); lineTo(r * 0.68f, -r * 0.24f); close() }
        canvas.drawPath(roof, marble); canvas.drawPath(roof, stroke)
        // 4 fluted columns
        for (i in -3..3 step 2) {
            val cx = i * r * 0.17f
            val col = RectF(cx - r * 0.06f, -r * 0.24f, cx + r * 0.06f, r * 0.38f)
            canvas.drawRect(col, marble); canvas.drawRect(col, stroke)
        }
        // Stepped base
        val base = RectF(-r * 0.72f, r * 0.38f, r * 0.72f, r * 0.54f)
        canvas.drawRect(base, marble); canvas.drawRect(base, stroke)
    }

    private fun drawTrident(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEAB308.toInt(); style = Paint.Style.STROKE; strokeWidth = 11f * unit; strokeCap = Paint.Cap.ROUND }
        canvas.drawLine(0f, -r * 0.66f, 0f, r * 0.66f, gold)
        canvas.drawArc(RectF(-r * 0.44f, -r * 0.46f, r * 0.44f, r * 0.06f), 0f, 180f, false, gold)
        canvas.drawLine(-r * 0.44f, -r * 0.20f, -r * 0.44f, -r * 0.56f, gold)
        canvas.drawLine(r * 0.44f, -r * 0.20f, r * 0.44f, -r * 0.56f, gold)
        // Glowing tips
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt(); alpha = (150 + 80 * sin(progress * 10.0)).toInt() }
        canvas.drawCircle(0f, -r * 0.66f, 10f * unit, glow)
    }

    private fun drawPyramid(canvas: Canvas, r: Float, unit: Float) {
        val leftFace = Path().apply { moveTo(0f, -r * 0.56f); lineTo(-r * 0.70f, r * 0.48f); lineTo(r * 0.08f, r * 0.48f); close() }
        val rightFace = Path().apply { moveTo(0f, -r * 0.56f); lineTo(r * 0.08f, r * 0.48f); lineTo(r * 0.70f, r * 0.48f); close() }
        canvas.drawPath(leftFace, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEAB308.toInt() })
        canvas.drawPath(rightFace, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFA16207.toInt() })
        canvas.drawCircle(r * 0.40f, -r * 0.40f, r * 0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF97316.toInt() })
    }

    private fun drawEyeOfHorus(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1C1917.toInt(); style = Paint.Style.STROKE; strokeWidth = 9f * unit; strokeCap = Paint.Cap.ROUND }
        val eye = Path().apply {
            moveTo(-r * 0.64f, 0f)
            quadTo(0f, -r * 0.46f, r * 0.64f, 0f)
            quadTo(0f, r * 0.42f, -r * 0.64f, 0f)
            close()
        }
        canvas.drawPath(eye, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawPath(eye, ink)
        canvas.drawCircle(0f, 0f, r * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD97706.toInt() })
        canvas.drawCircle(0f, 0f, r * 0.11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK })
        // Spiral tear mark
        canvas.drawLine(0f, r * 0.24f, 0f, r * 0.58f, ink)
        canvas.drawLine(-r * 0.12f, r * 0.22f, -r * 0.34f, r * 0.52f, ink)
    }

    private fun drawDragonEmblem(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val crimson = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB91C1C.toInt() }
        val wing = Path().apply {
            moveTo(-r * 0.10f, r * 0.10f)
            lineTo(-r * 0.68f, -r * 0.42f)
            lineTo(-r * 0.52f, r * 0.20f)
            lineTo(0f, r * 0.46f)
            lineTo(r * 0.52f, r * 0.20f)
            lineTo(r * 0.68f, -r * 0.42f)
            lineTo(r * 0.10f, r * 0.10f)
            lineTo(0f, -r * 0.54f)
            close()
        }
        canvas.drawPath(wing, crimson)
        canvas.drawCircle(-r * 0.08f, -r * 0.26f, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        canvas.drawCircle(r * 0.08f, -r * 0.26f, 6f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
    }

    private fun drawSwordAndShield(canvas: Canvas, r: Float, unit: Float) {
        // Diagonal steel sword behind shield
        val blade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt(); strokeWidth = 14f * unit; strokeCap = Paint.Cap.ROUND }
        canvas.drawLine(-r * 0.58f, -r * 0.58f, r * 0.58f, r * 0.58f, blade)
        // Shield crest
        val shield = Path().apply {
            moveTo(-r * 0.44f, -r * 0.42f)
            lineTo(r * 0.44f, -r * 0.42f)
            lineTo(r * 0.44f, r * 0.06f)
            quadTo(r * 0.40f, r * 0.46f, 0f, r * 0.62f)
            quadTo(-r * 0.40f, r * 0.46f, -r * 0.44f, r * 0.06f)
            close()
        }
        canvas.drawPath(shield, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D4ED8.toInt() })
        canvas.drawPath(shield, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEAB308.toInt(); style = Paint.Style.STROKE; strokeWidth = 9f * unit })
    }

    private fun drawAncientScroll(canvas: Canvas, r: Float, unit: Float) {
        val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE68A.toInt() }
        val roll = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB45309.toInt() }
        canvas.drawRoundRect(RectF(-r * 0.48f, -r * 0.48f, r * 0.48f, r * 0.48f), 8f * unit, 8f * unit, paper)
        canvas.drawRoundRect(RectF(-r * 0.60f, -r * 0.58f, r * 0.60f, -r * 0.40f), 14f * unit, 14f * unit, roll)
        canvas.drawRoundRect(RectF(-r * 0.60f, r * 0.40f, r * 0.60f, r * 0.58f), 14f * unit, 14f * unit, roll)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF78350F.toInt(); strokeWidth = 5f * unit }
        for (i in -2..2) canvas.drawLine(-r * 0.30f, i * r * 0.14f, r * 0.30f, i * r * 0.14f, ink)
    }

    private fun drawVikingShip(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        canvas.save()
        canvas.rotate(sin(progress * 8.0).toFloat() * 5f)
        val hull = Path().apply {
            moveTo(-r * 0.68f, r * 0.10f)
            quadTo(0f, r * 0.64f, r * 0.68f, r * 0.10f)
            lineTo(r * 0.46f, r * 0.32f)
            lineTo(-r * 0.46f, r * 0.32f)
            close()
        }
        canvas.drawPath(hull, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF78350F.toInt() })
        canvas.drawLine(0f, r * 0.20f, 0f, -r * 0.58f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF451A03.toInt(); strokeWidth = 8f * unit })
        val sail = RectF(-r * 0.38f, -r * 0.50f, r * 0.38f, r * 0.04f)
        canvas.drawRect(sail, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
        canvas.drawRect(RectF(-r * 0.12f, -r * 0.50f, r * 0.12f, r * 0.04f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.restore()
    }

    private fun drawRoyalCrown(canvas: Canvas, r: Float, unit: Float) {
        val crown = Path().apply {
            moveTo(-r * 0.60f, r * 0.36f)
            lineTo(-r * 0.68f, -r * 0.24f)
            lineTo(-r * 0.24f, r * 0.04f)
            lineTo(0f, -r * 0.46f)
            lineTo(r * 0.24f, r * 0.04f)
            lineTo(r * 0.68f, -r * 0.24f)
            lineTo(r * 0.60f, r * 0.36f)
            close()
        }
        canvas.drawPath(crown, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        canvas.drawPath(crown, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF92400E.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit })
        canvas.drawCircle(0f, r * 0.16f, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
    }

    private fun drawMythMask(canvas: Canvas, r: Float, unit: Float) {
        canvas.drawOval(RectF(-r * 0.48f, -r * 0.56f, r * 0.48f, r * 0.56f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() }
        canvas.drawOval(RectF(-r * 0.32f, -r * 0.18f, -r * 0.08f, -r * 0.02f), eye)
        canvas.drawOval(RectF(r * 0.08f, -r * 0.18f, r * 0.32f, -r * 0.02f), eye)
        val fang = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRect(-r * 0.22f, r * 0.18f, r * 0.22f, r * 0.32f, fang)
    }

    private fun drawLotusChakra(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val petal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF59E0B.toInt() }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF78350F.toInt(); style = Paint.Style.STROKE; strokeWidth = 3.5f * unit }
        for (i in 0 until 8) {
            canvas.save()
            canvas.rotate(i * 45f + progress * 20f)
            val p = RectF(-r * 0.16f, -r * 0.66f, r * 0.16f, -r * 0.08f)
            canvas.drawOval(p, petal)
            canvas.drawOval(p, stroke)
            canvas.restore()
        }
        canvas.drawCircle(0f, 0f, r * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFEF08A.toInt() })
    }

    // ==================== SUPERHEROES & COMICS ====================

    private fun drawComicPowBurst(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val spikes = 12
        val star = Path()
        for (i in 0 until spikes * 2) {
            val rad = i * PI / spikes
            val dist = if (i % 2 == 0) r * 0.78f else r * 0.44f
            val x = cos(rad).toFloat() * dist
            val y = sin(rad).toFloat() * dist
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() })
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 6f * unit })
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFACC15.toInt()
            textAlign = Paint.Align.CENTER
            textSize = r * 0.46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        }
        canvas.drawText("POW!", 0f, r * 0.16f, txt)
    }

    private fun drawHeroEmblem(canvas: Canvas, r: Float, unit: Float) {
        val diamond = Path().apply {
            moveTo(-r * 0.48f, -r * 0.46f)
            lineTo(r * 0.48f, -r * 0.46f)
            lineTo(r * 0.66f, -r * 0.08f)
            lineTo(0f, r * 0.62f)
            lineTo(-r * 0.66f, -r * 0.08f)
            close()
        }
        canvas.drawPath(diamond, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
        canvas.drawPath(diamond, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 7f * unit })
        // Golden lightning/star crest inside
        drawLightningBolt(canvas, r * 0.56f, 0f, unit)
    }

    private fun drawHeroShield(canvas: Canvas, r: Float, unit: Float) {
        canvas.drawCircle(0f, 0f, r * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt() })
        canvas.drawCircle(0f, 0f, r * 0.54f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(0f, 0f, r * 0.36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D4ED8.toInt() })
        val star = Path()
        for (i in 0 until 10) {
            val ang = (i * 36.0 - 90.0) * PI / 180.0
            val d = if (i % 2 == 0) r * 0.28f else r * 0.11f
            val x = cos(ang).toFloat() * d
            val y = sin(ang).toFloat() * d
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        canvas.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawComicMask(canvas: Canvas, r: Float, unit: Float) {
        val mask = Path().apply {
            moveTo(-r * 0.66f, -r * 0.22f)
            quadTo(0f, -r * 0.36f, r * 0.66f, -r * 0.22f)
            lineTo(r * 0.56f, r * 0.22f)
            quadTo(r * 0.18f, r * 0.26f, 0f, r * 0.08f)
            quadTo(-r * 0.18f, r * 0.26f, -r * 0.56f, r * 0.22f)
            close()
        }
        canvas.drawPath(mask, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111827.toInt() })
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawOval(RectF(-r * 0.44f, -r * 0.10f, -r * 0.14f, r * 0.08f), eye)
        canvas.drawOval(RectF(r * 0.14f, -r * 0.10f, r * 0.44f, r * 0.08f), eye)
    }

    private fun drawEnergyAura(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val pulse = 0.88f + 0.14f * sin(progress * 18.0).toFloat()
        canvas.drawCircle(0f, 0f, r * 0.68f * pulse, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt(); alpha = 150 })
        canvas.drawCircle(0f, 0f, r * 0.44f * pulse, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFEF08A.toInt() })
        drawLightningBolt(canvas, r * 0.62f, progress, unit)
    }

    private fun drawCitySkyline(canvas: Canvas, r: Float, unit: Float) {
        val bldg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt() }
        val win = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() }
        canvas.drawRect(-r * 0.64f, -r * 0.12f, -r * 0.30f, r * 0.58f, bldg)
        canvas.drawRect(-r * 0.26f, -r * 0.54f, r * 0.18f, r * 0.58f, bldg)
        canvas.drawRect(r * 0.22f, -r * 0.26f, r * 0.62f, r * 0.58f, bldg)
        for (row in 0..4) {
            canvas.drawRect(-r * 0.16f, -r * 0.42f + row * r * 0.18f, -r * 0.04f, -r * 0.32f + row * r * 0.18f, win)
            canvas.drawRect(r * 0.02f, -r * 0.42f + row * r * 0.18f, r * 0.12f, -r * 0.32f + row * r * 0.18f, win)
        }
    }

    private fun drawCrystal(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val gem = Path().apply {
            moveTo(0f, -r * 0.68f)
            lineTo(r * 0.38f, -r * 0.12f)
            lineTo(r * 0.24f, r * 0.62f)
            lineTo(-r * 0.24f, r * 0.62f)
            lineTo(-r * 0.38f, -r * 0.12f)
            close()
        }
        canvas.drawPath(gem, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22C55E.toInt() })
        canvas.drawPath(gem, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFBBF7D0.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit })
    }

    private fun drawComicSpeech(canvas: Canvas, r: Float, unit: Float) {
        canvas.drawOval(RectF(-r * 0.66f, -r * 0.48f, r * 0.66f, r * 0.32f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawOval(RectF(-r * 0.66f, -r * 0.48f, r * 0.66f, r * 0.32f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 6f * unit })
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textAlign = Paint.Align.CENTER; textSize = r * 0.36f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        canvas.drawText("WHAT?!", 0f, r * 0.04f, txt)
    }

    // ==================== MONEY, SOCIETY & MYSTERIES ====================

    private fun drawGoldCoins(canvas: Canvas, r: Float, unit: Float) {
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() }
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFA16207.toInt(); style = Paint.Style.STROKE; strokeWidth = 6f * unit }
        canvas.drawCircle(-r * 0.20f, r * 0.14f, r * 0.44f, gold); canvas.drawCircle(-r * 0.20f, r * 0.14f, r * 0.44f, rim)
        canvas.drawCircle(r * 0.18f, -r * 0.08f, r * 0.46f, gold); canvas.drawCircle(r * 0.18f, -r * 0.08f, r * 0.46f, rim)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF78350F.toInt(); textAlign = Paint.Align.CENTER; textSize = r * 0.48f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        canvas.drawText("$", r * 0.18f, r * 0.08f, txt)
    }

    private fun drawMagnifyingGlass(canvas: Canvas, r: Float, unit: Float) {
        val handle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF78350F.toInt(); strokeWidth = 18f * unit; strokeCap = Paint.Cap.ROUND }
        canvas.drawLine(r * 0.16f, r * 0.16f, r * 0.58f, r * 0.58f, handle)
        canvas.drawCircle(-r * 0.12f, -r * 0.12f, r * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFBAE6FD.toInt() })
        canvas.drawCircle(-r * 0.12f, -r * 0.12f, r * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt(); style = Paint.Style.STROKE; strokeWidth = 11f * unit })
    }

    private fun drawSecretFile(canvas: Canvas, r: Float, unit: Float) {
        canvas.drawRoundRect(RectF(-r * 0.54f, -r * 0.42f, r * 0.54f, r * 0.48f), 10f * unit, 10f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9B982.toInt() })
        canvas.drawRoundRect(RectF(-r * 0.54f, -r * 0.56f, -r * 0.08f, -r * 0.36f), 8f * unit, 8f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC49E62.toInt() })
        canvas.save()
        canvas.rotate(-14f)
        val stamp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt(); style = Paint.Style.STROKE; strokeWidth = 6f * unit }
        canvas.drawRect(-r * 0.44f, -r * 0.14f, r * 0.44f, r * 0.18f, stamp)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDC2626.toInt(); textAlign = Paint.Align.CENTER; textSize = r * 0.22f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
        canvas.drawText("TOP SECRET", 0f, r * 0.08f, txt)
        canvas.restore()
    }

    private fun drawChessKing(canvas: Canvas, r: Float, unit: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8FAFC.toInt() }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * unit }
        canvas.drawRect(-r * 0.42f, r * 0.36f, r * 0.42f, r * 0.56f, p)
        val body = Path().apply { moveTo(-r * 0.30f, r * 0.36f); lineTo(-r * 0.16f, -r * 0.22f); lineTo(r * 0.16f, -r * 0.22f); lineTo(r * 0.30f, r * 0.36f); close() }
        canvas.drawPath(body, p); canvas.drawPath(body, stroke)
        canvas.drawLine(0f, -r * 0.62f, 0f, -r * 0.22f, stroke)
        canvas.drawLine(-r * 0.16f, -r * 0.44f, r * 0.16f, -r * 0.44f, stroke)
    }

    private fun drawSkull(canvas: Canvas, r: Float, unit: Float) {
        val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F4.toInt() }
        canvas.drawCircle(0f, -r * 0.10f, r * 0.46f, bone)
        canvas.drawRoundRect(RectF(-r * 0.26f, r * 0.18f, r * 0.26f, r * 0.52f), 10f * unit, 10f * unit, bone)
        val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1C1917.toInt() }
        canvas.drawCircle(-r * 0.18f, -r * 0.08f, r * 0.13f, hole)
        canvas.drawCircle(r * 0.18f, -r * 0.08f, r * 0.13f, hole)
    }

    private fun drawScales(canvas: Canvas, r: Float, progress: Float, unit: Float) {
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEAB308.toInt(); strokeWidth = 8f * unit; strokeCap = Paint.Cap.ROUND }
        canvas.drawLine(0f, -r * 0.50f, 0f, r * 0.52f, gold)
        canvas.drawLine(-r * 0.34f, r * 0.52f, r * 0.34f, r * 0.52f, gold)
        val tilt = sin(progress * 6.0).toFloat() * 12f
        canvas.save()
        canvas.translate(0f, -r * 0.32f)
        canvas.rotate(tilt)
        canvas.drawLine(-r * 0.54f, 0f, r * 0.54f, 0f, gold)
        canvas.drawArc(RectF(-r * 0.72f, r * 0.22f, -r * 0.36f, r * 0.46f), 0f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        canvas.drawArc(RectF(r * 0.36f, r * 0.22f, r * 0.72f, r * 0.46f), 0f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        canvas.restore()
    }

    private fun drawVintageCamera(canvas: Canvas, r: Float, unit: Float) {
        canvas.drawRoundRect(RectF(-r * 0.58f, -r * 0.34f, r * 0.58f, r * 0.44f), 16f * unit, 16f * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt() })
        canvas.drawCircle(0f, r * 0.05f, r * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF94A3B8.toInt() })
        canvas.drawCircle(0f, r * 0.05f, r * 0.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() })
        canvas.drawCircle(r * 0.38f, -r * 0.16f, r * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt() })
    }
}
