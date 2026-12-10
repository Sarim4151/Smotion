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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Cinema-Grade Offline Vector Cartography Renderer (Vox / Johnny Harris Documentary Style).
 * - High-detail multi-vertex country & island polygons smoothed with quadratic Bezier curves.
 * - Bathymetric ocean radial gradient, graticule degree lines, soft coastal glow, and crisp borders.
 * - Auto-zooms smoothly into the origin -> destination corridor, highlights matched regions,
 *   draws an animated glowing great-circle route arc with directional arrow, and places
 *   non-overlapping city callout badges strictly inside `bounds`.
 */
object OfflineGeoMapRenderer {

    private data class GeoPoly(val name: String, val aliases: List<String>, val coords: List<Pair<Float, Float>>)
    private data class GeoCity(val name: String, val aliases: List<String>, val lon: Float, val lat: Float)

    private val polygons = listOf(
        // High-detail India + Peninsula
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
        // Continental Europe (Iberia, France, Italy boot, Balkans, Germany, Poland)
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
        GeoPoly("Middle East", listOf("middle east", "arabia", "dubai", "iran", "turkey", "egypt", "yemen", "iraq", "saudi arabia", "israel", "mecca"), listOf(
            26.5f to 39.8f, 36.0f to 41.6f, 44.0f to 40.0f, 49.0f to 38.2f, 54.0f to 37.0f,
            61.2f to 35.5f, 61.5f to 25.2f, 56.4f to 26.2f, 59.8f to 22.5f, 53.0f to 16.5f,
            45.0f to 12.8f, 43.3f to 12.7f, 41.0f to 18.5f, 38.2f to 23.0f, 34.8f to 29.5f,
            35.5f to 33.5f, 36.0f to 36.8f, 30.0f to 36.4f, 26.8f to 38.4f, 26.5f to 39.8f
        )),
        // High-detail Africa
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
        // Japan Archipelago
        GeoPoly("Japan", listOf("japan", "tokyo", "pacific"), listOf(
            130.2f to 31.4f, 132.0f to 33.4f, 135.8f to 34.4f, 139.8f to 35.5f, 141.0f to 38.5f,
            141.8f to 41.4f, 145.4f to 43.8f, 142.0f to 45.2f, 140.0f to 42.2f, 139.5f to 38.0f,
            136.6f to 36.8f, 131.5f to 34.2f, 130.2f to 31.4f
        )),
        // High-detail USA
        GeoPoly("USA", listOf("usa", "america", "united states", "new york", "washington", "americas"), listOf(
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
        GeoCity("India", listOf("india", "delhi", "mumbai", "south asia", "asia"), 77.2f, 24.5f),
        GeoCity("Europe", listOf("europe", "london", "paris", "uk", "germany", "france", "italy"), 10.5f, 49.0f),
        GeoCity("USA", listOf("usa", "america", "americas", "new york", "washington"), -96.5f, 39.2f),
        GeoCity("China", listOf("china", "beijing", "shanghai"), 113.5f, 34.8f),
        GeoCity("Japan", listOf("japan", "tokyo"), 139.7f, 35.7f),
        GeoCity("Russia", listOf("russia", "moscow"), 52.0f, 57.0f),
        GeoCity("Africa", listOf("africa", "cairo", "egypt", "kenya"), 21.0f, 5.0f),
        GeoCity("Brazil", listOf("brazil", "south america", "amazon"), -51.5f, -13.5f),
        GeoCity("Australia", listOf("australia", "sydney", "oceania"), 134.5f, -25.2f),
        GeoCity("Middle East", listOf("middle east", "dubai", "arabia"), 47.0f, 24.5f),
        GeoCity("Atlantic", listOf("atlantic"), -35.0f, 26.0f),
        GeoCity("Pacific", listOf("pacific", "ocean"), -145.0f, 12.0f)
    )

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
        val boxW = bounds.width()
        val boxH = bounds.height()
        val left = bounds.left
        val top = bounds.top
        val card = RectF(left, top, left + boxW, top + boxH)

        // Parse Origin -> Destination from calloutText
        val rawParts = calloutText.split("->", "→", " to ", "|").map { it.trim() }.filter { it.isNotEmpty() }
        val originCity = findCity(rawParts.getOrNull(0) ?: calloutText) ?: cities[0]
        val destCity = findCity(rawParts.getOrNull(1) ?: "") ?: if (originCity.name == "India") cities[1] else cities[2]

        // Preserve geographic aspect ratio so continents are NEVER squished!
        val footerH = 44f * u
        val headerH = 32f * u
        val mapRect = RectF(left + 6f * u, top + headerH, left + boxW - 6f * u, top + boxH - footerH)
        val mapAspect = mapRect.width() / max(1f, mapRect.height())

        val midLon = (originCity.lon + destCity.lon) / 2f
        val midLat = (originCity.lat + destCity.lat) / 2f
        val baseLonSpan = (kotlin.math.abs(originCity.lon - destCity.lon) + 74f).coerceIn(105f, 240f)
        val targetLatSpan = (baseLonSpan / mapAspect).coerceIn(56f, 130f)
        val targetLonSpan = (targetLatSpan * mapAspect).coerceIn(105f, 330f)

        val zoomT = (progress / 0.42f).coerceIn(0f, 1f)
        val easeZoom = 1f - (1f - zoomT) * (1f - zoomT)
        val fullLonSpan = 340f
        val fullLatSpan = (fullLonSpan / mapAspect).coerceAtMost(145f)

        val curLonSpan = fullLonSpan + (targetLonSpan - fullLonSpan) * easeZoom
        val curLatSpan = fullLatSpan + (targetLatSpan - fullLatSpan) * easeZoom
        val curCenterLon = 15f + (midLon - 15f) * easeZoom
        val curCenterLat = 16f + (midLat - 16f) * easeZoom

        val curMinLon = (curCenterLon - curLonSpan / 2f).coerceIn(-180f, 120f)
        val curMaxLon = (curMinLon + curLonSpan).coerceAtMost(185f)
        val curMinLat = (curCenterLat - curLatSpan / 2f).coerceIn(-68f, 40f)
        val curMaxLat = (curMinLat + curLatSpan).coerceAtMost(84f)

        fun projX(lon: Float): Float {
            val f = (lon - curMinLon) / max(1f, curMaxLon - curMinLon)
            return mapRect.left + f * mapRect.width()
        }
        fun projY(lat: Float): Float {
            val f = (curMaxLat - lat) / max(1f, curMaxLat - curMinLat)
            return mapRect.top + f * mapRect.height()
        }

        // Card drop shadow
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
        canvas.drawRoundRect(RectF(left + 6f * u, top + 8f * u, left + boxW + 6f * u, top + boxH + 8f * u), 18f * u, 18f * u, shadowP)

        // Rich bathymetric ocean gradient
        val oceanBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                card.centerX(), card.centerY(), max(boxW, boxH) * 0.72f,
                intArrayOf(0xFF0E2A47.toInt(), 0xFF081A2E.toInt(), 0xFF040D1A.toInt()),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(card, 18f * u, 18f * u, oceanBg)

        // Top telemetry header strip inside card
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA040C18.toInt() }
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + headerH), 18f * u, 18f * u, headerBg)
        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7DD3FC.toInt()
            textSize = 15f * u
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("GEO-VECTOR // SAT-MAP", left + 14f * u, top + headerH - 9f * u, hdrP)
        val liveP = Paint(hdrP).apply { color = accentHex; textAlign = Paint.Align.RIGHT }
        canvas.drawText("LIVE TRACK", left + boxW - 14f * u, top + headerH - 9f * u, liveP)

        // Clip map viewport
        canvas.save()
        canvas.clipRect(mapRect)

        // Subtle graticule grid
        val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2238BDF8; strokeWidth = 1.2f * u }
        var glon = -150f
        while (glon <= 180f) {
            val x = projX(glon)
            canvas.drawLine(x, mapRect.top, x, mapRect.bottom, gridP)
            glon += 30f
        }
        var glat = -60f
        while (glat <= 75f) {
            val y = projY(glat)
            canvas.drawLine(mapRect.left, y, mapRect.right, y, gridP)
            glat += 25f
        }

        // High-craft layered country fills (coastal glow + elevated gradient + crisp border)
        val coastGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3338BDF8
            style = Paint.Style.STROKE
            strokeWidth = 5f * u
            strokeJoin = Paint.Join.ROUND
        }
        val baseFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                mapRect.left, mapRect.top, mapRect.left, mapRect.bottom,
                0xFF234263.toInt(), 0xFF172F49.toInt(), Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        val baseStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF5A8BB5.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * u
            strokeJoin = Paint.Join.ROUND
        }
        val originFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentHex
            alpha = 225
            style = Paint.Style.FILL
        }
        val originStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.4f * u
            strokeJoin = Paint.Join.ROUND
        }
        val destFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEF4444.toInt()
            alpha = 220
            style = Paint.Style.FILL
        }
        val destStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFCA5A5.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.4f * u
            strokeJoin = Paint.Join.ROUND
        }

        val q0 = rawParts.getOrNull(0)?.lowercase() ?: calloutText.lowercase()
        val q1 = rawParts.getOrNull(1)?.lowercase() ?: ""

        for (poly in polygons) {
            val path = buildSmoothGeoPath(poly.coords, ::projX, ::projY)
            val isOrigin = poly.name.equals(originCity.name, true) ||
                (q0.isNotBlank() && poly.aliases.any { q0.contains(it) })
            val isDest = !isOrigin && (poly.name.equals(destCity.name, true) ||
                (q1.isNotBlank() && poly.aliases.any { q1.contains(it) }))

            canvas.drawPath(path, coastGlow)
            when {
                isOrigin -> {
                    canvas.drawPath(path, originFill)
                    canvas.drawPath(path, originStroke)
                }
                isDest -> {
                    canvas.drawPath(path, destFill)
                    canvas.drawPath(path, destStroke)
                }
                else -> {
                    canvas.drawPath(path, baseFill)
                    canvas.drawPath(path, baseStroke)
                }
            }
        }

        // Animated curved great-circle flight/trade route arc
        val routeT = ((progress - 0.12f) / 0.72f).coerceIn(0f, 1f)
        val p1x = projX(originCity.lon)
        val p1y = projY(originCity.lat)
        val p2x = projX(destCity.lon)
        val p2y = projY(destCity.lat)
        val lift = min(mapRect.height() * 0.28f, 54f * u)
        val ctrlX = (p1x + p2x) / 2f
        val ctrlY = min(p1y, p2y) - lift

        // Sample quadratic Bezier up to routeT for smooth tip position & tangent
        val invT = 1f - routeT
        val curX = invT * invT * p1x + 2f * invT * routeT * ctrlX + routeT * routeT * p2x
        val curY = invT * invT * p1y + 2f * invT * routeT * ctrlY + routeT * routeT * p2y

        val arcPath = Path().apply {
            moveTo(p1x, p1y)
            val segs = 24
            for (k in 1..segs) {
                val ft = (k / segs.toFloat()) * routeT
                val it = 1f - ft
                val sx = it * it * p1x + 2f * it * ft * ctrlX + ft * ft * p2x
                val sy = it * it * p1y + 2f * it * ft * ctrlY + ft * ft * p2y
                lineTo(sx, sy)
            }
        }
        val arcGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f * u
            color = accentHex
            alpha = 75
            strokeCap = Paint.Cap.ROUND
        }
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.8f * u
            color = accentHex
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(12f * u, 7f * u), 0f)
        }
        canvas.drawPath(arcPath, arcGlow)
        canvas.drawPath(arcPath, arcPaint)

        // Pulsing radar rings & crisp city pins
        val pulse = 1f + 0.35f * sin(elapsedMs / 130.0).toFloat()
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * u; color = accentHex; alpha = 160
        }
        val pinCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val pinAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF3B30.toInt() }

        canvas.drawCircle(p1x, p1y, 14f * u * pulse, ringP)
        canvas.drawCircle(p1x, p1y, 6.5f * u, pinAccent)
        canvas.drawCircle(p1x, p1y, 3f * u, pinCore)

        // Directional arrow tip at moving head of route
        if (routeT > 0.05f) {
            val dx = 2f * invT * (ctrlX - p1x) + 2f * routeT * (p2x - ctrlX)
            val dy = 2f * invT * (ctrlY - p1y) + 2f * routeT * (p2y - ctrlY)
            val ang = atan2(dy.toDouble(), dx.toDouble()).toFloat()
            val headLen = 13f * u
            val arrowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
            val tri = Path().apply {
                moveTo(curX + cos(ang) * headLen, curY + sin(ang) * headLen)
                lineTo(curX + cos(ang + 2.45f) * headLen * 0.72f, curY + sin(ang + 2.45f) * headLen * 0.72f)
                lineTo(curX + cos(ang - 2.45f) * headLen * 0.72f, curY + sin(ang - 2.45f) * headLen * 0.72f)
                close()
            }
            canvas.drawPath(tri, arrowP)
        }

        // Crisp floating city badges (clamped inside mapRect so they never clip)
        drawCityBadge(canvas, mapRect, p1x, p1y + 22f * u, originCity.name.uppercase(), accentHex, u)
        if (routeT > 0.45f) {
            drawCityBadge(canvas, mapRect, p2x, p2y - 22f * u, destCity.name.uppercase(), 0xFFEF4444.toInt(), u)
        }

        canvas.restore()

        // Card outer border
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3f * u; color = accentHex
        }
        canvas.drawRoundRect(card, 18f * u, 18f * u, borderP)

        // Bottom telemetry bar (clean dark strip with auto-fit route & coordinates)
        val routeText = calloutText.ifBlank { "${originCity.name} → ${destCity.name}" }.uppercase()
        val coordText = String.format("%.0f°N %.0f°E → %.0f°N %.0f°E", originCity.lat, originCity.lon, destCity.lat, destCity.lon)
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = customTypeface ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val leftMaxW = boxW * 0.52f - 18f * u
        FrameLayoutEngine.fitTextSize(lblP, routeText, leftMaxW, 20f * u, 13f * u)
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(lblP, routeText, leftMaxW), left + 14f * u, top + boxH - 14f * u, lblP)

        val coordP = Paint(lblP).apply {
            color = accentHex
            textAlign = Paint.Align.RIGHT
        }
        val rightMaxW = boxW * 0.44f - 18f * u
        FrameLayoutEngine.fitTextSize(coordP, coordText, rightMaxW, 17f * u, 11f * u)
        canvas.drawText(FrameLayoutEngine.ellipsizeToFit(coordP, coordText, rightMaxW), left + boxW - 14f * u, top + boxH - 14f * u, coordP)
    }

    // ---------------------------------------------------------------- paper country zoom (auto when a place is named)

    // Too vague (or a brand) to zoom on by themselves.
    private val genericAliases = setOf("asia", "pacific", "eurasia", "oceania", "americas", "america", "arctic", "amazon", "europe")

    /** Name of the place the line mentions (longest whole-word alias wins), or null. */
    fun namedPlace(text: String): String? {
        val l = " " + text.lowercase().replace(Regex("[^a-z ]"), " ") + " "
        var best: GeoPoly? = null
        var bestLen = 0
        for (poly in polygons) for (a in poly.aliases) {
            if (a in genericAliases || a.length <= bestLen) continue
            if (l.contains(" $a ")) { best = poly; bestLen = a.length }
        }
        return best?.name
    }

    /**
     * Johnny-Harris-style paper map: a circle mask grows to reveal a cream paper world map,
     * the camera zooms onto [placeName], the country lifts as an accent paper cutout and a pin + tape label lands.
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
        val target = polygons.firstOrNull { it.name == placeName } ?: return
        val u = unit * FrameLayoutEngine.slotScale(bounds, unit)
        val reveal = (elapsedMs / 550f).coerceIn(0f, 1f)
        if (reveal <= 0f) return
        val easeR = 1f - (1f - reveal) * (1f - reveal) * (1f - reveal)

        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
        canvas.drawRoundRect(RectF(bounds.left + 6f * u, bounds.top + 8f * u, bounds.right + 6f * u, bounds.bottom + 8f * u), 14f * u, 14f * u, shadowP)

        canvas.save()
        val clip = Path().apply {
            addCircle(bounds.centerX(), bounds.centerY(), easeR * kotlin.math.hypot(bounds.width(), bounds.height()) / 2f, Path.Direction.CW)
        }
        canvas.clipPath(clip)
        canvas.clipRect(bounds)
        canvas.drawRect(bounds, Paint().apply { color = 0xFFF2E6CB.toInt() })
        // Ocean hatching like an old printed atlas.
        val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2A3B5B7A; strokeWidth = 1.4f * u }
        var hy = bounds.top
        while (hy < bounds.bottom) { canvas.drawLine(bounds.left, hy, bounds.right, hy, hatch); hy += 9f * u }

        // Zoom world -> country bbox.
        val minLon = target.coords.minOf { it.first }; val maxLon = target.coords.maxOf { it.first }
        val minLat = target.coords.minOf { it.second }; val maxLat = target.coords.maxOf { it.second }
        val aspect = bounds.width() / max(1f, bounds.height())
        var tLonSpan = (maxLon - minLon) * 2.2f + 8f
        var tLatSpan = (maxLat - minLat) * 2.2f + 6f
        if (tLonSpan / tLatSpan < aspect) tLonSpan = tLatSpan * aspect else tLatSpan = tLonSpan / aspect
        val wLonSpan = 340f
        val wLatSpan = wLonSpan / aspect
        val zt = ((progress - 0.12f) / 0.45f).coerceIn(0f, 1f)
        val z = zt * zt * (3f - 2f * zt)
        val cLon = 15f + ((minLon + maxLon) / 2f - 15f) * z
        val cLat = 18f + ((minLat + maxLat) / 2f - 18f) * z
        val lonSpan = wLonSpan + (tLonSpan - wLonSpan) * z
        val latSpan = wLatSpan + (tLatSpan - wLatSpan) * z
        val projX = { lon: Float -> bounds.left + ((lon - (cLon - lonSpan / 2f)) / lonSpan) * bounds.width() }
        val projY = { lat: Float -> bounds.top + (((cLat + latSpan / 2f) - lat) / latSpan) * bounds.height() }

        val land = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD8C291.toInt() }
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4A3A28.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f * u; strokeJoin = Paint.Join.ROUND
        }
        for (poly in polygons) {
            if (poly === target) continue
            val path = buildSmoothGeoPath(poly.coords, projX, projY)
            canvas.drawPath(path, land)
            canvas.drawPath(path, ink)
        }
        // Target country lifts off the page as a paper cutout.
        val lift = (6f * u) * z
        val tPath = buildSmoothGeoPath(target.coords, projX, projY)
        canvas.save(); canvas.translate(lift * 0.6f, lift); canvas.drawPath(tPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }); canvas.restore()
        canvas.save(); canvas.translate(-lift * 0.3f, -lift * 0.5f)
        canvas.drawPath(tPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex })
        canvas.drawPath(tPath, Paint(ink).apply { color = Color.WHITE; strokeWidth = 3.2f * u })
        canvas.restore()

        // Pin + tape label once the zoom lands.
        val pinT = ((progress - 0.55f) / 0.12f).coerceIn(0f, 1f)
        if (pinT > 0f) {
            val px = projX((minLon + maxLon) / 2f)
            val py = projY((minLat + maxLat) / 2f)
            val drop = (1f - pinT) * 40f * u
            canvas.drawCircle(px, py - drop, 9f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD7261E.toInt() })
            canvas.drawCircle(px, py - drop, 3.5f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1B1B1B.toInt(); textAlign = Paint.Align.CENTER
                typeface = customTypeface ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val text = placeName.uppercase()
            FrameLayoutEngine.fitTextSize(lbl, text, bounds.width() * 0.6f, 30f * u, 14f * u)
            val tw = lbl.measureText(text) + 26f * u
            val ty = (py - drop - 26f * u).coerceAtLeast(bounds.top + 30f * u)
            canvas.save()
            canvas.rotate(-3f, px, ty)
            canvas.drawRect(RectF(px - tw / 2f, ty - lbl.textSize, px + tw / 2f, ty + 10f * u), Paint().apply { color = 0xE6F7E27A.toInt() })
            canvas.drawText(text, px, ty, lbl)
            canvas.restore()
        }
        canvas.restore()
        canvas.drawRoundRect(bounds, 14f * u, 14f * u, Paint(ink).apply { color = 0xFF2B2117.toInt(); strokeWidth = 4f * u })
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

    private fun drawCityBadge(
        canvas: Canvas,
        mapRect: RectF,
        x: Float,
        y: Float,
        label: String,
        accent: Int,
        u: Float
    ) {
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f * u
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val tw = txtP.measureText(label)
        val bw = tw + 18f * u
        val bh = 24f * u
        val cx = x.coerceIn(mapRect.left + bw / 2f + 6f * u, mapRect.right - bw / 2f - 6f * u)
        val cy = y.coerceIn(mapRect.top + bh / 2f + 6f * u, mapRect.bottom - bh / 2f - 6f * u)
        val r = RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xDD060E1A.toInt() }
        val brd = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f * u; color = accent }
        canvas.drawRoundRect(r, 6f * u, 6f * u, bg)
        canvas.drawRoundRect(r, 6f * u, 6f * u, brd)
        val fm = txtP.fontMetrics
        canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, txtP)
    }

    private fun findCity(text: String): GeoCity? {
        val l = text.lowercase()
        if (l.isBlank()) return null
        return cities.firstOrNull { c -> l.contains(c.name.lowercase()) || c.aliases.any { l.contains(it) } }
    }
}
