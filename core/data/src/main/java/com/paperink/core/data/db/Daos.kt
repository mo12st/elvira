package com.paperink.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observe(id: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): BookEntity?

    @Query("SELECT * FROM books ORDER BY id ASC")
    suspend fun all(): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Query("DELETE FROM books WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("SELECT fileUri FROM books WHERE fileUri IS NOT NULL")
    suspend fun fileUris(): List<String>

    /** One column only, so a full-row save from another screen cannot overwrite the place. */
    @Query("UPDATE books SET readOffset = :offset WHERE id = :id")
    suspend fun updateReadOffset(id: Long, offset: Int)

    @Query("UPDATE books SET bookmarkOffset = :offset WHERE id = :id")
    suspend fun updateBookmarkOffset(id: Long, offset: Int)

    @Query("UPDATE books SET localPath = :path WHERE id = :id")
    suspend fun updateLocalPath(id: Long, path: String?)

    @Query("SELECT COUNT(*) FROM books")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM books WHERE status = :status")
    suspend fun countByStatus(status: String): Int

    @Query("SELECT COUNT(*) FROM books WHERE ratingTenths IS NOT NULL")
    suspend fun countRated(): Int

    @Query("SELECT AVG(ratingTenths) FROM books WHERE ratingTenths IS NOT NULL")
    suspend fun averageRatingTenths(): Double?

    @Query("SELECT COUNT(*) FROM books WHERE favorite = 1")
    suspend fun countFavorites(): Int

    @Query(
        "SELECT COUNT(*) FROM books WHERE lower(title) = lower(:title) " +
            "AND lower(author) = lower(:author) AND id != :excludeId",
    )
    suspend fun countDuplicates(title: String, author: String, excludeId: Long): Int
}

@Dao
interface OcrDao {
    @Query("SELECT * FROM ocr_pages WHERE bookId = :bookId AND pageIndex = :page")
    suspend fun get(bookId: Long, page: Int): OcrPageEntity?

    @Query("SELECT * FROM ocr_pages WHERE bookId = :bookId AND pageIndex IN (:pages)")
    suspend fun pages(bookId: Long, pages: List<Int>): List<OcrPageEntity>

    @Query("SELECT COUNT(*) FROM ocr_pages WHERE bookId = :bookId")
    suspend fun count(bookId: Long): Int

    @Query("SELECT pageIndex FROM ocr_pages WHERE bookId = :bookId ORDER BY pageIndex ASC")
    suspend fun storedPages(bookId: Long): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: OcrPageEntity)

    @Query("DELETE FROM ocr_pages WHERE bookId = :bookId")
    suspend fun clear(bookId: Long)
}

@Dao
interface CollectionDao {
    @Query(
        "SELECT c.id AS id, c.name AS name, c.description AS description, c.colorHex AS colorHex, " +
            "c.createdAt AS createdAt, " +
            "(SELECT COUNT(*) FROM collection_books cb WHERE cb.collectionId = c.id) AS bookCount " +
            "FROM collections c ORDER BY c.createdAt ASC",
    )
    fun observeAll(): Flow<List<CollectionRow>>

    @Query(
        "SELECT c.id AS id, c.name AS name, c.description AS description, c.colorHex AS colorHex, " +
            "c.createdAt AS createdAt, " +
            "(SELECT COUNT(*) FROM collection_books cb WHERE cb.collectionId = c.id) AS bookCount " +
            "FROM collections c WHERE c.id = :id",
    )
    fun observeOne(id: Long): Flow<CollectionRow?>

    @Insert
    suspend fun insert(collection: CollectionEntity): Long

    @Update
    suspend fun update(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT bookId FROM collection_books WHERE collectionId = :collectionId ORDER BY position ASC")
    fun observeBookIds(collectionId: Long): Flow<List<Long>>

    @Query("SELECT collectionId FROM collection_books WHERE bookId = :bookId")
    fun observeCollectionIdsForBook(bookId: Long): Flow<List<Long>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM collection_books WHERE collectionId = :collectionId")
    suspend fun maxPosition(collectionId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBooks(rows: List<CollectionBookEntity>)

    @Query("DELETE FROM collection_books WHERE collectionId = :collectionId AND bookId IN (:bookIds)")
    suspend fun removeBooks(collectionId: Long, bookIds: List<Long>)

    @Query("DELETE FROM collection_books WHERE bookId IN (:bookIds)")
    suspend fun removeBooksFromAll(bookIds: List<Long>)
}

/**
 * The words he kept and the passages he kept. Both are his own reading, both stay on the phone.
 */
@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM vocabulary ORDER BY lastSeenAt DESC")
    fun observeVocabulary(): Flow<List<VocabularyEntity>>

    @Query("SELECT COUNT(*) FROM vocabulary")
    fun observeVocabularyCount(): Flow<Int>

    @Query("SELECT * FROM vocabulary WHERE term = :term AND language = :language LIMIT 1")
    suspend fun findVocabulary(term: String, language: String): VocabularyEntity?

    @Insert
    suspend fun insertVocabulary(entry: VocabularyEntity): Long

    @Update
    suspend fun updateVocabulary(entry: VocabularyEntity)

    @Query("DELETE FROM vocabulary WHERE id = :id")
    suspend fun deleteVocabulary(id: Long)

    @Query("SELECT * FROM quotes ORDER BY createdAt DESC")
    fun observeQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT COUNT(*) FROM quotes")
    fun observeQuoteCount(): Flow<Int>

    @Query("SELECT * FROM quotes WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeQuotesForBook(bookId: Long): Flow<List<QuoteEntity>>

    @Insert
    suspend fun insertQuote(quote: QuoteEntity): Long

    @Query("DELETE FROM quotes WHERE id = :id")
    suspend fun deleteQuote(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT COUNT(*) FROM notes")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM notes WHERE bookId = :bookId ORDER BY updatedAt DESC")
    fun observeForBook(bookId: Long): Flow<List<NoteEntity>>

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Query("UPDATE notes SET text = :text, updatedAt = :now WHERE id = :id")
    suspend fun updateText(id: Long, text: String, now: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    /** The notes written on kept passages, so the quote archive can show the same one note. */
    @Query("SELECT * FROM notes WHERE quoteId IS NOT NULL")
    fun observeOnQuotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE quoteId = :quoteId LIMIT 1")
    suspend fun forQuote(quoteId: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun byId(id: Long): NoteEntity?

    /** Unhooks a note from a passage that is going away, so the note itself survives. */
    @Query("UPDATE notes SET quoteId = NULL WHERE quoteId = :quoteId")
    suspend fun detachFromQuote(quoteId: Long)
}
