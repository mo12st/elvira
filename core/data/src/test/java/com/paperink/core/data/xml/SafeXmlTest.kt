package com.paperink.core.data.xml

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The XML parser, against the documents a hostile book can carry.
 *
 * Each payload is the real shape of the attack, not a description of one: an entity that reads
 * a local file, an entity that reaches a URL, and the expanding-entity bomb. The last test
 * matters as much as the others: an ordinary EPUB package document still parses.
 */
class SafeXmlTest {

    @Test
    fun `an external entity that reads a local file is refused`() {
        val secret = File.createTempFile("secret", ".txt").apply { writeText("TOP-SECRET-VALUE") }
        secret.deleteOnExit()
        val payload = """
            <?xml version="1.0"?>
            <!DOCTYPE package [ <!ENTITY leak SYSTEM "file://${secret.absolutePath}"> ]>
            <package><title>&leak;</title></package>
        """.trimIndent()
        val doc = SafeXml.parse(payload.toByteArray())
        assertNull("a document with a DOCTYPE must not be parsed", doc)
        assertTrue(secret.readText().contains("TOP-SECRET-VALUE"))
    }

    @Test
    fun `an external entity pointing at a url is refused`() {
        val payload = """
            <?xml version="1.0"?>
            <!DOCTYPE r [ <!ENTITY x SYSTEM "http://127.0.0.1:9/leak"> ]>
            <r>&x;</r>
        """.trimIndent()
        assertNull(SafeXml.parse(payload.toByteArray()))
    }

    @Test
    fun `the expanding entity bomb is refused`() {
        val payload = buildString {
            append("<?xml version=\"1.0\"?>\n<!DOCTYPE lolz [\n")
            append("<!ENTITY lol \"lol\">\n")
            for (i in 1..9) {
                append("<!ENTITY lol$i \"")
                repeat(10) {
                    append("&lol")
                    if (i > 1) append(i - 1)
                    append(";")
                }
                append("\">\n")
            }
            append("]>\n<lolz>&lol9;</lolz>")
        }
        val started = System.currentTimeMillis()
        assertNull(SafeXml.parse(payload.toByteArray()))
        assertTrue("refusing must be immediate", System.currentTimeMillis() - started < 5_000)
    }

    @Test
    fun `an ordinary package document still parses`() {
        val normal = """
            <?xml version="1.0" encoding="UTF-8"?>
            <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
              <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                <dc:title>قابوس نامه</dc:title>
                <dc:creator>عنصرالمعالی</dc:creator>
              </metadata>
              <manifest><item id="c1" href="text/chapter1.xhtml" media-type="application/xhtml+xml"/></manifest>
              <spine><itemref idref="c1"/></spine>
            </package>
        """.trimIndent()
        val doc = SafeXml.parse(normal.toByteArray())
        assertNotNull(doc)
        val titles = doc!!.getElementsByTagNameNS("http://purl.org/dc/elements/1.1/", "title")
        assertEquals("قابوس نامه", titles.item(0).textContent)
    }

    @Test
    fun `a malformed document is refused instead of throwing`() {
        assertNull(SafeXml.parse("<package><unclosed>".toByteArray()))
        assertNull(SafeXml.parse(ByteArray(0)))
        assertNull(SafeXml.parse("not xml at all".toByteArray()))
    }
}
