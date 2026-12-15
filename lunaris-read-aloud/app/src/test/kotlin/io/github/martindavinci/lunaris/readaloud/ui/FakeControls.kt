package io.github.martindavinci.lunaris.readaloud.ui

import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.player.Step
import io.github.martindavinci.lunaris.readaloud.service.EventLog
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.service.SessionText
import io.github.martindavinci.lunaris.readaloud.service.SessionUi
import io.github.martindavinci.lunaris.readaloud.store.Place
import kotlinx.coroutines.flow.MutableStateFlow

/** A reading session that only remembers what it was asked. */
class FakeControls : ReadingControls {
    override val state = MutableStateFlow(SessionUi())
    override val log = EventLog { 0L }
    val played = mutableListOf<Long>()
    val tapped = mutableListOf<Place>()
    var sleep: Long? = null
    var paused = 0

    fun reading(title: String) {
        state.value = SessionUi(docId = 99, title = title, status = Status.Playing,
            action = SessionText.action(Status.Playing), rate = 3.4f)
    }

    override suspend fun play(docId: Long, place: Place?) {
        played += docId
    }
    override suspend fun resume() = Unit
    override suspend fun pause() {
        paused++
    }
    override suspend fun stop() = Unit
    override suspend fun tap(place: Place) {
        tapped += place
    }
    override suspend fun skip(step: Step, forward: Boolean) = Unit
    override suspend fun toggleBoost() = Unit
    override suspend fun setSleepTimer(millis: Long?) {
        sleep = millis
    }
}
