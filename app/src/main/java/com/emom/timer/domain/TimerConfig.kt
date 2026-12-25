package com.emom.timer.domain

import kotlinx.serialization.Serializable

@Serializable
data class TimerConfig(
    val id: String,
    val name: String,
    val intervalMinutes: Int = 1,
    val rounds: Int = 10,
    val restMinutes: Int = 0,
    /** Notes by round index; may be shorter than [rounds]. */
    val notes: List<String> = emptyList(),
) {
    /** Rest sits between rounds, so there is none after the last one. */
    val totalMinutes: Int get() = rounds * intervalMinutes + (rounds - 1) * restMinutes

    /** [round] is 1-based. */
    fun noteFor(round: Int): String = notes.getOrNull(round - 1).orEmpty()

    /** Clamps values to supported ranges and drops notes that no longer have a round. */
    fun normalized(): TimerConfig {
        val safeRounds = rounds.coerceIn(ROUNDS)
        return copy(
            name = name.trim().take(MAX_TEXT_LENGTH),
            intervalMinutes = intervalMinutes.coerceIn(INTERVAL_MINUTES),
            rounds = safeRounds,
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

        /** Keeps a full workout within the 64 KB limit of a Cast message. */
        const val MAX_TEXT_LENGTH = 80
    }
}
