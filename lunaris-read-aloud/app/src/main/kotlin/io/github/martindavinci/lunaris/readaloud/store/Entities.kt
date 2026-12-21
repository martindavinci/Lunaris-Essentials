package io.github.martindavinci.lunaris.readaloud.store

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** [section], [block] and [sentence] are -1 until the place is saved once. */
@Entity(tableName = "documents", indices = [Index("fingerprint")])
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val format: String,
    val uri: String?,
    val privateFile: String?,
    val fingerprint: String,
    val lang: String?,
    val section: Int = NO_PLACE,
    val block: Int = NO_PLACE,
    val sentence: Int = NO_PLACE,
    val status: String,
    val statusReason: String?,
    val addedMillis: Long,
    val openedMillis: Long,
) {
    companion object {
        const val NO_PLACE = -1
    }
}

@Entity(
    tableName = "sections",
    primaryKeys = ["docId", "idx"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["docId"], onDelete = ForeignKey.CASCADE)],
)
data class SectionEntity(val docId: Long, val idx: Int, val title: String?)

/** [sentences]: "start-end" pairs, end excluded, separated by ";". [folded]: [text] for search. */
@Entity(
    tableName = "blocks",
    primaryKeys = ["docId", "variant", "section", "idx"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["docId"], onDelete = ForeignKey.CASCADE)],
)
data class BlockEntity(
    val docId: Long,
    val variant: String,
    val section: Int,
    val idx: Int,
    val kind: String,
    val level: Int,
    val text: String,
    val folded: String,
    val anchor: String,
    val sentences: String,
)

@Entity(
    tableName = "bookmarks",
    indices = [Index("docId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["docId"], onDelete = ForeignKey.CASCADE)],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docId: Long,
    val section: Int,
    val block: Int,
    val sentence: Int,
    val text: String,
    val createdMillis: Long,
)

/** One row of [DocumentDao.progress]. */
data class ProgressRow(val docId: Long, val total: Long, val done: Long, val chapter: String?)
