package com.emom.timer.data

import com.emom.timer.ui.theme.THEME_PRESETS
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test fun savingAPresetAddsItAndSameNameReplaces() {
        val red = ThemeColors(accent = 0xFF0000)
        val blue = ThemeColors(accent = 0x0000FF)
        val saved = Settings(colors = red).withPresetSaved(" Gym ").copy(colors = blue)
        assertEquals(listOf(ThemePreset("Gym", red)), saved.savedPresets)
        assertEquals(listOf(ThemePreset("gym", blue)), saved.withPresetSaved("gym").savedPresets)
        assertEquals(emptyList<ThemePreset>(), saved.withPresetDeleted("Gym").savedPresets)
    }

    @Test fun jsonRoundTrip() {
        val s = Settings(ThemeColors(1, 2, 3, 4), BarStyle.SEGMENTED_RING).withPresetSaved("Mine")
        assertEquals(s, Json.decodeFromString<Settings>(Json.encodeToString(s)))
    }

    /** Settings stored before the countdown colour existed get one that suits their colours. */
    @Test fun olderSettingsStillMatchTheirPreset() {
        val daylight = THEME_PRESETS.single { it.name == "Daylight" }.colors
        val stored = """{"colors":{"background":16777215,"text":0,"accent":${0x0B57D0}}}"""
        assertEquals(daylight, Json.decodeFromString<Settings>(stored).colors)
    }

    @Test fun countdownColourIsReadableAndDistinctInEveryPreset() = THEME_PRESETS.forEach {
        val c = it.colors
        assertTrue(it.name, contrastRatio(c.background, c.prepare) >= 4.5)
        assertTrue(it.name, c.prepare != c.text && c.prepare != c.accent)
    }
}
