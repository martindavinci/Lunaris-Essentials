package io.github.martindavinci.lunaris.readaloud.player

import io.github.martindavinci.lunaris.readaloud.store.Place

enum class PauseReason { USER, CALL, OTHER_AUDIO, HEADPHONES, TIMER, CHAPTER_END }

enum class FailReason { ENGINE_SILENT, NO_TEXT, NO_VOICE, NO_OFFLINE_VOICE }

/** One at a time, and always with a reason the screen and the notification can say. */
sealed interface Status {
    data object Idle : Status
    data object WaitingForText : Status
    data object Starting : Status
    data object Playing : Status
    data class Paused(val reason: PauseReason) : Status
    data class Recovering(val attempt: Int) : Status
    data class Failed(val reason: FailReason) : Status
    data object Finished : Status
}

/**
 * Everything the reading needs to decide. [queue]: utterance ids sent to the engine and not finished, of
 * [generation] only. [deadline]: when the watchdog gives up on the voice. [failures]: of the sentence at
 * [place], reset only when a sentence really ends.
 */
data class ReadingState(
    val book: Book,
    val status: Status = Status.Idle,
    val place: Place = Place(0, 0, 0),
    val generation: Int = 0,
    val queue: List<String> = emptyList(),
    val deadline: Long? = null,
    val failures: Int = 0,
    val normalRate: Float = 1f,
    val boostRate: Float = 3f,
    val boostOn: Boolean = false,
    val stopAtSectionEnd: Boolean = false,
    val networkVoice: Boolean = false,
    val onFallbackVoice: Boolean = false,
    val charsPerSecond: Float = ReadingMachine.SEED_CHARS_PER_SECOND,
    val startedAt: Long? = null,
    /** A new engine was asked for and has not answered yet: no start deadline runs meanwhile. */
    val restarting: Boolean = false,
) {
    val rate: Float get() = if (boostOn) boostRate else normalRate

    /** The voice is wanted now: something is or should be sounding. */
    val isActive: Boolean
        get() = status == Status.Starting || status == Status.Playing || status is Status.Recovering ||
            status == Status.WaitingForText
}

sealed interface ReadingEvent {
    data object Play : ReadingEvent
    data class Pause(val reason: PauseReason) : ReadingEvent
    data class Tap(val place: Place) : ReadingEvent
    data class Skip(val step: Step, val forward: Boolean) : ReadingEvent
    data class SetRates(val normal: Float, val boost: Float) : ReadingEvent
    data object ToggleBoost : ReadingEvent
    /** [playMs]: how long the sentence will sound, when the source knows it (a prepared clip). */
    data class EngineStarted(val id: String, val playMs: Long? = null) : ReadingEvent
    data class EngineDone(val id: String) : ReadingEvent
    data class EngineError(val id: String) : ReadingEvent
    data object NetworkVoiceFailed : ReadingEvent

    /** The engine asked for by [EngineCommand.RecreateEngine] is running again, or ([ok] false) did not start. */
    data class EngineRestarted(val ok: Boolean) : ReadingEvent

    /** The network voice failed and the phone has no offline voice of the same language. */
    data object NoOfflineVoice : ReadingEvent
    data object Tick : ReadingEvent
    data object SleepEnded : ReadingEvent
    data class TextArrived(val book: Book) : ReadingEvent
}

sealed interface EngineCommand {
    data class Speak(val id: String, val text: String, val rate: Float) : EngineCommand
    data object Flush : EngineCommand
    data object RecreateEngine : EngineCommand
    data object FallbackVoice : EngineCommand
    data object PlayAlarm : EngineCommand
    data class SavePlace(val place: Place) : EngineCommand
}
