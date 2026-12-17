package com.sarim.smotion.storage

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.SceneBeat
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
        val parentDirLower = entryName.replace('\\', '/').substringBeforeLast('/', "").lowercase()
        val folderRole = when {
            parentDirLower.contains("prop") || parentDirLower.contains("gif") || parentDirLower.contains("overlay") || parentDirLower.contains("sticker") -> AssetRole.PROP_OVERLAY
            parentDirLower.contains("background") || parentDirLower.contains("backdrop") || parentDirLower.contains("01_bg") -> AssetRole.BACKGROUND
            parentDirLower.contains("main_subject") || parentDirLower.contains("hero") || parentDirLower.contains("02_main") -> AssetRole.MAIN_SUBJECT
            else -> null
        }

        val explicitRole = when (firstTok) {
            "bg", "background", "backdrop" -> AssetRole.BACKGROUND
            "prop", "overlay", "icon", "badge", "gif", "fx", "vfx" -> AssetRole.PROP_OVERLAY
            "hero", "subject", "main", "char", "character" -> AssetRole.MAIN_SUBJECT
            else -> null
        }

        val cleanTokens = if (explicitRole != null && rawTokens.size > 1) rawTokens.drop(1) else rawTokens

        val inferredRole = explicitRole ?: folderRole ?: when {
            mediaKind == MediaKind.GIF -> AssetRole.PROP_OVERLAY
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

    private val semanticGroups: List<Set<String>> = listOf(
        setOf("internet", "wifi", "network", "online", "offline", "signal", "router", "tower", "blackout", "dark", "disappear", "disappeared"),
        setOf("phone", "smartphone", "mobile", "brick", "screen", "message", "messages", "text", "silent"),
        setOf("atm", "atms", "card", "credit", "debit", "payment", "payments", "terminal", "terminals", "checkout", "bank", "banking"),
        setOf("cash", "money", "wallet", "wallets", "bill", "bills", "banknote", "banknotes", "coin", "coins", "dollar"),
        setOf("stock", "stocks", "market", "markets", "trade", "chart", "economy", "finance", "freeze", "frozen"),
        setOf("gps", "navigation", "compass", "pin", "route", "routing", "direction", "directions"),
        setOf("truck", "trucks", "delivery", "cargo", "highway", "highways", "traffic", "gridlock", "road", "car", "cars"),
        setOf("plane", "planes", "airplane", "airliner", "jet", "jets", "flight", "flights", "airport", "airports", "runway", "grounded"),
        setOf("radar", "dispatch", "controller", "controllers", "aviation", "sky", "air"),
        setOf("hospital", "hospitals", "doctor", "doctors", "nurse", "nurses", "patient", "medical", "clipboard", "clipboards", "triage", "emergency", "monitor"),
        setOf("warehouse", "robot", "robots", "box", "boxes", "shipping", "supply", "chain", "inventory", "barcode", "scanner", "scanners"),
        setOf("supermarket", "grocery", "shelf", "shelves", "store", "stores", "food", "empty", "restocking"),
        setOf("fuel", "gas", "gasoline", "pump", "tanker", "tankers", "station", "stations", "oil"),
        setOf("power", "grid", "electricity", "electric", "substation", "substations", "voltage", "lightbulb", "bulb", "utility", "utilities"),
        setOf("radio", "radios", "fm", "map", "maps", "newspaper", "newspapers", "printed", "analog", "paper", "news"),
        setOf("neighbor", "neighbors", "porch", "porches", "community", "street", "dusk", "bell", "bells", "notification", "scrolling", "feed"),
        setOf("undersea", "ocean", "sea", "seabed", "fiber", "optic", "cable", "cables", "submarine", "trench", "glass", "data"),
        setOf("anchor", "anchors", "ship", "earthquake", "earthquakes", "seismic", "seismograph", "landslide", "landslides", "quake"),
        setOf("solar", "flare", "sun", "carrington", "storm", "satellite", "satellites", "orbit", "orbiting", "magnetic", "radiation"),
        setOf("server", "servers", "rack", "dns", "gear", "gears", "switch", "reboot", "rebooting", "reconnect", "engineer", "engineers"),
        setOf("globe", "earth", "world", "planet", "fragile", "stopwatch", "clock", "week", "days", "day", "hour", "minute", "second", "seconds"),
        setOf("mars", "spacesuit", "astronaut", "rocket", "capsule", "oxygen", "co2", "carbon", "dioxide", "thermometer", "freezing", "dust", "dome", "lava", "tunnel", "ice", "water", "potato", "potatoes", "led", "gravity", "bone", "bones", "shrink"),
        setOf("alarm", "siren", "sirens", "alert", "warning", "blink", "flashing", "crimson", "red", "emergency", "danger", "panic", "terror"),
        setOf("missile", "missiles", "warhead", "warheads", "nuclear", "launch", "retaliation", "retaliate", "strike", "war", "attack", "target", "reticle", "lock", "bomb", "explosion", "blast"),
        setOf("countdown", "timer", "minute", "minutes", "five", "second", "seconds", "ticking", "stopwatch", "clock", "midnight", "time", "deadline"),
        setOf("hotline", "telephone", "phone", "call", "called", "ring", "ringing", "command", "headquarters", "orders", "bunker", "soviet", "moscow", "officer"),
        setOf("false", "glitch", "error", "bug", "stamp", "protocol", "secret", "classified", "file", "dossier", "reprimand", "medal", "silenced"),
        setOf("sunlight", "sunbeam", "glint", "sun", "cloud", "clouds", "reflect", "reflecting", "altitude", "dawn", "light", "beam", "spark"),
        setOf("gut", "instinct", "compass", "think", "thought", "logic", "mind", "brain", "hundred", "hundreds", "compare", "scale", "balance", "choice", "decide"),
        setOf("saved", "billion", "billions", "humanity", "peace", "alive", "hero", "legacy", "seal", "halo", "glow"),
        setOf("comic", "superhero", "spider", "punch", "smash", "fight", "battle", "lightning", "fire", "flame", "energy", "power", "villain", "mask", "cape")
    )

    private fun stemToken(raw: String): String {
        val w = raw.lowercase().replace(Regex("[^a-z0-9]"), "")
        return when {
            w.length > 5 && w.endsWith("ing") -> w.dropLast(3)
            w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
            w.length > 4 && w.endsWith("es") -> w.dropLast(2)
            w.length > 4 && w.endsWith("ed") -> w.dropLast(2)
            w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
            else -> w
        }
    }

    private fun expandSemanticTokens(tokens: Collection<String>): Set<String> {
        val out = mutableSetOf<String>()
        for (t in tokens) {
            val clean = t.lowercase().replace(Regex("[^a-z0-9]"), "")
            if (clean.length < 2 || clean in stopWords) continue
            out.add(clean)
            val st = stemToken(clean)
            if (st.length >= 2) out.add(st)
        }
        return out
    }

    private fun sharesSemanticConcept(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.length >= 4 && b.length >= 4 && (a.startsWith(b) || b.startsWith(a))) return true
        return semanticGroups.any { grp -> a in grp && b in grp }
    }

    /**
     * v13.2.0 Narration-First Semantic Asset Matcher:
     * 1) Scores every asset in the role pool directly against the spoken narration (`sceneLine`)
     *    using exact words, stems, and semantic concept matching — so even when a script splits
     *    into more scenes than numbered files, every scene gets the asset matching what is spoken!
     * 2) Uses explicit scene tag (`s$sceneId`) as a strong bonus (+5) when scene numbers align.
     */
    fun matchProjectAssetForScene(
        projectAssets: List<VaultAsset>,
        sceneId: Int,
        role: AssetRole,
        sceneLine: String,
        promptHint: String,
        excludeUris: Set<String> = emptySet()
    ): VaultAsset? {
        if (projectAssets.isEmpty()) return null

        val sceneTag = "s$sceneId"
        val available = if (excludeUris.isEmpty()) projectAssets else projectAssets.filterNot { it.uriString in excludeUris }
        if (available.isEmpty()) return null

        // v15.7.1: For BACKGROUND strictly use BACKGROUND; for PROP_OVERLAY prefer PROP_OVERLAY/GIFs
        // first so animated GIFs aren't stolen by hero PNGs; for MAIN_SUBJECT exclude GIFs if static heroes exist.
        val pool = when (role) {
            AssetRole.BACKGROUND -> available.filter { it.role == AssetRole.BACKGROUND }
            AssetRole.PROP_OVERLAY -> available.filter { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF }
                .ifEmpty { available.filter { it.role != AssetRole.BACKGROUND } }
            AssetRole.MAIN_SUBJECT -> available.filter { it.role == AssetRole.MAIN_SUBJECT && it.mediaKind != MediaKind.GIF }
                .ifEmpty { available.filter { it.role != AssetRole.BACKGROUND } }
        }
        if (pool.isEmpty()) return null

        val lineLower = sceneLine.lowercase()
        val lineRawTokens = lineLower
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
        val lineTokens = expandSemanticTokens(lineRawTokens)

        val hintTokens = expandSemanticTokens(
            promptHint.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 2 && it !in stopWords }
        )

        var best: VaultAsset? = null
        var bestScore = 0
        for (asset in pool) {
            val nonSceneTags = asset.tags.filterNot {
                (it.startsWith("s") && it.drop(1).all(Char::isDigit)) || it.startsWith("scene_")
            }
            val labelNorm = asset.label.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").trim()
            val rawLabelWords = labelNorm.split(Regex("\\s+")).filter { it.length >= 2 && it !in stopWords }
            val assetTokens = expandSemanticTokens(nonSceneTags + rawLabelWords)

            var score = 0
            // Exact filename phrase in spoken narration gets top priority
            if (labelNorm.length >= 3 && lineLower.contains(labelNorm)) {
                score += 24
            }
            for (at in assetTokens) {
                when {
                    at in lineTokens -> score += 14
                    lineTokens.any { lt -> sharesSemanticConcept(at, lt) } -> score += 4
                    at in hintTokens -> score += 2
                }
            }
            // Role & GIF preference so animated GIFs win prop/overlay slots cleanly
            if (asset.role == role && score > 0) {
                score += if (role == AssetRole.PROP_OVERLAY) 6 else 2
            }
            if (role == AssetRole.PROP_OVERLAY && asset.mediaKind == MediaKind.GIF && score > 0) {
                score += 8
            }
            // Scene number tag acts as tie-breaker without overriding stronger filename word matches
            if (sceneTag in asset.tags) {
                score += if (role == AssetRole.PROP_OVERLAY) 8 else 4
            }
            if (score > bestScore) {
                bestScore = score
                best = asset
            }
        }
        return if (bestScore >= 4) best else pool.firstOrNull { sceneTag in it.tags && it.role == role }
            ?: pool.firstOrNull { sceneTag in it.tags }
    }

    /**
     * v15.7.1 Narration-Driven GIF & Prop Auto-Assigner:
     * Scores animated GIFs and PROP_OVERLAY assets from both projectAssets and Studio Vault
     * directly against each scene's spoken narration (`line`, `headline`, `subline`), automatically
     * adding or populating a `PROP_OVERLAY` slot synced to the exact spoken word when a scene has
     * no GIF/prop attached yet.
     */
    fun matchNarrationGifOrPropForScene(
        projectAssets: List<VaultAsset>,
        vaultGifs: List<VaultAsset>,
        scene: SceneBeat,
        sceneNumber: Int,
        excludeUris: Set<String> = emptySet(),
        usedAcrossScenes: Set<String> = emptySet()
    ): VaultAsset? {
        val candidates = (
            projectAssets.filter { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF } +
            vaultGifs.filter { it.mediaKind == MediaKind.GIF }
        )
            .distinctBy { it.uriString }
            .filterNot { it.uriString in excludeUris }
        if (candidates.isEmpty()) return null

        val sceneTag = "s$sceneNumber"
        val narrationText = "${scene.line} ${scene.headline} ${scene.graphicCalloutText}".lowercase()
        val narrationRaw = narrationText
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
        val narrationTokens = expandSemanticTokens(narrationRaw)

        var best: VaultAsset? = null
        var bestScore = 0
        for (asset in candidates) {
            val nonSceneTags = asset.tags.filterNot {
                (it.startsWith("s") && it.drop(1).all(Char::isDigit)) || it.startsWith("scene_")
            }
            val labelNorm = asset.label.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").trim()
            val rawLabelWords = labelNorm.split(Regex("\\s+")).filter { it.length >= 2 && it !in stopWords }
            val assetTokens = expandSemanticTokens(nonSceneTags + rawLabelWords)

            var narrationScore = 0
            if (labelNorm.length >= 3 && narrationText.contains(labelNorm)) {
                narrationScore += 24
            }
            for (at in assetTokens) {
                when {
                    at in narrationTokens -> narrationScore += 16
                    narrationTokens.any { nt -> sharesSemanticConcept(at, nt) } -> narrationScore += 6
                }
            }
            val hasSceneTag = sceneTag in asset.tags
            if (narrationScore == 0 && !hasSceneTag) continue

            var total = narrationScore
            if (hasSceneTag) total += 12
            if (asset.mediaKind == MediaKind.GIF) total += 8
            if (asset.role == AssetRole.PROP_OVERLAY) total += 4
            // Strongly prefer unused GIFs so every scene gets a fresh visual
            if (asset.uriString in usedAcrossScenes) total -= 14

            if (total > bestScore) {
                bestScore = total
                best = asset
            }
        }
        return if (bestScore >= 6) best else null
    }

    /**
     * Ensures every scene with a narration-matched GIF or PROP_OVERLAY asset gets an active
     * `PROP_OVERLAY` slot automatically (creating one if `LocalScriptBrain` only created
     * BACKGROUND + MAIN_SUBJECT slots).
     */
    fun attachNarrationGifsAndPropsToScenes(
        scenes: List<SceneBeat>,
        projectAssets: List<VaultAsset>,
        vaultAssets: List<VaultAsset> = emptyList()
    ): Pair<List<SceneBeat>, Int> {
        val hasPropOrGif = projectAssets.any { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF } ||
            vaultAssets.any { it.mediaKind == MediaKind.GIF }
        if (!hasPropOrGif || scenes.isEmpty()) return scenes to 0

        val vaultGifs = vaultAssets.filter { it.mediaKind == MediaKind.GIF }
        val usedAcrossScenes = mutableSetOf<String>()
        var assignedCount = 0
        var narrativeNum = 0

        val updated = scenes.map { sc ->
            if (sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                return@map sc
            }
            narrativeNum++
            val existingProp = sc.assets.firstOrNull {
                it.role == AssetRole.PROP_OVERLAY && it.importedUri != null && !it.skipped
            }
            val existingGif = sc.assets.firstOrNull {
                it.mediaKind == MediaKind.GIF && it.importedUri != null && !it.skipped
            }
            if (existingProp != null || existingGif != null) {
                (existingProp?.importedUri ?: existingGif?.importedUri)?.toString()?.let { usedAcrossScenes.add(it) }
                return@map sc
            }

            val usedInScene = sc.assets.mapNotNull { it.importedUri?.toString() }.toSet()
            val match = matchNarrationGifOrPropForScene(
                projectAssets = projectAssets,
                vaultGifs = vaultGifs,
                scene = sc,
                sceneNumber = narrativeNum,
                excludeUris = usedInScene,
                usedAcrossScenes = usedAcrossScenes
            ) ?: return@map sc

            usedAcrossScenes.add(match.uriString)
            assignedCount++
            val wordEnterMs = computeSpokenWordEnterDelayMs(match, sc)
            val emptyPropIdx = sc.assets.indexOfFirst { it.role == AssetRole.PROP_OVERLAY && it.importedUri == null }
            val newAssets = if (emptyPropIdx >= 0) {
                sc.assets.mapIndexed { idx, req ->
                    if (idx == emptyPropIdx) {
                        req.copy(
                            promptToUser = match.label,
                            importedUri = Uri.parse(match.uriString),
                            mediaKind = match.mediaKind,
                            fromVault = true,
                            skipped = false,
                            enterDelayMs = wordEnterMs
                        )
                    } else req
                }
            } else {
                sc.assets + com.sarim.smotion.model.AssetRequirement(
                    assetId = "s${sc.id}_prop_gif_${match.id.hashCode()}",
                    sceneId = sc.id,
                    role = AssetRole.PROP_OVERLAY,
                    promptToUser = match.label,
                    mediaHint = if (match.mediaKind == MediaKind.GIF) "motion GIF" else "transparent prop",
                    importedUri = Uri.parse(match.uriString),
                    mediaKind = match.mediaKind,
                    fromVault = true,
                    skipped = false,
                    enterDelayMs = wordEnterMs
                )
            }
            sc.copy(assets = newAssets)
        }
        return updated to assignedCount
    }

    /**
     * v13.2.0 Spoken-Word Enter-Timing Engine:
     * Scans `scene.words` (voiceover-aligned word timestamps) to find the exact millisecond
     * when the word matching [asset] is spoken in the narration, returning `enterDelayMs`
     * with a 120ms anticipation pre-roll so the sticker pops right on the spoken word.
     */
    /**
     * v13.2.2 Re-syncs an already-assigned scene asset slot to real speech-aligned `scene.words`
     * timestamps (e.g., when the voiceover is generated or imported AFTER the asset ZIP).
     */
    fun computeSpokenWordEnterDelayMsForSlot(asset: com.sarim.smotion.model.AssetRequirement, scene: SceneBeat): Long {
        if (asset.role == AssetRole.BACKGROUND) return -1L
        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(800L)
        if (scene.words.isEmpty()) return asset.enterDelayMs
        val uriName = asset.importedUri?.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            .orEmpty()
        val rawText = "$uriName ${asset.promptToUser}".lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords && !(it.startsWith("s") && it.drop(1).all(Char::isDigit)) }
        val assetTokens = expandSemanticTokens(rawText)
        if (assetTokens.isEmpty()) return asset.enterDelayMs

        var bestWordStartMs: Long? = null
        var bestWordScore = 0
        for (cw in scene.words) {
            val wToks = expandSemanticTokens(listOf(cw.word))
            if (wToks.isEmpty()) continue
            var wScore = 0
            for (wt in wToks) {
                if (wt in assetTokens) {
                    wScore += 6
                } else if (assetTokens.any { at -> sharesSemanticConcept(wt, at) }) {
                    wScore += 3
                }
            }
            if (wScore > bestWordScore) {
                bestWordScore = wScore
                bestWordStartMs = cw.startMs
            }
        }
        return if (bestWordStartMs != null && bestWordScore >= 3) {
            (bestWordStartMs - scene.startMs - 120L).coerceIn(0L, (sceneDur - 350L).coerceAtLeast(0L))
        } else {
            asset.enterDelayMs
        }
    }

    fun computeSpokenWordEnterDelayMs(asset: VaultAsset, scene: SceneBeat): Long {
        if (asset.role == AssetRole.BACKGROUND) return -1L
        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(800L)
        if (scene.words.isEmpty()) {
            return if (asset.role == AssetRole.PROP_OVERLAY) (sceneDur * 0.35f).toLong().coerceAtMost(sceneDur - 400L) else 0L
        }

        val nonSceneTags = asset.tags.filterNot {
            (it.startsWith("s") && it.drop(1).all(Char::isDigit)) || it.startsWith("scene_")
        }
        val labelWords = asset.label.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
        val assetTokens = expandSemanticTokens(nonSceneTags + labelWords)

        var bestWordStartMs: Long? = null
        var bestWordScore = 0
        for (cw in scene.words) {
            val wToks = expandSemanticTokens(listOf(cw.word))
            if (wToks.isEmpty()) continue
            var wScore = 0
            for (wt in wToks) {
                if (wt in assetTokens) {
                    wScore += 6
                } else if (assetTokens.any { at -> sharesSemanticConcept(wt, at) }) {
                    wScore += 3
                }
            }
            if (wScore > bestWordScore) {
                bestWordScore = wScore
                bestWordStartMs = cw.startMs
            }
        }

        if (bestWordStartMs != null && bestWordScore >= 3) {
            val relMs = (bestWordStartMs - scene.startMs - 120L).coerceAtLeast(0L)
            return relMs.coerceAtMost((sceneDur - 350L).coerceAtLeast(0L))
        }
        // Clean default: Main Subject enters immediately; Prop enters smoothly ~35% into the scene
        return if (asset.role == AssetRole.PROP_OVERLAY) {
            (sceneDur * 0.35f).toLong().coerceIn(250L, (sceneDur - 350L).coerceAtLeast(250L))
        } else {
            0L
        }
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
