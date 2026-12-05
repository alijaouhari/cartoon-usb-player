package com.cartoonplayer.app

import com.cartoonplayer.app.art.FrameQuality
import com.cartoonplayer.app.data.ContinueLogic
import com.cartoonplayer.app.data.EpisodeEntity
import com.cartoonplayer.app.data.PinHasher
import com.cartoonplayer.app.data.ProgressEntity
import com.cartoonplayer.app.data.ProgressRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun ep(n: Int) = EpisodeEntity(
    id = "S/e$n.mp4", showId = "S", seasonName = "", seasonOrder = 0, episodeNumber = n,
    orderIndex = n - 1, title = "e$n", uri = "u$n", size = 1, modified = 1,
    posterUri = null, thumbPath = null, thumbState = 0,
)

private fun prog(n: Int, pos: Long, dur: Long, watched: Boolean, at: Long) =
    ProgressEntity("S/e$n.mp4", pos, dur, watched, at)

class ProgressRulesTest {
    private val min = 60_000L

    @Test
    fun watchedAt95Percent() {
        assertFalse(ProgressRules.isWatched(94 * min / 100, min))
        assertTrue(ProgressRules.isWatched(95 * min / 100, min))
    }

    @Test
    fun lastTwentySecondsOfLongEpisodeCountAsWatched() {
        val dur = 30 * min
        assertTrue(ProgressRules.isWatched(dur - 15_000, dur))
        assertFalse(ProgressRules.isWatched(dur - 100_000, dur))
    }

    @Test
    fun unknownDurationIsNeverWatched() {
        assertFalse(ProgressRules.isWatched(10_000, 0))
    }

    @Test
    fun endedAlwaysWatchedAndResets() {
        val p = ProgressRules.build("x", 123, 1000, ended = true, now = 5)
        assertTrue(p.watched)
        assertEquals(0L, p.positionMs)
    }

    @Test
    fun tinyPositionIsNotSaved() {
        val p = ProgressRules.build("x", 2_000, 20 * min, ended = false, now = 5)
        assertFalse(p.watched)
        assertEquals(0L, p.positionMs)
        assertEquals(0L, ProgressRules.resumePosition(p))
    }

    @Test
    fun midEpisodeResumes() {
        val p = ProgressRules.build("x", 5 * min, 20 * min, ended = false, now = 5)
        assertEquals(5 * min, ProgressRules.resumePosition(p))
        assertEquals(0.25f, ProgressRules.fraction(p), 0.001f)
    }
}

class ContinueLogicTest {
    private val eps = listOf(ep(1), ep(2), ep(3))

    @Test
    fun noHistoryStartsAtFirst() {
        val p = ContinueLogic.pick(eps, emptyMap())!!
        assertEquals(1, p.episode.episodeNumber)
        assertFalse(p.hasHistory)
    }

    @Test
    fun partialEpisodeResumes() {
        val p = ContinueLogic.pick(eps, mapOf(eps[1].id to prog(2, 90_000, 600_000, false, 10)))!!
        assertEquals(2, p.episode.episodeNumber)
        assertTrue(p.resume)
        assertTrue(p.fraction > 0f)
    }

    @Test
    fun finishedEpisodeMovesToNextUnwatched() {
        val progress = mapOf(
            eps[0].id to prog(1, 0, 600_000, true, 5),
            eps[1].id to prog(2, 0, 600_000, true, 10),
        )
        val p = ContinueLogic.pick(eps, progress)!!
        assertEquals(3, p.episode.episodeNumber)
        assertFalse(p.resume)
        assertFalse(p.allWatched)
    }

    @Test
    fun allWatchedRestartsFromFirst() {
        val progress = eps.mapIndexed { i, e -> e.id to prog(i + 1, 0, 1000, true, i.toLong()) }.toMap()
        val p = ContinueLogic.pick(eps, progress)!!
        assertTrue(p.allWatched)
        assertEquals(1, p.episode.episodeNumber)
    }

    @Test
    fun emptyShowHasNoPick() {
        assertNull(ContinueLogic.pick(emptyList(), emptyMap()))
    }
}

class FrameQualityTest {
    @Test
    fun blackFrameRejected() {
        val (m, s) = FrameQuality.stats(IntArray(100) { 2 })
        assertFalse(FrameQuality.isUsable(m, s))
    }

    @Test
    fun flatGreyFrameRejected() {
        val (m, s) = FrameQuality.stats(IntArray(100) { 120 })
        assertFalse(FrameQuality.isUsable(m, s))
    }

    @Test
    fun whiteFrameRejected() {
        val (m, s) = FrameQuality.stats(IntArray(100) { 252 })
        assertFalse(FrameQuality.isUsable(m, s))
    }

    @Test
    fun variedFrameAccepted() {
        val (m, s) = FrameQuality.stats(IntArray(100) { if (it % 2 == 0) 60 else 180 })
        assertTrue(FrameQuality.isUsable(m, s))
    }
}

class PinHasherTest {
    @Test
    fun correctPinMatchesWrongDoesNot() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash(salt, "1234")
        assertTrue(PinHasher.matches(salt, hash, "1234"))
        assertFalse(PinHasher.matches(salt, hash, "1235"))
        assertFalse(PinHasher.matches(null, null, "1234"))
    }
}
