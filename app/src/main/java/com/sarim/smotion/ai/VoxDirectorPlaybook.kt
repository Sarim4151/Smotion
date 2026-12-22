package com.sarim.smotion.ai

import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.CameraMotionPreset
import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmScenePayload
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.SceneStyleConfig
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
import com.sarim.smotion.model.VoxGraphicOverlay

/**
 * v16.0.0 Smotion Master Motion-Graphics Director Playbook (Multi-Hero Word-Visual Relay Edition).
 *
 * Powers both the local on-device LLM and the deterministic Script AI Director with:
 * - 6 Selectable Director Modes (Auto-Smart, Viral Shorts Hyper, Comic Action, Vox Deep-Dive,
 *   True Crime Noir, Cinematic AE 30fps Pro)
 * - 9 Whole-Script Domains + 14 Narrative Intents + 7-Stage Pacing & Intensity Arc
 * - 2-Scene Anti-Repetition Lookback Memory (zero back-to-back repeats or A-B-A-B ping-pong)
 * - Full 60-Overlay Domain-Gated Routing + 29 Foley/Comic SFX + 27 Transitions + 19 Motions
 * - Live 0-100 Playbook Quality Audit Engine with 6 Editorial Sub-Scores & Scene Blueprints
 */
object VoxDirectorPlaybook {

    enum class PlaybookDirectorMode(
        val key: String,
        val label: String,
        val badge: String,
        val summary: String
    ) {
        AUTO_SMART(
            key = "auto_smart",
            label = "Auto-Smart Adaptive",
            badge = "SMART AI",
            summary = "Auto-detects script genre (Comic, Science, History, Mystery, Tech, Finance, Myth) and adapts every rule."
        ),
        VIRAL_SHORTS_HYPER(
            key = "viral_shorts_hyper",
            label = "Viral Shorts Hyper",
            badge = "RETENTION",
            summary = "0-2s scroll-stopper hook, fast 2s pattern interrupts, bold power-word emphasis, mid-point re-hook portal & loop payoff."
        ),
        COMIC_ACTION_STORYTELLER(
            key = "comic_action",
            label = "Comic & Action Pro",
            badge = "COMICZ",
            summary = "Zero paper craft. Guided 3-panel camera pans, crisp hard/whip/flash cuts, comic speech bubbles, halftone & impact SFX."
        ),
        VOX_DEEP_DIVE(
            key = "vox_deep_dive",
            label = "Vox Editorial Deep-Dive",
            badge = "VOX CRAFT",
            summary = "Tactile paper-collage, archival broadsheets, map routes, timelines, academic citations & calm documentary breathing room."
        ),
        TRUE_CRIME_MYSTERY(
            key = "true_crime_mystery",
            label = "Mystery & Noir Dossier",
            badge = "NOIR",
            summary = "Red-string detective pinboard, redacted CIA tape reveals, magnifier loupe, pinhole tears & tense clock/heartbeat SFX."
        ),
        CINEMATIC_AE_PRO(
            key = "cinematic_ae_pro",
            label = "Cinematic AE 30fps",
            badge = "AE PRO",
            summary = "Smooth 30fps motion (0 stop-motion), 3-plane bokeh depth, rack-focus DOF, glowing behind-text & anamorphic light leaks."
        );

        companion object {
            fun fromKey(raw: String?): PlaybookDirectorMode =
                entries.firstOrNull {
                    it.key.equals(raw?.trim(), ignoreCase = true) ||
                        it.name.equals(raw?.trim(), ignoreCase = true)
                } ?: AUTO_SMART
        }
    }

    data class PlaybookAuditMetric(
        val label: String,
        val score: Int,
        val maxScore: Int,
        val detail: String
    )

    data class PlaybookSceneBlueprint(
        val sceneId: Int,
        val sceneIndex: Int,
        val headline: String,
        val linePreview: String,
        val pacingRole: ScriptSemanticDirector.PacingRole,
        val intensityScore: Int,
        val intentLabel: String,
        val durationSec: Float,
        val motionLabel: String,
        val cameraLabel: String,
        val transitionLabel: String,
        val overlayLabel: String,
        val sfxLabel: String,
        val emphasizedWords: String,
        val rationale: String,
        val hasMedia: Boolean
    )

    data class ContinuityWarning(
        val sceneIndex: Int,
        val title: String,
        val detail: String,
        val promptLock: String
    )

    data class YouTubeMetadataPack(
        val hookTitles: List<String>,
        val description: String,
        val tagsCsv: String,
        val domainLabel: String
    )

    data class PlaybookAuditReport(
        val totalScore: Int,
        val grade: String,
        val detectedDomain: ScriptSemanticDirector.ScriptDomain,
        val domainConfidence: Int,
        val eraHint: String,
        val keyEntities: List<String>,
        val timelineYears: List<String>,
        val allowsScienceDiagrams: Boolean,
        val metrics: List<PlaybookAuditMetric>,
        val findings: List<String>,
        val blueprints: List<PlaybookSceneBlueprint>,
        val continuityWarnings: List<ContinuityWarning> = emptyList()
    )

    val CRAFT_TRAINING_PROMPT: String = """
You are the Lead Motion Graphics Director for Smotion (v15.4.0 Master Playbook — Documentary, Science, Tech, Mystery & Comic Shorts).
Follow these strict editorial motion-graphics rules for EVERY scene:

0. VIRAL SHORTS & AUDIENCE-GROWTH RETENTION RULES (v15.4.0 Master Playbook):
   - 0-2s SCROLL-STOPPER HOOK (Scene 1): NEVER start with fade-from-black or crossfade. Open with instant visual impact ("torn_paper_slap", "paper_unfold_3d", or "pop_in") + "zoom_in" camera + crisp "dramatic_boom" / "paper_rip" (or "comic_punch_impact" for comics) + bold 2-5 word headline.
   - 2-SCENE ANTI-REPETITION MEMORY: NEVER repeat the same motion preset, transition, camera move, overlay, or SFX back-to-back AND avoid A-B-A-B ping-pong across 3 consecutive scenes.
   - 7-STAGE PACING ARC: Escalate energy from 0-3s Hook (9/10) -> Setup (5/10) -> Escalation (7/10) -> Mid-Point Re-Hook at 45-55% (9/10 with "torn_center_rip" or "paper_portal_zoom") -> Twist/Climax (10/10) -> Loopable Payoff Ending (8/10 with "zoom_out" or "static_lock").
   - STAGGERED PER-ASSET CHOREOGRAPHY (16 Presets): Set "assetAnimation" on EVERY main_subject and prop_overlay asset to one of: "SLAP_DOWN", "PEEL_SLIDE", "ELASTIC_POP", "STAMP_SLAM", "CARD_FLIP", "PENDULUM_SWING", "FLOAT_BREATHE", "ORBIT_SWAY", "IMPACT_SHAKE", "SPRING_DROP", "TORN_UNROLL", "ZOOM_WHIP", "TAPE_PEEL_CORNER", "HEARTBEAT_PULSE", "SPIRAL_SPIN_IN" (never duplicate inside the same scene; stagger props/GIFs 170-330ms after the hero).
   - CLEAN CLUTTER CAP: Keep 1 hero cutout + 1 animated prop/GIF + at most 1 editorial overlay and 2-3 complementary FX per scene so 9:16 mobile Shorts stay razor-sharp.
   - MYTH-BUSTING vs MYTHOLOGY: "that's a myth" / "debunked" / "was a lie" -> use "verdict_stamp_card" or "hypothesis_split" (NEVER Greek myth family trees unless deities like Zeus/Odin/Shiva are named).
   - RESEARCH PAPERS & STUDIES: Cite exact journals ("Source: Nature Communications", "Source: Psychological Science") and use "academic_paper_highlight".
   - CINEMATIC AE TRANSITIONS (zero flowers/petals): "ae_light_leak", "ae_radial_spin", "ae_whip_blur".

1. MOTION PRESET SELECTION (19 Presets — never repeat across consecutive scenes):
   - "pop_in": Opening hooks, surprising reveals, new objects or comic character entrances.
   - "ken_burns": Atmospheric documentary footage, cosmos, oceans, labs, historical archives, comic dramatic holds.
   - "slide_tape": Cause-and-effect steps, chronological timelines, taped archival photos, comparisons.
   - "tilt_wiggle": Playful curiosity beats, surprising facts, psychological quirks, everyday objects.
   - "paper_wipe": Big chapter shifts ("What" -> "If" -> "Why"), dramatic pivots, plot twists.
   - "collage_burst": Fast montages, lists of 3+ examples, escalating consequences, action hits.
   - "paper_unfold_3d" / "origami_diamond_fold": Geometric, architectural, tech, structural, or transformation beats.
   - "crumpled_paper_unfold": Mistakes, chaos, collapsed plans, scrapped ideas, or war.
   - "kraft_envelope_reveal": Letters, classified files, messages, discoveries, or sealed documents.
   - "popup_book_fold": Opening chapters, layered scenes, pop-up diorama reveals, or historical monuments.
   - "pull_tab_reveal": Pulling back a hidden fact, mechanical reveal, or surprise stat.
   - "ink_bleed_reveal": Dark history, mystery, ink/art/liquid origin stories.
   - "grid_shatter_3d": Explosive plot twists, shattered myths, or sudden shocks.

2. GRAPHIC OVERLAY SELECTION (60 Overlays — strictly domain-gated):
   - Documentary / Science: "hypothesis_split", "world_map_route", "geo_flight_path", "timeline_eras", "formula_blackboard", "stat_counter", "bar_chart", "data_line_chart", "data_donut_chart", "scale_magnitude_ruler", "anatomy_callout_pointers", "academic_paper_highlight", "newspaper_quote", "verdict_stamp_card", "kinetic_highlight", "callout_arrow", "highlight_circle".
   - Tech / Finance / Social: "typing_code_terminal", "device_mockup_cursor", "finance_candlestick_ticker", "social_post_card", "chat_bubble_thread", "before_after_wipe", "whiteboard_flowchart".
   - Mystery / True Crime: "redaction_censor", "red_string_board", "magnifier_loupe", "claim_vs_evidence_matrix", "archival_quote_waveform".
   - Comics / Superheroes: "comic_speech_bubble", "comic_sfx_onomatopoeia", "vs_split_screen", "superhero_power_grid", "comic_vs_movie_card", "hero_alignment_card", "multiverse_branch_map".

3. DOCUMENTARY SOURCE CITATION & SFX CUE:
   - "sourceCitation": Crisp editorial footer ("Source: NASA / JPL", "Source: Nature Physics", or comic issue credit "Comic: Spidey (2016) #4"). Leave "" if conversational.
   - "sfxCue": "paper_rip", "camera_shutter", "typewriter_ding", "sci_fi_ping", "chalk_scratch", "dramatic_boom", "clock_ticking", "heartbeat_tense", "whoosh_fast", "glitch_static", "reveal_chord", "comic_punch_impact", "laser_repulsor_blast", "comic_page_snap", or "auto".

4. FULL SURROUNDINGS AWARENESS (3-LAYER RULE):
   Every scene MUST define 3 explicit layers:
   - "background": Environment / lab / cosmos / city / archival backdrop.
   - "main_subject": Central hero cutout or panel art.
   - "prop_overlay": Secondary reaction GIF, diagram arrow, or accent prop.

5. COMIC STORYTELLER MODE (@comiczyt STYLE — STRICT NO PAPER STYLE):
   Whenever the script is a comic book, superhero, vigilante, or manga story:
   - DO NOT use Paper Style, torn-paper transitions, masking tape, wax seals, or paper-fold animations.
   - Set "guidedComicPanelPan": true on every scene so the multi-panel camera glides across 3 shots per comic page.
   - Use crisp comic cuts ("hard_cut", "whip_pan", "flash_white") and motion-comic animations ("ken_burns", "pop_in", "collage_burst").
   - Pair fight/twist beats with comic SFX ("comic_punch_impact", "laser_repulsor_blast", "dramatic_boom", "comic_page_snap") and action assetAnimation ("STAMP_SLAM", "ZOOM_WHIP", "IMPACT_SHAKE", "ELASTIC_POP").
   - Keep visual continuity faithful to the story beat (e.g., civilian/origin scenes stay civilian until the suit reveal beat).
""".trimIndent()

    private val numberRegex = Regex("""(\d[\d,\.]*\s*(?:%|percent|billion|million|trillion|thousand|km/h|km/s|km|miles|years|°C|°F|K|x|times|kg|tons|Hz|GHz)?)""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""")

    fun inferGraphicOverlay(
        line: String,
        sceneIndex: Int = 0,
        scriptDomain: ScriptSemanticDirector.ScriptDomain? = null
    ): Pair<String, String> {
        val l = line.lowercase()
        val isComic = scriptDomain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO

        // Strict Comic Domain Routing (never leaks academic papers, formulas, or myth trees into comic scripts)
        if (isComic) {
            return when {
                l.contains("multiverse") || l.contains("timeline branch") || l.contains("alternate universe") ->
                    VoxGraphicOverlay.MULTIVERSE_BRANCH_MAP.key to line.trim().take(32).uppercase()
                (l.contains("movie") || l.contains("mcu") || l.contains("film")) && (l.contains("comic") || l.contains("different") || l.contains("changed")) ->
                    VoxGraphicOverlay.COMIC_VS_MOVIE_CARD.key to "COMICS|MOVIES"
                l.contains("power level") || l.contains("stronger than") || l.contains("abilities") || l.contains("stats") ->
                    VoxGraphicOverlay.SUPERHERO_POWER_GRID.key to line.trim().take(28).uppercase()
                l.contains(" versus ") || l.contains(" vs ") || l.contains("showdown") ->
                    VoxGraphicOverlay.VS_SPLIT_SCREEN.key to line.trim().take(32).uppercase()
                l.contains("anti-hero") || l.contains("alignment") || (l.contains("hero") && l.contains("villain")) ->
                    VoxGraphicOverlay.HERO_ALIGNMENT_CARD.key to line.trim().take(28).uppercase()
                l.contains("punch") || l.contains("slam") || l.contains("smash") || l.contains("exploded") || l.contains("pow") || l.contains("bam") ->
                    VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA.key to "BAM! " + line.trim().take(16).uppercase()
                line.contains("\"") || line.contains("“") ->
                    VoxGraphicOverlay.COMIC_SPEECH_BUBBLE.key to line.trim().take(58)
                else -> VoxGraphicOverlay.NONE.key to ""
            }
        }

        return when {
            l.contains(" versus ") || l.contains(" vs ") ->
                VoxGraphicOverlay.VS_SPLIT_SCREEN.key to line.trim().take(32).uppercase()
            l.contains("before and after") || (l.contains("before") && l.contains("after")) ->
                VoxGraphicOverlay.BEFORE_AFTER_WIPE.key to "BEFORE|AFTER"
            (l.contains("three theories") || l.contains("theories:") || line.count { it == '?' } >= 2 || (l.contains(" or ") && l.endsWith("?"))) ->
                VoxGraphicOverlay.CINEMA_THEORY_CARDS.key to line.trim()
            Regex("""\bno\s+\w+.*\bno\s+\w+""", RegexOption.IGNORE_CASE).containsMatchIn(line) ->
                VoxGraphicOverlay.CINEMA_DASH_BULLETS.key to line.trim()
            l.contains("tweet") || l.contains("reddit") || l.contains("viral post") || l.contains("posted online") || l.contains("social media") ->
                VoxGraphicOverlay.SOCIAL_POST_CARD.key to line.trim().take(56)
            l.contains("text message") || l.contains("dm ") || l.contains("texted") || l.contains("chat message") || l.contains("whatsapp") ->
                VoxGraphicOverlay.CHAT_BUBBLE_THREAD.key to line.trim().take(56)
            l.contains("code") || l.contains("algorithm") || l.contains("terminal") || l.contains("hacked") || l.contains("script ran") || l.contains("python") ->
                VoxGraphicOverlay.TYPING_CODE_TERMINAL.key to line.trim().take(48)
            l.contains("stock") || l.contains("revenue") || l.contains("market cap") || l.contains("valuation") || l.contains("crypto") || l.contains("wall street") || l.contains("inflation") ->
                VoxGraphicOverlay.FINANCE_CANDLESTICK_TICKER.key to line.trim().take(36).uppercase()
            l.contains("website") || l.contains("app ") || l.contains("browser") || l.contains("clicked") || l.contains("dashboard") ->
                VoxGraphicOverlay.DEVICE_MOCKUP_CURSOR.key to line.trim().take(38)
            l.contains("redacted") || l.contains("classified") || l.contains("declassified") || l.contains("cia file") || l.contains("censored") ->
                VoxGraphicOverlay.REDACTION_CENSOR.key to line.trim().take(40).uppercase()
            l.contains("conspiracy") || l.contains("connected") || l.contains("suspects") || l.contains("case file") || l.contains("detective") ->
                VoxGraphicOverlay.RED_STRING_BOARD.key to line.trim().take(36).uppercase()
            l.contains("claim") && (l.contains("evidence") || l.contains("proof") || l.contains("fact")) ->
                VoxGraphicOverlay.CLAIM_VS_EVIDENCE_MATRIX.key to "CLAIM|EVIDENCE"
            l.contains("step 1") || l.contains("workflow") || l.contains("pipeline") || l.contains("process works") ->
                VoxGraphicOverlay.WHITEBOARD_FLOWCHART.key to line.trim().take(42)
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
            l.contains("anatomy") || l.contains("organ") || l.contains("cortex") || l.contains("artery") || l.contains("muscle") ->
                VoxGraphicOverlay.ANATOMY_CALLOUT_POINTERS.key to line.trim().take(34).uppercase()
            l.contains("flight") || l.contains("flew") || l.contains("airline") || l.contains("launch") || l.contains("trajectory") ->
                VoxGraphicOverlay.GEO_FLIGHT_PATH.key to line.trim().take(34)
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
                l.contains("is a lie") || l.contains("debunked") || l.contains("myth busted") || l.contains("hoax") ->
                VoxGraphicOverlay.VERDICT_STAMP_CARD.key to "MYTH BUSTED"
            l.contains("nature communications") || l.contains("peer-reviewed") || l.contains("research paper") ||
                l.contains("brain-scan") || l.contains("scan study") || l.contains("journal") ->
                VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT.key to line.trim().take(42)
            (l.contains("eras") || l.contains("stages") || l.contains("phases") || Regex("\\bage\\s+\\d{1,2}\\b").findAll(l).count() >= 2) -> {
                val nums = Regex("\\b(\\d{1,2})\\b").findAll(l).map { "AGE ${it.groupValues[1]}" }.distinct().take(3).toList()
                val tl = if (nums.size >= 2) nums.joinToString("|") else "STAGE 1|STAGE 2|STAGE 3"
                VoxGraphicOverlay.TIMELINE_ERAS.key to tl
            }
            l.contains("study") || l.contains("researchers") || l.contains("scientists") ||
                l.contains("said") || l.contains("report") || line.contains("\"") ->
                VoxGraphicOverlay.NEWSPAPER_QUOTE.key to line.trim().take(48)
            l.contains("skyrocketed") || l.contains("exponential") || l.contains("over time") || l.contains("trend") ->
                VoxGraphicOverlay.DATA_LINE_CHART.key to "START:15|MID:48|PEAK:96"
            l.contains("share of") || l.contains("majority") || l.contains("out of 10") || l.contains("breakdown") ->
                VoxGraphicOverlay.DATA_DONUT_CHART.key to "PRIMARY:72|OTHER:28"
            l.contains("more than") || l.contains("compared") || l.contains("double") ||
                l.contains("triple") || l.contains("faster") || l.contains("grew") || l.contains("ratio") ->
                VoxGraphicOverlay.BAR_CHART.key to "BEFORE:35|AFTER:92"
            l.contains("times larger") || l.contains("size of") || l.contains("scale of") || l.contains("light years") ->
                VoxGraphicOverlay.SCALE_MAGNITUDE_RULER.key to line.trim().take(34).uppercase()
            numberRegex.findAll(line).any { m ->
                !m.value.trim().replace(",", "").matches(Regex("^(1[0-9]{3}|20[0-2][0-9])$"))
            } -> {
                val stat = numberRegex.findAll(line).first { m ->
                    !m.value.trim().replace(",", "").matches(Regex("^(1[0-9]{3}|20[0-2][0-9])$"))
                }.value.trim()
                VoxGraphicOverlay.STAT_COUNTER.key to stat
            }
            l.contains("zeus") || l.contains("odin") || l.contains("shiva") || l.contains("mythology") ||
                l.contains("gods") || l.contains("pantheon") || l.contains("poseidon") || l.contains("hades") ->
                VoxGraphicOverlay.MYTH_FAMILY_TREE.key to line.trim().take(28).uppercase()
            l.contains("prophecy") || l.contains("oracle") || l.contains("ancient scroll") || l.contains("curse") ->
                VoxGraphicOverlay.PROPHECY_SCROLL_REVEAL.key to line.trim().take(36)
            l.contains("constellation") || l.contains("zodiac") || l.contains("star myth") ->
                VoxGraphicOverlay.MYTH_CONSTELLATION_SKY.key to line.trim().take(28).uppercase()
            l.contains("underworld") || l.contains("tartarus") || l.contains("valhalla") || l.contains("olympus") ->
                VoxGraphicOverlay.MYTH_REALMS_MAP.key to line.trim().take(28).uppercase()
            l.contains("superhero") || l.contains("comic") || l.contains("villain") || l.contains("multiverse") || l.contains("manga") ->
                VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA.key to "POW! " + line.trim().take(18).uppercase()
            l.contains("paper") ->
                VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT.key to line.trim().take(38)
            l.contains("scientist") || l.contains("einstein") || l.contains("newton") || l.contains("tesla") || l.contains("darwin") ->
                VoxGraphicOverlay.SCIENTIST_BIO_DOSSIER.key to line.trim().take(28)
            l.contains("verdict") || l.contains("debunked") || l.contains("confirmed") || l.contains("myth busted") ->
                VoxGraphicOverlay.VERDICT_STAMP_CARD.key to "VERDICT"
            l.contains("why ") || l.endsWith("?") ->
                VoxGraphicOverlay.KINETIC_HIGHLIGHT.key to line.trim().take(42).uppercase()
            l.contains("inside") || l.contains("works") || l.contains("because") || l.contains("triggers") || l.contains("causes") ->
                VoxGraphicOverlay.CALLOUT_ARROW.key to "KEY MECHANISM"
            else -> VoxGraphicOverlay.NONE.key to ""
        }
    }

    fun inferSourceCitation(
        line: String,
        overlayKey: String,
        scriptDomain: ScriptSemanticDirector.ScriptDomain? = null
    ): String {
        if (scriptDomain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO) {
            val issueMatch = Regex("""([A-Z][A-Za-z0-9\s\-]{2,24}\s*#\d+)""").find(line)?.groupValues?.get(1)
            return if (issueMatch != null) "Comic: $issueMatch" else ""
        }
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
            l.contains("sec ") || l.contains("earnings") || l.contains("wall street") || l.contains("gdp") || l.contains("inflation") ->
                "Source: Financial & Economic Filing"
            l.contains("history") || l.contains("ancient") || l.contains("century") || l.contains("war") ->
                "Source: Historical Archive"
            l.contains("study") || l.contains("research") || l.contains("scientists") || overlayKey == VoxGraphicOverlay.NEWSPAPER_QUOTE.key ->
                "Source: Peer-Reviewed Study"
            overlayKey == VoxGraphicOverlay.FORMULA_BLACKBOARD.key ->
                "Source: Theoretical Physics Reference"
            else -> ""
        }
    }

    fun inferSfxCue(
        overlayKey: String,
        animationKey: String,
        index: Int,
        line: String = "",
        scriptDomain: ScriptSemanticDirector.ScriptDomain? = null,
        lastSfx: String = ""
    ): String {
        val l = line.lowercase()
        val raw = when {
            l.contains("thunder") || l.contains("lightning") || l.contains("zeus") -> SceneSfxCue.THUNDERBOLT_CRACK.key
            l.contains("war horn") || l.contains("battle") || l.contains("sparta") || l.contains("viking") -> SceneSfxCue.ANCIENT_WAR_HORN.key
            l.contains("temple") || l.contains("sacred") || l.contains("shiva") || l.contains("monk") -> SceneSfxCue.TEMPLE_GONG.key
            l.contains("underworld") || l.contains("tartarus") || l.contains("abyss") -> SceneSfxCue.UNDERWORLD_DRONE.key
            l.contains("punch") || l.contains("smash") || l.contains("slammed") || overlayKey == VoxGraphicOverlay.COMIC_SFX_ONOMATOPOEIA.key -> SceneSfxCue.COMIC_PUNCH_IMPACT.key
            l.contains("laser") || l.contains("beam") || l.contains("repulsor") || l.contains("spider-sense") -> SceneSfxCue.LASER_REPULSOR_BLAST.key
            l.contains("power up") || l.contains("super saiyan") || l.contains("transform") -> SceneSfxCue.ENERGY_POWERUP_CHARGE.key
            l.contains("hacked") || l.contains("glitch") || l.contains("corrupted") || overlayKey == VoxGraphicOverlay.TYPING_CODE_TERMINAL.key -> SceneSfxCue.GLITCH_STATIC.key
            l.contains("countdown") || l.contains("seconds left") || l.contains("waiting") || l.contains("ticking") -> SceneSfxCue.CLOCK_TICKING.key
            l.contains("heartbeat") || l.contains("terrified") || l.contains("stalked") || l.contains("suspense") -> SceneSfxCue.HEARTBEAT_TENSE.key
            l.contains("turns out") || l.contains("plot twist") || l.contains("revealed") -> SceneSfxCue.REVEAL_CHORD.key
            index == 0 && (l.contains("myth") || l.contains("lie") || l.contains("wrong") || l.contains("shock") || l.contains("never")) -> SceneSfxCue.DRAMATIC_BOOM.key
            overlayKey == VoxGraphicOverlay.VERDICT_STAMP_CARD.key -> SceneSfxCue.DRAMATIC_BOOM.key
            overlayKey == VoxGraphicOverlay.ACADEMIC_PAPER_HIGHLIGHT.key || l.contains("nature communications") || l.contains("journal") -> SceneSfxCue.TYPEWRITER_DING.key
            overlayKey == VoxGraphicOverlay.STAT_COUNTER.key || l.contains("scan") || l.contains("brain") || l.contains("quantum") -> SceneSfxCue.SCI_FI_PING.key
            scriptDomain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO -> SceneSfxCue.COMIC_PAGE_SNAP.key
            animationKey == MotionPreset.TORN_PAPER_SLAP_DOWN.key || animationKey == MotionPreset.PAPER_WIPE.key -> SceneSfxCue.PAPER_RIP.key
            else -> SceneSfxCue.AUTO.key
        }
        return if (raw != SceneSfxCue.AUTO.key && raw == lastSfx) {
            if (scriptDomain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO) SceneSfxCue.WHOOSH_FAST.key
            else SceneSfxCue.AUTO.key
        } else raw
    }

    /**
     * v15.4.0 Audience-Growth Power Word Extractor: picks 2-3 high-retention words per line
     * across Documentary, Science, Comic, Mystery, Tech, and Finance scripts.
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
            "deadly", "impossible", "hidden", "proven", "instant", "betrayed", "vanished",
            "destroyed", "shattered", "twist", "redacted", "classified", "illegal", "banned"
        )
        val powerTerms = setOf(
            "brain", "study", "paper", "journal", "science", "rewires", "peaks",
            "billion", "million", "trillion", "thousand", "percent", "first", "last", "only",
            "ancient", "future", "eras", "stages", "ages", "vigilante", "villain", "hero",
            "multiverse", "algorithm", "quantum", "gravity", "black", "money", "empire"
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
     * v15.4.0 Per-Asset Animation Choreographer: selects a distinct animation per asset
     * based on role, media kind (GIF vs cutout), script energy, and scene position.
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
            combined.contains("punch") || combined.contains("slam") || combined.contains("explode") || combined.contains("shatter") ->
                if (role == AssetRole.PROP_OVERLAY) "IMPACT_SHAKE" else "STAMP_SLAM"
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
            combined.contains("shock") || combined.contains("fast") || combined.contains("suddenly") ->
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

    fun inferTransitionType(
        line: String,
        boardSurface: String,
        index: Int,
        lastTransition: String,
        recentTransitions: List<String> = emptyList()
    ): String {
        val l = line.lowercase()
        val words = l.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        fun hasWord(w: String) = w in words || "${w}s" in words
        val raw = when {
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
            l.contains("truth") || l.contains("reveal") || l.contains("vanished") || l.contains("mystery") -> SceneTransitionType.TORN_PAPER_CENTER_RIP.key
            l.contains("first") || l.contains("second") || l.contains("third") || l.contains("theory") || l.contains("step") -> SceneTransitionType.TORN_PAPER_STRIPS.key
            l.contains("chaos") || l.contains("collapse") || l.contains("broken") || l.contains("destroyed") || hasWord("war") -> SceneTransitionType.TORN_PAPER_CRUMPLE.key
            l.contains("evidence") || l.contains("clue") || l.contains("file") || l.contains("classified") -> SceneTransitionType.TORN_PAPER_TAPE_UNPEEL.key
            l.contains("peered") || l.contains("discovered") -> SceneTransitionType.TORN_PAPER_PINHOLE_TEAR.key
            l.contains("however") || l.contains("meanwhile") || l.contains("next") || l.contains("journey") || l.contains("map") -> SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR.key
            l.contains("dark") || l.contains("death") || l.contains("abyss") || l.contains("night") -> SceneTransitionType.DIP_TO_BLACK.key
            else -> {
                val cycle = listOf(
                    SceneTransitionType.TORN_PAPER_CENTER_RIP.key,
                    SceneTransitionType.TORN_PAPER_COLLAGE_BURST.key,
                    SceneTransitionType.TORN_PAPER_STRIPS.key,
                    SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR.key,
                    SceneTransitionType.TORN_PAPER_VERTICAL_RIP.key,
                    SceneTransitionType.TORN_PAPER_PAGE_PEEL.key,
                    SceneTransitionType.TORN_PAPER_QUAD_SHUTTER.key,
                    SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED.key,
                    SceneTransitionType.TORN_PAPER_PINHOLE_TEAR.key,
                    SceneTransitionType.PAPER_WIPE.key
                )
                cycle[index % cycle.size]
            }
        }
        val avoid = (recentTransitions.takeLast(2) + lastTransition).filter { it.isNotBlank() }.toSet()
        if (raw !in avoid || raw == SceneTransitionType.HARD_CUT.key) return raw
        val fallbacks = listOf(
            SceneTransitionType.TORN_PAPER_CENTER_RIP.key,
            SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR.key,
            SceneTransitionType.PAPER_PORTAL_ZOOM.key,
            SceneTransitionType.TORN_PAPER_STRIPS.key,
            SceneTransitionType.TORN_PAPER_PAGE_PEEL.key,
            SceneTransitionType.PAPER_WIPE.key
        )
        return fallbacks.firstOrNull { it !in avoid } ?: SceneTransitionType.PAPER_WIPE.key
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
        VoxGraphicOverlay.CALLOUT_ARROW.key,
        VoxGraphicOverlay.TYPING_CODE_TERMINAL.key,
        VoxGraphicOverlay.FINANCE_CANDLESTICK_TICKER.key
    )

    fun inferCameraMotion(
        line: String,
        index: Int,
        lastMotion: String,
        overlay: String = "none",
        boardSurface: String = "none",
        scienceDiagram: String = "none",
        recentMotions: List<String> = emptyList()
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
                CameraMotionPreset.ZOOM_IN.key,
                CameraMotionPreset.PAN_LEFT_RIGHT.key,
                CameraMotionPreset.ZOOM_OUT.key,
                CameraMotionPreset.PAN_RIGHT_LEFT.key,
                CameraMotionPreset.STATIC_LOCK.key
            )[index % 5]
        }
        val avoid = (recentMotions.takeLast(2) + lastMotion).filter { it.isNotBlank() }.toSet()
        if (raw !in avoid) return raw
        val camPool = listOf(
            CameraMotionPreset.ZOOM_IN.key,
            CameraMotionPreset.PAN_LEFT_RIGHT.key,
            CameraMotionPreset.ZOOM_OUT.key,
            CameraMotionPreset.PAN_RIGHT_LEFT.key,
            CameraMotionPreset.STATIC_LOCK.key
        )
        return camPool.firstOrNull { it !in avoid } ?: CameraMotionPreset.ZOOM_IN.key
    }

    fun pickBestAnimationForLine(
        line: String,
        index: Int,
        scriptDomain: ScriptSemanticDirector.ScriptDomain? = null,
        lastAnimation: String = "",
        recentAnimations: List<String> = emptyList()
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
                        MotionPreset.INK_BLEED_REVEAL.key,
                        MotionPreset.TORN_PAPER_SLAP_DOWN.key
                    )
                    ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE -> listOf(
                        MotionPreset.POPUP_BOOK_FOLD.key,
                        MotionPreset.INK_BLEED_REVEAL.key,
                        MotionPreset.PAPER_UNFOLD_3D.key,
                        MotionPreset.KEN_BURNS.key
                    )
                    ScriptSemanticDirector.ScriptDomain.TECH_AI_STARTUP,
                    ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE,
                    ScriptSemanticDirector.ScriptDomain.PSYCHOLOGY_MIND -> listOf(
                        MotionPreset.ORIGAMI_DIAMOND_FOLD.key,
                        MotionPreset.PULL_TAB_REVEAL.key,
                        MotionPreset.PAPER_UNFOLD_3D.key,
                        MotionPreset.SLIDE_TAPE.key,
                        MotionPreset.POP_IN.key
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
        val avoid = (recentAnimations.takeLast(2) + lastAnimation).filter { it.isNotBlank() }.toSet()
        if (chosen !in avoid) return chosen
        val fallbacks = listOf(
            MotionPreset.PAPER_UNFOLD_3D.key,
            MotionPreset.PULL_TAB_REVEAL.key,
            MotionPreset.TORN_PAPER_SLAP_DOWN.key,
            MotionPreset.ORIGAMI_DIAMOND_FOLD.key,
            MotionPreset.SLIDE_TAPE.key,
            MotionPreset.POP_IN.key,
            MotionPreset.POPUP_BOOK_FOLD.key,
            MotionPreset.KEN_BURNS.key
        )
        return fallbacks.firstOrNull { it !in avoid } ?: chosen
    }

    fun inferExpertSurroundings(line: String): String {
        val words = line.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).toSet()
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
            has("ai") || has("code") || has("startup") || has("software") || has("hacker") ->
                "Dark editorial tech studio backdrop with glass grid and crisp rim lighting"
            has("comic") || has("superhero") || has("vigilante") || has("gotham") || has("villain") ->
                "Dramatic inked comic skyline at dusk with bold halftone shadows"
            else -> "Tactile documentary studio paper desk with soft editorial lighting"
        }
    }

    fun inferExpertAssets(line: String, headline: String): List<LlmAssetPayload> {
        val surroundings = inferExpertSurroundings(line)
        val cleanSubject = headline.ifBlank { line.take(36) }
        val stop = setOf(
            "the", "and", "for", "with", "that", "this", "from", "into", "your", "their", "about",
            "what", "when", "where", "which", "would", "could", "should", "have", "been", "being",
            "just", "than", "then", "they", "them", "there", "here", "only", "very", "more", "most",
            "even", "also", "like", "make", "made", "does", "dont", "cant", "will", "were", "because"
        )
        val words = line.replace(Regex("[^A-Za-z0-9\\s'-]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        val contentWords = words.filter { it.length >= 3 && it.lowercase() !in stop }

        // v16.0.0 Multi-Hero Word-Visual Relay: generate 2-4 visual hero beats according to scene length
        // so spoken concepts are visualized as full Hero illustrations instead of text-only props.
        val heroBeatCount = when {
            contentWords.size >= 9 -> 4
            contentWords.size >= 6 -> 3
            contentWords.size >= 3 -> 2
            else -> 1
        }
        val chunkSize = (words.size.toFloat() / heroBeatCount).coerceAtLeast(1f)
        val assets = mutableListOf(
            LlmAssetPayload(
                role = "background",
                promptToUser = "Background for '$cleanSubject': $surroundings",
                mediaHint = "photo or video clip"
            )
        )
        for (h in 0 until heroBeatCount) {
            val startIdx = (h * chunkSize).toInt().coerceIn(0, words.lastIndex.coerceAtLeast(0))
            val endIdx = (((h + 1) * chunkSize).toInt()).coerceIn(startIdx + 1, words.size.coerceAtLeast(1))
            val phrase = if (words.isNotEmpty()) words.subList(startIdx, endIdx).joinToString(" ").take(44) else cleanSubject
            assets.add(
                LlmAssetPayload(
                    role = "main_subject",
                    promptToUser = if (heroBeatCount == 1) {
                        "Main hero visual for '$cleanSubject'"
                    } else {
                        "Hero ${h + 1} visual for: $phrase"
                    },
                    mediaHint = "illustrated PNG cutout or photo"
                )
            )
        }
        assets.add(
            LlmAssetPayload(
                role = "prop_overlay",
                promptToUser = "Optional accent icon or reaction GIF for '$cleanSubject'",
                mediaHint = "motion GIF or sticker"
            )
        )
        return assets
    }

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

    fun applyCraftPolish(
        scenes: List<LlmScenePayload>,
        allowsScienceDiagrams: Boolean = false,
        respectExplicitNone: Boolean = false
    ): List<LlmScenePayload> {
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
        val wholeProfile = ScriptSemanticDirector.analyzeWholeScript(scenes.joinToString(" ") { it.line })
        val isComic = wholeProfile.domain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO
        val recentAnims = mutableListOf<String>()
        val recentTrs = mutableListOf<String>()
        val recentCams = mutableListOf<String>()
        var lastOverlay = ""
        var lastDiagram = ""
        var lastBoard = ""
        var lastSfx = ""

        return scenes.mapIndexed { idx, s ->
            var anim = s.animation.trim().lowercase()
            if (isComic) {
                val comicPool = listOf(MotionPreset.KEN_BURNS.key, MotionPreset.POP_IN.key, MotionPreset.COLLAGE_BURST.key)
                if (anim !in comicPool || anim == recentAnims.lastOrNull()) {
                    anim = comicPool.firstOrNull { it != recentAnims.lastOrNull() } ?: MotionPreset.KEN_BURNS.key
                }
            } else {
                if (anim !in validPaperMotions) {
                    anim = pickBestAnimationForLine(s.line, idx, wholeProfile.domain, recentAnims.lastOrNull().orEmpty(), recentAnims)
                }
                if (anim in recentAnims.takeLast(2)) {
                    anim = rotation.firstOrNull { it !in recentAnims.takeLast(2) } ?: rotation[idx % rotation.size]
                }
            }
            recentAnims.add(anim)

            var overlay = s.graphicOverlay.trim().lowercase()
            var callout = s.graphicCalloutText.trim()
            if (!respectExplicitNone && (overlay.isEmpty() || overlay == "none")) {
                val (inferredOverlay, inferredCallout) = inferGraphicOverlay(s.line, idx, wholeProfile.domain)
                if (allowsScienceDiagrams || inferredOverlay !in listOf("formula_blackboard", "academic_paper_highlight")) {
                    overlay = inferredOverlay
                    if (callout.isEmpty()) callout = inferredCallout
                }
            }
            if (callout.isEmpty() && overlay != "none") {
                callout = inferGraphicOverlay(s.line, idx, wholeProfile.domain).second.ifEmpty { s.headline.take(24) }
            }

            val (rawBoard, rawBoardLines) = if (allowsScienceDiagrams && !respectExplicitNone && !isComic) inferBoardWriting(s.line) else (BoardSurface.NONE.key to emptyList())
            var boardSurface = if (s.boardSurface.isNotBlank() && s.boardSurface != "none" && !isComic) s.boardSurface else rawBoard
            var boardLines = if (s.boardLines.isNotEmpty() && !isComic) s.boardLines else rawBoardLines
            if (!allowsScienceDiagrams && boardSurface in listOf(BoardSurface.GREEN_BLACKBOARD.key, BoardSurface.LAB_WHITEBOARD.key, BoardSurface.BLUEPRINT_GRID.key)) {
                boardSurface = BoardSurface.NONE.key
                boardLines = emptyList()
            }
            var diagram = when {
                !allowsScienceDiagrams || isComic -> ScienceDiagramType.NONE.key
                s.scienceDiagram.isNotBlank() && s.scienceDiagram != "none" -> s.scienceDiagram
                !respectExplicitNone -> inferScienceDiagram(s.line)
                else -> ScienceDiagramType.NONE.key
            }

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
            val citation = s.sourceCitation.ifBlank { inferSourceCitation(s.line, overlay, wholeProfile.domain) }
            val sfx = if (s.sfxCue.isBlank() || s.sfxCue == "auto") {
                inferSfxCue(overlay, anim, idx, s.line, wholeProfile.domain, lastSfx)
            } else s.sfxCue
            lastSfx = sfx

            val transition = if (isComic) {
                val comicTrs = listOf(SceneTransitionType.HARD_CUT.key, SceneTransitionType.WHIP_PAN_SLIDE.key, SceneTransitionType.FLASH_WHITE.key)
                if (idx == 0) SceneTransitionType.HARD_CUT.key else comicTrs[idx % comicTrs.size]
            } else if (s.transitionType.isBlank() || s.transitionType == "paper_wipe" || (idx == 0 && s.transitionType == "crossfade")) {
                inferTransitionType(s.line, boardSurface, idx, recentTrs.lastOrNull().orEmpty(), recentTrs)
            } else s.transitionType
            recentTrs.add(transition)

            val camMotion = if (s.cameraMotion.isBlank() || s.cameraMotion == "zoom_in") {
                inferCameraMotion(s.line, idx, recentCams.lastOrNull().orEmpty(), overlay, boardSurface, diagram, recentCams)
            } else s.cameraMotion
            recentCams.add(camMotion)

            val note = s.techniqueNote.ifBlank {
                "Playbook v15.4 (${wholeProfile.domain.label}): ${anim.replace('_', ' ')} ($transition / $camMotion) with ${
                    when {
                        boardSurface != "none" -> "live $boardSurface writing"
                        diagram != "none" -> "animated $diagram diagram"
                        overlay != "none" -> overlay.replace('_', ' ')
                        else -> "clean visual focus"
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
                showActBumper = false,
                transitionType = transition,
                cameraMotion = camMotion,
                guidedComicPanelPan = if (isComic) true else s.guidedComicPanelPan,
                techniqueNote = note,
                assets = animatedLlmAssets
            )
        }
    }

    /**
     * v15.4.0 Topic & Script-Aware Paper / Comic / Tech Director (100% deterministic).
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
        val isTechDomain = scriptDomain == ScriptSemanticDirector.ScriptDomain.TECH_AI_STARTUP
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
        val isTechOrUi = isTechDomain || hasWord("app") || text.contains("software") || hasWord("saas") ||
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
            stopMotionFps = if (isTechDomain) 0 else if (isChaosOrWar || isNature || isOpeningHook) 10 else 12,
            highlightSweep = text.contains("percent") || text.contains("%") || text.contains("important") || text.contains("fact") || text.contains("key"),
            scribbleCallout = false,
            dashedConnector = text.contains("connect") || text.contains("between") || text.contains("versus") || hasWord("vs"),
            ransomNoteHeadline = isOpeningHook || isChaosOrWar,
            maskedWipeHeadline = !isOpeningHook && !isChaosOrWar && (isTechOrUi || isArchitecture),
            halftoneFilmFinish = isMystery || isChaosOrWar || text.contains("history") || Regex("\\b(18|19)\\d{2}\\b").containsMatchIn(text),
            paperDioramaPreset = diorama,
            cutoutAmbientProp = ambientProp,
            textBehindSubject = isOpeningHook || text.contains("giant") || text.contains("massive") || text.contains("power"),
            magnifyingGlassLoupe = false,
            paperUiCursorCard = isTechOrUi,
            isometricPaperStack = isArchitecture || isTechOrUi || (isScienceDomain && text.contains("model")),
            hoverFloorShadow = isQuietPause || isOcean || (!isMystery && !isTechOrUi),
            quietMacroPause = isQuietPause,
            paperShadowboxTunnel = isMystery && sceneIndex > 0,
            stopMotionPaperCycle = !isQuietPause && !isTechDomain,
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
     * v15.4.0 Master Whole-Timeline Playbook Director:
     * Combines ScriptSemanticDirector + PlaybookDirectorMode + 2-scene Anti-Repetition Memory +
     * 7-Stage Pacing Arc + Per-Asset Choreography + Clean Clutter Budget.
     */
    fun directEntireTimelineWithScriptAi(
        scenes: List<SceneBeat>,
        fullScript: String = "",
        directorMode: PlaybookDirectorMode = PlaybookDirectorMode.AUTO_SMART
    ): List<SceneBeat> {
        if (scenes.isEmpty()) return scenes
        val combinedScript = fullScript.ifBlank { scenes.joinToString(" ") { it.line } }
        val profile = ScriptSemanticDirector.analyzeWholeScript(combinedScript)

        val effectiveComic = directorMode == PlaybookDirectorMode.COMIC_ACTION_STORYTELLER ||
            (directorMode == PlaybookDirectorMode.AUTO_SMART && profile.domain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO)
        val effectiveAe = directorMode == PlaybookDirectorMode.CINEMATIC_AE_PRO
        val effectiveMystery = directorMode == PlaybookDirectorMode.TRUE_CRIME_MYSTERY
        val effectiveHyper = directorMode == PlaybookDirectorMode.VIRAL_SHORTS_HYPER
        val effectiveDomain = when (directorMode) {
            PlaybookDirectorMode.COMIC_ACTION_STORYTELLER -> ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO
            PlaybookDirectorMode.TRUE_CRIME_MYSTERY -> ScriptSemanticDirector.ScriptDomain.TRUE_CRIME
            else -> profile.domain
        }

        val recentAnims = mutableListOf<String>()
        val recentTrs = mutableListOf<String>()
        val recentCams = mutableListOf<String>()
        var lastSfx = ""

        return scenes.mapIndexed { idx, sc ->
            if (sc.graphicOverlay == VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                return@mapIndexed sc
            }

            val intent = ScriptSemanticDirector.classifySentenceIntent(sc.line, sc.line.lowercase(), idx, scenes.size, profile)
            val pacingRole = ScriptSemanticDirector.computePacingRole(idx, scenes.size, intent)
            val intensity = ScriptSemanticDirector.computeIntensityScore(sc.line, sc.line.lowercase(), intent, pacingRole)

            val hasCleanCutout = sc.assets.any { it.role != AssetRole.BACKGROUND && it.cutoutEdgeStyle == "CLEAN_ALPHA" }
            val hasCustomBg = sc.assets.any { it.role == AssetRole.BACKGROUND && it.importedUri != null && !it.skipped }

            val inferredStyle = inferPaperStyleForScript(
                line = sc.line,
                headline = sc.headline,
                overlayKey = sc.graphicOverlay.key,
                boardSurface = sc.boardSurface.key,
                sceneIndex = idx,
                totalScenes = scenes.size,
                scriptDomain = effectiveDomain
            )

            val useAeMode = effectiveAe || sc.style.cinematicAeMode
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
                paperDioramaPreset = if (hasCustomBg || effectiveComic) "NONE" else inferredStyle.paperDioramaPreset,
                pureCutoutMode = if (effectiveComic) false else if (hasCleanCutout || useAeMode) true else inferredStyle.pureCutoutMode,
                polaroidPinboardString = if (effectiveComic || hasCleanCutout || useAeMode) false else (effectiveMystery && idx % 2 == 1) || inferredStyle.polaroidPinboardString,
                magnifyingGlassLoupe = false,
                halftoneFilmFinish = if (effectiveComic) false else effectiveMystery || inferredStyle.halftoneFilmFinish,
                stopMotionFps = if (useAeMode || effectiveComic) 0 else inferredStyle.stopMotionFps,
                rackFocusDof = if (useAeMode) true else inferredStyle.rackFocusDof,
                cinematicAeMode = useAeMode,
                aeForegroundBokeh = if (effectiveAe) true else sc.style.aeForegroundBokeh,
                textBehindSubject = if (!sc.style.showHeadline) false else inferredStyle.textBehindSubject,
                maskedWipeHeadline = if (!sc.style.showHeadline) false else inferredStyle.maskedWipeHeadline,
                ransomNoteHeadline = if (!sc.style.showHeadline) false else inferredStyle.ransomNoteHeadline,
                aeGlowingEditorialType = if (!sc.style.showHeadline) false else if (effectiveAe) true else sc.style.aeGlowingEditorialType,
                aeSubjectColorMatch = if (effectiveAe) true else sc.style.aeSubjectColorMatch,
                shortsSeamlessLoop = if (effectiveHyper && idx == scenes.lastIndex) true else sc.style.shortsSeamlessLoop
            ).let { st ->
                var budget = if (effectiveHyper) 2 else 3
                fun takeFx(enabled: Boolean): Boolean {
                    if (!enabled || budget <= 0) return false
                    budget--
                    return true
                }
                st.copy(
                    shadow3dDepth = st.shadow3dDepth.coerceAtLeast(if (effectiveComic) 0.55f else 0.85f),
                    redactedTapeReveal = takeFx(st.redactedTapeReveal),
                    newspaperClippingPull = takeFx(st.newspaperClippingPull),
                    polaroidPinboardString = takeFx(st.polaroidPinboardString),
                    waxSealStamp = takeFx(st.waxSealStamp),
                    magnifyingGlassLoupe = false,
                    paperShadowboxTunnel = takeFx(st.paperShadowboxTunnel),
                    isometricPaperStack = takeFx(st.isometricPaperStack),
                    paperUiCursorCard = takeFx(st.paperUiCursorCard),
                    paperPlaneFlight = takeFx(st.paperPlaneFlight),
                    echoFanOut = takeFx(st.echoFanOut),
                    rgbChromaticSplit = takeFx(st.rgbChromaticSplit)
                )
            }

            // Motion Preset Selection with 2-scene anti-repetition
            val animKey = if (effectiveComic) {
                val comicAnims = when (pacingRole) {
                    ScriptSemanticDirector.PacingRole.HOOK_0_3S,
                    ScriptSemanticDirector.PacingRole.CLIMAX_IMPACT -> listOf(MotionPreset.POP_IN.key, MotionPreset.COLLAGE_BURST.key, MotionPreset.KEN_BURNS.key)
                    else -> listOf(MotionPreset.KEN_BURNS.key, MotionPreset.POP_IN.key, MotionPreset.COLLAGE_BURST.key)
                }
                comicAnims.firstOrNull { it != recentAnims.lastOrNull() } ?: comicAnims[idx % comicAnims.size]
            } else if (effectiveHyper && (pacingRole == ScriptSemanticDirector.PacingRole.HOOK_0_3S || pacingRole == ScriptSemanticDirector.PacingRole.MID_REHOOK)) {
                val hyperPick = if (idx == 0) MotionPreset.TORN_PAPER_SLAP_DOWN.key else MotionPreset.GRID_SHATTER_3D.key
                if (hyperPick !in recentAnims.takeLast(2)) hyperPick else MotionPreset.PAPER_UNFOLD_3D.key
            } else {
                pickBestAnimationForLine(
                    line = "${sc.headline} ${sc.line}",
                    index = idx,
                    scriptDomain = effectiveDomain,
                    lastAnimation = recentAnims.lastOrNull().orEmpty(),
                    recentAnimations = recentAnims
                )
            }

            // Transition Selection with 2-scene anti-repetition + Mode personality
            val trKey = when {
                effectiveComic -> {
                    val comicTrs = when {
                        idx == 0 -> listOf(SceneTransitionType.HARD_CUT.key)
                        intensity >= 9 -> listOf(SceneTransitionType.FLASH_WHITE.key, SceneTransitionType.WHIP_PAN_SLIDE.key, SceneTransitionType.HARD_CUT.key)
                        else -> listOf(SceneTransitionType.HARD_CUT.key, SceneTransitionType.WHIP_PAN_SLIDE.key, SceneTransitionType.FLASH_WHITE.key)
                    }
                    comicTrs.firstOrNull { it != recentTrs.lastOrNull() } ?: comicTrs[idx % comicTrs.size]
                }
                effectiveMystery && idx > 0 -> {
                    val noirTrs = listOf(
                        SceneTransitionType.TORN_WINDOW_PEEK.key,
                        SceneTransitionType.TORN_PAPER_PINHOLE_TEAR.key,
                        SceneTransitionType.TORN_PAPER_TAPE_UNPEEL.key,
                        SceneTransitionType.TORN_PAPER_CENTER_RIP.key,
                        SceneTransitionType.DIP_TO_BLACK.key
                    )
                    noirTrs.firstOrNull { it !in recentTrs.takeLast(2) } ?: noirTrs[idx % noirTrs.size]
                }
                else -> inferTransitionType(
                    line = "${sc.headline} ${sc.line}",
                    boardSurface = sc.boardSurface.key,
                    index = idx,
                    lastTransition = recentTrs.lastOrNull().orEmpty(),
                    recentTransitions = recentTrs
                )
            }

            // Camera Selection with 2-scene anti-repetition + Pacing Role lock
            val camKey = when {
                pacingRole == ScriptSemanticDirector.PacingRole.HOOK_0_3S -> CameraMotionPreset.ZOOM_IN.key
                pacingRole == ScriptSemanticDirector.PacingRole.PAYOFF_LOOP && sc.graphicOverlay == VoxGraphicOverlay.NONE ->
                    CameraMotionPreset.ZOOM_OUT.key
                else -> inferCameraMotion(
                    line = sc.line,
                    index = idx,
                    lastMotion = recentCams.lastOrNull().orEmpty(),
                    overlay = sc.graphicOverlay.key,
                    boardSurface = sc.boardSurface.key,
                    scienceDiagram = sc.scienceDiagram.key,
                    recentMotions = recentCams
                )
            }

            val isMidRehook = pacingRole == ScriptSemanticDirector.PacingRole.MID_REHOOK
            val isFinalPayoff = pacingRole == ScriptSemanticDirector.PacingRole.PAYOFF_LOOP
            val finalTrKey = when {
                effectiveComic -> trKey
                isMidRehook && trKey !in listOf(SceneTransitionType.TORN_PAPER_CENTER_RIP.key, SceneTransitionType.PAPER_PORTAL_ZOOM.key) ->
                    if (recentTrs.lastOrNull() == SceneTransitionType.TORN_PAPER_CENTER_RIP.key) SceneTransitionType.PAPER_PORTAL_ZOOM.key
                    else SceneTransitionType.TORN_PAPER_CENTER_RIP.key
                else -> trKey
            }

            recentAnims.add(animKey)
            recentTrs.add(finalTrKey)
            recentCams.add(camKey)

            val aeTransitions = listOf(
                SceneTransitionType.AE_LIGHT_LEAK_WIPE,
                SceneTransitionType.AE_RADIAL_SPIN_BLUR,
                SceneTransitionType.AE_WHIP_BLUR_PAN
            )
            val finalTransition = if (useAeMode) aeTransitions[idx % aeTransitions.size] else SceneTransitionType.fromKey(finalTrKey)

            val autoEmph = sc.style.emphasizedWords.ifBlank { inferEmphasizedWords(sc.line, sc.headline) }
            val retentionStyle = if (effectiveComic) {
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
                    highlightSweep = mergedStyle.highlightSweep || isMidRehook || isFinalPayoff || (effectiveHyper && intensity >= 8)
                )
            }

            // Per-asset staggered choreography
            val usedAssetAnims = mutableSetOf<String>()
            var extraHeroOrder = 0
            var propOrder = 0
            val choreographedAssets = sc.assets.mapIndexed { aIdx, asset ->
                if (asset.role == AssetRole.BACKGROUND) {
                    asset
                } else {
                    val chosenAnim = if (asset.assetAnimation.isBlank() || asset.assetAnimation.equals("AUTO", ignoreCase = true)) {
                        if (effectiveComic) {
                            val comicPool = listOf("STAMP_SLAM", "ZOOM_WHIP", "ELASTIC_POP", "IMPACT_SHAKE", "SLAP_DOWN", "PEEL_SLIDE")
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
                    val sceneDurMs = (sc.endMs - sc.startMs).coerceAtLeast(1200L)
                    val totalHeroesInScene = sc.assets.count { it.role == AssetRole.MAIN_SUBJECT && !it.skipped }
                    val staggeredDelay = if (asset.enterDelayMs >= 0L) {
                        asset.enterDelayMs
                    } else {
                        when (asset.role) {
                            AssetRole.MAIN_SUBJECT -> {
                                val heroStep = if (totalHeroesInScene > 1) (sceneDurMs / totalHeroesInScene) else 0L
                                val d = if (extraHeroOrder == 0) 0L else (heroStep * extraHeroOrder).coerceAtMost((sceneDurMs - 380L).coerceAtLeast(0L))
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
            // v16.0.0 Automatic Hero Relay: when 2+ MAIN_SUBJECT heroes exist in a scene,
            // each hero automatically exits right as the next hero enters (80ms crisp handoff).
            val heroIndices = choreographedAssets.indices.filter { hi ->
                val a = choreographedAssets[hi]
                a.role == AssetRole.MAIN_SUBJECT && !a.skipped
            }
            val relayedAssets = if (heroIndices.size >= 2) {
                val sortedHeroes = heroIndices.sortedBy { choreographedAssets[it].enterDelayMs.coerceAtLeast(0L) }
                val exitByIdx = mutableMapOf<Int, Long>()
                for (hi in sortedHeroes.indices) {
                    val curIdx = sortedHeroes[hi]
                    val curEnter = choreographedAssets[curIdx].enterDelayMs.coerceAtLeast(0L)
                    val existingExit = choreographedAssets[curIdx].exitAtMs
                    exitByIdx[curIdx] = if (hi + 1 < sortedHeroes.size) {
                        if (existingExit > curEnter) existingExit
                        else {
                            val nextEnter = choreographedAssets[sortedHeroes[hi + 1]].enterDelayMs.coerceAtLeast(curEnter + 220L)
                            nextEnter + 220L
                        }
                    } else {
                        -1L
                    }
                }
                choreographedAssets.mapIndexed { aIdx, a ->
                    val autoExit = exitByIdx[aIdx]
                    if (autoExit != null) a.copy(exitAtMs = autoExit) else a
                }
            } else choreographedAssets

            val finalSfx = if (sc.sfxCue == SceneSfxCue.AUTO) {
                val sfxKey = if (effectiveComic) {
                    val impact = com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.detectComicImpactKind(sc.line)
                    val lLower = sc.line.lowercase()
                    when {
                        impact == "ACTION" -> SceneSfxCue.COMIC_PUNCH_IMPACT.key
                        lLower.contains("laser") || lLower.contains("zap") || lLower.contains("spider-sense") -> SceneSfxCue.LASER_REPULSOR_BLAST.key
                        impact == "TWIST" -> SceneSfxCue.DRAMATIC_BOOM.key
                        else -> SceneSfxCue.COMIC_PAGE_SNAP.key
                    }
                } else {
                    inferSfxCue(sc.graphicOverlay.key, animKey, idx, sc.line, effectiveDomain, lastSfx)
                }
                lastSfx = sfxKey
                SceneSfxCue.fromKey(sfxKey)
            } else {
                lastSfx = sc.sfxCue.key
                sc.sfxCue
            }

            // Fill missing citation automatically for Vox / Science / History scenes if blank
            val finalCitation = sc.sourceCitation.ifBlank {
                if (directorMode == PlaybookDirectorMode.VOX_DEEP_DIVE || effectiveDomain == ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE) {
                    inferSourceCitation(sc.line, sc.graphicOverlay.key, effectiveDomain)
                } else ""
            }

            // Auto-clear science diagrams if comic mode is active
            val finalDiagram = if (effectiveComic) ScienceDiagramType.NONE else sc.scienceDiagram
            val finalBoard = if (effectiveComic) BoardSurface.NONE else sc.boardSurface

            sc.copy(
                animation = MotionPreset.fromKey(animKey),
                transitionType = finalTransition,
                cameraMotion = CameraMotionPreset.fromKey(camKey),
                sfxCue = finalSfx,
                sourceCitation = finalCitation,
                scienceDiagram = finalDiagram,
                boardSurface = finalBoard,
                guidedComicPanelPan = if (effectiveComic) true else sc.guidedComicPanelPan,
                enableImpactShake = sc.enableImpactShake || (effectiveHyper && intensity >= 9) || (effectiveComic && intensity >= 9),
                assets = relayedAssets,
                style = retentionStyle,
                techniqueNote = "${pacingRole.badge} ($intensity/10) • ${directorMode.badge}: ${animKey.replace('_', ' ')} + ${finalTransition.label} + ${usedAssetAnims.size} anim asset(s)"
            )
        }
    }

    /**
     * v15.4.0 Live 0-100 Playbook Quality Audit & Scene Blueprint Generator.
     * Powers the in-app Director Playbook Studio so the user can inspect every score,
     * every scene's exact director blueprint, and fix all gaps in 1 tap.
     */
    fun auditTimelineWithPlaybook(
        scenes: List<SceneBeat>,
        fullScript: String = ""
    ): PlaybookAuditReport {
        val combined = fullScript.ifBlank { scenes.joinToString(" ") { it.line } }
        val profile = ScriptSemanticDirector.analyzeWholeScript(combined)
        if (scenes.isEmpty()) {
            return PlaybookAuditReport(
                totalScore = 0,
                grade = "—",
                detectedDomain = profile.domain,
                domainConfidence = profile.domainConfidence,
                eraHint = profile.eraHint,
                keyEntities = profile.globalEntities,
                timelineYears = profile.yearsMentioned,
                allowsScienceDiagrams = profile.allowsScienceDiagrams,
                metrics = emptyList(),
                findings = listOf("Paste a script and build scenes first to run the live Playbook Audit."),
                blueprints = emptyList()
            )
        }

        val findings = mutableListOf<String>()
        val isComic = profile.domain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO

        // 1. Hook Punch (0-20)
        var hookScore = 20
        val first = scenes.first()
        val firstDur = (first.endMs - first.startMs) / 1000f
        if (firstDur > 4.8f) {
            hookScore -= 7
            findings += "Hook (Scene 1) is ${String.format("%.1f", firstDur)}s — tighten under 4.2s for stronger 0-3s retention."
        }
        if (first.transitionType == SceneTransitionType.CROSSFADE || first.transitionType == SceneTransitionType.DIP_TO_BLACK) {
            hookScore -= 6
            findings += "Hook (Scene 1) uses ${first.transitionType.label} — switch to an instant punch cut or paper burst."
        }
        if (first.assets.none { it.importedUri != null && !it.skipped }) {
            hookScore -= 5
            findings += "Hook (Scene 1) has no imported visual yet — add a bold hero cutout or clip."
        }
        if (first.headline.isBlank()) {
            hookScore -= 2
            findings += "Hook (Scene 1) is missing a punchy 2-5 word headline."
        }
        hookScore = hookScore.coerceIn(0, 20)

        // 2. Visual Variety & Anti-Repetition (0-20)
        var varietyScore = 20
        var repeatAnimCount = 0
        var repeatTrCount = 0
        var pingPongCount = 0
        for (i in 1 until scenes.size) {
            if (scenes[i].animation == scenes[i - 1].animation && !isComic) repeatAnimCount++
            if (scenes[i].transitionType == scenes[i - 1].transitionType && scenes[i].transitionType != SceneTransitionType.HARD_CUT) repeatTrCount++
            if (i >= 2 && scenes[i].animation == scenes[i - 2].animation && scenes[i].animation != scenes[i - 1].animation && !isComic) {
                pingPongCount++
            }
        }
        if (repeatAnimCount > 0) {
            varietyScore -= (repeatAnimCount * 4).coerceAtMost(10)
            findings += "$repeatAnimCount back-to-back repeated motion preset(s) detected — run Playbook Auto-Direct to diversify."
        }
        if (repeatTrCount > 0) {
            varietyScore -= (repeatTrCount * 3).coerceAtMost(6)
            findings += "$repeatTrCount consecutive identical transition(s) detected."
        }
        if (pingPongCount > 1) {
            varietyScore -= 4
            findings += "A-B-A-B animation ping-pong detected across $pingPongCount scenes — 2-scene memory will smooth rhythm."
        }
        varietyScore = varietyScore.coerceIn(0, 20)

        // 3. Pacing & Rhythm (0-20)
        var pacingScore = 20
        val longStatic = scenes.count { ((it.endMs - it.startMs) / 1000f) > 5.8f && it.graphicOverlay == VoxGraphicOverlay.NONE }
        val ultraShort = scenes.count { (it.endMs - it.startMs) < 900L }
        if (longStatic > 0) {
            pacingScore -= (longStatic * 5).coerceAtMost(14)
            findings += "$longStatic scene(s) run over 5.8s without a graphic overlay — split or add a visual callout."
        }
        if (ultraShort > 0) {
            pacingScore -= (ultraShort * 3).coerceAtMost(6)
            findings += "$ultraShort scene(s) are shorter than 0.9s — run Audit & Auto-Fix Shots to clamp timing."
        }
        pacingScore = pacingScore.coerceIn(0, 20)

        // 4. Genre & Story Consistency (0-15)
        var consistencyScore = 15
        if (isComic) {
            val paperLeak = scenes.count {
                it.style.paperDioramaPreset != "NONE" || it.style.waxSealStamp ||
                    it.style.polaroidPinboardString || it.transitionType.key.startsWith("torn_")
            }
            val missingPanelPan = scenes.count { !it.guidedComicPanelPan }
            if (paperLeak > 0) {
                consistencyScore -= 9
                findings += "Comic script has Paper-Craft FX on $paperLeak scene(s) — apply Comic & Action Pro mode to clean them."
            }
            if (missingPanelPan > 0) {
                consistencyScore -= 6
                findings += "$missingPanelPan comic scene(s) don't have Guided Comic Panel Pan enabled."
            }
        } else if (!profile.allowsScienceDiagrams) {
            val strayDiag = scenes.count { it.scienceDiagram != ScienceDiagramType.NONE }
            if (strayDiag > 0) {
                consistencyScore -= 8
                findings += "$strayDiag non-science scene(s) have a Science Diagram active."
            }
        }
        consistencyScore = consistencyScore.coerceIn(0, 15)

        // 5. Audio, SFX & Power-Word Emphasis (0-15)
        var audioScore = 15
        val missingEmph = scenes.count { it.style.emphasizedWords.isBlank() }
        if (missingEmph > 0) {
            val ratio = missingEmph.toFloat() / scenes.size.toFloat()
            audioScore -= (ratio * 10f).toInt().coerceAtMost(10)
            findings += "$missingEmph scene(s) have no emphasized caption power words."
        }
        val silentSfx = scenes.count { it.sfxCue == SceneSfxCue.NONE }
        if (silentSfx == scenes.size && scenes.size >= 3) {
            audioScore -= 5
            findings += "All scenes have SFX muted — add subtle foley/impact cues for stronger retention."
        }
        audioScore = audioScore.coerceIn(0, 15)

        // 6. Citations & Asset Readiness (0-10)
        var readyScore = 10
        val emptyMedia = scenes.count { it.assets.none { a -> a.importedUri != null && !a.skipped } }
        if (emptyMedia > 0) {
            readyScore -= ((emptyMedia.toFloat() / scenes.size.toFloat()) * 6f).toInt().coerceAtMost(6)
            findings += "$emptyMedia/${scenes.size} scene(s) still need imported photos, clips, or cutouts."
        }
        val claimRegex = Regex("""(\b\d+(?:\.\d+)?\s*%|\bmillion\b|\bbillion\b|\bstudy\b|\bresearch\b|\bscientists\b)""", RegexOption.IGNORE_CASE)
        val uncited = if (isComic) 0 else scenes.count { it.sourceCitation.isBlank() && claimRegex.containsMatchIn("${it.headline} ${it.line}") }
        if (uncited > 0) {
            readyScore -= (uncited * 2).coerceAtMost(4)
            findings += "$uncited scene(s) mention data/studies without a Source Citation."
        }
        readyScore = readyScore.coerceIn(0, 10)

        val totalScore = (hookScore + varietyScore + pacingScore + consistencyScore + audioScore + readyScore).coerceIn(0, 100)
        val grade = when {
            totalScore >= 92 -> "S+"
            totalScore >= 85 -> "A"
            totalScore >= 75 -> "B+"
            totalScore >= 65 -> "B"
            totalScore >= 50 -> "C"
            else -> "D"
        }

        if (findings.isEmpty()) {
            findings += "Studio-grade timeline! Hook, visual variety, genre consistency, pacing, and SFX all pass the v15.4 Playbook."
        }

        val blueprints = scenes.mapIndexed { idx, sc ->
            val intent = ScriptSemanticDirector.classifySentenceIntent(sc.line, sc.line.lowercase(), idx, scenes.size, profile)
            val pacingRole = ScriptSemanticDirector.computePacingRole(idx, scenes.size, intent)
            val intensity = ScriptSemanticDirector.computeIntensityScore(sc.line, sc.line.lowercase(), intent, pacingRole)
            PlaybookSceneBlueprint(
                sceneId = sc.id,
                sceneIndex = idx,
                headline = sc.headline.ifBlank { "Scene ${sc.id}" },
                linePreview = sc.line.trim().take(95),
                pacingRole = pacingRole,
                intensityScore = intensity,
                intentLabel = intent.label,
                durationSec = ((sc.endMs - sc.startMs).coerceAtLeast(0L) / 1000f),
                motionLabel = sc.animation.label,
                cameraLabel = sc.cameraMotion.label,
                transitionLabel = sc.transitionType.label,
                overlayLabel = sc.graphicOverlay.label,
                sfxLabel = sc.sfxCue.label,
                emphasizedWords = sc.style.emphasizedWords,
                rationale = sc.techniqueNote.ifBlank { "${pacingRole.badge} • ${intent.label} (${intensity}/10 energy)" },
                hasMedia = sc.assets.any { it.importedUri != null && !it.skipped }
            )
        }

        val metrics = listOf(
            PlaybookAuditMetric("Hook Punch", hookScore, 20, "Scene 1 speed, impact cut & visual"),
            PlaybookAuditMetric("Visual Variety", varietyScore, 20, "2-scene anti-repetition & flow"),
            PlaybookAuditMetric("Pacing & Rhythm", pacingScore, 20, "Beat lengths & re-hook cadence"),
            PlaybookAuditMetric("Genre Consistency", consistencyScore, 15, "${profile.domain.label} style purity"),
            PlaybookAuditMetric("SFX & Emphasis", audioScore, 15, "Power words & audio punctuation"),
            PlaybookAuditMetric("Assets & Citations", readyScore, 10, "Media coverage & source proof")
        )

        val continuityWarnings = auditStoryContinuity(scenes, combined)
        return PlaybookAuditReport(
            totalScore = totalScore,
            grade = grade,
            detectedDomain = profile.domain,
            domainConfidence = profile.domainConfidence,
            eraHint = profile.eraHint,
            keyEntities = profile.globalEntities,
            timelineYears = profile.yearsMentioned,
            allowsScienceDiagrams = profile.allowsScienceDiagrams,
            metrics = metrics,
            findings = findings,
            blueprints = blueprints,
            continuityWarnings = continuityWarnings
        )
    }

    /**
     * Applies natural-language paper-craft & cinematic style directives during single-scene AI revisions.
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

    /**
     * v15.5.0 Story & Visual Continuity Guard:
     * Scans character costume/origin progression (civilian before suit-up), setting/time-of-day
     * consistency, and hero-entity continuity across scenes, returning actionable prompt locks.
     */
    fun auditStoryContinuity(
        scenes: List<SceneBeat>,
        fullScript: String = ""
    ): List<ContinuityWarning> {
        if (scenes.size < 2) return emptyList()
        val warnings = mutableListOf<ContinuityWarning>()
        val combined = fullScript.ifBlank { scenes.joinToString(" ") { it.line } }
        val profile = ScriptSemanticDirector.analyzeWholeScript(combined)

        // 1. Origin / Costume Progression Check (e.g. civilian scenes BEFORE suit reveal must NOT wear the suit!)
        val suitRevealRegex = Regex(
            "\\b(puts on the suit|puts on his suit|puts on her suit|dons the|first time in the suit|suited up|wears the mask|becomes the|transforms into|suit up|built the suit|forged the armor)\\b",
            RegexOption.IGNORE_CASE
        )
        val costumeLeakRegex = Regex(
            "\\b(in his suit|in her suit|hero suit|superhero costume|masked vigilante|wearing a cape|armored suit|battle suit)\\b",
            RegexOption.IGNORE_CASE
        )
        val revealIdx = scenes.indexOfFirst { suitRevealRegex.containsMatchIn(it.line) }
        if (revealIdx > 0) {
            for (i in 0 until revealIdx) {
                val sc = scenes[i]
                val promptBlob = (sc.surroundings + " " + sc.assets.joinToString(" ") { it.promptToUser }).lowercase()
                val lineMentionsSuit = costumeLeakRegex.containsMatchIn(sc.line)
                val promptAlreadyLocked = promptBlob.contains("plain clothes") || promptBlob.contains("civilian")
                if (!lineMentionsSuit && (costumeLeakRegex.containsMatchIn(promptBlob) || !promptAlreadyLocked)) {
                    warnings += ContinuityWarning(
                        sceneIndex = i,
                        title = "Scene ${i + 1}: Pre-Suit Origin Continuity",
                        detail = "Suit/transformation happens in Scene ${revealIdx + 1}, so Scene ${i + 1} should depict the character in ordinary civilian clothes (no suit/mask yet).",
                        promptLock = "CONTINUITY LOCK: Ordinary civilian plain clothes ONLY — NO superhero suit, NO mask, NO cape yet."
                    )
                }
            }
        }

        // 2. First-Scene Civilian / Ordinary-Life Check for Vigilante / Superhero Scripts
        if (revealIdx < 0 && profile.domain == ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO) {
            val s0 = scenes.first()
            val l0 = s0.line.lowercase()
            val isOrdinaryOpening = l0.contains("ordinary") || l0.contains("before he") || l0.contains("before she") ||
                l0.contains("just a ") || l0.contains("civilian") || l0.contains("secret identity") ||
                l0.contains("day job") || l0.contains("walking home") || l0.contains("regular guy")
            val prompt0 = (s0.surroundings + " " + s0.assets.joinToString(" ") { it.promptToUser }).lowercase()
            if (isOrdinaryOpening && !prompt0.contains("civilian") && !prompt0.contains("plain clothes")) {
                warnings += ContinuityWarning(
                    sceneIndex = 0,
                    title = "Scene 1: Civilian Opening Continuity",
                    detail = "Scene 1 describes an ordinary/civilian beat — lock visual prompts to plain clothes so the hero isn't prematurely in costume.",
                    promptLock = "CONTINUITY LOCK: Ordinary civilian plain clothes ONLY — NOT in superhero suit yet."
                )
            }
        }

        // 3. Time-of-Day / Weather Setting Continuity (flag sudden daytime prompt inside a dark night/rain line)
        scenes.forEachIndexed { idx, sc ->
            val l = sc.line.lowercase()
            val promptBlob = (sc.surroundings + " " + sc.assets.joinToString(" ") { it.promptToUser }).lowercase()
            if ((l.contains("midnight") || l.contains("dark alley") || l.contains("pouring rain") || l.contains("at night")) &&
                (promptBlob.contains("sunny") || promptBlob.contains("bright daylight")) &&
                !promptBlob.contains("moody night lighting")
            ) {
                warnings += ContinuityWarning(
                    sceneIndex = idx,
                    title = "Scene ${idx + 1}: Night / Weather Lighting Mismatch",
                    detail = "Narration sets a dark/night mood, but the visual prompt mentions bright daylight.",
                    promptLock = "CONTINUITY LOCK: Moody night lighting, dark shadows, rain/neon reflections matching narration."
                )
            }
        }

        // 4. Lead Character / Entity Anchor Consistency
        val leadEntity = profile.globalEntities.firstOrNull { it.length >= 4 }
        if (leadEntity != null && scenes.size >= 4) {
            val missingEntityScenes = scenes.indices.filter { idx ->
                val sc = scenes[idx]
                val lineHasEntity = sc.line.contains(leadEntity, ignoreCase = true)
                val promptHasEntity = sc.assets.any { it.promptToUser.contains(leadEntity, ignoreCase = true) }
                lineHasEntity && !promptHasEntity
            }
            missingEntityScenes.take(3).forEach { idx ->
                warnings += ContinuityWarning(
                    sceneIndex = idx,
                    title = "Scene ${idx + 1}: Missing Lead Subject Anchor ($leadEntity)",
                    detail = "Narration mentions '$leadEntity', but the asset prompt doesn't anchor the same character/subject name.",
                    promptLock = "CONTINUITY LOCK: Keep consistent appearance of $leadEntity across scenes."
                )
            }
        }

        return warnings
    }

    /**
     * Applies all detected Continuity Locks directly onto affected scene asset prompts and surroundings
     * so AI Image Generation and visual planning stay 100% consistent with the story arc.
     */
    fun applyContinuityLocksToScenes(
        scenes: List<SceneBeat>,
        warnings: List<ContinuityWarning>
    ): List<SceneBeat> {
        if (warnings.isEmpty()) return scenes
        val locksByScene = warnings.groupBy { it.sceneIndex }
        return scenes.mapIndexed { idx, sc ->
            val locks = locksByScene[idx] ?: return@mapIndexed sc
            val missingSurroundLocks = locks.map { it.promptLock }.distinct()
                .filterNot { sc.surroundings.contains(it, ignoreCase = true) }
            val updatedSurroundings = if (missingSurroundLocks.isEmpty()) {
                sc.surroundings
            } else {
                "${sc.surroundings.trim()} | ${missingSurroundLocks.joinToString(" ")}".trimStart(' ', '|')
            }
            val hasMainSubject = sc.assets.any { it.role == AssetRole.MAIN_SUBJECT }
            val updatedAssets = sc.assets.mapIndexed { aIdx, a ->
                val isTarget = if (hasMainSubject) a.role == AssetRole.MAIN_SUBJECT else aIdx == 0
                if (!isTarget) {
                    a
                } else {
                    val missingAssetLocks = locks.map { it.promptLock }.distinct()
                        .filterNot { a.promptToUser.contains(it, ignoreCase = true) }
                    if (missingAssetLocks.isEmpty()) a
                    else a.copy(promptToUser = "${a.promptToUser.trim()} — ${missingAssetLocks.joinToString(" ")}")
                }
            }
            sc.copy(
                surroundings = updatedSurroundings,
                assets = updatedAssets
            )
        }
    }

    /**
     * v15.5.0 1-Tap YouTube Metadata, Curiosity-Gap Hook Titles & Domain SEO Tags Generator.
     * Powers the Post-Render Studio YouTube Upload tab.
     */
    fun generateYouTubeMetadataPack(
        projectTitle: String,
        scriptText: String,
        scenes: List<SceneBeat>,
        channelName: String = "",
        isVerticalShorts: Boolean = true
    ): YouTubeMetadataPack {
        val combined = scriptText.ifBlank { scenes.joinToString(" ") { it.line } }
        val profile = ScriptSemanticDirector.analyzeWholeScript(combined)
        val cleanBase = projectTitle.trim()
            .ifBlank { scenes.firstOrNull()?.headline?.trim().orEmpty() }
            .ifBlank { profile.globalEntities.firstOrNull() ?: "This Incredible Story" }
            .replace(Regex("\\s+"), " ")
            .take(64)
        val leadEntity = profile.globalEntities.firstOrNull()?.take(24) ?: cleanBase.split(" ").take(3).joinToString(" ")
        val shortsSuffix = if (isVerticalShorts) " #shorts" else ""

        val hookTitles = when (profile.domain) {
            ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO -> listOf(
                "$cleanBase (The Dark Twist!)$shortsSuffix".take(95),
                "Why $leadEntity Made This Unthinkable Choice...$shortsSuffix".take(95),
                "The Insane Story Behind $leadEntity Explained!$shortsSuffix".take(95)
            )
            ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE -> listOf(
                "$cleanBase — The Real Science Explained$shortsSuffix".take(95),
                "What Actually Happens With $leadEntity?$shortsSuffix".take(95),
                "Scientists Just Revealed The Truth About $leadEntity$shortsSuffix".take(95)
            )
            ScriptSemanticDirector.ScriptDomain.HISTORICAL_MYSTERY,
            ScriptSemanticDirector.ScriptDomain.TRUE_CRIME -> listOf(
                "The Unsolved Mystery of $leadEntity$shortsSuffix".take(95),
                "$cleanBase (What Nobody Tells You)$shortsSuffix".take(95),
                "The Hidden Clue That Changed $leadEntity Forever$shortsSuffix".take(95)
            )
            ScriptSemanticDirector.ScriptDomain.TECH_AI_STARTUP -> listOf(
                "How $leadEntity Secretly Changed Everything$shortsSuffix".take(95),
                "$cleanBase — Inside The Real Story$shortsSuffix".take(95),
                "Why Everyone Missed This About $leadEntity$shortsSuffix".take(95)
            )
            ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE -> listOf(
                "The Untold Legend of $leadEntity$shortsSuffix".take(95),
                "$cleanBase (Ancient Myth Explained)$shortsSuffix".take(95),
                "Why $leadEntity Was Feared By The Gods$shortsSuffix".take(95)
            )
            else -> listOf(
                "$cleanBase$shortsSuffix".take(95),
                "The Hidden Truth Behind $leadEntity$shortsSuffix".take(95),
                "Why $leadEntity Is Crazier Than You Think$shortsSuffix".take(95)
            )
        }.distinct()

        val domainTags = when (profile.domain) {
            ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO ->
                listOf("comics", "superhero", "comicexplained", "comicstory", "marvel", "dc", "storytelling")
            ScriptSemanticDirector.ScriptDomain.DEEP_SCIENCE ->
                listOf("science", "whatif", "physics", "documentary", "space", "explained", "facts")
            ScriptSemanticDirector.ScriptDomain.HISTORICAL_MYSTERY ->
                listOf("history", "mystery", "documentary", "unsolved", "ancienthistory", "facts")
            ScriptSemanticDirector.ScriptDomain.TRUE_CRIME ->
                listOf("truecrime", "mystery", "investigation", "unsolved", "documentary", "casefile")
            ScriptSemanticDirector.ScriptDomain.TECH_AI_STARTUP ->
                listOf("tech", "ai", "technology", "startup", "explained", "innovation", "business")
            ScriptSemanticDirector.ScriptDomain.GEOPOLITICS_ECONOMICS ->
                listOf("economics", "geopolitics", "finance", "business", "documentary", "explained")
            ScriptSemanticDirector.ScriptDomain.PSYCHOLOGY_MIND ->
                listOf("psychology", "mind", "brain", "humanbehavior", "science", "facts")
            ScriptSemanticDirector.ScriptDomain.MYTHOLOGY_LORE ->
                listOf("mythology", "legends", "ancientmyths", "lore", "history", "storytelling")
            else ->
                listOf("documentary", "explained", "motiongraphics", "whatif", "facts", "storytelling")
        }
        val entityTags = profile.globalEntities
            .map { it.lowercase().replace(Regex("[^a-z0-9]"), "") }
            .filter { it.length >= 3 }
            .take(4)
        val allTags = (if (isVerticalShorts) listOf("shorts", "youtubeshorts") else listOf("youtube")) +
            domainTags + entityTags
        val tagsCsv = allTags.distinct().take(12).joinToString(", ")
        val hashLine = allTags.distinct().take(6).joinToString(" ") { "#$it" }

        val chapters = if (scenes.size >= 2) {
            "\n\nChapters:\n" + com.sarim.smotion.storage.YouTubeExportHelper.buildYouTubeChaptersOnly(scenes)
        } else ""
        val hookLine = scenes.firstOrNull()?.line?.trim().orEmpty().take(180)
        val channelFooter = if (channelName.isNotBlank()) "\n\nSubscribe to $channelName for more ${profile.domain.label}!" else ""
        val description = buildString {
            append(if (hookLine.isNotBlank()) hookLine else cleanBase)
            append(chapters)
            append(channelFooter)
            append("\n\n")
            append(hashLine)
        }.trim()

        return YouTubeMetadataPack(
            hookTitles = hookTitles,
            description = description,
            tagsCsv = tagsCsv,
            domainLabel = profile.domain.label
        )
    }
}
