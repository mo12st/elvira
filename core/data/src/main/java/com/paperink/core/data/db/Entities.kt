package com.paperink.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "books", indices = [Index("status"), Index("updatedAt")])
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String,
    val description: String,
    val genre: String,
    val publisher: String,
    val publishedYear: Int?,
    val language: String,
    val isbn: String,
    val pageCount: Int?,
    val format: String?,
    val fileUri: String?,
    val coverPath: String? = null,
    val metadataSource: String? = null,
    val localPath: String? = null,
    val readOffset: Int = 0,
    /** A second place he marked on purpose, separate from where he last stopped reading. */
    val bookmarkOffset: Int = 0,
    val sourceId: String = "",
    val sourceName: String = "",
    val sourceUrl: String = "",
    val licence: String = "",
    val status: String,
    val ratingTenths: Int?,
    val favorite: Boolean,
    val review: String,
    val tags: String,
    val startDate: Long?,
    val finishDate: Long?,
    val rereadCount: Int,
    val addedAt: Long,
    val updatedAt: Long,
    /** book, scan or junk: what the classifier decided the file is. */
    val classification: String = "book",
    /** The signal that decided it, kept so the decision can be seen and argued with. */
    val classificationReason: String = "",
    /** The catalogue an author or blurb came from when the file carried none. */
    val outsideSource: String = "",
    /** The page that answer came from. */
    val outsideUrl: String = "",
)

/**
 * The text OCR read off one page of a book.
 *
 * Kept per page and forever: a page read once is never read again, so opening the same book a
 * second time costs nothing, and the whole book can be searched later without re-reading it.
 */
@Entity(tableName = "ocr_pages", primaryKeys = ["bookId", "pageIndex"])
data class OcrPageEntity(
    val bookId: Long,
    val pageIndex: Int,
    val text: String,
    val confidence: Int,
    val dpi: Int,
    val createdAt: Long,
    /** The lines the engine read: boxes and per-word confidence. Empty on pages read before this. */
    val layout: String = "",
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val colorHex: String,
    val createdAt: Long,
)

@Entity(
    tableName = "collection_books",
    primaryKeys = ["collectionId", "bookId"],
    indices = [Index("bookId")],
)
data class CollectionBookEntity(
    val collectionId: Long,
    val bookId: Long,
    val position: Int,
)

data class CollectionRow(
    val id: Long,
    val name: String,
    val description: String,
    val colorHex: String,
    val createdAt: Long,
    val bookCount: Int,
)

/**
 * A word or phrase he looked up, kept because it was worth stopping for.
 *
 * It grows out of his own reading rather than out of a list: the term, what the lookup gave back,
 * the book and the place he met it in, and how many times he has come back to it. It lives on this
 * phone, like the rest of the library.
 */
@Entity(tableName = "vocabulary", indices = [Index("term"), Index("lastSeenAt")])
data class VocabularyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** Exactly what he selected, and nothing around it. */
    val term: String,
    /** The language of the term, as a two-letter code, or "" when it could not be told. */
    val language: String,
    /** What the lookup gave back, in the language he was reading in. */
    val translation: String,
    /** The book it came from, when it came from one. */
    val bookId: Long? = null,
    val bookTitle: String = "",
    /** Where he met it: a page number, or a character offset in the text. */
    val position: Int = 0,
    val positionKind: String = POSITION_NONE,
    val createdAt: Long,
    val lastSeenAt: Long,
    val lookups: Int = 1,
) {
    companion object {
        /** A PDF page number. */
        const val POSITION_PAGE = "page"

        /** A character offset into a book's text. */
        const val POSITION_OFFSET = "offset"

        /** No place: a term he looked up outside a book, or one whose place is not known. */
        const val POSITION_NONE = "none"
    }
}

/**
 * A passage he kept, word for word, with the place he met it.
 *
 * The text is what he selected, not a summary of it, so it can be quoted back to the page it came
 * from. The note is his own and may be empty.
 */
@Entity(tableName = "quotes", indices = [Index("bookId"), Index("createdAt")])
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val bookTitle: String,
    val bookAuthor: String,
    val text: String,
    val note: String = "",
    val position: Int = 0,
    val positionKind: String = VocabularyEntity.POSITION_NONE,
    val createdAt: Long,
)

/**
 * A note he wrote, standing on its own.
 *
 * It is not a quote: nothing was selected to make it, and the words are his, not the book's. It
 * belongs to a book and to the place he was reading when he wrote it, so he can find his way back,
 * but it is not pinned to a passage and does not paint on the page.
 */
@Entity(tableName = "notes", indices = [Index("bookId"), Index("updatedAt")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long? = null,
    val bookTitle: String = "",
    val text: String,
    val position: Int = 0,
    val positionKind: String = VocabularyEntity.POSITION_NONE,
    val createdAt: Long,
    val updatedAt: Long,
    /**
     * The passage this note was written on, when it was written on one.
     *
     * A note on a passage is one note, not a copy: it is the same row whether he opens it from the
     * quote archive or from the notes list. It is not a foreign key, because the note outlives the
     * passage: deleting a quote clears this and leaves the words he wrote standing on their own.
     */
    val quoteId: Long? = null,
)
