package com.emom.timer.ui.workout

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emom.timer.R
import com.emom.timer.domain.BarStyle
import com.emom.timer.domain.Phase
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerMode
import com.emom.timer.domain.WorkoutState
import com.emom.timer.ui.AppBar
import com.emom.timer.ui.formatSeconds
import com.emom.timer.ui.remainingSeconds

class WorkoutActions(
    val toggle: () -> Unit,
    val reset: () -> Unit,
)

@Composable
fun WorkoutScreen(
    state: WorkoutState,
    actions: WorkoutActions,
    onBack: () -> Unit,
    appBarActions: @Composable () -> Unit = {},
) {
    val running = state.status == Status.RUNNING
    KeepScreenOn(running)
    val now = rememberNow(state)

    Scaffold(
        topBar = { AppBar(state.timeline.config.name, onBack, appBarActions) },
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            if (maxWidth > maxHeight) {
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClockArea(state, now, actions.toggle, Modifier.weight(1.4f).fillMaxHeight())
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Hud(state, now)
                        ResetButton(actions.reset)
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Hud(state, now)
                    ClockArea(state, now, actions.toggle, Modifier.weight(1f).fillMaxWidth())
                    ResetButton(actions.reset)
                }
            }
        }
    }
}

/** The current time, refreshed every frame while running. */
@Composable
internal fun rememberNow(state: WorkoutState): State<Long> =
    produceState(SystemClock.elapsedRealtime(), state) {
        value = SystemClock.elapsedRealtime()
        while (state.status == Status.RUNNING) {
            withFrameNanos { value = SystemClock.elapsedRealtime() }
        }
    }

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun ClockArea(
    state: WorkoutState,
    now: State<Long>,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val timeline = state.timeline
    val barStyle = timeline.config.barStyle
    val segment by remember(state) {
        derivedStateOf { state.positionAt(now.value).segment }
    }
    val resting = segment.phase == Phase.REST
    val colors = MaterialTheme.colorScheme
    val barColor = phaseColor(segment.phase)
    val track = colors.surfaceVariant
    val progress = { state.positionAt(now.value).progress }
    val paused = state.status == Status.PAUSED

    val tapLabel = stringResource(
        when (state.status) {
            Status.RUNNING -> R.string.pause
            Status.PAUSED -> R.string.resume
            else -> R.string.start
        },
    )
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClickLabel = tapLabel, role = Role.Button, onClick = onTap),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (barStyle == BarStyle.RING || barStyle == BarStyle.SEGMENTED_RING) {
            BoxWithConstraints(Modifier.weight(1f, fill = false), Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                val ring = Modifier.size(side).alpha(dimIf(paused))
                if (barStyle == BarStyle.RING) RingProgress(barColor, track, ring, progress)
                else SegmentedRingProgress(timeline, barColor, track, ring) { state.elapsedAt(now.value) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PhaseLabel(state, segment.phase)
                    ClockText(state, now, side * 0.76f, side * 0.4f, paused)
                }
            }
        } else {
            PhaseLabel(state, segment.phase)
            BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth(), Alignment.Center) {
                ClockText(state, now, maxWidth, maxHeight, paused)
            }
            val bar = Modifier.fillMaxWidth().height(28.dp).alpha(dimIf(paused))
            if (barStyle == BarStyle.LINEAR) LinearProgress(barColor, track, bar, progress)
            else SegmentedProgress(timeline, barColor, track, bar) { state.elapsedAt(now.value) }
        }
        Spacer(Modifier.height(16.dp))
        if (timeline.config.notes.isNotEmpty()) {
            // Always two lines tall, so the clock stays put whatever each round's note is.
            Text(
                if (resting) "" else timeline.config.noteFor(segment.round),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            stringResource(
                when (state.status) {
                    Status.READY -> R.string.tap_to_start
                    Status.RUNNING -> R.string.tap_to_pause
                    Status.PAUSED -> R.string.tap_to_resume
                    Status.FINISHED ->
                        if (timeline.config.mode == TimerMode.REST) R.string.tap_to_rest_again
                        else R.string.tap_to_restart
                },
            ),
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
internal fun phaseColor(phase: Phase): Color = when (phase) {
    Phase.PREPARE -> MaterialTheme.colorScheme.tertiary
    Phase.WORK -> MaterialTheme.colorScheme.primary
    Phase.REST -> MaterialTheme.colorScheme.onBackground
}

internal fun dimIf(paused: Boolean) = if (paused) 0.4f else 1f

@Composable
private fun PhaseLabel(state: WorkoutState, phase: Phase) {
    val status = state.status
    val isRestTimer = state.timeline.config.mode == TimerMode.REST
    val text = when (status) {
        Status.READY -> R.string.ready
        Status.PAUSED -> R.string.paused
        Status.FINISHED -> if (isRestTimer) R.string.rest_over else R.string.finished
        Status.RUNNING -> when (phase) {
            Phase.PREPARE -> R.string.phase_prepare
            Phase.WORK -> R.string.phase_work
            Phase.REST -> R.string.phase_rest
        }
    }
    Text(
        stringResource(text).uppercase(),
        maxLines = 1,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = if (status == Status.RUNNING) phaseColor(phase) else MaterialTheme.colorScheme.primary,
    )
}

/** The largest readout that fits, sized for the longest text this timer will show. */
@Composable
private fun ClockText(
    state: WorkoutState,
    now: State<Long>,
    maxWidth: Dp,
    maxHeight: Dp,
    paused: Boolean,
) {
    val timeline = state.timeline
    val text by remember(state) {
        derivedStateOf {
            formatSeconds(remainingSeconds(state.positionAt(now.value).remainingMs))
        }
    }
    val preparing by remember(state) {
        derivedStateOf { state.positionAt(now.value).segment.phase == Phase.PREPARE }
    }
    val longest = remember(timeline) {
        formatSeconds(timeline.segments.maxOf { it.durationMs } / 1_000).length
    }
    val size = minOf(maxWidth / (longest * 0.56f), maxHeight / 1.2f)
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(
        text,
        Modifier.alpha(dimIf(paused)),
        color = if (preparing) phaseColor(Phase.PREPARE) else MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(
            fontSize = fontSize,
            lineHeight = fontSize * 1.1f,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        ),
    )
}

@Composable
private fun Hud(state: WorkoutState, now: State<Long>) {
    val timeline = state.timeline
    if (timeline.config.mode == TimerMode.REST) {
        Row(Modifier.fillMaxWidth()) {
            HudItem(stringResource(R.string.hud_sets), state.setsDone.toString())
        }
        return
    }
    val round by remember(state) {
        derivedStateOf { state.positionAt(now.value).segment.round }
    }
    val seconds by remember(state) { derivedStateOf { state.elapsedAt(now.value) / 1_000 } }
    Row(Modifier.fillMaxWidth()) {
        HudItem(stringResource(R.string.hud_round), "$round/${timeline.config.rounds}")
        HudItem(stringResource(R.string.hud_elapsed), formatSeconds(seconds))
        HudItem(
            stringResource(R.string.hud_total),
            stringResource(R.string.minutes_value, timeline.config.totalMinutes),
        )
    }
}

@Composable
private fun RowScope.HudItem(label: String, value: String) =
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }

@Composable
private fun ResetButton(onClick: () -> Unit) = FilledTonalIconButton(onClick, Modifier.size(64.dp)) {
    Icon(painterResource(R.drawable.ic_reset), stringResource(R.string.reset))
}
