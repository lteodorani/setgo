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

    /** Starts and sits through the countdown to get ready. */
    private fun startRounds() {
        engine.start()
        runFor(10_000)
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
        startRounds()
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
        startRounds()
        now += 59_100
        assertEquals(listOf(Cue.Countdown(1)), engine.poll())
    }

    @Test fun resetReturnsToReadyAndReplaysCues() {
        load()
        startRounds()
        runFor(70_000)
        engine.reset()
        assertEquals(Status.READY, status)
        now += 5_000
        assertEquals(0, elapsed)
        engine.start()
        assertEquals(-10_000, elapsed)
        assertEquals(Cue.RoundStart(1), runFor(10_000).last())
    }

    @Test fun startAfterFinishStartsOver() {
        load(rounds = 1)
        startRounds()
        runFor(61_000)
        engine.start()
        assertEquals(Status.RUNNING, status)
        assertEquals(-10_000, elapsed)
    }

    @Test fun startCountsDownBeforeRoundOne() {
        load()
        engine.start()
        assertEquals(-10_000, elapsed)
        assertEquals(
            listOf(Cue.Countdown(3), Cue.Countdown(2), Cue.Countdown(1), Cue.RoundStart(1)),
            runFor(10_000),
        )
        assertEquals(0, elapsed)
    }

    @Test fun lastCueAnnouncesTheFinish() {
        load(rounds = 1)
        startRounds()
        assertEquals(Cue.Finished, runFor(60_000).last())
        assertEquals(Status.FINISHED, status)
    }

    @Test fun callPausesAndItsEndResumes() {
        load()
        startRounds()
        runFor(20_000)
        engine.onCallStarted()
        assertEquals(Status.PAUSED, status)
        now += 90_000
        engine.onCallEnded()
        assertEquals(Status.RUNNING, status)
        assertEquals(20_000, elapsed)
    }

    @Test fun callEndLeavesAPauseTheUserChose() {
        load()
        startRounds()
        engine.pause()
        engine.onCallStarted()
        engine.onCallEnded()
        assertEquals(Status.PAUSED, status)
    }

    @Test fun callEndDoesNotUndoAResetDuringTheCall() {
        load()
        startRounds()
        engine.onCallStarted()
        engine.reset()
        engine.onCallEnded()
        assertEquals(Status.READY, status)
    }
}
