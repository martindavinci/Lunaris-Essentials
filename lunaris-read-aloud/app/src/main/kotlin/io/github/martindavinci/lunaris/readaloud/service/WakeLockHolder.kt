package io.github.martindavinci.lunaris.readaloud.service

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock

/**
 * Keeps the processor awake while the voice reads with the screen off: the reading app must feed the
 * engine sentence after sentence. Held for a while at a time and renewed while reading goes on, so a
 * forgotten release cannot drain the battery.
 */
class WakeLockHolder(context: Context) {
    private val lock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG).apply { setReferenceCounted(false) }
    private var until = 0L

    fun hold(on: Boolean) {
        if (on) {
            renew()
        } else if (lock.isHeld) {
            lock.release()
            until = 0L
        }
    }

    fun renew() {
        val now = SystemClock.elapsedRealtime()
        if (lock.isHeld && until - now > RENEW_BEFORE_MS) return
        lock.acquire(HOLD_MS)
        until = now + HOLD_MS
    }

    private companion object {
        const val TAG = "LunarisReadAloud:reading"
        const val HOLD_MS = 10 * 60 * 1000L
        const val RENEW_BEFORE_MS = 5 * 60 * 1000L
    }
}
