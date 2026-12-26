package com.emom.timer.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Status { READY, RUNNING, PAUSED, FINISHED }

/**
 * Immutable snapshot. While running, all times are derived from the clock, so readers can compute
 * them at any moment without the engine publishing ticks.
 *
 * A lead-in is a countdown to get ready. Workout time stands still until it is over.
 */
data class WorkoutState(
    val timeline: WorkoutTimeline,
    val status: Status,
    private val baseElapsedMs: Long,
    private val baseLeadInMs: Long,
    private val anchorMs: Long,
) {
    private fun sinceAnchor(nowMs: Long): Long =
        if (status == Status.RUNNING) (nowMs - anchorMs).coerceAtLeast(0) else 0

    fun leadInAt(nowMs: Long): Long = (baseLeadInMs - sinceAnchor(nowMs)).coerceAtLeast(0)

    fun elapsedAt(nowMs: Long): Long {
        val counted = (sinceAnchor(nowMs) - baseLeadInMs).coerceAtLeast(0)
        return (baseElapsedMs + counted).coerceIn(0, timeline.totalMs)
    }

    /** What to show: the lead-in while it lasts, otherwise the current work or rest. */
    fun positionAt(nowMs: Long): Position {
        val position = timeline.positionAt(elapsedAt(nowMs))
        val leadIn = leadInAt(nowMs)
        if (leadIn == 0L) return position
        // The setting can be shortened while a lead-in is running.
        val length = maxOf(timeline.config.prepareSeconds * 1_000L, leadIn)
        val segment = Segment(Phase.PREPARE, position.segment.round, 0, length)
        return Position(segment, length - leadIn)
    }
}

/** Workout state machine. Not thread-safe: use from the main thread only. */
class WorkoutEngine(private val clock: () -> Long) {
    private val _state = MutableStateFlow<WorkoutState?>(null)
    val state: StateFlow<WorkoutState?> = _state.asStateFlow()

    private var cues: List<TimedCue> = emptyList()
    private var nextCue = 0

    /** Next lead-in beep, in seconds left; 0 when none remain. */
    private var nextLeadInBeep = 0

    /** Workout time at which the current lead-in hands over, until that has been signalled. */
    private var goAtMs: Long? = null

    /** True while a phone call, rather than the user, is what paused the workout. */
    var pausedByCall = false
        private set

    fun load(config: TimerConfig) {
        val timeline = WorkoutTimeline(config.forWorkout())
        cues = CueSchedule.forTimeline(timeline)
        set(timeline, Status.READY, elapsedMs = 0)
        nextCue = 0
        clearLeadIn()
        pausedByCall = false
    }

    /**
     * Applies an edit of the loaded timer. A workout in progress keeps its schedule: if the edit
     * changes that, the edit waits for the next start.
     */
    fun update(config: TimerConfig) {
        val s = _state.value ?: return
        val clean = config.forWorkout()
        if (clean.id != s.timeline.config.id) return
        val active = s.status == Status.RUNNING || s.status == Status.PAUSED
        when {
            clean.hasSameSchedule(s.timeline.config) -> {
                val timeline = WorkoutTimeline(clean)
                // Same schedule, so the same number of cues: nextCue stays valid.
                cues = CueSchedule.forTimeline(timeline)
                _state.value = s.copy(timeline = timeline)
            }
            !active -> load(clean)
        }
    }

    /** Drops the workout altogether. */
    fun unload() {
        pausedByCall = false
        _state.value = null
    }

    /** Starts or resumes, with a lead-in where the timer asks for one. */
    fun start() {
        val s = _state.value ?: return
        when (s.status) {
            Status.RUNNING -> return
            Status.PAUSED -> resume(s, withLeadIn = s.timeline.config.prepareAfterPause)
            Status.READY, Status.FINISHED -> {
                nextCue = 0
                if (s.timeline.config.prepareAtStart) startWithLeadIn(s.timeline, elapsedMs = 0)
                else set(s.timeline, Status.RUNNING, elapsedMs = 0)
            }
        }
        pausedByCall = false
    }

    fun pause() {
        val s = _state.value ?: return
        if (s.status != Status.RUNNING) return
        val now = clock()
        set(s.timeline, Status.PAUSED, s.elapsedAt(now), s.leadInAt(now))
    }

    fun reset() {
        val s = _state.value ?: return
        pausedByCall = false
        clearLeadIn()
        set(s.timeline, Status.READY, elapsedMs = 0)
    }

    fun onCallStarted() {
        if (_state.value?.status != Status.RUNNING) return
        pausedByCall = true
        pause()
    }

    /** Resumes only what the call paused, never a pause the user chose. */
    fun onCallEnded() {
        val s = _state.value ?: return
        if (!pausedByCall) return
        pausedByCall = false
        resume(s, withLeadIn = s.timeline.config.prepareAfterCall)
    }

    /**
     * Returns cues that have become due and finishes the workout at its end. Cues missed by more
     * than [CUE_TOLERANCE_MS] are dropped, so a late wake-up never plays a burst of old cues.
     */
    fun poll(): List<Cue> {
        val s = _state.value ?: return emptyList()
        if (s.status != Status.RUNNING) return emptyList()
        val now = clock()
        val due = mutableListOf<Cue>()

        val leadIn = s.leadInAt(now)
        while (nextLeadInBeep > 0 && leadIn <= nextLeadInBeep * 1_000L) {
            val late = nextLeadInBeep * 1_000L - leadIn
            if (late <= CUE_TOLERANCE_MS) due += Cue.Countdown(nextLeadInBeep)
            nextLeadInBeep--
        }
        if (leadIn > 0) return due

        val elapsed = s.elapsedAt(now)
        while (nextCue < cues.size && cues[nextCue].atMs <= elapsed) {
            val timed = cues[nextCue++]
            if (elapsed - timed.atMs <= CUE_TOLERANCE_MS) due += timed.cue
        }
        goAtMs?.let { at ->
            // A round start has a signal of its own.
            if (elapsed - at <= CUE_TOLERANCE_MS && due.none { it is Cue.RoundStart }) due += Cue.Go
            goAtMs = null
        }
        if (elapsed >= s.timeline.totalMs) set(s.timeline, Status.FINISHED, s.timeline.totalMs)
        return due
    }

    /** Time until the next cue, end of lead-in or end of workout; null when not running. */
    fun millisToNextEvent(): Long? {
        val s = _state.value ?: return null
        if (s.status != Status.RUNNING) return null
        val now = clock()
        val leadIn = s.leadInAt(now)
        if (nextLeadInBeep > 0) return (leadIn - nextLeadInBeep * 1_000L).coerceAtLeast(0)
        if (leadIn > 0) return leadIn
        val next = cues.getOrNull(nextCue)?.atMs ?: s.timeline.totalMs
        return (next - s.elapsedAt(now)).coerceAtLeast(0)
    }

    /** Without a new lead-in, one that was interrupted carries on where it stopped. */
    private fun resume(s: WorkoutState, withLeadIn: Boolean) {
        val now = clock()
        if (withLeadIn) startWithLeadIn(s.timeline, s.elapsedAt(now))
        else set(s.timeline, Status.RUNNING, s.elapsedAt(now), s.leadInAt(now))
    }

    private fun clearLeadIn() {
        nextLeadInBeep = 0
        goAtMs = null
    }

    private fun startWithLeadIn(timeline: WorkoutTimeline, elapsedMs: Long) {
        nextLeadInBeep = 3
        goAtMs = elapsedMs
        set(timeline, Status.RUNNING, elapsedMs, timeline.config.prepareSeconds * 1_000L)
    }

    private fun set(
        timeline: WorkoutTimeline,
        status: Status,
        elapsedMs: Long,
        leadInMs: Long = 0,
    ) {
        _state.value = WorkoutState(timeline, status, elapsedMs, leadInMs, clock())
    }

    companion object {
        const val CUE_TOLERANCE_MS = 700L
    }
}
