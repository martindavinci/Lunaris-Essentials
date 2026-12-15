package io.github.martindavinci.lunaris.readaloud.text

import java.util.Locale

/**
 * Splits text into the pieces a voice reads one at a time, as ranges of the text. No piece is longer than
 * [MAX_SENTENCE] characters or has spaces around it; joined again they lose nothing but spaces.
 */
class SentenceSplitter(private val breaker: SentenceBreaker) {

    fun split(text: String, lang: String?, max: Int = MAX_SENTENCE): List<IntRange> {
        val abbreviations = Abbreviations.forLanguage(lang)
        val merged = mutableListOf<IntRange>()
        val ordinals = LanguageTags.primary(lang) in ORDINAL_LANGUAGES
        for (segment in breaker.boundaries(text, localeOf(lang))) {
            val previous = merged.lastOrNull()
            if (previous != null && continuesAfter(text.substring(previous), abbreviations, ordinals)) {
                merged[merged.lastIndex] = previous.first..segment.last
            } else {
                merged += segment
            }
        }
        return merged.map { trim(text, it) }.filterNot { it.isEmpty() }
            .flatMap { LongSentences.cut(text, it, max) }
            .map { trim(text, it) }.filterNot { it.isEmpty() }
    }

    /** [ordinals]: the language writes "3." for "third", as German does in "am 3. Oktober". */
    private fun continuesAfter(segment: String, abbreviations: Set<String>, ordinals: Boolean): Boolean {
        if (OPENS_NEXT_WORD.containsMatchIn(segment)) return true
        val trimmed = segment.trim(::isSpace)
        if (LIST_NUMBER.matches(trimmed)) return true
        val lastWord = trimmed.split(SPACES).last().replace(OPENING_PUNCTUATION, "").replace(JOINED_START, "")
        if (ordinals && LIST_NUMBER.matches(lastWord)) return true
        return INITIAL.matches(lastWord) || lastWord.lowercase(Locale.ROOT) in abbreviations
    }

    companion object {
        const val MAX_SENTENCE = 500

        private val OPENS_NEXT_WORD = Regex("""[\s\u00A0][.!?]$""")
        private val ORDINAL_LANGUAGES = setOf("de", "pl")
        private val LIST_NUMBER = Regex("""^\d+\.$""")
        private val OPENING_PUNCTUATION = Regex("""^[^\p{L}\p{N}]+""")
        private val JOINED_START = Regex("""^.*['’/]""")
        private val INITIAL = Regex("""^\p{Lu}\.$""")
        private val SPACES = Regex("""[\s\u00A0\uFEFF]+""")

        private fun localeOf(lang: String?): Locale =
            LanguageTags.parse(lang)?.let(Locale::forLanguageTag) ?: Locale.ROOT

        internal fun isSpace(c: Char) = c.isWhitespace() || c == '\u00A0' || c == '\uFEFF'

        internal fun trim(text: String, range: IntRange): IntRange {
            var start = range.first
            var end = range.last + 1
            while (start < end && isSpace(text[start])) start++
            while (end > start && isSpace(text[end - 1])) end--
            return start until end
        }
    }
}
