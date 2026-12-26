package com.emom.timer.domain

import kotlinx.serialization.Serializable

enum class BarStyle { LINEAR, SEGMENTED, RING, SEGMENTED_RING }

/** EMOM runs rounds on a fixed interval; REST is a single countdown, started after each set. */
enum class TimerMode { EMOM, REST }

@Serializable
data class TimerConfig(
    val id: String,
    val name: String,
    val intervalMinutes: Int = 1,
    val rounds: Int = 10,
    val restMinutes: Int = 0,
    /** Notes by round index; may be shorter than [rounds]. */
    val notes: List<String> = emptyList(),
    /** Length of the countdown to get ready, and when it is given. */
    val prepareSeconds: Int = 10,
    val prepareAtStart: Boolean = true,
    val prepareAfterPause: Boolean = true,
    val prepareAfterCall: Boolean = true,
    val barStyle: BarStyle = BarStyle.RING,
    /** Midpoint of each round: a beep, "Halfway there", both or neither. */
    val halfwayBeep: Boolean = true,
    val halfwayVoice: Boolean = true,
    /** While this timer is open, headset buttons control it instead of the music. */
    val headsetControls: Boolean = true,
    val mode: TimerMode = TimerMode.EMOM,
    /** Length of the countdown in [TimerMode.REST], which ignores rounds, notes and get-ready. */
    val restSeconds: Int = 90,
) {
    /** Rest sits between rounds, so there is none after the last one. */
    val totalMinutes: Int get() = rounds * intervalMinutes + (rounds - 1) * restMinutes

    fun hasSameSchedule(other: TimerConfig): Boolean =
        mode == other.mode && restSeconds == other.restSeconds &&
            intervalMinutes == other.intervalMinutes && rounds == other.rounds &&
            restMinutes == other.restMinutes

    /** [round] is 1-based. */
    fun noteFor(round: Int): String = notes.getOrNull(round - 1).orEmpty()

    /** Clamps values to supported ranges and drops notes that no longer have a round. */
    fun normalized(): TimerConfig {
        val safeRounds = rounds.coerceIn(ROUNDS)
        return copy(
            name = name.trim().take(MAX_TEXT_LENGTH),
            intervalMinutes = intervalMinutes.coerceIn(INTERVAL_MINUTES),
            rounds = safeRounds,
            prepareSeconds = prepareSeconds.coerceIn(PREPARE_SECONDS),
            restMinutes = restMinutes.coerceIn(REST_MINUTES),
            restSeconds = restSeconds.coerceIn(REST_SECONDS),
            notes = notes.take(safeRounds)
                .map { it.trim().take(MAX_TEXT_LENGTH) }
                .dropLastWhile(String::isEmpty),
        )
    }

    /**
     * The settings as they apply to a workout. A saved rest timer keeps its EMOM settings, so that
     * switching back restores them, but they have no effect on it.
     */
    fun forWorkout(): TimerConfig {
        val clean = normalized()
        if (mode == TimerMode.EMOM) return clean
        return clean.copy(
            rounds = 1,
            restMinutes = 0,
            notes = emptyList(),
            prepareAtStart = false,
            prepareAfterPause = false,
            prepareAfterCall = false,
            barStyle = when (barStyle) {
                BarStyle.LINEAR, BarStyle.SEGMENTED -> BarStyle.LINEAR
                BarStyle.RING, BarStyle.SEGMENTED_RING -> BarStyle.RING
            },
        )
    }

    companion object {
        val INTERVAL_MINUTES = 1..60
        val ROUNDS = 1..99
        val REST_MINUTES = 0..60
        val REST_SECONDS = 15..600
        val PREPARE_SECONDS = 5..60

        /** Keeps a full workout within the 64 KB limit of a Cast message. */
        const val MAX_TEXT_LENGTH = 80
    }
}
