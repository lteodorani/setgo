package com.emom.timer.ui.workout

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.emom.timer.domain.WorkoutTimeline

// Progress is passed as a lambda and read while drawing, so each frame redraws without recomposing.

/** Fills over the current work or rest phase. */
@Composable
fun LinearProgress(color: Color, track: Color, modifier: Modifier, progress: () -> Float) =
    Canvas(modifier) { bar(0f, size.width, progress(), color, track) }

/** One segment per round; a round's segment also covers the rest that follows it. */
@Composable
fun SegmentedProgress(
    timeline: WorkoutTimeline,
    color: Color,
    track: Color,
    modifier: Modifier,
    elapsedMs: () -> Long,
) = Canvas(modifier) {
    val rounds = timeline.config.rounds
    val elapsed = elapsedMs()
    val slot = size.width / rounds
    val gap = minOf(4.dp.toPx(), slot * 0.25f)
    for (round in 1..rounds) {
        val start = timeline.roundStartMs(round) ?: 0
        val end = timeline.roundStartMs(round + 1) ?: timeline.totalMs
        val fraction = ((elapsed - start).toFloat() / (end - start)).coerceIn(0f, 1f)
        bar((round - 1) * slot + gap / 2, slot - gap, fraction, color, track)
    }
}

/** Fills clockwise from the top over the current phase. */
@Composable
fun RingProgress(color: Color, track: Color, modifier: Modifier, progress: () -> Float) =
    Canvas(modifier) {
        val stroke = size.minDimension * 0.05f
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        val arc = Size(diameter, diameter)
        drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
        drawArc(
            color, -90f, 360f * progress(), false, topLeft, arc,
            style = Stroke(stroke, cap = StrokeCap.Butt),
        )
    }

private fun DrawScope.bar(x: Float, width: Float, fraction: Float, color: Color, track: Color) {
    val radius = CornerRadius(minOf(width, size.height) / 4)
    drawRoundRect(track, Offset(x, 0f), Size(width, size.height), radius)
    if (fraction > 0) {
        drawRoundRect(color, Offset(x, 0f), Size(width * fraction, size.height), radius)
    }
}
