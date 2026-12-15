package io.github.martindavinci.lunaris.readaloud.text

/**
 * The language of a text that does not say its own (a paste, a plain file), or null when unsure: then the
 * person is asked. Japanese, Korean and Chinese by their script; the other app languages by how many of
 * their most common little words the text uses. Only a clear winner counts.
 */
object LanguageGuess {
    private const val MIN_HITS = 3
    private const val LEAD = 1.5
    private const val SCRIPT_SHARE = 0.3
    private val word = Regex("""\p{L}+""")

    private val common: Map<String, Set<String>> = mapOf(
        "it" to setOf(
            "il", "lo", "gli", "che", "di", "non", "per", "è", "del", "della", "nel", "con", "sono", "ma", "anche", "una", "un",
            "alla", "più", "le", "la", "e", "i", "era", "erano", "dalla", "quando", "ancora", "questo", "questa", "si", "ha",
        ),
        "en" to setOf("the", "and", "of", "to", "is", "that", "it", "was", "with", "for", "you", "he", "she", "this", "not", "are", "but", "have", "her", "at"),
        "de" to setOf("der", "die", "das", "und", "ist", "nicht", "ein", "eine", "ich", "zu", "den", "mit", "sich", "auf", "auch", "dem", "von", "ihr", "bei", "als"),
        "es" to setOf("el", "los", "las", "que", "y", "en", "del", "se", "por", "con", "es", "para", "su", "lo", "una", "le", "la", "cada", "después", "al"),
        "fr" to setOf("le", "les", "des", "et", "est", "une", "du", "qui", "ne", "pas", "il", "elle", "dans", "pour", "au", "avec", "la", "lui", "à", "chaque"),
        "pt" to setOf("o", "os", "as", "do", "da", "em", "um", "uma", "não", "com", "é", "no", "na", "lhe", "que", "a", "cada", "depois", "dos", "das"),
        "nl" to setOf("de", "het", "een", "en", "van", "is", "dat", "niet", "op", "te", "ik", "zijn", "met", "voor", "er", "maar", "ook", "bij", "haar", "na"),
        "pl" to setOf("i", "w", "nie", "się", "na", "że", "to", "jest", "z", "do", "jak", "ale", "o", "co", "tak", "po", "już", "jej", "przy", "tuż"),
    )

    fun of(text: String): String? = byScript(text) ?: byWords(text)

    private fun byScript(text: String): String? {
        var kana = 0
        var hangul = 0
        var han = 0
        var letters = 0
        text.codePoints().forEach { c ->
            if (!Character.isLetter(c)) return@forEach
            letters++
            when (Character.UnicodeScript.of(c)) {
                Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA -> kana++
                Character.UnicodeScript.HANGUL -> hangul++
                Character.UnicodeScript.HAN -> han++
                else -> Unit
            }
        }
        if (letters == 0) return null
        return when {
            (hangul.toDouble() / letters) > SCRIPT_SHARE -> "ko"
            kana > 0 && ((kana + han).toDouble() / letters) > SCRIPT_SHARE -> "ja"
            (han.toDouble() / letters) > SCRIPT_SHARE -> "zh"
            else -> null
        }
    }

    private fun byWords(text: String): String? {
        val words = word.findAll(text.lowercase()).map { it.value }.toList()
        val scores = common.mapValues { (_, set) -> words.count { it in set } }.entries.sortedByDescending { it.value }
        val best = scores.first()
        val second = scores.getOrNull(1)?.value ?: 0
        return best.key.takeIf { best.value >= MIN_HITS && best.value >= second * LEAD }
    }
}
