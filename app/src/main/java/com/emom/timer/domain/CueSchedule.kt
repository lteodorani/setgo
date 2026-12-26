package com.emom.timer.domain

sealed interface Cue {
    data class RoundStart(val round: Int) : Cue
    /** Stays in the schedule with both off, so that turning one on applies mid-workout. */
    data class Midpoint(val beep: Boolean, val voice: Boolean) : Cue
    data object TenSecondsLeft : Cue
    data class Countdown(val secondsLeft: Int) : Cue
    data object Finished : Cue

    /** Ends a rest timer; [nextSet] is the one to do now. */
    data class RestOver(val nextSet: Int) : Cue

    /** Ends a countdown to get ready that leads back into the middle of a round. */
    data object Go : Cue
}

data class TimedCue(val atMs: Long, val cue: Cue)

object CueSchedule {
    /** All cues in time order. Rest has no midpoint beep. [setsDone] matters to rest timers only. */
    fun forTimeline(timeline: WorkoutTimeline, setsDone: Int = 0): List<TimedCue> = buildList {
        val midpoint = Cue.Midpoint(timeline.config.halfwayBeep, timeline.config.halfwayVoice)
        val end = if (timeline.config.mode == TimerMode.REST) Cue.RestOver(setsDone + 1) else Cue.Finished
        for (segment in timeline.segments) {
            if (segment.phase == Phase.WORK) {
                add(TimedCue(segment.startMs, Cue.RoundStart(segment.round)))
                add(TimedCue(segment.startMs + segment.durationMs / 2, midpoint))
            }
            add(TimedCue(segment.endMs - 10_000, Cue.TenSecondsLeft))
            for (seconds in 3 downTo 1) {
                add(TimedCue(segment.endMs - seconds * 1_000L, Cue.Countdown(seconds)))
            }
        }
        add(TimedCue(timeline.totalMs, end))
    }
}
