package com.paperink.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.prefs.AppPreferences
import com.paperink.core.data.prefs.PreferencesRepository
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import com.paperink.core.model.Book
import com.paperink.core.model.ReadingStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalTime

class HomeViewModel(
    books: BookRepository,
    collections: CollectionRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {

    val state: StateFlow<HomeState> = combine(
        books.observeBooks(),
        collections.observeCollections(),
        preferences.preferences,
    ) { allBooks, allCollections, prefs ->
        build(allBooks, allCollections, prefs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    private fun build(
        allBooks: List<Book>,
        allCollections: List<com.paperink.core.model.Collection>,
        prefs: AppPreferences,
    ): HomeState {
        val reading = allBooks
            .filter { it.status == ReadingStatus.READING }
            .maxByOrNull { it.updatedAt }

        val recentlyAdded = allBooks.sortedByDescending { it.addedAt }.take(8)

        val favorites = allBooks.filter { it.favorite }.sortedByDescending { it.updatedAt }.take(8)

        val finished = allBooks
            .filter { it.status == ReadingStatus.FINISHED }
            .sortedByDescending { it.finishDate ?: it.updatedAt }
            .take(8)

        return HomeState(
            isLoading = false,
            greeting = greetingFor(LocalTime.now().hour),
            todayMillis = System.currentTimeMillis(),
            currentlyReading = reading,
            recentlyAdded = recentlyAdded,
            favorites = favorites,
            recentlyFinished = finished,
            collections = allCollections,
            totalBooks = allBooks.size,
            isDark = prefs.themeMode == "dark",
        )
    }

    private fun greetingFor(hour: Int): Greeting = when (hour) {
        in 5..11 -> Greeting.MORNING
        in 12..16 -> Greeting.AFTERNOON
        in 17..22 -> Greeting.EVENING
        else -> Greeting.NIGHT
    }
}
