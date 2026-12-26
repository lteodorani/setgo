package com.emom.timer.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

private const val SAMPLE_RATE = 44_100

/** Generous, so that a note is not cut short on slow outputs such as Bluetooth. */
private const val OUTPUT_LATENCY_MS = 400L

/** A short sound, kept in memory so it starts without decoding or loading. */
class Tone(attributes: AudioAttributes, samples: ShortArray) {
    constructor(attributes: AudioAttributes, frequencyHz: Int, durationMs: Int) :
        this(attributes, renderTone(frequencyHz, durationMs))

    private val track: AudioTrack
    private val handler = Handler(Looper.getMainLooper())
    private val frames = samples.size
    private val durationMs = samples.size * 1_000L / SAMPLE_RATE

    /**
     * A finished track still counts as playing until stopped. Android would then not notice the
     * next sound as a new one, which decides who gets headset buttons.
     */
    private val stop = Runnable { track.stop() }

    init {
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

    /**
     * With [loop], repeats until played again. With [keepActive], plays once, but Android goes on
     * treating the app as playing afterwards.
     */
    fun play(loop: Boolean = false, keepActive: Boolean = false) {
        track.stop()
        track.reloadStaticData()
        track.setLoopPoints(0, frames, if (loop) -1 else 0)
        track.play()
        handler.removeCallbacks(stop)
        if (!loop && !keepActive) handler.postDelayed(stop, durationMs + OUTPUT_LATENCY_MS)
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
