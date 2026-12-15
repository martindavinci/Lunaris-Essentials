package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BookCopyTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun copy_isNamedByItsHash() {
        val dir = folder.newFolder("books")
        val copied = BookCopy.into(dir, ByteArrayInputStream("abc".toByteArray()), limit = 10) as BookCopy.Result.Copied
        assertThat(copied.fingerprint).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        assertThat(copied.file.readText()).isEqualTo("abc")
        assertThat(dir.list()).asList().containsExactly(copied.file.name)
    }

    @Test fun fileOverTheLimit_leavesNothing() {
        val dir = folder.newFolder("books")
        assertThat(BookCopy.into(dir, ByteArrayInputStream(ByteArray(20)), limit = 10)).isEqualTo(BookCopy.Result.TooBig)
        assertThat(dir.list()).isEmpty()
    }

    @Test fun readFailingHalfway_leavesNothing() {
        val dir = folder.newFolder("books")
        val breaks = object : InputStream() {
            private var left = 5
            override fun read(): Int = if (left-- > 0) 1 else throw IOException("unplugged")
        }
        assertThrows(IOException::class.java) { BookCopy.into(dir, breaks, limit = 100) }
        assertThat(dir.list()).isEmpty()
    }
}
