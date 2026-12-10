package com.sarim.smotion

import com.sarim.smotion.audio.OfflineNarratorDraft
import com.sarim.smotion.render.CinemaEditorialKit
import com.sarim.smotion.render.OfflineGeoMapRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmotionUniversalLogicTest {

    @Test
    fun calendarYearVsQuantityDetection() {
        assertTrue(CinemaEditorialKit.isLikelyCalendarYear(1587L, "1,587", "IN 1587, GOVERNOR JOHN WHITE"))
        assertTrue(CinemaEditorialKit.isLikelyCalendarYear(1969L, "1969", "APOLLO 11 LANDING"))
        assertFalse(CinemaEditorialKit.isLikelyCalendarYear(1587L, "$1,587", "COST"))
        assertFalse(CinemaEditorialKit.isLikelyCalendarYear(1500L, "1,500 people", "SETTLERS"))
        assertFalse(CinemaEditorialKit.isLikelyCalendarYear(115L, "115", "SETTLERS"))
    }

    @Test
    fun wordBoundaryTrimmingNeverSlicesMidWord() {
        assertEquals("IN 1587, GOVERNOR JOHN", CinemaEditorialKit.trimToWordBoundary("IN 1587, GOVERNOR JOHN WHITE", 26))
        assertEquals("SHORT", CinemaEditorialKit.trimToWordBoundary("SHORT", 26))
    }

    @Test
    fun ttsNormalizesAllCapsWordsButPreservesAcronyms() {
        assertEquals("Carved into a post: Croatoan.", OfflineNarratorDraft.normalizeForSpeech("Carved into a post: CROATOAN."))
        assertEquals("NASA and DARPA studied it.", OfflineNarratorDraft.normalizeForSpeech("NASA and DARPA studied it."))
    }

    @Test
    fun mapRouteDetectsTwoDistinctPlacesAndIgnoresGenericOcean() {
        assertEquals("England -> Roanoke", OfflineGeoMapRenderer.detectRouteBetweenPlaces("He sailed from England to Roanoke Island."))
        assertNull(OfflineGeoMapRenderer.detectNamedPlace("Supplies ran low across the ocean."))
    }

    @Test
    fun youtubeUploadPackContainsAllCreatorSections() {
        val pack = com.sarim.smotion.storage.YouTubeExportHelper.buildYouTubeUploadPack(
            projectTitle = "The 1587 Mystery of Roanoke",
            channelName = "What, If and Why?",
            scriptText = "What really happened to 115 settlers on Roanoke Island?",
            scenes = emptyList()
        )
        assertTrue(pack.contains("=== TITLE ==="))
        assertTrue(pack.contains("=== DESCRIPTION ==="))
        assertTrue(pack.contains("=== PINNED COMMENT ==="))
        assertTrue(pack.contains("=== YOUTUBE TAGS ==="))
    }
}
