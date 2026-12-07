package com.paperink.core.data.reader

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The table of contents, read from a real EPUB rather than a made-up one: the same Alice file
 * the metadata tests use, opened by the same extractor the reader calls.
 */
class EpubContentsTest {

    private fun alice(): File {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream("alice.epub")) {
            "alice.epub missing from test resources"
        }
        val file = File.createTempFile("alice", ".epub").apply { deleteOnExit() }
        stream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        return file
    }

    @Test
    fun theBookCarriesItsOwnContents() {
        val document = requireNotNull(EpubTextExtractor.read(alice()))
        assertTrue("no contents were read", document.chapters.isNotEmpty())
    }

    @Test
    fun everyContentsEntryPointsAtRealText() {
        val document = requireNotNull(EpubTextExtractor.read(alice()))
        for (chapter in document.chapters) {
            assertTrue("'${chapter.title}' starts before the text", chapter.start >= 0)
            assertTrue("'${chapter.title}' starts past the end", chapter.start < document.length)
            assertTrue("'${chapter.title}' has no title", chapter.title.isNotBlank())
            // The offset must land inside a paragraph the reader can scroll to.
            val index = document.indexFor(chapter.start)
            assertTrue(index in document.paragraphs.indices)
        }
    }

    @Test
    fun contentsAreInReadingOrder() {
        val document = requireNotNull(EpubTextExtractor.read(alice()))
        val starts = document.chapters.map { it.start }
        assertEquals("contents are out of order", starts.sorted(), starts)
    }

    @Test
    fun plainTextHasNoContents() {
        val document = ReaderDocument.fromPlainText("one\n\ntwo")
        assertTrue(document.chapters.isEmpty())
    }
}
