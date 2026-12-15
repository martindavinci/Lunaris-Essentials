package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import kotlinx.coroutines.runBlocking
import org.junit.Test

class IngestProtocolTest {
    private val request = SectionRequest(spine = 3, path = "OEBPS/ch3.xhtml", mediaType = "application/xhtml+xml", lang = "it")
    private val answer = """{"lang":"it","letters":true,"fellBack":false,"blocks":[{"kind":"heading","level":2,"text":"Il ritorno"},{"kind":"para","text":"Uno. Due."}]}"""

    /** A page that answers through [protocol], or stays silent for the first [silentTries] requests. */
    private inner class FakePage(private val silentTries: Int = 0, private val parts: Int = 1, private val reply: String = answer) : IngestPort {
        lateinit var protocol: IngestProtocol
        val sent = mutableListOf<Int>()
        val calls = mutableListOf<IngestCall>()
        var restarts = 0
        override fun send(id: Int, call: IngestCall) {
            sent += id
            calls += call
            if (sent.size <= silentTries) return
            val size = (reply.length + parts - 1) / parts
            reply.chunked(size).forEachIndexed { i, chunk -> protocol.part(id, i, parts, chunk) }
        }
        override fun restart() {
            restarts++
        }
        override fun close() = Unit
    }

    private fun protocol(page: FakePage) = IngestProtocol(page, timeoutMs = 50).also { page.protocol = it }

    @Test fun answer_becomesBlocks() = runBlocking<Unit> {
        val outcome = protocol(FakePage(parts = 3)).read(request) as SectionOutcome.Read
        assertThat(outcome.blocks).containsExactly(RawBlock(BlockKind.HEADING, 2, "Il ritorno"), RawBlock(BlockKind.PARAGRAPH, 0, "Uno. Due.")).inOrder()
        assertThat(outcome.lang).isEqualTo("it")
        assertThat(outcome.hasLetters).isTrue()
    }

    @Test fun lostAck_retriesThenFailsWithReason() = runBlocking<Unit> {
        val page = FakePage(silentTries = Int.MAX_VALUE)
        val outcome = protocol(page).read(request)
        assertThat(outcome).isEqualTo(SectionOutcome.Failed(IngestProtocol.NO_ANSWER))
        assertThat(page.sent).hasSize(IngestProtocol.TRIES)
        assertThat(page.sent.toSet()).hasSize(IngestProtocol.TRIES)
        assertThat(page.restarts).isEqualTo(IngestProtocol.TRIES - 1)
    }

    @Test fun lostAckOnce_thenTheRetryAnswers() = runBlocking<Unit> {
        val page = FakePage(silentTries = 1)
        val protocol = protocol(page)
        assertThat(protocol.read(request)).isInstanceOf(SectionOutcome.Read::class.java)
        // A late answer to the first try belongs to no one and is dropped.
        protocol.part(page.sent.first(), 0, 1, answer)
        assertThat(page.sent).hasSize(2)
    }

    @Test fun pdfAnswer_becomesChapters() = runBlocking<Unit> {
        val reply = """{"title":"Il registro","lang":"it","columns":true,"emptyPages":[2],"chapters":[{"title":"Uno","blocks":[{"kind":"heading","level":1,"text":"Uno","page":0},{"kind":"paragraph","text":"Testo.","page":1}]},{"title":null,"blocks":[]}]}"""
        val page = FakePage(reply = reply)
        val outcome = protocol(page).pdf("Lunaris-2026") as PdfOutcome.Read
        assertThat(page.calls.single()).isEqualTo(IngestCall.Pdf("Lunaris-2026"))
        assertThat(outcome.title).isEqualTo("Il registro")
        assertThat(outcome.columns).isTrue()
        assertThat(outcome.emptyPages).containsExactly(2)
        assertThat(outcome.chapters.map { it.title }).containsExactly("Uno", null).inOrder()
        assertThat(outcome.chapters[0].blocks).containsExactly(PdfBlock(BlockKind.HEADING, 1, "Uno", 0), PdfBlock(BlockKind.PARAGRAPH, 0, "Testo.", 1)).inOrder()
    }

    @Test fun pdfErrors_sayWhy() = runBlocking<Unit> {
        assertThat(protocol(FakePage(reply = """{"error":"password"}""")).pdf(null)).isEqualTo(PdfOutcome.Locked(wrong = false))
        assertThat(protocol(FakePage(reply = """{"error":"wrong-password"}""")).pdf("x")).isEqualTo(PdfOutcome.Locked(wrong = true))
        assertThat(protocol(FakePage(reply = """{"error":"no-text"}""")).pdf(null)).isEqualTo(PdfOutcome.Scan)
    }

    @Test fun pageError_isRetried_thenReported() = runBlocking<Unit> {
        lateinit var protocol: IngestProtocol
        val page = object : IngestPort {
            override fun send(id: Int, call: IngestCall) = protocol.failed(id, "TypeError: boom")
            override fun restart() = Unit
            override fun close() = Unit
        }
        protocol = IngestProtocol(page, timeoutMs = 50)
        assertThat(protocol.read(request)).isEqualTo(SectionOutcome.Failed(IngestProtocol.PAGE_ERROR))
    }
}
