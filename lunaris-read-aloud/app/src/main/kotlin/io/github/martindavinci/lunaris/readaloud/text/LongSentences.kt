package io.github.martindavinci.lunaris.readaloud.text

/**
 * A sentence too long for the voice, in pieces of at most `max` characters. It is cut after the last
 * semicolon, colon or Asian mark before the limit, else after a comma, else at a space, else anywhere but
 * inside a surrogate pair. A mark too close to the start would leave a stub, so it is not used.
 */
internal object LongSentences {
    private const val STRONG_MARKS = ";:"
    private const val ASIAN_MARKS = "、。，；：！？"
    private const val COMMA = ','
    private const val SHORTEST_SHARE = 4

    fun cut(text: String, range: IntRange, max: Int): List<IntRange> {
        val pieces = mutableListOf<IntRange>()
        var from = range.first
        val end = range.last + 1
        while (end - from > max) {
            val at = cutPoint(text, from, max)
            pieces += from until at
            from = at
        }
        pieces += from until end
        return pieces
    }

    private fun cutPoint(text: String, from: Int, max: Int): Int {
        val limit = from + max
        val earliest = from + max / SHORTEST_SHARE
        afterLastMark(text, earliest, limit) { it in STRONG_MARKS || it in ASIAN_MARKS }?.let { return it }
        afterLastMark(text, earliest, limit) { it == COMMA }?.let { return it }
        val space = text.lastIndexOf(' ', limit)
        if (space > from) return space
        return if (text[limit].isLowSurrogate()) limit - 1 else limit
    }

    /** Just after the last mark in [earliest, limit) that ends a clause: Latin marks only before a space. */
    private fun afterLastMark(text: String, earliest: Int, limit: Int, isMark: (Char) -> Boolean): Int? {
        for (i in limit - 1 downTo earliest) {
            val c = text[i]
            if (!isMark(c)) continue
            if (c in ASIAN_MARKS) return i + 1
            if (i + 1 < text.length && SentenceSplitter.isSpace(text[i + 1])) return i + 1
        }
        return null
    }
}
