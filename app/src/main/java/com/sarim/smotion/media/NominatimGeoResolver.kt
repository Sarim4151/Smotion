package com.sarim.smotion.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Free, zero-API-key geocoder for Johnny Harris-style animated flight paths & map pins.
 * Uses a built-in 45+ world/mythic hub offline table first for instant rendering,
 * and falls back to OpenStreetMap Nominatim (https://nominatim.openstreetmap.org/) online.
 */
object NominatimGeoResolver {

    data class GeoPin(
        val name: String,
        val lat: Float,
        val lon: Float
    )

    private val dynamicCache = ConcurrentHashMap<String, GeoPin>()

    private val offlineCities: Map<String, GeoPin> = mapOf(
        "athens" to GeoPin("Athens", 37.98f, 23.73f),
        "sparta" to GeoPin("Sparta", 37.07f, 22.43f),
        "troy" to GeoPin("Troy", 39.96f, 26.24f),
        "rome" to GeoPin("Rome", 41.90f, 12.50f),
        "cairo" to GeoPin("Cairo", 30.04f, 31.24f),
        "egypt" to GeoPin("Egypt", 26.82f, 30.80f),
        "alexandria" to GeoPin("Alexandria", 31.20f, 29.92f),
        "giza" to GeoPin("Giza", 29.98f, 31.13f),
        "jerusalem" to GeoPin("Jerusalem", 31.77f, 35.21f),
        "baghdad" to GeoPin("Baghdad", 33.31f, 44.37f),
        "babylon" to GeoPin("Babylon", 32.54f, 44.42f),
        "istanbul" to GeoPin("Istanbul", 41.01f, 28.98f),
        "london" to GeoPin("London", 51.51f, -0.13f),
        "paris" to GeoPin("Paris", 48.86f, 2.35f),
        "berlin" to GeoPin("Berlin", 52.52f, 13.40f),
        "madrid" to GeoPin("Madrid", 40.42f, -3.70f),
        "moscow" to GeoPin("Moscow", 55.76f, 37.62f),
        "kyiv" to GeoPin("Kyiv", 50.45f, 30.52f),
        "new york" to GeoPin("New York", 40.71f, -74.01f),
        "nyc" to GeoPin("New York", 40.71f, -74.01f),
        "washington" to GeoPin("Washington", 38.91f, -77.04f),
        "los angeles" to GeoPin("Los Angeles", 34.05f, -118.24f),
        "san francisco" to GeoPin("San Francisco", 37.77f, -122.42f),
        "chicago" to GeoPin("Chicago", 41.88f, -87.63f),
        "toronto" to GeoPin("Toronto", 43.65f, -79.38f),
        "mexico city" to GeoPin("Mexico City", 19.43f, -99.13f),
        "rio" to GeoPin("Rio", -22.91f, -43.17f),
        "sao paulo" to GeoPin("Sao Paulo", -23.55f, -46.63f),
        "buenos aires" to GeoPin("Buenos Aires", -34.60f, -58.38f),
        "delhi" to GeoPin("Delhi", 28.61f, 77.21f),
        "new delhi" to GeoPin("New Delhi", 28.61f, 77.21f),
        "mumbai" to GeoPin("Mumbai", 19.08f, 72.88f),
        "lucknow" to GeoPin("Lucknow", 26.85f, 80.95f),
        "bengaluru" to GeoPin("Bengaluru", 12.97f, 77.59f),
        "india" to GeoPin("India", 22.59f, 78.96f),
        "dubai" to GeoPin("Dubai", 25.20f, 55.27f),
        "riyadh" to GeoPin("Riyadh", 24.71f, 46.68f),
        "beijing" to GeoPin("Beijing", 39.90f, 116.41f),
        "shanghai" to GeoPin("Shanghai", 31.23f, 121.47f),
        "china" to GeoPin("China", 35.86f, 104.20f),
        "tokyo" to GeoPin("Tokyo", 35.68f, 139.65f),
        "japan" to GeoPin("Japan", 36.20f, 138.25f),
        "seoul" to GeoPin("Seoul", 37.57f, 126.98f),
        "singapore" to GeoPin("Singapore", 1.35f, 103.82f),
        "sydney" to GeoPin("Sydney", -33.87f, 151.21f),
        "cape town" to GeoPin("Cape Town", -33.92f, 18.42f),
        "nairobi" to GeoPin("Nairobi", -1.29f, 36.82f),
        "atlantis" to GeoPin("Atlantis", 31.50f, -24.00f),
        "olympus" to GeoPin("Mt. Olympus", 40.09f, 22.36f),
        "gotham" to GeoPin("New York", 40.71f, -74.01f),
        "usa" to GeoPin("USA", 39.83f, -98.58f),
        "europe" to GeoPin("Europe", 50.11f, 10.45f),
        "uk" to GeoPin("UK", 54.00f, -2.50f),
        "russia" to GeoPin("Russia", 61.52f, 105.32f),
        "greece" to GeoPin("Greece", 39.07f, 21.82f)
    )

    /**
     * Synchronous lookup from offline cache or previously resolved Nominatim results.
     * Safe to call directly inside Canvas drawFrame().
     */
    fun resolveRouteSync(calloutText: String): Pair<GeoPin, GeoPin> {
        val parts = splitRouteLabel(calloutText)
        val from = lookupCached(parts.first) ?: GeoPin(parts.first.ifBlank { "Athens" }, 37.98f, 23.73f)
        val to = lookupCached(parts.second) ?: GeoPin(parts.second.ifBlank { "Cairo" }, 30.04f, 31.24f)
        return from to to
    }

    /**
     * Pre-resolves unknown place names online via OpenStreetMap Nominatim so drawFrame()
     * immediately has exact real-world coordinates.
     */
    suspend fun prefetchRouteOnline(calloutText: String): Pair<GeoPin, GeoPin> = withContext(Dispatchers.IO) {
        val (rawFrom, rawTo) = splitRouteLabel(calloutText)
        val from = lookupCached(rawFrom) ?: queryNominatim(rawFrom) ?: GeoPin(rawFrom.ifBlank { "New York" }, 40.71f, -74.01f)
        val to = lookupCached(rawTo) ?: queryNominatim(rawTo) ?: GeoPin(rawTo.ifBlank { "Tokyo" }, 35.68f, 139.65f)
        from to to
    }

    private fun splitRouteLabel(raw: String): Pair<String, String> {
        val cleaned = raw.trim()
        val delimiters = listOf("->", "→", " to ", " - ", "—", "|")
        for (delim in delimiters) {
            val idx = cleaned.indexOf(delim, ignoreCase = true)
            if (idx > 0) {
                val left = cleaned.substring(0, idx).trim()
                val right = cleaned.substring(idx + delim.length).trim()
                if (left.isNotBlank() && right.isNotBlank()) return left to right
            }
        }
        return "New York" to "Tokyo"
    }

    private fun lookupCached(place: String): GeoPin? {
        val key = place.trim().lowercase()
        if (key.isBlank()) return null
        dynamicCache[key]?.let { return it }
        offlineCities[key]?.let { return it }
        offlineCities.entries.firstOrNull { key.contains(it.key) || it.key.contains(key) }?.let { return it.value }
        return null
    }

    private fun queryNominatim(place: String): GeoPin? {
        val trimmed = place.trim()
        if (trimmed.length < 2) return null
        return runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/9.0 (Android; contact: sarim@smotion.app)")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() == 0) return null
            val obj = arr.getJSONObject(0)
            val lat = obj.optString("lat").toFloatOrNull() ?: return null
            val lon = obj.optString("lon").toFloatOrNull() ?: return null
            val pin = GeoPin(name = trimmed.take(18), lat = lat, lon = lon)
            dynamicCache[trimmed.lowercase()] = pin
            pin
        }.getOrNull()
    }
}
