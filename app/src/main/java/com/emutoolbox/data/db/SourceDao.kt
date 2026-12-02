package com.emutoolbox.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {
    @Query("SELECT * FROM source ORDER BY name COLLATE NOCASE, createdAt, id")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM source ORDER BY name COLLATE NOCASE, createdAt, id")
    suspend fun getAll(): List<SourceEntity>

    @Query("SELECT * FROM source WHERE id = :id")
    suspend fun getById(id: Long): SourceEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM source WHERE repoKey = :repoKey)")
    suspend fun existsByRepoKey(repoKey: String): Boolean

    /** Throws `SQLiteConstraintException` when [SourceEntity.repoKey] is already saved. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(source: SourceEntity): Long

    /**
     * Saves a batch in one transaction: all of it or none of it. Throws `SQLiteConstraintException`,
     * with nothing saved, when any [SourceEntity.repoKey] is already saved or repeats in [sources].
     */
    @Transaction
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(sources: List<SourceEntity>)

    @Query("DELETE FROM source WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Leaves `id` and `createdAt` as they are; `createdAt` still breaks ties between equal names in the list order. */
    @Query(
        "UPDATE source SET name = :name, host = :host, owner = :owner, repo = :repo, url = :url, " +
            "repoKey = :repoKey, tags = :tags, includePrereleases = :includePrereleases WHERE id = :id",
    )
    suspend fun updateRow(
        id: Long,
        name: String,
        host: String,
        owner: String,
        repo: String,
        url: String,
        repoKey: String,
        tags: String,
        includePrereleases: Boolean,
    ): Int

    @Query(
        "UPDATE panel SET latestTag = NULL, releaseUrl = NULL, previousTag = NULL, checkedAt = NULL, " +
            "errorKind = NULL, errorDetail = NULL, rateLimitResetAt = NULL, " +
            "pendingDownloadId = NULL, pendingTag = NULL WHERE sourceId = :sourceId",
    )
    suspend fun resetPanel(sourceId: Long)

    @Query("DELETE FROM release_asset WHERE sourceId = :sourceId")
    suspend fun deleteAssetsOf(sourceId: Long)

    /**
     * Saves an edited source. When it now points at another repository, the release information
     * stored for the old one is cleared in the same transaction. Returns false when the source is
     * gone. Throws `SQLiteConstraintException` when the new [SourceEntity.repoKey] is already saved.
     */
    @Transaction
    suspend fun updateSource(source: SourceEntity, repoChanged: Boolean): Boolean {
        val updated = updateRow(
            source.id, source.name, source.host, source.owner, source.repo, source.url, source.repoKey, source.tags,
            source.includePrereleases,
        )
        if (updated == 0) return false
        if (repoChanged) {
            resetPanel(source.id)
            deleteAssetsOf(source.id)
        }
        return true
    }
}
