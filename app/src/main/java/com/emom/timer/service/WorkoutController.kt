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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/** App-wide owner of the current workout. The UI and the service both act through it. */
class WorkoutController(private val context: Context, private val cuePlayer: CuePlayer) {
    private val engine = WorkoutEngine(SystemClock::elapsedRealtime)
    val state: StateFlow<WorkoutState?> = engine.state

    val isActive: Boolean
        get() = state.value?.let(::isActive) == true

    private fun isActive(state: WorkoutState) =
        state.status == Status.RUNNING || state.status == Status.PAUSED

    fun load(config: TimerConfig) {
        engine.load(config)
        cuePlayer.warmUp()
    }

    /** Whether the service should stay for the headset buttons while no workout is in progress. */
    private val _held = MutableStateFlow(false)
    internal val held: StateFlow<Boolean> = _held.asStateFlow()

    /** The timer that headset buttons act on now, even if not in progress; null when there is none. */
    val current: Flow<WorkoutState?> = combine(state, held) { state, held ->
        state?.takeIf { isActive(it) || held && it.timeline.config.headsetControls }
    }

    /** The running service, which must not be started again: from the background that can fail. */
    internal var service: WorkoutService? = null

    /** Must be called while the app is visible or its service is already in the foreground. */
    fun start() {
        engine.start()
        _held.value = true
        ensureService()
    }

    /** Lets headset buttons reach the open timer, if it wants them, even before it is started. */
    fun hold() {
        if (state.value?.timeline?.config?.headsetControls != true) return
        _held.value = true
        ensureService()
    }

    /** Gives headset buttons back, unless a workout is in progress. */
    fun release() {
        if (!isActive) _held.value = false
    }

    private fun ensureService() {
        if (service != null) return
        ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
    }

    fun onHeadsetCommand(command: HeadsetCommand) {
        val state = state.value ?: return
        when (command) {
            HeadsetCommand.TOGGLE -> toggle()
            HeadsetCommand.RESET ->
                if (state.status == Status.READY && state.setsDone == 0) return else reset()
            HeadsetCommand.IGNORE -> return
        }
        cuePlayer.acknowledge()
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
