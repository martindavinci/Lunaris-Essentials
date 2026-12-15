package io.github.martindavinci.lunaris.readaloud.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat

/** Headphones pulled out: the reading must not go on out loud. Listens only while reading. */
class NoisyReceiver(private val context: Context, private val onNoisy: () -> Unit) : BroadcastReceiver() {
    private var registered = false

    fun listen(on: Boolean) {
        if (on == registered) return
        registered = on
        if (on) {
            ContextCompat.registerReceiver(
                context, this, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } else {
            context.unregisterReceiver(this)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onNoisy()
    }
}
