package io.github.martindavinci.lunaris.readaloud.engine

import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import java.io.File

/** One sentence as sound, ready to play. */
data class Clip(val id: String, val file: File, val durationMs: Long)

interface ClipListener {
    fun started(id: String)
    fun ended(id: String)
    fun failed(id: String)
}

/** Plays clips one after another at one speed. [ExoClipPlayer] on the device. */
interface ClipPlayer {
    var listener: ClipListener?
    fun add(clip: Clip, speed: Float)
    fun clear()
    fun release()
}

/**
 * "Preparata": the engine writes each sentence to a file at no more than [MAX_ENGINE_RATE], and the player
 * speeds it up the rest of the way. A sentence is open from the request until the player ends it.
 */
class PreparedSource(
    port: TtsPort,
    private val files: SentenceFiles,
    private val player: ClipPlayer,
) : EngineSource(port), ClipListener {
    private val speeds = HashMap<String, Float>()

    init {
        player.listener = this
    }

    override fun enqueue(id: String, text: String, rate: Float) {
        val engineRate = minOf(rate, MAX_ENGINE_RATE)
        synchronized(speeds) { speeds[id] = rate / engineRate }
        opened(id)
        port.setRate(engineRate)
        port.synthesize(text, id, files.fileFor(id))
    }

    override fun flush() {
        forgetOpen()
        synchronized(speeds) { speeds.clear() }
        port.stop()
        player.clear()
    }

    override fun close() {
        player.release()
        super.close()
        files.clear()
    }

    override fun onStart(id: String) = Unit

    /** The file is written: played if it has sound and nobody flushed it meanwhile. */
    override fun onDone(id: String) {
        if (!isOpen(id)) return
        val speed = synchronized(speeds) { speeds.remove(id) } ?: return
        val file = files.fileFor(id)
        val duration = WavLength.millis(file)
        if (duration <= 0) {
            if (closed(id)) send(ReadingEvent.EngineError(id))
            return
        }
        player.add(Clip(id, file, duration), speed)
    }

    override fun started(id: String) {
        if (isOpen(id)) send(ReadingEvent.EngineStarted(id))
    }

    override fun ended(id: String) {
        if (closed(id)) send(ReadingEvent.EngineDone(id))
    }

    override fun failed(id: String) {
        if (closed(id)) send(ReadingEvent.EngineError(id))
    }

    companion object {
        const val MAX_ENGINE_RATE = 2f
    }
}
