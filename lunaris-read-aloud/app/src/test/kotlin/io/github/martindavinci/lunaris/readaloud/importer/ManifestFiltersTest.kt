package io.github.martindavinci.lunaris.readaloud.importer

import com.google.common.truth.Truth.assertThat
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Test
import org.w3c.dom.Element

/** "Open with" and "Share" offer the app for every format it reads. */
class ManifestFiltersTest {
    private val android = "http://schemas.android.com/apk/res/android"

    private fun typesFor(action: String): Set<String> {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val xml = factory.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val filters = xml.getElementsByTagName("intent-filter")
        return (0 until filters.length).map { filters.item(it) as Element }
            .filter { filter ->
                val actions = filter.getElementsByTagName("action")
                (0 until actions.length).any { (actions.item(it) as Element).getAttributeNS(android, "name") == action }
            }
            .flatMap { filter ->
                val data = filter.getElementsByTagName("data")
                (0 until data.length).map { (data.item(it) as Element).getAttributeNS(android, "mimeType") }
            }
            .filter(String::isNotEmpty).toSet()
    }

    @Test fun openWith_offersEveryFormat() {
        assertThat(typesFor("android.intent.action.VIEW"))
            .containsAtLeast("text/plain", "text/markdown", "application/epub+zip", "application/pdf", "application/octet-stream")
    }

    @Test fun share_offersEveryFormat() {
        assertThat(typesFor("android.intent.action.SEND"))
            .containsAtLeast("text/plain", "text/markdown", "application/epub+zip", "application/pdf")
    }
}
