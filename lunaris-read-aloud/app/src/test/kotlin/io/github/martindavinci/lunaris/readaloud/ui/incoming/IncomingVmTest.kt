package io.github.martindavinci.lunaris.readaloud.ui.incoming

import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.importer.IncomingText
import io.github.martindavinci.lunaris.readaloud.importer.LockedPdf
import io.github.martindavinci.lunaris.readaloud.importer.OpenOutcome
import io.github.martindavinci.lunaris.readaloud.importer.TextImporter
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.IcuBreaker
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import io.github.martindavinci.lunaris.readaloud.ui.FakeControls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class IncomingVmTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = SentenceStore(FakeDocumentDao()) { 1L }
    private val controls = FakeControls()
    private val owners = ViewModelStore()
    private var clipboard: String? = "Dagli appunti: questa è la seconda frase che il telefono deve leggere."
    private var clipboardReads = 0
    private val opened = mutableListOf<String>()
    private val outcomes = ArrayDeque<OpenOutcome>()
    private val passwords = mutableListOf<String>()
    private val forgotten = mutableListOf<LockedPdf>()
    private val locked = LockedPdf("/data/books/x.pdf", "Registro", "content://a/2", "abc")

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        owners.clear()
        Dispatchers.resetMain()
    }

    private fun vm(): IncomingViewModel {
        val importer = TextImporter(store, SentenceSplitter(IcuBreaker), folder.newFolder())
        val sources = object : IncomingSources {
            override fun clipboard(): String? = clipboard.also { clipboardReads++ }
            override suspend fun open(uri: String, mime: String?): OpenOutcome {
                opened += uri
                return outcomes.removeFirstOrNull() ?: OpenOutcome.Unsupported
            }
            override suspend fun unlock(pdf: LockedPdf, password: String): OpenOutcome {
                passwords += password
                return outcomes.removeFirst()
            }
            override fun forget(pdf: LockedPdf) {
                forgotten += pdf
            }
        }
        return IncomingViewModel(importer, store, controls, sources, untitled = "Senza titolo").also { owners.put("vm", it) }
    }

    private fun shared(text: String) = IncomingText.Request(action = "android.intent.action.SEND", mime = "text/plain", text = text)

    @Test fun incomingWhileReading_asksReadNowOrAdd() = runBlocking<Unit> {
        controls.reading("La casa sul faro")
        val vm = vm()
        vm.receive(shared("Capitolo 13\n\nLa nave arrivò all'alba."))
        val offer = vm.state.value.offer!!
        assertThat(offer.title).isEqualTo("Capitolo 13")
        assertThat(offer.readingTitle).isEqualTo("La casa sul faro")
        assertThat(controls.played).isEmpty()
        vm.onAction(IncomingAction.Add)
        assertThat(controls.played).isEmpty()
        assertThat(vm.state.value.offer).isNull()
        assertThat(store.documents().first().map { it.title }).containsExactly("Capitolo 13")
    }

    @Test fun readNow_importsAndPlays() = runBlocking<Unit> {
        controls.reading("La casa sul faro")
        val vm = vm()
        vm.receive(shared("Questa è una frase che il lettore deve leggere per la prova."))
        vm.onAction(IncomingAction.ReadNow)
        assertThat(controls.played).hasSize(1)
    }

    @Test fun notReading_playsAtOnce() {
        val vm = vm()
        vm.receive(shared("Questa è una frase che il lettore deve leggere per la prova."))
        assertThat(vm.state.value.offer).isNull()
        assertThat(controls.played).hasSize(1)
    }

    @Test fun unknownLanguage_asksBeforeReading() = runBlocking<Unit> {
        val vm = vm()
        vm.receive(shared("Ok."))
        val id = vm.state.value.languageFor!!
        assertThat(controls.played).isEmpty()
        vm.onAction(IncomingAction.SetLanguage("en"))
        assertThat(store.document(id)!!.lang).isEqualTo("en")
        assertThat(controls.played).containsExactly(id)
        assertThat(vm.state.value.languageFor).isNull()
    }

    @Test fun onlyLink_showsNoInternetMessage() {
        val vm = vm()
        vm.receive(shared("https://example.com/articolo"))
        assertThat(vm.state.value.notice).isEqualTo(IncomingNotice.ONLY_LINK)
        vm.onAction(IncomingAction.Dismiss)
        assertThat(vm.state.value.notice).isNull()
    }

    @Test fun paste_readsClipboardOnlyOnTap() {
        val vm = vm()
        vm.receive(IncomingText.Request(action = "android.intent.action.MAIN"))
        assertThat(clipboardReads).isEqualTo(0)
        vm.onAction(IncomingAction.Paste)
        assertThat(clipboardReads).isEqualTo(1)
        assertThat(controls.played).hasSize(1)
    }

    @Test fun emptyClipboard_saysSo() {
        clipboard = null
        val vm = vm()
        vm.onAction(IncomingAction.Paste)
        assertThat(vm.state.value.notice).isEqualTo(IncomingNotice.EMPTY_CLIPBOARD)
    }

    @Test fun receivedLength_isShown() {
        controls.reading("La casa sul faro")
        val text = "Frase. ".repeat(1000).trim()
        val vm = vm()
        vm.receive(shared(text))
        val offer = vm.state.value.offer!!
        assertThat(offer.length).isEqualTo(text.length)
        assertThat(offer.minutes).isEqualTo(Math.round(text.length / (15f * 3.4f) / 60f))
        assertThat(offer.rate).isEqualTo(3.4f)
    }

    private fun pdfRequest() = IncomingText.Request(action = "android.intent.action.VIEW", mime = "application/pdf", data = "content://a/2")

    private fun italianDocument(): Long = runBlocking {
        store.begin(DocumentRecord(title = "Registro", format = Format.PDF, uri = null, privateFile = null, fingerprint = "abc", lang = "it"))
    }

    @Test fun lockedPdf_asksPassword_thenReads_withoutKeepingIt() {
        val id = italianDocument()
        outcomes += OpenOutcome.Locked(locked, wrong = false)
        outcomes += OpenOutcome.Locked(locked, wrong = true)
        outcomes += OpenOutcome.Opened(id)
        val vm = vm()
        vm.receive(pdfRequest())
        assertThat(vm.state.value.password).isEqualTo(PasswordAsk(locked, wrong = false))
        vm.onAction(IncomingAction.Unlock("sbagliata"))
        assertThat(vm.state.value.password).isEqualTo(PasswordAsk(locked, wrong = true))
        vm.onAction(IncomingAction.Unlock("Lunaris-2026"))
        assertThat(passwords).containsExactly("sbagliata", "Lunaris-2026").inOrder()
        assertThat(vm.state.value.password).isNull()
        assertThat(controls.played).containsExactly(id)
        assertThat(vm.state.value.toString()).doesNotContain("Lunaris-2026")
    }

    @Test fun passwordCancelled_dropsTheCopy() {
        outcomes += OpenOutcome.Locked(locked, wrong = false)
        val vm = vm()
        vm.receive(pdfRequest())
        vm.onAction(IncomingAction.CancelPassword)
        assertThat(vm.state.value.password).isNull()
        assertThat(forgotten).containsExactly(locked)
    }

    @Test fun twoColumns_readsAndWarns() {
        val id = italianDocument()
        outcomes += OpenOutcome.Opened(id, twoColumns = true)
        val vm = vm()
        vm.receive(pdfRequest())
        assertThat(controls.played).containsExactly(id)
        assertThat(vm.state.value.notice).isEqualTo(IncomingNotice.TWO_COLUMNS)
    }

    @Test fun scan_saysWhy() {
        outcomes += OpenOutcome.Scan
        val vm = vm()
        vm.receive(pdfRequest())
        assertThat(vm.state.value.notice).isEqualTo(IncomingNotice.SCAN)
    }

    @Test fun sharedFile_goesToTheOpener() {
        val vm = vm()
        vm.receive(IncomingText.Request(action = "android.intent.action.VIEW", mime = "application/pdf", data = "content://a/1"))
        assertThat(opened).containsExactly("content://a/1")
        assertThat(vm.state.value.notice).isEqualTo(IncomingNotice.UNSUPPORTED)
    }
}
