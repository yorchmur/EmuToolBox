package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.RawEntry
import com.emutoolbox.domain.SourceEntryDto
import com.emutoolbox.domain.decodeTags
import com.emutoolbox.domain.encodeSourcesFile
import com.emutoolbox.domain.encodeTags
import com.emutoolbox.domain.parseSourceUrl
import com.emutoolbox.domain.parseTags
import com.emutoolbox.domain.tagsWithinLimits
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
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

/** A sources file's text and how many sources it holds. */
data class SourcesExport(val text: String, val count: Int)

sealed interface ImportResult {
    data class Imported(val added: Int, val alreadySaved: Int, val invalid: Int) : ImportResult

    /** Saving failed; nothing from the file was saved. */
    data object Failed : ImportResult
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
        val repo = parseSourceUrl(source) ?: return AddSourceResult.InvalidUrl
        val tagList = parseTags(tags)
        if (!tagsWithinLimits(tagList)) return AddSourceResult.TagsTooMany
        if (dao.existsByRepoKey(repo.repoKey)) return AddSourceResult.Duplicate
        val entity = SourceEntity(
            name = trimmedName,
            host = repo.host.domain,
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
        val repo = parseSourceUrl(source) ?: return UpdateSourceResult.InvalidUrl
        val tagList = parseTags(tags)
        if (!tagsWithinLimits(tagList)) return UpdateSourceResult.TagsTooMany
        val current = dao.getById(id) ?: return UpdateSourceResult.NotFound
        val repoChanged = repo.repoKey != current.repoKey
        if (repoChanged && dao.existsByRepoKey(repo.repoKey)) return UpdateSourceResult.Duplicate
        val entity = current.copy(
            name = trimmedName,
            host = repo.host.domain,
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

    /**
     * Every saved source, in list order, as a sources file. Only the four entry fields are written:
     * no ids, creation times or release information.
     */
    suspend fun exportText(): SourcesExport {
        val entries = dao.getAll().map {
            SourceEntryDto(
                name = it.name,
                source = it.url,
                tags = decodeTags(it.tags),
                includePrereleases = it.includePrereleases,
            )
        }
        return SourcesExport(encodeSourcesFile(entries, Instant.now(clock)), entries.size)
    }

    /**
     * Adds the valid, new [entries] with the same rules as [add], all in one transaction. Entries for
     * a repository that is saved, or that came earlier in [entries], are skipped and leave the saved
     * source untouched. Added sources keep the order of [entries] among equal names.
     */
    suspend fun import(entries: List<RawEntry>): ImportResult {
        val seenKeys = dao.getAll().map { it.repoKey }.toMutableSet()
        val now = clock.millis()
        val toAdd = mutableListOf<SourceEntity>()
        var alreadySaved = 0
        var invalid = 0
        for (entry in entries) {
            val entity = (entry as? RawEntry.Valid)?.let { newEntity(it, now + toAdd.size) }
            when {
                entity == null -> invalid++
                !seenKeys.add(entity.repoKey) -> alreadySaved++
                else -> toAdd += entity
            }
        }
        if (toAdd.isNotEmpty()) {
            try {
                dao.insertAll(toAdd)
            } catch (_: SQLiteConstraintException) {
                // Saved concurrently between the check and the insert; the transaction saved nothing.
                return ImportResult.Failed
            }
        }
        return ImportResult.Imported(added = toAdd.size, alreadySaved = alreadySaved, invalid = invalid)
    }

    /** As [add] normalises its input; null when the entry breaks an add rule. */
    private fun newEntity(entry: RawEntry.Valid, createdAt: Long): SourceEntity? {
        val name = entry.name.trim()
        if (name.isEmpty()) return null
        val repo = parseSourceUrl(entry.source) ?: return null
        // Joined as typed text, so a tag holding a comma is split exactly as the add screen would split it.
        val tagList = parseTags(entry.tags.joinToString(","))
        if (!tagsWithinLimits(tagList)) return null
        return SourceEntity(
            name = name,
            host = repo.host.domain,
            owner = repo.owner,
            repo = repo.repo,
            url = repo.url,
            repoKey = repo.repoKey,
            createdAt = createdAt,
            tags = encodeTags(tagList),
            includePrereleases = entry.includePrereleases,
        )
    }

    /** Removing the source cascades to its panel and stored release assets. */
    suspend fun delete(id: Long) = dao.deleteById(id)
}
