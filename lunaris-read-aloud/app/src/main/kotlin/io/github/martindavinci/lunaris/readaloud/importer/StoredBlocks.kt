package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock
import io.github.martindavinci.lunaris.readaloud.text.LongParagraphs
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import io.github.martindavinci.lunaris.readaloud.text.TextCleaner

/**
 * A block as the voice reads it: cleaned, cut into sentences, those without a letter or digit dropped.
 * [cutLong]: a paragraph over the limit becomes several (pasted text and Markdown); books keep theirs.
 */
class StoredBlocks(private val splitter: SentenceSplitter) {

    fun of(block: RawBlock, lang: String?, anchor: String, cutLong: Boolean): List<StoredBlock> {
        if (block.kind == BlockKind.CODE || block.kind == BlockKind.FORMULA) {
            return listOf(StoredBlock(block.kind, block.level, block.text, emptyList(), anchor = anchor))
        }
        val pieces = if (cutLong) LongParagraphs.cut(block.text) else listOf(block.text)
        return pieces.map(TextCleaner::clean).filter { it.isNotEmpty() }.map { piece ->
            val sentences = splitter.split(piece, lang).filter { range -> piece.substring(range).any(Char::isLetterOrDigit) }
            StoredBlock(block.kind, block.level, piece, sentences, anchor = anchor)
        }.filter { it.sentences.isNotEmpty() }
    }
}
