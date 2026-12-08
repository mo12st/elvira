package com.paperink.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        CollectionEntity::class,
        CollectionBookEntity::class,
        OcrPageEntity::class,
        VocabularyEntity::class,
        QuoteEntity::class,
        NoteEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
abstract class PaperDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun collectionDao(): CollectionDao
    abstract fun ocrDao(): OcrDao
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun noteDao(): NoteDao

    companion object {
        /** Adds the cover path and the record of where a book's metadata came from. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN coverPath TEXT")
                db.execSQL("ALTER TABLE books ADD COLUMN metadataSource TEXT")
            }
        }

        /** Records where an online book came from, and the rights its source states. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN sourceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN sourceName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN licence TEXT NOT NULL DEFAULT ''")
            }
        }

        /** The reader's copy of a book and the place the reader left off. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN localPath TEXT")
                db.execSQL("ALTER TABLE books ADD COLUMN readOffset INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Removes the six sample books an earlier build could plant on the shelf.
         *
         * They are told apart from a book he entered himself by their full description, which
         * was written for the sample shelf and appears nowhere else, plus the title, author and
         * year. A row that matches on title and author but carries his own description is left
         * alone: that is his book, not the sample. Nothing he imported from a file matches,
         * because every sample row has no file.
         */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for ((title, author, year, description) in SEEDED_BOOKS) {
                    val where = "title = ? AND author = ? AND publishedYear = ? AND description = ? " +
                        "AND fileUri IS NULL AND localPath IS NULL"
                    val args = arrayOf<Any>(title, author, year, description)
                    db.execSQL(
                        "DELETE FROM collection_books WHERE bookId IN " +
                            "(SELECT id FROM books WHERE $where)",
                        args,
                    )
                    db.execSQL("DELETE FROM books WHERE $where", args)
                }
            }
        }

        /** The text OCR reads off each page of a scanned book, kept per page. */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS ocr_pages (" +
                        "bookId INTEGER NOT NULL, pageIndex INTEGER NOT NULL, " +
                        "text TEXT NOT NULL, confidence INTEGER NOT NULL, " +
                        "dpi INTEGER NOT NULL, createdAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(bookId, pageIndex))",
                )
            }
        }

        /** The place he marked in a book, kept apart from where he last stopped reading. */
        /**
         * Keeps what the OCR engine already produced and used to throw away: the box of each line
         * and the confidence of each word. Pages read before this keep an empty layout and fall
         * back to the page's own confidence.
         */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ocr_pages ADD COLUMN layout TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN bookmarkOffset INTEGER NOT NULL DEFAULT 0")
            }
        }


        /**
         * The knowledge layer: the words he looked up and the passages he kept.
         *
         * Both tables are new and nothing already stored is touched, so a library from the last
         * build opens with its books, places and OCR pages exactly as they were.
         */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vocabulary (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "term TEXT NOT NULL, language TEXT NOT NULL, translation TEXT NOT NULL, " +
                        "bookId INTEGER, bookTitle TEXT NOT NULL, position INTEGER NOT NULL, " +
                        "positionKind TEXT NOT NULL, createdAt INTEGER NOT NULL, " +
                        "lastSeenAt INTEGER NOT NULL, lookups INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vocabulary_term ON vocabulary(term)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vocabulary_lastSeenAt ON vocabulary(lastSeenAt)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS quotes (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "bookId INTEGER NOT NULL, bookTitle TEXT NOT NULL, bookAuthor TEXT NOT NULL, " +
                        "text TEXT NOT NULL, note TEXT NOT NULL, position INTEGER NOT NULL, " +
                        "positionKind TEXT NOT NULL, createdAt INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quotes_bookId ON quotes(bookId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quotes_createdAt ON quotes(createdAt)")
            }
        }

        /** Notes that stand on their own, apart from the passages he kept. */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS notes (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "bookId INTEGER, bookTitle TEXT NOT NULL, text TEXT NOT NULL, " +
                        "position INTEGER NOT NULL, positionKind TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_bookId ON notes(bookId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_updatedAt ON notes(updatedAt)")
            }
        }

        /**
         * A note written on a passage becomes a real note, linked to the passage.
         *
         * Before this, the quote carried its own note text and the notes table was a separate
         * world, so the same thought could exist twice and drift. The note now lives in one row:
         * the passage keeps only the link to it, and a note already written on a passage is
         * carried over rather than dropped.
         */
        /**
         * Records what each file on the shelf was judged to be, and where an author or blurb
         * came from when the file carried none.
         *
         * Every book already on the shelf becomes [com.paperink.core.model.BookClass.BOOK]:
         * nothing that is there now is retroactively called junk, and nothing is hidden from
         * him by a migration. Books imported from here on carry their own verdict.
         */
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN classification TEXT NOT NULL DEFAULT 'book'")
                db.execSQL("ALTER TABLE books ADD COLUMN classificationReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN outsideSource TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN outsideUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN quoteId INTEGER")
                db.execSQL(
                    "INSERT INTO notes (bookId, bookTitle, text, position, positionKind, " +
                        "createdAt, updatedAt, quoteId) " +
                        "SELECT bookId, bookTitle, note, position, positionKind, createdAt, " +
                        "createdAt, id FROM quotes WHERE TRIM(note) <> ''",
                )
                db.execSQL("UPDATE quotes SET note = '' WHERE TRIM(note) <> ''")
            }
        }

        /** Title, author, year and the description the sample shelf carried. */
        private val SEEDED_BOOKS: List<Array<Any>> = listOf(
            arrayOf<Any>(
                "Meditations", "Marcus Aurelius", 180,
                "The private notes of a Roman emperor, written to himself over years of war and " +
                    "plague. Twelve books of short, plain reminders about duty, temper and the " +
                    "limits of control.",
            ),
            arrayOf<Any>(
                "The Prophet", "Kahlil Gibran", 1923,
                "Twenty-six prose poems in which a departing teacher answers questions about " +
                    "love, work, freedom and death. First published in 1923 and never out of " +
                    "print since.",
            ),
            arrayOf<Any>(
                "Pride and Prejudice", "Jane Austen", 1813,
                "Elizabeth Bennet and Mr Darcy misread each other for four hundred pages, and a " +
                    "small English society is examined with the sharpest comedy in the language.",
            ),
            arrayOf<Any>(
                "Frankenstein", "Mary Shelley", 1818,
                "A student assembles a living being and abandons it. What follows is less a " +
                    "monster story than an argument about creation, responsibility and loneliness.",
            ),
            arrayOf<Any>(
                "Walden", "Henry David Thoreau", 1854,
                "Two years in a cabin by a pond in Massachusetts, recorded as an experiment in " +
                    "living deliberately. Part nature writing, part ledger, part argument with " +
                    "his neighbours.",
            ),
            arrayOf<Any>(
                "The Metamorphosis", "Franz Kafka", 1915,
                "A travelling salesman wakes as an insect, and his family slowly reorganises " +
                    "around the inconvenience. A short novella about work, guilt and being " +
                    "looked after.",
            ),
        )

        fun build(context: Context): PaperDatabase =
            Room.databaseBuilder(context, PaperDatabase::class.java, "paper-ink.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
