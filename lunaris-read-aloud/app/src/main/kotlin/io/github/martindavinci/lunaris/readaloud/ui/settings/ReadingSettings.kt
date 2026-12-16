package io.github.martindavinci.lunaris.readaloud.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.AudioMode
import io.github.martindavinci.lunaris.readaloud.ui.library.rateLabel
import kotlin.math.roundToInt

private val EventsMaxHeight = 420.dp
private const val RATE_STEP = 0.1f

/** The places outside the app that these settings link to. */
class ReadingLinks(val openVoices: () -> Unit, val openBattery: () -> Unit)

/** "Reading" and "Screen off" sections: speeds, audio mode, voices, chapter end, following, battery, alarm, events. */
@Composable
internal fun ReadingSections(state: SettingsUiState, onAction: (SettingsAction) -> Unit, links: ReadingLinks) {
    val s = state.settings
    var showSpeed by remember { mutableStateOf(false) }
    var showMode by remember { mutableStateOf(false) }
    var showEvents by remember { mutableStateOf(false) }
    SettingsSection(stringResource(R.string.settings_section_reading)) {
        SettingsRow(
            Icons.Filled.Speed,
            stringResource(R.string.settings_speed),
            stringResource(R.string.settings_speed_summary, rateLabel(s.normalRate), rateLabel(s.boostRate)),
            onClick = { showSpeed = true },
        )
        SettingsRow(Icons.Filled.Headphones, stringResource(R.string.settings_audio_mode), modeLabel(s.audioMode), { showMode = true })
        SettingsRow(Icons.Filled.RecordVoiceOver, stringResource(R.string.settings_voices), stringResource(R.string.settings_voices_summary), links.openVoices)
        SettingsRow(Icons.Filled.Code, stringResource(R.string.settings_code), stringResource(R.string.settings_code_summary), onClick = {})
        SettingsToggleRow(Icons.Filled.Stop, stringResource(R.string.settings_chapter_end), null, s.stopAtChapterEnd) {
            onAction(SettingsAction.SetChapterEnd(it))
        }
        SettingsToggleRow(
            Icons.Filled.ArrowDownward,
            stringResource(R.string.settings_follow),
            stringResource(R.string.settings_follow_summary),
            s.followEachParagraph,
        ) { onAction(SettingsAction.SetFollow(it)) }
    }
    SettingsSection(stringResource(R.string.settings_section_screen_off)) {
        SettingsRow(Icons.Filled.BatteryAlert, stringResource(R.string.settings_battery), stringResource(R.string.settings_battery_summary), links.openBattery)
        SettingsToggleRow(
            Icons.Filled.NotificationsActive,
            stringResource(R.string.settings_alarm),
            stringResource(R.string.settings_alarm_summary),
            s.alarmOnFailure,
        ) { onAction(SettingsAction.SetAlarm(it)) }
        SettingsRow(Icons.AutoMirrored.Filled.Help, stringResource(R.string.settings_why), stringResource(R.string.settings_why_summary), { showEvents = true })
    }
    if (showSpeed) SpeedDialog(s, onAction) { showSpeed = false }
    if (showMode) {
        val modes = AudioMode.entries
        SingleChoiceDialog(
            title = stringResource(R.string.settings_audio_mode),
            options = modes.map { modeLabel(it) },
            selectedIndex = modes.indexOf(s.audioMode),
            onSelect = { onAction(SettingsAction.SetAudioMode(modes[it])) },
            onDismiss = { showMode = false },
        )
    }
    if (showEvents) EventsDialog(state.events) { showEvents = false }
}

@Composable
private fun modeLabel(mode: AudioMode): String = when (mode) {
    AudioMode.DIRECT -> stringResource(R.string.settings_audio_direct)
    AudioMode.PREPARED -> stringResource(R.string.settings_audio_prepared)
}

@Composable
private fun SpeedDialog(settings: AppSettings, onAction: (SettingsAction) -> Unit, onDismiss: () -> Unit) {
    var normal by remember { mutableFloatStateOf(settings.normalRate) }
    var boost by remember { mutableFloatStateOf(settings.boostRate) }
    val steps = ((AppSettings.MAX_RATE - AppSettings.MIN_RATE) / RATE_STEP).roundToInt() - 1
    val range = AppSettings.MIN_RATE..AppSettings.MAX_RATE
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_speed)) },
        text = {
            Column {
                Text(stringResource(R.string.settings_speed_normal, rateLabel(normal)))
                Slider(normal, { normal = snap(it) }, valueRange = range, steps = steps)
                Text(stringResource(R.string.settings_speed_boost, rateLabel(boost)))
                Slider(boost, { boost = snap(it) }, valueRange = range, steps = steps)
            }
        },
        confirmButton = {
            TextButton(onClick = { onAction(SettingsAction.SetRates(normal, boost)); onDismiss() }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun snap(value: Float) = (value / RATE_STEP).roundToInt() * RATE_STEP

/** The last events of the voice: kinds and sentence numbers only, never the text that was read. */
@Composable
private fun EventsDialog(events: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_why)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = EventsMaxHeight).verticalScroll(rememberScrollState())) {
                if (events.isEmpty()) Text(stringResource(R.string.settings_why_empty))
                events.forEach { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
