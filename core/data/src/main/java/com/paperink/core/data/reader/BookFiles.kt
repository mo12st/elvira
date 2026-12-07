package com.paperink.core.data.reader

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Copy on first open, as docs/reader-decision.md decides: the book is copied into app storage
 * once, off the main thread, and read from the copy after that. The copy is written under a
 * temporary name and renamed, so a copy that dies half way never looks like a book.
 */
class BookFiles(private val context: Context) {

    private val dir get() = File(context.filesDir, "books").apply { mkdirs() }

    /** The local copy for a book, copying it first when it is not there yet. Null if unreadable. */
    suspend fun ensureLocal(bookId: Long, uri: Uri, extension: String, existing: String?): File? =
        withContext(Dispatchers.IO) {
            existing?.let { File(it) }?.takeIf { it.isFile && it.length() > 0 }?.let { return@withContext it }
            val target = File(dir, "$bookId.${extension.ifBlank { "bin" }}")
            val temp = File(dir, "$bookId.part")
            try {
                val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
                input.use { i -> temp.outputStream().use { o -> i.copyTo(o) } }
                if (temp.length() == 0L) {
                    temp.delete()
                    return@withContext null
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.delete()
                    return@withContext null
                }
                target
            } catch (_: Throwable) {
                temp.delete()
                null
            }
        }

    fun readText(file: File): String = TextDecoder.decode(file.readBytes())
}
