package io.github.martindavinci.lunaris.readaloud.ui.voice

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.engine.VoiceInfo
import io.github.martindavinci.lunaris.readaloud.engine.Voices
import io.github.martindavinci.lunaris.readaloud.ui.ScreenTestBase
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test

class VoiceVmTest : ScreenTestBase() {
    private class FakeVoices : VoiceSource {
        var sampled: Triple<VoiceInfo, String, Float>? = null
        override suspend fun voices() = Voices.all
        override fun sample(voice: VoiceInfo, text: String, rate: Float) {
            sampled = Triple(voice, text, rate)
        }
        override fun close() = Unit
    }

    private val voices = FakeVoices()

    private companion object {
        const val WAIT_MS = 5_000L
    }

    private fun vm() = keep(VoiceViewModel(voices, store, controls, settings, sampleText = "Prova."))

    private fun VoiceViewModel.loaded(ready: (VoiceUiState) -> Boolean = { it.groups.isNotEmpty() }) =
        runBlocking { withTimeout(WAIT_MS) { state.first(ready) } }

    @Test fun documentLanguage_comesFirst_withItsVoices() {
        reading(lang = "it")
        val groups = vm().loaded().groups
        assertThat(groups.first().lang).isEqualTo("it")
        assertThat(groups.first().isDocument).isTrue()
        assertThat(groups.first().voices.map { it.name }).containsExactly(Voices.itBetter.name, Voices.itLocal.name, Voices.itNetwork.name).inOrder()
    }

    @Test fun oneVoicePerLanguage_remembered() = runBlocking<Unit> {
        reading(lang = "it")
        val vm = vm()
        vm.loaded()
        // Listen before choosing: a reader that starts while a write is under way can miss that write.
        val saved = settings.settings.map { it.voices }.stateIn(this)
        vm.onAction(VoiceAction.Choose(Voices.itLocal))
        withTimeout(WAIT_MS) { saved.first { "it" in it } }
        vm.onAction(VoiceAction.Choose(Voices.enLocal))
        assertThat(withTimeout(WAIT_MS) { saved.first { "en" in it } })
            .containsExactly("it", Voices.itLocal.name, "en", Voices.enLocal.name)
        val chosen = vm.loaded { s -> s.groups.first().voices.any { it.chosen } }.groups.first().voices.single { it.chosen }
        assertThat(chosen.name).isEqualTo(Voices.itLocal.name)
        coroutineContext.cancelChildren()
    }

    @Test fun networkVoice_labelledUsesInternet() {
        reading(lang = "it")
        val rows = vm().loaded().groups.first().voices
        assertThat(rows.single { it.name == Voices.itNetwork.name }.network).isTrue()
        assertThat(rows.single { it.name == Voices.itLocal.name }.network).isFalse()
        assertThat(rows.single { it.name == Voices.itLocal.name }.code).isEqualTo("itb")
    }

    @Test fun sample_usesCurrentRate() {
        reading(lang = "it")
        val vm = vm()
        vm.loaded()
        vm.onAction(VoiceAction.Sample(Voices.itLocal))
        assertThat(voices.sampled).isEqualTo(Triple(Voices.itLocal, "A1.", 3.4f))
        assertThat(controls.paused).isEqualTo(1)
    }

    @Test fun measuredMax_shownBesideVoice() = runBlocking<Unit> {
        settings.raiseVoiceMax(Voices.itLocal.name, 3.9f)
        reading(lang = "it")
        val rows = vm().loaded { s -> s.groups.firstOrNull()?.voices?.any { it.maxRate != null } == true }.groups.first().voices
        assertThat(rows.single { it.name == Voices.itLocal.name }.maxRate).isEqualTo(3.9f)
        assertThat(rows.single { it.name == Voices.itBetter.name }.maxRate).isNull()
    }

    @Test fun languageWithoutVoices_saysSo() {
        reading(lang = "de")
        val first = vm().loaded().groups.first()
        assertThat(first.lang).isEqualTo("de")
        assertThat(first.voices).isEmpty()
    }
}
