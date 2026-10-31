package com.emutoolbox.updates

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.data.db.PanelWithSource
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.decodeTags
import com.emutoolbox.domain.hasTag
import com.emutoolbox.domain.isUpdateAvailable
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PanelStatus { UPDATE_AVAILABLE, UP_TO_DATE, NOT_CHECKED }

data class PanelUi(
    val sourceId: Long,
    val name: String,
    val latestTag: String?,
    val status: PanelStatus,
    /** The last check's failure, if it failed; the last known release is still shown. */
    val failure: CheckError?,
    val tags: List<String> = emptyList(),
)

data class AppsUiState(
    /** The panels shown: every panel, or only those with [selectedTag]. */
    val panels: List<PanelUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = true,
    /** Distinct tags of all panels, ignoring case, sorted alphabetically ignoring case. */
    val availableTags: List<String> = emptyList(),
    /** Null means "All". */
    val selectedTag: String? = null,
    /** Whether any panel exists before filtering; tells "no apps yet" from "none match". */
    val hasAnyPanels: Boolean = panels.isNotEmpty(),
) {
    /** Counts only the panels shown. */
    val updateCount: Int get() = panels.count { it.status == PanelStatus.UPDATE_AVAILABLE }
}

/**
 * The selected tag lives in [SavedStateHandle], so it survives rotation and process death but a
 * fresh launch starts on "All".
 */
@HiltViewModel
class AppsViewModel @Inject constructor(
    panelDao: PanelDao,
    private val refreshUseCase: RefreshUseCase,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val uiState: StateFlow<AppsUiState> = combine(
        panelDao.observePanels(),
        refreshUseCase.isRefreshing,
        savedStateHandle.getStateFlow<String?>(KEY_TAG, null),
    ) { rows, refreshing, savedTag ->
        val all = rows.map { it.toUi() }
        val available = distinctTags(all)
        // A tag no panel has any more reads as "All"; the saved value is left alone.
        val selected = savedTag?.let { tag -> available.firstOrNull { it.equals(tag, ignoreCase = true) } }
        AppsUiState(
            panels = if (selected == null) all else all.filter { hasTag(it.tags, selected) },
            isRefreshing = refreshing,
            isLoading = false,
            availableTags = available,
            selectedTag = selected,
            hasAnyPanels = all.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun refresh() {
        viewModelScope.launch { refreshUseCase() }
    }

    /** Null shows every panel. */
    fun selectTag(tag: String?) {
        savedStateHandle[KEY_TAG] = tag
    }

    private companion object {
        const val KEY_TAG = "selectedTag"
    }
}

/** Keeps the first spelling met in panel order. */
private fun distinctTags(panels: List<PanelUi>): List<String> {
    val tags = mutableListOf<String>()
    for (tag in panels.flatMap { it.tags }) {
        if (!hasTag(tags, tag)) tags += tag
    }
    return tags.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

fun PanelWithSource.toUi(): PanelUi = PanelUi(
    sourceId = panel.sourceId,
    name = name,
    latestTag = panel.latestTag,
    status = when {
        panel.latestTag == null -> PanelStatus.NOT_CHECKED
        isUpdateAvailable(panel.latestTag, panel.previousTag) -> PanelStatus.UPDATE_AVAILABLE
        else -> PanelStatus.UP_TO_DATE
    },
    failure = when (panel.errorKind) {
        null -> null
        PanelErrorKind.NO_NETWORK -> CheckError.NoNetwork
        PanelErrorKind.NOT_FOUND -> CheckError.NotFound
        PanelErrorKind.NO_RELEASES -> CheckError.NoReleases
        PanelErrorKind.RATE_LIMITED -> CheckError.RateLimited(panel.rateLimitResetAt)
        PanelErrorKind.UNKNOWN -> CheckError.Unknown(panel.errorDetail?.toIntOrNull())
    },
    tags = decodeTags(tags),
)
