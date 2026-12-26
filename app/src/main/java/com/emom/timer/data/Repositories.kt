package com.emom.timer.data

import androidx.datastore.core.DataStore
import com.emom.timer.domain.TimerConfig
import com.emom.timer.domain.TimerMode
import kotlinx.coroutines.flow.Flow

class TimerRepository(private val store: DataStore<List<TimerConfig>>) {
    val timers: Flow<List<TimerConfig>> = store.data

    /** Adds the timer, or replaces the one with the same id. */
    suspend fun save(timer: TimerConfig) {
        val clean = timer.normalized()
        store.updateData { list ->
            if (list.any { it.id == clean.id }) list.map { if (it.id == clean.id) clean else it }
            else list + clean
        }
    }

    suspend fun delete(id: String) {
        store.updateData { list -> list.filterNot { it.id == id } }
    }

    companion object {
        private val CIRCUIT = listOf("10 burpees", "15 squats", "10 push-ups", "20 lunges")

        /** What a new installation starts with. They can be edited and deleted like any other. */
        val DEFAULT_TIMERS = listOf(
            TimerConfig(
                id = "default-emom",
                name = "EMOM circuit",
                rounds = 12,
                notes = List(3) { CIRCUIT }.flatten(),
            ),
            TimerConfig(
                id = "default-rest",
                name = "Rest between sets",
                mode = TimerMode.REST,
                restSeconds = 90,
            ),
        )
    }
}

class SettingsRepository(private val store: DataStore<Settings>) {
    val settings: Flow<Settings> = store.data

    suspend fun update(transform: (Settings) -> Settings) {
        store.updateData { transform(it) }
    }
}
