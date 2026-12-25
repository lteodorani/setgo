package com.emom.timer.data

import kotlinx.serialization.Serializable

enum class BarStyle { LINEAR, SEGMENTED, RING, SEGMENTED_RING }

/** Opaque colours as 0xRRGGBB. */
@Serializable
data class ThemeColors(
    val background: Int = 0x000000,
    val text: Int = 0xFFFFFF,
    val accent: Int = 0xC6FF00,
    /** Clock colour during the countdown to get ready. */
    val prepare: Int = distinctPrepareColor(background, text, accent),
)

@Serializable
data class ThemePreset(val name: String, val colors: ThemeColors)

@Serializable
data class Settings(
    val colors: ThemeColors = ThemeColors(),
    val barStyle: BarStyle = BarStyle.RING,
    /** Presets saved by the user, identified by name. */
    val savedPresets: List<ThemePreset> = emptyList(),
) {
    /** Saves the current colours as [name], replacing a saved preset with the same name. */
    fun withPresetSaved(name: String): Settings {
        val preset = ThemePreset(name.trim(), colors)
        val index = savedPresets.indexOfFirst { it.name.equals(preset.name, ignoreCase = true) }
        val presets =
            if (index < 0) savedPresets + preset
            else savedPresets.toMutableList().also { it[index] = preset }
        return copy(savedPresets = presets)
    }

    fun withPresetDeleted(name: String): Settings =
        copy(savedPresets = savedPresets.filterNot { it.name == name })
}
