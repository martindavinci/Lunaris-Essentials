package io.github.martindavinci.lunaris.readaloud.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import io.github.martindavinci.lunaris.readaloud.MainActivity
import io.github.martindavinci.lunaris.readaloud.R
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the reading alive with the screen off or the app closed, and shows it in a notification with
 * previous, play/pause, next, Boost and stop. Swiping the app away from recents keeps it reading
 * (decision 11); the notification's stop ends it.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class ReadingService : MediaSessionService() {
    @Inject lateinit var reading: ReadingSession
    private val scope = MainScope()
    private var media: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = SessionPlayer(reading, scope, ::getString)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val session = MediaSession.Builder(this, player).setCallback(Callback()).setSessionActivity(open).build()
        media = session
        // Nothing binds this service: the reading starts it. Without this the notification never shows.
        addSession(session)
        scope.launch {
            reading.state.collect { ui ->
                session.setMediaButtonPreferences(buttons(ui.boostOn))
                if (ui.stopped) stopSelf()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = media

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!reading.state.value.reading) stopSelf()
    }

    override fun onDestroy() {
        media?.run {
            player.release()
            release()
        }
        media = null
        scope.cancel()
        super.onDestroy()
    }

    private fun buttons(boostOn: Boolean) = listOf(
        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(if (boostOn) R.drawable.ic_boost_on else R.drawable.ic_boost)
            .setDisplayName(getString(R.string.action_boost))
            .setSessionCommand(SessionCommand(BOOST, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build(),
        CommandButton.Builder(CommandButton.ICON_STOP)
            .setDisplayName(getString(R.string.action_stop))
            .setSessionCommand(SessionCommand(STOP, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build(),
    )

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(BOOST, Bundle.EMPTY))
                .add(SessionCommand(STOP, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(commands).build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                BOOST -> scope.launch { reading.toggleBoost() }
                STOP -> scope.launch { reading.stop() }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private companion object {
        const val BOOST = "io.github.martindavinci.lunaris.readaloud.BOOST"
        const val STOP = "io.github.martindavinci.lunaris.readaloud.STOP"
    }
}
