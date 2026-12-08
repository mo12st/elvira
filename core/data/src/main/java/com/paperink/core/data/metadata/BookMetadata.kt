package com.paperink.core.data.metadata

/**
 * What a book file says about itself. Every field is optional on purpose: a file that
 * does not carry a value leaves it null, and nothing here is filled in from a guess.
 */
data class BookMetadata(
    val title: String? = null,
    val author: String? = null,
    val description: String? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val identifier: String? = null,
    val coverBytes: ByteArray? = null,
    val coverMime: String? = null,
    val source: String = SOURCE_NONE,
) {
    /**
     * The identifier, but only when it is shaped like an ISBN. A publisher URL or an
     * internal id is a real identifier and is kept in [identifier], but calling it an ISBN
     * would be a lie, so the ISBN field stays empty for those.
     */
    val isbn: String?
        get() = identifier?.takeIf { candidate ->
            val compact = candidate.replace("-", "").replace(" ", "")
            compact.length == 13 && compact.all { it.isDigit() } ||
                compact.length == 10 && compact.dropLast(1).all { it.isDigit() } &&
                (compact.last().isDigit() || compact.last().equals('X', ignoreCase = true))
        }

    val hasAnything: Boolean
        get() = !title.isNullOrBlank() || !author.isNullOrBlank() || !description.isNullOrBlank() ||
            !publisher.isNullOrBlank() || publishedYear != null || !language.isNullOrBlank() ||
            !identifier.isNullOrBlank() || coverBytes != null

    companion object {
        const val SOURCE_EPUB = "epub"
        const val SOURCE_PDF_XMP = "pdf-xmp"
        const val SOURCE_PDF_INFO = "pdf-info"
        const val SOURCE_FILENAME = "filename"
        const val SOURCE_NONE = "none"

        /** The author or blurb came from a public catalogue, not from the file. */
        const val SOURCE_OPEN_LIBRARY = "openlibrary"

        /** The file was too large to copy for inspection; nothing was attempted. */
        const val SOURCE_SKIPPED = "skipped-too-large"
    }
}
