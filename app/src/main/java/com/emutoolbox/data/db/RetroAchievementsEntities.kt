package com.emutoolbox.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "ra_console")
data class RaConsoleEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val iconUrl: String? = null,
    val updatedAt: Long,
)

@Entity(
    tableName = "ra_game",
    indices = [Index("consoleId")],
)
data class RaGameEntity(
    @PrimaryKey val id: Int,
    val consoleId: Int,
    val title: String,
    val consoleName: String,
    val imageIcon: String? = null,
    val numAchievements: Int = 0,
    val points: Int = 0,
    val cachedAt: Long,
)

@Entity(tableName = "ra_favorite_game")
data class RaFavoriteGameEntity(
    @PrimaryKey val gameId: Int,
    val title: String,
    val consoleName: String,
    val imageIcon: String? = null,
    val addedAt: Long,
)

@Entity(
    tableName = "ra_favorite_achievement",
    indices = [Index("gameId")],
)
data class RaFavoriteAchievementEntity(
    @PrimaryKey val achievementId: Int,
    val gameId: Int,
    val gameTitle: String,
    val consoleName: String,
    val title: String,
    val description: String,
    val badgeName: String? = null,
    val points: Int = 0,
    val addedAt: Long,
)
