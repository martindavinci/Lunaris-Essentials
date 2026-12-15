package io.github.martindavinci.lunaris.readaloud.text

import java.util.Locale

/**
 * Reads a language tag however documents spell it ("ita", "it_IT", "IT-it", "en-GB", "Italian", "en,it",
 * "(it)") as `language` or `language-REGION`. Null when it names no language.
 */
object LanguageTags {
    private val otherSpellings = mapOf(
        "ar" to "ara arabic arabo", "bg" to "bul bulgarian", "ca" to "cat catalan català catalano",
        "cs" to "ces cze czech čeština cestina ceco cz", "da" to "dan danish dansk danese dk",
        "de" to "deu ger german deutsch tedesco allemand alemán aleman",
        "el" to "ell gre greek greco grec griego griechisch gr",
        "en" to "eng english inglese anglais inglés ingles englisch gb",
        "es" to "spa spanish español espanol castellano spagnolo espagnol spanisch",
        "fi" to "fin finnish suomi finlandese",
        "fr" to "fra fre french français francais francese französisch franzosisch francés frances",
        "he" to "heb iw hebrew ebraico", "hu" to "hun hungarian magyar ungherese",
        "it" to "ita italian italiano italien italienisch italienne italiana",
        "ja" to "jpn japanese giapponese japonais japonés japanisch jp", "ko" to "kor korean coreano coréen koreanisch kr",
        "nb" to "nob nor no nn nno norwegian norsk norvegese", "nl" to "nld dut dutch nederlands olandese flemish",
        "pl" to "pol polish polski polacco", "pt" to "por portuguese português portugues portoghese",
        "ro" to "ron rum romanian română rumeno", "ru" to "rus russian russo russe ruso russisch",
        "sv" to "swe swedish svenska svedese", "tr" to "tur turkish türkçe turco", "uk" to "ukr ukrainian ucraino ua",
        "zh" to "zho chi cmn yue chinese cinese chinois chino chinesisch mandarin cantonese cn",
    ).flatMap { (language, words) -> words.split(' ').map { it to language } }.toMap()

    private val noLanguage = setOf("und", "mul", "zxx", "mis")
    private val beforeTag = Regex("""^[\s("'\[{«“‘]+""")
    private val afterTag = Regex("""[,;\s.@/|)"'\]}»”’]""")
    private val separator = Regex("""[-_]""")
    private val region = Regex("""^(?:[a-zA-Z]{2}|\d{3})$""")
    private val regionSpellings = mapOf("UK" to "GB")
    private val regionsOfSubtags = listOf("yue" to "HK", "cantonese" to "HK", "hant" to "TW", "hans" to "CN")

    fun parse(tag: String?): String? {
        val parts = (tag ?: "").replace(beforeTag, "").split(afterTag).first().split(separator)
        val primary = parts.first().lowercase(Locale.ROOT)
        if (primary.isEmpty() || primary in noLanguage) return null
        val language = otherSpellings[primary] ?: primary
        val rest = parts.drop(1)
        // A single letter opens an extension: nothing after it describes the language.
        val extension = rest.indexOfFirst { it.length == 1 }
        val subtags = if (extension == -1) rest else rest.take(extension)
        val regionCode = subtags.firstOrNull { region.matches(it) }?.uppercase(Locale.ROOT)
            ?.let { regionSpellings[it] ?: it }
            ?: (listOf(primary) + subtags).map { it.lowercase(Locale.ROOT) }
                .firstNotNullOfOrNull { name -> regionsOfSubtags.firstOrNull { it.first == name }?.second }
        return if (regionCode != null) "$language-$regionCode" else language
    }

    /** The language alone, without its region. */
    fun primary(tag: String?): String? = parse(tag)?.substringBefore('-')
}
