package com.paperink.feature.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.repo.CollectionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CollectionEditorViewModel(
    private val collections: CollectionRepository,
    private val collectionId: Long,
) : ViewModel() {

    private var createdAt: Long = 0L

    private val _state = MutableStateFlow(
        CollectionEditorState(isNew = collectionId == 0L, isLoading = collectionId != 0L),
    )
    val state: StateFlow<CollectionEditorState> = _state

    init {
        if (collectionId != 0L) {
            viewModelScope.launch {
                val found = collections.observeCollection(collectionId).first()
                if (found == null) {
                    _state.update { it.copy(isLoading = false, finished = true) }
                } else {
                    createdAt = found.createdAt
                    _state.update {
                        it.copy(
                            isLoading = false,
                            name = found.name,
                            description = found.description,
                            colorHex = found.colorHex,
                        )
                    }
                }
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, nameError = false) }
    fun setDescription(value: String) = _state.update { it.copy(description = value) }
    fun setColor(value: String) = _state.update { it.copy(colorHex = value) }

    fun save() {
        val current = _state.value
        if (current.name.isBlank()) {
            _state.update { it.copy(nameError = true) }
            return
        }
        viewModelScope.launch {
            if (collectionId == 0L) {
                collections.create(current.name, current.description, current.colorHex)
            } else {
                collections.update(
                    com.paperink.core.model.Collection(
                        id = collectionId,
                        name = current.name,
                        description = current.description,
                        colorHex = current.colorHex,
                        createdAt = createdAt,
                    ),
                )
            }
            _state.update { it.copy(finished = true) }
        }
    }
}
