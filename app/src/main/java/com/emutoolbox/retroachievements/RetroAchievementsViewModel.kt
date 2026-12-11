package com.emutoolbox.retroachievements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.di.IoDispatcher
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RetroAchievementsTab {
    SEARCH,
    FAVORITES,
}

data class RetroAchievementsUiState(
    val loadingAccount: Boolean = true,
    val signedIn: Boolean = false,
    val sessionExpired: Boolean = false,
    val selectedTab: RetroAchievementsTab = RetroAchievementsTab.SEARCH,
    val consoles: List<RaConsole> = emptyList(),
    val loadingConsoles: Boolean = false,
    val consolesError: RetroAchievementsError? = null,
    val selectedConsole: RaConsole? = null,
    val games: List<RaGameSummary> = emptyList(),
    val totalGamesInConsole: Int = 0,
    val loadingGames: Boolean = false,
    val gamesError: RetroAchievementsError? = null,
    val searchQuery: String = "",
    val favoriteGames: List<FavoriteGame> = emptyList(),
    val favoriteAchievements: List<FavoriteAchievement> = emptyList(),
)

private data class CatalogUiState(
    val consoles: List<RaConsole>,
    val loadingConsoles: Boolean,
    val consolesError: RetroAchievementsError?,
    val selectedConsole: RaConsole?,
    val loadingGames: Boolean,
    val gamesError: RetroAchievementsError?,
)

private data class SearchFilterState(
    val tab: RetroAchievementsTab,
    val query: String,
    val rawGames: List<RaGameSummary>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RetroAchievementsViewModel @Inject constructor(
    private val credentials: RetroAchievementsCredentials,
    private val repository: RetroAchievementsRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    private val selectedTab = MutableStateFlow(RetroAchievementsTab.SEARCH)
    private val selectedConsole = MutableStateFlow<RaConsole?>(null)
    private val searchQuery = MutableStateFlow("")
    private val sessionExpired = MutableStateFlow(false)
    private val loadingConsoles = MutableStateFlow(false)
    private val consolesError = MutableStateFlow<RetroAchievementsError?>(null)
    private val loadingGames = MutableStateFlow(false)
    private val gamesError = MutableStateFlow<RetroAchievementsError?>(null)

    private var consolesJob: Job? = null
    private var gamesJob: Job? = null

    private val rawGames = selectedConsole.flatMapLatest { console ->
        if (console == null) flowOf(emptyList()) else repository.observeGamesForConsole(console.id)
    }

    private val catalogState = combine(
        repository.observeConsoles(),
        loadingConsoles,
        consolesError,
        selectedConsole,
        loadingGames,
    ) { consoles, isLoadingConsoles, consoleErr, selected, isLoadingGames ->
        CatalogUiState(
            consoles = consoles,
            loadingConsoles = isLoadingConsoles,
            consolesError = consoleErr,
            selectedConsole = selected,
            loadingGames = isLoadingGames,
            gamesError = null,
        )
    }.combine(gamesError) { catalog, err -> catalog.copy(gamesError = err) }

    private val searchFilterState = combine(selectedTab, searchQuery, rawGames, ::SearchFilterState)

    private val accountState = combine(credentials.loaded, credentials.account, sessionExpired) { loaded, account, expired ->
        Triple(loaded, account, expired)
    }

    val uiState: StateFlow<RetroAchievementsUiState> = combine(
        accountState,
        catalogState,
        searchFilterState,
        combine(repository.observeFavoriteGames(), repository.observeFavoriteAchievements(), ::Pair),
    ) { (loaded, account, expired), catalog, search, favorites ->
        RetroAchievementsUiState(
            loadingAccount = !loaded,
            signedIn = account != null,
            sessionExpired = expired && account == null,
            selectedTab = search.tab,
            consoles = catalog.consoles,
            loadingConsoles = catalog.loadingConsoles,
            consolesError = catalog.consolesError,
            selectedConsole = catalog.selectedConsole,
            games = RetroAchievementsRepository.filterGames(search.rawGames, search.query),
            totalGamesInConsole = search.rawGames.size,
            loadingGames = catalog.loadingGames,
            gamesError = catalog.gamesError,
            searchQuery = search.query,
            favoriteGames = favorites.first,
            favoriteAchievements = favorites.second,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        RetroAchievementsUiState(
            loadingAccount = !credentials.loaded.value,
            signedIn = credentials.account.value != null,
        ),
    )

    init {
        viewModelScope.launch(io) { credentials.load() }
        viewModelScope.launch {
            credentials.account
                .map { it != null }
                .distinctUntilChanged()
                .collect { signedIn ->
                    if (signedIn) {
                        sessionExpired.value = false
                        loadConsoles(forceRefresh = false)
                    } else {
                        consolesJob?.cancel()
                        gamesJob?.cancel()
                        loadingConsoles.value = false
                        loadingGames.value = false
                    }
                }
        }
    }

    fun selectTab(tab: RetroAchievementsTab) {
        selectedTab.value = tab
    }

    fun selectConsole(console: RaConsole) {
        if (selectedConsole.value?.id == console.id && gamesError.value == null) return
        selectedConsole.value = console
        gamesError.value = null
        loadGamesForConsole(console, forceRefresh = false)
    }

    fun refreshSelectedConsole() {
        val console = selectedConsole.value ?: return
        loadGamesForConsole(console, forceRefresh = true)
    }

    fun retryConsoles() {
        loadConsoles(forceRefresh = true)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun removeFavoriteAchievement(achievementId: Int) {
        viewModelScope.launch { repository.removeFavoriteAchievement(achievementId) }
    }

    private fun loadConsoles(forceRefresh: Boolean) {
        consolesJob?.cancel()
        consolesJob = viewModelScope.launch {
            loadingConsoles.value = true
            consolesError.value = null
            when (val result = repository.ensureConsoles(forceRefresh = forceRefresh)) {
                is RetroAchievementsResult.Success -> consolesError.value = null
                is RetroAchievementsResult.Failure -> {
                    if (result.error == RetroAchievementsError.InvalidCredentials) {
                        sessionExpired.value = true
                    }
                    consolesError.value = result.error
                }
            }
            loadingConsoles.value = false
        }
    }

    private fun loadGamesForConsole(console: RaConsole, forceRefresh: Boolean) {
        gamesJob?.cancel()
        gamesJob = viewModelScope.launch {
            loadingGames.value = true
            gamesError.value = null
            when (val result = repository.ensureGamesForConsole(console.id, console.name, forceRefresh = forceRefresh)) {
                is RetroAchievementsResult.Success -> gamesError.value = null
                is RetroAchievementsResult.Failure -> {
                    if (result.error == RetroAchievementsError.InvalidCredentials) {
                        sessionExpired.value = true
                    }
                    gamesError.value = result.error
                }
            }
            loadingGames.value = false
        }
    }
}
