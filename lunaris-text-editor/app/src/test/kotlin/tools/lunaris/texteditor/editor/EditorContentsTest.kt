package tools.lunaris.texteditor.editor

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EditorContentsTest {

    private val contents = EditorContents(capacity = 2)

    @Test
    fun sameTabAndText_keepsTheUndoHistory() {
        contents.contentFor("a", "one").insert(0, 3, " two")
        contents.contentFor("b", "other")

        val back = contents.contentFor("a", "one two")
        assertThat(back.canUndo()).isTrue()
        back.undo()
        assertThat(back.toString()).isEqualTo("one")
    }

    @Test
    fun tabsWithTheSameText_haveSeparateHistories() {
        contents.contentFor("a", "").insert(0, 0, "x")
        assertThat(contents.contentFor("b", "x").canUndo()).isFalse()
    }

    @Test
    fun textChangedOutsideTheEditor_startsANewHistory() {
        contents.contentFor("a", "one").insert(0, 3, " two")

        val reloaded = contents.contentFor("a", "from disk")
        assertThat(reloaded.toString()).isEqualTo("from disk")
        assertThat(reloaded.canUndo()).isFalse()
    }

    @Test
    fun closedTabs_areForgotten() {
        val a = contents.contentFor("a", "one")
        val b = contents.contentFor("b", "two")
        contents.retain(setOf("b"))
        assertThat(contents.contentFor("b", "two")).isSameInstanceAs(b)
        assertThat(contents.contentFor("a", "one")).isNotSameInstanceAs(a)
    }

    @Test
    fun overCapacity_dropsTheLeastRecentlyShownTab() {
        val a = contents.contentFor("a", "one")
        val b = contents.contentFor("b", "two")
        contents.contentFor("a", "one")
        contents.contentFor("c", "three")
        assertThat(contents.contentFor("a", "one")).isSameInstanceAs(a)
        assertThat(contents.contentFor("b", "two")).isNotSameInstanceAs(b)
    }
}
