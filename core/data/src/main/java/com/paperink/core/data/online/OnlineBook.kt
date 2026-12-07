package com.paperink.core.data.online

/**
 * One book as a source describes it, before anything is downloaded. Everything here comes
 * from the source's own record; nothing is inferred, and a field the source does not have is
 * empty rather than guessed.
 */
data class OnlineBook(
    /** The source's own id, unique inside that source. */
    val sourceBookId: String,
    val sourceId: String,
    val sourceName: String,
    val title: String,
    val author: String = "",
    val year: Int? = null,
    val language: String = "",
    val description: String = "",
    val coverUrl: String? = null,
    /** The file to fetch, when the source gives one directly. */
    val downloadUrl: String? = null,
    val format: String = "",
    /** What the source says about the rights of this copy. Never filled in by us. */
    val rights: String = "",
    /** The page a person can open to check the record themselves. */
    val pageUrl: String = "",
) {
    /** The same book from two sources is two results, so the key carries the source. */
    val key: String get() = "$sourceId:$sourceBookId"
}

/** A source of free books that the app is allowed to talk to. */
interface BookSource {
    val id: String
    val displayName: String

    /** One page of results. Never more than a person could have asked for. */
    suspend fun search(query: String, limit: Int = 20): List<OnlineBook>

    /**
     * The file to download for a result, when the source does not give one in the search
     * result itself. Returns null when there is nothing downloadable, which is how a
     * lending-only item stays out of the app.
     */
    suspend fun resolveDownload(book: OnlineBook): String? = book.downloadUrl
}

/** Raised when a source cannot be reached, so the screen can say "offline" rather than lie. */
class SourceUnavailable(message: String, cause: Throwable? = null) : Exception(message, cause)
