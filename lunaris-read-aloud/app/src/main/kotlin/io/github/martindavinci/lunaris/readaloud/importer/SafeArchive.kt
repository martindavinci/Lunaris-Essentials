package io.github.martindavinci.lunaris.readaloud.importer

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** Why a book file was not read; [reason] is one of the constants, shown to the person as a message. */
class ArchiveRefused(val reason: String) : Exception(reason) {
    companion object {
        const val DAMAGED = "damaged"
        const val TOO_MANY_FILES = "too_many_files"
        const val TOO_BIG_INSIDE = "too_big_inside"
    }
}

/**
 * A ZIP file (an EPUB) read with limits: how many files it may hold, and how much may come out of it, in
 * all and from each file. Sizes written in the archive can lie, so the limits count what really comes out.
 */
class SafeArchive(file: File) : Closeable {
    private val zip: ZipFile = try {
        ZipFile(file)
    } catch (_: ZipException) {
        throw ArchiveRefused(ArchiveRefused.DAMAGED)
    } catch (_: IOException) {
        throw ArchiveRefused(ArchiveRefused.DAMAGED)
    }
    private var taken = 0L

    init {
        if (zip.size() > MAX_ENTRIES) {
            zip.close()
            throw ArchiveRefused(ArchiveRefused.TOO_MANY_FILES)
        }
    }

    fun has(path: String): Boolean = zip.getEntry(path) != null

    fun text(path: String): String? = bytes(path)?.toString(Charsets.UTF_8)

    /** The file at [path], or null if there is none. Throws [ArchiveRefused] past the limits. */
    @Synchronized
    fun bytes(path: String, limit: Long = MAX_FILE): ByteArray? {
        val entry = zip.getEntry(path) ?: return null
        val out = ByteArrayOutputStream()
        try {
            zip.getInputStream(entry).use { input ->
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    taken += read
                    if (out.size() > limit || taken > MAX_TOTAL || tooSqueezed(out.size().toLong(), entry.compressedSize)) {
                        throw ArchiveRefused(ArchiveRefused.TOO_BIG_INSIDE)
                    }
                }
            }
        } catch (_: ZipException) {
            throw ArchiveRefused(ArchiveRefused.DAMAGED)
        } catch (_: IOException) {
            throw ArchiveRefused(ArchiveRefused.DAMAGED)
        }
        return out.toByteArray()
    }

    /** Text squeezed far more than any book is: a file made to fill the memory. */
    private fun tooSqueezed(out: Long, compressed: Long) = out > SQUEEZE_FLOOR && compressed > 0 && out / compressed > MAX_RATIO

    override fun close() = zip.close()

    companion object {
        const val MAX_ENTRIES = 10_000
        const val MAX_FILE = 32L * 1024 * 1024
        const val MAX_TOTAL = 512L * 1024 * 1024
        private const val MAX_RATIO = 200
        private const val SQUEEZE_FLOOR = 1L * 1024 * 1024
        private const val BUFFER = 64 * 1024
    }
}
