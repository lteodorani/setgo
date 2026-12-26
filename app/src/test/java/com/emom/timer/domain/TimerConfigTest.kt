package com.emom.timer.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerConfigTest {
    @Test fun normalizedClampsValues() {
        val c = TimerConfig("id", "  Legs ", 0, 0, -1).normalized()
        assertEquals("Legs", c.name)
        assertEquals(1, c.intervalMinutes)
        assertEquals(1, c.rounds)
        assertEquals(0, c.restMinutes)
    }

    @Test fun normalizedTrimsNotesToRounds() {
        val c = TimerConfig("id", "t", rounds = 3, notes = listOf("a", "", " ", "gone")).normalized()
        assertEquals(listOf("a"), c.notes)
        assertEquals("a", c.noteFor(1))
        assertEquals("", c.noteFor(3))
    }

    /** Timers saved before the countdown was configurable keep the 10-second one everywhere. */
    @Test fun olderTimersGetTheDefaultCountdown() {
        val c = Json.decodeFromString<TimerConfig>("""{"id":"a","name":"Old"}""")
        assertEquals(10, c.prepareSeconds)
        assertEquals(true, c.headsetControls)
        assertEquals(true, c.halfwayBeep)
        assertEquals(TimerMode.EMOM, c.mode)
        assertEquals(listOf(true, true, true), listOf(c.prepareAtStart, c.prepareAfterPause, c.prepareAfterCall))
    }

    @Test fun aRestTimerIgnoresEmomSettingsButKeepsThem() {
        val c = TimerConfig(
            "id", "t", rounds = 5, notes = listOf("a"), barStyle = BarStyle.SEGMENTED_RING,
            mode = TimerMode.REST, restSeconds = 1,
        )
        assertEquals(5, c.normalized().rounds)
        assertEquals(listOf("a"), c.normalized().notes)
        assertEquals(15, c.normalized().restSeconds)
        assertEquals(1, c.forWorkout().rounds)
        assertEquals(BarStyle.RING, c.forWorkout().barStyle)
        assertEquals(c.normalized().copy(mode = TimerMode.EMOM), c.copy(mode = TimerMode.EMOM).forWorkout())
    }

    @Test fun jsonRoundTrip() {
        val c = TimerConfig("id", "E2MOM", 2, 8, 1, listOf("10 burpees", "15 squats"), 20, prepareAfterCall = false)
        assertEquals(c, Json.decodeFromString<TimerConfig>(Json.encodeToString(c)))
    }
}
