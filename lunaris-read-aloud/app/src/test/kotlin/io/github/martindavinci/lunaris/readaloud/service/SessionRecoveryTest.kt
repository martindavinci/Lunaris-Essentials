package io.github.martindavinci.lunaris.readaloud.service

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.engine.DirectSource
import io.github.martindavinci.lunaris.readaloud.engine.FakeEngine
import io.github.martindavinci.lunaris.readaloud.engine.Voices
import io.github.martindavinci.lunaris.readaloud.player.FailReason
import io.github.martindavinci.lunaris.readaloud.player.ReadingMachine
import io.github.martindavinci.lunaris.readaloud.player.Status
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** The session's side of recovery: every restart is answered, and a missing offline voice is said. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionRecoveryTest : SessionFixture() {

    @Test fun restartedEngineThatStaysSilent_isTriedAgain() = runTest(UnconfinedTestDispatcher()) {
        engine.mute = true
        val session = session()
        session.play(document(), null)
        testScheduler.advanceTimeBy(ReadingMachine.START_TIMEOUT_MS + 1_000)
        assertThat(session.state.value.status).isEqualTo(Status.Recovering(1))
        testScheduler.advanceTimeBy(ReadingMachine.RESTART_START_TIMEOUT_MS + 1_000)
        assertThat(session.state.value.status).isEqualTo(Status.Recovering(2))
    }

    @Test fun networkVoiceWithoutOfflineOne_saysSo() = runTest(UnconfinedTestDispatcher()) {
        settings.value = settings.value.copy(voices = mapOf("it" to Voices.itNetwork.name))
        val offlineOnlyEnglish = FakeEngine(listOf(Voices.itNetwork, Voices.enLocal)).apply { failNetwork = true }
        makeSource = { DirectSource(offlineOnlyEnglish) }
        val session = session()
        session.play(document(), null)
        assertThat(session.state.value.status).isEqualTo(Status.Failed(FailReason.NO_OFFLINE_VOICE))
        assertThat(hooks.alarms).isEqualTo(1)
    }
}
