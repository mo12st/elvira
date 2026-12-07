package com.paperink.screenshots

import com.paperink.core.data.metadata.EpubMetadataReader
import com.paperink.core.model.Book
import com.paperink.core.model.BookFormat
import com.paperink.core.model.Collection
import com.paperink.core.model.ReadingStatus

/**
 * Fixtures for the screenshot run only. None of this is written into the app's
 * database: the shipped app starts empty, or with the public-domain sample shelf
 * the person chooses to add. Ratings, reviews and dates here exist so the frames
 * show what a filled library looks like.
 */
object Fixtures {

    private const val DAY = 86_400_000L
    private const val NOW = 1_796_500_000_000L

    /**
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
            isbn = metadata.isbn.orEmpty(),
            format = BookFormat.EPUB,
            fileUri = "content://com.android.providers.downloads.documents/document/4242",
            coverPath = coverPath,
            metadataSource = metadata.source,
            status = ReadingStatus.WANT_TO_READ,
            addedAt = NOW - DAY,
            updatedAt = NOW,
        )
    }

    fun books(): List<Book> = listOf(
        Book(
            id = 1,
            title = "Meditations",
            author = "Marcus Aurelius",
            description = "The private notes of a Roman emperor, written to himself over years of war and plague. Twelve books of short, plain reminders about duty, temper and the limits of control.",
            genre = "Philosophy",
            publisher = "Penguin Classics",
            publishedYear = 180,
            language = "English",
            pageCount = 254,
            format = BookFormat.EPUB,
            status = ReadingStatus.READING,
            ratingTenths = 45,
            favorite = true,
            review = "Read twenty pages a night. The entries about other people's faults are the ones that keep landing.",
            tags = listOf("stoicism", "re-read"),
            startDate = NOW - 9 * DAY,
            addedAt = NOW - 40 * DAY,
            updatedAt = NOW - 1 * DAY,
        ),
        Book(
            id = 2,
            title = "The Prophet",
            author = "Kahlil Gibran",
            description = "Twenty-six prose poems in which a departing teacher answers questions about love, work, freedom and death.",
            genre = "Poetry",
            publisher = "Knopf",
            publishedYear = 1923,
            language = "English",
            pageCount = 107,
            format = BookFormat.PRINT,
            status = ReadingStatus.FINISHED,
            ratingTenths = 40,
            favorite = true,
            review = "Short enough to read in one sitting, and it stays for weeks.",
            tags = listOf("poetry"),
            startDate = NOW - 30 * DAY,
            finishDate = NOW - 21 * DAY,
            addedAt = NOW - 60 * DAY,
            updatedAt = NOW - 21 * DAY,
        ),
        Book(
            id = 3,
            title = "Pride and Prejudice",
            author = "Jane Austen",
            description = "Elizabeth Bennet and Mr Darcy misread each other for four hundred pages, and a small English society is examined with the sharpest comedy in the language.",
            genre = "Fiction",
            publisher = "Oxford World's Classics",
            publishedYear = 1813,
            language = "English",
            pageCount = 432,
            format = BookFormat.EPUB,
            status = ReadingStatus.READING,
            ratingTenths = 50,
            favorite = true,
            review = "",
            tags = listOf("classics"),
            startDate = NOW - 4 * DAY,
            addedAt = NOW - 5 * DAY,
            updatedAt = NOW - 2 * DAY,
        ),
        Book(
            id = 4,
            title = "Frankenstein",
            author = "Mary Shelley",
            description = "A student assembles a living being and abandons it. What follows is less a monster story than an argument about creation, responsibility and loneliness.",
            genre = "Fiction",
            publishedYear = 1818,
            language = "English",
            pageCount = 280,
            format = BookFormat.PDF,
            status = ReadingStatus.READING,
            readOffset = 96,
            startDate = NOW - 6 * DAY,
            addedAt = NOW - 12 * DAY,
            updatedAt = NOW - 3 * DAY,
        ),
        Book(
            id = 5,
            title = "Walden",
            author = "Henry David Thoreau",
            description = "Two years in a cabin by a pond in Massachusetts, recorded as an experiment in living deliberately.",
            genre = "Nature",
            publishedYear = 1854,
            language = "English",
            pageCount = 352,
            status = ReadingStatus.ON_HOLD,
            ratingTenths = 30,
            tags = listOf("slow"),
            startDate = NOW - 80 * DAY,
            addedAt = NOW - 90 * DAY,
            updatedAt = NOW - 50 * DAY,
        ),
        Book(
            id = 6,
            title = "The Metamorphosis",
            author = "Franz Kafka",
            description = "A travelling salesman wakes as an insect, and his family slowly reorganises around the inconvenience.",
            genre = "Fiction",
            publishedYear = 1915,
            language = "English",
            pageCount = 74,
            format = BookFormat.TXT,
            status = ReadingStatus.FINISHED,
            ratingTenths = 35,
            review = "Read it twice in one week to see how the comedy turns into grief.",
            startDate = NOW - 45 * DAY,
            finishDate = NOW - 43 * DAY,
            addedAt = NOW - 70 * DAY,
            updatedAt = NOW - 43 * DAY,
        ),
        Book(
            id = 7,
            title = "A Room of One's Own",
            author = "Virginia Woolf",
            description = "An essay built from two lectures on women and fiction, money and the conditions a mind needs in order to work.",
            genre = "Essays",
            publishedYear = 1929,
            language = "English",
            pageCount = 172,
            status = ReadingStatus.DROPPED,
            ratingTenths = 20,
            addedAt = NOW - 100 * DAY,
            updatedAt = NOW - 95 * DAY,
        ),
        Book(
            id = 8,
            title = "The Art of War",
            author = "Sun Tzu",
            description = "Thirteen short chapters on strategy, terrain and the cost of long campaigns.",
            genre = "Strategy",
            publishedYear = 5,
            language = "English",
            pageCount = 68,
            status = ReadingStatus.WANT_TO_READ,
            addedAt = NOW - 3 * DAY,
            updatedAt = NOW - 3 * DAY,
        ),
        Book(
            id = 9,
            title = "Essays",
            author = "Michel de Montaigne",
            description = "Self-examination as a literary form: the essays that invented the essay.",
            genre = "Essays",
            publishedYear = 1580,
            language = "English",
            pageCount = 1344,
            status = ReadingStatus.WANT_TO_READ,
            addedAt = NOW - 18 * DAY,
            updatedAt = NOW - 18 * DAY,
        ),
    )

    fun collections(): List<Collection> = listOf(
        Collection(id = 1, name = "Philosophy", description = "Slow reading, one section a night.", colorHex = "#4C5A4B", bookCount = 3),
        Collection(id = 2, name = "Winter reads", description = "Long books for cold evenings.", colorHex = "#3D4C5A", bookCount = 2),
        Collection(id = 3, name = "Reread pile", description = "", colorHex = "#B46F50", bookCount = 1),
    )
}
