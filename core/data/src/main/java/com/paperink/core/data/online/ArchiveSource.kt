package com.paperink.core.data.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * The Internet Archive's public catalogue.
 *
 * Only items that are not lending-only are searched: the query excludes the `inlibrary` and
 * `printdisabled` collections, so a book that would need an account to read never appears and
 * then fails. A downloadable file is resolved from the item's own file list.
 */
class ArchiveSource(
    private val fetch: (String) -> String = Http::getText,
) : BookSource {

    override val id = ID
    override val displayName = "Internet Archive"

    override suspend fun search(query: String, limit: Int): List<OnlineBook> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val q = "($trimmed) AND mediatype:(texts) AND -collection:(inlibrary) AND -collection:(printdisabled)"
        val url = "$BASE/advancedsearch.php?q=${URLEncoder.encode(q, "UTF-8")}" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&fl[]=language&fl[]=rights" +
            "&rows=$limit&page=1&output=json"
        return parseSearch(fetch(url)).take(limit)
    }

    override suspend fun resolveDownload(book: OnlineBook): String? {
        book.downloadUrl?.let { return it }
        val json = fetch("$BASE/metadata/${book.sourceBookId}")
        return parseFiles(book.sourceBookId, json)
    }

    companion object {
        const val ID = "archive"
        const val BASE = "https://archive.org"

        fun parseSearch(json: String): List<OnlineBook> {
            val response = JSONObject(json).optJSONObject("response") ?: return emptyList()
            val docs = response.optJSONArray("docs") ?: return emptyList()
            val books = mutableListOf<OnlineBook>()
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val identifier = doc.optString("identifier").trim()
                if (identifier.isEmpty()) continue
                val title = firstString(doc.opt("title")).trim()
                if (title.isEmpty()) continue
                books += OnlineBook(
                    sourceBookId = identifier,
                    sourceId = ID,
                    sourceName = "Internet Archive",
                    title = title,
                    author = firstString(doc.opt("creator")).trim(),
                    year = firstString(doc.opt("year")).trim().take(4).toIntOrNull(),
                    language = firstString(doc.opt("language")).trim(),
                    description = "",
                    coverUrl = "$BASE/services/img/$identifier",
                    downloadUrl = null,
                    format = "",
                    rights = firstString(doc.opt("rights")).trim(),
                    pageUrl = "$BASE/details/$identifier",
                )
            }
            return books
        }

        /**
         * Picks the file to download from an item's own file list: an EPUB, else a PDF that is
         * not the OCR-derived one, else the OCR-derived PDF. Null when the item has neither,
         * which is the app's signal that this copy is not downloadable.
         */
        fun parseFiles(identifier: String, json: String): String? {
            val root = JSONObject(json)
            val files = root.optJSONArray("files") ?: return null
            var epub: String? = null
            var pdf: String? = null
            var ocrPdf: String? = null
            for (i in 0 until files.length()) {
                val name = files.optJSONObject(i)?.optString("name").orEmpty()
                if (name.isEmpty()) continue
                val lower = name.lowercase()
                when {
                    lower.endsWith(".epub") && epub == null -> epub = name
                    lower.endsWith("_text.pdf") && ocrPdf == null -> ocrPdf = name
                    lower.endsWith(".pdf") && pdf == null -> pdf = name
                }
            }
            val chosen = epub ?: pdf ?: ocrPdf ?: return null
            val encoded = chosen.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8") }
            return "$BASE/download/$identifier/$encoded"
        }

        /** A field the archive returns as either a string or an array of strings. */
        private fun firstString(value: Any?): String = when (value) {
            null -> ""
            is String -> value
            is JSONArray -> if (value.length() > 0) value.optString(0) else ""
            else -> value.toString()
        }
    }
}
