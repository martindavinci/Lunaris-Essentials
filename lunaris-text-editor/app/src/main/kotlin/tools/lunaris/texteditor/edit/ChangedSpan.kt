package tools.lunaris.texteditor.edit

/**
 * The one region that turns an old text into a new one: replace [start] until [oldEnd] of the
 * old text with [replacement]. Applying a whole-text change as this single edit lets the editor
 * record it as one undo step instead of reloading the document.
 */
data class ChangedSpan(val start: Int, val oldEnd: Int, val replacement: String) {
    companion object {
        /** Null when the texts are equal; otherwise the span between common prefix and suffix. */
        fun between(old: String, new: String): ChangedSpan? {
            if (old == new) return null
            val limit = minOf(old.length, new.length)
            var prefix = 0
            while (prefix < limit && old[prefix] == new[prefix]) prefix++
            // The suffix may not reach into the prefix of either text.
            var suffix = 0
            while (suffix < limit - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
            return ChangedSpan(prefix, old.length - suffix, new.substring(prefix, new.length - suffix))
        }
    }
}
