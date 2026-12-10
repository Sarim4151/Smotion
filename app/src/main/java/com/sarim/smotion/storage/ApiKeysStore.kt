package com.sarim.smotion.storage

import android.content.Context

/**
 * v9.9 Permanent Central API Keys & Integrations Vault.
 * Persists all creator API keys permanently on-device via SharedPreferences
 * (auto-migrating any legacy keys from smotion_v6_prefs so nothing is ever lost).
 */
object ApiKeysStore {

    private const val VAULT_PREFS = "smotion_api_vault_v99"
    private const val LEGACY_PREFS = "smotion_v6_prefs"

    data class SavedApiKeys(
        val pexelsApiKey: String = "",
        val elevenLabsApiKey: String = "",
        val elevenLabsVoiceId: String = "pNInz6obpgDQGcFmaJgB",
        val pixabayApiKey: String = "",
        val unsplashApiKey: String = "",
        val freesoundApiKey: String = "",
        val nasaApiKey: String = "DEMO_KEY",
        val geminiApiKey: String = "",
        val openRouterApiKey: String = "",
        val openRouterModel: String = "google/gemini-2.0-flash-exp:free",
        val cloudflareAccountId: String = "",
        val cloudflareApiToken: String = ""
    ) {
        fun configuredCount(): Int {
            var count = 0
            if (pexelsApiKey.isNotBlank()) count++
            if (elevenLabsApiKey.isNotBlank()) count++
            if (pixabayApiKey.isNotBlank()) count++
            if (unsplashApiKey.isNotBlank()) count++
            if (freesoundApiKey.isNotBlank()) count++
            if (nasaApiKey.isNotBlank() && !nasaApiKey.equals("DEMO_KEY", ignoreCase = true)) count++
            if (geminiApiKey.isNotBlank()) count++
            if (openRouterApiKey.isNotBlank()) count++
            if (cloudflareAccountId.isNotBlank() && cloudflareApiToken.isNotBlank()) count++
            return count
        }
    }

    fun load(context: Context): SavedApiKeys {
        val sp = context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
        val legacy = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)

        val pexels = sp.getString("pexels_api_key", null)
            ?: legacy.getString("pexels_key", "") ?: ""
        val elevenKey = sp.getString("elevenlabs_api_key", null)
            ?: legacy.getString("elevenlabs_key", "") ?: ""
        val elevenVoice = sp.getString("elevenlabs_voice_id", null)
            ?: legacy.getString("elevenlabs_voice", "pNInz6obpgDQGcFmaJgB") ?: "pNInz6obpgDQGcFmaJgB"

        return SavedApiKeys(
            pexelsApiKey = pexels.trim(),
            elevenLabsApiKey = elevenKey.trim(),
            elevenLabsVoiceId = elevenVoice.trim().ifBlank { "pNInz6obpgDQGcFmaJgB" },
            pixabayApiKey = (sp.getString("pixabay_api_key", "") ?: "").trim(),
            unsplashApiKey = (sp.getString("unsplash_api_key", "") ?: "").trim(),
            freesoundApiKey = (sp.getString("freesound_api_key", "") ?: "").trim(),
            nasaApiKey = (sp.getString("nasa_api_key", "DEMO_KEY") ?: "DEMO_KEY").trim().ifBlank { "DEMO_KEY" },
            geminiApiKey = (sp.getString("gemini_api_key", "") ?: "").trim(),
            openRouterApiKey = (sp.getString("openrouter_api_key", "") ?: "").trim(),
            openRouterModel = (sp.getString("openrouter_model", "google/gemini-2.0-flash-exp:free") ?: "google/gemini-2.0-flash-exp:free").trim().ifBlank { "google/gemini-2.0-flash-exp:free" },
            cloudflareAccountId = (sp.getString("cloudflare_account_id", "") ?: "").trim(),
            cloudflareApiToken = (sp.getString("cloudflare_api_token", "") ?: "").trim()
        )
    }

    fun save(context: Context, keys: SavedApiKeys) {
        val cleanVoice = keys.elevenLabsVoiceId.trim().ifBlank { "pNInz6obpgDQGcFmaJgB" }
        val cleanNasa = keys.nasaApiKey.trim().ifBlank { "DEMO_KEY" }

        context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE).edit()
            .putString("pexels_api_key", keys.pexelsApiKey.trim())
            .putString("elevenlabs_api_key", keys.elevenLabsApiKey.trim())
            .putString("elevenlabs_voice_id", cleanVoice)
            .putString("pixabay_api_key", keys.pixabayApiKey.trim())
            .putString("unsplash_api_key", keys.unsplashApiKey.trim())
            .putString("freesound_api_key", keys.freesoundApiKey.trim())
            .putString("nasa_api_key", cleanNasa)
            .putString("gemini_api_key", keys.geminiApiKey.trim())
            .putString("openrouter_api_key", keys.openRouterApiKey.trim())
            .putString("openrouter_model", keys.openRouterModel.trim().ifBlank { "google/gemini-2.0-flash-exp:free" })
            .putString("cloudflare_account_id", keys.cloudflareAccountId.trim())
            .putString("cloudflare_api_token", keys.cloudflareApiToken.trim())
            .apply()

        // Keep legacy keys in sync for full backwards compatibility
        context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE).edit()
            .putString("pexels_key", keys.pexelsApiKey.trim())
            .putString("elevenlabs_key", keys.elevenLabsApiKey.trim())
            .putString("elevenlabs_voice", cleanVoice)
            .apply()
    }
}
