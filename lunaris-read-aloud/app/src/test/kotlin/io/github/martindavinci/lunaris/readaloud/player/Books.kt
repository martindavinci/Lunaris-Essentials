package io.github.martindavinci.lunaris.readaloud.player

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.StoredBlock

/** Small books for the tests: each block is one string of sentences ending in ". ". */
object Books {
    fun block(text: String, kind: BlockKind = BlockKind.PARAGRAPH): StoredBlock {
        val ranges = mutableListOf<IntRange>()
        var start = 0
        while (start < text.length) {
            val end = text.indexOf(". ", start).let { if (it < 0) text.length else it + 1 }
            ranges += start until end
            start = end + 1
        }
        return StoredBlock(kind, 0, text, if (kind == BlockKind.CODE) emptyList() else ranges, anchor = "")
    }

    fun of(vararg sections: List<String>, complete: Boolean = true) =
        Book(sections.map { blocks -> blocks.map { block(it) } }, complete)

    /** Two sections: "A1. A2." and "A3." then "B1. B2.". */
    val two = of(listOf("A1. A2.", "A3."), listOf("B1. B2."))
}
