package com.emutoolbox.retroachievements

import com.emutoolbox.data.db.RaConsoleEntity
import com.emutoolbox.data.db.RaFavoriteAchievementEntity
import com.emutoolbox.data.db.RaFavoriteGameEntity
import com.emutoolbox.data.db.RaGameEntity
import com.emutoolbox.data.db.RetroAchievementsDao
import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

data class FavoriteGame(
    val gameId: Int,
    val title: String,
    val consoleName: String,
    val imageIcon: String? = null,
)

data class FavoriteAchievement(
    val achievementId: Int,
    val gameId: Int,
    val gameTitle: String,
    val consoleName: String,
    val title: String,
    val description: String,
    val badgeName: String? = null,
    val points: Int = 0,
)

@Singleton
class RetroAchievementsRepository @Inject constructor(
    private val service: RetroAchievementsService,
    private val dao: RetroAchievementsDao,
    private val clock: Clock,
) {
    fun observeConsoles(): Flow<List<RaConsole>> = dao.observeConsoles().map { list ->
        list.map { RaConsole(id = it.id, name = it.name, iconUrl = it.iconUrl) }
    }

    /** Returns cached consoles when available unless [forceRefresh] is true. */
    suspend fun ensureConsoles(forceRefresh: Boolean = false): RetroAchievementsResult<List<RaConsole>> {
        if (!forceRefresh) {
            val cached = dao.getConsoles()
            if (cached.isNotEmpty()) {
                return RetroAchievementsResult.Success(
                    cached.map { RaConsole(id = it.id, name = it.name, iconUrl = it.iconUrl) },
                )
            }
        }
        return when (val result = service.getConsoles()) {
            is RetroAchievementsResult.Failure -> result
            is RetroAchievementsResult.Success -> {
                val now = clock.millis()
                dao.replaceConsoles(
                    result.data.map { RaConsoleEntity(id = it.id, name = it.name, iconUrl = it.iconUrl, updatedAt = now) },
                )
                result
            }
        }
    }

    fun observeGamesForConsole(consoleId: Int): Flow<List<RaGameSummary>> =
        dao.observeGamesForConsole(consoleId).map { list ->
            list.map { it.toSummary() }
        }

    /** Returns cached games for [consoleId] when present unless [forceRefresh] is true. */
    suspend fun ensureGamesForConsole(
        consoleId: Int,
        consoleName: String,
        forceRefresh: Boolean = false,
    ): RetroAchievementsResult<List<RaGameSummary>> {
        if (!forceRefresh) {
            val cached = dao.getGamesForConsole(consoleId)
            if (cached.isNotEmpty()) {
                return RetroAchievementsResult.Success(cached.map { it.toSummary() })
            }
        }
        return when (val result = service.getGamesForConsole(consoleId, consoleName)) {
            is RetroAchievementsResult.Failure -> result
            is RetroAchievementsResult.Success -> {
                val now = clock.millis()
                dao.replaceGamesForConsole(
                    consoleId = consoleId,
                    games = result.data.map {
                        RaGameEntity(
                            id = it.id,
                            consoleId = consoleId,
                            title = it.title,
                            consoleName = it.consoleName.ifBlank { consoleName },
                            imageIcon = it.imageIcon,
                            numAchievements = it.numAchievements,
                            points = it.points,
                            cachedAt = now,
                        )
                    },
                )
                result
            }
        }
    }

    suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails> = service.getGameDetails(gameId)

    suspend fun getAchievementComments(
        achievementId: Int,
        offset: Int = 0,
        count: Int = 100,
    ): RetroAchievementsResult<RaCommentsPage> = service.getAchievementComments(achievementId, offset, count)

    fun observeFavoriteGames(): Flow<List<FavoriteGame>> = dao.observeFavoriteGames().map { list ->
        list.map {
            FavoriteGame(
                gameId = it.gameId,
                title = it.title,
                consoleName = it.consoleName,
                imageIcon = it.imageIcon,
            )
        }
    }

    fun observeIsGameFavorite(gameId: Int): Flow<Boolean> = dao.observeIsGameFavorite(gameId)

    suspend fun setGameFavorite(game: FavoriteGame, favorite: Boolean) {
        if (favorite) {
            dao.upsertFavoriteGame(
                RaFavoriteGameEntity(
                    gameId = game.gameId,
                    title = game.title,
                    consoleName = game.consoleName,
                    imageIcon = game.imageIcon,
                    addedAt = clock.millis(),
                ),
            )
        } else {
            dao.deleteFavoriteGame(game.gameId)
        }
    }

    fun observeFavoriteAchievements(): Flow<List<FavoriteAchievement>> = dao.observeFavoriteAchievements().map { list ->
        list.map {
            FavoriteAchievement(
                achievementId = it.achievementId,
                gameId = it.gameId,
                gameTitle = it.gameTitle,
                consoleName = it.consoleName,
                title = it.title,
                description = it.description,
                badgeName = it.badgeName,
                points = it.points,
            )
        }
    }

    fun observeFavoriteAchievementIdsForGame(gameId: Int): Flow<Set<Int>> =
        dao.observeFavoriteAchievementIdsForGame(gameId).map { it.toSet() }

    suspend fun setAchievementFavorite(achievement: FavoriteAchievement, favorite: Boolean) {
        if (favorite) {
            dao.upsertFavoriteAchievement(
                RaFavoriteAchievementEntity(
                    achievementId = achievement.achievementId,
                    gameId = achievement.gameId,
                    gameTitle = achievement.gameTitle,
                    consoleName = achievement.consoleName,
                    title = achievement.title,
                    description = achievement.description,
                    badgeName = achievement.badgeName,
                    points = achievement.points,
                    addedAt = clock.millis(),
                ),
            )
        } else {
            dao.deleteFavoriteAchievement(achievement.achievementId)
        }
    }

    suspend fun removeFavoriteAchievement(achievementId: Int) {
        dao.deleteFavoriteAchievement(achievementId)
    }

    private fun RaGameEntity.toSummary() = RaGameSummary(
        id = id,
        consoleId = consoleId,
        title = title,
        consoleName = consoleName,
        imageIcon = imageIcon,
        numAchievements = numAchievements,
        points = points,
    )

    companion object {
        /** Case-insensitive title substring filter; blank query returns all games. */
        fun filterGames(games: List<RaGameSummary>, query: String): List<RaGameSummary> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return games
            return games.filter { it.title.contains(trimmed, ignoreCase = true) }
        }
    }
}
