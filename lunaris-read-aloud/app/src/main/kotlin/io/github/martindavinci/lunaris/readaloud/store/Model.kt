package io.github.martindavinci.lunaris.readaloud.store

/** Where the voice is: a section (chapter), a block in it and a sentence in the block. */
data class Place(val section: Int, val block: Int, val sentence: Int)

/** CODE and FORMULA are shown but never spoken: the voice says a short word instead. */
enum class BlockKind { HEADING, PARAGRAPH, ITEM, CELL, CODE, FORMULA }

enum class Format { TEXT, MARKDOWN, EPUB, PDF, PASTED }

sealed interface ImportStatus {
    data object Importing : ImportStatus
    data object Ready : ImportStatus
    data class Partial(val reason: String) : ImportStatus
    data class Failed(val reason: String) : ImportStatus
}

/**
 * A block as stored: its text, the ranges of its sentences in that text, and where it came from in the
 * document ([anchor]). [variant] is the language version: "original" until translation exists.
 */
data class StoredBlock(
    val kind: BlockKind,
    val level: Int,
    val text: String,
    val sentences: List<IntRange>,
    val variant: String = ORIGINAL,
    val anchor: String,
) {
    companion object {
        const val ORIGINAL = "original"
    }
}

data class DocumentRecord(
    val id: Long = 0,
    val title: String,
    val format: Format,
    val uri: String?,
    val privateFile: String?,
    val fingerprint: String,
    val lang: String?,
    val place: Place? = null,
    val status: ImportStatus = ImportStatus.Importing,
    val addedMillis: Long = 0,
    val openedMillis: Long = 0,
)

/** How long a document is and how much of it is behind the voice, in characters; [chapter] is the title where it stands. */
data class DocProgress(val total: Long, val done: Long, val chapter: String?)

data class SectionInfo(val index: Int, val title: String?)

data class SearchHit(val place: Place, val text: String)

data class Bookmark(val id: Long, val docId: Long, val place: Place, val text: String, val createdMillis: Long)
