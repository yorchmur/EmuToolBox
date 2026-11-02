package com.emutoolbox.details

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.shell.Details
import com.emutoolbox.shell.UserMessage
import com.emutoolbox.shell.UserMessages
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import com.emutoolbox.testing.FakeDatabase
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Clock

class DownloadReconcilerTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val db = FakeDatabase()
    private val statuses = mutableMapOf<Long, DownloadStatus>()
    private val statusSource = DownloadStatusSource { id -> statuses[id] ?: DownloadStatus.MISSING }
    private val messages = UserMessages()

    private suspend fun panelWithPendingDownload(downloadId: Long): Long {
        val id = (SourceRepository(db, Clock.systemUTC()).add("PPSSPP", "https://github.com/hrydgard/ppsspp")
            as AddSourceResult.Added).id
        db.putPanel(PanelEntity(sourceId = id, latestTag = "v1.19", previousTag = "v1.18"))
        db.setPendingDownload(id, downloadId, "v1.19")
        return id
    }

    private fun reconciler() = DownloadReconciler(db, statusSource, messages)

    @Test
    fun `successful download records the previous version`() = runTest {
        val id = panelWithPendingDownload(7)
        statuses[7] = DownloadStatus.SUCCESSFUL

        messages.messages.test {
            reconciler().reconcile()
            expectNoEvents()
        }

        val panel = db.panel(id)!!
        assertEquals("v1.19", panel.previousTag)
        assertNull(panel.pendingDownloadId)
        assertNull(panel.pendingTag)
    }

    @Test
    fun `failed download keeps the previous version and tells the user`() = runTest {
        val id = panelWithPendingDownload(7)
        statuses[7] = DownloadStatus.FAILED

        messages.messages.test {
            reconciler().reconcile()
            assertEquals(UserMessage.DownloadIncomplete("PPSSPP"), awaitItem())
        }

        val panel = db.panel(id)!!
        assertEquals("v1.18", panel.previousTag)
        assertNull(panel.pendingDownloadId)
    }

    @Test
    fun `cancelled download (missing id) is treated as not completed`() = runTest {
        val id = panelWithPendingDownload(7)

        messages.messages.test {
            reconciler().reconcile()
            assertEquals(UserMessage.DownloadIncomplete("PPSSPP"), awaitItem())
        }

        assertEquals("v1.18", db.panel(id)!!.previousTag)
        assertNull(db.panel(id)!!.pendingDownloadId)
    }

    @Test
    fun `running download is left pending`() = runTest {
        val id = panelWithPendingDownload(7)
        statuses[7] = DownloadStatus.IN_PROGRESS

        reconciler().reconcile()

        assertEquals(7L, db.panel(id)!!.pendingDownloadId)
        assertEquals("v1.18", db.panel(id)!!.previousTag)
    }

    @Test
    fun `download that completed while the app was closed is picked up on start`() = runTest {
        // Enqueued in an earlier process: only the database remembers it.
        val id = panelWithPendingDownload(42)
        statuses[42] = DownloadStatus.SUCCESSFUL

        DownloadReconciler(db, statusSource, UserMessages()).reconcile()

        assertEquals("v1.19", db.panel(id)!!.previousTag)
        assertNull(db.panel(id)!!.pendingDownloadId)
    }

    @Test
    fun `completed ZIP download records the previous version like an APK`() = runTest {
        val id = (SourceRepository(db, Clock.systemUTC()).add("Turnip", "https://github.com/k/turnip", "Drivers")
            as AddSourceResult.Added).id
        db.putPanel(PanelEntity(sourceId = id, latestTag = "v24", previousTag = "v23"))
        db.insertAssets(listOf(ReleaseAssetEntity(sourceId = id, name = "turnip-v24.zip", downloadUrl = "https://dl/z")))
        val downloader = object : Downloader {
            override suspend fun exists(fileName: String) = false
            override suspend fun enqueue(url: String, fileName: String, title: String): Long {
                assertEquals("turnip-v24.zip", fileName)
                return 9L
            }
        }
        val vm = DetailsViewModel(SavedStateHandle(mapOf(Details.SOURCE_ID to id)), db, downloader, listOf("arm64-v8a"))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.download()
        assertEquals(9L, db.panel(id)!!.pendingDownloadId)
        statuses[9] = DownloadStatus.SUCCESSFUL

        reconciler().reconcile()

        assertEquals("v24", db.panel(id)!!.previousTag)
        assertNull(db.panel(id)!!.pendingDownloadId)
    }
}
