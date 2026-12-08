package com.paperink.core.data.online

import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/** One row of a catalogue search, before anything has been fetched. */
data class ArchiveItem(
    val identifier: String,
    val title: String,
    val creator: String,
    val language: String,
    val downloads: Long?,
) {
    val coverUrl: String get() = "$BASE/services/img/$identifier"
    val pageUrl: String get() = "$BASE/details/$identifier"

    companion object {
        const val BASE = "https://archive.org"
    }
}

/** One file inside an item, as the item describes it. */
data class ArchiveFile(val name: String, val format: String, val sizeBytes: Long?) {
    val isEncrypted: Boolean get() = format.contains("Encrypted", ignoreCase = true)
}

/**
 * One book, as its own item page describes it.
 *
 * Everything here is what the item states, including the licence, which is empty when the item
 * states none. [downloadable] is the fact that decides whether Elvira offers it at all: a
 * lending copy reports itself as access-restricted and its only files are Adobe-encrypted, so a
 * download from it answers 401. Offering one would hand him a book that fails.
 */
data class ArchiveBook(
    val identifier: String,
    val title: String,
    val creator: String,
    val language: String,
    val description: String,
    val licence: String,
    val files: List<ArchiveFile>,
    val accessRestricted: Boolean,
) {
    val coverUrl: String get() = "${ArchiveItem.BASE}/services/img/$identifier"
    val pageUrl: String get() = "${ArchiveItem.BASE}/details/$identifier"

    /** The file to fetch: a plain EPUB when the item has one, otherwise a plain PDF. */
    val bestFile: ArchiveFile?
        get() = files.firstOrNull { it.format.equals("EPUB", ignoreCase = true) && !it.isEncrypted }
            ?: files.firstOrNull {
                (it.format.equals("Text PDF", ignoreCase = true) ||
                    it.format.equals("Additional Text PDF", ignoreCase = true)) && !it.isEncrypted
            }

    val downloadable: Boolean get() = !accessRestricted && bestFile != null
}

/**
 * The archive, asked for a search and then for one item.
 *
 * Two requests at most: a search returns identifiers and covers, and a single item returns the
 * files, the licence and whether it can be downloaded. The parsing is kept apart from the
 * fetching so it can be tested against recorded answers instead of the live service.
 */
class InternetArchive(
    private val fetch: (String) -> String = Http::getText,
) {

    /** Books matching [query]. Arabic and English are the two languages offered by default. */
    suspend fun search(query: String, language: String? = null, rows: Int = 24): List<ArchiveItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val url = buildString {
            append(ArchiveItem.BASE).append("/advancedsearch.php?q=")
            append(URLEncoder.encode(trimmed, "UTF-8"))
            append(URLEncoder.encode(" AND mediatype:texts", "UTF-8"))
            if (!language.isNullOrBlank()) {
                append(URLEncoder.encode(" AND language:($language)", "UTF-8"))
            }
            append("&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=creator&fl%5B%5D=language")
            append("&fl%5B%5D=downloads&sort%5B%5D=downloads+desc")
            append("&rows=").append(rows.coerceIn(1, 100))
            append("&page=1&output=json")
        }
        val body = try {
            fetch(url)
        } catch (_: Throwable) {
            return emptyList()
        }
        return parseSearch(body)
    }

    /** One item, or null when it does not exist or the answer cannot be read. */
    suspend fun item(identifier: String): ArchiveBook? {
        if (identifier.isBlank()) return null
        val body = try {
            fetch("${ArchiveItem.BASE}/metadata/${URLEncoder.encode(identifier, "UTF-8")}")
        } catch (_: Throwable) {
            return null
        }
        return parseItem(body)
    }

    companion object {

        fun parseSearch(json: String): List<ArchiveItem> {
            val root = try {
                JSONObject(json)
            } catch (_: Throwable) {
                return emptyList()
            }
            val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
            val out = ArrayList<ArchiveItem>(docs.length())
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val identifier = doc.optString("identifier").trim()
                if (identifier.isEmpty()) continue
                out += ArchiveItem(
                    identifier = identifier,
                    title = text(doc.opt("title")).ifBlank { identifier },
                    creator = text(doc.opt("creator")),
                    language = text(doc.opt("language")),
                    downloads = doc.optLong("downloads", -1L).takeIf { it >= 0 },
                )
            }
            return out
        }

        fun parseItem(json: String): ArchiveBook? {
            val root = try {
                JSONObject(json)
            } catch (_: Throwable) {
                return null
            }
            val metadata = root.optJSONObject("metadata") ?: return null
            // The caller already knows the identifier it asked for; this is the item's own copy
            // of it, and an item that omits it is still readable under the name that was asked.
            val identifier = metadata.optString("identifier").trim()
            val filesJson = root.optJSONArray("files") ?: JSONArray()
            val files = ArrayList<ArchiveFile>(filesJson.length())
            for (i in 0 until filesJson.length()) {
                val file = filesJson.optJSONObject(i) ?: continue
                val name = file.optString("name").trim()
                if (name.isEmpty()) continue
                files += ArchiveFile(
                    name = name,
                    format = file.optString("format").trim(),
                    sizeBytes = file.optString("size").toLongOrNull(),
                )
            }
            return ArchiveBook(
                identifier = identifier,
                title = text(metadata.opt("title")),
                creator = text(metadata.opt("creator")),
                language = text(metadata.opt("language")),
                description = plainText(text(metadata.opt("description"))),
                licence = text(metadata.opt("licenseurl")),
                files = files,
                accessRestricted = text(metadata.opt("access-restricted-item")).equals("true", true),
            )
        }

        /** A field the archive may give as one value or as a list of them. */
        private fun text(value: Any?): String = when (value) {
            null -> ""
            is JSONArray -> (0 until value.length())
                .mapNotNull { value.optString(it).takeIf { part -> part.isNotBlank() } }
                .joinToString(", ")
            is String -> value.trim()
            else -> value.toString().trim()
        }

        /** A description with its markup taken out, because it is shown as text, not as HTML. */
        private fun plainText(html: String): String = html
            .replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(4000)
    }
}
