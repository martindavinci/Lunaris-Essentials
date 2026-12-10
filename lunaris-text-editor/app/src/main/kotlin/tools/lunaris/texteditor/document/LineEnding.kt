package tools.lunaris.texteditor.document

enum class LineEnding(val sequence: String) {
    LF("\n"),
    CRLF("\r\n"),
    CR("\r");

    companion object {
        /**
         * The most common line ending in [raw] (ties go to LF, then CRLF): one stray CR, like a
         * progress bar in a log, must not turn a whole LF file into CR.
         */
        fun detect(raw: String): LineEnding {
            var lf = 0
            var crlf = 0
            var cr = 0
            for (i in raw.indices) {
                when {
                    raw[i] == '\n' && (i == 0 || raw[i - 1] != '\r') -> lf++
                    raw[i] == '\r' && i + 1 < raw.length && raw[i + 1] == '\n' -> crlf++
                    raw[i] == '\r' -> cr++
                }
            }
            return when {
                lf >= crlf && lf >= cr -> LF
                crlf >= cr -> CRLF
                else -> CR
            }
        }
    }
}
