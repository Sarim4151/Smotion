package com.sarim.smotion.ai

import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneParticlePreset
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.SceneVfxPreset
import com.sarim.smotion.model.VoxGraphicOverlay

/**
 * v15.4.0 Clean Paper-Collage + Comic + Documentary Auto-VFX & Particle Director:
 * Defaults standard paper-collage documentary, science, history, and explainer scenes to
 * clean NONE particles & NONE VFX so tactile paper graphics stay crisp and uncluttered.
 * Automatically adds particles STRICTLY ONLY where the scene explicitly depicts a real
 * atmospheric or genre phenomenon (space starfield, rain/storm, fire/volcano, snow,
 * underworld ash, comic action/multiverse energy, cyber data rain, currency boom, or divine rays).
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
        // Only what the narration literally says (surroundings are auto-written and would over-trigger particles).
        val text = "${scene.headline} ${scene.line}".lowercase()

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
            // 1. Explicit Cosmic Comic / Multiverse Energy
            scene.graphicOverlay == VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP ||
                hasAny("multiverse", "kirby krackle", "energy blast", "galactus", "darkseid", "infinity gauntlet") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.KIRBY_KRACKLE_ENERGY,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Cosmic comic beat -> Kirby Krackle Energy"
                )

            // 2. Explicit Comic Action / Manga Speedlines
            scene.graphicOverlay == VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA ||
                (scene.guidedComicPanelPan && hasAny("punch", "slam", "smash", "exploded", "clash", "shattered", "ambush", "final battle")) ||
                hasAny("manga", "pow!", "bam!", "comic punch") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.COMIC_SPEEDLINES,
                    vfx = SceneVfxPreset.COMIC_HALFTONE_DOTS,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Comic action beat -> Speedlines + Halftone + Impact Shake"
                )

            // 3. Explicit Rain / Storm / Lightning
            hasAny("thunderstorm", "lightning", "hurricane", "downpour", "heavy rain", "monsoon", "tsunami", "pouring rain") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.STORM_RAIN_LIGHTNING,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Storm weather beat -> Rain + Lightning"
                )

            // 4. Explicit Fire / Volcano / Lava / Explosion
            hasAny("volcano", "lava", "wildfire", "inferno", "nuclear blast", "flames", "burned down") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.FIRE_EMBERS,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = true,
                    parallax3D = true,
                    reason = "Fire / Volcano beat -> Rising Embers"
                )

            // 5. Explicit Deep Space / Cosmos / Black Hole / Galaxy
            hasAny("outer space", "deep space", "black hole", "galaxy", "supernova", "cosmos", "starfield", "nebula", "milky way") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.SPACE_STARFIELD,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Deep space beat -> Starfield"
                )

            // 6. Explicit Underworld / Tartarus / Abyss
            hasAny("tartarus", "underworld", "helheim", "hades", "abyss of") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.TARTARUS_ASH_FOG,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = scene.sfxCue == SceneSfxCue.DRAMATIC_BOOM,
                    parallax3D = true,
                    reason = "Dark underworld beat -> Tartarus Ash"
                )

            // 7. Explicit Divine / Sacred / Olympus God Rays
            hasAny("mount olympus", "olympus", "heavenly", "divine light", "sacred temple", "immortal god") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.DIVINE_GOD_RAYS,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Mythic divine beat -> Golden God-Rays"
                )

            // 8. Explicit Cyber / Hacking / Matrix / AI Terminal
            scene.graphicOverlay == VoxGraphicOverlay.TYPING_CODE_TERMINAL ||
                hasAny("cyberattack", "hacked into", "matrix", "dark web", "malware", "zero-day") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.DIGITAL_DATA_RAIN,
                    vfx = SceneVfxPreset.CRT_VHS_GLITCH,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Cyber / Code beat -> Digital Data Rain"
                )

            // 9. Explicit Wealth / Cash / Billion-Dollar Surge
            hasAny("printed money", "cash flow", "billion-dollar", "trillion dollars", "wall street boom", "hyperinflation") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.FLOATING_CURRENCY,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Finance surge beat -> Floating Currency"
                )

            // 10. Explicit Snow / Blizzard / Arctic
            hasAny("blizzard", "snowfall", "snowstorm", "glacier", "antarctica", "arctic storm") ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.SNOW_MIST,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = false,
                    parallax3D = true,
                    reason = "Snow / Arctic beat -> Drifting Snow"
                )

            // 11. Default: Clean Paper-Collage / Comic Motion Graphics (zero clutter particles!)
            else ->
                ResolvedSceneVfx(
                    particle = SceneParticlePreset.NONE,
                    vfx = SceneVfxPreset.NONE,
                    impactShake = sceneIndex == 0 && scene.sfxCue == SceneSfxCue.DRAMATIC_BOOM,
                    parallax3D = true,
                    reason = "Clean Motion-Graphics beat -> Crisp graphics (no clutter particles)"
                )
        }
    }

    /**
     * Scans the entire timeline before export for YouTube retention traps:
     * - Weak or overly long first hook (> 5.5s)
     * - Scenes longer than 6.5s without a graphic overlay or visual shift
     * - Missing media slots
     * - Uncited statistical/scientific claims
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
            findings += "$emptySlotScenes scene(s) still have no imported photo/GIF/clip (procedural paper props will fill them)."
            penalty += (emptySlotScenes * 4).coerceAtMost(20)
        }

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
            findings += "Pacing looks sharp! Every beat has tight duration, visual shifts, and crisp motion."
        }

        val score = (100 - penalty).coerceIn(35, 100)
        return RetentionAuditReport(score = score, findings = findings)
    }

    /**
     * v10.16+ Pre-export shot self-audit:
     * Ensures no scene has an empty visual frame or overlapping/sub-900ms cut timing.
     */
    fun auditAndFixShotsBeforeRender(scenes: List<SceneBeat>): Pair<List<SceneBeat>, List<String>> {
        if (scenes.isEmpty()) return scenes to emptyList()
        val fixes = mutableListOf<String>()
        val fixed = mutableListOf<SceneBeat>()
        scenes.forEachIndexed { idx, sc ->
            var updated = sc
            val hasMedia = sc.assets.any { it.importedUri != null && !it.skipped }
            val hasPaperCenterpiece = sc.style.paperDioramaPreset != "NONE" ||
                sc.style.newspaperClippingPull ||
                sc.style.polaroidPinboardString ||
                sc.style.paperUiCursorCard ||
                sc.style.waxSealStamp ||
                sc.style.redactedTapeReveal
            val hasGraphic = sc.graphicOverlay != VoxGraphicOverlay.NONE ||
                sc.boardSurface != com.sarim.smotion.model.BoardSurface.NONE ||
                sc.scienceDiagram != com.sarim.smotion.model.ScienceDiagramType.NONE ||
                hasPaperCenterpiece
            if (!hasMedia && !hasGraphic) {
                val (inferredKey, inferredCallout) = VoxDirectorPlaybook.inferGraphicOverlay(sc.line, idx)
                val fallbackOverlay = VoxGraphicOverlay.fromKey(inferredKey)
                    .let { if (it == VoxGraphicOverlay.NONE) VoxGraphicOverlay.KINETIC_HIGHLIGHT else it }
                updated = updated.copy(
                    graphicOverlay = fallbackOverlay,
                    graphicCalloutText = updated.graphicCalloutText.ifBlank { inferredCallout.ifBlank { updated.headline.ifBlank { updated.line.take(48) } } }
                )
                fixes += "Scene ${idx + 1}: added ${fallbackOverlay.key} to prevent empty frame"
            }
            if (idx > 0) {
                val prevEnd = fixed[idx - 1].endMs
                if (updated.startMs < prevEnd) {
                    updated = updated.copy(startMs = prevEnd, endMs = maxOf(prevEnd + 900L, updated.endMs))
                    fixes += "Scene ${idx + 1}: clamped startMs to prevent overlap"
                }
            }
            if (updated.endMs - updated.startMs < 900L) {
                updated = updated.copy(endMs = updated.startMs + 900L)
                fixes += "Scene ${idx + 1}: extended duration to 900ms minimum"
            }
            fixed += updated
        }
        return fixed to fixes
    }
}
