package io.github.martindavinci.lunaris.readaloud.importer

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** The title of a pasted text, and whether it is written in Markdown. Ported from MochiReader's pasted.js. */
object PasteTitle {
    private const val MOST_TITLE_CHARS = 60
    private val QUOTES = charArrayOf('"', '\'', '“', '”', '„', '«', '»', '‘', '’')
    private val lineMarks = Regex("""^(?:\s|#{1,6}\s|>|[-*+]\s|\d{1,3}[.)]\s|\[[ xX]]\s)+""")
    private val link = Regex("""!?\[([^\]]*)]\([^)]*\)""")
    private val wordMarks = Regex("""[*_`~]{1,3}(?=\S)|(?<=\S)[*_`~]{1,3}""")
    private val readable = Regex("""[\p{L}\p{N}]""")
    private val spaces = Regex("""\s+""")

    // One of these is enough: nobody writes it in a plain text.
    private val sureSigns = listOf(
        Regex("""^#{1,6} \S""", RegexOption.MULTILINE),
        Regex("""^(?:```|~~~)""", RegexOption.MULTILINE),
        Regex("""^\s*\|?\s*:?-{3,}:?\s*\|""", RegexOption.MULTILINE),
        Regex("""\[[^\]\n]+]\((?:https?:|mailto:|#|\.{0,2}/)[^)\n]*\)"""),
        Regex("""\[\[[^\]\n]+]]"""),
        Regex("""(?<![\w*])\*\*[^\s*](?:[^*\n]*[^\s*])?\*\*(?![\w*])"""),
        Regex("""^\s*[-*+] \[[ xX]] """, RegexOption.MULTILINE),
    )

    // These also come in a plain text (a dialogue opened by a dash, a quoted mail): only more than one says Markdown.
    private val listLine = Regex("""^\s*(?:[*+]|\d{1,3}\.) \S""", RegexOption.MULTILINE)
    private val quoteLine = Regex("""^> \S""", RegexOption.MULTILINE)
    private const val ENOUGH_LINES = 2

    fun looksLikeMarkdown(text: String): Boolean = sureSigns.any { it.containsMatchIn(text) } ||
        listLine.findAll(text).count() >= ENOUGH_LINES || quoteLine.findAll(text).count() >= ENOUGH_LINES

    /** The first line with words, without its marks and the quotes around it, cut between two words if long; else [untitled]. */
    fun of(text: String, untitled: String): String {
        val words = text.lineSequence().filter { readable.containsMatchIn(it) }.map(::clean).firstOrNull { it.isNotEmpty() } ?: return untitled
        if (words.length <= MOST_TITLE_CHARS) return words
        val cut = words.take(MOST_TITLE_CHARS)
        val space = cut.lastIndexOf(' ')
        return (if (space > 0) cut.take(space) else cut).trim()
    }

    private fun clean(line: String): String =
        line.replace(lineMarks, "").replace(link, "$1").replace(wordMarks, "").replace(spaces, " ").trim().trim(*QUOTES).trim()
}

/** Paragraphs of a plain text: a blank line ends one, a single line break is a wrapped line. */
object PlainParagraphs {
    fun of(text: String): List<String> {
        val paragraphs = mutableListOf<String>()
        val current = mutableListOf<String>()
        fun close() {
            if (current.isNotEmpty()) paragraphs += current.joinToString(" ")
            current.clear()
        }
        for (line in text.lines()) {
            if (line.isBlank()) close() else current += line.trim()
        }
        close()
        return paragraphs
    }
}

/** Bytes of a text file as text: BOM first, then strict UTF-8, then Windows-1252, which takes every byte. */
object TextDecoder {
    private val windows1252: Charset = Charset.forName("windows-1252")

    fun decode(bytes: ByteArray): String {
        bom(bytes)?.let { (charset, length) -> return String(bytes, length, bytes.size - length, charset) }
        return strictUtf8(bytes) ?: String(bytes, windows1252)
    }

    private fun bom(b: ByteArray): Pair<Charset, Int>? = when {
        b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte() -> Charsets.UTF_8 to 3
        b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte() -> Charsets.UTF_16LE to 2
        b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte() -> Charsets.UTF_16BE to 2
        else -> null
    }

    private fun strictUtf8(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }
}
