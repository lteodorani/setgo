package com.emom.timer.domain

sealed interface Cue {
    data class RoundStart(val round: Int) : Cue
    data object Midpoint : Cue
    data object TenSecondsLeft : Cue
    data class Countdown(val secondsLeft: Int) : Cue
    data object Finished : Cue
}

data class TimedCue(val atMs: Long, val cue: Cue)

object CueSchedule {
    /** All cues of the workout in time order. Only work has a midpoint beep. */
    fun forTimeline(timeline: WorkoutTimeline): List<TimedCue> = buildList {
        for (segment in timeline.segments) {
            if (segment.phase == Phase.WORK) {
                add(TimedCue(segment.startMs, Cue.RoundStart(segment.round)))
                add(TimedCue(segment.startMs + segment.durationMs / 2, Cue.Midpoint))
            }
            // The countdown to get ready is itself 10 seconds long.
            if (segment.phase != Phase.PREPARE) {
                add(TimedCue(segment.endMs - 10_000, Cue.TenSecondsLeft))
            }
            for (seconds in 3 downTo 1) {
                add(TimedCue(segment.endMs - seconds * 1_000L, Cue.Countdown(seconds)))
            }
        }
        add(TimedCue(timeline.totalMs, Cue.Finished))
    }
}
