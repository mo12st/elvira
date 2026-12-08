package com.paperink.core.data.repo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.paperink.core.data.local.DocumentKeys
import com.paperink.core.data.local.LocalFile
import com.paperink.core.data.metadata.CoverStore
import com.paperink.core.data.metadata.MetadataExtractor
import com.paperink.core.data.metadata.PdfText
import com.paperink.core.model.Book
import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus

data class ImportResult(val added: Int, val duplicates: Int)

/**
 * Adds book records from files the person picked through the system file picker, or from
 * files a folder scan found, and asks each file what it says about itself. The file stays
 * where it is: a durable read permission is kept where the provider allows one, and a cover,
 * when the file has one, is copied into app storage. Fields the file does not carry stay
 * empty. Nothing is invented.
 *
 * A file already on the shelf is recognised by the document it points at, not by its title:
 * the picker and a folder scan reach the same file through different URIs, and importing the
 * same book twice is worse than skipping one.
 */
class LibraryImporter(
    private val context: Context,
    private val books: BookRepository,
    private val extractor: MetadataExtractor,
    private val covers: CoverStore,
) {
    private enum class Outcome { ADDED, DUPLICATE, SKIPPED }

    suspend fun import(
        uris: List<Uri>,
        onProgress: (index: Int, total: Int, fileName: String) -> Unit = { _, _, _ -> },
    ): ImportResult {
        var added = 0
        var duplicates = 0
        val known = books.fileKeys().toMutableSet()
        for ((index, uri) in uris.withIndex()) {
            val name = displayName(uri) ?: uri.lastPathSegment ?: continue
            onProgress(index + 1, uris.size, name)
            when (addOne(uri.toString(), name, known, persistPermission = true)) {
                Outcome.ADDED -> added++
                Outcome.DUPLICATE -> duplicates++
                Outcome.SKIPPED -> Unit
            }
        }
        return ImportResult(added = added, duplicates = duplicates)
    }

    /**
     * Adds what a folder scan found. The folder grant already covers these documents, so no
     * per-file permission is taken; the tree URI is what the app persists.
     */
    suspend fun importFound(
        files: List<LocalFile>,
        onProgress: (index: Int, total: Int, fileName: String) -> Unit = { _, _, _ -> },
    ): ImportResult {
        var added = 0
        var duplicates = 0
        val known = books.fileKeys().toMutableSet()
        for ((index, file) in files.withIndex()) {
            onProgress(index + 1, files.size, file.displayName)
            when (addOne(file.uri, file.displayName, known, persistPermission = false)) {
                Outcome.ADDED -> added++
                Outcome.DUPLICATE -> duplicates++
                Outcome.SKIPPED -> Unit
            }
        }
        return ImportResult(added = added, duplicates = duplicates)
    }

    private suspend fun addOne(
        uriString: String,
        name: String,
        known: MutableSet<String>,
        persistPermission: Boolean,
    ): Outcome {
        // Only the formats the reader can actually show become books. A folder is full of files
        // that open like a document and read like nothing: an HTML export, an image, a zip. They
        // are passed over here, before a row exists, so the shelf never turns into a list of
        // every readable-looking file on the phone with its filename for a title.
        if (BookFormat.fromFileName(name) == BookFormat.OTHER) return Outcome.SKIPPED
        val title = titleFromFileName(name)
        if (title.isBlank()) return Outcome.SKIPPED
        val key = DocumentKeys.of(uriString)
        if (key.isNotBlank() && key in known) return Outcome.DUPLICATE
        if (books.isDuplicate(title, "")) return Outcome.DUPLICATE

        val uri = Uri.parse(uriString)
        if (persistPermission) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Not every provider grants persistable access; the record is still worth keeping.
            }
        }
        val id = books.save(
            Book(
                title = title,
                format = BookFormat.fromFileName(name),
                fileUri = uriString,
                status = ReadingStatus.WANT_TO_READ,
            ),
        )
        if (key.isNotBlank()) known += key
        readMetadata(id, uri, name, freshImport = true)
        return Outcome.ADDED
    }

    /**
     * Removes books that came from a file Elvira cannot open.
     *
     * Earlier builds let anything through, so a library can already hold an HTML file or a zip
     * listed by its filename. Those rows are dead ends: the reader has nothing to show. This
     * removes exactly those, and only those: a book he added by hand has no file, and a book
     * whose file is an EPUB, a PDF or a TXT is untouched. Returns the titles it removed.
     */
    suspend fun removeUnopenableFiles(): List<String> {
        val doomed = books.allBooks().filter { book ->
            val name = book.fileUri?.takeIf { it.isNotBlank() }?.let { uri ->
                runCatching { displayName(Uri.parse(uri)) }.getOrNull() ?: Uri.parse(uri).lastPathSegment
            } ?: return@filter false
            BookFormat.fromFileName(name) == BookFormat.OTHER
        }
        if (doomed.isNotEmpty()) books.delete(doomed.map { it.id })
        return doomed.map { it.title }
    }

    /** Re-reads one book's file and fills in whatever is still missing. */
    suspend fun rescan(bookId: Long): Boolean {
        val book = books.getBook(bookId) ?: return false
        val uri = book.fileUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) } ?: return false
        val name = displayName(uri) ?: uri.lastPathSegment ?: return false
        readMetadata(bookId, uri, name, freshImport = false)
        return true
    }

    /** Re-reads every book that came from a file. Returns how many were looked at. */
    suspend fun rescanAll(): Int {
        var count = 0
        for (book in books.allBooks()) {
            if (book.fileUri.isNullOrBlank()) continue
            if (rescan(book.id)) count++
        }
        return count
    }

    private suspend fun readMetadata(bookId: Long, uri: Uri, name: String, freshImport: Boolean) {
        val extracted = extractor.extract(uri, name)
        val current = books.getBook(bookId) ?: return
        val meta = extracted.metadata
        val coverPath = extracted.coverBytes?.let { bytes -> covers.save(bookId, bytes, extracted.coverMime) }
        val fileTitle = titleFromFileName(name)

        // Metadata that came out as rubble (Arabic bytes read as Latin-1, say) never wins:
        // the file's own name is dull, but it is at least true.
        val metaTitle = meta.title?.trim()?.takeIf { it.isNotEmpty() && !PdfText.looksWrong(it) }
        val metaAuthor = meta.author?.trim()?.takeIf { it.isNotEmpty() && !PdfText.looksWrong(it) }
        val metaDescription = meta.description?.trim()?.takeIf { it.isNotEmpty() && !PdfText.looksWrong(it) }
        val metaPublisher = meta.publisher?.trim()?.takeIf { it.isNotEmpty() && !PdfText.looksWrong(it) }

        // An Arabic file name beats a Latin-only title: a transliteration is a worse answer
        // than the name the person's own file carries.
        val fileTitleIsArabic = fileTitle.any { it in '\u0600'..'\u06FF' }
        val metaTitleIsArabic = metaTitle?.any { it in '\u0600'..'\u06FF' } == true

        val merged = current.copy(
            title = when {
                metaTitle == null -> current.title
                fileTitleIsArabic && !metaTitleIsArabic -> fileTitle
                freshImport || current.title == fileTitle || PdfText.looksWrong(current.title) -> metaTitle
                else -> current.title
            },
            author = if (current.author.isBlank() || PdfText.looksWrong(current.author)) {
                metaAuthor.orEmpty()
            } else {
                current.author
            },
            description = if (current.description.isBlank()) metaDescription.orEmpty() else current.description,
            publisher = if (current.publisher.isBlank()) metaPublisher.orEmpty() else current.publisher,
            publishedYear = current.publishedYear ?: meta.publishedYear,
            language = current.language.ifBlank { meta.language.orEmpty().trim() },
            isbn = current.isbn.ifBlank { meta.isbn.orEmpty().trim() },
            coverPath = coverPath ?: current.coverPath,
            metadataSource = meta.source,
        )
        if (merged != current) books.save(merged)
    }

    private fun titleFromFileName(name: String): String =
        name.substringBeforeLast('.').replace('_', ' ').trim()

    private fun displayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }
}
