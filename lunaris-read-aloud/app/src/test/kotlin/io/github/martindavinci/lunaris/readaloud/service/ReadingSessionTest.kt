package io.github.martindavinci.lunaris.readaloud.service

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.engine.DirectSource
import io.github.martindavinci.lunaris.readaloud.engine.FakeEngine
import io.github.martindavinci.lunaris.readaloud.engine.Voices
import io.github.martindavinci.lunaris.readaloud.player.Books
import io.github.martindavinci.lunaris.readaloud.player.FailReason
import io.github.martindavinci.lunaris.readaloud.player.PauseReason
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingSessionTest {
    private class Hooks : SessionHooks {
        var reading = false
        var focus = false
        var alarms = 0
        override fun reading(on: Boolean) {
            reading = on
        }
        override fun holdFocus(on: Boolean) {
            focus = on
        }
        override fun stillReading() = Unit
        override fun alarm() {
            alarms++
        }
    }

    private class Flag : MarkerStore {
        override var docId: Long? = null
    }

    private val engine = FakeEngine(Voices.all).apply { finish = false }
    private val store = SentenceStore(FakeDocumentDao()) { 1L }
    private val hooks = Hooks()
    private val flag = Flag()
    private val settings = MutableStateFlow(AppSettings(normalRate = 1.2f, boostRate = 3f))
    private var savedBoost: Boolean? = null
    private val voiceMax = mutableMapOf<String, Float>()

    private fun TestScope.session() = ReadingSession(
        store = store,
        settings = settings,
        saveBoost = { savedBoost = it },
        recordVoiceMax = { voice, rate -> voiceMax[voice] = rate },
        sourceFor = { DirectSource(engine) },
        hooks = hooks,
        marker = DeathMarker(flag),
        log = EventLog { 0L },
        scope = backgroundScope,
        clock = { testScheduler.currentTime },
        codeWord = "codice",
    )

    private suspend fun document(lang: String = "it"): Long {
        val id = store.begin(DocumentRecord(title = "Libro", format = Format.TEXT, uri = null, privateFile = null,
            fingerprint = "f-$lang", lang = lang))
        Books.two.sections.forEachIndexed { i, blocks -> store.writeSection(id, i, "Capitolo ${i + 1}", blocks) }
        store.finish(id, ImportStatus.Ready)
        return id
    }

    @Test fun play_speaksAndShowsTheSentence() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        val id = document()
        session.play(id, null)
        engine.requests.first().let { assertThat(it.text).isEqualTo("A1.") }
        val ui = session.state.value
        assertThat(ui.title).isEqualTo("Libro")
        assertThat(ui.chapter).isEqualTo("Capitolo 1")
        assertThat(ui.detail).isEqualTo("A1.")
        assertThat(ui.status).isEqualTo(Status.Playing)
        assertThat(hooks.reading).isTrue()
        assertThat(flag.docId).isEqualTo(id)
    }

    @Test fun bookStillImporting_waits_thenGoesOnWhenTextArrives() = runTest(UnconfinedTestDispatcher()) {
        engine.finish = true
        val id = store.begin(DocumentRecord(title = "Libro", format = Format.EPUB, uri = null, privateFile = null, fingerprint = "e", lang = "it"))
        store.writeSection(id, 0, "Capitolo 1", Books.two.sections[0])
        val session = session()
        session.play(id, null)
        assertThat(session.state.value.status).isEqualTo(Status.WaitingForText)

        store.writeSection(id, 1, "Capitolo 2", Books.two.sections[1])
        store.finish(id, ImportStatus.Ready)
        session.textArrived(id)
        assertThat(session.state.value.sections).isEqualTo(2)
        assertThat(engine.requests.map { it.text }).containsAtLeast("A3.", "B1.", "B2.").inOrder()
        assertThat(session.state.value.status).isEqualTo(Status.Finished)
    }

    @Test fun chosenVoice_readsTheLanguage() = runTest(UnconfinedTestDispatcher()) {
        settings.value = settings.value.copy(voices = mapOf("it" to Voices.itLocal.name))
        val session = session()
        session.play(document(), null)
        assertThat(engine.requests.first().voice).isEqualTo(Voices.itLocal.name)
    }

    @Test fun voiceChangedWhileReading_goesOnWithTheNewVoice() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(), null)
        settings.value = settings.value.copy(voices = mapOf("it" to Voices.itLocal.name))
        assertThat(engine.requests.last().voice).isEqualTo(Voices.itLocal.name)
        assertThat(session.state.value.status).isEqualTo(Status.Playing)
    }

    @Test fun finishedSentence_recordsTheSpeedTheVoiceReached() = runTest(UnconfinedTestDispatcher()) {
        engine.finish = true
        settings.value = settings.value.copy(voices = mapOf("it" to Voices.itLocal.name))
        session().play(document(), null)
        assertThat(voiceMax).containsExactly(Voices.itLocal.name, 1.2f)
    }

    @Test fun boostChip_togglesRate() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(), null)
        assertThat(session.state.value.rate).isEqualTo(1.2f)
        session.toggleBoost()
        assertThat(session.state.value.boostOn).isTrue()
        assertThat(session.state.value.rate).isEqualTo(3f)
        val boosted = engine.requests.filter { it.rate == 3f }
        assertThat(boosted.map { it.text }).containsExactly("A1.", "A2.").inOrder()
        assertThat(savedBoost).isTrue()
    }

    @Test fun noVoiceForLanguage_isFailedWithSettingsAction() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(lang = "ja"), null)
        assertThat(session.state.value.status).isEqualTo(Status.Failed(FailReason.NO_VOICE))
        assertThat(session.state.value.action).isEqualTo(UiAction.VOICE_SETTINGS)
        assertThat(engine.requests).isEmpty()
    }

    @Test fun userPause_releasesFocusAndMarker() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(), null)
        session.pause()
        assertThat(session.state.value.status).isEqualTo(Status.Paused(PauseReason.USER))
        assertThat(hooks.reading).isFalse()
        assertThat(hooks.focus).isFalse()
        assertThat(flag.docId).isNull()
    }

    @Test fun call_keepsFocusToResumeAfter() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(), null)
        session.focusChanged(FocusChange.CALL)
        assertThat(session.state.value.status).isEqualTo(Status.Paused(PauseReason.CALL))
        assertThat(hooks.focus).isTrue()
        session.focusChanged(FocusChange.GAIN)
        assertThat(session.state.value.status).isEqualTo(Status.Playing)
    }

    @Test fun stop_saysStopped_untilTheNextPlay() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        val id = document()
        session.play(id, null)
        assertThat(session.state.value.stopped).isFalse()
        session.stop()
        assertThat(session.state.value.stopped).isTrue()
        session.play(id, null)
        assertThat(session.state.value.stopped).isFalse()
    }

    @Test fun tapWhilePaused_movesTheResumePoint() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(), null)
        session.pause()
        val before = engine.requests.size
        session.tap(Place(1, 0, 0))
        assertThat(engine.requests.size).isEqualTo(before)
        assertThat(session.state.value.place).isEqualTo(Place(1, 0, 0))
        assertThat(session.state.value.chapter).isEqualTo("Capitolo 2")
    }

    @Test fun silentEngine_failsWithTheAlarm() = runTest(UnconfinedTestDispatcher()) {
        val session = session()
        session.play(document(), null)
        testScheduler.advanceTimeBy(120_000)
        assertThat(session.state.value.status).isEqualTo(Status.Failed(FailReason.ENGINE_SILENT))
        assertThat(hooks.alarms).isEqualTo(1)
        assertThat(hooks.reading).isFalse()
    }
}
