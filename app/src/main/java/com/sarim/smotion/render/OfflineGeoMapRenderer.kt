package com.sarim.smotion.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 100% Offline Real Lat/Lon Vector Country-Border Map Renderer.
 * - Contains simplified real-world geographic polygons for major countries & continents.
 * - Automatically zooms and pans to frame origin & destination countries mentioned in calloutText
 *   (e.g., "India -> Europe", "USA -> Japan", "Africa -> Americas").
 * - Highlights matched country polygons in glowing Vox gold/crimson and animates a real curved route arc.
 */
object OfflineGeoMapRenderer {

    private data class GeoPoly(val name: String, val aliases: List<String>, val coords: List<Pair<Float, Float>>)
    private data class GeoCity(val name: String, val aliases: List<String>, val lon: Float, val lat: Float)

    // Simplified real-world (lon, lat) polygon outlines
    private val polygons = listOf(
        GeoPoly("India", listOf("india", "delhi", "mumbai", "south asia"), listOf(
            68f to 23f, 72f to 34f, 78f to 35f, 81f to 30f, 88f to 27f, 96f to 28f,
            93f to 22f, 88f to 21f, 85f to 19f, 80f to 13f, 77.5f to 8f, 74f to 15f, 72f to 21f, 68f to 23f
        )),
        GeoPoly("USA", listOf("usa", "america", "united states", "new york", "washington"), listOf(
            -124f to 48f, -95f to 49f, -83f to 45f, -67f to 45f, -75f to 35f, -81f to 25f,
            -84f to 30f, -97f to 26f, -106f to 31f, -117f to 32f, -124f to 41f, -124f to 48f
        )),
        GeoPoly("Canada", listOf("canada", "north america"), listOf(
            -140f to 69f, -95f to 70f, -62f to 60f, -55f to 50f, -67f to 45f, -95f to 49f, -124f to 49f, -140f to 60f, -140f to 69f
        )),
        GeoPoly("Brazil", listOf("brazil", "south america", "amazon"), listOf(
            -73f to -7f, -60f to 4f, -50f to 1f, -35f to -6f, -38f to -15f, -48f to -26f,
            -57f to -30f, -58f to -20f, -65f to -12f, -73f to -7f
        )),
        GeoPoly("South America", listOf("argentina", "chile", "peru", "andes"), listOf(
            -80f to 9f, -70f to 11f, -60f to 4f, -57f to -30f, -68f to -54f, -74f to -48f, -71f to -18f, -81f to -5f, -80f to 9f
        )),
        GeoPoly("Europe", listOf("europe", "uk", "london", "paris", "france", "germany", "italy", "spain"), listOf(
            -9f to 37f, -9f to 43f, -2f to 48f, -5f to 54f, 2f to 58f, 10f to 58f,
            18f to 68f, 30f to 69f, 30f to 46f, 23f to 37f, 14f to 40f, 5f to 43f, -9f to 37f
        )),
        GeoPoly("Russia", listOf("russia", "moscow", "siberia", "eurasia"), listOf(
            30f to 69f, 70f to 73f, 130f to 72f, 175f to 66f, 160f to 54f, 135f to 43f,
            115f to 50f, 85f to 49f, 55f to 51f, 38f to 47f, 30f to 55f, 30f to 69f
        )),
        GeoPoly("China", listOf("china", "beijing", "east asia", "asia"), listOf(
            75f to 39f, 88f to 48f, 120f to 50f, 134f to 48f, 122f to 38f, 121f to 31f,
            114f to 22f, 102f to 21f, 96f to 28f, 81f to 30f, 75f to 39f
        )),
        GeoPoly("Japan", listOf("japan", "tokyo", "pacific"), listOf(
            130f to 31f, 136f to 34f, 141f to 36f, 145f to 44f, 140f to 42f, 135f to 36f, 130f to 31f
        )),
        GeoPoly("Middle East", listOf("middle east", "arabia", "egypt", "dubai", "iran"), listOf(
            34f to 32f, 45f to 38f, 60f to 36f, 58f to 22f, 44f to 13f, 35f to 22f, 34f to 32f
        )),
        GeoPoly("Africa", listOf("africa", "sahara", "cairo", "kenya", "nile"), listOf(
            -17f to 15f, -6f to 35f, 10f to 37f, 33f to 31f, 43f to 12f, 51f to 11f,
            40f to -12f, 32f to -28f, 20f to -35f, 12f to -18f, 9f to 4f, -8f to 5f, -17f to 15f
        )),
        GeoPoly("Australia", listOf("australia", "sydney", "oceania"), listOf(
            114f to -22f, 130f to -12f, 143f to -11f, 153f to -27f, 148f to -38f,
            136f to -35f, 115f to -34f, 114f to -22f
        ))
    )

    private val cities = listOf(
        GeoCity("India", listOf("india", "delhi", "mumbai", "asia"), 77.2f, 24.5f),
        GeoCity("Europe", listOf("europe", "london", "paris", "uk", "germany", "france"), 10.0f, 49.5f),
        GeoCity("USA", listOf("usa", "america", "americas", "new york", "washington"), -96.0f, 39.0f),
        GeoCity("China", listOf("china", "beijing"), 112.0f, 35.0f),
        GeoCity("Japan", listOf("japan", "tokyo", "pacific"), 139.7f, 35.7f),
        GeoCity("Russia", listOf("russia", "moscow"), 55.0f, 58.0f),
        GeoCity("Africa", listOf("africa", "cairo", "egypt"), 22.0f, 4.0f),
        GeoCity("Brazil", listOf("brazil", "south america"), -52.0f, -14.0f),
        GeoCity("Australia", listOf("australia", "sydney"), 134.0f, -25.0f),
        GeoCity("Atlantic", listOf("atlantic"), -35.0f, 26.0f),
        GeoCity("Pacific", listOf("pacific", "ocean"), -145.0f, 12.0f)
    )

    fun drawRealWorldMap(
        canvas: Canvas,
        width: Int,
        height: Int,
        calloutText: String,
        elapsedMs: Long,
        progress: Float,
        unit: Float,
        accentHex: Int,
        customTypeface: Typeface? = null
    ) {
        val boxW = width * 0.84f
        val boxH = 310f * unit
        val left = (width - boxW) / 2f
        val top = height * 0.52f
        val card = RectF(left, top, left + boxW, top + boxH)

        // Parse Origin -> Destination from calloutText
        val rawParts = calloutText.split("->", "→", " to ", "|").map { it.trim() }.filter { it.isNotEmpty() }
        val originCity = findCity(rawParts.getOrNull(0) ?: calloutText) ?: cities[0] // India
        val destCity = findCity(rawParts.getOrNull(1) ?: "") ?: if (originCity.name == "India") cities[1] else cities[2]

        // Compute smooth zoom bounds framing origin & destination (or full globe)
        val minLon = (min(originCity.lon, destCity.lon) - 42f).coerceIn(-175f, 140f)
        val maxLon = (max(originCity.lon, destCity.lon) + 42f).coerceIn(minLon + 80f, 180f)
        val minLat = (min(originCity.lat, destCity.lat) - 28f).coerceIn(-62f, 50f)
        val maxLat = (max(originCity.lat, destCity.lat) + 28f).coerceIn(minLat + 46f, 80f)

        // Gently zoom from full world into the target corridor over the first 45% of scene
        val zoomT = (progress / 0.45f).coerceIn(0f, 1f)
        val curMinLon = -170f + (minLon - (-170f)) * zoomT
        val curMaxLon = 175f + (maxLon - 175f) * zoomT
        val curMinLat = -58f + (minLat - (-58f)) * zoomT
        val curMaxLat = 76f + (maxLat - 76f) * zoomT

        fun projX(lon: Float): Float {
            val f = (lon - curMinLon) / max(1f, curMaxLon - curMinLon)
            return left + 16f * unit + f * (boxW - 32f * unit)
        }
        fun projY(lat: Float): Float {
            val f = (curMaxLat - lat) / max(1f, curMaxLat - curMinLat)
            return top + 18f * unit + f * (boxH - 58f * unit)
        }

        // Map ocean card & border
        val oceanBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2081424.toInt() }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f * unit; color = accentHex
        }
        canvas.drawRoundRect(card, 18f * unit, 18f * unit, oceanBg)

        canvas.save()
        canvas.clipRect(RectF(left + 6f * unit, top + 6f * unit, left + boxW - 6f * unit, top + boxH - 42f * unit))

        // Graticule lat/lon grid
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2238BDF8; strokeWidth = 1.5f * unit }
        var glon = -150f
        while (glon <= 150f) {
            val x = projX(glon)
            canvas.drawLine(x, top, x, top + boxH, gridP)
            glon += 30f
        }
        var glat = -60f
        while (glat <= 60f) {
            val y = projY(glat)
            canvas.drawLine(left, y, left + boxW, y, gridP)
            glat += 30f
        }

        // Draw real country polygons with highlight on origin & destination regions
        val baseFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B334D.toInt(); style = Paint.Style.FILL }
        val baseStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF385A7C.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f * unit }
        val originFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex; alpha = 210; style = Paint.Style.FILL }
        val destFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt(); alpha = 205; style = Paint.Style.FILL }

        val queryLower = calloutText.lowercase()
        for (poly in polygons) {
            val path = Path()
            poly.coords.forEachIndexed { idx, (lon, lat) ->
                val x = projX(lon)
                val y = projY(lat)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val isOrigin = poly.name.equals(originCity.name, true) || poly.aliases.any { queryLower.contains(it) && rawParts.getOrNull(0)?.lowercase()?.contains(it) == true }
            val isDest = poly.name.equals(destCity.name, true) || poly.aliases.any { rawParts.getOrNull(1)?.lowercase()?.contains(it) == true }
            canvas.drawPath(path, when {
                isOrigin -> originFill
                isDest -> destFill
                else -> baseFill
            })
            canvas.drawPath(path, baseStroke)
        }

        // Animated curved flight/trade route arc
        val routeT = ((progress - 0.15f) / 0.70f).coerceIn(0f, 1f)
        val p1x = projX(originCity.lon)
        val p1y = projY(originCity.lat)
        val p2x = projX(destCity.lon)
        val p2y = projY(destCity.lat)
        val curX = p1x + (p2x - p1x) * routeT
        val curY = p1y + (p2y - p1y) * routeT - sin(routeT * PI).toFloat() * 44f * unit

        val arcPath = Path().apply {
            moveTo(p1x, p1y)
            quadTo((p1x + curX) / 2f, min(p1y, curY) - 36f * unit * routeT, curX, curY)
        }
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f * unit
            color = accentHex
            pathEffect = DashPathEffect(floatArrayOf(14f * unit, 9f * unit), 0f)
        }
        canvas.drawPath(arcPath, arcPaint)

        // Pulsing city pins
        val pulse = 1f + 0.28f * sin(elapsedMs / 130.0).toFloat()
        val pinGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FF3B30 }
        val pinCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF3B30.toInt() }
        canvas.drawCircle(p1x, p1y, 16f * unit * pulse, pinGlow)
        canvas.drawCircle(p1x, p1y, 7.5f * unit, pinCore)
        canvas.drawCircle(curX, curY, 16f * unit * pulse, pinGlow)
        canvas.drawCircle(curX, curY, 7.5f * unit, pinCore)

        canvas.restore()
        canvas.drawRoundRect(card, 18f * unit, 18f * unit, borderP)

        // Bottom telemetry bar with route label + coordinates
        val routeText = calloutText.ifBlank { "${originCity.name} → ${destCity.name}" }.uppercase()
        val coordText = String.format("%.1f°, %.1f° → %.1f°, %.1f°", originCity.lat, originCity.lon, destCity.lat, destCity.lon)
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f * unit
            typeface = customTypeface ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(routeText.take(26), left + 20f * unit, top + boxH - 14f * unit, lblP)
        val coordP = Paint(lblP).apply {
            color = accentHex
            textSize = 20f * unit
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(coordText, left + boxW - 20f * unit, top + boxH - 14f * unit, coordP)
    }

    private fun findCity(text: String): GeoCity? {
        val l = text.lowercase()
        if (l.isBlank()) return null
        return cities.firstOrNull { c -> l.contains(c.name.lowercase()) || c.aliases.any { l.contains(it) } }
    }
}
