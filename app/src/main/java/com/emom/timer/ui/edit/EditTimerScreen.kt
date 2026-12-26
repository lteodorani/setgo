package com.emom.timer.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.emom.timer.domain.TimerMode
import com.emom.timer.ui.AppBar
import com.emom.timer.ui.formatSeconds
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
    val emom = draft.mode == TimerMode.EMOM
    val fallbackName =
        if (emom) stringResource(R.string.default_name, draft.totalMinutes)
        else stringResource(R.string.default_rest_name, formatSeconds(draft.restSeconds.toLong()))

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
            item { ModePicker(draft.mode) { draft = draft.copy(mode = it) } }
            if (emom) {
                item {
                    Stepper(
                        stringResource(R.string.interval),
                        stringResource(R.string.interval_help),
                        draft.intervalMinutes,
                        stringResource(R.string.minutes_value, draft.intervalMinutes),
                        TimerConfig.INTERVAL_MINUTES,
                    ) { draft = draft.copy(intervalMinutes = it) }
                }
                item {
                    Stepper(
                        stringResource(R.string.rounds),
                        stringResource(R.string.rounds_help),
                        draft.rounds,
                        draft.rounds.toString(),
                        TimerConfig.ROUNDS,
                    ) { draft = draft.copy(rounds = it) }
                }
                item {
                    Stepper(
                        stringResource(R.string.rest),
                        stringResource(R.string.rest_help),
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
                    Toggle(
                        stringResource(R.string.halfway_beep),
                        stringResource(R.string.halfway_beep_help),
                        draft.halfwayBeep,
                    ) { draft = draft.copy(halfwayBeep = it) }
                }
                item {
                    Toggle(
                        stringResource(R.string.halfway_voice),
                        stringResource(R.string.halfway_voice_help),
                        draft.halfwayVoice,
                    ) { draft = draft.copy(halfwayVoice = it) }
                }
            } else {
                item {
                    Stepper(
                        stringResource(R.string.rest_length),
                        stringResource(R.string.rest_length_help),
                        draft.restSeconds,
                        formatSeconds(draft.restSeconds.toLong()),
                        TimerConfig.REST_SECONDS,
                        step = 15,
                    ) { draft = draft.copy(restSeconds = it) }
                }
            }
            item {
                Toggle(
                    stringResource(R.string.headset_controls),
                    stringResource(R.string.headset_controls_help),
                    draft.headsetControls,
                ) { draft = draft.copy(headsetControls = it) }
            }
            if (emom) {
                item {
                    Stepper(
                        stringResource(R.string.prepare),
                        stringResource(R.string.prepare_help),
                        draft.prepareSeconds,
                        stringResource(R.string.seconds_value, draft.prepareSeconds),
                        TimerConfig.PREPARE_SECONDS,
                        step = 5,
                    ) { draft = draft.copy(prepareSeconds = it) }
                    Toggle(
                        stringResource(R.string.prepare_at_start),
                        stringResource(R.string.prepare_at_start_help),
                        draft.prepareAtStart,
                        indent = 16.dp,
                    ) { draft = draft.copy(prepareAtStart = it) }
                    Toggle(
                        stringResource(R.string.prepare_after_pause),
                        stringResource(R.string.prepare_after_pause_help),
                        draft.prepareAfterPause,
                        indent = 16.dp,
                    ) { draft = draft.copy(prepareAfterPause = it) }
                    Toggle(
                        stringResource(R.string.prepare_after_call),
                        stringResource(R.string.prepare_after_call_help),
                        draft.prepareAfterCall,
                        indent = 16.dp,
                    ) { draft = draft.copy(prepareAfterCall = it) }
                }
            }
            item { BarStylePicker(draft) { draft = draft.copy(barStyle = it) } }
            if (emom) {
                item {
                    TextButton({ showNotes = !showNotes }) {
                        Text(
                            stringResource(if (showNotes) R.string.notes_hide else R.string.notes_show),
                        )
                    }
                }
                if (showNotes) {
                    item {
                        Text(
                            stringResource(R.string.notes_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
}

private fun TimerConfig.withNote(round: Int, note: String): TimerConfig =
    copy(notes = List(maxOf(notes.size, round)) { if (it == round - 1) note else noteFor(it + 1) })

@Composable
private fun ModePicker(mode: TimerMode, onChange: (TimerMode) -> Unit) = Column {
    SettingLabel(
        stringResource(R.string.mode),
        stringResource(
            when (mode) {
                TimerMode.EMOM -> R.string.mode_emom_help
                TimerMode.REST -> R.string.mode_rest_help
            },
        ),
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        TimerMode.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = mode == option,
                onClick = { onChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, TimerMode.entries.size),
            ) {
                Text(
                    stringResource(
                        when (option) {
                            TimerMode.EMOM -> R.string.mode_emom
                            TimerMode.REST -> R.string.mode_rest
                        },
                    ),
                )
            }
        }
    }
}

/** A setting's name with a short explanation of what it does. */
@Composable
fun SettingLabel(label: String, help: String, modifier: Modifier = Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.titleMedium)
    Text(
        help,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Stepper(
    label: String,
    help: String,
    value: Int,
    display: String,
    range: IntRange,
    step: Int = 1,
    onChange: (Int) -> Unit,
) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    SettingLabel(label, help, Modifier.weight(1f).padding(end = 12.dp))
    FilledTonalIconButton(
        { onChange((value - step).coerceIn(range)) },
        enabled = value > range.first,
    ) {
        Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.decrease, label))
    }
    Text(
        display,
        Modifier.widthIn(min = 80.dp),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
    FilledTonalIconButton(
        { onChange((value + step).coerceIn(range)) },
        enabled = value < range.last,
    ) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.increase, label))
    }
}

@Composable
private fun Toggle(
    label: String,
    help: String,
    checked: Boolean,
    indent: Dp = 0.dp,
    onChange: (Boolean) -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(checked, role = Role.Switch, onValueChange = onChange)
        .padding(start = indent, top = 4.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    SettingLabel(label, help, Modifier.weight(1f).padding(end = 12.dp))
    Switch(checked, onCheckedChange = null)
}
