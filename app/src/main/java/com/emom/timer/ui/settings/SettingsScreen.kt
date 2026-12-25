package com.emom.timer.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emom.timer.R
import com.emom.timer.data.BarStyle
import com.emom.timer.data.Settings
import com.emom.timer.data.ThemeColors
import com.emom.timer.data.ThemePreset
import com.emom.timer.domain.TimerConfig
import com.emom.timer.domain.WorkoutTimeline
import com.emom.timer.ui.AppBar
import com.emom.timer.ui.Confirm
import com.emom.timer.ui.theme.THEME_PRESETS
import com.emom.timer.data.formatHex
import com.emom.timer.data.isLowContrast
import com.emom.timer.data.parseHex
import com.emom.timer.ui.theme.rgb
import com.emom.timer.ui.workout.LinearProgress
import com.emom.timer.ui.workout.RingProgress
import com.emom.timer.ui.workout.SegmentedProgress
import com.emom.timer.ui.workout.SegmentedRingProgress

private enum class ColorSlot(val label: Int) {
    BACKGROUND(R.string.color_background),
    TEXT(R.string.color_text),
    ACCENT(R.string.color_accent),
    PREPARE(R.string.color_prepare);

    fun get(c: ThemeColors) = when (this) {
        BACKGROUND -> c.background
        TEXT -> c.text
        ACCENT -> c.accent
        PREPARE -> c.prepare
    }

    fun set(c: ThemeColors, value: Int) = when (this) {
        BACKGROUND -> c.copy(background = value)
        TEXT -> c.copy(text = value)
        ACCENT -> c.copy(accent = value)
        PREPARE -> c.copy(prepare = value)
    }
}

@Composable
fun SettingsScreen(
    settings: Settings,
    onChange: ((Settings) -> Settings) -> Unit,
    onBack: () -> Unit,
) {
    var slot by rememberSaveable { mutableStateOf(ColorSlot.ACCENT) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ThemePreset?>(null) }

    if (naming) {
        SavePresetDialog(
            settings.savedPresets,
            onSave = { name -> onChange { it.withPresetSaved(name) } },
            onDismiss = { naming = false },
        )
    }
    deleting?.let { preset ->
        Confirm(
            title = stringResource(R.string.delete_title, preset.name),
            body = stringResource(R.string.delete_body),
            confirm = stringResource(R.string.delete),
            onConfirm = { onChange { it.withPresetDeleted(preset.name) } },
            onDismiss = { deleting = null },
        )
    }
    Scaffold(topBar = { AppBar(stringResource(R.string.appearance), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Heading(R.string.progress_style)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BarStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.barStyle == style,
                        onClick = { onChange { it.copy(barStyle = style) } },
                        label = { Text(stringResource(style.label)) },
                    )
                }
            }
            ProgressPreview(settings.barStyle)

            Heading(R.string.presets)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                THEME_PRESETS.forEach { preset ->
                    PresetSwatch(preset, preset.colors == settings.colors) {
                        onChange { it.copy(colors = preset.colors) }
                    }
                }
                settings.savedPresets.forEach { preset ->
                    PresetSwatch(
                        preset,
                        preset.colors == settings.colors,
                        onDelete = { deleting = preset },
                    ) { onChange { it.copy(colors = preset.colors) } }
                }
            }
            OutlinedButton({ naming = true }) { Text(stringResource(R.string.save_preset)) }

            Heading(R.string.custom_colors)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorSlot.entries.forEach { s ->
                    FilterChip(slot == s, { slot = s }, { Text(stringResource(s.label)) })
                }
            }
            ColorPicker(slot.get(settings.colors), key = slot) { value ->
                onChange { it.copy(colors = slot.set(it.colors, value)) }
            }
            if (settings.colors.isLowContrast()) {
                Text(stringResource(R.string.low_contrast), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            }
        }
    }
}

private val BarStyle.label: Int
    get() = when (this) {
        BarStyle.LINEAR -> R.string.style_linear
        BarStyle.SEGMENTED -> R.string.style_segmented
        BarStyle.RING -> R.string.style_ring
        BarStyle.SEGMENTED_RING -> R.string.style_segmented_ring
    }

@Composable
private fun Heading(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.titleMedium)

@Composable
private fun ProgressPreview(style: BarStyle) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val sample = remember { WorkoutTimeline(TimerConfig("preview", "", rounds = 5)) }
    val bar = Modifier.fillMaxWidth().height(24.dp)
    Box(Modifier.fillMaxWidth().height(80.dp), Alignment.Center) {
        when (style) {
            BarStyle.LINEAR -> LinearProgress(color, track, bar) { 0.6f }
            BarStyle.SEGMENTED -> SegmentedProgress(sample, color, track, bar) { 156_000 }
            BarStyle.RING -> RingProgress(color, track, Modifier.size(80.dp)) { 0.6f }
            BarStyle.SEGMENTED_RING ->
                SegmentedRingProgress(sample, color, track, Modifier.size(80.dp)) { 156_000 }
        }
    }
}

@Composable
private fun PresetSwatch(
    preset: ThemePreset,
    selected: Boolean,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(shape)
            .background(rgb(preset.colors.background))
            .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outline, shape)
            .clickable(onClick = onClick)
            .height(48.dp)
            .padding(start = 16.dp, end = if (onDelete == null) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(16.dp).background(rgb(preset.colors.accent), CircleShape))
        Box(Modifier.size(16.dp).background(rgb(preset.colors.prepare), CircleShape))
        Text(
            preset.name,
            Modifier.weight(1f, fill = false),
            color = rgb(preset.colors.text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onDelete != null) {
            IconButton(onDelete) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    stringResource(R.string.delete_preset, preset.name),
                    tint = rgb(preset.colors.text),
                )
            }
        }
    }
}

@Composable
private fun SavePresetDialog(
    existing: List<ThemePreset>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    val replaces = existing.any { it.name.equals(name.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_preset)) },
        text = {
            OutlinedTextField(
                name,
                { name = it.take(30) },
                label = { Text(stringResource(R.string.name)) },
                supportingText = { if (replaces) Text(stringResource(R.string.preset_replaces)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton({ onDismiss(); onSave(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** HSV sliders plus hex entry. Keeps its own HSV so hue survives passing through grey or black. */
@Composable
private fun ColorPicker(value: Int, key: Any, onChange: (Int) -> Unit) {
    var hsv by remember(key) { mutableStateOf(toHsv(value)) }
    var hex by remember(key) { mutableStateOf(formatHex(value)) }
    var sent by remember(key) { mutableStateOf(value) }
    if (value != sent && parseHex(hex) != value) {
        // Changed from outside, e.g. by choosing a preset.
        hsv = toHsv(value)
        hex = formatHex(value)
        sent = value
    }

    fun update(index: Int, component: Float) {
        hsv = hsv.toMutableList().also { it[index] = component }
        val color = android.graphics.Color.HSVToColor(hsv.toFloatArray()) and 0xFFFFFF
        hex = formatHex(color)
        sent = color
        onChange(color)
    }

    Column {
        ComponentSlider(R.string.hue, hsv[0], 360f) { update(0, it) }
        ComponentSlider(R.string.saturation, hsv[1], 1f) { update(1, it) }
        ComponentSlider(R.string.brightness, hsv[2], 1f) { update(2, it) }
        OutlinedTextField(
            hex,
            { input ->
                hex = input.take(7)
                parseHex(hex)?.let {
                    hsv = toHsv(it)
                    sent = it
                    onChange(it)
                }
            },
            label = { Text(stringResource(R.string.hex)) },
            leadingIcon = { Box(Modifier.size(24.dp).background(rgb(value), CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)) },
            isError = parseHex(hex) == null,
            singleLine = true,
        )
    }
}

@Composable
private fun ComponentSlider(label: Int, value: Float, max: Float, onChange: (Float) -> Unit) {
    val text = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(0.3f))
        Slider(
            value,
            onChange,
            Modifier.weight(0.7f).semantics { contentDescription = text },
            valueRange = 0f..max,
        )
    }
}

private fun toHsv(value: Int): List<Float> =
    FloatArray(3).also { android.graphics.Color.colorToHSV(0xFF shl 24 or value, it) }.toList()
