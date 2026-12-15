package io.github.martindavinci.lunaris.readaloud.engine

import android.content.Context
import android.net.Uri
import android.os.Handler
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Sentence files played back to back with ExoPlayer. Create it on the main thread: the player lives on the
 * looper of the thread that builds it, and every call is posted there. Audio focus is not ExoPlayer's job here:
 * the reading service decides what a call or another app's sound does to the reading.
 */
class ExoClipPlayer(context: Context) : ClipPlayer {
    private val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            false,
        )
        addListener(Events())
    }
    private val handler = Handler(player.applicationLooper)
    private var announced: String? = null

    override var listener: ClipListener? = null

    override fun add(clip: Clip, speed: Float, wanted: () -> Boolean) {
        handler.post {
            // A flush posted after this add was asked for has already run here: the clip is no longer wanted.
            if (!wanted()) return@post
            player.addMediaItem(MediaItem.Builder().setUri(Uri.fromFile(clip.file)).setMediaId(clip.id).build())
            player.setPlaybackSpeed(speed)
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(player.mediaItemCount - 1, 0)
            if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) player.prepare()
            player.play()
        }
    }

    override fun clear() {
        handler.post {
            announced = null
            player.stop()
            player.clearMediaItems()
        }
    }

    override fun release() {
        handler.post { player.release() }
    }

    private fun currentId(): String? = player.currentMediaItem?.mediaId

    private inner class Events : Player.Listener {
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                announced?.let { listener?.ended(it) }
                // Played items are dropped so the playlist stays a few files long.
                if (player.currentMediaItemIndex > 0) player.removeMediaItems(0, player.currentMediaItemIndex)
            }
            announceStart()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) announceStart()
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) {
                announced?.let { listener?.ended(it) }
                announced = null
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            currentId()?.let { listener?.failed(it) }
            announced = null
            player.clearMediaItems()
        }

        private fun announceStart() {
            val id = currentId() ?: return
            if (id == announced || !player.isPlaying) return
            announced = id
            listener?.started(id)
        }
    }
}
