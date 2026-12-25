package com.emom.timer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutTimelineTest {
    private fun timeline(interval: Int, rounds: Int, rest: Int = 0) =
        WorkoutTimeline(TimerConfig("id", "t", interval, rounds, rest))

    @Test fun totalWithoutRest() {
        assertEquals(600_000, timeline(1, 10).totalMs)
        assertEquals(900_000, timeline(3, 5).totalMs)
    }

    @Test fun totalExcludesRestAfterLastRound() {
        val t = timeline(1, 10, 1)
        assertEquals(19 * 60_000L, t.totalMs)
        assertEquals(19, t.config.totalMinutes)
        assertEquals(Phase.WORK, t.segments.last().phase)
    }

    @Test fun singleRoundHasNoRest() = assertEquals(60_000, timeline(1, 1, 5).totalMs)

    @Test fun boundariesBelongToTheNextSegment() {
        val t = timeline(1, 2, 1)
        fun at(ms: Long) = t.positionAt(ms).segment.let { it.phase to it.round }
        assertEquals(Phase.WORK to 1, at(0))
        assertEquals(Phase.WORK to 1, at(59_999))
        assertEquals(Phase.REST to 1, at(60_000))
        assertEquals(Phase.REST to 1, at(119_999))
        assertEquals(Phase.WORK to 2, at(120_000))
    }

    @Test fun remainingAndProgress() {
        val p = timeline(2, 3).positionAt(150_000)
        assertEquals(2, p.segment.round)
        assertEquals(90_000, p.remainingMs)
        assertEquals(0.25f, p.progress, 0.0001f)
    }

    @Test fun outOfRangeTimesAreClamped() {
        val t = timeline(1, 2)
        assertEquals(10_000, t.positionAt(-99_999).remainingMs)
        assertEquals(0, t.positionAt(999_999).remainingMs)
        assertEquals(1f, t.positionAt(999_999).progress, 0f)
    }

    @Test fun preparationComesBeforeZeroAndIsNotCounted() {
        val t = timeline(1, 2)
        assertEquals(120_000, t.totalMs)
        assertEquals(Phase.PREPARE, t.positionAt(-1).segment.phase)
        assertEquals(4_000, t.positionAt(-4_000).remainingMs)
        assertEquals(0L, t.roundStartMs(1))
    }

    @Test fun roundStarts() {
        val t = timeline(2, 3, 1)
        assertEquals(180_000L, t.roundStartMs(2))
        assertNull(t.roundStartMs(4))
        assertNull(t.roundStartMs(0))
    }
}
