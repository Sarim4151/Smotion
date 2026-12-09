package com.sarim.smotion.ai

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.SamplerConfig
import com.sarim.smotion.model.DirectorLesson
import com.sarim.smotion.model.LlmAssetPayload
import com.sarim.smotion.model.LlmPlanPayload
import com.sarim.smotion.model.LlmScenePayload
import com.sarim.smotion.model.SceneBeat
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class LocalScriptBrain(private val context: Context) {

    private val aiDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private var loadedModelPath: String? = null
    private var engine: Engine? = null

    data class PlanResult(
        val plan: LlmPlanPayload,
        val usedLocalLlm: Boolean,
        val note: String
    )

    data class SceneFixResult(
        val updatedScene: LlmScenePayload,
        val usedLocalLlm: Boolean,
        val learnedRule: String,
        val note: String
    )

    suspend fun planScript(
        scriptText: String,
        modelFilePath: String?,
        lessons: List<DirectorLesson>,
        geminiApiKey: String = ""
    ): PlanResult = withContext(aiDispatcher) {
        val cleaned = scriptText.trim()
        if (cleaned.isEmpty()) {
            return@withContext PlanResult(LlmPlanPayload(), false, "Script was empty.")
        }

        if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists()) {
            try {
                val llmPlan = runLiteRtPlan(cleaned, modelFilePath, lessons)
                if (llmPlan != null && llmPlan.scenes.isNotEmpty()) {
                    val polished = llmPlan.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(llmPlan.scenes)
                    )
                    return@withContext PlanResult(
                        plan = polished,
                        usedLocalLlm = true,
                        note = "Directed ${polished.scenes.size} Vox scenes using local LiteRT-LM + Motion Playbook."
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "LiteRT-LM planning failed; using trained offline playbook director", t)
            }
        }

        if (geminiApiKey.isNotBlank()) {
            try {
                val cloudPlan = runGeminiCloudPlan(cleaned, lessons, geminiApiKey.trim())
                if (cloudPlan != null && cloudPlan.scenes.isNotEmpty()) {
                    val polished = cloudPlan.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(cloudPlan.scenes)
                    )
                    return@withContext PlanResult(
                        plan = polished,
                        usedLocalLlm = true,
                        note = "Directed ${polished.scenes.size} Vox scenes via Saved Gemini API + Motion Playbook."
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Gemini API planning failed; using built-in offline playbook director", t)
            }
        }

        val fallback = buildTrainedOfflinePlan(cleaned)
        PlanResult(
            plan = fallback,
            usedLocalLlm = false,
            note = "Directed ${fallback.scenes.size} Vox scenes using built-in Motion Graphics Playbook."
        )
    }

    suspend fun fixSingleScene(
        scene: SceneBeat,
        userFeedback: String,
        modelFilePath: String?,
        lessons: List<DirectorLesson>,
        geminiApiKey: String = ""
    ): SceneFixResult = withContext(aiDispatcher) {
        val feedback = userFeedback.trim()
        val learnedRule = feedback.take(140)

        if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists()) {
            try {
                val fixed = runLiteRtSceneFix(scene, feedback, modelFilePath, lessons)
                if (fixed != null) {
                    return@withContext SceneFixResult(
                        updatedScene = fixed.copy(id = scene.id),
                        usedLocalLlm = true,
                        learnedRule = learnedRule,
                        note = "Fixed Scene ${scene.id} with local AI & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "LiteRT-LM scene fix failed; applying smart offline patch", t)
            }
        }

        if (geminiApiKey.isNotBlank()) {
            try {
                val fixed = runGeminiCloudSceneFix(scene, feedback, lessons, geminiApiKey.trim())
                if (fixed != null) {
                    return@withContext SceneFixResult(
                        updatedScene = fixed.copy(id = scene.id),
                        usedLocalLlm = true,
                        learnedRule = learnedRule,
                        note = "Fixed Scene ${scene.id} via Saved Gemini API & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Gemini API scene fix failed; applying smart offline patch", t)
            }
        }

        val patched = applyHeuristicSceneFix(scene, feedback)
        SceneFixResult(
            updatedScene = patched,
            usedLocalLlm = false,
            learnedRule = learnedRule,
            note = "Fixed Scene ${scene.id} with offline director & saved lesson."
        )
    }

    private suspend fun runLiteRtPlan(
        script: String,
        modelPath: String,
        lessons: List<DirectorLesson>
    ): LlmPlanPayload? {
        val activeEngine = ensureEngine(modelPath) ?: return null
        val lessonsBlock = formatLessonsBlock(lessons)
        val systemPrompt = """
            You are an expert Vox paper-collage motion graphics director.
            ${VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT}
            $lessonsBlock
            Return ONLY valid JSON (use "auto" for sfxCue/particlePreset/vfxPreset unless a specific hero cue fits best):
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD HEADLINE","surroundings":"environment description","techniqueNote":"why you chose this motion + overlay","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|comic_panel_pan|red_string_board|redaction_censor|geo_flight_path|academic_paper_highlight|data_line_chart|data_donut_chart|scale_magnitude_ruler|magnifier_loupe|verdict_stamp_card|scientist_bio_dossier|year_scrubber_ruler|anatomy_callout_pointers|claim_vs_evidence_matrix|archival_quote_waveform|myth_family_tree|deity_lore_codex|prophecy_scroll_reveal|myth_realms_map|myth_artifact_compare|ancient_odyssey_map|myth_constellation_sky|ancient_temple_blueprint|myth_vs_science_split|comic_speech_bubble|comic_sfx_onomatopoeia|comic_issue_cover_card|comic_guided_panel_pan|comic_vs_movie_card|comic_arc_timeline|comic_page_layout_preview","graphicCalloutText":"short stat or callout","sourceCitation":"Source: NASA or empty","sfxCue":"auto|paper_tear_board|paper_pop_sticker|paper_slide_card|paper_crumple_snap|paper_tape_zip|paper_unfold_map|paper_rip|camera_shutter|typewriter_ding|sci_fi_ping|chalk_scratch|dramatic_boom|ancient_war_horn|temple_gong|thunderbolt_crack|underworld_drone|comic_punch_impact|laser_repulsor_blast|energy_powerup_charge|comic_page_snap","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":["line 1","line 2"],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"auto|none|floating_dust|embers|snow|rain|starfield|matrix_code|paper_confetti|tartarus_ash_fog|kirby_krackle","vfxPreset":"auto|none|vhs_crt|halftone_dots|chromatic_aberration|film_burn|god_rays|blood_moon_eclipse|diagonal_ink_slash|manga_screentone","transitionType":"paper_wipe|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"optional chapter title","chartDataSpec":"optional label:value;label:value","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}]}
        """.trimIndent()

        val raw = runPrompt(activeEngine, systemPrompt, "Script:\n$script\n\nReturn ONLY JSON:")
        val jsonText = extractJsonObject(raw) ?: return null
        val parsed = json.decodeFromString<LlmPlanPayload>(jsonText)
        val normalized = parsed.scenes.mapIndexed { idx, s -> normalizeScene(idx + 1, s) }
        return parsed.copy(scenes = normalized)
    }

    private suspend fun runLiteRtSceneFix(
        scene: SceneBeat,
        feedback: String,
        modelPath: String,
        lessons: List<DirectorLesson>
    ): LlmScenePayload? {
        val activeEngine = ensureEngine(modelPath) ?: return null
        val lessonsBlock = formatLessonsBlock(lessons)
        val currentAssetsDesc = scene.assets.joinToString("; ") { "${it.role.key}: ${it.promptToUser}" }
        val systemPrompt = """
            You are revising ONLY Scene ${scene.id} of a Vox paper-collage explainer based on user feedback.
            ${VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT}
            $lessonsBlock
            Return ONLY one JSON object supporting all Science, Mythology, Comics, Paper Foley, VFX, Board & Transition keys:
            {"id":${scene.id},"line":"spoken line","headline":"2-4 WORD HEADLINE","surroundings":"updated environment","techniqueNote":"updated technique note","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|comic_panel_pan|red_string_board|academic_paper_highlight|data_line_chart|data_donut_chart|scientist_bio_dossier|verdict_stamp_card|myth_family_tree|deity_lore_codex|prophecy_scroll_reveal|myth_realms_map|ancient_odyssey_map|myth_constellation_sky|comic_speech_bubble|comic_sfx_onomatopoeia|comic_issue_cover_card|comic_vs_movie_card|comic_arc_timeline|comic_page_layout_preview","graphicCalloutText":"short callout","sourceCitation":"Source: citation or empty","sfxCue":"auto|paper_tear_board|paper_pop_sticker|paper_slide_card|paper_crumple_snap|paper_tape_zip|paper_unfold_map|dramatic_boom|ancient_war_horn|temple_gong|thunderbolt_crack|underworld_drone|comic_punch_impact|laser_repulsor_blast|energy_powerup_charge|comic_page_snap","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"auto|none|floating_dust|embers|snow|rain|starfield|tartarus_ash_fog|kirby_krackle","vfxPreset":"auto|none|vhs_crt|halftone_dots|chromatic_aberration|god_rays|blood_moon_eclipse|diagonal_ink_slash|manga_screentone","transitionType":"paper_wipe|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}
        """.trimIndent()

        val userPrompt = """
            Current Scene ${scene.id}:
            Line: "${scene.line}"
            Headline: "${scene.headline}"
            Surroundings: "${scene.surroundings}"
            Animation: "${scene.animation.key}"
            GraphicOverlay: "${scene.graphicOverlay.key}" ("${scene.graphicCalloutText}")
            Board: "${scene.boardSurface.key}" | SFX: "${scene.sfxCue.key}" | Transition: "${scene.transitionType.key}" | Camera: "${scene.cameraMotion.key}"
            Particles: "${scene.particlePreset.key}" | VFX: "${scene.vfxPreset.key}" | Chapter: "${scene.chapterTitle}"
            Current Assets: $currentAssetsDesc

            User Fix Request: "$feedback"

            Return ONLY the revised JSON object:
        """.trimIndent()

        val raw = runPrompt(activeEngine, systemPrompt, userPrompt)
        val jsonText = extractJsonObject(raw) ?: return null
        val parsed = json.decodeFromString<LlmScenePayload>(jsonText)
        return normalizeScene(scene.id, parsed)
    }

    private suspend fun runPrompt(activeEngine: Engine, systemPrompt: String, userPrompt: String): String {
        val out = StringBuilder()
        activeEngine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.25, seed = 42)
            )
        ).use { conv ->
            conv.sendMessageAsync(userPrompt).collect { chunk ->
                out.append(chunk.toString())
            }
        }
        return out.toString()
    }

    private fun formatLessonsBlock(lessons: List<DirectorLesson>): String {
        if (lessons.isEmpty()) return ""
        val bullets = lessons.take(8).joinToString("\n") { "- ${it.ruleText}" }
        return "\nLEARNED USER RULES (strictly follow these and do not repeat past mistakes):\n$bullets\n"
    }

    private fun normalizeScene(id: Int, s: LlmScenePayload): LlmScenePayload {
        val line = s.line.trim().ifEmpty { "Scene $id" }
        val headline = s.headline.trim().ifEmpty { extractHeadline(line) }
        val assets = if (s.assets.isNotEmpty()) {
            s.assets.filter { it.promptToUser.isNotBlank() }
        } else {
            VoxDirectorPlaybook.inferExpertAssets(line, headline)
        }
        return s.copy(
            id = id,
            line = line,
            headline = headline,
            surroundings = s.surroundings.trim().ifEmpty { VoxDirectorPlaybook.inferExpertSurroundings(line) },
            assets = assets
        )
    }

    private fun ensureEngine(modelPath: String): Engine? {
        if (engine != null && loadedModelPath == modelPath) return engine
        closeEngineInternal()
        Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
        val config = EngineConfig(
            modelPath = modelPath,
            backend = Backend.CPU(),
            cacheDir = context.cacheDir.path
        )
        val newEngine = Engine(config)
        newEngine.initialize()
        engine = newEngine
        loadedModelPath = modelPath
        return newEngine
    }

    private fun extractJsonObject(raw: String): String? {
        val withoutThink = raw.replace(Regex("<think>[\\s\\S]*?</think>"), "")
        val start = withoutThink.indexOf('{')
        val end = withoutThink.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return withoutThink.substring(start, end + 1)
    }

    private fun buildTrainedOfflinePlan(script: String): LlmPlanPayload {
        val rawLines = script
            .replace("\r\n", "\n")
            .split(Regex("(?<=[.!?])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val rawScenes = rawLines.mapIndexed { idx, sentence ->
            val headline = extractHeadline(sentence)
            val (overlay, callout) = VoxDirectorPlaybook.inferGraphicOverlay(sentence, idx)
            LlmScenePayload(
                id = idx + 1,
                line = sentence,
                headline = headline,
                surroundings = VoxDirectorPlaybook.inferExpertSurroundings(sentence),
                animation = VoxDirectorPlaybook.pickBestAnimationForLine(sentence, idx),
                graphicOverlay = overlay,
                graphicCalloutText = callout,
                sourceCitation = VoxDirectorPlaybook.inferSourceCitation(sentence, overlay),
                sfxCue = VoxDirectorPlaybook.inferSfxCue(overlay, VoxDirectorPlaybook.pickBestAnimationForLine(sentence, idx), idx, sentence),
                assets = VoxDirectorPlaybook.inferExpertAssets(sentence, headline)
            )
        }
        val polished = VoxDirectorPlaybook.applyCraftPolish(rawScenes)
        return LlmPlanPayload(
            title = polished.firstOrNull()?.headline ?: "Smotion Video",
            scenes = polished
        )
    }

    private fun applyHeuristicSceneFix(scene: SceneBeat, feedback: String): LlmScenePayload {
        val lower = feedback.lowercase()
        val newAnim = when {
            lower.contains("slow") || lower.contains("zoom") || lower.contains("ken") -> "ken_burns"
            lower.contains("wipe") || lower.contains("cut") -> "paper_wipe"
            lower.contains("burst") || lower.contains("fast") || lower.contains("energetic") -> "collage_burst"
            lower.contains("slide") || lower.contains("tape") -> "slide_tape"
            lower.contains("wiggle") -> "tilt_wiggle"
            else -> scene.animation.key
        }
        val newOverlay = when {
            lower.contains("no chart") || lower.contains("remove chart") || lower.contains("no graphic") || lower.contains("clean") -> "none"
            lower.contains("speech bubble") || lower.contains("comic bubble") -> "comic_speech_bubble"
            lower.contains("pow") || lower.contains("bam") || lower.contains("comic sfx") -> "comic_sfx_onomatopoeia"
            lower.contains("power radar") || lower.contains("power scale") -> "comic_vs_movie_card"
            lower.contains("comic cover") || lower.contains("issue cover") -> "comic_issue_cover_card"
            lower.contains("manga") || lower.contains("speed line") -> "comic_sfx_onomatopoeia"
            lower.contains("family tree") || lower.contains("pantheon") -> "myth_family_tree"
            lower.contains("scroll") || lower.contains("prophecy") -> "prophecy_scroll_reveal"
            lower.contains("constellation") -> "myth_constellation_sky"
            lower.contains("codex") || lower.contains("deity") -> "deity_lore_codex"
            lower.contains("line chart") || lower.contains("line graph") -> "data_line_chart"
            lower.contains("donut") || lower.contains("pie chart") -> "data_donut_chart"
            lower.contains("paper") || lower.contains("study") -> "academic_paper_highlight"
            lower.contains("verdict") || lower.contains("stamp") -> "verdict_stamp_card"
            lower.contains("chart") || lower.contains("graph") -> "bar_chart"
            lower.contains("counter") || lower.contains("number") || lower.contains("stat") -> "stat_counter"
            lower.contains("circle") || lower.contains("highlight") -> "highlight_circle"
            lower.contains("arrow") -> "callout_arrow"
            lower.contains("newspaper") || lower.contains("quote") -> "newspaper_quote"
            else -> scene.graphicOverlay.key
        }
        val newBoard = when {
            lower.contains("no board") || lower.contains("remove board") -> "none"
            lower.contains("blackboard") || lower.contains("chalkboard") -> "green_blackboard"
            lower.contains("whiteboard") -> "lab_whiteboard"
            lower.contains("blueprint") -> "blueprint_grid"
            lower.contains("notebook") -> "archival_notebook"
            else -> scene.boardSurface.key
        }
        val newTransition = when {
            lower.contains("whip") -> "whip_pan"
            lower.contains("flash") -> "flash_white"
            lower.contains("fade to black") || lower.contains("dip") -> "dip_to_black"
            lower.contains("crossfade") -> "crossfade"
            lower.contains("hard cut") -> "hard_cut"
            lower.contains("paper wipe") || lower.contains("tear") -> "paper_wipe"
            else -> scene.transitionType.key
        }
        val newCam = when {
            lower.contains("zoom out") -> "zoom_out"
            lower.contains("zoom in") -> "zoom_in"
            lower.contains("pan right") -> "pan_lr"
            lower.contains("pan left") -> "pan_rl"
            lower.contains("static") || lower.contains("lock camera") -> "static_lock"
            else -> scene.cameraMotion.key
        }
        val newSfx = when {
            lower.contains("paper tear") -> "paper_tear_board"
            lower.contains("paper pop") -> "paper_pop_sticker"
            lower.contains("thunder") -> "thunderbolt_crack"
            lower.contains("gong") -> "temple_gong"
            lower.contains("war horn") -> "ancient_war_horn"
            lower.contains("punch") -> "comic_punch_impact"
            lower.contains("laser") -> "laser_repulsor_blast"
            lower.contains("silent") || lower.contains("no sfx") -> "none"
            else -> scene.sfxCue.key
        }
        val updatedAssets = scene.assets.map { req ->
            when {
                req.role.key == "background" && (lower.contains("background") || lower.contains("bg") || lower.contains("night") || lower.contains("dark") || lower.contains("desk") || lower.contains("room")) ->
                    LlmAssetPayload("background", "Updated background: $feedback", "photo or video clip")
                req.role.key == "prop_overlay" && (lower.contains("prop") || lower.contains("gif") || lower.contains("instead") || lower.contains("replace")) ->
                    LlmAssetPayload("prop_overlay", "Updated prop/overlay: $feedback", "motion GIF or sticker")
                req.role.key == "main_subject" && (lower.contains("subject") || lower.contains("object") || lower.contains("show")) ->
                    LlmAssetPayload("main_subject", "Updated main subject: $feedback", "photo or PNG cutout")
                else -> LlmAssetPayload(req.role.key, req.promptToUser, req.mediaHint)
            }
        }
        return LlmScenePayload(
            id = scene.id,
            line = scene.line,
            headline = scene.headline,
            surroundings = "${scene.surroundings} (Revised: $feedback)",
            techniqueNote = "Revised: $newAnim + $newOverlay ($newTransition / $newCam)",
            animation = newAnim,
            graphicOverlay = newOverlay,
            graphicCalloutText = scene.graphicCalloutText,
            sourceCitation = scene.sourceCitation,
            sfxCue = newSfx,
            boardSurface = newBoard,
            boardLines = scene.boardLines,
            scienceDiagram = scene.scienceDiagram.key,
            storyAct = scene.storyAct.key,
            showActBumper = scene.showActBumper,
            particlePreset = scene.particlePreset.key,
            vfxPreset = scene.vfxPreset.key,
            transitionType = newTransition,
            cameraMotion = newCam,
            chartDataSpec = scene.chartDataSpec,
            chapterTitle = scene.chapterTitle,
            guidedComicPanelPan = scene.guidedComicPanelPan,
            assets = updatedAssets
        )
    }

    private fun extractHeadline(sentence: String): String {
        val stopWords = setOf(
            "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "of",
            "with", "by", "from", "is", "are", "was", "were", "be", "this", "that",
            "it", "every", "your", "our", "their", "you", "we", "they", "into", "about"
        )
        val words = sentence
            .replace(Regex("[^A-Za-z0-9\\s]"), "")
            .split(Regex("\\s+"))
            .filter { it.length > 2 && it.lowercase() !in stopWords }
        val picked = if (words.size >= 2) words.take(3) else sentence.split(Regex("\\s+")).take(3)
        return picked.joinToString(" ").uppercase().take(28)
    }

    private fun closeEngineInternal() {
        try {
            engine?.close()
        } catch (_: Throwable) {
        } finally {
            engine = null
            loadedModelPath = null
        }
    }

    fun release() {
        closeEngineInternal()
        aiDispatcher.close()
    }

    
    private fun runGeminiCloudPlan(
        script: String,
        lessons: List<DirectorLesson>,
        apiKey: String
    ): LlmPlanPayload? {
        val lessonsBlock = formatLessonsBlock(lessons)
        val prompt = """
            You are an expert Vox paper-collage motion graphics director for YouTube documentaries, science, mythology, and comics.
            ${VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT}
            $lessonsBlock
            Return ONLY valid JSON matching this schema (use "auto" for sfxCue/particlePreset/vfxPreset unless a specific hero cue fits best):
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD HEADLINE","surroundings":"environment description","techniqueNote":"why you chose this motion + overlay","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|comic_panel_pan|red_string_board|redaction_censor|geo_flight_path|academic_paper_highlight|data_line_chart|data_donut_chart|scale_magnitude_ruler|magnifier_loupe|verdict_stamp_card|scientist_bio_dossier|year_scrubber_ruler|anatomy_callout_pointers|claim_vs_evidence_matrix|archival_quote_waveform|myth_family_tree|deity_lore_codex|prophecy_scroll_reveal|myth_realms_map|myth_artifact_compare|ancient_odyssey_map|myth_constellation_sky|ancient_temple_blueprint|myth_vs_science_split|comic_speech_bubble|comic_sfx_onomatopoeia|comic_issue_cover_card|comic_guided_panel_pan|comic_vs_movie_card|comic_arc_timeline|comic_page_layout_preview","graphicCalloutText":"short stat or callout","sourceCitation":"Source: NASA or empty","sfxCue":"auto|paper_tear_board|paper_pop_sticker|paper_slide_card|paper_crumple_snap|paper_tape_zip|paper_unfold_map|dramatic_boom|ancient_war_horn|temple_gong|thunderbolt_crack|underworld_drone|comic_punch_impact|laser_repulsor_blast|energy_powerup_charge|comic_page_snap","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"auto|none|floating_dust|embers|snow|rain|starfield|matrix_code|paper_confetti|tartarus_ash_fog|kirby_krackle","vfxPreset":"auto|none|vhs_crt|halftone_dots|chromatic_aberration|film_burn|god_rays|blood_moon_eclipse|diagonal_ink_slash|manga_screentone","transitionType":"paper_wipe|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}]}

            Script:
            $script
        """.trimIndent()
        val raw = callGeminiJson(prompt, apiKey) ?: return null
        val jsonText = extractJsonObject(raw) ?: return null
        val parsed = json.decodeFromString<LlmPlanPayload>(jsonText)
        val normalized = parsed.scenes.mapIndexed { idx, s -> normalizeScene(idx + 1, s) }
        return parsed.copy(scenes = normalized)
    }

    private fun runGeminiCloudSceneFix(
        scene: SceneBeat,
        feedback: String,
        lessons: List<DirectorLesson>,
        apiKey: String
    ): LlmScenePayload? {
        val lessonsBlock = formatLessonsBlock(lessons)
        val currentAssetsDesc = scene.assets.joinToString("; ") { "${it.role.key}: ${it.promptToUser}" }
        val prompt = """
            Revise ONLY Scene ${scene.id} of a Vox paper-collage explainer based on user feedback.
            $lessonsBlock
            Current Scene ${scene.id}: Line="${scene.line}", Headline="${scene.headline}", Overlay="${scene.graphicOverlay.key}", Board="${scene.boardSurface.key}", SFX="${scene.sfxCue.key}", Assets="$currentAssetsDesc".
            User Feedback: "$feedback"
            Return ONLY one valid JSON object matching LlmScenePayload with id=${scene.id}.
        """.trimIndent()
        val raw = callGeminiJson(prompt, apiKey) ?: return null
        val jsonText = extractJsonObject(raw) ?: return null
        return normalizeScene(scene.id, json.decodeFromString<LlmScenePayload>(jsonText))
    }

    private fun callGeminiJson(prompt: String, apiKey: String): String? {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", prompt)
                ))
            ))
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.35)
                put("responseMimeType", "application/json")
            })
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10000
            readTimeout = 25000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return null
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val root = JSONObject(body)
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return null
        if (parts.length() == 0) return null
        return parts.optJSONObject(0)?.optString("text")
    }

    companion object {
        private const val TAG = "LocalScriptBrain"
    }
}
