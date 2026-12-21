package io.github.martindavinci.lunaris.readaloud.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "test.preferences_pb") })
    }

    @After fun tearDown() = runBlocking { scope.coroutineContext.job.cancelAndJoin() }

    @Test fun defaults_matchDesign() = runBlocking {
        val settings = store.settings.first()
        assertThat(settings).isEqualTo(AppSettings())
        assertThat(settings.normalRate).isEqualTo(1.0f)
        assertThat(settings.boostRate).isEqualTo(2.5f)
        assertThat(settings.boostOn).isFalse()
        assertThat(settings.audioMode).isEqualTo(AudioMode.PREPARED)
        assertThat(settings.alarmOnFailure).isTrue()
        assertThat(settings.stopAtChapterEnd).isFalse()
        assertThat(settings.followEachParagraph).isTrue()
        assertThat(settings.textScale).isEqualTo(1.0f)
    }

    @Test fun rates_areClampedTo_halfTo4x() = runBlocking {
        store.setNormalRate(0.1f)
        store.setBoostRate(9f)
        val settings = store.settings.first()
        assertThat(settings.normalRate).isEqualTo(0.5f)
        assertThat(settings.boostRate).isEqualTo(4.0f)
    }

    @Test fun choices_areKept() = runBlocking {
        store.setTheme(ThemeMode.DARK)
        store.setBoostOn(true)
        store.setAudioMode(AudioMode.DIRECT)
        store.setAlarmOnFailure(false)
        store.setStopAtChapterEnd(true)
        store.setFollowEachParagraph(false)
        store.setTextScale(1.3f)
        assertThat(store.settings.first()).isEqualTo(
            AppSettings(
                theme = ThemeMode.DARK,
                boostOn = true,
                audioMode = AudioMode.DIRECT,
                alarmOnFailure = false,
                stopAtChapterEnd = true,
                followEachParagraph = false,
                textScale = 1.3f,
            ),
        )
    }

    @Test fun currentRate_followsBoost() {
        assertThat(AppSettings(normalRate = 1.6f, boostRate = 3.4f).currentRate).isEqualTo(1.6f)
        assertThat(AppSettings(normalRate = 1.6f, boostRate = 3.4f, boostOn = true).currentRate).isEqualTo(3.4f)
    }
}
