package com.emutoolbox.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase
    private lateinit var sources: SourceDao
    private lateinit var panels: PanelDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        sources = db.sourceDao()
        panels = db.panelDao()
    }

    @After
    fun tearDown() = db.close()

    private fun source(repo: String, createdAt: Long, owner: String = "o") = SourceEntity(
        name = repo.uppercase(),
        owner = owner,
        repo = repo,
        url = "https://github.com/$owner/$repo",
        repoKey = "$owner/$repo".lowercase(),
        createdAt = createdAt,
    )

    @Test
    fun insertOrderIsPreserved() = runTest {
        sources.insert(source("first", createdAt = 10))
        sources.insert(source("second", createdAt = 20))
        sources.insert(source("third", createdAt = 20))

        assertEquals(listOf("first", "second", "third"), sources.observeAll().first().map { it.repo })
        assertEquals(listOf("first", "second", "third"), sources.getAll().map { it.repo })
    }

    @Test
    fun duplicateRepoKeyIsRejected() = runTest {
        sources.insert(source("ppsspp", createdAt = 1, owner = "hrydgard"))
        assertTrue(sources.existsByRepoKey("hrydgard/ppsspp"))
        try {
            sources.insert(source("PPSSPP", createdAt = 2, owner = "HRYDGARD").copy(repoKey = "hrydgard/ppsspp"))
            fail("Expected the unique index to reject the duplicate")
        } catch (_: SQLiteConstraintException) {
        }
        assertEquals(1, sources.getAll().size)
    }

    @Test
    fun deletingSourceCascadesToPanelAndAssets() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        val other = sources.insert(source("other", createdAt = 2))
        panels.createMissingPanels()
        panels.recordSuccess(id, "o/app", "v1", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))
        panels.recordSuccess(other, "o/other", "v2", "https://y", 5, listOf(ReleaseAssetEntity(sourceId = other, name = "b.apk", downloadUrl = "https://b")))

        sources.deleteById(id)

        assertEquals(listOf(other), panels.observePanels().first().map { it.panel.sourceId })
        assertNull(panels.observePanel(id).first())
        assertTrue(panels.observeAssets(id).first().isEmpty())
        assertEquals(listOf("b.apk"), panels.observeAssets(other).first().map { it.name })
    }

    @Test
    fun createMissingPanelsKeepsExistingState() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        panels.recordSuccess(id, "o/app", "v1", "https://x", 5, emptyList())
        sources.insert(source("new", createdAt = 2))

        panels.createMissingPanels()

        val rows = panels.observePanels().first()
        assertEquals(listOf("APP", "NEW"), rows.map { it.name })
        assertEquals("v1", rows.first().panel.latestTag)
        assertNull(rows.last().panel.latestTag)
    }

    @Test
    fun recordSuccessReplacesAssetsAndClearsErrors() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        panels.recordSuccess(id, "o/app", "v1", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "old.apk", downloadUrl = "https://o")))
        panels.recordFailure(id, "o/app", PanelErrorKind.RATE_LIMITED, null, 99, 6)

        panels.recordSuccess(id, "o/app", "v2", "https://y", 7, listOf(ReleaseAssetEntity(sourceId = id, name = "new.apk", downloadUrl = "https://n")))

        val panel = panels.observePanel(id).first()!!.panel
        assertEquals("v2", panel.latestTag)
        assertNull(panel.errorKind)
        assertNull(panel.rateLimitResetAt)
        assertEquals(listOf("new.apk"), panels.observeAssets(id).first().map { it.name })
    }

    @Test
    fun recordFailureKeepsLastKnownRelease() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        panels.recordSuccess(id, "o/app", "v1", "https://x", 5, emptyList())

        panels.recordFailure(id, "o/app", PanelErrorKind.NO_NETWORK, null, null, 6)

        val panel = panels.observePanel(id).first()!!.panel
        assertEquals("v1", panel.latestTag)
        assertEquals(PanelErrorKind.NO_NETWORK, panel.errorKind)
    }

    @Test
    fun recordSuccessForDeletedSourceDoesNothing() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        sources.deleteById(id)

        panels.recordSuccess(id, "o/app", "v1", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))

        assertTrue(panels.observePanels().first().isEmpty())
        assertTrue(panels.observeAssets(id).first().isEmpty())
    }

    @Test
    fun pendingDownloadCompletesOnlyForItsId() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        panels.setPendingDownload(id, downloadId = 7, tag = "v1")
        assertEquals(listOf(PendingDownload(id, 7, "v1", "APP")), panels.getPendingDownloads())

        panels.completePendingDownload(id, downloadId = 8)
        assertNull(panels.observePanel(id).first()!!.panel.previousTag)

        panels.completePendingDownload(id, downloadId = 7)
        val panel = panels.observePanel(id).first()!!.panel
        assertEquals("v1", panel.previousTag)
        assertNull(panel.pendingDownloadId)
        assertTrue(panels.getPendingDownloads().isEmpty())
    }

    /** A source "app" with a checked release, a failure, a previous version and a pending download. */
    private suspend fun checkedSource(): Long {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        panels.recordSuccess(id, "o/app", "v2", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))
        panels.recordFailure(id, "o/app", PanelErrorKind.NO_NETWORK, null, null, 6)
        panels.setPendingDownload(id, downloadId = 7, tag = "v1")
        panels.completePendingDownload(id, downloadId = 7)
        panels.setPendingDownload(id, downloadId = 8, tag = "v2")
        return id
    }

    @Test
    fun repositoryChangeClearsReleaseInformation() = runTest {
        val id = checkedSource()
        val moved = sources.getById(id)!!.copy(name = "Moved", owner = "n", repo = "moved", url = "https://github.com/n/moved", repoKey = "n/moved")

        assertTrue(sources.updateSource(moved, repoChanged = true))

        val row = panels.observePanel(id).first()!!
        assertEquals(PanelEntity(sourceId = id), row.panel)
        assertEquals("Moved", row.name)
        assertEquals("https://github.com/n/moved", row.url)
        assertTrue(panels.observeAssets(id).first().isEmpty())
        assertTrue(panels.getPendingDownloads().isEmpty())
        assertEquals(1L, sources.getById(id)!!.createdAt)

        panels.completePendingDownload(id, downloadId = 8)
        assertNull(panels.observePanel(id).first()!!.panel.previousTag)
    }

    @Test
    fun preReleaseSwitchUpdateKeepsReleaseInformation() = runTest {
        val id = checkedSource()
        val before = panels.observePanel(id).first()!!.panel
        val switched = sources.getById(id)!!.copy(includePrereleases = true)

        assertTrue(sources.updateSource(switched, repoChanged = false))

        assertTrue(sources.getById(id)!!.includePrereleases)
        assertEquals(before, panels.observePanel(id).first()!!.panel)
        assertEquals("v2", before.latestTag)
        assertEquals(listOf("a.apk"), panels.observeAssets(id).first().map { it.name })
    }

    @Test
    fun onlyPreReleasesFailureRoundTrips() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()

        panels.recordFailure(id, "o/app", PanelErrorKind.ONLY_PRERELEASES, null, null, 6)

        assertEquals(PanelErrorKind.ONLY_PRERELEASES, panels.observePanel(id).first()!!.panel.errorKind)
    }

    @Test
    fun sameRepositoryUpdateKeepsReleaseInformation() = runTest {
        val id = checkedSource()
        val before = panels.observePanel(id).first()!!.panel
        val renamed = sources.getById(id)!!.copy(name = "Renamed", owner = "O", repo = "APP", url = "https://github.com/O/APP")

        assertTrue(sources.updateSource(renamed, repoChanged = false))

        val row = panels.observePanel(id).first()!!
        assertEquals(before, row.panel)
        assertEquals("Renamed", row.name)
        assertEquals("https://github.com/O/APP", row.url)
        assertEquals(listOf("a.apk"), panels.observeAssets(id).first().map { it.name })
    }

    @Test
    fun tagsUpdateRoundTripsAndReachesPanels() = runTest {
        val id = checkedSource()
        val before = panels.observePanel(id).first()!!.panel
        assertEquals("", sources.getById(id)!!.tags)

        assertTrue(sources.updateSource(sources.getById(id)!!.copy(tags = "Sony,PSP"), repoChanged = false))

        assertEquals("Sony,PSP", sources.getById(id)!!.tags)
        val row = panels.observePanels().first().single()
        assertEquals("Sony,PSP", row.tags)
        assertEquals(before, row.panel)
        assertEquals("Sony,PSP", panels.observePanel(id).first()!!.tags)
    }

    @Test
    fun editedSourceKeepsItsPosition() = runTest {
        sources.insert(source("first", createdAt = 10))
        val middle = sources.insert(source("second", createdAt = 20))
        sources.insert(source("third", createdAt = 30))

        sources.updateSource(sources.getById(middle)!!.copy(repo = "zzz", repoKey = "o/zzz"), repoChanged = true)

        assertEquals(listOf("first", "zzz", "third"), sources.getAll().map { it.repo })
    }

    @Test
    fun updatingAMissingSourceReturnsFalse() = runTest {
        assertFalse(sources.updateSource(source("gone", createdAt = 1).copy(id = 42), repoChanged = true))
        assertTrue(sources.getAll().isEmpty())
    }

    @Test
    fun resultForAStaleRepositoryIsDiscarded() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        sources.updateSource(sources.getById(id)!!.copy(repo = "new", repoKey = "o/new"), repoChanged = true)

        panels.recordSuccess(id, "o/app", "v9", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))
        panels.recordFailure(id, "o/app", PanelErrorKind.NOT_FOUND, null, null, 6)

        assertEquals(PanelEntity(sourceId = id), panels.observePanel(id).first()!!.panel)
        assertTrue(panels.observeAssets(id).first().isEmpty())

        panels.recordSuccess(id, "o/new", "v1", "https://y", 7, emptyList())
        assertEquals("v1", panels.observePanel(id).first()!!.panel.latestTag)
    }

    @Test
    fun updateToAnotherSourcesRepositoryIsRejected() = runTest {
        sources.insert(source("taken", createdAt = 1))
        val id = sources.insert(source("app", createdAt = 2))
        try {
            sources.updateSource(sources.getById(id)!!.copy(repo = "TAKEN", repoKey = "o/taken"), repoChanged = true)
            fail("Expected the unique index to reject the duplicate")
        } catch (_: SQLiteConstraintException) {
        }
        assertEquals("o/app", sources.getById(id)!!.repoKey)
    }
}
