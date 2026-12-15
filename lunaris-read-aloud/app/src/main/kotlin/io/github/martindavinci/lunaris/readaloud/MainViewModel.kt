package io.github.martindavinci.lunaris.readaloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** [settings] is null until the stored settings have been read. */
data class MainUiState(val settings: AppSettings? = null)

@HiltViewModel
class MainViewModel internal constructor(settings: Flow<AppSettings?>) : ViewModel() {

    @Inject
    constructor(settingsStore: SettingsStore) : this(settingsStore.settings)

    val state: StateFlow<MainUiState> = settings.map { MainUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MainUiState())

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
