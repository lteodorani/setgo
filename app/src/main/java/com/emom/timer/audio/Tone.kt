package com.emom.timer.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** A short generated beep, kept in memory so it starts without decoding or loading. */
class Tone(attributes: AudioAttributes, frequencyHz: Int, durationMs: Int) {
    private val track: AudioTrack

    init {
        val samples = render(frequencyHz, durationMs)
        track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()
        track.write(samples, 0, samples.size)
    }

    fun play() {
        track.stop()
        track.reloadStaticData()
        track.play()
    }

    private fun render(frequencyHz: Int, durationMs: Int): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1_000
        val fade = SAMPLE_RATE * FADE_MS / 1_000
        return ShortArray(count) { i ->
            // Fading both ends avoids audible clicks.
            val envelope = min(1.0, min(i, count - i) / fade.toDouble())
            (sin(2 * PI * frequencyHz * i / SAMPLE_RATE) * envelope * AMPLITUDE).toInt().toShort()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val FADE_MS = 8
        const val AMPLITUDE = Short.MAX_VALUE * 0.85
    }
}
