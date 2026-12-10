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

    @Test fun motionSoundsMatchMoves() {
        val sc = SceneBeat(1, "Look at this goat in Ethiopia, about 3 million of them", "GOATS", "", animation = MotionPreset.POP_IN,
            startMs = 1_000, endMs = 5_000, words = emptyList(), assets = emptyList())
        val ev = RetentionMotionKit.motionSfx(sc, 0, 3, null, typewriterHeadline = true)
        val kinds = ev.map { it.second }.toSet()
        assertTrue(kinds.containsAll(listOf(RetentionMotionKit.Sfx.THUMP, RetentionMotionKit.Sfx.UNFOLD, RetentionMotionKit.Sfx.POP,
            RetentionMotionKit.Sfx.MARKER, RetentionMotionKit.Sfx.WHOOSH, RetentionMotionKit.Sfx.KEY, RetentionMotionKit.Sfx.BELL)))
        assertTrue(ev.contains(4_700L to RetentionMotionKit.Sfx.WHOOSH))
        assertTrue(ev.contains(3_500L to RetentionMotionKit.Sfx.THUMP))
        assertEquals(5, ev.count { it.second == RetentionMotionKit.Sfx.KEY })
    }

    @Test fun boilStaysTiny() {
        for (step in 0..200) {
            val (dx, dy, r) = RetentionMotionKit.boil(step, 42, 1f)
            assertTrue(kotlin.math.abs(dx) <= 1.6f && kotlin.math.abs(dy) <= 1.6f && kotlin.math.abs(r) <= 0.8f)
        }
        assertEquals(RetentionMotionKit.boil(4, 9, 1f), RetentionMotionKit.boil(5, 9, 1f)) // holds 2 frames
    }

    @Test fun typewriterOnlyWhenScriptSaysSo() {
        fun sc(line: String) = SceneBeat(1, line, "", "", animation = MotionPreset.POP_IN, startMs = 0, endMs = 3_000, words = emptyList(), assets = emptyList())
        assertTrue(RetentionMotionKit.wantsTypewriter(sc("He wrote a secret letter to the king")))
        assertTrue(RetentionMotionKit.wantsTypewriter(sc("The typewriter changed offices forever")))
        assertFalse(RetentionMotionKit.wantsTypewriter(sc("Coffee spread across the world")))
    }
}
