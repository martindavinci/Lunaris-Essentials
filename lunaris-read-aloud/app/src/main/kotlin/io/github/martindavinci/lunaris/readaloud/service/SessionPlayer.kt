package io.github.martindavinci.lunaris.readaloud.service

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.player.Step
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The reading as a Media3 player, so that the notification, the lock screen and headset buttons can show
 * and drive it. It plays nothing itself: every command goes to [ReadingSession].
 */
@OptIn(UnstableApi::class)
class SessionPlayer(
    private val session: ReadingSession,
    private val scope: CoroutineScope,
    private val text: (Int) -> String,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    private var ui = session.state.value
    private val watcher: Job = scope.launch {
        session.state.collect {
            ui = it
            invalidateState()
        }
    }

    override fun getState(): State {
        val state = State.Builder().setAvailableCommands(COMMANDS)
        val docId = ui.docId
        if (docId == null || ui.status == Status.Idle) return state.setPlaybackState(Player.STATE_IDLE).build()
        val line = listOfNotNull(text(ui.stateTitle), ui.chapter).joinToString(SEPARATOR)
        val metadata = MediaMetadata.Builder().setTitle(ui.title).setArtist(line).setDisplayTitle(ui.title).build()
        return state
            .setPlaylist(listOf(MediaItemData.Builder(docId).setMediaMetadata(metadata).build()))
            .setPlayWhenReady(ui.reading, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(
                when (ui.status) {
                    Status.Finished -> Player.STATE_ENDED
                    Status.Starting, Status.WaitingForText, is Status.Recovering -> Player.STATE_BUFFERING
                    else -> Player.STATE_READY
                },
            )
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> = act {
        if (playWhenReady) session.resume() else session.pause()
    }

    override fun handleStop(): ListenableFuture<*> = act { session.stop() }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> = act {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> session.skip(Step.SENTENCE, forward = true)
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ->
                session.skip(Step.SENTENCE, forward = false)
            else -> Unit
        }
    }

    override fun handleRelease(): ListenableFuture<*> {
        watcher.cancel()
        return Futures.immediateVoidFuture()
    }

    private fun act(work: suspend () -> Unit): ListenableFuture<*> {
        scope.launch { work() }
        return Futures.immediateVoidFuture()
    }

    private companion object {
        const val SEPARATOR = " · "
        val COMMANDS: Player.Commands = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE, Player.COMMAND_STOP, Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA, Player.COMMAND_RELEASE,
        ).build()
    }
}
