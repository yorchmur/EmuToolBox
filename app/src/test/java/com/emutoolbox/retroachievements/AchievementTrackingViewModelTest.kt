package com.emutoolbox.retroachievements

import androidx.lifecycle.SavedStateHandle
import com.emutoolbox.domain.RaComment
import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import com.emutoolbox.testing.FakeRetroAchievementsDao
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class AchievementTrackingViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val dao = FakeRetroAchievementsDao()
    private val clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC)

    private var commentsHandler: (offset: Int) -> RetroAchievementsResult<RaCommentsPage> = { offset ->
        if (offset == 0) {
            RetroAchievementsResult.Success(
                RaCommentsPage(
                    comments = listOf(RaComment("Alice", "2026-01-01T00:00:00Z", "First tip")),
                    total = 2,
                ),
            )
        } else {
            RetroAchievementsResult.Success(
                RaCommentsPage(
                    comments = listOf(RaComment("Bob", "2026-01-02T00:00:00Z", "Second tip")),
                    total = 2,
                ),
            )
        }
    }

    private val service = object : RetroAchievementsService {
        override suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>> =
            RetroAchievementsResult.Success(emptyList())

        override suspend fun getGamesForConsole(
            consoleId: Int,
            consoleName: String,
        ): RetroAchievementsResult<List<RaGameSummary>> =
            RetroAchievementsResult.Success(emptyList())

        override suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails> =
            RetroAchievementsResult.Failure(RetroAchievementsError.NotFound)

        override suspend fun getAchievementComments(
            achievementId: Int,
            offset: Int,
            count: Int,
        ): RetroAchievementsResult<RaCommentsPage> = commentsHandler(offset)
    }

    private val repository = RetroAchievementsRepository(service, dao, clock)

    private fun viewModel() = AchievementTrackingViewModel(
        savedStateHandle = SavedStateHandle(
            mapOf(
                "achievementId" to 1001,
                "gameId" to 355,
                "title" to "Master Sword",
                "description" to "Pull the Master Sword from the pedestal.",
                "badgeName" to "1001",
            ),
        ),
        repository = repository,
    )

    @Test
    fun `loads initial comments and paginates with loadMore`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.loadingComments)
        assertEquals("Master Sword", vm.uiState.value.title)
        assertEquals("Pull the Master Sword from the pedestal.", vm.uiState.value.description)
        assertEquals(listOf("First tip"), vm.uiState.value.comments.map { it.text })
        assertTrue(vm.uiState.value.hasMore)

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("First tip", "Second tip"), vm.uiState.value.comments.map { it.text })
        assertFalse(vm.uiState.value.hasMore)
    }

    @Test
    fun `keeps achievement title and description visible on comments error and recovers on retry`() =
        runTest(mainDispatcherRule.dispatcher) {
            commentsHandler = { RetroAchievementsResult.Failure(RetroAchievementsError.NoNetwork) }
            val vm = viewModel()
            advanceUntilIdle()

            assertEquals("Master Sword", vm.uiState.value.title)
            assertEquals("Pull the Master Sword from the pedestal.", vm.uiState.value.description)
            assertEquals(RetroAchievementsError.NoNetwork, vm.uiState.value.error)

            commentsHandler = {
                RetroAchievementsResult.Success(
                    RaCommentsPage(listOf(RaComment("Alice", "2026-01-01T00:00:00Z", "Recovered")), total = 1),
                )
            }
            vm.retry()
            advanceUntilIdle()

            assertNull(vm.uiState.value.error)
            assertEquals(listOf("Recovered"), vm.uiState.value.comments.map { it.text })
        }
}
