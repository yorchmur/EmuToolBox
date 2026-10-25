package com.emutoolbox.details

import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.shell.UserMessage
import com.emutoolbox.shell.UserMessages
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Settles pending downloads against the system download service. A completed download records
 * its tag as the previous version; a failed or cancelled one is cleared and reported.
 * Runs on app start/resume and when the system says a download finished.
 */
@Singleton
class DownloadReconciler @Inject constructor(
    private val panelDao: PanelDao,
    private val statusSource: DownloadStatusSource,
    private val messages: UserMessages,
) {
    private val mutex = Mutex()

    suspend fun reconcile() = mutex.withLock {
        for (pending in panelDao.getPendingDownloads()) {
            when (statusSource.status(pending.downloadId)) {
                DownloadStatus.SUCCESSFUL -> panelDao.completePendingDownload(pending.sourceId, pending.downloadId)
                DownloadStatus.FAILED, DownloadStatus.MISSING -> {
                    panelDao.clearPendingDownload(pending.sourceId, pending.downloadId)
                    messages.post(UserMessage.DownloadIncomplete(pending.name))
                }
                DownloadStatus.IN_PROGRESS -> Unit
            }
        }
    }
}
