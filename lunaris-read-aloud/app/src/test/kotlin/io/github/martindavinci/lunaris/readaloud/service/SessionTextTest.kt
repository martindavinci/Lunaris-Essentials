package io.github.martindavinci.lunaris.readaloud.service

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.player.FailReason
import io.github.martindavinci.lunaris.readaloud.player.PauseReason
import io.github.martindavinci.lunaris.readaloud.player.Status
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Test

class SessionTextTest {
    private val english: Map<String, String> = listOf("strings_reading.xml", "strings_recovery.xml").flatMap { name ->
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/values/$name"))
        val nodes = xml.getElementsByTagName("string")
        (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("name").nodeValue to nodes.item(it).textContent }
    }.toMap()

    private fun nameOf(id: Int) = R.string::class.java.fields.first { it.getInt(null) == id }.name

    private val every = listOf(Status.Idle, Status.WaitingForText, Status.Starting, Status.Playing, Status.Recovering(1),
        Status.Finished) + PauseReason.entries.map(Status::Paused) + FailReason.entries.map(Status::Failed)

    @Test fun stateText_neverBlankWhileNotPlaying() {
        every.forEach { status ->
            val text = english[nameOf(SessionText.title(status))]
            assertWithMessage("$status").that(text.isNullOrBlank()).isFalse()
        }
    }

    @Test fun everyStop_offersAWayOn() {
        assertThat(SessionText.action(Status.Failed(FailReason.NO_VOICE))).isEqualTo(UiAction.VOICE_SETTINGS)
        assertThat(SessionText.action(Status.Failed(FailReason.ENGINE_SILENT))).isEqualTo(UiAction.RETRY)
        assertThat(SessionText.action(Status.Paused(PauseReason.CALL))).isEqualTo(UiAction.RESUME)
        assertThat(SessionText.action(Status.Playing)).isEqualTo(UiAction.PAUSE)
        assertThat(SessionText.action(Status.Finished)).isEqualTo(UiAction.RESTART)
    }

    @Test fun offlineVoiceInUse_isSaid() {
        val text = english[nameOf(SessionText.title(Status.Playing, offlineVoice = true))]
        assertThat(text).contains("offline voice")
    }
}
