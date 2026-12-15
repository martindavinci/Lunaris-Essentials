package io.github.martindavinci.lunaris.readaloud.service

import androidx.annotation.StringRes
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.player.FailReason
import io.github.martindavinci.lunaris.readaloud.player.Navigator
import io.github.martindavinci.lunaris.readaloud.player.ReadingState
import io.github.martindavinci.lunaris.readaloud.player.PauseReason
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SectionInfo

/** What the main button does now. */
enum class UiAction { PLAY, PAUSE, RESUME, RETRY, RESTART, VOICE_SETTINGS }

/** The reading as the screen and the notification show it: the same words in both places. */
data class SessionUi(
    val docId: Long? = null,
    val title: String = "",
    val chapter: String? = null,
    val status: Status = Status.Idle,
    @param:StringRes val stateTitle: Int = SessionText.title(Status.Idle),
    val detail: String = "",
    val action: UiAction = UiAction.PLAY,
    val progress: Float = 0f,
    val boostOn: Boolean = false,
    val rate: Float = 1f,
    val place: Place? = null,
    val onFallbackVoice: Boolean = false,
    /** The person stopped the reading: the notification and the service go away. */
    val stopped: Boolean = false,
    /** Chapters stored so far: it grows while a book is still being imported. */
    val sections: Int = 0,
) {
    val reading: Boolean get() = action == UiAction.PAUSE
}

object SessionText {
    fun ui(doc: DocumentRecord?, sections: List<SectionInfo>, state: ReadingState, nav: Navigator, stopped: Boolean): SessionUi {
        val place = state.place
        return SessionUi(
            docId = doc?.id, title = doc?.title.orEmpty(), chapter = sections.getOrNull(place.section)?.title,
            status = state.status, stateTitle = title(state.status, state.onFallbackVoice),
            detail = if (nav.isEmpty) "" else nav.text(nav.nearest(place)), action = action(state.status),
            progress = nav.progress(place), boostOn = state.boostOn, rate = state.rate, place = place,
            onFallbackVoice = state.onFallbackVoice, stopped = stopped, sections = sections.size,
        )
    }

    /** [offlineVoice]: the network voice failed and an offline one reads instead, which the person is told. */
    @StringRes
    fun title(status: Status, offlineVoice: Boolean = false): Int = when (status) {
        Status.Idle -> R.string.state_idle
        Status.WaitingForText -> R.string.state_waiting
        Status.Starting -> R.string.state_starting
        Status.Playing -> if (offlineVoice) R.string.state_playing_offline_voice else R.string.state_playing
        is Status.Recovering -> R.string.state_recovering
        Status.Finished -> R.string.state_finished
        is Status.Paused -> when (status.reason) {
            PauseReason.USER -> R.string.state_paused
            PauseReason.CALL -> R.string.state_paused_call
            PauseReason.OTHER_AUDIO -> R.string.state_paused_other_audio
            PauseReason.HEADPHONES -> R.string.state_paused_headphones
            PauseReason.TIMER -> R.string.state_paused_timer
            PauseReason.CHAPTER_END -> R.string.state_paused_chapter_end
        }
        is Status.Failed -> when (status.reason) {
            FailReason.ENGINE_SILENT -> R.string.state_failed_engine
            FailReason.NO_TEXT -> R.string.state_failed_no_text
            FailReason.NO_VOICE -> R.string.state_failed_no_voice
            FailReason.NO_OFFLINE_VOICE -> R.string.state_failed_no_offline_voice
        }
    }

    fun action(status: Status): UiAction = when (status) {
        Status.Idle -> UiAction.PLAY
        Status.Starting, Status.Playing, Status.WaitingForText, is Status.Recovering -> UiAction.PAUSE
        is Status.Paused -> UiAction.RESUME
        Status.Finished -> UiAction.RESTART
        is Status.Failed -> if (status.reason == FailReason.NO_VOICE) UiAction.VOICE_SETTINGS else UiAction.RETRY
    }
}
