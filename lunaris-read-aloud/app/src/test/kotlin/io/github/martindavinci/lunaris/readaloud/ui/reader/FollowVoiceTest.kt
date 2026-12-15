package io.github.martindavinci.lunaris.readaloud.ui.reader

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FollowVoiceTest {
    private val viewport = 900

    @Test fun followMovesOnlyOutsideComfortBand() {
        val follow = FollowVoice()
        assertThat(follow.shouldScroll(top = 0, viewport)).isFalse()
        assertThat(follow.shouldScroll(top = 299, viewport)).isFalse()
        assertThat(follow.shouldScroll(top = 301, viewport)).isTrue()
        assertThat(follow.shouldScroll(top = -10, viewport)).isTrue()
        assertThat(follow.shouldScroll(top = null, viewport)).isTrue()
    }

    @Test fun manualScroll_stopsFollowing_andShowsBackChip() {
        val follow = FollowVoice()
        assertThat(follow.showBack).isFalse()
        follow.userScrolled()
        assertThat(follow.showBack).isTrue()
        assertThat(follow.shouldScroll(top = null, viewport)).isFalse()
        follow.backToVoice()
        assertThat(follow.showBack).isFalse()
        assertThat(follow.shouldScroll(top = null, viewport)).isTrue()
    }
}
