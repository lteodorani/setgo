package com.emom.timer

import android.app.Application
import com.emom.timer.audio.CuePlayer
import com.emom.timer.data.Settings
import com.emom.timer.data.SettingsRepository
import com.emom.timer.data.TimerRepository
import com.emom.timer.data.jsonDataStore
import com.emom.timer.domain.TimerConfig
import com.emom.timer.service.WorkoutController
import kotlinx.serialization.builtins.ListSerializer

/** Holds the app's few long-lived objects. */
class EmomApp : Application() {
    val timers by lazy {
        TimerRepository(
            jsonDataStore(
                this,
                "timers.json",
                ListSerializer(TimerConfig.serializer()),
                TimerRepository.DEFAULT_TIMERS,
            ),
        )
    }
    val settings by lazy {
        SettingsRepository(jsonDataStore(this, "settings.json", Settings.serializer(), Settings()))
    }
    val cuePlayer by lazy { CuePlayer(this) }
    val controller by lazy { WorkoutController(this, cuePlayer) }
}
