package io.github.martindavinci.lunaris.readaloud.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
    controls: ReadingControls,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(settingsStore.settings, controls.log.lines) { settings, events ->
        SettingsUiState(settings, events)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    fun onAction(action: SettingsAction) {
        viewModelScope.launch {
            when (action) {
                is SettingsAction.SetTheme -> settingsStore.setTheme(action.theme)
                is SettingsAction.SetRates -> {
                    settingsStore.setNormalRate(action.normal)
                    settingsStore.setBoostRate(action.boost)
                }
                is SettingsAction.SetAudioMode -> settingsStore.setAudioMode(action.mode)
                is SettingsAction.SetAlarm -> settingsStore.setAlarmOnFailure(action.on)
                is SettingsAction.SetChapterEnd -> settingsStore.setStopAtChapterEnd(action.on)
                is SettingsAction.SetFollow -> settingsStore.setFollowEachParagraph(action.on)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
