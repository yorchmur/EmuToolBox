package com.emutoolbox.domain

data class ReleaseAsset(val name: String, val downloadUrl: String)

data class Release(val tag: String, val htmlUrl: String, val assets: List<ReleaseAsset>)

sealed interface CheckError {
    data object NoNetwork : CheckError
    data object NotFound : CheckError
    data object NoReleases : CheckError

    /** [resetAtMillis] is when GitHub said requests will be accepted again, if it said. */
    data class RateLimited(val resetAtMillis: Long?) : CheckError
    data class Unknown(val httpCode: Int?) : CheckError
}

sealed interface CheckResult {
    data class Success(val release: Release) : CheckResult
    data class Failure(val error: CheckError) : CheckResult
}

/** Looks up the latest published release of an already validated repository. */
fun interface ReleaseChecker {
    suspend fun check(owner: String, repo: String): CheckResult
}
