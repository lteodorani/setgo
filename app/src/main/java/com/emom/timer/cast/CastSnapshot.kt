package com.emom.timer.cast

import com.emom.timer.domain.BarStyle
import com.emom.timer.data.Settings
import com.emom.timer.domain.Phase
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerMode
import com.emom.timer.domain.WorkoutState
import com.emom.timer.data.formatHex
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything the TV page needs to draw the workout. Keep in step with receiver/receiver.js. */
@Serializable
data class CastSnapshot(
    val name: String,
    val mode: TimerMode,
    val status: Status,
    val elapsedMs: Long,
    /** What is left of the countdown to get ready; elapsedMs stands still until it is over. */
    val leadInMs: Long,
    val leadInTotalMs: Long,
    val totalMs: Long,
    val rounds: Int,
    val setsDone: Int,
    val phases: List<PhaseInfo>,
    val notes: List<String>,
    val barStyle: BarStyle,
    val colors: Colors,
) {
    @Serializable
    data class PhaseInfo(val phase: Phase, val round: Int, val startMs: Long, val durationMs: Long)

    @Serializable
    data class Colors(val background: String, val text: String, val accent: String, val prepare: String)

    fun toJson(): String = Json.encodeToString(this)

    companion object {
        /** Sends the TV back to its waiting screen. */
        const val IDLE_JSON = """{"status":"IDLE"}"""

        fun of(state: WorkoutState, settings: Settings, nowMs: Long): CastSnapshot {
            val timeline = state.timeline
            return CastSnapshot(
                name = timeline.config.name,
                mode = timeline.config.mode,
                status = state.status,
                elapsedMs = state.elapsedAt(nowMs),
                leadInMs = state.leadInAt(nowMs),
                leadInTotalMs = maxOf(timeline.config.prepareSeconds * 1_000L, state.leadInAt(nowMs)),
                totalMs = timeline.totalMs,
                rounds = timeline.config.rounds,
                setsDone = state.setsDone,
                phases = timeline.segments.map {
                    PhaseInfo(it.phase, it.round, it.startMs, it.durationMs)
                },
                notes = timeline.config.notes,
                barStyle = timeline.config.barStyle,
                colors = Colors(
                    formatHex(settings.colors.background),
                    formatHex(settings.colors.text),
                    formatHex(settings.colors.accent),
                    formatHex(settings.colors.prepare),
                ),
            )
        }
    }
}
