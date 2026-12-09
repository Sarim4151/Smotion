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
import java.io.File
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
        lessons: List<DirectorLesson>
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
        lessons: List<DirectorLesson>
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
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD HEADLINE","surroundings":"environment description","techniqueNote":"why you chose this motion + overlay","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight","graphicCalloutText":"short stat or callout","sourceCitation":"Source: NASA or empty","sfxCue":"paper_rip|camera_shutter|typewriter_ding|sci_fi_ping|chalk_scratch|dramatic_boom","assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}]}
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
            Return ONLY one JSON object:
            {"id":${scene.id},"line":"spoken line","headline":"2-4 WORD HEADLINE","surroundings":"updated environment","techniqueNote":"updated technique note","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","graphicOverlay":"none|stat_counter|bar_chart|highlight_circle|callout_arrow|newspaper_quote|world_map_route|timeline_eras|formula_blackboard|hypothesis_split|kinetic_highlight","graphicCalloutText":"short callout","sourceCitation":"Source: citation or empty","sfxCue":"paper_rip|camera_shutter|typewriter_ding|sci_fi_ping|chalk_scratch|dramatic_boom","assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"motion GIF or sticker"}]}
        """.trimIndent()

        val userPrompt = """
            Current Scene ${scene.id}:
            Line: "${scene.line}"
            Headline: "${scene.headline}"
            Surroundings: "${scene.surroundings}"
            Animation: "${scene.animation.key}"
            GraphicOverlay: "${scene.graphicOverlay.key}" ("${scene.graphicCalloutText}")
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
                sfxCue = VoxDirectorPlaybook.inferSfxCue(overlay, VoxDirectorPlaybook.pickBestAnimationForLine(sentence, idx), idx),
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
            lower.contains("chart") || lower.contains("graph") -> "bar_chart"
            lower.contains("counter") || lower.contains("number") || lower.contains("stat") -> "stat_counter"
            lower.contains("circle") || lower.contains("highlight") -> "highlight_circle"
            lower.contains("arrow") -> "callout_arrow"
            lower.contains("newspaper") || lower.contains("quote") -> "newspaper_quote"
            else -> scene.graphicOverlay.key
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
            techniqueNote = "Revised: $newAnim + $newOverlay",
            animation = newAnim,
            graphicOverlay = newOverlay,
            graphicCalloutText = scene.graphicCalloutText,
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

    companion object {
        private const val TAG = "LocalScriptBrain"
    }
}
