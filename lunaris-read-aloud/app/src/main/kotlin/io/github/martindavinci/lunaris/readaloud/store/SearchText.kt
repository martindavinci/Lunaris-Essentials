package io.github.martindavinci.lunaris.readaloud.store

import java.text.Normalizer
import java.util.Locale

/** Text as search compares it: without accents and case, so "porto" finds "portò". */
object SearchText {
    private val marks = Regex("""\p{Mn}+""")

    fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT)

    /** A LIKE pattern that finds [query] anywhere, with its own % and _ taken literally. */
    fun pattern(query: String): String =
        "%" + fold(query.trim()).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
}
