package io.github.martindavinci.lunaris.readaloud.text

/**
 * A paragraph too long to read as one, cut between its sentences into paragraphs of a usual size. Pieces
 * joined with a space give the paragraph back. One without a sentence end to cut at stays whole.
 */
object LongParagraphs {
    const val LONGEST = 1200
    const val PIECE = 500
    private const val LONGEST_ABBREVIATION = 3
    private const val SENTENCE_ENDS = ".!?…"
    private const val CLOSING_MARKS = "\"'”’»›)]"
    private const val OPENING_MARKS = "\"'“‘«‹([—"

    fun cut(text: String): List<String> {
        if (text.length <= LONGEST) return listOf(text)
        val cuts = mutableListOf<Int>()
        var start = 0
        for (space in sentenceEnds(text)) {
            if (space - start >= PIECE) {
                cuts += space
                start = space + 1
            }
        }
        // A last piece too short to stand alone stays with the one before it.
        if (cuts.isNotEmpty() && text.length - start < PIECE / 2) cuts.removeAt(cuts.lastIndex)
        val pieces = mutableListOf<String>()
        var from = 0
        for (cut in cuts) {
            pieces += text.substring(from, cut)
            from = cut + 1
        }
        pieces += text.substring(from)
        return pieces
    }

    /** The spaces after an end mark, and the quotes or brackets that close it, before a capital or a digit. */
    private fun sentenceEnds(text: String): Sequence<Int> = text.indices.asSequence().filter { at ->
        if (text[at] != ' ' || at + 1 >= text.length) return@filter false
        var end = at
        while (end > 0 && text[end - 1] in CLOSING_MARKS) end--
        if (end == 0 || text[end - 1] !in SENTENCE_ENDS) return@filter false
        val next = text[at + 1]
        val startsOne = next.isUpperCase() || next.isDigit() || next in OPENING_MARKS
        startsOne && !isAbbreviation(text.substring(text.lastIndexOf(' ', end - 1) + 1, end))
    }

    /** A short word with a capital and a full stop, like "Mr." or "J.": its full stop ends no sentence. */
    private fun isAbbreviation(word: String): Boolean {
        val stem = word.removeSuffix(".")
        if (stem == word || stem.isEmpty()) return false
        return stem.length <= LONGEST_ABBREVIATION && stem.first().isUpperCase() && stem.all { it.isLetter() }
    }
}
