package io.github.martindavinci.lunaris.readaloud.importer

import org.w3c.dom.Document

/** A document of the reading order; [linear] false for one the book keeps aside (notes, answers). */
data class SpineItem(val index: Int, val path: String, val mediaType: String, val linear: Boolean)

/** What an EPUB says about itself: title, language, reading order and chapter titles by file. */
class EpubPackage(val title: String?, val lang: String?, val spine: List<SpineItem>, val titles: Map<String, String>) {

    companion object {
        const val DRM = "drm"
        const val NO_PACKAGE = "no_package"
        private const val CONTAINER = "META-INF/container.xml"
        private const val ENCRYPTION = "META-INF/encryption.xml"
        private const val RIGHTS = "META-INF/rights.xml"
        private const val NAV = "nav"
        private const val TOC = "toc"
        private const val EPUB_OPS = "http://www.idpf.org/2007/ops"

        /** Font obfuscation only hides fonts: the text is still there to read. */
        private val FONT_ONLY = setOf("http://www.idpf.org/2008/embedding", "http://ns.adobe.com/pdf/enc#RC")

        /** Throws [ArchiveRefused] with [DRM] for a protected book, [NO_PACKAGE] when there is nothing to read. */
        fun read(archive: SafeArchive): EpubPackage {
            if (isProtected(archive)) throw ArchiveRefused(DRM)
            val container = EpubXml.parse(archive.bytes(CONTAINER)) ?: throw ArchiveRefused(NO_PACKAGE)
            val opfPath = EpubXml.elements(container, "rootfile").firstNotNullOfOrNull { it.getAttribute("full-path").ifBlank { null } }
                ?: throw ArchiveRefused(NO_PACKAGE)
            val opf = EpubXml.parse(archive.bytes(opfPath)) ?: throw ArchiveRefused(NO_PACKAGE)
            val manifest = EpubXml.elements(opf, "item").associateBy { it.getAttribute("id") }
            val spine = EpubXml.elements(opf, "itemref").mapIndexedNotNull { i, ref ->
                val item = manifest[ref.getAttribute("idref")] ?: return@mapIndexedNotNull null
                val path = EpubXml.resolve(opfPath, item.getAttribute("href")) ?: return@mapIndexedNotNull null
                SpineItem(i, path, item.getAttribute("media-type"), ref.getAttribute("linear") != "no")
            }
            if (spine.isEmpty()) throw ArchiveRefused(NO_PACKAGE)
            val navItem = manifest.values.firstOrNull { NAV in it.getAttribute("properties").split(' ') }
            val tocId = EpubXml.elements(opf, "spine").firstOrNull()?.getAttribute(TOC).orEmpty()
            val titles = navItem?.let { nav -> EpubXml.resolve(opfPath, nav.getAttribute("href"))?.let { navTitles(archive, it) } }
                ?: manifest[tocId]?.let { ncx -> EpubXml.resolve(opfPath, ncx.getAttribute("href"))?.let { ncxTitles(archive, it) } }
                ?: emptyMap()
            return EpubPackage(text(opf, "title"), text(opf, "language"), spine, titles)
        }

        private fun isProtected(archive: SafeArchive): Boolean {
            if (archive.has(RIGHTS)) return true
            if (!archive.has(ENCRYPTION)) return false
            val doc = EpubXml.parse(archive.bytes(ENCRYPTION)) ?: return true
            return EpubXml.elements(doc, "EncryptionMethod").any { it.getAttribute("Algorithm") !in FONT_ONLY }
        }

        private fun text(doc: Document, name: String) = EpubXml.elements(doc, name).firstOrNull()?.textContent?.trim()?.ifBlank { null }

        /** EPUB 3: the links of the nav marked as table of contents, first title per file. */
        private fun navTitles(archive: SafeArchive, path: String): Map<String, String>? {
            val doc = EpubXml.parse(archive.bytes(path)) ?: return null
            val toc = EpubXml.elements(doc, "nav").firstOrNull { TOC in it.getAttributeNS(EPUB_OPS, "type").split(' ') }
                ?: EpubXml.elements(doc, "nav").firstOrNull() ?: return null
            return linkTitles(EpubXml.elements(toc, "a").map { it.getAttribute("href") to it.textContent }, path)
        }

        /** EPUB 2: the NCX navPoints. */
        private fun ncxTitles(archive: SafeArchive, path: String): Map<String, String>? {
            val doc = EpubXml.parse(archive.bytes(path)) ?: return null
            val points = EpubXml.elements(doc, "navPoint").map { point ->
                val label = EpubXml.elements(point, "text").firstOrNull()?.textContent.orEmpty()
                EpubXml.elements(point, "content").firstOrNull()?.getAttribute("src").orEmpty() to label
            }
            return linkTitles(points, path)
        }

        private fun linkTitles(links: List<Pair<String, String>>, base: String): Map<String, String> {
            val titles = linkedMapOf<String, String>()
            links.forEach { (href, label) ->
                val target = EpubXml.resolve(base, href) ?: return@forEach
                val title = label.replace(SPACES, " ").trim()
                if (title.isNotEmpty()) titles.putIfAbsent(target, title)
            }
            return titles
        }

        private val SPACES = Regex("\\s+")
    }
}
