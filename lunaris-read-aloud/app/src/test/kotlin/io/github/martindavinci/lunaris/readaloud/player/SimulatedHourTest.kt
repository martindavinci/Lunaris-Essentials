package io.github.martindavinci.lunaris.readaloud.player

import com.google.common.truth.Truth.assertWithMessage
import kotlin.random.Random
import org.junit.Test

/**
 * An hour of reading against an engine that misbehaves at random. After every event: Playing means a
 * sentence is outstanding or a watchdog deadline is armed, so the app can never sit silent while saying
 * it reads.
 */
class SimulatedHourTest {

    @Test fun invariantHolds_forAnHourOfFaults() {
        val book = Books.of(*Array(20) { s -> List(30) { b -> "S$s B$b one. S$s B$b two. S$s B$b three." } })
        val machine = ReadingMachine(codeWord = "codice")
        val random = Random(seed = 42)
        var state = ReadingState(book = book)
        var now = 0L
        val outstanding = ArrayDeque<String>()

        fun apply(event: ReadingEvent) {
            val (next, commands) = machine.reduce(state, event, now)
            state = next
            commands.forEach { command ->
                when (command) {
                    EngineCommand.Flush, EngineCommand.RecreateEngine -> outstanding.clear()
                    is EngineCommand.Speak -> outstanding.addLast(command.id)
                    else -> Unit
                }
            }
            if (state.status == Status.Playing) {
                assertWithMessage("silent Playing at $now after $event")
                    .that(outstanding.isNotEmpty() || state.deadline != null).isTrue()
            }
            // The session answers every restart, as ReadingSession does once the new engine is up or gave up.
            if (EngineCommand.RecreateEngine in commands) apply(ReadingEvent.EngineRestarted(random.nextInt(10) > 0))
        }

        apply(ReadingEvent.Play)
        while (now < HOUR) {
            now += random.nextLong(50, 900)
            val head = outstanding.firstOrNull()
            when (random.nextInt(100)) {
                in 0..39 -> head?.let { apply(ReadingEvent.EngineStarted(it)) }
                in 40..74 -> head?.let { apply(ReadingEvent.EngineDone(it)); outstanding.removeFirstOrNull() }
                in 75..77 -> head?.let { apply(ReadingEvent.EngineError(it)) }
                in 78..80 -> outstanding.removeFirstOrNull() // a callback lost on the way
                in 81..82 -> apply(ReadingEvent.Pause(PauseReason.CALL))
                in 83..88 -> if (state.status is Status.Paused || state.status is Status.Failed || state.status == Status.Finished) apply(ReadingEvent.Play)
                in 89..90 -> apply(ReadingEvent.ToggleBoost)
                else -> apply(ReadingEvent.Tick)
            }
            if (state.status == Status.Finished) apply(ReadingEvent.Tap(book.let { Navigator(it, "codice").first() }))
        }
    }

    private companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
