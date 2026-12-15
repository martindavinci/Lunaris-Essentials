package io.github.martindavinci.lunaris.readaloud.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TextCleanerTest {
    private fun clean(text: String) = TextCleaner.clean(text)

    @Test fun falseHost_keepsTheWords() {
        assertThat(clean("Va bene.noi andiamo.")).isEqualTo("Va bene.noi andiamo.")
    }

    @Test fun emojiBeforeAFullStop_goes_theStopStays() {
        assertThat(clean("Fatto 🎉.")).isEqualTo("Fatto.")
        assertThat(clean("1️⃣ Primo")).isEqualTo("Primo")
    }

    @Test fun webAddresses_areNotRead() {
        assertThat(clean("Vedi https://example.com/a?b=1 per i dettagli.")).isEqualTo("Vedi per i dettagli.")
        assertThat(clean("Vai su www.example.org oggi.")).isEqualTo("Vai su oggi.")
        assertThat(clean("Vedi (https://x.org) qui.")).isEqualTo("Vedi qui.")
    }

    @Test fun invisibleCharacters_go() {
        assertThat(clean("co­me ﻿stai​?")).isEqualTo("come stai?")
    }

    @Test fun spaces_includingNoBreak_collapse() {
        assertThat(clean("  a  b \n c  ")).isEqualTo("a b c")
    }

    @Test fun textWithoutWords_isEmpty() {
        assertThat(clean("😀 😀")).isEmpty()
    }
}
