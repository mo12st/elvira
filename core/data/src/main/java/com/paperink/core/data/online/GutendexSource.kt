package com.paperink.core.data.online

import org.json.JSONObject
import java.net.URLEncoder

/**
 * Project Gutenberg's catalogue, read through Gutendex's JSON API.
 *
 * Gutenberg's own site forbids automated access, so the app never touches gutenberg.org for
 * search. The books themselves are downloaded from the file hosts the catalogue points at.
 * Gutendex asks long-running clients to host their own copy; if this instance ever stops
 * answering, [search] fails as an unavailable source and the screen says so, rather than
 * falling back to scraping the site.
 */
class GutendexSource(
    private val fetch: (String) -> String = Http::getText,
) : BookSource {

    override val id = ID
    override val displayName = "Project Gutenberg"

    override suspend fun search(query: String, limit: Int): List<OnlineBook> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val url = "$BASE/books?search=${URLEncoder.encode(trimmed, "UTF-8")}"
        return parse(fetch(url)).take(limit)
    }

    companion object {
        const val ID = "gutenberg"
        const val BASE = "https://gutendex.com"

        /**
         * Reads one page of Gutendex results. Kept separate from the fetch so it can be tested
         * against a recorded response instead of the live service.
         */
        fun parse(json: String): List<OnlineBook> {
            val root = JSONObject(json)
            val results = root.optJSONArray("results") ?: return emptyList()
            val books = mutableListOf<OnlineBook>()
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val id = item.optInt("id", 0)
                if (id == 0) continue
                val title = item.optString("title").trim()
                if (title.isEmpty()) continue
                val formats = item.optJSONObject("formats") ?: JSONObject()

                val authors = item.optJSONArray("authors")
                val author = if (authors != null && authors.length() > 0) {
                    authors.optJSONObject(0)?.optString("name").orEmpty().let(::personName)
                } else {
                    ""
                }

                val languages = item.optJSONArray("languages")
                val language = if (languages != null && languages.length() > 0) {
                    languages.optString(0).orEmpty()
                } else {
                    ""
                }

                val epub = formats.optString("application/epub+zip").takeIf { it.isNotBlank() }
                val pdf = formats.optString("application/pdf").takeIf { it.isNotBlank() }
                val txt = formats.keys().asSequence()
                    .firstOrNull { it.startsWith("text/plain") }
                    ?.let { formats.optString(it) }
                    ?.takeIf { it.isNotBlank() }
                val download = epub ?: pdf ?: txt
                val format = when {
                    epub != null -> "epub"
                    pdf != null -> "pdf"
                    txt != null -> "txt"
                    else -> ""
                }
                if (download == null) continue

                books += OnlineBook(
                    sourceBookId = id.toString(),
                    sourceId = ID,
                    sourceName = "Project Gutenberg",
                    title = title,
                    author = author,
                    year = null,
                    language = language,
                    description = "",
                    coverUrl = formats.optString("image/jpeg").takeIf { it.isNotBlank() },
                    downloadUrl = download,
                    format = format,
                    rights = "Public domain in the United States",
                    pageUrl = "https://www.gutenberg.org/ebooks/$id",
                )
            }
            return books
        }

        /** Gutenberg writes "Austen, Jane"; the shelf reads better as "Jane Austen". */
        fun personName(raw: String): String {
            val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            return if (parts.size == 2) "${parts[1]} ${parts[0]}" else raw.trim()
        }
    }
}
