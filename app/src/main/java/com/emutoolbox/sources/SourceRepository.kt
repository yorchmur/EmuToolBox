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

sealed interface UpdateSourceResult {
    data object Updated : UpdateSourceResult
    data object BlankInput : UpdateSourceResult
    data object InvalidUrl : UpdateSourceResult
    data object Duplicate : UpdateSourceResult
    data object NotFound : UpdateSourceResult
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

    suspend fun get(id: Long): SourceEntity? = dao.getById(id)

    /**
     * Saves an edit with the same rules as [add]; the source is not its own duplicate. Pointing it at
     * another repository clears the release information stored for the old one.
     */
    suspend fun update(id: Long, name: String, source: String): UpdateSourceResult {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || source.isBlank()) return UpdateSourceResult.BlankInput
        val repo = parseGitHubSource(source) ?: return UpdateSourceResult.InvalidUrl
        val current = dao.getById(id) ?: return UpdateSourceResult.NotFound
        val repoChanged = repo.repoKey != current.repoKey
        if (repoChanged && dao.existsByRepoKey(repo.repoKey)) return UpdateSourceResult.Duplicate
        val entity = current.copy(
            name = trimmedName,
            owner = repo.owner,
            repo = repo.repo,
            url = repo.url,
            repoKey = repo.repoKey,
        )
        return try {
            if (dao.updateSource(entity, repoChanged)) UpdateSourceResult.Updated else UpdateSourceResult.NotFound
        } catch (_: SQLiteConstraintException) {
            // Saved concurrently between the check and the update; the unique index caught it.
            UpdateSourceResult.Duplicate
        }
    }

    /** Removing the source cascades to its panel and stored release assets. */
    suspend fun delete(id: Long) = dao.deleteById(id)
}
