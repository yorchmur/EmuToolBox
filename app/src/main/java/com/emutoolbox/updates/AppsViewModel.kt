package com.emutoolbox.updates

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.data.db.PanelWithSource
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.RepoHost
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
    /** Where the source lives; failure reasons that name a server use it. */
    val host: RepoHost = RepoHost.GITHUB,
)

data class AppsUiState(
    /** The panels shown: every panel, or only those with [selectedTag], then only updates if [updatesOnly]. */
    val panels: List<PanelUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = true,
    /** Distinct tags of all panels, ignoring case, sorted alphabetically ignoring case. */
    val availableTags: List<String> = emptyList(),
    /** Null means "All". */
    val selectedTag: String? = null,
    /** Whether any panel exists before filtering; tells "no apps yet" from "none match". */
    val hasAnyPanels: Boolean = panels.isNotEmpty(),
    /** Whether only panels with an update are shown; independent of [selectedTag]. */
    val updatesOnly: Boolean = false,
    /** Counts the panels the tag filter shows, before the updates filter, so toggling keeps it. */
    val updateCount: Int = panels.count { it.status == PanelStatus.UPDATE_AVAILABLE },
)

/**
 * The selected tag and the updates filter live in [SavedStateHandle], so they survive rotation and
 * process death but a fresh launch starts on "All" with every panel shown.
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
        savedStateHandle.getStateFlow(KEY_UPDATES_ONLY, false),
    ) { rows, refreshing, savedTag, updatesOnly ->
        val all = rows.map { it.toUi() }
        val available = distinctTags(all)
        // A tag no panel has any more reads as "All"; the saved value is left alone.
        val selected = savedTag?.let { tag -> available.firstOrNull { it.equals(tag, ignoreCase = true) } }
        val tagShown = if (selected == null) all else all.filter { hasTag(it.tags, selected) }
        AppsUiState(
            // Nothing turns the updates filter off at 0; the no-match message shows instead.
            panels = if (updatesOnly) tagShown.filter { it.status == PanelStatus.UPDATE_AVAILABLE } else tagShown,
            isRefreshing = refreshing,
            isLoading = false,
            availableTags = available,
            selectedTag = selected,
            hasAnyPanels = all.isNotEmpty(),
            updatesOnly = updatesOnly,
            updateCount = tagShown.count { it.status == PanelStatus.UPDATE_AVAILABLE },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun refresh() {
        viewModelScope.launch { refreshUseCase() }
    }

    /** Null shows every panel. */
    fun selectTag(tag: String?) {
        savedStateHandle[KEY_TAG] = tag
    }

    fun toggleUpdatesOnly() {
        savedStateHandle[KEY_UPDATES_ONLY] = savedStateHandle.get<Boolean>(KEY_UPDATES_ONLY) != true
    }

    private companion object {
        const val KEY_TAG = "selectedTag"
        const val KEY_UPDATES_ONLY = "updatesOnly"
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
        PanelErrorKind.SERVER_UNREACHABLE -> CheckError.ServerUnreachable
        PanelErrorKind.NOT_FOUND -> CheckError.NotFound
        PanelErrorKind.NO_RELEASES -> CheckError.NoReleases
        PanelErrorKind.ONLY_PRERELEASES -> CheckError.OnlyPreReleases
        PanelErrorKind.RATE_LIMITED -> CheckError.RateLimited(panel.rateLimitResetAt)
        PanelErrorKind.UNKNOWN -> CheckError.Unknown(panel.errorDetail?.toIntOrNull())
    },
    tags = decodeTags(tags),
    host = RepoHost.fromDomain(host) ?: RepoHost.GITHUB,
)
