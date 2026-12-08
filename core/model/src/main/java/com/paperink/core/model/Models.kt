package com.paperink.core.model

enum class ReadingStatus(val storage: String) {
    WANT_TO_READ("want_to_read"),
    READING("reading"),
    FINISHED("finished"),
    ON_HOLD("on_hold"),
    DROPPED("dropped");

    companion object {
        fun from(value: String?): ReadingStatus =
            entries.firstOrNull { it.storage == value } ?: WANT_TO_READ
    }
}

enum class BookFormat(val storage: String) {
    EPUB("epub"),
    PDF("pdf"),
    TXT("txt"),
    PRINT("print"),
    OTHER("other");

    companion object {
        fun from(value: String?): BookFormat? =
            if (value == null) null else entries.firstOrNull { it.storage == value } ?: OTHER

        fun fromFileName(name: String): BookFormat = when (name.substringAfterLast('.', "").lowercase()) {
            "epub" -> EPUB
            "pdf" -> PDF
            "txt" -> TXT
            else -> OTHER
        }
    }
}

/**
 * What Elvira decided a book's file is, which decides whether it belongs on the shelf.
 *
 * [BOOK] and [SCAN] are both things he can read: a scan is a book whose pages are pictures of
 * text, so the reader has to OCR it, and that cost is shown instead of being hidden. [JUNK] is
 * a file that cannot be read at all: a saved web page wearing a .pdf name, a download stub, a
 * zip that is not an EPUB. A junk file is recorded rather than deleted, and it is kept out of
 * the shelf until he asks to see it.
 */
enum class BookClass(val storage: String) {
    BOOK("book"),
    SCAN("scan"),
    JUNK("junk");

    companion object {
        fun from(value: String?): BookClass =
            entries.firstOrNull { it.storage == value } ?: BOOK
    }
}

data class Book(
    val id: Long = 0L,
    val title: String,
    val author: String = "",
    val description: String = "",
    val genre: String = "",
    val publisher: String = "",
    val publishedYear: Int? = null,
    val language: String = "",
    val isbn: String = "",
    val pageCount: Int? = null,
    val format: BookFormat? = null,
    val fileUri: String? = null,
    val coverPath: String? = null,
    val metadataSource: String? = null,
    /** Where an online book came from, kept so the details page can show it and be checked. */
    /** The copy kept in app storage after the first open, and where the reader left off. */
    val localPath: String? = null,
    val readOffset: Int = 0,
    /** A place he marked on purpose, which is not the same as where he stopped reading. */
    val bookmarkOffset: Int = 0,
    val sourceId: String = "",
    val sourceName: String = "",
    val sourceUrl: String = "",
    /** The rights line the source itself states. Never written by us. */
    val licence: String = "",
    val status: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val ratingTenths: Int? = null,
    val favorite: Boolean = false,
    val review: String = "",
    val tags: List<String> = emptyList(),
    val startDate: Long? = null,
    val finishDate: Long? = null,
    val rereadCount: Int = 0,
    val addedAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** What Elvira decided the file is: a book, a scan, or something that cannot be read. */
    val bookClass: BookClass = BookClass.BOOK,
    /** The one signal that decided it, so the decision can be seen and argued with. */
    val bookClassReason: String = "",
    /**
     * Where an author or a blurb came from when the file carried none. Empty when the file
     * itself answered, which is the case that needs no label.
     */
    val outsideSource: String = "",
    /** The page the outside answer came from, so it can be checked. */
    val outsideUrl: String = "",
) {
    val rating: Float?
        get() = ratingTenths?.let { it / 10f }
}

/**
 * How far into a book the reader is, when that can be said honestly.
 *
 * A PDF stores the page it stopped on and knows how many pages it has, so the fraction is real.
 * A text or EPUB file stores a character offset and no total, and a made-up fraction would be
 * worse than none, so those books get null and the card shows no bar.
 */
val Book.readingFraction: Float?
    get() {
        // Only a PDF stores a page number that can be compared with a page count.
        if (format != BookFormat.PDF) return null
        val pages = pageCount ?: return null
        if (pages <= 0) return null
        val position = readOffset.coerceAtLeast(0)
        if (position <= 0) return null
        return (position.toFloat() / pages).coerceIn(0f, 1f)
    }

data class Collection(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val colorHex: String = "#B46F50",
    val createdAt: Long = 0L,
    val bookCount: Int = 0,
)
