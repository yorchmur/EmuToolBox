package com.emutoolbox.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PanelDao {
    @Query(
        "SELECT panel.*, source.name AS name, source.url AS url FROM panel " +
            "INNER JOIN source ON source.id = panel.sourceId ORDER BY source.createdAt, source.id",
    )
    fun observePanels(): Flow<List<PanelWithSource>>

    @Query(
        "SELECT panel.*, source.name AS name, source.url AS url FROM panel " +
            "INNER JOIN source ON source.id = panel.sourceId WHERE panel.sourceId = :sourceId",
    )
    fun observePanel(sourceId: Long): Flow<PanelWithSource?>

    @Query("SELECT * FROM release_asset WHERE sourceId = :sourceId ORDER BY id")
    fun observeAssets(sourceId: Long): Flow<List<ReleaseAssetEntity>>

    @Query("DELETE FROM panel WHERE sourceId NOT IN (SELECT id FROM source)")
    suspend fun deleteOrphanPanels()

    @Query("INSERT OR IGNORE INTO panel (sourceId) SELECT id FROM source")
    suspend fun createMissingPanels()

    @Query(
        "UPDATE panel SET latestTag = :tag, releaseUrl = :releaseUrl, checkedAt = :checkedAt, " +
            "errorKind = NULL, errorDetail = NULL, rateLimitResetAt = NULL WHERE sourceId = :sourceId",
    )
    suspend fun updateSuccess(sourceId: Long, tag: String, releaseUrl: String, checkedAt: Long): Int

    @Query("DELETE FROM release_asset WHERE sourceId = :sourceId")
    suspend fun deleteAssets(sourceId: Long)

    @Insert
    suspend fun insertAssets(assets: List<ReleaseAssetEntity>)

    /** Stores a successful check. Does nothing when the panel (and so the source) is gone. */
    @Transaction
    suspend fun recordSuccess(
        sourceId: Long,
        tag: String,
        releaseUrl: String,
        checkedAt: Long,
        assets: List<ReleaseAssetEntity>,
    ) {
        if (updateSuccess(sourceId, tag, releaseUrl, checkedAt) == 0) return
        deleteAssets(sourceId)
        insertAssets(assets)
    }

    /** Stores a failed check, keeping the last known release. */
    @Query(
        "UPDATE panel SET errorKind = :kind, errorDetail = :detail, rateLimitResetAt = :rateLimitResetAt, " +
            "checkedAt = :checkedAt WHERE sourceId = :sourceId",
    )
    suspend fun recordFailure(
        sourceId: Long,
        kind: PanelErrorKind,
        detail: String?,
        rateLimitResetAt: Long?,
        checkedAt: Long,
    )

    @Query("UPDATE panel SET pendingDownloadId = :downloadId, pendingTag = :tag WHERE sourceId = :sourceId")
    suspend fun setPendingDownload(sourceId: Long, downloadId: Long, tag: String)

    @Query(
        "SELECT panel.sourceId AS sourceId, panel.pendingDownloadId AS downloadId, " +
            "panel.pendingTag AS tag, source.name AS name FROM panel " +
            "INNER JOIN source ON source.id = panel.sourceId WHERE panel.pendingDownloadId IS NOT NULL",
    )
    suspend fun getPendingDownloads(): List<PendingDownload>

    @Query(
        "UPDATE panel SET previousTag = pendingTag, pendingDownloadId = NULL, pendingTag = NULL " +
            "WHERE sourceId = :sourceId AND pendingDownloadId = :downloadId",
    )
    suspend fun completePendingDownload(sourceId: Long, downloadId: Long)

    @Query(
        "UPDATE panel SET pendingDownloadId = NULL, pendingTag = NULL " +
            "WHERE sourceId = :sourceId AND pendingDownloadId = :downloadId",
    )
    suspend fun clearPendingDownload(sourceId: Long, downloadId: Long)
}
