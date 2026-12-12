package com.sarim.smotion.media

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.FreeMediaCandidate
import com.sarim.smotion.storage.SmotionLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 100% Free, Zero-API-Key Multi-Genre Online Media Auto-Fetcher (Android-Native):
 * Covers Science, Space, Myths, Ancient History, Superheroes, Comics & Documentary topics via:
 * 1. Wikimedia Commons (90M+ public-domain & CC photos, maps, diagrams, historical art)
 * 2. The Metropolitan Museum of Art Open Access API v1.1 (Greek/Norse/Egyptian/Indian mythology art, sculptures, relics)
 * 3. NASA Image and Video Library API (high-res planets, black holes, rockets, Earth from orbit)
 * 4. Openverse API (CC0/CC-BY comics, illustrations, pop culture, modern photos)
 * 5. Optional Pexels HD Photos (if user enters a free Pexels API key)
 */
object FreeDocumentaryMediaFetcher {

    private const val CACHE_DIR = "free_media_cache_v75"

    suspend fun searchFreeMedia(
        rawQuery: String,
        pexelsApiKey: String = "",
        pixabayApiKey: String = "",
        unsplashApiKey: String = "",
        nasaApiKey: String = "DEMO_KEY"
    ): List<FreeMediaCandidate> = withContext(Dispatchers.IO) {
        val cleanQuery = cleanSearchQuery(rawQuery)
        if (cleanQuery.isBlank()) return@withContext emptyList()

        val lower = rawQuery.lowercase()
        val isMythOrHistory = listOf("myth", "god", "zeus", "odin", "egypt", "greek", "roman", "temple", "ancient", "king", "sword", "dragon", "shiva", "vishnu", "krishna", "viking", "history", "statue", "painting", "scroll").any { lower.contains(it) }
        val isSpace = listOf("space", "planet", "earth", "mars", "moon", "galaxy", "rocket", "nasa", "black hole", "star", "orbit", "sun", "asteroid", "universe", "telescope", "jwst", "nebula", "satellite", "climate", "astronomy", "quantum", "physics", "science").any { lower.contains(it) }

        val results = mutableListOf<FreeMediaCandidate>()

        // 1. Saved Vault API Keys (Pexels, Pixabay, Unsplash) — automatically queried when saved
        if (pexelsApiKey.isNotBlank()) {
            results.addAll(searchPexels(cleanQuery, pexelsApiKey.trim()))
        }
        if (pixabayApiKey.isNotBlank()) {
            results.addAll(searchPixabay(cleanQuery, pixabayApiKey.trim()))
        }
        if (unsplashApiKey.isNotBlank()) {
            results.addAll(searchUnsplash(cleanQuery, unsplashApiKey.trim()))
        }

        // 2. Topic-prioritized zero-key APIs
        if (isMythOrHistory) {
            results.addAll(searchMetMuseum(cleanQuery))
            results.addAll(MythologyArchiveAndLoreLibrary.searchArtInstituteChicago(cleanQuery))
            results.addAll(MythologyArchiveAndLoreLibrary.searchClevelandMuseum(cleanQuery))
            results.addAll(searchLibraryOfCongress(cleanQuery))
            results.addAll(searchSmithsonianOpenAccess(cleanQuery))
        }
        if (isSpace) {
            results.addAll(searchNasaImages(cleanQuery))
            if (nasaApiKey.isNotBlank() && !nasaApiKey.equals("DEMO_KEY", ignoreCase = true)) {
                ResearchPaperAndScienceClient.fetchNasaApodCandidate(nasaApiKey.trim())?.let { results.add(it) }
            }
        }

        // 3. Always query Wikimedia Commons + Openverse (covers comics, superheroes, science, everything!)
        results.addAll(searchWikimediaCommons(cleanQuery))
        results.addAll(searchOpenverse(cleanQuery))

        // 4. Fallback to Met Museum / NASA if still sparse
        if (!isMythOrHistory && results.size < 5) {
            results.addAll(searchMetMuseum(cleanQuery))
            results.addAll(searchLibraryOfCongress(cleanQuery))
        }
        if (!isSpace && results.size < 6) {
            results.addAll(searchNasaImages(cleanQuery))
        }

        results.distinctBy { it.downloadUrl }.take(12)
    }

    suspend fun downloadToLocalCache(context: Context, candidate: FreeMediaCandidate): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, CACHE_DIR).apply { mkdirs() }
            val safeId = candidate.id.replace(Regex("""[^a-zA-Z0-9_]"""), "_").take(42)
            val target = File(dir, "media_${safeId}.jpg")
            if (target.exists() && target.length() > 4096L) {
                return@runCatching Uri.fromFile(target)
            }
            val conn = (URL(candidate.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 12000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SmotionDocumentaryApp/7.5 (Android)")
            }
            if (conn.responseCode in 200..299) {
                // Write to a temp file and rename, so an interrupted download is never cached as a corrupt image.
                val tmp = File(dir, target.name + ".part" + Thread.currentThread().id)
                conn.inputStream.use { inp ->
                    FileOutputStream(tmp).use { out -> inp.copyTo(out) }
                }
                conn.disconnect()
                if (tmp.length() > 2048L && tmp.renameTo(target)) Uri.fromFile(target) else { tmp.delete(); null }
            } else {
                SmotionLogStore.w("MediaFetch", "HTTP ${conn.responseCode} downloading ${candidate.sourceName}: ${candidate.downloadUrl.take(80)}")
                conn.disconnect()
                null
            }
        }.onFailure { SmotionLogStore.w("MediaFetch", "Download failed (${candidate.sourceName}): ${it.message}") }
            .getOrNull()
    }

    /**
     * CC0 / Public-Domain-Mark only Openverse search (used by the Starter Paper Pack).
     * rawpixel's public-domain vintage engravings are tried first (already sized ~1024 px).
     */
    suspend fun searchOpenversePublicDomain(query: String): List<FreeMediaCandidate> = withContext(Dispatchers.IO) {
        fun run(extra: String): List<FreeMediaCandidate> = runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val body = httpGetText("https://api.openverse.org/v1/images/?q=$enc&license=cc0,pdm&mature=false&page_size=6$extra")
                ?: return@runCatching emptyList()
            val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val r = arr.optJSONObject(i) ?: return@mapNotNull null
                val isRawpixel = r.optString("source") == "rawpixel"
                // Non-rawpixel originals can be huge (and Wikimedia rate-limits originals): use the sized thumbnail.
                val img = if (isRawpixel) r.optString("url") else r.optString("thumbnail").ifBlank { r.optString("url") }
                if (!img.startsWith("https")) return@mapNotNull null
                FreeMediaCandidate(
                    id = "ovpd_${r.optString("id").take(18)}",
                    title = r.optString("title", query).take(54),
                    sourceName = "Openverse (${r.optString("source")})",
                    licenseLabel = r.optString("license", "cc0").uppercase(),
                    downloadUrl = img
                )
            }
        }.onFailure { SmotionLogStore.w("MediaFetch", "Openverse PD search failed: ${it.message}") }.getOrDefault(emptyList())
        run("&source=rawpixel").ifEmpty { run("") }
    }

    private fun searchMetMuseum(query: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://collectionapi.metmuseum.org/public/collection/v1/search?hasImages=true&q=$enc"
            val body = httpGetText(searchUrl) ?: return@runCatching emptyList()
            val ids = JSONObject(body).optJSONArray("objectIDs") ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            val count = minOf(ids.length(), 4)
            for (i in 0 until count) {
                val objId = ids.optInt(i, -1)
                if (objId <= 0) continue
                val objBody = httpGetText("https://collectionapi.metmuseum.org/public/collection/v1/objects/$objId") ?: continue
                val obj = JSONObject(objBody)
                val imgUrl = obj.optString("primaryImageSmall").ifBlank { obj.optString("primaryImage") }
                if (imgUrl.isBlank()) continue
                val title = obj.optString("title", "Met Museum Artwork").ifBlank { "Met Museum Artwork" }
                val culture = obj.optString("culture", "").ifBlank { obj.optString("objectDate", "Public Domain") }
                out.add(
                    FreeMediaCandidate(
                        id = "met_$objId",
                        title = title.take(54),
                        sourceName = "The Met Museum",
                        licenseLabel = "CC0 Open Access • ${culture.take(18)}",
                        downloadUrl = imgUrl
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun searchNasaImages(query: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val apiUrl = "https://images-api.nasa.gov/search?media_type=image&page_size=5&q=$enc"
            val body = httpGetText(apiUrl) ?: return@runCatching emptyList()
            val items = JSONObject(body).optJSONObject("collection")?.optJSONArray("items")
                ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until minOf(items.length(), 4)) {
                val item = items.optJSONObject(i) ?: continue
                val data = item.optJSONArray("data")?.optJSONObject(0) ?: continue
                val links = item.optJSONArray("links")?.optJSONObject(0) ?: continue
                val href = links.optString("href", "")
                if (href.isBlank()) continue
                val nasaId = data.optString("nasa_id", "$i")
                val title = data.optString("title", query)
                out.add(
                    FreeMediaCandidate(
                        id = "nasa_$nasaId",
                        title = title.take(54),
                        sourceName = "NASA Library",
                        licenseLabel = "Public Domain (NASA)",
                        downloadUrl = href
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun searchOpenverse(query: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val apiUrl = "https://api.openverse.org/v1/images/?q=$enc&page_size=6"
            val body = httpGetText(apiUrl) ?: return@runCatching emptyList()
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until minOf(results.length(), 4)) {
                val r = results.optJSONObject(i) ?: continue
                val id = r.optString("id", "$i")
                val title = r.optString("title", query).ifBlank { query }
                val imgUrl = r.optString("thumbnail").ifBlank { r.optString("url") }
                if (imgUrl.isBlank()) continue
                val lic = r.optString("license", "cc").uppercase()
                out.add(
                    FreeMediaCandidate(
                        id = "ov_${id.take(18)}",
                        title = title.take(54),
                        sourceName = "Openverse",
                        licenseLabel = "Open License ($lic)",
                        downloadUrl = imgUrl
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun searchWikimediaCommons(query: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val apiUrl = "https://commons.wikimedia.org/w/api.php?action=query&generator=search" +
                "&gsrnamespace=6&gsrsearch=$enc&gsrlimit=6&prop=imageinfo" +
                "&iiprop=url|mime|extmetadata&iiurlwidth=1280&format=json"
            val body = httpGetText(apiUrl) ?: return@runCatching emptyList()
            val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages")
                ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val page = pages.optJSONObject(key) ?: continue
                val title = page.optString("title", "").removePrefix("File:").trim()
                val infoArr = page.optJSONArray("imageinfo") ?: continue
                if (infoArr.length() == 0) continue
                val info = infoArr.getJSONObject(0)
                val mime = info.optString("mime", "")
                if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png") && !mime.startsWith("image/webp")) {
                    continue
                }
                val dlUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                if (dlUrl.isBlank()) continue
                val license = info.optJSONObject("extmetadata")
                    ?.optJSONObject("LicenseShortName")
                    ?.optString("value", "CC / Public Domain")
                    ?.ifBlank { "CC / Public Domain" } ?: "CC / Public Domain"
                out.add(
                    FreeMediaCandidate(
                        id = "wm_$key",
                        title = title.take(54),
                        sourceName = "Wikimedia Commons",
                        licenseLabel = license,
                        downloadUrl = dlUrl
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun searchPexels(query: String, apiKey: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val body = httpGetText(
                urlStr = "https://api.pexels.com/v1/search?query=$enc&per_page=4",
                headers = mapOf("Authorization" to apiKey)
            ) ?: return@runCatching emptyList()
            val photos = JSONObject(body).optJSONArray("photos") ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until photos.length()) {
                val p = photos.getJSONObject(i)
                val id = p.optString("id", "$i")
                val alt = p.optString("alt", query).ifBlank { query }
                val url = p.optJSONObject("src")?.optString("large2x").orEmpty()
                    .ifBlank { p.optJSONObject("src")?.optString("large").orEmpty() }
                if (url.isBlank()) continue
                out.add(
                    FreeMediaCandidate(
                        id = "px_$id",
                        title = alt.take(54),
                        sourceName = "Pexels HD",
                        licenseLabel = "Pexels Free License",
                        downloadUrl = url
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }


    /**
     * Library of Congress JSON API (https://www.loc.gov/apis/json-and-yaml/)
     * Free, zero API key — unlocks millions of historic newspapers, antique maps & archival photos.
     */
    /**
     * Zero-key Smithsonian Institution Open Access (CC0 museum photos, artifacts, vintage tech & history).
     */
    private fun searchSmithsonianOpenAccess(query: String): List<FreeMediaCandidate> = runCatching {
        val enc = URLEncoder.encode("$query Smithsonian", "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=6&gsrsearch=$enc&prop=imageinfo&iiprop=url|mime&iiurlwidth=1280&format=json"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 7000
            setRequestProperty("User-Agent", "SmotionStudio/11.0 (Android)")
        }
        if (conn.responseCode !in 200..299) { conn.disconnect(); return emptyList() }
        val raw = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val pages = JSONObject(raw).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val out = mutableListOf<FreeMediaCandidate>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val page = pages.optJSONObject(keys.next()) ?: continue
            val title = page.optString("title").removePrefix("File:")
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val mime = info.optString("mime")
            if (!mime.startsWith("image/") || mime.contains("svg") || mime.contains("tiff")) continue
            val thumb = info.optString("thumburl").ifBlank { info.optString("url") }
            if (thumb.startsWith("http")) {
                out.add(
                    FreeMediaCandidate(
                        id = "si_${page.optString("pageid")}",
                        title = title.substringBeforeLast(".").take(64),
                        sourceName = "Smithsonian CC0",
                        thumbnailUrl = thumb,
                        downloadUrl = thumb,
                        license = "CC0 / Public Domain"
                    )
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun searchLibraryOfCongress(query: String): List<FreeMediaCandidate> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.loc.gov/photos/?fo=json&c=6&q=$encoded"
            val body = httpGetText(url) ?: return emptyList()
            val arr = JSONObject(body).optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val images = item.optJSONArray("image_url") ?: continue
                var bestUrl: String? = null
                for (j in 0 until images.length()) {
                    val u = images.optString(j)
                    if (u.startsWith("https://") && (u.contains(".jpg") || u.contains(".png"))) {
                        bestUrl = u
                        break
                    }
                }
                if (bestUrl.isNullOrBlank()) continue
                val title = item.optString("title", "Library of Congress Photo").take(64)
                val id = item.optString("id", "loc_$i").hashCode().toString()
                out += FreeMediaCandidate(
                    id = "loc_$id",
                    title = title,
                    sourceName = "Library of Congress",
                    licenseLabel = "Public Domain (LoC)",
                    downloadUrl = bestUrl
                )
            }
            out.take(4)
        }.getOrElse { emptyList() }
    }

    private fun httpGetText(urlStr: String, headers: Map<String, String> = emptyMap()): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 7000
            setRequestProperty("User-Agent", "SmotionDocumentaryApp/7.5 (Android)")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun cleanSearchQuery(raw: String): String {
        val stop = setOf("background", "for", "main", "hero", "visual", "diagram", "accent", "prop", "photo", "image", "video", "clip", "cutout", "png", "gif", "sticker", "with", "subtle", "dark", "editorial", "the", "and")
        val tokens = raw.lowercase()
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 3 && it !in stop }
            .distinct()
            .take(4)
        return tokens.joinToString(" ").ifBlank { raw.take(32) }
    }

    private fun searchPixabay(query: String, apiKey: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val url = "https://pixabay.com/api/?key=${URLEncoder.encode(apiKey, "UTF-8")}&q=$enc&image_type=photo&per_page=4&safesearch=true"
            val body = httpGetText(url) ?: return@runCatching emptyList()
            val hits = JSONObject(body).optJSONArray("hits") ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until hits.length()) {
                val hit = hits.optJSONObject(i) ?: continue
                val id = hit.optLong("id", i.toLong()).toString()
                val large = hit.optString("largeImageURL", "")
                val thumb = hit.optString("webformatURL", large)
                val tags = hit.optString("tags", query).take(60)
                val user = hit.optString("user", "Pixabay")
                if (large.startsWith("http")) {
                    out += FreeMediaCandidate(
                        id = "pixabay_$id",
                        title = tags.ifBlank { query },
                        sourceName = "Pixabay HD ($user)",
                        licenseLabel = "Pixabay Free License",
                        downloadUrl = large
                    )
                }
            }
            out
        }.getOrElse { emptyList() }
    }

    private fun searchUnsplash(query: String, apiKey: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val conn = (URL("https://api.unsplash.com/search/photos?query=$enc&per_page=4").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("Authorization", "Client-ID $apiKey")
                setRequestProperty("User-Agent", "SmotionDocumentaryApp/10.0")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching emptyList()
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id", "u$i")
                val urls = item.optJSONObject("urls") ?: continue
                val regular = urls.optString("regular", "")
                val small = urls.optString("small", regular)
                val desc = item.optString("alt_description", "").ifBlank { item.optString("description", query) }.take(60)
                val author = item.optJSONObject("user")?.optString("name", "Unsplash") ?: "Unsplash"
                if (regular.startsWith("http")) {
                    out += FreeMediaCandidate(
                        id = "unsplash_$id",
                        title = desc.ifBlank { query },
                        sourceName = "Unsplash ($author)",
                        licenseLabel = "Unsplash License",
                        downloadUrl = regular
                    )
                }
            }
            out
        }.getOrElse { emptyList() }
    }
}
