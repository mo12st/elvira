package com.paperink.feature.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class Local(
    val pickerOpen: Boolean = false,
    val picks: Set<Long> = emptySet(),
    val selection: Set<Long> = emptySet(),
    val confirmDeleteCollection: Boolean = false,
    val deleted: Boolean = false,
)

class CollectionDetailViewModel(
    private val books: BookRepository,
    private val collections: CollectionRepository,
    private val collectionId: Long,
) : ViewModel() {

    private val local = MutableStateFlow(Local())

    val state: StateFlow<CollectionDetailState> = combine(
        collections.observeCollection(collectionId),
        collections.observeBookIds(collectionId),
        books.observeBooks(),
        local,
    ) { collection, bookIds, allBooks, ui ->
        val inCollection = bookIds.mapNotNull { id -> allBooks.firstOrNull { it.id == id } }
        CollectionDetailState(
            isLoading = false,
            collection = collection,
            books = inCollection,
            availableBooks = allBooks.filter { it.id !in bookIds },
            pickerOpen = ui.pickerOpen,
            picks = ui.picks,
            selection = ui.selection,
            confirmDeleteCollection = ui.confirmDeleteCollection,
            deleted = ui.deleted,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionDetailState())

    fun togglePicker() = local.update { it.copy(pickerOpen = !it.pickerOpen, picks = emptySet()) }

    fun togglePick(bookId: Long) = local.update {
        val next = if (it.picks.contains(bookId)) it.picks - bookId else it.picks + bookId
        it.copy(picks = next)
    }

    fun addPicks() {
        val ids = local.value.picks.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            collections.addBooks(collectionId, ids)
            local.update { it.copy(pickerOpen = false, picks = emptySet()) }
        }
    }

    fun toggleSelection(bookId: Long) = local.update {
        val next = if (it.selection.contains(bookId)) it.selection - bookId else it.selection + bookId
        it.copy(selection = next)
    }

    fun clearSelection() = local.update { it.copy(selection = emptySet()) }

    fun removeSelected() {
        val ids = local.value.selection.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            collections.removeBooks(collectionId, ids)
            local.update { it.copy(selection = emptySet()) }
        }
    }

    fun requestDeleteCollection() = local.update { it.copy(confirmDeleteCollection = true) }

    fun cancelDeleteCollection() = local.update { it.copy(confirmDeleteCollection = false) }

    fun deleteCollection() {
        viewModelScope.launch {
            collections.delete(collectionId)
            local.update { it.copy(deleted = true, confirmDeleteCollection = false) }
        }
    }
}
