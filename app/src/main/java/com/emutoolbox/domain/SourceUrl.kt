package com.emutoolbox.domain

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/**
 * The closed allow-list of hosts a source may live on. Parsing, identity and routing all go through it,
 * so adding a host is one entry here plus a release checker for it.
 */
enum class RepoHost(
    /** The web host sources are saved with, and the value stored in `source.host`. */
    val domain: String,
    /** Base URL of the host's release API, with a trailing `/`. */
    val apiBaseUrl: String,
    /** How the host is named in user-facing text. */
    val displayName: String,
    /** The first segment of the host's branch page suffix: `tree/<ref>` on GitHub, `src/branch/<ref>` on Forgejo. */
    private val branchPrefix: List<String>,
) {
    GITHUB("github.com", "https://api.github.com/", "GitHub", listOf("tree")),
    EDEN("git.eden-emu.dev", "https://git.eden-emu.dev/api/v1/", "git.eden-emu.dev", listOf("src", "branch")),
    ;

    /**
     * The allow-listed page paths that may follow `<owner>/<repo>` on this host: `releases`,
     * `releases/latest`, `releases/tag/<tag>`, or the host's branch page followed by a ref.
     * Their own segments are discarded.
     */
    internal fun isPageSuffix(suffix: List<String>): Boolean {
        if (suffix.isEmpty() || suffix.any { it.isEmpty() }) return false
        if (suffix[0] == "releases") {
            return suffix.size == 1 ||
                (suffix.size == 2 && suffix[1] == "latest") ||
                (suffix.size >= 3 && suffix[1] == "tag")
        }
        return suffix.size > branchPrefix.size && suffix.subList(0, branchPrefix.size) == branchPrefix
    }

    companion object {
        /** The host whose [domain] is [domain], ignoring case; null for any other host. */
        fun fromDomain(domain: String?): RepoHost? =
            domain?.let { d -> entries.firstOrNull { it.domain.equals(d, ignoreCase = true) } }
    }
}

/** A validated repository reference. [url] keeps the user's casing; [repoKey] does not. */
data class RepoRef(val host: RepoHost, val owner: String, val repo: String) {
    val url: String get() = "https://${host.domain}/$owner/$repo"
    val repoKey: String get() = repoKeyOf(host, owner, repo)
}

/**
 * A source's identity: `lowercase(owner/repo)` on GitHub, as before hosts existed, and
 * `lowercase(domain/owner/repo)` on any other host. The two shapes cannot collide, because a GitHub key
 * has exactly one `/` and a prefixed key has two.
 */
fun repoKeyOf(host: RepoHost, owner: String, repo: String): String {
    val key = if (host == RepoHost.GITHUB) "$owner/$repo" else "${host.domain}/$owner/$repo"
    return key.lowercase(Locale.ROOT)
}

private val SEGMENT = Regex("[A-Za-z0-9._-]+")

/**
 * Parses `https://<host>/<owner>/<repo>` for a [RepoHost], optionally followed by a trailing `/`, by `.git`,
 * or by one of that host's page suffixes (see [RepoHost.isPageSuffix]). Everything after `<repo>` is
 * dropped. Returns null for anything else: other schemes or hosts, ports, user-info, queries, fragments,
 * other or empty path segments, encoded characters in owner or repo, `.` and `..`, and `.git` combined
 * with a suffix.
 */
fun parseSourceUrl(input: String): RepoRef? {
    val uri = try {
        URI(input.trim())
    } catch (_: URISyntaxException) {
        return null
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    val host = RepoHost.fromDomain(uri.host) ?: return null
    if (uri.port != -1 || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null

    val path = uri.rawPath?.removeSuffix("/") ?: return null
    val segments = path.split('/')
    if (segments.size < 3 || segments[0].isNotEmpty()) return null

    val owner = segments[1]
    val rawRepo = segments[2]
    val suffix = segments.drop(3)
    val hasGitEnding = rawRepo.endsWith(".git", ignoreCase = true)
    if (suffix.isNotEmpty() && (hasGitEnding || !host.isPageSuffix(suffix))) return null
    val repo = if (hasGitEnding) rawRepo.dropLast(4) else rawRepo
    if (!isValidSegment(owner) || !isValidSegment(repo)) return null
    return RepoRef(host, owner, repo)
}

private fun isValidSegment(segment: String): Boolean =
    segment != "." && segment != ".." && SEGMENT.matches(segment)
