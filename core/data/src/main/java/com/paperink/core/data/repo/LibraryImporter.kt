package com.paperink.core.data.repo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.paperink.core.data.local.BookClassifier
import com.paperink.core.data.local.BookSignals
import com.paperink.core.data.local.DocumentKeys
import com.paperink.core.data.local.LocalFile
import com.paperink.core.data.metadata.CoverStore
import com.paperink.core.data.metadata.ExtractedMetadata
import com.paperink.core.data.metadata.MetadataExtractor
import com.paperink.core.data.metadata.PdfText
import com.paperink.core.model.Book
import com.paperink.core.model.BookClass
import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus

/**
 * What one import did. [junk] is counted apart from [added] because a junk file is recorded
 * rather than shelved: it is reachable under the junk filter, and the person is told how many
 * files were passed over instead of wondering where they went.
 */
data class ImportResult(val added: Int, val duplicates: Int, val junk: Int = 0)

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
    private enum class Outcome { ADDED, DUPLICATE, JUNK, SKIPPED }

    suspend fun import(
        uris: List<Uri>,
        onProgress: (index: Int, total: Int, fileName: String) -> Unit = { _, _, _ -> },
    ): ImportResult {
        var added = 0
        var duplicates = 0
        var junk = 0
        val known = books.fileKeys().toMutableSet()
        for ((index, uri) in uris.withIndex()) {
            val name = displayName(uri) ?: uri.lastPathSegment ?: continue
            onProgress(index + 1, uris.size, name)
            when (addOne(uri.toString(), name, null, known, persistPermission = true)) {
                Outcome.ADDED -> added++
                Outcome.DUPLICATE -> duplicates++
                Outcome.JUNK -> junk++
                Outcome.SKIPPED -> Unit
            }
        }
        return ImportResult(added = added, duplicates = duplicates, junk = junk)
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
        var junk = 0
        val known = books.fileKeys().toMutableSet()
        for ((index, file) in files.withIndex()) {
            onProgress(index + 1, files.size, file.displayName)
            when (addOne(file.uri, file.displayName, file.sizeBytes, known, persistPermission = false)) {
                Outcome.ADDED -> added++
                Outcome.DUPLICATE -> duplicates++
                Outcome.JUNK -> junk++
                Outcome.SKIPPED -> Unit
            }
        }
        return ImportResult(added = added, duplicates = duplicates, junk = junk)
    }

    /**
     * One file, from a name to a row.
     *
     * The file is asked what it is before a row exists: its size, its first bytes, and what its
     * own format reports. A file that cannot be read at all is still recorded, marked as junk
     * with the signal that condemned it, so it is reachable and nothing disappears silently.
     * A readable PDF whose streams carry no text is a book that has to be OCR'd, and it is
     * marked as a scan instead of being treated as a lesser book.
     */
    private suspend fun addOne(
        uriString: String,
        name: String,
        knownSize: Long?,
        known: MutableSet<String>,
        persistPermission: Boolean,
    ): Outcome {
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

        val extracted = extractor.extract(uri, name)
        val verdict = BookClassifier.classify(
            BookSignals(
                name = name,
                sizeBytes = knownSize ?: pickedSize(uri),
                head = extracted.head,
                pdfPages = extracted.pdfPages,
                pdfFirstPageHasInk = extracted.pdfFirstPageHasInk,
                epubReadable = extracted.epubReadable,
                textChars = extracted.textChars,
            ),
        )
        val bookClass = when {
            !verdict.isBook -> BookClass.JUNK
            extracted.looksScanned -> BookClass.SCAN
            else -> BookClass.BOOK
        }

        val id = books.save(
            Book(
                title = title,
                format = BookFormat.fromFileName(name),
                fileUri = uriString,
                status = ReadingStatus.WANT_TO_READ,
                bookClass = bookClass,
                bookClassReason = verdict.reason,
            ),
        )
        if (key.isNotBlank()) known += key
        readMetadata(id, uri, name, freshImport = true, extracted = extracted)
        return if (bookClass == BookClass.JUNK) Outcome.JUNK else Outcome.ADDED
    }

    private fun pickedSize(uri: Uri): Long? = try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }
    } catch (_: Throwable) {
        null
    }

    /**
     * Marks books that came from a file Elvira cannot open as junk, without deleting them.
     *
     * Earlier builds let anything through, so a library can already hold an HTML file or a zip
     * listed by its filename. Those rows are dead ends: the reader has nothing to show. They
     * are kept and marked, so they leave the shelf but stay reachable under the junk filter.
     * A book he added by hand has no file, and a book whose file is an EPUB, a PDF or a TXT is
     * untouched. Returns the titles it marked.
     */
    suspend fun markUnopenableAsJunk(): List<String> {
        val doomed = books.allBooks().filter { book ->
            if (book.bookClass == BookClass.JUNK) return@filter false
            val name = book.fileUri?.takeIf { it.isNotBlank() }?.let { uri ->
                runCatching { displayName(Uri.parse(uri)) }.getOrNull() ?: Uri.parse(uri).lastPathSegment
            } ?: return@filter false
            BookFormat.fromFileName(name) == BookFormat.OTHER
        }
        for (book in doomed) {
            books.save(
                book.copy(
                    bookClass = BookClass.JUNK,
                    bookClassReason = BookClassifier.REASON_EXTENSION,
                ),
            )
        }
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

    private suspend fun readMetadata(
        bookId: Long,
        uri: Uri,
        name: String,
        freshImport: Boolean,
        extracted: ExtractedMetadata? = null,
    ) {
        val read = extracted ?: extractor.extract(uri, name)
        val current = books.getBook(bookId) ?: return
        val meta = read.metadata
        val coverPath = read.coverBytes?.let { bytes -> covers.save(bookId, bytes, read.coverMime) }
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

        // A second look can change the verdict: a file whose text layer was past what the first
        // probe read, or one that has since become unreadable. Only a look that actually learned
        // something is allowed to overrule the stored verdict.
        val reclassified = if (read.head.isNotEmpty()) {
            val verdict = BookClassifier.classify(
                BookSignals(
                    name = name,
                    sizeBytes = pickedSize(uri),
                    head = read.head,
                    pdfPages = read.pdfPages,
                    pdfFirstPageHasInk = read.pdfFirstPageHasInk,
                    epubReadable = read.epubReadable,
                    textChars = read.textChars,
                ),
            )
            val bookClass = when {
                !verdict.isBook -> BookClass.JUNK
                read.looksScanned -> BookClass.SCAN
                else -> BookClass.BOOK
            }
            bookClass to verdict.reason
        } else {
            current.bookClass to current.bookClassReason
        }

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
            bookClass = reclassified.first,
            bookClassReason = reclassified.second,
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
