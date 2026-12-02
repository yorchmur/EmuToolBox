package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RepoHost
import javax.inject.Inject

/** Sends each check to the checker for the source's own host, so a lookup never reaches another host. */
class RoutingReleaseChecker @Inject constructor(
    private val gitHub: GitHubReleaseChecker,
    private val forgejo: ForgejoReleaseChecker,
) : ReleaseChecker {
    override suspend fun check(host: RepoHost, owner: String, repo: String, includePrereleases: Boolean): CheckResult =
        when (host) {
            RepoHost.GITHUB -> gitHub.check(host, owner, repo, includePrereleases)
            RepoHost.EDEN -> forgejo.check(host, owner, repo, includePrereleases)
        }
}
