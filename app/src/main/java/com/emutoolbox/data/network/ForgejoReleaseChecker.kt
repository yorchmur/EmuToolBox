package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RepoHost
import com.emutoolbox.domain.extractNoteApkLinks
import com.emutoolbox.domain.isApk
import com.emutoolbox.domain.isZip
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.time.Clock
import javax.inject.Inject

/**
 * Checks releases on git.eden-emu.dev, mirroring [GitHubReleaseChecker]: `releases/latest` for the newest
 * stable release, the first non-draft entry of `releases?limit=10` with pre-releases, and one
 * `releases?limit=1` call to explain a stable 404. Any connection failure means the server could not be
 * reached, never "no network", since the phone may be online while this one server is down.
 */
class ForgejoReleaseChecker @Inject constructor(
    private val api: ForgejoApi,
    private val clock: Clock,
) : ReleaseChecker {

    /** [host] is always [RepoHost.EDEN]; the routing checker sends nothing else here. */
    override suspend fun check(
        host: RepoHost,
        owner: String,
        repo: String,
        includePrereleases: Boolean,
    ): CheckResult = try {
        if (includePrereleases) newestRelease(owner, repo) else latestStableRelease(owner, repo)
    } catch (_: IOException) {
        CheckResult.Failure(CheckError.ServerUnreachable)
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

    /** `releases/latest` 404'd: the repository is missing, has no releases, or has only pre-releases. */
    private suspend fun explainMissingStable(owner: String, repo: String): CheckError {
        val response = api.listReleases(owner, repo, limit = 1)
        return when (val c = classify(response)) {
            Classification.Ok -> if (response.body().isNullOrEmpty()) CheckError.NoReleases else CheckError.OnlyPreReleases
            Classification.NotFound -> CheckError.NotFound
            is Classification.Failed -> c.error
        }
    }

    private suspend fun newestRelease(owner: String, repo: String): CheckResult {
        val response = api.listReleases(owner, repo, limit = LIST_PAGE_SIZE)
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
        ForgejoErrorClassifier.classify(response.code(), response.headers()::get, clock.millis())

    /**
     * The attached assets; when none of them is an APK or ZIP, as with Eden's nightlies, the APKs linked
     * from the notes are added.
     */
    private fun ReleaseDto.toRelease(): Release {
        val attached = assets.map { ReleaseAsset(it.name, it.browserDownloadUrl) }
        val hasDownloadable = attached.any { isApk(it.name) || isZip(it.name) }
        return Release(
            tag = tagName,
            htmlUrl = htmlUrl,
            assets = if (hasDownloadable) attached else attached + extractNoteApkLinks(body),
        )
    }

    companion object {
        /** Room for a few drafts ahead of the newest published release without a large payload. */
        const val LIST_PAGE_SIZE = 10
    }
}
