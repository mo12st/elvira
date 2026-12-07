import re

# 1. Fixtures: a book built by the real EPUB reader from a real file.
p = 'app/src/test/java/com/paperink/screenshots/Fixtures.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""import com.paperink.core.model.Book""",
              """import com.paperink.core.data.metadata.EpubMetadataReader
import com.paperink.core.model.Book""")
if 'fun importedEpub' not in s:
    s = s.replace("""    fun books(): List<Book> = listOf(""",
                  """    /**
     * A real import: the EPUB in the test resources is read by the real reader, and the
     * book shown in the frames carries exactly what the file says, plus its own cover.
     */
    fun importedEpub(): Book {
        val resource = requireNotNull(javaClass.classLoader?.getResourceAsStream("alice.epub")) {
            "alice.epub missing from test resources"
        }
        val epubFile = java.io.File.createTempFile("alice", ".epub").apply { deleteOnExit() }
        resource.use { input -> epubFile.outputStream().use { output -> input.copyTo(output) } }
        val metadata = EpubMetadataReader().read(epubFile)
        val coverPath = metadata.coverBytes?.let { bytes ->
            java.io.File.createTempFile("alice-cover", ".jpg").apply {
                deleteOnExit()
                writeBytes(bytes)
            }.absolutePath
        }
        return Book(
            id = 90,
            title = metadata.title.orEmpty(),
            author = metadata.author.orEmpty(),
            publisher = metadata.publisher.orEmpty(),
            publishedYear = metadata.publishedYear,
            language = metadata.language.orEmpty(),
            isbn = metadata.identifier.orEmpty(),
            format = BookFormat.EPUB,
            fileUri = "content://com.android.providers.downloads.documents/document/4242",
            coverPath = coverPath,
            metadataSource = metadata.source,
            status = ReadingStatus.WANT_TO_READ,
            addedAt = NOW - DAY,
            updatedAt = NOW,
        )
    }

    fun books(): List<Book> = listOf(""")
open(p, 'w', encoding='utf-8').write(s)
print('fixtures done')

# 2. PaperScreens: new frames that show the imported book.
p = 'app/src/test/java/com/paperink/screenshots/PaperScreens.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private val books = Fixtures.books()""",
              """    private val books = Fixtures.books()
    private val imported = Fixtures.importedEpub()""")
s = s.replace("""            onDismissMessage = {},
        )
    }""",
              """            onDismissMessage = {},
            onRescanMissing = {},
        )
    }""")
s = s.replace("""            onEdit = {},
            onRate = {},""",
              """            onEdit = {},
            onRescan = {},
            onRate = {},""")
if 'importedBookDetails' not in s:
    s = s.replace("""    @Test
    fun bookDetailsReview()""",
                  """    @Test
    fun importedBookDetails() = shoot("book_details_imported") { _ ->
        Details(
            BookDetailsState(
                isLoading = false,
                book = imported,
                collectionsWithBook = emptyList(),
                allCollections = collections,
            ),
        )
    }

    @Test
    fun importedLibraryGrid() = shoot("library_grid_imported") { _ ->
        Library(
            state(
                LibraryView.GRID,
                books = listOf(imported) + books,
                missingMetadata = 0,
            ),
        )
    }

    @Test
    fun bookDetailsReview()""")
s = s.replace("""    private fun state(view: LibraryView) = LibraryState(
        isLoading = false,
        books = books,
        totalCount = books.size,
        sort = LibrarySort.RECENT,
        view = view,
        collections = collections,
    )""",
              """    private fun state(
        view: LibraryView,
        books: List<com.paperink.core.model.Book> = this.books,
        missingMetadata: Int = 0,
    ) = LibraryState(
        isLoading = false,
        books = books,
        totalCount = books.size,
        missingMetadata = missingMetadata,
        sort = LibrarySort.RECENT,
        view = view,
        collections = collections,
    )""")
open(p, 'w', encoding='utf-8').write(s)
print('screens done')
