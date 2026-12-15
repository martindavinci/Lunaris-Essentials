package io.github.martindavinci.lunaris.readaloud.engine

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test

class DirectSourceTest {
    private val engine = FakeEngine(Voices.all)
    private val source = DirectSource(engine)

    private suspend fun events(count: Int) = source.events.take(count).toList()

    @Test fun voiceChosenBeforeInit_isApplied() = runBlocking<Unit> {
        engine.initResult = null
        val opening = async { source.open(VoiceChoice(Voices.itLocal.name, "it"), 1.5f) }
        yield()
        assertThat(engine.appliedVoice).isNull()
        engine.init()
        assertThat(opening.await()).isEqualTo(OpenResult.Ready(Voices.itLocal))
        assertThat(engine.appliedVoice).isEqualTo(Voices.itLocal.name)
        assertThat(engine.appliedRate).isEqualTo(1.5f)
    }

    @Test fun speaks_andReportsStartAndDone() = runBlocking<Unit> {
        source.open(VoiceChoice(Voices.itLocal.name, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 2f)
        assertThat(engine.requests.single().rate).isEqualTo(2f)
        assertThat(events(2)).containsExactly(ReadingEvent.EngineStarted("1:0:0:0"), ReadingEvent.EngineDone("1:0:0:0")).inOrder()
    }

    @Test fun secondInit_reportsRestart() = runBlocking<Unit> {
        source.open(VoiceChoice(Voices.itLocal.name, "it"), 1f)
        engine.finish = false
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        engine.appliedVoice = null
        engine.init()
        assertThat(engine.appliedVoice).isEqualTo(Voices.itLocal.name)
        assertThat(events(2)).containsExactly(ReadingEvent.EngineStarted("1:0:0:0"), ReadingEvent.EngineError("1:0:0:0")).inOrder()
    }

    @Test fun missingVoice_isReported() = runBlocking<Unit> {
        val result = source.open(VoiceChoice("gone-voice", "it"), 1f)
        assertThat(result).isEqualTo(OpenResult.Ready(Voices.itBetter, replacedMissing = true))
        assertThat(engine.appliedVoice).isEqualTo(Voices.itBetter.name)
    }

    @Test fun noVoiceForLanguage_isReported() = runBlocking<Unit> {
        assertThat(source.open(VoiceChoice(null, "ja"), 1f)).isEqualTo(OpenResult.NoVoice("ja"))
        assertThat(source.open(VoiceChoice(null, null), 1f)).isEqualTo(OpenResult.Ready(null))
    }

    @Test fun engineThatNeverStarts_fails() = runBlocking<Unit> {
        engine.initResult = false
        assertThat(source.open(VoiceChoice(null, "it"), 1f)).isEqualTo(OpenResult.EngineFailed)
    }

    @Test fun refusedRequest_isAnError() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        engine.refuse = true
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        assertThat(events(1)).containsExactly(ReadingEvent.EngineError("1:0:0:0"))
    }

    @Test fun networkFailure_fallsBackToOfflineVoice() = runBlocking<Unit> {
        engine.failNetwork = true
        assertThat(source.open(VoiceChoice(Voices.itNetwork.name, "it"), 1f)).isEqualTo(OpenResult.Ready(Voices.itNetwork))
        assertThat(source.usesNetwork).isTrue()
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        assertThat(events(1)).containsExactly(ReadingEvent.NetworkVoiceFailed)
        assertThat(source.useFallbackVoice()).isEqualTo(Voices.itBetter)
        assertThat(source.usesNetwork).isFalse()
        source.enqueue("2:0:0:0", "Ciao.", 1f)
        assertThat(engine.requests.last().voice).isEqualTo(Voices.itBetter.name)
        assertThat(events(2)).containsExactly(ReadingEvent.EngineStarted("2:0:0:0"), ReadingEvent.EngineDone("2:0:0:0")).inOrder()
    }

    @Test fun recreate_startsAFreshEngine_withTheSameVoice() = runBlocking<Unit> {
        source.open(VoiceChoice(Voices.itLocal.name, "it"), 1f)
        engine.appliedVoice = null
        assertThat(source.recreate()).isTrue()
        assertThat(engine.shutdowns).isEqualTo(1)
        assertThat(engine.appliedVoice).isEqualTo(Voices.itLocal.name)
    }

    @Test fun flush_stopsTheEngine() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        source.flush()
        assertThat(engine.stops).isEqualTo(1)
    }
}
