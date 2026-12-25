package com.emom.timer.ui

import com.emom.timer.data.ThemeColors
import com.emom.timer.ui.theme.THEME_PRESETS
import com.emom.timer.ui.theme.contrastRatio
import com.emom.timer.ui.theme.formatHex
import com.emom.timer.ui.theme.isLowContrast
import com.emom.timer.ui.theme.parseHex
import com.emom.timer.ui.theme.readableOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiMathTest {
    @Test fun countdownRoundsUp() {
        assertEquals("1:00", formatSeconds(remainingSeconds(60_000)))
        assertEquals("1:00", formatSeconds(remainingSeconds(59_001)))
        assertEquals("0:10", formatSeconds(remainingSeconds(10_000)))
        assertEquals("0:01", formatSeconds(remainingSeconds(1)))
        assertEquals("0:00", formatSeconds(remainingSeconds(0)))
        assertEquals("60:00", formatSeconds(3_600))
    }

    @Test fun contrast() {
        assertEquals(21.0, contrastRatio(0x000000, 0xFFFFFF), 0.01)
        assertEquals(0x000000, readableOn(0xC6FF00))
        assertEquals(0xFFFFFF, readableOn(0x0B57D0))
        assertTrue(ThemeColors(0x222222, 0x333333, 0xFFFFFF).isLowContrast())
    }

    @Test fun presetsAreReadable() = THEME_PRESETS.forEach {
        assertFalse(it.name, it.colors.isLowContrast())
    }

    @Test fun hex() {
        assertEquals(0xC6FF00, parseHex("#c6ff00"))
        assertEquals(0x0000FF, parseHex("0000FF"))
        assertNull(parseHex("#12345"))
        assertNull(parseHex("-12345"))
        assertEquals("#0000FF", formatHex(0x0000FF))
    }
}
