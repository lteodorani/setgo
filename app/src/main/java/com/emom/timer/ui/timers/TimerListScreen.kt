package com.emom.timer.ui.timers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emom.timer.R
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerConfig
import com.emom.timer.domain.TimerMode
import com.emom.timer.domain.WorkoutState
import com.emom.timer.service.statusText
import com.emom.timer.ui.AppBar
import com.emom.timer.ui.Confirm
import com.emom.timer.ui.IconAction
import com.emom.timer.ui.formatSeconds
import com.emom.timer.ui.remainingSeconds
import com.emom.timer.ui.workout.dimIf
import com.emom.timer.ui.workout.phaseColor
import com.emom.timer.ui.workout.rememberNow

@Composable
fun TimerListScreen(
    timers: List<TimerConfig>,
    active: TimerConfig?,
    current: WorkoutState?,
    onOpen: (TimerConfig) -> Unit,
    onNew: () -> Unit,
    onEdit: (TimerConfig) -> Unit,
    onDelete: (TimerConfig) -> Unit,
    onAppearance: () -> Unit,
) {
    var deleting by remember { mutableStateOf<TimerConfig?>(null) }
    var replacingWith by remember { mutableStateOf<TimerConfig?>(null) }

    Scaffold(
        topBar = {
            AppBar(stringResource(R.string.timers_title)) {
                IconAction(R.drawable.ic_palette, stringResource(R.string.appearance), onAppearance)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onNew) {
                Icon(painterResource(R.drawable.ic_add), null)
                Text(stringResource(R.string.new_timer), Modifier.padding(start = 8.dp))
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (timers.isEmpty()) item { Text(stringResource(R.string.no_timers)) }
            items(timers, key = { it.id }) { timer ->
                TimerCard(
                    timer,
                    workout = current?.takeIf { it.timeline.config.id == timer.id },
                    onOpen = {
                        if (active != null && active.id != timer.id) replacingWith = timer
                        else onOpen(timer)
                    },
                    onEdit = { onEdit(timer) },
                    onDelete = { deleting = timer },
                )
            }
        }
    }

    deleting?.let { timer ->
        Confirm(
            title = stringResource(R.string.delete_title, timer.name),
            body = stringResource(
                if (timer.id == active?.id) R.string.delete_active_body else R.string.delete_body,
            ),
            confirm = stringResource(R.string.delete),
            onConfirm = { onDelete(timer) },
            onDismiss = { deleting = null },
        )
    }
    replacingWith?.let { timer ->
        Confirm(
            title = stringResource(R.string.replace_title),
            body = stringResource(R.string.replace_body, active?.name.orEmpty()),
            confirm = stringResource(R.string.replace_confirm),
            onConfirm = { onOpen(timer) },
            onDismiss = { replacingWith = null },
        )
    }
}

@Composable
private fun TimerCard(
    timer: TimerConfig,
    workout: WorkoutState?,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) = Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
    Row(
        Modifier.padding(start = 20.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                timer.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (timer.mode == TimerMode.REST) {
                    stringResource(R.string.mode_rest)
                } else if (timer.restMinutes == 0) {
                    stringResource(R.string.summary, timer.rounds, timer.intervalMinutes)
                } else {
                    stringResource(
                        R.string.summary_rest,
                        timer.rounds,
                        timer.intervalMinutes,
                        timer.restMinutes,
                    )
                },
            )
            if (workout != null) {
                WorkoutStatus(workout)
            } else {
                Text(
                    if (timer.mode == TimerMode.REST) formatSeconds(timer.restSeconds.toLong())
                    else stringResource(R.string.total_minutes, timer.totalMinutes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconAction(R.drawable.ic_edit, stringResource(R.string.edit), onEdit)
        IconAction(R.drawable.ic_delete, stringResource(R.string.delete), onDelete)
    }
}

/** The same as the notification says: what the timer is doing, and the time left. */
@Composable
private fun WorkoutStatus(state: WorkoutState) {
    val now = rememberNow(state)
    val resources = LocalResources.current
    val text by remember(state, resources) {
        derivedStateOf { state.statusText(resources, now.value) }
    }
    val clock by remember(state) {
        derivedStateOf { formatSeconds(remainingSeconds(state.positionAt(now.value).remainingMs)) }
    }
    val phase by remember(state) { derivedStateOf { state.positionAt(now.value).segment.phase } }
    val running = state.status == Status.RUNNING
    val color = if (running) phaseColor(phase) else MaterialTheme.colorScheme.primary

    Text(text, color = color, fontWeight = FontWeight.Bold)
    Row(
        Modifier.alpha(dimIf(state.status == Status.PAUSED)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (running || state.status == Status.PAUSED) {
            // The text above already says it.
            Icon(painterResource(if (running) R.drawable.ic_play else R.drawable.ic_pause), null)
        }
        Text(
            clock,
            Modifier.padding(start = 4.dp),
            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
    }
}
