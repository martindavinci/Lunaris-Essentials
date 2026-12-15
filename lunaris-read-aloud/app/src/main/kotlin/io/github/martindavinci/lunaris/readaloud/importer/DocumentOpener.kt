package io.github.martindavinci.lunaris.readaloud.importer

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import io.github.martindavinci.lunaris.readaloud.store.Format
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface OpenOutcome {
    data class Opened(val docId: Long) : OpenOutcome
    data object Unsupported : OpenOutcome
    data object TooBig : OpenOutcome
    data object Unreadable : OpenOutcome
}

/** A file from the picker or from another app, read once into the store. */
class DocumentOpener @Inject constructor(
    private val resolver: ContentResolver,
    private val importer: TextImporter,
) {
    suspend fun open(uri: Uri, mime: String?): OpenOutcome = withContext(Dispatchers.IO) {
        try {
            val name = displayName(uri)
            val bytes = resolver.openInputStream(uri)?.use { it.readNBytesCompat(MAX_TEXT_BYTES + 1) }
                ?: return@withContext OpenOutcome.Unreadable
            if (bytes.size > MAX_TEXT_BYTES) return@withContext OpenOutcome.TooBig
            keepAccess(uri)
            when (val format = FileKinds.of(name, mime ?: resolver.getType(uri), bytes.copyOf(FileKinds.HEAD_SIZE))) {
                Format.TEXT, Format.MARKDOWN ->
                    OpenOutcome.Opened(importer.file(TextDecoder.decode(bytes), name ?: uri.lastPathSegment.orEmpty(), uri.toString(), format))
                else -> OpenOutcome.Unsupported
            }
        } catch (_: IOException) {
            OpenOutcome.Unreadable
        } catch (_: SecurityException) {
            OpenOutcome.Unreadable
        }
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
            // Not persistable: the text is already in the store.
        }
    }

    /** InputStream.readNBytes needs API 33. */
    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (out.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_TEXT_BYTES = 20 * 1024 * 1024
        const val BUFFER_SIZE = 64 * 1024
    }
}
