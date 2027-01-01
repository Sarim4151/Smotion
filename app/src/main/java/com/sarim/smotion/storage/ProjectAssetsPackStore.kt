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
        // v16.0.2: Accept both PNG and animated GIF heroes for MAIN_SUBJECT, sorted by beat order so hero_01 wins slot #1
        val pool = when (role) {
            AssetRole.BACKGROUND -> available.filter { it.role == AssetRole.BACKGROUND }
            AssetRole.PROP_OVERLAY -> available.filter { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF }
                .ifEmpty { available.filter { it.role != AssetRole.BACKGROUND } }
            AssetRole.MAIN_SUBJECT -> available.filter { it.role == AssetRole.MAIN_SUBJECT }
                .sortedWith(compareBy<VaultAsset>({ extractBeatOrderKey(it) }, { it.label.lowercase() }))
                .ifEmpty { available.filter { it.role != AssetRole.BACKGROUND } }
        }
        if (pool.isEmpty()) return null
        // v16.1.5 Beat-1 Chronological Lock: explicit scene hero_01 ALWAYS opens Hero slot #1
        if (role == AssetRole.MAIN_SUBJECT) {
            val beatOneHero = pool.firstOrNull { sceneTag in it.tags && extractBeatOrderKey(it) == 1 }
            if (beatOneHero != null) return beatOneHero
        }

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
            // Scene number tag acts as strong anchor; beat #1 gets priority for slot #1 so hero_01 lands first
            if (sceneTag in asset.tags) {
                score += if (role == AssetRole.PROP_OVERLAY) 8 else 10
                if (extractBeatOrderKey(asset) == 1) score += 6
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
     * Extracts a leading beat/prop sequence index (e.g., "01", "02", "prop_03") for natural ordering
     * of multi-prop scene packs like `s01_prop_01_hearing.gif` .. `s01_prop_05_frequencies.gif`.
     */
    private fun extractBeatOrderKey(asset: VaultAsset): Int {
        val uriName = asset.uriString.substringAfterLast('/').substringBeforeLast('.').lowercase()
        val propNum = Regex("(?:hero|subject|prop|beat|gif|overlay)[_\\-\\s]?0*(\\d{1,2})").find(uriName)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (propNum != null) return propNum
        val labelLeading = Regex("^0*(\\d{1,2})\\b").find(asset.label.trim())
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (labelLeading != null) return labelLeading
        return 999
    }

    /**
     * v15.9.1 Multi-Prop Narration-Driven GIF & Prop Auto-Assigner:
     * Returns ALL matching props/GIFs needed for a scene according to its spoken words and
     * explicit scene-tagged pack assets (never capped at 1 prop!).
     *  - Tier 1: All explicit scene-tagged props (`s01_prop_01`, `s01_prop_02`, ...) in beat order (up to 8).
     *  - Tier 2: Additional distinct narration/word-matched props scaled to the scene's spoken word count.
     */
    private fun tokenizeNarrationWord(rawWord: String): List<String> {
        val lower = rawWord.lowercase()
        val parts = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        val joined = lower.replace(Regex("[^a-z0-9]"), "")
        val out = mutableListOf<String>()
        if (joined.length >= 2) out.add(joined)
        for (part in parts) {
            if (part.length >= 2) out.add(part)
            // Split alphanumeric unit tokens like "80ms" -> "80", "ms"
            val numUnit = Regex("^(\\d+)([a-z]{2,})$").matchEntire(part)
            if (numUnit != null) {
                if (numUnit.groupValues[1].length >= 2) out.add(numUnit.groupValues[1])
                if (numUnit.groupValues[2].length >= 2) out.add(numUnit.groupValues[2])
            }
        }
        return out.distinct()
    }

    fun matchAllNarrationGifsAndPropsForScene(
        projectAssets: List<VaultAsset>,
        vaultGifs: List<VaultAsset>,
        scene: SceneBeat,
        sceneNumber: Int,
        excludeUris: Set<String> = emptySet(),
        usedAcrossScenes: Set<String> = emptySet(),
        maxPropsCap: Int = 24
    ): List<VaultAsset> {
        val candidates = (
            projectAssets.filter { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF } +
            vaultGifs.filter { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF }
        )
            .distinctBy { it.uriString }
            .filterNot { it.uriString in excludeUris }
        if (candidates.isEmpty() || maxPropsCap <= 0) return emptyList()

        val sceneTag = "s$sceneNumber"
        val sceneTagAlt = "scene_$sceneNumber"
        val narrationText = "${scene.line} ${scene.headline} ${scene.graphicCalloutText}".lowercase()
        val narrationRaw = narrationText
            .split(Regex("\\s+"))
            .flatMap { tokenizeNarrationWord(it) }
            .filter { it.length >= 2 && it !in stopWords }
        val narrationTokens = expandSemanticTokens(narrationRaw)

        // Tier 1: ALL explicit scene-tagged props/GIFs from this project's ZIP (e.g. s01_prop_01..NN)
        val explicitSceneProps = candidates
            .filter { sceneTag in it.tags || sceneTagAlt in it.tags }
            .sortedWith(compareBy<VaultAsset>({ extractBeatOrderKey(it) }, { it.label.lowercase() }))

        val selected = mutableListOf<VaultAsset>()
        val selectedUris = mutableSetOf<String>()
        val coveredWords = mutableSetOf<String>()
        for (ep in explicitSceneProps) {
            if (selected.size >= maxPropsCap) break
            if (selectedUris.add(ep.uriString)) {
                selected.add(ep)
                val epLabel = ep.label.lowercase().replace(Regex("^0*\\d{1,2}\\s+"), "")
                coveredWords.addAll(expandSemanticTokens(tokenizeNarrationWord(epLabel)))
            }
        }
        if (selected.size >= maxPropsCap) return selected

        // Tier 2 (v16.4.0): Identify EVERY remaining spoken word in the scene against ALL available untagged props/GIFs
        data class ScoredProp(val asset: VaultAsset, val score: Int, val matchedWords: Set<String>, val directHit: Boolean)
        val scored = mutableListOf<ScoredProp>()

        for (asset in candidates) {
            if (asset.uriString in selectedUris) continue
            // Skip assets explicitly tagged for a DIFFERENT scene so we don't steal s05's props into s01
            val otherSceneTag = asset.tags.any { t ->
                (t.startsWith("s") && t.drop(1).all(Char::isDigit) && t != sceneTag) ||
                    (t.startsWith("scene_") && t != sceneTagAlt)
            }
            if (otherSceneTag) continue

            val nonSceneTags = asset.tags.filterNot {
                (it.startsWith("s") && it.drop(1).all(Char::isDigit)) ||
                    it.startsWith("scene_") ||
                    it.matches(Regex("^0*\\d{1,2}$"))
            }
            val labelNorm = asset.label.lowercase()
                .replace(Regex("^0*\\d{1,2}\\s+"), "")
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .trim()
            val rawLabelWords = labelNorm.split(Regex("\\s+"))
                .flatMap { tokenizeNarrationWord(it) }
                .filter { it.length >= 2 && it !in stopWords && !it.matches(Regex("^0*\\d{1,2}$")) }
            val assetTokens = expandSemanticTokens(nonSceneTags + rawLabelWords)

            var narrationScore = 0
            var directHit = false
            val matchedWords = mutableSetOf<String>()
            if (labelNorm.length >= 3 && narrationText.contains(labelNorm)) {
                narrationScore += 28
                directHit = true
                matchedWords.add(labelNorm)
            }
            for (at in assetTokens) {
                when {
                    at in narrationTokens -> {
                        narrationScore += 18
                        directHit = true
                        matchedWords.add(at)
                    }
                    at.length >= 4 && narrationTokens.any { nt -> nt.length >= 4 && (nt.startsWith(at) || at.startsWith(nt)) } -> {
                        narrationScore += 12
                        directHit = true
                        narrationTokens.firstOrNull { nt -> nt.length >= 4 && (nt.startsWith(at) || at.startsWith(nt)) }?.let { matchedWords.add(it) }
                    }
                    narrationTokens.any { nt -> sharesSemanticConcept(at, nt) } -> {
                        narrationScore += 6
                        narrationTokens.firstOrNull { nt -> sharesSemanticConcept(at, nt) }?.let { matchedWords.add(it) }
                    }
                }
            }
            if (narrationScore == 0) continue

            var total = narrationScore
            if (asset.mediaKind == MediaKind.GIF) total += 6
            if (asset.role == AssetRole.PROP_OVERLAY) total += 4
            if (asset.uriString in usedAcrossScenes) total -= 10

            if (directHit || (selected.isEmpty() && total >= 6)) {
                scored.add(ScoredProp(asset, total, matchedWords, directHit))
            }
        }

        scored.sortWith(compareByDescending<ScoredProp> { it.directHit }.thenByDescending { it.score })
        for (cand in scored) {
            if (selected.size >= maxPropsCap) break
            val addsNewWord = cand.matchedWords.isEmpty() || cand.matchedWords.any { it !in coveredWords }
            if (!addsNewWord && !cand.directHit) continue
            if (selectedUris.add(cand.asset.uriString)) {
                selected.add(cand.asset)
                coveredWords.addAll(cand.matchedWords)
            }
        }

        return selected
    }

    /**
     * Backward-compatible single-best matcher delegating to [matchAllNarrationGifsAndPropsForScene].
     */
    fun matchNarrationGifOrPropForScene(
        projectAssets: List<VaultAsset>,
        vaultGifs: List<VaultAsset>,
        scene: SceneBeat,
        sceneNumber: Int,
        excludeUris: Set<String> = emptySet(),
        usedAcrossScenes: Set<String> = emptySet()
    ): VaultAsset? = matchAllNarrationGifsAndPropsForScene(
        projectAssets = projectAssets,
        vaultGifs = vaultGifs,
        scene = scene,
        sceneNumber = sceneNumber,
        excludeUris = excludeUris,
        usedAcrossScenes = usedAcrossScenes,
        maxPropsCap = 1
    ).firstOrNull()

    /**
     * v16.0.0 Multi-Hero Word-Driven Visual Matcher:
     * Finds ALL visual `MAIN_SUBJECT` hero assets needed for a scene according to its spoken words
     * and explicit scene-tagged hero files (`s01_hero_01_...png`, `s01_hero_02_...png`, etc.).
     * Visualizes key words with real Hero illustrations instead of falling back to text-only props.
     */
    fun matchAllHeroesForScene(
        projectAssets: List<VaultAsset>,
        vaultAssets: List<VaultAsset>,
        scene: SceneBeat,
        sceneNumber: Int,
        excludeUris: Set<String> = emptySet(),
        usedAcrossScenes: Set<String> = emptySet(),
        maxHeroesCap: Int = 24
    ): List<VaultAsset> {
        val candidates = (
            projectAssets.filter { it.role == AssetRole.MAIN_SUBJECT } +
            vaultAssets.filter { it.role == AssetRole.MAIN_SUBJECT && (it.mediaKind == MediaKind.IMAGE || it.mediaKind == MediaKind.GIF) }
        )
            .distinctBy { it.uriString }
            .filterNot { it.uriString in excludeUris }
        if (candidates.isEmpty() || maxHeroesCap <= 0) return emptyList()

        val sceneTag = "s$sceneNumber"
        val sceneTagAlt = "scene_$sceneNumber"
        val narrationText = "${scene.line} ${scene.headline} ${scene.graphicCalloutText}".lowercase()
        val narrationRaw = narrationText
            .split(Regex("\\s+"))
            .flatMap { tokenizeNarrationWord(it) }
            .filter { it.length >= 2 && it !in stopWords }
        val narrationTokens = expandSemanticTokens(narrationRaw)

        // Tier 1: ALL explicit scene-tagged Hero visuals (e.g. s01_hero_01..s01_hero_NN) in exact beat order
        val explicitSceneHeroes = candidates
            .filter { sceneTag in it.tags || sceneTagAlt in it.tags }
            .sortedWith(compareBy<VaultAsset>({ extractBeatOrderKey(it) }, { it.label.lowercase() }))

        val selected = mutableListOf<VaultAsset>()
        val selectedUris = mutableSetOf<String>()
        val coveredWords = mutableSetOf<String>()
        for (eh in explicitSceneHeroes) {
            if (selected.size >= maxHeroesCap) break
            if (selectedUris.add(eh.uriString)) {
                selected.add(eh)
                val ehLabel = eh.label.lowercase().replace(Regex("^0*\\d{1,2}\\s+"), "")
                coveredWords.addAll(expandSemanticTokens(tokenizeNarrationWord(ehLabel)))
            }
        }
        if (selected.size >= maxHeroesCap) return selected

        // Tier 2 (v16.4.0): Identify EVERY remaining spoken word in the scene against ALL available untagged/Vault heroes
        data class ScoredHero(val asset: VaultAsset, val score: Int, val matchedWords: Set<String>, val directHit: Boolean)
        val scored = mutableListOf<ScoredHero>()

        for (asset in candidates) {
            if (asset.uriString in selectedUris) continue
            val otherSceneTag = asset.tags.any { t ->
                (t.startsWith("s") && t.drop(1).all(Char::isDigit) && t != sceneTag) ||
                    (t.startsWith("scene_") && t != sceneTagAlt)
            }
            if (otherSceneTag) continue

            val nonSceneTags = asset.tags.filterNot {
                (it.startsWith("s") && it.drop(1).all(Char::isDigit)) ||
                    it.startsWith("scene_") ||
                    it.matches(Regex("^0*\\d{1,2}$"))
            }
            val labelNorm = asset.label.lowercase()
                .replace(Regex("^0*\\d{1,2}\\s+"), "")
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .trim()
            val rawLabelWords = labelNorm.split(Regex("\\s+"))
                .flatMap { tokenizeNarrationWord(it) }
                .filter { it.length >= 2 && it !in stopWords && !it.matches(Regex("^0*\\d{1,2}$")) }
            val assetTokens = expandSemanticTokens(nonSceneTags + rawLabelWords)

            var narrationScore = 0
            var directHit = false
            val matchedWords = mutableSetOf<String>()
            if (labelNorm.length >= 3 && narrationText.contains(labelNorm)) {
                narrationScore += 28
                directHit = true
                matchedWords.add(labelNorm)
            }
            for (at in assetTokens) {
                when {
                    at in narrationTokens -> {
                        narrationScore += 18
                        directHit = true
                        matchedWords.add(at)
                    }
                    at.length >= 4 && narrationTokens.any { nt -> nt.length >= 4 && (nt.startsWith(at) || at.startsWith(nt)) } -> {
                        narrationScore += 12
                        directHit = true
                        narrationTokens.firstOrNull { nt -> nt.length >= 4 && (nt.startsWith(at) || at.startsWith(nt)) }?.let { matchedWords.add(it) }
                    }
                    narrationTokens.any { nt -> sharesSemanticConcept(at, nt) } -> {
                        narrationScore += 6
                        narrationTokens.firstOrNull { nt -> sharesSemanticConcept(at, nt) }?.let { matchedWords.add(it) }
                    }
                }
            }
            if (narrationScore == 0) continue

            var total = narrationScore
            if (asset.uriString in usedAcrossScenes) total -= 10
            if (directHit || (selected.isEmpty() && total >= 8)) {
                scored.add(ScoredHero(asset, total, matchedWords, directHit))
            }
        }

        scored.sortWith(compareByDescending<ScoredHero> { it.directHit }.thenByDescending { it.score })
        for (cand in scored) {
            if (selected.size >= maxHeroesCap) break
            val addsNewWord = cand.matchedWords.isEmpty() || cand.matchedWords.any { it !in coveredWords }
            if (!addsNewWord && !cand.directHit) continue
            if (selectedUris.add(cand.asset.uriString)) {
                selected.add(cand.asset)
                coveredWords.addAll(cand.matchedWords)
            }
        }
        return selected
    }

    /**
     * v16.0.0 Automatic Hero Relay Timing Engine:
     * When a scene has 2+ `MAIN_SUBJECT` hero visuals, snaps each hero to its exact spoken word
     * (or evenly spaced visual beats across the scene duration) and AUTOMATICALLY sets each hero's
     * `exitAtMs` so Hero N disappears right as Hero N+1 arrives (crisp 80ms visual handoff).
     */
    private fun extractAssetReqBeatOrderKey(asset: com.sarim.smotion.model.AssetRequirement): Int {
        val uriName = asset.importedUri?.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.lowercase()
            .orEmpty()
        val uriNum = Regex("""(?:hero|subject|prop|beat|gif|overlay)[_\-\s]?0*(\d{1,2})""").find(uriName)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (uriNum != null) return uriNum
        val promptNum = Regex("""(?:hero|subject|prop|beat|gif|overlay)[_\-\s]?0*(\d{1,2})""").find(asset.promptToUser.lowercase())
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (promptNum != null) return promptNum
        val labelLeading = Regex("""^0*(\d{1,2})\b""").find(asset.promptToUser.trim())
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (labelLeading != null) return labelLeading
        return 999
    }

    fun retimeSceneHeroesRelay(scene: SceneBeat, lockedAssetIds: Set<String> = emptySet()): SceneBeat {
        val rawHeroIndices = scene.assets.indices.filter { idx ->
            val a = scene.assets[idx]
            a.role == AssetRole.MAIN_SUBJECT && a.importedUri != null && !a.skipped
        }
        if (rawHeroIndices.size <= 1) {
            if (rawHeroIndices.size == 1) {
                val hIdx = rawHeroIndices.first()
                val a = scene.assets[hIdx]
                if (a.exitAtMs > 0L && a.assetId !in lockedAssetIds) {
                    val copy = scene.assets.toMutableList()
                    copy[hIdx] = a.copy(exitAtMs = -1L)
                    return scene.copy(assets = copy)
                }
            }
            return scene
        }

        // v16.4.0: Sort explicit beat-numbered heroes first (hero_01 -> hero_02), and untagged word-matched heroes by their exact spoken word order
        val heroIndices = rawHeroIndices.sortedWith(
            compareBy<Int>(
                { extractAssetReqBeatOrderKey(scene.assets[it]) },
                { computeMonotonicWordHit(scene.assets[it], scene, 0)?.first ?: Int.MAX_VALUE },
                { it }
            )
        )

        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(1200L)
        val count = heroIndices.size
        val speechStartRel = scene.words.firstOrNull()?.let { (it.startMs - scene.startMs).coerceIn(0L, sceneDur / 4) } ?: 0L
        val speechEndRel = scene.words.lastOrNull()?.let { (it.endMs - scene.startMs).coerceIn(sceneDur / 2, sceneDur) } ?: sceneDur
        val speechSpan = (speechEndRel - speechStartRel).coerceAtLeast(800L)
        val minFallbackGap = (speechSpan / (count + 1)).coerceIn(380L, 850L)

        // v16.1.5 Exact Spoken-Word Visibility:
        // Hero #1 opens at 0ms (if its word is near the start) and advances lastWordIdx;
        // Hero #2+ snap RIGHT ON their exact spoken word with a tight 220ms anti-overlap guard!
        var lastWordIdx = -1
        val rawDelays = heroIndices.mapIndexed { orderIdx, assetIdx ->
            val asset = scene.assets[assetIdx]
            val hit = computeMonotonicWordHit(asset, scene, minWordIndex = lastWordIdx + 1)
            val enterMs = if (orderIdx == 0) {
                if (hit != null) {
                    lastWordIdx = hit.first
                    if (hit.second <= 1200L) 0L else hit.second
                } else {
                    0L
                }
            } else {
                if (hit != null) {
                    lastWordIdx = hit.first
                    hit.second
                } else {
                    val frac = orderIdx.toFloat() / count.toFloat()
                    (speechStartRel + (speechSpan * frac).toLong())
                        .coerceIn(minFallbackGap, (sceneDur - 380L).coerceAtLeast(minFallbackGap))
                }
            }
            assetIdx to enterMs
        }

        val sortedByTime = rawDelays.sortedBy { it.second }
        val finalEnters = mutableMapOf<Int, Long>()
        var prevEnter = -1000L
        for ((assetIdx, t) in sortedByTime) {
            val spaced = if (prevEnter < 0L) {
                t.coerceAtLeast(0L)
            } else if (t < prevEnter + 220L) {
                (prevEnter + 220L).coerceAtMost((sceneDur - 300L).coerceAtLeast(prevEnter + 180L))
            } else t
            finalEnters[assetIdx] = spaced
            prevEnter = spaced
        }

        // v16.2.0: Hero i stays 100% solid until Hero i+1 enters on its exact word (`nextEnter`),
        // then drops into the background and dissolves slowly over 900ms while Hero i+1 pops ABOVE it!
        val ordered = sortedByTime.map { it.first to (finalEnters[it.first] ?: it.second) }
        val finalExits = mutableMapOf<Int, Long>()
        for (i in ordered.indices) {
            val (assetIdx, enterMs) = ordered[i]
            finalExits[assetIdx] = if (i + 1 < ordered.size) {
                ordered[i + 1].second
                    .coerceAtLeast(enterMs + 220L)
                    .coerceAtMost(sceneDur)
            } else {
                -1L
            }
        }

        val updatedAssets = scene.assets.mapIndexed { idx, a ->
            if (a.assetId in lockedAssetIds) return@mapIndexed a
            val newEnter = finalEnters[idx]
            if (newEnter != null) {
                a.copy(enterDelayMs = newEnter, exitAtMs = finalExits[idx] ?: -1L)
            } else a
        }
        return scene.copy(assets = updatedAssets)
    }

    /**
     * v15.9.1 Multi-Prop Word-Driven Scene Attacher:
     * Attaches AS MANY matching GIFs/props as each scene needs according to its spoken words
     * and scene-tagged pack assets, then sequentially times them across the sentence with a clean
     * 2-slot relay exit so multiple props animate crisply without piling up.
     */
    fun attachNarrationGifsAndPropsToScenes(
        scenes: List<SceneBeat>,
        projectAssets: List<VaultAsset>,
        vaultAssets: List<VaultAsset> = emptyList()
    ): Pair<List<SceneBeat>, Int> {
        val hasAnyAttachable = projectAssets.isNotEmpty() || vaultAssets.isNotEmpty()
        if (!hasAnyAttachable || scenes.isEmpty()) return scenes to 0

        val vaultPropsAndGifs = vaultAssets.filter { it.role == AssetRole.PROP_OVERLAY || it.mediaKind == MediaKind.GIF }
        val usedAcrossScenes = mutableSetOf<String>()
        var assignedCount = 0
        var narrativeNum = 0

        val updated = scenes.map { sc ->
            if (sc.graphicOverlay == com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO) {
                return@map sc
            }
            narrativeNum++

            val mutableAssets = sc.assets.toMutableList()
            val usedInScene = mutableAssets.mapNotNull { it.importedUri?.toString() }.toMutableSet()

            // Step 0 (v16.5.1): Auto-fill empty BACKGROUND slot from matching projectAssets or vaultAssets
            val emptyBgIdx = mutableAssets.indexOfFirst {
                it.role == AssetRole.BACKGROUND && it.importedUri == null && !it.skipped
            }
            if (emptyBgIdx >= 0) {
                val bgCandidates = (projectAssets + vaultAssets)
                    .filter { it.role == AssetRole.BACKGROUND }
                    .distinctBy { it.uriString }
                val bgMatch = matchProjectAssetForScene(
                    projectAssets = bgCandidates,
                    sceneId = narrativeNum,
                    role = AssetRole.BACKGROUND,
                    sceneLine = "${sc.line} ${sc.surroundings}",
                    promptHint = mutableAssets[emptyBgIdx].promptToUser,
                    excludeUris = usedInScene
                )
                if (bgMatch != null) {
                    usedInScene.add(bgMatch.uriString)
                    assignedCount++
                    mutableAssets[emptyBgIdx] = mutableAssets[emptyBgIdx].copy(
                        promptToUser = bgMatch.label,
                        importedUri = Uri.parse(bgMatch.uriString),
                        mediaKind = bgMatch.mediaKind,
                        fromVault = true,
                        skipped = false
                    )
                }
            }

            // Step A (v16.0.0): Attach ALL word-driven & scene-tagged MAIN_SUBJECT Heroes in beat order
            val existingHeroes = mutableAssets.filter {
                it.role == AssetRole.MAIN_SUBJECT && it.importedUri != null && !it.skipped
            }
            existingHeroes.forEach { it.importedUri?.toString()?.let(usedAcrossScenes::add) }
            val heroMatches = matchAllHeroesForScene(
                projectAssets = projectAssets,
                vaultAssets = vaultAssets,
                scene = sc,
                sceneNumber = narrativeNum,
                excludeUris = usedInScene,
                usedAcrossScenes = usedAcrossScenes,
                maxHeroesCap = (24 - existingHeroes.size).coerceAtLeast(0)
            )
            for (hMatch in heroMatches) {
                usedInScene.add(hMatch.uriString)
                usedAcrossScenes.add(hMatch.uriString)
                assignedCount++
                val wordEnterMs = computeSpokenWordEnterDelayMs(hMatch, sc)
                val emptyHeroIdx = mutableAssets.indexOfFirst { it.role == AssetRole.MAIN_SUBJECT && it.importedUri == null }
                if (emptyHeroIdx >= 0) {
                    mutableAssets[emptyHeroIdx] = mutableAssets[emptyHeroIdx].copy(
                        promptToUser = hMatch.label,
                        importedUri = Uri.parse(hMatch.uriString),
                        mediaKind = hMatch.mediaKind,
                        fromVault = true,
                        skipped = false,
                        enterDelayMs = wordEnterMs
                    )
                } else {
                    mutableAssets.add(
                        com.sarim.smotion.model.AssetRequirement(
                            assetId = "s${sc.id}_hero_${mutableAssets.size}_${hMatch.id.hashCode()}",
                            sceneId = sc.id,
                            role = AssetRole.MAIN_SUBJECT,
                            promptToUser = hMatch.label,
                            mediaHint = "illustrated PNG cutout or photo",
                            importedUri = Uri.parse(hMatch.uriString),
                            mediaKind = hMatch.mediaKind,
                            fromVault = true,
                            skipped = false,
                            enterDelayMs = wordEnterMs
                        )
                    )
                }
            }

            // Step B: Attach word-driven & scene-tagged PROP_OVERLAY accent props/GIFs
            val existingProps = mutableAssets.filter {
                it.role == AssetRole.PROP_OVERLAY && it.importedUri != null && !it.skipped
            }
            existingProps.forEach { it.importedUri?.toString()?.let(usedAcrossScenes::add) }

            val matches = matchAllNarrationGifsAndPropsForScene(
                projectAssets = projectAssets,
                vaultGifs = vaultPropsAndGifs,
                scene = sc,
                sceneNumber = narrativeNum,
                excludeUris = usedInScene,
                usedAcrossScenes = usedAcrossScenes,
                maxPropsCap = (24 - existingProps.size).coerceAtLeast(0)
            )
            for (match in matches) {
                usedInScene.add(match.uriString)
                usedAcrossScenes.add(match.uriString)
                assignedCount++
                val wordEnterMs = computeSpokenWordEnterDelayMs(match, sc)
                val emptyPropIdx = mutableAssets.indexOfFirst { it.role == AssetRole.PROP_OVERLAY && it.importedUri == null }
                if (emptyPropIdx >= 0) {
                    mutableAssets[emptyPropIdx] = mutableAssets[emptyPropIdx].copy(
                        promptToUser = match.label,
                        importedUri = Uri.parse(match.uriString),
                        mediaKind = match.mediaKind,
                        fromVault = true,
                        skipped = false,
                        enterDelayMs = wordEnterMs
                    )
                } else {
                    mutableAssets.add(
                        com.sarim.smotion.model.AssetRequirement(
                            assetId = "s${sc.id}_prop_${mutableAssets.size}_${match.id.hashCode()}",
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
                    )
                }
            }
            retimeScenePropsSequentially(retimeSceneHeroesRelay(sc.copy(assets = mutableAssets)))
        }
        return updated to assignedCount
    }

    /**
     * v15.9.1 Sequential Multi-Prop Timing & 2-Slot Relay Engine:
     * Syncs all loaded `PROP_OVERLAY` layers in a scene to their exact spoken word timestamps
     * (falling back to even beat distribution across the scene duration), prevents simultaneous
     * overlap collisions, and sets a crisp 2-slot relay `exitAtMs` when a scene has 3+ props so
     * every beat pops cleanly without cluttering the frame.
     */
    fun retimeScenePropsSequentially(scene: SceneBeat, lockedAssetIds: Set<String> = emptySet()): SceneBeat {
        val propIndices = scene.assets.indices.filter { idx ->
            val a = scene.assets[idx]
            a.role == AssetRole.PROP_OVERLAY && a.importedUri != null && !a.skipped
        }.sortedWith(
            compareBy<Int>(
                { extractAssetReqBeatOrderKey(scene.assets[it]) },
                { computeMonotonicWordHit(scene.assets[it], scene, 0)?.first ?: Int.MAX_VALUE },
                { it }
            )
        )
        if (propIndices.size <= 1) {
            if (propIndices.size == 1 && scene.words.isNotEmpty()) {
                val pIdx = propIndices.first()
                val a = scene.assets[pIdx]
                val d = computeSpokenWordEnterDelayMsForSlot(a, scene)
                if (d >= 0L && d != a.enterDelayMs && a.assetId !in lockedAssetIds) {
                    val copy = scene.assets.toMutableList()
                    copy[pIdx] = a.copy(enterDelayMs = d)
                    return scene.copy(assets = copy)
                }
            }
            return scene
        }

        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(1000L)
        val count = propIndices.size
        val speechStartRel = scene.words.firstOrNull()?.let { (it.startMs - scene.startMs).coerceIn(0L, sceneDur / 4) } ?: (sceneDur * 0.06f).toLong()
        val speechEndRel = scene.words.lastOrNull()?.let { (it.endMs - scene.startMs).coerceIn(sceneDur / 2, sceneDur) } ?: (sceneDur * 0.94f).toLong()
        val speechSpan = (speechEndRel - speechStartRel).coerceAtLeast(800L)

        // Pass 1: Find exact monotonic spoken-word hits for each prop in beat order
        var lastWordIdx = -1
        val wordHits = propIndices.map { assetIdx ->
            val asset = scene.assets[assetIdx]
            val hit = computeMonotonicWordHit(asset, scene, minWordIndex = lastWordIdx + 1)
            if (hit != null) {
                lastWordIdx = hit.first
                assetIdx to hit.second
            } else {
                assetIdx to null
            }
        }

        // Pass 2: For any prop without an exact word hit, interpolate cleanly between neighboring
        // word hits (or spread evenly across the real spoken word span [speechStartRel..speechEndRel])
        val resolvedDelays = wordHits.mapIndexed { orderIdx, (assetIdx, hitMs) ->
            val chosen = if (hitMs != null) {
                hitMs
            } else {
                val prevAnchorIdx = (orderIdx - 1 downTo 0).firstOrNull { wordHits[it].second != null }
                val nextAnchorIdx = (orderIdx + 1 until count).firstOrNull { wordHits[it].second != null }
                val startT = if (prevAnchorIdx != null) wordHits[prevAnchorIdx].second!! else speechStartRel
                val endT = if (nextAnchorIdx != null) wordHits[nextAnchorIdx].second!! else speechEndRel
                val spanSteps = ((nextAnchorIdx ?: count) - (prevAnchorIdx ?: -1)).coerceAtLeast(1)
                val stepInSpan = orderIdx - (prevAnchorIdx ?: -1)
                (startT + ((endT - startT) * stepInSpan) / spanSteps)
                    .coerceIn(speechStartRel, (sceneDur - 380L).coerceAtLeast(speechStartRel))
            }
            assetIdx to chosen.coerceIn(0L, (sceneDur - 350L).coerceAtLeast(0L))
        }

        // Pass 3: Keep exact spoken-word entry with a tight 220ms anti-overlap guard so props hit right on the word
        val sortedByTime = resolvedDelays.sortedBy { it.second }
        val minPropGap = 220L
        val finalEnters = mutableMapOf<Int, Long>()
        var prevEnter = -1000L
        for ((assetIdx, t) in sortedByTime) {
            val spaced = if (prevEnter >= 0L && t < prevEnter + minPropGap) {
                (prevEnter + minPropGap).coerceAtMost((sceneDur - 300L).coerceAtLeast(prevEnter + 180L))
            } else t
            finalEnters[assetIdx] = spaced
            prevEnter = spaced
        }

        // v16.2.0 Background Slow-Dissolve Prop Relay:
        // Prop i stays 100% solid for 400ms alongside Prop i+1, then drops into the background
        // and dissolves slowly over 900ms while Prop i+1 shines ABOVE it!
        val orderedAfterSpacing = sortedByTime.map { it.first to (finalEnters[it.first] ?: it.second) }
        val finalExits = mutableMapOf<Int, Long>()
        if (orderedAfterSpacing.size >= 2) {
            for (i in orderedAfterSpacing.indices) {
                val (assetIdx, enterMs) = orderedAfterSpacing[i]
                val exitTarget = if (i + 1 < orderedAfterSpacing.size) {
                    (orderedAfterSpacing[i + 1].second + 400L)
                        .coerceAtLeast(enterMs + 700L)
                        .coerceAtMost(sceneDur)
                } else {
                    -1L
                }
                finalExits[assetIdx] = exitTarget
            }
        }

        val updatedAssets = scene.assets.mapIndexed { idx, a ->
            if (a.assetId in lockedAssetIds) return@mapIndexed a
            val newEnter = finalEnters[idx]
            if (newEnter != null) {
                val newExit = finalExits[idx] ?: a.exitAtMs
                a.copy(enterDelayMs = newEnter, exitAtMs = newExit)
            } else a
        }
        return scene.copy(assets = updatedAssets)
    }

    /**
     * v16.0.3 Monotonic Exact Spoken-Word Matcher:
     * Matches an asset's meaningful tokens against `scene.words` starting from `minWordIndex`
     * (so beat 3 never jumps back to word 1!), snapping RIGHT ON `cw.startMs` (zero early pre-roll).
     * Returns `(matchedWordIndex, relStartMs)` or `null` when no confident word match exists.
     */
    private fun computeMonotonicWordHit(
        asset: com.sarim.smotion.model.AssetRequirement,
        scene: SceneBeat,
        minWordIndex: Int = 0
    ): Pair<Int, Long>? {
        if (scene.words.isEmpty()) return null
        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(800L)
        val uriName = asset.importedUri?.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            .orEmpty()
        // Strip leading scene/beat numbers like s01, prop, 01, hero, 02 while keeping meaningful numbers like 200, 20000
        val rawTokens = "$uriName ${asset.promptToUser}".lowercase()
            .split(Regex("\\s+"))
            .flatMap { tokenizeNarrationWord(it) }
            .filter {
                it.length >= 2 &&
                    it !in stopWords &&
                    !(it.startsWith("s") && it.drop(1).all(Char::isDigit)) &&
                    !it.matches(Regex("^0\\d$")) &&
                    it != "prop" && it != "hero" && it != "subject" && it != "gif" && it != "overlay" && it != "beat"
            }
        if (rawTokens.isEmpty()) return null
        val assetTokens = expandSemanticTokens(rawTokens)

        fun scanRange(startIdx: Int): Pair<Int, Long>? {
            var bestIdx = -1
            var bestScore = 0
            for (wIdx in startIdx.coerceIn(0, scene.words.size) until scene.words.size) {
                val cw = scene.words[wIdx]
                val wParts = tokenizeNarrationWord(cw.word)
                if (wParts.isEmpty()) continue
                val wToks = expandSemanticTokens(wParts)
                var wScore = 0
                for (wp in wParts) {
                    if (wp in rawTokens) wScore += 14
                    else if (wp.length >= 4 && rawTokens.any { rt -> rt.length >= 4 && (wp.startsWith(rt) || rt.startsWith(wp)) }) wScore += 10
                }
                for (wt in wToks) {
                    if (wt in assetTokens) wScore += 6
                }
                if (wScore > bestScore) {
                    bestScore = wScore
                    bestIdx = wIdx
                }
            }
            if (bestIdx >= 0 && bestScore >= 6) {
                val relMs = (scene.words[bestIdx].startMs - scene.startMs)
                    .coerceIn(0L, (sceneDur - 300L).coerceAtLeast(0L))
                return bestIdx to relMs
            }
            return null
        }

        return scanRange(minWordIndex) ?: if (minWordIndex > 0) scanRange(0) else null
    }

    private fun computeExactWordHitDelayMs(asset: com.sarim.smotion.model.AssetRequirement, scene: SceneBeat): Long? {
        return computeMonotonicWordHit(asset, scene, 0)?.second
    }

    /**
     * v13.2.2 Re-syncs an already-assigned scene asset slot to real speech-aligned `scene.words`
     * timestamps (e.g., when the voiceover is generated or imported AFTER the asset ZIP).
     */
    fun computeSpokenWordEnterDelayMsForSlot(asset: com.sarim.smotion.model.AssetRequirement, scene: SceneBeat): Long {
        if (asset.role == AssetRole.BACKGROUND) return -1L
        if (scene.words.isEmpty()) return asset.enterDelayMs
        return computeExactWordHitDelayMs(asset, scene) ?: asset.enterDelayMs
    }

    fun computeSpokenWordEnterDelayMs(asset: VaultAsset, scene: SceneBeat): Long {
        if (asset.role == AssetRole.BACKGROUND) return -1L
        val sceneDur = (scene.endMs - scene.startMs).coerceAtLeast(800L)
        if (scene.words.isEmpty()) {
            return if (asset.role == AssetRole.PROP_OVERLAY) (sceneDur * 0.25f).toLong().coerceAtMost(sceneDur - 400L) else 0L
        }

        val nonSceneTags = asset.tags.filterNot {
            (it.startsWith("s") && it.drop(1).all(Char::isDigit)) ||
                it.startsWith("scene_") ||
                it.matches(Regex("^0\\d$"))
        }.flatMap { tokenizeNarrationWord(it) }
            .filter { it.length >= 2 && it !in stopWords && !it.matches(Regex("^0\\d$")) }
        val labelWords = asset.label.lowercase()
            .replace(Regex("^0*\\d{1,2}\\s+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .flatMap { tokenizeNarrationWord(it) }
            .filter { it.length >= 2 && it !in stopWords && !it.matches(Regex("^0\\d$")) }
        val rawTokens = (nonSceneTags + labelWords).distinct()
        val assetTokens = expandSemanticTokens(rawTokens)

        var bestWordStartMs: Long? = null
        var bestWordScore = 0
        for (cw in scene.words) {
            val wParts = tokenizeNarrationWord(cw.word)
            if (wParts.isEmpty()) continue
            val wToks = expandSemanticTokens(wParts)
            var wScore = 0
            for (wp in wParts) {
                if (wp in rawTokens) wScore += 14
                else if (wp.length >= 4 && rawTokens.any { rt -> rt.length >= 4 && (wp.startsWith(rt) || rt.startsWith(wp)) }) wScore += 10
            }
            for (wt in wToks) {
                if (wt in assetTokens) wScore += 6
            }
            if (wScore > bestWordScore) {
                bestWordScore = wScore
                bestWordStartMs = cw.startMs
            }
        }

        if (bestWordStartMs != null && bestWordScore >= 6) {
            // v16.0.3: Zero early pre-roll — appear RIGHT when the actual spoken word starts!
            val relMs = (bestWordStartMs - scene.startMs).coerceAtLeast(0L)
            return relMs.coerceAtMost((sceneDur - 300L).coerceAtLeast(0L))
        }
        return if (asset.role == AssetRole.PROP_OVERLAY) {
            (sceneDur * 0.25f).toLong().coerceIn(250L, (sceneDur - 350L).coerceAtLeast(250L))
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
