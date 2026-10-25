package com.emutoolbox.sources

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SourceFieldError { INVALID_URL, DUPLICATE }

data class AddSourceUiState(
    val name: String = "",
    val source: String = "",
    val sourceError: SourceFieldError? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
) {
    val canAccept: Boolean get() = name.isNotBlank() && source.isNotBlank() && !isSaving && !isSaved
}

/** Form input lives in [SavedStateHandle] so it survives rotation and process death. */
@HiltViewModel
class AddSourceViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: SourceRepository,
) : ViewModel() {
    private val progress = MutableStateFlow(Progress.EDITING)

    val uiState: StateFlow<AddSourceUiState> = combine(
        savedStateHandle.getStateFlow(KEY_NAME, ""),
        savedStateHandle.getStateFlow(KEY_SOURCE, ""),
        savedStateHandle.getStateFlow<String?>(KEY_ERROR, null),
        progress,
    ) { name, source, error, progress ->
        AddSourceUiState(
            name = name,
            source = source,
            sourceError = error?.let(SourceFieldError::valueOf),
            isSaving = progress == Progress.SAVING,
            isSaved = progress == Progress.SAVED,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, currentState())

    fun onNameChange(value: String) {
        savedStateHandle[KEY_NAME] = value
    }

    fun onSourceChange(value: String) {
        savedStateHandle[KEY_SOURCE] = value
        savedStateHandle[KEY_ERROR] = null
    }

    fun accept() {
        val state = currentState()
        if (!state.canAccept || progress.value != Progress.EDITING) return
        progress.value = Progress.SAVING
        viewModelScope.launch {
            val result = repository.add(state.name, state.source)
            savedStateHandle[KEY_ERROR] = when (result) {
                AddSourceResult.InvalidUrl -> SourceFieldError.INVALID_URL.name
                AddSourceResult.Duplicate -> SourceFieldError.DUPLICATE.name
                else -> null
            }
            progress.value = if (result is AddSourceResult.Added) Progress.SAVED else Progress.EDITING
        }
    }

    private fun currentState() = AddSourceUiState(
        name = savedStateHandle[KEY_NAME] ?: "",
        source = savedStateHandle[KEY_SOURCE] ?: "",
        sourceError = savedStateHandle.get<String>(KEY_ERROR)?.let(SourceFieldError::valueOf),
        isSaving = progress.value == Progress.SAVING,
        isSaved = progress.value == Progress.SAVED,
    )

    private enum class Progress { EDITING, SAVING, SAVED }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_SOURCE = "source"
        const val KEY_ERROR = "sourceError"
    }
}
