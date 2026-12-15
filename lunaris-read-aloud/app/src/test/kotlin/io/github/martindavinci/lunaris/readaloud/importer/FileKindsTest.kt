package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.Format
import org.junit.Test

class FileKindsTest {
    private val zip = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private val epub = zip + ByteArray(26) + "mimetypeapplication/epub+zip".toByteArray()
    private val pdf = "%PDF-1.7".toByteArray()
    private val text = "Ciao".toByteArray()

    @Test fun contentWins_overNameAndMime() {
        assertThat(FileKinds.of("a.txt", "text/plain", pdf)).isEqualTo(Format.PDF)
        assertThat(FileKinds.of("libro", "application/octet-stream", epub)).isEqualTo(Format.EPUB)
    }

    @Test fun octetStream_usesTheName() {
        assertThat(FileKinds.of("note.md", "application/octet-stream", text)).isEqualTo(Format.MARKDOWN)
        assertThat(FileKinds.of("note.markdown", null, text)).isEqualTo(Format.MARKDOWN)
        assertThat(FileKinds.of("note.txt", "application/octet-stream", text)).isEqualTo(Format.TEXT)
    }

    @Test fun mime_whenTheNameSaysNothing() {
        assertThat(FileKinds.of("documento", "text/markdown", text)).isEqualTo(Format.MARKDOWN)
        assertThat(FileKinds.of("documento", "text/plain", text)).isEqualTo(Format.TEXT)
    }

    @Test fun unknown_isNull() {
        assertThat(FileKinds.of("foto.jpg", "image/jpeg", byteArrayOf(0xFF.toByte(), 0xD8.toByte()))).isNull()
        assertThat(FileKinds.of("a.zip", "application/zip", zip)).isNull()
    }
}
