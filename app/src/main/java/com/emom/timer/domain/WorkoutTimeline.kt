package com.emom.timer.domain

enum class Phase { PREPARE, WORK, REST }

/** A stretch of the workout. A rest belongs to the [round] it follows. */
data class Segment(val phase: Phase, val round: Int, val startMs: Long, val durationMs: Long) {
    val endMs: Long get() = startMs + durationMs
}

data class Position(val segment: Segment, val elapsedInSegmentMs: Long) {
    val remainingMs: Long get() = segment.durationMs - elapsedInSegmentMs
    val progress: Float get() = elapsedInSegmentMs.toFloat() / segment.durationMs
}

/**
 * Maps elapsed workout time to rounds and phases. The countdown to get ready is not part of it:
 * see [WorkoutState.leadInAt].
 */
class WorkoutTimeline(val config: TimerConfig) {
    val segments: List<Segment> = when (config.mode) {
        TimerMode.EMOM -> emomSegments()
        TimerMode.REST -> listOf(Segment(Phase.REST, 1, 0, config.restSeconds * 1_000L))
    }

    val totalMs: Long = segments.last().endMs

    /** A boundary instant belongs to the segment that starts there; the end belongs to the last one. */
    fun positionAt(elapsedMs: Long): Position {
        val t = elapsedMs.coerceIn(0, totalMs)
        val segment = segments.firstOrNull { t < it.endMs } ?: segments.last()
        return Position(segment, t - segment.startMs)
    }

    /** Start of [round], or null if there is no such round. */
    fun roundStartMs(round: Int): Long? =
        segments.firstOrNull { it.phase == Phase.WORK && it.round == round }?.startMs

    private fun emomSegments(): List<Segment> = buildList {
        val workMs = config.intervalMinutes * MINUTE_MS
        val restMs = config.restMinutes * MINUTE_MS
        var start = 0L
        for (round in 1..config.rounds) {
            add(Segment(Phase.WORK, round, start, workMs))
            start += workMs
            if (restMs > 0 && round < config.rounds) {
                add(Segment(Phase.REST, round, start, restMs))
                start += restMs
            }
        }
    }

    companion object {
        const val MINUTE_MS = 60_000L
    }
}
