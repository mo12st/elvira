package com.paperink.core.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.paperink.core.data.db.PaperDatabase
import com.paperink.core.data.db.VocabularyEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class KnowledgeRepositoryTest {

    private lateinit var db: PaperDatabase
    private lateinit var repo: KnowledgeRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PaperDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = KnowledgeRepository(db.knowledgeDao(), db.noteDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `a lookup is kept with the book and the place it came from`() = runBlocking {
        repo.recordLookup(
            term = "خيال",
            language = "ar",
            translation = "imagination",
            bookId = 7L,
            bookTitle = "A Book",
            position = 42,
            positionKind = VocabularyEntity.POSITION_PAGE,
            now = 100L,
        )

        val words = repo.vocabulary().first()
        assertEquals(1, words.size)
        assertEquals("خيال", words[0].term)
        assertEquals("imagination", words[0].translation)
        assertEquals(7L, words[0].bookId)
        assertEquals(42, words[0].position)
        assertEquals(VocabularyEntity.POSITION_PAGE, words[0].positionKind)
        assertEquals(1, words[0].lookups)
    }

    @Test
    fun `the same word twice is one entry that counts twice and takes the newer meaning`() = runBlocking {
        repo.recordLookup("word", "en", "first meaning", now = 100L)
        repo.recordLookup("word", "en", "second meaning", now = 200L)

        val words = repo.vocabulary().first()
        assertEquals(1, words.size)
        assertEquals(2, words[0].lookups)
        assertEquals("second meaning", words[0].translation)
        assertEquals(200L, words[0].lastSeenAt)
    }

    @Test
    fun `the same spelling in two languages is two entries`() = runBlocking {
        repo.recordLookup("سلام", "ar", "peace", now = 1L)
        repo.recordLookup("سلام", "en", "a greeting", now = 2L)
        assertEquals(2, repo.vocabulary().first().size)
    }

    @Test
    fun `a blank selection is not kept`() = runBlocking {
        val id = repo.recordLookup("   ", "ar", "nothing", now = 1L)
        assertEquals(0L, id)
        assertTrue(repo.vocabulary().first().isEmpty())
    }

    @Test
    fun `a quote keeps its words, its note and its place, and can be removed`() = runBlocking {
        val id = repo.saveQuote(
            bookId = 3L,
            bookTitle = "A Book",
            bookAuthor = "A. Reader",
            text = "  a passage he kept  ",
            note = "why it mattered",
            position = 12,
            positionKind = VocabularyEntity.POSITION_OFFSET,
            now = 500L,
        )
        assertTrue(id > 0L)

        val quotes = repo.quotes().first()
        assertEquals(1, quotes.size)
        assertEquals("a passage he kept", quotes[0].text)
        assertEquals(12, quotes[0].position)

        // The note written on a passage is a real note, and the passage only points at it.
        repo.saveQuoteNote(id, 3L, "A Book", 12, VocabularyEntity.POSITION_OFFSET, "why it mattered", now = 600L)
        val written = repo.notesOnQuotes().first()
        assertEquals(1, written.size)
        assertEquals("why it mattered", written[0].text)
        assertEquals(id, written[0].quoteId)

        repo.saveQuoteNote(id, 3L, "A Book", 12, VocabularyEntity.POSITION_OFFSET, "a better note", now = 700L)
        val rewritten = repo.notesOnQuotes().first()
        assertEquals(1, rewritten.size)
        assertEquals("a better note", rewritten[0].text)

        repo.removeQuote(id)
        assertTrue(repo.quotes().first().isEmpty())
    }

    @Test
    fun `an empty quote is not kept`() = runBlocking {
        val id = repo.saveQuote(1L, "A Book", "A. Reader", "   ", now = 1L)
        assertEquals(0L, id)
        assertTrue(repo.quotes().first().isEmpty())
    }

    @Test
    fun `the note on a passage survives the passage being removed`() = runBlocking {
        val id = repo.saveQuote(3L, "A Book", "A. Reader", "a passage he kept", now = 1L)
        repo.saveQuoteNote(id, 3L, "A Book", 0, VocabularyEntity.POSITION_NONE, "what I thought", now = 2L)

        repo.removeQuote(id)

        assertTrue(repo.quotes().first().isEmpty())
        val notes = db.noteDao().observeAll().first()
        assertEquals(1, notes.size)
        assertEquals("what I thought", notes[0].text)
        assertEquals(null, notes[0].quoteId)
        assertEquals("A Book", notes[0].bookTitle)
    }

    @Test
    fun `emptying the note on a passage removes the note and leaves the passage`() = runBlocking {
        val id = repo.saveQuote(3L, "A Book", "A. Reader", "a passage he kept", now = 1L)
        repo.saveQuoteNote(id, 3L, "A Book", 0, VocabularyEntity.POSITION_NONE, "first thought", now = 2L)
        repo.saveQuoteNote(id, 3L, "A Book", 0, VocabularyEntity.POSITION_NONE, "   ", now = 3L)

        assertEquals(1, repo.quotes().first().size)
        assertTrue(db.noteDao().observeAll().first().isEmpty())
    }

    @Test
    fun `a note he writes himself is not touched when a passage is removed`() = runBlocking {
        val notes = NoteRepository(db.noteDao())
        notes.add("a free note", now = 1L)
        val quoteId = repo.saveQuote(3L, "A Book", "A. Reader", "a passage", now = 2L)

        repo.removeQuote(quoteId)

        val left = db.noteDao().observeAll().first()
        assertEquals(1, left.size)
        assertEquals("a free note", left[0].text)
        assertEquals(null, left[0].quoteId)
    }
}
