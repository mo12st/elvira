package com.paperink.feature.collections

import com.paperink.core.model.Book
import com.paperink.core.model.Collection

data class CollectionsState(
    val isLoading: Boolean = true,
    val collections: List<Collection> = emptyList(),
    val totalBooks: Int = 0,
)

data class CollectionDetailState(
    val isLoading: Boolean = true,
    val collection: Collection? = null,
    val books: List<Book> = emptyList(),
    val availableBooks: List<Book> = emptyList(),
    val pickerOpen: Boolean = false,
    val picks: Set<Long> = emptySet(),
    val selection: Set<Long> = emptySet(),
    val confirmDeleteCollection: Boolean = false,
    val deleted: Boolean = false,
)

data class CollectionEditorState(
    val isNew: Boolean = true,
    val isLoading: Boolean = true,
    val name: String = "",
    val description: String = "",
    val colorHex: String = "#B46F50",
    val nameError: Boolean = false,
    val finished: Boolean = false,
)

val CollectionColors = listOf(
    "#B46F50",
    "#4C5A4B",
    "#3D4C5A",
    "#6B6552",
    "#6A3D4A",
    "#8C8A72",
)
