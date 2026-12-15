package io.github.martindavinci.lunaris.readaloud.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/**
 * Asks Android for the audio while reading and turns its answers into [FocusChange]. A call is told apart
 * from other sound by the audio mode, which needs no permission.
 */
class AudioFocusHolder(context: Context, private val onChange: (FocusChange) -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        .setWillPauseWhenDucked(true)
        .setAcceptsDelayedFocusGain(true)
        .setOnAudioFocusChangeListener(::changed)
        .build()
    private var held = false

    fun hold(on: Boolean) {
        if (on == held) return
        held = on
        if (!on) {
            audio.abandonAudioFocusRequest(request)
            return
        }
        when (audio.requestAudioFocus(request)) {
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> onChange(FocusChange.CALL)
            AudioManager.AUDIOFOCUS_REQUEST_FAILED -> onChange(FocusChange.LOSS)
        }
    }

    private fun changed(change: Int) {
        val inCall = audio.mode in CALL_MODES
        onChange(
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> FocusChange.GAIN
                AudioManager.AUDIOFOCUS_LOSS -> if (inCall) FocusChange.CALL else FocusChange.LOSS
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
                    if (inCall) FocusChange.CALL else FocusChange.TRANSIENT
                else -> return
            },
        )
    }

    private companion object {
        val CALL_MODES = setOf(AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE)
    }
}
