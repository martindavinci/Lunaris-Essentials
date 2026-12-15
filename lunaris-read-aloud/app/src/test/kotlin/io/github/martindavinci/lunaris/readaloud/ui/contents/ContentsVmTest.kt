package io.github.martindavinci.lunaris.readaloud.ui.contents

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.ui.ScreenTestBase
import kotlinx.coroutines.runBlocking
import org.junit.Test

class ContentsVmTest : ScreenTestBase() {
    private fun vm() = keep(ContentsVm(store, controls))

    @Test fun sections_markTheOneBeingRead() {
        reading(Place(1, 0, 0))
        val sections = vm().state.value.sections
        assertThat(sections.map { it.title }).containsExactly("Capitolo 1", "Capitolo 2").inOrder()
        assertThat(sections.map { it.current }).containsExactly(false, true).inOrder()
    }

    @Test fun section_goesThroughTheTapRule() {
        reading()
        vm().onAction(ContentsAction.Go(Place(1, 0, 0)))
        assertThat(controls.tapped).containsExactly(Place(1, 0, 0))
    }

    @Test fun bookmark_removeWithUndo() = runBlocking<Unit> {
        val id = reading(Place(0, 0, 0))
        val vm = vm()
        vm.onAction(ContentsAction.Mark)
        val mark = vm.state.value.bookmarks.single()
        assertThat(mark.text).isEqualTo("A1.")
        vm.onAction(ContentsAction.Remove(mark))
        assertThat(vm.state.value.bookmarks).isEmpty()
        assertThat(vm.state.value.undo).isEqualTo(mark)
        vm.onAction(ContentsAction.Undo)
        assertThat(vm.state.value.bookmarks).containsExactly(mark)
        assertThat(store.bookmarks(id)).containsExactly(mark)
        assertThat(vm.state.value.undo).isNull()
    }
}
