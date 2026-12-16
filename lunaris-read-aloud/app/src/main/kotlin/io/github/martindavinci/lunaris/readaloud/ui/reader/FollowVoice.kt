package io.github.martindavinci.lunaris.readaloud.ui.reader

/**
 * Whether the text scrolls along with the voice. It stays still while the sentence read is in the upper
 * third of the screen, and stops following as soon as the person scrolls by hand, until "Back to the
 * voice" is tapped or, with the setting on, the voice reaches a new paragraph.
 */
class FollowVoice {
    var following: Boolean = true
        private set

    val showBack: Boolean get() = !following

    private var block: Int? = null

    /**
     * The voice is at [block]. With [onEachParagraph], a new paragraph read while [playing] brings the following
     * back, unless the text is [scrolling] under the person's finger: then it waits for the paragraph after.
     */
    fun voiceAt(block: Int?, playing: Boolean, onEachParagraph: Boolean, scrolling: Boolean) {
        val moved = block != this.block
        this.block = block
        if (moved && playing && onEachParagraph && !scrolling) following = true
    }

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
