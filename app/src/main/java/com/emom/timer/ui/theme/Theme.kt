package com.emom.timer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.emom.timer.data.ThemeColors
import com.emom.timer.data.ThemePreset
import com.emom.timer.data.luminance
import com.emom.timer.data.readableOn

val THEME_PRESETS = listOf(
    ThemePreset("Volt", ThemeColors()),
    ThemePreset("Daylight", ThemeColors(0xFFFFFF, 0x000000, 0x0B57D0)),
    ThemePreset("Amber", ThemeColors(0x000000, 0xFFFFFF, 0xFFB300)),
    ThemePreset("Signal", ThemeColors(0xFFEB3B, 0x000000, 0xB00020)),
    ThemePreset("Deep sea", ThemeColors(0x001B2E, 0xFFFFFF, 0x4DD0E1)),
)

fun rgb(value: Int): Color = Color(0xFF000000 or value.toLong())

/** Derives the whole Material scheme from the colours the user picks. */
@Composable
fun EmomTheme(colors: ThemeColors, content: @Composable () -> Unit) {
    val background = rgb(colors.background)
    val text = rgb(colors.text)
    val accent = rgb(colors.accent)
    val onAccent = rgb(readableOn(colors.accent))
    fun raised(alpha: Float) = text.copy(alpha = alpha).compositeOver(background)

    val base = if (luminance(colors.background) < 0.5) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent,
            onPrimaryContainer = onAccent,
            secondary = accent,
            onSecondary = onAccent,
            secondaryContainer = raised(0.2f),
            onSecondaryContainer = text,
            // Used only for the countdown to get ready.
            tertiary = rgb(colors.prepare),
            onTertiary = rgb(readableOn(colors.prepare)),
            background = background,
            onBackground = text,
            surface = background,
            onSurface = text,
            surfaceVariant = raised(0.14f),
            onSurfaceVariant = text.copy(alpha = 0.8f).compositeOver(background),
            surfaceContainerLowest = background,
            surfaceContainerLow = raised(0.06f),
            surfaceContainer = raised(0.08f),
            surfaceContainerHigh = raised(0.12f),
            surfaceContainerHighest = raised(0.16f),
            outline = raised(0.5f),
            outlineVariant = raised(0.25f),
        ),
        content = content,
    )
}
