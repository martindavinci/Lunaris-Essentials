package io.github.martindavinci.lunaris.readaloud.ui.player

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReaderBarTest {
    @Test fun chapterProgress_isTheShareOfSentencesReached() {
        assertThat(chapterProgress(sentence = 9, sentences = 97)).isWithin(1e-4f).of(9f / 97)
        assertThat(chapterProgress(sentence = 0, sentences = 0)).isEqualTo(0f)
        assertThat(chapterProgress(sentence = 120, sentences = 97)).isEqualTo(1f)
    }

    @Test fun pullUp_opensOncePastTheThreshold() {
        val pull = PullUp(threshold = 40f)
        assertThat(pull.drag(-30f)).isFalse()
        assertThat(pull.drag(-15f)).isTrue()
        assertThat(pull.drag(-50f)).isFalse()
        pull.reset()
        assertThat(pull.drag(-41f)).isTrue()
    }

    @Test fun pullDown_neverOpens() {
        val pull = PullUp(threshold = 40f)
        assertThat(pull.drag(100f)).isFalse()
        assertThat(pull.drag(-60f)).isFalse()
    }
}
