package io.github.martindavinci.lunaris.readaloud.engine

import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent

/** "Diretta": the engine speaks each sentence itself, at the rate asked. */
class DirectSource(port: TtsPort) : EngineSource(port) {

    override fun enqueue(id: String, text: String, rate: Float) {
        opened(id)
        port.setRate(rate)
        port.speak(text, id)
    }

    override fun flush() {
        forgetOpen()
        port.stop()
    }

    override fun onStart(id: String) {
        if (isOpen(id)) send(ReadingEvent.EngineStarted(id))
    }

    override fun onDone(id: String) {
        if (closed(id)) send(ReadingEvent.EngineDone(id))
    }
}
