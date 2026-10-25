package com.emutoolbox.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
        panels.recordSuccess(id, "v1", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))
        panels.recordSuccess(other, "v2", "https://y", 5, listOf(ReleaseAssetEntity(sourceId = other, name = "b.apk", downloadUrl = "https://b")))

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
        panels.recordSuccess(id, "v1", "https://x", 5, emptyList())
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
        panels.recordSuccess(id, "v1", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "old.apk", downloadUrl = "https://o")))
        panels.recordFailure(id, PanelErrorKind.RATE_LIMITED, null, 99, 6)

        panels.recordSuccess(id, "v2", "https://y", 7, listOf(ReleaseAssetEntity(sourceId = id, name = "new.apk", downloadUrl = "https://n")))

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
        panels.recordSuccess(id, "v1", "https://x", 5, emptyList())

        panels.recordFailure(id, PanelErrorKind.NO_NETWORK, null, null, 6)

        val panel = panels.observePanel(id).first()!!.panel
        assertEquals("v1", panel.latestTag)
        assertEquals(PanelErrorKind.NO_NETWORK, panel.errorKind)
    }

    @Test
    fun recordSuccessForDeletedSourceDoesNothing() = runTest {
        val id = sources.insert(source("app", createdAt = 1))
        panels.createMissingPanels()
        sources.deleteById(id)

        panels.recordSuccess(id, "v1", "https://x", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))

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
}
