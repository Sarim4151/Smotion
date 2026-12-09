package com.sarim.smotion.ai

import android.content.Context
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
import com.sarim.smotion.storage.SmotionLogStore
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
import kotlin.math.max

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

        val sentenceCount = splitScriptIntoSentences(cleaned).size
        SmotionLogStore.i(TAG, "Planning script (${cleaned.length} chars, $sentenceCount sentences). LocalModel=${modelFilePath?.substringAfterLast('/') ?: "none"}, GeminiKey=${if (geminiApiKey.isNotBlank()) "set" else "none"}")

        if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists()) {
            try {
                val llmPlan = runLiteRtPlan(cleaned, modelFilePath, lessons)
                if (llmPlan != null && llmPlan.scenes.isNotEmpty()) {
                    val guarded = enforceSceneBySceneAndAssets(cleaned, llmPlan, sourceLabel = "LiteRT-LM")
                    val polished = guarded.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(guarded.scenes)
                    )
                    val totalAssets = polished.scenes.sumOf { it.assets.size }
                    SmotionLogStore.i(TAG, "LiteRT-LM plan ready: ${polished.scenes.size} scenes, $totalAssets visual asset slots.")
                    return@withContext PlanResult(
                        plan = polished,
                        usedLocalLlm = true,
                        note = "Directed ${polished.scenes.size} scenes ($totalAssets asset slots) via Local AI + Motion Playbook."
                    )
                } else {
                    SmotionLogStore.w(TAG, "LiteRT-LM returned null or 0 scenes; falling back.")
                }
            } catch (t: Throwable) {
                SmotionLogStore.e(TAG, "LiteRT-LM planning failed; falling back to next director", t)
            }
        }

        if (geminiApiKey.isNotBlank()) {
            try {
                val cloudPlan = runGeminiCloudPlan(cleaned, lessons, geminiApiKey.trim())
                if (cloudPlan != null && cloudPlan.scenes.isNotEmpty()) {
                    val guarded = enforceSceneBySceneAndAssets(cleaned, cloudPlan, sourceLabel = "Gemini")
                    val polished = guarded.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(guarded.scenes)
                    )
                    val totalAssets = polished.scenes.sumOf { it.assets.size }
                    SmotionLogStore.i(TAG, "Gemini plan ready: ${polished.scenes.size} scenes, $totalAssets visual asset slots.")
                    return@withContext PlanResult(
                        plan = polished,
                        usedLocalLlm = true,
                        note = "Directed ${polished.scenes.size} scenes ($totalAssets asset slots) via Gemini API + Motion Playbook."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.e(TAG, "Gemini API planning failed; falling back to offline playbook", t)
            }
        }

        val fallback = buildTrainedOfflinePlan(cleaned)
        val totalAssets = fallback.scenes.sumOf { it.assets.size }
        SmotionLogStore.i(TAG, "Offline Playbook plan ready: ${fallback.scenes.size} scenes, $totalAssets asset slots.")
        PlanResult(
            plan = fallback,
            usedLocalLlm = false,
            note = "Directed ${fallback.scenes.size} scenes ($totalAssets asset slots) using built-in Motion Graphics Playbook."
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
                    SmotionLogStore.i(TAG, "Fixed Scene ${scene.id} using Local AI.")
                    return@withContext SceneFixResult(
                        updatedScene = fixed.copy(id = scene.id),
                        usedLocalLlm = true,
                        learnedRule = learnedRule,
                        note = "Fixed Scene ${scene.id} with local AI & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "LiteRT-LM scene fix failed; applying smart offline patch", t)
            }
        }

        if (geminiApiKey.isNotBlank()) {
            try {
                val fixed = runGeminiCloudSceneFix(scene, feedback, lessons, geminiApiKey.trim())
                if (fixed != null) {
                    SmotionLogStore.i(TAG, "Fixed Scene ${scene.id} using Gemini API.")
                    return@withContext SceneFixResult(
                        updatedScene = fixed.copy(id = scene.id),
                        usedLocalLlm = true,
                        learnedRule = learnedRule,
                        note = "Fixed Scene ${scene.id} via Saved Gemini API & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Gemini API scene fix failed; applying smart offline patch", t)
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
        val sentences = splitScriptIntoSentences(script)
        val numberedScript = sentences.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")

        // Compact, high-reliability prompt designed for 1B-4B on-device .litertlm models:
        // Forces 1 scene per numbered sentence + explicit visual asset prompts + clean paper-collage defaults.
        val systemPrompt = """
            You are a Vox paper-collage motion graphics director for YouTube Shorts and documentaries.
            STRICT RULES:
            1. Create EXACTLY ONE scene object for EACH numbered line below (NEVER merge lines into 1 scene).
            2. Every scene MUST include 2 visual asset requests in "assets": one "background" and one "main_subject" with concrete, searchable descriptions.
            3. Keep "particlePreset":"none" and "vfxPreset":"none" for clean paper-collage graphics (only use space_starfield, storm_rain_lightning, fire_embers, snow_mist, tartarus_ash_fog, or kirby_krackle_energy when the line literally depicts space/storm/fire/snow/underworld/comic energy).
            4. Vary "animation" across scenes: pop_in, ken_burns, slide_tape, tilt_wiggle, paper_wipe, collage_burst.
            $lessonsBlock
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken sentence","headline":"2-4 WORD HEADLINE","surroundings":"clean paper-collage environment","animation":"pop_in","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|verdict_stamp_card|myth_family_tree|comic_sfx_onomatopoeia","graphicCalloutText":"short stat or empty","sourceCitation":"Source: NASA or empty","sfxCue":"auto","particlePreset":"none","vfxPreset":"none","assets":[{"role":"background","promptToUser":"clean descriptive background photo/clip","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"specific hero subject cutout","mediaHint":"photo or PNG cutout"}]}]}
        """.trimIndent()

        val userPrompt = "Numbered Script (${sentences.size} scenes required — return ${sentences.size} objects in scenes[]):\n$numberedScript\n\nReturn ONLY valid JSON:"
        val raw = runPrompt(activeEngine, systemPrompt, userPrompt)
        SmotionLogStore.i(TAG, "LiteRT-LM raw output: ${raw.length} chars (preview: ${raw.take(140)})")
        val jsonText = extractJsonObject(raw)
        if (jsonText == null) {
            SmotionLogStore.w(TAG, "LiteRT-LM output did not contain a parseable JSON object.")
            return null
        }
        val parsed = json.decodeFromString<LlmPlanPayload>(jsonText)
        SmotionLogStore.i(TAG, "LiteRT-LM parsed ${parsed.scenes.size} raw scene(s) vs ${sentences.size} script sentence(s).")
        return parsed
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
            Keep particlePreset="none" and vfxPreset="none" unless the feedback asks for particles/effects.
            Always keep at least 2 visual asset slots (background + main_subject) in "assets".
            $lessonsBlock
            Return ONLY one JSON object:
            {"id":${scene.id},"line":"spoken line","headline":"2-4 WORD HEADLINE","surroundings":"updated environment","techniqueNote":"updated note","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|verdict_stamp_card|myth_family_tree|comic_sfx_onomatopoeia","graphicCalloutText":"short callout","sourceCitation":"Source: citation or empty","sfxCue":"auto","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"none|auto|space_starfield|fire_embers|snow_mist|storm_rain_lightning|tartarus_ash_fog|kirby_krackle_energy|comic_speedlines","vfxPreset":"none|auto|comic_halftone_dots|impact_camera_shake|spotlight_dimmer|blood_moon_eclipse|comic_ink_slash_wipe|manga_screentone_fx","transitionType":"paper_wipe|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"}]}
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
        val bullets = lessons.take(6).joinToString("\n") { "- ${it.ruleText}" }
        return "\nLEARNED USER RULES:\n$bullets\n"
    }

    /**
     * Hard Structural Guard (v10.4):
     * 1. Guarantees multi-sentence Shorts/documentary scripts are ALWAYS split scene-by-scene
     *    even if a small on-device .litertlm model merges sentences into 1-2 scenes.
     * 2. Guarantees EVERY scene always has non-empty background + main_subject (+ prop) asset slots.
     */
    private fun enforceSceneBySceneAndAssets(
        originalScript: String,
        llmPlan: LlmPlanPayload,
        sourceLabel: String
    ): LlmPlanPayload {
        val expectedSentences = splitScriptIntoSentences(originalScript)
        val rawScenes = llmPlan.scenes.filter { it.line.isNotBlank() || it.headline.isNotBlank() }

        val minAcceptableScenes = if (expectedSentences.size >= 2) max(2, expectedSentences.size - 1) else 1

        val structuredScenes: List<LlmScenePayload> = if (rawScenes.size < minAcceptableScenes && expectedSentences.size >= 2) {
            SmotionLogStore.w(
                TAG,
                "$sourceLabel returned only ${rawScenes.size} scene(s) for ${expectedSentences.size} sentences — applying Scene-by-Scene Guard."
            )
            val fallbackPlan = buildTrainedOfflinePlan(originalScript)
            expectedSentences.mapIndexed { idx, sentence ->
                val base = fallbackPlan.scenes.getOrNull(idx) ?: LlmScenePayload(id = idx + 1, line = sentence)
                val matchingLlm = rawScenes.firstOrNull { candidate ->
                    val cLine = candidate.line.lowercase()
                    val sPrefix = sentence.lowercase().take(24)
                    sPrefix.length >= 8 && cLine.contains(sPrefix)
                } ?: rawScenes.getOrNull(idx)

                val merged = if (matchingLlm != null && rawScenes.size > 1) {
                    base.copy(
                        headline = matchingLlm.headline.trim().ifEmpty { base.headline },
                        surroundings = matchingLlm.surroundings.trim().ifEmpty { base.surroundings },
                        animation = matchingLlm.animation.trim().ifEmpty { base.animation },
                        graphicOverlay = matchingLlm.graphicOverlay.trim().ifEmpty { base.graphicOverlay },
                        graphicCalloutText = matchingLlm.graphicCalloutText.trim().ifEmpty { base.graphicCalloutText },
                        sourceCitation = matchingLlm.sourceCitation.trim().ifEmpty { base.sourceCitation },
                        assets = matchingLlm.assets.filter { it.promptToUser.isNotBlank() }
                    )
                } else {
                    base
                }
                normalizeScene(idx + 1, merged.copy(line = sentence))
            }
        } else {
            rawScenes.mapIndexed { idx, s -> normalizeScene(idx + 1, s) }
        }

        val cleanTitle = llmPlan.title.trim().ifEmpty {
            structuredScenes.firstOrNull()?.headline ?: "Smotion Video"
        }
        return LlmPlanPayload(title = cleanTitle, scenes = structuredScenes)
    }

    private fun normalizeScene(id: Int, s: LlmScenePayload): LlmScenePayload {
        val line = s.line.trim().ifEmpty { "Scene $id" }
        val headline = s.headline.trim().ifEmpty { extractHeadline(line) }
        val expertDefaults = VoxDirectorPlaybook.inferExpertAssets(line, headline)

        // Filter out blank asset prompts FIRST so empty prompts never hide missing asset slots
        val validLlmAssets = s.assets
            .map { a ->
                a.copy(
                    role = a.role.trim().lowercase().ifEmpty { "main_subject" },
                    promptToUser = a.promptToUser.trim(),
                    mediaHint = a.mediaHint.trim().ifEmpty { "photo or PNG cutout" }
                )
            }
            .filter { it.promptToUser.length >= 4 }

        val finalAssets = mutableListOf<LlmAssetPayload>()
        val bgAsset = validLlmAssets.firstOrNull { it.role == "background" }
            ?: expertDefaults.first { it.role == "background" }
        val subjectAsset = validLlmAssets.firstOrNull { it.role == "main_subject" }
            ?: validLlmAssets.firstOrNull { it.role != "background" && it.role != "prop_overlay" }?.copy(role = "main_subject")
            ?: expertDefaults.first { it.role == "main_subject" }
        val propAsset = validLlmAssets.firstOrNull { it.role == "prop_overlay" }
            ?: expertDefaults.firstOrNull { it.role == "prop_overlay" }

        finalAssets.add(bgAsset)
        finalAssets.add(subjectAsset)
        if (propAsset != null) finalAssets.add(propAsset)

        return s.copy(
            id = id,
            line = line,
            headline = headline,
            surroundings = s.surroundings.trim().ifEmpty { VoxDirectorPlaybook.inferExpertSurroundings(line) },
            assets = finalAssets
        )
    }

    private fun splitScriptIntoSentences(script: String): List<String> {
        val rawLines = script
            .replace("\r\n", "\n")
            .split(Regex("(?<=[.!?।])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (rawLines.isEmpty()) listOf(script.trim()) else rawLines
    }

    private fun ensureEngine(modelPath: String): Engine? {
        if (engine != null && loadedModelPath == modelPath) return engine
        closeEngineInternal()
        SmotionLogStore.i(TAG, "Initializing LiteRT-LM CPU engine for ${File(modelPath).name} (${File(modelPath).length() / (1024 * 1024)} MB)")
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
        SmotionLogStore.i(TAG, "LiteRT-LM engine initialized successfully.")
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
        val rawLines = splitScriptIntoSentences(script)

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
        val sentences = splitScriptIntoSentences(script)
        val numberedScript = sentences.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
        val prompt = """
            You are an expert Vox paper-collage motion graphics director for YouTube documentaries, science, mythology, and comics.
            ${VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT}
            IMPORTANT: Create EXACTLY ONE scene per numbered sentence (${sentences.size} scenes total). Keep particlePreset="none" and vfxPreset="none" for clean paper-collage graphics unless space/storm/fire/snow/underworld/comic energy explicitly applies. Every scene MUST include background + main_subject in assets[].
            $lessonsBlock
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD HEADLINE","surroundings":"environment description","techniqueNote":"why you chose this motion + overlay","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|comic_panel_pan|red_string_board|redaction_censor|geo_flight_path|academic_paper_highlight|data_line_chart|data_donut_chart|scale_magnitude_ruler|magnifier_loupe|verdict_stamp_card|scientist_bio_dossier|year_scrubber_ruler|anatomy_callout_pointers|claim_vs_evidence_matrix|archival_quote_waveform|myth_family_tree|deity_lore_codex|prophecy_scroll_reveal|myth_realms_map|myth_artifact_compare|ancient_odyssey_map|myth_constellation_sky|ancient_script_morph|parallel_myth_compare|comic_speech_bubble|comic_sfx_onomatopoeia|comic_issue_cover_card|comic_guided_panel_pan|comic_vs_movie_card|comic_arc_timeline|comic_page_layout_preview","graphicCalloutText":"short stat or callout","sourceCitation":"Source: NASA or empty","sfxCue":"auto|paper_tear_board|paper_pop_sticker|paper_slide_card|paper_crumple_snap|paper_tape_zip|paper_unfold_map|dramatic_boom|ancient_war_horn|temple_gong|thunderbolt_crack|underworld_drone|comic_punch_impact|laser_repulsor_blast|energy_powerup_charge|comic_page_snap","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"none|auto|space_starfield|fire_embers|snow_mist|storm_rain_lightning|tartarus_ash_fog|kirby_krackle_energy|comic_speedlines","vfxPreset":"none|auto|comic_halftone_dots|impact_camera_shake|spotlight_dimmer|blood_moon_eclipse|comic_ink_slash_wipe|manga_screentone_fx","transitionType":"paper_wipe|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}]}

            Numbered Script (${sentences.size} scenes):
            $numberedScript
        """.trimIndent()
        val raw = callGeminiJson(prompt, apiKey) ?: return null
        val jsonText = extractJsonObject(raw) ?: return null
        return json.decodeFromString<LlmPlanPayload>(jsonText)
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
            SmotionLogStore.w(TAG, "Gemini API returned HTTP ${conn.responseCode}")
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
        private const val TAG = "LocalAI"
    }
}
