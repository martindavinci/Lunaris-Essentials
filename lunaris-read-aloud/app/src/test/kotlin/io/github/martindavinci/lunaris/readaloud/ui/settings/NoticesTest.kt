package io.github.martindavinci.lunaris.readaloud.ui.settings

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/** The licenses screen shows assets/licenses/NOTICES.txt: it must cover what the app bundles. */
class NoticesTest {
    private val notices = File("src/main/assets/licenses/NOTICES.txt").readText()

    @Test fun startsWithTheAppLicense() {
        assertThat(notices).startsWith("Lunaris Read Aloud is copyright 2026 Martin DaVinci")
        assertThat(notices).contains("GNU General Public License, version 3 or later")
    }

    @Test fun namesTheDirectDependencies() {
        listOf(
            "Compose", "datastore", "Dagger and Hilt", "Kotlin standard library", "kotlinx.coroutines", "Room",
            "sqlite", "Media3", "Guava", "commonmark-java",
        )
            .forEach { assertThat(notices).contains(it) }
    }

    @Test fun includesTheBsdLicenseOfCommonmark() {
        assertThat(notices).contains("BSD-2-Clause: commonmark-java")
        assertThat(notices).contains("Copyright (c) 2015, Atlassian Pty Ltd")
    }

    @Test fun includesTheFontLicense() {
        assertThat(notices).contains("Literata")
        assertThat(notices).contains("SIL OPEN FONT LICENSE Version 1.1")
    }

    @Test fun namesTheBookTextExtraction() {
        assertThat(notices).contains("MochiReader")
        assertThat(notices).contains("assets/ingest/speech")
    }

    @Test fun includesPdfJsAndItsData() {
        assertThat(notices).contains("PDF.js (pdfjs-dist) - Copyright Mozilla Foundation")
        listOf("standard_fonts/LICENSE_FOXIT", "standard_fonts/LICENSE_LIBERATION", "cmaps/LICENSE").forEach { license ->
            val text = File("src/main/assets/ingest/pdfjs/$license").readText().trim()
            assertThat(notices).contains(text.lines().first { it.isNotBlank() }.trim())
            assertThat(notices).contains(text.lines().last { it.isNotBlank() }.trim())
        }
    }

    @Test fun includesTheApacheLicense() {
        assertThat(notices).contains("Apache License\n                           Version 2.0")
        assertThat(notices).contains("END OF TERMS AND CONDITIONS")
    }
}
