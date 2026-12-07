package com.paperink.core.data.ocr

/**
 * Decides whether a page's OCR text is worth keeping as it stands.
 *
 * A page that came back as a few marks, or as a wall of replacement characters, means the image
 * was too small or too noisy for the model. The pipeline answers that by reading the page again
 * at a higher resolution instead of storing rubble.
 */
object OcrSanity {

    private const val MIN_LETTERS = 20

    fun acceptable(text: String): Boolean {
        if (text.isBlank()) return false
        val letters = text.count { it.isLetter() }
        if (letters < MIN_LETTERS) return false
        // Line breaks and tabs are normal in OCR output; replacement and private-use marks are not.
        val noise = text.count { it == '\uFFFD' || it.code in 0xE000..0xF8FF }
        return noise * 20 <= text.length
    }
}
