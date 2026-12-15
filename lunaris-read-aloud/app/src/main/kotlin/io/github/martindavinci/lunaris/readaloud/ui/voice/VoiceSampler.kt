package io.github.martindavinci.lunaris.readaloud.ui.voice

import io.github.martindavinci.lunaris.readaloud.engine.TtsListener
import io.github.martindavinci.lunaris.readaloud.engine.TtsPort
import io.github.martindavinci.lunaris.readaloud.engine.VoiceInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [VoiceSource] with an engine of its own, apart from the reading's: it lists the voices and reads a sample,
 * and is shut down with the voice screen.
 */
class VoiceSampler(private val port: TtsPort) : VoiceSource {
    private var ready: CompletableDeferred<Boolean>? = null

    override suspend fun voices(): List<VoiceInfo> {
        val started = ready ?: CompletableDeferred<Boolean>().also { waiting ->
            ready = waiting
            port.start({ ok -> waiting.complete(ok) }, Silent)
        }
        return if (withTimeoutOrNull(INIT_TIMEOUT_MS) { started.await() } == true) port.voices() else emptyList()
    }

    override fun sample(voice: VoiceInfo, text: String, rate: Float) {
        port.stop()
        port.setVoice(voice.name)
        port.setRate(rate)
        port.speak(text, SAMPLE_ID)
    }

    override fun close() = port.shutdown()

    private object Silent : TtsListener {
        override fun onStart(id: String) = Unit
        override fun onDone(id: String) = Unit
        override fun onError(id: String, code: Int) = Unit
    }

    private companion object {
        const val SAMPLE_ID = "sample"
        const val INIT_TIMEOUT_MS = 10_000L
    }
}
