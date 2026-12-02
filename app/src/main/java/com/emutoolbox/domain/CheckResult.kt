package com.emutoolbox.domain

data class ReleaseAsset(val name: String, val downloadUrl: String)

data class Release(val tag: String, val htmlUrl: String, val assets: List<ReleaseAsset>)

sealed interface CheckError {
    /** A GitHub check failed at the connection level. */
    data object NoNetwork : CheckError

    /** A check on a host other than GitHub failed at the connection level: timeout, DNS, refused, TLS. */
    data object ServerUnreachable : CheckError
    data object NotFound : CheckError
    data object NoReleases : CheckError

    /** Every release is a pre-release and the source does not include them. */
    data object OnlyPreReleases : CheckError

    /** [resetAtMillis] is when the host said requests will be accepted again, if it said. */
    data class RateLimited(val resetAtMillis: Long?) : CheckError
    data class Unknown(val httpCode: Int?) : CheckError
}

sealed interface CheckResult {
    data class Success(val release: Release) : CheckResult
    data class Failure(val error: CheckError) : CheckResult
}

/**
 * Looks up the latest release of an already validated repository on [host]: the newest stable one, or
 * with [includePrereleases] the newest one whether stable or pre-release. Drafts never count.
 */
fun interface ReleaseChecker {
    suspend fun check(host: RepoHost, owner: String, repo: String, includePrereleases: Boolean): CheckResult
}
