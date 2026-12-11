package com.emutoolbox.retroachievements

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.domain.RaComment
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.shell.RetroAchievementsTrack
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AchievementTrackingUiState(
    val achievementId: Int,
    val gameId: Int,
    val title: String,
    val description: String,
    val badgeName: String?,
    val loadingComments: Boolean = true,
    val loadingMore: Boolean = false,
    val comments: List<RaComment> = emptyList(),
    val totalComments: Int = 0,
    val error: RetroAchievementsError? = null,
) {
    val hasMore: Boolean get() = comments.size < totalComments
}

@HiltViewModel
class AchievementTrackingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RetroAchievementsRepository,
) : ViewModel() {
    private val achievementId: Int = checkNotNull(savedStateHandle[RetroAchievementsTrack.ACHIEVEMENT_ID])
    private val gameId: Int = checkNotNull(savedStateHandle[RetroAchievementsTrack.GAME_ID])
    private val title: String = checkNotNull(savedStateHandle[RetroAchievementsTrack.TITLE])
    private val description: String = checkNotNull(savedStateHandle[RetroAchievementsTrack.DESCRIPTION])
    private val badgeName: String? = savedStateHandle[RetroAchievementsTrack.BADGE_NAME]

    private val _uiState = MutableStateFlow(
        AchievementTrackingUiState(
            achievementId = achievementId,
            gameId = gameId,
            title = title,
            description = description,
            badgeName = badgeName,
        ),
    )
    val uiState: StateFlow<AchievementTrackingUiState> = _uiState.asStateFlow()

    private var commentsJob: Job? = null

    init {
        loadInitial()
    }

    fun retry() {
        if (_uiState.value.comments.isEmpty()) loadInitial() else loadMore()
    }

    fun loadMore() {
        val current = _uiState.value
        if (current.loadingComments || current.loadingMore || !current.hasMore) return
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch {
            _uiState.value = current.copy(loadingMore = true, error = null)
            when (
                val result = repository.getAchievementComments(
                    achievementId = achievementId,
                    offset = current.comments.size,
                    count = PAGE_SIZE,
                )
            ) {
                is RetroAchievementsResult.Success -> _uiState.value = _uiState.value.copy(
                    loadingMore = false,
                    comments = _uiState.value.comments + result.data.comments,
                    totalComments = result.data.total,
                    error = null,
                )
                is RetroAchievementsResult.Failure -> _uiState.value = _uiState.value.copy(
                    loadingMore = false,
                    error = result.error,
                )
            }
        }
    }

    private fun loadInitial() {
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loadingComments = true, error = null)
            when (
                val result = repository.getAchievementComments(
                    achievementId = achievementId,
                    offset = 0,
                    count = PAGE_SIZE,
                )
            ) {
                is RetroAchievementsResult.Success -> _uiState.value = _uiState.value.copy(
                    loadingComments = false,
                    comments = result.data.comments,
                    totalComments = result.data.total,
                    error = null,
                )
                is RetroAchievementsResult.Failure -> _uiState.value = _uiState.value.copy(
                    loadingComments = false,
                    error = result.error,
                )
            }
        }
    }

    internal companion object {
        const val PAGE_SIZE = 100
    }
}
