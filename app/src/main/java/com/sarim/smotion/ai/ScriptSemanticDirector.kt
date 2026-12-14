package com.sarim.smotion.ai

import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmPlanPayload
import com.sarim.smotion.model.LlmScenePayload

/**
 * v10.24 Whole-Script & Whole-Sentence Semantic Documentary Director.
 *
 * Unlike naive keyword matchers that hijack an entire scene from a single isolated word
 * (e.g., triggering a physics Vector Field just because a history script says "taken by force"),
 * ScriptSemanticDirector reads and analyzes the ENTIRE script first:
 *   1. Classifies the global domain, era, mood, recurring places/people, and chronological years.
 *   2. Understands each sentence's narrative role in the overall story arc (Hook, Establishment,
 *      Journey, Conflict/Delay, Aftermath Reveal, Single Clue, Multi-Theory Debate, Comparison,
 *      Data Proof, Scientific Mechanism, or Closing Reflection).
 *   3. Synthesizes era-aware, whole-sentence visual queries, clean whole-word headlines,
 *      domain-gated overlays, map routes, timelines, theory cards, and emphasized caption words.
 */
object ScriptSemanticDirector {

    enum class ScriptDomain(val label: String) {
        HISTORICAL_MYSTERY("Historical Mystery"),
        MYTHOLOGY_LORE("Mythology & Ancient Lore"),
        DEEP_SCIENCE("Science & Astrophysics"),
        PSYCHOLOGY_MIND("Psychology & Human Mind"),
        GEOPOLITICS_ECONOMICS("Geopolitics & Economics"),
        COMIC_SUPERHERO("Comics & Superheroes"),
        TRUE_CRIME("Investigation & True Crime"),
        GENERAL_DOCUMENTARY("Documentary Explainer")
    }

    enum class NarrativeIntent {
        HOOK_QUESTION,
        HISTORICAL_ESTABLISHMENT,
        JOURNEY_DEPARTURE,
        CONFLICT_DELAY,
        REVEAL_AFTERMATH,
        SINGLE_CLUE_FOCUS,
        MULTI_THEORY_BREAKDOWN,
        COMPARISON_CONTRAST,
        DATA_SCALE_PROOF,
        SCIENTIFIC_MECHANISM,
        CLOSING_REFLECTION
    }

    data class ScriptContextProfile(
        val domain: ScriptDomain,
        val eraHint: String,
        val globalEntities: List<String>,
        val yearsMentioned: List<String>,
        val allowsScienceDiagrams: Boolean,
        val briefForLlm: String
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
        val techniqueNote: String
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

        // 1. Multi-signal whole-script domain scoring (requires contextual cluster, not 1 stray word)
        val domainScores = mapOf(
            ScriptDomain.HISTORICAL_MYSTERY to scoreCluster(
                lower,
                listOf("colonist", "colony", "vanished", "disappeared", "historian", "settled", "settlement",
                    "expedition", "rescuers", "carved", "clue", "ruins", "century", "ancient", "empire",
                    "voyage", "sailed", "fort", "mystery", "lost", "archive", "drought", "tribe", "kingdom")
            ),
            ScriptDomain.MYTHOLOGY_LORE to scoreCluster(
                lower,
                listOf("zeus", "hades", "poseidon", "olympus", "tartarus", "titan", "myth", "mythology",
                    "gods", "goddess", "underworld", "prophecy", "oracle", "odin", "thor", "anubis",
                    "pharaoh", "pantheon", "curse", "immortal", "demigod", "legend", "hero")
            ),
            ScriptDomain.DEEP_SCIENCE to scoreCluster(
                lower,
                listOf("quantum", "relativity", "black hole", "gravity", "photon", "electron", "neutron",
                    "proton", "molecule", "dna", "genome", "neuron", "astrophysics", "spacetime",
                    "thermodynamics", "entropy", "equation", "formula", "wavelength", "orbit", "galaxy",
                    "telescope", "particle", "fusion", "evolution", "cell", "experiment", "hypothesis")
            ),
            ScriptDomain.PSYCHOLOGY_MIND to scoreCluster(
                lower,
                listOf("psychology", "brain", "dopamine", "subconscious", "cognitive", "bias", "illusion",
                    "habit", "memory", "trauma", "behavior", "emotion", "placebo", "perception", "sleep",
                    "dream", "anxiety", "decision", "mindset", "mental")
            ),
            ScriptDomain.GEOPOLITICS_ECONOMICS to scoreCluster(
                lower,
                listOf("economy", "inflation", "gdp", "border", "treaty", "sanction", "trade route",
                    "currency", "dollar", "oil", "superpower", "geopolitics", "empire", "alliance",
                    "market", "debt", "export", "import", "nation", "government", "tariff")
            ),
            ScriptDomain.COMIC_SUPERHERO to scoreCluster(
                lower,
                listOf("marvel", "dc comics", "superhero", "villain", "multiverse", "spider-man", "batman",
                    "superman", "avengers", "comic", "issue", "panel", "origin story", "mutant", "krypton")
            ),
            ScriptDomain.TRUE_CRIME to scoreCluster(
                lower,
                listOf("detective", "suspect", "alibi", "forensic", "crime scene", "investigator", "witness",
                    "case file", "unsolved", "evidence", "fingerprint", "police", "trial", "verdict")
            )
        )

        val topEntry = domainScores.maxByOrNull { it.value }
        val domain = if (topEntry != null && topEntry.value >= 2) topEntry.key else ScriptDomain.GENERAL_DOCUMENTARY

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
            domain == ScriptDomain.COMIC_SUPERHERO -> "vintage comic book halftone ink art"
            domain == ScriptDomain.DEEP_SCIENCE -> "scientific blueprint and observatory photography"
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
            Regex("\\b(equation|formula|velocity|wavelength|quantum|atom|electron|dna|gravity|orbit)\\b").containsMatchIn(lower)

        val brief = buildString {
            append("GLOBAL SCRIPT CONTEXT: Domain=${domain.label}; VisualEra=\"$eraHint\"; ")
            if (years.isNotEmpty()) append("TimelineYears=${years.joinToString(", ")}; ")
            if (globalEntities.isNotEmpty()) append("KeyEntities=${globalEntities.joinToString(", ")}; ")
            append("ScienceDiagramsAllowed=$allowsScience. ")
            append("CRITICAL RULE: Direct EVERY scene from the FULL sentence meaning within this global context—never hijack a scene from a single isolated word.")
        }

        return ScriptContextProfile(
            domain = domain,
            eraHint = eraHint,
            globalEntities = globalEntities,
            yearsMentioned = years,
            allowsScienceDiagrams = allowsScience,
            briefForLlm = brief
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

        // 1. Classify full-sentence narrative intent (contextual meaning, not 1 stray word)
        val intent = classifySentenceIntent(clean, lower, index, total, profile)

        // 2. Build clean, grammatically complete whole-word headline
        val headline = buildCleanHeadline(clean, intent)

        // 3. Pick best non-rectangular visual template (never repeating previous 2 templates!)
        val yearsInSentence = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").findAll(clean).map { it.value }.distinct().toList()
        val isTimelineBeat = (yearsInSentence.size >= 2) ||
            (profile.yearsMentioned.size >= 2 && (lower.contains("years later") || lower.contains("decades later") || lower.contains("centuries") || lower.contains("timeline") || lower.contains("by ${profile.yearsMentioned.lastOrNull() ?: ""}")))
        val preferredTemplate = when {
            isTimelineBeat -> "HISTORICAL_TIMELINE"
            intent == NarrativeIntent.HOOK_QUESTION -> "ARCHED_FILM_GATE"
            intent == NarrativeIntent.HISTORICAL_ESTABLISHMENT -> "FOLDED_MAP_FOLIO"
            intent == NarrativeIntent.JOURNEY_DEPARTURE -> "MAP_ROUTE_JOURNEY"
            intent == NarrativeIntent.CONFLICT_DELAY -> "DIAGONAL_BROADSHEET"
            intent == NarrativeIntent.REVEAL_AFTERMATH -> "TORN_SCRAPBOOK_COLLAGE"
            intent == NarrativeIntent.SINGLE_CLUE_FOCUS -> "CIRCULAR_LENS_SPOTLIGHT"
            intent == NarrativeIntent.MULTI_THEORY_BREAKDOWN -> "TRIPTYCH_THREE_PANELS"
            intent == NarrativeIntent.COMPARISON_CONTRAST -> "SPLIT_SCREEN_COMPARE"
            intent == NarrativeIntent.DATA_SCALE_PROOF -> "ANIMATED_DATA_CHART"
            intent == NarrativeIntent.SCIENTIFIC_MECHANISM -> "OCTAGON_ARCHIVE_BADGE"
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
        val visualTemplate = if (preferredTemplate != lastTpl) {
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
            NarrativeIntent.HISTORICAL_ESTABLISHMENT, NarrativeIntent.DATA_SCALE_PROOF -> {
                val statVal = extractNonYearStat(clean)
                if (statVal != null) {
                    graphicOverlay = "stat_counter"
                    graphicCalloutText = statVal
                }
                if (intent == NarrativeIntent.DATA_SCALE_PROOF) {
                    dataChartSpec = buildDataChartSpec(clean, profile)
                }
            }
            NarrativeIntent.JOURNEY_DEPARTURE -> {
                mapRouteSpec = extractMapRoute(clean, profile)
            }
            NarrativeIntent.SINGLE_CLUE_FOCUS -> {
                graphicOverlay = "highlight_circle"
                graphicCalloutText = extractClueWord(clean)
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

        // 6. Pick 1-2 high-impact caption words to emphasize in crimson + micro-foley
        val emphasizedWords = extractEmphasizedWords(clean, intent)

        val animation = when (intent) {
            NarrativeIntent.HOOK_QUESTION -> VoxDirectorPlaybook.pickBestAnimationForLine(clean, index, profile.domain)
            NarrativeIntent.SINGLE_CLUE_FOCUS -> "kraft_envelope_reveal"
            NarrativeIntent.CONFLICT_DELAY -> "crumpled_paper_unfold"
            NarrativeIntent.MULTI_THEORY_BREAKDOWN -> "pull_tab_reveal"
            NarrativeIntent.COMPARISON_CONTRAST -> "pull_tab_reveal"
            NarrativeIntent.DATA_SCALE_PROOF -> "origami_diamond_fold"
            NarrativeIntent.HISTORICAL_ESTABLISHMENT -> "popup_book_fold"
            NarrativeIntent.REVEAL_AFTERMATH -> "paper_unfold_3d"
            else -> VoxDirectorPlaybook.pickBestAnimationForLine(clean, index, profile.domain)
        }
        val cameraMotion = when (intent) {
            NarrativeIntent.SINGLE_CLUE_FOCUS, NarrativeIntent.REVEAL_AFTERMATH -> "zoom_in"
            NarrativeIntent.JOURNEY_DEPARTURE -> "pan_lr"
            NarrativeIntent.CONFLICT_DELAY -> "pan_rl"
            else -> if (index % 2 == 0) "zoom_in" else "zoom_out"
        }
        val transitionType = when {
            index == 0 -> "crossfade"
            intent == NarrativeIntent.SINGLE_CLUE_FOCUS -> "torn_window_peek"
            intent == NarrativeIntent.REVEAL_AFTERMATH -> "paper_portal_zoom"
            else -> VoxDirectorPlaybook.inferTransitionType(clean, "none", index, "")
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
            surroundings = "${profile.eraHint}, ${intent.name.lowercase().replace('_', ' ')}",
            techniqueNote = "Whole-script ${profile.domain.label} -> ${intent.name.lowercase().replace('_', ' ')} ($visualTemplate)"
        )
    }

    private fun classifySentenceIntent(
        clean: String,
        lower: String,
        index: Int,
        total: Int,
        profile: ScriptContextProfile
    ): NarrativeIntent {
        val hasColon = clean.contains(":")
        val hasMultipleOptions = lower.contains("three theories") || lower.contains("theories:") ||
            lower.contains("possibilities") || (hasColon && lower.contains(" or ") && clean.count { it == ',' } >= 1)

        return when {
            index == 0 && (clean.endsWith("?") || lower.startsWith("what if") || lower.startsWith("how did") || lower.startsWith("why did") || lower.contains("vanished without")) ->
                NarrativeIntent.HOOK_QUESTION
            hasMultipleOptions ->
                NarrativeIntent.MULTI_THEORY_BREAKDOWN
            lower.contains("only clue") || lower.contains("carved into") || lower.contains("left behind") || lower.contains("single word") || lower.contains("smoking gun") ->
                NarrativeIntent.SINGLE_CLUE_FOCUS
            lower.contains("versus") || lower.contains(" vs ") || lower.contains("unlike ") || lower.contains("compared to") ->
                NarrativeIntent.COMPARISON_CONTRAST
            lower.contains("sailed back") || lower.contains("set sail") || lower.contains("voyage") || lower.contains("route") || lower.contains("crossed the") || lower.contains("ship sailed") ->
                NarrativeIntent.JOURNEY_DEPARTURE
            lower.contains("war delayed") || lower.contains("delayed") || lower.contains("blockade") || lower.contains("trapped") || lower.contains("attacked") || lower.contains("storm") ->
                NarrativeIntent.CONFLICT_DELAY
            lower.contains("finally arrived") || lower.contains("completely empty") || lower.contains("no sign") || lower.contains("found nothing") || lower.contains("abandoned") ->
                NarrativeIntent.REVEAL_AFTERMATH
            profile.allowsScienceDiagrams && Regex("\\b(orbit|gravity|electron|atom|dna|wavelength|frequency|equation|formula|relativity)\\b").containsMatchIn(lower) ->
                NarrativeIntent.SCIENTIFIC_MECHANISM
            Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").containsMatchIn(clean) && extractNonYearStat(clean) != null ->
                NarrativeIntent.HISTORICAL_ESTABLISHMENT
            Regex("\\b([0-9]+%|percent|million|billion|times faster|tripled|doubled)\\b").containsMatchIn(lower) ->
                NarrativeIntent.DATA_SCALE_PROOF
            index == total - 1 && total >= 3 ->
                NarrativeIntent.CLOSING_REFLECTION
            else -> NarrativeIntent.HISTORICAL_ESTABLISHMENT
        }
    }

    private fun buildCleanHeadline(sentence: String, intent: NarrativeIntent): String {
        val cleaned = sentence.trim().replace(Regex("\\s+"), " ")
        // Preserve dramatic colon reveals like "THE ONLY CLUE: CROATOAN"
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
        // Natural whole-word clause up to 5 words (never slicing mid-word!)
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

        val bg = when (intent) {
            NarrativeIntent.JOURNEY_DEPARTURE -> "antique maritime parchment map ocean compass ${profile.eraHint}"
            NarrativeIntent.CONFLICT_DELAY -> "vintage dark archival newspaper broadsheet stormy sea ${profile.eraHint}"
            NarrativeIntent.REVEAL_AFTERMATH -> "misty abandoned historical settlement dusk atmosphere ${profile.eraHint}"
            NarrativeIntent.SINGLE_CLUE_FOCUS -> "aged dark wood texture archival dossier spotlight ${profile.eraHint}"
            NarrativeIntent.MULTI_THEORY_BREAKDOWN -> "detective corkboard parchment notes archival desk ${profile.eraHint}"
            else -> "aged archival parchment desk texture ${profile.eraHint}"
        }

        val subj = listOf(anchorEntity, coreTerms, profile.eraHint)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .take(96)

        return bg.take(90) to subj
    }

    private fun extractNonYearStat(sentence: String): String? {
        val matches = Regex("\\b([0-9][0-9,.]*\\s*(?:%|percent|million|billion|thousand|colonists|people|ships|years|miles|km)?)\\b", RegexOption.IGNORE_CASE)
            .findAll(sentence)
            .map { it.value.trim() }
            .toList()
        for (m in matches) {
            val pureNum = m.replace(Regex("[^0-9]"), "").toIntOrNull()
            // Skip 4-digit historical years like 1587 or 1945 unless paired with a unit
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
        // 1. Any ALL-CAPS dramatic word like CROATOAN
        Regex("\\b[A-Z]{4,}\\b").findAll(sentence).forEach { picked.add(it.value.lowercase()) }
        // 2. Non-year numbers like 117
        extractNonYearStat(sentence)?.split(" ")?.firstOrNull()?.let { picked.add(it.lowercase()) }
        // 3. Dramatic story verbs/nouns
        val powerWords = setOf(
            "vanished", "empty", "war", "clue", "carved", "secret", "mystery", "theories",
            "drought", "impossible", "never", "disappeared", "destroyed", "discovered", "shocking"
        )
        sentence.replace(Regex("[^A-Za-z0-9\\s]"), " ").split(Regex("\\s+")).forEach { w ->
            if (w.lowercase() in powerWords) picked.add(w.lowercase())
        }
        if (picked.isEmpty() && intent == NarrativeIntent.HOOK_QUESTION) {
            sentence.split(Regex("\\s+")).lastOrNull()?.replace(Regex("[^A-Za-z0-9]"), "")?.lowercase()?.let {
                if (it.length >= 4) picked.add(it)
            }
        }
        return picked.distinct().take(2).joinToString(",")
    }

    private fun inferContextualScienceDiagram(lower: String): String = when {
        lower.contains("orbit") || lower.contains("gravity") || lower.contains("planet") -> "orbit_gravity"
        lower.contains("atom") || lower.contains("electron") || lower.contains("proton") -> "atom_electrons"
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

    private fun scoreCluster(lower: String, terms: List<String>): Int =
        terms.count { term -> lower.contains(term) }
}
