package io.github.martindavinci.lunaris.readaloud.importer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** pdf.js and pdf-layout.js in a real WebView, on the PDFs written by tools/ingest-tests/make_pdfs.py. */
@RunWith(AndroidJUnit4::class)
class IngestPdfTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "ingest-test.pdf")

    @After fun close() {
        file.delete()
    }

    private fun read(name: String, password: String? = null): PdfOutcome = runBlocking {
        InstrumentationRegistry.getInstrumentation().context.assets.open("pdf/$name").use { input ->
            file.outputStream().use(input::copyTo)
        }
        IngestPage.readPdf(context, file, password)
    }

    private fun PdfOutcome.Read.text() = chapters.flatMap { it.blocks }.joinToString(" ") { it.text }

    @Test fun pageNumbers_andRunningHeads_removed() {
        val outcome = read("book.pdf") as PdfOutcome.Read
        assertThat(outcome.title).isEqualTo("Il registro del faro")
        assertThat(outcome.text()).contains("Il faro era spento da anni")
        assertThat(outcome.text()).doesNotContain("IL REGISTRO DEL FARO")
        val blocks = outcome.chapters.flatMap { it.blocks }
        assertThat(blocks.map { it.text.trim() }).containsNoneOf("1", "2", "4")
    }

    @Test fun pictureOnlyPage_isListed() {
        val outcome = read("book.pdf") as PdfOutcome.Read
        assertThat(outcome.emptyPages).containsExactly(2)
        assertThat(outcome.columns).isFalse()
        assertThat(outcome.chapters.flatMap { it.blocks }.mapNotNull { it.page }.toSet()).containsAtLeast(0, 3)
    }

    @Test fun scan_isRefused() {
        assertThat(read("scan.pdf")).isEqualTo(PdfOutcome.Scan)
    }

    @Test fun twoColumns_areDetected() {
        assertThat((read("columns.pdf") as PdfOutcome.Read).columns).isTrue()
    }

    @Test fun password_isAsked_thenOpens() {
        assertThat(read("locked.pdf")).isEqualTo(PdfOutcome.Locked(wrong = false))
        assertThat(read("locked.pdf", "sbagliata")).isEqualTo(PdfOutcome.Locked(wrong = true))
        assertThat((read("locked.pdf", "Lunaris-2026") as PdfOutcome.Read).text()).contains("Il faro era spento da anni")
    }
}
