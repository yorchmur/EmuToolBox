package com.emutoolbox.retroachievements

import androidx.lifecycle.SavedStateHandle
import com.emutoolbox.domain.RaAchievement
import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import com.emutoolbox.shell.RetroAchievementsGame
import com.emutoolbox.testing.FakeRetroAchievementsDao
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class GameDetailsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val dao = FakeRetroAchievementsDao()
    private val clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC)

    private val sampleAch = RaAchievement(
        id = 1001,
        title = "Master Sword",
        description = "Pull the Master Sword.",
        points = 10,
        badgeName = "1001",
        unlocked = true,
    )
    private val sampleGame = RaGameDetails(
        id = 355,
        title = "A Link to the Past",
        consoleId = 3,
        consoleName = "SNES",
        imageIcon = "/Images/355.png",
        numAchievements = 1,
        numAwardedToUser = 1,
        achievements = listOf(sampleAch),
    )

    private var detailsResult: RetroAchievementsResult<RaGameDetails> = RetroAchievementsResult.Success(sampleGame)

    private val service = object : RetroAchievementsService {
        override suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>> =
            RetroAchievementsResult.Success(emptyList())

        override suspend fun getGamesForConsole(
            consoleId: Int,
            consoleName: String,
        ): RetroAchievementsResult<List<RaGameSummary>> =
            RetroAchievementsResult.Success(emptyList())

        override suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails> = detailsResult

        override suspend fun getAchievementComments(
            achievementId: Int,
            offset: Int,
            count: Int,
        ): RetroAchievementsResult<RaCommentsPage> =
            RetroAchievementsResult.Success(RaCommentsPage(emptyList(), 0))
    }

    private val repository = RetroAchievementsRepository(service, dao, clock)

    private fun viewModel() = GameDetailsViewModel(
        savedStateHandle = SavedStateHandle(mapOf(RetroAchievementsGame.GAME_ID to 355)),
        repository = repository,
    )

    @Test
    fun `loads game details and toggles game and achievement favorites`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.loading)
        assertEquals(sampleGame, vm.uiState.value.game)
        assertFalse(vm.uiState.value.isFavoriteGame)
        assertTrue(vm.uiState.value.favoriteAchievementIds.isEmpty())

        vm.toggleGameFavorite()
        vm.toggleAchievementFavorite(sampleAch)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isFavoriteGame)
        assertEquals(setOf(1001), vm.uiState.value.favoriteAchievementIds)

        vm.toggleGameFavorite()
        vm.toggleAchievementFavorite(sampleAch)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isFavoriteGame)
        assertTrue(vm.uiState.value.favoriteAchievementIds.isEmpty())
    }

    @Test
    fun `reports error and recovers on retry`() = runTest(mainDispatcherRule.dispatcher) {
        detailsResult = RetroAchievementsResult.Failure(RetroAchievementsError.NoNetwork)
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(RetroAchievementsError.NoNetwork, vm.uiState.value.error)
        assertNull(vm.uiState.value.game)

        detailsResult = RetroAchievementsResult.Success(sampleGame)
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(sampleGame, vm.uiState.value.game)
    }
}
