package com.emutoolbox.retroachievements

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emutoolbox.R
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsMedia
import com.emutoolbox.ui.theme.PrimaryActionButton
import com.emutoolbox.ui.theme.SecondaryActionButton
import com.emutoolbox.ui.theme.gameBoyTextFieldColors

@Composable
fun RetroAchievementsScreen(
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGame: (Int) -> Unit,
    onTrackAchievement: (FavoriteAchievement) -> Unit,
    viewModel: RetroAchievementsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RetroAchievementsContent(
        state = state,
        onOpenDrawer = onOpenDrawer,
        onOpenSettings = onOpenSettings,
        onSelectTab = viewModel::selectTab,
        onSelectConsole = viewModel::selectConsole,
        onRefreshConsole = viewModel::refreshSelectedConsole,
        onRetryConsoles = viewModel::retryConsoles,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onOpenGame = onOpenGame,
        onTrackAchievement = onTrackAchievement,
        onRemoveFavoriteAchievement = viewModel::removeFavoriteAchievement,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetroAchievementsContent(
    state: RetroAchievementsUiState,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (RetroAchievementsTab) -> Unit,
    onSelectConsole: (RaConsole) -> Unit,
    onRefreshConsole: () -> Unit,
    onRetryConsoles: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenGame: (Int) -> Unit,
    onTrackAchievement: (FavoriteAchievement) -> Unit,
    onRemoveFavoriteAchievement: (Int) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ra_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_drawer))
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loadingAccount -> Unit
            !state.signedIn -> SignedOutState(
                sessionExpired = state.sessionExpired,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.padding(padding),
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
            ) {
                ModeSelector(
                    selected = state.selectedTab,
                    onSelect = onSelectTab,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                when (state.selectedTab) {
                    RetroAchievementsTab.SEARCH -> SearchTab(
                        state = state,
                        onSelectConsole = onSelectConsole,
                        onRefreshConsole = onRefreshConsole,
                        onRetryConsoles = onRetryConsoles,
                        onSearchQueryChange = onSearchQueryChange,
                        onOpenGame = onOpenGame,
                        onOpenSettings = onOpenSettings,
                    )
                    RetroAchievementsTab.FAVORITES -> FavoritesTab(
                        favoriteGames = state.favoriteGames,
                        favoriteAchievements = state.favoriteAchievements,
                        onOpenGame = onOpenGame,
                        onTrackAchievement = onTrackAchievement,
                        onRemoveFavoriteAchievement = onRemoveFavoriteAchievement,
                    )
                }
            }
        }
    }
}

@Composable
private fun SignedOutState(
    sessionExpired: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp).testTag("ra_signed_out"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(
                if (sessionExpired) R.string.ra_error_invalid_credentials else R.string.ra_signed_out_message,
            ),
            color = if (sessionExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        PrimaryActionButton(onClick = onOpenSettings, modifier = Modifier.padding(top = 16.dp)) {
            Text(stringResource(R.string.ra_open_settings))
        }
    }
}

@Composable
private fun ModeSelector(
    selected: RetroAchievementsTab,
    onSelect: (RetroAchievementsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TabOptionButton(
            label = stringResource(R.string.ra_tab_search),
            isSelected = selected == RetroAchievementsTab.SEARCH,
            onClick = { onSelect(RetroAchievementsTab.SEARCH) },
            modifier = Modifier.weight(1f).testTag("ra_tab_search"),
        )
        TabOptionButton(
            label = stringResource(R.string.ra_tab_favorites),
            isSelected = selected == RetroAchievementsTab.FAVORITES,
            onClick = { onSelect(RetroAchievementsTab.FAVORITES) },
            modifier = Modifier.weight(1f).testTag("ra_tab_favorites"),
        )
    }
}

@Composable
private fun TabOptionButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticsModifier = modifier.semantics { selected = isSelected }
    if (isSelected) {
        PrimaryActionButton(onClick = onClick, modifier = semanticsModifier) { Text(label) }
    } else {
        SecondaryActionButton(onClick = onClick, modifier = semanticsModifier) { Text(label) }
    }
}

@Composable
private fun SearchTab(
    state: RetroAchievementsUiState,
    onSelectConsole: (RaConsole) -> Unit,
    onRefreshConsole: () -> Unit,
    onRetryConsoles: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenGame: (Int) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var platformMenuExpanded by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { if (state.consoles.isNotEmpty()) platformMenuExpanded = true },
                    enabled = state.consoles.isNotEmpty(),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth().testTag("ra_platform_selector"),
                ) {
                    Text(
                        text = state.selectedConsole?.name ?: stringResource(R.string.ra_platform_select),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.ra_platform_label))
                }
                DropdownMenu(
                    expanded = platformMenuExpanded,
                    onDismissRequest = { platformMenuExpanded = false },
                ) {
                    state.consoles.forEach { console ->
                        DropdownMenuItem(
                            text = { Text(console.name) },
                            onClick = {
                                platformMenuExpanded = false
                                onSelectConsole(console)
                            },
                        )
                    }
                }
            }
            IconButton(
                onClick = onRefreshConsole,
                enabled = state.selectedConsole != null && !state.loadingGames,
                modifier = Modifier.testTag("ra_refresh_games"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.ra_refresh_games))
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            label = { Text(stringResource(R.string.ra_search_label)) },
            placeholder = { Text(stringResource(R.string.ra_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            enabled = state.selectedConsole != null,
            shape = MaterialTheme.shapes.small,
            colors = gameBoyTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp)
                .testTag("ra_search_field"),
        )

        when {
            state.loadingConsoles && state.consoles.isEmpty() -> CenteredProgress()
            state.consolesError != null && state.consoles.isEmpty() -> ErrorState(
                error = state.consolesError,
                onRetry = onRetryConsoles,
                onOpenSettings = onOpenSettings,
            )
            state.selectedConsole == null -> CenteredMessage(stringResource(R.string.ra_search_select_platform_prompt))
            state.loadingGames && state.totalGamesInConsole == 0 -> CenteredProgress()
            state.gamesError != null && state.totalGamesInConsole == 0 -> ErrorState(
                error = state.gamesError,
                onRetry = onRefreshConsole,
                onOpenSettings = onOpenSettings,
            )
            state.totalGamesInConsole == 0 -> CenteredMessage(stringResource(R.string.ra_search_empty_platform))
            state.games.isEmpty() -> CenteredMessage(stringResource(R.string.ra_search_no_results))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("ra_search_results"),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.gamesError != null) {
                    item(key = "games_error") {
                        Text(
                            text = raErrorText(state.gamesError),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                items(state.games, key = { it.id }) { game ->
                    GameRowCard(game = game, onClick = { onOpenGame(game.id) })
                }
            }
        }
    }
}

@Composable
private fun GameRowCard(game: RaGameSummary, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ra_game_${game.id}")
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RaMediaImage(
                url = RetroAchievementsMedia.gameIconUrl(game.imageIcon),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = game.consoleName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FavoritesTab(
    favoriteGames: List<FavoriteGame>,
    favoriteAchievements: List<FavoriteAchievement>,
    onOpenGame: (Int) -> Unit,
    onTrackAchievement: (FavoriteAchievement) -> Unit,
    onRemoveFavoriteAchievement: (Int) -> Unit,
) {
    if (favoriteGames.isEmpty() && favoriteAchievements.isEmpty()) {
        CenteredMessage(stringResource(R.string.ra_favorites_empty), tag = "ra_favorites_empty")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("ra_favorites_list"),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (favoriteGames.isNotEmpty()) {
            item(key = "fav_games_header") {
                Text(
                    text = stringResource(R.string.ra_favorites_games_heading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
            }
            items(favoriteGames, key = { "fav_game_${it.gameId}" }) { game ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ra_fav_game_${game.gameId}")
                        .clickable { onOpenGame(game.gameId) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RaMediaImage(
                            url = RetroAchievementsMedia.gameIconUrl(game.imageIcon),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = game.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = game.consoleName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (favoriteAchievements.isNotEmpty()) {
            item(key = "fav_achievements_header") {
                Text(
                    text = stringResource(R.string.ra_favorites_achievements_heading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }
            items(favoriteAchievements, key = { "fav_ach_${it.achievementId}" }) { achievement ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ra_fav_ach_${achievement.achievementId}")
                        .clickable { onOpenGame(achievement.gameId) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RaMediaImage(
                            url = RetroAchievementsMedia.achievementBadgeUrl(achievement.badgeName, unlocked = true),
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = achievement.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${achievement.gameTitle} · ${achievement.consoleName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onTrackAchievement(achievement) },
                            modifier = Modifier.testTag("ra_fav_track_${achievement.achievementId}"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_track_achievement),
                                contentDescription = stringResource(R.string.ra_track_achievement),
                            )
                        }
                        IconButton(
                            onClick = { onRemoveFavoriteAchievement(achievement.achievementId) },
                            modifier = Modifier.testTag("ra_fav_remove_${achievement.achievementId}"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_favorite_filled),
                                tint = MaterialTheme.colorScheme.primary,
                                contentDescription = stringResource(R.string.ra_favorite_achievement_remove),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredProgress() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.testTag("ra_loading"))
    }
}

@Composable
private fun CenteredMessage(text: String, tag: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .let { if (tag != null) it.testTag(tag) else it },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorState(
    error: RetroAchievementsError,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).testTag("ra_error"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = raErrorText(error),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (error == RetroAchievementsError.InvalidCredentials || error == RetroAchievementsError.NotSignedIn) {
            PrimaryActionButton(onClick = onOpenSettings, modifier = Modifier.padding(top = 16.dp)) {
                Text(stringResource(R.string.ra_open_settings))
            }
        } else {
            PrimaryActionButton(onClick = onRetry, modifier = Modifier.padding(top = 16.dp)) {
                Text(stringResource(R.string.ra_retry))
            }
        }
    }
}
