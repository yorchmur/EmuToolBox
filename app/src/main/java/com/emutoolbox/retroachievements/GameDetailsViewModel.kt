package com.emutoolbox.retroachievements

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.domain.RaAchievement
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.shell.RetroAchievementsGame
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GameDetailsUiState(
    val loading: Boolean = true,
    val game: RaGameDetails? = null,
    val error: RetroAchievementsError? = null,
    val isFavoriteGame: Boolean = false,
    val favoriteAchievementIds: Set<Int> = emptySet(),
)

@HiltViewModel
class GameDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RetroAchievementsRepository,
) : ViewModel() {
    val gameId: Int = checkNotNull(savedStateHandle[RetroAchievementsGame.GAME_ID])

    private val loading = MutableStateFlow(true)
    private val game = MutableStateFlow<RaGameDetails?>(null)
    private val error = MutableStateFlow<RetroAchievementsError?>(null)
    private var loadJob: Job? = null

    val uiState: StateFlow<GameDetailsUiState> = combine(
        loading,
        game,
        error,
        repository.observeIsGameFavorite(gameId),
        repository.observeFavoriteAchievementIdsForGame(gameId),
    ) { isLoading, details, err, isFavGame, favAchIds ->
        GameDetailsUiState(
            loading = isLoading,
            game = details,
            error = err,
            isFavoriteGame = isFavGame,
            favoriteAchievementIds = favAchIds,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameDetailsUiState())

    init {
        load()
    }

    fun retry() = load()

    fun toggleGameFavorite() {
        val details = game.value ?: return
        val currentlyFav = uiState.value.isFavoriteGame
        viewModelScope.launch {
            repository.setGameFavorite(
                game = FavoriteGame(
                    gameId = details.id,
                    title = details.title,
                    consoleName = details.consoleName,
                    imageIcon = details.imageIcon,
                ),
                favorite = !currentlyFav,
            )
        }
    }

    fun toggleAchievementFavorite(achievement: RaAchievement) {
        val details = game.value ?: return
        val currentlyFav = achievement.id in uiState.value.favoriteAchievementIds
        viewModelScope.launch {
            repository.setAchievementFavorite(
                achievement = FavoriteAchievement(
                    achievementId = achievement.id,
                    gameId = details.id,
                    gameTitle = details.title,
                    consoleName = details.consoleName,
                    title = achievement.title,
                    description = achievement.description,
                    badgeName = achievement.badgeName,
                    points = achievement.points,
                ),
                favorite = !currentlyFav,
            )
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            loading.value = true
            error.value = null
            when (val result = repository.getGameDetails(gameId)) {
                is RetroAchievementsResult.Success -> {
                    game.value = result.data
                    error.value = null
                }
                is RetroAchievementsResult.Failure -> error.value = result.error
            }
            loading.value = false
        }
    }
}
