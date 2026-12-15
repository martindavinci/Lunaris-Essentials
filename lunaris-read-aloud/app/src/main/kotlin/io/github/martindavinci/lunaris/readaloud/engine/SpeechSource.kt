package io.github.martindavinci.lunaris.readaloud.engine

import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withTimeoutOrNull

/** The voice the person chose, or none ([name] null): then the best one for the document's [lang]. */
data class VoiceChoice(val name: String?, val lang: String?)

sealed interface OpenResult {
    /** [voice] null: the engine's own default. [replacedMissing]: the chosen voice is no longer installed. */
    data class Ready(val voice: VoiceInfo?, val replacedMissing: Boolean = false) : OpenResult

    /** The phone has no voice for the document's language: reading it with another would be nonsense. */
    data class NoVoice(val lang: String) : OpenResult
    data object EngineFailed : OpenResult
}

/** Where sentences become sound. One per audio mode: [DirectSource] and [PreparedSource]. */
interface SpeechSource {
    val events: Flow<ReadingEvent>
    val usesNetwork: Boolean
    suspend fun open(voice: VoiceChoice, rate: Float): OpenResult
    fun enqueue(id: String, text: String, rate: Float)
    fun flush()

    /** Throws the engine away and starts a new one with the same voice; false if it does not start. */
    suspend fun recreate(): Boolean

    /** After [ReadingEvent.NetworkVoiceFailed]: the offline voice now in use, if there is one. */
    fun useFallbackVoice(): VoiceInfo?
    fun close()
}

/**
 * What both modes share: starting the engine, the voice, and the utterances still open. The voice and the
 * rate are applied again after every init, and a second init (the engine process restarted) fails every
 * open utterance, so the reading machine retries the sentence instead of waiting.
 */
abstract class EngineSource(protected val port: TtsPort) : SpeechSource, TtsListener {
    private val channel = Channel<ReadingEvent>(Channel.UNLIMITED)
    override val events: Flow<ReadingEvent> = channel.receiveAsFlow()
    private val open = LinkedHashSet<String>()
    @Volatile private var catalog = VoiceCatalog(emptyList())
    @Volatile private var voice: VoiceInfo? = null
    @Volatile private var rate = 1f
    @Volatile private var ready: CompletableDeferred<Boolean>? = null
    @Volatile private var initialised = false

    override val usesNetwork: Boolean get() = voice?.network == true

    override suspend fun open(voice: VoiceChoice, rate: Float): OpenResult {
        this.rate = rate
        if (!startEngine()) return OpenResult.EngineFailed
        catalog = VoiceCatalog(port.voices())
        val chosen = catalog.byName(voice.name)
        val best = chosen ?: catalog.bestFor(voice.lang)
        if (best == null && voice.lang != null && catalog.voices.isNotEmpty()) return OpenResult.NoVoice(voice.lang)
        this.voice = best
        applySettings()
        return OpenResult.Ready(this.voice, replacedMissing = voice.name != null && chosen == null)
    }

    override suspend fun recreate(): Boolean {
        port.shutdown()
        initialised = false
        failOpen()
        return startEngine().also { started -> if (started) applySettings() }
    }

    override fun useFallbackVoice(): VoiceInfo? {
        val fallback = voice?.let(catalog::fallbackFor) ?: return null
        voice = fallback
        applySettings()
        return fallback
    }

    override fun close() {
        synchronized(open) { open.clear() }
        port.shutdown()
        channel.close()
    }

    private suspend fun startEngine(): Boolean {
        if (initialised) return true
        val waiting = CompletableDeferred<Boolean>().also { ready = it }
        port.start(::onInit, this)
        return withTimeoutOrNull(INIT_TIMEOUT_MS) { waiting.await() } == true
    }

    private fun onInit(ok: Boolean) {
        if (initialised && ok) {
            applySettings()
            failOpen()
        }
        initialised = initialised || ok
        ready?.complete(ok)
    }

    private fun applySettings() {
        voice?.let { port.setVoice(it.name) }
        port.setRate(rate)
    }

    protected fun opened(id: String) = synchronized(open) { open += id }

    protected fun isOpen(id: String) = synchronized(open) { id in open }

    protected fun closed(id: String) = synchronized(open) { open.remove(id) }

    protected fun forgetOpen() = synchronized(open) { open.clear() }

    /** The engine went away: every utterance it held is reported failed, so the machine makes it again. */
    private fun failOpen() {
        val ids = synchronized(open) { open.filter(::lostWithEngine).also { open.removeAll(it.toSet()) } }
        ids.forEach { send(ReadingEvent.EngineError(it)) }
    }

    /** Whether [id] dies with the engine: yes, unless the source already holds its sound. */
    protected open fun lostWithEngine(id: String): Boolean = true

    protected fun send(event: ReadingEvent) {
        channel.trySend(event)
    }

    /** A network failure of a network voice says so; any other error retries the sentence. */
    override fun onError(id: String, code: Int) {
        if (!closed(id)) return
        val network = code == TtsPort.ERROR_NETWORK || code == TtsPort.ERROR_NETWORK_TIMEOUT
        send(if (network && usesNetwork) ReadingEvent.NetworkVoiceFailed else ReadingEvent.EngineError(id))
    }

    companion object {
        const val INIT_TIMEOUT_MS = 10_000L
    }
}
