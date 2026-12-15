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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
        geminiApiKey: String = "",
        openRouterApiKey: String = "",
        openRouterModel: String = "google/gemini-2.0-flash-exp:free",
        dualHostBanterMode: Boolean = false
    ): PlanResult = withContext(aiDispatcher) {
        val cleaned = scriptText.trim()
        if (cleaned.isEmpty()) {
            return@withContext PlanResult(LlmPlanPayload(), false, "Script was empty.")
        }

        val effectiveLessons = if (dualHostBanterMode) {
            listOf(
                DirectorLesson(
                    ruleText = "DUAL-HOST ANIMATED SHORTS MODE (Nicomeetssiren 9:16 style): Preserve any [HOST1:]/[HOST2:]/NICO:/SIREN: prefixes verbatim in 'line'. For every scene provide a concrete illustrated storybook 'background' query and a clear 'main_subject' query so imported assets.zip and vault assets auto-bind cleanly. Keep graphicOverlay='none' unless a key callout fits, and prefer smooth pop_in/ken_burns motion with crossfade transitions."
                )
            ) + lessons
        } else lessons

        val sentenceCount = splitScriptIntoSentences(cleaned).size
        val wholeScriptProfile = ScriptSemanticDirector.analyzeWholeScript(cleaned)
        SmotionLogStore.i(TAG, "Planning script (${cleaned.length} chars, $sentenceCount sentences, Domain=${wholeScriptProfile.domain.label}, ScienceDiagrams=${wholeScriptProfile.allowsScienceDiagrams}). LocalModel=${modelFilePath?.substringAfterLast('/') ?: "none"}, GeminiKey=${if (geminiApiKey.isNotBlank()) "set" else "none"}")

        // v10.26.1 Custom Bare-Metal C++17 ARM64 NEON GGUF Engine (Q4_0 / Q4_K_M / Q6_K / Q8_0)
        // Auto-unloads immediately in finally{} so 0 MB stays pinned while you browse/download assets!
        if (SmotionNativeLlmEngine.isGgufFile(modelFilePath)) {
            try {
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.release()
                val ggufPlan = runNativeGgufPlan(cleaned, modelFilePath!!, effectiveLessons, wholeScriptProfile)
                if (ggufPlan != null && ggufPlan.scenes.isNotEmpty()) {
                    val summaryLabel = SmotionNativeLlmEngine.summary()
                    val guarded = enforceSceneBySceneAndAssets(cleaned, ggufPlan, sourceLabel = "SmotionNativeGGUF")
                    val polished = guarded.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(
                            guarded.scenes,
                            allowsScienceDiagrams = wholeScriptProfile.allowsScienceDiagrams
                        )
                    )
                    val totalAssets = polished.scenes.sumOf { it.assets.size }
                    SmotionLogStore.i(TAG, "Smotion Native C++ GGUF plan ready: ${polished.scenes.size} scenes, $totalAssets asset slots.")
                    return@withContext PlanResult(
                        plan = polished,
                        usedLocalLlm = true,
                        note = "Directed ${polished.scenes.size} scenes via Smotion Bare-Metal ARM64 Engine ($summaryLabel)."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.e(TAG, "Smotion Native GGUF planning failed; falling back to Offline Semantic Director", t)
            } finally {
                SmotionNativeLlmEngine.unload()
            }
        }

        // v10.22: Prefer OpenRouter API when configured, then fast Gemini API, then Local LiteRT-LM, then Playbook
        if (openRouterApiKey.isNotBlank()) {
            try {
                val orPlan = runOpenRouterCloudPlan(cleaned, effectiveLessons, openRouterApiKey.trim(), openRouterModel.trim())
                if (orPlan != null && orPlan.scenes.isNotEmpty()) {
                    val guarded = enforceSceneBySceneAndAssets(cleaned, orPlan, sourceLabel = "OpenRouter")
                    val polished = guarded.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(guarded.scenes, allowsScienceDiagrams = wholeScriptProfile.allowsScienceDiagrams)
                    )
                    val totalAssets = polished.scenes.sumOf { it.assets.size }
                    SmotionLogStore.i(TAG, "OpenRouter plan ready: ${polished.scenes.size} scenes, $totalAssets visual asset slots.")
                    return@withContext PlanResult(
                        plan = polished,
                        usedLocalLlm = true,
                        note = "Directed ${polished.scenes.size} scenes ($totalAssets asset slots) via OpenRouter ($openRouterModel)."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.e(TAG, "OpenRouter planning failed; falling back to Gemini / Local AI", t)
            }
        }

        // v10.19: Prefer fast Gemini API (~7s) when key is set; use local .litertlm offline or as fallback
        if (geminiApiKey.isNotBlank()) {
            try {
                val cloudPlan = runGeminiCloudPlan(cleaned, effectiveLessons, geminiApiKey.trim())
                if (cloudPlan != null && cloudPlan.scenes.isNotEmpty()) {
                    val guarded = enforceSceneBySceneAndAssets(cleaned, cloudPlan, sourceLabel = "Gemini")
                    val polished = guarded.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(guarded.scenes, allowsScienceDiagrams = wholeScriptProfile.allowsScienceDiagrams)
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
                SmotionLogStore.e(TAG, "Gemini API planning failed; falling back to Local AI / Playbook", t)
            }
        }

        if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists() && !modelFilePath.lowercase().endsWith(".gguf")) {
            try {
                // Free Neural TTS ONNX memory before loading LiteRT-LM on 6 GB RAM phones
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.release()
                val llmPlan = runLiteRtPlan(cleaned, modelFilePath, effectiveLessons)
                if (llmPlan != null && llmPlan.scenes.isNotEmpty()) {
                    val guarded = enforceSceneBySceneAndAssets(cleaned, llmPlan, sourceLabel = "LiteRT-LM")
                    val polished = guarded.copy(
                        scenes = VoxDirectorPlaybook.applyCraftPolish(guarded.scenes, allowsScienceDiagrams = wholeScriptProfile.allowsScienceDiagrams)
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
                SmotionLogStore.e(TAG, "LiteRT-LM planning failed; falling back to Offline Playbook", t)
            } finally {
                closeEngineInternal()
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
        geminiApiKey: String = "",
        openRouterApiKey: String = "",
        openRouterModel: String = "google/gemini-2.0-flash-exp:free"
    ): SceneFixResult = withContext(aiDispatcher) {
        val feedback = userFeedback.trim()
        val learnedRule = feedback.take(140)

        if (SmotionNativeLlmEngine.isGgufFile(modelFilePath)) {
            try {
                val fixed = runNativeGgufSceneFix(scene, feedback, modelFilePath!!, lessons)
                if (fixed != null) {
                    SmotionLogStore.i(TAG, "Fixed Scene ${scene.id} using Smotion Native C++ GGUF Engine.")
                    return@withContext SceneFixResult(
                        updatedScene = fixed.copy(id = scene.id),
                        usedLocalLlm = true,
                        learnedRule = learnedRule,
                        note = "Fixed Scene ${scene.id} via Smotion Bare-Metal GGUF Engine & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Native GGUF scene fix failed; trying fallback", t)
            } finally {
                SmotionNativeLlmEngine.unload()
            }
        }

        if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists() && !modelFilePath.lowercase().endsWith(".gguf")) {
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

        if (openRouterApiKey.isNotBlank()) {
            try {
                val fixed = runOpenRouterCloudSceneFix(scene, feedback, lessons, openRouterApiKey.trim(), openRouterModel.trim())
                if (fixed != null) {
                    SmotionLogStore.i(TAG, "Fixed Scene ${scene.id} using OpenRouter API.")
                    return@withContext SceneFixResult(
                        updatedScene = fixed.copy(id = scene.id),
                        usedLocalLlm = true,
                        learnedRule = learnedRule,
                        note = "Fixed Scene ${scene.id} via OpenRouter API & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "OpenRouter scene fix failed; trying Gemini / offline patch", t)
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
        val semanticProfile = ScriptSemanticDirector.analyzeWholeScript(script)

        // Compact prompt for 1B-4B on-device .litertlm models. The script is sent in small
        // chunks so output stays short (no truncated JSON, no context overflow on 6 GB RAM).
        val systemPrompt = """
            ${semanticProfile.briefForLlm}
            You are a Vox paper-collage motion graphics director for YouTube Shorts and documentaries.
            $APP_CAPABILITIES
            STRICT RULES:
            1. Create EXACTLY ONE scene object for EACH numbered line (NEVER merge or skip lines). Copy the line text exactly into "line".
            2. Every scene MUST include 2 assets: one "background" and one "main_subject". "promptToUser" is a stock-photo SEARCH QUERY: 2-5 concrete nouns (e.g. "Zeus marble statue", "Mars surface"), no style words.
            3. Keep "particlePreset":"none" and "vfxPreset":"none" (only use space_starfield, storm_rain_lightning, fire_embers, snow_mist, tartarus_ash_fog, or kirby_krackle_energy when the line literally depicts space/storm/fire/snow/underworld/comic energy).
            4. Choose topic-matched paper "animation" (NEVER random): popup_book_fold (stories/chapters/hooks), pull_tab_reveal (steps/data/comparisons), kraft_envelope_reveal (secrets/classified/dossiers), crumpled_paper_unfold (chaos/war/mistakes), origami_diamond_fold (tech/architecture/science), ink_bleed_reveal (history/myth/manuscripts), paper_unfold_3d (reveals), grid_shatter_3d (shocks), ken_burns (quiet pauses). Match "transitionType": paper_portal_zoom (deep dive), torn_window_peek (secrets), spiral_notebook_curl (notes/study), burning_paper_ember (fire/ancient), liquid_ink_splash (ink/spill), paper_wipe.
            $lessonsBlock
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken sentence","headline":"2-4 WORD HEADLINE","surroundings":"clean paper-collage environment","animation":"pop_in","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|cinema_dash_bullets|cinema_theory_cards|verdict_stamp_card|torn_paper_lower_third|torn_paper_note_stamp|cinema_dash_bullets|cinema_theory_cards|myth_family_tree|comic_sfx_onomatopoeia","graphicCalloutText":"short stat or empty","sourceCitation":"Source: NASA or empty","sfxCue":"auto","particlePreset":"none","vfxPreset":"none","assets":[{"role":"background","promptToUser":"concrete search query","mediaHint":"photo"},{"role":"main_subject","promptToUser":"concrete search query","mediaHint":"photo or PNG cutout"}]}]}
        """.trimIndent()

        val deadline = System.currentTimeMillis() + LOCAL_TOTAL_BUDGET_MS
        val chunks = sentences.chunked(LOCAL_CHUNK_SENTENCES)
        val allScenes = mutableListOf<LlmScenePayload>()
        var title = ""
        for ((ci, chunk) in chunks.withIndex()) {
            val remaining = deadline - System.currentTimeMillis()
            if (remaining < 15_000L) {
                SmotionLogStore.w(TAG, "LiteRT-LM time budget used up at chunk ${ci + 1}/${chunks.size}; Offline Playbook directs the rest.")
                break
            }
            val numbered = chunk.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
            val userPrompt = "Numbered Script (${chunk.size} lines -> return exactly ${chunk.size} objects in scenes[]):\n$numbered\n\nReturn ONLY valid JSON:"
            val started = System.currentTimeMillis()
            val raw = withTimeoutOrNull(minOf(LOCAL_CHUNK_TIMEOUT_MS, remaining)) {
                runPrompt(activeEngine, systemPrompt, userPrompt)
            }
            if (raw == null) {
                SmotionLogStore.w(TAG, "LiteRT-LM chunk ${ci + 1}/${chunks.size} timed out; Offline Playbook directs the rest.")
                break
            }
            SmotionLogStore.i(TAG, "LiteRT-LM chunk ${ci + 1}/${chunks.size}: ${raw.length} chars in ${(System.currentTimeMillis() - started) / 1000}s (preview: ${raw.take(100)})")
            val parsed = parsePlanLenient(raw)
            if (parsed == null) {
                SmotionLogStore.w(TAG, "LiteRT-LM chunk ${ci + 1} had no parseable JSON; Offline Playbook covers those lines.")
                continue
            }
            if (title.isBlank() && ci == 0) title = parsed.title
            // When counts match, pin the exact sentence so the guard aligns scenes across chunks.
            allScenes += if (parsed.scenes.size == chunk.size) parsed.scenes.mapIndexed { i, sc -> sc.copy(line = chunk[i]) } else parsed.scenes
        }
        SmotionLogStore.i(TAG, "LiteRT-LM produced ${allScenes.size} raw scene(s) for ${sentences.size} sentence(s).")
        return if (allScenes.isEmpty()) null else LlmPlanPayload(title = title, scenes = allScenes)
    }

    /** Parses the whole JSON plan, or salvages every complete scene object from truncated output. */
    private fun parsePlanLenient(raw: String): LlmPlanPayload? {
        extractJsonObject(raw)?.let { text ->
            runCatching { json.decodeFromString<LlmPlanPayload>(text) }.getOrNull()?.let { if (it.scenes.isNotEmpty()) return it }
        }
        val scenes = salvageJsonObjectsInArray(raw.replace(Regex("<think>[\\s\\S]*?</think>"), ""), "\"scenes\"")
            .mapNotNull { runCatching { json.decodeFromString<LlmScenePayload>(it) }.getOrNull() }
        if (scenes.isNotEmpty()) SmotionLogStore.w(TAG, "Salvaged ${scenes.size} complete scene(s) from malformed/truncated JSON.")
        return if (scenes.isEmpty()) null else LlmPlanPayload(title = "", scenes = scenes)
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
            {"id":${scene.id},"line":"spoken line","headline":"2-4 WORD HEADLINE","surroundings":"updated environment","techniqueNote":"updated note","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst|torn_paper_reveal|torn_paper_slap|torn_paper_accordion|torn_paper_flip|torn_paper_jitter","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|cinema_dash_bullets|cinema_theory_cards|verdict_stamp_card|torn_paper_lower_third|torn_paper_note_stamp|cinema_dash_bullets|cinema_theory_cards|myth_family_tree|comic_sfx_onomatopoeia","graphicCalloutText":"short callout","sourceCitation":"Source: citation or empty","sfxCue":"auto","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"none|auto|space_starfield|fire_embers|snow_mist|storm_rain_lightning|tartarus_ash_fog|kirby_krackle_energy|comic_speedlines","vfxPreset":"none|auto|comic_halftone_dots|impact_camera_shake|spotlight_dimmer|blood_moon_eclipse|comic_ink_slash_wipe|manga_screentone_fx","transitionType":"paper_wipe|torn_center_rip|torn_strips|torn_crumple|torn_diagonal_tear|torn_vertical_rip|torn_collage_burst|torn_quad_shutter|torn_page_peel|torn_zigzag_shred|torn_burnt_parchment|torn_tape_unpeel|torn_pinhole_tear|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"}]}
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

    /**
     * v10.40 Lightweight single-shot JSON/prompt helper for TornPaperArtStudio.
     * Supports both bare-metal ARM64 GGUF and LiteRT-LM (.litertlm) models loaded in Smotion,
     * releasing TTS before inference and unloading GGUF afterward to protect 6 GB RAM.
     */
    suspend fun runQuickLocalJson(
        modelFilePath: String?,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 360
    ): String? = withContext(Dispatchers.Default) {
        if (modelFilePath.isNullOrBlank()) return@withContext null
        if (SmotionNativeLlmEngine.isGgufFile(modelFilePath)) {
            return@withContext try {
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.release()
                SmotionNativeLlmEngine.generateJson(
                    path = modelFilePath,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxNewTokens = maxTokens,
                    temperature = 0.25f
                )
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Quick local GGUF prompt failed: ${t.message}")
                null
            } finally {
                SmotionNativeLlmEngine.unload()
            }
        }
        val file = File(modelFilePath)
        if (!file.exists()) return@withContext null
        try {
            com.sarim.smotion.audio.LocalNeuralVoiceEngine.release()
            val active = ensureEngine(modelFilePath) ?: return@withContext null
            runPrompt(active, systemPrompt, userPrompt).takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            SmotionLogStore.w(TAG, "Quick local LiteRT-LM prompt failed: ${t.message}")
            null
        }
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
        val sentences = splitScriptIntoSentences(originalScript)
        val rawScenes = llmPlan.scenes.filter { it.line.isNotBlank() || it.headline.isNotBlank() }
        val indexAligned = rawScenes.size == sentences.size
        if (!indexAligned) {
            SmotionLogStore.w(TAG, "$sourceLabel returned ${rawScenes.size} scene(s) for ${sentences.size} sentences — re-mapping strictly 1 scene per sentence.")
        }
        val fallbackPlan by lazy { buildTrainedOfflinePlan(originalScript) }
        val used = mutableSetOf<Int>()
        var llmHits = 0
        // Always exactly one scene per sentence with the exact spoken line (keeps captions + voice sync correct).
        val structuredScenes = sentences.mapIndexed { idx, sentence ->
            val matchIdx = rawScenes.indices.firstOrNull { it !in used && lineMatchesSentence(rawScenes[it].line, sentence) }
                ?: idx.takeIf { indexAligned && it !in used }
            val base = if (matchIdx != null) {
                used += matchIdx
                llmHits++
                rawScenes[matchIdx]
            } else {
                fallbackPlan.scenes.getOrNull(idx) ?: LlmScenePayload(id = idx + 1, line = sentence)
            }
            normalizeScene(idx + 1, base.copy(line = sentence))
        }
        if (llmHits < sentences.size) {
            SmotionLogStore.i(TAG, "$sourceLabel directed $llmHits/${sentences.size} scenes; Offline Playbook filled the other ${sentences.size - llmHits}.")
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
        val semanticProfile = ScriptSemanticDirector.analyzeWholeScript(script)
        val semanticPlan = ScriptSemanticDirector.directWholeScript(script, rawLines)
        val polished = VoxDirectorPlaybook.applyCraftPolish(
            scenes = semanticPlan.scenes,
            allowsScienceDiagrams = semanticProfile.allowsScienceDiagrams,
            respectExplicitNone = true
        )
        return semanticPlan.copy(scenes = polished)
    }

    private fun applyHeuristicSceneFix(scene: SceneBeat, feedback: String): LlmScenePayload {
        val lower = feedback.lowercase()
        val newAnim = when {
            lower.contains("popup") || lower.contains("pop-up") || lower.contains("accordion") || lower.contains("book") -> "popup_book_fold"
            lower.contains("pull tab") || lower.contains("pull-tab") || lower.contains("pull") -> "pull_tab_reveal"
            lower.contains("origami") || lower.contains("diamond") -> "origami_diamond_fold"
            lower.contains("crumple") || lower.contains("crinkle") -> "crumpled_paper_unfold"
            lower.contains("envelope") || lower.contains("kraft") || lower.contains("dossier") -> "kraft_envelope_reveal"
            lower.contains("unfold") -> "paper_unfold_3d"
            lower.contains("ink bleed") || lower.contains("ink") -> "ink_bleed_reveal"
            lower.contains("shatter") || lower.contains("grid") -> "grid_shatter_3d"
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
            lower.contains("portal") -> "paper_portal_zoom"
            lower.contains("peek") || lower.contains("window") -> "torn_window_peek"
            lower.contains("notebook") || lower.contains("spiral") -> "spiral_notebook_curl"
            lower.contains("ember") || lower.contains("burn") -> "burning_paper_ember"
            lower.contains("ink splash") || lower.contains("liquid ink") -> "liquid_ink_splash"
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

    /**
     * v10.20 Natural whole-word headline extractor:
     * Preserves real English phrasing (never deletes grammar words like "if/an/was" or chops words mid-letter).
     */
    private fun extractHeadline(sentence: String): String {
        val trimmed = sentence.trim().trimEnd('.', '!', '?')
        if (trimmed.isEmpty()) return "KEY MOMENT"

        val colonIdx = trimmed.indexOf(':')
        if (colonIdx > 0 && colonIdx < trimmed.lastIndex) {
            val after = trimmed.substring(colonIdx + 1).trim().split(Regex("\\s+")).take(3).joinToString(" ")
            val beforeWords = trimmed.substring(0, colonIdx).trim().split(Regex("\\s+")).take(3).joinToString(" ")
            val combined = "$beforeWords: $after".uppercase()
            if (combined.length <= 36) return combined
        }

        val firstClause = trimmed.split(Regex("[,;—–]")).firstOrNull()?.trim().orEmpty()
        val clauseWords = firstClause.split(Regex("\\s+")).filter { it.isNotBlank() }
        val candidateWords = if (clauseWords.size in 2..6) clauseWords else trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }

        val out = StringBuilder()
        var count = 0
        for (w in candidateWords) {
            val cleanW = w.trim(',', ';', '"', '\'')
            if (cleanW.isEmpty()) continue
            val nextLen = if (out.isEmpty()) cleanW.length else out.length + 1 + cleanW.length
            if (count >= 2 && (nextLen > 34 || count >= 5)) break
            if (out.isNotEmpty()) out.append(' ')
            out.append(cleanW)
            count++
        }
        return out.toString().uppercase().ifBlank { "KEY MOMENT" }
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

    private fun runNativeGgufPlan(
        script: String,
        modelPath: String,
        lessons: List<DirectorLesson>,
        semanticProfile: ScriptSemanticDirector.ScriptContextProfile
    ): LlmPlanPayload? {
        val sentences = splitScriptIntoSentences(script)
        if (sentences.isEmpty()) return null
        val lessonsBlock = formatLessonsBlock(lessons).take(220)
        val chunkSize = 4
        val allScenes = mutableListOf<LlmScenePayload>()
        var resolvedTitle = ""

        var startIdx = 0
        while (startIdx < sentences.size) {
            val endIdx = (startIdx + chunkSize).coerceAtMost(sentences.size)
            val batch = sentences.subList(startIdx, endIdx)
            val numberedBatch = batch.mapIndexed { offset, s -> "${startIdx + offset + 1}. $s" }.joinToString("\n")
            val sysPrompt = "Documentary director. Domain=${semanticProfile.domain.label}, ScienceDiagrams=${semanticProfile.allowsScienceDiagrams}. Output ONLY compact JSON. $lessonsBlock"
            val userPrompt = """
                JSON for lines ${startIdx + 1}-$endIdx: {"t":"Short Title","s":[{"i":${startIdx + 1},"h":"2-4 WORD HEADLINE","o":"none|stat_counter|highlight_circle|cinema_theory_cards|world_map_route|timeline_eras","c":"short callout","a":"2-4 concrete visual nouns"}]}
                Lines:
                $numberedBatch
            """.trimIndent()
            val t0 = System.currentTimeMillis()
            val raw = SmotionNativeLlmEngine.generateJson(
                path = modelPath,
                systemPrompt = sysPrompt,
                userPrompt = userPrompt,
                maxNewTokens = (batch.size * 52).coerceIn(140, 260),
                temperature = 0.1f
            )
            val elapsedMs = System.currentTimeMillis() - t0
            SmotionLogStore.i(TAG, "Native GGUF batch ${startIdx + 1}-$endIdx/${sentences.size} finished in ${elapsedMs}ms (${raw?.length ?: 0} chars)")
            val jsonText = raw?.let { extractJsonObject(it) }
            val parsedObj = jsonText?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
            val arr = parsedObj?.optJSONArray("s") ?: parsedObj?.optJSONArray("scenes")
            if (parsedObj != null && arr != null && arr.length() > 0) {
                val t = parsedObj.optString("t", parsedObj.optString("title", "")).trim()
                if (resolvedTitle.isBlank() && t.isNotBlank()) resolvedTitle = t
                for (offset in batch.indices) {
                    val item = arr.optJSONObject(offset)
                    val sceneId = startIdx + offset + 1
                    val line = batch[offset]
                    val headline = item?.let { it.optString("h", "").ifBlank { it.optString("headline", "") } }?.trim().orEmpty()
                    val overlay = item?.let { it.optString("o", "").ifBlank { it.optString("graphicOverlay", "none") } }?.trim().orEmpty().ifBlank { "none" }
                    val callout = item?.let { it.optString("c", "").ifBlank { it.optString("graphicCalloutText", "") } }?.trim().orEmpty()
                    val assetPrompt = item?.optString("a", "")?.trim().orEmpty().ifBlank { headline.ifBlank { line.take(36) } }
                    allScenes.add(
                        LlmScenePayload(
                            id = sceneId,
                            line = line,
                            headline = headline.ifBlank { line.split(Regex("\\s+")).take(4).joinToString(" ").uppercase() },
                            animation = if (offset % 2 == 0) "pop_in" else "ken_burns",
                            graphicOverlay = overlay,
                            graphicCalloutText = callout,
                            scienceDiagram = "none",
                            transitionType = if (offset == 0) "paper_wipe" else "crossfade",
                            cameraMotion = if (offset % 2 == 0) "zoom_in" else "pan_lr",
                            assets = listOf(
                                LlmAssetPayload(role = "main_subject", promptToUser = assetPrompt, mediaHint = "photo or archival illustration")
                            )
                        )
                    )
                }
            } else if (startIdx == 0) {
                return null
            }
            startIdx = endIdx
        }
        if (allScenes.isEmpty()) return null
        return LlmPlanPayload(
            title = resolvedTitle.ifBlank { "Documentary Episode" },
            scenes = allScenes
        )
    }

    private fun runNativeGgufSceneFix(
        scene: SceneBeat,
        feedback: String,
        modelPath: String,
        lessons: List<DirectorLesson>
    ): LlmScenePayload? {
        val sysPrompt = "Revise ONLY Scene ${scene.id} of a documentary video. Return ONLY one valid JSON object matching LlmScenePayload. ${formatLessonsBlock(lessons)}"
        val usrPrompt = "Scene ${scene.id}: line=\"${scene.line}\", headline=\"${scene.headline}\". Feedback: \"$feedback\"."
        val raw = SmotionNativeLlmEngine.generateJson(modelPath, sysPrompt, usrPrompt, maxNewTokens = 260, temperature = 0.15f) ?: return null
        val jsonText = extractJsonObject(raw) ?: return null
        return normalizeScene(scene.id, json.decodeFromString<LlmScenePayload>(jsonText))
    }

    /** Called when Smotion goes into the background so Android LMK never kills the app while downloading assets. */
    fun releaseBackgroundMemory() {
        closeEngineInternal()
        SmotionNativeLlmEngine.unload()
    }

    fun release() {
        releaseBackgroundMemory()
        aiDispatcher.close()
    }


    private fun runOpenRouterCloudPlan(
        script: String,
        lessons: List<DirectorLesson>,
        apiKey: String,
        model: String
    ): LlmPlanPayload? {
        val lessonsBlock = formatLessonsBlock(lessons)
        val sentences = splitScriptIntoSentences(script)
        val semanticProfile = ScriptSemanticDirector.analyzeWholeScript(script)
        val numberedScript = sentences.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
        val prompt = """
            ${semanticProfile.briefForLlm}
            You are an expert Vox paper-collage motion graphics director for YouTube documentaries, science, mythology, and comics.
            ${VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT}
            $APP_CAPABILITIES
            Asset "promptToUser" values are stock-photo SEARCH QUERIES: 2-5 concrete nouns (e.g. "Zeus marble statue"), no style words.
            IMPORTANT: Create EXACTLY ONE scene per numbered sentence (${sentences.size} scenes total), copying each sentence exactly into "line". Keep particlePreset="none" and vfxPreset="none" for clean paper-collage graphics unless space/storm/fire/snow/underworld/comic energy explicitly applies. Every scene MUST include background + main_subject in assets[].
            $lessonsBlock
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-5 WORD HEADLINE","surroundings":"environment description","techniqueNote":"why you chose this motion + overlay","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst|torn_paper_reveal|torn_paper_slap|torn_paper_accordion|torn_paper_flip|torn_paper_jitter","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|cinema_dash_bullets|cinema_theory_cards|comic_panel_pan|red_string_board|redaction_censor|geo_flight_path","graphicCalloutText":"short stat or callout","sourceCitation":"Source: Archive or empty","sfxCue":"auto|paper_tear_board|paper_pop_sticker|paper_slide_card|dramatic_boom","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"none|auto|space_starfield|fire_embers|snow_mist|storm_rain_lightning","vfxPreset":"none|auto|comic_halftone_dots|impact_camera_shake|spotlight_dimmer","transitionType":"paper_wipe|torn_center_rip|torn_strips|torn_crumple|torn_diagonal_tear|torn_vertical_rip|torn_collage_burst|torn_quad_shutter|torn_page_peel|torn_zigzag_shred|torn_burnt_parchment|torn_tape_unpeel|torn_pinhole_tear|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"}]}]}

            Numbered Script (${sentences.size} scenes):
            $numberedScript
        """.trimIndent()
        val raw = callOpenRouterJson(prompt, apiKey, model) ?: return null
        val jsonText = extractJsonObject(raw) ?: return null
        return json.decodeFromString<LlmPlanPayload>(jsonText)
    }

    private fun runOpenRouterCloudSceneFix(
        scene: SceneBeat,
        feedback: String,
        lessons: List<DirectorLesson>,
        apiKey: String,
        model: String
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
        val raw = callOpenRouterJson(prompt, apiKey, model) ?: return null
        val jsonText = extractJsonObject(raw) ?: return null
        return normalizeScene(scene.id, json.decodeFromString<LlmScenePayload>(jsonText))
    }

    private fun callOpenRouterJson(prompt: String, apiKey: String, model: String): String? {
        val primaryModel = model.ifBlank { "google/gemini-2.0-flash-exp:free" }
        val modelsToTry = listOf(primaryModel, "google/gemini-2.0-flash-exp:free", "meta-llama/llama-3.3-70b-instruct:free").distinct()
        for (m in modelsToTry) {
            val res = callOpenRouterModel(m, prompt, apiKey)
            if (res != null) return res
        }
        return null
    }

    private fun callOpenRouterModel(model: String, prompt: String, apiKey: String): String? {
        val url = "https://openrouter.ai/api/v1/chat/completions"
        val payload = JSONObject().apply {
            put("model", model)
            put("temperature", 0.35)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "You are a precise JSON-only motion graphics director. Return valid JSON with no markdown commentary.")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12000
            readTimeout = 90000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("HTTP-Referer", "https://github.com/Sarim4151/Smotion")
            setRequestProperty("X-Title", "Smotion Studio")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) {
            SmotionLogStore.w(TAG, "OpenRouter $model returned HTTP ${conn.responseCode}")
            conn.disconnect()
            return null
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val root = JSONObject(body)
        val choices = root.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val msg = choices.getJSONObject(0).optJSONObject("message") ?: return null
        return msg.optString("content", "").takeIf { it.isNotBlank() }
    }

    private fun runGeminiCloudPlan(
        script: String,
        lessons: List<DirectorLesson>,
        apiKey: String
    ): LlmPlanPayload? {
        val lessonsBlock = formatLessonsBlock(lessons)
        val sentences = splitScriptIntoSentences(script)
        val semanticProfile = ScriptSemanticDirector.analyzeWholeScript(script)
        val numberedScript = sentences.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
        val prompt = """
            ${semanticProfile.briefForLlm}
            You are an expert Vox paper-collage motion graphics director for YouTube documentaries, science, mythology, and comics.
            ${VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT}
            $APP_CAPABILITIES
            Asset "promptToUser" values are stock-photo SEARCH QUERIES: 2-5 concrete nouns (e.g. "Zeus marble statue"), no style words.
            IMPORTANT: Create EXACTLY ONE scene per numbered sentence (${sentences.size} scenes total), copying each sentence exactly into "line". Keep particlePreset="none" and vfxPreset="none" for clean paper-collage graphics unless space/storm/fire/snow/underworld/comic energy explicitly applies. Every scene MUST include background + main_subject in assets[].
            $lessonsBlock
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD HEADLINE","surroundings":"environment description","techniqueNote":"why you chose this motion + overlay","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst|torn_paper_reveal|torn_paper_slap|torn_paper_accordion|torn_paper_flip|torn_paper_jitter","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight|vs_split_screen|cinema_dash_bullets|cinema_theory_cards|comic_panel_pan|red_string_board|redaction_censor|geo_flight_path|academic_paper_highlight|data_line_chart|data_donut_chart|scale_magnitude_ruler|magnifier_loupe|verdict_stamp_card|torn_paper_lower_third|torn_paper_note_stamp|scientist_bio_dossier|year_scrubber_ruler|anatomy_callout_pointers|claim_vs_evidence_matrix|archival_quote_waveform|myth_family_tree|deity_lore_codex|prophecy_scroll_reveal|myth_realms_map|myth_artifact_compare|ancient_odyssey_map|myth_constellation_sky|ancient_script_morph|parallel_myth_compare|comic_speech_bubble|comic_sfx_onomatopoeia|comic_issue_cover_card|comic_guided_panel_pan|comic_vs_movie_card|comic_arc_timeline|comic_page_layout_preview","graphicCalloutText":"short stat or callout","sourceCitation":"Source: NASA or empty","sfxCue":"auto|paper_tear_board|paper_pop_sticker|paper_slide_card|paper_crumple_snap|paper_tape_zip|paper_unfold_map|dramatic_boom|ancient_war_horn|temple_gong|thunderbolt_crack|underworld_drone|comic_punch_impact|laser_repulsor_blast|energy_powerup_charge|comic_page_snap","boardSurface":"none|green_blackboard|lab_whiteboard|blueprint_grid|archival_notebook","boardLines":[],"scienceDiagram":"none|orbit_gravity|atom_electrons|dna_helix|wave_frequency|function_graph_2d|equation_morph|vector_field|cause_flowchart","particlePreset":"none|auto|space_starfield|fire_embers|snow_mist|storm_rain_lightning|tartarus_ash_fog|kirby_krackle_energy|comic_speedlines","vfxPreset":"none|auto|comic_halftone_dots|impact_camera_shake|spotlight_dimmer|blood_moon_eclipse|comic_ink_slash_wipe|manga_screentone_fx","transitionType":"paper_wipe|torn_center_rip|torn_strips|torn_crumple|torn_diagonal_tear|torn_vertical_rip|torn_collage_burst|torn_quad_shutter|torn_page_peel|torn_zigzag_shred|torn_burnt_parchment|torn_tape_unpeel|torn_pinhole_tear|crossfade|dip_to_black|flash_white|whip_pan|hard_cut","cameraMotion":"zoom_in|zoom_out|pan_lr|pan_rl|static_lock","chapterTitle":"","chartDataSpec":"","guidedComicPanelPan":false,"assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}]}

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
        // gemini-2.0-flash is retired; the -latest alias tracks the current Flash model.
        for (model in listOf("gemini-flash-latest", "gemini-2.5-flash")) {
            val res = callGeminiModel(model, prompt, apiKey)
            if (res != null) return res
        }
        return null
    }

    private fun callGeminiModel(model: String, prompt: String, apiKey: String): String? {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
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
            readTimeout = 90000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) {
            SmotionLogStore.w(TAG, "Gemini $model returned HTTP ${conn.responseCode}")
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

    /**
     * v13.5.1 Local AI Dual-Host Banter Script Writer:
     * Converts any plain script or story topic into snappy [HOST1:] / [HOST2:] Nicomeetssiren-style
     * 2-host dialogue using Local GGUF or LiteRT-LM (with instant offline fallback if no model is loaded).
     */
    suspend fun rewriteScriptAsDualHostBanter(
        rawScript: String,
        modelFilePath: String?
    ): Pair<String, String> = withContext(aiDispatcher) {
        val cleaned = rawScript.trim()
        if (cleaned.isEmpty()) return@withContext "" to "Paste a script or story idea first."

        val sysPrompt = "You are a witty animated YouTube Shorts dialogue writer in the style of Nicomeetssiren. Rewrite the user's story or script into 6 to 12 punchy back-and-forth lines between two hosts. Start EVERY line with either [HOST1:] (curious, surprised comedic host) or [HOST2:] (clever storyteller host). Keep each line short (1 sentence, 7-18 words), vivid, and fun. Output ONLY the [HOST1:]/[HOST2:] lines with no intro or markdown."
        val usrPrompt = "Rewrite into snappy [HOST1:] and [HOST2:] animated Shorts banter:\n$cleaned"

        fun sanitizeBanter(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val lines = raw.replace(Regex("<think>[\\s\\S]*?</think>"), "")
                .lines()
                .map { it.trim().removePrefix("- ").removePrefix("* ") }
                .filter { it.isNotBlank() && (it.startsWith("[HOST1:]", true) || it.startsWith("[HOST2:]", true) || it.startsWith("HOST1:", true) || it.startsWith("HOST2:", true) || it.startsWith("NICO:", true) || it.startsWith("SIREN:", true)) }
                .map { line ->
                    val (spk, txt) = com.sarim.smotion.render.StorybookBanterShortsEngine.parseSpeakerTag(line)
                    val tag = if (spk == 2) "[HOST2:]" else "[HOST1:]"
                    "$tag $txt"
                }
            return if (lines.size >= 3) lines.joinToString("\n") else null
        }

        if (SmotionNativeLlmEngine.isGgufFile(modelFilePath)) {
            try {
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.release()
                val out = SmotionNativeLlmEngine.generateJson(
                    modelFilePath!!, sysPrompt, usrPrompt, maxNewTokens = 480, temperature = 0.55f
                )
                sanitizeBanter(out)?.let { return@withContext it to "🤖 Rewrote script as 2-Host Banter via Local GGUF AI!" }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Local GGUF banter rewrite failed; trying fallback", t)
            } finally {
                SmotionNativeLlmEngine.unload()
            }
        }

        if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists() && !modelFilePath.lowercase().endsWith(".gguf")) {
            try {
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.release()
                val eng = ensureEngine(modelFilePath)
                if (eng != null) {
                    val out = withTimeoutOrNull(45_000L) { runPrompt(eng, sysPrompt, usrPrompt) }
                    sanitizeBanter(out)?.let { return@withContext it to "🤖 Rewrote script as 2-Host Banter via Local LiteRT-LM!" }
                }
            } catch (t: Throwable) {
                SmotionLogStore.w(TAG, "Local LiteRT-LM banter rewrite failed; using offline banter formatter", t)
            } finally {
                closeEngineInternal()
            }
        }

        // Instant offline banter formatter (preserves every beat cleanly)
        val sentences = splitScriptIntoSentences(cleaned)
        val formatted = sentences.mapIndexed { idx, sent ->
            val (existingSpk, body) = com.sarim.smotion.render.StorybookBanterShortsEngine.parseSpeakerTag(sent)
            val spk = when {
                existingSpk in 1..2 -> existingSpk
                body.contains('?') || body.contains('!') -> 1
                else -> if (idx % 2 == 0) 2 else 1
            }
            val tag = if (spk == 1) "[HOST1:]" else "[HOST2:]"
            "$tag $body"
        }.joinToString("\n")
        formatted to "🎭 Formatted ${sentences.size} lines into [HOST1:]/[HOST2:] Banter (load a Local AI model for full creative rewrites)."
    }

    companion object {
        private const val TAG = "LocalAI"
        private const val LOCAL_CHUNK_SENTENCES = 6
        private const val LOCAL_CHUNK_TIMEOUT_MS = 150_000L
        private const val LOCAL_TOTAL_BUDGET_MS = 420_000L

        /** What Smotion can actually render, so the director only asks for things the app can do. */
        const val APP_CAPABILITIES = "Smotion renders each scene as: a paper-textured background photo, a torn-paper PNG cutout of the main subject, optional editorial overlay (chart, map route, stat counter, stamp, quote card), chalk/whiteboard writing, science diagrams, captions and paper foley SFX. Visual assets are auto-searched on Wikimedia/NASA/museums/Pexels using the asset prompt."

        private fun normalizeForMatch(text: String): String =
            text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

        internal fun lineMatchesSentence(line: String, sentence: String): Boolean {
            val l = normalizeForMatch(line)
            val s = normalizeForMatch(sentence)
            if (l.isEmpty() || s.isEmpty()) return false
            if (l == s) return true
            val prefix = s.take(24)
            return prefix.length >= 8 && l.startsWith(prefix)
        }

        /** Returns the raw text of every complete {...} object inside the JSON array that follows [key]. */
        internal fun salvageJsonObjectsInArray(body: String, key: String): List<String> {
            val keyPos = body.indexOf(key)
            if (keyPos < 0) return emptyList()
            val arrStart = body.indexOf('[', keyPos)
            if (arrStart < 0) return emptyList()
            val out = mutableListOf<String>()
            var depth = 0
            var inStr = false
            var esc = false
            var objStart = -1
            for (i in arrStart + 1 until body.length) {
                val c = body[i]
                if (inStr) {
                    when {
                        esc -> esc = false
                        c == '\\' -> esc = true
                        c == '"' -> inStr = false
                    }
                    continue
                }
                when (c) {
                    '"' -> inStr = true
                    '{' -> { if (depth == 0) objStart = i; depth++ }
                    '}' -> {
                        depth--
                        if (depth == 0 && objStart >= 0) { out += body.substring(objStart, i + 1); objStart = -1 }
                    }
                    ']' -> if (depth == 0) return out
                }
            }
            return out
        }
    }
}
