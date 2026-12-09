package com.sarim.smotion.ai

import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmScenePayload
import com.sarim.smotion.model.SceneSfxCue
import com.sarim.smotion.model.BoardSurface
import com.sarim.smotion.model.ScienceDiagramType
import com.sarim.smotion.model.StoryAct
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

3. DOCUMENTARY SOURCE CITATION & SFX CUE:
   - "sourceCitation": When referencing science, history, or research, add a crisp editorial footer like "Source: NASA / JPL" or "Source: Nature Physics" (empty string "" if purely conversational).
   - "sfxCue": Pick one of: "paper_rip", "camera_shutter", "typewriter_ding", "sci_fi_ping", "chalk_scratch", "dramatic_boom", or "auto".

4. FULL SURROUNDINGS AWARENESS (3-LAYER RULE):
   Every scene MUST ask for 3 explicit layers even if the script only hints at them:
   - "background": Environment / lab / cosmos / archival backdrop (recommend photo or video clip).
   - "main_subject": Central hero cutout (photo or PNG cutout).
   - "prop_overlay": Secondary texture, reaction GIF, diagram arrow, or accent prop.

GOLDEN EXAMPLE (follow this exact JSON schema and craft standard):
{"title":"What If Earth Stopped Spinning?","scenes":[{"id":1,"line":"What if Earth suddenly stopped spinning for just one second?","headline":"EARTH STOPS SPINNING","surroundings":"Deep space view of Earth at twilight with glowing city lights","techniqueNote":"Hypothesis split hooks the 'What If' premise with a dramatic boom","animation":"pop_in","graphicOverlay":"hypothesis_split","graphicCalloutText":"STOPS SPINNING|1,670 KM/H WIND","sourceCitation":"Source: NASA Earth Observatory","sfxCue":"dramatic_boom","assets":[{"role":"background","promptToUser":"Dark orbital space backdrop with subtle starfield (video clip or photo)","mediaHint":"video clip or photo"},{"role":"main_subject","promptToUser":"High-resolution planet Earth cutout","mediaHint":"PNG cutout or photo"},{"role":"prop_overlay","promptToUser":"Spinning arrows or shockwave motion GIF","mediaHint":"motion GIF or sticker"}]}]}
""".trimIndent()

    private val numberRegex = Regex("""(\d[\d,\.]*\s*(?:%|percent|billion|million|thousand|km/h|km/s|km|miles|years|°C|°F|K|x|times|kg|tons|Hz|GHz)?)""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""")

    fun inferGraphicOverlay(line: String, sceneIndex: Int = 0): Pair<String, String> {
        val l = line.lowercase()
        return when {
            l.contains("what if") || l.contains("imagine if") || l.contains("versus") || l.contains(" vs ") || l.contains("myth") -> {
                val callout = if (l.contains("myth")) "MYTH|SCIENCE FACT" else "WHAT IF?|REALITY"
                VoxGraphicOverlay.HYPOTHESIS_SPLIT.key to callout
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
            l.contains("study") || l.contains("researchers") || l.contains("scientists") ||
                l.contains("journal") || l.contains("said") || l.contains("report") || line.contains("\"") -> {
                val snippet = line.trim().take(48)
                VoxGraphicOverlay.NEWSPAPER_QUOTE.key to snippet
            }
            l.contains("more than") || l.contains("compared") || l.contains("double") ||
                l.contains("triple") || l.contains("faster") || l.contains("grew") || l.contains("ratio") -> {
                VoxGraphicOverlay.BAR_CHART.key to "BEFORE:35|AFTER:92"
            }
            numberRegex.containsMatchIn(line) -> {
                val stat = numberRegex.find(line)?.value?.trim().orEmpty().ifEmpty { "100%" }
                VoxGraphicOverlay.STAT_COUNTER.key to stat
            }
            l.contains("why ") || l.endsWith("?") -> {
                VoxGraphicOverlay.KINETIC_HIGHLIGHT.key to line.trim().take(42).uppercase()
            }
            l.contains("inside") || l.contains("works") || l.contains("because") || l.contains("triggers") || l.contains("causes") -> {
                VoxGraphicOverlay.CALLOUT_ARROW.key to "KEY MECHANISM"
            }
            sceneIndex % 3 == 2 -> {
                VoxGraphicOverlay.HIGHLIGHT_CIRCLE.key to "CLOSER LOOK"
            }
            else -> VoxGraphicOverlay.NONE.key to ""
        }
    }

    fun inferSourceCitation(line: String, overlayKey: String): String {
        val l = line.lowercase()
        return when {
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

    fun inferSfxCue(overlayKey: String, animationKey: String, index: Int): String {
        return when {
            index == 0 || overlayKey == VoxGraphicOverlay.HYPOTHESIS_SPLIT.key -> SceneSfxCue.DRAMATIC_BOOM.key
            overlayKey == VoxGraphicOverlay.FORMULA_BLACKBOARD.key -> SceneSfxCue.CHALK_SCRATCH.key
            overlayKey == VoxGraphicOverlay.NEWSPAPER_QUOTE.key || overlayKey == VoxGraphicOverlay.TIMELINE_ERAS.key -> SceneSfxCue.TYPEWRITER_DING.key
            overlayKey == VoxGraphicOverlay.WORLD_MAP_ROUTE.key || overlayKey == VoxGraphicOverlay.STAT_COUNTER.key -> SceneSfxCue.SCI_FI_PING.key
            animationKey == "paper_wipe" || animationKey == "slide_tape" -> SceneSfxCue.PAPER_RIP.key
            else -> SceneSfxCue.CAMERA_SHUTTER.key
        }
    }

    fun pickBestAnimationForLine(line: String, index: Int): String {
        val l = line.lowercase()
        return when {
            index == 0 || l.contains("what if") -> "pop_in"
            l.contains("however") || l.contains("but ") || l.contains("suddenly") || l.contains("why ") -> "paper_wipe"
            l.contains("space") || l.contains("ocean") || l.contains("ancient") || l.contains("world") -> "ken_burns"
            l.contains("first") || l.contains("then") || l.contains("timeline") || l.contains("history") -> "slide_tape"
            l.contains("weird") || l.contains("secret") || l.contains("brain") || l.contains("quirk") -> "tilt_wiggle"
            else -> listOf("pop_in", "ken_burns", "slide_tape", "tilt_wiggle", "paper_wipe", "collage_burst")[index % 6]
        }
    }

    fun inferExpertSurroundings(line: String): String {
        val l = line.lowercase()
        return when {
            l.contains("space") || l.contains("earth") || l.contains("star") || l.contains("black hole") || l.contains("mars") ->
                "Deep cosmos starfield with subtle orbital grid and moody documentary lighting"
            l.contains("brain") || l.contains("mind") || l.contains("psychology") || l.contains("dream") ->
                "Dark neuroscience laboratory backdrop with faint neural network glow"
            l.contains("ocean") || l.contains("sea") || l.contains("water") || l.contains("deep") ->
                "Deep-sea abyssal blue gradient with sonar grid lines and subtle caustic rays"
            l.contains("history") || l.contains("ancient") || l.contains("war") || l.contains("empire") ->
                "Aged archival parchment desk with vintage map creases and warm museum lighting"
            l.contains("lab") || l.contains("atom") || l.contains("quantum") || l.contains("dna") || l.contains("physics") ->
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
        return when {
            l.contains("orbit") || l.contains("planet") || l.contains("earth") || l.contains("sun") || l.contains("gravity") ->
                ScienceDiagramType.ORBIT_GRAVITY.key
            l.contains("atom") || l.contains("electron") || l.contains("quantum") || l.contains("nuclear") || l.contains("particle") ->
                ScienceDiagramType.ATOM_PARTICLES.key
            l.contains("dna") || l.contains("gene") || l.contains("evolution") || l.contains("biology") || l.contains("cell") ->
                ScienceDiagramType.DNA_HELIX.key
            l.contains("wave") || l.contains("frequency") || l.contains("light") || l.contains("sound") || l.contains("signal") ->
                ScienceDiagramType.WAVE_FREQUENCY.key
            l.contains("graph") || l.contains("exponential") || l.contains("curve") || l.contains("growth") || l.contains("rate") ->
                ScienceDiagramType.FUNCTION_GRAPH_2D.key
            l.contains("equation") || l.contains("formula") || l.contains("derive") || l.contains("proof") || l.contains("inertia") ->
                ScienceDiagramType.EQUATION_MORPH.key
            l.contains("force") || l.contains("magnetic") || l.contains("wind") || l.contains("field") || l.contains("current") ->
                ScienceDiagramType.VECTOR_FIELD.key
            l.contains("because") || l.contains("causes") || l.contains("triggers") || l.contains("leads to") ->
                ScienceDiagramType.CAUSE_FLOWCHART.key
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

    fun applyCraftPolish(scenes: List<LlmScenePayload>): List<LlmScenePayload> {
        val rotation = listOf("pop_in", "ken_burns", "slide_tape", "tilt_wiggle", "paper_wipe", "collage_burst")
        var lastAnim = ""
        var lastOverlay = ""
        var lastDiagram = ""
        var lastBoard = ""

        return scenes.mapIndexed { idx, s ->
            var anim = s.animation.trim().lowercase()
            if (anim !in rotation) anim = pickBestAnimationForLine(s.line, idx)
            if (anim == lastAnim) {
                anim = rotation[(rotation.indexOf(anim) + 1) % rotation.size]
            }
            lastAnim = anim

            var overlay = s.graphicOverlay.trim().lowercase()
            var callout = s.graphicCalloutText.trim()
            if (overlay.isEmpty() || overlay == "none") {
                val (inferredOverlay, inferredCallout) = inferGraphicOverlay(s.line, idx)
                overlay = inferredOverlay
                if (callout.isEmpty()) callout = inferredCallout
            }
            if (callout.isEmpty() && overlay != "none") {
                callout = inferGraphicOverlay(s.line, idx).second.ifEmpty { s.headline.take(24) }
            }

            // Infer board & diagram, then enforce clean 1-hero-graphic-per-scene variety!
            val (rawBoard, rawBoardLines) = inferBoardWriting(s.line)
            var boardSurface = if (s.boardSurface.isNotBlank() && s.boardSurface != "none") s.boardSurface else rawBoard
            var boardLines = if (s.boardLines.isNotEmpty()) s.boardLines else rawBoardLines
            var diagram = if (s.scienceDiagram.isNotBlank() && s.scienceDiagram != "none") s.scienceDiagram else inferScienceDiagram(s.line)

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
            val showBumper = (idx == 0) || (act != prevAct)

            val citation = s.sourceCitation.ifBlank { inferSourceCitation(s.line, overlay) }
            val sfx = s.sfxCue.ifBlank { inferSfxCue(overlay, anim, idx) }
            val note = s.techniqueNote.ifBlank {
                "Tactile paper-collage motion: ${anim.replace('_', ' ')} with ${
                    when {
                        boardSurface != "none" -> "live $boardSurface writing"
                        diagram != "none" -> "animated $diagram diagram"
                        overlay != "none" -> overlay.replace('_', ' ')
                        else -> "clean collage focus"
                    }
                }"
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
                techniqueNote = note
            )
        }
    }
}
