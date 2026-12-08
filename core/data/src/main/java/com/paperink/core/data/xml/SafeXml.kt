package com.paperink.core.data.xml

import java.io.ByteArrayInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document

/**
 * The only way XML from a book is parsed.
 *
 * A book file is untrusted input: an EPUB is a zip of XML that anyone can write, and a PDF can
 * carry an XMP packet. An XML parser left on its defaults will happily fetch a URL named in the
 * document (XXE, which can read local files and reach the network) or expand entities until the
 * phone runs out of memory. So every parser here is built with those doors shut, and if a
 * feature that shuts one cannot be set, the document is refused rather than parsed anyway.
 *
 * Refusing is the safe failure: the caller gets null, the book is treated as unreadable, and no
 * part of the document is trusted.
 */
object SafeXml {

    /** Features that close the external-entity and expansion doors, in the order they are tried. */
    private val REQUIRED_FEATURES = listOf(
        "http://apache.org/xml/features/disallow-doctype-decl" to true,
        "http://xml.org/sax/features/external-general-entities" to false,
        "http://xml.org/sax/features/external-parameter-entities" to false,
        "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
    )

    /**
     * A parser with every door shut, or null when this platform will not shut one of them.
     *
     * Null means "do not parse this document": continuing with a parser whose security could
     * not be configured is exactly the silent downgrade that turns a book into an attack.
     */
    fun newBuilder(namespaceAware: Boolean): DocumentBuilder? {
        val factory = DocumentBuilderFactory.newInstance()
        return try {
            factory.isNamespaceAware = namespaceAware
            factory.isExpandEntityReferences = false
            factory.isXIncludeAware = false
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            for ((feature, value) in REQUIRED_FEATURES) {
                factory.setFeature(feature, value)
            }
            try {
                // These two property names are the JAXP ones; Android's XMLConstants does not
                // declare them, so they are written out rather than referenced.
                factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "")
                factory.setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "")
            } catch (_: IllegalArgumentException) {
                // Older parsers do not know these attributes; the features above already
                // refuse external DTDs and entities, so this is a second lock, not the only one.
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> throw org.xml.sax.SAXException("external entity refused") }
            builder.setErrorHandler(null)
            builder
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Reads at most [maxBytes] from [input], or returns null when the entry is larger.
     *
     * A zip entry's declared size is a claim, and a decompressed entry can be far bigger than
     * the archive that carries it. Refusing an oversized entry is the only safe answer: the
     * document is not a package document anyone wrote by hand.
     */
    fun readCapped(input: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Parses [bytes] and returns the document, or null when it is malformed or carries anything
     * this parser refuses: a DOCTYPE, an external entity, a reference to an outside file.
     */
    fun parse(bytes: ByteArray, namespaceAware: Boolean = true): Document? {
        val builder = newBuilder(namespaceAware) ?: return null
        return try {
            builder.parse(ByteArrayInputStream(bytes))
        } catch (_: Throwable) {
            null
        }
    }
}
