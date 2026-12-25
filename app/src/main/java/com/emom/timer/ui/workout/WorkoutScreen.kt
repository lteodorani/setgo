package com.emom.timer.ui.workout

import android.os.SystemClock
import androidx.annotation.DrawableRes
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
import androidx.compose.material3.Button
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
import com.emom.timer.data.BarStyle
import com.emom.timer.domain.Phase
import com.emom.timer.domain.Status
import com.emom.timer.domain.WorkoutState
import com.emom.timer.ui.AppBar
import com.emom.timer.ui.formatSeconds
import com.emom.timer.ui.remainingSeconds

class WorkoutActions(
    val toggle: () -> Unit,
    val reset: () -> Unit,
    val previous: () -> Unit,
    val next: () -> Unit,
)

@Composable
fun WorkoutScreen(
    state: WorkoutState,
    barStyle: BarStyle,
    actions: WorkoutActions,
    onBack: () -> Unit,
    appBarActions: @Composable () -> Unit = {},
) {
    val running = state.status == Status.RUNNING
    KeepScreenOn(running)
    val elapsed = rememberElapsed(state)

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
                    ClockArea(state, barStyle, elapsed, actions.toggle, Modifier.weight(1.4f).fillMaxHeight())
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Hud(state, elapsed)
                        Controls(state.status, actions)
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Hud(state, elapsed)
                    ClockArea(state, barStyle, elapsed, actions.toggle, Modifier.weight(1f).fillMaxWidth())
                    Controls(state.status, actions)
                }
            }
        }
    }
}

/** Elapsed workout time, refreshed every frame while running. */
@Composable
private fun rememberElapsed(state: WorkoutState): State<Long> =
    produceState(state.elapsedAt(SystemClock.elapsedRealtime()), state) {
        value = state.elapsedAt(SystemClock.elapsedRealtime())
        while (state.status == Status.RUNNING) {
            withFrameNanos { value = state.elapsedAt(SystemClock.elapsedRealtime()) }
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
    barStyle: BarStyle,
    elapsed: State<Long>,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val timeline = state.timeline
    val segment by remember(state) {
        derivedStateOf { timeline.positionAt(elapsed.value).segment }
    }
    val resting = segment.phase == Phase.REST
    val colors = MaterialTheme.colorScheme
    val barColor = if (resting) colors.onBackground else colors.primary
    val track = colors.surfaceVariant
    val progress = { timeline.positionAt(elapsed.value).progress }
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
        if (barStyle == BarStyle.RING) {
            BoxWithConstraints(Modifier.weight(1f, fill = false), Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                RingProgress(barColor, track, Modifier.size(side).alpha(dimIf(paused)), progress)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PhaseLabel(state.status, segment.phase)
                    ClockText(state, elapsed, side * 0.76f, side * 0.4f, paused)
                }
            }
        } else {
            PhaseLabel(state.status, segment.phase)
            BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth(), Alignment.Center) {
                ClockText(state, elapsed, maxWidth, maxHeight, paused)
            }
            val bar = Modifier.fillMaxWidth().height(28.dp).alpha(dimIf(paused))
            if (barStyle == BarStyle.LINEAR) LinearProgress(barColor, track, bar, progress)
            else SegmentedProgress(timeline, barColor, track, bar) { elapsed.value }
        }
        Spacer(Modifier.height(16.dp))
        val note = timeline.config.noteFor(segment.round)
        if (note.isNotEmpty() && !resting) {
            Text(
                note,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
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
                    Status.FINISHED -> R.string.tap_to_restart
                },
            ),
            color = colors.onSurfaceVariant,
        )
    }
}

private fun dimIf(paused: Boolean) = if (paused) 0.4f else 1f

@Composable
private fun PhaseLabel(status: Status, phase: Phase) {
    val text = when (status) {
        Status.READY -> R.string.ready
        Status.PAUSED -> R.string.paused
        Status.FINISHED -> R.string.done
        Status.RUNNING -> if (phase == Phase.WORK) R.string.phase_work else R.string.phase_rest
    }
    Text(
        stringResource(text).uppercase(),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = if (status == Status.RUNNING && phase == Phase.REST) MaterialTheme.colorScheme.onBackground
        else MaterialTheme.colorScheme.primary,
    )
}

/** The largest readout that fits, sized for the longest text this timer will show. */
@Composable
private fun ClockText(
    state: WorkoutState,
    elapsed: State<Long>,
    maxWidth: Dp,
    maxHeight: Dp,
    paused: Boolean,
) {
    val timeline = state.timeline
    val text by remember(state) {
        derivedStateOf {
            formatSeconds(remainingSeconds(timeline.positionAt(elapsed.value).remainingMs))
        }
    }
    val longest = remember(timeline) {
        formatSeconds(timeline.segments.maxOf { it.durationMs } / 1_000).length
    }
    val size = minOf(maxWidth / (longest * 0.56f), maxHeight / 1.2f)
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(
        text,
        Modifier.alpha(dimIf(paused)),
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
private fun Hud(state: WorkoutState, elapsed: State<Long>) {
    val timeline = state.timeline
    val round by remember(state) {
        derivedStateOf { timeline.positionAt(elapsed.value).segment.round }
    }
    val seconds by remember(state) { derivedStateOf { elapsed.value / 1_000 } }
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
private fun Controls(status: Status, actions: WorkoutActions) = Column(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val active = status == Status.RUNNING || status == Status.PAUSED
    Button(
        if (active) actions.reset else actions.toggle,
        Modifier.fillMaxWidth().height(56.dp),
    ) {
        Icon(painterResource(if (active) R.drawable.ic_stop else R.drawable.ic_play), null)
        Text(
            stringResource(if (active) R.string.stop else R.string.start),
            Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Secondary(R.drawable.ic_previous, stringResource(R.string.previous_round), actions.previous)
        Secondary(R.drawable.ic_reset, stringResource(R.string.reset), actions.reset)
        Secondary(R.drawable.ic_next, stringResource(R.string.next_round), actions.next)
    }
}

@Composable
private fun Secondary(@DrawableRes icon: Int, label: String, onClick: () -> Unit) =
    FilledTonalIconButton(onClick, Modifier.size(56.dp)) { Icon(painterResource(icon), label) }
