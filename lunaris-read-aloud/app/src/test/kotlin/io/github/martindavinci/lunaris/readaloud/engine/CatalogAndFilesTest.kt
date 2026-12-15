package io.github.martindavinci.lunaris.readaloud.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VoiceCatalogTest {
    private val catalog = VoiceCatalog(Voices.all)

    @Test fun networkVoicesListed_afterOffline() {
        assertThat(catalog.voices).containsExactly(Voices.enLocal, Voices.itBetter, Voices.itLocal, Voices.itNetwork).inOrder()
    }

    @Test fun fallbackFor_isTheBestOfflineVoiceOfTheLanguage() {
        assertThat(catalog.fallbackFor(Voices.itNetwork)).isEqualTo(Voices.itBetter)
        assertThat(catalog.fallbackFor(Voices.enLocal)).isEqualTo(Voices.enLocal)
    }

    @Test fun bestFor_prefersTheRegionThenOffline() {
        assertThat(catalog.bestFor("it-IT")).isEqualTo(Voices.itBetter)
        assertThat(catalog.bestFor("en")).isEqualTo(Voices.enLocal)
        assertThat(catalog.bestFor("ja")).isNull()
        assertThat(catalog.bestFor(null)).isNull()
    }
}

class SentenceFilesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun cacheLimit_deletesOldest() {
        val dir = folder.newFolder("speech")
        val files = SentenceFiles(dir)
        val made = (0 until 25).map { i -> files.fileFor("1:0:0:$i").apply { writeText("x") } }
        assertThat(dir.listFiles()!!.size).isEqualTo(SentenceFiles.MOST_FILES)
        assertThat(made.take(5).none { it.exists() }).isTrue()
        assertThat(made.drop(5).all { it.exists() }).isTrue()
    }

    @Test fun leftovers_areDeletedAtStart_andOnClear() {
        val dir = folder.newFolder("speech")
        dir.resolve("old.wav").writeText("x")
        val files = SentenceFiles(dir)
        assertThat(dir.listFiles()!!).isEmpty()
        files.fileFor("1:0:0:0").writeText("x")
        files.clear()
        assertThat(dir.listFiles()!!).isEmpty()
    }

    @Test fun wavDuration_readsTheHeader() {
        val file = folder.newFile("a.wav").apply { writeBytes(FakeEngine.wav(FakeEngine.SAMPLE_RATE)) }
        assertThat(WavLength.millis(file)).isEqualTo(500)
        assertThat(WavLength.millis(folder.newFile("b.wav").apply { writeText("not a wav") })).isEqualTo(0)
    }
}
