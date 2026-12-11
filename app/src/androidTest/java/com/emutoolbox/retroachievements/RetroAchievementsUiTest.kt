package com.emutoolbox.retroachievements

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.emutoolbox.domain.RaAchievement
import com.emutoolbox.domain.RaComment
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RetroAchievementsUiTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun signedOutShowsOpenSettingsButton() {
        var openedSettings = 0
        composeRule.setContent {
            EmuToolBoxTheme {
                RetroAchievementsContent(
                    state = RetroAchievementsUiState(loadingAccount = false, signedIn = false),
                    onOpenDrawer = {},
                    onOpenSettings = { openedSettings++ },
                    onSelectTab = {},
                    onSelectConsole = {},
                    onRefreshConsole = {},
                    onRetryConsoles = {},
                    onSearchQueryChange = {},
                    onOpenGame = {},
                    onTrackAchievement = {},
                    onRemoveFavoriteAchievement = {},
                )
            }
        }

        composeRule.onNodeWithTag("ra_signed_out").assertIsDisplayed()
        composeRule.onNodeWithText("Open Settings").performClick()
        assertEquals(1, openedSettings)
    }

    @Test
    fun searchShowsPlatformSelectionAndFilteredResults() {
        val snes = RaConsole(3, "SNES")
        val games = listOf(
            RaGameSummary(355, 3, "A Link to the Past", "SNES", "/Images/355.png", 50, 400),
            RaGameSummary(228, 3, "Super Mario World", "SNES", "/Images/228.png", 89, 600),
        )
        var state by mutableStateOf(
            RetroAchievementsUiState(
                loadingAccount = false,
                signedIn = true,
                consoles = listOf(snes),
                selectedConsole = snes,
                games = games,
                totalGamesInConsole = games.size,
            ),
        )
        var openedGameId: Int? = null

        composeRule.setContent {
            EmuToolBoxTheme {
                RetroAchievementsContent(
                    state = state,
                    onOpenDrawer = {},
                    onOpenSettings = {},
                    onSelectTab = { state = state.copy(selectedTab = it) },
                    onSelectConsole = {},
                    onRefreshConsole = {},
                    onRetryConsoles = {},
                    onSearchQueryChange = { q ->
                        state = state.copy(
                            searchQuery = q,
                            games = RetroAchievementsRepository.filterGames(games, q),
                        )
                    },
                    onOpenGame = { openedGameId = it },
                    onTrackAchievement = {},
                    onRemoveFavoriteAchievement = {},
                )
            }
        }

        composeRule.onNodeWithTag("ra_search_field").performTextInput("zelda")
        composeRule.onNodeWithText("No matching games found.").assertIsDisplayed()

        state = state.copy(searchQuery = "", games = games)
        composeRule.onNodeWithTag("ra_search_field").performTextInput("Link")
        composeRule.onNodeWithText("A Link to the Past").assertIsDisplayed()
        composeRule.onNodeWithText("Super Mario World").assertDoesNotExist()
        composeRule.onNodeWithTag("ra_game_355").performClick()
        assertEquals(355, openedGameId)
    }

    @Test
    fun favoritesDisplaysGamesAndAchievementsWithActions() {
        val favGame = FavoriteGame(355, "A Link to the Past", "SNES", "/Images/355.png")
        val favAch = FavoriteAchievement(1001, 355, "A Link to the Past", "SNES", "Master Sword", "Pull it", "1001", 10)
        var openedGameId: Int? = null
        var trackedAchId: Int? = null
        var removedAchId: Int? = null

        composeRule.setContent {
            EmuToolBoxTheme {
                RetroAchievementsContent(
                    state = RetroAchievementsUiState(
                        loadingAccount = false,
                        signedIn = true,
                        selectedTab = RetroAchievementsTab.FAVORITES,
                        favoriteGames = listOf(favGame),
                        favoriteAchievements = listOf(favAch),
                    ),
                    onOpenDrawer = {},
                    onOpenSettings = {},
                    onSelectTab = {},
                    onSelectConsole = {},
                    onRefreshConsole = {},
                    onRetryConsoles = {},
                    onSearchQueryChange = {},
                    onOpenGame = { openedGameId = it },
                    onTrackAchievement = { trackedAchId = it.achievementId },
                    onRemoveFavoriteAchievement = { removedAchId = it },
                )
            }
        }

        composeRule.onNodeWithText("Favorite games").assertIsDisplayed()
        composeRule.onNodeWithText("Favorite achievements").assertIsDisplayed()
        composeRule.onNodeWithTag("ra_fav_game_355").performClick()
        assertEquals(355, openedGameId)

        composeRule.onNodeWithTag("ra_fav_track_1001").performClick()
        assertEquals(1001, trackedAchId)

        composeRule.onNodeWithTag("ra_fav_remove_1001").performClick()
        assertEquals(1001, removedAchId)
    }

    @Test
    fun gameDetailsExpandsAchievementShowsDescriptionAndTriggersTrackAndFavorites() {
        val ach = RaAchievement(1001, "Master Sword", "Pull the Master Sword in the Lost Woods.", 10, "1001", unlocked = true)
        val details = RaGameDetails(
            id = 355,
            title = "A Link to the Past",
            consoleId = 3,
            consoleName = "SNES",
            numAchievements = 1,
            numAwardedToUser = 1,
            achievements = listOf(ach),
        )
        var gameFavToggled = 0
        var achFavToggled = 0
        var tracked: RaAchievement? = null

        composeRule.setContent {
            EmuToolBoxTheme {
                GameDetailsContent(
                    state = GameDetailsUiState(loading = false, game = details),
                    onBack = {},
                    onRetry = {},
                    onOpenSettings = {},
                    onToggleGameFavorite = { gameFavToggled++ },
                    onToggleAchievementFavorite = { achFavToggled++ },
                    onTrackAchievement = { tracked = it },
                )
            }
        }

        composeRule.onNodeWithText("Master Sword").assertIsDisplayed()
        composeRule.onNodeWithText("Pull the Master Sword in the Lost Woods.").assertDoesNotExist()

        composeRule.onNodeWithTag("ra_achievement_1001").performClick()
        composeRule.onNodeWithText("Pull the Master Sword in the Lost Woods.").assertIsDisplayed()

        composeRule.onNodeWithTag("ra_track_1001").performClick()
        assertEquals(ach, tracked)

        composeRule.onNodeWithTag("ra_favorite_ach_1001").performClick()
        assertEquals(1, achFavToggled)

        composeRule.onNodeWithTag("ra_favorite_game_button").performClick()
        assertEquals(1, gameFavToggled)

        // Collapse again.
        composeRule.onNodeWithTag("ra_achievement_1001").performClick()
        composeRule.onNodeWithText("Pull the Master Sword in the Lost Woods.").assertDoesNotExist()
    }

    @Test
    fun trackingScreenDisplaysTitleDescriptionScrollablePlainTextCommentsAndBack() {
        val comments = (1..20).map { idx ->
            RaComment(
                user = "User$idx",
                submitted = "2026-01-01T00:00:00Z",
                text = if (idx == 1) "<b>Plain text</b> tip #$idx" else "Comment body #$idx",
            )
        }
        var backClicks = 0

        composeRule.setContent {
            EmuToolBoxTheme {
                AchievementTrackingContent(
                    state = AchievementTrackingUiState(
                        achievementId = 1001,
                        gameId = 355,
                        title = "Master Sword",
                        description = "Pull the Master Sword.",
                        badgeName = "1001",
                        loadingComments = false,
                        comments = comments,
                        totalComments = comments.size,
                    ),
                    onBack = { backClicks++ },
                    onRetry = {},
                    onLoadMore = {},
                    onOpenSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("Master Sword").assertIsDisplayed()
        composeRule.onNodeWithText("Pull the Master Sword.").assertIsDisplayed()
        composeRule.onNodeWithText("<b>Plain text</b> tip #1").assertIsDisplayed()

        composeRule.onNodeWithTag("ra_comments_list").performScrollToIndex(19)
        composeRule.onNodeWithText("Comment body #20").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun trackingScreenKeepsHeaderVisibleOnCommentsError() {
        var retries = 0
        composeRule.setContent {
            EmuToolBoxTheme {
                AchievementTrackingContent(
                    state = AchievementTrackingUiState(
                        achievementId = 1001,
                        gameId = 355,
                        title = "Master Sword",
                        description = "Pull the Master Sword.",
                        badgeName = "1001",
                        loadingComments = false,
                        error = RetroAchievementsError.NoNetwork,
                    ),
                    onBack = {},
                    onRetry = { retries++ },
                    onLoadMore = {},
                    onOpenSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("Master Sword").assertIsDisplayed()
        composeRule.onNodeWithText("Pull the Master Sword.").assertIsDisplayed()
        composeRule.onNodeWithText("No network connection.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(1, retries)
    }
}
