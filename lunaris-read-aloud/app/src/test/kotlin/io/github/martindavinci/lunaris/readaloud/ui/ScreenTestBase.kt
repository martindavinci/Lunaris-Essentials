package io.github.martindavinci.lunaris.readaloud.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import io.github.martindavinci.lunaris.readaloud.player.Books
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.service.SessionText
import io.github.martindavinci.lunaris.readaloud.service.SessionUi
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** A store, a fake session and real settings for screen view model tests, all closed after each test. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ScreenTestBase {
    @get:Rule val folder = TemporaryFolder()

    protected val store = SentenceStore(FakeDocumentDao()) { 1L }
    protected val controls = FakeControls()
    private val owners = ViewModelStore()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    protected val settings by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "test.preferences_pb") })
    }

    @Before fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun closeAll() = runBlocking {
        owners.clear()
        scope.coroutineContext.job.cancelAndJoin()
        Dispatchers.resetMain()
    }

    protected fun <T : ViewModel> keep(vm: T): T = vm.also { owners.put(it.toString(), it) }

    /** The two-chapter book of the player tests, in the store, being read at [place]. */
    protected fun reading(place: Place = Place(0, 0, 0), status: Status = Status.Playing, lang: String = "it"): Long = runBlocking {
        val id = store.begin(DocumentRecord(title = "Libro", format = Format.TEXT, uri = null, privateFile = null,
            fingerprint = "f", lang = lang))
        Books.two.sections.forEachIndexed { i, blocks -> store.writeSection(id, i, "Capitolo ${i + 1}", blocks) }
        store.finish(id, ImportStatus.Ready)
        controls.state.value = SessionUi(docId = id, title = "Libro", status = status, place = place,
            action = SessionText.action(status), rate = 3.4f, detail = "A1.")
        id
    }
}
