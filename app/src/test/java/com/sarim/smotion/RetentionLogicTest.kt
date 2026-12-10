package com.sarim.smotion

import com.sarim.smotion.audio.BeatGrid
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.render.RetentionMotionKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RetentionLogicTest {

    @Test fun beatGridFinds120Bpm() {
        // 20 ms bins, a hit every 500 ms starting at 100 ms.
        val env = List(1500) { i -> if (i >= 5 && (i - 5) % 25 == 0) 1f else 0.05f }
        val g = BeatGrid.fromEnvelope(env)
        assertNotNull(g)
        assertEquals(500L, g!!.periodMs)
        assertEquals(100L, g.phaseMs)
        assertEquals(600L, g.nextBeat(550))
        assertEquals(600L, g.nearestBeat(640))
    }

    @Test fun flatAudioHasNoBeat() {
        assertNull(BeatGrid.fromEnvelope(List(1500) { 0.3f }))
    }

    @Test fun cutsSnapOnlyWhenClose() {
        val g = BeatGrid.Grid(500, 0)
        fun sc(id: Int, s: Long, e: Long) = SceneBeat(id, "x", "x", "", animation = MotionPreset.POP_IN, startMs = s, endMs = e, words = emptyList(), assets = emptyList())
        val out = BeatGrid.snapCuts(listOf(sc(1, 0, 2_100), sc(2, 2_100, 4_260), sc(3, 4_260, 6_000)), g)
        assertEquals(2_000L, out[0].endMs); assertEquals(2_000L, out[1].startMs)
        assertEquals(4_260L, out[1].endMs) // 240 ms from a beat: left alone
    }

    @Test fun statsSkipYearsAndCatchUnits() {
        assertNull(RetentionMotionKit.statFor("In 1990 the war ended"))
        assertNull(RetentionMotionKit.statFor("The 1990s were wild"))
        assertEquals(3.0, RetentionMotionKit.statFor("About 3 million people moved")!!.value, 0.0)
        assertEquals("million", RetentionMotionKit.statFor("About 3 million people moved")!!.unitWord)
        assertEquals("%", RetentionMotionKit.statFor("Nearly 70% of coffee")!!.unitWord)
        assertEquals(1500.0, RetentionMotionKit.statFor("It cost 1,500 coins")!!.value, 0.0)
    }

    @Test fun keyWordsAndPointers() {
        assertTrue(RetentionMotionKit.isKeyWord("Ethiopia,", 3))
        assertTrue(RetentionMotionKit.isKeyWord("850", 0))
        assertFalse(RetentionMotionKit.isKeyWord("The", 0))
        assertFalse(RetentionMotionKit.isKeyWord("coffee", 4))
        assertTrue(RetentionMotionKit.wantsPointer("Look at this goat"))
        assertFalse(RetentionMotionKit.wantsPointer("Coffee spread across the world"))
    }
}
