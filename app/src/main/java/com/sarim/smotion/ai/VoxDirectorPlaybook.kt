package com.sarim.smotion.ai

import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmScenePayload

/**
 * Built-in Vox Motion Graphics Training Playbook.
 * Teaches the local LLM (via structured craft rules + golden few-shot examples) AND
 * powers the offline director so Smotion knows WHERE to use WHICH motion technique,
 * graphic overlay, surroundings layer, and visual rhythm.
 */
object VoxDirectorPlaybook {

    val CRAFT_TRAINING_PROMPT: String = """
VOX MOTION GRAPHICS CRAFT PLAYBOOK (FOLLOW STRICTLY):
1. ENVIRONMENT & SURROUNDINGS FIRST: Scripts rarely describe the room, weather, lighting, or era. Always infer the full real-world setting and request a "background" (photo, halftone texture, or B-roll video clip) that establishes the mood.
2. THREE-LAYER DEPTH: Build each scene like a real Vox paper collage:
   - "background": Atmospheric environment photo or slow video clip (moves with subtle parallax).
   - "main_subject": Iconic foreground cutout (photo, PNG, or clip) wrapped in torn-paper border + tape.
   - "prop_overlay": Contextual accent prop, icon, or looping GIF (steam, clock, arrows, sparks) that reinforces the action.
3. TECHNIQUE SELECTION (MATCH MOTION TO STORY BEAT):
   - Hook / Opening beat -> "collage_burst" or "paper_wipe" for instant visual energy.
   - Scientific mechanism / process / timeline -> "ken_burns" + "callout_arrow" graphicOverlay.
   - Numbers, big stats, percentages, billions/millions -> "pop_in" + "stat_counter" graphicOverlay (put the short number/stat in graphicCalloutText, e.g. "2 BILLION").
   - Comparisons, growth, rankings, economics -> "slide_tape" + "bar_chart" graphicOverlay.
   - Surprising reveal / focal detail -> "tilt_wiggle" + "highlight_circle" graphicOverlay.
   - Key takeaway / historical quote / punchline -> "paper_wipe" + "newspaper_quote" graphicOverlay.
4. VISUAL RHYTHM RULE: Never repeat the exact same animation preset two scenes in a row. Alternate energetic entries (pop_in, collage_burst, paper_wipe) with smooth breathing beats (ken_burns, slide_tape, tilt_wiggle).
5. SHORT PUNCHY HEADLINES: Keep headlines 2 to 4 UPPERCASE words max.

GOLDEN EXAMPLE (LEARN FROM THIS QUALITY):
Input line: "Across the world, people drink over two billion cups every single day."
Output scene:
{"id":4,"line":"Across the world, people drink over two billion cups every single day.","headline":"2 BILLION DAILY","surroundings":"Vintage newsprint world map with bustling morning city energy","techniqueNote":"Stat beat: pop_in globe + rolling 2 BILLION counter + spinning steam GIF","animation":"pop_in","graphicOverlay":"stat_counter","graphicCalloutText":"2 BILLION","assets":[{"role":"background","promptToUser":"Vintage paper world map or city morning timelapse clip","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"Planet Earth globe cutout","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"Steaming coffee cup sticker or counter motion GIF","mediaHint":"motion GIF or sticker"}]}
""".trimIndent()

    /**
     * Enforces motion rhythm so no two consecutive scenes use the exact same animation preset,
     * and auto-selects the best Vox graphic overlay when the LLM leaves it blank.
     */
    fun applyCraftPolish(scenes: List<LlmScenePayload>): List<LlmScenePayload> {
        val rotation = listOf("collage_burst", "ken_burns", "pop_in", "slide_tape", "paper_wipe", "tilt_wiggle")
        var prevAnim = ""
        return scenes.mapIndexed { idx, s ->
            var anim = s.animation.trim().lowercase()
            if (anim !in rotation) {
                anim = pickBestAnimationForLine(s.line, idx)
            }
            if (anim == prevAnim) {
                anim = rotation[(rotation.indexOf(anim) + 1) % rotation.size]
            }
            prevAnim = anim

            val inferredGraphic = inferGraphicOverlay(s.line)
            val overlay = if (s.graphicOverlay.isBlank() || s.graphicOverlay == "none") {
                inferredGraphic.first
            } else {
                s.graphicOverlay.trim().lowercase()
            }
            val callout = s.graphicCalloutText.trim().ifBlank { inferredGraphic.second }
            val note = s.techniqueNote.trim().ifBlank {
                "Technique: $anim + $overlay overlay for editorial pacing"
            }
            s.copy(
                id = idx + 1,
                animation = anim,
                graphicOverlay = overlay,
                graphicCalloutText = callout,
                techniqueNote = note
            )
        }
    }

    fun pickBestAnimationForLine(line: String, index: Int): String {
        val l = line.lowercase()
        return when {
            index == 0 -> "collage_burst"
            containsNumberOrStat(l) -> "pop_in"
            l.contains("compare") || l.contains("versus") || l.contains("grow") || l.contains("rise") || l.contains("more than") -> "slide_tape"
            l.contains("because") || l.contains("inside") || l.contains("how") || l.contains("blocks") || l.contains("signal") -> "ken_burns"
            l.contains("secret") || l.contains("actually") || l.contains("surprise") || l.contains("why") -> "tilt_wiggle"
            else -> listOf("paper_wipe", "ken_burns", "pop_in", "slide_tape")[index % 4]
        }
    }

    fun inferGraphicOverlay(line: String): Pair<String, String> {
        val l = line.lowercase()
        val statMatch = Regex("""(\d[\d,\.]*\s*(?:%|billion|million|thousand|minutes?|hours?|years?|days?|x|k|m|b)?|two billion|twenty minutes|ten times|hundred)""", RegexOption.IGNORE_CASE)
            .find(line)
        if (statMatch != null) {
            return Pair("stat_counter", statMatch.value.trim().uppercase().take(18))
        }
        return when {
            l.contains("compare") || l.contains("grow") || l.contains("increase") || l.contains("double") || l.contains("chart") || l.contains("market") ->
                Pair("bar_chart", "TREND UP")
            l.contains("inside") || l.contains("blocks") || l.contains("races") || l.contains("causes") || l.contains("step") ->
                Pair("callout_arrow", "KEY MECHANISM")
            l.contains("secret") || l.contains("focus") || l.contains("notice") || l.contains("spot") || l.contains("truth") ->
                Pair("highlight_circle", "LOOK HERE")
            l.contains("quote") || l.contains("history") || l.contains("study") || l.contains("report") ->
                Pair("newspaper_quote", "BREAKING FACT")
            else -> Pair("none", "")
        }
    }

    private fun containsNumberOrStat(lower: String): Boolean {
        return Regex("""\d+|billion|million|percent|twenty|hundred|thousand""").containsMatchIn(lower)
    }

    fun inferExpertSurroundings(sentence: String): String {
        val l = sentence.lowercase()
        return when {
            l.contains("coffee") || l.contains("cup") || l.contains("morning") ->
                "Warm sunlit kitchen counter or cozy morning cafe table with soft editorial grain"
            l.contains("brain") || l.contains("caffeine") || l.contains("signal") || l.contains("neuron") ->
                "Dark scientific blueprint grid with glowing synaptic energy and high contrast"
            l.contains("clock") || l.contains("tired") || l.contains("awake") || l.contains("sleep") ->
                "Split day-to-night bedroom window backdrop with subtle halftone paper shading"
            l.contains("world") || l.contains("earth") || l.contains("billion") || l.contains("global") ->
                "Vintage newsprint world map collage with bold yellow data accents"
            l.contains("phone") || l.contains("app") || l.contains("ai") || l.contains("code") ->
                "Minimalist dark studio desk with tactile paper cutouts and neon highlights"
            l.contains("money") || l.contains("price") || l.contains("economy") || l.contains("cost") ->
                "Financial newspaper clippings and graph-paper ledger backdrop"
            else ->
                "Textured Vox paper-collage backdrop matched to the scene mood"
        }
    }

    fun inferExpertAssets(sentence: String, headline: String): List<LlmAssetPayload> {
        val l = sentence.lowercase()
        return when {
            l.contains("coffee") || l.contains("cup") -> listOf(
                LlmAssetPayload("background", "Warm sunlit kitchen counter or cafe table background", "photo or video clip"),
                LlmAssetPayload("main_subject", "Hot steaming coffee cup cutout", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Rising steam motion GIF or roasted coffee beans sticker", "motion GIF or sticker")
            )
            l.contains("brain") || l.contains("caffeine") -> listOf(
                LlmAssetPayload("background", "Dark blueprint or glowing neuron network background", "photo or video clip"),
                LlmAssetPayload("main_subject", "Human brain diagram or cutout", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Electric spark GIF or caffeine molecule sticker", "motion GIF or sticker")
            )
            l.contains("clock") || l.contains("time") || l.contains("awake") -> listOf(
                LlmAssetPayload("background", "Sunrise window or morning bedroom background", "photo or video clip"),
                LlmAssetPayload("main_subject", "Alarm clock or pocket watch cutout", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Ticking clock GIF or wide-awake eye sticker", "motion GIF or sticker")
            )
            l.contains("world") || l.contains("earth") || l.contains("billion") -> listOf(
                LlmAssetPayload("background", "Vintage paper world map or city crowd timelapse clip", "photo or video clip"),
                LlmAssetPayload("main_subject", "Planet Earth globe cutout", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Coffee cup icon or upward arrow motion GIF", "motion GIF or sticker")
            )
            else -> {
                val kw = headline.lowercase().ifBlank { "this beat" }
                listOf(
                    LlmAssetPayload("background", "Surroundings / environment backdrop for $kw", "photo or video clip"),
                    LlmAssetPayload("main_subject", "Primary subject or object cutout for $kw", "photo or PNG cutout"),
                    LlmAssetPayload("prop_overlay", "Supporting prop, icon, or motion GIF for $kw", "motion GIF or sticker")
                )
            }
        }
    }
}
