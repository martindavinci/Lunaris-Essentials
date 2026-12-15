package io.github.martindavinci.lunaris.readaloud.player

import io.github.martindavinci.lunaris.readaloud.store.Place

/** The small pieces of [ReadingMachine]: utterance ids, the queue window, the speed the voice really has. */
internal object MachineSteps {
    private const val SEPARATOR = ':'
    private const val PARTS = 4
    private const val NEW_SHARE = 0.2f
    private const val SLOWEST = 5f
    private const val FASTEST = 40f
    private const val MILLIS = 1000f
    private const val SLOW_WEIGHT = 3
    private val SLOW_SCRIPTS = setOf(
        Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.HANGUL,
    )

    /**
     * How long [text] sounds, counted in letters of alphabetic prose: a Chinese, Japanese or Korean character
     * is a syllable or more, and a digit is a word once spoken, so each counts as [SLOW_WEIGHT].
     */
    fun spokenLength(text: String): Int = text.sumOf { c ->
        if (c.isDigit() || Character.UnicodeScript.of(c.code) in SLOW_SCRIPTS) SLOW_WEIGHT else 1
    }

    fun id(generation: Int, place: Place) =
        listOf(generation, place.section, place.block, place.sentence).joinToString(SEPARATOR.toString())

    fun parse(id: String): Pair<Int, Place>? {
        val parts = id.split(SEPARATOR).mapNotNull(String::toIntOrNull)
        if (parts.size != PARTS) return null
        return parts[0] to Place(parts[1], parts[2], parts[3])
    }

    /** [from] and the sentences after it, at most [size], never past the end of a section that stops. */
    fun window(state: ReadingState, nav: Navigator, from: Place, size: Int): List<Place> {
        val places = mutableListOf(from)
        while (places.size < size) {
            val last = places.last()
            if (state.stopAtSectionEnd && nav.isLastOfSection(last)) break
            places += nav.next(last, Step.SENTENCE) ?: break
        }
        return places
    }

    /** After a sentence ends: keep [ReadingMachine.QUEUE_AHEAD] sentences sent, adding after the last queued. */
    fun topUp(
        state: ReadingState,
        nav: Navigator,
        speak: (ReadingState, Place, Int) -> List<EngineCommand.Speak>,
    ): Pair<ReadingState, List<EngineCommand>> {
        val queued = state.queue.mapNotNull { parse(it)?.second }
        val from = queued.lastOrNull()?.let { last ->
            if (state.stopAtSectionEnd && nav.isLastOfSection(last)) null else nav.next(last, Step.SENTENCE)
        } ?: if (queued.isEmpty()) state.place else null
        val missing = ReadingMachine.QUEUE_AHEAD - queued.size
        if (from == null || missing <= 0) return state to emptyList()
        val added = speak(state, from, state.generation).take(missing)
        return state.copy(queue = state.queue + added.map { it.id }) to added
    }

    /** Learns how many characters a second the voice really reads at 1x, from a sentence that just ended. */
    fun measure(state: ReadingState, length: Int, now: Long): ReadingState {
        val since = state.startedAt ?: return state
        val seconds = (now - since) / MILLIS
        if (seconds <= 0f || length == 0) return state
        val measured = (length / seconds / state.rate).coerceIn(SLOWEST, FASTEST)
        return state.copy(charsPerSecond = state.charsPerSecond * (1 - NEW_SHARE) + measured * NEW_SHARE)
    }
}
