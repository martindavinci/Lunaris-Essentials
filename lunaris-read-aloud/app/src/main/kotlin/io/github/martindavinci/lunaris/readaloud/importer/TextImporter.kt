package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock
import io.github.martindavinci.lunaris.readaloud.text.LanguageGuess
import io.github.martindavinci.lunaris.readaloud.text.LongParagraphs
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import io.github.martindavinci.lunaris.readaloud.text.TextCleaner
import java.io.File
import java.security.MessageDigest

/**
 * Pasted, shared and plain-text or Markdown documents into the store. A pasted text is kept as a private
 * file named by its hash, so pasting the same text again opens the same document.
 */
class TextImporter(
    private val store: SentenceStore,
    private val splitter: SentenceSplitter,
    private val pastedDir: File,
) {

    suspend fun paste(text: String, untitled: String): Long {
        val fingerprint = sha256(text)
        store.findByFingerprint(fingerprint)?.let { return it.id }
        pastedDir.mkdirs()
        val file = File(pastedDir, "$fingerprint$PASTED_SUFFIX").apply { writeText(text) }
        val markdown = PasteTitle.looksLikeMarkdown(text)
        return import(text, PasteTitle.of(text, untitled), Format.PASTED, markdown, uri = null, file.path, fingerprint)
    }

    suspend fun file(text: String, name: String, uri: String, format: Format): Long {
        val fingerprint = sha256(text)
        store.findByFingerprint(fingerprint)?.let { return it.id }
        val title = name.substringBeforeLast('.').ifBlank { name }
        return import(text, title, format, format == Format.MARKDOWN, uri, privateFile = null, fingerprint)
    }

    private suspend fun import(
        text: String,
        title: String,
        format: Format,
        markdown: Boolean,
        uri: String?,
        privateFile: String?,
        fingerprint: String,
    ): Long {
        val raw = if (markdown) {
            MarkdownBlocks.parse(text)
        } else {
            RawDocument(null, listOf(RawSection(null, PlainParagraphs.of(text).map { RawBlock(BlockKind.PARAGRAPH, 0, it) })))
        }
        val lang = raw.lang ?: LanguageGuess.of(text)
        val id = store.begin(DocumentRecord(title = title, format = format, uri = uri, privateFile = privateFile,
            fingerprint = fingerprint, lang = lang))
        var spoken = 0
        raw.sections.forEachIndexed { index, section ->
            val blocks = section.blocks.flatMap { toStored(it, lang) }
            spoken += blocks.sumOf { it.sentences.size }
            store.writeSection(id, index, section.title, blocks)
        }
        store.finish(id, if (spoken > 0) ImportStatus.Ready else ImportStatus.Failed(NO_TEXT))
        return id
    }

    private fun toStored(block: RawBlock, lang: String?): List<StoredBlock> {
        if (block.kind == BlockKind.CODE || block.kind == BlockKind.FORMULA) {
            return listOf(StoredBlock(block.kind, block.level, block.text, emptyList(), anchor = ""))
        }
        return LongParagraphs.cut(block.text).map(TextCleaner::clean).filter { it.isNotEmpty() }.map { piece ->
            val sentences = splitter.split(piece, lang).filter { range -> piece.substring(range).any(Char::isLetterOrDigit) }
            StoredBlock(block.kind, block.level, piece, sentences, anchor = "")
        }.filter { it.sentences.isNotEmpty() }
    }

    companion object {
        const val NO_TEXT = "no_text"
        private const val PASTED_SUFFIX = ".txt"

        fun sha256(text: String): String = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
