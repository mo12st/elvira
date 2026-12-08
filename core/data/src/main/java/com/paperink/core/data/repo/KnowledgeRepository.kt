package com.paperink.core.data.repo

import com.paperink.core.data.db.KnowledgeDao
import com.paperink.core.data.db.NoteDao
import com.paperink.core.data.db.NoteEntity
import com.paperink.core.data.db.QuoteEntity
import com.paperink.core.data.db.VocabularyEntity
import kotlinx.coroutines.flow.Flow

/**
 * The words he looked up and the passages he kept.
 *
 * A lookup is recorded by the reader as soon as it comes back: the vocabulary is meant to grow out
 * of his own reading without him filing anything. A passage is recorded only when he asks for it,
 * because keeping a quote is a decision.
 */
class KnowledgeRepository(
    private val dao: KnowledgeDao,
    private val noteDao: NoteDao,
) {

    fun vocabulary(): Flow<List<VocabularyEntity>> = dao.observeVocabulary()

    fun vocabularyCount(): Flow<Int> = dao.observeVocabularyCount()

    fun quotes(): Flow<List<QuoteEntity>> = dao.observeQuotes()

    fun quoteCount(): Flow<Int> = dao.observeQuoteCount()

    /** The passages he kept from one book, so the reader can paint them where they belong. */
    fun quotesForBook(bookId: Long): Flow<List<QuoteEntity>> = dao.observeQuotesForBook(bookId)

    /**
     * Records one lookup. A term he has met before keeps its row, moves to the top, counts again
     * and takes the newer translation; a term seen for the first time is added.
     *
     * [term] is exactly what he selected. Nothing wider is ever passed in.
     */
    suspend fun recordLookup(
        term: String,
        language: String,
        translation: String,
        bookId: Long? = null,
        bookTitle: String = "",
        position: Int = 0,
        positionKind: String = VocabularyEntity.POSITION_NONE,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val clean = term.trim()
        if (clean.isEmpty()) return 0L
        val existing = dao.findVocabulary(clean, language)
        if (existing == null) {
            return dao.insertVocabulary(
                VocabularyEntity(
                    term = clean,
                    language = language,
                    translation = translation.trim(),
                    bookId = bookId,
                    bookTitle = bookTitle,
                    position = position,
                    positionKind = positionKind,
                    createdAt = now,
                    lastSeenAt = now,
                    lookups = 1,
                ),
            )
        }
        dao.updateVocabulary(
            existing.copy(
                translation = translation.trim().ifBlank { existing.translation },
                bookId = bookId ?: existing.bookId,
                bookTitle = bookTitle.ifBlank { existing.bookTitle },
                position = if (bookId != null) position else existing.position,
                positionKind = if (bookId != null) positionKind else existing.positionKind,
                lastSeenAt = now,
                lookups = existing.lookups + 1,
            ),
        )
        return existing.id
    }

    suspend fun removeWord(id: Long) = dao.deleteVocabulary(id)

    /** Keeps a passage. [text] is what he selected, word for word. */
    suspend fun saveQuote(
        bookId: Long,
        bookTitle: String,
        bookAuthor: String,
        text: String,
        note: String = "",
        position: Int = 0,
        positionKind: String = VocabularyEntity.POSITION_NONE,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return 0L
        return dao.insertQuote(
            QuoteEntity(
                bookId = bookId,
                bookTitle = bookTitle,
                bookAuthor = bookAuthor,
                text = clean,
                note = note.trim(),
                position = position,
                positionKind = positionKind,
                createdAt = now,
            ),
        )
    }

    /** The note written on each kept passage, so the archive and the notes list show one note. */
    fun notesOnQuotes(): Flow<List<NoteEntity>> = noteDao.observeOnQuotes()

    /**
     * Writes the note on a passage.
     *
     * There is one note per passage: it is written on the first word, rewritten after that, and
     * removed when he empties it. Nothing is copied into the quote, so the text in the archive and
     * the text in the notes list cannot drift apart.
     */
    suspend fun saveQuoteNote(
        quoteId: Long,
        bookId: Long,
        bookTitle: String,
        position: Int,
        positionKind: String,
        note: String,
        now: Long = System.currentTimeMillis(),
    ) {
        val clean = note.trim()
        val existing = noteDao.forQuote(quoteId)
        when {
            clean.isEmpty() && existing != null -> noteDao.delete(existing.id)
            clean.isEmpty() -> Unit
            existing == null -> noteDao.insert(
                NoteEntity(
                    bookId = bookId,
                    bookTitle = bookTitle,
                    text = clean,
                    position = position,
                    positionKind = positionKind,
                    createdAt = now,
                    updatedAt = now,
                    quoteId = quoteId,
                ),
            )
            else -> noteDao.updateText(existing.id, clean, now)
        }
    }

    /**
     * Removes a kept passage.
     *
     * The note he wrote on it is not a copy and is not thrown away with it: the note is unhooked
     * first and stands as a free note, because those are his own words about a passage that is
     * gone, and losing them would be losing the only thing here he cannot retype from the book.
     */
    suspend fun removeQuote(id: Long) {
        noteDao.detachFromQuote(id)
        dao.deleteQuote(id)
    }
}
