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
import com.emom.timer.domain.Phase
import com.emom.timer.domain.Segment
import com.emom.timer.domain.Status
import com.emom.timer.domain.WorkoutState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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
        // Android requires this after every startForegroundService call, even if we stop right away.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(controller.state.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        when (intent?.action) {
            ACTION_TOGGLE -> controller.toggle()
            ACTION_STOP -> controller.reset()
        }
        if (ticker == null) ticker = lifecycleScope.launch { run() }
        return Service.START_NOT_STICKY
    }

    private suspend fun run(): Nothing = controller.state.collectLatest { state ->
        when (state?.status) {
            Status.RUNNING -> {
                holdWakeLock(state)
                var shown: Segment? = null
                while (true) {
                    controller.poll().forEach(app.cuePlayer::play)
                    val segment = state.segmentNow()
                    if (segment != shown) {
                        notifications.notify(NOTIFICATION_ID, notification(state))
                        shown = segment
                    }
                    delay((controller.millisToNextEvent() ?: 1).coerceAtLeast(1))
                }
            }
            Status.PAUSED -> {
                releaseWakeLock()
                notifications.notify(NOTIFICATION_ID, notification(state))
            }
            else -> {
                releaseWakeLock()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun WorkoutState.segmentNow() =
        timeline.positionAt(elapsedAt(SystemClock.elapsedRealtime())).segment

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

        val position = state.timeline.positionAt(state.elapsedAt(SystemClock.elapsedRealtime()))
        val running = state.status == Status.RUNNING
        val phase = when {
            !running -> R.string.paused
            position.segment.phase == Phase.WORK -> R.string.phase_work
            else -> R.string.phase_rest
        }
        val round = getString(
            R.string.round_of,
            position.segment.round,
            state.timeline.config.rounds,
        )
        builder.setContentTitle(state.timeline.config.name)
            .setContentText("$round · ${getString(phase)}")
            .addAction(
                if (running) R.drawable.ic_pause else R.drawable.ic_play,
                getString(if (running) R.string.pause else R.string.resume),
                action(ACTION_TOGGLE),
            )
            .addAction(R.drawable.ic_stop, getString(R.string.stop), action(ACTION_STOP))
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
        const val ACTION_TOGGLE = "com.emom.timer.TOGGLE"
        const val ACTION_STOP = "com.emom.timer.STOP"
    }
}
