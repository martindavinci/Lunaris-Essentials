package io.github.martindavinci.lunaris.readaloud.store

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchTextTest {
    @Test fun fold_ignoresAccentsAndCase() {
        assertThat(SearchText.fold("Portò")).isEqualTo("porto")
        assertThat(SearchText.fold("ÉCOLE")).isEqualTo("ecole")
        assertThat(SearchText.fold("Straße")).isEqualTo("straße")
    }

    @Test fun fold_keepsTheLength_ofPlainText() {
        assertThat(SearchText.fold("Ciao a tutti")).hasLength("Ciao a tutti".length)
    }
}
