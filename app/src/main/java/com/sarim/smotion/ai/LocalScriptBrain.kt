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

/**
 * Surroundings-aware on-device LiteRT-LM director.
 * - Understands the setting, mood, background, main subject, and extra props/GIFs for each scene.
 * - Supports fixing ONE specific scene using user feedback without resetting the rest of the project.
 * - Injects learned DirectorMemory rules so it avoids repeating past mistakes.
 */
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
                    return@withContext PlanResult(
                        plan = llmPlan,
                        usedLocalLlm = true,
                        note = "Planned ${llmPlan.scenes.size} multi-layer scenes with local LiteRT-LM."
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "LiteRT-LM planning failed; using surroundings-aware offline fallback", t)
            }
        }

        val fallback = buildSurroundingsFallbackPlan(cleaned)
        PlanResult(
            plan = fallback,
            usedLocalLlm = false,
            note = "Planned ${fallback.scenes.size} multi-layer scenes with built-in offline director."
        )
    }

    /**
     * Fixes ONLY the target scene based on the user's feedback, without touching other scenes.
     */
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
                        note = "Updated Scene ${scene.id} with local AI & saved lesson."
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "LiteRT-LM single-scene fix failed; applying smart local patch", t)
            }
        }

        val patched = applyHeuristicSceneFix(scene, feedback)
        SceneFixResult(
            updatedScene = patched,
            usedLocalLlm = false,
            learnedRule = learnedRule,
            note = "Updated Scene ${scene.id} with offline director & saved lesson."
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
            You are a Vox paper-collage motion graphics director.
            Understand the full situation, surroundings, environment, and mood of every sentence — NOT just literal nouns in the script.
            For EVERY scene, list 2 to 3 concrete visual layers to ask the user to import:
            1) "background": the environment/surroundings photo, video clip, or texture (e.g. "Warm sunlit kitchen counter background photo or video clip")
            2) "main_subject": the primary foreground object/person cutout (e.g. "Steaming coffee cup cutout image")
            3) "prop_overlay": an extra contextual prop, sticker, or motion GIF that brings the situation to life (e.g. "Animated steam GIF or morning clock sticker")
            $lessonsBlock
            Return ONLY valid JSON:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD HEADLINE","surroundings":"brief environment description","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG cutout"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"sticker or motion GIF"}]}]}
        """.trimIndent()

        val raw = runPrompt(activeEngine, systemPrompt, "Script:\n$script\n\nReturn ONLY JSON:")
        val jsonText = extractJsonObject(raw) ?: return null
        val parsed = json.decodeFromString<LlmPlanPayload>(jsonText)
        val normalized = parsed.scenes.mapIndexed { idx, s ->
            normalizeScene(idx + 1, s)
        }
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
        val currentAssetsDesc = scene.assets.joinToString("; ") {
            "${it.role.key}: ${it.promptToUser}"
        }
        val systemPrompt = """
            You are revising ONLY ONE scene of a Vox paper-collage explainer based on user feedback.
            Apply the user's requested changes to surroundings, headline, animation, and requested assets (background, main_subject, prop_overlay).
            $lessonsBlock
            Return ONLY a single valid JSON object:
            {"id":${scene.id},"line":"spoken line","headline":"2-4 WORD HEADLINE","surroundings":"updated environment","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle|paper_wipe|collage_burst","assets":[{"role":"background","promptToUser":"...","mediaHint":"photo or video clip"},{"role":"main_subject","promptToUser":"...","mediaHint":"photo or PNG"},{"role":"prop_overlay","promptToUser":"...","mediaHint":"sticker or GIF"}]}
        """.trimIndent()

        val userPrompt = """
            Current Scene ${scene.id}:
            Line: "${scene.line}"
            Headline: "${scene.headline}"
            Surroundings: "${scene.surroundings}"
            Animation: "${scene.animation.key}"
            Current Assets: $currentAssetsDesc

            User Fix Request: "$feedback"

            Return ONLY the updated JSON object for Scene ${scene.id}:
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
        val assets = if (s.assets.isNotEmpty()) {
            s.assets.filter { it.promptToUser.isNotBlank() }
        } else {
            inferMultiLayerAssets(line)
        }
        return s.copy(
            id = id,
            line = line,
            headline = s.headline.trim().ifEmpty { extractHeadline(line) },
            surroundings = s.surroundings.trim().ifEmpty { inferSurroundings(line) },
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

    private fun buildSurroundingsFallbackPlan(script: String): LlmPlanPayload {
        val rawLines = script
            .replace("\r\n", "\n")
            .split(Regex("(?<=[.!?])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val presets = listOf("pop_in", "slide_tape", "ken_burns", "collage_burst", "paper_wipe", "tilt_wiggle")
        val scenes = rawLines.mapIndexed { idx, sentence ->
            LlmScenePayload(
                id = idx + 1,
                line = sentence,
                headline = extractHeadline(sentence),
                surroundings = inferSurroundings(sentence),
                animation = presets[idx % presets.size],
                assets = inferMultiLayerAssets(sentence)
            )
        }
        return LlmPlanPayload(
            title = scenes.firstOrNull()?.headline ?: "Smotion Video",
            scenes = scenes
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
        val updatedAssets = scene.assets.map { req ->
            when {
                req.role.key == "background" && (lower.contains("background") || lower.contains("bg") || lower.contains("night") || lower.contains("dark") || lower.contains("desk") || lower.contains("room")) ->
                    LlmAssetPayload("background", "Updated background: $feedback", "photo or video clip")
                req.role.key == "prop_overlay" && (lower.contains("prop") || lower.contains("gif") || lower.contains("instead") || lower.contains("replace")) ->
                    LlmAssetPayload("prop_overlay", "Updated prop/overlay: $feedback", "sticker or motion GIF")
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
            animation = newAnim,
            assets = updatedAssets
        )
    }

    private fun inferSurroundings(sentence: String): String {
        val l = sentence.lowercase()
        return when {
            l.contains("coffee") || l.contains("cup") || l.contains("morning") ->
                "Warm sunlit kitchen counter or cozy morning café atmosphere"
            l.contains("brain") || l.contains("sleep") || l.contains("tired") || l.contains("signal") ->
                "Scientific blueprint backdrop with neural grid and editorial contrast"
            l.contains("world") || l.contains("earth") || l.contains("billion") || l.contains("global") ->
                "Vintage newspaper world map collage with bold data callouts"
            l.contains("phone") || l.contains("app") || l.contains("internet") ->
                "Modern dark desk workspace with glowing tech paper textures"
            l.contains("city") || l.contains("street") || l.contains("traffic") ->
                "Bustling urban skyline with halftone newsprint grain"
            l.contains("money") || l.contains("economy") || l.contains("market") ->
                "Financial newspaper clippings and graph-paper ledger backdrop"
            else ->
                "Editorial Vox paper-collage backdrop matching the mood of the line"
        }
    }

    private fun inferMultiLayerAssets(sentence: String): List<LlmAssetPayload> {
        val l = sentence.lowercase()
        return when {
            l.contains("coffee") || l.contains("cup") -> listOf(
                LlmAssetPayload("background", "Warm sunlit kitchen counter or café table background", "photo or video clip"),
                LlmAssetPayload("main_subject", "Hot steaming coffee cup", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Rising steam motion GIF or roasted coffee beans sticker", "motion GIF or sticker")
            )
            l.contains("brain") || l.contains("caffeine") -> listOf(
                LlmAssetPayload("background", "Dark blueprint or glowing neuron network background", "photo or video clip"),
                LlmAssetPayload("main_subject", "Human brain diagram or cutout", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Lightning bolt or molecule icon / pulsing GIF", "motion GIF or sticker")
            )
            l.contains("clock") || l.contains("time") || l.contains("awake") -> listOf(
                LlmAssetPayload("background", "Sunrise window or bedroom morning background", "photo or video clip"),
                LlmAssetPayload("main_subject", "Alarm clock or pocket watch", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Ticking clock hand GIF or sleepy/awake eye sticker", "motion GIF or sticker")
            )
            l.contains("world") || l.contains("earth") || l.contains("billion") -> listOf(
                LlmAssetPayload("background", "Vintage paper world map or city crowd timelapse clip", "photo or video clip"),
                LlmAssetPayload("main_subject", "Globe / planet Earth cutout", "photo or PNG cutout"),
                LlmAssetPayload("prop_overlay", "Upward arrow or spinning counter GIF", "motion GIF or sticker")
            )
            else -> {
                val kw = extractHeadline(sentence).lowercase().ifBlank { "this topic" }
                listOf(
                    LlmAssetPayload("background", "Environment / surroundings backdrop for \"$kw\"", "photo or video clip"),
                    LlmAssetPayload("main_subject", "Main object or person cutout for \"$kw\"", "photo or PNG cutout"),
                    LlmAssetPayload("prop_overlay", "Supporting prop, icon, or motion GIF for \"$kw\"", "motion GIF or sticker")
                )
            }
        }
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
