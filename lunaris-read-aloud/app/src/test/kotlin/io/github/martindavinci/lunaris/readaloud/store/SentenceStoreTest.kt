package io.github.martindavinci.lunaris.readaloud.store

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SentenceStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val dao = FakeDocumentDao()
    private val store = SentenceStore(dao, clock = { 1_000L })

    private fun record(file: String? = null, fingerprint: String = "f1") = DocumentRecord(
        title = "Capitolo 12",
        format = Format.PASTED,
        uri = null,
        privateFile = file,
        fingerprint = fingerprint,
        lang = "it",
    )

    private fun block(text: String) = StoredBlock(BlockKind.PARAGRAPH, 0, text, listOf(text.indices), anchor = "0")

    @Test fun importKilledHalfway_isNeverReady() = runBlocking<Unit> {
        val id = store.begin(record())
        store.writeSection(id, 0, "Uno", listOf(block("Prima frase.")))
        assertThat(store.document(id)!!.status).isEqualTo(ImportStatus.Importing)
        store.finish(id, ImportStatus.Ready)
        assertThat(store.document(id)!!.status).isEqualTo(ImportStatus.Ready)
    }

    @Test fun progress_countsTheCharactersBehindThePlace() = runBlocking<Unit> {
        val id = store.begin(record())
        store.writeSection(id, 0, "Uno", listOf(block("Prima frase."), block("Seconda.")))
        store.writeSection(id, 1, "Due", listOf(block("Terza frase.")))
        assertThat(store.progress().first()[id]).isEqualTo(DocProgress(total = 32, done = 0, chapter = null))
        store.savePlace(id, Place(1, 0, 0))
        assertThat(store.progress().first()[id]).isEqualTo(DocProgress(total = 32, done = 20, chapter = "Due"))
    }

    @Test fun sectionOfARemovedDocument_isNotStored() = runBlocking<Unit> {
        val id = store.begin(record())
        store.remove(id)
        assertThat(store.writeSection(id, 0, "Uno", listOf(block("Prima frase.")))).isFalse()
        assertThat(store.sections(id)).isEmpty()
        assertThat(store.blocks(id, 0)).isEmpty()
    }

    @Test fun failedImport_keepsItsReason() = runBlocking<Unit> {
        val id = store.begin(record())
        store.finish(id, ImportStatus.Failed("scan"))
        assertThat(store.document(id)!!.status).isEqualTo(ImportStatus.Failed("scan"))
    }

    @Test fun blocks_comeBackInOrder_withTheirSentences() = runBlocking<Unit> {
        val id = store.begin(record())
        val written = listOf(block("Uno. Due."), StoredBlock(BlockKind.CODE, 0, "val x = 1", emptyList(), anchor = "1"))
        store.writeSection(id, 0, null, written)
        assertThat(store.blocks(id, 0)).isEqualTo(written)
        assertThat(store.sections(id).map { it.index }).containsExactly(0)
    }

    @Test fun savePlace_thenReopen_returnsThePlace() = runBlocking<Unit> {
        val id = store.begin(record())
        store.savePlace(id, Place(2, 5, 3))
        assertThat(store.document(id)!!.place).isEqualTo(Place(2, 5, 3))
    }

    @Test fun removeDocument_deletesPrivateFileAndRows() = runBlocking<Unit> {
        val file = folder.newFile("pasted.txt")
        val id = store.begin(record(file.path))
        store.writeSection(id, 0, null, listOf(block("Testo.")))
        store.remove(id)
        assertThat(file.exists()).isFalse()
        assertThat(store.document(id)).isNull()
        assertThat(store.blocks(id, 0)).isEmpty()
    }

    @Test fun sameFingerprint_findsTheDocument() = runBlocking<Unit> {
        val id = store.begin(record(fingerprint = "abc"))
        assertThat(store.findByFingerprint("abc")?.id).isEqualTo(id)
        assertThat(store.findByFingerprint("other")).isNull()
    }

    @Test fun bookmarks_addRemoveUndo() = runBlocking<Unit> {
        val id = store.begin(record())
        val mark = store.addBookmark(id, Place(0, 1, 0), "Una frase.")
        assertThat(store.bookmarks(id).map { it.text }).containsExactly("Una frase.")
        val removed = store.removeBookmark(mark)!!
        assertThat(store.bookmarks(id)).isEmpty()
        store.restoreBookmark(removed)
        assertThat(store.bookmarks(id)).containsExactly(removed)
    }

    @Test fun search_ignoresAccentsAndCase_inReadingOrder() = runBlocking<Unit> {
        val id = store.begin(record())
        store.writeSection(id, 1, "Due", listOf(block("La PORTA verde.")))
        store.writeSection(id, 0, "Uno", listOf(block("Elio portò un caffè."), block("Niente qui.")))
        val hits = store.search(id, "porto")
        assertThat(hits.map { it.place.section }).containsExactly(0)
        assertThat(store.search(id, "Porta").map { it.place }).containsExactly(Place(1, 0, 0))
        assertThat(store.search(id, " ")).isEmpty()
    }

    @Test fun documents_newestOpenedFirst() = runBlocking<Unit> {
        store.begin(record(fingerprint = "a"))
        assertThat(store.documents().first().map { it.title }).containsExactly("Capitolo 12")
    }
}
