package io.github.martindavinci.lunaris.readaloud.text

import com.ibm.icu.text.BreakIterator
import java.util.Locale

/** The same ICU sentence rules as android.icu on the phone, for JVM tests. */
object IcuBreaker : SentenceBreaker {
    override fun boundaries(text: String, locale: Locale): List<IntRange> {
        val iterator = BreakIterator.getSentenceInstance(locale)
        iterator.setText(text)
        val spans = mutableListOf<IntRange>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            spans += start until end
            start = end
            end = iterator.next()
        }
        return spans
    }
}
