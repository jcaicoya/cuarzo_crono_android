package com.cuarzopolar.cuarzocrono.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.audio.TonePlayer
import com.cuarzopolar.cuarzocrono.model.AppLanguage
import com.cuarzopolar.cuarzocrono.model.AppSettings
import com.cuarzopolar.cuarzocrono.model.ClockFormat
import com.cuarzopolar.cuarzocrono.model.RgbColor
import com.cuarzopolar.cuarzocrono.model.SettingsStore
import com.cuarzopolar.cuarzocrono.model.Tone
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.components.ActionRow
import com.cuarzopolar.cuarzocrono.ui.components.AdjustRow
import com.cuarzopolar.cuarzocrono.ui.components.AppScreen
import com.cuarzopolar.cuarzocrono.ui.components.BarIconButton
import com.cuarzopolar.cuarzocrono.ui.components.Chevron
import com.cuarzopolar.cuarzocrono.ui.components.ConfirmDialog
import com.cuarzopolar.cuarzocrono.ui.components.GroupCard
import com.cuarzopolar.cuarzocrono.ui.components.ListRow
import com.cuarzopolar.cuarzocrono.ui.components.RowDivider
import com.cuarzopolar.cuarzocrono.ui.components.RowText
import com.cuarzopolar.cuarzocrono.ui.components.ScreenTitle
import com.cuarzopolar.cuarzocrono.ui.components.SectionFooter
import com.cuarzopolar.cuarzocrono.ui.components.SectionHeader
import com.cuarzopolar.cuarzocrono.ui.components.TopBar
import com.cuarzopolar.cuarzocrono.ui.components.size
import com.cuarzopolar.cuarzocrono.ui.theme.Accent
import com.cuarzopolar.cuarzocrono.ui.theme.SecondaryText
import com.cuarzopolar.cuarzocrono.ui.theme.TertiaryText

private const val SUPPORT_URL = "https://cuarzopolar.es/cuarzocrono/soporte/"
private const val PRIVACY_URL = "https://cuarzopolar.es/cuarzocrono/privacidad/"

/** Preset colors of the color picker: the four defaults among a spread of hues and grays. */
private val PALETTE = listOf(
    0xE53935, 0xD81B60, 0x8E24AA, 0x5E35B1, 0x3949AB, 0x1E88E5,
    0x039BE5, 0x00ACC1, 0x00897B, 0x43A047, 0x7CB342, 0xC0CA33,
    0xFFEB3B, 0xFFB300, 0xFB8C00, 0xF4511E, 0x6D4C41, 0x546E7A,
    0x1A237E, 0x101010, 0x424242, 0x757575, 0xBDBDBD, 0xFFFFFF,
)
private const val PALETTE_COLUMNS = 6

/** Opacity of the outline around color swatches, so black and white ones stay visible. */
private const val SWATCH_OUTLINE_ALPHA = 0.35f

/** Which color a picker is editing. */
private enum class PhaseColor { Rest, Ready, Training, Finished }

/** Which tone a picker is editing. */
private enum class ToneEvent { Countdown, TrainingStart, RestStart, Finish }

/**
 * App settings: language, phase colors, ready duration, sounds, "Reset Basic", restore defaults
 * and links. Same sections as the iOS `SettingsView`; every change is saved immediately.
 */
@Composable
fun SettingsScreen(store: SettingsStore, library: WorkoutLibrary, player: TonePlayer, onBack: () -> Unit) {
    val settings by store.settingsFlow.collectAsState()
    var choosingLanguage by remember { mutableStateOf(false) }
    var editingColor by remember { mutableStateOf<PhaseColor?>(null) }
    var choosingTone by remember { mutableStateOf<ToneEvent?>(null) }
    var confirmingResetBasic by remember { mutableStateOf(false) }
    var confirmingRestore by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    AppScreen(
        topBar = {
            TopBar(leading = {
                BarIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), "settings.back", onBack)
            })
        },
    ) {
        item { ScreenTitle(stringResource(R.string.settings)) }

        item {
            SectionHeader(stringResource(R.string.language))
            GroupCard {
                PickerRow(stringResource(R.string.language), languageTitle(settings.language), "settings.language") {
                    choosingLanguage = true
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.colors))
            GroupCard {
                PhaseColor.entries.forEachIndexed { index, phase ->
                    if (index > 0) RowDivider()
                    ColorRow(phaseColorTitle(phase), settings.color(phase), "settings.color.${phase.name.lowercase()}") {
                        editingColor = phase
                    }
                }
            }
        }

        item {
            GroupCard {
                AdjustRow(
                    stringResource(R.string.ready_duration), ClockFormat.duration(settings.readySeconds), "settings.ready",
                    canDecrease = settings.readySeconds > AppSettings.READY_RANGE.first,
                    canIncrease = settings.readySeconds < AppSettings.READY_RANGE.last,
                    onDecrease = { store.update { it.copy(readySeconds = it.readySeconds - 1) } },
                    onIncrease = { store.update { it.copy(readySeconds = it.readySeconds + 1) } },
                )
            }
            SectionFooter(stringResource(R.string.ready_footer))
        }

        item {
            SectionHeader(stringResource(R.string.sound))
            GroupCard {
                ListRow {
                    RowText(stringResource(R.string.sound), Modifier.weight(1f))
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = { on -> store.update { it.copy(soundEnabled = on) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                        modifier = Modifier.testTag("settings.sound.toggle"),
                    )
                }
                ToneEvent.entries.forEach { event ->
                    RowDivider()
                    PickerRow(
                        toneEventTitle(event), toneTitle(settings.tone(event)), "settings.tone.${event.name.lowercase()}",
                        enabled = settings.soundEnabled,
                    ) { choosingTone = event }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.basic_workout))
            GroupCard {
                ActionRow(stringResource(R.string.reset_basic), "settings.resetBasic", destructive = true) {
                    confirmingResetBasic = true
                }
            }
            SectionFooter(stringResource(R.string.reset_basic_footer))
        }

        item {
            GroupCard {
                ActionRow(stringResource(R.string.restore_defaults), "settings.restoreDefaults", destructive = true) {
                    confirmingRestore = true
                }
            }
            SectionFooter(stringResource(R.string.restore_defaults_footer))
        }

        item {
            GroupCard {
                ActionRow(stringResource(R.string.support), "settings.support") { uriHandler.openUri(SUPPORT_URL) }
                RowDivider()
                ActionRow(stringResource(R.string.privacy_policy), "settings.privacy") { uriHandler.openUri(PRIVACY_URL) }
            }
        }
    }

    if (choosingLanguage) {
        ChoiceDialog(
            title = stringResource(R.string.language),
            options = AppLanguage.entries.map { it to languageTitle(it) },
            selected = settings.language,
            tag = "settings.language",
            onSelect = { language -> store.update { it.copy(language = language) } },
            onDismiss = { choosingLanguage = false },
        )
    }
    choosingTone?.let { event ->
        ChoiceDialog(
            title = toneEventTitle(event),
            options = Tone.entries.map { it to toneTitle(it) },
            selected = settings.tone(event),
            tag = "settings.tone.${event.name.lowercase()}",
            onSelect = { tone ->
                store.update { it.withTone(event, tone) }
                player.play(tone) // preview
            },
            onDismiss = { choosingTone = null },
        )
    }
    editingColor?.let { phase ->
        ColorPickerDialog(
            title = phaseColorTitle(phase),
            initial = settings.color(phase),
            onPick = { color -> store.update { it.withColor(phase, color) } },
            onDismiss = { editingColor = null },
        )
    }
    if (confirmingResetBasic) {
        ConfirmDialog(
            title = stringResource(R.string.reset_basic_question),
            confirmText = stringResource(R.string.reset_basic),
            confirmTag = "settings.confirmResetBasic",
            onConfirm = { library.resetBasic() },
            onDismiss = { confirmingResetBasic = false },
        )
    }
    if (confirmingRestore) {
        ConfirmDialog(
            title = stringResource(R.string.restore_defaults_question),
            confirmText = stringResource(R.string.restore_defaults),
            confirmTag = "settings.confirmRestore",
            onConfirm = { store.resetSettings() },
            onDismiss = { confirmingRestore = false },
        )
    }
}

// region Settings ↔ pickers

private fun AppSettings.color(phase: PhaseColor) = when (phase) {
    PhaseColor.Rest -> restColor
    PhaseColor.Ready -> readyColor
    PhaseColor.Training -> trainingColor
    PhaseColor.Finished -> finishedColor
}

private fun AppSettings.withColor(phase: PhaseColor, color: RgbColor) = when (phase) {
    PhaseColor.Rest -> copy(restColor = color)
    PhaseColor.Ready -> copy(readyColor = color)
    PhaseColor.Training -> copy(trainingColor = color)
    PhaseColor.Finished -> copy(finishedColor = color)
}

private fun AppSettings.tone(event: ToneEvent) = when (event) {
    ToneEvent.Countdown -> countdownTone
    ToneEvent.TrainingStart -> trainingStartTone
    ToneEvent.RestStart -> restStartTone
    ToneEvent.Finish -> finishTone
}

private fun AppSettings.withTone(event: ToneEvent, tone: Tone) = when (event) {
    ToneEvent.Countdown -> copy(countdownTone = tone)
    ToneEvent.TrainingStart -> copy(trainingStartTone = tone)
    ToneEvent.RestStart -> copy(restStartTone = tone)
    ToneEvent.Finish -> copy(finishTone = tone)
}

@Composable
private fun languageTitle(language: AppLanguage) = when (language) {
    AppLanguage.System -> stringResource(R.string.language_system)
    AppLanguage.Spanish -> stringResource(R.string.language_spanish)
    AppLanguage.English -> stringResource(R.string.language_english)
}

@Composable
private fun phaseColorTitle(phase: PhaseColor) = when (phase) {
    PhaseColor.Rest -> stringResource(R.string.rest)
    PhaseColor.Ready -> stringResource(R.string.color_ready)
    PhaseColor.Training -> stringResource(R.string.color_training)
    PhaseColor.Finished -> stringResource(R.string.color_finished)
}

@Composable
private fun toneEventTitle(event: ToneEvent) = when (event) {
    ToneEvent.Countdown -> stringResource(R.string.tone_countdown)
    ToneEvent.TrainingStart -> stringResource(R.string.tone_training_start)
    ToneEvent.RestStart -> stringResource(R.string.tone_rest_start)
    ToneEvent.Finish -> stringResource(R.string.tone_finish)
}

@Composable
private fun toneTitle(tone: Tone) = when (tone) {
    Tone.None -> stringResource(R.string.tone_none)
    Tone.ShortBeep -> stringResource(R.string.tone_short)
    Tone.LongBeep -> stringResource(R.string.tone_long)
    Tone.HighBeep -> stringResource(R.string.tone_high)
    Tone.LowBeep -> stringResource(R.string.tone_low)
    Tone.DoubleBeep -> stringResource(R.string.tone_double)
    Tone.Chime -> stringResource(R.string.tone_chime)
}

private fun RgbColor.toColor() = Color(red.toFloat(), green.toFloat(), blue.toFloat())

// endregion

// region Rows and dialogs

/** Title, current value and a chevron; opens a picker. */
@Composable
private fun PickerRow(title: String, value: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    ListRow(tag = tag, enabled = enabled, onClick = onClick) {
        RowText(title, Modifier.weight(1f), color = if (enabled) Color.White else TertiaryText)
        RowText(value, Modifier.testTag("$tag.value"), color = if (enabled) SecondaryText else TertiaryText)
        Chevron()
    }
}

/** Title and a swatch of the color; opens the color picker. */
@Composable
private fun ColorRow(title: String, color: RgbColor, tag: String, onClick: () -> Unit) {
    ListRow(tag = tag, onClick = onClick) {
        RowText(title, Modifier.weight(1f))
        Swatch(color, Modifier.size(size(Proportion.StepButton)))
    }
}

@Composable
private fun Swatch(color: RgbColor, modifier: Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(color.toColor())
            .border(size(Proportion.Hairline), Color.White.copy(alpha = SWATCH_OUTLINE_ALPHA), CircleShape),
    )
}

/** A list of options with radio buttons; choosing one applies it and closes the dialog. */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    tag: String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = value == selected, role = Role.RadioButton) {
                                onSelect(value)
                                onDismiss()
                            }
                            .padding(vertical = size(Proportion.SpacingSmall))
                            .testTag("$tag.option.${value.toString().lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(size(Proportion.SpacingMedium)),
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Accent),
                        )
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Accent) }
        },
    )
}

/**
 * Preset colors plus hue, saturation and brightness sliders for any other color, with a preview
 * of the phase text on it. OK applies the color; Cancel leaves it as it was.
 */
@Composable
private fun ColorPickerDialog(title: String, initial: RgbColor, onPick: (RgbColor) -> Unit, onDismiss: () -> Unit) {
    val start = remember { initial.hsv }
    var hue by remember { mutableStateOf(start.hue.toFloat()) }
    var saturation by remember { mutableStateOf(start.saturation.toFloat()) }
    var brightness by remember { mutableStateOf(start.value.toFloat()) }
    val color = RgbColor.hsv(hue.toDouble(), saturation.toDouble(), brightness.toDouble())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(size(Proportion.SpacingMedium)),
            ) {
                // Preview: the phase name in the text color the workout screen would use.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(size(Proportion.PrimaryButtonHeight))
                        .clip(RoundedCornerShape(size(Proportion.CornerRadius)))
                        .background(color.toColor())
                        .testTag("color.preview"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title.uppercase(),
                        color = if (color.prefersDarkText) Color.Black else Color.White,
                        fontSize = textSize(Proportion.Title3),
                        fontWeight = FontWeight.Bold,
                    )
                }

                PALETTE.chunked(PALETTE_COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(size(Proportion.SpacingMedium))) {
                        row.forEach { hex ->
                            val swatch = RgbColor.hex(hex)
                            val chosen = swatch.hex == color.hex
                            Swatch(
                                swatch,
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .then(
                                        if (chosen) Modifier.border(size(Proportion.Hairline) * 2, Accent, CircleShape)
                                        else Modifier,
                                    )
                                    .clickable {
                                        val hsv = swatch.hsv
                                        hue = hsv.hue.toFloat()
                                        saturation = hsv.saturation.toFloat()
                                        brightness = hsv.value.toFloat()
                                    }
                                    .semantics { contentDescription = "#%06X".format(hex) }
                                    .testTag("color.swatch.%06X".format(hex)),
                            )
                        }
                    }
                }

                ColorSlider(stringResource(R.string.hue), hue, 0f..360f, "color.hue") { hue = it }
                ColorSlider(stringResource(R.string.saturation), saturation, 0f..1f, "color.saturation") { saturation = it }
                ColorSlider(stringResource(R.string.brightness), brightness, 0f..1f, "color.brightness") { brightness = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onPick(color)
                    onDismiss()
                },
                modifier = Modifier.testTag("color.done"),
            ) { Text(stringResource(R.string.ok), color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Accent) }
        },
    )
}

@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tag: String,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(label, color = SecondaryText, fontSize = textSize(Proportion.Footnote))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
            modifier = Modifier.testTag(tag),
        )
    }
}

// endregion
