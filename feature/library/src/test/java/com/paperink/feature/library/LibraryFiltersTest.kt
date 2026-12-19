package com.paperink.feature.library

import com.paperink.core.model.Book
import com.paperink.core.model.BookClass
import com.paperink.core.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What each shelf holds, decided without a screen.
 *
 * The shelves he asked for are reading states plus liked, and the one thing that must not happen
 * is a file Elvira cannot open counting as a book on any of them.
 */
class LibraryFiltersTest {

    private fun book(
        id: Long,
        status: ReadingStatus,
        favorite: Boolean = false,
        bookClass: BookClass = BookClass.BOOK,
        title: String = "Book $id",
        author: String = "Writer",
    ) = Book(id = id, title = title, author = author, status = status, favorite = favorite, bookClass = bookClass)

    private val shelf = listOf(
        book(1, ReadingStatus.READING, favorite = true),
        book(2, ReadingStatus.READING),
        book(3, ReadingStatus.WANT_TO_READ),
        book(4, ReadingStatus.FINISHED, favorite = true),
        book(5, ReadingStatus.FINISHED, bookClass = BookClass.JUNK),
        book(6, ReadingStatus.READING, bookClass = BookClass.SCAN),
    )

    @Test
    fun `the reading shelf holds the books being read, scans included`() {
        val shown = LibraryFilters.apply(shelf, "", ReadingStatus.READING, LibraryScope.READABLE)
        assertEquals(listOf(1L, 2L, 6L), shown.map { it.id })
    }

    @Test
    fun `the liked shelf is the books he can read and marked`() {
        val shown = LibraryFilters.apply(shelf, "", null, LibraryScope.LIKED)
        assertEquals(listOf(1L, 4L), shown.map { it.id })
    }

    @Test
    fun `a file that cannot be read is on no shelf`() {
        val counts = LibraryFilters.statusCounts(shelf)
        // A scan is a book with a cost, so it counts; a file that cannot be opened does not.
        assertEquals(3, counts[ReadingStatus.READING])
        assertEquals(1, counts[ReadingStatus.FINISHED])
        assertEquals(2, LibraryFilters.likedCount(shelf))
    }

    @Test
    fun `a search inside a shelf keeps the shelf's rule`() {
        val shown = LibraryFilters.apply(shelf, "Book 4", null, LibraryScope.LIKED)
        assertEquals(listOf(4L), shown.map { it.id })
    }

    @Test
    fun `the junk shelf is still reachable and holds only junk`() {
        val shown = LibraryFilters.apply(shelf, "", null, LibraryScope.JUNK)
        assertEquals(listOf(5L), shown.map { it.id })
    }
}
