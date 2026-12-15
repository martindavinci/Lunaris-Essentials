package io.github.martindavinci.lunaris.readaloud.player

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import org.junit.Test

class NavigatorTest {
    private val book = Books.two
    private val nav = Navigator(book, codeWord = "codice")

    @Test fun nextSentence_crossesBlocksAndSections() {
        assertThat(nav.next(Place(0, 0, 0), Step.SENTENCE)).isEqualTo(Place(0, 0, 1))
        assertThat(nav.next(Place(0, 0, 1), Step.SENTENCE)).isEqualTo(Place(0, 1, 0))
        assertThat(nav.next(Place(0, 1, 0), Step.SENTENCE)).isEqualTo(Place(1, 0, 0))
        assertThat(nav.next(Place(1, 0, 1), Step.SENTENCE)).isNull()
    }

    @Test fun nextBlockAndSection() {
        assertThat(nav.next(Place(0, 0, 1), Step.BLOCK)).isEqualTo(Place(0, 1, 0))
        assertThat(nav.next(Place(0, 0, 1), Step.SECTION)).isEqualTo(Place(1, 0, 0))
    }

    @Test fun previous_goesToTheStartFirst() {
        assertThat(nav.previous(Place(0, 0, 1), Step.SENTENCE)).isEqualTo(Place(0, 0, 0))
        assertThat(nav.previous(Place(1, 0, 1), Step.SECTION)).isEqualTo(Place(1, 0, 0))
        assertThat(nav.previous(Place(1, 0, 0), Step.SECTION)).isEqualTo(Place(0, 0, 0))
        assertThat(nav.previous(Place(0, 0, 0), Step.SENTENCE)).isNull()
    }

    @Test fun text_ofASentence() {
        assertThat(nav.text(Place(0, 0, 1))).isEqualTo("A2.")
    }

    @Test fun emptyBlocksAndSections_areSkipped() {
        val sparse = Book(listOf(emptyList(), listOf(Books.block("C1.")), emptyList()), complete = true)
        val n = Navigator(sparse, "codice")
        assertThat(n.first()).isEqualTo(Place(1, 0, 0))
        assertThat(n.next(Place(1, 0, 0), Step.SENTENCE)).isNull()
    }

    @Test fun codeBlock_isOneUnitSpokenAsTheShortWord() {
        val withCode = Book(listOf(listOf(Books.block("Prima."), Books.block("val x = 1", BlockKind.CODE))), true)
        val n = Navigator(withCode, "codice")
        val code = n.next(Place(0, 0, 0), Step.SENTENCE)!!
        assertThat(code).isEqualTo(Place(0, 1, 0))
        assertThat(n.text(code)).isEqualTo("codice")
    }

    @Test fun nearest_fixesAPlaceThatNoLongerExists() {
        assertThat(nav.nearest(Place(0, 0, 9))).isEqualTo(Place(0, 0, 1))
        assertThat(nav.nearest(Place(7, 0, 0))).isEqualTo(Place(1, 0, 1))
        assertThat(nav.nearest(null)).isEqualTo(Place(0, 0, 0))
    }

    @Test fun progress_runsFromZeroToOne() {
        assertThat(nav.progress(Place(0, 0, 0))).isEqualTo(0f)
        assertThat(nav.progress(Place(1, 0, 1))).isEqualTo(1f)
        assertThat(nav.progress(Place(0, 1, 0))).isEqualTo(0.5f)
    }

    @Test fun lastOfSection() {
        assertThat(nav.isLastOfSection(Place(0, 1, 0))).isTrue()
        assertThat(nav.isLastOfSection(Place(0, 0, 1))).isFalse()
    }
}
