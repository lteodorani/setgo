package com.emom.timer.domain

import kotlinx.serialization.Serializable

enum class BarStyle { LINEAR, SEGMENTED, RING, SEGMENTED_RING }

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
) {
    /** Rest sits between rounds, so there is none after the last one. */
    val totalMinutes: Int get() = rounds * intervalMinutes + (rounds - 1) * restMinutes

    fun hasSameSchedule(other: TimerConfig): Boolean =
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
            notes = notes.take(safeRounds)
                .map { it.trim().take(MAX_TEXT_LENGTH) }
                .dropLastWhile(String::isEmpty),
        )
    }

    companion object {
        val INTERVAL_MINUTES = 1..60
        val ROUNDS = 1..99
        val REST_MINUTES = 0..60
        val PREPARE_SECONDS = 5..60

        /** Keeps a full workout within the 64 KB limit of a Cast message. */
        const val MAX_TEXT_LENGTH = 80
    }
}
