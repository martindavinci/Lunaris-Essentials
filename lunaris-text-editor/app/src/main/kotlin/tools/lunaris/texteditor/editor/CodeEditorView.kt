package tools.lunaris.texteditor.editor

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.LayoutStateChangeEvent
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.langs.textmate.TextMateColorScheme
import io.github.rosemoe.sora.langs.textmate.TextMateLanguage
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.widget.CodeEditor
import tools.lunaris.texteditor.syntax.TextMateBootstrap
import tools.lunaris.texteditor.ui.keepHolderVisibleToAccessibility

/**
 * Above this many characters, TextMate highlighting is dropped (plain text). Grammar tokenizing a
 * very large buffer stalls the UI; the editor stays responsive without colors. ~500k chars covers
 * normal source files with plenty of headroom.
 */
private const val LARGE_FILE_CHARS = 500_000

@Composable
fun CodeEditorView(
    text: String,
    /** Identifies the document shown: a new one always reloads, even with the same text. */
    documentKey: String,
    /** The buffer to show for a document key and its text; it carries the undo history. */
    contentFor: (String, String) -> Content,
    onTextChange: (String) -> Unit,
    scopeName: String?,
    themeId: String,
    controller: CodeEditorController,
    wordWrap: Boolean,
    readOnly: Boolean,
    lineNumbers: Boolean,
    fontSizeSp: Float,
    lineSpacingExtra: Int,
    monospace: Boolean,
    modifier: Modifier = Modifier,
    gotoLine: Int? = null,
    onGotoConsumed: () -> Unit = {},
    gotoOffset: Int? = null,
    onGotoOffsetConsumed: () -> Unit = {},
    autoIndent: Boolean = true,
    inputType: Int? = null,
    /** Caret offset when the view goes away (Settings, rotation), to put it back on return. */
    onReleaseCaret: (Int) -> Unit = {},
) {
    val holder = remember { EditorBinding() }
    holder.callback = onTextChange
    holder.onReleaseCaret = onReleaseCaret

    // Grammars load in the background at startup: plain text until they're in.
    val grammarsReady by TextMateBootstrap.grammarsReady.collectAsState()
    // Disable syntax highlighting for very large buffers (keeps the editor responsive).
    val effectiveScope = scopeName?.takeIf { grammarsReady && text.length <= LARGE_FILE_CHARS }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            CodeEditor(context).also { editor ->
                editor.keepHolderVisibleToAccessibility()
                editor.isLineNumberEnabled = lineNumbers
                holder.appliedLineNumbers = lineNumbers
                editor.setTextSize(fontSizeSp)
                holder.appliedFontSize = fontSizeSp
                val densityPx = context.resources.displayMetrics.density
                editor.setLineSpacingExtra(lineSpacingExtra * densityPx)
                holder.appliedSpacing = lineSpacingExtra
                editor.setTypefaceText(
                    if (monospace) android.graphics.Typeface.MONOSPACE else android.graphics.Typeface.DEFAULT,
                )
                holder.appliedMono = monospace
                editor.setText(contentFor(documentKey, text), true, null)
                holder.lastKnownText = text
                holder.appliedDocumentKey = documentKey
                editor.props.autoIndent = autoIndent
                holder.appliedAutoIndent = autoIndent
                inputType?.let { editor.inputType = it }
                holder.appliedInputType = inputType
                editor.subscribeEvent(ContentChangeEvent::class.java) { _, _ ->
                    val current = editor.text.toString()
                    holder.lastKnownText = current
                    holder.callback?.invoke(current)
                }
                editor.subscribeEvent(LayoutStateChangeEvent::class.java) { event, _ ->
                    holder.layoutBusy = event.isLayoutBusy
                    if (!event.isLayoutBusy && holder.revealAfterLayout) {
                        holder.revealAfterLayout = false
                        editor.ensureSelectionVisible()
                    }
                }
                applyTheme(editor, themeId)
                applyLanguage(editor, effectiveScope)
                holder.appliedScope = effectiveScope
                holder.appliedTheme = themeId
                controller.bind(editor)
                editor.setWordwrap(wordWrap)
                holder.appliedWrap = wordWrap
                editor.setEditable(!readOnly)
                holder.appliedReadOnly = readOnly
            }
        },
        update = { editor ->
            var revealCaret = false
            // A different tab with identical text still needs its own undo history.
            if (text != holder.lastKnownText || documentKey != holder.appliedDocumentKey) {
                holder.lastKnownText = text
                holder.appliedDocumentKey = documentKey
                editor.setText(contentFor(documentKey, text), true, null)
                controller.onDocumentShown()
                // The buffer brings its caret back, but setText scrolls to the top.
                revealCaret = true
            }
            if (autoIndent != holder.appliedAutoIndent) {
                editor.props.autoIndent = autoIndent
                holder.appliedAutoIndent = autoIndent
            }
            if (inputType != null && inputType != holder.appliedInputType) {
                editor.inputType = inputType
                holder.appliedInputType = inputType
                editor.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    ?.restartInput(editor)
            }
            if (themeId != holder.appliedTheme) {
                applyTheme(editor, themeId)
                holder.appliedTheme = themeId
            }
            if (effectiveScope != holder.appliedScope) {
                applyLanguage(editor, effectiveScope)
                holder.appliedScope = effectiveScope
            }
            if (wordWrap != holder.appliedWrap) {
                editor.setWordwrap(wordWrap)
                holder.appliedWrap = wordWrap
            }
            if (readOnly != holder.appliedReadOnly) {
                editor.setEditable(!readOnly)
                holder.appliedReadOnly = readOnly
            }
            if (lineNumbers != holder.appliedLineNumbers) {
                editor.isLineNumberEnabled = lineNumbers
                holder.appliedLineNumbers = lineNumbers
            }
            if (fontSizeSp != holder.appliedFontSize) {
                editor.setTextSize(fontSizeSp)
                holder.appliedFontSize = fontSizeSp
            }
            if (lineSpacingExtra != holder.appliedSpacing) {
                val densityPx = editor.context.resources.displayMetrics.density
                editor.setLineSpacingExtra(lineSpacingExtra * densityPx)
                holder.appliedSpacing = lineSpacingExtra
            }
            if (monospace != holder.appliedMono) {
                editor.setTypefaceText(
                    if (monospace) android.graphics.Typeface.MONOSPACE else android.graphics.Typeface.DEFAULT,
                )
                holder.appliedMono = monospace
            }
            if (gotoLine != null) {
                // Runs AFTER setText above, so the jump lands on the freshly loaded document.
                // Mirrors CodeEditorController.goToLine: 1-based line, clamped to the line range.
                val target = (gotoLine - 1).coerceIn(0, (editor.lineCount - 1).coerceAtLeast(0))
                editor.setSelection(target, 0)
                revealCaret = true
                onGotoConsumed()
            }
            if (gotoOffset != null) {
                // Restore a remembered caret offset after the document text is in place.
                val pos = editor.text.indexer.getCharPosition(gotoOffset.coerceIn(0, editor.text.length))
                editor.setSelection(pos.line, pos.column)
                revealCaret = true
                onGotoOffsetConsumed()
            }
            if (revealCaret) {
                editor.ensureSelectionVisible()
                // Word wrap measures the rows in the background: until then the target is wrong.
                holder.revealAfterLayout = editor.isWordwrap && (holder.layoutBusy || !editor.isLaidOut)
            }
        },
        onRelease = { editor ->
            holder.onReleaseCaret?.invoke(controller.cursorOffset())
            controller.unbind()
            editor.release()
        },
    )
}

private fun applyTheme(editor: CodeEditor, themeId: String) {
    // Themes are registered lazily; selectTheme loads this one before activating it.
    runCatching { TextMateBootstrap.selectTheme(themeId) }
        .onFailure { Log.w("CodeEditorView", "Failed to set theme '$themeId'", it) }
    editor.colorScheme = TextMateColorScheme.create(ThemeRegistry.getInstance())
}

private fun applyLanguage(editor: CodeEditor, scopeName: String?) {
    editor.setEditorLanguage(
        if (scopeName == null) EmptyLanguage()
        else TextMateLanguage.create(scopeName, true),
    )
}

private class EditorBinding {
    var callback: ((String) -> Unit)? = null
    var onReleaseCaret: ((Int) -> Unit)? = null
    var lastKnownText: String = ""
    var appliedDocumentKey: String? = null
    var layoutBusy = false
    var revealAfterLayout = false
    var appliedAutoIndent: Boolean? = null
    var appliedInputType: Int? = null
    var appliedScope: String? = null
    var appliedTheme: String? = null
    var appliedWrap: Boolean? = null
    var appliedReadOnly: Boolean? = null
    var appliedLineNumbers: Boolean? = null
    var appliedFontSize: Float? = null
    var appliedSpacing: Int? = null
    var appliedMono: Boolean? = null
}
