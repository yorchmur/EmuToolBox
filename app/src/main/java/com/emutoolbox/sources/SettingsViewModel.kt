package com.emutoolbox.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.domain.decodeTags
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SourceRow(val id: Long, val name: String, val url: String, val tags: List<String> = emptyList())

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SourceRepository,
) : ViewModel() {
    /** Null until the list has loaded. */
    val sources: StateFlow<List<SourceRow>?> = repository.observeSources()
        .map { list -> list.map { SourceRow(it.id, it.name, it.url, decodeTags(it.tags)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }
}
