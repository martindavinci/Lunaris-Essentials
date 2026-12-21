package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import java.nio.charset.Charset
import org.junit.Test

class PlainTextTest {

    @Test fun firstLineWithWords_upTo60Chars() {
        assertThat(PasteTitle.of("\n  \n## Capitolo 13, tradotto\nTesto.", "Senza titolo")).isEqualTo("Capitolo 13, tradotto")
        val long = "Una riga molto lunga che continua ben oltre i sessanta caratteri ammessi per un titolo"
        val title = PasteTitle.of(long, "x")
        assertThat(title.length).isAtMost(60)
        assertThat(long).startsWith(title)
        assertThat(long[title.length]).isEqualTo(' ')
        assertThat(PasteTitle.of("*** --- ***", "Senza titolo")).isEqualTo("Senza titolo")
    }

    @Test fun quotesAroundTheTitle_areDropped() {
        assertThat(PasteTitle.of("\"Il ritorno al paese di mare, capitolo 7", "Senza titolo")).isEqualTo("Il ritorno al paese di mare, capitolo 7")
        assertThat(PasteTitle.of("«Una lettera mai spedita a nessuno»\nTesto.", "Senza titolo")).isEqualTo("Una lettera mai spedita a nessuno")
    }

    @Test fun markdown_isRecognisedBySureSigns() {
        assertThat(PasteTitle.looksLikeMarkdown("# Titolo\nTesto")).isTrue()
        assertThat(PasteTitle.looksLikeMarkdown("Vedi [[Nota]] qui")).isTrue()
        assertThat(PasteTitle.looksLikeMarkdown("- Ciao, disse.\n- Ciao.")).isFalse()
        assertThat(PasteTitle.looksLikeMarkdown("Un testo normale.\nCon due righe.")).isFalse()
    }

    @Test fun hardWrappedLines_joinIntoParagraph() {
        val paragraphs = PlainParagraphs.of("Prima riga\nche continua.\n\nSecondo paragrafo.\r\n\r\n\r\nTerzo.")
        assertThat(paragraphs).containsExactly("Prima riga che continua.", "Secondo paragrafo.", "Terzo.").inOrder()
    }

    @Test fun utf8_withAndWithoutBom() {
        val text = "Perché così"
        assertThat(TextDecoder.decode(text.toByteArray(Charsets.UTF_8))).isEqualTo(text)
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertThat(TextDecoder.decode(bom + text.toByteArray(Charsets.UTF_8))).isEqualTo(text)
    }

    @Test fun utf16Bom_isRead() {
        val text = "Ciao"
        assertThat(TextDecoder.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
            .isEqualTo(text)
    }

    @Test fun windowsBytes_fallBackTo1252() {
        val text = "Perché “così”"
        assertThat(TextDecoder.decode(text.toByteArray(Charset.forName("windows-1252")))).isEqualTo(text)
    }
}
