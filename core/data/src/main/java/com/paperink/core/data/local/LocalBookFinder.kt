package com.paperink.core.data.local

import java.net.URLDecoder

/**
 * One file on the device that could become a book. The URI is what the app keeps; nothing
 * is copied out of the folder the person picked.
 */
data class LocalFile(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long?,
    val lastModified: Long?,
)

/** One entry inside a folder the person granted access to. */
data class TreeEntry(
    val documentId: String,
    val uri: String,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val lastModified: Long?,
    val isDirectory: Boolean,
)

/**
 * Lists the children of one folder, and names the folder itself. It is an interface so the
 * walk in [LocalBookFinder] can be tested without Android: [SafTreeWalker] is the real one.
 *
 * `children` returns null when the provider refused to list the folder, which is not the same
 * as an empty folder: one means the folder cannot be read, the other means it holds nothing.
 * A withdrawn grant throws [SecurityException] rather than returning null, because that one
 * needs the person to pick the folder again.
 */
interface TreeWalker {
    suspend fun children(treeUri: String, documentId: String?): List<TreeEntry>?

    suspend fun rootName(treeUri: String): String?
}

/**
 * What one walk over a folder saw. Every number here is shown to the person afterwards, so a
 * scan that finds nothing says why instead of going quiet.
 */
data class ScanReport(
    val files: List<LocalFile> = emptyList(),
    val foldersRead: Int = 0,
    val foldersUnreadable: Int = 0,
    val filesSeen: Int = 0,
    val skippedUnsupported: Int = 0,
    val skippedNames: List<String> = emptyList(),
    val hiddenFoldersSkipped: Int = 0,
    val foldersTooDeep: Int = 0,
) {
    val found: Int get() = files.size

    /** Not one file in the folder, so the folder itself is the wrong one. */
    val folderHeldNothing: Boolean get() = filesSeen == 0 && foldersUnreadable == 0

    /** The provider returned nothing for the folder the person picked. */
    val nothingCouldBeRead: Boolean get() = filesSeen == 0 && foldersRead == 0 && foldersUnreadable > 0
}

/**
 * Walks a folder the person picked once, and returns every EPUB, PDF and TXT inside it,
 * subfolders included, with a count of everything it passed over. Nothing is copied and
 * nothing leaves the phone.
 *
 * Depth is capped so a pathological tree cannot walk forever, hidden folders are skipped
 * because `.thumbnails` and `.trashed` are noise, and a document that a provider lists twice
 * is returned once.
 */
class LocalBookFinder(private val walker: TreeWalker) {

    suspend fun find(
        treeUri: String,
        maxDepth: Int = MAX_DEPTH,
        onFound: (Int) -> Unit = {},
    ): ScanReport {
        val found = mutableListOf<LocalFile>()
        val seen = mutableSetOf<String>()
        val skippedNames = LinkedHashSet<String>()
        val queue = ArrayDeque<Pair<String?, Int>>()
        queue.addLast(null to 0)
        var foldersRead = 0
        var foldersUnreadable = 0
        var filesSeen = 0
        var skipped = 0
        var hiddenSkipped = 0
        var tooDeep = 0
        while (queue.isNotEmpty()) {
            val (documentId, depth) = queue.removeFirst()
            val entries = try {
                walker.children(treeUri, documentId)
            } catch (e: SecurityException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (entries == null) {
                foldersUnreadable++
                continue
            }
            foldersRead++
            for (entry in entries) {
                if (!seen.add(entry.documentId)) continue
                if (entry.isDirectory) {
                    when {
                        entry.displayName.startsWith(".") -> hiddenSkipped++
                        depth + 1 > maxDepth -> tooDeep++
                        else -> queue.addLast(entry.documentId to depth + 1)
                    }
                    continue
                }
                filesSeen++
                if (!isBookFile(entry.displayName)) {
                    skipped++
                    if (skippedNames.size < SKIPPED_NAMES_KEPT) skippedNames += entry.displayName
                    continue
                }
                found += LocalFile(
                    uri = entry.uri,
                    displayName = entry.displayName,
                    sizeBytes = entry.sizeBytes,
                    lastModified = entry.lastModified,
                )
                onFound(found.size)
            }
        }
        return ScanReport(
            files = found,
            foldersRead = foldersRead,
            foldersUnreadable = foldersUnreadable,
            filesSeen = filesSeen,
            skippedUnsupported = skipped,
            skippedNames = skippedNames.toList(),
            hiddenFoldersSkipped = hiddenSkipped,
            foldersTooDeep = tooDeep,
        )
    }

    /** The folder's own name, for the row that says which folder Elvira is looking in. */
    suspend fun folderName(treeUri: String): String? = walker.rootName(treeUri)

    companion object {
        const val MAX_DEPTH = 6
        private const val SKIPPED_NAMES_KEPT = 3

        val BOOK_EXTENSIONS = setOf("epub", "pdf", "txt")

        fun isBookFile(displayName: String): Boolean =
            displayName.substringAfterLast('.', "").lowercase() in BOOK_EXTENSIONS
    }
}

/**
 * The part of a document URI that names the same file whichever route reached it: the
 * picker hands back `.../document/primary%3ADownload%2Falice.epub` and a folder scan hands
 * back the same document id under its tree. Comparing this key is what keeps a book off the
 * shelf twice.
 */
object DocumentKeys {
    fun of(uriString: String): String {
        val withoutQuery = uriString.substringBefore('?')
        val last = withoutQuery.substringAfterLast('/')
        val decoded = try {
            URLDecoder.decode(last, "UTF-8")
        } catch (_: Exception) {
            last
        }
        return decoded.trim().lowercase()
    }
}
