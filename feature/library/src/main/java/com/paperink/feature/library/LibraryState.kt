package com.paperink.feature.library

import com.paperink.core.model.Book
import com.paperink.core.model.BookClass
import com.paperink.core.model.Collection
import com.paperink.core.model.ReadingStatus

enum class LibraryView(val storage: String) {
    GRID("grid"), LIST("list"), SHELF("shelf");

    companion object {
        fun from(value: String?): LibraryView = entries.firstOrNull { it.storage == value } ?: GRID
    }
}

enum class LibrarySort(val storage: String) {
    RECENT("recent"), TITLE("title"), AUTHOR("author"), RATING("rating"), YEAR("year");

    companion object {
        fun from(value: String?): LibrarySort = entries.firstOrNull { it.storage == value } ?: RECENT
    }
}

/**
 * Which part of the library the shelf is showing.
 *
 * [READABLE] is everything he can read, scans included: a scan is a book with a cost, not a
 * lesser file, so it is on the shelf by default and marked. [SCANS] narrows to those alone,
 * which is how he hides them when he wants to. [JUNK] is the files that cannot be read at all;
 * they are recorded, kept out of the way, and reachable only when he asks for them.
 */
enum class LibraryScope(val storage: String) {
    READABLE("readable"), SCANS("scans"), JUNK("junk"), LIKED("liked");

    companion object {
        fun from(value: String?): LibraryScope = entries.firstOrNull { it.storage == value } ?: READABLE
    }
}

/**
 * The shelf's filters, as plain functions over the loaded books.
 *
 * Kept out of the view model so the rule that decides what a shelf contains can be tested
 * without a screen, a database or a phone.
 */
internal object LibraryFilters {

    fun apply(
        books: List<Book>,
        query: String,
        filter: ReadingStatus?,
        scope: LibraryScope,
    ): List<Book> {
        val trimmed = query.trim()
        return books.filter { book ->
            val matchesScope = when (scope) {
                LibraryScope.READABLE -> book.bookClass != BookClass.JUNK
                LibraryScope.SCANS -> book.bookClass == BookClass.SCAN
                LibraryScope.JUNK -> book.bookClass == BookClass.JUNK
                // Liked is a shelf of the books he can read and marked, not of junk he once starred.
                LibraryScope.LIKED -> book.favorite && book.bookClass != BookClass.JUNK
            }
            val matchesStatus = filter == null || book.status == filter
            val matchesQuery = trimmed.isEmpty() ||
                book.title.contains(trimmed, ignoreCase = true) ||
                book.author.contains(trimmed, ignoreCase = true)
            matchesScope && matchesStatus && matchesQuery
        }
    }

    /** How many readable books sit on each shelf, so a shelf can say its size before opening it. */
    fun statusCounts(books: List<Book>): Map<ReadingStatus, Int> =
        ReadingStatus.entries.associateWith { status ->
            books.count { it.status == status && it.bookClass != BookClass.JUNK }
        }

    fun likedCount(books: List<Book>): Int =
        books.count { it.favorite && it.bookClass != BookClass.JUNK }
}

data class LibraryState(
    val isLoading: Boolean = true,
    val books: List<Book> = emptyList(),
    val totalCount: Int = 0,
    val missingMetadata: Int = 0,
    val importProgress: ImportProgress? = null,
    val query: String = "",
    val searchOpen: Boolean = false,
    val filter: ReadingStatus? = null,
    val scope: LibraryScope = LibraryScope.READABLE,
    /** How many files were recorded but cannot be read; the junk chip appears only when this is not zero. */
    val junkCount: Int = 0,
    /** How many books on the shelf are scans, so the scan chip can say how many it would show. */
    val scanCount: Int = 0,
    /** How many books sit on each reading shelf, and how many are liked. */
    val statusCounts: Map<ReadingStatus, Int> = emptyMap(),
    val likedCount: Int = 0,
    val sort: LibrarySort = LibrarySort.RECENT,
    val view: LibraryView = LibraryView.GRID,
    val selection: Set<Long> = emptySet(),
    val collections: List<Collection> = emptyList(),
    val panel: LibraryPanel = LibraryPanel.NONE,
    val menu: LibraryMenu = LibraryMenu.NONE,
    val importMessage: ImportMessage? = null,
    val scanMessage: ScanMessage? = null,
    val folder: BookFolder? = null,
    val scanning: Boolean = false,
    val scanFound: Int = 0,
) {
    val isSelecting: Boolean get() = selection.isNotEmpty()
    val hasNoBooksAtAll: Boolean get() = !isLoading && totalCount == 0
}

/** Which file is being read right now, and how many are left. */
data class ImportProgress(val index: Int, val total: Int, val fileName: String)

/** The folder the person pointed Elvira at, once it has been granted. */
data class BookFolder(val uri: String, val name: String)

/**
 * What to say after an import or a folder scan. Most of the time it is a count of what
 * arrived; the two other kinds exist because "nothing found" and "that folder is gone" are
 * not the same as "0 added".
 */
data class ImportMessage(
    val added: Int = 0,
    val duplicates: Int = 0,
    val kind: Kind = Kind.IMPORTED,
) {
    enum class Kind { IMPORTED, NOTHING_FOUND, FOLDER_UNREADABLE }
}

/**
 * What one folder scan saw, kept whole so the banner can say why nothing arrived: how many
 * files were there, how many were the right kind, how many were already on the shelf, and
 * whether the folder itself could be read at all.
 */
data class ScanMessage(
    /** Empty for a scan of the whole phone, which has no folder to name. */
    val folder: String,
    val fromPhone: Boolean = false,
    val found: Int,
    val added: Int,
    val duplicates: Int,
    val seen: Int,
    val skipped: Int,
    val skippedNames: List<String>,
    val unreadableFolders: Int,
    val hiddenFolders: Int,
    val tooDeepFolders: Int,
    val heldNothing: Boolean,
    val nothingCouldBeRead: Boolean,
)

enum class LibraryPanel { NONE, STATUS, COLLECTION, DELETE }

enum class LibraryMenu { NONE, SORT, VIEW }
