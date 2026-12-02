package com.emutoolbox.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** A check result applies only while the source still points at the repository checked. */
private const val SAME_REPO = "EXISTS (SELECT 1 FROM source WHERE id = :sourceId AND repoKey = :repoKey)"

@Dao
interface PanelDao {
    @Query(
        "SELECT panel.*, source.name AS name, source.url AS url, source.tags AS tags, source.host AS host " +
            "FROM panel INNER JOIN source ON source.id = panel.sourceId " +
            "ORDER BY source.name COLLATE NOCASE, source.createdAt, source.id",
    )
    fun observePanels(): Flow<List<PanelWithSource>>

    @Query(
        "SELECT panel.*, source.name AS name, source.url AS url, source.tags AS tags, source.host AS host " +
            "FROM panel INNER JOIN source ON source.id = panel.sourceId WHERE panel.sourceId = :sourceId",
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
            "errorKind = NULL, errorDetail = NULL, rateLimitResetAt = NULL WHERE sourceId = :sourceId " +
            "AND $SAME_REPO",
    )
    suspend fun updateSuccess(sourceId: Long, repoKey: String, tag: String, releaseUrl: String, checkedAt: Long): Int

    @Query("DELETE FROM release_asset WHERE sourceId = :sourceId")
    suspend fun deleteAssets(sourceId: Long)

    @Insert
    suspend fun insertAssets(assets: List<ReleaseAssetEntity>)

    /**
     * Stores a successful check of [repoKey]. Does nothing when the panel (and so the source) is gone,
     * or when the source no longer points at [repoKey].
     */
    @Transaction
    suspend fun recordSuccess(
        sourceId: Long,
        repoKey: String,
        tag: String,
        releaseUrl: String,
        checkedAt: Long,
        assets: List<ReleaseAssetEntity>,
    ) {
        if (updateSuccess(sourceId, repoKey, tag, releaseUrl, checkedAt) == 0) return
        deleteAssets(sourceId)
        insertAssets(assets)
    }

    /** Stores a failed check of [repoKey], keeping the last known release; skipped like [recordSuccess]. */
    @Query(
        "UPDATE panel SET errorKind = :kind, errorDetail = :detail, rateLimitResetAt = :rateLimitResetAt, " +
            "checkedAt = :checkedAt WHERE sourceId = :sourceId AND $SAME_REPO",
    )
    suspend fun recordFailure(
        sourceId: Long,
        repoKey: String,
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
