package com.paperink.core.data.local

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads a folder the person granted through the system folder picker
 * (`ACTION_OPEN_DOCUMENT_TREE`). No storage permission is involved: the grant covers exactly
 * that folder and everything under it, it survives a reboot once the app takes the
 * persistable permission, and the app can never see anything outside it.
 *
 * Each folder is one cursor query for its children rather than a `DocumentFile` per child,
 * because `DocumentFile` resolves each entry with its own query and a folder of a few
 * hundred files becomes minutes of work.
 */
class SafTreeWalker(private val context: Context) : TreeWalker {

    /**
     * Null means the provider would not list the folder. An empty list means it listed it and
     * there is nothing inside. A provider that answers nothing without raising is the case
     * that used to look like an empty folder, and it is the reason this returns null at all.
     */
    override suspend fun children(treeUri: String, documentId: String?): List<TreeEntry>? =
        withContext(Dispatchers.IO) {
            val tree = Uri.parse(treeUri)
            val parent = documentId ?: DocumentsContract.getTreeDocumentId(tree)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            val entries = mutableListOf<TreeEntry>()
            val cursor: Cursor = try {
                context.contentResolver.query(childrenUri, projection, null, null, null)
            } catch (e: SecurityException) {
                throw e
            } catch (_: Exception) {
                null
            } ?: return@withContext null
            cursor.use { c ->
                val idIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modifiedIndex = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (idIndex < 0) return@use
                while (c.moveToNext()) {
                    val id = c.getString(idIndex) ?: continue
                    val mime = if (mimeIndex >= 0 && !c.isNull(mimeIndex)) c.getString(mimeIndex) else null
                    entries += TreeEntry(
                        documentId = id,
                        uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(),
                        displayName = if (nameIndex >= 0 && !c.isNull(nameIndex)) c.getString(nameIndex) else "",
                        mimeType = mime,
                        sizeBytes = if (sizeIndex >= 0 && !c.isNull(sizeIndex)) c.getLong(sizeIndex) else null,
                        lastModified = if (modifiedIndex >= 0 && !c.isNull(modifiedIndex)) {
                            c.getLong(modifiedIndex)
                        } else {
                            null
                        },
                        isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                    )
                }
            }
            entries
        }

    /** The folder's own name, for the row that says which folder is being watched. */
    override suspend fun rootName(treeUri: String): String? = withContext(Dispatchers.IO) {
        val tree = Uri.parse(treeUri)
        val document = DocumentsContract.buildDocumentUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree),
        )
        context.contentResolver.query(
            document,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }
}
