package com.paperink.core.data.reader

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

/**
 * Turns the raw bytes of a plain-text file into a String.
 *
 * Order: a byte-order mark decides the encoding (UTF-8, UTF-16 LE or BE). Without a mark the bytes
 * are read as strict UTF-8. If that fails, windows-1256 is used, which covers most Arabic text
 * saved by older editors. Line endings are normalised to "\n" so paging can rely on them.
 */
object TextDecoder {

    fun decode(bytes: ByteArray): String {
        val first = bytes.getOrNull(0)?.toInt()?.and(0xFF) ?: -1
        val second = bytes.getOrNull(1)?.toInt()?.and(0xFF) ?: -1
        val third = bytes.getOrNull(2)?.toInt()?.and(0xFF) ?: -1
        val text = when {
            first == 0xEF && second == 0xBB && third == 0xBF ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            first == 0xFE && second == 0xFF ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            first == 0xFF && second == 0xFE ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            else -> strictUtf8OrFallback(bytes)
        }
        return normalizeLineEndings(text)
    }

    /** Converts "\r\n" and lone "\r" to "\n". */
    fun normalizeLineEndings(text: String): String =
        text.replace("\r\n", "\n").replace('\r', '\n')

    private fun strictUtf8OrFallback(bytes: ByteArray): String {
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (error: CharacterCodingException) {
            String(bytes, FALLBACK_CHARSET)
        }
    }

    /** windows-1256 when the platform has it, otherwise ISO-8859-1 which never fails. */
    private val FALLBACK_CHARSET: Charset =
        if (Charset.isSupported("windows-1256")) Charset.forName("windows-1256") else Charsets.ISO_8859_1
}

/**
 * Splits text into blocks for the reader. Each block starts at a character offset, and the list of
 * starts is what the reader scrolls through.
 *
 * A block aims for [targetSize] characters. It ends after a newline when one is found in the second
 * half of the window, otherwise after a space, otherwise at the target. A surrogate pair is never cut.
 */
object TextPaging {

    const val DEFAULT_BLOCK_SIZE = 600

    /** Returns the start offset of every block. Empty text gives an empty list. */
    fun split(text: String, targetSize: Int = DEFAULT_BLOCK_SIZE): List<Int> {
        require(targetSize >= 2) { "targetSize must be at least 2" }
        val starts = ArrayList<Int>()
        var start = 0
        while (start < text.length) {
            starts.add(start)
            start = nextBlockEnd(text, start, targetSize)
        }
        return starts
    }

    private fun nextBlockEnd(text: String, start: Int, targetSize: Int): Int {
        val hardEnd = minOf(start + targetSize, text.length)
        if (hardEnd == text.length) return hardEnd
        val earliest = start + targetSize / 2
        val newline = text.lastIndexOf('\n', hardEnd - 1)
        val space = if (newline >= earliest) -1 else text.lastIndexOf(' ', hardEnd - 1)
        var end = when {
            newline >= earliest -> newline + 1
            space >= earliest -> space + 1
            else -> hardEnd
        }
        // Never end between the two halves of a surrogate pair.
        if (end < text.length && end - 1 > start &&
            text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()
        ) {
            end -= 1
        }
        return end
    }

    /** Index of the block that contains [offset]. Offsets outside the text are clamped first. */
    fun blockIndexFor(starts: List<Int>, offset: Int): Int {
        if (starts.isEmpty()) return 0
        val target = offset.coerceAtLeast(0)
        var low = 0
        var high = starts.lastIndex
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (starts[mid] <= target) low = mid else high = mid - 1
        }
        return low
    }

    /** Start offset of the block at [index], clamped to the list. Returns 0 for an empty list. */
    fun offsetForBlock(starts: List<Int>, index: Int): Int {
        if (starts.isEmpty()) return 0
        return starts[index.coerceIn(0, starts.lastIndex)]
    }
}

/** Rules for keeping a saved reading position inside the text. */
object ReadingPositionRules {

    /** Keeps a stored offset inside the text. An empty text always gives 0. */
    fun clampOffset(offset: Int, textLength: Int): Int =
        if (textLength <= 0) 0 else offset.coerceIn(0, textLength - 1)

    /**
     * Reading progress from 0.0 to 1.0. The offset of the last character counts as the end,
     * so a fully read text shows 1.0.
     */
    fun progressFraction(offset: Int, textLength: Int): Float {
        if (textLength <= 0) return 0f
        val last = (textLength - 1).coerceAtLeast(1)
        return (clampOffset(offset, textLength).toFloat() / last.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Whether a new position should be written. Nothing is written when the position has not
     * changed since the last write (or the last load), so reopening a book does not touch the database.
     */
    fun shouldSave(lastSaved: Int?, candidate: Int): Boolean = lastSaved == null || candidate != lastSaved
}

/** Reader text size and line spacing, with the allowed ranges. */
object ReaderSettingRules {
    const val MIN_FONT_SIZE_SP = 14
    const val MAX_FONT_SIZE_SP = 28
    const val DEFAULT_FONT_SIZE_SP = 18
    const val FONT_SIZE_STEP_SP = 2

    const val MIN_LINE_SPACING_PERCENT = 120
    const val MAX_LINE_SPACING_PERCENT = 200
    const val DEFAULT_LINE_SPACING_PERCENT = 150
    const val LINE_SPACING_STEP_PERCENT = 10

    fun clampFontSize(sp: Int): Int = sp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)

    fun clampLineSpacing(percent: Int): Int = percent.coerceIn(MIN_LINE_SPACING_PERCENT, MAX_LINE_SPACING_PERCENT)

    /** One step bigger (+1) or smaller (-1). */
    fun stepFontSize(current: Int, direction: Int): Int =
        clampFontSize(current + direction.sign() * FONT_SIZE_STEP_SP)

    fun stepLineSpacing(current: Int, direction: Int): Int =
        clampLineSpacing(current + direction.sign() * LINE_SPACING_STEP_PERCENT)

    private fun Int.sign(): Int = when {
        this > 0 -> 1
        this < 0 -> -1
        else -> 0
    }
}
