package com.emom.timer.audio

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToneTest {
    @Test fun noteHasItsLengthIsLoudAndStartsAndEndsSilent() {
        val samples = renderTone(frequencyHz = 660, durationMs = 300)
        assertEquals(13_230, samples.size)
        assertEquals(0, samples.first().toInt())
        assertEquals(0, samples.last().toInt())
        val peak = samples.maxOf { abs(it.toInt()) }
        assertTrue("$peak", peak in 27_000..Short.MAX_VALUE.toInt())
    }
}
