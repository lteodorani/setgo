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
    private val leadIn get() = engine.state.value!!.leadInAt(now)
    private val sets get() = engine.state.value!!.setsDone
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
    private fun startRounds(firstCue: Cue = Cue.RoundStart(1)) {
        engine.start()
        assertEquals(firstCue, runFor(10_000).last())
    }

    @Test fun everyCueFiresExactlyOnceOverAWholeWorkout() {
        load(interval = 2, rounds = 3, rest = 1)
        val expected = CueSchedule.forTimeline(engine.state.value!!.timeline).map { it.cue }
        startRounds(expected.first())
        assertEquals(expected.drop(1), runFor(10 * 60_000))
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
        assertEquals(Cue.Midpoint(beep = true, voice = true), runFor(25_000).last())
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
        assertEquals(0, elapsed)
        assertEquals(10_000, leadIn)
        assertEquals(Cue.RoundStart(1), runFor(10_000).last())
    }

    @Test fun startAfterFinishStartsOver() {
        load(rounds = 1)
        startRounds()
        runFor(61_000)
        engine.start()
        assertEquals(Status.RUNNING, status)
        assertEquals(0, elapsed)
        assertEquals(10_000, leadIn)
    }

    @Test fun startCountsDownBeforeRoundOne() {
        load()
        engine.start()
        assertEquals(0, elapsed)
        assertEquals(10_000, leadIn)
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

    @Test fun callPausesAndItsEndResumesAfterALeadIn() {
        load()
        startRounds()
        runFor(20_000)
        engine.onCallStarted()
        assertEquals(Status.PAUSED, status)
        now += 90_000
        engine.onCallEnded()
        assertEquals(Status.RUNNING, status)
        assertEquals(Phase.PREPARE, engine.state.value!!.positionAt(now).segment.phase)
        assertEquals(
            listOf(Cue.Countdown(3), Cue.Countdown(2), Cue.Countdown(1), Cue.Go),
            runFor(10_000),
        )
        assertEquals(20_000, elapsed)
        assertEquals(listOf(Cue.Midpoint(beep = true, voice = true)), runFor(10_000))
        assertEquals(30_000, elapsed)
    }

    /** The notification relies on this to stop showing the lead-in. */
    @Test fun theEndOfALeadInIsAnEventEvenWithoutACue() {
        load()
        startRounds()
        runFor(20_000)
        engine.onCallStarted()
        engine.onCallEnded()
        runFor(9_500)
        assertEquals(500L, engine.millisToNextEvent())
    }

    @Test fun callDuringALeadInStartsItOver() {
        load()
        engine.start()
        runFor(8_000)
        engine.onCallStarted()
        engine.onCallEnded()
        assertEquals(10_000, leadIn)
        assertEquals(Cue.RoundStart(1), runFor(10_000).last())
    }

    @Test fun resumingByHandGivesALeadIn() {
        load()
        startRounds()
        runFor(20_000)
        engine.pause()
        engine.start()
        assertEquals(10_000, leadIn)
        runFor(10_000)
        assertEquals(20_000, elapsed)
    }

    @Test fun leadInLengthComesFromTheTimer() {
        engine.load(TimerConfig("id", "t", prepareSeconds = 25))
        engine.start()
        assertEquals(25_000, leadIn)
        assertEquals(25_000, engine.state.value!!.positionAt(now).segment.durationMs)
        assertEquals(emptyList<Cue>(), runFor(21_900))
        assertEquals(Cue.RoundStart(1), runFor(3_100).last())
    }

    @Test fun eachLeadInCanBeTurnedOff() {
        engine.load(TimerConfig("id", "t", prepareAtStart = false))
        engine.start()
        assertEquals(0, leadIn)
        assertEquals(listOf(Cue.RoundStart(1)), engine.poll())

        engine.load(TimerConfig("id", "t", prepareAfterPause = false))
        startRounds()
        engine.pause()
        engine.start()
        assertEquals(0, leadIn)
        engine.onCallStarted()
        engine.onCallEnded()
        assertEquals(10_000, leadIn)

        engine.load(TimerConfig("id", "t", prepareAfterCall = false))
        startRounds()
        engine.onCallStarted()
        engine.onCallEnded()
        assertEquals(Status.RUNNING, status)
        assertEquals(0, leadIn)
    }

    @Test fun withoutANewLeadInAnInterruptedOneCarriesOn() {
        engine.load(TimerConfig("id", "t", prepareAfterPause = false))
        engine.start()
        runFor(7_500)
        engine.pause()
        now += 60_000
        assertEquals(2_500, leadIn)
        engine.start()
        assertEquals(
            listOf(Cue.Countdown(2), Cue.Countdown(1), Cue.RoundStart(1)),
            runFor(2_500),
        )
    }

    @Test fun resetDuringALeadInLeavesNoBeepsBehind() {
        engine.load(TimerConfig("id", "t", prepareAtStart = false))
        engine.start()
        runFor(5_000)
        engine.pause()
        engine.start()
        engine.reset()
        engine.start()
        assertEquals(listOf(Cue.RoundStart(1)), engine.poll())
    }

    @Test fun editingLooksAppliesToAWorkoutInProgress() {
        val config = TimerConfig("id", "t", rounds = 3)
        engine.load(config)
        startRounds()
        runFor(20_000)
        engine.update(config.copy(name = "new", barStyle = BarStyle.SEGMENTED_RING))
        assertEquals(BarStyle.SEGMENTED_RING, engine.state.value!!.timeline.config.barStyle)
        assertEquals(Status.RUNNING, status)
        assertEquals(20_000, elapsed)
        assertEquals(listOf(Cue.Midpoint(beep = true, voice = true)), runFor(10_000))
    }

    @Test fun editingTheScheduleWaitsWhileAWorkoutIsInProgress() {
        val config = TimerConfig("id", "t", rounds = 3)
        engine.load(config)
        startRounds()
        engine.update(config.copy(rounds = 5))
        assertEquals(3, engine.state.value!!.timeline.config.rounds)
        engine.reset()
        engine.update(config.copy(rounds = 5))
        assertEquals(5, engine.state.value!!.timeline.config.rounds)
    }

    @Test fun editingAnotherTimerChangesNothing() {
        engine.load(TimerConfig("id", "t"))
        engine.update(TimerConfig("other", "x"))
        assertEquals("t", engine.state.value!!.timeline.config.name)
    }

    @Test fun turningOffTheHalfwayVoiceAppliesToAWorkoutInProgress() {
        val config = TimerConfig("id", "t")
        engine.load(config)
        startRounds()
        runFor(20_000)
        engine.update(config.copy(halfwayVoice = false))
        assertEquals(listOf(Cue.Midpoint(beep = true, voice = false)), runFor(10_000))
    }

    @Test fun halfwayCuesCanBeTurnedOnMidWorkoutWithoutUpsettingTheOthers() {
        val config = TimerConfig("id", "t", halfwayBeep = false, halfwayVoice = false)
        engine.load(config)
        startRounds()
        runFor(20_000)
        engine.update(config.copy(halfwayBeep = true))
        assertEquals(listOf(Cue.Midpoint(beep = true, voice = false)), runFor(10_000))
        assertEquals(listOf(Cue.TenSecondsLeft), runFor(20_000))
    }

    private fun restCues(nextSet: Int) = listOf(
        Cue.TenSecondsLeft, Cue.Countdown(3), Cue.Countdown(2), Cue.Countdown(1), Cue.RestOver(nextSet),
    )

    @Test fun aRestTimerStartsAtOnceAndAgainAfterEachSet() {
        engine.load(TimerConfig("id", "t", mode = TimerMode.REST, restSeconds = 90))
        for (set in 1..2) {
            engine.start()
            assertEquals(set, sets)
            assertEquals(0, leadIn)
            assertEquals(restCues(nextSet = set + 1), runFor(90_000))
            assertEquals(Status.FINISHED, status)
            now += 45_000
        }
    }

    @Test fun aRestTimerResumesWithoutACountdown() {
        engine.load(TimerConfig("id", "t", mode = TimerMode.REST, restSeconds = 60))
        engine.start()
        runFor(20_000)
        engine.pause()
        now += 5_000
        engine.start()
        runFor(10_000)
        engine.onCallStarted()
        now += 30_000
        engine.onCallEnded()
        assertEquals(0, leadIn)
        assertEquals(30_000, elapsed)
        assertEquals(restCues(nextSet = 2), runFor(30_000))
        assertEquals(1, sets)
    }

    @Test fun cuttingARestShortKeepsTheCountAndASecondResetClearsIt() {
        engine.load(TimerConfig("id", "t", mode = TimerMode.REST))
        engine.start()
        engine.reset()
        assertEquals(1, sets)
        engine.start()
        runFor(90_000)
        assertEquals(2, sets)
        engine.reset()
        assertEquals(0, sets)
    }

    @Test fun setsAreCountedPerTimerAndSession() {
        val config = TimerConfig("id", "t", mode = TimerMode.REST)
        engine.load(config)
        engine.start()
        runFor(90_000)
        engine.load(config)
        assertEquals(1, sets)
        now += 31 * 60_000
        engine.start()
        assertEquals(1, sets)
        runFor(90_000)
        engine.load(config.copy(id = "other"))
        assertEquals(0, sets)
    }

    @Test fun aNewRestLengthAppliesFromTheNextRest() {
        val config = TimerConfig("id", "t", mode = TimerMode.REST, restSeconds = 60)
        engine.load(config)
        engine.start()
        engine.update(config.copy(restSeconds = 30))
        runFor(60_000)
        assertEquals(Status.FINISHED, status)
        engine.start()
        assertEquals(30_000, engine.state.value!!.timeline.totalMs)
        assertEquals(2, sets)
    }

    @Test fun unloadDropsTheWorkout() {
        load()
        startRounds()
        engine.unload()
        assertNull(engine.state.value)
        assertNull(engine.millisToNextEvent())
        assertEquals(emptyList<Cue>(), engine.poll())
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
