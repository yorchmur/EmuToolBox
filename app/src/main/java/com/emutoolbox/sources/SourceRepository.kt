package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.parseGitHubSource
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject

sealed interface AddSourceResult {
    data class Added(val id: Long) : AddSourceResult
    data object BlankInput : AddSourceResult
    data object InvalidUrl : AddSourceResult
    data object Duplicate : AddSourceResult
}

class SourceRepository @Inject constructor(
    private val dao: SourceDao,
    private val clock: Clock,
) {
    fun observeSources(): Flow<List<SourceEntity>> = dao.observeAll()

    suspend fun add(name: String, source: String): AddSourceResult {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || source.isBlank()) return AddSourceResult.BlankInput
        val repo = parseGitHubSource(source) ?: return AddSourceResult.InvalidUrl
        if (dao.existsByRepoKey(repo.repoKey)) return AddSourceResult.Duplicate
        val entity = SourceEntity(
            name = trimmedName,
            owner = repo.owner,
            repo = repo.repo,
            url = repo.url,
            repoKey = repo.repoKey,
            createdAt = clock.millis(),
        )
        return try {
            AddSourceResult.Added(dao.insert(entity))
        } catch (_: SQLiteConstraintException) {
            // Saved concurrently between the check and the insert; the unique index caught it.
            AddSourceResult.Duplicate
        }
    }

    /** Removing the source cascades to its panel and stored release assets. */
    suspend fun delete(id: Long) = dao.deleteById(id)
}
