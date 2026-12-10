package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.9 Vintage Torn-Parchment World Map Renderer:
 * Styled directly after antique torn-edge parchment paper maps with aged sepia / burnt-umber
 * continents, organic deckle torn borders, subtle paper fold creases, accurate multi-stop routes
 * (e.g., Ethiopia -> Yemen -> Turkey -> Europe, England -> Roanoke), and clean vintage pins.
 */
object OfflineGeoMapRenderer {

    private data class GeoPoly(val name: String, val aliases: List<String>, val coords: List<Pair<Float, Float>>)
    private data class GeoCity(val name: String, val aliases: List<String>, val lon: Float, val lat: Float)

    private val polygons = listOf(
        // India + Peninsula
        GeoPoly("India", listOf("india", "delhi", "mumbai", "south asia", "asia"), listOf(
            68.2f to 23.7f, 70.1f to 24.5f, 71.0f to 27.0f, 73.5f to 29.8f, 74.6f to 32.5f,
            73.8f to 34.8f, 76.2f to 35.8f, 78.6f to 35.4f, 79.4f to 32.8f, 78.8f to 30.8f,
            80.9f to 29.5f, 84.5f to 27.6f, 88.1f to 27.4f, 89.8f to 26.8f, 92.2f to 27.8f,
            95.8f to 28.4f, 97.1f to 27.1f, 94.8f to 24.2f, 92.6f to 22.4f, 91.5f to 23.6f,
            89.1f to 22.1f, 87.6f to 21.6f, 86.2f to 19.9f, 83.4f to 17.7f, 80.3f to 15.8f,
            80.2f to 13.0f, 79.8f to 10.3f, 77.5f to 8.1f, 76.2f to 9.9f, 74.8f to 12.9f,
            73.8f to 15.4f, 72.8f to 19.1f, 72.7f to 21.2f, 70.0f to 20.8f, 69.0f to 22.4f, 68.2f to 23.7f
        )),
        // Sri Lanka
        GeoPoly("Sri Lanka", listOf("sri lanka"), listOf(
            79.8f to 9.6f, 81.2f to 8.5f, 81.8f to 6.8f, 80.5f to 5.9f, 79.7f to 7.4f, 79.8f to 9.6f
        )),
        // Continental Europe
        GeoPoly("Europe", listOf("europe", "paris", "france", "germany", "italy", "spain", "rome", "berlin", "greece", "athens", "poland", "portugal", "netherlands", "venice"), listOf(
            -9.2f to 37.0f, -9.4f to 39.5f, -8.8f to 42.9f, -4.5f to 43.4f, -1.6f to 43.4f,
            -1.4f to 46.2f, -4.6f to 48.3f, -1.6f to 49.6f, 2.2f to 51.0f, 4.8f to 52.9f,
            8.6f to 54.0f, 8.2f to 57.0f, 10.6f to 57.7f, 10.4f to 54.4f, 14.2f to 53.9f,
            18.6f to 54.7f, 21.1f to 55.8f, 24.1f to 57.8f, 28.0f to 59.8f, 30.2f to 55.0f,
            30.8f to 47.0f, 28.5f to 43.0f, 26.2f to 40.9f, 23.8f to 38.0f, 22.5f to 36.8f,
            20.1f to 39.6f, 18.4f to 42.5f, 15.2f to 44.6f, 13.6f to 45.6f, 12.6f to 43.8f,
            15.8f to 41.2f, 18.4f to 40.1f, 15.6f to 38.0f, 13.8f to 41.0f, 10.3f to 43.8f,
            8.8f to 44.4f, 5.2f to 43.3f, 3.1f to 42.4f, 0.2f to 38.8f, -2.0f to 36.7f,
            -5.6f to 36.0f, -9.2f to 37.0f
        )),
        // UK & Ireland
        GeoPoly("UK", listOf("uk", "britain", "london", "england", "europe"), listOf(
            -5.6f to 50.1f, -3.2f to 51.4f, -4.8f to 53.2f, -3.1f to 55.0f, -5.8f to 57.6f,
            -3.0f to 58.6f, -1.8f to 57.5f, -1.4f to 55.0f, 0.2f to 53.2f, 1.7f to 52.4f,
            1.4f to 51.1f, -1.5f to 50.6f, -5.6f to 50.1f
        )),
        // Scandinavia
        GeoPoly("Scandinavia", listOf("norway", "sweden", "finland", "europe"), listOf(
            5.2f to 59.0f, 6.0f to 62.5f, 10.5f to 64.5f, 15.0f to 68.5f, 25.0f to 71.0f,
            30.5f to 69.8f, 29.5f to 63.0f, 27.5f to 60.4f, 21.4f to 60.8f, 21.0f to 64.8f,
            17.5f to 62.5f, 18.5f to 59.2f, 16.2f to 56.2f, 12.8f to 55.5f, 11.2f to 58.8f,
            8.0f to 58.1f, 5.2f to 59.0f
        )),
        // Middle East / Arabian Peninsula / Turkey
        GeoPoly("Middle East", listOf("middle east", "arabia", "dubai", "iran", "turkey", "egypt", "yemen", "iraq", "saudi arabia", "israel", "mecca", "persia"), listOf(
            26.5f to 39.8f, 36.0f to 41.6f, 44.0f to 40.0f, 49.0f to 38.2f, 54.0f to 37.0f,
            61.2f to 35.5f, 61.5f to 25.2f, 56.4f to 26.2f, 59.8f to 22.5f, 53.0f to 16.5f,
            45.0f to 12.8f, 43.3f to 12.7f, 41.0f to 18.5f, 38.2f to 23.0f, 34.8f to 29.5f,
            35.5f to 33.5f, 36.0f to 36.8f, 30.0f to 36.4f, 26.8f to 38.4f, 26.5f to 39.8f
        )),
        // Africa
        GeoPoly("Africa", listOf("africa", "sahara", "cairo", "kenya", "nile", "south africa", "ethiopia", "nigeria", "morocco", "ghana", "sudan", "congo", "tanzania"), listOf(
            -17.4f to 14.7f, -16.5f to 20.8f, -13.2f to 27.6f, -9.8f to 31.8f, -5.8f to 35.8f,
            3.0f to 36.8f, 10.8f to 37.1f, 11.5f to 33.0f, 20.2f to 32.5f, 25.2f to 31.6f,
            32.5f to 31.3f, 34.8f to 27.0f, 37.5f to 20.0f, 41.5f to 14.0f, 43.4f to 11.8f,
            51.2f to 11.8f, 49.0f to 5.5f, 41.5f to -1.5f, 39.5f to -8.0f, 40.6f to -15.0f,
            35.2f to -20.5f, 32.8f to -26.8f, 27.8f to -33.0f, 20.0f to -34.8f, 18.3f to -33.8f,
            15.0f to -26.0f, 12.0f to -17.0f, 13.2f to -9.0f, 9.5f to 0.5f, 9.2f to 4.1f,
            4.5f to 4.4f, 0.2f to 5.6f, -7.8f to 4.5f, -13.5f to 8.8f, -16.8f to 12.2f, -17.4f to 14.7f
        )),
        // Madagascar
        GeoPoly("Madagascar", listOf("madagascar", "africa"), listOf(
            49.2f to -12.2f, 50.3f to -16.0f, 47.2f to -25.1f, 44.0f to -24.8f, 44.4f to -19.0f, 47.8f to -14.8f, 49.2f to -12.2f
        )),
        // Russia & Northern Eurasia
        GeoPoly("Russia", listOf("russia", "moscow", "siberia", "eurasia"), listOf(
            30.2f to 60.0f, 33.0f to 69.0f, 44.0f to 67.5f, 60.0f to 70.0f, 74.0f to 72.5f,
            104.0f to 77.2f, 128.0f to 73.0f, 155.0f to 71.0f, 178.0f to 66.5f, 168.0f to 60.0f,
            160.0f to 51.5f, 141.0f to 53.5f, 136.0f to 43.0f, 131.0f to 43.0f, 127.0f to 50.0f,
            116.0f to 49.5f, 100.0f to 51.5f, 84.0f to 49.5f, 68.0f to 54.0f, 52.0f to 51.0f,
            46.0f to 45.0f, 38.0f to 46.5f, 33.0f to 52.0f, 30.2f to 60.0f
        )),
        // China & East Asia
        GeoPoly("China", listOf("china", "beijing", "shanghai", "east asia", "asia"), listOf(
            75.0f to 39.5f, 82.0f to 45.0f, 90.0f to 48.0f, 106.0f to 42.5f, 118.0f to 49.0f,
            126.0f to 52.5f, 134.5f to 48.2f, 130.5f to 42.5f, 124.2f to 39.8f, 122.0f to 37.4f,
            120.5f to 34.5f, 122.0f to 30.8f, 119.5f to 25.5f, 114.2f to 22.3f, 108.5f to 21.5f,
            102.0f to 21.5f, 97.5f to 24.5f, 95.8f to 28.4f, 88.0f to 28.0f, 80.5f to 30.5f,
            78.5f to 35.5f, 75.0f to 39.5f
        )),
        // Southeast Asia
        GeoPoly("SE Asia", listOf("southeast asia", "thailand", "vietnam", "indonesia", "philippines", "malaysia", "asia"), listOf(
            97.5f to 24.5f, 102.0f to 21.5f, 108.5f to 21.5f, 109.3f to 13.0f, 105.0f to 8.8f,
            101.0f to 13.2f, 103.8f to 1.4f, 100.2f to 5.5f, 98.5f to 14.5f, 94.5f to 16.5f, 97.5f to 24.5f
        )),
        // Japan
        GeoPoly("Japan", listOf("japan", "tokyo", "pacific"), listOf(
            130.2f to 31.4f, 132.0f to 33.4f, 135.8f to 34.4f, 139.8f to 35.5f, 141.0f to 38.5f,
            141.8f to 41.4f, 145.4f to 43.8f, 142.0f to 45.2f, 140.0f to 42.2f, 139.5f to 38.0f,
            136.6f to 36.8f, 131.5f to 34.2f, 130.2f to 31.4f
        )),
        // USA
        GeoPoly("USA", listOf("usa", "america", "united states", "new york", "washington", "americas", "roanoke", "virginia"), listOf(
            -124.6f to 48.3f, -110.0f to 49.0f, -95.0f to 49.0f, -89.5f to 48.0f, -84.0f to 46.2f,
            -82.5f to 42.8f, -76.0f to 44.2f, -71.0f to 45.2f, -67.0f to 45.0f, -70.0f to 41.8f,
            -74.0f to 40.5f, -75.5f to 35.5f, -80.2f to 32.0f, -80.1f to 25.8f, -81.8f to 25.2f,
            -82.8f to 28.8f, -84.5f to 30.0f, -89.5f to 29.2f, -94.0f to 29.6f, -97.2f to 26.0f,
            -99.5f to 27.6f, -104.5f to 29.6f, -106.5f to 31.8f, -111.5f to 31.4f, -117.1f to 32.5f,
            -120.6f to 34.8f, -122.5f to 37.8f, -124.3f to 42.0f, -124.6f to 48.3f
        )),
        // Canada & Alaska
        GeoPoly("Canada", listOf("canada", "north america", "alaska"), listOf(
            -166.0f to 60.0f, -162.0f to 69.5f, -141.0f to 69.6f, -125.0f to 70.5f, -95.0f to 70.0f,
            -80.0f to 63.0f, -64.0f to 60.2f, -55.5f to 52.0f, -60.0f to 46.2f, -67.0f to 45.0f,
            -76.0f to 44.2f, -84.0f to 46.2f, -95.0f to 49.0f, -124.6f to 49.0f, -131.0f to 54.5f,
            -140.0f to 59.5f, -152.0f to 58.0f, -166.0f to 60.0f
        )),
        // Greenland
        GeoPoly("Greenland", listOf("greenland", "arctic"), listOf(
            -52.0f to 61.0f, -44.0f to 60.0f, -32.0f to 68.0f, -20.0f to 75.0f, -26.0f to 82.0f,
            -55.0f to 81.5f, -70.0f to 76.5f, -54.0f to 69.0f, -52.0f to 61.0f
        )),
        // Mexico & Central America
        GeoPoly("Mexico", listOf("mexico", "central america"), listOf(
            -117.1f to 32.5f, -106.5f to 31.8f, -97.2f to 26.0f, -96.0f to 19.0f, -90.0f to 21.4f,
            -87.0f to 21.0f, -83.5f to 15.0f, -82.0f to 9.0f, -77.5f to 8.0f, -85.0f to 10.5f,
            -93.0f to 15.0f, -104.5f to 19.0f, -110.0f to 24.5f, -114.5f to 31.0f, -117.1f to 32.5f
        )),
        // Brazil & South America
        GeoPoly("Brazil", listOf("brazil", "amazon", "south america", "americas"), listOf(
            -73.0f to -7.2f, -69.5f to 1.5f, -60.5f to 4.8f, -51.5f to 3.8f, -48.5f to -0.5f,
            -41.0f to -2.8f, -34.8f to -7.0f, -38.5f to -13.0f, -40.5f to -21.5f, -48.0f to -25.8f,
            -53.4f to -33.6f, -57.6f to -30.0f, -58.0f to -20.0f, -65.0f to -11.8f, -73.0f to -7.2f
        )),
        GeoPoly("South America", listOf("argentina", "chile", "peru", "andes", "colombia", "south america"), listOf(
            -78.0f to 9.5f, -71.5f to 11.8f, -61.0f to 10.2f, -60.5f to 4.8f, -73.0f to -7.2f,
            -65.0f to -11.8f, -58.0f to -20.0f, -53.4f to -33.6f, -58.0f to -38.5f, -65.0f to -43.5f,
            -68.0f to -54.8f, -73.5f to -52.0f, -74.0f to -42.0f, -71.5f to -30.0f, -70.5f to -18.5f,
            -81.2f to -4.8f, -79.5f to 2.0f, -78.0f to 9.5f
        )),
        // Australia & New Zealand
        GeoPoly("Australia", listOf("australia", "sydney", "oceania"), listOf(
            114.0f to -21.8f, 122.0f to -17.5f, 130.8f to -12.0f, 136.8f to -12.5f, 136.2f to -15.5f,
            141.0f to -17.2f, 142.5f to -10.8f, 146.0f to -18.5f, 153.4f to -27.5f, 150.8f to -35.0f,
            147.0f to -38.4f, 140.5f to -37.8f, 135.5f to -34.8f, 131.0f to -31.8f, 122.0f to -34.0f,
            115.0f to -34.2f, 113.5f to -26.0f, 114.0f to -21.8f
        )),
        GeoPoly("New Zealand", listOf("new zealand", "oceania"), listOf(
            173.0f to -35.0f, 178.0f to -38.0f, 174.5f to -41.5f, 167.5f to -46.0f, 171.0f to -42.5f, 173.0f to -35.0f
        ))
    )

    private val cities = listOf(
        GeoCity("Ethiopia", listOf("ethiopia", "addis", "abyssinia"), 39.5f, 9.1f),
        GeoCity("Yemen", listOf("yemen", "mocha", "aden"), 45.2f, 15.2f),
        GeoCity("Turkey", listOf("turkey", "istanbul", "constantinople", "ottoman", "anatolia"), 32.8f, 39.9f),
        GeoCity("Egypt", listOf("egypt", "cairo", "nile", "alexandria"), 31.2f, 29.8f),
        GeoCity("England", listOf("england", "london", "uk", "britain"), -0.5f, 51.5f),
        GeoCity("Roanoke", listOf("roanoke", "virginia"), -75.7f, 35.9f),
        GeoCity("Greece", listOf("greece", "athens", "sparta", "olympus"), 23.7f, 38.0f),
        GeoCity("Italy", listOf("italy", "rome", "venice"), 12.5f, 41.9f),
        GeoCity("Spain", listOf("spain", "madrid"), -3.7f, 40.4f),
        GeoCity("France", listOf("france", "paris"), 2.3f, 48.8f),
        GeoCity("Germany", listOf("germany", "berlin"), 13.4f, 52.5f),
        GeoCity("India", listOf("india", "delhi", "mumbai", "south asia"), 77.2f, 22.5f),
        GeoCity("Europe", listOf("europe"), 10.5f, 49.0f),
        GeoCity("USA", listOf("usa", "america", "united states", "new york", "washington", "americas"), -96.5f, 39.2f),
        GeoCity("China", listOf("china", "beijing", "shanghai"), 113.5f, 34.8f),
        GeoCity("Japan", listOf("japan", "tokyo"), 139.7f, 35.7f),
        GeoCity("Russia", listOf("russia", "moscow"), 52.0f, 57.0f),
        GeoCity("Africa", listOf("africa", "sahara", "kenya"), 21.0f, 5.0f),
        GeoCity("Brazil", listOf("brazil", "south america", "amazon"), -51.5f, -13.5f),
        GeoCity("Australia", listOf("australia", "sydney", "oceania"), 134.5f, -25.2f),
        GeoCity("Middle East", listOf("middle east", "dubai", "arabia", "saudi", "mecca", "persia", "iran"), 47.0f, 24.5f),
        GeoCity("Mexico", listOf("mexico"), -99.1f, 19.4f),
        GeoCity("Atlantic", listOf("atlantic", "atlantic ocean"), -35.0f, 26.0f),
        GeoCity("Pacific", listOf("pacific", "pacific ocean"), -145.0f, 12.0f)
    )

    /**
     * Detects 2+ distinct known places in chronological order of mention (e.g. "England -> Roanoke")
     * so any journey, voyage, or geopolitical link upgrades automatically to an animated route arc.
     */
    fun detectRouteBetweenPlaces(text: String): String? {
        val l = text.lowercase()
        if (l.isBlank()) return null
        val hits = mutableListOf<Pair<Int, String>>()
        for (c in cities) {
            var earliest = Int.MAX_VALUE
            for (alias in c.aliases) {
                val m = Regex("\\b${Regex.escape(alias)}\\b").find(l)
                if (m != null && m.range.first < earliest) earliest = m.range.first
            }
            if (earliest != Int.MAX_VALUE) hits.add(earliest to c.name)
        }
        val ordered = hits.sortedBy { it.first }.map { it.second }.distinct()
        return if (ordered.size >= 2) ordered.take(3).joinToString(" -> ") else null
    }

    fun detectNamedPlace(text: String): String? {
        val l = text.lowercase()
        if (l.isBlank()) return null
        val matchedCity = cities.firstOrNull { c ->
            c.aliases.any { alias -> Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(l) }
        }
        if (matchedCity != null) return matchedCity.name
        val matchedPoly = polygons.firstOrNull { p ->
            p.aliases.any { alias -> Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(l) }
        }
        return matchedPoly?.name
    }

    /**
     * Builds an organic ragged torn-parchment outer sheet path (matching antique torn world maps).
     */
    private fun buildTornParchmentPath(rect: RectF, u: Float): Path {
        val path = Path()
        val amp = 7f * u
        val stepsX = 26
        val stepsY = 18
        fun jitter(i: Int, salt: Int): Float {
            val v = sin((i * 1.93 + salt * 3.71)) * 0.65 + cos((i * 3.17 + salt * 1.19)) * 0.35
            return (v * amp).toFloat()
        }
        path.moveTo(rect.left + jitter(0, 1), rect.top + jitter(0, 2))
        for (i in 1..stepsX) {
            val x = rect.left + (rect.width() * i / stepsX)
            path.lineTo(x, rect.top + jitter(i, 3))
        }
        for (i in 1..stepsY) {
            val y = rect.top + (rect.height() * i / stepsY)
            path.lineTo(rect.right + jitter(i, 7), y)
        }
        for (i in stepsX - 1 downTo 0) {
            val x = rect.left + (rect.width() * i / stepsX)
            path.lineTo(x, rect.bottom + jitter(i, 11))
        }
        for (i in stepsY - 1 downTo 0) {
            val y = rect.top + (rect.height() * i / stepsY)
            path.lineTo(rect.left + jitter(i, 17), y)
        }
        path.close()
        return path
    }

    /**
     * Renders the antique torn-edge parchment paper surface with subtle creases and warm vignette.
     */
    private fun drawVintageParchmentSheet(canvas: Canvas, card: RectF, u: Float): Path {
        val tornPath = buildTornParchmentPath(card, u)

        // Soft paper lift shadow
        canvas.save()
        canvas.translate(5f * u, 9f * u)
        canvas.drawPath(tornPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 })
        canvas.restore()

        // Warm aged parchment base gradient
        val paperBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                card.centerX(), card.centerY(), max(card.width(), card.height()) * 0.68f,
                intArrayOf(0xFFF6EBD2.toInt(), 0xFFECD9B0.toInt(), 0xFFD9BC86.toInt()),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(tornPath, paperBg)

        // Subtle antique paper fold creases (vertical + horizontal)
        canvas.save()
        canvas.clipPath(tornPath)
        val creaseDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1A5C3D18; strokeWidth = 2.2f * u }
        val creaseLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFDF5; strokeWidth = 1.6f * u }
        val midX = card.left + card.width() * 0.44f
        val midY = card.top + card.height() * 0.52f
        canvas.drawLine(midX, card.top, midX - 4f * u, card.bottom, creaseDark)
        canvas.drawLine(midX + 2.5f * u, card.top, midX - 1.5f * u, card.bottom, creaseLight)
        canvas.drawLine(card.left, midY, card.right, midY + 3f * u, creaseDark)
        canvas.drawLine(card.left, midY + 2f * u, card.right, midY + 5f * u, creaseLight)
        canvas.restore()

        // Deckle burnt-parchment outer edge
        canvas.drawPath(tornPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9C7644.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * u
            strokeJoin = Paint.Join.ROUND
        })
        return tornPath
    }

    fun drawRealWorldMap(
        canvas: Canvas,
        bounds: RectF,
        calloutText: String,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface? = null
    ) {
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val pad = 8f * u
        val card = RectF(bounds.left + pad, bounds.top + pad, bounds.right - pad, bounds.bottom - pad)

        // Parse ALL stops in order (e.g., "ETHIOPIA -> YEMEN -> TURKEY -> EUROPE")
        val rawParts = calloutText.split("->", "→", " to ", "|", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val stops = rawParts.mapNotNull { findCity(it) }.distinctBy { it.name }.ifEmpty {
            val single = findCity(calloutText)
            if (single != null) listOf(single) else listOf(cities[0], cities[12])
        }

        val tornPath = drawVintageParchmentSheet(canvas, card, u)

        val mapRect = RectF(card.left + 16f * u, card.top + 16f * u, card.right - 16f * u, card.bottom - 36f * u)
        val mapAspect = mapRect.width() / max(1f, mapRect.height())

        val minStopLon = stops.minOf { it.lon }
        val maxStopLon = stops.maxOf { it.lon }
        val minStopLat = stops.minOf { it.lat }
        val maxStopLat = stops.maxOf { it.lat }
        val midLon = (minStopLon + maxStopLon) / 2f
        val midLat = (minStopLat + maxStopLat) / 2f

        val baseLonSpan = ((maxStopLon - minStopLon) + 84f).coerceIn(110f, 290f)
        val targetLatSpan = (baseLonSpan / mapAspect).coerceIn(60f, 138f)
        val targetLonSpan = (targetLatSpan * mapAspect).coerceIn(110f, 340f)

        val zoomT = (progress / 0.38f).coerceIn(0f, 1f)
        val easeZoom = 1f - (1f - zoomT) * (1f - zoomT)
        val fullLonSpan = 350f
        val fullLatSpan = (fullLonSpan / mapAspect).coerceAtMost(148f)

        val curLonSpan = fullLonSpan + (targetLonSpan - fullLonSpan) * easeZoom
        val curLatSpan = fullLatSpan + (targetLatSpan - fullLatSpan) * easeZoom
        val curCenterLon = 12f + (midLon - 12f) * easeZoom
        val curCenterLat = 16f + (midLat - 16f) * easeZoom

        val curMinLon = (curCenterLon - curLonSpan / 2f).coerceIn(-180f, 120f)
        val curMaxLon = (curMinLon + curLonSpan).coerceAtMost(185f)
        val curMinLat = (curCenterLat - curLatSpan / 2f).coerceIn(-68f, 40f)
        val curMaxLat = (curMinLat + curLatSpan).coerceAtMost(84f)

        fun projX(lon: Float): Float = mapRect.left + ((lon - curMinLon) / max(1f, curMaxLon - curMinLon)) * mapRect.width()
        fun projY(lat: Float): Float = mapRect.top + ((curMaxLat - lat) / max(1f, curMaxLat - curMinLat)) * mapRect.height()

        canvas.save()
        canvas.clipPath(tornPath)
        canvas.clipRect(mapRect)

        // Subtle antique lat/lon hairline grid
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x165E3F1C; strokeWidth = 1f * u }
        var glon = -150f
        while (glon <= 180f) { canvas.drawLine(projX(glon), mapRect.top, projX(glon), mapRect.bottom, gridP); glon += 30f }
        var glat = -60f
        while (glat <= 75f) { canvas.drawLine(mapRect.left, projY(glat), mapRect.right, projY(glat), gridP); glat += 25f }

        // Aged sepia / burnt-umber continents (matching antique watercolor parchment map)
        val sepiaFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                mapRect.left, mapRect.top, mapRect.right, mapRect.bottom,
                intArrayOf(0xFFA06B35.toInt(), 0xFF835022.toInt(), 0xFF6A3D16.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        val sepiaHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B3412.toInt()
            style = Paint.Style.FILL
        }
        val sepiaCoast = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF47270E.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * u
            strokeJoin = Paint.Join.ROUND
        }

        val lowerCallout = calloutText.lowercase()
        for (poly in polygons) {
            val path = buildSmoothGeoPath(poly.coords, ::projX, ::projY)
            val isMentioned = poly.aliases.any { lowerCallout.contains(it) }
            canvas.drawPath(path, if (isMentioned) sepiaHighlight else sepiaFill)
            canvas.drawPath(path, sepiaCoast)
        }

        // Animated multi-stop crimson-ink route arcs across ALL stops
        val totalSegs = max(1, stops.size - 1)
        val routeT = ((progress - 0.12f) / 0.72f).coerceIn(0f, 1f)
        val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.6f * u
            color = 0xFFB91C1C.toInt()
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(11f * u, 6f * u), 0f)
        }
        val routeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7.5f * u
            color = 0x33B91C1C
            strokeCap = Paint.Cap.ROUND
        }

        for (i in 0 until stops.size - 1) {
            val segStart = i.toFloat() / totalSegs
            val segEnd = (i + 1).toFloat() / totalSegs
            val segT = ((routeT - segStart) / max(0.01f, segEnd - segStart)).coerceIn(0f, 1f)
            if (segT <= 0f) continue

            val p1x = projX(stops[i].lon); val p1y = projY(stops[i].lat)
            val p2x = projX(stops[i + 1].lon); val p2y = projY(stops[i + 1].lat)
            val lift = min(mapRect.height() * 0.22f, 40f * u)
            val ctrlX = (p1x + p2x) / 2f
            val ctrlY = min(p1y, p2y) - lift

            val arcPath = Path().apply {
                moveTo(p1x, p1y)
                val nPts = 20
                for (k in 1..nPts) {
                    val ft = (k / nPts.toFloat()) * segT
                    val inv = 1f - ft
                    val sx = inv * inv * p1x + 2f * inv * ft * ctrlX + ft * ft * p2x
                    val sy = inv * inv * p1y + 2f * inv * ft * ctrlY + ft * ft * p2y
                    lineTo(sx, sy)
                }
            }
            canvas.drawPath(arcPath, routeGlow)
            canvas.drawPath(arcPath, routePaint)

            if (segT > 0.1f) {
                val inv = 1f - segT
                val curX = inv * inv * p1x + 2f * inv * segT * ctrlX + segT * segT * p2x
                val curY = inv * inv * p1y + 2f * inv * segT * ctrlY + segT * segT * p2y
                val dx = 2f * inv * (ctrlX - p1x) + 2f * segT * (p2x - ctrlX)
                val dy = 2f * inv * (ctrlY - p1y) + 2f * segT * (p2y - ctrlY)
                val ang = atan2(dy.toDouble(), dx.toDouble())
                val aLen = 10f * u
                val arrow = Path().apply {
                    moveTo(curX, curY)
                    lineTo((curX - aLen * cos(ang - 0.5)).toFloat(), (curY - aLen * sin(ang - 0.5)).toFloat())
                    lineTo((curX - aLen * cos(ang + 0.5)).toFloat(), (curY - aLen * sin(ang + 0.5)).toFloat())
                    close()
                }
                canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB91C1C.toInt() })
            }
        }

        // Vintage crimson pins & crisp sepia-ink parchment labels for every stop
        val pinFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB91C1C.toInt() }
        val pinCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDF6E3.toInt() }
        stops.forEachIndexed { idx, city ->
            val appearAt = if (stops.size <= 1) 0f else (idx.toFloat() / totalSegs) * 0.72f
            if (progress < appearAt) return@forEachIndexed
            val cx = projX(city.lon)
            val cy = projY(city.lat)
            canvas.drawCircle(cx, cy, 6.5f * u, pinFill)
            canvas.drawCircle(cx, cy, 2.8f * u, pinCore)
            drawVintageCityLabel(canvas, mapRect, cx, cy - 16f * u, city.name.uppercase(), u, customTypeface)
        }

        canvas.restore()

        // Clean vintage route caption strip along bottom of parchment
        val footerText = stops.joinToString("  →  ") { it.name.uppercase() }
        val footerP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3E2410.toInt()
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        FrameLayoutEngine.fitTextSize(footerP, footerText, card.width() * 0.88f, 20f * u, 11f * u)
        canvas.drawText(footerText, card.centerX(), card.bottom - 12f * u, footerP)
    }

    /**
     * Vintage torn-parchment country zoom (used by RetentionMotionKit when a single place is named).
     */
    fun drawPaperCountryZoom(
        canvas: Canvas,
        bounds: RectF,
        placeName: String,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface? = null
    ) {
        val s = FrameLayoutEngine.slotScale(bounds, unit)
        val u = unit * s
        val targetCity = findCity(placeName)
        val targetPoly = polygons.firstOrNull { p ->
            p.name.equals(placeName, true) || p.aliases.any { placeName.lowercase().contains(it) }
        } ?: polygons.first()

        val reveal = (elapsedMs / 520f).coerceIn(0f, 1f)
        if (reveal <= 0f) return
        val easeR = 1f - (1f - reveal) * (1f - reveal) * (1f - reveal)

        val pad = 8f * u
        val card = RectF(bounds.left + pad, bounds.top + pad, bounds.right - pad, bounds.bottom - pad)

        canvas.save()
        val clip = Path().apply {
            addCircle(card.centerX(), card.centerY(), easeR * hypot(card.width(), card.height()) * 0.62f, Path.Direction.CW)
        }
        canvas.clipPath(clip)

        val tornPath = drawVintageParchmentSheet(canvas, card, u)
        canvas.clipPath(tornPath)

        val mapRect = RectF(card.left + 12f * u, card.top + 12f * u, card.right - 12f * u, card.bottom - 12f * u)
        val minLon = targetPoly.coords.minOf { it.first }
        val maxLon = targetPoly.coords.maxOf { it.first }
        val minLat = targetPoly.coords.minOf { it.second }
        val maxLat = targetPoly.coords.maxOf { it.second }

        val aspect = mapRect.width() / max(1f, mapRect.height())
        var tLonSpan = ((maxLon - minLon) * 2.1f + 16f).coerceIn(55f, 160f)
        var tLatSpan = ((maxLat - minLat) * 2.1f + 12f).coerceIn(38f, 110f)
        if (tLonSpan / tLatSpan < aspect) tLonSpan = tLatSpan * aspect else tLatSpan = tLonSpan / aspect
        val wLonSpan = 340f
        val wLatSpan = wLonSpan / aspect

        val zt = ((progress - 0.10f) / 0.45f).coerceIn(0f, 1f)
        val z = zt * zt * (3f - 2f * zt)
        val focusLon = targetCity?.lon ?: ((minLon + maxLon) / 2f)
        val focusLat = targetCity?.lat ?: ((minLat + maxLat) / 2f)
        val cLon = 15f + (focusLon - 15f) * z
        val cLat = 18f + (focusLat - 18f) * z
        val lonSpan = wLonSpan + (tLonSpan - wLonSpan) * z
        val latSpan = wLatSpan + (tLatSpan - wLatSpan) * z
        val projX = { lon: Float -> mapRect.left + ((lon - (cLon - lonSpan / 2f)) / lonSpan) * mapRect.width() }
        val projY = { lat: Float -> mapRect.top + (((cLat + latSpan / 2f) - lat) / latSpan) * mapRect.height() }

        val sepiaLand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF915E2D.toInt() }
        val sepiaInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF47270E.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.8f * u; strokeJoin = Paint.Join.ROUND
        }
        for (poly in polygons) {
            if (poly === targetPoly) continue
            val path = buildSmoothGeoPath(poly.coords, projX, projY)
            canvas.drawPath(path, sepiaLand)
            canvas.drawPath(path, sepiaInk)
        }

        // Focus region in richer burnt umber with subtle lift
        val lift = (4f * u) * z
        val tPath = buildSmoothGeoPath(targetPoly.coords, projX, projY)
        canvas.save(); canvas.translate(lift * 0.5f, lift); canvas.drawPath(tPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }); canvas.restore()
        canvas.save(); canvas.translate(-lift * 0.25f, -lift * 0.4f)
        canvas.drawPath(tPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6B3714.toInt() })
        canvas.drawPath(tPath, Paint(sepiaInk).apply { color = 0xFFF7E8C8.toInt(); strokeWidth = 2.4f * u })
        canvas.restore()

        val pinT = ((progress - 0.48f) / 0.14f).coerceIn(0f, 1f)
        if (pinT > 0f) {
            val px = projX(focusLon)
            val py = projY(focusLat)
            val drop = (1f - pinT) * 32f * u
            canvas.drawCircle(px, py - drop, 8f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB91C1C.toInt() })
            canvas.drawCircle(px, py - drop, 3.2f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            drawVintageCityLabel(canvas, mapRect, px, py - drop - 20f * u, placeName.uppercase(), u, customTypeface)
        }
        canvas.restore()
    }

    private fun buildSmoothGeoPath(
        coords: List<Pair<Float, Float>>,
        projX: (Float) -> Float,
        projY: (Float) -> Float
    ): Path {
        val path = Path()
        if (coords.size < 3) return path
        val pts = coords.map { (lon, lat) -> projX(lon) to projY(lat) }
        path.moveTo((pts.last().first + pts[0].first) / 2f, (pts.last().second + pts[0].second) / 2f)
        for (i in pts.indices) {
            val cur = pts[i]
            val next = pts[(i + 1) % pts.size]
            val midX = (cur.first + next.first) / 2f
            val midY = (cur.second + next.second) / 2f
            path.quadTo(cur.first, cur.second, midX, midY)
        }
        path.close()
        return path
    }

    private fun drawVintageCityLabel(
        canvas: Canvas,
        mapRect: RectF,
        x: Float,
        y: Float,
        label: String,
        u: Float,
        customTypeface: Typeface? = null
    ) {
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2B180A.toInt()
            textSize = 16f * u
            letterSpacing = 0.08f
            typeface = customTypeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val tw = txtP.measureText(label)
        val bw = tw + 18f * u
        val bh = 24f * u
        val cx = x.coerceIn(mapRect.left + bw / 2f + 6f * u, mapRect.right - bw / 2f - 6f * u)
        val cy = y.coerceIn(mapRect.top + bh / 2f + 6f * u, mapRect.bottom - bh / 2f - 6f * u)
        val r = RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f)
        canvas.drawRoundRect(r, 4f * u, 4f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEBF7EBD0.toInt() })
        canvas.drawRoundRect(r, 4f * u, 4f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.4f * u; color = 0xFF6B3E18.toInt()
        })
        val fm = txtP.fontMetrics
        canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, txtP)
    }

    private fun findCity(text: String): GeoCity? {
        val l = text.lowercase()
        if (l.isBlank()) return null
        return cities.firstOrNull { c -> l.contains(c.name.lowercase()) || c.aliases.any { l.contains(it) } }
    }
}
