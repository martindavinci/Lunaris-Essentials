package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.FakeDocumentDao
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.IcuBreaker
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import io.github.martindavinci.lunaris.readaloud.text.TextCleaner
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TextImporterTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = SentenceStore(FakeDocumentDao()) { 1L }
    private val importer by lazy { TextImporter(store, SentenceSplitter(IcuBreaker), folder.root) }

    @Test fun longPaste_isStoredWhole() = runBlocking<Unit> {
        val text = (1..3000).joinToString(" ") { "Frase numero $it." }
        val id = importer.paste(text, "Senza titolo")
        val blocks = store.blocks(id, 0)
        assertThat(blocks.size).isGreaterThan(1)
        assertThat(blocks.joinToString(" ") { it.text }).isEqualTo(TextCleaner.clean(text))
        blocks.forEach { block -> block.sentences.forEach { assertThat(it.count()).isAtMost(500) } }
        assertThat(store.document(id)!!.status).isEqualTo(ImportStatus.Ready)
    }

    @Test fun samePasteTwice_sameDocument() = runBlocking<Unit> {
        val first = importer.paste("Una frase. Due frasi.", "Senza titolo")
        val second = importer.paste("Una frase. Due frasi.", "Senza titolo")
        assertThat(second).isEqualTo(first)
        assertThat(File(store.document(first)!!.privateFile!!).readText()).isEqualTo("Una frase. Due frasi.")
    }

    @Test fun paste_takesItsTitleFromTheFirstLine() = runBlocking<Unit> {
        val id = importer.paste("Capitolo 13\n\nLa nave arrivo all'alba.", "Senza titolo")
        assertThat(store.document(id)!!.title).isEqualTo("Capitolo 13")
        assertThat(store.document(id)!!.format).isEqualTo(Format.PASTED)
    }

    @Test fun paste_guessesItsLanguage() = runBlocking<Unit> {
        val id = importer.paste("La nave arrivò all'alba, quando il porto era ancora coperto dalla nebbia e i pescatori non erano rientrati.", "x")
        assertThat(store.document(id)!!.lang).isEqualTo("it")
    }

    @Test fun pastedMarkdown_isReadAsMarkdown() = runBlocking<Unit> {
        val id = importer.paste("# Uno\n\nTesto.\n\n```\nval x = 1\n```", "Senza titolo")
        assertThat(store.blocks(id, 0).map { it.kind }).containsExactly(BlockKind.HEADING, BlockKind.PARAGRAPH, BlockKind.CODE).inOrder()
    }

    @Test fun textFile_isStoredWithItsUri() = runBlocking<Unit> {
        val id = importer.file("Prima riga\nche continua.", "note.txt", "content://a/1", Format.TEXT)
        assertThat(store.document(id)!!.uri).isEqualTo("content://a/1")
        assertThat(store.blocks(id, 0).single().text).isEqualTo("Prima riga che continua.")
    }

    @Test fun textWithoutWords_failsWithAReason() = runBlocking<Unit> {
        val id = importer.paste("😀 --- 😀", "Senza titolo")
        assertThat(store.document(id)!!.status).isEqualTo(ImportStatus.Failed(TextImporter.NO_TEXT))
    }
}
