package io.github.martindavinci.lunaris.readaloud.service

import io.github.martindavinci.lunaris.readaloud.player.Step
import io.github.martindavinci.lunaris.readaloud.store.Place
import kotlinx.coroutines.flow.StateFlow

/** What the screens may ask of the reading. [ReadingSession] does it; the screen tests use a fake. */
interface ReadingControls {
    val state: StateFlow<SessionUi>
    val log: EventLog
    suspend fun play(docId: Long, place: Place?)
    suspend fun resume()
    suspend fun pause()
    suspend fun stop()
    suspend fun tap(place: Place)
    suspend fun skip(step: Step, forward: Boolean)
    suspend fun toggleBoost()
    suspend fun setSleepTimer(millis: Long?)
}
