package com.paperink.feature.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import com.paperink.core.data.repo.LibraryImporter
import com.paperink.core.model.ReadingStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class Draft(
    val editingReview: Boolean = false,
    val reviewDraft: String = "",
    val tagsDraft: String = "",
    val ratingDraft: Int? = null,
    val confirmDelete: Boolean = false,
    val collectionPickerOpen: Boolean = false,
    val deleted: Boolean = false,
)

class BookDetailsViewModel(
    private val books: BookRepository,
    private val collections: CollectionRepository,
    private val importer: LibraryImporter,
    private val bookId: Long,
) : ViewModel() {

    private val draft = MutableStateFlow(Draft())

    val state: StateFlow<BookDetailsState> = combine(
        books.observeBook(bookId),
        collections.observeCollections(),
        collections.observeCollectionIdsForBook(bookId),
        draft,
    ) { book, allCollections, ids, local ->
        BookDetailsState(
            isLoading = false,
            book = book,
            collectionsWithBook = allCollections.filter { ids.contains(it.id) },
            allCollections = allCollections,
            editingReview = local.editingReview,
            reviewDraft = local.reviewDraft,
            tagsDraft = local.tagsDraft,
            ratingDraft = local.ratingDraft,
            confirmDelete = local.confirmDelete,
            collectionPickerOpen = local.collectionPickerOpen,
            deleted = local.deleted,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookDetailsState())

    /** Re-reads the book's file and fills in anything the record is still missing. */
    fun rescan() {
        viewModelScope.launch { importer.rescan(bookId) }
    }

    fun setRating(tenths: Int?) {
        viewModelScope.launch { books.setRating(bookId, tenths) }
    }

    fun toggleFavorite() {
        val book = state.value.book ?: return
        viewModelScope.launch { books.setFavorite(bookId, !book.favorite) }
    }

    fun setStatus(status: ReadingStatus) {
        viewModelScope.launch { books.setStatus(bookId, status) }
    }

    fun startReview() {
        val book = state.value.book ?: return
        draft.update {
            it.copy(
                editingReview = true,
                reviewDraft = book.review,
                tagsDraft = book.tags.joinToString(", "),
                ratingDraft = book.ratingTenths,
            )
        }
    }

    fun setReviewDraft(value: String) = draft.update { it.copy(reviewDraft = value) }

    fun setTagsDraft(value: String) = draft.update { it.copy(tagsDraft = value) }

    fun setRatingDraft(tenths: Int?) = draft.update { it.copy(ratingDraft = tenths) }

    fun cancelReview() = draft.update { it.copy(editingReview = false) }

    fun saveReview() {
        val local = draft.value
        val tags = local.tagsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            books.save(
                (state.value.book ?: return@launch).copy(
                    review = local.reviewDraft.trim(),
                    tags = tags,
                    ratingTenths = local.ratingDraft,
                ),
            )
            draft.update { it.copy(editingReview = false) }
        }
    }

    fun toggleCollectionPicker() = draft.update { it.copy(collectionPickerOpen = !it.collectionPickerOpen) }

    fun addToCollection(collectionId: Long) {
        viewModelScope.launch {
            collections.addBooks(collectionId, listOf(bookId))
            draft.update { it.copy(collectionPickerOpen = false) }
        }
    }

    fun removeFromCollection(collectionId: Long) {
        viewModelScope.launch { collections.removeBooks(collectionId, listOf(bookId)) }
    }

    fun requestDelete() = draft.update { it.copy(confirmDelete = true) }

    fun cancelDelete() = draft.update { it.copy(confirmDelete = false) }

    fun confirmDelete() {
        viewModelScope.launch {
            collections.removeBooksFromAll(listOf(bookId))
            books.delete(listOf(bookId))
            draft.update { it.copy(deleted = true, confirmDelete = false) }
        }
    }
}
