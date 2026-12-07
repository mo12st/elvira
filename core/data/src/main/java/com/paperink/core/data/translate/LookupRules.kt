package com.paperink.core.data.translate

/**
 * What a lookup is allowed to be, and therefore what is allowed to leave the phone.
 *
 * Translation runs on the device, so a sentence never goes anywhere. A dictionary does not: the
 * word has to be sent to be defined. The rule is enforced here rather than promised on screen, so
 * a selection that is not a single word can never reach the network, whatever the caller passes.
 */
object LookupRules {

    /** Longer than this is not a word; it is a passage, and a passage is not looked up. */
    const val MAX_TERM_LENGTH = 60

    /**
     * The single word in [text], cleaned, or null when [text] is not one word.
     *
     * Punctuation around the word is dropped, because a selection usually carries the comma that
     * followed it. Anything with a space in the middle is refused, which is what keeps a sentence
     * out of a dictionary request.
     */
    fun singleWord(text: String): String? {
        val trimmed = text.trim().trim { it in PUNCTUATION }
        if (trimmed.isEmpty() || trimmed.length > MAX_TERM_LENGTH) return null
        if (trimmed.any { it.isWhitespace() }) return null
        if (trimmed.none { it.isLetter() }) return null
        return trimmed
    }

    /** True when [text] is one word, and so may be sent to a dictionary. */
    fun isSingleWord(text: String): Boolean = singleWord(text) != null

    /** What a selection is likely to be in, as a two-letter code: "ar", "en", or "" when unknown. */
    fun scriptLanguage(text: String): String {
        var arabic = 0
        var latin = 0
        for (c in text) {
            when {
                c in '\u0600'..'\u06FF' -> arabic++
                c in 'a'..'z' || c in 'A'..'Z' -> latin++
            }
        }
        return when {
            arabic > latin -> "ar"
            latin > arabic -> "en"
            else -> ""
        }
    }

    private val PUNCTUATION = charArrayOf(
        '.', ',', ';', ':', '!', '?', '\u061F', '\u060C', '\u061B', '"', '\'', '\u2019',
        '(', ')', '[', ']', '{', '}', '\u00AB', '\u00BB', '-', '\u2013', '\u2014', '\u2026',
        '\n', '\r', '\t',
    )
}
