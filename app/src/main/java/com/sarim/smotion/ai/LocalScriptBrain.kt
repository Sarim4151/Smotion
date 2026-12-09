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
import com.sarim.smotion.model.LlmPlanPayload
import com.sarim.smotion.model.LlmScenePayload
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

/**
 * Runs an on-device .litertlm model (CPU backend) to convert a raw script into
 * Vox-style scenes and exact image requests ("Image of a coffee cup", etc.).
 * Automatically falls back to a deterministic offline NLP planner if no model
 * file is selected or if the model outputs malformed JSON.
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

    suspend fun planScript(scriptText: String, modelFilePath: String?): PlanResult =
        withContext(aiDispatcher) {
            val cleaned = scriptText.trim()
            if (cleaned.isEmpty()) {
                return@withContext PlanResult(
                    plan = LlmPlanPayload(),
                    usedLocalLlm = false,
                    note = "Script was empty."
                )
            }

            if (!modelFilePath.isNullOrBlank() && File(modelFilePath).exists()) {
                try {
                    val llmPlan = runLiteRtLm(cleaned, modelFilePath)
                    if (llmPlan != null && llmPlan.scenes.isNotEmpty()) {
                        return@withContext PlanResult(
                            plan = llmPlan,
                            usedLocalLlm = true,
                            note = "Planned ${llmPlan.scenes.size} scenes with local LiteRT-LM model."
                        )
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "LiteRT-LM planning failed; falling back to offline heuristic", t)
                }
            }

            val fallback = buildHeuristicPlan(cleaned)
            PlanResult(
                plan = fallback,
                usedLocalLlm = false,
                note = "Planned ${fallback.scenes.size} scenes using built-in offline script analyzer."
            )
        }

    private suspend fun runLiteRtLm(script: String, modelPath: String): LlmPlanPayload? {
        val activeEngine = ensureEngine(modelPath) ?: return null
        val systemPrompt = """
            You are a Vox-style motion graphics director.
            Split the user's script into sequential scenes (one sentence or beat per scene).
            For each scene, return ONLY valid JSON matching this schema:
            {"title":"Short Title","scenes":[{"id":1,"line":"exact spoken line","headline":"2-4 WORD BOLD HEADLINE","animation":"pop_in|ken_burns|slide_tape|tilt_wiggle","assetPrompt":"Specific concrete image to import, e.g. Image of a steaming coffee cup"}]}
            Never add markdown or commentary outside the JSON object.
        """.trimIndent()

        val userPrompt = "Script:
$script

Return ONLY the JSON object:"

        val rawOutput = StringBuilder()
        activeEngine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(systemPrompt),
                samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.25)
            )
        ).use { conversation ->
            conversation.sendMessageAsync(userPrompt).collect { chunk ->
                rawOutput.append(chunk.toString())
            }
        }

        val jsonText = extractJsonObject(rawOutput.toString()) ?: return null
        val parsed = json.decodeFromString<LlmPlanPayload>(jsonText)
        val normalizedScenes = parsed.scenes.mapIndexed { idx, s ->
            s.copy(
                id = idx + 1,
                line = s.line.trim().ifEmpty { "Scene ${idx + 1}" },
                headline = s.headline.trim().ifEmpty { extractHeadline(s.line) },
                assetPrompt = s.assetPrompt.trim().ifEmpty { inferAssetPrompt(s.line) }
            )
        }
        return parsed.copy(scenes = normalizedScenes)
    }

    private fun ensureEngine(modelPath: String): Engine? {
        if (engine != null && loadedModelPath == modelPath) {
            return engine
        }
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
        val withoutThink = raw.replace(Regex("<think>[\s\S]*?</think>"), "")
        val start = withoutThink.indexOf('{')
        val end = withoutThink.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return withoutThink.substring(start, end + 1)
    }

    /**
     * Works 100% offline even before a .litertlm model is imported.
     */
    private fun buildHeuristicPlan(script: String): LlmPlanPayload {
        val rawLines = script
            .replace("
", "
")
            .split(Regex("(?<=[.!?])\s+|\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val presets = listOf("pop_in", "slide_tape", "ken_burns", "tilt_wiggle")
        val scenes = rawLines.mapIndexed { idx, sentence ->
            LlmScenePayload(
                id = idx + 1,
                line = sentence,
                headline = extractHeadline(sentence),
                animation = presets[idx % presets.size],
                assetPrompt = inferAssetPrompt(sentence)
            )
        }
        val title = scenes.firstOrNull()?.headline ?: "Smotion Video"
        return LlmPlanPayload(title = title, scenes = scenes)
    }

    private fun extractHeadline(sentence: String): String {
        val stopWords = setOf(
            "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "of",
            "with", "by", "from", "is", "are", "was", "were", "be", "this", "that",
            "it", "every", "your", "our", "their", "you", "we", "they", "into", "about"
        )
        val words = sentence
            .replace(Regex("[^A-Za-z0-9\s]"), "")
            .split(Regex("\s+"))
            .filter { it.length > 2 && it.lowercase() !in stopWords }
        val picked = if (words.size >= 2) words.take(3) else sentence.split(Regex("\s+")).take(3)
        return picked.joinToString(" ").uppercase().take(28)
    }

    private fun inferAssetPrompt(sentence: String): String {
        val lower = sentence.lowercase()
        val concreteKeywords = listOf(
            "cup" to "Photo or cutout of a coffee cup",
            "coffee" to "Photo or cutout of a coffee cup",
            "phone" to "Photo of a smartphone",
            "brain" to "Illustration or photo of a human brain",
            "earth" to "Photo of planet Earth / globe",
            "world" to "World map or globe image",
            "money" to "Photo of cash or coins",
            "clock" to "Photo of a clock or timer",
            "time" to "Photo of a clock or hourglass",
            "city" to "Photo of a city skyline",
            "car" to "Photo of a car",
            "rocket" to "Photo of a rocket launch",
            "book" to "Photo of a book or notebook",
            "chart" to "Chart or graph image",
            "graph" to "Chart or graph image",
            "sun" to "Photo of the sun",
            "water" to "Photo of water or a glass of water",
            "food" to "Photo of food or a plate",
            "music" to "Photo of headphones or vinyl record",
            "camera" to "Photo of a camera"
        )
        for ((keyword, prompt) in concreteKeywords) {
            if (lower.contains(keyword)) return prompt
        }
        val keyNoun = extractHeadline(sentence).lowercase()
        return if (keyNoun.isNotBlank()) {
            "Image representing "$keyNoun""
        } else {
            "Visual image or cutout for this scene"
        }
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
