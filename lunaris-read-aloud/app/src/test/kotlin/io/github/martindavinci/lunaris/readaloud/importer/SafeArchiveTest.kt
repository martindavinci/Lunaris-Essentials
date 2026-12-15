package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafeArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun readsAnEntry_andSaysWhenOneIsMissing() {
        val file = EpubFixture.zip(folder.newFile("a.zip"), mapOf("a/b.txt" to "ciao"))
        SafeArchive(file).use { archive ->
            assertThat(archive.text("a/b.txt")).isEqualTo("ciao")
            assertThat(archive.has("a/c.txt")).isFalse()
            assertThat(archive.text("a/c.txt")).isNull()
        }
    }

    @Test fun zipBomb_isRefused() {
        val file = folder.newFile("bomb.zip")
        ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("big.xhtml"))
            val zeros = ByteArray(1024 * 1024)
            repeat(BOMB_MIB) { out.write(zeros) }
            out.closeEntry()
        }
        SafeArchive(file).use { archive ->
            val refused = assertThrows(ArchiveRefused::class.java) { archive.bytes("big.xhtml") }
            assertThat(refused.reason).isEqualTo(ArchiveRefused.TOO_BIG_INSIDE)
        }
    }

    @Test fun tooManyEntries_isRefused() {
        val entries = (0..SafeArchive.MAX_ENTRIES).associate { "f$it" to "" }
        val file = EpubFixture.zip(folder.newFile("many.zip"), entries)
        val refused = assertThrows(ArchiveRefused::class.java) { SafeArchive(file) }
        assertThat(refused.reason).isEqualTo(ArchiveRefused.TOO_MANY_FILES)
    }

    @Test fun notAZip_isDamaged() {
        val file = folder.newFile("x.epub").apply { writeText("not a zip at all") }
        val refused = assertThrows(ArchiveRefused::class.java) { SafeArchive(file) }
        assertThat(refused.reason).isEqualTo(ArchiveRefused.DAMAGED)
    }

    private companion object {
        const val BOMB_MIB = 40
    }
}
