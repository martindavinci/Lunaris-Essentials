package io.github.martindavinci.lunaris.readaloud.ui.reader

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.player.Books
import io.github.martindavinci.lunaris.readaloud.player.PauseReason
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.service.SessionText
import io.github.martindavinci.lunaris.readaloud.service.SessionUi
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.ui.FakeControls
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
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderVmTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = SentenceStore(FakeDocumentDao()) { 1L }
    private val controls = FakeControls()
    private val owners = ViewModelStore()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "test.preferences_pb") })
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = runBlocking {
        owners.clear()
        scope.coroutineContext.job.cancelAndJoin()
        Dispatchers.resetMain()
    }

    private fun open(vararg sections: List<io.github.martindavinci.lunaris.readaloud.store.StoredBlock>): Long = runBlocking {
        val id = store.begin(DocumentRecord(title = "Libro", format = Format.TEXT, uri = null, privateFile = null,
            fingerprint = "f", lang = "it"))
        sections.forEachIndexed { i, blocks -> store.writeSection(id, i, "Capitolo ${i + 1}", blocks) }
        store.finish(id, ImportStatus.Ready)
        id
    }

    private fun showing(id: Long, place: Place, status: Status = Status.Playing) {
        controls.state.value = SessionUi(docId = id, title = "Libro", status = status, place = place,
            action = SessionText.action(status), rate = 3f)
    }

    private fun vm() = ReaderViewModel(store, controls, settings).also { owners.put("vm", it) }

    @Test fun tapSentence_delegatesToSessionTap() = runBlocking<Unit> {
        val id = open(*Books.two.sections.toTypedArray())
        showing(id, Place(0, 0, 0))
        val vm = vm()
        vm.onAction(ReaderAction.Tap(Place(1, 0, 1)))
        assertThat(controls.tapped).containsExactly(Place(1, 0, 1))
    }

    @Test fun chapterStoredLater_appears() = runBlocking<Unit> {
        val id = open(Books.two.sections[0])
        controls.state.value = SessionUi(docId = id, title = "Libro", status = Status.WaitingForText, place = Place(0, 1, 0), sections = 1)
        val vm = vm()
        assertThat(vm.state.value.items.map { it.section }.distinct()).containsExactly(0)
        store.writeSection(id, 1, "Capitolo 2", Books.two.sections[1])
        controls.state.value = controls.state.value.copy(sections = 2)
        assertThat(vm.state.value.items.map { it.section }.distinct()).containsExactly(0, 1).inOrder()
    }

    @Test fun codeBlock_isVisible() {
        val id = open(listOf(Books.block("Prima."), Books.block("val x = 1", BlockKind.CODE)))
        showing(id, Place(0, 0, 0))
        val items = vm().state.value.items
        val code = items.single { it.kind == BlockKind.CODE }
        assertThat(code.text).isEqualTo("val x = 1")
        assertThat(code.spoken).isFalse()
        assertThat(items.first().spoken).isTrue()
    }

    @Test fun currentSentence_andChapterCount() {
        val id = open(*Books.two.sections.toTypedArray())
        showing(id, Place(0, 0, 1))
        val state = vm().state.value
        assertThat(state.current).isEqualTo(0)
        assertThat(state.sentenceInChapter).isEqualTo(2)
        assertThat(state.sentencesInChapter).isEqualTo(3)
    }

    @Test fun paused_saysWhereItResumes() {
        val id = open(*Books.two.sections.toTypedArray())
        showing(id, Place(1, 0, 1), Status.Paused(PauseReason.USER))
        assertThat(vm().state.value.resumeFrom).isEqualTo("B2.")
    }

    @Test fun sleepChoices_reachTheSession() = runBlocking<Unit> {
        val id = open(*Books.two.sections.toTypedArray())
        showing(id, Place(0, 0, 0))
        val vm = vm()
        vm.onAction(ReaderAction.Sleep(SleepChoice.MINUTES_30))
        assertThat(controls.sleep).isEqualTo(30 * 60_000L)
        assertThat(vm.state.value.sleep).isEqualTo(SleepChoice.MINUTES_30)
        vm.onAction(ReaderAction.Sleep(SleepChoice.OFF))
        assertThat(controls.sleep).isNull()
    }
}
