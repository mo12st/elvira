package com.paperink.core.data.reader

/**
 * Where the passages he kept sit in the text on screen.
 *
 * A quote stores what he selected and where he met it. Turning that back into ranges on the page
 * is what makes a quote visible when he reopens the book, and it is done here, apart from any
 * screen, so it can be tested on its own.
 *
 * Nothing is guessed: a quote whose text is no longer found in the paragraph it claims, or whose
 * offset no longer fits the text, simply paints nothing.
 */
object QuoteHighlights {

    /** A passage he kept, as the reader needs it to find it again. */
    data class Kept(val text: String, val position: Int, val positionKind: String)

    /**
     * The ranges to paint, by paragraph index.
     *
     * [kind] is how [paragraphs] are addressed: by character offset for a text book, or by the
     * page he was on for the text read off a scanned page. With a page, only the quotes that
     * belong to the page on screen should be passed in.
     */
    fun ranges(
        paragraphs: List<Paragraph>,
        quotes: List<Kept>,
        kind: String,
    ): Map<Int, List<IntRange>> {
        if (quotes.isEmpty() || paragraphs.isEmpty()) return emptyMap()
        val out = LinkedHashMap<Int, MutableList<IntRange>>()
        for ((index, paragraph) in paragraphs.withIndex()) {
            for (quote in quotes) {
                val range = when (kind) {
                    KeptRules.OFFSET -> byOffset(paragraph, quote)
                    else -> byText(paragraph, quote)
                } ?: continue
                out.getOrPut(index) { mutableListOf() }.add(range)
            }
        }
        return out
    }

    /** A quote found at the character offset it was kept at. */
    private fun byOffset(paragraph: Paragraph, quote: Kept): IntRange? {
        val start = quote.position - paragraph.start
        val end = start + quote.text.length - 1
        if (start < 0 || end >= paragraph.text.length || start > end) return null
        // The words have to be there. An offset alone is not enough: text is edited, re-imported
        // and re-read, and a mark painted over words he never kept is worse than no mark.
        if (!paragraph.text.regionMatches(start, quote.text, 0, quote.text.length)) return null
        return start..end
    }

    /** A quote found in the paragraph's own words, for text read off a page. */
    private fun byText(paragraph: Paragraph, quote: Kept): IntRange? {
        val at = paragraph.text.indexOf(quote.text)
        if (at < 0) return null
        return at..(at + quote.text.length - 1)
    }

    /** How a place is addressed. Kept here so the reader and the store cannot disagree. */
    object KeptRules {
        const val OFFSET = "offset"
        const val PAGE = "page"
    }
}
