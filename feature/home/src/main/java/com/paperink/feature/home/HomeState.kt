package com.paperink.feature.home

import com.paperink.core.model.Book
import com.paperink.core.model.Collection

enum class Greeting { MORNING, AFTERNOON, EVENING, NIGHT }

data class HomeState(
    val isLoading: Boolean = true,
    val greeting: Greeting = Greeting.EVENING,
    val todayMillis: Long = 0L,
    val currentlyReading: Book? = null,
    val recentlyAdded: List<Book> = emptyList(),
    val favorites: List<Book> = emptyList(),
    val recentlyFinished: List<Book> = emptyList(),
    val collections: List<Collection> = emptyList(),
    val totalBooks: Int = 0,
    val isDark: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && totalBooks == 0
}
