package com.emom.timer.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emom.timer.R
import com.emom.timer.domain.TimerConfig
import com.emom.timer.ui.AppBar
import kotlinx.serialization.json.Json

private val configSaver = Saver<TimerConfig, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<TimerConfig>(it) },
)

@Composable
fun EditTimerScreen(
    initial: TimerConfig,
    isNew: Boolean,
    onSave: (TimerConfig) -> Unit,
    onBack: () -> Unit,
) {
    var draft by rememberSaveable(stateSaver = configSaver) { mutableStateOf(initial) }
    var showNotes by rememberSaveable { mutableStateOf(initial.notes.isNotEmpty()) }
    val fallbackName = stringResource(R.string.default_name, draft.totalMinutes)

    Scaffold(
        topBar = {
            AppBar(
                stringResource(if (isNew) R.string.new_timer else R.string.edit_timer),
                onBack,
            ) {
                TextButton({ onSave(draft.copy(name = draft.name.ifBlank { fallbackName })) }) {
                    Text(stringResource(R.string.save))
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    draft.name,
                    { draft = draft.copy(name = it) },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.name)) },
                    placeholder = { Text(fallbackName) },
                    singleLine = true,
                )
            }
            item {
                Stepper(
                    stringResource(R.string.interval),
                    draft.intervalMinutes,
                    stringResource(R.string.minutes_value, draft.intervalMinutes),
                    TimerConfig.INTERVAL_MINUTES,
                ) { draft = draft.copy(intervalMinutes = it) }
            }
            item {
                Stepper(
                    stringResource(R.string.rounds),
                    draft.rounds,
                    draft.rounds.toString(),
                    TimerConfig.ROUNDS,
                ) { draft = draft.copy(rounds = it) }
            }
            item {
                Stepper(
                    stringResource(R.string.rest),
                    draft.restMinutes,
                    if (draft.restMinutes == 0) stringResource(R.string.none)
                    else stringResource(R.string.minutes_value, draft.restMinutes),
                    TimerConfig.REST_MINUTES,
                ) { draft = draft.copy(restMinutes = it) }
            }
            item {
                Text(
                    stringResource(R.string.total_minutes, draft.totalMinutes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            item {
                Toggle(stringResource(R.string.halfway_voice), draft.halfwayVoice, indent = 0.dp) {
                    draft = draft.copy(halfwayVoice = it)
                }
            }
            item {
                Toggle(
                    stringResource(R.string.headset_controls),
                    draft.headsetControls,
                    indent = 0.dp,
                ) { draft = draft.copy(headsetControls = it) }
            }
            item {
                Stepper(
                    stringResource(R.string.prepare),
                    draft.prepareSeconds,
                    stringResource(R.string.seconds_value, draft.prepareSeconds),
                    TimerConfig.PREPARE_SECONDS,
                    step = 5,
                ) { draft = draft.copy(prepareSeconds = it) }
                Toggle(stringResource(R.string.prepare_at_start), draft.prepareAtStart) {
                    draft = draft.copy(prepareAtStart = it)
                }
                Toggle(stringResource(R.string.prepare_after_pause), draft.prepareAfterPause) {
                    draft = draft.copy(prepareAfterPause = it)
                }
                Toggle(stringResource(R.string.prepare_after_call), draft.prepareAfterCall) {
                    draft = draft.copy(prepareAfterCall = it)
                }
            }
            item { BarStylePicker(draft) { draft = draft.copy(barStyle = it) } }
            item {
                TextButton({ showNotes = !showNotes }) {
                    Text(
                        stringResource(if (showNotes) R.string.notes_hide else R.string.notes_show),
                    )
                }
            }
            if (showNotes) {
                items((1..draft.rounds).toList(), key = { it }) { round ->
                    OutlinedTextField(
                        draft.noteFor(round),
                        { draft = draft.withNote(round, it) },
                        Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.note_label, round)) },
                        singleLine = true,
                    )
                    if (round == 1 && draft.rounds > 1 && draft.noteFor(1).isNotBlank()) {
                        TextButton(
                            { draft = draft.copy(notes = List(draft.rounds) { draft.noteFor(1) }) },
                        ) { Text(stringResource(R.string.notes_copy)) }
                    }
                }
            }
        }
    }
}

private fun TimerConfig.withNote(round: Int, note: String): TimerConfig =
    copy(notes = List(maxOf(notes.size, round)) { if (it == round - 1) note else noteFor(it + 1) })

@Composable
private fun Stepper(
    label: String,
    value: Int,
    display: String,
    range: IntRange,
    step: Int = 1,
    onChange: (Int) -> Unit,
) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    FilledTonalIconButton({ onChange((value - step).coerceIn(range)) }, enabled = value > range.first) {
        Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.decrease, label))
    }
    Text(
        display,
        Modifier.widthIn(min = 80.dp),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
    FilledTonalIconButton({ onChange((value + step).coerceIn(range)) }, enabled = value < range.last) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.increase, label))
    }
}

@Composable
private fun Toggle(
    label: String,
    checked: Boolean,
    indent: Dp = 16.dp,
    onChange: (Boolean) -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(checked, role = Role.Switch, onValueChange = onChange)
        .padding(start = indent, top = 4.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        label,
        Modifier.weight(1f),
        style = if (indent == 0.dp) MaterialTheme.typography.titleMedium
        else MaterialTheme.typography.bodyLarge,
    )
    Switch(checked, onCheckedChange = null)
}
