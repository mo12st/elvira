package com.paperink.core.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Finds the books already on the phone without asking for a folder.
 *
 * It asks the phone's own index of files, not the file system, so no folder has to be picked.
 * From Android 11 that index needs the "all files" access; a file inside another app's private
 * folder stays invisible either way, and that is the one limit worth stating plainly.
 */
class MediaStoreScanner(private val context: Context) {

    /**
     * Whether the phone's file index can be read right now.
     *
     * From Android 11 the index of documents is only readable with "all files" access, which the
     * system grants on its own screen; before that it is the one storage permission. Either way
     * the answer is checked, never assumed.
     */
    fun canRead(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }

    suspend fun scan(onProgress: (Int) -> Unit = {}): ScanReport = withContext(Dispatchers.IO) {
        if (!canRead()) {
            return@withContext ScanReport(
                foldersUnreadable = 1,
                filesSeen = 0,
            )
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
        )
        val selection = "(${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.MIME_TYPE} IN (?, ?))"
        val args = arrayOf("%.pdf", "%.epub", "%.txt", "application/pdf", "application/epub+zip")

        val found = mutableListOf<LocalFile>()
        var seen = 0
        var skipped = 0
        val skippedNames = LinkedHashSet<String>()
        val cursor = try {
            context.contentResolver.query(collection, projection, selection, args, null)
        } catch (e: SecurityException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return@withContext ScanReport(foldersUnreadable = 1)

        cursor.use { c ->
            val idIndex = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
            val nameIndex = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val sizeIndex = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
            val modifiedIndex = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
            if (idIndex < 0 || nameIndex < 0) return@withContext ScanReport(foldersUnreadable = 1)
            while (c.moveToNext()) {
                val name = c.getString(nameIndex) ?: continue
                seen++
                if (!LocalBookFinder.isBookFile(name)) {
                    skipped++
                    if (skippedNames.size < 3) skippedNames += name
                    continue
                }
                val id = c.getLong(idIndex)
                found += LocalFile(
                    uri = ContentUris.withAppendedId(collection, id).toString(),
                    displayName = name,
                    sizeBytes = if (sizeIndex >= 0 && !c.isNull(sizeIndex)) c.getLong(sizeIndex) else null,
                    lastModified = if (modifiedIndex >= 0 && !c.isNull(modifiedIndex)) {
                        c.getLong(modifiedIndex) * 1000L
                    } else {
                        null
                    },
                )
                onProgress(found.size)
            }
        }
        ScanReport(
            files = found,
            foldersRead = 1,
            filesSeen = seen,
            skippedUnsupported = skipped,
            skippedNames = skippedNames.toList(),
        )
    }
}
