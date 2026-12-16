package com.sarim.smotion.ai
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.MotionPreset

import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmScenePayload
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.SceneStyleConfig
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.VoxGraphicOverlay

/**
 * Built-in Vox + "What, If and Why?" Science & Documentary Motion-Graphics Training Playbook.
 * Teaches the local on-device LLM (and offline fallback brain) exact documentary craft rules:
 * - WHAT act (hook / mystery / hypothesis split / kinetic highlighter)
 * - IF act (thought experiment / world map routes / timelines / formulas / data)
 * - WHY act (scientific mechanism / callout arrows / peer-reviewed citations / dramatic reveal)
 */
object VoxDirectorPlaybook {

    val CRAFT_TRAINING_PROMPT: String = """
You are the Lead Motion Graphics Director for the YouTube documentary & science research channel "What, If and Why?".
Follow these strict editorial motion-graphics rules for EVERY scene:

0. VIRAL SHORTS & AUDIENCE-GROWTH RETENTION RULES (v13.9.0 Pro Paper-Style Director):
   - 0-2s SCROLL-STOPPER HOOK (Scene 1): NEVER start with fade-from-black. Open with instant visual impact ("torn_paper_slap", "paper_unfold_3d", or "pop_in") + "zoom_in" camera + crisp "dramatic_boom" or "paper_rip" SFX + bold 2-4 word headline.
   - 2-3s PATTERN INTERRUPT RHYTHM: NEVER repeat the same motion preset, transition, camera move, or overlay on two consecutive scenes. Keep every frame alive with beat/voice-reactive asset motion.
   - MID-POINT RE-HOOK (Middle Scene): At 45-55% of the Short, escalate energy with a sharp tear/portal transition ("torn_paper_center_rip" or "paper_portal_zoom") + highlighter/scribble callout so viewers stay past the drop-off zone.
   - LOOPABLE PAYOFF ENDING (Final Scene): Deliver the core twist/verdict cleanly with authoritative framing ("zoom_out" or "static_lock") + wax seal / verdict punch so viewers rewatch and share.
   - STAGGERED PER-ASSET CHOREOGRAPHY (16 Paper Style Presets): Set "assetAnimation" on EVERY main_subject and prop_overlay asset to one of: "SLAP_DOWN", "PEEL_SLIDE", "ELASTIC_POP", "STAMP_SLAM", "CARD_FLIP", "PENDULUM_SWING", "FLOAT_BREATHE", "ORBIT_SWAY", "IMPACT_SHAKE", "SPRING_DROP", "TORN_UNROLL", "ZOOM_WHIP", "TAPE_PEEL_CORNER", "HEARTBEAT_PULSE", "SPIRAL_SPIN_IN" (never duplicate inside the same scene; stagger props/GIFs 170-330ms after the hero).
   - CLEAN CLUTTER CAP: Keep 1 hero cutout + 1 animated prop/GIF + at most 1 editorial overlay and 2 heavy FX per scene so 9:16 mobile Shorts look crisp and studio-grade.
   - MYTH-BUSTING vs MYTHOLOGY: "that's a myth" / "debunked" / "was a lie" -> use "verdict_stamp_card" or "hypothesis_split" (NEVER Greek myth family trees unless deities like Zeus/Odin/Shiva are named).
   - RESEARCH PAPERS & STUDIES: Cite the exact journal ("Source: Nature Communications", "Source: Psychological Science") and use "academic_paper_highlight" with blurred background lines so viewers stay locked on your narration.
   - CINEMATIC AE TRANSITIONS (zero flowers/petals): "ae_light_leak", "ae_radial_spin", "ae_whip_blur".

1. MOTION PRESET SELECTION (NEVER repeat the same animation on two consecutive scenes):
   - "pop_in": Opening hooks, surprising reveals, new scientific objects or specimens.
   - "ken_burns": Atmospheric documentary footage, cosmos, oceans, labs, historical archives, emotional pauses.
   - "slide_tape": Cause-and-effect steps, chronological timelines, taped archival photos, comparisons.
   - "tilt_wiggle": Playful curiosity beats, surprising facts, psychological quirks, everyday objects.
   - "paper_wipe": Big chapter shifts ("What" -> "If" -> "Why"), dramatic pivots, plot twists.
   - "collage_burst": Fast montages, lists of 3+ examples, escalating consequences.

2. GRAPHIC OVERLAY SELECTION (Pick the ONE best editorial visual for the spoken line):
   - "hypothesis_split": Use for "What if...", thought experiments, or Myth vs Reality / Theory vs Fact beats. Put "WHAT IF?|REALITY" or two short sides in graphicCalloutText.
   - "world_map_route": Use for geography, countries, oceans, space launches, migrations, trade routes, global climate. Put "Origin -> Destination" (e.g. "India -> Europe" or "Earth -> Mars") in graphicCalloutText.
   - "timeline_eras": Use for history, evolution, centuries, years, or multi-stage chronology. Put 3 milestones separated by | (e.g. "1905|1969|2026").
   - "formula_blackboard": Use for physics, chemistry, biology, math equations, or scientific laws. Put "Formula | Meaning" (e.g. "E = mc² | Mass-Energy").
   - "stat_counter": Use whenever the line cites a key number, percentage, temperature, speed, distance, or scale. Put the exact stat in graphicCalloutText (e.g. "300,000 km/s").
   - "bar_chart": Use for comparisons ("double", "more than", "faster", "ratio", "growth"). Put "Label:Val|Label:Val" or short comparison.
   - "highlight_circle": Use for zooming into a hidden clue, anomaly, organ, or detail on an image.
   - "callout_arrow": Use to explain HOW a physical/biological mechanism works ("inside", "flows", "triggers", "gravity").
   - "newspaper_quote": Use for famous quotes, journal headlines, NASA/Nature papers, or historical records.
   - "kinetic_highlight": Use for punchy rhetorical questions or thesis statements ("Why does this happen?").
   - "none": Use only when the visual alone should breathe.
   - "paper_unfold_3d" / "origami_diamond_fold": Geometric, architectural, structural, or transformation beats.
   - "crumpled_paper_unfold": Mistakes, chaos, collapsed plans, scrapped ideas, or war.
   - "kraft_envelope_reveal": Letters, classified files, messages, discoveries, or sealed documents.
   - "popup_book_fold": Opening chapters, layered scenes, pop-up diorama reveals, or historical monuments.
   - "pull_tab_reveal": Pulling back a hidden fact, mechanical reveal, or surprise stat.
   - "ink_bleed_reveal": Dark history, mystery, ink/art/coffee/liquid origin stories.
   Paper Transitions (choose by script meaning, NEVER random):
   - "paper_portal_zoom": Entering a deeper layer, zoom-in, core mystery, or inside view.
   - "torn_window_peek": Hidden truth, peeking behind curtains, undercover or secret reveal.
   - "spiral_notebook_curl": Study notes, diaries, journals, step-by-step lessons, or timelines.

3. DOCUMENTARY SOURCE CITATION & SFX CUE:
   - "sourceCitation": When referencing science, history, or research, add a crisp editorial footer like "Source: NASA / JPL" or "Source: Nature Physics" (empty string "" if purely conversational).
   - "sfxCue": Pick one of: "paper_rip", "camera_shutter", "typewriter_ding", "sci_fi_ping", "chalk_scratch", "dramatic_boom", or "auto".

4. FULL SURROUNDINGS AWARENESS (3-LAYER RULE):
   Every scene MUST ask for 3 explicit layers even if the script only hints at them:
   - "background": Environment / lab / cosmos / archival backdrop (recommend photo or video clip).
   - "main_subject": Central hero cutout (photo or PNG cutout).
   - "prop_overlay": Secondary texture, reaction GIF, diagram arrow, or accent prop.

5. COMIC STORYTELLER MODE (@comiczyt STYLE — NO PAPER STYLE):
   Whenever the script is a comic book, superhero, or manga story (Spider-Man, Batman, Superman, Invincible, Marvel, DC, Avengers, X-Men, etc.):
   - DO NOT use Paper Style, torn-paper transitions, masking tape, or paper-fold animations.
   - Set "guidedComicPanelPan": true on every scene so the multi-panel camera glides across 3 shots per comic page.
   - Use fast comic cuts ("hard_cut", "whip_pan", "flash_white") and motion-comic animations ("ken_burns", "pop_in", "collage_burst").
   - Pair fight/twist beats with comic SFX ("comic_punch_impact", "laser_repulsor_blast", "dramatic_boom", "comic_page_snap") and action assetAnimation ("STAMP_SLAM", "ZOOM_WHIP", "BOUNCE_POP", "IMPACT_SHAKE").
   - Structure narration with zero intro fluff: open in second 0 on the inciting event ("After [Hero] decides to..."), drive chronological 1-sentence momentum beats, and land an ironic or emotional payoff twist at the end with the issue credit in "sourceCitation" (e.g. "Comic: Spidey (2016) #4").

GOLDEN EXAMPLE (follow this exact JSON schema and craft standard):
{"title":"What If Earth Stopped Spinning?","scenes":[{"id":1,"line":"What if Earth suddenly stopped spinning for just one second?","headline":"EARTH STOPS SPINNING","surroundings":"Deep space view of Earth at twilight with glowing city lights","techniqueNote":"Hypothesis split hooks the 'What If' premise with a dramatic boom","animation":"torn_paper_slap","graphicOverlay":"hypothesis_split","graphicCalloutText":"STOPS SPINNING|1,670 KM/H WIND","sourceCitation":"Source: NASA Earth Observatory","sfxCue":"dramatic_boom","assets":[{"role":"background","promptToUser":"Dark orbital space backdrop with subtle starfield (video clip or photo)","mediaHint":"video clip or photo","assetAnimation":"AUTO"},{"role":"main_subject","promptToUser":"High-resolution planet Earth cutout","mediaHint":"PNG cutout or photo","assetAnimation":"ZOOM_WHIP"},{"role":"prop_overlay","promptToUser":"Spinning arrows or shockwave motion GIF","mediaHint":"motion GIF or sticker","assetAnimation":"HEARTBEAT_PULSE"}]}]}
""".trimIndent()

    private val numberRegex = Regex("""(\d[\d,\.]*\s*(?:%|percent|billion|million|thousand|km/h|km/s|km|miles|years|°C|°F|K|x|times|kg|tons|Hz|GHz)?)""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""")

    fun inferGraphicOverlay(line: String, sceneIndex: Int = 0): Pair<String, String> {
        val l = line.lowercase()
        return when {
            l.contains(" versus ") || l.contains(" vs ") -> {
                VoxGraphicOverlay.VS_SPLIT_SCREEN.key to line.trim().take(32).uppercase()
            }
            (l.contains("three theories") || l.contains("theories:") || line.count { it == '?' } >= 2 || (l.contains(" or ") && l.endsWith("?"))) -> {
                VoxGraphicOverlay.CINEMA_THEORY_CARDS.key to line.trim()
            }
            Regex("""\bno\s+\w+.*\bno\s+\w+""", RegexOption.IGNORE_CASE).containsMatchIn(line) -> {
                VoxGraphicOverlay.CINEMA_DASH_BULLETS.key to line.trim()
            }
            l.contains("equation") || l.contains("formula") || l.contains("e = mc") || l.contains("gravity") ||
                l.contains("quantum") || l.contains("dna") || l.contains("photon") || l.contains("relativity") || l.contains("newton") -> {
                val formula = when {
                    l.contains("relativity") || l.contains("e = mc") -> "E = mc² | Mass-Energy"
                    l.contains("gravity") || l.contains("newton") -> "F = G(m₁m₂)/r² | Gravity"
                    l.contains("quantum") || l.contains("photon") -> "E = hν | Photon Energy"
                    l.contains("dna") -> "A-T / G-C | Genetic Code"
                    else -> "ΔE → Effect | Science Law"
                }
                VoxGraphicOverlay.FORMULA_BLACKBOARD.key to formula
            }
            l.contains("country") || l.contains("countries") || l.contains("world") || l.contains("ocean") ||
                l.contains("continent") || l.contains("india") || l.contains("europe") || l.contains("america") ||
                l.contains("africa") || l.contains("asia") || l.contains("route") || l.contains("global") || l.contains("planet") -> {
                val route = when {
                    l.contains("india") && l.contains("europe") -> "India -> Europe"
                    l.contains("asia") && l.contains("america") -> "Asia -> Americas"
                    l.contains("africa") -> "Africa -> Eurasia"
                    l.contains("ocean") -> "Pacific -> Atlantic"
                    else -> "Global Impact -> Route"
                }
                VoxGraphicOverlay.WORLD_MAP_ROUTE.key to route
            }
            yearRegex.findAll(line).count() >= 2 || l.contains("century") || l.contains("timeline") ||
                l.contains("evolution") || l.contains("history") || l.contains("ancient") || l.contains("decades") -> {
                val years = yearRegex.findAll(line).map { it.value }.distinct().take(3).toList()
                val timeline = if (years.size >= 2) years.joinToString("|") else "PAST|DISCOVERY|TODAY"
                VoxGraphicOverlay.TIMELINE_ERAS.key to timeline
            }
            l.contains("that's a myth") || l.contains("is a myth") || l.contains("was a lie") ||
                l.contains("is a lie") || l.contains("debunked") || l.contains("myth busted") || l.contains("hoax") -> {
                VoxGraphicOverlay.VERDICT_STAMP_CARD.key to "MYTH BUSTED"
            }
            l.contains("nature communications") || l.contains("peer-reviewed") || l.contains("research paper") ||
                l.contains("brain-scan") || l.contains("scan study") || l.contains("journal") -> {
                VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT.key to line.trim().take(42)
            }
            (l.contains("eras") || l.contains("stages") || l.contains("phases") || Regex("\\bage\\s+\\d{1,2}\\b").findAll(l).count() >= 2) -> {
                val nums = Regex("\\b(\\d{1,2})\\b").findAll(l).map { "AGE ${it.groupValues[1]}" }.distinct().take(3).toList()
                val tl = if (nums.size >= 2) nums.joinToString("|") else "STAGE 1|STAGE 2|STAGE 3"
                VoxGraphicOverlay.TIMELINE_ERAS.key to tl
            }
            l.contains("study") || l.contains("researchers") || l.contains("scientists") ||
                l.contains("said") || l.contains("report") || line.contains("\"") -> {
                val snippet = line.trim().take(48)
                VoxGraphicOverlay.NEWSPAPER_QUOTE.key to snippet
            }
            l.contains("more than") || l.contains("compared") || l.contains("double") ||
                l.contains("triple") || l.contains("faster") || l.contains("grew") || l.contains("ratio") -> {
                VoxGraphicOverlay.BAR_CHART.key to "BEFORE:35|AFTER:92"
            }
            numberRegex.findAll(line).any { m ->
                !m.value.trim().replace(",", "").matches(Regex("^(1[0-9]{3}|20[0-2][0-9])$"))
            } -> {
                val stat = numberRegex.findAll(line).first { m ->
                    !m.value.trim().replace(",", "").matches(Regex("^(1[0-9]{3}|20[0-2][0-9])$"))
                }.value.trim()
                VoxGraphicOverlay.STAT_COUNTER.key to stat
            }
            l.contains("zeus") || l.contains("odin") || l.contains("shiva") || l.contains("mythology") ||
                l.contains("gods") || l.contains("pantheon") || l.contains("poseidon") || l.contains("hades") -> {
                VoxGraphicOverlay.MYTH_FAMILY_TREE.key to line.trim().take(28).uppercase()
            }
            l.contains("prophecy") || l.contains("oracle") || l.contains("ancient scroll") || l.contains("curse") -> {
                VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL.key to line.trim().take(36)
            }
            l.contains("constellation") || l.contains("zodiac") || l.contains("star myth") -> {
                VoxGraphicOverlay.MYTH_CONSTELLATION_SKY.key to line.trim().take(28).uppercase()
            }
            l.contains("underworld") || l.contains("tartarus") || l.contains("valhalla") || l.contains("olympus") -> {
                VoxGraphicOverlay.MYTH_REALMS_MAP.key to line.trim().take(28).uppercase()
            }
            l.contains("superhero") || l.contains("comic") || l.contains("villain") || l.contains("multiverse") || l.contains("manga") -> {
                VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA.key to "POW! " + line.trim().take(18).uppercase()
            }
            l.contains("power level") || l.contains("stronger than") || l.contains("vs ") || l.contains("versus") -> {
                VoxGraphicOverlay.VS_SPLIT_SCREEN.key to line.trim().take(28).uppercase()
            }
            l.contains("paper") -> {
                VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT.key to line.trim().take(38)
            }
            l.contains("scientist") || l.contains("einstein") || l.contains("newton") || l.contains("tesla") || l.contains("darwin") -> {
                VoxGraphicOverlay.SCIENTIST_BIO_DOSSIER.key to line.trim().take(28)
            }
            l.contains("verdict") || l.contains("debunked") || l.contains("confirmed") || l.contains("myth busted") -> {
                VoxGraphicOverlay.VERDICT_STAMP_CARD.key to "VERDICT"
            }
            l.contains("why ") || l.endsWith("?") -> {
                VoxGraphicOverlay.KINETIC_HIGHLIGHT.key to line.trim().take(42).uppercase()
            }
            l.contains("inside") || l.contains("works") || l.contains("because") || l.contains("triggers") || l.contains("causes") -> {
                VoxGraphicOverlay.CALLOUT_ARROW.key to "KEY MECHANISM"
            }
            // v10.19: Never force irrelevant "CLOSER LOOK" arrows on scenes that don't need them
            else -> VoxGraphicOverlay.NONE.key to ""
        }
    }

    fun inferSourceCitation(line: String, overlayKey: String): String {
        val l = line.lowercase()
        return when {
            l.contains("nature communications") -> "Source: Nature Communications"
            l.contains("psychological science") -> "Source: Psychological Science (APS)"
            l.contains("new england journal") || l.contains("nejm") -> "Source: New England Journal of Medicine"
            l.contains("the lancet") || l.contains("lancet") -> "Source: The Lancet"
            l.contains("stanford") || l.contains("harvard") || l.contains("mit ") -> "Source: Peer-Reviewed University Study"
            l.contains("nasa") || l.contains("space") || l.contains("planet") || l.contains("earth") || l.contains("black hole") ->
                "Source: NASA / Astrophysics Archive"
            l.contains("brain") || l.contains("psychology") || l.contains("memory") || l.contains("sleep") ->
                "Source: Cognitive Neuroscience Review"
            l.contains("dna") || l.contains("cell") || l.contains("evolution") || l.contains("species") ->
                "Source: Nature Biology Research"
            l.contains("history") || l.contains("ancient") || l.contains("century") || l.contains("war") ->
                "Source: Historical Archive"
            l.contains("study") || l.contains("research") || l.contains("scientists") || overlayKey == VoxGraphicOverlay.NEWSPAPER_QUOTE.key ->
                "Source: Peer-Reviewed Study"
            overlayKey == VoxGraphicOverlay.FORMULA_BLACKBOARD.key ->
                "Source: Theoretical Physics Reference"
            else -> ""
        }
    }

    fun inferSfxCue(overlayKey: String, animationKey: String, index: Int, line: String = ""): String {
        val l = line.lowercase()
        return when {
            l.contains("thunder") || l.contains("lightning") || l.contains("zeus") -> SceneSfxCue.THUNDERBOLT_CRACK.key
            l.contains("war horn") || l.contains("battle") || l.contains("sparta") || l.contains("viking") -> SceneSfxCue.ANCIENT_WAR_HORN.key
            l.contains("temple") || l.contains("sacred") || l.contains("shiva") || l.contains("monk") -> SceneSfxCue.TEMPLE_GONG.key
            l.contains("underworld") || l.contains("tartarus") || l.contains("abyss") -> SceneSfxCue.UNDERWORLD_DRONE.key
            l.contains("punch") || l.contains("smash") || overlayKey == VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA.key -> SceneSfxCue.COMIC_PUNCH_IMPACT.key
            l.contains("laser") || l.contains("beam") || l.contains("repulsor") -> SceneSfxCue.LASER_REPULSOR_BLAST.key
            l.contains("power up") || l.contains("super saiyan") || l.contains("transform") -> SceneSfxCue.ENERGY_POWERUP_CHARGE.key
            index == 0 && (l.contains("myth") || l.contains("lie") || l.contains("wrong") || l.contains("shock") || l.contains("never")) -> SceneSfxCue.DRAMATIC_BOOM.key
            overlayKey == VoxGraphicOverlay.VERDICT_STAMP_CARD.key -> SceneSfxCue.DRAMATIC_BOOM.key
            overlayKey == VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT.key || l.contains("nature communications") || l.contains("journal") -> SceneSfxCue.TYPEWRITER_DING.key
            overlayKey == VoxGraphicOverlay.STAT_COUNTER.key || l.contains("scan") || l.contains("brain") || l.contains("quantum") -> SceneSfxCue.SCI_FI_PING.key
            animationKey == MotionPreset.TORN_PAPER_SLAP_DOWN.key || animationKey == MotionPreset.PAPER_WIPE.key -> SceneSfxCue.PAPER_RIP.key
            // Default to AUTO so v9.7 Smart Non-Repetitive Paper Foley + Board Paper-Tear Sync handles pacing cleanly!
            else -> SceneSfxCue.AUTO.key
        }
    }

    /**
     * v13.9.0 Audience-Growth Power Word Extractor: picks 2-3 high-retention words per line
     * so kinetic captions automatically highlight key numbers, twists, and emotional triggers.
     */
    fun inferEmphasizedWords(line: String, headline: String = ""): String {
        val stopWords = setOf(
            "the", "and", "that", "this", "with", "from", "your", "have", "were", "they",
            "into", "just", "than", "then", "when", "what", "will", "been", "about", "there",
            "their", "which", "would", "could", "should", "after", "before", "every", "still",
            "really", "actually", "almost", "around", "through", "between", "because", "while"
        )
        val hookPowerTerms = setOf(
            "myth", "lie", "wrong", "truth", "secret", "never", "always", "shock", "debunked",
            "deadly", "impossible", "hidden", "proven", "instant"
        )
        val powerTerms = setOf(
            "brain", "study", "paper", "journal", "science", "rewires", "peaks",
            "billion", "million", "thousand", "percent", "first", "last", "only",
            "ancient", "future", "eras", "stages", "ages"
        )
        val picked = LinkedHashSet<String>()
        Regex("""\b\d[\d,\.]*(?:%|x|k|m|b)?\b""", RegexOption.IGNORE_CASE).findAll(line).forEach {
            if (picked.size < 3) picked.add(it.value)
        }
        val words = line.split(Regex("""[^\p{L}\p{N}%'-]+""")).filter { it.length >= 3 }
        for (w in words) {
            if (picked.size >= 3) break
            if (w.lowercase() in hookPowerTerms) picked.add(w)
        }
        for (w in words) {
            if (picked.size >= 3) break
            if (w.lowercase() in powerTerms) picked.add(w)
        }
        if (picked.size < 2 && headline.isNotBlank()) {
            headline.split(Regex("""[^\p{L}\p{N}%'-]+"""))
                .filter { it.length >= 4 && it.lowercase() !in stopWords }
                .forEach { if (picked.size < 3) picked.add(it) }
        }
        if (picked.size < 2) {
            words.filter { it.length >= 5 && it.lowercase() !in stopWords }
                .sortedByDescending { it.length }
                .forEach { if (picked.size < 2) picked.add(it) }
        }
        return picked.take(3).joinToString(", ")
    }

    /**
     * v13.9.0 Per-Asset Animation Choreographer: selects a distinct Paper Style animation
     * for each asset based on role, media kind (GIF vs cutout), script energy, and scene index,
     * avoiding duplicate styles inside the same scene.
     */
    fun inferAssetAnimation(
        role: AssetRole,
        mediaKindName: String,
        promptHint: String,
        line: String,
        sceneIndex: Int,
        totalScenes: Int,
        assetIndex: Int,
        usedInScene: Set<String> = emptySet()
    ): String {
        if (role == AssetRole.BACKGROUND) return "AUTO"
        val combined = "$promptHint $line".lowercase()
        val isGif = mediaKindName.equals("GIF", ignoreCase = true) || combined.contains("gif")
        val isFinal = totalScenes > 1 && sceneIndex == totalScenes - 1
        val isMidRehook = totalScenes >= 4 && sceneIndex == totalScenes / 2

        val preferred = when {
            combined.contains("myth") || combined.contains("lie") || combined.contains("verdict") || combined.contains("debunked") || combined.contains("stamp") ->
                if (role == AssetRole.PROP_OVERLAY) "STAMP_SLAM" else "IMPACT_SHAKE"
            combined.contains("paper") || combined.contains("study") || combined.contains("journal") || combined.contains("nature") || combined.contains("report") || combined.contains("receipt") ->
                if (assetIndex % 2 == 0) "TORN_UNROLL" else "CARD_FLIP"
            combined.contains("drop") || combined.contains("fall") || combined.contains("crash") || combined.contains("gravity") ->
                "SPRING_DROP"
            combined.contains("heart") || combined.contains("pulse") || combined.contains("beat") || combined.contains("alive") || combined.contains("energy") ->
                "HEARTBEAT_PULSE"
            combined.contains("spin") || combined.contains("coin") || combined.contains("planet") || combined.contains("gear") || combined.contains("cycle") ->
                "SPIRAL_SPIN_IN"
            isGif && (combined.contains("brain") || combined.contains("glow") || combined.contains("spark") || combined.contains("orbit")) ->
                if (sceneIndex % 2 == 0) "HEARTBEAT_PULSE" else "ORBIT_SWAY"
            isGif ->
                if (sceneIndex % 2 == 0) "ZOOM_WHIP" else "ELASTIC_POP"
            sceneIndex == 0 ->
                if (role == AssetRole.PROP_OVERLAY) "ZOOM_WHIP" else "SLAP_DOWN"
            isMidRehook ->
                if (role == AssetRole.PROP_OVERLAY) "IMPACT_SHAKE" else "ZOOM_WHIP"
            isFinal ->
                if (role == AssetRole.PROP_OVERLAY) "STAMP_SLAM" else "FLOAT_BREATHE"
            combined.contains("tape") || combined.contains("clue") || combined.contains("archive") || combined.contains("sticker") ->
                "TAPE_PEEL_CORNER"
            combined.contains("swing") || combined.contains("hang") || combined.contains("photo") || combined.contains("polaroid") ->
                "PENDULUM_SWING"
            combined.contains("space") || combined.contains("brain") || combined.contains("dream") || combined.contains("mind") || combined.contains("float") ->
                "FLOAT_BREATHE"
            combined.contains("shock") || combined.contains("explode") || combined.contains("fast") || combined.contains("suddenly") ->
                "ZOOM_WHIP"
            combined.contains("age ") || combined.contains("era") || combined.contains("stage") || combined.contains("timeline") ->
                "PEEL_SLIDE"
            role == AssetRole.PROP_OVERLAY -> listOf("ELASTIC_POP", "HEARTBEAT_PULSE", "ZOOM_WHIP", "ORBIT_SWAY", "SPIRAL_SPIN_IN", "PENDULUM_SWING", "SPRING_DROP", "TAPE_PEEL_CORNER")[(sceneIndex + assetIndex) % 8]
            else -> listOf("SLAP_DOWN", "TORN_UNROLL", "CARD_FLIP", "ZOOM_WHIP", "SPRING_DROP", "PEEL_SLIDE", "TAPE_PEEL_CORNER", "FLOAT_BREATHE")[(sceneIndex + assetIndex) % 8]
        }

        if (preferred !in usedInScene) return preferred
        val fallbacks = if (role == AssetRole.PROP_OVERLAY) {
            listOf("ZOOM_WHIP", "ELASTIC_POP", "HEARTBEAT_PULSE", "FLOAT_BREATHE", "ORBIT_SWAY", "SPIRAL_SPIN_IN", "PENDULUM_SWING", "SPRING_DROP", "TAPE_PEEL_CORNER", "STAMP_SLAM", "IMPACT_SHAKE")
        } else {
            listOf("SLAP_DOWN", "TORN_UNROLL", "CARD_FLIP", "ZOOM_WHIP", "PEEL_SLIDE", "SPRING_DROP", "TAPE_PEEL_CORNER", "FLOAT_BREATHE", "ELASTIC_POP", "PENDULUM_SWING", "STAMP_SLAM")
        }
        return fallbacks.firstOrNull { it !in usedInScene } ?: preferred
    }

    fun inferTransitionType(line: String, boardSurface: String, index: Int, lastTransition: String): String {
        val l = line.lowercase()
        val words = l.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        fun hasWord(w: String) = w in words || "${w}s" in words
        val raw = when {
            // v13.8.0 Shorts Hook Rule: NEVER fade from black on Scene 1 — open with instant punchy paper burst!
            index == 0 -> SceneTransitionType.TORN_PAPER_COLLAGE_BURST.key
            boardSurface != BoardSurface.NONE.key -> SceneTransitionType.PAPER_WIPE.key
            l.contains("shock") || l.contains("wrong") || l.contains("myth") || l.contains("lie") || l.contains("turns out") -> SceneTransitionType.TORN_PAPER_CENTER_RIP.key
            l.contains("era") || l.contains("phase") || l.contains("stage") || l.contains("age ") || l.contains("decade") -> SceneTransitionType.SPIRAL_NOTEBOOK_CURL.key
            l.contains("suddenly") || l.contains("explode") || hasWord("flash") || l.contains("lightning") || l.contains("punch") -> SceneTransitionType.FLASH_WHITE.key
            hasWord("fire") || l.contains("burn") || l.contains("ember") || hasWord("ash") || hasWord("ashes") -> SceneTransitionType.BURNING_PAPER_EMBER.key
            hasWord("ink") || l.contains("spill") || l.contains("paint") || l.contains("liquid") -> SceneTransitionType.LIQUID_INK_SPLASH.key
            l.contains("ancient") || l.contains("curse") || l.contains("parchment") -> SceneTransitionType.TORN_PAPER_BURNT_PARCHMENT.key
            l.contains("note") || l.contains("notebook") || l.contains("study") || l.contains("journal") || l.contains("diary") -> SceneTransitionType.SPIRAL_NOTEBOOK_CURL.key
            l.contains("secret") || l.contains("hidden") || l.contains("peek") || l.contains("behind") -> SceneTransitionType.TORN_WINDOW_PEEK.key
            l.contains("deep") || l.contains("enter") || l.contains("inside") || l.contains("center") || l.contains("zoom") -> SceneTransitionType.PAPER_PORTAL_ZOOM.key
            l.contains("letter") || l.contains("book") || l.contains("written") -> SceneTransitionType.TORN_PAPER_PAGE_PEEL.key
            l.contains("secret") || l.contains("truth") || l.contains("reveal") || l.contains("vanished") || l.contains("mystery") -> SceneTransitionType.TORN_PAPER_CENTER_RIP.key
            l.contains("first") || l.contains("second") || l.contains("third") || l.contains("theory") || l.contains("step") -> SceneTransitionType.TORN_PAPER_STRIPS.key
            l.contains("chaos") || l.contains("collapse") || l.contains("broken") || l.contains("destroyed") || hasWord("war") -> SceneTransitionType.TORN_PAPER_CRUMPLE.key
            l.contains("evidence") || l.contains("clue") || l.contains("file") || l.contains("classified") -> SceneTransitionType.TORN_PAPER_TAPE_UNPEEL.key
            l.contains("inside") || l.contains("hidden") || l.contains("peered") || l.contains("discovered") -> SceneTransitionType.TORN_PAPER_PINHOLE_TEAR.key
            l.contains("however") || l.contains("meanwhile") || l.contains("next") || l.contains("journey") || l.contains("map") -> SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR.key
            l.contains("dark") || l.contains("death") || l.contains("abyss") || l.contains("night") -> SceneTransitionType.DIP_TO_BLACK.key
            else -> when (index % 10) {
                1 -> SceneTransitionType.TORN_PAPER_CENTER_RIP.key
                2 -> SceneTransitionType.TORN_PAPER_COLLAGE_BURST.key
                3 -> SceneTransitionType.TORN_PAPER_STRIPS.key
                4 -> SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR.key
                5 -> SceneTransitionType.TORN_PAPER_VERTICAL_RIP.key
                6 -> SceneTransitionType.TORN_PAPER_PAGE_PEEL.key
                7 -> SceneTransitionType.TORN_PAPER_QUAD_SHUTTER.key
                8 -> SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED.key
                9 -> SceneTransitionType.TORN_PAPER_PINHOLE_TEAR.key
                else -> SceneTransitionType.PAPER_WIPE.key
            }
        }
        return if (raw == lastTransition && raw != SceneTransitionType.HARD_CUT.key) {
            if (raw == SceneTransitionType.PAPER_WIPE.key) SceneTransitionType.TORN_PAPER_CENTER_RIP.key
            else SceneTransitionType.PAPER_WIPE.key
        } else raw
    }

    private val staticLockOverlays = setOf(
        VoxGraphicOverlay.WORLD_MAP_ROUTE.key,
        VoxGraphicOverlay.GEO_FLIGHT_PATH.key,
        VoxGraphicOverlay.TIMELINE_ERAS.key,
        VoxGraphicOverlay.STAT_COUNTER.key,
        VoxGraphicOverlay.CINEMA_DASH_BULLETS.key,
        VoxGraphicOverlay.CINEMA_THEORY_CARDS.key,
        VoxGraphicOverlay.BAR_CHART.key,
        VoxGraphicOverlay.DATA_LINE_CHART.key,
        VoxGraphicOverlay.DATA_DONUT_CHART.key,
        VoxGraphicOverlay.FORMULA_BLACKBOARD.key,
        VoxGraphicOverlay.HIGHLIGHT_CIRCLE.key,
        VoxGraphicOverlay.CALLOUT_ARROW.key
    )

    fun inferCameraMotion(
        line: String,
        index: Int,
        lastMotion: String,
        overlay: String = "none",
        boardSurface: String = "none",
        scienceDiagram: String = "none"
    ): String {
        if (boardSurface != "none" || scienceDiagram != "none" || overlay in staticLockOverlays) {
            return CameraMotionPreset.STATIC_LOCK.key
        }
        val l = line.lowercase()
        val raw = when {
            index == 0 -> CameraMotionPreset.ZOOM_IN.key
            l.contains("zoom out") || l.contains("reveal") || l.contains("entire") || l.contains("universe") -> CameraMotionPreset.ZOOM_OUT.key
            l.contains("map") || l.contains("timeline") || l.contains("journey") || l.contains("across") -> CameraMotionPreset.PAN_LEFT_RIGHT.key
            l.contains("return") || l.contains("back") || l.contains("rewind") -> CameraMotionPreset.PAN_RIGHT_LEFT.key
            l.contains("formula") || l.contains("equation") || l.contains("chart") -> CameraMotionPreset.STATIC_LOCK.key
            else -> listOf(
                CameraMotionPreset.STATIC_LOCK.key,
                CameraMotionPreset.PAN_LEFT_RIGHT.key,
                CameraMotionPreset.ZOOM_IN.key,
                CameraMotionPreset.PAN_RIGHT_LEFT.key,
                CameraMotionPreset.STATIC_LOCK.key,
                CameraMotionPreset.ZOOM_OUT.key
            )[index % 6]
        }
        return if (raw == lastMotion) {
            if (lastMotion == CameraMotionPreset.STATIC_LOCK.key) CameraMotionPreset.PAN_LEFT_RIGHT.key
            else CameraMotionPreset.STATIC_LOCK.key
        } else raw
    }

    fun pickBestAnimationForLine(
        line: String,
        index: Int,
        scriptDomain: ScriptSemanticDirector.ScriptDomain? = null,
        lastAnimation: String = ""
    ): String {
        val l = line.lowercase()
        val words = l.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        fun hasWord(w: String) = w in words || "${w}s" in words
        val chosen = when {
            index == 0 && (l.contains("story") || l.contains("history") || l.contains("book") || l.contains("chapter") || l.contains("once")) ->
                MotionPreset.POPUP_BOOK_FOLD.key
            index == 0 || l.contains("what if") ->
                MotionPreset.PAPER_UNFOLD_3D.key
            l.contains("secret") || l.contains("classified") || l.contains("letter") || l.contains("dossier") || l.contains("leaked") || l.contains("envelope") || hasWord("mail") || hasWord("email") ->
                MotionPreset.KRAFT_ENVELOPE_REVEAL.key
            l.contains("chaos") || l.contains("collapse") || l.contains("broken") || l.contains("mistake") || hasWord("war") || l.contains("crash") || l.contains("disaster") ->
                MotionPreset.CRUMPLED_PAPER_UNFOLD.key
            l.contains("shatter") || l.contains("explode") || l.contains("shock") || l.contains("suddenly") ->
                MotionPreset.GRID_SHATTER_3D.key
            l.contains("first") || l.contains("second") || l.contains("step") || l.contains("compare") || l.contains("versus") || l.contains(" vs ") || l.contains("timeline") || l.contains("percent") || l.contains("%") ->
                MotionPreset.PULL_TAB_REVEAL.key
            l.contains("system") || l.contains("software") || l.contains("saas") || l.contains("architecture") || l.contains("layer") || l.contains("pyramid") || l.contains("structure") || l.contains("transform") || l.contains("geometry") ->
                MotionPreset.ORIGAMI_DIAMOND_FOLD.key
            l.contains("ancient") || l.contains("manuscript") || l.contains("written") || l.contains("scroll") || l.contains("myth") || l.contains("legend") || l.contains("history") || hasWord("ink") ->
                MotionPreset.INK_BLEED_REVEAL.key
            l.contains("book") || l.contains("chapter") || l.contains("world") || l.contains("empire") || l.contains("kingdom") ->
                MotionPreset.POPUP_BOOK_FOLD.key
            l.contains("space") || l.contains("ocean") || l.contains("quiet") || l.contains("silence") || l.contains("imagine") ->
                MotionPreset.KEN_BURNS.key
            l.contains("however") || l.contains("but ") || l.contains("why ") ->
                MotionPreset.PAPER_WIPE.key
            l.contains("weird") || l.contains("brain") || l.contains("quirk") ->
                MotionPreset.TILT_WIGGLE.key
            else -> {
                val domainPool = when (scriptDomain) {
                    ScriptSemanticDirector.ScriptDomain.HISTORICAL_MYSTERY,
                    ScriptSemanticDirector.ScriptDomain.TRUE_CRIME -> listOf(
                        MotionPreset.KRAFT_ENVELOPE_REVEAL.key,
                        MotionPreset.PAPER_UNFOLD_3D.key,
                        MotionPreset.PULL_TAB_REVEAL.key,
                        MotionPreset.INK_BLEED_REVEAL.key
                    )
                    ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE -> listOf(
                        MotionPreset.POPUP_BOOK_FOLD.key,
                        MotionPreset.INK_BLEED_REVEAL.key,
                        MotionPreset.PAPER_UNFOLD_3D.key,
                        MotionPreset.KEN_BURNS.key
                    )
                    ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE,
                    ScriptSemanticDirector.ScriptDomain.PSYCHOLOGY_MIND -> listOf(
                        MotionPreset.ORIGAMI_DIAMOND_FOLD.key,
                        MotionPreset.PULL_TAB_REVEAL.key,
                        MotionPreset.PAPER_UNFOLD_3D.key,
                        MotionPreset.SLIDE_TAPE.key
                    )
                    else -> listOf(
                        MotionPreset.PAPER_UNFOLD_3D.key,
                        MotionPreset.PULL_TAB_REVEAL.key,
                        MotionPreset.POPUP_BOOK_FOLD.key,
                        MotionPreset.SLIDE_TAPE.key,
                        MotionPreset.POP_IN.key,
                        MotionPreset.KEN_BURNS.key
                    )
                }
                domainPool[index % domainPool.size]
            }
        }
        return if (lastAnimation.isNotBlank() && chosen == lastAnimation) {
            if (chosen == MotionPreset.PAPER_UNFOLD_3D.key) MotionPreset.PULL_TAB_REVEAL.key
            else MotionPreset.PAPER_UNFOLD_3D.key
        } else chosen
    }

    fun inferExpertSurroundings(line: String): String {
        val words = line.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        // Whole-word matching: "star" must not match "started", "sea" must not match "research".
        fun has(w: String) = if (' ' in w) line.lowercase().contains(w) else w in words || "${w}s" in words
        return when {
            has("space") || has("earth") || has("star") || has("black hole") || has("mars") ->
                "Deep cosmos starfield with subtle orbital grid and moody documentary lighting"
            has("brain") || has("mind") || has("psychology") || has("dream") ->
                "Dark neuroscience laboratory backdrop with faint neural network glow"
            has("ocean") || has("sea") || has("water") || has("deep") ->
                "Deep-sea abyssal blue gradient with sonar grid lines and subtle caustic rays"
            has("history") || has("ancient") || has("war") || has("empire") ->
                "Aged archival parchment desk with vintage map creases and warm museum lighting"
            has("lab") || has("atom") || has("quantum") || has("dna") || has("physics") ->
                "Clean scientific blueprint drafting table with subtle measurement ticks"
            else -> "Tactile documentary studio paper desk with soft editorial lighting"
        }
    }

    fun inferExpertAssets(line: String, headline: String): List<LlmAssetPayload> {
        val surroundings = inferExpertSurroundings(line)
        val cleanSubject = headline.ifBlank { line.take(36) }
        return listOf(
            LlmAssetPayload(
                role = "background",
                promptToUser = "Background for '$cleanSubject': $surroundings",
                mediaHint = "photo or video clip"
            ),
            LlmAssetPayload(
                role = "main_subject",
                promptToUser = "Main hero visual/diagram for '$cleanSubject'",
                mediaHint = "photo or PNG cutout"
            ),
            LlmAssetPayload(
                role = "prop_overlay",
                promptToUser = "Accent prop, scientific icon, or reaction GIF for '$cleanSubject'",
                mediaHint = "motion GIF or sticker"
            )
        )
    }

    /**
     * Anti-repetition rhythm enforcer + automatic science/documentary polish.
     */

    fun inferBoardWriting(line: String): Pair<String, List<String>> {
        val l = line.lowercase()
        val hasExplicitEquation = line.contains("=") || l.contains("equation") || l.contains("formula") || l.contains("newton's law")
        val hasDeepExplain = l.contains("because ") || l.contains("principle") || l.contains("derivation")
        if (!hasExplicitEquation && !hasDeepExplain) return BoardSurface.NONE.key to emptyList()

        val surface = when {
            l.contains("history") || l.contains("ancient") || l.contains("century") -> BoardSurface.ARCHIVAL_NOTEBOOK.key
            l.contains("space") || l.contains("orbit") || l.contains("engine") -> BoardSurface.BLUEPRINT_GRID.key
            l.contains("brain") || l.contains("heart") || l.contains("body") -> BoardSurface.LAB_WHITEBOARD.key
            else -> BoardSurface.GREEN_BLACKBOARD.key
        }

        val lines = mutableListOf<String>()
        // Extract actual formula from the user's sentence if present (e.g. "F = m × g")
        val eqMatch = Regex("""([A-Za-z][A-Za-z0-9²³]?\s*=\s*[^,.;!?]{2,22})""").find(line)
        if (eqMatch != null) {
            lines.add(eqMatch.groupValues[1].trim())
        }
        val clauses = line.split(Regex("[,;:]|\\bbecause\\b|\\bso\\b|\\bwhich\\b", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.length >= 8 && (eqMatch == null || !it.contains(eqMatch.groupValues[1].trim())) }
            .take(2)
        clauses.forEachIndexed { idx, c ->
            val prefix = if (idx == 0) "→ " else "★ "
            lines.add(prefix + c.take(36))
        }
        if (lines.isEmpty()) {
            lines.add(line.take(36))
        }
        return surface to lines.take(3)
    }

    fun inferScienceDiagram(line: String): String {
        val l = line.lowercase()
        // v10.19: Strict whole-concept science matching so history/mystery lines never get physics vector fields or DNA
        return when {
            l.contains("orbit") || l.contains("gravitational") || l.contains("solar system") || (l.contains("gravity") && l.contains("planet")) ->
                ScienceDiagramType.ORBIT_GRAVITY.key
            l.contains("atom") || l.contains("electron") || l.contains("quantum") || l.contains("nuclear fission") || l.contains("subatomic") ->
                ScienceDiagramType.ATOM_PARTICLES.key
            l.contains("dna") || l.contains("genome") || l.contains("chromosome") || l.contains("genetic code") ->
                ScienceDiagramType.DNA_HELIX.key
            l.contains("wavelength") || l.contains("frequency") || l.contains("electromagnetic") || l.contains("sound wave") ->
                ScienceDiagramType.WAVE_FREQUENCY.key
            l.contains("exponential growth") || l.contains("bell curve") || l.contains("logarithmic") ->
                ScienceDiagramType.FUNCTION_GRAPH_2D.key
            l.contains("equation") || l.contains("formula") || l.contains("e = mc") || l.contains("f = ma") ->
                ScienceDiagramType.EQUATION_MORPH.key
            l.contains("vector field") || l.contains("magnetic field") || l.contains("electric field") || l.contains("electromagnetic field") ->
                ScienceDiagramType.VECTOR_FIELD.key
            else -> ScienceDiagramType.NONE.key
        }
    }

    fun inferStoryAct(line: String, index: Int, total: Int): StoryAct {
        val l = line.lowercase()
        return when {
            l.contains("what if") || index == 0 -> StoryAct.ACT_WHAT
            l.contains("why ") || index >= (total * 2) / 3 -> StoryAct.ACT_WHY
            else -> StoryAct.ACT_IF
        }
    }

    fun applyCraftPolish(scenes: List<LlmScenePayload>, allowsScienceDiagrams: Boolean = false, respectExplicitNone: Boolean = false): List<LlmScenePayload> {
        val validPaperMotions = setOf(
            MotionPreset.POP_IN.key,
            MotionPreset.KEN_BURNS.key,
            MotionPreset.SLIDE_TAPE.key,
            MotionPreset.TILT_WIGGLE.key,
            MotionPreset.PAPER_WIPE.key,
            MotionPreset.COLLAGE_BURST.key,
            MotionPreset.TORN_PAPER_REVEAL.key,
            MotionPreset.TORN_PAPER_SLAP_DOWN.key,
            MotionPreset.TORN_PAPER_ACCORDION_FOLD.key,
            MotionPreset.TORN_PAPER_FLIP_IN.key,
            MotionPreset.TORN_PAPER_CUTOUT_JITTER.key,
            MotionPreset.PAPER_UNFOLD_3D.key,
            MotionPreset.INK_BLEED_REVEAL.key,
            MotionPreset.GRID_SHATTER_3D.key,
            MotionPreset.ORIGAMI_DIAMOND_FOLD.key,
            MotionPreset.CRUMPLED_PAPER_UNFOLD.key,
            MotionPreset.KRAFT_ENVELOPE_REVEAL.key,
            MotionPreset.POPUP_BOOK_FOLD.key,
            MotionPreset.PULL_TAB_REVEAL.key
        )
        val rotation = listOf(
            MotionPreset.PAPER_UNFOLD_3D.key,
            MotionPreset.PULL_TAB_REVEAL.key,
            MotionPreset.TORN_PAPER_SLAP_DOWN.key,
            MotionPreset.SLIDE_TAPE.key,
            MotionPreset.ORIGAMI_DIAMOND_FOLD.key,
            MotionPreset.POP_IN.key,
            MotionPreset.TILT_WIGGLE.key,
            MotionPreset.PAPER_WIPE.key,
            MotionPreset.COLLAGE_BURST.key,
            MotionPreset.KEN_BURNS.key
        )
        var lastAnim = ""
        var lastOverlay = ""
        var lastDiagram = ""
        var lastBoard = ""
        var lastTransition = ""
        var lastCam = ""

        return scenes.mapIndexed { idx, s ->
            var anim = s.animation.trim().lowercase()
            if (anim !in validPaperMotions) anim = pickBestAnimationForLine(s.line, idx, lastAnimation = lastAnim)
            if (anim == lastAnim) {
                val curIdx = rotation.indexOf(anim).takeIf { it >= 0 } ?: (idx % rotation.size)
                anim = rotation[(curIdx + 1) % rotation.size]
            }
            lastAnim = anim

            var overlay = s.graphicOverlay.trim().lowercase()
            var callout = s.graphicCalloutText.trim()
            if (!respectExplicitNone && (overlay.isEmpty() || overlay == "none")) {
                val (inferredOverlay, inferredCallout) = inferGraphicOverlay(s.line, idx)
                if (allowsScienceDiagrams || inferredOverlay !in listOf("formula_blackboard", "academic_paper_highlight")) {
                    overlay = inferredOverlay
                    if (callout.isEmpty()) callout = inferredCallout
                }
            }
            if (callout.isEmpty() && overlay != "none") {
                callout = inferGraphicOverlay(s.line, idx).second.ifEmpty { s.headline.take(24) }
            }

            // Domain-gated board & diagram: NEVER inject physics/science diagrams into non-science scripts!
            val (rawBoard, rawBoardLines) = if (allowsScienceDiagrams && !respectExplicitNone) inferBoardWriting(s.line) else (BoardSurface.NONE.key to emptyList())
            var boardSurface = if (s.boardSurface.isNotBlank() && s.boardSurface != "none") s.boardSurface else rawBoard
            var boardLines = if (s.boardLines.isNotEmpty()) s.boardLines else rawBoardLines
            if (!allowsScienceDiagrams && boardSurface in listOf(BoardSurface.GREEN_BLACKBOARD.key, BoardSurface.LAB_WHITEBOARD.key, BoardSurface.BLUEPRINT_GRID.key)) {
                boardSurface = BoardSurface.NONE.key
                boardLines = emptyList()
            }
            var diagram = when {
                !allowsScienceDiagrams -> ScienceDiagramType.NONE.key
                s.scienceDiagram.isNotBlank() && s.scienceDiagram != "none" -> s.scienceDiagram
                !respectExplicitNone -> inferScienceDiagram(s.line)
                else -> ScienceDiagramType.NONE.key
            }

            // Prevent consecutive repetition of the same board/diagram/overlay
            if (boardSurface == lastBoard && boardSurface != "none") {
                boardSurface = BoardSurface.NONE.key
                boardLines = emptyList()
            }
            if (diagram == lastDiagram && diagram != "none") {
                diagram = ScienceDiagramType.NONE.key
            }
            if (overlay == lastOverlay && overlay != "none") {
                overlay = VoxGraphicOverlay.NONE.key
            }

            // Keep every scene crisp & uncluttered (like a real Vox edit):
            // Prioritize Map/Timeline/Hypothesis -> Live Board -> Science Diagram -> Stat/Highlight
            when {
                overlay in listOf(
                    VoxGraphicOverlay.WORLD_MAP_ROUTE.key,
                    VoxGraphicOverlay.TIMELINE_ERAS.key,
                    VoxGraphicOverlay.HYPOTHESIS_SPLIT.key
                ) -> {
                    boardSurface = BoardSurface.NONE.key
                    boardLines = emptyList()
                    diagram = ScienceDiagramType.NONE.key
                }
                boardSurface != BoardSurface.NONE.key -> {
                    overlay = VoxGraphicOverlay.NONE.key
                    diagram = ScienceDiagramType.NONE.key
                }
                diagram != ScienceDiagramType.NONE.key -> {
                    overlay = VoxGraphicOverlay.NONE.key
                }
            }

            lastOverlay = overlay
            lastDiagram = diagram
            lastBoard = boardSurface

            val act = inferStoryAct(s.line, idx, scenes.size)
            val prevAct = if (idx > 0) inferStoryAct(scenes[idx - 1].line, idx - 1, scenes.size) else null
            val showBumper = false

            val citation = s.sourceCitation.ifBlank { inferSourceCitation(s.line, overlay) }
            val sfx = if (s.sfxCue.isBlank() || s.sfxCue == "auto") inferSfxCue(overlay, anim, idx, s.line) else s.sfxCue
            val transition = if (s.transitionType.isBlank() || s.transitionType == "paper_wipe") {
                inferTransitionType(s.line, boardSurface, idx, lastTransition)
            } else s.transitionType
            lastTransition = transition

            val camMotion = if (s.cameraMotion.isBlank() || s.cameraMotion == "zoom_in") {
                inferCameraMotion(s.line, idx, lastCam, overlay, boardSurface, diagram)
            } else s.cameraMotion
            lastCam = camMotion

            val chapter = s.chapterTitle.ifBlank {
                if (showBumper && idx > 0) "${act.roman}: ${s.headline.take(24)}" else ""
            }
            val note = s.techniqueNote.ifBlank {
                "Tactile paper-collage motion: ${anim.replace('_', ' ')} ($transition / $camMotion) with ${
                    when {
                        boardSurface != "none" -> "live $boardSurface writing + paper-tear reveal"
                        diagram != "none" -> "animated $diagram diagram"
                        overlay != "none" -> overlay.replace('_', ' ')
                        else -> "clean collage focus"
                    }
                }"
            }

            val usedLlmAssetAnims = mutableSetOf<String>()
            val animatedLlmAssets = s.assets.mapIndexed { aIdx, asset ->
                val roleEnum = AssetRole.fromKey(asset.role)
                if (roleEnum == AssetRole.BACKGROUND) {
                    asset
                } else {
                    val chosenAssetAnim = if (asset.assetAnimation.isBlank() || asset.assetAnimation.equals("AUTO", ignoreCase = true)) {
                        inferAssetAnimation(
                            role = roleEnum,
                            mediaKindName = if (asset.mediaHint.lowercase().contains("gif")) "GIF" else "IMAGE",
                            promptHint = "${asset.promptToUser} ${asset.mediaHint}",
                            line = s.line,
                            sceneIndex = idx,
                            totalScenes = scenes.size,
                            assetIndex = aIdx,
                            usedInScene = usedLlmAssetAnims
                        )
                    } else asset.assetAnimation.trim().uppercase()
                    usedLlmAssetAnims.add(chosenAssetAnim)
                    asset.copy(assetAnimation = chosenAssetAnim)
                }
            }
            s.copy(
                animation = anim,
                graphicOverlay = overlay,
                graphicCalloutText = callout,
                sourceCitation = citation,
                sfxCue = sfx,
                boardSurface = boardSurface,
                boardLines = boardLines,
                scienceDiagram = diagram,
                storyAct = act.key,
                showActBumper = showBumper,
                transitionType = transition,
                cameraMotion = camMotion,
                chapterTitle = chapter,
                techniqueNote = note,
                assets = animatedLlmAssets
            )
        }
    }

    /**
     * v12.5.0 Topic & Script-Aware Paper Director (100% deterministic, zero randomness).
     * Chooses pure cutout mode, 2.5D paper diorama, stop-motion FPS, and tactile paper FX
     * strictly based on the scene's topic, script line, headline, and narrative position.
     */
    fun inferPaperStyleForScript(
        line: String,
        headline: String,
        overlayKey: String,
        boardSurface: String,
        sceneIndex: Int,
        totalScenes: Int,
        scriptDomain: ScriptSemanticDirector.ScriptDomain? = null
    ): SceneStyleConfig {
        if (scriptDomain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO) {
            return SceneStyleConfig(
                pureCutoutMode = false,
                paperDioramaPreset = "NONE",
                stopMotionFps = 0,
                shadow3dDepth = 0.55f,
                emphasizedWords = inferEmphasizedWords(line, headline),
                highlightSweep = false,
                polaroidPinboardString = false,
                waxSealStamp = false,
                newspaperClippingPull = false,
                redactedTapeReveal = false,
                paperPlaneFlight = false,
                isometricPaperStack = false,
                paperShadowboxTunnel = false
            )
        }
        val text = "$headline $line".lowercase()
        val words = text.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        fun hasWord(w: String) = w in words || "${w}s" in words
        val isOpeningHook = sceneIndex == 0
        val isQuietPause = text.contains("pause") || text.contains("quiet") || text.contains("silence") ||
            text.contains("imagine") || text.contains("think about") || text.contains("sometimes") ||
            (line.trim().split(Regex("\\s+")).size <= 4 && sceneIndex > 0)
        val isMysteryDomain = scriptDomain == ScriptSemanticDirector.ScriptDomain.HISTORICAL_MYSTERY ||
            scriptDomain == ScriptSemanticDirector.ScriptDomain.TRUE_CRIME
        val isMythDomain = scriptDomain == ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE
        val isGeoEconDomain = scriptDomain == ScriptSemanticDirector.ScriptDomain.GEOPOLITICS_ECONOMICS
        val isScienceDomain = scriptDomain == ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE ||
            scriptDomain == ScriptSemanticDirector.ScriptDomain.PSYCHOLOGY_MIND
        val isMystery = text.contains("secret") || text.contains("mystery") || text.contains("hidden") ||
            text.contains("clue") || text.contains("evidence") || text.contains("investigat") ||
            text.contains("vanished") || text.contains("truth") || (isMysteryDomain && sceneIndex > 0 && sceneIndex % 3 == 1)
        val isNature = text.contains("forest") || text.contains("mountain") || text.contains("coffee") ||
            text.contains("ethiopia") || text.contains("ancient") || text.contains("jungle") ||
            hasWord("tree") || hasWord("earth") || text.contains("nature")
        val isOcean = text.contains("ocean") || hasWord("sea") || text.contains("island") ||
            hasWord("ship") || text.contains("voyage") || hasWord("water") || hasWord("river")
        val isTechOrUi = hasWord("app") || text.contains("software") || hasWord("saas") ||
            text.contains("system") || hasWord("click") || text.contains("screen") ||
            hasWord("ai") || text.contains("digital") || text.contains("startup") || text.contains("website")
        val isCity = hasWord("city") || text.contains("urban") || text.contains("building") ||
            text.contains("wall street") || text.contains("economy") || text.contains("company")
        val isVoiceOrQuote = hasWord("said") || text.contains("audio") || text.contains("voice") ||
            text.contains("podcast") || text.contains("explain") || text.contains("interview") || hasWord("heard")
        val isChaosOrWar = text.contains("chaos") || text.contains("collapse") || text.contains("broken") ||
            hasWord("war") || text.contains("crash") || text.contains("disaster")
        val isArchitecture = text.contains("layer") || text.contains("stack") || text.contains("build") ||
            text.contains("structure") || text.contains("pyramid") || hasWord("rank")
        val isWarmSteam = text.contains("coffee") || hasWord("tea") || text.contains("brew") ||
            hasWord("fire") || text.contains("steam") || hasWord("hot")

        val diorama = when {
            isQuietPause -> "NONE"
            isNature -> "MOUNTAINS_FOREST"
            isOcean -> "OCEAN_WAVES"
            isTechOrUi || isCity || (isGeoEconDomain && sceneIndex == 0) -> "CITY_SKYLINE"
            isOpeningHook -> "CLOUDS_SUNBURST"
            else -> "NONE"
        }

        val ambientProp = when {
            isWarmSteam -> "STEAM_WISPS"
            isOpeningHook || text.contains("magic") || text.contains("discover") || text.contains("gold") -> "SPARKLES"
            isChaosOrWar || text.contains("fast") || text.contains("speed") || text.contains("suddenly") -> "MOTION_LINES"
            else -> "NONE"
        }

        return SceneStyleConfig(
            pureCutoutMode = boardSurface == BoardSurface.NONE.key && overlayKey == VoxGraphicOverlay.NONE.key,
            shadow3dDepth = if (isQuietPause) 0.55f else 0.85f,
            stopMotionFps = if (isChaosOrWar || isNature || isOpeningHook) 10 else 12,
            highlightSweep = text.contains("percent") || text.contains("%") || text.contains("important") || text.contains("fact") || text.contains("key"),
            scribbleCallout = isMystery || text.contains("focus") || text.contains("look at"),
            dashedConnector = text.contains("connect") || text.contains("between") || text.contains("versus") || hasWord("vs"),
            ransomNoteHeadline = isOpeningHook || isChaosOrWar,
            maskedWipeHeadline = !isOpeningHook && !isChaosOrWar && (isTechOrUi || isArchitecture),
            halftoneFilmFinish = isMystery || isChaosOrWar || text.contains("history") || Regex("\\b(18|19)\\d{2}\\b").containsMatchIn(text),
            paperDioramaPreset = diorama,
            cutoutAmbientProp = ambientProp,
            textBehindSubject = isOpeningHook || text.contains("giant") || text.contains("massive") || text.contains("power"),
            magnifyingGlassLoupe = isMystery,
            paperUiCursorCard = isTechOrUi,
            isometricPaperStack = isArchitecture || isTechOrUi || (isScienceDomain && text.contains("model")),
            hoverFloorShadow = isQuietPause || isOcean || (!isMystery && !isTechOrUi),
            quietMacroPause = isQuietPause,
            paperShadowboxTunnel = isMystery && sceneIndex > 0,
            stopMotionPaperCycle = !isQuietPause,
            voiceWaveformOverlay = isVoiceOrQuote,
            rgbChromaticSplit = isChaosOrWar || isTechOrUi,
            echoFanOut = isOpeningHook && !isQuietPause,
            waxSealStamp = text.contains("seal") || text.contains("royal") || text.contains("myth") || text.contains("fact") || text.contains("verified") || text.contains("verdict") || text.contains("classified") || (isMythDomain && isOpeningHook),
            newspaperClippingPull = text.contains("news") || text.contains("article") || text.contains("report") || text.contains("headline") || text.contains("press") || text.contains("journal"),
            redactedTapeReveal = text.contains("classified") || text.contains("redacted") || text.contains("censor") || text.contains("cover-up") || text.contains("secret file"),
            polaroidPinboardString = isMystery && !isQuietPause,
            paperPlaneFlight = text.contains("travel") || text.contains("flight") || text.contains("journey") || text.contains("route") || text.contains("spread") || text.contains("exported"),
            emphasizedWords = inferEmphasizedWords(line, headline)
        )
    }

    /**
     * v12.9.0 Unified Whole-Script + Per-Scene Topic-Aware Paper Director.
     * Connects ScriptSemanticDirector (whole-script topic/domain) with MotionPreset,
     * SceneTransitionType, CameraMotionPreset, and SceneStyleConfig across every scene
     * while preserving user transform/caption overrides.
     */
    fun directEntireTimelineWithScriptAi(
        scenes: List<SceneBeat>,
        fullScript: String = ""
    ): List<SceneBeat> {
        if (scenes.isEmpty()) return scenes
        val combinedScript = fullScript.ifBlank { scenes.joinToString(" ") { it.line } }
        val profile = ScriptSemanticDirector.analyzeWholeScript(combinedScript)
        var lastAnim = ""
        var lastTr = ""
        var lastCam = ""
        return scenes.mapIndexed { idx, sc ->
            // v13.3.4 Never overwrite Editorial Montage Intro motion/style during Auto-Direct
            if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                return@mapIndexed sc
            }
            val hasCleanCutout = sc.assets.any { it.role != AssetRole.BACKGROUND && it.cutoutEdgeStyle == "CLEAN_ALPHA" }
            val hasCustomBg = sc.assets.any { it.role == AssetRole.BACKGROUND && it.importedUri != null && !it.skipped }
            val inferredStyle = inferPaperStyleForScript(
                line = sc.line,
                headline = sc.headline,
                overlayKey = sc.graphicOverlay.key,
                boardSurface = sc.boardSurface.key,
                sceneIndex = idx,
                totalScenes = scenes.size,
                scriptDomain = profile.domain
            )
            // Preserve user's manual framing/caption/highlight adjustments
            val mergedStyle = inferredStyle.copy(
                backgroundDim = sc.style.backgroundDim,
                subjectScale = sc.style.subjectScale,
                subjectOffsetX = sc.style.subjectOffsetX,
                subjectOffsetY = sc.style.subjectOffsetY,
                subjectRotationDeg = sc.style.subjectRotationDeg,
                propScale = sc.style.propScale,
                showHeadline = sc.style.showHeadline,
                showCaptions = sc.style.showCaptions,
                collageLook = sc.style.collageLook,
                visualTemplate = sc.style.visualTemplate,
                watermarkText = sc.style.watermarkText,
                showAtmosphere = sc.style.showAtmosphere,
                headlineScale = sc.style.headlineScale,
                headlineOffsetY = sc.style.headlineOffsetY,
                captionScale = sc.style.captionScale,
                captionOffsetY = sc.style.captionOffsetY,
                useKeyframes = sc.style.useKeyframes,
                kfStartX = sc.style.kfStartX,
                kfStartY = sc.style.kfStartY,
                kfStartScale = sc.style.kfStartScale,
                kfStartRot = sc.style.kfStartRot,
                kfEndX = sc.style.kfEndX,
                kfEndY = sc.style.kfEndY,
                kfEndScale = sc.style.kfEndScale,
                kfEndRot = sc.style.kfEndRot,
                emphasizedWords = sc.style.emphasizedWords,
                mapRouteSpec = sc.style.mapRouteSpec,
                timelineSpec = sc.style.timelineSpec,
                dataChartSpec = sc.style.dataChartSpec,
                offlineOverlayPack = sc.style.offlineOverlayPack,
                offlineSymbolId = sc.style.offlineSymbolId,
                foleySfxGain = sc.style.foleySfxGain,
                hideAutoProp = sc.style.hideAutoProp,
                paperDioramaPreset = if (hasCustomBg) "NONE" else inferredStyle.paperDioramaPreset,
                pureCutoutMode = if (hasCleanCutout || sc.style.cinematicAeMode) true else inferredStyle.pureCutoutMode,
                polaroidPinboardString = if (hasCleanCutout || sc.style.cinematicAeMode) false else inferredStyle.polaroidPinboardString,
                stopMotionFps = if (sc.style.cinematicAeMode) 0 else inferredStyle.stopMotionFps,
                rackFocusDof = if (sc.style.cinematicAeMode) true else inferredStyle.rackFocusDof,
                cinematicAeMode = sc.style.cinematicAeMode,
                aeForegroundBokeh = sc.style.aeForegroundBokeh,
                aeGlowingEditorialType = sc.style.aeGlowingEditorialType,
                aeSubjectColorMatch = sc.style.aeSubjectColorMatch
            ).let { st ->
                // v13.8.0 Pro Editor Clutter Budget: cap heavy decorative FX to at most 2 complementary effects per scene
                // so Paper Style cutouts, headlines, and motion GIFs stay sharp and readable on 9:16 mobile Shorts!
                var budget = 3
                fun takeFx(enabled: Boolean): Boolean {
                    if (!enabled || budget <= 0) return false
                    budget--
                    return true
                }
                st.copy(
                    shadow3dDepth = st.shadow3dDepth.coerceAtLeast(0.85f),
                    redactedTapeReveal = takeFx(st.redactedTapeReveal),
                    newspaperClippingPull = takeFx(st.newspaperClippingPull),
                    polaroidPinboardString = takeFx(st.polaroidPinboardString),
                    waxSealStamp = takeFx(st.waxSealStamp),
                    magnifyingGlassLoupe = takeFx(st.magnifyingGlassLoupe),
                    paperShadowboxTunnel = takeFx(st.paperShadowboxTunnel),
                    isometricPaperStack = takeFx(st.isometricPaperStack),
                    paperUiCursorCard = takeFx(st.paperUiCursorCard),
                    paperPlaneFlight = takeFx(st.paperPlaneFlight),
                    echoFanOut = takeFx(st.echoFanOut),
                    rgbChromaticSplit = takeFx(st.rgbChromaticSplit)
                )
            }
            val isComicDomain = profile.domain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO
            val animKey = if (isComicDomain) {
                // v14.3.0 Comicz-Style Motion-Comic motion: crisp panel zooms, pops & action hits (zero paper-fold/envelope presets!)
                val comicAnims = listOf(
                    MotionPreset.KEN_BURNS.key,
                    MotionPreset.POP_IN.key,
                    MotionPreset.COLLAGE_BURST.key,
                    MotionPreset.KEN_BURNS.key
                )
                comicAnims[idx % comicAnims.size]
            } else {
                pickBestAnimationForLine(
                    line = "${sc.headline} ${sc.line}",
                    index = idx,
                    scriptDomain = profile.domain,
                    lastAnimation = lastAnim
                )
            }
            val trKey = if (isComicDomain) {
                // v14.3.0 Comicz-Style panel cuts: crisp hard cuts, whip pans & impact flash (never torn paper!)
                val comicTrs = listOf(
                    SceneTransitionType.HARD_CUT.key,
                    SceneTransitionType.WHIP_PAN_SLIDE.key,
                    SceneTransitionType.HARD_CUT.key,
                    SceneTransitionType.FLASH_WHITE.key
                )
                comicTrs[idx % comicTrs.size]
            } else {
                inferTransitionType(
                    line = "${sc.headline} ${sc.line}",
                    boardSurface = sc.boardSurface.key,
                    index = idx,
                    lastTransition = lastTr
                )
            }
            val camKey = inferCameraMotion(
                line = sc.line,
                index = idx,
                lastMotion = lastCam,
                overlay = sc.graphicOverlay.key,
                boardSurface = sc.boardSurface.key,
                scienceDiagram = sc.scienceDiagram.key
            )
            lastAnim = animKey
            lastTr = trKey
            lastCam = camKey
            val aeTransitions = listOf(
                SceneTransitionType.AE_LIGHT_LEAK_WIPE,
                SceneTransitionType.AE_RADIAL_SPIN_BLUR,
                SceneTransitionType.AE_WHIP_BLUR_PAN
            )
            // v13.9.0 Mid-Point Re-Hook & Loopable Payoff Ending boost for Shorts audience retention
            val isMidRehook = scenes.size >= 4 && idx == scenes.size / 2
            val isFinalPayoff = scenes.size > 1 && idx == scenes.size - 1
            val finalTrKey = when {
                isComicDomain -> trKey
                isMidRehook && trKey == lastTr -> SceneTransitionType.TORN_PAPER_CENTER_RIP.key
                isMidRehook && trKey == SceneTransitionType.PAPER_WIPE.key -> SceneTransitionType.PAPER_PORTAL_ZOOM.key
                else -> trKey
            }
            val finalTransition = if (sc.style.cinematicAeMode) aeTransitions[idx % aeTransitions.size] else SceneTransitionType.fromKey(finalTrKey)
            val autoEmph = sc.style.emphasizedWords.ifBlank { inferEmphasizedWords(sc.line, sc.headline) }
            val retentionStyle = if (isComicDomain) {
                mergedStyle.copy(
                    emphasizedWords = autoEmph,
                    pureCutoutMode = false,
                    paperDioramaPreset = "NONE",
                    polaroidPinboardString = false,
                    waxSealStamp = false,
                    newspaperClippingPull = false,
                    redactedTapeReveal = false,
                    paperPlaneFlight = false,
                    isometricPaperStack = false,
                    paperShadowboxTunnel = false,
                    stopMotionFps = 0,
                    highlightSweep = false
                )
            } else {
                mergedStyle.copy(
                    emphasizedWords = autoEmph,
                    highlightSweep = mergedStyle.highlightSweep || isMidRehook || isFinalPayoff
                )
            }

            // v13.9.0 Auto-choreograph per-asset animations & rhythmic staggered entrances (respecting manual overrides)
            val usedAssetAnims = mutableSetOf<String>()
            var extraHeroOrder = 0
            var propOrder = 0
            val choreographedAssets = sc.assets.mapIndexed { aIdx, asset ->
                if (asset.role == AssetRole.BACKGROUND) {
                    asset
                } else {
                    val chosenAnim = if (asset.assetAnimation.isBlank() || asset.assetAnimation.equals("AUTO", ignoreCase = true)) {
                        if (isComicDomain) {
                            val comicPool = listOf("STAMP_SLAM", "ZOOM_WHIP", "BOUNCE_POP", "IMPACT_SHAKE", "GLIDE_IN_LEFT", "GLIDE_IN_RIGHT")
                            comicPool.firstOrNull { it !in usedAssetAnims } ?: comicPool[(idx + aIdx) % comicPool.size]
                        } else {
                            inferAssetAnimation(
                                role = asset.role,
                                mediaKindName = asset.mediaKind.name,
                                promptHint = "${asset.promptToUser} ${asset.mediaHint}",
                                line = sc.line,
                                sceneIndex = idx,
                                totalScenes = scenes.size,
                                assetIndex = aIdx,
                                usedInScene = usedAssetAnims
                            )
                        }
                    } else asset.assetAnimation
                    usedAssetAnims.add(chosenAnim)
                    val staggeredDelay = if (asset.enterDelayMs >= 0L) {
                        asset.enterDelayMs
                    } else {
                        when (asset.role) {
                            AssetRole.MAIN_SUBJECT -> {
                                val d = if (extraHeroOrder == 0) 0L else (220L * extraHeroOrder).coerceAtMost(660L)
                                extraHeroOrder++
                                d
                            }
                            AssetRole.PROP_OVERLAY -> {
                                val d = (170L + 160L * propOrder).coerceAtMost(650L)
                                propOrder++
                                d
                            }
                            else -> asset.enterDelayMs
                        }
                    }
                    asset.copy(
                        assetAnimation = chosenAnim,
                        enterDelayMs = staggeredDelay
                    )
                }
            }
            val finalSfx = if (sc.sfxCue == SceneSfxCue.AUTO) {
                if (isComicDomain) {
                    val impact = com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.detectComicImpactKind(sc.line)
                    val lLower = sc.line.lowercase()
                    when {
                        impact == "ACTION" -> SceneSfxCue.COMIC_PUNCH_IMPACT
                        lLower.contains("laser") || lLower.contains("zap") || lLower.contains("spider-sense") -> SceneSfxCue.LASER_REPULSOR_BLAST
                        impact == "TWIST" -> SceneSfxCue.DRAMATIC_BOOM
                        else -> SceneSfxCue.COMIC_PAGE_SNAP
                    }
                } else {
                    SceneSfxCue.fromKey(inferSfxCue(sc.graphicOverlay.key, animKey, idx, sc.line))
                }
            } else sc.sfxCue
            sc.copy(
                animation = MotionPreset.fromKey(animKey),
                transitionType = finalTransition,
                cameraMotion = CameraMotionPreset.fromKey(camKey),
                sfxCue = finalSfx,
                guidedComicPanelPan = if (isComicDomain) true else sc.guidedComicPanelPan,
                assets = choreographedAssets,
                style = retentionStyle,
                techniqueNote = if (isComicDomain) {
                    "Comic Storyteller Mode: ${animKey.replace('_', ' ')} + ${finalTrKey.replace('_', ' ')} + guided panel pan"
                } else {
                    "Pro Shorts AI (${profile.domain.label}): ${animKey.replace('_', ' ')} + ${finalTrKey.replace('_', ' ')} + ${usedAssetAnims.size} animated asset(s)"
                }
            )
        }
    }

    /**
     * v12.9.0 Applies natural-language paper-craft style directives during single-scene AI revisions.
     */
    fun applyPaperStyleFeedback(current: SceneStyleConfig, feedback: String): SceneStyleConfig {
        val f = feedback.lowercase()
        var st = current
        if (f.contains("wax seal") || f.contains("stamp")) st = st.copy(waxSealStamp = true)
        if (f.contains("no wax seal") || f.contains("remove seal")) st = st.copy(waxSealStamp = false)
        if (f.contains("redacted") || f.contains("censor") || f.contains("tape peel")) st = st.copy(redactedTapeReveal = true)
        if (f.contains("newspaper") || f.contains("clipping")) st = st.copy(newspaperClippingPull = true)
        if (f.contains("polaroid") || f.contains("pinboard") || f.contains("red string")) st = st.copy(polaroidPinboardString = true)
        if (f.contains("paper plane") || f.contains("origami plane")) st = st.copy(paperPlaneFlight = true)
        if (f.contains("waveform") || f.contains("voice wave")) st = st.copy(voiceWaveformOverlay = true)
        if (f.contains("loupe") || f.contains("magnifying")) st = st.copy(magnifyingGlassLoupe = true)
        if (f.contains("pure cutout") || f.contains("no card")) st = st.copy(pureCutoutMode = true)
        if (f.contains("no mountain") || f.contains("remove mountain") || f.contains("no diorama") || f.contains("no tree") || f.contains("clean desk")) st = st.copy(paperDioramaPreset = "NONE", pureCutoutMode = true)
        if (f.contains("quiet") || f.contains("calm") || f.contains("macro pause")) st = st.copy(quietMacroPause = true, paperDioramaPreset = "NONE")
        if (f.contains("mountain") || f.contains("forest")) st = st.copy(paperDioramaPreset = "MOUNTAINS_FOREST")
        if (f.contains("city") || f.contains("skyline")) st = st.copy(paperDioramaPreset = "CITY_SKYLINE")
        if (f.contains("ocean") || f.contains("wave")) st = st.copy(paperDioramaPreset = "OCEAN_WAVES")
        if (f.contains("cloud") || f.contains("sunburst")) st = st.copy(paperDioramaPreset = "CLOUDS_SUNBURST")
        if (f.contains("isometric") || f.contains("stack")) st = st.copy(isometricPaperStack = true)
        if (f.contains("cursor") || f.contains("ui card")) st = st.copy(paperUiCursorCard = true)
        if (f.contains("cinematic ae") || f.contains("after effects") || f.contains("alight motion") || f.contains("ae look") || f.contains("ae mode")) {
            st = st.copy(
                cinematicAeMode = true,
                aeForegroundBokeh = true,
                aeGlowingEditorialType = true,
                aeSubjectColorMatch = true,
                rackFocusDof = true,
                pureCutoutMode = true,
                polaroidPinboardString = false,
                stopMotionFps = 0
            )
        }
        if (f.contains("no ae") || f.contains("disable ae") || f.contains("paper collage")) {
            st = st.copy(cinematicAeMode = false, aeForegroundBokeh = false, aeGlowingEditorialType = false, aeSubjectColorMatch = false)
        }
        if (f.contains("bokeh") || f.contains("light leak")) st = st.copy(aeForegroundBokeh = !f.contains("no bokeh") && !f.contains("remove bokeh"))
        if (f.contains("glowing text") || f.contains("editorial text") || f.contains("behind text")) st = st.copy(aeGlowingEditorialType = !f.contains("no glowing"))
        if (f.contains("color match") || f.contains("blend subject") || f.contains("color grade")) st = st.copy(aeSubjectColorMatch = !f.contains("no color"))
        if (f.contains("shadowbox") || f.contains("tunnel")) st = st.copy(paperShadowboxTunnel = true)
        return st
    }
}
