package com.paperink.core.data.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Reading the catalogue's answer, against a recorded one.
 *
 * The sample is shaped like a real search response: the fields asked for, one document, and the
 * sentence the catalogue offers as a blurb.
 */
class OpenLibraryParseTest {

    private val answer = """
        {"numFound":1,"start":0,"docs":[
          {"key":"/works/OL12345W","title":"قابوس نامه","author_name":["عنصرالمعالی"],
           "first_publish_year":1082,
           "first_sentence":["حكايتى از پدرم شنيدم."]}
        ]}
    """.trimIndent()

    @Test
    fun `one answer gives the author, the blurb and the page it came from`() {
        val book = OpenLibrary.parse(answer)
        assertEquals("عنصرالمعالی", book?.author)
        assertEquals("حكايتى از پدرم شنيدم.", book?.blurb)
        assertEquals(1082, book?.year)
        assertEquals("https://openlibrary.org/works/OL12345W", book?.url)
    }

    @Test
    fun `nothing found is null, not an empty book`() {
        assertNull(OpenLibrary.parse("""{"numFound":0,"docs":[]}"""))
    }

    @Test
    fun `a response that is not the catalogue is null`() {
        assertNull(OpenLibrary.parse("<html>503</html>"))
    }

    @Test
    fun `a document with no author and no blurb is not worth showing`() {
        val book = OpenLibrary.parse("""{"docs":[{"key":"/works/OL1W","title":"A Book"}]}""")
        assertEquals(false, book?.hasAnything)
    }
}
