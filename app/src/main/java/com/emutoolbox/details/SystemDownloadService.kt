package com.emutoolbox.details

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.emutoolbox.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

/** [Downloader] and [DownloadStatusSource] backed by the system `DownloadManager`. */
class SystemDownloadService @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : Downloader, DownloadStatusSource {

    private val manager: DownloadManager get() = checkNotNull(context.getSystemService())

    override suspend fun exists(fileName: String): Boolean = withContext(io) {
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName).exists()
    }

    override suspend fun enqueue(url: String, fileName: String, title: String): Long = withContext(io) {
        require(isHttps(url)) { "Only https downloads are allowed" }
        val request = DownloadManager.Request(url.toUri())
            .setTitle(title)
            .setMimeType(APK_MIME_TYPE)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        manager.enqueue(request)
    }

    override suspend fun status(downloadId: Long): DownloadStatus = withContext(io) {
        manager.query(DownloadManager.Query().setFilterById(downloadId)).use { cursor ->
            if (!cursor.moveToFirst()) return@withContext DownloadStatus.MISSING
            when (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
                DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
                else -> DownloadStatus.IN_PROGRESS
            }
        }
    }
}
