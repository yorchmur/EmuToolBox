package com.emutoolbox.sources

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.domain.decodeTags
import com.emutoolbox.domain.formatTags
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
    val tags: String = "",
    val sourceError: SourceFieldError? = null,
    /** The tags break `MAX_TAGS` or `MAX_TAG_LENGTH`. */
    val tagsError: Boolean = false,
    /** Refresh also considers pre-releases for this source; does not affect [canAccept]. */
    val includePrereleases: Boolean = false,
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

    private val input = combine(
        savedStateHandle.getStateFlow(KEY_NAME, ""),
        savedStateHandle.getStateFlow(KEY_SOURCE, ""),
        savedStateHandle.getStateFlow(KEY_TAGS, ""),
        savedStateHandle.getStateFlow<String?>(KEY_ERROR, null),
        savedStateHandle.getStateFlow(KEY_TAGS_ERROR, false),
    ) { name, source, tags, error, tagsError -> Input(name, source, tags, error, tagsError) }

    val uiState: StateFlow<AddSourceUiState> = combine(
        input,
        savedStateHandle.getStateFlow(KEY_PRERELEASES, false),
        progress,
    ) { input, includePrereleases, progress ->
        AddSourceUiState(
            name = input.name,
            source = input.source,
            tags = input.tags,
            sourceError = input.sourceError?.let(SourceFieldError::valueOf),
            tagsError = input.tagsError,
            includePrereleases = includePrereleases,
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
            savedStateHandle[KEY_TAGS] = formatTags(decodeTags(saved.tags))
            savedStateHandle[KEY_PRERELEASES] = saved.includePrereleases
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

    fun onTagsChange(value: String) {
        savedStateHandle[KEY_TAGS] = value
        savedStateHandle[KEY_TAGS_ERROR] = false
    }

    fun onIncludePrereleasesChange(value: Boolean) {
        savedStateHandle[KEY_PRERELEASES] = value
    }

    fun accept() {
        val state = currentState()
        if (!state.canAccept || progress.value != Progress.EDITING) return
        progress.value = Progress.SAVING
        viewModelScope.launch {
            val outcome = if (sourceId == null) add(state) else update(sourceId, state)
            savedStateHandle[KEY_ERROR] = outcome.error?.name
            savedStateHandle[KEY_TAGS_ERROR] = outcome.tagsError
            progress.value = if (outcome.done) Progress.SAVED else Progress.EDITING
        }
    }

    private suspend fun add(state: AddSourceUiState): Outcome = when (repository.add(state.name, state.source, state.tags, state.includePrereleases)) {
        is AddSourceResult.Added -> Outcome(done = true)
        AddSourceResult.InvalidUrl -> Outcome(error = SourceFieldError.INVALID_URL)
        AddSourceResult.Duplicate -> Outcome(error = SourceFieldError.DUPLICATE)
        AddSourceResult.TagsTooMany -> Outcome(tagsError = true)
        AddSourceResult.BlankInput -> Outcome()
    }

    private suspend fun update(id: Long, state: AddSourceUiState): Outcome =
        when (repository.update(id, state.name, state.source, state.tags, state.includePrereleases)) {
            UpdateSourceResult.Updated, UpdateSourceResult.NotFound -> Outcome(done = true)
            UpdateSourceResult.InvalidUrl -> Outcome(error = SourceFieldError.INVALID_URL)
            UpdateSourceResult.Duplicate -> Outcome(error = SourceFieldError.DUPLICATE)
            UpdateSourceResult.TagsTooMany -> Outcome(tagsError = true)
            UpdateSourceResult.BlankInput -> Outcome()
        }

    private fun currentState() = AddSourceUiState(
        name = savedStateHandle[KEY_NAME] ?: "",
        source = savedStateHandle[KEY_SOURCE] ?: "",
        tags = savedStateHandle[KEY_TAGS] ?: "",
        sourceError = savedStateHandle.get<String>(KEY_ERROR)?.let(SourceFieldError::valueOf),
        tagsError = savedStateHandle[KEY_TAGS_ERROR] ?: false,
        includePrereleases = savedStateHandle[KEY_PRERELEASES] ?: false,
        isEdit = sourceId != null,
        isSaving = progress.value == Progress.SAVING,
        isSaved = progress.value == Progress.SAVED,
    )

    private data class Input(
        val name: String,
        val source: String,
        val tags: String,
        val sourceError: String?,
        val tagsError: Boolean,
    )

    private data class Outcome(
        val done: Boolean = false,
        val error: SourceFieldError? = null,
        val tagsError: Boolean = false,
    )

    private enum class Progress { EDITING, SAVING, SAVED }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_SOURCE = "source"
        const val KEY_TAGS = "tags"
        const val KEY_ERROR = "sourceError"
        const val KEY_TAGS_ERROR = "tagsError"
        const val KEY_PRERELEASES = "includePrereleases"
        const val KEY_PREFILLED = "prefilled"
    }
}
