package com.paperink.core.data.reflow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The gate that decides whether a page's OCR is worth reading as text. */
class PageQualityGateTest {

    private fun words(count: Int, confidence: Int, text: String = "كلمة") =
        List(count) { OcrWord(text, confidence) }

    @Test
    fun `a clean page passes`() {
        assertTrue(PageQualityGate.passes(words(120, 88)))
    }

    @Test
    fun `a cover with two words fails, however confident`() {
        assertFalse(PageQualityGate.passes(words(2, 99)))
    }

    @Test
    fun `an imprint page with a third of its words unsure fails`() {
        val page = words(90, 90) + words(44, 20)
        assertFalse(PageQualityGate.passes(page))
    }

    @Test
    fun `a page of latin text is not read as arabic prose`() {
        val page = List(100) { OcrWord("word", 90) }
        assertFalse(PageQualityGate.passes(page))
    }

    @Test
    fun `a smudged scan with low confidence everywhere fails`() {
        assertFalse(PageQualityGate.passes(words(120, 55)))
    }

    @Test
    fun `paragraphs break where a line ends short`() {
        val lines = listOf(
            "بدأت أليس تتعب من الجلوس بجانب أختها على",
            "ضفة النهر، ومن ألا تجد ما تفعله.",
            "وكانت تفكر في نفسها إن كان عناء النهوض",
        )
        val widths = listOf(48, 26, 44)
        val paragraphs = ReflowParagraphs.paragraphs(lines, widths)
        assertEquals(2, paragraphs.size)
        assertTrue(paragraphs[0].endsWith("تفعله."))
    }

    @Test
    fun `a broken word is joined without its hyphen`() {
        // The line was cut mid-word; the tatweel is the break, not a letter.
        val paragraphs = ReflowParagraphs.paragraphs(listOf("المكتـ", "ب"), listOf(40, 40))
        assertEquals("المكتب", paragraphs.single())
    }
}
