package tools.lunaris.texteditor.editor

import io.github.rosemoe.sora.text.Content

/** Tabs whose undo history is kept; each one holds a copy of its text besides the edits. */
private const val KEPT_TABS = 8

/**
 * The editor buffer of each tab. sora keeps the undo history and the caret inside [Content], so
 * showing a tab again with its own buffer keeps both. Main thread only.
 */
class EditorContents(private val capacity: Int = KEPT_TABS) {

    // Insertion order is the order of use: the first entry is the least recently shown tab.
    private val contents = LinkedHashMap<String, Content>()

    /**
     * The buffer of tab [id]. It starts over, without history, when [text] no longer matches it:
     * the file was reloaded, and the old edits don't apply to the new text.
     */
    fun contentFor(id: String, text: String): Content {
        val content = contents.remove(id)?.takeIf { it.toString() == text } ?: Content(text)
        contents[id] = content
        if (contents.size > capacity) contents.remove(contents.keys.first())
        return content
    }

    /** Forgets every tab not in [openIds]. */
    fun retain(openIds: Set<String>) {
        contents.keys.retainAll(openIds)
    }
}
