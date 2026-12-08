package com.paperink.feature.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.online.OpenLibrary
import com.paperink.core.data.online.OutsideResult
import com.paperink.core.data.prefs.PreferencesRepository
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import com.paperink.core.data.repo.LibraryImporter
import com.paperink.core.model.ReadingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private val outside: OpenLibrary,
    private val preferences: PreferencesRepository,
    private val bookId: Long,
) : ViewModel() {

    private val draft = MutableStateFlow(Draft())

    /** Where the one look at the catalogue stands; the screen says it in words. */
    private val outsideState = MutableStateFlow<OutsideLookup>(OutsideLookup.Idle)

    /**
     * One look at the public catalogue per open book, and only when the file left a gap.
     *
     * This is the whole of the outside lookup: it happens because he opened this book's
     * information, it asks about this book alone, and what comes back fills only what the file
     * did not say. It is recorded with the page it came from, so the screen can label it as
     * coming from outside rather than passing it off as the file's own words.
     */
    init {
        viewModelScope.launch {
            val book = books.observeBook(bookId).filterNotNull().first()
            if (book.author.isNotBlank() && book.description.isNotBlank()) return@launch
            // The switch is read before anything is sent: when it is off, no request is made at
            // all, and the screen says the lookup was not attempted rather than looking stuck.
            if (!preferences.preferences.first().onlineMetadata) {
                outsideState.value = OutsideLookup.Off
                return@launch
            }
            outsideState.value = OutsideLookup.Looking
            // The request blocks, so it runs off the main thread: on it, Android would refuse the
            // call outright and the lookup would never fill anything.
            val result = withContext(Dispatchers.IO) {
                outside.lookUp(
                    isbn = book.isbn.takeIf { it.isNotBlank() },
                    title = book.title,
                    author = book.author,
                )
            }
            if (result !is OutsideResult.Found) {
                outsideState.value = when (result) {
                    OutsideResult.Nothing -> OutsideLookup.Nothing
                    OutsideResult.Offline -> OutsideLookup.Offline
                    else -> OutsideLookup.Failed
                }
                return@launch
            }
            val found = result.book
            val current = books.getBook(bookId) ?: return@launch
            val authorFromOutside = current.author.isBlank() && !found.author.isNullOrBlank()
            val blurbFromOutside = current.description.isBlank() && !found.blurb.isNullOrBlank()
            if (!authorFromOutside && !blurbFromOutside) {
                outsideState.value = OutsideLookup.Nothing
                return@launch
            }
            books.save(
                current.copy(
                    author = if (authorFromOutside) found.author.orEmpty() else current.author,
                    description = if (blurbFromOutside) found.blurb.orEmpty() else current.description,
                    publishedYear = current.publishedYear ?: found.year,
                    outsideSource = OpenLibrary.SOURCE,
                    outsideUrl = found.url.orEmpty(),
                ),
            )
            outsideState.value = OutsideLookup.Found(found.url.orEmpty())
        }
    }

    val state: StateFlow<BookDetailsState> = combine(
        books.observeBook(bookId),
        collections.observeCollections(),
        collections.observeCollectionIdsForBook(bookId),
        draft,
        outsideState,
    ) { book, allCollections, ids, local, outsideNow ->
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
            outside = outsideNow,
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
