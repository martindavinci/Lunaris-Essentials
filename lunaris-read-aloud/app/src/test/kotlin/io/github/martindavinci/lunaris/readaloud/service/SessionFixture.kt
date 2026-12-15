package io.github.martindavinci.lunaris.readaloud.service

import io.github.martindavinci.lunaris.readaloud.engine.DirectSource
import io.github.martindavinci.lunaris.readaloud.engine.FakeEngine
import io.github.martindavinci.lunaris.readaloud.engine.SpeechSource
import io.github.martindavinci.lunaris.readaloud.engine.Voices
import io.github.martindavinci.lunaris.readaloud.player.Books
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope

/** What the session tests share: a fake engine, an in-memory store and a session on the test clock. */
abstract class SessionFixture {
    protected class Hooks : SessionHooks {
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

    protected class Flag : MarkerStore {
        override var docId: Long? = null
    }

    protected val engine = FakeEngine(Voices.all).apply { finish = false }
    protected val store = SentenceStore(FakeDocumentDao()) { 1L }
    protected val hooks = Hooks()
    protected val flag = Flag()
    protected val settings = MutableStateFlow(AppSettings(normalRate = 1.2f, boostRate = 3f))
    protected var savedBoost: Boolean? = null
    protected val voiceMax = mutableMapOf<String, Float>()

    protected fun TestScope.session() = ReadingSession(
        store = store,
        settings = settings,
        saveBoost = { savedBoost = it },
        recordVoiceMax = { voice, rate -> voiceMax[voice] = rate },
        sourceFor = { makeSource() },
        hooks = hooks,
        marker = DeathMarker(flag),
        log = EventLog { 0L },
        scope = backgroundScope,
        clock = { testScheduler.currentTime },
        codeWord = "codice",
    )

    protected suspend fun document(lang: String = "it"): Long {
        val id = store.begin(DocumentRecord(title = "Libro", format = Format.TEXT, uri = null, privateFile = null,
            fingerprint = "f-$lang", lang = lang))
        Books.two.sections.forEachIndexed { i, blocks -> store.writeSection(id, i, "Capitolo ${i + 1}", blocks) }
        store.finish(id, ImportStatus.Ready)
        return id
    }

    protected var makeSource: () -> SpeechSource = { DirectSource(engine) }
}
