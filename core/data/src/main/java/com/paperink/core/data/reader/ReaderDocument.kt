package com.paperink.core.data.reader

/** One paragraph of a book, with where it starts in the whole text. */
data class Paragraph(val text: String, val heading: Boolean, val start: Int)

/** One entry of a book's table of contents, with where it starts in the whole text. */
data class Chapter(val title: String, val start: Int)

/**
 * A book as the reader shows it: paragraphs in order. A reading position is a character
 * offset into the concatenated text, so it survives a change of text size, which moves
 * paragraph heights but not characters.
 */
class ReaderDocument(
    val paragraphs: List<Paragraph>,
    /** The book's own table of contents. Empty when the file does not carry one. */
    val chapters: List<Chapter> = emptyList(),
) {
    val length: Int = paragraphs.lastOrNull()?.let { it.start + it.text.length } ?: 0

    /** The paragraph that holds this offset; the offset is clamped into the text first. */
    fun indexFor(offset: Int): Int {
        if (paragraphs.isEmpty()) return 0
        val target = ReadingPositionRules.clampOffset(offset, length)
        var lo = 0
        var hi = paragraphs.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paragraphs[mid].start <= target) lo = mid else hi = mid - 1
        }
        return lo
    }

    companion object {
        /** Plain text: paragraphs are runs of lines separated by a blank line, else single lines. */
        fun fromPlainText(text: String): ReaderDocument {
            val blocks = if (text.contains("\n\n")) text.split(Regex("\n{2,}")) else text.split('\n')
            return build(blocks.map { it.replace('\n', ' ').trim() to false })
        }

        fun build(items: List<Pair<String, Boolean>>, chapters: List<Chapter> = emptyList()): ReaderDocument {
            val list = ArrayList<Paragraph>()
            var offset = 0
            for ((text, heading) in items) {
                if (text.isBlank()) continue
                list += Paragraph(text, heading, offset)
                offset += text.length + 1
            }
            return ReaderDocument(list, chapters)
        }
    }
}
