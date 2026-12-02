package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RepoHost
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.time.Clock
import javax.inject.Inject

/**
 * Stable only: `releases/latest`, the one endpoint that knows the newest stable release exactly.
 * With pre-releases: the first non-draft entry of the newest-first release list.
 * Either way a source costs one request, or two on the stable 404 path.
 */
class GitHubReleaseChecker @Inject constructor(
    private val api: GitHubApi,
    private val clock: Clock,
) : ReleaseChecker {

    /** [host] is always [RepoHost.GITHUB]; the routing checker sends nothing else here. */
    override suspend fun check(
        host: RepoHost,
        owner: String,
        repo: String,
        includePrereleases: Boolean,
    ): CheckResult = try {
        if (includePrereleases) newestRelease(owner, repo) else latestStableRelease(owner, repo)
    } catch (_: IOException) {
        CheckResult.Failure(CheckError.NoNetwork)
    } catch (_: SerializationException) {
        CheckResult.Failure(CheckError.Unknown(null))
    }

    private suspend fun latestStableRelease(owner: String, repo: String): CheckResult {
        val response = api.latestRelease(owner, repo)
        return when (val c = classify(response)) {
            Classification.Ok -> response.body()?.let { CheckResult.Success(it.toRelease()) }
                ?: CheckResult.Failure(CheckError.Unknown(response.code()))
            Classification.NotFound -> CheckResult.Failure(explainMissingStable(owner, repo))
            is Classification.Failed -> CheckResult.Failure(c.error)
        }
    }

    /**
     * `releases/latest` 404'd: the repository is missing, has no releases, or has only pre-releases.
     * One single-item list call tells the three apart.
     */
    private suspend fun explainMissingStable(owner: String, repo: String): CheckError {
        val response = api.listReleases(owner, repo, perPage = 1)
        return when (val c = classify(response)) {
            Classification.Ok -> if (response.body().isNullOrEmpty()) CheckError.NoReleases else CheckError.OnlyPreReleases
            Classification.NotFound -> CheckError.NotFound
            is Classification.Failed -> c.error
        }
    }

    private suspend fun newestRelease(owner: String, repo: String): CheckResult {
        val response = api.listReleases(owner, repo, perPage = LIST_PAGE_SIZE)
        return when (val c = classify(response)) {
            Classification.Ok -> {
                val releases = response.body() ?: return CheckResult.Failure(CheckError.Unknown(response.code()))
                releases.firstOrNull { !it.draft }
                    ?.let { CheckResult.Success(it.toRelease()) }
                    ?: CheckResult.Failure(CheckError.NoReleases)
            }
            Classification.NotFound -> CheckResult.Failure(CheckError.NotFound)
            is Classification.Failed -> CheckResult.Failure(c.error)
        }
    }

    private fun classify(response: retrofit2.Response<*>): Classification =
        GitHubErrorClassifier.classify(response.code(), response.headers()::get, clock.millis())

    private fun ReleaseDto.toRelease() = Release(
        tag = tagName,
        htmlUrl = htmlUrl,
        assets = assets.map { ReleaseAsset(it.name, it.browserDownloadUrl) },
    )

    companion object {
        /** Room for a few drafts ahead of the newest published release without a large payload. */
        const val LIST_PAGE_SIZE = 10
    }
}
