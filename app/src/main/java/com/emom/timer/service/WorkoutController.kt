package com.emom.timer.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.emom.timer.audio.CuePlayer
import com.emom.timer.domain.Cue
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerConfig
import com.emom.timer.domain.WorkoutEngine
import com.emom.timer.domain.WorkoutState
import kotlinx.coroutines.flow.StateFlow

/** App-wide owner of the current workout. The UI and the service both act through it. */
class WorkoutController(private val context: Context, private val cuePlayer: CuePlayer) {
    private val engine = WorkoutEngine(SystemClock::elapsedRealtime)
    val state: StateFlow<WorkoutState?> = engine.state

    val isActive: Boolean
        get() = state.value?.status.let { it == Status.RUNNING || it == Status.PAUSED }

    fun load(config: TimerConfig) {
        engine.load(config)
        cuePlayer.warmUp()
    }

    /** Must be called while the app is visible or its service is already in the foreground. */
    fun start() {
        engine.start()
        ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
    }

    fun toggle() = if (state.value?.status == Status.RUNNING) engine.pause() else start()

    fun pause() = engine.pause()
    fun reset() = engine.reset()

    /** Call when a saved timer is edited. */
    fun onTimerSaved(config: TimerConfig) = engine.update(config)

    /** Call when a saved timer is deleted: a workout made from it goes too. */
    fun onTimerDeleted(id: String) {
        if (state.value?.timeline?.config?.id == id) engine.unload()
    }

    internal val pausedByCall: Boolean get() = engine.pausedByCall
    internal fun onCallChanged(inCall: Boolean) =
        if (inCall) engine.onCallStarted() else engine.onCallEnded()

    internal fun poll(): List<Cue> = engine.poll()
    internal fun millisToNextEvent(): Long? = engine.millisToNextEvent()
}
