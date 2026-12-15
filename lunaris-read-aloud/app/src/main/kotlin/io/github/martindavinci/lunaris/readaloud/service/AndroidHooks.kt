package io.github.martindavinci.lunaris.readaloud.service

import android.content.Context
import android.content.Intent
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the session needs from Android: the service, the wake lock, audio focus and the tone. */
interface SessionHooks {
    fun reading(on: Boolean)
    fun holdFocus(on: Boolean)
    fun stillReading()
    fun alarm()
}

/** [SessionHooks] on the device. The session comes through a provider: it needs these hooks to be made. */
class AndroidHooks(
    private val context: Context,
    private val session: Provider<ReadingSession>,
    private val scope: CoroutineScope,
) : SessionHooks {
    private val wakeLock = WakeLockHolder(context)
    private val tone = FailureTone()
    private val focus = AudioFocusHolder(context) { change -> scope.launch { session.get().focusChanged(change) } }
    private val noisy = NoisyReceiver(context) { scope.launch { session.get().focusChanged(FocusChange.HEADPHONES_OUT) } }

    override fun reading(on: Boolean) {
        if (on) startService()
        wakeLock.hold(on)
        noisy.listen(on)
    }

    override fun holdFocus(on: Boolean) = focus.hold(on)

    override fun stillReading() = wakeLock.renew()

    override fun alarm() = tone.play()

    /** The service shows the notification and keeps the app alive with the screen off. */
    private fun startService() {
        try {
            context.startService(Intent(context, ReadingService::class.java))
        } catch (_: IllegalStateException) {
            // Started from the background (a resume after a call): the service is already running then.
        }
    }
}
