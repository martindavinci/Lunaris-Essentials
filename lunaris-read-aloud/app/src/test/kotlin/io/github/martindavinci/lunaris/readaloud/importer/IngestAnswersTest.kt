package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import org.junit.Test

class IngestAnswersTest {
    @Test fun codeAndFormulaBlocks_areKept() {
        val json = """{"lang":"it","letters":true,"fellBack":false,"blocks":[
            {"kind":"para","level":0,"text":"Testo."},{"kind":"code","level":0,"text":"val x = 1"},
            {"kind":"formula","level":0,"text":"a=2"}]}"""
        val read = IngestAnswers.section(json) as SectionOutcome.Read
        assertThat(read.blocks.map { it.kind }).containsExactly(BlockKind.PARAGRAPH, BlockKind.CODE, BlockKind.FORMULA).inOrder()
        assertThat(read.blocks[1].text).isEqualTo("val x = 1")
    }
}
