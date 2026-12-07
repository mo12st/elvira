package com.paperink.feature.details

import com.paperink.core.model.Book
import com.paperink.core.model.Collection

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
)
