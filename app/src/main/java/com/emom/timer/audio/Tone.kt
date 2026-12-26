package com.emom.timer.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

private const val SAMPLE_RATE = 44_100

/** A short generated note, kept in memory so it starts without decoding or loading. */
class Tone(attributes: AudioAttributes, frequencyHz: Int, durationMs: Int) {
    private val track: AudioTrack

    init {
        val samples = renderTone(frequencyHz, durationMs)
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
}

/** An arcade-like note: odd harmonics give it an electronic edge, and it dies away gently. */
internal fun renderTone(frequencyHz: Int, durationMs: Int): ShortArray {
    val count = SAMPLE_RATE * durationMs / 1_000
    val fade = SAMPLE_RATE * 8 / 1_000
    val wave = DoubleArray(count) { i ->
        val phase = 2 * PI * frequencyHz * i / SAMPLE_RATE
        val note = sin(phase) + sin(3 * phase) / 3 + sin(5 * phase) / 5
        // Fading both ends avoids audible clicks.
        val edges = min(1.0, min(i, count - 1 - i) / fade.toDouble())
        note * edges * exp(-1.2 * i / count)
    }
    val peak = wave.maxOf(::abs)
    return ShortArray(count) { i -> (wave[i] / peak * Short.MAX_VALUE * 0.85).toInt().toShort() }
}
