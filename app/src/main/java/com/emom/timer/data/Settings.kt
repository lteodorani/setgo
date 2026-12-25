package com.emom.timer.data

import kotlinx.serialization.Serializable

enum class BarStyle { LINEAR, SEGMENTED, RING }

/** Opaque colours as 0xRRGGBB. */
@Serializable
data class ThemeColors(
    val background: Int = 0x000000,
    val text: Int = 0xFFFFFF,
    val accent: Int = 0xC6FF00,
)

@Serializable
data class Settings(
    val colors: ThemeColors = ThemeColors(),
    val barStyle: BarStyle = BarStyle.LINEAR,
)
