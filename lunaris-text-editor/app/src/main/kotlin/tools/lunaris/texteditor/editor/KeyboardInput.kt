package tools.lunaris.texteditor.editor

import android.text.InputType
import tools.lunaris.texteditor.settings.Suggestions

/** Keyboard input type for the editor from the Suggestions and Auto-capitalize settings. */
object KeyboardInput {
    fun inputType(suggestions: Suggestions, autoCaps: Boolean): Int {
        var type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        if (autoCaps) type = type or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        when (suggestions) {
            Suggestions.ON -> Unit
            Suggestions.OFF -> type = type or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            // Many keyboards ignore NO_SUGGESTIONS; the visible-password variation they respect.
            Suggestions.OFF_AGGRESSIVE -> type = type or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        }
        return type
    }
}
