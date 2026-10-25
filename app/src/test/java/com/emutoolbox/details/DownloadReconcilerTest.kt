package com.emutoolbox.details

import app.cash.turbine.test
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.shell.UserMessage
import com.emutoolbox.shell.UserMessages
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import com.emutoolbox.testing.FakeDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock

class DownloadReconcilerTest {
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
}
