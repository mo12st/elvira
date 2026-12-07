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

    private fun installOldDatabase(context: Context): File {
        val target = context.getDatabasePath("paper-ink.db")
        target.parentFile?.mkdirs()
        target.delete()
        val resource = javaClass.classLoader!!.getResourceAsStream("paper-ink-v8.db")
            ?: error("paper-ink-v8.db is missing from the test resources")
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
}
