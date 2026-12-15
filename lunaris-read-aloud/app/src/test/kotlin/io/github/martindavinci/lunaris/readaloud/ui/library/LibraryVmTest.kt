package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.service.DeathMarker
import io.github.martindavinci.lunaris.readaloud.service.MarkerStore
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.ui.FakeControls
import kotlinx.coroutines.Dispatchers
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

    private val store = SentenceStore(FakeDocumentDao()) { 1L }
    private val controls = FakeControls()
    private val owners = ViewModelStore()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        owners.clear()
        Dispatchers.resetMain()
    }

    private fun vm(gone: Set<String> = emptySet(), killed: Long? = null) =
        LibraryViewModel(store, controls, { uri -> uri !in gone }, DeathMarker(Flag(killed)), Dispatchers.Main).also { owners.put("vm", it) }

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
}
