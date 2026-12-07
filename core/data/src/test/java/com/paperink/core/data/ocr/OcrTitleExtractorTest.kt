package com.paperink.core.data.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The extraction rules, run against OCR-shaped Arabic.
 *
 * The lines below are written for these tests in the shape a scanned book's first three pages give
 * a reader: a series line over the title, the title page with the model's own misreadings ("كتاب"
 * read as "كناب", two words run together), a translator's line, and an imprint page that is mostly
 * rubble. No text here comes from any real edition; what the rules are tested against is the shape,
 * typos and all.
 */
class OcrTitleExtractorTest {

    /** Page one: a series line over an ornament. */
    private val pageOne = "سلسلة روائع الحكمة _العالمية\n\n \n"

    /** Page two: the title page. Note the model read "كتاب" as "كناب". */
    private val pageTwo = "من عيون الأدب العربي\n\nكناب كليلة ودمنة\n\nترجمة\nعبد الله بن المقفع\n"

    /** Page three: the imprint. */
    private val pageThree = "5\n5-06\n\nللطبع والنشر والتوزيع\n5 شارع المكتبة - النزهة -\n" +
        "القساهرة الجديدة\nيي ا ا\n\nاسم الكتاب\nكليلة ودمنةابن المقفع\n"

    @Test
    fun titleIsTheLineAboveTheLabel() {
        val identity = OcrTitleExtractor.extract(listOf(pageTwo))
        assertEquals("كناب كليلة ودمنة", identity?.title)
    }

    @Test
    fun seriesLineAboveTheTitleDoesNotWin() {
        val identity = OcrTitleExtractor.extract(listOf(pageOne, pageTwo, pageThree))
        assertEquals("كناب كليلة ودمنة", identity?.title)
    }

    @Test
    fun translatorIsNotTheAuthor() {
        val identity = OcrTitleExtractor.extract(listOf(pageTwo))
        assertNull(identity?.author)
    }

    @Test
    fun authorIsTakenFromItsLabel() {
        val page = "كليلة ودمنة\n\nتأليف\nعبد الله بن المقفع\n\nدار الكتب\n"
        val identity = OcrTitleExtractor.extract(listOf(page))
        assertEquals("كليلة ودمنة", identity?.title)
        assertEquals("عبد الله بن المقفع", identity?.author)
    }

    @Test
    fun authorOnTheSameLineAsTheLabel() {
        val page = "كليلة ودمنة\nتأليف: عبد الله بن المقفع\n"
        val identity = OcrTitleExtractor.extract(listOf(page))
        assertEquals("عبد الله بن المقفع", identity?.author)
    }

    @Test
    fun publisherAndImprintLinesAreNotTitles() {
        val page = "دار الكتب\nحقوق الطبع محفوظة\n2019\n"
        assertNull(OcrTitleExtractor.extract(listOf(page)))
    }

    @Test
    fun rubbleGivesNothing() {
        val page = "5\n5-06\nيي ا ا\n\n \n"
        assertNull(OcrTitleExtractor.extract(listOf(page)))
    }

    @Test
    fun noLabelFallsBackToTheLongestPlausibleLine() {
        val page = "kalila wa dimna\nabdallah ibn al-muqaffa\n"
        val identity = OcrTitleExtractor.extract(listOf(page))
        assertEquals("abdallah ibn al-muqaffa", identity?.title)
    }

    @Test
    fun latinAuthorLabel() {
        val page = "Kalila wa Dimna\nAuthor: Abdallah ibn al-Muqaffa\n"
        val identity = OcrTitleExtractor.extract(listOf(page))
        assertEquals("Abdallah ibn al-Muqaffa", identity?.author)
    }

    @Test
    fun scannerNamesAreRejected() {
        assertTrue(OcrTitleExtractor.looksLikeScannerName("IMG_20240103_114233"))
        assertTrue(OcrTitleExtractor.looksLikeScannerName("scan0001"))
        assertTrue(OcrTitleExtractor.looksLikeScannerName("Document 4"))
        assertTrue(OcrTitleExtractor.looksLikeScannerName("12345"))
        assertTrue(!OcrTitleExtractor.looksLikeScannerName("كتاب كليلة ودمنة"))
        assertTrue(!OcrTitleExtractor.looksLikeScannerName("Kalila wa Dimna"))
    }

    @Test
    fun sanityGateRejectsRubble() {
        assertTrue(!OcrSanity.acceptable("يي ا ا"))
        assertTrue(!OcrSanity.acceptable(""))
        assertTrue(OcrSanity.acceptable(pageTwo))
    }
}
