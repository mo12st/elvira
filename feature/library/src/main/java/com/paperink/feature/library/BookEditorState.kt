package com.paperink.feature.library

import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus

data class BookEditorState(
    val isNew: Boolean = true,
    val isLoading: Boolean = true,
    val title: String = "",
    val author: String = "",
    val genre: String = "",
    val publisher: String = "",
    val year: String = "",
    val pages: String = "",
    val language: String = "",
    val isbn: String = "",
    val format: BookFormat? = null,
    val description: String = "",
    val tags: String = "",
    val status: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val titleError: Boolean = false,
    val duplicateWarning: Boolean = false,
    val finished: Boolean = false,
)
