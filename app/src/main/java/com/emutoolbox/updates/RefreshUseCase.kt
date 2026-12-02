package com.emutoolbox.updates

import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RepoHost
import com.emutoolbox.domain.isApk
import com.emutoolbox.domain.isZip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reconciles panels with the source list and checks every source's latest release.
 * Checks run concurrently (at most [PARALLELISM] requests in flight) and each result is written
 * as soon as it arrives. Once a host reports a rate limit, the sources on that host not yet checked are marked
 * rate limited without calling its API; sources on other hosts are still checked.
 */
@Singleton
class RefreshUseCase @Inject constructor(
    private val sourceDao: SourceDao,
    private val panelDao: PanelDao,
    private val checker: ReleaseChecker,
    private val clock: Clock,
) {
    private val mutex = Mutex()
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** Returns false without doing anything when a refresh is already running. */
    suspend operator fun invoke(): Boolean {
        if (!mutex.tryLock()) return false
        _isRefreshing.value = true
        try {
            panelDao.deleteOrphanPanels()
            panelDao.createMissingPanels()
            checkAll(sourceDao.getAll())
        } finally {
            _isRefreshing.value = false
            mutex.unlock()
        }
        return true
    }

    private suspend fun checkAll(sources: List<SourceEntity>) = coroutineScope {
        // Per host: one host's limit says nothing about another's.
        val rateLimits = ConcurrentHashMap<RepoHost, CheckError.RateLimited>()
        val permits = Semaphore(PARALLELISM)
        sources.map { source ->
            async {
                permits.withPermit {
                    val host = RepoHost.fromDomain(source.host)
                    val result = when {
                        // Never send a source's owner and repo to a host it was not saved with.
                        host == null -> CheckResult.Failure(CheckError.Unknown(null))
                        else -> rateLimits[host]?.let { CheckResult.Failure(it) } ?: checkIsolated(host, source)
                    }
                    val error = (result as? CheckResult.Failure)?.error
                    if (host != null && error is CheckError.RateLimited) rateLimits.putIfAbsent(host, error)
                    record(source, result)
                }
            }
        }.awaitAll()
    }

    /** An unexpected error fails only this source, instead of cancelling the others' checks. */
    private suspend fun checkIsolated(host: RepoHost, source: SourceEntity): CheckResult = try {
        checker.check(host, source.owner, source.repo, source.includePrereleases)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        CheckResult.Failure(CheckError.Unknown(null))
    }

    /** Written against the repository that was checked, so an edit made meanwhile discards it. */
    private suspend fun record(source: SourceEntity, result: CheckResult) {
        val sourceId = source.id
        val now = clock.millis()
        when (result) {
            is CheckResult.Success -> panelDao.recordSuccess(
                sourceId = sourceId,
                repoKey = source.repoKey,
                tag = result.release.tag,
                releaseUrl = result.release.htmlUrl,
                checkedAt = now,
                assets = result.release.assets
                    .filter { isApk(it.name) || isZip(it.name) }
                    .map { ReleaseAssetEntity(sourceId = sourceId, name = it.name, downloadUrl = it.downloadUrl) },
            )
            is CheckResult.Failure -> {
                val error = result.error
                panelDao.recordFailure(
                    sourceId = sourceId,
                    repoKey = source.repoKey,
                    kind = error.kind(),
                    detail = (error as? CheckError.Unknown)?.httpCode?.toString(),
                    rateLimitResetAt = (error as? CheckError.RateLimited)?.resetAtMillis,
                    checkedAt = now,
                )
            }
        }
    }

    private fun CheckError.kind(): PanelErrorKind = when (this) {
        CheckError.NoNetwork -> PanelErrorKind.NO_NETWORK
        CheckError.ServerUnreachable -> PanelErrorKind.SERVER_UNREACHABLE
        CheckError.NotFound -> PanelErrorKind.NOT_FOUND
        CheckError.NoReleases -> PanelErrorKind.NO_RELEASES
        CheckError.OnlyPreReleases -> PanelErrorKind.ONLY_PRERELEASES
        is CheckError.RateLimited -> PanelErrorKind.RATE_LIMITED
        is CheckError.Unknown -> PanelErrorKind.UNKNOWN
    }

    companion object {
        const val PARALLELISM = 4
    }
}
