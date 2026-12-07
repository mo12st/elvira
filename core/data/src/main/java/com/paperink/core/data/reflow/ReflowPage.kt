package com.paperink.core.data.reflow

import com.paperink.core.data.ocr.OcrLayout

/**
 * One page of OCR, turned into paragraphs worth reading.
 *
 * The page is offered as text only when the quality gate passes it, and the gate wants each word
 * with its own confidence. That is what the OCR pipeline keeps now, in the page's layout. A page
 * read before the layout was kept has no per-word numbers, so every word is handed the page's own
 * confidence instead: the mean is then the page's number, the low-confidence share is all or
 * nothing at 50, and the word count and Arabic share are unaffected.
 *
 * Paragraph breaks use the boxes the engine reported. Only a page without boxes falls back to a
 * line's length in characters as a proxy for its width.
 */
object ReflowPage {

    /**
     * The page's words, each with its own confidence when the page was read with its layout kept,
     * and with the page's own confidence when it was not. The gate wants the per-word number; the
     * page's number is the weaker fallback for pages read before the layout was stored.
     */
    fun words(text: String, pageConfidence: Int, layout: String = ""): List<OcrWord> {
        val words = text.split(WHITESPACE).filter { it.isNotBlank() }
        val confidences = OcrLayout.decode(layout).flatMap { it.confidences }
        return words.mapIndexed { index, word ->
            OcrWord(word, confidences.getOrNull(index) ?: pageConfidence)
        }
    }

    /** True when this page's text is clean enough to be offered as text rather than as a scan. */
    fun worthReading(
        text: String,
        pageConfidence: Int,
        layout: String = "",
        rules: QualityRules = QualityRules(),
    ): Boolean = PageQualityGate.passes(words(text, pageConfidence, layout), rules)

    /**
     * The page's paragraphs, or none when the page has no text at all.
     *
     * Widths come from the boxes the engine reported. Only when a page has no boxes, because it
     * was read before the layout was kept, is a line's length in characters used as a proxy.
     */
    fun paragraphs(text: String, layout: String = ""): List<String> {
        val lines = text.lines().map { it.trim() }
        if (lines.none { it.isNotEmpty() }) return emptyList()
        val boxes = OcrLayout.decode(layout).filter { it.width > 0 }
        val widths = if (boxes.size == lines.count { it.isNotEmpty() }) {
            var box = 0
            lines.map { line -> if (line.isEmpty()) 0 else boxes[box++].width }
        } else {
            lines.map { it.length }
        }
        return ReflowParagraphs.paragraphs(lines, lineWidths = widths)
    }

    private val WHITESPACE = Regex("\\s+")
}
