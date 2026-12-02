package com.emutoolbox.domain

import java.util.Locale

fun isApk(name: String): Boolean = name.lowercase(Locale.ROOT).endsWith(".apk")

fun isZip(name: String): Boolean = name.lowercase(Locale.ROOT).endsWith(".zip")

private val ABI_ALIASES: Map<String, List<String>> = mapOf(
    "arm64-v8a" to listOf("arm64-v8a", "arm64", "aarch64"),
    "armeabi-v7a" to listOf("armeabi-v7a", "armv7", "armeabi"),
    "x86_64" to listOf("x86_64", "x86-64"),
    "x86" to listOf("x86"),
)

/** Matches [alias] as a whole token, so `x86` does not match `x86_64` and `arm64` does not match `arm64x`. */
private fun containsToken(name: String, alias: String): Boolean {
    val escaped = Regex.escape(alias)
    val notWide = if (alias == "x86") "(?![_-]?64)" else ""
    return Regex("(?<![a-z0-9])$escaped$notWide(?![a-z0-9])").containsMatchIn(name)
}

/**
 * Picks the APK that fits the device: the one matching its primary ABI, else one marked `universal`.
 * Non-APK assets are ignored; returns null when no APK fits, including when there is no APK at all.
 */
fun selectApk(assets: List<ReleaseAsset>, supportedAbis: List<String>): ReleaseAsset? {
    val apks = assets.filter { isApk(it.name) }
    if (apks.isEmpty()) return null
    val primary = supportedAbis.firstOrNull()?.lowercase(Locale.ROOT)
    if (primary != null) {
        val aliases = ABI_ALIASES[primary] ?: listOf(primary)
        apks.firstOrNull { asset ->
            val name = asset.name.lowercase(Locale.ROOT)
            aliases.any { containsToken(name, it) }
        }?.let { return it }
    }
    return apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
}

/**
 * The assets "Download" may offer. A drivers source gets every APK and ZIP in [assets] order. Any other
 * source gets the one APK [selectApk] picks or, when none fits the device, every APK in [assets] order,
 * so the user chooses instead of the app guessing.
 */
fun downloadCandidates(
    assets: List<ReleaseAsset>,
    isDrivers: Boolean,
    supportedAbis: List<String>,
): List<ReleaseAsset> = when {
    isDrivers -> assets.filter { isApk(it.name) || isZip(it.name) }
    else -> selectApk(assets, supportedAbis)?.let { listOf(it) } ?: assets.filter { isApk(it.name) }
}
