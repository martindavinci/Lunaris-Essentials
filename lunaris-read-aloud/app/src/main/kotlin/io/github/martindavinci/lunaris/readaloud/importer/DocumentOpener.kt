package io.github.martindavinci.lunaris.readaloud.importer

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import io.github.martindavinci.lunaris.readaloud.store.Format
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface OpenOutcome {
    /** [twoColumns]: a PDF whose reading order may jump between columns; it is read, and the person told. */
    data class Opened(val docId: Long, val twoColumns: Boolean = false) : OpenOutcome
    data object Unsupported : OpenOutcome
    data object TooBig : OpenOutcome
    data object Unreadable : OpenOutcome
    data object Protected : OpenOutcome
    data object Damaged : OpenOutcome
    data object Scan : OpenOutcome
    data class Locked(val pdf: LockedPdf, val wrong: Boolean) : OpenOutcome
}

/** A PDF waiting for its password: the private copy it will be read from. */
data class LockedPdf(val path: String, val name: String, val uri: String?, val fingerprint: String)

/** A file from the picker or from another app, read once into the store. */
class DocumentOpener @Inject constructor(
    private val resolver: ContentResolver,
    private val importer: TextImporter,
    private val books: EpubImporter,
    private val pdfs: PdfImporter,
    @param:Named(BOOKS) private val booksDir: File,
) {
    suspend fun open(uri: Uri, mime: String?): OpenOutcome = withContext(Dispatchers.IO) {
        try {
            val name = displayName(uri) ?: uri.lastPathSegment.orEmpty()
            val head = resolver.openInputStream(uri)?.use { it.readUpTo(FileKinds.HEAD_SIZE) } ?: return@withContext OpenOutcome.Unreadable
            when (val format = FileKinds.of(name, mime ?: resolver.getType(uri), head)) {
                Format.TEXT, Format.MARKDOWN -> text(uri, name, format)
                Format.EPUB, Format.PDF -> book(uri, name, format)
                else -> OpenOutcome.Unsupported
            }
        } catch (_: IOException) {
            OpenOutcome.Unreadable
        } catch (_: SecurityException) {
            OpenOutcome.Unreadable
        }
    }

    private suspend fun text(uri: Uri, name: String, format: Format): OpenOutcome {
        val bytes = resolver.openInputStream(uri)?.use { it.readUpTo(MAX_TEXT_BYTES + 1) } ?: return OpenOutcome.Unreadable
        if (bytes.size > MAX_TEXT_BYTES) return OpenOutcome.TooBig
        keepAccess(uri)
        return OpenOutcome.Opened(importer.file(TextDecoder.decode(bytes), name, uri.toString(), format))
    }

    /** Reads a locked PDF again with [password], which goes no further than the reading page. */
    suspend fun unlock(pdf: LockedPdf, password: String): OpenOutcome = withContext(Dispatchers.IO) { pdf(pdf, password) }

    /** A locked PDF the person gave up on: its copy goes. */
    fun forget(pdf: LockedPdf) {
        File(pdf.path).delete()
    }

    private suspend fun pdf(pdf: LockedPdf, password: String?): OpenOutcome {
        val file = File(pdf.path)
        val outcome = when (val result = pdfs.import(file, pdf.name, pdf.uri, pdf.fingerprint, password)) {
            is PdfResult.Started -> OpenOutcome.Opened(result.docId, result.twoColumns)
            is PdfResult.NeedsPassword -> return OpenOutcome.Locked(pdf, result.wrong)
            is PdfResult.Refused -> if (result.reason == PdfImporter.SCAN) OpenOutcome.Scan else OpenOutcome.Damaged
        }
        file.delete()
        return outcome
    }

    /** The book is copied, named by its hash, and imported from the copy: the original may go away meanwhile. */
    private suspend fun book(uri: Uri, name: String, format: Format): OpenOutcome {
        booksDir.mkdirs()
        val partial = File.createTempFile(PARTIAL_PREFIX, null, booksDir)
        val digest = MessageDigest.getInstance(SHA_256)
        val size = resolver.openInputStream(uri)?.use { input -> copy(input, partial, digest) } ?: return OpenOutcome.Unreadable.also { partial.delete() }
        if (size > MAX_BOOK_BYTES) return OpenOutcome.TooBig.also { partial.delete() }
        val fingerprint = digest.digest().joinToString("") { "%02x".format(it) }
        val file = File(booksDir, "$fingerprint$BOOK_SUFFIX")
        if (file.exists()) partial.delete() else partial.renameTo(file)
        keepAccess(uri)
        val title = name.substringBeforeLast('.').ifBlank { name }
        if (format == Format.PDF) return pdf(LockedPdf(file.path, title, uri.toString(), fingerprint), password = null)
        return when (val result = books.import(file, title, uri.toString(), fingerprint)) {
            is EpubResult.Started -> OpenOutcome.Opened(result.docId)
            is EpubResult.Refused -> {
                file.delete()
                if (result.reason == EpubPackage.DRM) OpenOutcome.Protected else OpenOutcome.Damaged
            }
        }
    }

    /** Copies at most one byte past the limit, so a file too big is known without reading it all. */
    private fun copy(input: InputStream, to: File, digest: MessageDigest): Long {
        var total = 0L
        to.outputStream().use { out ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (total <= MAX_BOOK_BYTES) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                total += read
            }
        }
        return total
    }

    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    /** Only the picker grants a lasting permission; a shared file is read now and need not stay readable. */
    private fun keepAccess(uri: Uri) {
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Not persistable: the text is already in the store, or the book copied.
        }
    }

    /** InputStream.readNBytes needs API 33. */
    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (out.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        const val BOOKS = "books_dir"
        private const val MAX_TEXT_BYTES = 20 * 1024 * 1024
        private const val MAX_BOOK_BYTES = 200L * 1024 * 1024
        private const val BUFFER_SIZE = 64 * 1024
        private const val PARTIAL_PREFIX = "partial-"
        private const val BOOK_SUFFIX = ".book"
        private const val SHA_256 = "SHA-256"
    }
}
