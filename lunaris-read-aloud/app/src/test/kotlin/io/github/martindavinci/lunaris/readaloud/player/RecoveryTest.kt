package io.github.martindavinci.lunaris.readaloud.player

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.Place
import org.junit.Test

/** The watchdog against healthy but slow voices, and recovery that neither repeats nor fails twice. */
class RecoveryTest {
    private val machine = ReadingMachine(codeWord = "codice")
    private var state = ReadingState(book = Books.two)
    private var now = 0L
    private lateinit var last: List<EngineCommand>

    private fun send(event: ReadingEvent, at: Long = now): List<EngineCommand> {
        now = at
        val (next, commands) = machine.reduce(state, event, now)
        state = next
        last = commands
        return commands
    }

    private fun spoken(commands: List<EngineCommand> = last) = commands.filterIsInstance<EngineCommand.Speak>()

    private fun reading(text: String) {
        state = ReadingState(book = Books.of(listOf(text)))
    }

    @Test fun preparedClipLength_setsTheEndDeadline() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id, playMs = 60_000), 100)
        send(ReadingEvent.Tick, 50_000)
        assertThat(state.status).isEqualTo(Status.Playing)
    }

    @Test fun chineseSentenceAtOneX_isNotCutShort() {
        reading("这是一个很长的句子用来测试看门狗是否会因为中文朗读速度较慢而错误地判断引擎已经停止工作")
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id), 0)
        send(ReadingEvent.Tick, 9_500)
        assertThat(state.status).isEqualTo(Status.Playing)
    }

    @Test fun sentenceOfFigures_isNotCutShort() {
        reading("1234567890 1234567890 1234567890")
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id), 0)
        send(ReadingEvent.Tick, 10_000)
        assertThat(state.status).isEqualTo(Status.Playing)
    }

    @Test fun retry_givesTheSentenceMoreTime() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id), 0)
        val firstSpan = state.deadline!!
        val retry = spoken(send(ReadingEvent.Tick, firstSpan + 1)).first().id
        send(ReadingEvent.EngineRestarted(true), now)
        val started = now + 10
        send(ReadingEvent.EngineStarted(retry), started)
        send(ReadingEvent.Tick, started + firstSpan + 1)
        assertThat(state.status).isEqualTo(Status.Playing)
    }

    @Test fun recovery_flushesWhatWasQueuedFirst() {
        send(ReadingEvent.Play)
        val commands = send(ReadingEvent.Tick, 10_000)
        assertThat(commands.take(2)).containsExactly(EngineCommand.Flush, EngineCommand.RecreateEngine).inOrder()
    }

    @Test fun restartTime_doesNotCountAgainstTheSentence() {
        send(ReadingEvent.Play)
        send(ReadingEvent.Tick, 10_000)
        send(ReadingEvent.Tick, 19_000)
        assertThat(state.status).isEqualTo(Status.Recovering(1))
        send(ReadingEvent.EngineRestarted(true), 19_500)
        send(ReadingEvent.Tick, 19_500 + ReadingMachine.START_TIMEOUT_MS + 500)
        assertThat(state.status).isEqualTo(Status.Recovering(1))
    }

    @Test fun engineThatDoesNotRestart_countsAFailure() {
        send(ReadingEvent.Play)
        send(ReadingEvent.Tick, 10_000)
        send(ReadingEvent.EngineRestarted(false), 12_000)
        assertThat(state.status).isEqualTo(Status.Recovering(2))
    }

    @Test fun lookAheadError_keepsTheSentenceBeingHeard() {
        val (head, ahead) = spoken(send(ReadingEvent.Play)).map { it.id }
        send(ReadingEvent.EngineStarted(head, playMs = 2_000), 100)
        val commands = send(ReadingEvent.EngineError(ahead), 600)
        assertThat(state.status).isEqualTo(Status.Playing)
        assertThat(commands).doesNotContain(EngineCommand.Flush)
        assertThat(commands).contains(EngineCommand.RecreateEngine)
        assertThat(spoken(commands).map { it.id }).containsExactly(ahead)
        send(ReadingEvent.EngineRestarted(true), 900)
        send(ReadingEvent.EngineDone(head), 2_100)
        send(ReadingEvent.EngineStarted(ahead), 2_200)
        assertThat(state.status).isEqualTo(Status.Playing)
        assertThat(state.place).isEqualTo(Place(0, 0, 1))
    }

    @Test fun silentNetworkVoice_fallsBackInsteadOfRestarting() {
        state = state.copy(networkVoice = true)
        send(ReadingEvent.Play)
        val commands = send(ReadingEvent.Tick, ReadingMachine.NETWORK_START_TIMEOUT_MS + 1)
        assertThat(commands).contains(EngineCommand.FallbackVoice)
        assertThat(commands).doesNotContain(EngineCommand.RecreateEngine)
        assertThat(spoken(commands).first().text).isEqualTo("A1.")
        assertThat(state.onFallbackVoice).isTrue()
    }

    @Test fun noOfflineVoice_failsWithItsOwnReason() {
        state = state.copy(networkVoice = true)
        send(ReadingEvent.Play)
        send(ReadingEvent.NetworkVoiceFailed, 100)
        val commands = send(ReadingEvent.NoOfflineVoice, 120)
        assertThat(state.status).isEqualTo(Status.Failed(FailReason.NO_OFFLINE_VOICE))
        assertThat(commands).contains(EngineCommand.PlayAlarm)
    }
}
