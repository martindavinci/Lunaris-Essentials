package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface EpubResult {
    data class Started(val docId: Long) : EpubResult
    data class Refused(val reason: String) : EpubResult
}

/**
 * EPUB books into the store, one chapter at a time in the background: [import] returns once the first
 * chapter is stored, so the reading can start, and [onText] says each time more text is there. An import
 * stopped halfway goes on from the last stored chapter ([resume]). The book's copy stays until the import ends,
 * however it ends.
 */
class EpubImporter(
    private val store: SentenceStore,
    splitter: SentenceSplitter,
    private val readers: SectionReaders,
    private val scope: CoroutineScope,
    private val onText: suspend (Long) -> Unit,
) {
    private val blocks = StoredBlocks(splitter)

    suspend fun import(file: File, title: String, uri: String?, fingerprint: String): EpubResult {
        store.findByFingerprint(fingerprint)?.takeIf { it.status != ImportStatus.Importing }?.let { known ->
            file.delete()
            return EpubResult.Started(known.id)
        }
        val opened = open(file) ?: return EpubResult.Refused(ArchiveRefused.DAMAGED)
        val (archive, pkg) = when (opened) {
            is Opened.Book -> opened.archive to opened.pkg
            is Opened.No -> return EpubResult.Refused(opened.reason)
        }
        val id = store.findByFingerprint(fingerprint)?.id ?: store.begin(
            DocumentRecord(title = pkg.title ?: title, format = Format.EPUB, uri = uri, privateFile = file.path,
                fingerprint = fingerprint, lang = pkg.lang),
        )
        val first = CompletableDeferred<EpubResult>()
        scope.launch { run(id, archive, pkg, file, first) }
        return first.await()
    }

    /** At start: the books whose import the app stopped halfway go on. */
    fun resumeUnfinished() {
        scope.launch {
            store.documents().first().filter { it.format == Format.EPUB && it.status == ImportStatus.Importing }.forEach { doc ->
                resume(doc.id, doc.privateFile?.let(::File))
            }
        }
    }

    /** Goes on with a book whose import stopped halfway, from the chapter after the last one stored. */
    suspend fun resume(docId: Long, file: File?) {
        val book = file?.let { open(it) } as? Opened.Book
        if (book == null) {
            val sections = store.sections(docId).size
            store.finish(docId, if (sections > 0) ImportStatus.Partial(SOURCE_GONE) else ImportStatus.Failed(SOURCE_GONE))
            return
        }
        val first = CompletableDeferred<EpubResult>()
        scope.launch { run(docId, book.archive, book.pkg, file, first) }
        first.await()
    }

    private sealed interface Opened {
        data class Book(val archive: SafeArchive, val pkg: EpubPackage) : Opened
        data class No(val reason: String) : Opened
    }

    private suspend fun open(file: File): Opened? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        var archive: SafeArchive? = null
        try {
            archive = SafeArchive(file)
            Opened.Book(archive, EpubPackage.read(archive))
        } catch (refused: ArchiveRefused) {
            archive?.close()
            Opened.No(refused.reason)
        }
    }

    private suspend fun run(id: Long, archive: SafeArchive, pkg: EpubPackage, file: File, first: CompletableDeferred<EpubResult>) {
        val reader = readers.open(archive)
        try {
            var section = store.sections(id).size
            val after = lastSpine(id, section)
            if (section > 0) first.complete(EpubResult.Started(id))
            var unread = 0
            var failure: String? = null
            var removed = false
            for (item in pkg.spine.filter { it.linear && it.index > after }) {
                when (val outcome = reader.read(SectionRequest(item.index, item.path, item.mediaType, pkg.lang))) {
                    is SectionOutcome.Failed -> failure = outcome.reason
                    is SectionOutcome.Read -> {
                        val stored = withContext(Dispatchers.Default) { stored(outcome, item, pkg.lang) }
                        if (stored.isEmpty()) {
                            if (outcome.hasLetters) unread++
                        } else if (store.writeSection(id, section++, title(pkg, item, stored), stored)) {
                            first.complete(EpubResult.Started(id))
                            onText(id)
                        } else {
                            removed = true
                        }
                    }
                }
                if (failure != null || removed) break
            }
            if (removed) first.complete(EpubResult.Refused(REMOVED)) else finish(id, section, failure, unread, first)
        } catch (refused: ArchiveRefused) {
            finish(id, store.sections(id).size, refused.reason, 0, first)
        } catch (crash: Exception) {
            if (crash is CancellationException) throw crash
            // A page or a file that broke in a way nobody foresaw: what was read stays, the book is not lost.
            finish(id, store.sections(id).size, ArchiveRefused.DAMAGED, 0, first)
        } finally {
            reader.close()
            archive.close()
        }
        file.delete()
    }

    private suspend fun finish(id: Long, sections: Int, failure: String?, unread: Int, first: CompletableDeferred<EpubResult>) {
        val status = when {
            sections == 0 -> ImportStatus.Failed(failure ?: TextImporter.NO_TEXT)
            failure != null -> ImportStatus.Partial(failure)
            unread > 0 -> ImportStatus.Partial(UNREAD_SECTIONS)
            else -> ImportStatus.Ready
        }
        store.finish(id, status)
        if (sections == 0) {
            store.remove(id)
            first.complete(EpubResult.Refused(failure ?: TextImporter.NO_TEXT))
        } else {
            onText(id)
        }
    }

    /** The spine place of the last stored chapter, from the anchor of its first block. */
    private suspend fun lastSpine(id: Long, sections: Int): Int {
        if (sections == 0) return -1
        return store.blocks(id, sections - 1).firstOrNull()?.anchor?.substringBefore(':')?.toIntOrNull() ?: -1
    }

    private fun stored(outcome: SectionOutcome.Read, item: SpineItem, bookLang: String?): List<StoredBlock> {
        val anchor = "${item.index}:${item.path}"
        return outcome.blocks.flatMap { blocks.of(it, outcome.lang ?: bookLang, anchor, cutLong = false) }
    }

    private fun title(pkg: EpubPackage, item: SpineItem, stored: List<StoredBlock>): String? =
        pkg.titles[item.path] ?: stored.firstOrNull { it.kind == BlockKind.HEADING }?.text?.take(MAX_TITLE)

    companion object {
        const val UNREAD_SECTIONS = "unread_sections"
        const val SOURCE_GONE = "source_gone"

        /** The person removed the book while it was still being read in. */
        const val REMOVED = "removed"
        private const val MAX_TITLE = 80
    }
}
