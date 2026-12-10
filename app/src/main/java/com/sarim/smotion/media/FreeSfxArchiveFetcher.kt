package com.sarim.smotion.media

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Free, zero-API-key CC0 / Public-Domain Sound Effects & Vintage Audio fetcher
 * powered by Internet Archive (https://archive.org/advancedsearch.php).
 * Downloads real documentary SFX (thunder, crowd, swords, radio static, vinyl, footsteps)
 * directly to local Android storage so they can be reused offline in the Asset Vault.
 */
object FreeSfxArchiveFetcher {

    data class SfxCandidate(
        val id: String,
        val title: String,
        val source: String,
        val downloadUrl: String,
        val fileExtension: String,
        val license: String
    )

    suspend fun searchFreeSfx(
        query: String,
        freesoundApiKey: String = ""
    ): List<SfxCandidate> = withContext(Dispatchers.IO) {
        val clean = query.trim().ifBlank { "thunder" }
        val encoded = URLEncoder.encode("mediatype:(audio) AND (subject:(\"sound effects\") OR title:(\"sound effect\") OR title:(sfx)) AND ($clean)", "UTF-8")
        val searchUrl = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=licenseurl&rows=8&page=1&output=json"

        val results = mutableListOf<SfxCandidate>()
        results.addAll(searchDinoctorCc0Sounds(clean))
        if (freesoundApiKey.isNotBlank()) {
            results.addAll(searchFreesound(clean, freesoundApiKey.trim()))
        }
        runCatching {
            val json = httpGetText(searchUrl) ?: return@runCatching
            val docs = JSONObject(json).optJSONObject("response")?.optJSONArray("docs") ?: return@runCatching
            for (i in 0 until docs.length()) {
                if (results.size >= 6) break
                val doc = docs.optJSONObject(i) ?: continue
                val identifier = doc.optString("identifier").trim()
                if (identifier.isBlank()) continue
                val title = doc.optString("title", identifier).take(54)
                val metaJson = httpGetText("https://archive.org/metadata/$identifier/files") ?: continue
                val filesArr = JSONObject(metaJson).optJSONArray("result") ?: continue
                for (j in 0 until filesArr.length()) {
                    val fileObj = filesArr.optJSONObject(j) ?: continue
                    val name = fileObj.optString("name")
                    val lower = name.lowercase()
                    val sizeBytes = fileObj.optString("size").toLongOrNull() ?: 0L
                    if ((lower.endsWith(".mp3") || lower.endsWith(".ogg") || lower.endsWith(".wav")) && sizeBytes in 4_000L..6_000_000L) {
                        val ext = lower.substringAfterLast('.', "mp3")
                        val safeName = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
                        results += SfxCandidate(
                            id = "${identifier}_$j",
                            title = "$title (${name.substringBeforeLast('.').take(24)})",
                            source = "Internet Archive CC0",
                            downloadUrl = "https://archive.org/download/$identifier/$safeName",
                            fileExtension = ext,
                            license = "Public Domain / CC0"
                        )
                        break
                    }
                }
            }
        }
        results
    }

    suspend fun downloadSfxToVaultFile(context: Context, candidate: SfxCandidate): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "smotion_vault_sfx").apply { mkdirs() }
            val safeId = candidate.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)
            val outFile = File(dir, "sfx_${safeId}.${candidate.fileExtension}")
            val conn = (URL(candidate.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/9.0")
            }
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            if (outFile.exists() && outFile.length() > 1024L) Uri.fromFile(outFile) else null
        }.getOrNull()
    }

    private fun httpGetText(urlStr: String): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 9000
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/9.0")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        }.getOrNull()
    }

    private fun searchFreesound(query: String, apiKey: String): List<SfxCandidate> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val url = "https://freesound.org/apiv2/search/text/?query=$enc&fields=id,name,previews,license&page_size=5"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6500
                readTimeout = 9000
                setRequestProperty("Authorization", "Token $apiKey")
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/10.0")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching emptyList()
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            val out = mutableListOf<SfxCandidate>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", i.toLong()).toString()
                val name = obj.optString("name", query).take(54)
                val previews = obj.optJSONObject("previews") ?: continue
                val mp3 = previews.optString("preview-hq-mp3", "").ifBlank { previews.optString("preview-lq-mp3", "") }
                if (mp3.startsWith("http")) {
                    out += SfxCandidate(
                        id = "fs_$id",
                        title = name,
                        source = "Freesound HQ",
                        downloadUrl = mp3,
                        fileExtension = "mp3",
                        license = obj.optString("license", "Creative Commons").take(36)
                    )
                }
            }
            out
        }.getOrElse { emptyList() }
    }

    private var cachedDinoctorPaths: List<String>? = null

    /** Searches Dinoctor's public CC0 sound effects repository (151 soft documentary SFX). */
    private fun searchDinoctorCc0Sounds(query: String): List<SfxCandidate> = runCatching {
        val paths = cachedDinoctorPaths ?: run {
            val treeJson = httpGetText("https://api.github.com/repos/Dinoctor/dinoctor-sounds/git/trees/main?recursive=1")
                ?: return emptyList()
            val arr = JSONObject(treeJson).optJSONArray("tree") ?: return emptyList()
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val path = item.optString("path", "")
                if (path.endsWith(".wav", true) || path.endsWith(".mp3", true) || path.endsWith(".ogg", true)) {
                    list += path
                }
            }
            cachedDinoctorPaths = list
            list
        }
        val tokens = query.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        val matched = if (tokens.isEmpty()) paths.take(8) else paths.filter { path ->
            val lp = path.lowercase()
            tokens.any { lp.contains(it) }
        }.ifEmpty { paths.take(6) }.take(8)
        matched.mapIndexed { idx, path ->
            val ext = path.substringAfterLast('.', "wav").lowercase()
            val cleanName = path.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
            SfxCandidate(
                id = "dinoctor_$idx",
                title = "Dinoctor CC0: $cleanName",
                source = "Dinoctor CC0 Sounds",
                downloadUrl = "https://raw.githubusercontent.com/Dinoctor/dinoctor-sounds/main/${path.replace(" ", "%20")}",
                fileExtension = ext,
                license = "CC0 Public Domain"
            )
        }
    }.getOrDefault(emptyList())
}
