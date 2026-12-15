package io.github.martindavinci.lunaris.readaloud.player

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SleepTimerTest {
    private val minute = 60_000L

    @Test fun sleepTimer_countsOnlyWhilePlaying() {
        val timer = SleepTimer()
        timer.set(15 * minute)
        timer.run(now = 0)
        timer.hold(now = 10 * minute)
        assertThat(timer.poll(now = 100 * minute)).isFalse()
        timer.run(now = 100 * minute)
        assertThat(timer.poll(now = 104 * minute)).isFalse()
        assertThat(timer.poll(now = 105 * minute)).isTrue()
    }

    @Test fun firesOnce() {
        val timer = SleepTimer()
        timer.set(minute)
        timer.run(now = 0)
        assertThat(timer.poll(now = 2 * minute)).isTrue()
        assertThat(timer.poll(now = 3 * minute)).isFalse()
    }

    @Test fun remaining_andOff() {
        val timer = SleepTimer()
        assertThat(timer.remaining(now = 0)).isNull()
        timer.set(30 * minute)
        timer.run(now = 0)
        assertThat(timer.remaining(now = 10 * minute)).isEqualTo(20 * minute)
        timer.set(null)
        assertThat(timer.poll(now = 99 * minute)).isFalse()
    }
}
