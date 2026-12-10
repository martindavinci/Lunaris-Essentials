package tools.lunaris.texteditor.edit

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChangedSpanTest {

    private fun apply(old: String, span: ChangedSpan) =
        old.replaceRange(span.start, span.oldEnd, span.replacement)

    @Test fun `identical texts have no span`() {
        assertThat(ChangedSpan.between("abc", "abc")).isNull()
    }

    @Test fun `single replacement covers only the changed part`() {
        val span = ChangedSpan.between("foo bar baz", "foo qux baz")!!
        assertThat(span).isEqualTo(ChangedSpan(4, 7, "qux"))
    }

    @Test fun `several replacements share one span from first to last change`() {
        val old = "a x b x c"
        val new = "a yy b yy c"
        val span = ChangedSpan.between(old, new)!!
        assertThat(span.start).isEqualTo(2)
        assertThat(apply(old, span)).isEqualTo(new)
    }

    @Test fun `insertion and deletion`() {
        assertThat(ChangedSpan.between("ab", "aXb")).isEqualTo(ChangedSpan(1, 1, "X"))
        assertThat(ChangedSpan.between("aXb", "ab")).isEqualTo(ChangedSpan(1, 2, ""))
    }

    @Test fun `prefix and suffix never overlap on repeated characters`() {
        val span = ChangedSpan.between("aaa", "aaaa")!!
        assertThat(apply("aaa", span)).isEqualTo("aaaa")
        val shrink = ChangedSpan.between("aaaa", "aa")!!
        assertThat(apply("aaaa", shrink)).isEqualTo("aa")
    }

    @Test fun `whole text replaced`() {
        assertThat(ChangedSpan.between("abc", "xyz")).isEqualTo(ChangedSpan(0, 3, "xyz"))
        assertThat(ChangedSpan.between("", "new")).isEqualTo(ChangedSpan(0, 0, "new"))
    }
}
