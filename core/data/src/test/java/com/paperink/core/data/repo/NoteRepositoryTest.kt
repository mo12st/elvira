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
class NoteRepositoryTest {

    private lateinit var db: PaperDatabase
    private lateinit var notes: NoteRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PaperDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        notes = NoteRepository(db.noteDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `a note keeps its own words and the place he was reading`() = runBlocking {
        notes.add(
            text = "  something I want to think about  ",
            bookId = 4L,
            bookTitle = "A Book",
            position = 77,
            positionKind = VocabularyEntity.POSITION_PAGE,
            now = 10L,
        )

        val all = notes.notes().first()
        assertEquals(1, all.size)
        assertEquals("something I want to think about", all[0].text)
        assertEquals(4L, all[0].bookId)
        assertEquals(77, all[0].position)
    }

    @Test
    fun `a blank note is not stored`() = runBlocking {
        assertEquals(0L, notes.add("   ", now = 1L))
        assertTrue(notes.notes().first().isEmpty())
    }

    @Test
    fun `a note can be rewritten, and emptying it removes it`() = runBlocking {
        val id = notes.add("first thought", now = 1L)
        notes.edit(id, "second thought", now = 5L)
        assertEquals("second thought", notes.notes().first()[0].text)
        assertEquals(5L, notes.notes().first()[0].updatedAt)

        notes.edit(id, "   ", now = 9L)
        assertTrue(notes.notes().first().isEmpty())
    }

    @Test
    fun `notes for one book are kept apart from the rest`() = runBlocking {
        notes.add("in one book", bookId = 1L, now = 1L)
        notes.add("in another", bookId = 2L, now = 2L)
        notes.add("nowhere in particular", now = 3L)

        assertEquals(1, notes.notesForBook(1L).first().size)
        assertEquals(1, notes.notesForBook(2L).first().size)
        assertEquals(3, notes.notes().first().size)
    }
}
