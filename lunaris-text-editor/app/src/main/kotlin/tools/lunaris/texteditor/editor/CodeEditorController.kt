package tools.lunaris.texteditor.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.rosemoe.sora.widget.CodeEditor
import tools.lunaris.texteditor.edit.ChangedSpan

/**
 * Imperative bridge from Compose to the live Sora [CodeEditor]. Bound while the editor view
 * is on screen. Text edits made here still emit ContentChangeEvent, so the ViewModel's
 * onTextChange keeps the source-of-truth text in sync.
 */
class CodeEditorController {
    private var editor: CodeEditor? = null

    /** Goes up each time the editor shows another document, whose undo history may differ. */
    var documentsShown by mutableIntStateOf(0)
        private set

    fun bind(e: CodeEditor) { editor = e; onDocumentShown() }
    fun unbind() { editor = null }
    fun onDocumentShown() { documentsShown++ }

    fun cursorOffset(): Int {
        val e = editor ?: return 0
        return e.text.indexer.getCharIndex(e.cursor.leftLine, e.cursor.leftColumn)
    }

    fun selectRange(start: Int, end: Int) {
        val e = editor ?: return
        val idx = e.text.indexer
        val s = idx.getCharPosition(start.coerceIn(0, e.text.length))
        val t = idx.getCharPosition(end.coerceIn(0, e.text.length))
        e.setSelectionRegion(s.line, s.column, t.line, t.column)
        e.ensureSelectionVisible()
    }

    fun selection(): IntRange {
        val e = editor ?: return 0..0
        val idx = e.text.indexer
        val l = idx.getCharIndex(e.cursor.leftLine, e.cursor.leftColumn)
        val r = idx.getCharIndex(e.cursor.rightLine, e.cursor.rightColumn)
        return l..r
    }

    fun currentLine(): Int = (editor?.cursor?.leftLine ?: 0) + 1

    fun goToLine(line: Int) {
        val e = editor ?: return
        val target = (line - 1).coerceIn(0, (e.lineCount - 1).coerceAtLeast(0))
        e.setSelection(target, 0)
        e.ensureSelectionVisible()
    }

    fun moveCursor(delta: Int) {
        val e = editor ?: return
        val target = (cursorOffset() + delta).coerceIn(0, e.text.length)
        val pos = e.text.indexer.getCharPosition(target)
        e.setSelection(pos.line, pos.column)
    }

    fun canUndo(): Boolean = editor?.canUndo() ?: false
    fun canRedo(): Boolean = editor?.canRedo() ?: false

    // sora's editable flag only stops the keyboard: every programmatic edit checks it here.
    private fun writable(): CodeEditor? = editor?.takeIf { it.isEditable }

    fun insertAtCursor(text: String) { writable()?.insertText(text, text.length) }

    /**
     * Turns the document into [newText] with one edit on the changed span, so undo can take it
     * back. Returns false when no editor is bound and nothing was changed; a read-only editor
     * keeps its text.
     */
    fun replaceText(newText: String): Boolean {
        val e = editor ?: return false
        if (!e.isEditable) return true
        val span = ChangedSpan.between(e.text.toString(), newText) ?: return true
        e.text.replace(span.start, span.oldEnd, span.replacement)
        return true
    }
    fun undo() { writable()?.undo() }
    fun redo() { writable()?.redo() }
    fun selectAll() { editor?.selectAll() }
    fun cut() { writable()?.cutText() }
    fun copy() { editor?.copyText() }

    // Select mode: anchor the selection at the caret, then extend from that anchor as the
    // cursor arrows are tapped. If the selection was changed some other way (a tap, an edit,
    // another tab) the anchor starts again from the caret.
    private var selAnchor = 0
    private var selActive = 0
    private var selShown = 0..0
    fun beginSelect() {
        selAnchor = cursorOffset(); selActive = selAnchor; selShown = selAnchor..selAnchor
    }
    fun extendSelection(delta: Int) {
        val e = editor ?: return
        if (selection() != selShown) beginSelect()
        selActive = (selActive + delta).coerceIn(0, e.text.length)
        selShown = minOf(selAnchor, selActive)..maxOf(selAnchor, selActive)
        selectRange(selShown.first, selShown.last)
    }
    fun paste() { writable()?.pasteText() }
    fun setWordWrap(enabled: Boolean) { editor?.setWordwrap(enabled) }
    fun setReadOnly(readOnly: Boolean) { editor?.setEditable(!readOnly) }
}
