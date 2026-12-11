package com.emutoolbox.domain

/**
 * Builds strict HTTPS URLs on `media.retroachievements.org` for game icons and achievement badges.
 * Rejects absolute URLs, protocol-relative URLs, path traversal, and unexpected characters so
 * untrusted API fields can never redirect image requests to another host.
 */
object RetroAchievementsMedia {
    const val MEDIA_HOST = "media.retroachievements.org"
    const val MEDIA_BASE_URL = "https://$MEDIA_HOST"

    private val SAFE_ICON_PATH = Regex("^/[A-Za-z0-9._-]+(/[A-Za-z0-9._-]+)*$")
    private val SAFE_BADGE_NAME = Regex("^[A-Za-z0-9_-]+$")

    /** Returns `https://media.retroachievements.org<path>`, or null if [imageIcon] is missing or unsafe. */
    fun gameIconUrl(imageIcon: String?): String? {
        val trimmed = imageIcon?.trim() ?: return null
        if (!SAFE_ICON_PATH.matches(trimmed)) return null
        if (trimmed.split('/').any { it == "." || it == ".." }) return null
        return "$MEDIA_BASE_URL$trimmed"
    }

    /**
     * Returns `https://media.retroachievements.org/Badge/<badgeName>.png` when [unlocked] is true,
     * or `.../<badgeName>_lock.png` when false, or null if [badgeName] is missing or unsafe.
     */
    fun achievementBadgeUrl(badgeName: String?, unlocked: Boolean = true): String? {
        val trimmed = badgeName?.trim() ?: return null
        if (!SAFE_BADGE_NAME.matches(trimmed)) return null
        val suffix = if (unlocked) "" else "_lock"
        return "$MEDIA_BASE_URL/Badge/$trimmed$suffix.png"
    }
}
