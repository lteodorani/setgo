package com.emom.timer.ui

import java.util.Locale

/** Whole seconds, m:ss. */
fun formatSeconds(seconds: Long): String =
    String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

/** Rounds up, so a countdown shows its full length at the start and 0:01 until it ends. */
fun remainingSeconds(ms: Long): Long = (ms + 999) / 1_000
