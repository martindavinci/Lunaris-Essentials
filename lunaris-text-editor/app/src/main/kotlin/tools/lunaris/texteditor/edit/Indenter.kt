package tools.lunaris.texteditor.edit

/** Text after an indent change, and the selection to restore on it. */
data class IndentResult(val text: String, val selStart: Int, val selEnd: Int)

object Indenter {
    fun increase(text: String, selStart: Int, selEnd: Int, unit: String): IndentResult =
        transformLines(text, selStart, selEnd) { unit + it }

    fun decrease(text: String, selStart: Int, selEnd: Int, unit: String): IndentResult =
        transformLines(text, selStart, selEnd) { line ->
            when {
                line.startsWith(unit) -> line.removePrefix(unit)
                line.startsWith("\t") -> line.removePrefix("\t")
                else -> line
            }
        }

    private fun transformLines(text: String, selStart: Int, selEnd: Int, op: (String) -> String): IndentResult {
        val lines = text.split("\n")
        val a = minOf(selStart, selEnd).coerceIn(0, text.length)
        val b = maxOf(selStart, selEnd).coerceIn(0, text.length)
        val lo = lineAtOffset(text, a)
        // A range ending at the start of a line does not include that line.
        val hi = if (b > a && (text[b - 1] == '\n')) lineAtOffset(text, b - 1) else lineAtOffset(text, b)
        val out = lines.mapIndexed { i, line -> if (i in lo..hi) op(line) else line }
        val newText = out.joinToString("\n")
        val start = out.take(lo).sumOf { it.length + 1 }
        if (a != b) {
            val end = start + out.subList(lo, hi + 1).sumOf { it.length + 1 } - 1
            return IndentResult(newText, start, end)
        }
        val delta = out[lo].length - lines[lo].length
        val caret = maxOf(start, a + delta)
        return IndentResult(newText, caret, caret)
    }

    private fun lineAtOffset(text: String, offset: Int): Int =
        text.substring(0, offset).count { it == '\n' }
}
