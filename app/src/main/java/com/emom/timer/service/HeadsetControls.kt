package com.emom.timer.service

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import com.emom.timer.audio.Tone

enum class HeadsetCommand { TOGGLE, RESET, IGNORE }

/**
 * What a media key does; null if it is not a media key. Play and pause are not told apart: with
 * music playing, a headset may send the opposite of what the timer needs. Headsets send "next" for
 * a double press and "previous" for a triple one.
 */
fun headsetCommand(keyCode: Int): HeadsetCommand? = when (keyCode) {
    KeyEvent.KEYCODE_MEDIA_PLAY,
    KeyEvent.KEYCODE_MEDIA_PAUSE,
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    KeyEvent.KEYCODE_HEADSETHOOK -> HeadsetCommand.TOGGLE
    KeyEvent.KEYCODE_MEDIA_NEXT -> HeadsetCommand.RESET
    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
    KeyEvent.KEYCODE_MEDIA_STOP,
    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
    KeyEvent.KEYCODE_MEDIA_REWIND -> HeadsetCommand.IGNORE
    else -> null
}

/**
 * Receives headset buttons through a media session. Android gives them to the app that was the
 * last to start playing audio and still counts as playing. So this claims them with a moment of
 * silence that is never marked as finished, and again whenever something else starts to play.
 */
class HeadsetControls(private val context: Context, private val onCommand: (HeadsetCommand) -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var session: MediaSession? = null
    private var activePlayers = 0
    private var claimedAt = 0L
    private val retry = Runnable { claim() }

    private val silence by lazy {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        Tone(attributes, ShortArray(SILENCE_SAMPLES))
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
            val started = configs.size > activePlayers
            activePlayers = configs.size
            // Our own silence shows up here too.
            val ours = SystemClock.elapsedRealtime() - claimedAt < OWN_PLAYBACK_MS
            if (started && !ours) {
                claim()
                // A claim goes unnoticed while one of our own notes is sounding: try once more.
                handler.removeCallbacks(retry)
                handler.postDelayed(retry, RETRY_MS)
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback() {
        override fun onMediaButtonEvent(intent: Intent): Boolean {
            val event = IntentCompat.getParcelableExtra(
                intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java,
            ) ?: return false
            val command = headsetCommand(event.keyCode)
            Log.d(TAG, "$event -> $command")
            if (command == null) return false
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) onCommand(command)
            return true
        }
    }

    /** Takes the buttons, or updates the state shown to the headset if already holding them. */
    fun hold(running: Boolean) {
        val current = session ?: MediaSession(context, "EMOM").also {
            it.setCallback(sessionCallback, handler)
            session = it
        }
        val state = if (running) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        current.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
        if (!current.isActive) {
            current.isActive = true
            activePlayers = audioManager.activePlaybackConfigurations.size
            audioManager.registerAudioPlaybackCallback(playbackCallback, handler)
            claim()
        }
    }

    /** Gives the buttons back to the music. */
    fun release() {
        val current = session ?: return
        audioManager.unregisterAudioPlaybackCallback(playbackCallback)
        handler.removeCallbacks(retry)
        current.isActive = false
        current.release()
        session = null
        // Android looks for a new owner only when something starts to play; until then the buttons
        // would do nothing. This app no longer has a session, so the music gets them.
        silence.play()
    }

    private fun claim() {
        claimedAt = SystemClock.elapsedRealtime()
        silence.play(keepActive = true)
    }

    private companion object {
        const val TAG = "EmomHeadset"
        const val SILENCE_SAMPLES = 4_410
        const val OWN_PLAYBACK_MS = 500L
        const val RETRY_MS = 1_500L
    }
}
