package com.paperink.core.data.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two sources, parsed from recorded responses. No network: what is tested is what the app
 * does with an answer it has already been given, which is where a wrong field would turn into
 * a wrong book on his shelf.
 */
class OnlineSourceParseTest {

    private val gutendex = """
        {
          "count": 1,
          "results": [
            {
              "id": 1342,
              "title": "Pride and Prejudice",
              "authors": [{"name": "Austen, Jane"}],
              "languages": ["en"],
              "formats": {
                "image/jpeg": "https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg",
                "application/epub+zip": "https://www.gutenberg.org/ebooks/1342.epub3.images",
                "text/html; charset=utf-8": "https://www.gutenberg.org/ebooks/1342.html.images",
                "text/plain; charset=utf-8": "https://www.gutenberg.org/ebooks/1342.txt.utf-8"
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun aGutendexResultBecomesABookWithItsRealFields() {
        val books = GutendexSource.parse(gutendex)

        assertEquals(1, books.size)
        val book = books.first()
        assertEquals("Pride and Prejudice", book.title)
        assertEquals("Jane Austen", book.author)
        assertEquals("en", book.language)
        assertEquals("epub", book.format)
        assertEquals("https://www.gutenberg.org/ebooks/1342.epub3.images", book.downloadUrl)
        assertEquals("https://www.gutenberg.org/ebooks/1342", book.pageUrl)
        assertEquals("gutenberg:1342", book.key)
    }

    @Test
    fun aBookWithNoDownloadIsNotOffered() {
        val json = """
            {"results":[{"id":7,"title":"Nothing downloadable","authors":[],"languages":["en"],
            "formats":{"text/html; charset=utf-8":"https://example.org/7.html"}}]}
        """.trimIndent()

        assertTrue(GutendexSource.parse(json).isEmpty())
    }

    @Test
    fun aBookWithNoTitleIsNotOffered() {
        val json = """{"results":[{"id":9,"title":"","formats":{"application/epub+zip":"https://e/9.epub"}}]}"""
        assertTrue(GutendexSource.parse(json).isEmpty())
    }

    @Test
    fun aPdfIsUsedWhenThereIsNoEpub() {
        val json = """
            {"results":[{"id":11,"title":"Scan","authors":[{"name":"Someone"}],"languages":["ar"],
            "formats":{"application/pdf":"https://e/11.pdf"}}]}
        """.trimIndent()

        val book = GutendexSource.parse(json).first()
        assertEquals("pdf", book.format)
        assertEquals("https://e/11.pdf", book.downloadUrl)
    }

    @Test
    fun namesAreFlippedOnlyWhenTheSourceGivesOneComma() {
        assertEquals("Jane Austen", GutendexSource.personName("Austen, Jane"))
        assertEquals("Plato", GutendexSource.personName("Plato"))
        assertEquals("United States. Congress", GutendexSource.personName("United States. Congress"))
    }

    @Test
    fun anEmptyAnswerIsAnEmptyListNotACrash() {
        assertTrue(GutendexSource.parse("""{"count":0,"results":[]}""").isEmpty())
    }

    private val archiveSearch = """
        {
          "response": {
            "numFound": 2,
            "docs": [
              {
                "identifier": "alrisalat",
                "title": "الرسالة",
                "creator": ["الشافعي", "Another"],
                "year": "1900",
                "language": "ara",
                "rights": "Public Domain"
              },
              {
                "identifier": "twowords",
                "title": ["A title as an array"],
                "creator": "A single creator",
                "year": "not a year",
                "language": ["eng"]
              }
            ]
          }
        }
    """.trimIndent()

    @Test
    fun anArchiveResultKeepsItsOwnRecord() {
        val books = ArchiveSource.parseSearch(archiveSearch)

        assertEquals(2, books.size)
        val first = books.first()
        assertEquals("الرسالة", first.title)
        assertEquals("الشافعي", first.author)
        assertEquals(1900, first.year)
        assertEquals("Public Domain", first.rights)
        assertEquals("https://archive.org/details/alrisalat", first.pageUrl)
        assertEquals("https://archive.org/services/img/alrisalat", first.coverUrl)
        assertEquals("archive:alrisalat", first.key)
    }

    @Test
    fun aFieldThatIsAStringOrAnArrayIsReadEitherWay() {
        val second = ArchiveSource.parseSearch(archiveSearch)[1]
        assertEquals("A title as an array", second.title)
        assertEquals("A single creator", second.author)
        assertEquals("eng", second.language)
        assertNull(second.year)
    }

    @Test
    fun theDownloadPrefersEpubThenAPdfThenTheOcrPdf() {
        val files = """
            {"files":[
              {"name":"book_text.pdf"},
              {"name":"book.pdf"},
              {"name":"book.epub"}
            ]}
        """.trimIndent()
        assertEquals(
            "https://archive.org/download/x/book.epub",
            ArchiveSource.parseFiles("x", files),
        )

        val pdfOnly = """{"files":[{"name":"book_text.pdf"},{"name":"book.pdf"}]}"""
        assertEquals(
            "https://archive.org/download/x/book.pdf",
            ArchiveSource.parseFiles("x", pdfOnly),
        )

        val ocrOnly = """{"files":[{"name":"book_text.pdf"},{"name":"book_djvu.xml"}]}"""
        assertEquals(
            "https://archive.org/download/x/book_text.pdf",
            ArchiveSource.parseFiles("x", ocrOnly),
        )
    }

    @Test
    fun anItemWithNoBookFileHasNothingToDownload() {
        val files = """{"files":[{"name":"book_djvu.xml"},{"name":"meta.xml"}]}"""
        assertNull(ArchiveSource.parseFiles("x", files))
    }

    @Test
    fun theUserAgentCarriesAContactAddress() {
        assertTrue(Http.USER_AGENT.contains("Elvira"))
        assertTrue(Http.USER_AGENT.contains("http"))
    }
}
