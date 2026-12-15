package io.github.martindavinci.lunaris.readaloud.ui.reader

/**
 * Whether the text scrolls along with the voice. It stays still while the sentence read is in the upper
 * third of the screen, and stops following as soon as the person scrolls by hand, until "Back to the
 * voice" is tapped.
 */
class FollowVoice {
    var following: Boolean = true
        private set

    val showBack: Boolean get() = !following

    fun userScrolled() {
        following = false
    }

    fun backToVoice() {
        following = true
    }

    /** [top]: where the block being read starts on screen, null when it is not on screen. */
    fun shouldScroll(top: Int?, viewport: Int): Boolean {
        if (!following) return false
        if (top == null) return true
        return top < 0 || top > viewport / COMFORT_PARTS
    }

    private companion object {
        const val COMFORT_PARTS = 3
    }
}
