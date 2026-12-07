package com.paperink.core.data.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The layout is written and read as numbers only, and a broken value never crashes a page. */
class OcrLayoutTest {

    private val lines = listOf(
        OcrLine(12, 30, 410, 48, listOf(91, 88, 74)),
        OcrLine(14, 52, 408, 70, listOf(83, 90)),
    )

    @Test
    fun `a layout survives being written and read`() {
        assertEquals(lines, OcrLayout.decode(OcrLayout.encode(lines)))
    }

    @Test
    fun `a line keeps its own width`() {
        val decoded = OcrLayout.decode(OcrLayout.encode(lines))
        assertEquals(398, decoded[0].width)
        assertEquals(394, decoded[1].width)
    }

    @Test
    fun `a page read before layouts were kept has none`() {
        assertTrue(OcrLayout.decode("").isEmpty())
    }

    @Test
    fun `a broken value gives no lines rather than a crash`() {
        assertTrue(OcrLayout.decode("nonsense;12,30").isEmpty())
        assertEquals(1, OcrLayout.decode("12,30,410,48,91;rubbish").size)
    }

    @Test
    fun `confidences are clamped to the range the engine promises`() {
        val decoded = OcrLayout.decode(OcrLayout.encode(listOf(OcrLine(0, 0, 10, 10, listOf(120, -5)))))
        assertEquals(listOf(100, 0), decoded[0].confidences)
    }
}
