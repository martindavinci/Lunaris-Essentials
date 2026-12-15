package io.github.martindavinci.lunaris.readaloud.importer

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Small EPUB files written for the tests: a container, a package, a nav and chapters. */
object EpubFixture {
    const val OPF_PATH = "OEBPS/content.opf"

    data class Chapter(val id: String, val path: String, val body: String, val linear: Boolean = true)

    fun chapters(vararg bodies: String) = bodies.mapIndexed { i, body -> Chapter("c$i", "text/ch$i.xhtml", body) }

    fun write(file: File, chapters: List<Chapter>, lang: String? = "it", extra: Map<String, String> = emptyMap(), nav: Boolean = true): File {
        val entries = linkedMapOf(
            "mimetype" to "application/epub+zip",
            "META-INF/container.xml" to CONTAINER,
            OPF_PATH to opf(chapters, lang, nav),
        )
        if (nav) entries["OEBPS/nav.xhtml"] = nav(chapters)
        chapters.forEach { entries["OEBPS/${it.path}"] = xhtml(it.body) }
        entries.putAll(extra)
        return zip(file, entries)
    }

    fun zip(file: File, entries: Map<String, String>): File {
        ZipOutputStream(file.outputStream()).use { out ->
            entries.forEach { (name, text) ->
                out.putNextEntry(ZipEntry(name))
                out.write(text.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    private fun opf(chapters: List<Chapter>, lang: String?, nav: Boolean): String {
        val items = chapters.joinToString("") { """<item id="${it.id}" href="${it.path}" media-type="application/xhtml+xml"/>""" }
        val navItem = if (nav) """<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""" else ""
        val spine = chapters.joinToString("") { """<itemref idref="${it.id}"${if (it.linear) "" else " linear=\"no\""}/>""" }
        val language = lang?.let { "<dc:language>$it</dc:language>" }.orEmpty()
        return """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
<metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>La casa sul faro</dc:title>$language</metadata>
<manifest>$navItem$items</manifest><spine>$spine</spine></package>"""
    }

    private fun nav(chapters: List<Chapter>): String {
        val links = chapters.mapIndexed { i, c -> """<li><a href="${c.path}">Capitolo ${i + 1}</a></li>""" }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body>
<nav epub:type="toc"><ol>$links</ol></nav></body></html>"""
    }

    private fun xhtml(body: String) = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><body>$body</body></html>"""

    private const val CONTAINER = """<?xml version="1.0"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
<rootfiles><rootfile full-path="$OPF_PATH" media-type="application/oebps-package+xml"/></rootfiles></container>"""

    const val DRM_ENCRYPTION = """<?xml version="1.0"?>
<encryption xmlns="urn:oasis:names:tc:opendocument:xmlns:container" xmlns:enc="http://www.w3.org/2001/04/xmlenc#">
<enc:EncryptedData><enc:EncryptionMethod Algorithm="http://www.w3.org/2001/04/xmlenc#aes128-cbc"/>
<enc:CipherData><enc:CipherReference URI="OEBPS/text/ch0.xhtml"/></enc:CipherData></enc:EncryptedData></encryption>"""

    const val FONT_OBFUSCATION = """<?xml version="1.0"?>
<encryption xmlns="urn:oasis:names:tc:opendocument:xmlns:container" xmlns:enc="http://www.w3.org/2001/04/xmlenc#">
<enc:EncryptedData><enc:EncryptionMethod Algorithm="http://www.idpf.org/2008/embedding"/>
<enc:CipherData><enc:CipherReference URI="OEBPS/font.otf"/></enc:CipherData></enc:EncryptedData></encryption>"""
}
