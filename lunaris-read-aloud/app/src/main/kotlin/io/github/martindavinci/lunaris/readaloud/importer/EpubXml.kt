package io.github.martindavinci.lunaris.readaloud.importer

import java.io.ByteArrayInputStream
import java.net.URI
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.NodeList

/** The package files of an EPUB (container, OPF, nav, NCX) read as XML, never fetching anything outside. */
internal object EpubXml {
    private val features = listOf(
        "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
        "http://xml.org/sax/features/external-general-entities" to false,
        "http://xml.org/sax/features/external-parameter-entities" to false,
        XMLConstants.FEATURE_SECURE_PROCESSING to true,
    )

    /** Null when it is not XML, or when it declares entities: they can blow up in memory. */
    fun parse(bytes: ByteArray?): Document? {
        if (bytes == null || bytes.toString(Charsets.UTF_8).contains(ENTITY_DECLARATION)) return null
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            // Android's parser knows only some of these: the others are refused and stay off.
            features.forEach { (name, on) -> runCatching { setFeature(name, on) } }
        }
        return runCatching { factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes)) }.getOrNull()
    }

    fun elements(parent: Document, name: String): List<Element> = parent.getElementsByTagNameNS("*", name).asElements()

    fun elements(parent: Element, name: String): List<Element> = parent.getElementsByTagNameNS("*", name).asElements()

    private fun NodeList.asElements() = (0 until length).mapNotNull { item(it) as? Element }

    /** [href] from a file at [base], as a path inside the archive, without its #fragment. */
    fun resolve(base: String, href: String): String? {
        val dir = base.substringBeforeLast('/', "")
        val raw = href.substringBefore('#')
        if (raw.isEmpty()) return null
        return runCatching {
            val joined = URI(null, null, if (dir.isEmpty()) "/" else "/$dir/", null).resolve(URI(raw.replace(" ", "%20")))
            if (joined.scheme != null || joined.authority != null) null else joined.path.removePrefix("/")
        }.getOrNull()
    }

    private const val ENTITY_DECLARATION = "<!ENTITY"
}
