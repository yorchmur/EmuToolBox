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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emutoolbox.R
import com.emutoolbox.domain.RaAchievement
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsMedia
import com.emutoolbox.ui.theme.PrimaryActionButton

@Composable
fun GameDetailsScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onTrackAchievement: (gameId: Int, achievement: RaAchievement) -> Unit,
    viewModel: GameDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    GameDetailsContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        onOpenSettings = onOpenSettings,
        onToggleGameFavorite = viewModel::toggleGameFavorite,
        onToggleAchievementFavorite = viewModel::toggleAchievementFavorite,
        onTrackAchievement = { ach -> onTrackAchievement(viewModel.gameId, ach) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailsContent(
    state: GameDetailsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleGameFavorite: () -> Unit,
    onToggleAchievementFavorite: (RaAchievement) -> Unit,
    onTrackAchievement: (RaAchievement) -> Unit,
) {
    var expandedAchievementId by rememberSaveable { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.game?.title ?: stringResource(R.string.ra_game_details_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
                actions = {
                    if (state.game != null) {
                        IconButton(
                            onClick = onToggleGameFavorite,
                            modifier = Modifier.testTag("ra_favorite_game_button"),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (state.isFavoriteGame) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_outline,
                                ),
                                tint = if (state.isFavoriteGame) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                contentDescription = stringResource(
                                    if (state.isFavoriteGame) R.string.ra_favorite_game_remove else R.string.ra_favorite_game_add,
                                ),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.testTag("ra_game_loading"))
            }
            state.error != null && state.game == null -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp).testTag("ra_game_error"),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = raErrorText(state.error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                if (state.error == RetroAchievementsError.InvalidCredentials ||
                    state.error == RetroAchievementsError.NotSignedIn
                ) {
                    PrimaryActionButton(onClick = onOpenSettings, modifier = Modifier.padding(top = 16.dp)) {
                        Text(stringResource(R.string.ra_open_settings))
                    }
                } else {
                    PrimaryActionButton(onClick = onRetry, modifier = Modifier.padding(top = 16.dp)) {
                        Text(stringResource(R.string.ra_retry))
                    }
                }
            }
            state.game != null -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).testTag("ra_achievements_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "game_header") {
                    GameHeaderCard(state.game)
                }
                if (state.game.achievements.isEmpty()) {
                    item(key = "no_achievements") {
                        Text(
                            text = stringResource(R.string.ra_game_no_achievements),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = 16.dp).testTag("ra_no_achievements"),
                        )
                    }
                } else {
                    items(state.game.achievements, key = { it.id }) { achievement ->
                        AchievementCard(
                            achievement = achievement,
                            expanded = expandedAchievementId == achievement.id,
                            isFavorite = achievement.id in state.favoriteAchievementIds,
                            onToggleExpand = {
                                expandedAchievementId =
                                    if (expandedAchievementId == achievement.id) null else achievement.id
                            },
                            onTrack = { onTrackAchievement(achievement) },
                            onToggleFavorite = { onToggleAchievementFavorite(achievement) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameHeaderCard(game: RaGameDetails) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("ra_game_header"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RaMediaImage(
                    url = RetroAchievementsMedia.gameIconUrl(game.imageIcon),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = game.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = game.consoleName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.ra_game_progress,
                            game.numAchievements,
                            game.numAwardedToUser,
                            game.numAchievements,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            game.developer?.let { Text(stringResource(R.string.ra_game_developer, it), style = MaterialTheme.typography.bodySmall) }
            game.publisher?.let { Text(stringResource(R.string.ra_game_publisher, it), style = MaterialTheme.typography.bodySmall) }
            game.genre?.let { Text(stringResource(R.string.ra_game_genre, it), style = MaterialTheme.typography.bodySmall) }
            game.released?.let { Text(stringResource(R.string.ra_game_released, it), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun AchievementCard(
    achievement: RaAchievement,
    expanded: Boolean,
    isFavorite: Boolean,
    onToggleExpand: () -> Unit,
    onTrack: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ra_achievement_${achievement.id}")
            .clickable(onClick = onToggleExpand),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RaMediaImage(
                    url = RetroAchievementsMedia.achievementBadgeUrl(achievement.badgeName, unlocked = achievement.unlocked),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = achievement.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.ra_game_points, achievement.points),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = stringResource(
                                if (achievement.unlocked) R.string.ra_achievement_unlocked else R.string.ra_achievement_locked,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (achievement.unlocked) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
            if (expanded) {
                HorizontalDivider()
                Column(
                    modifier = Modifier.testTag("ra_achievement_expanded_${achievement.id}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = achievement.description,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        IconButton(
                            onClick = onTrack,
                            modifier = Modifier.testTag("ra_track_${achievement.id}"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_track_achievement),
                                contentDescription = stringResource(R.string.ra_track_achievement),
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("ra_favorite_ach_${achievement.id}"),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_outline,
                                ),
                                tint = if (isFavorite) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                contentDescription = stringResource(
                                    if (isFavorite) {
                                        R.string.ra_favorite_achievement_remove
                                    } else {
                                        R.string.ra_favorite_achievement_add
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
