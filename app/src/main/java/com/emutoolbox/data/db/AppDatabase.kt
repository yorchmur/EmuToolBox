package com.emutoolbox.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SourceEntity::class,
        PanelEntity::class,
        ReleaseAssetEntity::class,
        RaConsoleEntity::class,
        RaGameEntity::class,
        RaFavoriteGameEntity::class,
        RaFavoriteAchievementEntity::class,
    ],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sourceDao(): SourceDao
    abstract fun panelDao(): PanelDao
    abstract fun retroAchievementsDao(): RetroAchievementsDao

    companion object {
        const val NAME = "emutoolbox.db"
    }
}
