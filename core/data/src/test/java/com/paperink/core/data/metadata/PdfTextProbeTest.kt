package com.paperink.core.data.metadata

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Telling a scan from a text PDF by what the file's own streams contain.
 *
 * The fixtures are real files: `scan-only.pdf` is one page that is nothing but an image, which
 * is what a scanned page is; `arabic-real.pdf` is an Internet Archive book whose pages are
 * scans that carry an OCR text layer, so the reader can show its text without OCR; and
 * `with-metadata.pdf` is a small PDF written with text in it.
 */
class PdfTextProbeTest {

    private fun fixture(name: String): File {
        val stream = javaClass.classLoader!!.getResourceAsStream(name)
            ?: error("$name is missing from the test resources")
        val file = File.createTempFile("probe-", "-$name")
        stream.use { input -> file.outputStream().use { input.copyTo(it) } }
        file.deleteOnExit()
        return file
    }

    @Test
    fun `a page that is only a picture has no text layer`() {
        val result = PdfTextProbe.probe(fixture("scan-only.pdf"))
        assertTrue("the probe read no stream at all", result.streamsRead > 0)
        assertEquals(0, result.textOperators)
        assertFalse(result.hasTextLayer!!)
    }

    @Test
    fun `a scan that carries an OCR text layer is not called a scan`() {
        val result = PdfTextProbe.probe(fixture("arabic-real.pdf"))
        assertTrue("the probe read no stream at all", result.streamsRead > 0)
        assertTrue("no text operators found", result.textOperators > 0)
        assertTrue(result.hasTextLayer!!)
    }

    @Test
    fun `a pdf written with text has a text layer`() {
        val result = PdfTextProbe.probe(fixture("with-metadata.pdf"))
        assertTrue("the probe read no stream at all", result.streamsRead > 0)
        assertTrue("no text operators found", result.textOperators > 0)
        assertTrue(result.hasTextLayer!!)
    }

    @Test
    fun `a file that is not a pdf is not called a scan`() {
        val result = PdfTextProbe.probeBytes("<!DOCTYPE html><html><body>a saved page</body></html>".toByteArray())
        assertEquals(0, result.streamsRead)
        assertEquals(null, result.hasTextLayer)
        assertNotNull(result)
    }
}
