package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import org.junit.Test

class MarkdownBlocksTest {

    @Test fun headings_startSections() {
        val doc = MarkdownBlocks.parse("Intro.\n\n# Uno\n\nTesto uno.\n\n### Sotto\n\nAncora.\n\n## Due\n\nTesto due.")
        assertThat(doc.sections.map { it.title }).containsExactly(null, "Uno", "Due").inOrder()
        assertThat(doc.sections[1].blocks.map { it.kind })
            .containsExactly(BlockKind.HEADING, BlockKind.PARAGRAPH, BlockKind.HEADING, BlockKind.PARAGRAPH).inOrder()
        assertThat(doc.sections[1].blocks[2].level).isEqualTo(3)
    }

    @Test fun fencedCode_becomesCode() {
        val doc = MarkdownBlocks.parse("Testo.\n\n```kotlin\nval x = 1\n```")
        val code = doc.sections.single().blocks.last()
        assertThat(code.kind).isEqualTo(BlockKind.CODE)
        assertThat(code.text).isEqualTo("val x = 1")
    }

    @Test fun wikiLinks_readTheirLabel() {
        val doc = MarkdownBlocks.parse("Vedi [[Nota lunga|la nota]] e [[Altra]].")
        assertThat(doc.sections.single().blocks.single().text).isEqualTo("Vedi la nota e Altra.")
    }

    @Test fun linksAndEmphasis_readTheirText() {
        val doc = MarkdownBlocks.parse("Un **forte** e un [link](https://x.org) con `codice`.")
        assertThat(doc.sections.single().blocks.single().text).isEqualTo("Un forte e un link con codice.")
    }

    @Test fun listItems_areItems() {
        val doc = MarkdownBlocks.parse("- primo\n- secondo")
        assertThat(doc.sections.single().blocks.map { it.kind }).containsExactly(BlockKind.ITEM, BlockKind.ITEM)
    }

    @Test fun frontMatter_givesTheLanguage_andIsNotRead() {
        val doc = MarkdownBlocks.parse("---\nlang: it\ntitle: Prova\n---\nTesto.")
        assertThat(doc.lang).isEqualTo("it")
        assertThat(doc.sections.single().blocks.map { it.text }).containsExactly("Testo.")
    }

    @Test fun falseFrontMatter_losesNoText() {
        val doc = MarkdownBlocks.parse("---\nNon e front matter, solo una riga.\n---\nTesto.")
        val text = doc.sections.flatMap { it.blocks }.joinToString(" ") { it.text }
        assertThat(text).contains("Non e front matter, solo una riga.")
        assertThat(text).contains("Testo.")
    }
}
