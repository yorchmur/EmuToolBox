package com.emutoolbox.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RetroAchievementsDao {
    @Query("SELECT * FROM ra_console ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun observeConsoles(): Flow<List<RaConsoleEntity>>

    @Query("SELECT * FROM ra_console ORDER BY name COLLATE NOCASE ASC, id ASC")
    suspend fun getConsoles(): List<RaConsoleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsoles(consoles: List<RaConsoleEntity>)

    @Query("DELETE FROM ra_console")
    suspend fun clearConsoles()

    @Transaction
    suspend fun replaceConsoles(consoles: List<RaConsoleEntity>) {
        clearConsoles()
        insertConsoles(consoles)
    }

    @Query("SELECT * FROM ra_game WHERE consoleId = :consoleId ORDER BY title COLLATE NOCASE ASC, id ASC")
    fun observeGamesForConsole(consoleId: Int): Flow<List<RaGameEntity>>

    @Query("SELECT * FROM ra_game WHERE consoleId = :consoleId ORDER BY title COLLATE NOCASE ASC, id ASC")
    suspend fun getGamesForConsole(consoleId: Int): List<RaGameEntity>

    @Query("SELECT COUNT(*) FROM ra_game WHERE consoleId = :consoleId")
    suspend fun countGamesForConsole(consoleId: Int): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGames(games: List<RaGameEntity>)

    @Query("DELETE FROM ra_game WHERE consoleId = :consoleId")
    suspend fun clearGamesForConsole(consoleId: Int)

    @Transaction
    suspend fun replaceGamesForConsole(consoleId: Int, games: List<RaGameEntity>) {
        clearGamesForConsole(consoleId)
        insertGames(games)
    }

    @Query("SELECT * FROM ra_favorite_game ORDER BY title COLLATE NOCASE ASC, gameId ASC")
    fun observeFavoriteGames(): Flow<List<RaFavoriteGameEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM ra_favorite_game WHERE gameId = :gameId)")
    fun observeIsGameFavorite(gameId: Int): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoriteGame(game: RaFavoriteGameEntity)

    @Query("DELETE FROM ra_favorite_game WHERE gameId = :gameId")
    suspend fun deleteFavoriteGame(gameId: Int)

    @Query("SELECT * FROM ra_favorite_achievement ORDER BY addedAt DESC, achievementId ASC")
    fun observeFavoriteAchievements(): Flow<List<RaFavoriteAchievementEntity>>

    @Query("SELECT achievementId FROM ra_favorite_achievement WHERE gameId = :gameId")
    fun observeFavoriteAchievementIdsForGame(gameId: Int): Flow<List<Int>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoriteAchievement(achievement: RaFavoriteAchievementEntity)

    @Query("DELETE FROM ra_favorite_achievement WHERE achievementId = :achievementId")
    suspend fun deleteFavoriteAchievement(achievementId: Int)
}
