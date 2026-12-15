package io.github.martindavinci.lunaris.readaloud.engine

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Audio files of the next sentences, at most [MOST_FILES]: the oldest goes when a new one comes. */
class SentenceFiles(private val dir: File) {
    private val made = ArrayDeque<File>()

    init {
        clear()
    }

    @Synchronized
    fun fileFor(id: String): File {
        dir.mkdirs()
        val file = File(dir, id.replace(':', '-') + SUFFIX)
        made.remove(file)
        made.addLast(file)
        while (made.size > MOST_FILES) made.removeFirst().delete()
        return file
    }

    @Synchronized
    fun clear() {
        made.clear()
        dir.listFiles()?.forEach(File::delete)
    }

    companion object {
        const val MOST_FILES = 20
        private const val SUFFIX = ".wav"
    }
}

/**
 * How long a WAV written by the engine plays, from its header and its size. Not from the engine's
 * callbacks: under load some of those are lost (RESULTS 2026-12-14).
 */
object WavLength {
    const val HEADER = 44
    private const val CHANNELS_AT = 22
    private const val RATE_AT = 24
    private const val BITS_AT = 34
    private const val BITS_PER_BYTE = 8
    private const val MILLIS = 1000L
    private val riff = "RIFF".toByteArray()
    private val wave = "WAVE".toByteArray()

    fun millis(file: File): Long = try {
        RandomAccessFile(file, "r").use { input ->
            if (input.length() < HEADER) return 0
            val head = ByteArray(HEADER).also(input::readFully)
            if (!head.copyOfRange(0, 4).contentEquals(riff) || !head.copyOfRange(8, 12).contentEquals(wave)) return 0
            val buffer = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
            val bytesPerSecond = buffer.getInt(RATE_AT).toLong() * buffer.getShort(CHANNELS_AT) *
                (buffer.getShort(BITS_AT) / BITS_PER_BYTE)
            if (bytesPerSecond <= 0) 0 else (input.length() - HEADER) * MILLIS / bytesPerSecond
        }
    } catch (_: IOException) {
        0
    }
}
