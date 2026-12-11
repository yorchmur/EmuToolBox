package com.emutoolbox.retroachievements

import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import com.emutoolbox.testing.FakeRetroAchievementsDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class RetroAchievementsRepositoryTest {
    private val dao = FakeRetroAchievementsDao()
    private val clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC)

    private var consoleFetches = 0
    private var gameListFetches = 0
    private var consolesResponse: RetroAchievementsResult<List<RaConsole>> =
        RetroAchievementsResult.Success(listOf(RaConsole(3, "SNES"), RaConsole(4, "Game Boy")))
    private var gamesResponse: RetroAchievementsResult<List<RaGameSummary>> =
        RetroAchievementsResult.Success(
            listOf(
                RaGameSummary(355, 3, "The Legend of Zelda: A Link to the Past", "SNES", "/Images/355.png", 50, 400),
                RaGameSummary(228, 3, "Super Mario World", "SNES", "/Images/228.png", 89, 600),
            ),
        )

    private val service = object : RetroAchievementsService {
        override suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>> {
            consoleFetches++
            return consolesResponse
        }

        override suspend fun getGamesForConsole(
            consoleId: Int,
            consoleName: String,
        ): RetroAchievementsResult<List<RaGameSummary>> {
            gameListFetches++
            return gamesResponse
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

    @Test
    fun `caches consoles and skips refetch unless forced`() = runTest {
        val first = repository.ensureConsoles()
        assertTrue(first is RetroAchievementsResult.Success)
        assertEquals(1, consoleFetches)

        val second = repository.ensureConsoles()
        assertTrue(second is RetroAchievementsResult.Success)
        assertEquals(1, consoleFetches)

        repository.ensureConsoles(forceRefresh = true)
        assertEquals(2, consoleFetches)
    }

    @Test
    fun `caches games per console and manual refresh preserves favorites`() = runTest {
        repository.setGameFavorite(FavoriteGame(355, "A Link to the Past", "SNES", "/Images/355.png"), true)
        repository.setAchievementFavorite(
            FavoriteAchievement(1001, 355, "A Link to the Past", "SNES", "Master Sword", "Pull the sword", "1001", 10),
            true,
        )

        repository.ensureGamesForConsole(3, "SNES")
        assertEquals(1, gameListFetches)

        // Second call uses cache.
        repository.ensureGamesForConsole(3, "SNES")
        assertEquals(1, gameListFetches)

        // Force refresh updates cache without touching favorites.
        gamesResponse = RetroAchievementsResult.Success(
            listOf(RaGameSummary(228, 3, "Super Mario World", "SNES", "/Images/228.png", 89, 600)),
        )
        repository.ensureGamesForConsole(3, "SNES", forceRefresh = true)
        assertEquals(2, gameListFetches)
        assertEquals(listOf(228), repository.observeGamesForConsole(3).first().map { it.id })
        assertTrue(repository.observeIsGameFavorite(355).first())
        assertEquals(setOf(1001), repository.observeFavoriteAchievementIdsForGame(355).first())
    }

    @Test
    fun `filterGames matches titles case-insensitively`() {
        val games = listOf(
            RaGameSummary(355, 3, "The Legend of Zelda: A Link to the Past", "SNES"),
            RaGameSummary(228, 3, "Super Mario World", "SNES"),
        )
        assertEquals(listOf(355), RetroAchievementsRepository.filterGames(games, "  zElDa ").map { it.id })
        assertEquals(listOf(355, 228), RetroAchievementsRepository.filterGames(games, "   ").map { it.id })
        assertTrue(RetroAchievementsRepository.filterGames(games, "Metroid").isEmpty())
    }

    @Test
    fun `favorite games and achievements can be added and removed`() = runTest {
        val favGame = FavoriteGame(355, "Zelda", "SNES", "/Images/355.png")
        val favAch = FavoriteAchievement(1001, 355, "Zelda", "SNES", "Master Sword", "Pull it", "1001", 10)

        repository.setGameFavorite(favGame, true)
        repository.setAchievementFavorite(favAch, true)
        assertTrue(repository.observeIsGameFavorite(355).first())
        assertEquals(listOf(favGame), repository.observeFavoriteGames().first())
        assertEquals(listOf(favAch), repository.observeFavoriteAchievements().first())

        repository.setGameFavorite(favGame, false)
        repository.setAchievementFavorite(favAch, false)
        assertFalse(repository.observeIsGameFavorite(355).first())
        assertTrue(repository.observeFavoriteGames().first().isEmpty())
        assertTrue(repository.observeFavoriteAchievements().first().isEmpty())
    }
}
