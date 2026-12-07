package com.paperink.core.data.ocr

/**
 * What one line of a page looked like, and how sure the engine was of each of its words.
 *
 * The text of the words is not kept here: the page's text already has it, in the same order, and
 * repeating it would let the two drift apart. What is kept is the geometry and the numbers, which
 * are what the page's text cannot tell you.
 */
data class OcrLine(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    /** One confidence per word on this line, 0 to 100, in reading order. */
    val confidences: List<Int>,
) {
    val width: Int get() = right - left
}

/**
 * The page's layout, stored as numbers only so it can be written and read without a JSON parser
 * and without escaping text.
 *
 * One line per `;`, its six numbers separated by `,`: left, top, right, bottom, then one
 * confidence per word. An empty string means the page was read before the layout was kept.
 */
object OcrLayout {

    fun encode(lines: List<OcrLine>): String = lines.joinToString(";") { line ->
        buildString {
            append(line.left).append(',').append(line.top).append(',')
            append(line.right).append(',').append(line.bottom)
            line.confidences.forEach { append(',').append(it.coerceIn(0, 100)) }
        }
    }

    /** Reads a stored layout back. A value that does not parse gives no lines, never a crash. */
    fun decode(stored: String): List<OcrLine> {
        if (stored.isBlank()) return emptyList()
        return stored.split(';').mapNotNull { part ->
            val fields = part.split(',').mapNotNull { it.trim().toIntOrNull() }
            if (fields.size < 4) return@mapNotNull null
            OcrLine(
                left = fields[0],
                top = fields[1],
                right = fields[2],
                bottom = fields[3],
                confidences = fields.drop(4),
            )
        }
    }
}
