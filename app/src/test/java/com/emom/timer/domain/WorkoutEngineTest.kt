package com.emom.timer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutEngineTest {
    private var now = 5_000L
    private val engine = WorkoutEngine { now }

    private fun load(interval: Int = 1, rounds: Int = 3, rest: Int = 0) =
        engine.load(TimerConfig("id", "t", interval, rounds, rest))

    private val elapsed get() = engine.state.value!!.elapsedAt(now)
    private val status get() = engine.state.value!!.status

    /** Advances the way the service does: sleep until the next event, then poll. */
    private fun runFor(ms: Long): List<Cue> {
        val end = now + ms
        val out = mutableListOf<Cue>()
        out += engine.poll()
        while (true) {
            val wait = engine.millisToNextEvent() ?: break
            if (now + wait > end) break
            now += wait
            out += engine.poll()
        }
        now = end
        return out
    }

    @Test fun everyCueFiresExactlyOnceOverAWholeWorkout() {
        load(interval = 2, rounds = 3, rest = 1)
        val expected = CueSchedule.forTimeline(engine.state.value!!.timeline).map { it.cue }
        engine.start()
        assertEquals(expected, runFor(10 * 60_000))
        assertEquals(Status.FINISHED, status)
        assertEquals(8 * 60_000L, elapsed)
        assertNull(engine.millisToNextEvent())
    }

    @Test fun pausedTimeDoesNotCount() {
        load()
        engine.start()
        runFor(20_000)
        engine.pause()
        now += 100_000
        assertEquals(20_000, elapsed)
        assertEquals(emptyList<Cue>(), engine.poll())
        engine.start()
        assertEquals(listOf(Cue.Midpoint), runFor(15_000))
        assertEquals(35_000, elapsed)
    }

    @Test fun lateWakeUpDropsStaleCues() {
        load()
        engine.start()
        engine.poll()
        now += 59_100
        assertEquals(listOf(Cue.Countdown(1)), engine.poll())
    }

    @Test fun skipJumpsPastRestAndAnnouncesTheRound() {
        load(rest = 1)
        engine.start()
        runFor(10_000)
        engine.skipRound()
        assertEquals(120_000, elapsed)
        assertEquals(listOf(Cue.RoundStart(2)), engine.poll())
    }

    @Test fun skipWhilePausedStaysPausedAndAnnouncesOnResume() {
        load()
        engine.start()
        runFor(10_000)
        engine.pause()
        engine.skipRound()
        assertEquals(Status.PAUSED, status)
        engine.start()
        assertEquals(listOf(Cue.RoundStart(2)), engine.poll())
    }

    @Test fun skippingTheLastRoundFinishes() {
        load(rounds = 1)
        engine.start()
        engine.skipRound()
        assertEquals(Status.FINISHED, status)
        assertEquals(60_000, elapsed)
    }

    @Test fun previousRestartsRoundThenGoesBack() {
        load()
        engine.start()
        runFor(80_000)
        engine.previousRound()
        assertEquals(60_000, elapsed)
        engine.previousRound()
        assertEquals(0, elapsed)
        engine.previousRound()
        assertEquals(0, elapsed)
    }

    @Test fun resetReturnsToReadyAndReplaysCues() {
        load()
        engine.start()
        runFor(70_000)
        engine.reset()
        assertEquals(Status.READY, status)
        now += 5_000
        assertEquals(0, elapsed)
        engine.start()
        assertEquals(listOf(Cue.RoundStart(1)), engine.poll())
    }

    @Test fun startAfterFinishStartsOver() {
        load(rounds = 1)
        engine.start()
        runFor(61_000)
        engine.start()
        assertEquals(Status.RUNNING, status)
        assertEquals(0, elapsed)
    }
}
