package com.emutoolbox.testing

import com.emutoolbox.data.db.RaConsoleEntity
import com.emutoolbox.data.db.RaFavoriteAchievementEntity
import com.emutoolbox.data.db.RaFavoriteGameEntity
import com.emutoolbox.data.db.RaGameEntity
import com.emutoolbox.data.db.RetroAchievementsDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [RetroAchievementsDao] for fast unit tests. */
class FakeRetroAchievementsDao : RetroAchievementsDao {
    private val consoles = MutableStateFlow<List<RaConsoleEntity>>(emptyList())
    private val games = MutableStateFlow<List<RaGameEntity>>(emptyList())
    private val favoriteGames = MutableStateFlow<List<RaFavoriteGameEntity>>(emptyList())
    private val favoriteAchievements = MutableStateFlow<List<RaFavoriteAchievementEntity>>(emptyList())

    override fun observeConsoles(): Flow<List<RaConsoleEntity>> = consoles.map { list ->
        list.sortedWith(compareBy<RaConsoleEntity> { it.name.lowercase() }.thenBy { it.id })
    }

    override suspend fun getConsoles(): List<RaConsoleEntity> =
        consoles.value.sortedWith(compareBy<RaConsoleEntity> { it.name.lowercase() }.thenBy { it.id })

    override suspend fun insertConsoles(consoles: List<RaConsoleEntity>) {
        val byId = this.consoles.value.associateBy { it.id }.toMutableMap()
        consoles.forEach { byId[it.id] = it }
        this.consoles.value = byId.values.toList()
    }

    override suspend fun clearConsoles() {
        consoles.value = emptyList()
    }

    override fun observeGamesForConsole(consoleId: Int): Flow<List<RaGameEntity>> = games.map { list ->
        list.filter { it.consoleId == consoleId }
            .sortedWith(compareBy<RaGameEntity> { it.title.lowercase() }.thenBy { it.id })
    }

    override suspend fun getGamesForConsole(consoleId: Int): List<RaGameEntity> =
        games.value.filter { it.consoleId == consoleId }
            .sortedWith(compareBy<RaGameEntity> { it.title.lowercase() }.thenBy { it.id })

    override suspend fun countGamesForConsole(consoleId: Int): Int =
        games.value.count { it.consoleId == consoleId }

    override suspend fun insertGames(games: List<RaGameEntity>) {
        val byId = this.games.value.associateBy { it.id }.toMutableMap()
        games.forEach { byId[it.id] = it }
        this.games.value = byId.values.toList()
    }

    override suspend fun clearGamesForConsole(consoleId: Int) {
        games.value = games.value.filterNot { it.consoleId == consoleId }
    }

    override fun observeFavoriteGames(): Flow<List<RaFavoriteGameEntity>> = favoriteGames.map { list ->
        list.sortedWith(compareBy<RaFavoriteGameEntity> { it.title.lowercase() }.thenBy { it.gameId })
    }

    override fun observeIsGameFavorite(gameId: Int): Flow<Boolean> = favoriteGames.map { list ->
        list.any { it.gameId == gameId }
    }

    override suspend fun upsertFavoriteGame(game: RaFavoriteGameEntity) {
        favoriteGames.value = favoriteGames.value.filterNot { it.gameId == game.gameId } + game
    }

    override suspend fun deleteFavoriteGame(gameId: Int) {
        favoriteGames.value = favoriteGames.value.filterNot { it.gameId == gameId }
    }

    override fun observeFavoriteAchievements(): Flow<List<RaFavoriteAchievementEntity>> =
        favoriteAchievements.map { list ->
            list.sortedWith(compareByDescending<RaFavoriteAchievementEntity> { it.addedAt }.thenBy { it.achievementId })
        }

    override fun observeFavoriteAchievementIdsForGame(gameId: Int): Flow<List<Int>> =
        favoriteAchievements.map { list -> list.filter { it.gameId == gameId }.map { it.achievementId } }

    override suspend fun upsertFavoriteAchievement(achievement: RaFavoriteAchievementEntity) {
        favoriteAchievements.value =
            favoriteAchievements.value.filterNot { it.achievementId == achievement.achievementId } + achievement
    }

    override suspend fun deleteFavoriteAchievement(achievementId: Int) {
        favoriteAchievements.value = favoriteAchievements.value.filterNot { it.achievementId == achievementId }
    }
}
