package com.paperink.core.data.repo

import com.paperink.core.data.db.BookDao
import com.paperink.core.data.local.DocumentKeys
import com.paperink.core.data.db.toEntity
import com.paperink.core.data.db.toModel
import com.paperink.core.model.Book
import com.paperink.core.model.ReadingStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class LibraryStats(
    val books: Int = 0,
    val reading: Int = 0,
    val finished: Int = 0,
    val wantToRead: Int = 0,
    val rated: Int = 0,
    val averageRatingTenths: Int? = null,
    val favorites: Int = 0,
)

class BookRepository(private val dao: BookDao) {

    fun observeBooks(): Flow<List<Book>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    fun observeBook(id: Long): Flow<Book?> = dao.observe(id).map { it?.toModel() }

    suspend fun getBook(id: Long): Book? = dao.get(id)?.toModel()

    suspend fun allBooks(): List<Book> = dao.all().map { it.toModel() }

    /**
     * Inserts or updates a book. Status changes keep the reading dates honest:
     * moving to Reading stamps a start date if there is none, moving to
     * Finished stamps a finish date, and moving away from Finished clears it.
     */
    suspend fun save(book: Book, now: Long = System.currentTimeMillis()): Long {
        val existing = if (book.id != 0L) dao.get(book.id) else null
        val previous = existing?.toModel()
        var startDate = book.startDate ?: previous?.startDate
        var finishDate = book.finishDate ?: previous?.finishDate

        if (book.status == ReadingStatus.READING && startDate == null) startDate = now
        if (book.status == ReadingStatus.FINISHED) {
            if (finishDate == null) finishDate = now
            if (startDate == null) startDate = finishDate
        } else if (previous?.status == ReadingStatus.FINISHED) {
            finishDate = null
        }

        val entity = book.copy(
            startDate = startDate,
            finishDate = finishDate,
            addedAt = if (book.id == 0L) now else book.addedAt,
            updatedAt = now,
        ).toEntity()

        return if (book.id == 0L) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            book.id
        }
    }

    suspend fun setStatus(id: Long, status: ReadingStatus, now: Long = System.currentTimeMillis()) {
        val current = dao.get(id)?.toModel() ?: return
        save(current.copy(status = status), now)
    }

    suspend fun setRating(id: Long, tenths: Int?, now: Long = System.currentTimeMillis()) {
        val current = dao.get(id)?.toModel() ?: return
        save(current.copy(ratingTenths = tenths), now)
    }

    suspend fun setFavorite(id: Long, favorite: Boolean, now: Long = System.currentTimeMillis()) {
        val current = dao.get(id)?.toModel() ?: return
        save(current.copy(favorite = favorite), now)
    }

    suspend fun setReview(id: Long, review: String, tags: List<String>, now: Long = System.currentTimeMillis()) {
        val current = dao.get(id)?.toModel() ?: return
        save(current.copy(review = review, tags = tags), now)
    }

    suspend fun delete(ids: List<Long>) = dao.delete(ids)

    suspend fun isDuplicate(title: String, author: String, excludeId: Long = 0L): Boolean =
        dao.countDuplicates(title.trim(), author.trim(), excludeId) > 0

    /**
     * The document each book points at, in the form that survives being reached two ways.
     * A folder scan and the file picker produce different URIs for the same file, so this is
     * what stops the same book landing on the shelf twice.
     */
    /**
     * Counts for the Profile screen, taken from his own library and nothing else. Every
     * number here is a count of rows; none of it is estimated.
     */
    suspend fun stats(): LibraryStats = LibraryStats(
        books = dao.countAll(),
        reading = dao.countByStatus(ReadingStatus.READING.storage),
        finished = dao.countByStatus(ReadingStatus.FINISHED.storage),
        wantToRead = dao.countByStatus(ReadingStatus.WANT_TO_READ.storage),
        rated = dao.countRated(),
        averageRatingTenths = dao.averageRatingTenths()?.toInt(),
        favorites = dao.countFavorites(),
    )

    suspend fun saveReadOffset(id: Long, offset: Int) = dao.updateReadOffset(id, offset.coerceAtLeast(0))

    suspend fun saveBookmark(id: Long, offset: Int) = dao.updateBookmarkOffset(id, offset.coerceAtLeast(0))

    suspend fun saveLocalPath(id: Long, path: String?) = dao.updateLocalPath(id, path)

    suspend fun fileKeys(): Set<String> =
        dao.fileUris().map { DocumentKeys.of(it) }.filter { it.isNotBlank() }.toSet()
}
