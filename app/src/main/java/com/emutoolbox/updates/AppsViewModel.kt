package com.emutoolbox.updates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.data.db.PanelWithSource
import com.emutoolbox.domain.CheckError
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
)

data class AppsUiState(
    val panels: List<PanelUi> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = true,
) {
    val updateCount: Int get() = panels.count { it.status == PanelStatus.UPDATE_AVAILABLE }
}

@HiltViewModel
class AppsViewModel @Inject constructor(
    panelDao: PanelDao,
    private val refreshUseCase: RefreshUseCase,
) : ViewModel() {
    val uiState: StateFlow<AppsUiState> = combine(
        panelDao.observePanels(),
        refreshUseCase.isRefreshing,
    ) { rows, refreshing ->
        AppsUiState(panels = rows.map { it.toUi() }, isRefreshing = refreshing, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun refresh() {
        viewModelScope.launch { refreshUseCase() }
    }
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
)
