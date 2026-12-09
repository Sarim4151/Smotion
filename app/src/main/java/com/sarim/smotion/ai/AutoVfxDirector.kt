package com.sarim.smotion.ai

import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.VoxGraphicOverlay

/**
 * v9.2 AI Auto-VFX & Particle Director Brain:
 * Automatically analyzes each scene's script line, headline, surroundings, SFX cue,
 * and graphic overlay to pick the ideal Particle System, Visual FX / Transition,
 * 3D Parallax Depth Drift, and Impact Camera Shake without manual setup.
 * Also powers the "What, If and Why?" Retention Pacing Audit before export.
 */
object AutoVfxDirector {

    data class ResolvedSceneVfx(
        val particle: SceneParticlePreset,
        val vfx: SceneVfxPreset,
        val impactShake: Boolean,
        val parallax3D: Boolean,
        val reason: String
    )

    data class RetentionAuditReport(
        val score: Int,
        val findings: List<String>
    )

    fun resolveForScene(
        scene: SceneBeat,
        sceneIndex: Int,
        autoEnabled: Boolean = true
    ): ResolvedSceneVfx {
        val text = "${scene.headline} ${scene.line} ${scene.surroundings}".lowercase()

        val autoDecision = detectFromScript(text, scene, sceneIndex)
        val finalParticle = when {
            scene.particlePreset != SceneParticlePreset.AUTO -> scene.particlePreset
            autoEnabled -> autoDecision.particle
            else -> SceneParticlePreset.NONE
        }
        val finalVfx = when {
            scene.vfxPreset != SceneVfxPreset.AUTO -> scene.vfxPreset
            autoEnabled -> autoDecision.vfx
            else -> SceneVfxPreset.NONE
        }
        val finalShake = scene.enableImpactShake ||
            (autoEnabled && autoDecision.impactShake) ||
            finalVfx == SceneVfxPreset.IMPACT_CAMERA_SHAKE

        return ResolvedSceneVfx(
            particle = finalParticle,
            vfx = finalVfx,
            impactShake = finalShake,
            parallax3D = scene.enableParallax3D,
            reason = autoDecision.reason
        )
    }

    private fun detectFromScript(text: String, scene: SceneBeat, sceneIndex: Int): ResolvedSceneVfx {
        fun hasAny(vararg words: String): Boolean = words.any { text.contains(it) }

        return when {
            // 1A. Cosmic Superheroes / Multiverse / Kirby Krackle Energy
            scene.graphicOverlay == VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP ||
                hasAny("multiverse", "cosmic", "infinity", "galactus", "darkseid", "thanos", "variant", "incursion", "nexus", "energy blast") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.KIRBY_KRACKLE_ENERGY,
                    vfx = SceneVfxPreset.COMIC_INK_SLASH_WIPE,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Cosmic / Multiverse beat -> Kirby Krackle + Ink Slash + Impact Shake"
                )

            // 1B. Manga / Anime Plot Twist / Betrayal
            hasAny("manga", "anime", "betrayal", "plot twist", "shocking", "nani", "shonen") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.COMIC_SPEEDLINES,
                    vfx = SceneVfxPreset.MANGA_SCREENTONE_FX,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Manga / Twist beat -> Speedlines + Manga Screentone Freeze"
                )

            // 1C. Superheroes / Comics / Battles
            scene.graphicOverlay == VoxGraphicOverlay.COMIC_PANEL_PAN ||
                scene.graphicOverlay == VoxGraphicOverlay.VS_SPLIT_SCREEN ||
                scene.graphicOverlay == VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA ||
                hasAny("superhero", "comic", "batman", "spider", "superman", "marvel", "dc ", "hero", "villain", "punch", "clash", "vs ", "versus", "pow") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.COMIC_SPEEDLINES,
                    vfx = SceneVfxPreset.COMIC_HALFTONE_DOTS,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Comic / Battle beat -> Speedlines + Halftone + Impact Shake"
                )

            // 2. Storm / Fire / War / Disaster / Volcano
            hasAny("storm", "lightning", "thunder", "hurricane", "flood", "rain", "tsunami") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.STORM_RAIN_LIGHTNING,
                    vfx = SceneVfxPreset.IMPACT_CAMERA_SHAKE,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Storm / Disaster beat -> Rain + Lightning + Camera Shake"
                )

            hasAny("fire", "burn", "volcano", "lava", "hell", "tartarus", "war", "battle", "explosion", "nuclear", "bomb", "destroy", "apocalypse") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.FIRE_EMBERS,
                    vfx = SceneVfxPreset.FILM_BURN_LEAK,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Fire / War beat -> Rising Embers + Film Burn + Impact Shake"
                )

            // 3. Space / Physics / Planets / Cosmos
            hasAny("space", "planet", "earth", "black hole", "galaxy", "star", "universe", "nasa", "orbit", "mars", "moon", "gravity", "quantum", "cosmos") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.SPACE_STARFIELD,
                    vfx = SceneVfxPreset.SPOTLIGHT_DIMMER,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Space / Science beat -> Starfield + Spotlight + 3D Parallax"
                )

            // 4A. Dark Mythology / Underworld / Tartarus / Ragnarök / Curses
            hasAny("tartarus", "hades", "underworld", "helheim", "ragnarok", "ragnarök", "abyss", "curse", "titan", "demon", "asura", "medusa", "krampus", "yomi", "duat", "anubis") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.TARTARUS_ASH_FOG,
                    vfx = SceneVfxPreset.BLOOD_MOON_ECLIPSE,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Dark Myth / Underworld beat -> Tartarus Ash & Fog + Blood-Moon Eclipse"
                )

            // 4B. Divine Mythology / Olympus / Pantheon / Sacred Gods
            hasAny("myth", "god", "zeus", "poseidon", "odin", "thor", "shiva", "vishnu", "krishna", "egypt", "pharaoh", "greek", "olympus", "valhalla", "asgard", "temple", "legend", "ancient", "prophecy", "amaterasu", "gilgamesh") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.DIVINE_GOD_RAYS,
                    vfx = SceneVfxPreset.SACRED_RUNE_HALO,
                    impactShake = scene.sfxCue == SceneSfxCue.DRAMATIC_BOOM || scene.sfxCue == SceneSfxCue.THUNDERBOLT_CRACK,
                    parallax3D = true,
                    reason = "Divine Myth / Pantheon beat -> Divine God-Rays + Sacred Rune Halo"
                )

            // 5. Cold / Winter / Arctic / Norse
            hasAny("ice", "snow", "winter", "arctic", "frozen", "glacier", "viking", "norse", "cold") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.SNOW_MIST,
                    vfx = SceneVfxPreset.FILM_BURN_LEAK,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Arctic / Norse beat -> Drifting Snow + Film Burn"
                )

            // 6. Tech / AI / Cyber / Military / Radar / Ocean Depths
            hasAny("ai ", "algorithm", "hack", "cyber", "computer", "code", "digital", "matrix", "internet", "robot", "simulation") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.DIGITAL_DATA_RAIN,
                    vfx = SceneVfxPreset.CRT_VHS_GLITCH,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Tech / AI beat -> Digital Data Rain + CRT Glitch"
                )

            hasAny("radar", "submarine", "military", "missile", "ocean", "deep sea", "geopolitic", "border", "satellite", "flight", "map") ||
                scene.graphicOverlay == VoxGraphicOverlay.GEO_FLIGHT_PATH ||
                scene.graphicOverlay == VoxGraphicOverlay.WORLD_MAP_ROUTE ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.ARCHIVE_DUST,
                    vfx = SceneVfxPreset.RADAR_SONAR_SWEEP,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Geo / Tactical beat -> Archive Dust + Radar Sweep"
                )

            // 7. Conspiracy / Mystery / Secret / Crime / Classified
            scene.graphicOverlay == VoxGraphicOverlay.RED_STRING_BOARD ||
                scene.graphicOverlay == VoxGraphicOverlay.REDACTION_CENSOR ||
                hasAny("secret", "conspiracy", "cia", "fbi", "mystery", "classified", "hidden", "crime", "vanished", "disappeared", "cover-up", "shadow") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.FLYING_PAPER_DOCS,
                    vfx = SceneVfxPreset.CRT_VHS_GLITCH,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Mystery / Classified beat -> Flying Paper Docs + CRT Glitch"
                )

            // 8. Money / Economy / Empire / Stocks / Wealth
            hasAny("money", "billion", "million", "dollar", "bank", "economy", "stock", "market", "wealth", "empire", "company", "profit", "gold", "tax") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.FLOATING_CURRENCY,
                    vfx = SceneVfxPreset.BEFORE_AFTER_WIPE,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Money / Empire beat -> Currency Sparks + Before/After Wipe"
                )

            // 9. Before / After / Evolution / Comparison
            hasAny("before", "after", "versus", "changed", "used to", "today", "evolution", "compare") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.ARCHIVE_DUST,
                    vfx = SceneVfxPreset.BEFORE_AFTER_WIPE,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Comparison beat -> Archive Dust + Before/After Wipe"
                )

            // 10. Default Documentary / History / Hook Opener
            else ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.ARCHIVE_DUST,
                    vfx = if (sceneIndex == 0 || sceneIndex % 3 == 0) SceneVfxPreset.FILM_BURN_LEAK else SceneVfxPreset.INK_BLEED_REVEAL,
                    impactShake = sceneIndex == 0 && scene.sfxCue == SceneSfxCue.DRAMATIC_BOOM,
                    parallax3D = true,
                    reason = "Editorial Documentary beat -> Archive Dust + Film Burn / Ink Reveal"
                )
        }
    }

    /**
     * Scans the entire timeline before export for YouTube retention traps:
     * - Weak or overly long first hook (> 5s)
     * - Scenes longer than 6.5s without a graphic overlay or visual shift
     * - Missing media slots
     */
    fun auditRetentionPacing(scenes: List<SceneBeat>): RetentionAuditReport {
        if (scenes.isEmpty()) {
            return RetentionAuditReport(0, listOf("Add a script and build scenes first."))
        }
        val findings = mutableListOf<String>()
        var penalty = 0

        val first = scenes.first()
        val firstDurSec = (first.endMs - first.startMs) / 1000.0
        if (firstDurSec > 5.5) {
            findings += "Hook (Scene 1) is ${String.format("%.1f", firstDurSec)}s long — split it under 4.5s for a punchier 3-second hook."
            penalty += 15
        }
        if (first.assets.none { it.importedUri != null }) {
            findings += "Hook (Scene 1) has no imported visual yet — add a bold cutout or clip to stop viewers scrolling."
            penalty += 15
        }

        var longStaticCount = 0
        var emptySlotScenes = 0
        scenes.forEach { s ->
            val durSec = (s.endMs - s.startMs) / 1000.0
            if (durSec > 6.5 && s.graphicOverlay == VoxGraphicOverlay.NONE) {
                longStaticCount++
                if (longStaticCount <= 3) {
                    findings += "Scene ${s.id} is ${String.format("%.1f", durSec)}s with no graphic overlay — tap Split Scene or add an overlay."
                }
                penalty += 8
            }
            if (s.assets.none { it.importedUri != null }) {
                emptySlotScenes++
            }
        }

        if (emptySlotScenes > 0) {
            findings += "$emptySlotScenes scene(s) still have no imported photo/GIF/clip (procedural props & particles will fill them)."
            penalty += (emptySlotScenes * 4).coerceAtMost(20)
        }

        // v9.3 Fact-Check & Citation Completeness Audit
        val claimRegex = Regex("""(\b\d+(?:\.\d+)?\s*%|\bmillion\b|\bbillion\b|\bstudy\b|\bresearch\b|\bproven\b|\bdiscovered\b|\bscientists\b|\bpercent\b|\bdata shows\b)""", RegexOption.IGNORE_CASE)
        val uncitedScenes = scenes.filter { s ->
            s.sourceCitation.isBlank() && claimRegex.containsMatchIn("${s.headline} ${s.line}")
        }
        if (uncitedScenes.isNotEmpty()) {
            val ids = uncitedScenes.take(4).joinToString(", ") { "Scene ${it.id}" }
            findings += "Fact-Check Alert: $ids make statistical/scientific claims without a Source Citation — attach a paper via Research Paper Finder!"
            penalty += (uncitedScenes.size * 5).coerceAtMost(15)
        }

        if (findings.isEmpty()) {
            findings += "Pacing looks sharp! Every beat has tight duration, visual shifts, and Auto-VFX motion."
        }

        val score = (100 - penalty).coerceIn(35, 100)
        return RetentionAuditReport(score = score, findings = findings)
    }
}
