package com.paperink.feature.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.local.LocalBookFinder
import com.paperink.core.data.local.MediaStoreScanner
import com.paperink.core.data.prefs.PreferencesRepository
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import com.paperink.core.data.repo.ImportResult
import com.paperink.core.data.repo.LibraryImporter
import com.paperink.core.model.Book
import com.paperink.core.model.BookClass
import com.paperink.core.model.ReadingStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class LocalUi(
    val query: String = "",
    val searchOpen: Boolean = false,
    val filter: ReadingStatus? = null,
    val scope: LibraryScope = LibraryScope.READABLE,
    val selection: Set<Long> = emptySet(),
    val panel: LibraryPanel = LibraryPanel.NONE,
    val menu: LibraryMenu = LibraryMenu.NONE,
    val importMessage: ImportMessage? = null,
    val importProgress: ImportProgress? = null,
    val importCount: Int = 0,
    val duplicateCount: Int = 0,
    val scanning: Boolean = false,
    val scanFound: Int = 0,
    val scanMessage: ScanMessage? = null,
)

class LibraryViewModel(
    private val books: BookRepository,
    private val collections: CollectionRepository,
    private val preferences: PreferencesRepository,
    private val importer: LibraryImporter,
    private val finder: LocalBookFinder,
    private val phoneScanner: MediaStoreScanner,
    private val scanRequest: MutableStateFlow<Boolean> = MutableStateFlow(false),
) : ViewModel() {

    init {
        viewModelScope.launch {
            scanRequest.collect { wanted ->
                if (!wanted) return@collect
                scanRequest.value = false
                scanSavedFolder()
            }
        }
    }

    private val local = MutableStateFlow(LocalUi())

    val state: StateFlow<LibraryState> = combine(
        books.observeBooks(),
        collections.observeCollections(),
        preferences.preferences,
        local,
    ) { allBooks, allCollections, prefs, ui ->
        val view = LibraryView.from(prefs.libraryView)
        val sort = LibrarySort.from(prefs.librarySort)
        LibraryState(
            isLoading = false,
            books = applySort(applyFilters(allBooks, ui.query, ui.filter, ui.scope), sort),
            totalCount = allBooks.size,
            missingMetadata = allBooks.count { it.fileUri != null && it.metadataSource.isNullOrBlank() },
            query = ui.query,
            searchOpen = ui.searchOpen,
            filter = ui.filter,
            scope = ui.scope,
            junkCount = allBooks.count { it.bookClass == BookClass.JUNK },
            scanCount = allBooks.count { it.bookClass == BookClass.SCAN },
            sort = sort,
            view = view,
            selection = ui.selection.intersect(allBooks.map { it.id }.toSet()),
            collections = allCollections,
            panel = ui.panel,
            menu = ui.menu,
            importMessage = ui.importMessage,
            importProgress = ui.importProgress,
            folder = prefs.bookFolderUri?.let { uri ->
                BookFolder(uri = uri, name = prefs.bookFolderName.orEmpty())
            },
            scanning = ui.scanning,
            scanFound = ui.scanFound,
            scanMessage = ui.scanMessage,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    private fun applyFilters(
        books: List<Book>,
        query: String,
        filter: ReadingStatus?,
        scope: LibraryScope,
    ): List<Book> {
        val trimmed = query.trim()
        return books.filter { book ->
            val matchesScope = when (scope) {
                LibraryScope.READABLE -> book.bookClass != BookClass.JUNK
                LibraryScope.SCANS -> book.bookClass == BookClass.SCAN
                LibraryScope.JUNK -> book.bookClass == BookClass.JUNK
            }
            val matchesStatus = filter == null || book.status == filter
            val matchesQuery = trimmed.isEmpty() ||
                book.title.contains(trimmed, ignoreCase = true) ||
                book.author.contains(trimmed, ignoreCase = true)
            matchesScope && matchesStatus && matchesQuery
        }
    }

    private fun applySort(books: List<Book>, sort: LibrarySort): List<Book> = when (sort) {
        LibrarySort.RECENT -> books.sortedByDescending { it.updatedAt }
        LibrarySort.TITLE -> books.sortedBy { it.title.lowercase() }
        LibrarySort.AUTHOR -> books.sortedBy { it.author.lowercase().ifBlank { "\uFFFF" } }
        LibrarySort.RATING -> books.sortedWith(
            compareByDescending<Book> { it.ratingTenths ?: -1 }.thenBy { it.title.lowercase() },
        )
        LibrarySort.YEAR -> books.sortedWith(
            compareByDescending<Book> { it.publishedYear ?: -1 }.thenBy { it.title.lowercase() },
        )
    }

    fun setQuery(value: String) = local.update { it.copy(query = value) }

    fun toggleSearch() = local.update { it.copy(searchOpen = !it.searchOpen, query = if (it.searchOpen) "" else it.query) }

    fun setFilter(value: ReadingStatus?) = local.update { it.copy(filter = value) }

    /**
     * One tap chooses both what the shelf is filtered by and which part of the library it shows:
     * a status is always about readable books, and the scan and junk chips clear the status so
     * they mean what they say.
     */
    fun setFilter(value: ReadingStatus?, scope: LibraryScope) =
        local.update { it.copy(filter = value, scope = scope) }

    fun setSort(value: LibrarySort) {
        viewModelScope.launch { preferences.setLibrarySort(value.storage) }
        local.update { it.copy(menu = LibraryMenu.NONE) }
    }

    fun setView(value: LibraryView) {
        viewModelScope.launch { preferences.setLibraryView(value.storage) }
        local.update { it.copy(menu = LibraryMenu.NONE) }
    }

    fun openMenu(menu: LibraryMenu) = local.update {
        it.copy(menu = if (it.menu == menu) LibraryMenu.NONE else menu)
    }

    fun toggleSelection(id: Long) = local.update { ui ->
        val next = if (ui.selection.contains(id)) ui.selection - id else ui.selection + id
        ui.copy(selection = next, panel = if (next.isEmpty()) LibraryPanel.NONE else ui.panel)
    }

    fun clearSelection() = local.update { it.copy(selection = emptySet(), panel = LibraryPanel.NONE) }

    fun openPanel(panel: LibraryPanel) = local.update {
        it.copy(panel = if (it.panel == panel) LibraryPanel.NONE else panel)
    }

    fun closePanel() = local.update { it.copy(panel = LibraryPanel.NONE) }

    fun applyStatus(status: ReadingStatus) {
        val ids = local.value.selection.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { books.setStatus(it, status) }
            local.update { it.copy(selection = emptySet(), panel = LibraryPanel.NONE) }
        }
    }

    fun addSelectionToCollection(collectionId: Long) {
        val ids = local.value.selection.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            collections.addBooks(collectionId, ids)
            local.update { it.copy(selection = emptySet(), panel = LibraryPanel.NONE) }
        }
    }

    fun deleteSelection() {
        val ids = local.value.selection.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            collections.removeBooksFromAll(ids)
            books.delete(ids)
            local.update { it.copy(selection = emptySet(), panel = LibraryPanel.NONE) }
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val result = importer.import(uris) { index, total, fileName ->
                local.update { it.copy(importProgress = ImportProgress(index, total, fileName)) }
            }
            local.update {
                it.copy(importProgress = null, importMessage = ImportMessage(result.added, result.duplicates))
            }
        }
    }

    /**
     * The person granted a folder. It is remembered, and looked through straight away, so
     * they pick a folder once and never pick a file again.
     */
    fun chooseFolder(treeUri: Uri) {
        viewModelScope.launch {
            val name = runCatching { finder.folderName(treeUri.toString()) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: treeUri.lastPathSegment.orEmpty()
            preferences.setBookFolder(treeUri.toString(), name)
            scan(treeUri.toString())
        }
    }

    /** Looks through the folder already granted, without asking for it again. */
    fun scanSavedFolder() {
        viewModelScope.launch {
            val saved = preferences.current().bookFolderUri ?: return@launch
            scan(saved)
        }
    }

    private suspend fun scan(treeUri: String) {
        local.update { it.copy(scanning = true, scanFound = 0, importMessage = null, scanMessage = null) }
        val folderName = preferences.current().bookFolderName?.takeIf { it.isNotBlank() }
            ?: treeUri.substringAfterLast(':')
        try {
            val report = finder.find(treeUri) { count -> local.update { it.copy(scanFound = count) } }
            val result = if (report.files.isEmpty()) {
                ImportResult(added = 0, duplicates = 0)
            } else {
                importer.importFound(report.files) { index, total, fileName ->
                    local.update { it.copy(importProgress = ImportProgress(index, total, fileName)) }
                }
            }
            local.update {
                it.copy(
                    scanMessage = ScanMessage(
                        folder = folderName,
                        found = report.found,
                        added = result.added,
                        duplicates = result.duplicates,
                        seen = report.filesSeen,
                        skipped = report.skippedUnsupported,
                        skippedNames = report.skippedNames,
                        unreadableFolders = report.foldersUnreadable,
                        hiddenFolders = report.hiddenFoldersSkipped,
                        tooDeepFolders = report.foldersTooDeep,
                        heldNothing = report.folderHeldNothing,
                        nothingCouldBeRead = report.nothingCouldBeRead,
                    ),
                )
            }
        } catch (_: SecurityException) {
            // The grant can be withdrawn, or the folder can be deleted, between visits.
            local.update { it.copy(scanMessage = unreadableMessage(folderName)) }
        } catch (_: IllegalArgumentException) {
            local.update { it.copy(scanMessage = unreadableMessage(folderName)) }
        } finally {
            local.update { it.copy(scanning = false, importProgress = null) }
        }
    }

    /**
     * Looks through the phone's own file index. This is the first thing a new install does:
     * the books are already on the phone, and nobody should have to point at a folder to see them.
     */
    fun scanPhone() {
        viewModelScope.launch {
            local.update { it.copy(scanning = true, scanFound = 0, scanMessage = null, importMessage = null) }
            try {
                val report = phoneScanner.scan { count -> local.update { it.copy(scanFound = count) } }
                val result = if (report.files.isEmpty()) {
                    ImportResult(added = 0, duplicates = 0)
                } else {
                    importer.importFound(report.files) { index, total, fileName ->
                        local.update { it.copy(importProgress = ImportProgress(index, total, fileName)) }
                    }
                }
                local.update {
                    it.copy(
                        scanMessage = ScanMessage(
                            folder = "",
                            fromPhone = true,
                            found = report.found,
                            added = result.added,
                            duplicates = result.duplicates,
                            seen = report.filesSeen,
                            skipped = report.skippedUnsupported,
                            skippedNames = report.skippedNames,
                            unreadableFolders = report.foldersUnreadable,
                            hiddenFolders = report.hiddenFoldersSkipped,
                            tooDeepFolders = report.foldersTooDeep,
                            heldNothing = report.folderHeldNothing,
                            nothingCouldBeRead = report.nothingCouldBeRead,
                        ),
                    )
                }
            } catch (_: SecurityException) {
                local.update { it.copy(scanMessage = unreadableMessage("")) }
            } finally {
                local.update { it.copy(scanning = false, importProgress = null) }
            }
        }
    }

    /** The folder could not be opened at all, which is not the same as a folder with no books. */
    private fun unreadableMessage(folderName: String) = ScanMessage(
        folder = folderName,
        found = 0,
        added = 0,
        duplicates = 0,
        seen = 0,
        skipped = 0,
        skippedNames = emptyList(),
        unreadableFolders = 1,
        hiddenFolders = 0,
        tooDeepFolders = 0,
        heldNothing = false,
        nothingCouldBeRead = true,
    )

    /** Re-reads every imported file whose record still has no details. */
    fun rescanMissing() {
        viewModelScope.launch {
            val count = importer.rescanAll()
            local.update { it.copy(importMessage = if (count > 0) ImportMessage(count, 0) else null) }
        }
    }

    fun clearMessage() = local.update { it.copy(importMessage = null, scanMessage = null) }
}
