package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.ReleaseChecker
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.time.Clock
import javax.inject.Inject

class GitHubReleaseChecker @Inject constructor(
    private val api: GitHubApi,
    private val clock: Clock,
) : ReleaseChecker {

    override suspend fun check(owner: String, repo: String): CheckResult = try {
        val response = api.latestRelease(owner, repo)
        when (val c = GitHubErrorClassifier.classify(response.code(), response.headers()::get, clock.millis())) {
            Classification.Ok -> response.body()?.let { CheckResult.Success(it.toRelease()) }
                ?: CheckResult.Failure(CheckError.Unknown(response.code()))
            Classification.NotFound -> CheckResult.Failure(probeRepository(owner, repo))
            is Classification.Failed -> CheckResult.Failure(c.error)
        }
    } catch (_: IOException) {
        CheckResult.Failure(CheckError.NoNetwork)
    } catch (_: SerializationException) {
        CheckResult.Failure(CheckError.Unknown(null))
    }

    /** One follow-up call tells a repository without releases apart from a missing one. */
    private suspend fun probeRepository(owner: String, repo: String): CheckError {
        val response = api.repository(owner, repo)
        return when (val c = GitHubErrorClassifier.classify(response.code(), response.headers()::get, clock.millis())) {
            Classification.Ok -> CheckError.NoReleases
            Classification.NotFound -> CheckError.NotFound
            is Classification.Failed -> c.error
        }
    }

    private fun ReleaseDto.toRelease() = Release(
        tag = tagName,
        htmlUrl = htmlUrl,
        assets = assets.map { ReleaseAsset(it.name, it.browserDownloadUrl) },
    )
}
