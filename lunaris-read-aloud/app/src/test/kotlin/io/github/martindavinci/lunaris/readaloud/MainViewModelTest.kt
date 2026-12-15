package io.github.martindavinci.lunaris.readaloud

import androidx.lifecycle.viewModelScope
import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun settings_areNullUntilRead_thenFollowTheStore() {
        val source = MutableStateFlow<AppSettings?>(null)
        val vm = MainViewModel(source)
        vm.state.launchIn(vm.viewModelScope)
        assertThat(vm.state.value.settings).isNull()
        source.value = AppSettings(theme = ThemeMode.DARK)
        assertThat(vm.state.value.settings?.theme).isEqualTo(ThemeMode.DARK)
    }
}
