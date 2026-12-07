package com.paperink.core.data.reflow

/**
 * One word a page's OCR produced, with the engine's own confidence in it.
 *
 * @param text the word as it came out of the engine.
 * @param confidence 0 to 100, as Tesseract reports it.
 */
data class OcrWord(val text: String, val confidence: Int)

/** What a page's OCR has to clear before its text is offered as something to read. */
data class QualityRules(
    val minimumMeanConfidence: Double = 70.0,
    val maximumLowConfidenceShare: Double = 0.20,
    val lowConfidenceBelow: Int = 50,
    val minimumWords: Int = 25,
    val minimumArabicShare: Double = 0.70,
)

/**
 * Decides whether a page's OCR is clean enough to reflow.
 *
 * A page that fails opens as the scan. Nothing about the failure is shown: no percentage, no
 * notice, just the page he already has.
 */
object PageQualityGate {

    private val arabicWord = Regex("^[\\u0621-\\u064A\\u0660-\\u0669\\u0640\\u0670\\u06D6-\\u06ED]+$")

    fun passes(words: List<OcrWord>, rules: QualityRules = QualityRules()): Boolean {
        val kept = words.filter { it.text.isNotBlank() }
        if (kept.size < rules.minimumWords) return false
        val mean = kept.sumOf { it.confidence }.toDouble() / kept.size
        if (mean < rules.minimumMeanConfidence) return false
        val low = kept.count { it.confidence < rules.lowConfidenceBelow }.toDouble() / kept.size
        if (low > rules.maximumLowConfidenceShare) return false
        val arabic = kept.count { arabicWord.matches(it.text) }.toDouble() / kept.size
        return arabic >= rules.minimumArabicShare
    }
}

/**
 * Turns the lines of OCR into paragraphs worth reading: a new paragraph where the page indents,
 * where a line ends short of the page's own right edge, and never a hyphen carried over.
 */
object ReflowParagraphs {

    fun paragraphs(
        lines: List<String>,
        lineWidths: List<Int> = emptyList(),
        starts: List<Boolean> = emptyList(),
    ): List<String> {
        val widest = lineWidths.maxOrNull() ?: 0
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var joinsNext = false

        fun flush() {
            if (current.isNotEmpty()) {
                out += current.toString()
                current.clear()
            }
            joinsNext = false
        }

        lines.forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) {
                flush()
                return@forEachIndexed
            }
            // A paragraph ends where the line before it stopped short of the page's right edge,
            // and a new one starts where a line is indented.
            val previousWasShort = if (index > 0 && widest > 0) {
                (lineWidths.getOrNull(index - 1) ?: widest) < widest * 0.85
            } else {
                false
            }
            if (current.isNotEmpty() && (previousWasShort || starts.getOrNull(index) == true)) {
                flush()
            }
            if (current.isNotEmpty() && !joinsNext) current.append(' ')
            val carried = line.endsWith("-") || line.endsWith("\u0640")
            current.append(line.trimEnd('-', '\u0640'))
            joinsNext = carried
        }
        flush()
        return out
    }
}
