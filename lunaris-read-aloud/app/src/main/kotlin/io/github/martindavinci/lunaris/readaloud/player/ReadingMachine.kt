package io.github.martindavinci.lunaris.readaloud.player

import io.github.martindavinci.lunaris.readaloud.player.EngineCommand.Flush
import io.github.martindavinci.lunaris.readaloud.player.EngineCommand.SavePlace
import io.github.martindavinci.lunaris.readaloud.store.Place

/**
 * Decides what the voice does, and nothing else: no Android, no clock, no thread. Every utterance id carries
 * the generation it was sent in, and any jump, speed change or pause starts a new one, so a late callback
 * can never move the reading. A watchdog deadline is armed whenever the voice is wanted: a lost callback or
 * a dead engine becomes "Recovering", then "Failed" with a tone, never silence.
 */
class ReadingMachine(private val codeWord: String) {
    private var cached: Pair<Book, Navigator>? = null

    private fun nav(book: Book): Navigator =
        cached?.takeIf { it.first === book }?.second ?: Navigator(book, codeWord).also { cached = book to it }

    fun reduce(state: ReadingState, event: ReadingEvent, now: Long): Pair<ReadingState, List<EngineCommand>> {
        val nav = nav(state.book)
        return when (event) {
            ReadingEvent.Play -> play(state, nav, now)
            is ReadingEvent.Pause -> if (state.isActive) stop(state, Status.Paused(event.reason)) else state to emptyList()
            ReadingEvent.SleepEnded -> if (state.isActive) stop(state, Status.Paused(PauseReason.TIMER)) else state to emptyList()
            is ReadingEvent.Tap -> moveTo(state, nav, nav.nearest(event.place), now)
            is ReadingEvent.Skip -> {
                val target = if (event.forward) nav.next(state.place, event.step) else nav.previous(state.place, event.step)
                target?.let { moveTo(state, nav, it, now) } ?: (state to emptyList())
            }
            is ReadingEvent.SetRates -> restartIfActive(state.copy(normalRate = event.normal, boostRate = event.boost), nav, now)
            ReadingEvent.ToggleBoost -> restartIfActive(state.copy(boostOn = !state.boostOn), nav, now)
            ReadingEvent.NetworkVoiceFailed -> {
                val switched = state.copy(onFallbackVoice = true, networkVoice = false)
                if (!state.isActive) switched to emptyList()
                else start(switched, nav, state.place, now).let { (s, c) -> s to listOf(EngineCommand.FallbackVoice) + c }
            }
            is ReadingEvent.EngineStarted -> ifCurrent(state, event.id) { place -> started(state, nav, place, now) }
            is ReadingEvent.EngineDone -> ifCurrent(state, event.id) { place -> done(state, nav, event.id, place, now) }
            is ReadingEvent.EngineError -> ifCurrent(state, event.id) { fail(state, nav, now) }
            ReadingEvent.Tick -> if (state.deadline != null && now > state.deadline) fail(state, nav, now) else state to emptyList()
            is ReadingEvent.TextArrived -> arrived(state.copy(book = event.book), nav(event.book), now)
        }
    }

    private fun play(state: ReadingState, nav: Navigator, now: Long): Pair<ReadingState, List<EngineCommand>> {
        if (nav.isEmpty) return state.copy(status = Status.Failed(FailReason.NO_TEXT)) to emptyList()
        if (state.isActive) return state to emptyList()
        val from = if (state.status == Status.Finished) nav.first() else nav.nearest(state.place)
        return start(state.copy(failures = 0), nav, from, now)
    }

    private fun moveTo(state: ReadingState, nav: Navigator, place: Place, now: Long) =
        if (state.isActive) start(state.copy(failures = 0), nav, place, now)
        else state.copy(place = place) to listOf(SavePlace(place))

    private fun restartIfActive(state: ReadingState, nav: Navigator, now: Long) =
        if (state.isActive) start(state, nav, state.place, now) else state to emptyList()

    /** Flushes whatever was queued and sends [place] and the sentences after it, in a new generation. */
    private fun start(state: ReadingState, nav: Navigator, place: Place, now: Long): Pair<ReadingState, List<EngineCommand>> {
        val generation = state.generation + 1
        val speaks = window(state, nav, place, generation)
        val next = state.copy(
            status = Status.Starting, place = place, generation = generation, queue = speaks.map { it.id },
            deadline = now + startTimeout(state), startedAt = null,
        )
        return next to listOf<EngineCommand>(Flush) + speaks
    }

    private fun stop(state: ReadingState, status: Status) = state.copy(
        status = status, generation = state.generation + 1, queue = emptyList(), deadline = null, startedAt = null,
    ) to listOf(Flush, SavePlace(state.place))

    private fun started(state: ReadingState, nav: Navigator, place: Place, now: Long) = state.copy(
        status = Status.Playing, place = place, startedAt = now,
        deadline = now + endTimeout(state, nav.text(place)),
    ) to listOf<EngineCommand>(SavePlace(place))

    private fun done(state: ReadingState, nav: Navigator, id: String, place: Place, now: Long): Pair<ReadingState, List<EngineCommand>> {
        val measured = MachineSteps.measure(state, nav.text(place).length, now)
        val rest = state.queue.dropWhile { it != id }.drop(1)
        val next = nav.next(place, Step.SENTENCE)
        val after = measured.copy(failures = 0, queue = rest, startedAt = null)
        return when {
            next == null && state.book.complete ->
                after.copy(status = Status.Finished, place = place, deadline = null) to listOf(SavePlace(place))
            next == null -> after.copy(status = Status.WaitingForText, place = place, deadline = null) to emptyList()
            state.stopAtSectionEnd && nav.isLastOfSection(place) ->
                stop(after.copy(place = next), Status.Paused(PauseReason.CHAPTER_END))
            else -> MachineSteps.topUp(after.copy(place = next, deadline = now + startTimeout(state)), nav) { s, p, g ->
                window(s, nav, p, g)
            }
        }
    }

    private fun fail(state: ReadingState, nav: Navigator, now: Long): Pair<ReadingState, List<EngineCommand>> {
        val failures = state.failures + 1
        if (failures >= MAX_ATTEMPTS) {
            return state.copy(
                status = Status.Failed(FailReason.ENGINE_SILENT), failures = failures, generation = state.generation + 1,
                queue = emptyList(), deadline = null,
            ) to listOf(Flush, EngineCommand.PlayAlarm, SavePlace(state.place))
        }
        val (restarted, commands) = start(state.copy(failures = failures), nav, state.place, now)
        return restarted.copy(status = Status.Recovering(failures)) to
            listOf<EngineCommand>(EngineCommand.RecreateEngine) + commands.filterNot { it == Flush }
    }

    private fun arrived(state: ReadingState, nav: Navigator, now: Long): Pair<ReadingState, List<EngineCommand>> {
        if (state.status != Status.WaitingForText) return state to emptyList()
        val next = nav.next(state.place, Step.SENTENCE)
        return when {
            next != null -> start(state, nav, next, now)
            state.book.complete -> state.copy(status = Status.Finished) to listOf(SavePlace(state.place))
            else -> state to emptyList()
        }
    }

    private fun window(state: ReadingState, nav: Navigator, from: Place, generation: Int) =
        MachineSteps.window(state, nav, from, QUEUE_AHEAD).map { place ->
            EngineCommand.Speak(MachineSteps.id(generation, place), nav.text(place), state.rate)
        }

    private inline fun ifCurrent(
        state: ReadingState,
        id: String,
        act: (Place) -> Pair<ReadingState, List<EngineCommand>>,
    ): Pair<ReadingState, List<EngineCommand>> {
        val (generation, place) = MachineSteps.parse(id) ?: return state to emptyList()
        return if (generation == state.generation && id in state.queue) act(place) else state to emptyList()
    }

    private fun startTimeout(state: ReadingState) = if (state.networkVoice) NETWORK_START_TIMEOUT_MS else START_TIMEOUT_MS

    private fun endTimeout(state: ReadingState, text: String): Long {
        val seconds = text.length / (state.charsPerSecond * state.rate)
        return (seconds * END_SLACK * MILLIS).toLong() + END_GRACE_MS
    }

    companion object {
        const val QUEUE_AHEAD = 2
        const val MAX_ATTEMPTS = 3
        const val START_TIMEOUT_MS = 3_000L
        const val NETWORK_START_TIMEOUT_MS = 8_000L
        const val END_GRACE_MS = 3_000L
        const val END_SLACK = 1.5f
        const val SEED_CHARS_PER_SECOND = 15f
        private const val MILLIS = 1000
    }
}
