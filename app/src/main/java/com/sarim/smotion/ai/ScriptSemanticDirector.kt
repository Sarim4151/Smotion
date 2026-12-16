package com.sarim.smotion.ai

import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmPlanPayload
import com.sarim.smotion.model.LlmScenePayload

/**
 * v15.4.0 Whole-Script & Whole-Sentence Semantic Documentary + Comic Director.
 *
 * Reads and analyzes the ENTIRE script before directing a single frame:
 *   1. Whole-word, multi-signal domain classification across 9 genres (Historical Mystery,
 *      Mythology, Deep Science, Psychology, Geopolitics/Economics, Tech/AI/Startups,
 *      Comics/Superheroes, True Crime, General Documentary).
 *   2. Classifies each sentence's narrative intent (14 intents including Plot Twist,
 *      Action Climax, and Dialogue Quote), Pacing Role (0-3s Hook -> Mid Re-Hook ->
 *      Climax -> Payoff Loop), and Emotional Intensity (1-10).
 *   3. Synthesizes era-aware visual queries, clean whole-word headlines, domain-gated
 *      overlays, map routes, timelines, theory cards, and emphasized caption power words.
 */
object ScriptSemanticDirector {

    enum class ScriptDomain(val label: String) {
        HISTORICAL_MYSTERY("Historical Mystery"),
        MYTHOLOGY_LORE("Mythology & Ancient Lore"),
        DEEP_SCIENCE("Science & Astrophysics"),
        PSYCHOLOGY_MIND("Psychology & Human Mind"),
        GEOPOLITICS_ECONOMICS("Geopolitics & Economics"),
        TECH_AI_STARTUP("Tech, AI & Startups"),
        COMIC_SUPERHERO("Comics & Superheroes"),
        TRUE_CRIME("Investigation & True Crime"),
        GENERAL_DOCUMENTARY("Documentary Explainer")
    }

    enum class NarrativeIntent(val label: String) {
        HOOK_QUESTION("Scroll-Stopper Hook"),
        HISTORICAL_ESTABLISHMENT("World / Setup"),
        JOURNEY_DEPARTURE("Journey / Route"),
        CONFLICT_DELAY("Conflict / Obstacle"),
        REVEAL_AFTERMATH("Aftermath Reveal"),
        SINGLE_CLUE_FOCUS("Single Clue Spotlight"),
        MULTI_THEORY_BREAKDOWN("Multi-Theory Breakdown"),
        COMPARISON_CONTRAST("VS / Comparison"),
        DATA_SCALE_PROOF("Data / Scale Proof"),
        SCIENTIFIC_MECHANISM("Scientific Mechanism"),
        PLOT_TWIST_REVELATION("Plot Twist / Revelation"),
        ACTION_CLIMAX("Action / Impact Climax"),
        DIALOGUE_QUOTE("Dialogue / Direct Quote"),
        CLOSING_REFLECTION("Payoff / Closing Loop")
    }

    enum class PacingRole(val badge: String, val targetEnergy: Int) {
        HOOK_0_3S("0-3s HOOK", 9),
        ESTABLISH("SETUP", 5),
        ESCALATION("ESCALATION", 7),
        MID_REHOOK("MID RE-HOOK", 9),
        TWIST_REVEAL("TWIST", 9),
        CLIMAX_IMPACT("CLIMAX", 10),
        PAYOFF_LOOP("PAYOFF LOOP", 8)
    }

    data class ScriptContextProfile(
        val domain: ScriptDomain,
        val eraHint: String,
        val globalEntities: List<String>,
        val yearsMentioned: List<String>,
        val allowsScienceDiagrams: Boolean,
        val briefForLlm: String,
        val domainConfidence: Int = 0
    )

    data class SemanticSceneDirection(
        val intent: NarrativeIntent,
        val headline: String,
        val visualTemplate: String,
        val animation: String,
        val cameraMotion: String,
        val transitionType: String,
        val graphicOverlay: String,
        val graphicCalloutText: String,
        val scienceDiagram: String,
        val mapRouteSpec: String,
        val timelineSpec: String,
        val dataChartSpec: String,
        val emphasizedWords: String,
        val backgroundPrompt: String,
        val subjectPrompt: String,
        val surroundings: String,
        val techniqueNote: String,
        val pacingRole: PacingRole = PacingRole.ESTABLISH,
        val intensityScore: Int = 6
    )

    private val STOP_WORDS = setOf(
        "the", "and", "that", "this", "with", "from", "into", "over", "under", "about",
        "there", "their", "they", "them", "were", "have", "been", "when", "what", "where",
        "which", "while", "after", "before", "still", "only", "just", "very", "even", "also",
        "would", "could", "should", "without", "within", "between", "through", "during",
        "because", "however", "although", "something", "nothing", "everything", "completely",
        "suddenly", "finally", "actually", "really", "entire", "whole", "never", "always"
    )

    fun analyzeWholeScript(fullScript: String): ScriptContextProfile {
        val lower = fullScript.lowercase()
        val wordTokens = lower.split(Regex("[^\\p{L}\\p{N}'-]+")).filter { it.isNotBlank() }.toSet()

        // 1. Multi-signal whole-script domain scoring (whole-word guarded for short tokens)
        val domainScores = mapOf(
            ScriptDomain.HISTORICAL_MYSTERY to scoreCluster(
                lower, wordTokens,
                listOf(
                    "colonist", "colony", "vanished", "disappeared", "historian", "settled", "settlement",
                    "expedition", "rescuers", "carved", "clue", "ruins", "century", "ancient", "empire",
                    "voyage", "sailed", "fort", "mystery", "lost", "archive", "drought", "tribe", "kingdom",
                    "archaeologist", "artifact", "manuscript", "dynasty", "medieval", "pharaoh", "civilization"
                )
            ),
            ScriptDomain.MYTHOLOGY_LORE to scoreCluster(
                lower, wordTokens,
                listOf(
                    "zeus", "hades", "poseidon", "olympus", "tartarus", "titan", "mythology",
                    "gods", "goddess", "underworld", "prophecy", "oracle", "odin", "thor", "loki",
                    "anubis", "pantheon", "curse", "immortal", "demigod", "shiva", "vishnu", "valhalla",
                    "minotaur", "medusa", "achilles", "hercules", "krishna", "asgard", "folklore"
                )
            ),
            ScriptDomain.DEEP_SCIENCE to scoreCluster(
                lower, wordTokens,
                listOf(
                    "quantum", "relativity", "black hole", "gravity", "photon", "electron", "neutron",
                    "proton", "molecule", "dna", "genome", "neuron", "astrophysics", "spacetime",
                    "thermodynamics", "entropy", "equation", "formula", "wavelength", "orbit", "galaxy",
                    "telescope", "particle", "fusion", "evolution", "cell", "experiment", "hypothesis",
                    "nasa", "supernova", "radiation", "velocity", "magnetic field", "physics", "biology"
                )
            ),
            ScriptDomain.PSYCHOLOGY_MIND to scoreCluster(
                lower, wordTokens,
                listOf(
                    "psychology", "brain", "dopamine", "subconscious", "cognitive", "bias", "illusion",
                    "habit", "memory", "trauma", "behavior", "emotion", "placebo", "perception", "sleep",
                    "dream", "anxiety", "decision", "mindset", "mental", "neuroscience", "prefrontal",
                    "cortisol", "serotonin", "attention span", "manipulation", "charisma", "addiction"
                )
            ),
            ScriptDomain.GEOPOLITICS_ECONOMICS to scoreCluster(
                lower, wordTokens,
                listOf(
                    "economy", "inflation", "gdp", "border", "treaty", "sanction", "trade route",
                    "currency", "dollar", "oil", "superpower", "geopolitics", "alliance", "central bank",
                    "market", "debt", "export", "import", "nation", "government", "tariff", "billionaire",
                    "wall street", "recession", "stock market", "monopoly", "revenue", "trillion"
                )
            ),
            ScriptDomain.TECH_AI_STARTUP to scoreCluster(
                lower, wordTokens,
                listOf(
                    "artificial intelligence", "algorithm", "startup", "silicon valley", "software",
                    "neural network", "robot", "robotics", "microchip", "gpu", "coding", "server",
                    "hacker", "cyber", "iphone", "smartphone", "app", "saas", "openai", "google",
                    "nvidia", "tesla", "spacex", "semiconductor", "data center", "blockchain", "tech giant"
                )
            ),
            ScriptDomain.COMIC_SUPERHERO to scoreCluster(
                lower, wordTokens,
                listOf(
                    "marvel", "dc comics", "superhero", "villain", "multiverse", "spider-man", "spiderman",
                    "batman", "superman", "avengers", "comic", "comics", "issue #", "panel", "origin story",
                    "mutant", "krypton", "invincible", "omni-man", "viltrumite", "vigilante", "gotham",
                    "joker", "peter parker", "miles morales", "iron man", "tony stark", "wolverine", "x-men",
                    "deadpool", "symbiote", "venom", "thanos", "darkseid", "daredevil", "punisher",
                    "manga", "anime", "shonen", "secret identity", "superpower", "sidekick", "hero suit",
                    "web-shooter", "metropolis", "justice league", "kryptonite", "batmobile"
                )
            ),
            ScriptDomain.TRUE_CRIME to scoreCluster(
                lower, wordTokens,
                listOf(
                    "detective", "suspect", "alibi", "forensic", "crime scene", "investigator", "witness",
                    "case file", "unsolved", "evidence", "fingerprint", "police", "trial", "verdict",
                    "interrogation", "cold case", "fbi", "cia", "conspiracy", "redacted", "classified",
                    "heist", "prison", "escape", "murder", "mystery killer", "cctv"
                )
            )
        )

        val topEntry = domainScores.maxByOrNull { it.value }
        val domain = if (topEntry != null && topEntry.value >= 2) topEntry.key else ScriptDomain.GENERAL_DOCUMENTARY
        val confidence = ((topEntry?.value ?: 0) * 18).coerceIn(0, 100)

        // 2. Extract all 4-digit years chronologically across the entire script
        val years = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b")
            .findAll(fullScript)
            .map { it.value }
            .distinct()
            .sorted()
            .toList()

        // 3. Infer era visual style from years & domain
        val firstYear = years.firstOrNull()?.toIntOrNull()
        val eraHint = when {
            domain == ScriptDomain.MYTHOLOGY_LORE -> "ancient classical oil painting and parchment engraving"
            domain == ScriptDomain.COMIC_SUPERHERO -> "vintage comic book halftone ink art and dramatic rim lighting"
            domain == ScriptDomain.TECH_AI_STARTUP -> "sleek modern editorial UI collage and glowing glass accents"
            domain == ScriptDomain.DEEP_SCIENCE -> "scientific blueprint and observatory photography"
            domain == ScriptDomain.TRUE_CRIME -> "atmospheric noir case-file desk with red-string evidence lighting"
            firstYear != null && firstYear < 1650 -> "16th century colonial woodcut and aged maritime parchment"
            firstYear != null && firstYear < 1820 -> "18th century archival engraving and candlelit parchment"
            firstYear != null && firstYear < 1925 -> "vintage sepia archival photograph and broadsheet"
            firstYear != null && firstYear < 1980 -> "mid-20th century documentary archival film"
            domain == ScriptDomain.HISTORICAL_MYSTERY -> "vintage historical archival parchment and ink illustration"
            else -> "editorial documentary paper-collage photography"
        }

        // 4. Extract recurring capitalized named entities (places, people, clues) across the whole script
        val entityRegex = Regex("\\b([A-Z][a-z]{2,}(?:\\s+[A-Z][a-z]{2,})?|[A-Z]{4,})\\b")
        val entityCounts = mutableMapOf<String, Int>()
        entityRegex.findAll(fullScript).forEach { m ->
            val tok = m.value.trim()
            if (tok.lowercase() !in STOP_WORDS && tok.length >= 3) {
                entityCounts[tok] = (entityCounts[tok] ?: 0) + 1
            }
        }
        val globalEntities = entityCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key.length })
            .map { it.key }
            .take(8)

        val allowsScience = domain == ScriptDomain.DEEP_SCIENCE ||
            (domain != ScriptDomain.COMIC_SUPERHERO &&
                Regex("\\b(equation|formula|velocity|wavelength|quantum|atom|electron|dna|gravity|orbit)\\b").containsMatchIn(lower))

        val brief = buildString {
            append("GLOBAL SCRIPT CONTEXT: Domain=${domain.label} (${confidence}% confidence); VisualEra=\"$eraHint\"; ")
            if (years.isNotEmpty()) append("TimelineYears=${years.joinToString(", ")}; ")
            if (globalEntities.isNotEmpty()) append("KeyEntities=${globalEntities.joinToString(", ")}; ")
            append("ScienceDiagramsAllowed=$allowsScience. ")
            if (domain == ScriptDomain.COMIC_SUPERHERO) {
                append("COMIC MODE LOCKED: Zero paper-craft/torn-paper FX. Use guided panel pans, comic ink cuts, halftone/speedlines on action hits, and dialogue bubbles. ")
            }
            append("CRITICAL RULE: Direct EVERY scene from the FULL sentence meaning within this global context—never hijack a scene from a single isolated word.")
        }

        return ScriptContextProfile(
            domain = domain,
            eraHint = eraHint,
            globalEntities = globalEntities,
            yearsMentioned = years,
            allowsScienceDiagrams = allowsScience,
            briefForLlm = brief,
            domainConfidence = confidence
        )
    }

    /**
     * Directs an entire script sentence-by-sentence using whole-script context, narrative arc,
     * anti-repetition template rotation, and era-accurate visual prompts.
     */
    fun directWholeScript(fullScript: String, sentences: List<String>): LlmPlanPayload {
        val profile = analyzeWholeScript(fullScript)
        val usedTemplates = mutableListOf<String>()
        val scenes = sentences.mapIndexed { idx, sentence ->
            val dir = directSentence(
                sentence = sentence,
                index = idx,
                total = sentences.size,
                profile = profile,
                previousTemplates = usedTemplates
            )
            usedTemplates.add(dir.visualTemplate)
            LlmScenePayload(
                id = idx + 1,
                line = sentence,
                headline = dir.headline,
                surroundings = dir.surroundings,
                techniqueNote = dir.techniqueNote,
                animation = dir.animation,
                graphicOverlay = dir.graphicOverlay,
                graphicCalloutText = dir.graphicCalloutText,
                sourceCitation = "",
                sfxCue = "auto",
                boardSurface = "none",
                boardLines = emptyList(),
                scienceDiagram = dir.scienceDiagram,
                storyAct = when {
                    idx == 0 -> "what"
                    idx == sentences.size / 2 -> "if"
                    idx == sentences.lastIndex && sentences.size >= 4 -> "why"
                    else -> "none"
                },
                showActBumper = false,
                particlePreset = "none",
                vfxPreset = "none",
                transitionType = dir.transitionType,
                cameraMotion = dir.cameraMotion,
                chapterTitle = "",
                chartDataSpec = dir.dataChartSpec,
                guidedComicPanelPan = profile.domain == ScriptDomain.COMIC_SUPERHERO,
                assets = listOf(
                    LlmAssetPayload("background", dir.backgroundPrompt, "archival background photo"),
                    LlmAssetPayload("main_subject", dir.subjectPrompt, "editorial hero illustration or cutout")
                )
            )
        }
        val title = synthesizeEpisodeTitle(profile, sentences)
        return LlmPlanPayload(title = title, scenes = scenes)
    }

    fun directSentence(
        sentence: String,
        index: Int,
        total: Int,
        profile: ScriptContextProfile,
        previousTemplates: List<String> = emptyList()
    ): SemanticSceneDirection {
        val clean = sentence.trim()
        val lower = clean.lowercase()
        val isComic = profile.domain == ScriptDomain.COMIC_SUPERHERO

        // 1. Classify full-sentence narrative intent, pacing role, and emotional intensity
        val intent = classifySentenceIntent(clean, lower, index, total, profile)
        val pacingRole = computePacingRole(index, total, intent)
        val intensity = computeIntensityScore(clean, lower, intent, pacingRole)

        // 2. Build clean, grammatically complete whole-word headline
        val headline = buildCleanHeadline(clean, intent)

        // 3. Pick best non-rectangular visual template (never repeating previous 2 templates!)
        val yearsInSentence = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").findAll(clean).map { it.value }.distinct().toList()
        val isTimelineBeat = !isComic && ((yearsInSentence.size >= 2) ||
            (profile.yearsMentioned.size >= 2 && (lower.contains("years later") || lower.contains("decades later") || lower.contains("centuries") || lower.contains("timeline") || lower.contains("by ${profile.yearsMentioned.lastOrNull() ?: ""}"))))
        val preferredTemplate = when {
            isComic -> "ARCHED_FILM_GATE"
            isTimelineBeat -> "HISTORICAL_TIMELINE"
            intent == NarrativeIntent.HOOK_QUESTION -> "ARCHED_FILM_GATE"
            intent == NarrativeIntent.HISTORICAL_ESTABLISHMENT -> "FOLDED_MAP_FOLIO"
            intent == NarrativeIntent.JOURNEY_DEPARTURE -> "MAP_ROUTE_JOURNEY"
            intent == NarrativeIntent.CONFLICT_DELAY -> "DIAGONAL_BROADSHEET"
            intent == NarrativeIntent.REVEAL_AFTERMATH || intent == NarrativeIntent.PLOT_TWIST_REVELATION -> "TORN_SCRAPBOOK_COLLAGE"
            intent == NarrativeIntent.SINGLE_CLUE_FOCUS -> "CIRCULAR_LENS_SPOTLIGHT"
            intent == NarrativeIntent.MULTI_THEORY_BREAKDOWN -> "TRIPTYCH_THREE_PANELS"
            intent == NarrativeIntent.COMPARISON_CONTRAST -> "SPLIT_SCREEN_COMPARE"
            intent == NarrativeIntent.DATA_SCALE_PROOF -> "ANIMATED_DATA_CHART"
            intent == NarrativeIntent.SCIENTIFIC_MECHANISM -> "OCTAGON_ARCHIVE_BADGE"
            intent == NarrativeIntent.ACTION_CLIMAX -> "DIAGONAL_BROADSHEET"
            else -> "DETECTIVE_PINBOARD_WEB"
        }
        val rotationPool = listOf(
            "ARCHED_FILM_GATE",
            "FOLDED_MAP_FOLIO",
            "DIAGONAL_BROADSHEET",
            "TORN_SCRAPBOOK_COLLAGE",
            "CIRCULAR_LENS_SPOTLIGHT",
            "DETECTIVE_PINBOARD_WEB",
            "OCTAGON_ARCHIVE_BADGE",
            "FILMSTRIP_CONTACT_SHEET"
        )
        val lastTpl = previousTemplates.lastOrNull()
        val visualTemplate = if (isComic || preferredTemplate != lastTpl) {
            preferredTemplate
        } else {
            rotationPool.firstOrNull { it != lastTpl && it != previousTemplates.getOrNull(previousTemplates.size - 2) }
                ?: rotationPool[index % rotationPool.size]
        }

        // 4. Domain-gated overlays & callouts (NEVER triggers irrelevant stats/diagrams!)
        var graphicOverlay = "none"
        var graphicCalloutText = ""
        var scienceDiagram = "none"
        var mapRouteSpec = ""
        var timelineSpec = ""
        var dataChartSpec = ""

        when (intent) {
            NarrativeIntent.MULTI_THEORY_BREAKDOWN -> {
                graphicOverlay = "cinema_theory_cards"
                graphicCalloutText = extractTheoryItems(clean)
            }
            NarrativeIntent.ACTION_CLIMAX -> {
                if (isComic) {
                    graphicOverlay = "comic_sfx_onomatopoeia"
                    graphicCalloutText = "BAM! " + headline.take(16)
                }
            }
            NarrativeIntent.DIALOGUE_QUOTE -> {
                if (isComic) {
                    graphicOverlay = "comic_speech_bubble"
                    graphicCalloutText = clean.take(64)
                } else {
                    graphicOverlay = "newspaper_quote"
                    graphicCalloutText = clean.take(56)
                }
            }
            NarrativeIntent.PLOT_TWIST_REVELATION -> {
                if (!isComic) {
                    graphicOverlay = if (lower.contains("myth") || lower.contains("lie") || lower.contains("debunk")) {
                        "verdict_stamp_card"
                    } else {
                        "kinetic_highlight"
                    }
                    graphicCalloutText = headline.take(36)
                }
            }
            NarrativeIntent.COMPARISON_CONTRAST -> {
                graphicOverlay = if (isComic && (lower.contains("movie") || lower.contains("mcu") || lower.contains("film"))) {
                    "comic_vs_movie_card"
                } else {
                    "vs_split_screen"
                }
                graphicCalloutText = headline.take(32)
            }
            NarrativeIntent.HISTORICAL_ESTABLISHMENT, NarrativeIntent.DATA_SCALE_PROOF -> {
                if (!isComic) {
                    val statVal = extractNonYearStat(clean)
                    if (statVal != null) {
                        graphicOverlay = "stat_counter"
                        graphicCalloutText = statVal
                    }
                    if (intent == NarrativeIntent.DATA_SCALE_PROOF) {
                        dataChartSpec = buildDataChartSpec(clean, profile)
                    }
                }
            }
            NarrativeIntent.JOURNEY_DEPARTURE -> {
                if (!isComic) {
                    mapRouteSpec = extractMapRoute(clean, profile)
                }
            }
            NarrativeIntent.SINGLE_CLUE_FOCUS -> {
                if (!isComic) {
                    graphicOverlay = "highlight_circle"
                    graphicCalloutText = extractClueWord(clean)
                }
            }
            NarrativeIntent.SCIENTIFIC_MECHANISM -> {
                if (profile.allowsScienceDiagrams) {
                    scienceDiagram = inferContextualScienceDiagram(lower)
                }
            }
            else -> Unit
        }

        if (visualTemplate == "HISTORICAL_TIMELINE" && profile.yearsMentioned.isNotEmpty()) {
            timelineSpec = profile.yearsMentioned.take(4).mapIndexed { i, yr ->
                val label = when {
                    i == 0 -> profile.globalEntities.firstOrNull()?.uppercase()?.take(16) ?: "ORIGIN"
                    i == profile.yearsMentioned.take(4).lastIndex -> "TURNING POINT"
                    else -> "ESCALATION"
                }
                "$yr: $label"
            }.joinToString(" | ")
        }

        // 5. Synthesize whole-sentence, era-aware visual prompts
        val (bgPrompt, subjPrompt) = synthesizeVisualPrompts(clean, intent, profile)

        // 6. Pick 1-3 high-impact caption words to emphasize in crimson/gold + micro-foley
        val emphasizedWords = extractEmphasizedWords(clean, intent)

        val animation = if (isComic) {
            when (intent) {
                NarrativeIntent.ACTION_CLIMAX, NarrativeIntent.PLOT_TWIST_REVELATION -> "collage_burst"
                NarrativeIntent.HOOK_QUESTION, NarrativeIntent.DIALOGUE_QUOTE -> "pop_in"
                else -> "ken_burns"
            }
        } else {
            when (intent) {
                NarrativeIntent.HOOK_QUESTION -> VoxDirectorPlaybook.pickBestAnimationForLine(clean, index, profile.domain)
                NarrativeIntent.SINGLE_CLUE_FOCUS -> "kraft_envelope_reveal"
                NarrativeIntent.CONFLICT_DELAY -> "crumpled_paper_unfold"
                NarrativeIntent.ACTION_CLIMAX -> "grid_shatter_3d"
                NarrativeIntent.PLOT_TWIST_REVELATION -> "torn_paper_slap"
                NarrativeIntent.MULTI_THEORY_BREAKDOWN, NarrativeIntent.COMPARISON_CONTRAST -> "pull_tab_reveal"
                NarrativeIntent.DATA_SCALE_PROOF -> "origami_diamond_fold"
                NarrativeIntent.HISTORICAL_ESTABLISHMENT -> "popup_book_fold"
                NarrativeIntent.REVEAL_AFTERMATH -> "paper_unfold_3d"
                else -> VoxDirectorPlaybook.pickBestAnimationForLine(clean, index, profile.domain)
            }
        }
        val cameraMotion = when (intent) {
            NarrativeIntent.HOOK_QUESTION, NarrativeIntent.SINGLE_CLUE_FOCUS,
            NarrativeIntent.REVEAL_AFTERMATH, NarrativeIntent.ACTION_CLIMAX,
            NarrativeIntent.PLOT_TWIST_REVELATION -> "zoom_in"
            NarrativeIntent.JOURNEY_DEPARTURE -> "pan_lr"
            NarrativeIntent.CONFLICT_DELAY -> "pan_rl"
            NarrativeIntent.CLOSING_REFLECTION -> "zoom_out"
            else -> if (index % 2 == 0) "zoom_in" else "zoom_out"
        }
        val transitionType = if (isComic) {
            when {
                index == 0 -> "hard_cut"
                intent == NarrativeIntent.ACTION_CLIMAX -> "flash_white"
                intent == NarrativeIntent.PLOT_TWIST_REVELATION -> "whip_pan"
                else -> if (index % 2 == 0) "hard_cut" else "whip_pan"
            }
        } else {
            when {
                // v15.4.0 Fix: NEVER fade from black on Scene 1 hook!
                index == 0 -> "torn_collage_burst"
                intent == NarrativeIntent.SINGLE_CLUE_FOCUS -> "torn_window_peek"
                intent == NarrativeIntent.REVEAL_AFTERMATH || intent == NarrativeIntent.PLOT_TWIST_REVELATION -> "paper_portal_zoom"
                intent == NarrativeIntent.ACTION_CLIMAX -> "flash_white"
                else -> VoxDirectorPlaybook.inferTransitionType(clean, "none", index, "")
            }
        }

        return SemanticSceneDirection(
            intent = intent,
            headline = headline,
            visualTemplate = visualTemplate,
            animation = animation,
            cameraMotion = cameraMotion,
            transitionType = transitionType,
            graphicOverlay = graphicOverlay,
            graphicCalloutText = graphicCalloutText,
            scienceDiagram = scienceDiagram,
            mapRouteSpec = mapRouteSpec,
            timelineSpec = timelineSpec,
            dataChartSpec = dataChartSpec,
            emphasizedWords = emphasizedWords,
            backgroundPrompt = bgPrompt,
            subjectPrompt = subjPrompt,
            surroundings = "${profile.eraHint}, ${intent.label.lowercase()}",
            techniqueNote = "${pacingRole.badge} (Energy $intensity/10) • ${profile.domain.label} → ${intent.label}",
            pacingRole = pacingRole,
            intensityScore = intensity
        )
    }

    fun classifySentenceIntent(
        clean: String,
        lower: String,
        index: Int,
        total: Int,
        profile: ScriptContextProfile
    ): NarrativeIntent {
        val hasColon = clean.contains(":")
        val hasMultipleOptions = lower.contains("three theories") || lower.contains("theories:") ||
            lower.contains("possibilities") || (hasColon && lower.contains(" or ") && clean.count { it == ',' } >= 1)
        val hasQuotes = clean.contains("\"") || clean.contains("“") || lower.contains(" whispered") ||
            lower.contains(" screamed") || lower.contains(" shouted") || lower.contains(" replied")

        return when {
            index == 0 && (clean.endsWith("?") || lower.startsWith("what if") || lower.startsWith("how did") ||
                lower.startsWith("why did") || lower.contains("vanished without") || lower.contains("nobody knows") ||
                lower.contains("never knew") || lower.contains("imagine")) ->
                NarrativeIntent.HOOK_QUESTION
            hasMultipleOptions ->
                NarrativeIntent.MULTI_THEORY_BREAKDOWN
            lower.contains("turns out") || lower.contains("plot twist") || lower.contains("little did") ||
                lower.contains("the truth is") || lower.contains("secretly") || lower.contains("betrayed") ||
                lower.contains("was a lie") || lower.contains("that's a myth") || lower.contains("debunked") ||
                lower.contains("realized the truth") ->
                NarrativeIntent.PLOT_TWIST_REVELATION
            lower.contains("punched") || lower.contains("slammed") || lower.contains("exploded") ||
                lower.contains("shattered") || lower.contains("blasted") || lower.contains("ambushed") ||
                lower.contains("showdown") || lower.contains("final battle") || lower.contains("fought") ||
                lower.contains("smashed") || lower.contains("struck") ->
                NarrativeIntent.ACTION_CLIMAX
            hasQuotes ->
                NarrativeIntent.DIALOGUE_QUOTE
            lower.contains("only clue") || lower.contains("carved into") || lower.contains("left behind") ||
                lower.contains("single word") || lower.contains("smoking gun") || lower.contains("redacted") ->
                NarrativeIntent.SINGLE_CLUE_FOCUS
            lower.contains("versus") || lower.contains(" vs ") || lower.contains("unlike ") ||
                lower.contains("compared to") || lower.contains("stronger than") ->
                NarrativeIntent.COMPARISON_CONTRAST
            lower.contains("sailed back") || lower.contains("set sail") || lower.contains("voyage") ||
                lower.contains("route") || lower.contains("crossed the") || lower.contains("ship sailed") ||
                lower.contains("flew from") || lower.contains("traveled to") ->
                NarrativeIntent.JOURNEY_DEPARTURE
            lower.contains("war delayed") || lower.contains("delayed") || lower.contains("blockade") ||
                lower.contains("trapped") || lower.contains("attacked") || lower.contains("storm") ||
                lower.contains("disaster") || lower.contains("collapsed") ->
                NarrativeIntent.CONFLICT_DELAY
            lower.contains("finally arrived") || lower.contains("completely empty") || lower.contains("no sign") ||
                lower.contains("found nothing") || lower.contains("abandoned") || lower.contains("aftermath") ->
                NarrativeIntent.REVEAL_AFTERMATH
            profile.allowsScienceDiagrams && Regex("\\b(orbit|gravity|electron|atom|dna|wavelength|frequency|equation|formula|relativity)\\b").containsMatchIn(lower) ->
                NarrativeIntent.SCIENTIFIC_MECHANISM
            Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").containsMatchIn(clean) && extractNonYearStat(clean) != null ->
                NarrativeIntent.HISTORICAL_ESTABLISHMENT
            Regex("\\b([0-9]+%|percent|million|billion|trillion|times faster|tripled|doubled)\\b").containsMatchIn(lower) ->
                NarrativeIntent.DATA_SCALE_PROOF
            index == total - 1 && total >= 3 ->
                NarrativeIntent.CLOSING_REFLECTION
            else -> NarrativeIntent.HISTORICAL_ESTABLISHMENT
        }
    }

    fun computePacingRole(index: Int, total: Int, intent: NarrativeIntent): PacingRole {
        if (index == 0) return PacingRole.HOOK_0_3S
        if (total > 1 && index == total - 1) return PacingRole.PAYOFF_LOOP
        if (intent == NarrativeIntent.ACTION_CLIMAX) return PacingRole.CLIMAX_IMPACT
        if (intent == NarrativeIntent.PLOT_TWIST_REVELATION) return PacingRole.TWIST_REVEAL
        if (total >= 4 && index == total / 2) return PacingRole.MID_REHOOK
        val progress = if (total > 1) index.toFloat() / (total - 1).toFloat() else 0.5f
        return when {
            progress < 0.30f -> PacingRole.ESTABLISH
            progress >= 0.72f -> PacingRole.CLIMAX_IMPACT
            else -> PacingRole.ESCALATION
        }
    }

    fun computeIntensityScore(clean: String, lower: String, intent: NarrativeIntent, role: PacingRole): Int {
        var score = role.targetEnergy
        if (clean.endsWith("!")) score += 1
        if (clean.endsWith("?")) score += 1
        if (Regex("\\b(shock|explode|impossible|deadly|never|secret|betray|destroy|shatter|insane|crazy|instant)\\b").containsMatchIn(lower)) {
            score += 1
        }
        if (lower.contains("quiet") || lower.contains("silence") || lower.contains("pause") || lower.contains("calm")) {
            score -= 3
        }
        if (intent == NarrativeIntent.ACTION_CLIMAX || intent == NarrativeIntent.PLOT_TWIST_REVELATION) {
            score = maxOf(score, 9)
        }
        return score.coerceIn(2, 10)
    }

    private fun buildCleanHeadline(sentence: String, intent: NarrativeIntent): String {
        val cleaned = sentence.trim().replace(Regex("\\s+"), " ")
        val colonIdx = cleaned.indexOf(':')
        if (colonIdx in 3..42 && colonIdx < cleaned.lastIndex) {
            val after = cleaned.substring(colonIdx + 1).trim().trimEnd('.', '!', '?')
            val before = cleaned.substring(0, colonIdx).trim()
            if (after.length in 3..26 && !after.contains(",")) {
                val lead = before.split(" ").takeLast(3).joinToString(" ")
                return "$lead: $after".uppercase()
            }
        }
        val words = cleaned.trimEnd('.', '!', '?', ',', ';').split(" ").filter { it.isNotBlank() }
        if (words.size <= 5) return words.joinToString(" ").uppercase()
        val picked = when (intent) {
            NarrativeIntent.MULTI_THEORY_BREAKDOWN -> words.take(4)
            NarrativeIntent.HOOK_QUESTION -> words.take(5)
            else -> words.take(5)
        }
        return picked.joinToString(" ").trimEnd(',', ';', ':').uppercase()
    }

    private fun synthesizeVisualPrompts(
        sentence: String,
        intent: NarrativeIntent,
        profile: ScriptContextProfile
    ): Pair<String, String> {
        val anchorEntity = profile.globalEntities.firstOrNull { !it.equals("What", true) && !it.equals("When", true) } ?: ""
        val coreTerms = sentence
            .replace(Regex("[^A-Za-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 4 && it.lowercase() !in STOP_WORDS }
            .distinct()
            .take(5)
            .joinToString(" ")

        val bg = when {
            profile.domain == ScriptDomain.COMIC_SUPERHERO -> "dramatic comic city skyline halftone shadows ${profile.eraHint}"
            profile.domain == ScriptDomain.TECH_AI_STARTUP -> "dark glowing tech studio glass interface ${profile.eraHint}"
            intent == NarrativeIntent.JOURNEY_DEPARTURE -> "antique maritime parchment map ocean compass ${profile.eraHint}"
            intent == NarrativeIntent.CONFLICT_DELAY -> "vintage dark archival newspaper broadsheet stormy sea ${profile.eraHint}"
            intent == NarrativeIntent.REVEAL_AFTERMATH -> "misty abandoned historical settlement dusk atmosphere ${profile.eraHint}"
            intent == NarrativeIntent.SINGLE_CLUE_FOCUS -> "aged dark wood texture archival dossier spotlight ${profile.eraHint}"
            intent == NarrativeIntent.MULTI_THEORY_BREAKDOWN -> "detective corkboard parchment notes archival desk ${profile.eraHint}"
            else -> "aged archival parchment desk texture ${profile.eraHint}"
        }

        val subj = listOf(anchorEntity, coreTerms, profile.eraHint)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .take(96)

        return bg.take(90) to subj
    }

    private fun extractNonYearStat(sentence: String): String? {
        val matches = Regex("\\b([0-9][0-9,.]*\\s*(?:%|percent|million|billion|trillion|thousand|colonists|people|ships|years|miles|km)?)\\b", RegexOption.IGNORE_CASE)
            .findAll(sentence)
            .map { it.value.trim() }
            .toList()
        for (m in matches) {
            val pureNum = m.replace(Regex("[^0-9]"), "").toIntOrNull()
            if (pureNum != null && pureNum in 1100..2099 && m.all { it.isDigit() }) continue
            if (pureNum != null && pureNum > 0) return m.uppercase()
        }
        return null
    }

    private fun extractTheoryItems(sentence: String): String {
        val afterColon = if (sentence.contains(":")) sentence.substringAfter(":").trim() else sentence
        val rawParts = afterColon
            .replace(" or ", ", ", ignoreCase = true)
            .replace(" and ", ", ", ignoreCase = true)
            .split(",")
            .map { it.trim().trimEnd('.', '!', '?').uppercase() }
            .filter { it.length >= 4 }
            .take(3)
        return if (rawParts.size >= 2) rawParts.joinToString(" | ") else "THEORY 1 | THEORY 2 | THEORY 3"
    }

    private fun extractClueWord(sentence: String): String {
        val allCaps = Regex("\\b[A-Z]{4,}\\b").find(sentence)?.value
        if (allCaps != null) return allCaps
        if (sentence.contains(":")) {
            val tail = sentence.substringAfter(":").trim().trimEnd('.', '!', '?')
            if (tail.length in 3..24) return tail.uppercase()
        }
        return "KEY CLUE"
    }

    private fun extractMapRoute(sentence: String, profile: ScriptContextProfile): String {
        val toMatch = Regex("\\bto\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)").find(sentence)?.groupValues?.get(1)
        val fromMatch = Regex("\\bfrom\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)").find(sentence)?.groupValues?.get(1)
        if (fromMatch != null && toMatch != null) return "$fromMatch -> $toMatch"
        if (toMatch != null) {
            val origin = profile.globalEntities.firstOrNull { !it.equals(toMatch, true) } ?: "ORIGIN"
            return "$origin -> $toMatch"
        }
        val e0 = profile.globalEntities.getOrNull(0) ?: "ORIGIN"
        val e1 = profile.globalEntities.getOrNull(1) ?: "DESTINATION"
        return "$e0 -> $e1"
    }

    private fun buildDataChartSpec(sentence: String, profile: ScriptContextProfile): String {
        val y0 = profile.yearsMentioned.getOrNull(0) ?: "START"
        val y1 = profile.yearsMentioned.getOrNull(1) ?: "END"
        val stat = extractNonYearStat(sentence)?.replace(Regex("[^0-9.]"), "") ?: "100"
        return "$y0: $stat | $y1: 0"
    }

    private fun extractEmphasizedWords(sentence: String, intent: NarrativeIntent): String {
        val picked = mutableListOf<String>()
        Regex("\\b[A-Z]{4,}\\b").findAll(sentence).forEach { picked.add(it.value.lowercase()) }
        extractNonYearStat(sentence)?.split(" ")?.firstOrNull()?.let { picked.add(it.lowercase()) }
        val powerWords = setOf(
            "vanished", "empty", "war", "clue", "carved", "secret", "mystery", "theories",
            "drought", "impossible", "never", "disappeared", "destroyed", "discovered", "shocking",
            "betrayed", "truth", "lie", "myth", "debunked", "shattered", "exploded", "billion",
            "million", "trillion", "deadly", "hidden", "vigilante", "villain", "revenge", "twist"
        )
        sentence.replace(Regex("[^A-Za-z0-9\\s]"), " ").split(Regex("\\s+")).forEach { w ->
            if (w.lowercase() in powerWords) picked.add(w.lowercase())
        }
        if (picked.isEmpty() && (intent == NarrativeIntent.HOOK_QUESTION || intent == NarrativeIntent.PLOT_TWIST_REVELATION)) {
            sentence.split(Regex("\\s+")).lastOrNull()?.replace(Regex("[^A-Za-z0-9]"), "")?.lowercase()?.let {
                if (it.length >= 4) picked.add(it)
            }
        }
        return picked.distinct().take(3).joinToString(", ")
    }

    private fun inferContextualScienceDiagram(lower: String): String = when {
        lower.contains("orbit") || lower.contains("gravity") || lower.contains("planet") -> "orbit_gravity"
        lower.contains("atom") || lower.contains("electron") || lower.contains("proton") -> "atom_particles"
        lower.contains("dna") || lower.contains("helix") || lower.contains("gene") -> "dna_helix"
        lower.contains("wavelength") || lower.contains("frequency") || lower.contains("oscillat") -> "wave_frequency"
        lower.contains("equation") || lower.contains("formula") -> "equation_morph"
        else -> "none"
    }

    private fun synthesizeEpisodeTitle(profile: ScriptContextProfile, sentences: List<String>): String {
        val firstHook = sentences.firstOrNull()?.trim().orEmpty()
        if (firstHook.isNotBlank()) {
            val cleaned = firstHook
                .replace(Regex("[.]{2,}"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.length <= 54) return cleaned
            val shortHook = cleaned.split(" ").take(8).joinToString(" ").trimEnd(',', ';', ':', '-')
            if (shortHook.length >= 10) return shortHook
        }
        val leadEntity = profile.globalEntities.firstOrNull()
        return when {
            leadEntity != null -> "What, If and Why: $leadEntity"
            else -> "What, If and Why?"
        }
    }

    private fun scoreCluster(lower: String, wordTokens: Set<String>, terms: List<String>): Int =
        terms.count { term ->
            if (' ' in term || '-' in term || '#' in term || term.length >= 6) {
                lower.contains(term)
            } else {
                term in wordTokens || "${term}s" in wordTokens
            }
        }
}
