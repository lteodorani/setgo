package com.emom.timer.ui.theme

import com.emom.timer.data.ThemeColors
import kotlin.math.pow

/** WCAG contrast ratio (1 to 21) of two 0xRRGGBB colours. */
fun contrastRatio(a: Int, b: Int): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

fun luminance(rgb: Int): Double {
    fun channel(shift: Int): Double {
        val c = (rgb shr shift and 0xFF) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}

/** Black or white, whichever reads better on [rgb]. */
fun readableOn(rgb: Int): Int =
    if (contrastRatio(rgb, 0x000000) >= contrastRatio(rgb, 0xFFFFFF)) 0x000000 else 0xFFFFFF

fun ThemeColors.isLowContrast(): Boolean =
    contrastRatio(background, text) < 4.5 || contrastRatio(background, accent) < 3.0

fun formatHex(rgb: Int): String = "#%06X".format(rgb and 0xFFFFFF)

/** Accepts RRGGBB with or without '#'; null if invalid. */
fun parseHex(input: String): Int? =
    input.trim().removePrefix("#")
        .takeIf { it.length == 6 && it.all { c -> c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F' } }
        ?.toInt(16)
