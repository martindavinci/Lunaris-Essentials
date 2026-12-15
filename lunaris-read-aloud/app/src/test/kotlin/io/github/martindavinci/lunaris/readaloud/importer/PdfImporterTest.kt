package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.IcuBreaker
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PdfImporterTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = SentenceStore(FakeDocumentDao()) { 1L }

    /** Answers [outcome]; with [password] set, only that password opens it. */
    private class FakePdf(private val outcome: PdfOutcome, private val password: String? = null) : PdfReader {
        val tried = mutableListOf<String?>()
        override suspend fun read(file: File, password: String?): PdfOutcome {
            tried += password
            if (this.password == null || password == this.password) return outcome
            return PdfOutcome.Locked(wrong = password != null)
        }
    }

    private fun importer(reader: PdfReader) = PdfImporter(store, SentenceSplitter(IcuBreaker), reader) { "Pagina $it senza testo." }

    private fun para(text: String, page: Int) = PdfBlock(BlockKind.PARAGRAPH, 0, text, page)

    private fun read(vararg chapters: PdfChapter, emptyPages: List<Int> = emptyList(), columns: Boolean = false) =
        PdfOutcome.Read(title = "Il registro del faro", lang = "it", columns = columns, emptyPages = emptyPages, chapters = chapters.toList())

    private fun pdf() = folder.newFile()

    private fun texts(id: Long, section: Int) = runBlocking { store.blocks(id, section).map { it.text } }

    @Test fun chapters_becomeSections() = runBlocking<Unit> {
        val outcome = read(PdfChapter("Uno", listOf(PdfBlock(BlockKind.HEADING, 1, "Uno", 0), para("Prima frase. Seconda.", 0))), PdfChapter(null, listOf(para("Terza.", 11))))
        val id = (importer(FakePdf(outcome)).import(pdf(), "faro", null, "f", null) as PdfResult.Started).docId
        val doc = store.document(id)!!
        assertThat(doc.format).isEqualTo(Format.PDF)
        assertThat(doc.title).isEqualTo("Il registro del faro")
        assertThat(doc.status).isEqualTo(ImportStatus.Ready)
        assertThat(store.sections(id).map { it.title }).containsExactly("Uno", null).inOrder()
        assertThat(store.blocks(id, 0)[1].sentences).hasSize(2)
        assertThat(store.blocks(id, 1).single().anchor).isEqualTo("page:11")
    }

    @Test fun pageWithoutText_isAnnounced() = runBlocking<Unit> {
        val outcome = read(
            PdfChapter("Uno", listOf(para("Testo uno.", 0), para("Testo due.", 1))),
            PdfChapter("Due", listOf(para("Testo tre.", 3))),
            emptyPages = listOf(2, 4),
        )
        val id = (importer(FakePdf(outcome)).import(pdf(), "faro", null, "f", null) as PdfResult.Started).docId
        assertThat(texts(id, 0)).containsExactly("Testo uno.", "Testo due.").inOrder()
        assertThat(texts(id, 1)).containsExactly("Pagina 3 senza testo.", "Testo tre.", "Pagina 5 senza testo.").inOrder()
    }

    @Test fun scan_isRefusedWithReason() = runBlocking<Unit> {
        assertThat(importer(FakePdf(PdfOutcome.Scan)).import(pdf(), "faro", null, "f", null)).isEqualTo(PdfResult.Refused(PdfImporter.SCAN))
        assertThat(store.documents().first()).isEmpty()
    }

    @Test fun twoColumns_areDetected_andWarned() = runBlocking<Unit> {
        val outcome = read(PdfChapter(null, listOf(para("Testo.", 0))), columns = true)
        val result = importer(FakePdf(outcome)).import(pdf(), "faro", null, "f", null) as PdfResult.Started
        assertThat(result.twoColumns).isTrue()
    }

    @Test fun password_isAsked_neverStored() = runBlocking<Unit> {
        val reader = FakePdf(read(PdfChapter(null, listOf(para("Testo segreto.", 0)))), password = "Lunaris-2026")
        val importer = importer(reader)
        assertThat(importer.import(pdf(), "faro", null, "f", null)).isEqualTo(PdfResult.NeedsPassword(wrong = false))
        assertThat(importer.import(pdf(), "faro", null, "f", "sbagliata")).isEqualTo(PdfResult.NeedsPassword(wrong = true))
        val id = (importer.import(pdf(), "faro", null, "f", "Lunaris-2026") as PdfResult.Started).docId
        assertThat(reader.tried).containsExactly(null, "sbagliata", "Lunaris-2026").inOrder()
        assertThat(store.document(id).toString()).doesNotContain("Lunaris-2026")
    }

    @Test fun sameFileAgain_opensTheSameDocument() = runBlocking<Unit> {
        val reader = FakePdf(read(PdfChapter(null, listOf(para("Testo.", 0)))))
        val first = importer(reader).import(pdf(), "faro", null, "f", null) as PdfResult.Started
        val again = importer(reader).import(folder.newFile("b.pdf"), "faro", null, "f", null) as PdfResult.Started
        assertThat(again.docId).isEqualTo(first.docId)
        assertThat(reader.tried).hasSize(1)
    }

    @Test fun nothingReadable_isRefused() = runBlocking<Unit> {
        val outcome = read(PdfChapter(null, listOf(para("— · —", 0))))
        assertThat(importer(FakePdf(outcome)).import(pdf(), "faro", null, "f", null)).isEqualTo(PdfResult.Refused(TextImporter.NO_TEXT))
    }
}
