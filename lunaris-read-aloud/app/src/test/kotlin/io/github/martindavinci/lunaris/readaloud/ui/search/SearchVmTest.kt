package io.github.martindavinci.lunaris.readaloud.ui.search

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.ui.ScreenTestBase
import org.junit.Test

class SearchVmTest : ScreenTestBase() {
    private fun vm() = keep(SearchVm(store, controls))

    @Test fun results_carryChapterAndMatch() {
        reading()
        val vm = vm()
        vm.onAction(SearchAction.Query("b2"))
        val hit = vm.state.value.results.single()
        assertThat(hit.place).isEqualTo(Place(1, 0, 1))
        assertThat(hit.chapter).isEqualTo("Capitolo 2")
        assertThat(hit.snippet.substring(hit.match)).isEqualTo("B2")
        assertThat(vm.state.value.chapters).isEqualTo(1)
    }

    @Test fun blankQuery_findsNothing() {
        reading()
        val vm = vm()
        vm.onAction(SearchAction.Query("  "))
        assertThat(vm.state.value.results).isEmpty()
    }

    @Test fun searchResult_tapFollowsTapRule() {
        reading()
        val vm = vm()
        vm.onAction(SearchAction.Query("a3"))
        vm.onAction(SearchAction.Open(vm.state.value.results.single().place))
        assertThat(controls.tapped).containsExactly(Place(0, 1, 0))
    }
}
