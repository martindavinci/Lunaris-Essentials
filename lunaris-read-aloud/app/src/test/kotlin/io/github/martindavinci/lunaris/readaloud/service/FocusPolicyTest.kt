package io.github.martindavinci.lunaris.readaloud.service

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.player.PauseReason
import org.junit.Test

class FocusPolicyTest {
    private val policy = FocusPolicy()

    @Test fun call_pausesAndResumesAfter() {
        assertThat(policy.onChange(FocusChange.CALL, reading = true)).isEqualTo(FocusAction.Pause(PauseReason.CALL))
        assertThat(policy.onChange(FocusChange.GAIN, reading = false)).isEqualTo(FocusAction.Resume)
    }

    @Test fun call_whileUserPaused_changesNothing() {
        assertThat(policy.onChange(FocusChange.CALL, reading = false)).isEqualTo(FocusAction.None)
        assertThat(policy.onChange(FocusChange.GAIN, reading = false)).isEqualTo(FocusAction.None)
    }

    @Test fun userPauseDuringCall_cancelsTheResume() {
        policy.onChange(FocusChange.CALL, reading = true)
        policy.userPaused()
        assertThat(policy.onChange(FocusChange.GAIN, reading = false)).isEqualTo(FocusAction.None)
    }

    @Test fun otherApp_pausesForGood() {
        assertThat(policy.onChange(FocusChange.LOSS, reading = true)).isEqualTo(FocusAction.Pause(PauseReason.OTHER_AUDIO))
        assertThat(policy.onChange(FocusChange.GAIN, reading = false)).isEqualTo(FocusAction.None)
    }

    @Test fun transient_pausesAndResumes() {
        assertThat(policy.onChange(FocusChange.TRANSIENT, reading = true)).isEqualTo(FocusAction.Pause(PauseReason.OTHER_AUDIO))
        assertThat(policy.onChange(FocusChange.GAIN, reading = false)).isEqualTo(FocusAction.Resume)
    }

    @Test fun headphonesOut_pausesAndNeverResumes() {
        policy.onChange(FocusChange.TRANSIENT, reading = true)
        assertThat(policy.onChange(FocusChange.HEADPHONES_OUT, reading = false)).isEqualTo(FocusAction.Pause(PauseReason.HEADPHONES))
        assertThat(policy.onChange(FocusChange.GAIN, reading = false)).isEqualTo(FocusAction.None)
    }
}
