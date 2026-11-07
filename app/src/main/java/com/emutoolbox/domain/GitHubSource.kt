package com.emutoolbox.domain

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** A validated GitHub repository reference. [url] keeps the user's casing; [repoKey] does not. */
data class GitHubRepo(val owner: String, val repo: String) {
    val url: String get() = "https://github.com/$owner/$repo"
    val repoKey: String get() = repoKeyOf(owner, repo)
}

fun repoKeyOf(owner: String, repo: String): String = "$owner/$repo".lowercase(Locale.ROOT)

private val SEGMENT = Regex("[A-Za-z0-9._-]+")

/**
 * Parses `https://github.com/<owner>/<repo>`, optionally followed by a trailing `/`, by `.git`, or by one
 * of the GitHub page suffixes `/releases`, `/releases/latest`, `/releases/tag/<tag>` or `/tree/<ref>`.
 * Everything after `<repo>` is dropped. Returns null for anything else: other schemes or hosts, ports,
 * user-info, queries, fragments, other or empty path segments, encoded characters in owner or repo,
 * `.` and `..`, and `.git` combined with a suffix.
 */
fun parseGitHubSource(input: String): GitHubRepo? {
    val uri = try {
        URI(input.trim())
    } catch (_: URISyntaxException) {
        return null
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (!uri.host.equals("github.com", ignoreCase = true)) return null
    if (uri.port != -1 || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null

    val path = uri.rawPath?.removeSuffix("/") ?: return null
    val segments = path.split('/')
    if (segments.size < 3 || segments[0].isNotEmpty()) return null

    val owner = segments[1]
    val rawRepo = segments[2]
    val suffix = segments.drop(3)
    val hasGitEnding = rawRepo.endsWith(".git", ignoreCase = true)
    if (suffix.isNotEmpty() && (hasGitEnding || !isPageSuffix(suffix))) return null
    val repo = if (hasGitEnding) rawRepo.dropLast(4) else rawRepo
    if (!isValidSegment(owner) || !isValidSegment(repo)) return null
    return GitHubRepo(owner, repo)
}

/** The allow-listed GitHub page paths that may follow `<owner>/<repo>`; their own segments are discarded. */
private fun isPageSuffix(suffix: List<String>): Boolean {
    if (suffix.any { it.isEmpty() }) return false
    return when (suffix[0]) {
        "releases" -> suffix.size == 1 ||
            (suffix.size == 2 && suffix[1] == "latest") ||
            (suffix.size >= 3 && suffix[1] == "tag")
        "tree" -> suffix.size >= 2
        else -> false
    }
}

private fun isValidSegment(segment: String): Boolean =
    segment != "." && segment != ".." && SEGMENT.matches(segment)
