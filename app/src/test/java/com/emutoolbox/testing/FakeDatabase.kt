package com.emutoolbox.testing

import android.database.sqlite.SQLiteConstraintException
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.data.db.PanelWithSource
import com.emutoolbox.data.db.PendingDownload
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory stand-in for the Room DAOs, with the same cascade and uniqueness rules. */
class FakeDatabase : SourceDao, PanelDao {
    val sources = MutableStateFlow<List<SourceEntity>>(emptyList())
    val panels = MutableStateFlow<Map<Long, PanelEntity>>(emptyMap())
    val assets = MutableStateFlow<List<ReleaseAssetEntity>>(emptyList())
    private var nextId = 1L

    fun panel(sourceId: Long): PanelEntity? = panels.value[sourceId]

    fun assetsOf(sourceId: Long): List<ReleaseAssetEntity> = assets.value.filter { it.sourceId == sourceId }

    fun putPanel(panel: PanelEntity) = panels.update { it + (panel.sourceId to panel) }

    // SourceDao

    override fun observeAll(): Flow<List<SourceEntity>> = sources.map { list -> list.sortedWith(sourceOrder) }

    override suspend fun getAll(): List<SourceEntity> = sources.value.sortedWith(sourceOrder)

    override suspend fun getById(id: Long): SourceEntity? = sources.value.firstOrNull { it.id == id }

    override suspend fun existsByRepoKey(repoKey: String): Boolean = sources.value.any { it.repoKey == repoKey }

    override suspend fun insert(source: SourceEntity): Long {
        if (sources.value.any { it.repoKey == source.repoKey }) throw SQLiteConstraintException("UNIQUE repoKey")
        val id = nextId++
        sources.update { it + source.copy(id = id) }
        return id
    }

    override suspend fun insertAll(sources: List<SourceEntity>) {
        val keys = this.sources.value.map { it.repoKey }.toMutableSet()
        if (sources.any { !keys.add(it.repoKey) }) throw SQLiteConstraintException("UNIQUE repoKey")
        val saved = sources.map { it.copy(id = nextId++) }
        this.sources.update { it + saved }
    }

    override suspend fun deleteById(id: Long) {
        sources.update { list -> list.filterNot { it.id == id } }
        panels.update { it - id }
        assets.update { list -> list.filterNot { it.sourceId == id } }
    }

    override suspend fun updateRow(
        id: Long,
        name: String,
        host: String,
        owner: String,
        repo: String,
        url: String,
        repoKey: String,
        tags: String,
        includePrereleases: Boolean,
    ): Int {
        if (sources.value.none { it.id == id }) return 0
        if (sources.value.any { it.id != id && it.repoKey == repoKey }) throw SQLiteConstraintException("UNIQUE repoKey")
        sources.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(
                        name = name, host = host, owner = owner, repo = repo, url = url, repoKey = repoKey,
                        tags = tags,
                        includePrereleases = includePrereleases,
                    )
                } else {
                    it
                }
            }
        }
        return 1
    }

    override suspend fun resetPanel(sourceId: Long) {
        updatePanel(sourceId) { PanelEntity(sourceId) }
    }

    override suspend fun deleteAssetsOf(sourceId: Long) = deleteAssets(sourceId)

    // PanelDao

    override fun observePanels(): Flow<List<PanelWithSource>> = combine(sources, panels) { sources, panels ->
        sources.sortedWith(sourceOrder).mapNotNull { s ->
            panels[s.id]?.let { PanelWithSource(it, s.name, s.url, s.tags, s.host) }
        }
    }

    override fun observePanel(sourceId: Long): Flow<PanelWithSource?> = combine(sources, panels) { sources, panels ->
        val source = sources.firstOrNull { it.id == sourceId }
        val panel = panels[sourceId]
        if (source != null && panel != null) {
            PanelWithSource(panel, source.name, source.url, source.tags, source.host)
        } else {
            null
        }
    }

    override fun observeAssets(sourceId: Long): Flow<List<ReleaseAssetEntity>> =
        assets.map { list -> list.filter { it.sourceId == sourceId } }

    override suspend fun deleteOrphanPanels() {
        val ids = sources.value.map { it.id }.toSet()
        panels.update { map -> map.filterKeys { it in ids } }
    }

    override suspend fun createMissingPanels() {
        panels.update { map -> map + sources.value.filter { it.id !in map }.associate { it.id to PanelEntity(it.id) } }
    }

    override suspend fun updateSuccess(
        sourceId: Long,
        repoKey: String,
        tag: String,
        releaseUrl: String,
        checkedAt: Long,
    ): Int =
        updatePanel(sourceId, onlyIf = { pointsAt(sourceId, repoKey) }) {
            it.copy(
                latestTag = tag,
                releaseUrl = releaseUrl,
                checkedAt = checkedAt,
                errorKind = null,
                errorDetail = null,
                rateLimitResetAt = null,
            )
        }

    override suspend fun deleteAssets(sourceId: Long) {
        assets.update { list -> list.filterNot { it.sourceId == sourceId } }
    }

    override suspend fun insertAssets(assets: List<ReleaseAssetEntity>) {
        this.assets.update { it + assets }
    }

    override suspend fun recordFailure(
        sourceId: Long,
        repoKey: String,
        kind: PanelErrorKind,
        detail: String?,
        rateLimitResetAt: Long?,
        checkedAt: Long,
    ) {
        updatePanel(sourceId, onlyIf = { pointsAt(sourceId, repoKey) }) {
            it.copy(errorKind = kind, errorDetail = detail, rateLimitResetAt = rateLimitResetAt, checkedAt = checkedAt)
        }
    }

    override suspend fun setPendingDownload(sourceId: Long, downloadId: Long, tag: String) {
        updatePanel(sourceId) { it.copy(pendingDownloadId = downloadId, pendingTag = tag) }
    }

    override suspend fun getPendingDownloads(): List<PendingDownload> = panels.value.values.mapNotNull { panel ->
        val id = panel.pendingDownloadId ?: return@mapNotNull null
        val source = sources.value.firstOrNull { it.id == panel.sourceId } ?: return@mapNotNull null
        PendingDownload(panel.sourceId, id, panel.pendingTag, source.name)
    }

    override suspend fun completePendingDownload(sourceId: Long, downloadId: Long) {
        updatePanel(sourceId, onlyIf = { it.pendingDownloadId == downloadId }) {
            it.copy(previousTag = it.pendingTag, pendingDownloadId = null, pendingTag = null)
        }
    }

    override suspend fun clearPendingDownload(sourceId: Long, downloadId: Long) {
        updatePanel(sourceId, onlyIf = { it.pendingDownloadId == downloadId }) {
            it.copy(pendingDownloadId = null, pendingTag = null)
        }
    }

    private fun updatePanel(
        sourceId: Long,
        onlyIf: (PanelEntity) -> Boolean = { true },
        change: (PanelEntity) -> PanelEntity,
    ): Int {
        var updated = 0
        panels.update { map ->
            val panel = map[sourceId]
            if (panel == null || !onlyIf(panel)) {
                map
            } else {
                updated = 1
                map + (sourceId to change(panel))
            }
        }
        return updated
    }

    private fun pointsAt(sourceId: Long, repoKey: String) =
        sources.value.any { it.id == sourceId && it.repoKey == repoKey }

    /** As the DAOs' `ORDER BY name COLLATE NOCASE, createdAt, id`. */
    private val sourceOrder = compareBy<SourceEntity>({ asciiLowercase(it.name) }, { it.createdAt }, { it.id })

    /** SQLite's NOCASE folds only `A`–`Z`; `lowercase()` would also fold letters such as "É". */
    private fun asciiLowercase(s: String) = String(CharArray(s.length) { i -> s[i].let { if (it in 'A'..'Z') it + 32 else it } })
}
