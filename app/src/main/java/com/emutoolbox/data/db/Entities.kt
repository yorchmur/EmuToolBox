package com.emutoolbox.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "source", indices = [Index(value = ["repoKey"], unique = true)])
data class SourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val owner: String,
    val repo: String,
    /** Normalised `https://<host>/<owner>/<repo>`. */
    val url: String,
    /**
     * `lowercase(owner/repo)` on GitHub, `lowercase(host/owner/repo)` elsewhere (see `repoKeyOf`); unique so
     * duplicates are rejected by the database too.
     */
    val repoKey: String,
    val createdAt: Long,
    /** Normalised tags joined with `,` (see `encodeTags`); empty when the source has none. */
    @ColumnInfo(defaultValue = "") val tags: String = "",
    /** When true, Refresh takes the newest release even if it is a pre-release; drafts never count. */
    @ColumnInfo(defaultValue = "0") val includePrereleases: Boolean = false,
    /** The `RepoHost.domain` the source lives on; sources saved before hosts existed are GitHub sources. */
    @ColumnInfo(defaultValue = "github.com") val host: String = "github.com",
)

/** Error kinds stored in [PanelEntity.errorKind] by name; append only. */
enum class PanelErrorKind {
    NO_NETWORK, NOT_FOUND, NO_RELEASES, RATE_LIMITED, UNKNOWN, ONLY_PRERELEASES, SERVER_UNREACHABLE,
}

/** Exists once a refresh has run for its source; removed with the source. */
@Entity(
    tableName = "panel",
    foreignKeys = [
        ForeignKey(
            entity = SourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PanelEntity(
    @PrimaryKey val sourceId: Long,
    val latestTag: String? = null,
    val releaseUrl: String? = null,
    val previousTag: String? = null,
    val checkedAt: Long? = null,
    val errorKind: PanelErrorKind? = null,
    val errorDetail: String? = null,
    val rateLimitResetAt: Long? = null,
    val pendingDownloadId: Long? = null,
    val pendingTag: String? = null,
)

@Entity(
    tableName = "release_asset",
    foreignKeys = [
        ForeignKey(
            entity = SourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sourceId")],
)
data class ReleaseAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: Long,
    val name: String,
    val downloadUrl: String,
)

data class PanelWithSource(
    @Embedded val panel: PanelEntity,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "url") val url: String,
    @ColumnInfo(name = "tags") val tags: String,
    /** The source's `RepoHost.domain`, so failure reasons can name the right server. */
    @ColumnInfo(name = "host") val host: String = "github.com",
)

data class PendingDownload(
    val sourceId: Long,
    val downloadId: Long,
    val tag: String?,
    val name: String,
)
