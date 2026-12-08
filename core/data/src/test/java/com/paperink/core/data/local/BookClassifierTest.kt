package com.paperink.core.data.local

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which files are books and which are the contents of a Download folder.
 *
 * The fixtures are real files, not descriptions of them: the EPUB and the PDFs are the ones the
 * metadata tests already read, the saved web page and the picture are what a phone collects, and
 * the empty PDF is a valid document with one page and nothing on it.
 *
 * Two signals can only come from the phone itself — the page count a PDF renderer reports and
 * whether the first page has ink on it — so those are supplied here as the device would supply
 * them, and the tests say so where they do.
 */
class BookClassifierTest {

    private fun fixture(name: String): File {
        val stream = javaClass.classLoader!!.getResourceAsStream(name)
            ?: error("$name is missing from the test resources")
        val file = File.createTempFile("fixture-", "-$name")
        stream.use { input -> file.outputStream().use { input.copyTo(it) } }
        file.deleteOnExit()
        return file
    }

    /** What a scan can measure about a file before opening it as a book. */
    private fun signals(file: File, name: String = file.name): BookSignals {
        val head = file.inputStream().use { input ->
            val buffer = ByteArray(1024)
            val read = input.read(buffer)
            if (read <= 0) ByteArray(0) else buffer.copyOf(read)
        }
        val epubReadable = if (name.endsWith(".epub")) {
            runCatching {
                ZipFile(file).use { zip ->
                    val hasContainer = zip.getEntry("META-INF/container.xml") != null
                    val hasDocuments = zip.entries().asSequence().any {
                        it.name.endsWith(".xhtml") || it.name.endsWith(".html")
                    }
                    hasContainer && hasDocuments
                }
            }.getOrDefault(false)
        } else {
            null
        }
        val textChars = if (name.endsWith(".txt")) file.readText().count { it.isLetterOrDigit() } else null
        return BookSignals(
            name = name,
            sizeBytes = file.length(),
            head = head,
            epubReadable = epubReadable,
            textChars = textChars,
        )
    }

    @Test
    fun aRealEpubIsABook() {
        val verdict = BookClassifier.classify(signals(fixture("alice.epub")))
        assertTrue(verdict.reason, verdict.isBook)
    }

    @Test
    fun aPdfWithTextIsABook() {
        val file = fixture("with-metadata.pdf")
        val verdict = BookClassifier.classify(
            signals(file).copy(pdfPages = 1, pdfFirstPageHasInk = true),
        )
        assertTrue(verdict.reason, verdict.isBook)
    }

    @Test
    fun aScannedPdfIsStillABook() {
        // The archive.org scan: no text layer, but the reader OCRs it page by page, so it is a
        // book with a known cost and never junk.
        val file = fixture("arabic-real.pdf")
        val verdict = BookClassifier.classify(
            signals(file).copy(pdfPages = 12, pdfFirstPageHasInk = true),
        )
        assertTrue(verdict.reason, verdict.isBook)
    }

    @Test
    fun aSavedWebPageIsNotABookEvenWhenItIsNamedPdf() {
        assertFalse(BookClassifier.classify(signals(fixture("saved-page.html"))).isBook)
        val disguised = fixture("saved-page-named-pdf.pdf")
        val verdict = BookClassifier.classify(signals(disguised))
        assertFalse(verdict.isBook)
        assertEquals(BookClassifier.REASON_WRONG_CONTENT, verdict.reason)
    }

    @Test
    fun aPictureIsNotABook() {
        val verdict = BookClassifier.classify(signals(fixture("picture.png")))
        assertFalse(verdict.isBook)
        assertEquals(BookClassifier.REASON_EXTENSION, verdict.reason)
    }

    @Test
    fun anEmptyPdfIsNotABook() {
        // One page, nothing on it: what the device reports as a blank first page.
        val file = fixture("empty.pdf")
        val tooSmall = BookClassifier.classify(signals(file))
        assertFalse(tooSmall.isBook)
        assertEquals(BookClassifier.REASON_TOO_SMALL, tooSmall.reason)

        // A real document with a page and no ink on it is junk by the other signal.
        val padded = BookSignals(
            name = "blank.pdf",
            sizeBytes = 40_000,
            head = "%PDF-1.5\n".toByteArray(),
            pdfPages = 1,
            pdfFirstPageHasInk = false,
        )
        val blank = BookClassifier.classify(padded)
        assertFalse(blank.isBook)
        assertEquals(BookClassifier.REASON_BLANK_PDF, blank.reason)
    }

    @Test
    fun aPdfWithNoPagesIsNotABook() {
        val verdict = BookClassifier.classify(
            BookSignals(name = "broken.pdf", sizeBytes = 20_000, head = "%PDF-1.4\n".toByteArray(), pdfPages = 0),
        )
        assertFalse(verdict.isBook)
        assertEquals(BookClassifier.REASON_EMPTY_PDF, verdict.reason)
    }

    @Test
    fun aTxtWithNothingInItIsNotABook() {
        val stub = BookSignals(name = "notes.txt", sizeBytes = 2_000, head = "TODO\n".toByteArray(), textChars = 4)
        assertFalse(BookClassifier.classify(stub).isBook)

        val real = BookSignals(
            name = "essay.txt",
            sizeBytes = 20_000,
            head = "It was the best of times".toByteArray(),
            textChars = 15_000,
        )
        assertTrue(BookClassifier.classify(real).isBook)
    }

    @Test
    fun aBrokenEpubIsNotABook() {
        val verdict = BookClassifier.classify(
            BookSignals(
                name = "broken.epub",
                sizeBytes = 30_000,
                head = byteArrayOf(0x50, 0x4B, 0x03, 0x04),
                epubReadable = false,
            ),
        )
        assertFalse(verdict.isBook)
        assertEquals(BookClassifier.REASON_BROKEN_EPUB, verdict.reason)
    }

    @Test
    fun aSizeThatCouldNotBeReadDoesNotCondemnAFile() {
        val unknownSize = BookSignals(name = "book.epub", sizeBytes = null, head = byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        assertTrue(BookClassifier.classify(unknownSize).isBook)
    }
}
