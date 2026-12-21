package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.service.DeathMarker
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.service.MarkerStore
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.ui.FakeControls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryVmTest {
    private class Flag(override var docId: Long? = null) : MarkerStore

    private val dao = FakeDocumentDao()
    private val store = SentenceStore(dao) { 1L }
    private val controls = FakeControls()
    private val owners = ViewModelStore()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        owners.clear()
        Dispatchers.resetMain()
    }

    private fun vm(gone: Set<String> = emptySet(), killed: Long? = null) =
        LibraryViewModel(store, controls, { uri -> uri !in gone }, flowOf(AppSettings()), DeathMarker(Flag(killed)), Dispatchers.Main)
            .also { owners.put("vm", it) }

    private fun add(title: String, uri: String?, lang: String? = "it") = runBlocking {
        store.begin(DocumentRecord(title = title, format = Format.TEXT, uri = uri, privateFile = null,
            fingerprint = title, lang = lang)).also { store.finish(it, ImportStatus.Ready) }
    }

    @Test fun missingFile_keepsRowWithFind() {
        add("Note", "content://a/note")
        add("Vecchio", "content://a/gone")
        val rows = vm(gone = setOf("content://a/gone")).state.value.rows
        assertThat(rows.map { it.title }).containsExactly("Note", "Vecchio")
        assertThat(rows.single { it.title == "Vecchio" }.missing).isTrue()
        assertThat(rows.single { it.title == "Note" }.missing).isFalse()
    }

    @Test fun unknownLanguage_asksOnceOnFirstPlay() = runBlocking<Unit> {
        val id = add("Incollato", null, lang = null)
        val vm = vm()
        vm.onAction(LibraryAction.Play(id))
        assertThat(vm.state.value.languageFor).isEqualTo(id)
        assertThat(controls.played).isEmpty()
        vm.onAction(LibraryAction.SetLanguage(id, "en"))
        assertThat(store.document(id)!!.lang).isEqualTo("en")
        assertThat(controls.played).containsExactly(id)
        assertThat(vm.state.value.languageFor).isNull()
        vm.onAction(LibraryAction.Play(id))
        assertThat(vm.state.value.languageFor).isNull()
        assertThat(controls.played).containsExactly(id, id)
    }

    @Test fun killedReading_offersResume() {
        val id = add("Libro", null)
        val vm = vm(killed = id)
        assertThat(vm.state.value.killed).isEqualTo(id)
        vm.onAction(LibraryAction.ResumeKilled)
        assertThat(controls.played).containsExactly(id)
        assertThat(vm.state.value.killed).isNull()
    }

    @Test fun remove_dropsTheRow() {
        val id = add("Via", null)
        val vm = vm()
        vm.onAction(LibraryAction.Remove(id))
        assertThat(vm.state.value.rows).isEmpty()
    }

    @Test fun startedDocument_showsItsShareAndBecomesCurrent() = runBlocking<Unit> {
        val id = add("Libro", null)
        val other = add("Nuovo", null)
        val blocks = listOf("Prima frase.", "Altra frase.").map { StoredBlock(BlockKind.PARAGRAPH, 0, it, listOf(it.indices), anchor = "0") }
        store.writeSection(id, 0, "Uno", blocks)
        store.savePlace(id, Place(0, 1, 0))
        val state = vm().state.value
        assertThat(state.rows.single { it.id == id }.progress).isWithin(1e-4f).of(0.5f)
        assertThat(state.rows.single { it.id == other }.progress).isNull()
        assertThat(state.shelf.current?.id).isEqualTo(id)
        assertThat(state.shelf.current?.chapter).isEqualTo("Uno")
    }

    @Test fun nextSentence_neitherRechecksFilesNorRecounts() = runBlocking<Unit> {
        val id = add("Libro", "content://a/libro")
        store.savePlace(id, Place(0, 0, 0))
        var checks = 0
        val vm = LibraryViewModel(store, controls, { checks++; true }, flowOf(AppSettings()), DeathMarker(Flag()), Dispatchers.Main)
            .also { owners.put("vm", it) }
        val before = checks to dao.progressQueries
        store.savePlace(id, Place(0, 0, 1))
        assertThat(vm.state.value.rows.single().id).isEqualTo(id)
        assertThat(checks to dao.progressQueries).isEqualTo(before)
        store.savePlace(id, Place(0, 1, 0))
        assertThat(dao.progressQueries).isGreaterThan(before.second)
        assertThat(checks).isEqualTo(before.first)
    }
}
