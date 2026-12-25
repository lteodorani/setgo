package com.emom.timer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CueScheduleTest {
    private fun cues(interval: Int, rounds: Int = 1, rest: Int = 0) =
        CueSchedule.forTimeline(WorkoutTimeline(TimerConfig("id", "t", interval, rounds, rest)))

    @Test fun oneMinuteInterval() = assertEquals(
        listOf(
            TimedCue(-3_000, Cue.Countdown(3)),
            TimedCue(-2_000, Cue.Countdown(2)),
            TimedCue(-1_000, Cue.Countdown(1)),
            TimedCue(0, Cue.RoundStart(1)),
            TimedCue(30_000, Cue.Midpoint),
            TimedCue(50_000, Cue.TenSecondsLeft),
            TimedCue(57_000, Cue.Countdown(3)),
            TimedCue(58_000, Cue.Countdown(2)),
            TimedCue(59_000, Cue.Countdown(1)),
            TimedCue(60_000, Cue.Finished),
        ),
        cues(1),
    )

    @Test fun longerIntervalsBeepAtTheirMidpoint() {
        assertEquals(60_000, cues(2).single { it.cue == Cue.Midpoint }.atMs)
        assertEquals(90_000, cues(3).single { it.cue == Cue.Midpoint }.atMs)
        assertEquals(170_000, cues(3).single { it.cue == Cue.TenSecondsLeft }.atMs)
    }

    @Test fun restHasCountdownButNoMidpointOrRoundStart() {
        val rest = cues(1, rounds = 2, rest = 1).filter { it.atMs in 60_000..119_999 }
        assertEquals(
            listOf(Cue.TenSecondsLeft, Cue.Countdown(3), Cue.Countdown(2), Cue.Countdown(1)),
            rest.map { it.cue },
        )
    }

    @Test fun cuesAreInTimeOrder() {
        val times = cues(2, rounds = 5, rest = 1).map { it.atMs }
        assertEquals(times.sorted(), times)
    }
}
