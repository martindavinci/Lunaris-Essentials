package io.github.martindavinci.lunaris.readaloud.importer

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** One document of the book to read: [spine] is its place in the reading order. */
data class SectionRequest(val spine: Int, val path: String, val mediaType: String, val lang: String?)

sealed interface SectionOutcome {
    /** [hasLetters]: the file had words, whether or not any block came out of it. */
    data class Read(val blocks: List<RawBlock>, val lang: String?, val hasLetters: Boolean, val fellBack: Boolean) : SectionOutcome
    data class Failed(val reason: String) : SectionOutcome
}

/** Reads the book's documents one at a time. */
interface SectionReader {
    suspend fun read(request: SectionRequest): SectionOutcome
    fun close()
}

fun interface SectionReaders {
    suspend fun open(archive: SafeArchive): SectionReader
}

/** What the page is asked: one document of a book, or a whole PDF. */
sealed interface IngestCall {
    data class Section(val request: SectionRequest) : IngestCall
    data class Pdf(val password: String?) : IngestCall
}

/** The page side: asked under an id, it answers through [IngestProtocol.part] or [IngestProtocol.failed]. */
interface IngestPort {
    fun send(id: Int, call: IngestCall)

    /** A fresh page, after one that stopped answering. */
    fun restart()
    fun close()
}

/**
 * Kotlin's half of the talk with the reading page. Every request has its own id, so an answer that comes
 * too late for its try is dropped. A page that does not answer in time is restarted and asked again; after
 * the last try the request fails with a reason. Long answers come in parts.
 */
class IngestProtocol(
    private val port: IngestPort,
    private val timeoutMs: Long = TIMEOUT_MS,
    private val pdfTimeoutMs: Long = PDF_TIMEOUT_MS,
) : SectionReader {
    private val ids = AtomicInteger()
    private val waiting = ConcurrentHashMap<Int, CompletableDeferred<String?>>()
    private val parts = ConcurrentHashMap<Int, Array<String?>>()
    private val failures = ConcurrentHashMap<Int, String>()

    override suspend fun read(request: SectionRequest): SectionOutcome =
        ask(IngestCall.Section(request), timeoutMs, TRIES, IngestAnswers::section) { SectionOutcome.Failed(it) }

    /** A whole PDF is read in one go: it gets a longer wait, and one try more after a page that died. */
    suspend fun pdf(password: String?): PdfOutcome =
        ask(IngestCall.Pdf(password), pdfTimeoutMs, PDF_TRIES, IngestAnswers::pdf) { PdfOutcome.Failed(it) }

    private suspend fun <T> ask(call: IngestCall, timeout: Long, tries: Int, decode: (String) -> T?, failed: (String) -> T): T {
        var reason = NO_ANSWER
        for (attempt in 1..tries) {
            if (attempt > 1) port.restart()
            val id = ids.incrementAndGet()
            val answer = CompletableDeferred<String?>().also { waiting[id] = it }
            port.send(id, call)
            val json = withTimeoutOrNull(timeout) { answer.await() }
            waiting.remove(id)
            parts.remove(id)
            val error = failures.remove(id)
            reason = when {
                json != null -> return decode(json) ?: failed(BAD_ANSWER)
                error != null -> error
                else -> NO_ANSWER
            }
        }
        return failed(reason)
    }

    /** Part [index] of [count] of the answer to [id]. */
    fun part(id: Int, index: Int, count: Int, chunk: String) {
        val answer = waiting[id] ?: return
        if (count !in 1..MAX_PARTS || index !in 0 until count) return fail(id, BAD_ANSWER)
        val pieces = parts.getOrPut(id) { arrayOfNulls(count) }
        if (pieces.size != count) return fail(id, BAD_ANSWER)
        pieces[index] = chunk
        if (pieces.any { it == null }) return
        parts.remove(id)
        answer.complete(pieces.joinToString(""))
    }

    fun failed(id: Int, @Suppress("UNUSED_PARAMETER") error: String) = fail(id, PAGE_ERROR)

    private fun fail(id: Int, reason: String) {
        val answer = waiting[id] ?: return
        failures[id] = reason
        answer.complete(null)
    }

    override fun close() = port.close()

    companion object {
        const val TRIES = 3
        const val NO_ANSWER = "no_answer"
        const val PAGE_ERROR = "page_error"
        const val BAD_ANSWER = "bad_answer"
        const val PDF_TRIES = 2
        private const val TIMEOUT_MS = 30_000L
        private const val PDF_TIMEOUT_MS = 5 * 60_000L
        private const val MAX_PARTS = 4096
    }
}
