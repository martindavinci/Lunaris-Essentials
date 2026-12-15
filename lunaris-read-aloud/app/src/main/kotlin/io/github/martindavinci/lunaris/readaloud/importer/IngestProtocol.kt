package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException
import org.json.JSONObject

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

/** The page side: asked to read a document under an id, it answers through [IngestProtocol.part] or [IngestProtocol.failed]. */
interface IngestPort {
    fun send(id: Int, request: SectionRequest)

    /** A fresh page, after one that stopped answering. */
    fun restart()
    fun close()
}

/**
 * Kotlin's half of the talk with the reading page. Every request has its own id, so an answer that comes
 * too late for its try is dropped. A page that does not answer in time is restarted and asked again; after
 * [TRIES] the document fails with a reason. Long answers come in parts.
 */
class IngestProtocol(private val port: IngestPort, private val timeoutMs: Long = TIMEOUT_MS) : SectionReader {
    private val ids = AtomicInteger()
    private val waiting = ConcurrentHashMap<Int, CompletableDeferred<SectionOutcome>>()
    private val parts = ConcurrentHashMap<Int, Array<String?>>()

    override suspend fun read(request: SectionRequest): SectionOutcome {
        var outcome: SectionOutcome = SectionOutcome.Failed(NO_ANSWER)
        for (attempt in 1..TRIES) {
            if (attempt > 1) port.restart()
            val id = ids.incrementAndGet()
            val answer = CompletableDeferred<SectionOutcome>().also { waiting[id] = it }
            port.send(id, request)
            outcome = withTimeoutOrNull(timeoutMs) { answer.await() } ?: SectionOutcome.Failed(NO_ANSWER)
            waiting.remove(id)
            parts.remove(id)
            if (outcome is SectionOutcome.Read) return outcome
        }
        return outcome
    }

    /** Part [index] of [count] of the answer to [id]. */
    fun part(id: Int, index: Int, count: Int, chunk: String) {
        val answer = waiting[id] ?: return
        if (count !in 1..MAX_PARTS || index !in 0 until count) return answer.fail(BAD_ANSWER)
        val pieces = parts.getOrPut(id) { arrayOfNulls(count) }
        if (pieces.size != count) return answer.fail(BAD_ANSWER)
        pieces[index] = chunk
        if (pieces.any { it == null }) return
        parts.remove(id)
        answer.complete(decode(pieces.joinToString("")))
    }

    fun failed(id: Int, @Suppress("UNUSED_PARAMETER") error: String) {
        waiting[id]?.fail(PAGE_ERROR)
    }

    override fun close() = port.close()

    private fun CompletableDeferred<SectionOutcome>.fail(reason: String) {
        complete(SectionOutcome.Failed(reason))
    }

    private fun decode(json: String): SectionOutcome = try {
        val root = JSONObject(json)
        val list = root.getJSONArray("blocks")
        val blocks = (0 until list.length()).mapNotNull { i ->
            val block = list.getJSONObject(i)
            val kind = KINDS[block.optString("kind")] ?: return@mapNotNull null
            RawBlock(kind, block.optInt("level", 0), block.optString("text"))
        }
        SectionOutcome.Read(blocks, root.optString("lang").ifBlank { null }, root.optBoolean("letters"), root.optBoolean("fellBack"))
    } catch (_: JSONException) {
        SectionOutcome.Failed(BAD_ANSWER)
    }

    companion object {
        const val TRIES = 3
        const val NO_ANSWER = "no_answer"
        const val PAGE_ERROR = "page_error"
        const val BAD_ANSWER = "bad_answer"
        private const val TIMEOUT_MS = 30_000L
        private const val MAX_PARTS = 4096
        private val KINDS = mapOf("heading" to BlockKind.HEADING, "para" to BlockKind.PARAGRAPH, "item" to BlockKind.ITEM, "cell" to BlockKind.CELL)
    }
}
