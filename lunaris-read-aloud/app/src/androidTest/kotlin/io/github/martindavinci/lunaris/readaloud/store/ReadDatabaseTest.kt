package io.github.martindavinci.lunaris.readaloud.store

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** The real Room queries: cascade on delete and LIKE with escapes, which the JVM fake cannot prove. */
@RunWith(AndroidJUnit4::class)
class ReadDatabaseTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ReadDatabase::class.java).build()
    private val store = SentenceStore(db.documents()) { 1L }

    @After fun close() = db.close()

    private suspend fun document(): Long = store.begin(
        DocumentRecord(title = "t", format = Format.PASTED, uri = null, privateFile = null, fingerprint = "f", lang = "it"),
    )

    @Test fun removingADocument_removesItsRows() = runBlocking<Unit> {
        val id = document()
        store.writeSection(id, 0, "Uno", listOf(StoredBlock(BlockKind.PARAGRAPH, 0, "Testo.", listOf(0..5), anchor = "0")))
        store.addBookmark(id, Place(0, 0, 0), "Testo.")
        store.remove(id)
        assertThat(store.blocks(id, 0)).isEmpty()
        assertThat(store.bookmarks(id)).isEmpty()
        assertThat(store.sections(id)).isEmpty()
    }

    @Test fun sectionOfARemovedDocument_writesNothing() = runBlocking<Unit> {
        val id = document()
        store.remove(id)
        val written = store.writeSection(id, 0, "Uno", listOf(StoredBlock(BlockKind.PARAGRAPH, 0, "Testo.", listOf(0..5), anchor = "0")))
        assertThat(written).isFalse()
        assertThat(store.sections(id)).isEmpty()
    }

    @Test fun search_takesPercentLiterally() = runBlocking<Unit> {
        val id = document()
        store.writeSection(id, 0, null, listOf(
            StoredBlock(BlockKind.PARAGRAPH, 0, "Sconto del 50% oggi.", listOf(0..19), anchor = "0"),
            StoredBlock(BlockKind.PARAGRAPH, 0, "Sconto del 500 oggi.", listOf(0..19), anchor = "1"),
        ))
        assertThat(store.search(id, "50%").map { it.place.block }).containsExactly(0)
    }
}
