package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.IcuBreaker
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EpubImporterTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = SentenceStore(FakeDocumentDao()) { 1L }
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val arrived = mutableListOf<Long>()

    /** Reads each chapter's <p> and <h2> as blocks; fails from [failFrom] on, as a page that stopped answering. */
    private inner class FakeReaders(private val failFrom: Int = Int.MAX_VALUE) : SectionReaders {
        val read = mutableListOf<String>()
        override suspend fun open(archive: SafeArchive) = object : SectionReader {
            override suspend fun read(request: SectionRequest): SectionOutcome {
                if (read.size >= failFrom) return SectionOutcome.Failed(IngestProtocol.NO_ANSWER)
                read += request.path
                val body = archive.text(request.path).orEmpty()
                val blocks = TAG.findAll(body).map { m ->
                    RawBlock(if (m.groupValues[1] == "h2") BlockKind.HEADING else BlockKind.PARAGRAPH, if (m.groupValues[1] == "h2") 2 else 0, m.groupValues[2])
                }.toList()
                return SectionOutcome.Read(blocks, lang = null, hasLetters = body.contains(Regex("[a-z]{3}")), fellBack = false)
            }
            override fun close() = Unit
        }
    }

    private fun importer(readers: SectionReaders) = EpubImporter(store, SentenceSplitter(IcuBreaker), readers, scope) { arrived += it }

    private fun epub(chapters: List<EpubFixture.Chapter>, extra: Map<String, String> = emptyMap(), nav: Boolean = true): File =
        EpubFixture.write(folder.newFile(), chapters, extra = extra, nav = nav)

    @After fun close() = runBlocking { scope.coroutineContext.job.cancelAndJoin() }

    /** Waits for every import job, those started by other jobs too. */
    private fun finished(id: Long) = runBlocking {
        while (true) {
            val active = scope.coroutineContext.job.children.filter { it.isActive }.toList()
            if (active.isEmpty()) break
            active.forEach { it.join() }
        }
        store.document(id)!!
    }

    @Test fun chapters_becomeSections_withTheirNavTitles() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<h2>Uno</h2><p>Prima frase. Seconda.</p>", "<p>Terza frase.</p>"))
        val id = (importer(FakeReaders()).import(file, "x", uri = null, fingerprint = "f") as EpubResult.Started).docId
        val doc = finished(id)
        assertThat(doc.status).isEqualTo(ImportStatus.Ready)
        assertThat(doc.format).isEqualTo(Format.EPUB)
        assertThat(doc.title).isEqualTo("La casa sul faro")
        assertThat(doc.lang).isEqualTo("it")
        assertThat(store.sections(id).map { it.title }).containsExactly("Capitolo 1", "Capitolo 2").inOrder()
        assertThat(store.blocks(id, 0).last().sentences).hasSize(2)
        assertThat(store.blocks(id, 1).single().anchor).isEqualTo("1:OEBPS/text/ch1.xhtml")
        assertThat(arrived).contains(id)
    }

    @Test fun linearNo_isSkipped() = runBlocking<Unit> {
        val chapters = EpubFixture.chapters("<p>Testo uno.</p>", "<p>Nota a parte.</p>", "<p>Testo tre.</p>")
            .mapIndexed { i, c -> if (i == 1) c.copy(linear = false) else c }
        val readers = FakeReaders()
        val id = (importer(readers).import(epub(chapters), "x", null, "f") as EpubResult.Started).docId
        finished(id)
        assertThat(readers.read).containsExactly("OEBPS/text/ch0.xhtml", "OEBPS/text/ch2.xhtml").inOrder()
    }

    @Test fun drm_isRefusedWithReason() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>Testo.</p>"), extra = mapOf("META-INF/encryption.xml" to EpubFixture.DRM_ENCRYPTION))
        assertThat(importer(FakeReaders()).import(file, "x", null, "f")).isEqualTo(EpubResult.Refused(EpubPackage.DRM))
    }

    @Test fun fontObfuscation_isNotDrm() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>Testo.</p>"), extra = mapOf("META-INF/encryption.xml" to EpubFixture.FONT_OBFUSCATION))
        assertThat(importer(FakeReaders()).import(file, "x", null, "f")).isInstanceOf(EpubResult.Started::class.java)
    }

    @Test fun noNav_titlesComeFromTheFirstHeading() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<h2>L'arrivo</h2><p>Testo.</p>", "<p>Senza titolo.</p>"), nav = false)
        val id = (importer(FakeReaders()).import(file, "x", null, "f") as EpubResult.Started).docId
        finished(id)
        assertThat(store.sections(id).map { it.title }).containsExactly("L'arrivo", null).inOrder()
    }

    @Test fun chapterWithLettersButNothingRead_isReported() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>Testo uno.</p>", "<div>parole senza paragrafo</div>"))
        val id = (importer(FakeReaders()).import(file, "x", null, "f") as EpubResult.Started).docId
        assertThat(finished(id).status).isEqualTo(ImportStatus.Partial(EpubImporter.UNREAD_SECTIONS))
    }

    @Test fun pageStopsMidBook_keepsWhatWasRead_andResumesFromThere() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>Uno.</p>", "<p>Due.</p>", "<p>Tre.</p>"))
        val id = (importer(FakeReaders(failFrom = 2)).import(file, "x", null, "f") as EpubResult.Started).docId
        assertThat(finished(id).status).isEqualTo(ImportStatus.Partial(IngestProtocol.NO_ANSWER))
        assertThat(store.sections(id)).hasSize(2)

        store.finish(id, ImportStatus.Importing)
        val again = FakeReaders()
        importer(again).resume(id, file)
        assertThat(finished(id).status).isEqualTo(ImportStatus.Ready)
        assertThat(again.read).containsExactly("OEBPS/text/ch2.xhtml")
        assertThat(store.sections(id)).hasSize(3)
    }

    @Test fun unfinishedImports_goOnAtStart() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>Uno.</p>", "<p>Due.</p>"))
        val id = (importer(FakeReaders(failFrom = 1)).import(file, "x", null, "f") as EpubResult.Started).docId
        finished(id)
        store.finish(id, ImportStatus.Importing)
        importer(FakeReaders()).resumeUnfinished()
        assertThat(finished(id).status).isEqualTo(ImportStatus.Ready)
        assertThat(store.sections(id)).hasSize(2)
    }

    @Test fun unfinishedImport_withItsFileGone_keepsWhatItHas() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>Uno.</p>", "<p>Due.</p>"))
        val id = (importer(FakeReaders(failFrom = 1)).import(file, "x", null, "f") as EpubResult.Started).docId
        finished(id)
        store.finish(id, ImportStatus.Importing)
        file.delete()
        importer(FakeReaders()).resumeUnfinished()
        assertThat(finished(id).status).isEqualTo(ImportStatus.Partial(EpubImporter.SOURCE_GONE))
    }

    @Test fun nothingReadable_isRefused() = runBlocking<Unit> {
        val file = epub(EpubFixture.chapters("<p>— · —</p>"))
        assertThat(importer(FakeReaders()).import(file, "x", null, "f")).isEqualTo(EpubResult.Refused(TextImporter.NO_TEXT))
    }

    private companion object {
        val TAG = Regex("""<(p|h2)>(.*?)</\1>""")
    }
}
