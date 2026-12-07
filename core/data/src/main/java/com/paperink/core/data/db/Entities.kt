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
