package com.emom.timer.data

import androidx.datastore.core.DataStore
import com.emom.timer.domain.TimerConfig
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
        val DEFAULT_TIMERS = listOf(TimerConfig(id = "starter", name = "EMOM 10"))
    }
}

class SettingsRepository(private val store: DataStore<Settings>) {
    val settings: Flow<Settings> = store.data

    suspend fun update(transform: (Settings) -> Settings) {
        store.updateData { transform(it) }
    }
}
