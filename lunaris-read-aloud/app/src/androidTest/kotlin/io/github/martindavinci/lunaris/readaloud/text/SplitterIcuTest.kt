package io.github.martindavinci.lunaris.readaloud.text

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

/** The JVM tests use icu4j; this runs the hardest cases on the phone's own ICU, which changes with Android. */
@RunWith(AndroidJUnit4::class)
class SplitterIcuTest {
    private val splitter = SentenceSplitter(AndroidSentenceBreaker)

    private fun parts(text: String, lang: String?) = splitter.split(text, lang).map { text.substring(it) }

    @Test fun hardCases_matchTheJvmTable() {
        assertThat(parts("Il dott. Rossi parla. Fine.", "it")).containsExactly("Il dott. Rossi parla.", "Fine.").inOrder()
        assertThat(parts("Passa a .NET ora. Poi basta.", "it")).containsExactly("Passa a .NET ora.", "Poi basta.").inOrder()
        assertThat(parts("Das ist z. B. Berlin. Ende.", "de")).containsExactly("Das ist z. B. Berlin.", "Ende.").inOrder()
        assertThat(parts("Di J. R. Tolkien. Fine.", "it")).containsExactly("Di J. R. Tolkien.", "Fine.").inOrder()
        assertThat(parts("La v0.12 costa 3.5 euro. Fine.", "it")).containsExactly("La v0.12 costa 3.5 euro.", "Fine.").inOrder()
    }

    @Test fun cleaner_regexesCompileOnAndroid() {
        assertThat(TextCleaner.clean("Fatto \uD83C\uDF89 su https://x.org.")).isEqualTo("Fatto su.")
    }
}
