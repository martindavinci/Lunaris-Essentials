package io.github.martindavinci.lunaris.readaloud.store

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** The DAO in memory, with the same queries as Room's, for JVM tests. */
class FakeDocumentDao : DocumentDao {
    private val docs = MutableStateFlow<Map<Long, DocumentEntity>>(emptyMap())
    private val sections = mutableListOf<SectionEntity>()
    private val blocks = mutableListOf<BlockEntity>()
    private val marks = mutableListOf<BookmarkEntity>()
    private var nextId = 1L

    override suspend fun insertDocument(document: DocumentEntity): Long {
        val id = nextId++
        docs.value = docs.value + (id to document.copy(id = id))
        return id
    }

    override suspend fun updateStatus(id: Long, status: String, reason: String?) =
        update(id) { it.copy(status = status, statusReason = reason) }

    override suspend fun updatePlace(id: Long, section: Int, block: Int, sentence: Int, openedMillis: Long) =
        update(id) { it.copy(section = section, block = block, sentence = sentence, openedMillis = openedMillis) }

    override suspend fun updateLanguage(id: Long, lang: String) = update(id) { it.copy(lang = lang) }

    private fun update(id: Long, change: (DocumentEntity) -> DocumentEntity) {
        docs.value[id]?.let { docs.value = docs.value + (id to change(it)) }
    }

    override suspend fun document(id: Long) = docs.value[id]

    override fun documents(): Flow<List<DocumentEntity>> = docs.map { all -> all.values.sortedByDescending { it.openedMillis } }

    /** How many times the progress was counted: it costs a pass over every block. */
    var progressQueries = 0
        private set

    override suspend fun progress(): List<ProgressRow> {
        progressQueries++
        return docs.value.values.map { d ->
            val own = blocks.filter { it.docId == d.id && it.variant == StoredBlock.ORIGINAL }
            val done = own.filter { it.section < d.section || (it.section == d.section && it.idx < d.block) }
            val chapter = sections.firstOrNull { it.docId == d.id && it.idx == d.section }?.title
            ProgressRow(d.id, own.sumOf { it.text.length.toLong() }, done.sumOf { it.text.length.toLong() }, chapter)
        }
    }

    override suspend fun byFingerprint(fingerprint: String) = docs.value.values.firstOrNull { it.fingerprint == fingerprint }

    override suspend fun deleteDocument(id: Long) {
        docs.value = docs.value - id
        sections.removeAll { it.docId == id }
        blocks.removeAll { it.docId == id }
        marks.removeAll { it.docId == id }
    }

    override suspend fun insertSection(section: SectionEntity) {
        sections.removeAll { it.docId == section.docId && it.idx == section.idx }
        sections += section
    }

    override suspend fun insertBlocks(blocks: List<BlockEntity>) {
        this.blocks += blocks
    }

    override suspend fun sections(docId: Long) = sections.filter { it.docId == docId }.sortedBy { it.idx }

    override suspend fun blocks(docId: Long, section: Int, variant: String) =
        blocks.filter { it.docId == docId && it.section == section && it.variant == variant }.sortedBy { it.idx }

    override suspend fun search(docId: Long, variant: String, pattern: String): List<BlockEntity> {
        val needle = pattern.trim('%')
        return blocks.filter { it.docId == docId && it.variant == variant && needle in it.folded }
            .sortedWith(compareBy({ it.section }, { it.idx }))
    }

    override suspend fun insertBookmark(bookmark: BookmarkEntity): Long {
        val id = bookmark.id.takeIf { it != 0L } ?: nextId++
        marks += bookmark.copy(id = id)
        return id
    }

    override suspend fun bookmark(id: Long) = marks.firstOrNull { it.id == id }

    override suspend fun deleteBookmark(id: Long) {
        marks.removeAll { it.id == id }
    }

    override suspend fun bookmarks(docId: Long) =
        marks.filter { it.docId == docId }.sortedWith(compareBy({ it.section }, { it.block }, { it.sentence }))
}
