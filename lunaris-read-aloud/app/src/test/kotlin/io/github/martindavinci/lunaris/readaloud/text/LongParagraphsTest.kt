package io.github.martindavinci.lunaris.readaloud.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LongParagraphsTest {

    @Test fun under1200_staysWhole() {
        val text = "Una frase breve. ".repeat(60).trim()
        assertThat(text.length).isLessThan(1200)
        assertThat(LongParagraphs.cut(text)).containsExactly(text)
    }

    @Test fun hugeParagraph_roundTrips() {
        val text = (1..3000).joinToString(" ") { "Frase numero $it." }
        assertThat(text.length).isAtLeast(50_000)
        val pieces = LongParagraphs.cut(text)
        assertThat(pieces.size).isGreaterThan(1)
        assertThat(pieces.dropLast(1).all { it.length >= LongParagraphs.PIECE }).isTrue()
        assertThat(pieces.joinToString(" ")).isEqualTo(text)
    }

    @Test fun lastShortPiece_joinsThePreviousOne() {
        val text = (1..80).joinToString(" ") { "Frase numero $it." }
        val pieces = LongParagraphs.cut(text)
        assertThat(pieces.last().length).isAtLeast(LongParagraphs.PIECE / 2)
    }

    @Test fun noSentenceEnd_staysWhole() {
        val text = "parola ".repeat(400).trim()
        assertThat(LongParagraphs.cut(text)).containsExactly(text)
    }

    @Test fun abbreviation_isNotACut() {
        val text = "Mr. Smith " + "parla ancora a lungo. ".repeat(80).trim()
        assertThat(LongParagraphs.cut(text).none { it.endsWith("Mr.") }).isTrue()
    }
}
