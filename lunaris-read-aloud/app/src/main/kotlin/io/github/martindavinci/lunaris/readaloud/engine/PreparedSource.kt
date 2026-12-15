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

    /** [wanted] is asked again on the player's own thread, right before the clip joins the playlist. */
    fun add(clip: Clip, speed: Float, wanted: () -> Boolean)
    fun clear()
    fun release()
}

/**
 * "Preparata": the engine writes each sentence to a file at no more than [MAX_ENGINE_RATE], and the player
 * speeds it up the rest of the way. A sentence is open from the request until the player ends it; once its
 * file is in the player it no longer needs the engine, so a restart of the engine leaves it playing.
 */
class PreparedSource(
    port: TtsPort,
    private val files: SentenceFiles,
    private val player: ClipPlayer,
) : EngineSource(port), ClipListener {
    private val speeds = HashMap<String, Float>()
    private val playMs = HashMap<String, Long>()
    private val inPlayer = HashSet<String>()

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
        synchronized(speeds) {
            speeds.clear()
            playMs.clear()
            inPlayer.clear()
        }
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
        synchronized(speeds) {
            playMs[id] = (duration / speed).toLong()
            inPlayer += id
        }
        player.add(Clip(id, file, duration), speed) { isOpen(id) }
    }

    override fun lostWithEngine(id: String) = synchronized(speeds) { id !in inPlayer }

    override fun started(id: String) {
        if (isOpen(id)) send(ReadingEvent.EngineStarted(id, synchronized(speeds) { playMs.remove(id) }))
    }

    override fun ended(id: String) {
        synchronized(speeds) { inPlayer -= id }
        if (closed(id)) send(ReadingEvent.EngineDone(id))
    }

    override fun failed(id: String) {
        synchronized(speeds) { inPlayer -= id }
        if (closed(id)) send(ReadingEvent.EngineError(id))
    }

    companion object {
        const val MAX_ENGINE_RATE = 2f
    }
}
