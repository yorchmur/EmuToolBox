package com.emutoolbox.retroachievements

import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials
import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import com.emutoolbox.testing.FakeRetroAchievementsDao
import com.emutoolbox.testing.InMemoryRetroAchievementsCredentialStore
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class RetroAchievementsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val store = InMemoryRetroAchievementsCredentialStore()
    private val credentials = RetroAchievementsCredentials(store)
    private val dao = FakeRetroAchievementsDao()
    private val clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC)

    private var consoleCalls = 0
    private var gameCalls = 0
    private var consolesResult: RetroAchievementsResult<List<RaConsole>>? = null

    private val snes = RaConsole(3, "SNES")
    private val gameBoy = RaConsole(4, "Game Boy")
    private val snesGames = listOf(
        RaGameSummary(355, 3, "The Legend of Zelda: A Link to the Past", "SNES", "/Images/355.png", 50, 400),
        RaGameSummary(228, 3, "Super Mario World", "SNES", "/Images/228.png", 89, 600),
    )

    private val service = object : RetroAchievementsService {
        override suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>> {
            consoleCalls++
            return consolesResult ?: RetroAchievementsResult.Success(listOf(gameBoy, snes))
        }

        override suspend fun getGamesForConsole(
            consoleId: Int,
            consoleName: String,
        ): RetroAchievementsResult<List<RaGameSummary>> {
            gameCalls++
            return RetroAchievementsResult.Success(if (consoleId == 3) snesGames else emptyList())
        }

        override suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails> =
            RetroAchievementsResult.Failure(RetroAchievementsError.NotFound)

        override suspend fun getAchievementComments(
            achievementId: Int,
            offset: Int,
            count: Int,
        ): RetroAchievementsResult<RaCommentsPage> =
            RetroAchievementsResult.Success(RaCommentsPage(emptyList(), 0))
    }

    private val repository = RetroAchievementsRepository(service, dao, clock)

    private fun viewModel() = RetroAchievementsViewModel(credentials, repository, mainDispatcherRule.dispatcher)

    @Test
    fun `signed out makes zero network requests`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.loadingAccount)
        assertFalse(vm.uiState.value.signedIn)
        assertEquals(0, consoleCalls)
        assertEquals(0, gameCalls)
    }

    @Test
    fun `signed in loads consoles, selects platform, filters games and preserves state across tabs`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.stored = StoredRetroAchievementsCredentials("RetroPlayer", "ra_key")
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            assertTrue(vm.uiState.value.signedIn)
            assertEquals(RetroAchievementsTab.SEARCH, vm.uiState.value.selectedTab)
            assertEquals(listOf(gameBoy, snes), vm.uiState.value.consoles)
            assertEquals(1, consoleCalls)

            vm.selectConsole(snes)
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.games.size)
            assertEquals(1, gameCalls)

            vm.updateSearchQuery("zelda")
            advanceUntilIdle()
            assertEquals(listOf(355), vm.uiState.value.games.map { it.id })

            vm.selectTab(RetroAchievementsTab.FAVORITES)
            advanceUntilIdle()
            assertEquals(RetroAchievementsTab.FAVORITES, vm.uiState.value.selectedTab)

            vm.selectTab(RetroAchievementsTab.SEARCH)
            advanceUntilIdle()
            assertEquals(snes, vm.uiState.value.selectedConsole)
            assertEquals("zelda", vm.uiState.value.searchQuery)
            assertEquals(listOf(355), vm.uiState.value.games.map { it.id })
        }

    @Test
    fun `refreshSelectedConsole forces a refetch and removeFavoriteAchievement deletes local entry`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.stored = StoredRetroAchievementsCredentials("RetroPlayer", "ra_key")
            repository.setAchievementFavorite(
                FavoriteAchievement(1001, 355, "Zelda", "SNES", "Master Sword", "Pull it", "1001", 10),
                true,
            )
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            vm.selectConsole(snes)
            advanceUntilIdle()
            assertEquals(1, gameCalls)

            vm.refreshSelectedConsole()
            advanceUntilIdle()
            assertEquals(2, gameCalls)

            assertEquals(1, vm.uiState.value.favoriteAchievements.size)
            vm.removeFavoriteAchievement(1001)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.favoriteAchievements.isEmpty())
        }

    @Test
    fun `invalid credentials error flags sessionExpired when signed out`() =
        runTest(mainDispatcherRule.dispatcher) {
            store.stored = StoredRetroAchievementsCredentials("RetroPlayer", "revoked_key")
            consolesResult = RetroAchievementsResult.Failure(RetroAchievementsError.InvalidCredentials)
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            credentials.invalidate("revoked_key")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.signedIn)
            assertTrue(vm.uiState.value.sessionExpired)

            consolesResult = null
            credentials.save("RetroPlayer", "fresh_key")
            advanceUntilIdle()

            assertTrue(vm.uiState.value.signedIn)
            assertFalse(vm.uiState.value.sessionExpired)
        }
}
