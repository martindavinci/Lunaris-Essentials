package io.github.martindavinci.lunaris.readaloud.importer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** The real page in a real WebView: what the JVM tests can only fake. */
@RunWith(AndroidJUnit4::class)
class IngestPageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "ingest-test.epub")
    private var reader: SectionReader? = null

    @After fun close() {
        reader?.close()
        file.delete()
    }

    private fun read(body: String, raw: Boolean = false): SectionOutcome.Read = runBlocking {
        val page = if (raw) body else """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" xml:lang="it"><body>$body</body></html>"""
        ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(ZipEntry(PATH))
            out.write(page.toByteArray())
            out.closeEntry()
        }
        val opened = IngestPage.open(context, SafeArchive(file)).also { reader = it }
        opened.read(SectionRequest(0, PATH, "application/xhtml+xml", "it")) as SectionOutcome.Read
    }

    private fun SectionOutcome.Read.text() = blocks.joinToString(" ") { it.text }

    @Test fun paragraphsAndHeadings_comeOutInOrder() {
        val outcome = read("<h2>Il ritorno</h2><p>Il traghetto attraccò. Marta scese per ultima.</p>")
        assertThat(outcome.blocks.map { it.kind }).containsExactly(BlockKind.HEADING, BlockKind.PARAGRAPH).inOrder()
        assertThat(outcome.blocks[0].level).isEqualTo(2)
        assertThat(outcome.text()).isEqualTo("Il ritorno Il traghetto attraccò. Marta scese per ultima.")
        assertThat(outcome.lang).isEqualTo("it")
        assertThat(outcome.fellBack).isFalse()
    }

    @Test fun malformedXhtml_fallsBackToHtml_noLostChapter() {
        val broken = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><body><p>Pane & sale<br>e un capitolo intero.</p><p>Seconda parte&nbsp;qui.</body></html>"""
        val outcome = read(broken, raw = true)
        assertThat(outcome.fellBack).isTrue()
        assertThat(outcome.text()).contains("Pane & sale e un capitolo intero.")
        assertThat(outcome.text()).contains("Seconda parte")
    }

    @Test fun codeAndFormulas_stayAsTheirOwnBlocks() {
        val outcome = read(
            """<p>Prima del codice.</p><pre>val x = 1
val y = 2</pre><p>Poi la formula:</p><p><math xmlns="http://www.w3.org/1998/Math/MathML"><mi>a</mi><mo>=</mo><mn>2</mn></math></p>
<p>E infine il testo.</p>""",
        )
        assertThat(outcome.blocks.map { it.kind }).containsExactly(
            BlockKind.PARAGRAPH, BlockKind.CODE, BlockKind.PARAGRAPH, BlockKind.FORMULA, BlockKind.PARAGRAPH,
        ).inOrder()
        assertThat(outcome.blocks[1].text).isEqualTo("val x = 1\nval y = 2")
        assertThat(outcome.blocks[3].text).isEqualTo("a=2")
    }

    @Test fun notes_areSkipped() {
        val outcome = read(
            """<p>Il faro era spento<a epub:type="noteref" href="#n1">1</a>.</p>
<aside epub:type="footnote" id="n1"><p>Nota segreta del curatore.</p></aside>""",
        )
        assertThat(outcome.text()).isEqualTo("Il faro era spento.")
    }

    @Test fun scripts_andOnHandlers_removed() {
        val outcome = read(
            """<p onclick="LunarisIngest.failed(0,'x')">Testo visibile.</p>
<script>LunarisIngest.failed(1,'pwned'); document.title = 'pwned';</script><img src="x" onerror="LunarisIngest.failed(2,'x')"/>""",
        )
        assertThat(outcome.text()).isEqualTo("Testo visibile.")
    }

    @Test fun declaredEncoding_isHonoured() = runBlocking<Unit> {
        val latin = """<?xml version="1.0" encoding="iso-8859-1"?>
<html xmlns="http://www.w3.org/1999/xhtml"><body><p>Perché è così.</p></body></html>"""
        ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(ZipEntry(PATH))
            out.write(latin.toByteArray(Charsets.ISO_8859_1))
            out.closeEntry()
        }
        val opened = IngestPage.open(context, SafeArchive(file)).also { reader = it }
        val outcome = opened.read(SectionRequest(0, PATH, "application/xhtml+xml", "it")) as SectionOutcome.Read
        assertThat(outcome.text()).isEqualTo("Perché è così.")
    }

    private companion object {
        const val PATH = "OEBPS/ch.xhtml"
    }
}
