package com.emom.timer.ui.workout

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
    val elapsed = elapsedMs()
    val slot = size.width / timeline.config.rounds
    val gap = minOf(4.dp.toPx(), slot * 0.25f)
    for (round in 1..timeline.config.rounds) {
        val x = (round - 1) * slot + gap / 2
        bar(x, slot - gap, timeline.roundFraction(round, elapsed), color, track)
    }
}

/** The same segments, arranged clockwise from the top. */
@Composable
fun SegmentedRingProgress(
    timeline: WorkoutTimeline,
    color: Color,
    track: Color,
    modifier: Modifier,
    elapsedMs: () -> Long,
) = Canvas(modifier) {
    val elapsed = elapsedMs()
    val rounds = timeline.config.rounds
    val slot = 360f / rounds
    // Even a single round keeps its gap, to tell this style from the plain ring.
    val gap = minOf(4f, slot * 0.25f)
    for (round in 1..rounds) {
        val start = -90f + (round - 1) * slot + gap / 2
        ringArc(track, start, slot - gap)
        ringArc(color, start, (slot - gap) * timeline.roundFraction(round, elapsed))
    }
}

/** Fills clockwise from the top over the current phase. */
@Composable
fun RingProgress(color: Color, track: Color, modifier: Modifier, progress: () -> Float) =
    Canvas(modifier) {
        ringArc(track, 0f, 360f)
        ringArc(color, -90f, 360f * progress())
    }

private fun WorkoutTimeline.roundFraction(round: Int, elapsedMs: Long): Float {
    val start = roundStartMs(round) ?: 0
    val end = roundStartMs(round + 1) ?: totalMs
    return ((elapsedMs - start).toFloat() / (end - start)).coerceIn(0f, 1f)
}

private fun DrawScope.ringArc(color: Color, startAngle: Float, sweep: Float) {
    if (sweep <= 0) return
    val stroke = size.minDimension * 0.05f
    val diameter = size.minDimension - stroke
    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
    drawArc(color, startAngle, sweep, false, topLeft, Size(diameter, diameter), style = Stroke(stroke))
}

private fun DrawScope.bar(x: Float, width: Float, fraction: Float, color: Color, track: Color) {
    val radius = CornerRadius(minOf(width, size.height) / 4)
    drawRoundRect(track, Offset(x, 0f), Size(width, size.height), radius)
    if (fraction > 0) {
        drawRoundRect(color, Offset(x, 0f), Size(width * fraction, size.height), radius)
    }
}
