package com.paperink.feature.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class CollectionsViewModel(
    books: BookRepository,
    collections: CollectionRepository,
) : ViewModel() {

    val state: StateFlow<CollectionsState> = combine(
        collections.observeCollections(),
        books.observeBooks(),
    ) { allCollections, allBooks ->
        CollectionsState(isLoading = false, collections = allCollections, totalBooks = allBooks.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionsState())
}
