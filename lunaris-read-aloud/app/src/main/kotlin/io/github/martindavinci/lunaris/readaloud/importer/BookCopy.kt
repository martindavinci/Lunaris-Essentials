package io.github.martindavinci.lunaris.readaloud.importer

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * A book copied into the app's own storage and named by its SHA-256, so the import never depends on the
 * original and the same book is known again. A copy that fails or is too big leaves nothing behind.
 */
internal object BookCopy {
    private const val BUFFER_SIZE = 64 * 1024
    private const val PARTIAL_PREFIX = "partial-"
    private const val BOOK_SUFFIX = ".book"
    private const val SHA_256 = "SHA-256"

    sealed interface Result {
        data class Copied(val file: File, val fingerprint: String) : Result
        data object TooBig : Result
    }

    fun into(dir: File, input: InputStream, limit: Long): Result {
        dir.mkdirs()
        val partial = File.createTempFile(PARTIAL_PREFIX, null, dir)
        try {
            val digest = MessageDigest.getInstance(SHA_256)
            if (copy(input, partial, digest, limit) > limit) return Result.TooBig.also { partial.delete() }
            val fingerprint = digest.digest().joinToString("") { "%02x".format(it) }
            val file = File(dir, "$fingerprint$BOOK_SUFFIX")
            if (file.exists()) partial.delete() else partial.renameTo(file)
            return Result.Copied(file, fingerprint)
        } catch (failure: Exception) {
            partial.delete()
            throw failure
        }
    }

    /** Copies at most one byte past [limit], so a file too big is known without reading it all. */
    private fun copy(input: InputStream, to: File, digest: MessageDigest, limit: Long): Long {
        var total = 0L
        to.outputStream().use { out ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (total <= limit) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                total += read
            }
        }
        return total
    }
}
