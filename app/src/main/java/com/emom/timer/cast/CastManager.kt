package com.emom.timer.cast

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.emom.timer.BuildConfig
import com.emom.timer.data.Settings
import com.emom.timer.domain.WorkoutState
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Mirrors the workout to a TV. It only observes, so losing the TV cannot affect the workout.
 * Without a receiver app ID or Google Play services, [available] stays false.
 */
class CastManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val workout: Flow<WorkoutState?>,
    private val settings: Flow<Settings>,
) {
    private val _available = MutableStateFlow(false)
    val available: StateFlow<Boolean> = _available.asStateFlow()

    private val session = MutableStateFlow<CastSession?>(null)

    /** Call once, from the main thread. */
    fun start() {
        if (BuildConfig.CAST_APP_ID.isBlank()) return
        val services = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        if (services != ConnectionResult.SUCCESS) return

        CastContext.getSharedInstance(context, Executors.newSingleThreadExecutor())
            .addOnSuccessListener { cast ->
                cast.sessionManager.addSessionManagerListener(listener, CastSession::class.java)
                session.value = cast.sessionManager.currentCastSession?.takeIf { it.isConnected }
                _available.value = true
                scope.launch { mirror() }
            }
            .addOnFailureListener { Log.w(TAG, "Cast is unavailable", it) }
    }

    /** Sends on every change, then keeps repeating so a TV that missed a message catches up. */
    private suspend fun mirror() {
        combine(session, workout, settings, ::Triple)
            .collectLatest { (session, state, settings) ->
                while (session != null) {
                    val message = state
                        ?.let { CastSnapshot.of(it, settings, SystemClock.elapsedRealtime()).toJson() }
                        ?: CastSnapshot.IDLE_JSON
                    send(session, message)
                    delay(RESYNC_MS)
                }
            }
    }

    private fun send(session: CastSession, message: String) {
        try {
            session.sendMessage(NAMESPACE, message).setResultCallback { status ->
                if (!status.isSuccess) Log.w(TAG, "Message not delivered: $status")
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "TV connection lost", e)
        }
    }

    private val listener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(s: CastSession, sessionId: String) { session.value = s }
        override fun onSessionResumed(s: CastSession, wasSuspended: Boolean) { session.value = s }
        override fun onSessionSuspended(s: CastSession, reason: Int) { session.value = null }
        override fun onSessionEnded(s: CastSession, error: Int) { session.value = null }
        override fun onSessionStarting(s: CastSession) = Unit
        override fun onSessionStartFailed(s: CastSession, error: Int) = Unit
        override fun onSessionEnding(s: CastSession) = Unit
        override fun onSessionResuming(s: CastSession, sessionId: String) = Unit
        override fun onSessionResumeFailed(s: CastSession, error: Int) = Unit
    }

    private companion object {
        const val TAG = "EmomCast"
        const val NAMESPACE = "urn:x-cast:com.emom.timer"
        const val RESYNC_MS = 5_000L
    }
}
