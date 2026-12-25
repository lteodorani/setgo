package com.emom.timer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.util.Log
import com.emom.timer.domain.Cue
import java.util.Locale

/**
 * Plays cues on the media stream, so they follow the media volume (including zero). Other audio is
 * ducked around each cue. When focus is refused, for example during a call, the cue is skipped.
 */
class CuePlayer(context: Context) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val toneAttributes = attributes(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    private val beep by lazy { Tone(toneAttributes, frequencyHz = 880, durationMs = 180) }
    private val voiceFallback by lazy { Tone(toneAttributes, frequencyHz = 1_320, durationMs = 500) }

    private enum class Voice { OFF, STARTING, READY, UNAVAILABLE }

    private var voice = Voice.OFF
    private var tts: TextToSpeech? = null
    private var pending: Pair<String, Long>? = null

    private var hasFocus = false
    private val focusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(toneAttributes)
            .setOnAudioFocusChangeListener({ change -> if (change < 0) hasFocus = false }, handler)
            .build()
    private val releaseFocus = Runnable {
        audioManager.abandonAudioFocusRequest(focusRequest)
        hasFocus = false
    }

    /** Starts the speech engine ahead of the first cue. Safe to call repeatedly. */
    fun warmUp() {
        if (voice == Voice.STARTING || voice == Voice.READY) return
        voice = Voice.STARTING
        tts?.shutdown()
        tts = TextToSpeech(appContext) { status -> handler.post { onVoiceInit(status) } }
    }

    fun play(cue: Cue) {
        Log.d(TAG, "cue=$cue at=${SystemClock.elapsedRealtime()}")
        when (cue) {
            is Cue.RoundStart -> speak("Round ${cue.round}")
            Cue.TenSecondsLeft -> speak("10 seconds left")
            Cue.Finished -> speak("Finished!")
            Cue.Midpoint, is Cue.Countdown -> if (acquireFocus(BEEP_FOCUS_MS)) beep.play()
        }
    }

    private fun onVoiceInit(status: Int) {
        val engine = tts
        val language =
            if (status == TextToSpeech.SUCCESS && engine != null) engine.setLanguage(Locale.US)
            else TextToSpeech.LANG_NOT_SUPPORTED
        voice = if (language >= TextToSpeech.LANG_AVAILABLE) Voice.READY else Voice.UNAVAILABLE
        Log.d(TAG, "voice=$voice")
        engine?.setAudioAttributes(attributes(AudioAttributes.CONTENT_TYPE_SPEECH))
        pending?.let { (text, at) ->
            if (SystemClock.elapsedRealtime() - at < PENDING_MAX_AGE_MS) speak(text)
        }
        pending = null
    }

    private fun speak(text: String) {
        when (voice) {
            Voice.OFF, Voice.STARTING -> {
                pending = text to SystemClock.elapsedRealtime()
                warmUp()
            }
            Voice.READY -> if (acquireFocus(VOICE_FOCUS_MS)) {
                val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
                if (result != TextToSpeech.SUCCESS) {
                    voiceFallback.play()
                    voice = Voice.UNAVAILABLE
                    warmUp()
                }
            }
            Voice.UNAVAILABLE -> if (acquireFocus(BEEP_FOCUS_MS)) voiceFallback.play()
        }
    }

    /** Holds focus for [holdMs], so the 3-2-1 beeps duck other audio once instead of three times. */
    private fun acquireFocus(holdMs: Long): Boolean {
        if (!hasFocus) {
            hasFocus = audioManager.requestAudioFocus(focusRequest) ==
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        handler.removeCallbacks(releaseFocus)
        if (hasFocus) handler.postDelayed(releaseFocus, holdMs)
        else Log.d(TAG, "focus refused, cue skipped")
        return hasFocus
    }

    private fun attributes(contentType: Int) = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(contentType)
        .build()

    private companion object {
        const val TAG = "EmomCue"
        const val BEEP_FOCUS_MS = 1_300L
        const val VOICE_FOCUS_MS = 2_500L
        const val PENDING_MAX_AGE_MS = 2_000L
    }
}
