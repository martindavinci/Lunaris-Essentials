package io.github.martindavinci.lunaris.readaloud.store

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Insert
    suspend fun insertDocument(document: DocumentEntity): Long

    @Query("UPDATE documents SET status = :status, statusReason = :reason WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, reason: String?)

    @Query(
        "UPDATE documents SET section = :section, block = :block, sentence = :sentence, " +
            "openedMillis = :openedMillis WHERE id = :id",
    )
    suspend fun updatePlace(id: Long, section: Int, block: Int, sentence: Int, openedMillis: Long)

    @Query("UPDATE documents SET lang = :lang WHERE id = :id")
    suspend fun updateLanguage(id: Long, lang: String)

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun document(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents ORDER BY openedMillis DESC")
    fun documents(): Flow<List<DocumentEntity>>

    /** Per document: its characters, those of the blocks before its place, and the title of the section it is in. */
    @Query(
        "SELECT d.id AS docId, COALESCE(SUM(LENGTH(b.text)), 0) AS total, " +
            "COALESCE(SUM(CASE WHEN b.section < d.section OR (b.section = d.section AND b.idx < d.block) " +
            "THEN LENGTH(b.text) ELSE 0 END), 0) AS done, " +
            "(SELECT s.title FROM sections s WHERE s.docId = d.id AND s.idx = d.section) AS chapter " +
            "FROM documents d LEFT JOIN blocks b ON b.docId = d.id AND b.variant = 'original' GROUP BY d.id",
    )
    suspend fun progress(): List<ProgressRow>

    @Query("SELECT * FROM documents WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun byFingerprint(fingerprint: String): DocumentEntity?

    /** Sections, blocks and bookmarks go with it (foreign keys, on delete cascade). */
    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocument(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSection(section: SectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<BlockEntity>)

    /** A section with its blocks, all or nothing: false, and nothing written, when the document is gone. */
    @Transaction
    suspend fun insertSectionWithBlocks(section: SectionEntity, blocks: List<BlockEntity>): Boolean {
        if (document(section.docId) == null) return false
        insertSection(section)
        insertBlocks(blocks)
        return true
    }

    @Query("SELECT * FROM sections WHERE docId = :docId ORDER BY idx")
    suspend fun sections(docId: Long): List<SectionEntity>

    @Query("SELECT * FROM blocks WHERE docId = :docId AND section = :section AND variant = :variant ORDER BY idx")
    suspend fun blocks(docId: Long, section: Int, variant: String): List<BlockEntity>

    @Query(
        "SELECT * FROM blocks WHERE docId = :docId AND variant = :variant AND folded LIKE :pattern ESCAPE '\\' " +
            "ORDER BY section, idx",
    )
    suspend fun search(docId: Long, variant: String, pattern: String): List<BlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("SELECT * FROM bookmarks WHERE id = :id")
    suspend fun bookmark(id: Long): BookmarkEntity?

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("SELECT * FROM bookmarks WHERE docId = :docId ORDER BY section, block, sentence")
    suspend fun bookmarks(docId: Long): List<BookmarkEntity>
}
