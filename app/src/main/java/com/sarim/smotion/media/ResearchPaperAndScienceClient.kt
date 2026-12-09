package com.sarim.smotion.media

import com.sarim.smotion.model.FreeMediaCandidate
import com.sarim.smotion.model.SceneBeat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * v9.3 100% Free, Keyless Science, Research Paper & Documentary Data Client:
 * - OpenAlex API (250M+ scholarly papers, citations, DOIs, journals — no key)
 * - arXiv API (physics, space, math, AI preprints — no key)
 * - PubMed E-utilities API (35M+ biomedical & psychology papers — no key)
 * - NASA Image & Video Library API (public-domain space & Earth imagery — no key)
 * - World Bank Indicators API v2 (16,000+ global 50-year datasets — no key)
 * - Wikimedia REST API (verified scientist & historical figure bio dossiers — no key)
 */
object ResearchPaperAndScienceClient {

    enum class PaperRepo(val label: String) {
        OPENALEX("OpenAlex (All Science)"),
        ARXIV("arXiv (Physics / AI)"),
        PUBMED("PubMed (Bio / Med)")
    }

    data class ResearchPaperResult(
        val id: String,
        val title: String,
        val authors: String,
        val year: String,
        val journal: String,
        val citationCount: Int,
        val doi: String,
        val abstractSnippet: String,
        val sourceRepo: String
    ) {
        fun shortCitation(): String {
            val lead = authors.substringBefore(",").trim().ifBlank { "Research Team" }
            val jPart = if (journal.isNotBlank()) ", $journal" else ""
            val doiPart = if (doi.isNotBlank()) " • $doi" else ""
            return "$lead et al. ($year)$jPart$doiPart"
        }
    }

    data class WorldBankIndicatorPreset(
        val code: String,
        val label: String,
        val unitSuffix: String
    )

    val WORLD_BANK_PRESETS = listOf(
        WorldBankIndicatorPreset("NY.GDP.MKTP.CD", "GDP (USD)", ""),
        WorldBankIndicatorPreset("SP.POP.TOTL", "Population", ""),
        WorldBankIndicatorPreset("SP.DYN.LE00.IN", "Life Expectancy (Yrs)", "y"),
        WorldBankIndicatorPreset("IT.NET.USER.ZS", "Internet Users (%)", "%"),
        WorldBankIndicatorPreset("EG.FEC.RNEW.ZS", "Renewable Energy (%)", "%"),
        WorldBankIndicatorPreset("EN.ATM.CO2E.PC", "CO2 Tons / Capita", "t")
    )

    data class WorldBankSeries(
        val countryCode: String,
        val indicatorLabel: String,
        val points: List<Pair<String, Double>>
    ) {
        fun toChartDataSpec(): String = points.joinToString("\n") { (yr, v) ->
            val clean = when {
                v >= 1_000_000_000_000.0 -> String.format("%.2f", v / 1_000_000_000_000.0)
                v >= 1_000_000_000.0 -> String.format("%.2f", v / 1_000_000_000.0)
                v >= 1_000_000.0 -> String.format("%.2f", v / 1_000_000.0)
                else -> String.format("%.2f", v)
            }
            "$yr: $clean"
        }
    }

    data class SubjectBioDossier(
        val name: String,
        val credential: String,
        val summary: String,
        val thumbnailUrl: String?,
        val sourceUrl: String
    )

    private fun httpGetText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 11000
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/9.3 (Android; Educational)")
                setRequestProperty("Accept", "application/json, application/xml, text/xml, */*")
            }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun searchResearchPapers(
        query: String,
        repo: PaperRepo = PaperRepo.OPENALEX
    ): List<ResearchPaperResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        when (repo) {
            PaperRepo.OPENALEX -> searchOpenAlex(clean)
            PaperRepo.ARXIV -> searchArxiv(clean)
            PaperRepo.PUBMED -> searchPubMed(clean)
        }
    }

    private fun searchOpenAlex(query: String): List<ResearchPaperResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val raw = httpGetText("https://api.openalex.org/works?search=$q&per-page=6&sort=cited_by_count:desc")
            ?: return emptyList()
        val out = mutableListOf<ResearchPaperResult>()
        try {
            val results = JSONObject(raw).optJSONArray("results") ?: return emptyList()
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val title = item.optString("title", "").trim()
                if (title.isBlank()) continue
                val year = item.optInt("publication_year", 0).let { if (it > 0) it.toString() else "N/A" }
                val cited = item.optInt("cited_by_count", 0)
                val doi = item.optString("doi", "").replace("https://doi.org/", "").trim()
                val journal = item.optJSONObject("primary_location")
                    ?.optJSONObject("source")
                    ?.optString("display_name", "")
                    .orEmpty()
                val authorsArr = item.optJSONArray("authorships")
                val authorNames = mutableListOf<String>()
                if (authorsArr != null) {
                    for (a in 0 until minOf(3, authorsArr.length())) {
                        val nm = authorsArr.optJSONObject(a)
                            ?.optJSONObject("author")
                            ?.optString("display_name", "")
                            .orEmpty()
                        if (nm.isNotBlank()) authorNames += nm
                    }
                }
                val abstractText = reconstructOpenAlexAbstract(item.optJSONObject("abstract_inverted_index"))
                out += ResearchPaperResult(
                    id = item.optString("id", "oa_$i"),
                    title = title,
                    authors = authorNames.joinToString(", ").ifBlank { "OpenAlex Authors" },
                    year = year,
                    journal = journal.ifBlank { "Peer-Reviewed Journal" },
                    citationCount = cited,
                    doi = doi,
                    abstractSnippet = abstractText.ifBlank { title },
                    sourceRepo = "OpenAlex"
                )
            }
        } catch (_: Throwable) {
        }
        return out
    }

    private fun reconstructOpenAlexAbstract(inv: JSONObject?): String {
        if (inv == null) return ""
        val pairs = mutableListOf<Pair<Int, String>>()
        val keys = inv.keys()
        while (keys.hasNext()) {
            val word = keys.next()
            val posArr = inv.optJSONArray(word) ?: continue
            for (j in 0 until posArr.length()) {
                val pos = posArr.optInt(j, -1)
                if (pos in 0..80) pairs += (pos to word)
            }
        }
        return pairs.sortedBy { it.first }.joinToString(" ") { it.second }.take(320)
    }

    private fun searchArxiv(query: String): List<ResearchPaperResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val xml = httpGetText("https://export.arxiv.org/api/query?search_query=all:$q&start=0&max_results=6")
            ?: return emptyList()
        val out = mutableListOf<ResearchPaperResult>()
        val entryRegex = Regex("<entry>(.*?)</entry>", setOf(RegexOption.DOT_MATCHES_ALL))
        val tagRegex = { tag: String -> Regex("<$tag[^>]*>(.*?)</$tag>", setOf(RegexOption.DOT_MATCHES_ALL)) }

        entryRegex.findAll(xml).forEachIndexed { idx, m ->
            val block = m.groupValues[1]
            val title = tagRegex("title").find(block)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            val summary = tagRegex("summary").find(block)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            val published = tagRegex("published").find(block)?.groupValues?.get(1)?.take(4).orEmpty()
            val idUrl = tagRegex("id").find(block)?.groupValues?.get(1)?.trim().orEmpty()
            val authors = tagRegex("name").findAll(block).map { it.groupValues[1].trim() }.take(3).toList()
            if (title.isNotBlank()) {
                out += ResearchPaperResult(
                    id = idUrl.ifBlank { "arxiv_$idx" },
                    title = title,
                    authors = authors.joinToString(", ").ifBlank { "arXiv Authors" },
                    year = published.ifBlank { "2026" },
                    journal = "arXiv Preprint",
                    citationCount = 0,
                    doi = idUrl.substringAfterLast("/"),
                    abstractSnippet = summary.take(320),
                    sourceRepo = "arXiv"
                )
            }
        }
        return out
    }

    private fun searchPubMed(query: String): List<ResearchPaperResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val searchRaw = httpGetText("https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi?db=pubmed&term=$q&retmax=6&retmode=json")
            ?: return emptyList()
        val out = mutableListOf<ResearchPaperResult>()
        try {
            val idList = JSONObject(searchRaw).optJSONObject("esearchresult")?.optJSONArray("idlist")
                ?: return emptyList()
            val ids = (0 until idList.length()).mapNotNull { idList.optString(it).takeIf { s -> s.isNotBlank() } }
            if (ids.isEmpty()) return emptyList()
            val sumRaw = httpGetText("https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esummary.fcgi?db=pubmed&id=${ids.joinToString(",")}&retmode=json")
                ?: return emptyList()
            val resObj = JSONObject(sumRaw).optJSONObject("result") ?: return emptyList()
            for (pmid in ids) {
                val p = resObj.optJSONObject(pmid) ?: continue
                val title = p.optString("title", "").trim()
                if (title.isBlank()) continue
                val pubDate = p.optString("pubdate", "").take(4).ifBlank { "N/A" }
                val journal = p.optString("fulljournalname", "PubMed Journal")
                val authArr = p.optJSONArray("authors")
                val names = mutableListOf<String>()
                if (authArr != null) {
                    for (a in 0 until minOf(3, authArr.length())) {
                        val nm = authArr.optJSONObject(a)?.optString("name", "").orEmpty()
                        if (nm.isNotBlank()) names += nm
                    }
                }
                out += ResearchPaperResult(
                    id = "PMID:$pmid",
                    title = title,
                    authors = names.joinToString(", ").ifBlank { "PubMed Authors" },
                    year = pubDate,
                    journal = journal,
                    citationCount = 0,
                    doi = "PMID:$pmid",
                    abstractSnippet = "$title ($journal, $pubDate)",
                    sourceRepo = "PubMed"
                )
            }
        } catch (_: Throwable) {
        }
        return out
    }

    /**
     * NASA Image & Video Library API (100% public domain, no API key required).
     */
    suspend fun searchNasaScienceMedia(query: String, limit: Int = 5): List<FreeMediaCandidate> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        if (q.isBlank()) return@withContext emptyList()
        val raw = httpGetText("https://images-api.nasa.gov/search?q=$q&media_type=image")
            ?: return@withContext emptyList()
        val out = mutableListOf<FreeMediaCandidate>()
        try {
            val items = JSONObject(raw).optJSONObject("collection")?.optJSONArray("items") ?: return@withContext emptyList()
            for (i in 0 until minOf(limit, items.length())) {
                val item = items.optJSONObject(i) ?: continue
                val data = item.optJSONArray("data")?.optJSONObject(0) ?: continue
                val links = item.optJSONArray("links") ?: continue
                var imgUrl = ""
                for (l in 0 until links.length()) {
                    val lk = links.optJSONObject(l) ?: continue
                    if (lk.optString("render") == "image" || lk.optString("href").endsWith(".jpg", true)) {
                        imgUrl = lk.optString("href", "")
                        break
                    }
                }
                val title = data.optString("title", "NASA Science Archive").trim()
                val nasaId = data.optString("nasa_id", "nasa_$i")
                if (imgUrl.isNotBlank()) {
                    out += FreeMediaCandidate(
                        id = "nasa_$nasaId",
                        title = title,
                        sourceName = "NASA Image Library",
                        licenseLabel = "Public Domain (NASA)",
                        downloadUrl = imgUrl
                    )
                }
            }
        } catch (_: Throwable) {
        }
        out
    }

    /**
     * World Bank Open Data API v2 (100% free, no key) -> ready for animated line/bar charts.
     */
    suspend fun fetchWorldBankSeries(
        countryCode: String,
        preset: WorldBankIndicatorPreset
    ): WorldBankSeries? = withContext(Dispatchers.IO) {
        val iso = countryCode.trim().uppercase().ifBlank { "WLD" }
        val raw = httpGetText("https://api.worldbank.org/v2/country/$iso/indicator/${preset.code}?format=json&per_page=15&mrv=8")
            ?: return@withContext null
        try {
            val arr = JSONArray(raw)
            if (arr.length() < 2) return@withContext null
            val rows = arr.optJSONArray(1) ?: return@withContext null
            val pts = mutableListOf<Pair<String, Double>>()
            for (i in 0 until rows.length()) {
                val obj = rows.optJSONObject(i) ?: continue
                val yr = obj.optString("date", "").trim()
                if (!obj.isNull("value") && yr.isNotBlank()) {
                    pts += (yr to obj.optDouble("value", 0.0))
                }
            }
            if (pts.isEmpty()) return@withContext null
            WorldBankSeries(
                countryCode = iso,
                indicatorLabel = "${preset.label} ($iso)",
                points = pts.sortedBy { it.first }
            )
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Wikimedia REST API v1 (100% free, no key) -> Scientist / Historical Figure Bio Dossier.
     */
    suspend fun fetchWikipediaDossier(query: String): SubjectBioDossier? = withContext(Dispatchers.IO) {
        val clean = query.trim().replace(" ", "_")
        if (clean.isBlank()) return@withContext null
        val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "_")
        val raw = httpGetText("https://en.wikipedia.org/api/rest_v1/page/summary/$encoded")
            ?: return@withContext null
        try {
            val obj = JSONObject(raw)
            val title = obj.optString("title", query).trim()
            val desc = obj.optString("description", "Notable Subject").trim()
            val extract = obj.optString("extract", "").trim().take(220)
            val thumb = obj.optJSONObject("originalimage")?.optString("source")
                ?: obj.optJSONObject("thumbnail")?.optString("source")
            val pageUrl = obj.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page")
                ?: "https://en.wikipedia.org/wiki/$encoded"
            SubjectBioDossier(
                name = title,
                credential = desc.replaceFirstChar { it.uppercase() },
                summary = extract,
                thumbnailUrl = thumb?.takeIf { it.isNotBlank() },
                sourceUrl = pageUrl
            )
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Generates a 3-Act WHAT / IF / WHY documentary script draft from a real research paper.
     */
    fun buildThreeActScriptFromPaper(paper: ResearchPaperResult): String {
        val shortCite = paper.shortCitation()
        val absClean = paper.abstractSnippet.replace(Regex("\\s+"), " ").trim()
        return buildString {
            appendLine("ACT I — WHAT: A landmark study titled \"${paper.title}\" published in ${paper.journal} (${paper.year}) challenged what we thought we knew.")
            appendLine("Researchers ${paper.authors} investigated a critical question that has been cited ${paper.citationCount} times across the scientific community.")
            appendLine("ACT II — IF: What if the mechanism uncovered in this study scales further than anyone expected? $absClean")
            appendLine("When you compare the original hypothesis against the peer-reviewed evidence, the pattern becomes impossible to ignore.")
            appendLine("ACT III — WHY: Why does this discovery matter today? Because understanding these findings reshapes how we look at the real world.")
            appendLine("Source: $shortCite")
        }.trim()
    }

    /**
     * Collects all unique research citations across scenes into a YouTube description block.
     */
    fun formatYouTubeBibliography(scenes: List<SceneBeat>): String {
        val unique = scenes.map { it.sourceCitation.trim() }.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return "SOURCES & RESEARCH:\n• No citations added yet — attach a research paper or World Bank dataset in Stage 2."
        return buildString {
            appendLine("SOURCES & RESEARCH PAPERS:")
            unique.forEachIndexed { idx, cite ->
                appendLine("${idx + 1}. $cite")
            }
        }.trim()
    }

    /**
     * Fetches NASA Astronomy Picture of the Day using the user's saved NASA API key (or DEMO_KEY).
     */
    fun fetchNasaApodCandidate(nasaApiKey: String = "DEMO_KEY"): FreeMediaCandidate? {
        return runCatching {
            val cleanKey = nasaApiKey.trim().ifBlank { "DEMO_KEY" }
            val url = "https://api.nasa.gov/planetary/apod?api_key=${URLEncoder.encode(cleanKey, "UTF-8")}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/10.0")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val obj = JSONObject(body)
            if (obj.optString("media_type") != "image") return@runCatching null
            val hd = obj.optString("hdurl", "").ifBlank { obj.optString("url", "") }
            val thumb = obj.optString("url", hd)
            val title = obj.optString("title", "NASA APOD").take(64)
            if (!hd.startsWith("http")) return@runCatching null
            FreeMediaCandidate(
                id = "nasa_apod_${obj.optString("date", "today")}",
                title = title,
                source = "NASA APOD",
                thumbnailUrl = thumb,
                downloadUrl = hd,
                attribution = "NASA APOD (${obj.optString("date", "")})"
            )
        }.getOrNull()
    }
}
