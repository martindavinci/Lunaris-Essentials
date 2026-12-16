package io.github.martindavinci.lunaris.readaloud.ui.player

/** A vertical drag on the reader's bar: [drag] says true once, when it has gone [threshold] px upwards. */
class PullUp(private val threshold: Float) {
    private var total = 0f
    private var opened = false

    fun drag(delta: Float): Boolean {
        total += delta
        if (opened || total > -threshold) return false
        opened = true
        return true
    }

    fun reset() {
        total = 0f
        opened = false
    }
}
