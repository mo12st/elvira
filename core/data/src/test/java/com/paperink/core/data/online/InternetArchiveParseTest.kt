package com.paperink.core.data.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading the archive's answers, against recorded ones.
 *
 * Both samples are shaped like the real responses: the search returns a `response.docs` array,
 * and an item returns `metadata` plus a `files` array whose entries carry a format and a size.
 */
class InternetArchiveParseTest {

    private val search = """
        {"responseHeader":{"status":0},"response":{"numFound":776334,"start":0,"docs":[
          {"identifier":"surahalmulkpdf","language":"Arabic","title":"Surah Al Mulk","downloads":11553923},
          {"identifier":"zakat9iyam2011","language":"Arabic","title":"الزكاة والصيام2011","downloads":2565496}
        ]}}
    """.trimIndent()

    @Test
    fun `a search gives identifiers, titles and a cover for each`() {
        val items = InternetArchive.parseSearch(search)
        assertEquals(2, items.size)
        assertEquals("surahalmulkpdf", items[0].identifier)
        assertEquals("Surah Al Mulk", items[0].title)
        assertEquals("Arabic", items[0].language)
        // No creator in the answer means no author shown, not an invented one.
        assertEquals("", items[0].creator)
        assertEquals("https://archive.org/services/img/surahalmulkpdf", items[0].coverUrl)
        assertEquals(11553923L, items[0].downloads)
    }

    private val openItem = """
        {"server":"ia801606.us.archive.org","dir":"/22/items/surahalmulkpdf",
         "metadata":{"title":"Surah Al Mulk","language":"Arabic","mediatype":"texts"},
         "files":[
           {"name":"Surah_Al-Mulk_pdf.epub","format":"EPUB","size":"1802587"},
           {"name":"Surah_Al-Mulk_pdf.pdf","format":"Text PDF","size":"245729"},
           {"name":"Surah_Al-Mulk_pdf_chocr.html.gz","format":"chOCR","size":"30802"}
         ]}
    """.trimIndent()

    @Test
    fun `an item that can be downloaded offers its epub first`() {
        val book = InternetArchive.parseItem(openItem)!!
        assertTrue(book.downloadable)
        assertEquals("Surah_Al-Mulk_pdf.epub", book.bestFile?.name)
        assertEquals(1802587L, book.bestFile?.sizeBytes)
        assertEquals("", book.licence)
    }

    private val lendingItem = """
        {"metadata":{"identifier":"harrypotterphilo0000rowl_i7z2",
          "title":"Harry Potter and the philosopher's stone",
          "creator":"Rowling, J. K",
          "access-restricted-item":"true",
          "collection":["internetarchivebooks","printdisabled"]},
         "files":[
           {"name":"x_encrypted.epub","format":"ACS Encrypted EPUB","size":"1000"},
           {"name":"x_encrypted.pdf","format":"ACS Encrypted PDF","size":"2000"}
         ]}
    """.trimIndent()

    @Test
    fun `a lending copy is not offered, because its files are encrypted`() {
        val book = InternetArchive.parseItem(lendingItem)!!
        assertTrue(book.accessRestricted)
        assertNull(book.bestFile)
        assertFalse(book.downloadable)
        assertEquals("Rowling, J. K", book.creator)
    }

    @Test
    fun `an answer that is not the archive is nothing, not an empty book`() {
        assertNull(InternetArchive.parseItem("<html>oops</html>"))
        assertEquals(0, InternetArchive.parseSearch("not json").size)
    }

    @Test
    fun `markup in a description is taken out before it is shown`() {
        val item = """{"metadata":{"identifier":"a","title":"t","description":"<p>كتاب <b>قديم</b></p>"},"files":[]}"""
        assertEquals("كتاب قديم", InternetArchive.parseItem(item)?.description)
    }
}
