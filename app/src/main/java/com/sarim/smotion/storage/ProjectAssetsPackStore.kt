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
import java.util.zip.ZipInputStream

/**
 * v10.47 Per-Project assets.zip Pack Manager & Smart Filename Auto-Matcher:
 * - Each project has its own isolated media pack folder (filesDir/project_packs/<projectId>/).
 * - Imports any assets.zip (images, PNGs, JPGs, WebPs, GIFs, MP4s + optional script.txt / title.txt).
 * - Parses filenames (e.g. "01_db_cooper_sketch.png", "bg_pacific_forest.jpg", "prop_ransom_cash.png")
 *   into clean labels, AssetRole, optional scene number, and keyword tags so Local AI and Smotion's
 *   auto-matcher bind every asset to the exact right scene automatically.
 */
object ProjectAssetsPackStore {

    private const val PACKS_ROOT = "project_packs"
    private const val INDEX_FILE = "pack_index.json"

    private val imageExts = setOf("png", "jpg", "jpeg", "webp")
    private val videoExts = setOf("mp4", "mov", "webm", "m4v")
    private val audioExts = setOf("mp3", "wav", "m4a", "aac", "ogg")

    enum class BundledAudioRole { VOICEOVER, BGM }

    fun classifyBundledAudio(entryName: String): BundledAudioRole? {
        val base = entryName.substringAfterLast('/').substringAfterLast('\\').trim().lowercase()
        if (base.isBlank() || base.startsWith(".") || entryName.contains("__MACOSX")) return null
        val dot = base.lastIndexOf('.')
        if (dot <= 0 || dot >= base.lastIndex) return null
        val ext = base.substring(dot + 1)
        if (ext !in audioExts) return null
        val stem = base.substring(0, dot)
        return if (
            stem.contains("bgm") || stem.contains("music") || stem.contains("score") ||
            stem.contains("ambient") || stem.contains("bed") || stem.contains("soundtrack")
        ) BundledAudioRole.BGM else BundledAudioRole.VOICEOVER
    }
    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "over", "under",
        "img", "image", "photo", "pic", "picture", "asset", "file", "final", "v1", "v2",
        "bg", "hero", "subject", "prop", "overlay", "scene", "clip", "video"
    )

    private val backgroundHints = setOf(
        "background", "backdrop", "forest", "woods", "sky", "clouds", "city", "cityscape",
        "room", "interior", "exterior", "map", "landscape", "cockpit", "cabin", "office",
        "street", "night", "rain", "storm", "mountain", "ocean", "space", "desert", "lab",
        "library", "airport", "runway", "hallway", "courtroom", "blueprint", "chalkboard"
    )

    private val propHints = setOf(
        "prop", "icon", "badge", "stamp", "ticket", "note", "letter", "arrow", "tie",
        "cash", "money", "dollar", "briefcase", "bomb", "newspaper", "headline", "document",
        "file", "dossier", "evidence", "fingerprint", "magnifying", "compass", "clock", "watch"
    )

    data class ParsedAssetMeta(
        val label: String,
        val role: AssetRole,
        val mediaKind: MediaKind,
        val sceneNumber: Int?,
        val tags: List<String>
    )

    data class ZipImportResult(
        val assets: List<VaultAsset>,
        val importedCount: Int,
        val bundledScript: String? = null,
        val bundledTitle: String? = null,
        val bundledVoiceoverUri: Uri? = null,
        val bundledVoiceoverName: String? = null,
        val bundledBgmUri: Uri? = null,
        val bundledBgmName: String? = null
    )

    /**
     * Pure-Kotlin filename parser (100% JVM unit-testable).
     * Examples:
     *  - "01_db_cooper_sketch.png"       -> sceneNumber=1, role=MAIN_SUBJECT, label="Db Cooper Sketch"
     *  - "s03_bg_pacific_forest.jpg"     -> sceneNumber=3, role=BACKGROUND,   label="Pacific Forest"
     *  - "prop_ransom_cash_bundle.png"   -> sceneNumber=null, role=PROP_OVERLAY, label="Ransom Cash Bundle"
     */
    fun parseAssetFileMeta(entryName: String): ParsedAssetMeta? {
        val base = entryName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (base.isBlank() || base.startsWith(".") || entryName.contains("__MACOSX")) return null
        val dot = base.lastIndexOf('.')
        if (dot <= 0 || dot >= base.lastIndex) return null
        val ext = base.substring(dot + 1).lowercase()
        val mediaKind = when {
            ext == "gif" -> MediaKind.GIF
            ext in imageExts -> MediaKind.IMAGE
            ext in videoExts -> MediaKind.VIDEO_CLIP
            else -> return null
        }

        var stem = base.substring(0, dot).trim()
        var sceneNum: Int? = null
        val scenePrefixRegex = Regex("^(?:scene[_\\-\\s]?|s)?0*(\\d{1,3})[_\\-\\s]+(.+)$", RegexOption.IGNORE_CASE)
        scenePrefixRegex.matchEntire(stem)?.let { m ->
            sceneNum = m.groupValues[1].toIntOrNull()
            stem = m.groupValues[2].trim()
        }

        val rawTokens = stem.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        if (rawTokens.isEmpty()) return null

        val firstTok = rawTokens.first()
        val explicitRole = when (firstTok) {
            "bg", "background", "backdrop" -> AssetRole.BACKGROUND
            "prop", "overlay", "icon", "badge" -> AssetRole.PROP_OVERLAY
            "hero", "subject", "main", "char", "character" -> AssetRole.MAIN_SUBJECT
            else -> null
        }

        val cleanTokens = if (explicitRole != null && rawTokens.size > 1) rawTokens.drop(1) else rawTokens

        val inferredRole = explicitRole ?: when {
            cleanTokens.any { it in backgroundHints } -> AssetRole.BACKGROUND
            cleanTokens.any { it in propHints } -> AssetRole.PROP_OVERLAY
            else -> AssetRole.MAIN_SUBJECT
        }

        val label = cleanTokens.joinToString(" ") { tok ->
            tok.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }.take(60).ifBlank { "Project Asset" }

        val tags = buildList {
            if (sceneNum != null) {
                add("s$sceneNum")
                add("scene_$sceneNum")
            }
            cleanTokens.filter { it.length >= 2 && it !in stopWords }.forEach { add(it) }
        }.distinct().take(16)

        return ParsedAssetMeta(
            label = label,
            role = inferredRole,
            mediaKind = mediaKind,
            sceneNumber = sceneNum,
            tags = tags
        )
    }

    /**
     * Pure-Kotlin project-priority asset matcher (100% JVM unit-testable).
     * 1) Checks exact scene number tag ("s$sceneId") matching role first.
     * 2) Scores exact label substring + keyword overlap against scene line + AI prompt.
     */
    fun matchProjectAssetForScene(
        projectAssets: List<VaultAsset>,
        sceneId: Int,
        role: AssetRole,
        sceneLine: String,
        promptHint: String
    ): VaultAsset? {
        if (projectAssets.isEmpty()) return null

        val sceneTag = "s$sceneId"
        val roleMatches = projectAssets.filter { it.role == role }
        val pool = roleMatches.ifEmpty {
            if (role == AssetRole.MAIN_SUBJECT) projectAssets.filter { it.role != AssetRole.BACKGROUND }
            else emptyList()
        }
        if (pool.isEmpty()) return null

        // Priority 1: Explicit scene number match (e.g. 01_..., s01_..., scene_01_...)
        pool.firstOrNull { sceneTag in it.tags }?.let { return it }

        // Priority 2: Exact label or keyword overlap against script line & AI prompt
        val haystack = "$sceneLine $promptHint".lowercase()
        val queryWords = haystack
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()

        var best: VaultAsset? = null
        var bestScore = 0
        for (asset in pool) {
            val labelNorm = asset.label.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").trim()
            val labelWords = labelNorm.split(Regex("\\s+")).filter { it.length >= 2 && it !in stopWords }
            var score = 0
            if (labelNorm.length >= 3 && haystack.contains(labelNorm)) {
                score += 8
            }
            val overlap = asset.tags.count { it in queryWords } + labelWords.count { it in queryWords }
            score += overlap * 3
            if (score > bestScore) {
                bestScore = score
                best = asset
            }
        }
        return if (bestScore >= 3) best else null
    }

    fun buildAssetCatalogPromptHint(projectAssets: List<VaultAsset>): String {
        if (projectAssets.isEmpty()) return ""
        val names = projectAssets.take(40).joinToString(", ") { it.label }
        return "Available project assets.zip media (use these exact subject names when writing visual prompts): $names"
    }

    private fun projectDir(context: Context, projectId: String): File {
        val safeId = projectId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "proj_default" }
        return File(File(context.filesDir, PACKS_ROOT), safeId).apply { mkdirs() }
    }

    fun loadProjectAssets(context: Context, projectId: String): List<VaultAsset> {
        val idxFile = File(projectDir(context, projectId), INDEX_FILE)
        if (!idxFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(idxFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tagsArr = o.optJSONArray("tags") ?: JSONArray()
                    val tags = buildList {
                        for (t in 0 until tagsArr.length()) add(tagsArr.getString(t))
                    }
                    val uriStr = o.optString("uri", "")
                    if (uriStr.isNotBlank()) {
                        add(
                            VaultAsset(
                                id = o.optString("id", "pa_$i"),
                                label = o.optString("label", "Project Asset"),
                                role = runCatching { AssetRole.valueOf(o.optString("role", "MAIN_SUBJECT")) }
                                    .getOrDefault(AssetRole.MAIN_SUBJECT),
                                uriString = uriStr,
                                mediaKind = runCatching { MediaKind.valueOf(o.optString("mediaKind", "IMAGE")) }
                                    .getOrDefault(MediaKind.IMAGE),
                                tags = tags,
                                addedAtMs = o.optLong("addedAtMs", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun countProjectAssets(context: Context, projectId: String): Int = loadProjectAssets(context, projectId).size

    fun importAssetsZipForProject(
        context: Context,
        projectId: String,
        zipUri: Uri
    ): ZipImportResult {
        val dir = projectDir(context, projectId)
        val existing = loadProjectAssets(context, projectId).toMutableList()
        var importedCount = 0
        var bundledScript: String? = null
        var bundledTitle: String? = null
        var bundledVoiceoverUri: Uri? = null
        var bundledVoiceoverName: String? = null
        var bundledBgmUri: Uri? = null
        var bundledBgmName: String? = null

        context.contentResolver.openInputStream(zipUri)?.use { rawIn ->
            ZipInputStream(rawIn.buffered()).use { zis ->
                var entry = zis.nextEntry
                val usedFileNames = mutableSetOf<String>()
                while (entry != null) {
                    val name = entry.name
                    val baseName = name.substringAfterLast('/').substringAfterLast('\\').trim()
                    if (!entry.isDirectory && !name.contains("__MACOSX") && baseName.isNotBlank() && !baseName.startsWith(".")) {
                        val baseLower = baseName.lowercase()
                        when {
                            baseLower == "script.txt" || baseLower == "narration.txt" -> {
                                val text = zis.readBytes().toString(Charsets.UTF_8).trim()
                                if (text.isNotBlank()) bundledScript = text
                            }
                            baseLower == "title.txt" -> {
                                val text = zis.readBytes().toString(Charsets.UTF_8).trim()
                                if (text.isNotBlank()) bundledTitle = text.take(80)
                            }
                            classifyBundledAudio(name) != null -> {
                                val audioRole = classifyBundledAudio(name)
                                val safeFileName = buildUniqueSafeFileName(name, usedFileNames)
                                val outFile = File(dir, safeFileName)
                                FileOutputStream(outFile).use { fos ->
                                    zis.copyTo(fos, bufferSize = 32 * 1024)
                                }
                                val fileUri = Uri.fromFile(outFile)
                                if (audioRole == BundledAudioRole.BGM && bundledBgmUri == null) {
                                    bundledBgmUri = fileUri
                                    bundledBgmName = baseName
                                } else if (audioRole == BundledAudioRole.VOICEOVER && bundledVoiceoverUri == null) {
                                    bundledVoiceoverUri = fileUri
                                    bundledVoiceoverName = baseName
                                }
                            }
                            else -> {
                                val meta = parseAssetFileMeta(name)
                                if (meta != null) {
                                    val safeFileName = buildUniqueSafeFileName(name, usedFileNames)
                                    val outFile = File(dir, safeFileName)
                                    FileOutputStream(outFile).use { fos ->
                                        zis.copyTo(fos, bufferSize = 32 * 1024)
                                    }
                                    val fileUri = Uri.fromFile(outFile).toString()
                                    val asset = VaultAsset(
                                        id = "pa_${projectId}_${safeFileName.hashCode()}",
                                        label = meta.label,
                                        role = meta.role,
                                        uriString = fileUri,
                                        mediaKind = meta.mediaKind,
                                        tags = meta.tags,
                                        addedAtMs = System.currentTimeMillis()
                                    )
                                    val dupIdx = existing.indexOfFirst { it.uriString == fileUri }
                                    if (dupIdx >= 0) existing[dupIdx] = asset else existing.add(asset)
                                    importedCount++
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        persist(dir, existing)
        return ZipImportResult(
            assets = existing,
            importedCount = importedCount,
            bundledScript = bundledScript,
            bundledTitle = bundledTitle,
            bundledVoiceoverUri = bundledVoiceoverUri,
            bundledVoiceoverName = bundledVoiceoverName,
            bundledBgmUri = bundledBgmUri,
            bundledBgmName = bundledBgmName
        )
    }

    fun renameProjectAsset(
        context: Context,
        projectId: String,
        assetId: String,
        newLabel: String,
        newRole: AssetRole? = null
    ): List<VaultAsset> {
        val clean = newLabel.trim().take(60)
        if (clean.isBlank()) return loadProjectAssets(context, projectId)
        val dir = projectDir(context, projectId)
        val newTags = clean.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
            .distinct()
        val updated = loadProjectAssets(context, projectId).map { a ->
            if (a.id == assetId) {
                val keepSceneTags = a.tags.filter { (it.length >= 2 && it.startsWith("s") && it.drop(1).all(Char::isDigit)) || it.startsWith("scene_") }
                a.copy(
                    label = clean,
                    role = newRole ?: a.role,
                    tags = (keepSceneTags + newTags).distinct().take(16)
                )
            } else a
        }
        persist(dir, updated)
        return updated
    }

    internal fun buildUniqueSafeFileName(entryName: String, usedNames: MutableSet<String>): String {
        val normalized = entryName.replace('\\', '/').trim('/')
        val base = normalized.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "asset.bin" }
        if (usedNames.add(base.lowercase())) return base
        val parentPrefix = normalized.substringBeforeLast('/', "")
            .substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(24)
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0) base.substring(0, dot) else base
        val ext = if (dot > 0) base.substring(dot) else ""
        val prefixed = if (parentPrefix.isNotBlank()) "${parentPrefix}_${stem}${ext}" else "${stem}_${usedNames.size + 1}${ext}"
        if (usedNames.add(prefixed.lowercase())) return prefixed
        var idx = 2
        while (true) {
            val candidate = "${stem}_${idx}${ext}"
            if (usedNames.add(candidate.lowercase())) return candidate
            idx++
        }
    }

    fun copyProjectAssets(context: Context, fromProjectId: String, toProjectId: String): Int {
        val srcDir = projectDir(context, fromProjectId)
        val srcAssets = loadProjectAssets(context, fromProjectId)
        if (srcAssets.isEmpty() && (srcDir.listFiles()?.isEmpty() != false)) return 0
        val dstDir = projectDir(context, toProjectId)
        srcDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name != INDEX_FILE) {
                runCatching { f.copyTo(File(dstDir, f.name), overwrite = true) }
            }
        }
        val copiedAssets = srcAssets.map { a ->
            val fileName = a.uriString.substringAfterLast('/')
            val dstFile = File(dstDir, fileName)
            a.copy(
                id = "pa_${toProjectId}_${fileName.hashCode()}",
                uriString = Uri.fromFile(dstFile).toString()
            )
        }
        persist(dstDir, copiedAssets)
        return copiedAssets.size
    }

    fun clearProjectAssets(context: Context, projectId: String): List<VaultAsset> {
        val dir = projectDir(context, projectId)
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        return emptyList()
    }

    private fun persist(dir: File, assets: List<VaultAsset>) {
        val arr = JSONArray()
        assets.forEach { a ->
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
        File(dir, INDEX_FILE).writeText(arr.toString(), Charsets.UTF_8)
    }
}
