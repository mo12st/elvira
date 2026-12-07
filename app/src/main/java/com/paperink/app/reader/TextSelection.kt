package com.paperink.app.reader

/**
 * Choosing a word, or a phrase, out of the text of a page.
 *
 * The point of this is that the thing he picks is the only thing that gets translated, and if a
 * hosted translator is ever used, the only thing that leaves the phone. So the choice is made
 * here, on the text he can see, and nothing wider than what he picked is ever passed on.
 */
object TextSelection {

    /** What counts as part of a word: letters and digits, with an apostrophe or hyphen inside. */
    private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit()

    private fun isInner(c: Char): Boolean = c == '\'' || c == '-' || c == '\u2019'

    /**
     * The word under a character offset. A long press on a space or between words gives nothing,
     * because translating the gap between two words is not something he asked for.
     */
    fun wordAt(text: String, offset: Int): IntRange? {
        if (text.isEmpty()) return null
        val at = offset.coerceIn(0, text.length - 1)
        if (!isWordChar(text[at])) return null
        var start = at
        while (start > 0) {
            val before = text[start - 1]
            if (isWordChar(before)) {
                start--
            } else if (isInner(before) && start - 2 >= 0 && isWordChar(text[start - 2])) {
                start -= 2
            } else {
                break
            }
        }
        var end = at
        while (end + 1 < text.length) {
            val after = text[end + 1]
            if (isWordChar(after)) {
                end++
            } else if (isInner(after) && end + 2 < text.length && isWordChar(text[end + 2])) {
                end += 2
            } else {
                break
            }
        }
        return start..end
    }

    /** The two offsets joined into one range, in order, so a second tap widens what is chosen. */
    fun joined(first: IntRange, second: IntRange): IntRange =
        minOf(first.first, second.first)..maxOf(first.last, second.last)

    /** The sentence around an offset, trimmed. Used when he widens a word to its sentence. */
    fun sentenceAt(text: String, offset: Int): IntRange? {
        if (text.isBlank()) return null
        val at = offset.coerceIn(0, text.length - 1)
        val stops = charArrayOf('.', '!', '?', '\u061F', '\u3002', '\n', '\u2026')
        var start = at
        while (start > 0 && text[start - 1] !in stops) start--
        var end = at
        while (end < text.length && text[end] !in stops) end++
        while (start < end && text[start].isWhitespace()) start++
        while (end > start && text[end - 1].isWhitespace()) end--
        if (start >= end) return null
        return start until end
    }

    /** The text of a range, or empty when the range no longer fits the text. */
    fun slice(text: String, range: IntRange): String {
        if (range.first < 0 || range.last >= text.length || range.first > range.last) return ""
        return text.substring(range.first, range.last + 1)
    }
}
