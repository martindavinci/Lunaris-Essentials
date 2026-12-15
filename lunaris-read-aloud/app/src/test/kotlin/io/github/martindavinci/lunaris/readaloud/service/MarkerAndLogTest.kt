package io.github.martindavinci.lunaris.readaloud.service

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.player.EngineCommand
import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import org.junit.Test

class DeathMarkerTest {
    private class MemoryFlag : MarkerStore {
        override var docId: Long? = null
    }

    @Test fun wasReadingFlag_survivesDeath() {
        val flag = MemoryFlag()
        DeathMarker(flag).reading(docId = 7)
        // A new process: the flag is still there, so Android stopped the reading.
        val next = DeathMarker(flag)
        assertThat(next.takeAtLaunch()).isEqualTo(7L)
        assertThat(next.takeAtLaunch()).isNull()
    }

    @Test fun stoppedOrPaused_isNotADeath() {
        val flag = MemoryFlag()
        DeathMarker(flag).apply { reading(7); stopped() }
        assertThat(DeathMarker(flag).takeAtLaunch()).isNull()
    }
}

class EventLogTest {
    @Test fun eventLog_keepsLast20_withoutDocumentText() {
        val log = EventLog { 0L }
        repeat(30) { log.command(EngineCommand.Speak("1:0:0:$it", "Testo segreto $it", 1f)) }
        log.event(ReadingEvent.EngineDone("1:0:0:29"))
        val lines = log.lines.value
        assertThat(lines).hasSize(EventLog.MOST_LINES)
        assertThat(lines.joinToString("\n")).doesNotContain("segreto")
        assertThat(lines.last()).contains("EngineDone 1:0:0:29")
        assertThat(lines.first()).contains("Speak 1:0:0:11")
    }
}
