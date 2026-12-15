package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IncomingTextTest {
    private fun send(text: String?, subject: String? = null) =
        IncomingText.classify(IncomingText.Request(action = SEND, mime = "text/plain", text = text, subject = subject))

    @Test fun urlOnly_isOnlyLink() {
        assertThat(send("https://example.com/x")).isEqualTo(Incoming.OnlyLink("https://example.com/x"))
        assertThat(send("  https://example.com/x \n", subject = "Pagina")).isEqualTo(Incoming.OnlyLink("https://example.com/x"))
    }

    @Test fun selectionWithUrl_isText() {
        val text = "Il porto era vuoto. https://example.com/x"
        assertThat(send(text)).isEqualTo(Incoming.Text(text, null))
    }

    @Test fun blank_isEmpty() {
        assertThat(send("  \n ")).isEqualTo(Incoming.Empty)
        assertThat(send(null)).isEqualTo(Incoming.Empty)
    }

    @Test fun processText_isText() {
        val request = IncomingText.Request(action = PROCESS, mime = "text/plain", text = "Una frase.")
        assertThat(IncomingText.classify(request)).isEqualTo(Incoming.Text("Una frase.", null))
    }

    @Test fun streamOrView_isAFile() {
        val shared = IncomingText.Request(action = SEND, mime = "text/markdown", stream = "content://a/1")
        assertThat(IncomingText.classify(shared)).isEqualTo(Incoming.File("content://a/1", "text/markdown"))
        val view = IncomingText.Request(action = VIEW, mime = "text/plain", data = "content://a/2")
        assertThat(IncomingText.classify(view)).isEqualTo(Incoming.File("content://a/2", "text/plain"))
    }

    @Test fun ownOrNonContentUris_areRefused() {
        val file = IncomingText.Request(action = VIEW, mime = "text/plain", data = "file:///sdcard/a.txt")
        assertThat(IncomingText.classify(file)).isEqualTo(Incoming.Empty)
    }

    @Test fun launcher_isNothing() {
        assertThat(IncomingText.classify(IncomingText.Request(action = "android.intent.action.MAIN"))).isEqualTo(Incoming.Empty)
    }

    private companion object {
        const val SEND = "android.intent.action.SEND"
        const val VIEW = "android.intent.action.VIEW"
        const val PROCESS = "android.intent.action.PROCESS_TEXT"
    }
}
