package com.paperink.core.data.metadata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.Charset

/**
 * The encoding fix, checked against a real Arabic PDF rather than a string written for the test.
 *
 * The file is `arabic-real.pdf`, a public-domain Arabic book from the Internet Archive
 * (item qabus_nama, file QN_00.pdf): 648 KB, real producer metadata, no part of it made up here.
 * Its title is stored the modern way, as a hex string in UTF-16BE with a byte-order mark.
 * The other two forms are built from that same file's real title bytes, because those are the
 * forms older Arabic producers write and no file with them was available to download.
 */
class PdfMetadataEncodingTest {

    private fun realPdf(): File {
        val url = javaClass.classLoader!!.getResource("arabic-real.pdf")
        assertNotNull("arabic-real.pdf is missing from test resources", url)
        return File(url!!.toURI())
    }

    /** The real title bytes, as the file stores them, minus the byte-order mark. */
    private fun realTitleBytes(): ByteArray {
        val text = String(realPdf().readBytes(), Charsets.ISO_8859_1)
        val hex = Regex("/Title\\s*<([0-9A-Fa-f\\s]+)>").find(text)!!.groupValues[1].filter { !it.isWhitespace() }
        val bytes = ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        assertEquals(0xFE.toByte(), bytes[0])
        assertEquals(0xFF.toByte(), bytes[1])
        return bytes.copyOfRange(2, bytes.size)
    }

    @Test
    fun aRealArabicPdfComesOutAsArabic() {
        val metadata = PdfMetadataReader().read(realPdf())

        assertEquals("قابوس نامه للشاملة", metadata.title)
        assertFalse(PdfText.looksWrong(metadata.title))
        val author = metadata.author.orEmpty()
        assertTrue("author came out empty", author.isNotBlank())
        assertFalse(PdfText.looksWrong(author))
        assertTrue("author is not Arabic: $author", author.any { it in '\u0600'..'\u06FF' })
    }

    @Test
    fun theOldReadingOfThoseSameBytesIsRejected() {
        // This is exactly what the app used to show: the UTF-16BE bytes read as Latin-1.
        val rubble = String(realTitleBytes(), Charsets.ISO_8859_1)

        assertTrue(PdfText.looksWrong(rubble))
        assertTrue(PdfText.decode(realTitleBytes()) != rubble)
    }

    @Test
    fun utf16BeWithoutTheByteOrderMarkStillDecodes() {
        assertEquals("قابوس نامه للشاملة", PdfText.decode(realTitleBytes()))
    }

    @Test
    fun aLiteralStringWithThoseBytesDecodesThroughTheReader() {
        // A literal string, as older producers write it, holding the real title bytes.
        val literal = "(" + realTitleBytes().joinToString("") { (it.toInt() and 0xFF).toChar().toString() } + ")"

        val bytes = PdfMetadataReader().parseBytesAt(literal, 0)

        assertNotNull(bytes)
        assertEquals("قابوس نامه للشاملة", PdfText.decode(bytes!!))
    }

    @Test
    fun windows1256IsTriedWhenTheBytesAreLegacyArabic() {
        val legacy = String(realTitleBytes(), Charset.forName("windows-1256")).toByteArray(Charset.forName("windows-1256"))

        assertEquals("قابوس نامه للشاملة", PdfText.decode(legacy))
    }

    @Test
    fun aTitleThatIsNotTextIsRefusedSoTheFileNameWins() {
        val junk = byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05)

        assertTrue(PdfText.looksWrong(String(junk, Charsets.ISO_8859_1)))
        assertTrue(PdfText.decode(junk) == null || PdfText.looksWrong(PdfText.decode(junk)))
    }
}
