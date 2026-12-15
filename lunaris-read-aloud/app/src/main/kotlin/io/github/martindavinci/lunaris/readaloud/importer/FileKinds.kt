package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.Format
import java.util.Locale

/**
 * What a file is, by its first bytes, then its name, then its MIME type: file managers often send EPUB and
 * Markdown as application/octet-stream. Null for anything this app cannot read.
 */
object FileKinds {
    private val pdfMagic = "%PDF-".toByteArray()
    private val epubMarker = "mimetypeapplication/epub+zip".toByteArray()
    private const val EPUB_MARKER_OFFSET = 30
    private val markdownNames = setOf("md", "markdown", "mdown", "mkd")
    private val textNames = setOf("txt", "text")
    private val markdownTypes = setOf("text/markdown", "text/x-markdown")

    fun of(name: String?, mime: String?, head: ByteArray): Format? {
        if (head.startsWith(pdfMagic)) return Format.PDF
        if (head.startsWith(epubMarker, EPUB_MARKER_OFFSET)) return Format.EPUB
        val extension = name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        return when {
            extension == "epub" -> Format.EPUB
            extension == "pdf" -> Format.PDF
            extension in markdownNames -> Format.MARKDOWN
            extension in textNames -> Format.TEXT
            mime in markdownTypes -> Format.MARKDOWN
            mime == "text/plain" -> Format.TEXT
            else -> null
        }
    }

    /** How many bytes [of] needs to see. */
    const val HEAD_SIZE = 64

    private fun ByteArray.startsWith(prefix: ByteArray, at: Int = 0): Boolean =
        size >= at + prefix.size && prefix.indices.all { this[at + it] == prefix[it] }
}
