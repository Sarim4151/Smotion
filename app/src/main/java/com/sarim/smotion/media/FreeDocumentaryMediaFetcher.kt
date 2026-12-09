package com.sarim.smotion.media

import android.content.Context
import android.net.Uri
import com.sarim.smotion.model.FreeMediaCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Zero-API-Key Free Documentary Media Auto-Fetcher:
 * - Searches Wikimedia Commons (90M+ public-domain & CC images: NASA, history, science diagrams)
 * - Searches Internet Archive public-domain imagery
 * - Optionally queries Pexels Photos API if the user adds a free Pexels API key
 * - Downloads & caches selected media locally so exported videos work 100% offline.
 */
object FreeDocumentaryMediaFetcher {

    private const val CACHE_DIR = "free_media_cache_v6"

    suspend fun searchFreeMedia(
        rawQuery: String,
        pexelsApiKey: String = ""
    ): List<FreeMediaCandidate> = withContext(Dispatchers.IO) {
        val cleanQuery = cleanSearchQuery(rawQuery)
        if (cleanQuery.isBlank()) return@withContext emptyList()

        val results = mutableListOf<FreeMediaCandidate>()
        // 1. Optional Pexels HD Photos if user supplied a free API key
        if (pexelsApiKey.isNotBlank()) {
            results.addAll(searchPexels(cleanQuery, pexelsApiKey.trim()))
        }
        // 2. Zero-API-Key Wikimedia Commons (best for science, NASA, history, maps)
        results.addAll(searchWikimediaCommons(cleanQuery))
        // 3. Zero-API-Key Internet Archive fallback
        if (results.size < 4) {
            results.addAll(searchInternetArchive(cleanQuery))
        }
        results.distinctBy { it.downloadUrl }.take(8)
    }

    suspend fun downloadToLocalCache(context: Context, candidate: FreeMediaCandidate): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, CACHE_DIR).apply { mkdirs() }
            val safeId = candidate.id.replace(Regex("""[^a-zA-Z0-9_]"""), "_").take(40)
            val target = File(dir, "media_${safeId}.jpg")
            if (target.exists() && target.length() > 4096L) {
                return@runCatching Uri.fromFile(target)
            }
            val conn = (URL(candidate.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 10000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SmotionDocumentaryApp/6.0 (Android)")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { inp ->
                    FileOutputStream(target).use { out -> inp.copyTo(out) }
                }
                conn.disconnect()
                if (target.length() > 2048L) Uri.fromFile(target) else null
            } else {
                conn.disconnect()
                null
            }
        }.getOrNull()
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

    private fun searchInternetArchive(query: String): List<FreeMediaCandidate> {
        return runCatching {
            val enc = URLEncoder.encode("($query) AND mediatype:image", "UTF-8")
            val apiUrl = "https://archive.org/advancedsearch.php?q=$enc&fl[]=identifier&fl[]=title&rows=4&output=json"
            val body = httpGetText(apiUrl) ?: return@runCatching emptyList()
            val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs")
                ?: return@runCatching emptyList()
            val out = mutableListOf<FreeMediaCandidate>()
            for (i in 0 until docs.length()) {
                val d = docs.getJSONObject(i)
                val id = d.optString("identifier", "")
                if (id.isBlank()) continue
                val title = d.optString("title", id)
                out.add(
                    FreeMediaCandidate(
                        id = "ia_$id",
                        title = title.take(54),
                        sourceName = "Internet Archive",
                        licenseLabel = "Public Domain / Archive",
                        downloadUrl = "https://archive.org/services/img/$id"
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

    private fun httpGetText(urlStr: String, headers: Map<String, String> = emptyMap()): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 7000
            setRequestProperty("User-Agent", "SmotionDocumentaryApp/6.0 (Android)")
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
}
