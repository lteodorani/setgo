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
 * Maps elapsed workout time to rounds and phases. The workout proper starts at 0; the countdown
 * to get ready runs before that, in negative time, so it never counts towards the totals.
 */
class WorkoutTimeline(val config: TimerConfig) {
    val segments: List<Segment> = buildList {
        val workMs = config.intervalMinutes * MINUTE_MS
        val restMs = config.restMinutes * MINUTE_MS
        add(Segment(Phase.PREPARE, 1, -PREPARE_MS, PREPARE_MS))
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

    val totalMs: Long = segments.last().endMs

    /** A boundary instant belongs to the segment that starts there; the end belongs to the last one. */
    fun positionAt(elapsedMs: Long): Position {
        val t = elapsedMs.coerceIn(-PREPARE_MS, totalMs)
        val segment = segments.firstOrNull { t < it.endMs } ?: segments.last()
        return Position(segment, t - segment.startMs)
    }

    /** Start of [round], or null if there is no such round. */
    fun roundStartMs(round: Int): Long? =
        segments.firstOrNull { it.phase == Phase.WORK && it.round == round }?.startMs

    companion object {
        const val MINUTE_MS = 60_000L
        const val PREPARE_MS = 10_000L
    }
}
