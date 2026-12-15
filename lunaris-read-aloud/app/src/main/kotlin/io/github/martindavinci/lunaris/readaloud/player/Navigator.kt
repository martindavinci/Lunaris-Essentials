package io.github.martindavinci.lunaris.readaloud.player

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock

/** The text of a document as the voice reads it. [complete]: false while an import is still writing sections. */
data class Book(val sections: List<List<StoredBlock>>, val complete: Boolean)

enum class Step { SENTENCE, BLOCK, SECTION }

/**
 * Moves through a [Book] one spoken unit at a time: a sentence, or a whole code or formula block, which is
 * shown but spoken as [codeWord]. Empty blocks and sections are never landed on.
 */
class Navigator(private val book: Book, private val codeWord: String) {
    private val units: List<Place> = buildList {
        book.sections.forEachIndexed { s, blocks ->
            blocks.forEachIndexed { b, block ->
                if (block.isShownOnly()) {
                    if (block.text.isNotBlank()) add(Place(s, b, 0))
                } else {
                    block.sentences.indices.forEach { add(Place(s, b, it)) }
                }
            }
        }
    }
    private val indexOf: Map<Place, Int> = units.withIndex().associate { (i, place) -> place to i }

    val isEmpty: Boolean get() = units.isEmpty()

    fun first(): Place = units.firstOrNull() ?: Place(0, 0, 0)

    fun text(place: Place): String {
        val block = book.sections[place.section][place.block]
        return if (block.isShownOnly()) codeWord else block.text.substring(block.sentences[place.sentence])
    }

    fun next(place: Place, step: Step): Place? {
        val i = indexOf[nearest(place)] ?: return null
        for (j in i + 1 until units.size) if (!sameUnitOf(units[j], units[i], step)) return units[j]
        return null
    }

    /** To the start of the current block or section first; from there, to the start of the one before. */
    fun previous(place: Place, step: Step): Place? {
        val i = indexOf[nearest(place)] ?: return null
        if (step == Step.SENTENCE) return units.getOrNull(i - 1)
        val start = startOf(i, step)
        return if (start < i) units[start] else units.getOrNull(i - 1)?.let { units[startOf(indexOf.getValue(it), step)] }
    }

    /** How far [place] is into the document, from 0 to 1. */
    fun progress(place: Place): Float {
        val i = indexOf[nearest(place)] ?: return 0f
        return if (units.size <= 1) 0f else i.toFloat() / (units.size - 1)
    }

    fun isLastOfSection(place: Place): Boolean {
        val i = indexOf[place] ?: return false
        return units.getOrNull(i + 1)?.section != place.section
    }

    /** A saved place that the document no longer has: the last unit before it, or the first one. */
    fun nearest(place: Place?): Place {
        if (place == null || place in indexOf) return place ?: first()
        return units.lastOrNull { compare(it, place) <= 0 } ?: first()
    }

    private fun startOf(i: Int, step: Step): Int {
        var start = i
        while (start > 0 && sameUnitOf(units[start - 1], units[i], step)) start--
        return start
    }

    private fun sameUnitOf(a: Place, b: Place, step: Step) = when (step) {
        Step.SENTENCE -> a == b
        Step.BLOCK -> a.section == b.section && a.block == b.block
        Step.SECTION -> a.section == b.section
    }

    private fun compare(a: Place, b: Place) = compareValuesBy(a, b, Place::section, Place::block, Place::sentence)

    private fun StoredBlock.isShownOnly() = kind == BlockKind.CODE || kind == BlockKind.FORMULA
}

/** One navigator per book, kept while the book is the same object. */
class NavigatorCache(private val codeWord: String) {
    private var last: Pair<Book, Navigator>? = null

    fun of(book: Book): Navigator =
        last?.takeIf { it.first === book }?.second ?: Navigator(book, codeWord).also { last = book to it }
}
