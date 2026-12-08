package com.paperink.core.data.online

import java.net.URLEncoder
import org.json.JSONObject

/**
 * What a public catalogue says about one book, when the file itself said nothing.
 *
 * Every field here came from outside the phone, so it is kept apart from what the file says
 * and labelled as such on screen. A book whose own metadata carried an author never asks.
 */
data class OutsideBook(
    val title: String? = null,
    val author: String? = null,
    val blurb: String? = null,
    val year: Int? = null,
    /** The page this came from, so the person can check it. */
    val url: String? = null,
) {
    val hasAnything: Boolean get() = !author.isNullOrBlank() || !blurb.isNullOrBlank()
}

/** What asking the catalogue ended in, said plainly rather than as a missing value. */
sealed interface OutsideResult {
    data class Found(val book: OutsideBook) : OutsideResult

    /** It answered, and knows nothing about this book. */
    data object Nothing : OutsideResult

    /** It could not be reached: no connection, or the service refused. */
    data object Offline : OutsideResult

    /** It answered with something that is not an answer. */
    data object Failed : OutsideResult
}

/**
 * The public catalogue, asked about one book at a time.
 *
 * The rule he set is enforced here rather than by the caller: a lookup happens when he opens a
 * book's information, it carries the ISBN when the file has one and otherwise the title and
 * author, and it never leaves the one book. There is no batch call, no list of his titles, and
 * nothing about the file itself - no path, no size, no page.
 */
class OpenLibrary(
    private val fetch: (String) -> String = Http::getText,
) {

    /**
     * What the catalogue says about this one book.
     *
     * Never throws, and never returns a silent null: an unreachable service, a book it does not
     * have, and a response it cannot read are three different things, and the screen says which.
     */
    suspend fun lookUp(isbn: String?, title: String, author: String): OutsideResult {
        val name = title.trim()
        if (name.isEmpty()) return OutsideResult.Nothing
        val url = buildString {
            append(BASE).append("/search.json?")
            val isbnDigits = isbn.orEmpty().filter { it.isDigit() || it.equals('X', ignoreCase = true) }
            if (isbnDigits.length == 10 || isbnDigits.length == 13) {
                append("isbn=").append(isbnDigits)
            } else {
                append("title=").append(URLEncoder.encode(name, "UTF-8"))
                val writer = author.trim()
                if (writer.isNotEmpty()) append("&author=").append(URLEncoder.encode(writer, "UTF-8"))
            }
            append("&fields=key,title,author_name,first_publish_year,first_sentence")
            append("&limit=1")
        }
        val body = try {
            fetch(url)
        } catch (_: SourceUnavailable) {
            return OutsideResult.Offline
        } catch (_: Throwable) {
            return OutsideResult.Failed
        }
        return parseResult(body)
    }

    companion object {
        const val BASE = "https://openlibrary.org"

        /** The name recorded on the book, so the screen can say where it came from. */
        const val SOURCE = "openlibrary"

        /**
         * The whole answer, as one of the three endings: an empty document list means the
         * catalogue answered and knows nothing, which is not the same as an answer it could not
         * read, and not the same as a service that never answered at all.
         */
        fun parseResult(json: String): OutsideResult {
            val root = try {
                JSONObject(json)
            } catch (_: Throwable) {
                return OutsideResult.Failed
            }
            val docs = root.optJSONArray("docs") ?: return OutsideResult.Failed
            if (docs.length() == 0) return OutsideResult.Nothing
            val book = parse(json) ?: return OutsideResult.Failed
            return if (book.hasAnything) OutsideResult.Found(book) else OutsideResult.Nothing
        }

        /**
         * Reads the one document the search returned. Kept apart from the fetch so it can be
         * tested against a recorded answer instead of the live service.
         */
        fun parse(json: String): OutsideBook? {
            val root = try {
                JSONObject(json)
            } catch (_: Throwable) {
                return null
            }
            val docs = root.optJSONArray("docs") ?: return null
            if (docs.length() == 0) return null
            val doc = docs.optJSONObject(0) ?: return null
            val authors = doc.optJSONArray("author_name")
            val author = if (authors != null && authors.length() > 0) {
                (0 until authors.length()).mapNotNull { authors.optString(it).takeIf { name -> name.isNotBlank() } }
                    .take(2)
                    .joinToString(", ")
                    .takeIf { it.isNotBlank() }
            } else {
                null
            }
            val sentences = doc.optJSONArray("first_sentence")
            val blurb = if (sentences != null && sentences.length() > 0) {
                sentences.optString(0).trim().takeIf { it.isNotBlank() }?.take(1200)
            } else {
                null
            }
            val key = doc.optString("key").takeIf { it.startsWith("/") }
            return OutsideBook(
                title = doc.optString("title").trim().takeIf { it.isNotBlank() },
                author = author,
                blurb = blurb,
                year = doc.optInt("first_publish_year", 0).takeIf { it > 0 },
                url = key?.let { BASE + it },
            )
        }
    }
}
