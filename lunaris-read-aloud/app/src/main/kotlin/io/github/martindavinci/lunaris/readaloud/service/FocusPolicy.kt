package io.github.martindavinci.lunaris.readaloud.service

import io.github.martindavinci.lunaris.readaloud.player.PauseReason

/** What happened to the sound around the reading. */
enum class FocusChange { CALL, TRANSIENT, LOSS, HEADPHONES_OUT, GAIN }

sealed interface FocusAction {
    data class Pause(val reason: PauseReason) : FocusAction
    data object Resume : FocusAction
    data object None : FocusAction
}

/**
 * When the reading stops for other sound and when it comes back. A call or a short sound (a navigator, a
 * voice message) pauses and resumes; another app that takes the audio for good, or headphones pulled
 * out, only pause. Nothing resumes what the person paused.
 */
class FocusPolicy {
    private var resumeOnGain = false

    fun onChange(change: FocusChange, reading: Boolean): FocusAction {
        if (change == FocusChange.GAIN) {
            val resume = resumeOnGain
            resumeOnGain = false
            return if (resume) FocusAction.Resume else FocusAction.None
        }
        if (change == FocusChange.HEADPHONES_OUT) {
            resumeOnGain = false
            return FocusAction.Pause(PauseReason.HEADPHONES)
        }
        if (!reading) return FocusAction.None
        resumeOnGain = change != FocusChange.LOSS
        return FocusAction.Pause(if (change == FocusChange.CALL) PauseReason.CALL else PauseReason.OTHER_AUDIO)
    }

    fun userPaused() {
        resumeOnGain = false
    }

    /** True while the reading waits for the sound to come back: the focus request must stay. */
    val waitingToResume: Boolean get() = resumeOnGain
}
