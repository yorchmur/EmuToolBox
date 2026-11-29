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

    private fun source(repo: String, createdAt: Long, owner: String = "o", name: String = repo.uppercase()) = SourceEntity(
        name = name,
        owner = owner,
        repo = repo,
        url = "https://github.com/$owner/$repo",
        repoKey = "$owner/$repo".lowercase(),
        createdAt = createdAt,
    )

    @Test
    fun sourcesAreSortedByName() = runTest {
        sources.insert(source("ppsspp", createdAt = 10, name = "PPSSPP"))
        sources.insert(source("azahar", createdAt = 20, name = "Azahar"))
        sources.insert(source("dolphin", createdAt = 20, name = "Dolphin"))
        panels.createMissingPanels()

        val expected = listOf("Azahar", "Dolphin", "PPSSPP")
        assertEquals(expected, sources.observeAll().first().map { it.name })
        assertEquals(expected, sources.getAll().map { it.name })
        assertEquals(expected, panels.observePanels().first().map { it.name })
    }

    /**
     * Same names, add order and expected order as `AppsViewModelTest`'s name-order case, which runs on
     * `FakeDatabase`; if the fake drifts from SQLite, one of the two fails. NOCASE folds only `A`–`Z`, so
     * "Émulator" and "émulator" sort by character code (after "Zelda") instead of tying in add order.
     */
    @Test
    fun sortIgnoresCaseAndKeepsAddOrderForEqualNames() = runTest {
        sources.insert(source("eden", createdAt = 10, name = "Eden"))
        val upper = sources.insert(source("turnip-a", createdAt = 20, name = "Turnip"))
        sources.insert(source("dolphin", createdAt = 30, name = "dolphin"))
        sources.insert(source("emu-lower", createdAt = 40, name = "émulator"))
        val lower = sources.insert(source("turnip-b", createdAt = 50, name = "turnip"))
        sources.insert(source("zelda", createdAt = 60, name = "Zelda"))
        sources.insert(source("emu-upper", createdAt = 70, name = "Émulator"))
        sources.insert(source("citra", createdAt = 80, name = "Citra"))
        panels.createMissingPanels()

        val expected = listOf("Citra", "dolphin", "Eden", "Turnip", "turnip", "Zelda", "Émulator", "émulator")
        assertEquals(expected, sources.observeAll().first().map { it.name })
        assertEquals(expected, sources.getAll().map { it.name })
        assertEquals(expected, panels.observePanels().first().map { it.name })
        assertEquals(listOf(upper, lower), sources.getAll().map { it.id }.subList(3, 5))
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

    /** Saves "PPSSPP", "Dolphin" and "Azahar" in that order, with panels; returns their ids by name. */
    private suspend fun threeNamedSources(): Map<String, Long> {
        val ids = mapOf(
            "PPSSPP" to sources.insert(source("ppsspp", createdAt = 10, name = "PPSSPP")),
            "Dolphin" to sources.insert(source("dolphin", createdAt = 20, name = "Dolphin")),
            "Azahar" to sources.insert(source("azahar", createdAt = 30, name = "Azahar")),
        )
        panels.createMissingPanels()
        return ids
    }

    @Test
    fun editWithoutRenameKeepsPosition() = runTest {
        val ids = threeNamedSources()

        sources.updateSource(sources.getById(ids.getValue("Dolphin"))!!.copy(repo = "zzz", repoKey = "o/zzz"), repoChanged = true)

        assertEquals(listOf("azahar", "zzz", "ppsspp"), sources.getAll().map { it.repo })
        assertEquals(listOf("Azahar", "Dolphin", "PPSSPP"), panels.observePanels().first().map { it.name })
    }

    @Test
    fun renameMovesTheSourceToItsNewPlace() = runTest {
        val ids = threeNamedSources()

        sources.updateSource(sources.getById(ids.getValue("Azahar"))!!.copy(name = "RetroArch"), repoChanged = false)

        val expected = listOf("Dolphin", "PPSSPP", "RetroArch")
        assertEquals(expected, sources.getAll().map { it.name })
        assertEquals(expected, panels.observePanels().first().map { it.name })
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

    @Test
    fun batchInsertWithAConflictingRepoKeySavesNothing() = runTest {
        sources.insert(source("taken", createdAt = 1))
        try {
            sources.insertAll(listOf(source("new", createdAt = 2), source("TAKEN", createdAt = 3, name = "Clash")))
            fail("Expected the unique index to reject the batch")
        } catch (_: SQLiteConstraintException) {
        }
        assertEquals(listOf("o/taken"), sources.getAll().map { it.repoKey })

        sources.insertAll(listOf(source("one", createdAt = 4), source("two", createdAt = 5)))
        assertEquals(listOf("ONE", "TAKEN", "TWO"), sources.getAll().map { it.name })
    }
}
