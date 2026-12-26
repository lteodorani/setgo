package com.emom.timer.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.emom.timer.EmomApp
import com.emom.timer.MainActivity
import com.emom.timer.R
import com.emom.timer.audio.SilentOutput
import com.emom.timer.domain.Phase
import com.emom.timer.domain.Segment
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerMode
import com.emom.timer.domain.WorkoutState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Keeps the workout running, audible and controllable while the app is not visible. */
class WorkoutService : LifecycleService() {
    private val app get() = application as EmomApp
    private val controller get() = app.controller
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "emom:workout")
            .apply { setReferenceCounted(false) }
    }
    private val silence = SilentOutput()
    private val headset by lazy { HeadsetControls(this, silence, controller::onHeadsetCommand) }
    private var ticker: Job? = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_workout),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        controller.service = this
        // Android requires this after every startForegroundService call, even if we stop right away.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(controller.state.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        when (intent?.action) {
            ACTION_TOGGLE -> controller.toggle()
            ACTION_STOP -> {
                controller.reset()
                controller.release()
            }
        }
        if (ticker == null) {
            ticker = lifecycleScope.launch { run() }
            lifecycleScope.launch {
                // Only changes matter: starting a workout while already on a call is deliberate.
                callActive(this@WorkoutService).drop(1).collect(controller::onCallChanged)
            }
        }
        return Service.START_NOT_STICKY
    }

    private suspend fun run() {
        combine(controller.state, controller.held, ::Pair).collectLatest { (state, held) ->
            val headsetWanted = held && state?.timeline?.config?.headsetControls == true
            if (headsetWanted) headset.hold(running = state.status == Status.RUNNING)
            else headset.release()
            silence.update(
                streaming = state?.status == Status.RUNNING,
                holdingButtons = headsetWanted,
            )

            when (state?.status) {
                Status.RUNNING -> {
                    holdWakeLock(state)
                    var shown: Segment? = null
                    while (true) {
                        controller.poll().forEach(app.cuePlayer::play)
                        val segment = state.segmentNow()
                        if (segment != shown) {
                            show(state)
                            shown = segment
                        }
                        delay((controller.millisToNextEvent() ?: 1).coerceAtLeast(1))
                    }
                }
                Status.PAUSED -> {
                    // Stay awake through a call, so the workout resumes the moment it ends.
                    if (controller.pausedByCall) wakeLock.acquire(MAX_CALL_MS) else releaseWakeLock()
                    show(state)
                }
                else -> {
                    if (state != null) show(state)
                    // Android silences background apps without a service: let the last cue play.
                    if (state?.status == Status.FINISHED) delay(LAST_CUE_MS)
                    releaseWakeLock()
                    if (headsetWanted) {
                        delay(IDLE_TIMEOUT_MS)
                        controller.release()
                    } else {
                        stop()
                    }
                }
            }
        }
    }

    private fun show(state: WorkoutState) =
        notifications.notify(NOTIFICATION_ID, notification(state))

    private fun stop() {
        if (controller.service === this) controller.service = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Swiping the app away ends the wait for headset buttons, but not a workout. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        controller.release()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (controller.service === this) controller.service = null
        headset.release()
        silence.update(streaming = false, holdingButtons = false)
        releaseWakeLock()
        super.onDestroy()
    }

    private fun WorkoutState.segmentNow() =
        positionAt(SystemClock.elapsedRealtime()).segment

    @SuppressLint("WakelockTimeout")
    private fun holdWakeLock(state: WorkoutState) {
        val remaining = state.timeline.totalMs - state.elapsedAt(SystemClock.elapsedRealtime())
        wakeLock.acquire(remaining + 60_000)
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun notification(state: WorkoutState?): android.app.Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        if (state == null) return builder.setContentTitle(getString(R.string.app_name)).build()

        val position = state.positionAt(SystemClock.elapsedRealtime())
        val running = state.status == Status.RUNNING
        val resting = state.timeline.config.mode == TimerMode.REST
        val phase = when {
            state.status == Status.FINISHED -> if (resting) R.string.rest_over else R.string.finished
            state.status == Status.READY -> R.string.ready
            !running -> R.string.paused
            else -> when (position.segment.phase) {
                Phase.PREPARE -> R.string.phase_prepare
                Phase.WORK -> R.string.phase_work
                Phase.REST -> R.string.phase_rest
            }
        }
        val count =
            if (resting) getString(R.string.sets_count, state.setsDone)
            else getString(R.string.round_of, position.segment.round, state.timeline.config.rounds)
        builder.setContentTitle(state.timeline.config.name)
            .setContentText("$count · ${getString(phase)}")
        val idle = state.status == Status.READY || state.status == Status.FINISHED
        val toggle = if (running) R.string.pause else if (idle) R.string.start else R.string.resume
        builder.addAction(
                if (running) R.drawable.ic_pause else R.drawable.ic_play,
                getString(toggle),
                action(ACTION_TOGGLE),
            )
            .addAction(
                R.drawable.ic_stop,
                getString(if (idle) R.string.close else R.string.stop),
                action(ACTION_STOP),
            )
        if (running) {
            builder.setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(System.currentTimeMillis() + position.remainingMs)
        } else {
            builder.setShowWhen(false)
        }
        return builder.build()
    }

    private fun action(name: String): PendingIntent = PendingIntent.getService(
        this,
        name.hashCode(),
        Intent(this, WorkoutService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val CHANNEL_ID = "workout"
        const val NOTIFICATION_ID = 1
        const val LAST_CUE_MS = 4_000L
        const val IDLE_TIMEOUT_MS = 30 * 60_000L
        const val MAX_CALL_MS = 3 * 60 * 60_000L
        const val ACTION_TOGGLE = "com.emom.timer.TOGGLE"
        const val ACTION_STOP = "com.emom.timer.STOP"
    }
}
