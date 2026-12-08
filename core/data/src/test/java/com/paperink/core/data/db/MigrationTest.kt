package com.paperink.core.data.db

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A library written by the last build opens on this one.
 *
 * `paper-ink-v8.db` is a real database written by the previous schema, with a book and one OCR
 * page in it, so this proves the migration against a file that exists rather than against a
 * description of one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MigrationTest {

    private fun installOldDatabase(context: Context, name: String = "paper-ink-v8.db"): File {
        val target = context.getDatabasePath("paper-ink.db")
        target.parentFile?.mkdirs()
        target.delete()
        val resource = javaClass.classLoader!!.getResourceAsStream(name)
            ?: error("$name is missing from the test resources")
        resource.use { input -> target.outputStream().use { input.copyTo(it) } }
        return target
    }

    @Test
    fun `a library from the last build keeps its books and gains the knowledge tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installOldDatabase(context)

        val db = PaperDatabase.build(context)
        try {
            val books = db.bookDao().all()
            assertEquals(1, books.size)
            assertEquals("Kept Book", books[0].title)
            assertEquals(40, books[0].ratingTenths)
            // The version that records what each file is leaves every book already on the shelf
            // readable: a migration never turns something he could open into junk.
            assertEquals("book", books[0].classification)
            assertEquals("", books[0].outsideSource)

            val page = db.ocrDao().get(1L, 3)
            assertNotNull(page)
            assertEquals("page three", page!!.text)

            // The new tables are there and usable on the migrated file.
            val id = db.knowledgeDao().insertVocabulary(
                VocabularyEntity(
                    term = "كلمة",
                    language = "ar",
                    translation = "a word",
                    createdAt = 1L,
                    lastSeenAt = 1L,
                ),
            )
            assertTrue(id > 0L)
            assertNotNull(db.knowledgeDao().findVocabulary("كلمة", "ar"))

            val quoteId = db.knowledgeDao().insertQuote(
                QuoteEntity(
                    bookId = 1L,
                    bookTitle = "Kept Book",
                    bookAuthor = "A. Reader",
                    text = "a kept passage",
                    createdAt = 2L,
                ),
            )
            assertTrue(quoteId > 0L)

            val noteId = db.noteDao().insert(
                NoteEntity(
                    text = "a note he wrote",
                    bookId = 1L,
                    bookTitle = "Kept Book",
                    createdAt = 3L,
                    updatedAt = 3L,
                ),
            )
            assertTrue(noteId > 0L)
            assertEquals(1, db.noteDao().observeAll().first().size)
        } finally {
            db.close()
        }
    }

    /**
     * A library written by 0.7.10 itself.
     *
     * `paper-ink-v10.db` was produced by running that build's own database code, not by describing
     * it: it holds a book, a kept passage with a note written on it, a note with no passage, and a
     * looked-up word. The migration has to move that note onto the passage without losing it, and
     * leave the free note alone.
     */
    @Test
    fun `a library from the last release keeps its notes and links the one written on a passage`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installOldDatabase(context, "paper-ink-v10.db")

        val db = PaperDatabase.build(context)
        try {
            val books = db.bookDao().all()
            assertEquals(1, books.size)
            assertEquals("Kept Book", books[0].title)

            val quotes = db.knowledgeDao().observeQuotes().first()
            assertEquals(1, quotes.size)
            // The note text moved into the notes table; the passage keeps only the link.
            assertEquals("", quotes[0].note)

            val notes = db.noteDao().observeAll().first()
            assertEquals(2, notes.size)
            val onQuote = notes.first { it.quoteId != null }
            assertEquals(quotes[0].id, onQuote.quoteId)
            assertEquals("what I thought of it", onQuote.text)
            assertEquals("Kept Book", onQuote.bookTitle)

            val free = notes.first { it.quoteId == null }
            assertEquals("a note he wrote", free.text)

            assertEquals("melancholy", db.knowledgeDao().observeVocabulary().first()[0].term)

            // And the link behaves: the note written on a passage outlives the passage.
            db.noteDao().detachFromQuote(quotes[0].id)
            db.knowledgeDao().deleteQuote(quotes[0].id)
            val left = db.noteDao().observeAll().first()
            assertEquals(2, left.size)
            assertTrue(left.all { it.quoteId == null })
        } finally {
            db.close()
        }
    }
}
