package com.emom.timer.data

import com.emom.timer.domain.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultTimersTest {
    @Test fun thereIsOneOfEachTypeAndTheyAreValid() {
        val timers = TimerRepository.DEFAULT_TIMERS
        assertEquals(listOf(TimerMode.EMOM, TimerMode.REST), timers.map { it.mode })
        assertEquals(timers, timers.map { it.normalized() })
        assertEquals(timers[0].rounds, timers[0].notes.size)
    }
}
