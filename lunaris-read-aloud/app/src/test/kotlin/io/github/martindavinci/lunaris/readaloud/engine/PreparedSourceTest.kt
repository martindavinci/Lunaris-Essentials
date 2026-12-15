package io.github.martindavinci.lunaris.readaloud.engine

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PreparedSourceTest {
    @get:Rule val folder = TemporaryFolder()

    /** [later]: adds wait for [runLater], as on the device where they are posted to the player's thread. */
    private class FakeClips : ClipPlayer {
        val clips = mutableListOf<Pair<Clip, Float>>()
        var clears = 0
        var later = false
        private val pending = mutableListOf<() -> Unit>()
        override var listener: ClipListener? = null
        override fun add(clip: Clip, speed: Float, wanted: () -> Boolean) {
            val add = { if (wanted()) clips += clip to speed }
            if (later) pending += add else add()
        }
        fun runLater() = pending.toList().also { pending.clear() }.forEach { it() }
        override fun clear() {
            clears++
        }
        override fun release() = Unit
    }

    private val engine = FakeEngine(Voices.all)
    private val clips = FakeClips()
    private val source by lazy { PreparedSource(engine, SentenceFiles(folder.newFolder("speech")), clips) }

    @Test fun engineRate_isCappedAt2_andThePlayerDoesTheRest() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 3f)
        assertThat(engine.requests.single().rate).isEqualTo(2f)
        assertThat(clips.clips.single().second).isEqualTo(1.5f)
        source.enqueue("1:0:0:1", "Ancora.", 1.25f)
        assertThat(engine.requests.last().rate).isEqualTo(1.25f)
        assertThat(clips.clips.last().second).isEqualTo(1f)
    }

    @Test fun prepared_durationFromFileSize() = runBlocking<Unit> {
        engine.dataBytes = FakeEngine.SAMPLE_RATE * 2 * 3 / 2 // 1.5 s of 16-bit mono
        source.open(VoiceChoice(null, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        assertThat(clips.clips.single().first.durationMs).isEqualTo(1500)
    }

    @Test fun emptyFile_isAnError() = runBlocking<Unit> {
        engine.dataBytes = 0
        source.open(VoiceChoice(null, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        assertThat(clips.clips).isEmpty()
        assertThat(source.events.take(1).toList()).containsExactly(ReadingEvent.EngineError("1:0:0:0"))
    }

    @Test fun playerEvents_becomeReadingEvents() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        clips.listener!!.started("1:0:0:0")
        clips.listener!!.ended("1:0:0:0")
        assertThat(source.events.take(2).toList())
            .containsExactly(ReadingEvent.EngineStarted("1:0:0:0", playMs = 1000), ReadingEvent.EngineDone("1:0:0:0")).inOrder()
    }

    @Test fun fileFinishedAfterFlush_isNotPlayed() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        engine.finish = false
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        source.flush()
        engine.done("1:0:0:0")
        assertThat(clips.clips).isEmpty()
        assertThat(clips.clears).isEqualTo(1)
        assertThat(engine.stops).isEqualTo(1)
    }

    @Test fun secondInit_reportsTheOpenSynthesis() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        engine.finish = false
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        engine.init()
        assertThat(source.events.take(1).toList()).containsExactly(ReadingEvent.EngineError("1:0:0:0"))
    }

    @Test fun startedClip_saysHowLongItPlays() = runBlocking<Unit> {
        engine.dataBytes = FakeEngine.SAMPLE_RATE * 2 * 3 / 2 // 1.5 s at the engine's rate
        source.open(VoiceChoice(null, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 3f) // engine at 2x, player at 1.5x
        clips.listener!!.started("1:0:0:0")
        assertThat(source.events.take(1).toList()).containsExactly(ReadingEvent.EngineStarted("1:0:0:0", playMs = 1000))
    }

    @Test fun fileReadyJustBeforeFlush_isNotPlayedAfterIt() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        clips.later = true
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        source.flush()
        clips.runLater()
        assertThat(clips.clips).isEmpty()
    }

    @Test fun restartedEngine_keepsTheClipAlreadyPlaying() = runBlocking<Unit> {
        source.open(VoiceChoice(null, "it"), 1f)
        source.enqueue("1:0:0:0", "Ciao.", 1f)
        engine.finish = false
        source.enqueue("1:0:0:1", "Ancora.", 1f)
        source.recreate()
        clips.listener!!.ended("1:0:0:0")
        assertThat(source.events.take(2).toList())
            .containsExactly(ReadingEvent.EngineError("1:0:0:1"), ReadingEvent.EngineDone("1:0:0:0")).inOrder()
    }
}
