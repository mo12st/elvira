package com.paperink.core.data.local

/**
 * What a file looks like before Elvira decides it is a book.
 *
 * Every field here is something that can be measured on a phone without opening the book:
 * the name it arrived under, how big it is, the first bytes of it, and — when the file is one
 * the reader can open — what the format itself reported. Nothing is inferred from the name
 * alone, and nothing is guessed.
 */
data class BookSignals(
    val name: String,
    val sizeBytes: Long?,
    /** The first bytes of the file, enough for a magic number. Empty when it could not be read. */
    val head: ByteArray = ByteArray(0),
    /** Pages in a PDF, or null when the file could not be opened as one. */
    val pdfPages: Int? = null,
    /** True when the first page of a PDF rendered something other than blank paper. */
    val pdfFirstPageHasInk: Boolean? = null,
    /** True when the file is a zip that carries an EPUB package document and documents. */
    val epubReadable: Boolean? = null,
    /** Characters of real text near the start of a TXT, or null when it is not one. */
    val textChars: Int? = null,
)

/** What Elvira decided, and the one signal that decided it. */
data class BookVerdict(
    val isBook: Boolean,
    val reason: String,
) {
    companion object {
        val BOOK = BookVerdict(true, BookClassifier.REASON_OPENABLE)
    }
}

/**
 * Tells a book apart from a file that merely looks like one.
 *
 * The rule is the one he set: junk is what cannot be read at all — an extension the reader
 * cannot open, a file that will not open, an empty or near-empty document, a download
 * artefact, a web page or an image that arrived with a book's name on it. A scanned PDF is
 * **not** junk: the reader OCRs it page by page, so it is a book with a known cost.
 *
 * The signals are used in order of how much they prove, and the first one that settles the
 * question is the reason that is recorded. Where a signal cannot settle it, it says nothing
 * rather than guessing: a PDF whose page count could not be read is not called empty.
 */
object BookClassifier {

    const val REASON_OPENABLE = "openable"
    const val REASON_EXTENSION = "extension"
    const val REASON_UNREADABLE = "unreadable"
    const val REASON_TOO_SMALL = "too_small"
    const val REASON_WRONG_CONTENT = "wrong_content"
    const val REASON_EMPTY_PDF = "empty_pdf"
    const val REASON_BLANK_PDF = "blank_pdf"
    const val REASON_BROKEN_EPUB = "broken_epub"
    const val REASON_NO_TEXT = "no_text"

    /**
     * Below this a file cannot hold a page of anything, whatever its name says.
     *
     * It is deliberately low: a one-page PDF of a poem is a few hundred bytes and is a real
     * book, so size alone only condemns a file that is smaller than any document could be.
     * Everything else that looks empty is caught by what the format itself reports.
     */
    const val MIN_BYTES = 400L

    /** A TXT with fewer characters than this is a stub, not a book. */
    const val MIN_TEXT_CHARS = 200

    fun classify(signals: BookSignals): BookVerdict {
        // 1. The name, which is the only thing a scan has before it opens the file.
        if (!LocalBookFinder.isBookFile(signals.name)) return BookVerdict(false, REASON_EXTENSION)

        // 2. Size. A file of a few hundred bytes cannot be a book; a size we could not read
        //    proves nothing either way, so it does not condemn the file.
        val size = signals.sizeBytes
        if (size != null && size < MIN_BYTES) return BookVerdict(false, REASON_TOO_SMALL)

        // 3. The bytes themselves. A saved web page or a photo renamed to .pdf is a download
        //    artefact, and its first bytes say so even when its name does not.
        val content = contentOf(signals.head)
        val extension = signals.name.substringAfterLast('.', "").lowercase()
        when (extension) {
            "pdf" -> if (content != Content.PDF) return BookVerdict(false, REASON_WRONG_CONTENT)
            "epub" -> if (content != Content.ZIP) return BookVerdict(false, REASON_WRONG_CONTENT)
            "txt" -> if (content == Content.PDF || content == Content.ZIP || content == Content.IMAGE) {
                return BookVerdict(false, REASON_WRONG_CONTENT)
            }
        }

        // 4. What the format itself said, when the file was opened as one.
        when (extension) {
            "pdf" -> {
                val pages = signals.pdfPages
                if (pages != null && pages <= 0) return BookVerdict(false, REASON_EMPTY_PDF)
                // Only a one-page document with nothing on it is blank. A real book's first
                // page is often blank on purpose, and calling a whole book junk for that would
                // hide something he can read, which is the one thing this must never do.
                if (pages == 1 && signals.pdfFirstPageHasInk == false) {
                    return BookVerdict(false, REASON_BLANK_PDF)
                }
            }
            "epub" -> if (signals.epubReadable == false) return BookVerdict(false, REASON_BROKEN_EPUB)
            "txt" -> {
                val chars = signals.textChars
                if (chars != null && chars < MIN_TEXT_CHARS) return BookVerdict(false, REASON_NO_TEXT)
            }
        }

        return BookVerdict.BOOK
    }

    private enum class Content { PDF, ZIP, IMAGE, HTML, TEXT, UNKNOWN }

    private fun contentOf(head: ByteArray): Content {
        if (head.isEmpty()) return Content.UNKNOWN
        val text = String(head, Charsets.ISO_8859_1)
        if (text.startsWith("%PDF-")) return Content.PDF
        if (head.size >= 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() &&
            (head[2] == 0x03.toByte() || head[2] == 0x05.toByte())
        ) {
            return Content.ZIP
        }
        if (head.size >= 3 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() && head[2] == 0xFF.toByte()) {
            return Content.IMAGE
        }
        if (head.size >= 8 && head[0] == 0x89.toByte() && head[1] == 0x50.toByte() &&
            head[2] == 0x4E.toByte() && head[3] == 0x47.toByte()
        ) {
            return Content.IMAGE
        }
        val trimmed = text.trimStart()
        if (trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            trimmed.startsWith("<?xml", ignoreCase = true)
        ) {
            return Content.HTML
        }
        return Content.TEXT
    }
}
