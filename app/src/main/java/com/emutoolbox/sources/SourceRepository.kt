package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.encodeTags
import com.emutoolbox.domain.parseGitHubSource
import com.emutoolbox.domain.parseTags
import com.emutoolbox.domain.tagsWithinLimits
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject

sealed interface AddSourceResult {
    data class Added(val id: Long) : AddSourceResult
    data object BlankInput : AddSourceResult
    data object InvalidUrl : AddSourceResult
    data object Duplicate : AddSourceResult

    /** More tags than `MAX_TAGS`, or one longer than `MAX_TAG_LENGTH`. */
    data object TagsTooMany : AddSourceResult
}

sealed interface UpdateSourceResult {
    data object Updated : UpdateSourceResult
    data object BlankInput : UpdateSourceResult
    data object InvalidUrl : UpdateSourceResult
    data object Duplicate : UpdateSourceResult
    data object NotFound : UpdateSourceResult

    /** As [AddSourceResult.TagsTooMany]. */
    data object TagsTooMany : UpdateSourceResult
}

class SourceRepository @Inject constructor(
    private val dao: SourceDao,
    private val clock: Clock,
) {
    fun observeSources(): Flow<List<SourceEntity>> = dao.observeAll()

    /** [tags] is the raw comma-separated input; it is saved normalised. */
    suspend fun add(
        name: String,
        source: String,
        tags: String = "",
        includePrereleases: Boolean = false,
    ): AddSourceResult {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || source.isBlank()) return AddSourceResult.BlankInput
        val repo = parseGitHubSource(source) ?: return AddSourceResult.InvalidUrl
        val tagList = parseTags(tags)
        if (!tagsWithinLimits(tagList)) return AddSourceResult.TagsTooMany
        if (dao.existsByRepoKey(repo.repoKey)) return AddSourceResult.Duplicate
        val entity = SourceEntity(
            name = trimmedName,
            owner = repo.owner,
            repo = repo.repo,
            url = repo.url,
            repoKey = repo.repoKey,
            createdAt = clock.millis(),
            tags = encodeTags(tagList),
            includePrereleases = includePrereleases,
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
     * another repository clears the release information stored for the old one; a tags or
     * pre-release change does not.
     */
    suspend fun update(
        id: Long,
        name: String,
        source: String,
        tags: String = "",
        includePrereleases: Boolean = false,
    ): UpdateSourceResult {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || source.isBlank()) return UpdateSourceResult.BlankInput
        val repo = parseGitHubSource(source) ?: return UpdateSourceResult.InvalidUrl
        val tagList = parseTags(tags)
        if (!tagsWithinLimits(tagList)) return UpdateSourceResult.TagsTooMany
        val current = dao.getById(id) ?: return UpdateSourceResult.NotFound
        val repoChanged = repo.repoKey != current.repoKey
        if (repoChanged && dao.existsByRepoKey(repo.repoKey)) return UpdateSourceResult.Duplicate
        val entity = current.copy(
            name = trimmedName,
            owner = repo.owner,
            repo = repo.repo,
            url = repo.url,
            repoKey = repo.repoKey,
            tags = encodeTags(tagList),
            includePrereleases = includePrereleases,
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
