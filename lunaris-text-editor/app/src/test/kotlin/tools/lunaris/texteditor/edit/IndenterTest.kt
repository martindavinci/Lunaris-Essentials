package tools.lunaris.texteditor.edit

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IndenterTest {
    @Test fun increase_addsUnitToEachSelectedLine() {
        assertThat(Indenter.increase("a\nb\nc", selStart = 0, selEnd = 3, unit = "  ").text).isEqualTo("  a\n  b\nc")
    }
    @Test fun decrease_removesLeadingUnit() {
        assertThat(Indenter.decrease("    a\n  b\nc", selStart = 0, selEnd = 7, unit = "  ").text).isEqualTo("  a\nb\nc")
    }
    @Test fun decrease_noLeadingWhitespace_noChange() {
        assertThat(Indenter.decrease("a", 0, 1, "  ").text).isEqualTo("a")
    }
    @Test fun increase_cursorOnly_indentsCurrentLine() {
        assertThat(Indenter.increase("a\nb\nc", selStart = 2, selEnd = 2, unit = "  ").text).isEqualTo("a\n  b\nc")
    }

    @Test fun selectionEndingAtLineStart_leavesThatLineAlone() {
        assertThat(Indenter.increase("a\nb\n", selStart = 0, selEnd = 4, unit = "\t").text).isEqualTo("\ta\n\tb\n")
    }
    @Test fun rangeSelection_coversTheIndentedLines() {
        val r = Indenter.increase("a\nb\nc", selStart = 0, selEnd = 3, unit = "  ")
        assertThat(r.selStart).isEqualTo(0)
        assertThat(r.selEnd).isEqualTo(7)
    }
    @Test fun caret_followsItsText() {
        val r = Indenter.increase("a\nbc", selStart = 3, selEnd = 3, unit = "  ")
        assertThat(r.selStart to r.selEnd).isEqualTo(5 to 5)
        val d = Indenter.decrease("a\n  bc", selStart = 3, selEnd = 3, unit = "  ")
        assertThat(d.selStart to d.selEnd).isEqualTo(2 to 2)
    }
}
