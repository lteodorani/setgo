package com.emom.timer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.emom.timer.EmomApp
import com.emom.timer.data.Settings
import com.emom.timer.domain.TimerConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EmomApp
    val controller = app.controller
    val castAvailable = app.cast.available

    /** Null until loaded from disk. */
    val timers: StateFlow<List<TimerConfig>?> =
        app.timers.timers.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val settings: StateFlow<Settings?> =
        app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun save(timer: TimerConfig) {
        controller.onTimerSaved(timer)
        viewModelScope.launch { app.timers.save(timer) }
    }

    fun delete(id: String) {
        controller.onTimerDeleted(id)
        viewModelScope.launch { app.timers.delete(id) }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch { app.settings.update(transform) }
    }
}
