package com.paperink.feature.details

import com.paperink.core.model.Book
import com.paperink.core.model.Collection

/** Where the look at the public catalogue stands, for the one book on this screen. */
sealed interface OutsideLookup {
    /** Nothing was needed: the file said enough. */
    data object Idle : OutsideLookup

    data object Looking : OutsideLookup

    data class Found(val url: String) : OutsideLookup

    data object Nothing : OutsideLookup

    data object Offline : OutsideLookup

    /** Turned off in settings, so nothing was asked. */
    data object Off : OutsideLookup

    data object Failed : OutsideLookup
}

data class BookDetailsState(
    val isLoading: Boolean = true,
    val book: Book? = null,
    val collectionsWithBook: List<Collection> = emptyList(),
    val allCollections: List<Collection> = emptyList(),
    val editingReview: Boolean = false,
    val reviewDraft: String = "",
    val tagsDraft: String = "",
    val ratingDraft: Int? = null,
    val confirmDelete: Boolean = false,
    val collectionPickerOpen: Boolean = false,
    val deleted: Boolean = false,
    val outside: OutsideLookup = OutsideLookup.Idle,
)
