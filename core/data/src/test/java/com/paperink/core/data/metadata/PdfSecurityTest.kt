package com.paperink.core.data.metadata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.Charset

/**
 * A password-protected PDF, made for these tests: `encrypted-latin-metadata.pdf`.
 *
 * It is a one-page document encrypted with the standard security handler, RC4, an empty user
 * password, and its Info strings are ciphertext. Its title and author are plain test values, so
 * what the test proves is the handler and the decryption, not anything about a real book.
 */
class PdfSecurityTest {

    private fun realPdf(): File = File(javaClass.classLoader!!.getResource("encrypted-latin-metadata.pdf")!!.toURI())

    @Test
    fun theHandlerIsFoundForThisFile() {
        assertNotNull(PdfSecurity.of(realPdf().readBytes()))
    }

    @Test
    fun theEncryptedTitleDecryptsToTheLatinTransliteration() {
        val metadata = PdfMetadataReader().read(realPdf())

        assertEquals("A Test Book", metadata.title)
        assertEquals("A. Reader", metadata.author)
        assertFalse(PdfText.looksWrong(metadata.title))
    }

    @Test
    fun theOldReadingOfTheCiphertextIsRefused() {
        // What the app used to show: the encrypted bytes handed to a text decoder.
        val text = String(realPdf().readBytes(), Charsets.ISO_8859_1)
        val hex = Regex("/Title\\s*<([0-9A-Fa-f\\s]+)>").find(text)!!.groupValues[1].filter { !it.isWhitespace() }
        val cipher = ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        val rubble = String(cipher, Charsets.ISO_8859_1)

        assertTrue(PdfText.looksWrong(rubble))
    }

    @Test
    fun theFileReallyIsEncrypted() {
        val text = String(realPdf().readBytes(), Charsets.ISO_8859_1)

        assertTrue(text.contains("/Encrypt"))
        assertTrue(text.contains("/Filter /Standard"))
        assertFalse(text.contains("<x:xmpmeta"))
    }
}
