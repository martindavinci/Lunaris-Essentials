package io.github.martindavinci.lunaris.readaloud.text

import java.util.Locale

/** Where the sentences of a text start and end, by the ICU rules of a language. */
fun interface SentenceBreaker {
    fun boundaries(text: String, locale: Locale): List<IntRange>
}

/** The phone's own ICU. JVM tests use icu4j, which follows the same rules. */
object AndroidSentenceBreaker : SentenceBreaker {
    override fun boundaries(text: String, locale: Locale): List<IntRange> {
        val iterator = android.icu.text.BreakIterator.getSentenceInstance(locale)
        iterator.setText(text)
        val spans = mutableListOf<IntRange>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != android.icu.text.BreakIterator.DONE) {
            spans += start until end
            start = end
            end = iterator.next()
        }
        return spans
    }
}
