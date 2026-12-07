package com.paperink.core.data.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A kept quote finds its way back onto the page.
 *
 * The two cases are the two ways the reader addresses a place: a character offset in a text book,
 * and the words themselves on a page read off a scan.
 */
class QuoteHighlightsTest {

    private val paragraphs = listOf(
        Paragraph(text = "The first paragraph of the book.", heading = false, start = 0),
        Paragraph(text = "A second paragraph, with words in it.", heading = false, start = 33),
    )

    @Test
    fun `an offset quote paints the characters it was kept from`() {
        val quote = QuoteHighlights.Kept(
            text = "second paragraph",
            position = 33 + 2,
            positionKind = QuoteHighlights.KeptRules.OFFSET,
        )

        val ranges = QuoteHighlights.ranges(paragraphs, listOf(quote), QuoteHighlights.KeptRules.OFFSET)

        assertEquals(setOf(1), ranges.keys)
        val range = ranges.getValue(1).single()
        assertEquals("second paragraph", paragraphs[1].text.substring(range.first, range.last + 1))
    }

    @Test
    fun `a page quote is found by its own words`() {
        val quote = QuoteHighlights.Kept(
            text = "with words in it",
            position = 7,
            positionKind = QuoteHighlights.KeptRules.PAGE,
        )

        val ranges = QuoteHighlights.ranges(paragraphs, listOf(quote), QuoteHighlights.KeptRules.PAGE)

        val range = ranges.getValue(1).single()
        assertEquals("with words in it", paragraphs[1].text.substring(range.first, range.last + 1))
    }

    @Test
    fun `a quote that no longer fits paints nothing`() {
        val wrongOffset = QuoteHighlights.Kept(
            text = "a passage that is not there",
            position = 5,
            positionKind = QuoteHighlights.KeptRules.OFFSET,
        )
        val missingText = QuoteHighlights.Kept(
            text = "not in this book",
            position = 40,
            positionKind = QuoteHighlights.KeptRules.PAGE,
        )

        assertTrue(
            QuoteHighlights.ranges(paragraphs, listOf(wrongOffset), QuoteHighlights.KeptRules.OFFSET).isEmpty(),
        )
        assertTrue(
            QuoteHighlights.ranges(paragraphs, listOf(missingText), QuoteHighlights.KeptRules.PAGE).isEmpty(),
        )
    }

    @Test
    fun `two quotes in one paragraph are both painted`() {
        val first = QuoteHighlights.Kept(
            text = "The first",
            position = 0,
            positionKind = QuoteHighlights.KeptRules.OFFSET,
        )
        val second = QuoteHighlights.Kept(
            text = "of the book",
            position = paragraphs[0].text.indexOf("of the book"),
            positionKind = QuoteHighlights.KeptRules.OFFSET,
        )

        val ranges = QuoteHighlights.ranges(
            paragraphs,
            listOf(first, second),
            QuoteHighlights.KeptRules.OFFSET,
        )

        assertEquals(2, ranges.getValue(0).size)
    }

    @Test
    fun `no quotes means no painting`() {
        assertTrue(QuoteHighlights.ranges(paragraphs, emptyList(), QuoteHighlights.KeptRules.OFFSET).isEmpty())
    }
}
