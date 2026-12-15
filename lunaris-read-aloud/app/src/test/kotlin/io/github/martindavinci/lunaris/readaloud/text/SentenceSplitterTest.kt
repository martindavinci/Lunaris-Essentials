package io.github.martindavinci.lunaris.readaloud.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SentenceSplitterTest {
    private val splitter = SentenceSplitter(IcuBreaker)

    private fun parts(text: String, lang: String? = "it") = splitter.split(text, lang).map { text.substring(it) }

    @Test fun limit_is500() {
        assertThat(SentenceSplitter.MAX_SENTENCE).isEqualTo(500)
    }

    @Test fun plainSentences_withoutSurroundingSpaces() {
        assertThat(parts("Una frase. Due frasi? Tre!  ")).containsExactly("Una frase.", "Due frasi?", "Tre!").inOrder()
    }

    @Test fun commonAbbreviations_doNotEndASentence() {
        assertThat(parts("Si usa es. questo. Poi basta.")).containsExactly("Si usa es. questo.", "Poi basta.").inOrder()
        assertThat(parts("Il dott. Rossi parla.")).containsExactly("Il dott. Rossi parla.")
        assertThat(parts("Use e.g. this.", "en")).containsExactly("Use e.g. this.")
        assertThat(parts("Per es. Roma. Fine.")).containsExactly("Per es. Roma.", "Fine.").inOrder()
        assertThat(parts("Ask Mr. Smith, i.e. Bob. Done.", "en"))
            .containsExactly("Ask Mr. Smith, i.e. Bob.", "Done.").inOrder()
    }

    @Test fun abbreviations_inAParenthesis_andWithARegion() {
        assertThat(parts("Vedi (es. Roma) qui.", "it-IT")).containsExactly("Vedi (es. Roma) qui.")
        assertThat(parts("La sig. Bianchi legge.", "it-IT")).containsExactly("La sig. Bianchi legge.")
    }

    @Test fun elidedAbbreviation_doesNotEndASentence() {
        assertThat(parts("L'ing. Rossi arriva. L'avv. Bianchi no."))
            .containsExactly("L'ing. Rossi arriva.", "L'avv. Bianchi no.").inOrder()
        assertThat(parts("Chiedi dell’avv. Bianchi subito.")).containsExactly("Chiedi dell’avv. Bianchi subito.")
        assertThat(parts("Scrive (l'ing. Rossi) qui.")).containsExactly("Scrive (l'ing. Rossi) qui.")
    }

    @Test fun abbreviationAfterASlash_doesNotEndASentence() {
        assertThat(parts("La Dott.ssa/Dott. Rossi legge. Fine."))
            .containsExactly("La Dott.ssa/Dott. Rossi legge.", "Fine.").inOrder()
    }

    @Test fun elidedWordThatIsNotAnAbbreviation_endsASentence() {
        assertThat(parts("Parla dell'arte. Poi basta.")).containsExactly("Parla dell'arte.", "Poi basta.").inOrder()
        assertThat(parts("I know it's. Then done.", "en")).containsExactly("I know it's.", "Then done.").inOrder()
    }

    @Test fun innerDotAbbreviations_doNotEndASentence() {
        assertThat(parts("Alcuni, p.es. Roma, vanno. Fine.")).containsExactly("Alcuni, p.es. Roma, vanno.", "Fine.").inOrder()
    }

    @Test fun abbreviationOfAnotherLanguage_stillEndsASentence() {
        assertThat(parts("He plays the games es. Then he left.", "en")).hasSize(2)
    }

    @Test fun initialsAndListNumbers_doNotEndASentence() {
        assertThat(parts("Di J. R. Tolkien. Fine.")).containsExactly("Di J. R. Tolkien.", "Fine.").inOrder()
        assertThat(parts("1. Primo punto. Poi.")).containsExactly("1. Primo punto.", "Poi.").inOrder()
    }

    @Test fun decimals_doNotEndASentence() {
        assertThat(parts("La v0.12 costa 3.5 euro. Fine.")).containsExactly("La v0.12 costa 3.5 euro.", "Fine.").inOrder()
    }

    @Test fun dotOpeningTheNextWord_doesNotEndASentence() {
        assertThat(parts("Passa a .NET ora. Poi basta.")).containsExactly("Passa a .NET ora.", "Poi basta.").inOrder()
    }

    @Test fun germanAndFrenchAbbreviations_stayOneSentence() {
        assertThat(parts("Das ist z. B. Berlin. Ende.", "de")).containsExactly("Das ist z. B. Berlin.", "Ende.").inOrder()
        assertThat(parts("Am 3. Oktober kommt er. Ende.", "de"))
            .containsExactly("Am 3. Oktober kommt er.", "Ende.").inOrder()
        assertThat(parts("Une ville, p. ex. Paris, brille. Fin.", "fr"))
            .containsExactly("Une ville, p. ex. Paris, brille.", "Fin.").inOrder()
    }

    @Test fun hugeUnpunctuatedSentence_isCutAtSpaces() {
        val text = "parola ".repeat(2000)
        val pieces = parts(text)
        assertThat(pieces.all { it.length <= 500 }).isTrue()
        assertThat(pieces.size).isGreaterThan(1)
        assertThat(pieces.joinToString(" ")).isEqualTo(text.trim())
    }

    @Test fun longSentence_cutsAtSemicolonFirst() {
        val head = "a".repeat(10) + " " + "parola ".repeat(58).trim() + ";"
        val text = head + " " + "parola ".repeat(5).trim() + ", " + "parola ".repeat(40).trim() + "."
        assertThat(head.length).isLessThan(500)
        val pieces = parts(text)
        assertThat(pieces.first()).endsWith(";")
        assertThat(pieces.joinToString(" ")).isEqualTo(text)
    }

    @Test fun longSentence_withACommaOnly_cutsAtTheComma() {
        val text = "parola ".repeat(50).trim() + ", " + "parola ".repeat(60).trim() + "."
        assertThat(parts(text).first()).endsWith(",")
    }

    @Test fun cjk_cutsAtIdeographicComma() {
        val text = ("あ".repeat(49) + "、").repeat(12)
        val pieces = parts(text, "ja")
        assertThat(pieces.all { it.length <= 500 }).isTrue()
        assertThat(pieces.first()).endsWith("、")
        assertThat(pieces.joinToString("")).isEqualTo(text)
    }

    @Test fun neverCutsSurrogatePair() {
        val text = "a" + "😀".repeat(1000)
        val pieces = parts(text)
        assertThat(pieces.all { it.length <= 500 }).isTrue()
        assertThat(pieces.joinToString("")).isEqualTo(text)
        assertThat(pieces.none { it.first().isLowSurrogate() }).isTrue()
    }

    @Test fun emptyText_hasNoSentences() {
        assertThat(parts("")).isEmpty()
        assertThat(parts("  \n ")).isEmpty()
    }

    @Test fun badLanguageTag_doesNotFail() {
        assertThat(parts("Una. Due.", "non valida!")).containsExactly("Una.", "Due.").inOrder()
        assertThat(parts("Una. Due.", null)).containsExactly("Una.", "Due.").inOrder()
    }
}
