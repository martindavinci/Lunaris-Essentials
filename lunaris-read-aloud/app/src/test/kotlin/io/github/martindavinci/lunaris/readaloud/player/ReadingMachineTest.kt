package io.github.martindavinci.lunaris.readaloud.player

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import org.junit.Test

class ReadingMachineTest {
    private val machine = ReadingMachine(codeWord = "codice")
    private var state = ReadingState(book = Books.two, normalRate = 1f, boostRate = 3f)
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

    private fun startAndFinishFirst(): String {
        val first = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(first), now + 10)
        send(ReadingEvent.EngineDone(first), now + 500)
        return first
    }

    @Test fun play_queuesTwoSentencesAhead() {
        val commands = send(ReadingEvent.Play)
        assertThat(commands.first()).isEqualTo(EngineCommand.Flush)
        assertThat(spoken(commands).map { it.text }).containsExactly("A1.", "A2.").inOrder()
        assertThat(state.status).isEqualTo(Status.Starting)
    }

    @Test fun playing_onlyOnceTheVoiceReallyStarts() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        assertThat(state.status).isEqualTo(Status.Starting)
        send(ReadingEvent.EngineStarted(id), 50)
        assertThat(state.status).isEqualTo(Status.Playing)
    }

    @Test fun staleCallback_isDropped() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.Pause(PauseReason.USER))
        val before = state
        assertThat(send(ReadingEvent.EngineStarted(id))).isEmpty()
        assertThat(send(ReadingEvent.EngineDone(id))).isEmpty()
        assertThat(state).isEqualTo(before)
    }

    @Test fun lostDone_recoversSameSentence() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id), 100)
        val commands = send(ReadingEvent.Tick, 60_000)
        assertThat(state.status).isEqualTo(Status.Recovering(1))
        assertThat(commands).contains(EngineCommand.RecreateEngine)
        assertThat(spoken(commands).first().text).isEqualTo("A1.")
    }

    @Test fun noStart_recoversToo() {
        send(ReadingEvent.Play)
        send(ReadingEvent.Tick, ReadingMachine.START_TIMEOUT_MS + 1)
        assertThat(state.status).isEqualTo(Status.Recovering(1))
    }

    @Test fun threeFailures_failWithPlaceKept_andAlarm() {
        send(ReadingEvent.Play)
        send(ReadingEvent.Tick, 10_000)
        send(ReadingEvent.EngineRestarted(true), 10_500)
        send(ReadingEvent.Tick, 20_000)
        send(ReadingEvent.EngineRestarted(true), 20_500)
        val commands = send(ReadingEvent.Tick, 30_000)
        assertThat(state.status).isEqualTo(Status.Failed(FailReason.ENGINE_SILENT))
        assertThat(commands).contains(EngineCommand.PlayAlarm)
        assertThat(spoken(commands)).isEmpty()
        assertThat(state.place).isEqualTo(Place(0, 0, 0))
        assertThat(send(ReadingEvent.Tick, 99_000)).isEmpty()
    }

    @Test fun engineError_retriesTheSameSentence() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        val commands = send(ReadingEvent.EngineError(id), 10)
        assertThat(state.status).isEqualTo(Status.Recovering(1))
        assertThat(spoken(commands).first().text).isEqualTo("A1.")
    }

    @Test fun recoveryEnds_whenTheVoiceSpeaksAgain() {
        send(ReadingEvent.Play)
        val retry = spoken(send(ReadingEvent.Tick, 10_000)).first().id
        send(ReadingEvent.EngineStarted(retry), 10_100)
        assertThat(state.status).isEqualTo(Status.Playing)
        send(ReadingEvent.EngineDone(retry), 10_600)
        assertThat(state.failures).isEqualTo(0)
    }

    @Test fun sentenceThatStartsButNeverEnds_failsInTheEnd() {
        var commands = send(ReadingEvent.Play)
        repeat(3) {
            send(ReadingEvent.EngineStarted(spoken(commands).first().id), now + 10)
            commands = send(ReadingEvent.Tick, now + 60_000)
            send(ReadingEvent.EngineRestarted(true), now + 10)
        }
        assertThat(state.status).isEqualTo(Status.Failed(FailReason.ENGINE_SILENT))
    }

    @Test fun endOfStoredText_whileImporting_isWaitingForText() {
        state = ReadingState(book = Books.of(listOf("A1."), complete = false))
        startAndFinishFirst()
        assertThat(state.status).isEqualTo(Status.WaitingForText)
        val commands = send(ReadingEvent.TextArrived(Books.of(listOf("A1.", "A2."), complete = true)))
        assertThat(spoken(commands).map { it.text }).containsExactly("A2.")
        assertThat(state.status).isEqualTo(Status.Starting)
    }

    @Test fun lastSentence_isFinished() {
        state = ReadingState(book = Books.of(listOf("A1.")))
        startAndFinishFirst()
        assertThat(state.status).isEqualTo(Status.Finished)
        assertThat(last).contains(EngineCommand.SavePlace(Place(0, 0, 0)))
    }

    @Test fun tapWhilePlaying_jumpsAndSpeaks() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id), 10)
        val commands = send(ReadingEvent.Tap(Place(1, 0, 0)), 20)
        assertThat(commands.first()).isEqualTo(EngineCommand.Flush)
        assertThat(spoken(commands).first().text).isEqualTo("B1.")
        assertThat(state.place).isEqualTo(Place(1, 0, 0))
    }

    @Test fun tapWhilePaused_movesPlaceOnly() {
        send(ReadingEvent.Play)
        send(ReadingEvent.Pause(PauseReason.USER))
        val commands = send(ReadingEvent.Tap(Place(1, 0, 1)))
        assertThat(spoken(commands)).isEmpty()
        assertThat(commands).contains(EngineCommand.SavePlace(Place(1, 0, 1)))
        assertThat(state.status).isEqualTo(Status.Paused(PauseReason.USER))
        assertThat(spoken(send(ReadingEvent.Play)).first().text).isEqualTo("B2.")
    }

    @Test fun tapAfterTheEnd_playStartsFromTheTap() {
        state = state.copy(status = Status.Finished, place = Place(1, 0, 1))
        send(ReadingEvent.Tap(Place(1, 0, 0)))
        // Paused, not Idle: Idle would take the notification away while the person is about to press play.
        assertThat(state.status).isEqualTo(Status.Paused(PauseReason.USER))
        assertThat(spoken(send(ReadingEvent.Play)).first().text).isEqualTo("B1.")
    }

    @Test fun playAfterTheEnd_withoutATap_startsOver() {
        state = state.copy(status = Status.Finished, place = Place(1, 0, 1))
        assertThat(spoken(send(ReadingEvent.Play)).first().text).isEqualTo("A1.")
    }

    @Test fun pauseInAGap_repeatsNothing() {
        startAndFinishFirst()
        send(ReadingEvent.Pause(PauseReason.USER))
        assertThat(state.place).isEqualTo(Place(0, 0, 1))
        assertThat(spoken(send(ReadingEvent.Play)).first().text).isEqualTo("A2.")
    }

    @Test fun boostInGap_neitherRepeatsNorSkips() {
        startAndFinishFirst()
        val commands = send(ReadingEvent.ToggleBoost)
        assertThat(spoken(commands).first().text).isEqualTo("A2.")
        assertThat(spoken(commands).first().rate).isEqualTo(3f)
        assertThat(state.boostOn).isTrue()
    }

    @Test fun rateChangeWhilePaused_speaksNothing() {
        send(ReadingEvent.Play)
        send(ReadingEvent.Pause(PauseReason.USER))
        assertThat(spoken(send(ReadingEvent.SetRates(1.5f, 3.5f)))).isEmpty()
        assertThat(state.rate).isEqualTo(1.5f)
    }

    @Test fun chapterEndStop_stopsAtSectionEnd() {
        state = state.copy(place = Place(0, 1, 0), stopAtSectionEnd = true)
        val commands = send(ReadingEvent.Play)
        assertThat(spoken(commands).map { it.text }).containsExactly("A3.")
        val id = spoken(commands).single().id
        send(ReadingEvent.EngineStarted(id), 10)
        send(ReadingEvent.EngineDone(id), 20)
        assertThat(state.status).isEqualTo(Status.Paused(PauseReason.CHAPTER_END))
        assertThat(state.place).isEqualTo(Place(1, 0, 0))
    }

    @Test fun sleepTimerEnd_pauses() {
        send(ReadingEvent.Play)
        val commands = send(ReadingEvent.SleepEnded)
        assertThat(commands).contains(EngineCommand.Flush)
        assertThat(state.status).isEqualTo(Status.Paused(PauseReason.TIMER))
    }

    @Test fun codeBlock_speaksOnlyTheShortWord() {
        state = ReadingState(book = Book(listOf(listOf(Books.block("val x = 1", BlockKind.CODE))), complete = true))
        assertThat(spoken(send(ReadingEvent.Play)).single().text).isEqualTo("codice")
    }

    @Test fun networkVoiceFailure_fallsBackAndRepeatsTheSentence() {
        val id = spoken(send(ReadingEvent.Play)).first().id
        send(ReadingEvent.EngineStarted(id), 10)
        val commands = send(ReadingEvent.NetworkVoiceFailed, 20)
        assertThat(commands).contains(EngineCommand.FallbackVoice)
        assertThat(spoken(commands).first().text).isEqualTo("A1.")
        assertThat(state.onFallbackVoice).isTrue()
    }

    @Test fun nextSection_whilePlaying_speaksIt() {
        send(ReadingEvent.Play)
        assertThat(spoken(send(ReadingEvent.Skip(Step.SECTION, forward = true))).first().text).isEqualTo("B1.")
    }
}
