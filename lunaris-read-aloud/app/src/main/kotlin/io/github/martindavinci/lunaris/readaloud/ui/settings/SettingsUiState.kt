package io.github.martindavinci.lunaris.readaloud.ui.settings

import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.ThemeMode

data class SettingsUiState(val settings: AppSettings = AppSettings())

sealed interface SettingsAction {
    data class SetTheme(val theme: ThemeMode) : SettingsAction
}
