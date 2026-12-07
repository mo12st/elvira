package com.paperink.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.model.Book
import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BookEditorViewModel(
    private val books: BookRepository,
    private val bookId: Long,
) : ViewModel() {

    private var original: Book? = null

    private val _state = MutableStateFlow(BookEditorState(isNew = bookId == 0L, isLoading = bookId != 0L))
    val state: StateFlow<BookEditorState> = _state

    init {
        if (bookId != 0L) {
            viewModelScope.launch {
                val book = books.getBook(bookId)
                original = book
                if (book == null) {
                    _state.update { it.copy(isLoading = false, finished = true) }
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            title = book.title,
                            author = book.author,
                            genre = book.genre,
                            publisher = book.publisher,
                            year = book.publishedYear?.toString() ?: "",
                            pages = book.pageCount?.toString() ?: "",
                            language = book.language,
                            isbn = book.isbn,
                            format = book.format,
                            description = book.description,
                            tags = book.tags.joinToString(", "),
                            status = book.status,
                        )
                    }
                }
            }
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value, titleError = false) }
    fun setAuthor(value: String) = _state.update { it.copy(author = value) }
    fun setGenre(value: String) = _state.update { it.copy(genre = value) }
    fun setPublisher(value: String) = _state.update { it.copy(publisher = value) }
    fun setYear(value: String) = _state.update { it.copy(year = value.filter { ch -> ch.isDigit() }.take(4)) }
    fun setPages(value: String) = _state.update { it.copy(pages = value.filter { ch -> ch.isDigit() }.take(5)) }
    fun setLanguage(value: String) = _state.update { it.copy(language = value) }
    fun setIsbn(value: String) = _state.update { it.copy(isbn = value) }
    fun setFormat(value: BookFormat?) = _state.update { it.copy(format = if (it.format == value) null else value) }
    fun setDescription(value: String) = _state.update { it.copy(description = value) }
    fun setTags(value: String) = _state.update { it.copy(tags = value) }
    fun setStatus(value: ReadingStatus) = _state.update { it.copy(status = value) }

    fun save(confirmDuplicate: Boolean = false) {
        val current = _state.value
        if (current.title.isBlank()) {
            _state.update { it.copy(titleError = true) }
            return
        }
        viewModelScope.launch {
            val duplicate = books.isDuplicate(current.title, current.author, excludeId = bookId)
            if (duplicate && !confirmDuplicate && !current.duplicateWarning) {
                _state.update { it.copy(duplicateWarning = true) }
                return@launch
            }
            val base = original ?: Book(title = current.title)
            books.save(
                base.copy(
                    title = current.title.trim(),
                    author = current.author.trim(),
                    genre = current.genre.trim(),
                    publisher = current.publisher.trim(),
                    publishedYear = current.year.toIntOrNull(),
                    pageCount = current.pages.toIntOrNull(),
                    language = current.language.trim(),
                    isbn = current.isbn.trim(),
                    format = current.format,
                    description = current.description.trim(),
                    tags = current.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    status = current.status,
                ),
            )
            _state.update { it.copy(finished = true) }
        }
    }
}
