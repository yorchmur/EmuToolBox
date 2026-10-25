package com.emutoolbox.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {
    @Query("SELECT * FROM source ORDER BY createdAt, id")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM source ORDER BY createdAt, id")
    suspend fun getAll(): List<SourceEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM source WHERE repoKey = :repoKey)")
    suspend fun existsByRepoKey(repoKey: String): Boolean

    /** Throws `SQLiteConstraintException` when [SourceEntity.repoKey] is already saved. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(source: SourceEntity): Long

    @Query("DELETE FROM source WHERE id = :id")
    suspend fun deleteById(id: Long)
}
