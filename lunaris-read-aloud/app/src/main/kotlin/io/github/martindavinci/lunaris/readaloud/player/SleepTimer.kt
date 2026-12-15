package io.github.martindavinci.lunaris.readaloud.player

/** Counts only while the voice reads, and fires once. Has no thread: the service polls it. */
class SleepTimer {
    private var left: Long? = null
    private var runningSince: Long? = null

    /** [millis] null switches it off. */
    fun set(millis: Long?) {
        left = millis
        runningSince = null
    }

    fun run(now: Long) {
        if (left != null && runningSince == null) runningSince = now
    }

    fun hold(now: Long) {
        left = remaining(now)
        runningSince = null
    }

    fun remaining(now: Long): Long? = left?.let { total -> total - (runningSince?.let { now - it } ?: 0L) }

    /** True once, when the time is up. */
    fun poll(now: Long): Boolean {
        val rest = remaining(now) ?: return false
        if (rest > 0) return false
        set(null)
        return true
    }
}
