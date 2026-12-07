package com.paperink.core.data.metadata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Runs the real readers against real files: a Gutenberg EPUB, a PDF with an Info
 * dictionary, and a PDF from the wild with no metadata at all. Nothing is mocked.
 */
class MetadataReaderTest {

    private fun exists(name: String): Boolean =
        javaClass.classLoader?.getResource(name) != null

    private fun resource(name: String): File {
        val url = requireNotNull(javaClass.classLoader?.getResource(name)) { "missing $name" }
        return File(url.toURI())
    }

    @Test
    fun epubMetadataComesOutOfThePackageDocument() {
        val metadata = EpubMetadataReader().read(resource("alice.epub"))

        assertEquals("Alice's Adventures in Wonderland", metadata.title)
        assertEquals("Lewis Carroll", metadata.author)
        assertEquals("en", metadata.language)
        assertEquals(2008, metadata.publishedYear)
        assertTrue(metadata.identifier.orEmpty().contains("gutenberg.org/11"))
        assertEquals(BookMetadata.SOURCE_EPUB, metadata.source)
        assertNotNull(metadata.coverBytes)
        val cover = requireNotNull(metadata.coverBytes)
        assertTrue("cover should be a JPEG", cover.size > 1000 && cover[0] == 0xFF.toByte() && cover[1] == 0xD8.toByte())
    }

    @Test
    fun pdfInfoDictionaryIsRead() {
        val metadata = PdfMetadataReader().read(resource("with-metadata.pdf"))

        assertEquals("The Quiet Library", metadata.title)
        assertEquals("A. Reader", metadata.author)
        assertEquals(BookMetadata.SOURCE_PDF_INFO, metadata.source)
        // The file's creation date is not a publication date, so no year is claimed.
        assertNull(metadata.publishedYear)
    }

    @Test
    fun pdfXmpPacketIsRead() {
        val metadata = PdfMetadataReader().read(resource("with-xmp.pdf"))

        assertEquals("The Long Shelf", metadata.title)
        assertEquals("Naguib Mahfouz", metadata.author)
        assertEquals("Dar El Shorouk", metadata.publisher)
        assertEquals("ar", metadata.language)
        assertEquals(1967, metadata.publishedYear)
        assertEquals("9789770906084", metadata.identifier)
        assertEquals(BookMetadata.SOURCE_PDF_XMP, metadata.source)
    }

    @Test
    fun pdfWithoutMetadataYieldsNothingRatherThanAGuess() {
        // A published paper from arXiv, kept out of the repository for licensing reasons:
        // the test runs where the file is present and is skipped where it is not.
        assumeTrue("no-metadata.pdf not in this checkout", exists("no-metadata.pdf"))
        val metadata = PdfMetadataReader().read(resource("no-metadata.pdf"))

        assertNull(metadata.title)
        assertNull(metadata.author)
        assertNull(metadata.publishedYear)
        assertFalse(metadata.hasAnything)
        assertEquals(BookMetadata.SOURCE_NONE, metadata.source)
    }
}
