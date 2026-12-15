package io.github.martindavinci.lunaris.readaloud.service

import io.github.martindavinci.lunaris.readaloud.player.EngineCommand
import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The last [MOST_LINES] things the voice did, to explain a stop. Only kinds and sentence ids: the text of
 * a document never goes in, so the log can be shown or copied without giving away what was read.
 */
class EventLog(private val clock: () -> Long) {
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()
    private val time = SimpleDateFormat("HH:mm:ss", Locale.ROOT)

    fun event(event: ReadingEvent) {
        val line = when (event) {
            is ReadingEvent.EngineStarted -> "EngineStarted ${event.id}"
            is ReadingEvent.EngineDone -> "EngineDone ${event.id}"
            is ReadingEvent.EngineError -> "EngineError ${event.id}"
            is ReadingEvent.Pause -> "Pause ${event.reason}"
            is ReadingEvent.Skip -> "Skip ${event.step} ${if (event.forward) "+" else "-"}"
            is ReadingEvent.Tap -> "Tap ${event.place.section}:${event.place.block}:${event.place.sentence}"
            is ReadingEvent.SetRates -> "SetRates ${event.normal} ${event.boost}"
            is ReadingEvent.TextArrived -> "TextArrived"
            ReadingEvent.Tick -> return
            else -> event.toString()
        }
        add(line)
    }

    fun command(command: EngineCommand) {
        val line = when (command) {
            is EngineCommand.Speak -> "Speak ${command.id} ${command.rate}x"
            is EngineCommand.SavePlace -> return
            else -> command.toString()
        }
        add(line)
    }

    fun note(text: String) = add(text)

    @Synchronized
    private fun add(line: String) {
        _lines.value = (_lines.value + "${time.format(Date(clock()))} $line").takeLast(MOST_LINES)
    }

    companion object {
        const val MOST_LINES = 20
    }
}
