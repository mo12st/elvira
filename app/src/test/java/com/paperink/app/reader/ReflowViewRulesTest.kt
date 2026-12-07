package com.paperink.app.reader

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The promise that matters when the view changes: he is on the same page afterwards, whichever
 * view he came from and whichever he goes to.
 */
class ReflowViewRulesTest {

    private fun pdfState(page: Int, paragraphs: List<String>?) = ReaderState(
        content = ReaderContent.Pdf("book", File("/tmp/book.pdf"), pages = 120, startPage = 0),
        page = page,
        reflow = paragraphs,
        textView = false,
    )

    private val readable = listOf("first paragraph", "second paragraph")

    @Test
    fun `switching to the text view keeps the page`() {
        val after = ReflowViewRules.afterSwitch(pdfState(40, readable), on = true)
        assertTrue(after.textView)
        assertEquals(40, after.page)
    }

    @Test
    fun `switching back to the scan keeps the page`() {
        val text = ReflowViewRules.afterSwitch(pdfState(40, readable), on = true)
        val back = ReflowViewRules.afterSwitch(text, on = false)
        assertFalse(back.textView)
        assertEquals(40, back.page)
    }

    @Test
    fun `going back and forth twice lands on the same page in the scan`() {
        var state = pdfState(87, readable)
        repeat(2) {
            state = ReflowViewRules.afterSwitch(state, on = true)
            assertEquals(87, state.page)
            state = ReflowViewRules.afterSwitch(state, on = false)
            assertEquals(87, state.page)
        }
        assertFalse(state.textView)
    }

    @Test
    fun `a page that failed the gate cannot be switched to text`() {
        val after = ReflowViewRules.afterSwitch(pdfState(12, paragraphs = null), on = true)
        assertFalse(after.textView)
        assertEquals(12, after.page)
    }

    @Test
    fun `a book that is already text is left alone`() {
        val state = ReaderState(content = ReaderContent.Loading, page = 3)
        assertEquals(state, ReflowViewRules.afterSwitch(state, on = true))
    }
}
