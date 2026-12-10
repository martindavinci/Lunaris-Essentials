package tools.lunaris.texteditor.editor

import android.text.InputType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tools.lunaris.texteditor.settings.Suggestions

class KeyboardInputTest {
    private fun has(type: Int, flag: Int) = type and flag == flag

    @Test fun suggestionsOn_noCaps() {
        val t = KeyboardInput.inputType(Suggestions.ON, autoCaps = false)
        assertThat(has(t, InputType.TYPE_TEXT_FLAG_MULTI_LINE)).isTrue()
        assertThat(has(t, InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)).isFalse()
        assertThat(has(t, InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)).isFalse()
    }

    @Test fun suggestionsOff_withCaps() {
        val t = KeyboardInput.inputType(Suggestions.OFF, autoCaps = true)
        assertThat(has(t, InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)).isTrue()
        assertThat(has(t, InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)).isTrue()
    }

    @Test fun suggestionsOffAggressive_usesVisiblePasswordVariation() {
        val t = KeyboardInput.inputType(Suggestions.OFF_AGGRESSIVE, autoCaps = false)
        assertThat(t and InputType.TYPE_MASK_VARIATION).isEqualTo(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        assertThat(has(t, InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)).isTrue()
    }
}
