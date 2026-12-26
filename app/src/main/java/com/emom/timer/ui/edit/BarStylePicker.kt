package com.emom.timer.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.emom.timer.R
import com.emom.timer.domain.BarStyle
import com.emom.timer.domain.TimerConfig
import com.emom.timer.domain.TimerMode
import com.emom.timer.domain.WorkoutTimeline
import com.emom.timer.ui.workout.LinearProgress
import com.emom.timer.ui.workout.RingProgress
import com.emom.timer.ui.workout.SegmentedProgress
import com.emom.timer.ui.workout.SegmentedRingProgress

private val BarStyle.label: Int
    get() = when (this) {
        BarStyle.LINEAR -> R.string.style_linear
        BarStyle.SEGMENTED -> R.string.style_segmented
        BarStyle.RING -> R.string.style_ring
        BarStyle.SEGMENTED_RING -> R.string.style_segmented_ring
    }

/** Progress style choice, previewed with the rounds of [config]. */
@Composable
fun BarStylePicker(config: TimerConfig, onChange: (BarStyle) -> Unit) = Column {
    val shown = remember(config) { config.forWorkout() }
    // Segments stand for rounds, which a rest timer does not have.
    val styles = when (config.mode) {
        TimerMode.EMOM -> BarStyle.entries
        TimerMode.REST -> listOf(BarStyle.LINEAR, BarStyle.RING)
    }
    SettingLabel(
        stringResource(R.string.progress_style),
        stringResource(
            when (shown.barStyle) {
                BarStyle.LINEAR -> R.string.style_linear_help
                BarStyle.SEGMENTED -> R.string.style_segmented_help
                BarStyle.RING -> R.string.style_ring_help
                BarStyle.SEGMENTED_RING -> R.string.style_segmented_ring_help
            },
        ),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        styles.forEach { style ->
            FilterChip(
                selected = shown.barStyle == style,
                onClick = { onChange(style) },
                label = { Text(stringResource(style.label)) },
            )
        }
    }
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val sample = remember(config) { WorkoutTimeline(shown) }
    val elapsed = { (sample.totalMs * 0.6f).toLong() }
    val bar = Modifier.fillMaxWidth().height(24.dp)
    val ring = Modifier.size(96.dp)
    Box(Modifier.fillMaxWidth().height(112.dp), Alignment.Center) {
        when (shown.barStyle) {
            BarStyle.LINEAR -> LinearProgress(color, track, bar) { 0.6f }
            BarStyle.SEGMENTED -> SegmentedProgress(sample, color, track, bar, elapsed)
            BarStyle.RING -> RingProgress(color, track, ring) { 0.6f }
            BarStyle.SEGMENTED_RING -> SegmentedRingProgress(sample, color, track, ring, elapsed)
        }
    }
}
