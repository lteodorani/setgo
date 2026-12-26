package com.emom.timer.audio

import android.media.AudioAttributes
import android.os.SystemClock

/**
 * Silence with two uses. Streaming it keeps a Bluetooth link awake: links go to sleep a few seconds
 * after the last sound, and waking up delays the next one, which made the first of the 3-2-1 notes
 * late. Starting it also makes this the last app that began to play, which decides who gets
 * headset buttons.
 */
class SilentOutput {
    private val tone by lazy {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        Tone(attributes, ShortArray(ONE_SECOND))
    }
    private var streaming = false
    private var holdingButtons = false

    /** When silence last started, in [SystemClock.elapsedRealtime] time. */
    var startedAt = 0L
        private set

    /** Any change starts the silence anew, so Android decides again who gets headset buttons. */
    fun update(streaming: Boolean, holdingButtons: Boolean) {
        if (streaming == this.streaming && holdingButtons == this.holdingButtons) return
        this.streaming = streaming
        this.holdingButtons = holdingButtons
        restart()
    }

    fun restart() {
        startedAt = SystemClock.elapsedRealtime()
        tone.play(loop = streaming, keepActive = holdingButtons)
    }

    private companion object {
        const val ONE_SECOND = 44_100
    }
}
