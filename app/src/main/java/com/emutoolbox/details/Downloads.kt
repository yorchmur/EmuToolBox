package com.emutoolbox.details

enum class DownloadStatus { IN_PROGRESS, SUCCESSFUL, FAILED, MISSING }

/** Enqueues APK and ZIP downloads into the public Downloads folder. */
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

const val APK_MIME_TYPE = "application/vnd.android.package-archive"
const val ZIP_MIME_TYPE = "application/zip"

/** The MIME type announced for a saved file: ZIP for `.zip` names, else APK. */
fun mimeTypeFor(fileName: String): String =
    if (fileName.endsWith(".zip", ignoreCase = true)) ZIP_MIME_TYPE else APK_MIME_TYPE
