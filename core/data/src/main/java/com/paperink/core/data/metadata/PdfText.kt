package com.paperink.core.data.metadata

/**
 * Turns the raw bytes of a PDF text string into a String, and refuses to return rubbish.
 *
 * A PDF string is bytes, not text. Three encodings turn up in the wild:
 * - UTF-16BE with a FE FF byte-order mark, which is what every modern producer writes;
 * - UTF-16BE without the mark, which older Arabic producers write, and which read as
 *   accented Latin letters and control boxes if anyone treats the bytes as Latin-1;
 * - PDFDocEncoding, which is close to windows-1252, and windows-1256 for Arabic written by
 *   older Arabic Windows software.
 *
 * Every candidate is scored, and a string that does not look like text is dropped rather
 * than shown. A title nobody can read is worse than the file's own name.
 */
object PdfText {

    /** The best reading of these bytes, or null when none of them looks like text. */
    fun decode(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return clean(String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE))
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return clean(String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE))
        }
        val candidates = ArrayList<String>(4)
        if (looksLikeUtf16Be(bytes)) candidates.add(String(bytes, Charsets.UTF_16BE))
        candidates.add(String(bytes, Charsets.ISO_8859_1))
        decodeCharset(bytes, "windows-1256")?.let { candidates.add(it) }
        decodeCharset(bytes, "windows-1252")?.let { candidates.add(it) }

        return candidates
            .map { clean(it) }
            .filter { it != null }
            .maxByOrNull { score(it!!) }
            ?.takeIf { score(it) >= MIN_SCORE }
    }

    /**
     * True when this text cannot be what the file meant: control characters, or the accented
     * Latin rubble that appears when Arabic bytes are read as Latin-1.
     */
    fun looksWrong(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        for (c in text) {
            val code = c.code
            if (code in 0x00..0x08 || code == 0x0B || code in 0x0E..0x1F) return true
            if (code in 0x7F..0x9F) return true
            if (code == 0xFFFD) return true
        }
        return score(text) < MIN_SCORE
    }

    /** How much of this text is letters, digits, spaces or ordinary punctuation. 0 to 1. */
    fun score(text: String): Float {
        if (text.isEmpty()) return 0f
        var good = 0
        var total = 0
        for (c in text) {
            total++
            if (isTextChar(c)) good++
        }
        return good.toFloat() / total
    }

    private fun isTextChar(c: Char): Boolean {
        val code = c.code
        if (code in 0x00..0x08 || code == 0x0B || code in 0x0E..0x1F) return false
        if (code in 0x7F..0x9F) return false
        if (c.isLetterOrDigit()) return true
        if (c == ' ' || c == '\t') return true
        return c in ".,:;!?()-–—'\"/&+*#[]«»…،؛؟"
    }

    private fun clean(text: String): String? {
        val trimmed = text.trim().trim('\u0000')
        return trimmed.takeIf { it.isNotEmpty() }
    }

    /**
     * UTF-16BE without a mark: every other byte is a zero for Latin text, or 0x06 for Arabic,
     * and the text bytes never are. Two thirds is enough to tell it from real single-byte text.
     */
    private fun looksLikeUtf16Be(bytes: ByteArray): Boolean {
        if (bytes.size < 4 || bytes.size % 2 != 0) return false
        var zeros = 0
        var pairs = 0
        var i = 0
        while (i + 1 < bytes.size) {
            val high = bytes[i].toInt() and 0xFF
            if (high == 0x00 || high == 0x06) zeros++
            pairs++
            i += 2
        }
        return pairs > 0 && zeros.toFloat() / pairs >= 0.6f
    }

    private fun decodeCharset(bytes: ByteArray, name: String): String? = try {
        val charset = java.nio.charset.Charset.forName(name)
        charset.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: Throwable) {
        null
    }

    /** Below this, the bytes are not text in any encoding worth showing. */
    private const val MIN_SCORE = 0.9f
}
