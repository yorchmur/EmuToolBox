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
 * Parses `https://github.com/<owner>/<repo>` with an optional trailing `/` or `.git`.
 * Returns null for anything else: other schemes or hosts, ports, user-info, queries,
 * fragments, extra or empty path segments, encoded characters, `.` and `..`.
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
    if (segments.size != 3 || segments[0].isNotEmpty()) return null

    val owner = segments[1]
    val repo = segments[2].let { if (it.endsWith(".git", ignoreCase = true)) it.dropLast(4) else it }
    if (!isValidSegment(owner) || !isValidSegment(repo)) return null
    return GitHubRepo(owner, repo)
}

private fun isValidSegment(segment: String): Boolean =
    segment != "." && segment != ".." && SEGMENT.matches(segment)
