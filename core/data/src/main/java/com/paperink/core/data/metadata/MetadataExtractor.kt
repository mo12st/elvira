package com.paperink.core.data.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile

/**
 * Metadata read from one picked file, with a cover ready to be stored, and the few signals the
 * classifier needs to tell a book from a file that merely looks like one.
 *
 * Everything here was measured on the file itself: the first bytes, how many pages the PDF
 * renderer reports, whether those pages have anything on them, whether the streams carry text,
 * whether the zip really holds an EPUB. A signal that could not be read stays null, which means
 * "nothing was learned", never "no".
 */
data class ExtractedMetadata(
    val metadata: BookMetadata,
    val coverBytes: ByteArray?,
    val coverMime: String?,
    /** The first bytes of the file, enough for a magic number. */
    val head: ByteArray = ByteArray(0),
    /** Pages the PDF renderer reports, or null when the file is not a PDF it could open. */
    val pdfPages: Int? = null,
    /** True when page one of a PDF rendered something other than blank paper. */
    val pdfFirstPageHasInk: Boolean? = null,
    /** Text-showing operators found in the PDF's readable streams. */
    val pdfTextOperators: Int? = null,
    /** Streams the probe actually read. Zero means nothing was learned about the text layer. */
    val pdfStreamsRead: Int? = null,
    /** True when the file is a zip that carries EPUB documents. */
    val epubReadable: Boolean? = null,
    /** Characters of real text in the head of a TXT. */
    val textChars: Int? = null,
) {
    /** A PDF with no text in the streams that could be read is a book that has to be OCR'd. */
    val looksScanned: Boolean
        get() = (pdfTextOperators ?: 0) == 0 && (pdfStreamsRead ?: 0) > 0
}

/**
 * Opens a picked file, copies it somewhere seekable, and asks the format's reader what
 * the file says about itself. PDFs get a cover from a render of page one, because a PDF
 * cover in the wild is the first page, not an image entry.
 */
class MetadataExtractor(private val context: Context) {

    private val epub = EpubMetadataReader()
    private val pdf = PdfMetadataReader()

    suspend fun extract(uri: Uri, displayName: String): ExtractedMetadata = withContext(Dispatchers.IO) {
        val format = displayName.substringAfterLast('.', "").lowercase()
        if (format == "txt") {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_FILENAME),
                coverBytes = null,
                coverMime = null,
                head = readHead(uri),
                textChars = textChars(uri),
            )
        }
        if (format != "epub" && format != "pdf") {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_FILENAME),
                coverBytes = null,
                coverMime = null,
                head = readHead(uri),
            )
        }
        // A book file above 60 MB is not worth copying just to read its metadata: the copy
        // would hold the import loop and eat the cache, and the person is waiting. Such a
        // file is added with its filename and marked, so nothing retries it by accident.
        val pickedSize = pickedSize(uri)
        if (pickedSize != null && pickedSize > MAX_INSPECT_BYTES) {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_SKIPPED),
                coverBytes = null,
                coverMime = null,
                head = readHead(uri),
            )
        }
        val temp = File(context.cacheDir, "import-${UUID.randomUUID()}.$format")
        try {
            if (!copyToTemp(uri, temp)) {
                return@withContext ExtractedMetadata(
                    metadata = BookMetadata(source = BookMetadata.SOURCE_FILENAME),
                    coverBytes = null,
                    coverMime = null,
                    head = readHead(uri),
                )
            }
            if (format == "epub") {
                val metadata = epub.read(temp)
                ExtractedMetadata(
                    metadata = metadata,
                    coverBytes = metadata.coverBytes,
                    coverMime = metadata.coverMime,
                    head = headOf(temp),
                    epubReadable = isReadableEpub(temp),
                )
            } else {
                val metadata = pdf.read(temp)
                val looked = inspectPdf(temp)
                val probe = PdfTextProbe.probe(temp)
                ExtractedMetadata(
                    metadata = metadata,
                    coverBytes = looked?.jpeg,
                    coverMime = if (looked?.jpeg != null) "image/jpeg" else null,
                    head = headOf(temp),
                    pdfPages = looked?.pageCount,
                    pdfFirstPageHasInk = looked?.hasInk,
                    pdfTextOperators = probe.textOperators,
                    pdfStreamsRead = probe.streamsRead,
                )
            }
        } finally {
            temp.delete()
        }
    }

    /**
     * Copies the picked file somewhere seekable so the readers can work on it. Two guards
     * matter on a phone: a file too large to inspect is skipped, and the copy stops before
     * it can eat half of what the cache has left. A skipped file still becomes a book, just
     * with its filename and no details.
     */
    private fun pickedSize(uri: Uri): Long? = try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }
    } catch (_: Throwable) {
        null
    }

    private fun copyToTemp(uri: Uri, target: File): Boolean = try {
        val budget = minOf(MAX_IMPORT_BYTES, context.cacheDir.usableSpace / 2)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > budget) return false
                    output.write(buffer, 0, read)
                }
            }
        } != null && target.length() > 0
    } catch (_: Throwable) {
        false
    }

    /** The first bytes of the picked file, read without copying it. */
    private fun readHead(uri: Uri): ByteArray = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(HEAD_BYTES)
            var read = 0
            while (read < buffer.size) {
                val n = input.read(buffer, read, buffer.size - read)
                if (n <= 0) break
                read += n
            }
            if (read < buffer.size) buffer.copyOf(read) else buffer
        } ?: ByteArray(0)
    } catch (_: Throwable) {
        ByteArray(0)
    }

    private fun headOf(file: File): ByteArray = try {
        val length = file.length().coerceAtMost(HEAD_BYTES.toLong()).toInt()
        val out = ByteArray(length)
        file.inputStream().use { input ->
            var read = 0
            while (read < out.size) {
                val n = input.read(out, read, out.size - read)
                if (n <= 0) break
                read += n
            }
        }
        out
    } catch (_: Throwable) {
        ByteArray(0)
    }

    /** Characters of real text in the head of a TXT, which is what tells a book from a stub. */
    private fun textChars(uri: Uri): Int? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(TEXT_SAMPLE_BYTES)
            var read = 0
            while (read < buffer.size) {
                val n = input.read(buffer, read, buffer.size - read)
                if (n <= 0) break
                read += n
            }
            String(buffer, 0, read, Charsets.UTF_8).count { !it.isWhitespace() && !it.isISOControl() }
        }
    } catch (_: Throwable) {
        null
    }

    /** A zip is an EPUB only when it carries documents; a plain archive is not a book. */
    private fun isReadableEpub(file: File): Boolean = try {
        ZipFile(file).use { zip ->
            var documents = 0
            var container = false
            for (entry in zip.entries()) {
                val name = entry.name.lowercase()
                if (name == "meta-inf/container.xml") container = true
                if (name.endsWith(".xhtml") || name.endsWith(".html") || name.endsWith(".htm")) documents++
            }
            container || documents > 0
        }
    } catch (_: Throwable) {
        false
    }

    private data class PdfLook(val pageCount: Int, val jpeg: ByteArray?, val hasInk: Boolean?)

    /**
     * Opens a PDF with the platform renderer: how many pages it has, a cover from page one, and
     * whether page one has anything on it. The renderer refusing to open the file is the honest
     * "this is not a PDF the reader can show" signal, and it leaves every field null.
     */
    private fun inspectPdf(file: File): PdfLook? = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pageCount = renderer.pageCount
                if (pageCount == 0) {
                    PdfLook(0, null, null)
                } else {
                    renderer.openPage(0).use { page ->
                        val width = COVER_WIDTH
                        val height = (width * page.height.toFloat() / page.width.toFloat()).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val ink = hasInk(bitmap)
                        val out = java.io.ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        bitmap.recycle()
                        PdfLook(pageCount, out.toByteArray(), ink)
                    }
                }
            }
        }
    } catch (_: Throwable) {
        null
    }

    /** Whether a rendered page is more than blank paper, sampled so it costs almost nothing. */
    private fun hasInk(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 60).coerceAtLeast(1)
        val stepY = (bitmap.height / 80).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val red = (pixel shr 16) and 0xFF
                val green = (pixel shr 8) and 0xFF
                val blue = pixel and 0xFF
                if (red < 235 || green < 235 || blue < 235) return true
                x += stepX
            }
            y += stepY
        }
        return false
    }

    private companion object {
        const val COVER_WIDTH = 720
        const val HEAD_BYTES = 8
        const val TEXT_SAMPLE_BYTES = 8 * 1024
        const val MAX_IMPORT_BYTES = 250L * 1024 * 1024

        /** 60 MB: above this a file is not copied for metadata at all. */
        const val MAX_INSPECT_BYTES = 60L * 1024 * 1024
    }
}

/** Stores extracted cover images in app storage, one file per book. */
class CoverStore(private val context: Context) {

    private fun dir(): File = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }

    fun save(bookId: Long, bytes: ByteArray, mime: String?): String? = try {
        val extension = when (mime) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> "jpg"
        }
        val file = File(dir(), "cover-$bookId.$extension")
        file.writeBytes(bytes)
        file.absolutePath
    } catch (_: Throwable) {
        null
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
