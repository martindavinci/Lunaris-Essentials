package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.Text
import org.commonmark.parser.Parser

/** A block before sentence splitting. */
data class RawBlock(val kind: BlockKind, val level: Int, val text: String)

data class RawSection(val title: String?, val blocks: List<RawBlock>)

data class RawDocument(val lang: String?, val sections: List<RawSection>)

/**
 * Markdown as blocks to read: headings of level 1 and 2 start a section (a chapter of the contents), code is
 * kept to be shown but not read, links read their words, Obsidian links their label. Front matter is taken
 * out only when every line of it is a `key: value`, so a text that merely starts with a rule loses nothing.
 */
object MarkdownBlocks {
    private const val SECTION_LEVEL = 2
    private val frontMatter = Regex("""\A---\r?\n((?:[A-Za-z_][\w-]*:.*\r?\n)+)---\r?\n""")
    private val langLine = Regex("""(?m)^(?:lang|language):\s*["']?([^"'\s]+)""")
    private val wikiLabelled = Regex("""\[\[([^\]|\n]+)\|([^\]\n]+)]]""")
    private val wiki = Regex("""\[\[([^\]\n]+)]]""")
    private val spaces = Regex("""\s+""")
    private val parser: Parser = Parser.builder().build()

    fun parse(markdown: String): RawDocument {
        val front = frontMatter.find(markdown)
        val lang = front?.groupValues?.get(1)?.let { langLine.find(it)?.groupValues?.get(1) }
        val body = (if (front != null) markdown.substring(front.range.last + 1) else markdown)
            .replace(wikiLabelled, "$2").replace(wiki, "$1")
        val sections = mutableListOf<RawSection>()
        var title: String? = null
        var blocks = mutableListOf<RawBlock>()
        fun close() {
            if (blocks.isNotEmpty()) sections += RawSection(title, blocks)
            blocks = mutableListOf()
        }
        var node = parser.parse(body).firstChild
        while (node != null) {
            if (node is Heading && node.level <= SECTION_LEVEL) {
                close()
                title = inline(node)
            }
            collect(node, blocks)
            node = node.next
        }
        close()
        return RawDocument(lang, sections)
    }

    private fun collect(node: Node, into: MutableList<RawBlock>, inItem: Boolean = false) {
        when (node) {
            is Heading -> into += RawBlock(BlockKind.HEADING, node.level, inline(node))
            is Paragraph -> into += RawBlock(if (inItem) BlockKind.ITEM else BlockKind.PARAGRAPH, 0, inline(node))
            is FencedCodeBlock -> into += RawBlock(BlockKind.CODE, 0, node.literal.trimEnd())
            is IndentedCodeBlock -> into += RawBlock(BlockKind.CODE, 0, node.literal.trimEnd())
            is BulletList, is OrderedList, is BlockQuote, is ListItem -> {
                var child = node.firstChild
                while (child != null) {
                    collect(child, into, inItem || node is ListItem)
                    child = child.next
                }
            }
            else -> Unit // HTML blocks and rules are not read.
        }
    }

    private fun inline(node: Node): String {
        val text = StringBuilder()
        fun walk(n: Node) {
            when (n) {
                is Text -> text.append(n.literal)
                is Code -> text.append(n.literal)
                is SoftLineBreak, is HardLineBreak -> text.append(' ')
                is Image -> Unit
                else -> {
                    var child = n.firstChild
                    while (child != null) {
                        walk(child)
                        child = child.next
                    }
                }
            }
        }
        walk(node)
        return text.toString().replace(spaces, " ").trim()
    }
}
