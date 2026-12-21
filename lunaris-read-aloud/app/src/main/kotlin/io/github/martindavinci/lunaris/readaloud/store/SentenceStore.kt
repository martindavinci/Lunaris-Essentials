package io.github.martindavinci.lunaris.readaloud.store

import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Every document as the voice reads it: sections, blocks and sentences, written once at import. The
 * reading service reads only this, never the original file. A document is [ImportStatus.Ready] only
 * once its import has said so: one stopped halfway stays Importing.
 */
@Singleton
class SentenceStore internal constructor(private val dao: DocumentDao, private val clock: () -> Long) {

    @Inject constructor(dao: DocumentDao) : this(dao, System::currentTimeMillis)

    fun documents(): Flow<List<DocumentRecord>> = dao.documents().map { rows -> rows.map(StoreCodec::record) }

    /** How far each document is, by id. It reads every block: call it when a place or an import changes, not per sentence. */
    suspend fun progress(): Map<Long, DocProgress> = dao.progress().associate { it.docId to DocProgress(it.total, it.done, it.chapter) }

    suspend fun document(id: Long): DocumentRecord? = dao.document(id)?.let(StoreCodec::record)

    suspend fun findByFingerprint(fingerprint: String): DocumentRecord? =
        dao.byFingerprint(fingerprint)?.let(StoreCodec::record)

    suspend fun begin(doc: DocumentRecord): Long =
        dao.insertDocument(StoreCodec.entity(doc.copy(status = ImportStatus.Importing), clock()))

    /** False when the document was removed meanwhile: then nothing is written and the import stops. */
    suspend fun writeSection(docId: Long, section: Int, title: String?, blocks: List<StoredBlock>): Boolean =
        dao.insertSectionWithBlocks(
            SectionEntity(docId, section, title),
            blocks.mapIndexed { i, block -> StoreCodec.block(docId, section, i, block) },
        )

    suspend fun finish(docId: Long, status: ImportStatus) {
        val (name, reason) = StoreCodec.statusName(status)
        dao.updateStatus(docId, name, reason)
    }

    suspend fun sections(docId: Long): List<SectionInfo> = dao.sections(docId).map { SectionInfo(it.idx, it.title) }

    suspend fun blocks(docId: Long, section: Int, variant: String = StoredBlock.ORIGINAL): List<StoredBlock> =
        dao.blocks(docId, section, variant).map(StoreCodec::block)

    suspend fun savePlace(docId: Long, place: Place) =
        dao.updatePlace(docId, place.section, place.block, place.sentence, clock())

    /** Deletes the private copy of a pasted or shared text too: it never stays on the phone unseen. */
    /** The language the person chose for a document that did not say its own. */
    suspend fun setLanguage(docId: Long, lang: String) = dao.updateLanguage(docId, lang)

    suspend fun remove(docId: Long) {
        dao.document(docId)?.privateFile?.let { File(it).delete() }
        dao.deleteDocument(docId)
    }

    /** Matches in reading order, each at the sentence that holds it. Blank text finds nothing. */
    suspend fun search(docId: Long, query: String): List<SearchHit> {
        val needle = SearchText.fold(query.trim())
        if (needle.isEmpty()) return emptyList()
        return dao.search(docId, StoredBlock.ORIGINAL, SearchText.pattern(query)).map { row ->
            val block = StoreCodec.block(row)
            val at = row.folded.indexOf(needle).coerceAtLeast(0)
            val sentence = block.sentences.indexOfFirst { at in it }.coerceAtLeast(0)
            SearchHit(Place(row.section, row.idx, sentence), block.text)
        }
    }

    suspend fun addBookmark(docId: Long, place: Place, text: String): Long = dao.insertBookmark(
        BookmarkEntity(docId = docId, section = place.section, block = place.block, sentence = place.sentence,
            text = text, createdMillis = clock()),
    )

    suspend fun bookmarks(docId: Long): List<Bookmark> = dao.bookmarks(docId).map(StoreCodec::bookmark)

    /** Returns what was removed, for Undo. */
    suspend fun removeBookmark(id: Long): Bookmark? {
        val found = dao.bookmark(id)?.let(StoreCodec::bookmark)
        dao.deleteBookmark(id)
        return found
    }

    suspend fun restoreBookmark(mark: Bookmark) {
        dao.insertBookmark(
            BookmarkEntity(mark.id, mark.docId, mark.place.section, mark.place.block, mark.place.sentence,
                mark.text, mark.createdMillis),
        )
    }
}
