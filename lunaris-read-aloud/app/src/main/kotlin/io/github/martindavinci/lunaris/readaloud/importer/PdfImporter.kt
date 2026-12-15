package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock
import io.github.martindavinci.lunaris.readaloud.text.LanguageGuess
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A block of a PDF's text as pdf-layout.js rebuilt it, with the page (from 0) it starts on. */
data class PdfBlock(val kind: BlockKind, val level: Int, val text: String, val page: Int?)

data class PdfChapter(val title: String?, val blocks: List<PdfBlock>)

sealed interface PdfOutcome {
    /** [emptyPages]: pictures of pages, from 0, which the voice cannot read. */
    data class Read(val title: String?, val lang: String?, val columns: Boolean, val emptyPages: List<Int>, val chapters: List<PdfChapter>) : PdfOutcome
    data class Locked(val wrong: Boolean) : PdfOutcome
    data object Scan : PdfOutcome
    data class Failed(val reason: String) : PdfOutcome
}

/** Reads a whole PDF; the password, if any, lives only for this call. */
fun interface PdfReader {
    suspend fun read(file: File, password: String?): PdfOutcome
}

sealed interface PdfResult {
    /** [twoColumns]: the text seems set in two columns, whose order may come out wrong: the person is told. */
    data class Started(val docId: Long, val twoColumns: Boolean) : PdfResult
    data class NeedsPassword(val wrong: Boolean) : PdfResult
    data class Refused(val reason: String) : PdfResult
}

/**
 * PDF documents into the store, all at once: pdf.js reads the whole file in one go. A page that is only a
 * picture is said where it was ("Page 24 has no text"), so nothing goes missing in silence. A password is
 * passed through and never kept.
 */
class PdfImporter(
    private val store: SentenceStore,
    splitter: SentenceSplitter,
    private val reader: PdfReader,
    private val noTextOnPage: (Int) -> String,
) {
    private val blocks = StoredBlocks(splitter)

    suspend fun import(file: File, name: String, uri: String?, fingerprint: String, password: String?): PdfResult {
        store.findByFingerprint(fingerprint)?.takeIf { it.status != ImportStatus.Importing }?.let { return PdfResult.Started(it.id, false) }
        val read = when (val outcome = reader.read(file, password)) {
            is PdfOutcome.Read -> outcome
            is PdfOutcome.Locked -> return PdfResult.NeedsPassword(outcome.wrong)
            PdfOutcome.Scan -> return PdfResult.Refused(SCAN)
            is PdfOutcome.Failed -> return PdfResult.Refused(outcome.reason)
        }
        val lang = read.lang ?: LanguageGuess.of(read.chapters.asSequence().flatMap { it.blocks }.take(GUESS_BLOCKS).joinToString(" ") { it.text })
        val sections = withContext(Dispatchers.Default) { sections(read, lang) }.filter { it.second.isNotEmpty() }
        if (sections.isEmpty()) return PdfResult.Refused(TextImporter.NO_TEXT)
        val id = store.begin(DocumentRecord(title = read.title ?: name, format = Format.PDF, uri = uri, privateFile = null,
            fingerprint = fingerprint, lang = lang))
        sections.forEachIndexed { index, (title, stored) -> store.writeSection(id, index, title, stored) }
        store.finish(id, ImportStatus.Ready)
        return PdfResult.Started(id, read.columns)
    }

    /** Each chapter's blocks, with a line for every unreadable page before them, and after the last one. */
    private fun sections(read: PdfOutcome.Read, lang: String?): List<Pair<String?, List<StoredBlock>>> {
        val empty = read.emptyPages.sorted().toMutableList()
        val out = read.chapters.map { chapter ->
            chapter.title to chapter.blocks.flatMap { block ->
                val before = block.page?.let { page -> empty.takeWhile { it < page } }.orEmpty()
                empty.removeAll(before)
                before.flatMap(::announcement) + blocks.of(RawBlock(block.kind, block.level, block.text), lang, anchor(block.page), cutLong = false)
            }
        }.toMutableList()
        if (empty.isNotEmpty() && out.isNotEmpty()) {
            val (title, last) = out.removeAt(out.lastIndex)
            out += title to last + empty.flatMap(::announcement)
        }
        return out
    }

    private fun announcement(page: Int): List<StoredBlock> =
        blocks.of(RawBlock(BlockKind.PARAGRAPH, 0, noTextOnPage(page + 1)), lang = null, anchor = anchor(page), cutLong = false)

    private fun anchor(page: Int?) = page?.let { "$PAGE_ANCHOR$it" }.orEmpty()

    companion object {
        const val SCAN = "scan"
        private const val PAGE_ANCHOR = "page:"
        private const val GUESS_BLOCKS = 40
    }
}
