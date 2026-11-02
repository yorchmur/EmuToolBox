package com.emutoolbox.domain

private val UNSAFE = Regex("[^A-Za-z0-9._-]")
private const val MAX_BASE_LENGTH = 120
private const val FALLBACK_NAME = "download"

const val APK_EXTENSION = ".apk"
const val ZIP_EXTENSION = ".zip"

/** The extension a downloaded asset is saved with: [ZIP_EXTENSION] for a ZIP, else [APK_EXTENSION]. */
fun downloadExtension(assetName: String): String = if (isZip(assetName)) ZIP_EXTENSION else APK_EXTENSION

/**
 * Turns a release asset name into a file name that is safe to create directly in Downloads:
 * only the last path segment is kept, characters outside `[A-Za-z0-9._-]` become `_`,
 * leading dots are removed and the name always ends in [extension] (`.apk` or `.zip`).
 */
fun sanitizeFileName(assetName: String, extension: String): String {
    val lastSegment = assetName.substringAfterLast('/').substringAfterLast('\\')
    val cleaned = lastSegment.replace(UNSAFE, "_").trimStart('.')
    val base = if (cleaned.endsWith(extension, ignoreCase = true)) cleaned.dropLast(extension.length) else cleaned
    val safeBase = base.trimEnd('.').take(MAX_BASE_LENGTH).ifEmpty { FALLBACK_NAME }
    return "$safeBase$extension"
}

/**
 * Returns [fileName], or `name (n).ext` with the smallest n for which [exists] is false.
 * The number goes before a `.apk` or `.zip` extension.
 */
suspend fun uniqueFileName(fileName: String, exists: suspend (String) -> Boolean): String {
    if (!exists(fileName)) return fileName
    val extensionLength = listOf(APK_EXTENSION, ZIP_EXTENSION)
        .firstOrNull { fileName.endsWith(it, ignoreCase = true) }?.length ?: 0
    val base = fileName.dropLast(extensionLength)
    val extension = fileName.takeLast(extensionLength)
    var n = 1
    while (exists("$base ($n)$extension")) n++
    return "$base ($n)$extension"
}
