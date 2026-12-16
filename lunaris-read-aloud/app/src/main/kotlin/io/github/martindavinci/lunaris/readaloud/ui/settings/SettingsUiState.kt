package io.github.martindavinci.lunaris.readaloud.ui.settings

import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.AudioMode
import io.github.martindavinci.lunaris.readaloud.settings.ThemeMode

/** [events]: the last things the voice did, for "Why did it stop?". */
data class SettingsUiState(val settings: AppSettings = AppSettings(), val events: List<String> = emptyList())

sealed interface SettingsAction {
    data class SetTheme(val theme: ThemeMode) : SettingsAction
    data class SetRates(val normal: Float, val boost: Float) : SettingsAction
    data class SetAudioMode(val mode: AudioMode) : SettingsAction
    data class SetAlarm(val on: Boolean) : SettingsAction
    data class SetChapterEnd(val on: Boolean) : SettingsAction
    data class SetFollow(val on: Boolean) : SettingsAction
}
