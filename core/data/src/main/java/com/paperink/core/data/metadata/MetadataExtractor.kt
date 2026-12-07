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

/** Metadata read from one picked file, with a cover ready to be stored. */
data class ExtractedMetadata(
    val metadata: BookMetadata,
    val coverBytes: ByteArray?,
    val coverMime: String?,
)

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
        if (format != "epub" && format != "pdf") {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_FILENAME),
                coverBytes = null,
                coverMime = null,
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
            )
        }
        val temp = File(context.cacheDir, "import-${UUID.randomUUID()}.$format")
        try {
            if (!copyToTemp(uri, temp)) {
                return@withContext ExtractedMetadata(BookMetadata(source = BookMetadata.SOURCE_FILENAME), null, null)
            }
            if (format == "epub") {
                val metadata = epub.read(temp)
                ExtractedMetadata(metadata, metadata.coverBytes, metadata.coverMime)
            } else {
                val metadata = pdf.read(temp)
                val cover = renderFirstPage(temp)
                ExtractedMetadata(metadata, cover, if (cover != null) "image/jpeg" else null)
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

    private fun renderFirstPage(file: File): ByteArray? = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount == 0) {
                    null
                } else {
                    renderer.openPage(0).use { page ->
                        val width = COVER_WIDTH
                        val height = (width * page.height.toFloat() / page.width.toFloat()).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val out = java.io.ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        bitmap.recycle()
                        out.toByteArray()
                    }
                }
            }
        }
    } catch (_: Throwable) {
        null
    }

    private companion object {
        const val COVER_WIDTH = 720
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
