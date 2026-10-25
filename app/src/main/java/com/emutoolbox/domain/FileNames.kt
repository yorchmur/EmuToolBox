package com.emutoolbox.domain

private val UNSAFE = Regex("[^A-Za-z0-9._-]")
private const val MAX_BASE_LENGTH = 120
private const val FALLBACK_NAME = "download"

/**
 * Turns a release asset name into a file name that is safe to create directly in Downloads:
 * only the last path segment is kept, characters outside `[A-Za-z0-9._-]` become `_`,
 * leading dots are removed and the name always ends in `.apk`.
 */
fun sanitizeApkFileName(assetName: String): String {
    val lastSegment = assetName.substringAfterLast('/').substringAfterLast('\\')
    val cleaned = lastSegment.replace(UNSAFE, "_").trimStart('.')
    val base = if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned.dropLast(4) else cleaned
    val safeBase = base.trimEnd('.').take(MAX_BASE_LENGTH).ifEmpty { FALLBACK_NAME }
    return "$safeBase.apk"
}

/** Returns [fileName], or `name (n).apk` with the smallest n for which [exists] is false. */
suspend fun uniqueFileName(fileName: String, exists: suspend (String) -> Boolean): String {
    if (!exists(fileName)) return fileName
    val base = fileName.removeSuffix(".apk")
    var n = 1
    while (exists("$base ($n).apk")) n++
    return "$base ($n).apk"
}
