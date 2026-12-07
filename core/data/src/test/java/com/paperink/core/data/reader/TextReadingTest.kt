package com.paperink.core.data.reader

import com.paperink.core.data.reader.ReaderSettingRules
import com.paperink.core.data.reader.ReadingPositionRules
import com.paperink.core.data.reader.TextDecoder
import com.paperink.core.data.reader.TextPaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TextReadingTest {

    // ---- Decoding -------------------------------------------------------

    @Test
    fun plainUtf8ArabicIsKept() {
        val text = "مرحبا بالعالم"
        assertEquals(text, TextDecoder.decode(text.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun utf8ByteOrderMarkIsRemoved() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "hello".toByteArray(Charsets.UTF_8)
        assertEquals("hello", TextDecoder.decode(bytes))
    }

    @Test
    fun utf16LittleEndianWithMarkIsDecoded() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "hi".toByteArray(Charsets.UTF_16LE)
        assertEquals("hi", TextDecoder.decode(bytes))
    }

    @Test
    fun utf16BigEndianWithMarkIsDecoded() {
        val bytes = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "hi".toByteArray(Charsets.UTF_16BE)
        assertEquals("hi", TextDecoder.decode(bytes))
    }

    @Test
    fun invalidUtf8FallsBackToWindows1256() {
        val arabic = "مرحبا"
        val bytes = arabic.toByteArray(Charset.forName("windows-1256"))
        assertEquals(arabic, TextDecoder.decode(bytes))
    }

    @Test
    fun windowsAndOldMacLineEndingsBecomeNewlines() {
        assertEquals("a\nb\nc", TextDecoder.decode("a\r\nb\rc".toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun emptyFileGivesEmptyText() {
        assertEquals("", TextDecoder.decode(ByteArray(0)))
    }

    // ---- Paging ---------------------------------------------------------

    @Test
    fun emptyTextHasNoBlocks() {
        assertTrue(TextPaging.split("").isEmpty())
    }

    @Test
    fun shortTextIsOneBlock() {
        assertEquals(listOf(0), TextPaging.split("short text"))
    }

    @Test
    fun blockBreaksAfterNewlineWhenPossible() {
        val text = "aaaaaaa\nbbbbbbbbbbbb"
        assertEquals(listOf(0, 8, 18), TextPaging.split(text, targetSize = 10))
    }

    @Test
    fun blockBreaksAfterSpaceWhenNoNewline() {
        val text = "aaaa\nbbbb cccc dddd"
        assertEquals(listOf(0, 10), TextPaging.split(text, targetSize = 10))
    }

    @Test
    fun surrogatePairIsNeverSplit() {
        // Index 9 is a high surrogate and index 10 its low half. The cut must move back to 9.
        val text = "a".repeat(9) + "😀" + "b".repeat(5)
        val starts = TextPaging.split(text, targetSize = 10)
        assertEquals(listOf(0, 9), starts)
        assertFalse(text.substring(0, 9).last().isHighSurrogate())
    }

    @Test
    fun blocksCoverTheWholeTextWithoutGaps() {
        val text = buildString {
            repeat(400) { append("سطر ").append(it).append('\n') }
        }
        val starts = TextPaging.split(text)
        assertEquals(0, starts.first())
        for (i in 1 until starts.size) {
            assertTrue(starts[i] > starts[i - 1])
        }
        assertTrue(starts.last() < text.length)
    }

    // ---- Offset to block ------------------------------------------------

    @Test
    fun blockIndexFindsTheBlockContainingTheOffset() {
        val starts = listOf(0, 10, 20)
        assertEquals(0, TextPaging.blockIndexFor(starts, 0))
        assertEquals(0, TextPaging.blockIndexFor(starts, 9))
        assertEquals(1, TextPaging.blockIndexFor(starts, 10))
        assertEquals(1, TextPaging.blockIndexFor(starts, 19))
        assertEquals(2, TextPaging.blockIndexFor(starts, 20))
        assertEquals(2, TextPaging.blockIndexFor(starts, 500))
        assertEquals(0, TextPaging.blockIndexFor(starts, -5))
    }

    @Test
    fun blockIndexIsZeroForEmptyList() {
        assertEquals(0, TextPaging.blockIndexFor(emptyList(), 42))
    }

    @Test
    fun offsetForBlockIsClampedToTheList() {
        val starts = listOf(0, 10, 20)
        assertEquals(10, TextPaging.offsetForBlock(starts, 1))
        assertEquals(20, TextPaging.offsetForBlock(starts, 99))
        assertEquals(0, TextPaging.offsetForBlock(emptyList(), 3))
    }

    @Test
    fun savedBlockStartIsNotAfterTheOffset() {
        val text = buildString { repeat(2000) { append('x') } }
        val starts = TextPaging.split(text)
        val offset = 1234
        val saved = TextPaging.offsetForBlock(starts, TextPaging.blockIndexFor(starts, offset))
        assertTrue(saved <= offset)
        val next = starts.firstOrNull { it > offset } ?: text.length
        assertTrue(offset < next)
    }

    // ---- Position saving ------------------------------------------------

    @Test
    fun clampKeepsOffsetInsideText() {
        assertEquals(99, ReadingPositionRules.clampOffset(500, 100))
        assertEquals(0, ReadingPositionRules.clampOffset(-3, 100))
        assertEquals(0, ReadingPositionRules.clampOffset(5, 0))
    }

    @Test
    fun progressRunsFromZeroToOne() {
        assertEquals(0f, ReadingPositionRules.progressFraction(0, 100), 0.0001f)
        assertEquals(1f, ReadingPositionRules.progressFraction(99, 100), 0.0001f)
        assertEquals(50f / 99f, ReadingPositionRules.progressFraction(50, 100), 0.0001f)
        assertEquals(0f, ReadingPositionRules.progressFraction(10, 0), 0.0001f)
    }

    @Test
    fun savesOnlyWhenPositionChanged() {
        assertTrue(ReadingPositionRules.shouldSave(null, 0))
        assertFalse(ReadingPositionRules.shouldSave(10, 10))
        assertTrue(ReadingPositionRules.shouldSave(10, 20))
    }

    // ---- Settings -------------------------------------------------------

    @Test
    fun fontSizeStepsStayInRange() {
        assertEquals(20, ReaderSettingRules.stepFontSize(18, 1))
        assertEquals(16, ReaderSettingRules.stepFontSize(18, -1))
        assertEquals(ReaderSettingRules.MAX_FONT_SIZE_SP, ReaderSettingRules.stepFontSize(28, 1))
        assertEquals(ReaderSettingRules.MIN_FONT_SIZE_SP, ReaderSettingRules.stepFontSize(14, -1))
        assertEquals(ReaderSettingRules.MIN_FONT_SIZE_SP, ReaderSettingRules.clampFontSize(5))
    }

    @Test
    fun lineSpacingStepsStayInRange() {
        assertEquals(140, ReaderSettingRules.stepLineSpacing(150, -1))
        assertEquals(ReaderSettingRules.MAX_LINE_SPACING_PERCENT, ReaderSettingRules.stepLineSpacing(200, 1))
        assertEquals(ReaderSettingRules.MIN_LINE_SPACING_PERCENT, ReaderSettingRules.clampLineSpacing(10))
    }
}
