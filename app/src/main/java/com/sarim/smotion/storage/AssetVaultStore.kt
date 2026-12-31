package com.sarim.smotion.storage

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.VaultAsset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Reusable Smart Asset Vault (v7.6):
 * - Permanently copies imported content:// photos/GIFs/clips into private app storage so
 *   Android URI permissions NEVER expire and assets can be reused across any future episode.
 * - Supports deleting any individual asset (removing both metadata and the stored file to free space)
 *   as well as clearing the entire vault cleanly.
 */
object AssetVaultStore {

    private const val FILE_NAME = "asset_vault_v4.json"
    private const val VAULT_MEDIA_DIR = "vault_media"
    private const val MAX_ITEMS = 160

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "over", "under",
        "photo", "image", "picture", "clip", "video", "gif", "background", "scene",
        "showing", "style", "editorial", "close", "wide", "shot", "clean"
    )

    private fun isLegacyStarterAsset(label: String): Boolean {
        val l = label.trim()
        return l.startsWith("Starter •", ignoreCase = true) || l.startsWith("Starter:", ignoreCase = true)
    }

    fun loadVault(context: Context): List<VaultAsset> {
        // v16.4.0: Permanently clear any legacy 70-asset Starter Pack prefs & cached cutouts
        runCatching {
            context.getSharedPreferences("smotion_starter_pack_v105", Context.MODE_PRIVATE).edit().clear().apply()
        }
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val raw = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tagsArr = o.optJSONArray("tags") ?: JSONArray()
                    val tags = buildList {
                        for (t in 0 until tagsArr.length()) add(tagsArr.getString(t))
                    }
                    add(
                        VaultAsset(
                            id = o.optString("id", "v_$i"),
                            label = o.optString("label", "Asset"),
                            role = runCatching { AssetRole.valueOf(o.optString("role", "MAIN_SUBJECT")) }
                                .getOrDefault(AssetRole.MAIN_SUBJECT),
                            uriString = o.optString("uri", ""),
                            mediaKind = runCatching { MediaKind.valueOf(o.optString("mediaKind", "IMAGE")) }
                                .getOrDefault(MediaKind.IMAGE),
                            tags = tags,
                            addedAtMs = o.optLong("addedAtMs", 0L)
                        )
                    )
                }
            }.filter { it.uriString.isNotBlank() }
            val legacyStarter = raw.filter { isLegacyStarterAsset(it.label) }
            if (legacyStarter.isNotEmpty()) {
                legacyStarter.forEach { deleteLocalFileIfOwned(context, it.uriString) }
                val cleaned = raw.filterNot { isLegacyStarterAsset(it.label) }
                persist(context, cleaned)
                cleaned
            } else raw
        }.getOrDefault(emptyList())
    }

    fun saveAssetToVault(
        context: Context,
        label: String,
        role: AssetRole,
        uriString: String,
        mediaKind: MediaKind,
        promptHint: String
    ): List<VaultAsset> {
        val stableUri = persistLocalCopyIfNeeded(context, uriString, mediaKind)
        val current = loadVault(context).toMutableList()
        val tags = extractTags("$label $promptHint")
        val existingIdx = current.indexOfFirst { it.uriString == stableUri }
        val item = VaultAsset(
            id = if (existingIdx >= 0) current[existingIdx].id else "vault_${System.currentTimeMillis()}_${current.size}",
            label = label.ifBlank { "Saved Asset" },
            role = role,
            uriString = stableUri,
            mediaKind = mediaKind,
            tags = if (existingIdx >= 0) (current[existingIdx].tags + tags).distinct().take(16) else tags,
            addedAtMs = System.currentTimeMillis()
        )
        if (existingIdx >= 0) {
            current[existingIdx] = item
        } else {
            current.add(0, item)
        }
        val trimmed = current.take(MAX_ITEMS)
        persist(context, trimmed)
        return trimmed
    }

    fun renameAsset(
        context: Context,
        id: String,
        newLabel: String,
        newRole: AssetRole? = null
    ): List<VaultAsset> {
        val cleanLabel = newLabel.trim().take(60)
        if (cleanLabel.isBlank()) return loadVault(context)
        val current = loadVault(context)
        val newTags = extractTags(cleanLabel)
        val updated = current.map { asset ->
            if (asset.id == id) {
                asset.copy(
                    label = cleanLabel,
                    role = newRole ?: asset.role,
                    tags = newTags
                )
            } else asset
        }
        persist(context, updated)
        return updated
    }

    fun removeAsset(context: Context, id: String): List<VaultAsset> {
        val current = loadVault(context)
        val victim = current.firstOrNull { it.id == id }
        if (victim != null) {
            deleteLocalFileIfOwned(context, victim.uriString)
        }
        val updated = current.filterNot { it.id == id }
        persist(context, updated)
        return updated
    }

    fun clearAllAssets(context: Context): List<VaultAsset> {
        val current = loadVault(context)
        current.forEach { deleteLocalFileIfOwned(context, it.uriString) }
        persist(context, emptyList())
        return emptyList()
    }

    fun computeVaultStorageMb(context: Context): Float {
        val dir = File(context.filesDir, VAULT_MEDIA_DIR)
        if (!dir.exists()) return 0f
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return bytes / (1024f * 1024f)
    }

    private fun persistLocalCopyIfNeeded(context: Context, rawUri: String, kind: MediaKind): String {
        if (!rawUri.startsWith("content://")) return rawUri
        return runCatching {
            val uri = Uri.parse(rawUri)
            val dir = File(context.filesDir, VAULT_MEDIA_DIR).apply { mkdirs() }
            val ext = when (kind) {
                MediaKind.GIF -> "gif"
                MediaKind.VIDEO_CLIP -> "mp4"
                MediaKind.IMAGE -> "png"
            }
            val target = File(dir, "asset_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(target).use { out -> inp.copyTo(out) }
            }
            if (target.exists() && target.length() > 512L) Uri.fromFile(target).toString() else rawUri
        }.getOrDefault(rawUri)
    }

    private fun deleteLocalFileIfOwned(context: Context, uriString: String) {
        if (!uriString.startsWith("file://")) return
        runCatching {
            val path = Uri.parse(uriString).path ?: return
            val f = File(path)
            val appRoot = context.filesDir.canonicalPath
            if (f.exists() && f.canonicalPath.startsWith(appRoot)) {
                f.delete()
            }
        }
    }

    fun findBestMatch(
        vault: List<VaultAsset>,
        role: AssetRole,
        prompt: String,
        excludeUris: Set<String> = emptySet()
    ): VaultAsset? {
        if (vault.isEmpty() || prompt.isBlank()) return null
        val promptLower = prompt.lowercase()
        val queryTags = extractTags(prompt).toSet()

        var best: VaultAsset? = null
        var bestScore = 0
        for (asset in vault) {
            if (asset.uriString in excludeUris) continue
            if (asset.role != role) continue
            var score = 0
            val cleanLabel = asset.label.trim().lowercase()
                .replace(Regex("^0*\\d{1,2}\\s+"), "")
                .trim()
            if (cleanLabel.length >= 2 && Regex("\\b" + Regex.escape(cleanLabel) + "\\b").containsMatchIn(promptLower)) {
                score += 10
            } else if (cleanLabel.length >= 4 && promptLower.contains(cleanLabel)) {
                score += 6
            }
            val assetTags = (asset.tags + extractTags(cleanLabel)).distinct()
            for (tag in assetTags) {
                if (tag in queryTags) {
                    score += 4
                } else if (tag.length >= 4 && queryTags.any { it.startsWith(tag) || tag.startsWith(it) }) {
                    score += 2
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = asset
            }
        }
        return if (bestScore >= 4) best else null
    }

    private fun extractTags(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 && it !in stopWords }
            .distinct()
            .take(16)
    }

    private fun persist(context: Context, list: List<VaultAsset>) {
        val arr = JSONArray()
        for (a in list) {
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("label", a.label)
                put("role", a.role.name)
                put("uri", a.uriString)
                put("mediaKind", a.mediaKind.name)
                put("tags", JSONArray(a.tags))
                put("addedAtMs", a.addedAtMs)
            })
        }
        File(context.filesDir, FILE_NAME).writeText(arr.toString(), Charsets.UTF_8)
    }
}
