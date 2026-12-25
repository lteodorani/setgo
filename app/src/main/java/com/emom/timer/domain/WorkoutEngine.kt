package com.emom.timer.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Status { READY, RUNNING, PAUSED, FINISHED }

/**
 * Immutable snapshot. While running, elapsed time is derived from the clock, so readers can
 * compute it at any moment without the engine publishing ticks.
 */
data class WorkoutState(
    val timeline: WorkoutTimeline,
    val status: Status,
    private val baseElapsedMs: Long,
    private val anchorMs: Long,
) {
    fun elapsedAt(nowMs: Long): Long {
        val running = if (status == Status.RUNNING) nowMs - anchorMs else 0
        return (baseElapsedMs + running).coerceIn(-WorkoutTimeline.PREPARE_MS, timeline.totalMs)
    }
}

/** Workout state machine. Not thread-safe: use from the main thread only. */
class WorkoutEngine(private val clock: () -> Long) {
    private val _state = MutableStateFlow<WorkoutState?>(null)
    val state: StateFlow<WorkoutState?> = _state.asStateFlow()

    private var cues: List<TimedCue> = emptyList()
    private var nextCue = 0

    /** True while a phone call, rather than the user, is what paused the workout. */
    var pausedByCall = false
        private set

    fun load(config: TimerConfig) {
        val timeline = WorkoutTimeline(config.normalized())
        cues = CueSchedule.forTimeline(timeline)
        nextCue = 0
        pausedByCall = false
        _state.value = WorkoutState(timeline, Status.READY, 0, clock())
    }

    /** Starts with a countdown to get ready, or resumes from pause right away. */
    fun start() {
        val s = _state.value ?: return
        when (s.status) {
            Status.RUNNING -> Unit
            Status.PAUSED -> set(s, Status.RUNNING, s.elapsedAt(clock()))
            Status.READY, Status.FINISHED -> seek(s, Status.RUNNING, -WorkoutTimeline.PREPARE_MS)
        }
        pausedByCall = false
    }

    fun pause() {
        val s = _state.value ?: return
        if (s.status == Status.RUNNING) set(s, Status.PAUSED, s.elapsedAt(clock()))
    }

    fun reset() {
        val s = _state.value ?: return
        pausedByCall = false
        seek(s, Status.READY, 0)
    }

    fun onCallStarted() {
        if (_state.value?.status != Status.RUNNING) return
        pausedByCall = true
        pause()
    }

    /** Resumes only what the call paused, never a pause the user chose. */
    fun onCallEnded() {
        if (pausedByCall) start()
    }

    /**
     * Returns cues that have become due and finishes the workout at its end. Cues missed by more
     * than [CUE_TOLERANCE_MS] are dropped, so a late wake-up never plays a burst of old cues.
     */
    fun poll(): List<Cue> {
        val s = _state.value ?: return emptyList()
        if (s.status != Status.RUNNING) return emptyList()
        val elapsed = s.elapsedAt(clock())
        val due = mutableListOf<Cue>()
        while (nextCue < cues.size && cues[nextCue].atMs <= elapsed) {
            val timed = cues[nextCue++]
            if (elapsed - timed.atMs <= CUE_TOLERANCE_MS) due += timed.cue
        }
        if (elapsed >= s.timeline.totalMs) set(s, Status.FINISHED, s.timeline.totalMs)
        return due
    }

    /** Time until [poll] next has something to do, or null when not running. */
    fun millisToNextEvent(): Long? {
        val s = _state.value ?: return null
        if (s.status != Status.RUNNING) return null
        val next = cues.getOrNull(nextCue)?.atMs ?: s.timeline.totalMs
        return (next - s.elapsedAt(clock())).coerceAtLeast(0)
    }

    private fun seek(s: WorkoutState, status: Status, elapsedMs: Long) {
        nextCue = cues.indexOfFirst { it.atMs >= elapsedMs }.let { if (it < 0) cues.size else it }
        set(s, status, elapsedMs)
    }

    private fun set(s: WorkoutState, status: Status, elapsedMs: Long) {
        _state.value = WorkoutState(s.timeline, status, elapsedMs, clock())
    }

    companion object {
        const val CUE_TOLERANCE_MS = 700L
    }
}
