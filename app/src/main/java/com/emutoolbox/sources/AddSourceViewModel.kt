package com.emutoolbox.sources

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.shell.AddSource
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
    val isEdit: Boolean = false,
    val isSaving: Boolean = false,
    /** The form is done (saved, or the edited source is gone) and should close. */
    val isSaved: Boolean = false,
) {
    val canAccept: Boolean get() = name.isNotBlank() && source.isNotBlank() && !isSaving && !isSaved
}

/**
 * Adds a source, or edits the one named by [AddSource.sourceId].
 * Form input lives in [SavedStateHandle] so it survives rotation and process death.
 */
@HiltViewModel
class AddSourceViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: SourceRepository,
) : ViewModel() {
    private val sourceId: Long? = savedStateHandle[AddSource.SOURCE_ID]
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
            isEdit = sourceId != null,
            isSaving = progress == Progress.SAVING,
            isSaved = progress == Progress.SAVED,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, currentState())

    init {
        if (sourceId != null && savedStateHandle.get<Boolean>(KEY_PREFILLED) != true) prefill(sourceId)
    }

    /** Fills the form with the saved source once; after that the user's input wins. */
    private fun prefill(id: Long) {
        viewModelScope.launch {
            val saved = repository.get(id)
            if (saved == null) {
                progress.value = Progress.SAVED
                return@launch
            }
            savedStateHandle[KEY_NAME] = saved.name
            savedStateHandle[KEY_SOURCE] = saved.url
            savedStateHandle[KEY_PREFILLED] = true
        }
    }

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
            val outcome = if (sourceId == null) add(state) else update(sourceId, state)
            savedStateHandle[KEY_ERROR] = outcome.error?.name
            progress.value = if (outcome.done) Progress.SAVED else Progress.EDITING
        }
    }

    private suspend fun add(state: AddSourceUiState): Outcome = when (repository.add(state.name, state.source)) {
        is AddSourceResult.Added -> Outcome(done = true)
        AddSourceResult.InvalidUrl -> Outcome(error = SourceFieldError.INVALID_URL)
        AddSourceResult.Duplicate -> Outcome(error = SourceFieldError.DUPLICATE)
        AddSourceResult.BlankInput -> Outcome()
    }

    private suspend fun update(id: Long, state: AddSourceUiState): Outcome =
        when (repository.update(id, state.name, state.source)) {
            UpdateSourceResult.Updated, UpdateSourceResult.NotFound -> Outcome(done = true)
            UpdateSourceResult.InvalidUrl -> Outcome(error = SourceFieldError.INVALID_URL)
            UpdateSourceResult.Duplicate -> Outcome(error = SourceFieldError.DUPLICATE)
            UpdateSourceResult.BlankInput -> Outcome()
        }

    private fun currentState() = AddSourceUiState(
        name = savedStateHandle[KEY_NAME] ?: "",
        source = savedStateHandle[KEY_SOURCE] ?: "",
        sourceError = savedStateHandle.get<String>(KEY_ERROR)?.let(SourceFieldError::valueOf),
        isEdit = sourceId != null,
        isSaving = progress.value == Progress.SAVING,
        isSaved = progress.value == Progress.SAVED,
    )

    private data class Outcome(val done: Boolean = false, val error: SourceFieldError? = null)

    private enum class Progress { EDITING, SAVING, SAVED }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_SOURCE = "source"
        const val KEY_ERROR = "sourceError"
        const val KEY_PREFILLED = "prefilled"
    }
}
