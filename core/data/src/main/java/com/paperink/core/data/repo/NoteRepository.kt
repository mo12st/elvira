package com.paperink.core.data.repo

import com.paperink.core.data.db.NoteDao
import com.paperink.core.data.db.NoteEntity
import com.paperink.core.data.db.VocabularyEntity
import kotlinx.coroutines.flow.Flow

/**
 * Notes that stand on their own.
 *
 * A note is not a quote: he writes it himself, nothing is selected to make it, and it is not
 * pinned to a passage. It keeps the book and the place he was at so he can go back, and its own
 * words are his.
 */
class NoteRepository(private val dao: NoteDao) {

    fun notes(): Flow<List<NoteEntity>> = dao.observeAll()

    fun count(): Flow<Int> = dao.observeCount()

    fun notesForBook(bookId: Long): Flow<List<NoteEntity>> = dao.observeForBook(bookId)

    /** Writes a note. A blank one is not stored, so an empty field cannot leave an empty row. */
    suspend fun add(
        text: String,
        bookId: Long? = null,
        bookTitle: String = "",
        position: Int = 0,
        positionKind: String = VocabularyEntity.POSITION_NONE,
        quoteId: Long? = null,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return 0L
        return dao.insert(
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
    }

    /** Rewrites a note. Emptying it removes it, rather than leaving a note with nothing in it. */
    suspend fun edit(id: Long, text: String, now: Long = System.currentTimeMillis()) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            dao.delete(id)
        } else {
            dao.updateText(id, clean, now)
        }
    }

    suspend fun remove(id: Long) = dao.delete(id)
}
