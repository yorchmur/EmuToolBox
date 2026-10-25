package com.emutoolbox.details

enum class DownloadStatus { IN_PROGRESS, SUCCESSFUL, FAILED, MISSING }

/** Enqueues APK downloads into the public Downloads folder. */
interface Downloader {
    /** Whether a file named [fileName] is already in Downloads. */
    suspend fun exists(fileName: String): Boolean

    /** Returns the system download id. [url] must be https. */
    suspend fun enqueue(url: String, fileName: String, title: String): Long
}

fun interface DownloadStatusSource {
    suspend fun status(downloadId: Long): DownloadStatus
}

fun isHttps(url: String?): Boolean = url != null && url.startsWith("https://", ignoreCase = true)
