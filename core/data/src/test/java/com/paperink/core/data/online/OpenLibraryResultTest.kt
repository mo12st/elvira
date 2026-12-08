package com.paperink.core.data.online

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three ways asking the catalogue can end, said plainly instead of as a missing value.
 *
 * A service that cannot be reached is not the same as one that answered and knows nothing, and
 * neither is the same as one that answered with something unreadable. The screen tells them apart,
 * so the client has to.
 */
class OpenLibraryResultTest {

    private val answer = """{"docs":[{"key":"/works/OL1W","title":"A Book","author_name":["A Writer"]}]}"""

    private fun client(behaviour: () -> String) = OpenLibrary { behaviour() }

    @Test
    fun `an answer with an author is Found`() = runBlocking {
        val result = client { answer }.lookUp(null, "A Book", "")
        assertTrue(result is OutsideResult.Found)
        assertEquals("A Writer", (result as OutsideResult.Found).book.author)
    }

    @Test
    fun `an answer with nothing in it is Nothing, not a failure`() = runBlocking {
        val result = client { """{"numFound":0,"docs":[]}""" }.lookUp(null, "A Book", "")
        assertEquals(OutsideResult.Nothing, result)
    }

    @Test
    fun `an unreachable service is Offline, not Nothing`() = runBlocking {
        val result = client { throw SourceUnavailable("no route to host") }.lookUp(null, "A Book", "")
        assertEquals(OutsideResult.Offline, result)
    }

    @Test
    fun `a response that is not the catalogue is Failed`() = runBlocking {
        val result = client { "<html>503</html>" }.lookUp(null, "A Book", "")
        assertEquals(OutsideResult.Failed, result)
    }

    @Test
    fun `a book with no title is never sent anywhere`() = runBlocking {
        var called = false
        val result = client { called = true; answer }.lookUp(null, "   ", "")
        assertEquals(OutsideResult.Nothing, result)
        assertEquals(false, called)
    }

    @Test
    fun `an isbn in the file is what the request carries`() = runBlocking {
        var seen = ""
        OpenLibrary { url -> seen = url; answer }.lookUp("978-0-306-40615-7", "A Book", "A Writer")
        assertTrue(seen.contains("isbn=9780306406157"))
        assertTrue(!seen.contains("title="))
    }
}
