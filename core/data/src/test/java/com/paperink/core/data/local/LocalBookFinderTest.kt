package com.paperink.core.data.local

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The walk over a granted folder, tested without Android. The walker below stands in for the
 * documents provider: it is the only piece that touches the system, so everything that can be
 * wrong about a scan is wrong here instead.
 */
class LocalBookFinderTest {

    private class FakeWalker(
        private val tree: Map<String?, List<TreeEntry>>,
        private val failure: RuntimeException? = null,
    ) : TreeWalker {
        var queries = 0

        override suspend fun children(treeUri: String, documentId: String?): List<TreeEntry>? {
            queries++
            failure?.let { throw it }
            return tree[documentId].orEmpty()
        }

        override suspend fun rootName(treeUri: String): String? = "Download"
    }

    private fun file(id: String, name: String, size: Long? = 1_000L) = TreeEntry(
        documentId = id,
        uri = "content://provider/tree/t/document/$id",
        displayName = name,
        mimeType = null,
        sizeBytes = size,
        lastModified = 1_700_000_000_000L,
        isDirectory = false,
    )

    private fun dir(id: String, name: String) = TreeEntry(
        documentId = id,
        uri = "content://provider/tree/t/document/$id",
        displayName = name,
        mimeType = "vnd.android.document/directory",
        sizeBytes = null,
        lastModified = null,
        isDirectory = true,
    )

    @Test
    fun findsBooksInTheRootAndInSubfolders() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(
                mapOf(
                    null to listOf(file("a", "alice.epub"), dir("d1", "books")),
                    "d1" to listOf(file("b", "notes.pdf"), dir("d2", "essays")),
                    "d2" to listOf(file("c", "montaigne.txt")),
                ),
            ),
        )

        val found = finder.find("content://provider/tree/t").files

        assertEquals(listOf("alice.epub", "notes.pdf", "montaigne.txt"), found.map { it.displayName })
    }

    @Test
    fun ignoresEverythingThatIsNotABook() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(
                mapOf(
                    null to listOf(
                        file("a", "cover.jpg"),
                        file("b", "paper.docx"),
                        file("c", "alice.epub.zip"),
                        file("d", "alice.epub"),
                    ),
                ),
            ),
        )

        assertEquals(listOf("alice.epub"), finder.find("content://provider/tree/t").files.map { it.displayName })
    }

    @Test
    fun extensionCaseDoesNotMatter() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(mapOf(null to listOf(file("a", "ALICE.EPUB"), file("b", "Notes.PdF")))),
        )

        assertEquals(2, finder.find("content://provider/tree/t").found)
    }

    @Test
    fun aDocumentListedTwiceComesBackOnce() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(
                mapOf(
                    null to listOf(file("a", "alice.epub"), dir("d1", "books")),
                    "d1" to listOf(file("a", "alice.epub")),
                ),
            ),
        )

        assertEquals(1, finder.find("content://provider/tree/t").found)
    }

    @Test
    fun hiddenFoldersAreSkipped() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(
                mapOf(
                    null to listOf(dir("d1", ".trashed"), dir("d2", "books")),
                    "d1" to listOf(file("a", "deleted.epub")),
                    "d2" to listOf(file("b", "kept.epub")),
                ),
            ),
        )

        assertEquals(listOf("kept.epub"), finder.find("content://provider/tree/t").files.map { it.displayName })
    }

    @Test
    fun depthIsCappedSoAPathologicalTreeCannotWalkForever() = runBlocking {
        val tree = mutableMapOf<String?, List<TreeEntry>>(
            null to listOf(dir("d0", "level0"), file("root", "root.epub")),
        )
        for (level in 0..20) {
            tree["d$level"] = listOf(
                dir("d${level + 1}", "level${level + 1}"),
                file("f$level", "book$level.epub"),
            )
        }
        val finder = LocalBookFinder(FakeWalker(tree))

        val found = finder.find("content://provider/tree/t", maxDepth = 2).files

        // The root file, then one file per folder down to the cap. Nothing below it.
        assertEquals(
            listOf("root.epub", "book0.epub", "book1.epub"),
            found.map { it.displayName },
        )
    }

    @Test
    fun anEmptyFolderIsAnEmptyResultNotAnError() = runBlocking {
        val finder = LocalBookFinder(FakeWalker(mapOf(null to emptyList())))

        assertEquals(emptyList<LocalFile>(), finder.find("content://provider/tree/t").files)
    }

    @Test
    fun theCountGrowsAsFilesAreFound() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(mapOf(null to listOf(file("a", "one.epub"), file("b", "two.pdf")))),
        )

        val counts = mutableListOf<Int>()
        finder.find("content://provider/tree/t") { counts += it }

        assertEquals(listOf(1, 2), counts)
    }

    @Test(expected = SecurityException::class)
    fun aWithdrawnGrantReachesTheCaller(): Unit = runBlocking {
        val finder = LocalBookFinder(FakeWalker(mapOf(null to emptyList()), SecurityException("no grant")))
        finder.find("content://provider/tree/t")
    }


    @Test
    fun aFolderTheProviderWillNotListIsUnreadableNotEmpty() = runBlocking {
        val walker = object : TreeWalker {
            override suspend fun children(treeUri: String, documentId: String?): List<TreeEntry>? = null
            override suspend fun rootName(treeUri: String): String? = "Download"
        }
        val report = LocalBookFinder(walker).find("content://provider/tree/t")

        assertEquals(0, report.found)
        assertEquals(1, report.foldersUnreadable)
        assertEquals(0, report.foldersRead)
        assertTrue(report.nothingCouldBeRead)
        assertFalse(report.folderHeldNothing)
    }

    @Test
    fun aFolderThatIsThereAndEmptyIsNotUnreadable() = runBlocking {
        val report = LocalBookFinder(FakeWalker(mapOf(null to emptyList()))).find("content://provider/tree/t")

        assertEquals(0, report.foldersUnreadable)
        assertEquals(1, report.foldersRead)
        assertTrue(report.folderHeldNothing)
        assertFalse(report.nothingCouldBeRead)
    }

    @Test
    fun theReportCountsWhatItPassedOver() = runBlocking {
        val report = LocalBookFinder(
            FakeWalker(
                mapOf(
                    null to listOf(
                        file("a", "cover.jpg"),
                        file("b", "paper.docx"),
                        file("c", "alice.epub"),
                        dir("d1", ".trashed"),
                    ),
                ),
            ),
        ).find("content://provider/tree/t")

        assertEquals(1, report.found)
        assertEquals(3, report.filesSeen)
        assertEquals(2, report.skippedUnsupported)
        assertEquals(listOf("cover.jpg", "paper.docx"), report.skippedNames)
        assertEquals(1, report.hiddenFoldersSkipped)
    }

    @Test
    fun theFolderNameComesFromTheProvider() = runBlocking {
        val finder = LocalBookFinder(FakeWalker(emptyMap()))
        assertEquals("Download", finder.folderName("content://provider/tree/t"))
    }

    @Test
    fun thePickerAndAScanNameTheSameFileIdentically() {
        val fromPicker = "content://com.android.providers.media.documents/document/primary%3ADownload%2Falice.epub"
        val fromScan = "content://com.android.externalstorage.documents/tree/primary%3ADownload/document/primary%3ADownload%2Falice.epub"

        assertEquals(DocumentKeys.of(fromPicker), DocumentKeys.of(fromScan))
        assertEquals("primary:download/alice.epub", DocumentKeys.of(fromScan))
    }

    @Test
    fun differentFilesKeepDifferentKeys() {
        val alice = "content://provider/document/primary%3ADownload%2Falice.epub"
        val walden = "content://provider/document/primary%3ADownload%2Fwalden.pdf"

        assertNotEquals(DocumentKeys.of(alice), DocumentKeys.of(walden))
    }

    /**
     * A folder is not a shelf.
     *
     * His Download folder holds a saved web page, an image and a zip next to his books. None of
     * them can be read by the reader, so none of them may become a book: a row titled
     * "combined.html" with a document thumbnail is exactly what he objected to on his phone.
     */
    @Test
    fun onlyTheFormatsTheReaderCanOpenBecomeBooks() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(
                mapOf(
                    null to listOf(
                        file("a", "alice.epub"),
                        file("b", "combined.html"),
                        file("c", "cover.jpg"),
                        file("d", "notes.pdf"),
                        file("e", "library.zip"),
                        file("f", "readme.txt"),
                        file("g", "page.webp"),
                        file("h", "book.mobi"),
                    ),
                ),
            ),
        )

        val report = finder.find("content://provider/tree/t")

        assertEquals(listOf("alice.epub", "notes.pdf", "readme.txt"), report.files.map { it.displayName })
        assertEquals(3, report.found)
        assertEquals(5, report.skippedUnsupported)
    }

    @Test
    fun anUpperOrMixedCaseExtensionIsStillABook() = runBlocking {
        val finder = LocalBookFinder(
            FakeWalker(mapOf(null to listOf(file("a", "ALICE.EPUB"), file("b", "Notes.TxT")))),
        )

        assertEquals(2, finder.find("content://provider/tree/t").found)
    }
}
