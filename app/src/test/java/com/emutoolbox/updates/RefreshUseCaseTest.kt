package com.emutoolbox.updates

import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import com.emutoolbox.sources.UpdateSourceResult
import com.emutoolbox.testing.FakeDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger

class RefreshUseCaseTest {
    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC)
    private val db = FakeDatabase()
    private val sources = SourceRepository(db, clock)

    /** Results per `owner/repo`; anything not listed succeeds with tag v1. */
    private val results = mutableMapOf<String, CheckResult>()
    private val calls = mutableListOf<String>()
    private val checker = ReleaseChecker { owner, repo, _ ->
        calls += "$owner/$repo"
        results["$owner/$repo"] ?: success("v1")
    }

    private fun refresh(checker: ReleaseChecker = this.checker) = RefreshUseCase(db, db, checker, clock)

    private fun success(tag: String, vararg assets: String) = CheckResult.Success(
        Release(tag, "https://github.com/o/r/releases/tag/$tag", assets.map { ReleaseAsset(it, "https://dl/$it") }),
    )

    private suspend fun addSource(repo: String): Long =
        (sources.add(repo.uppercase(), "https://github.com/o/$repo") as AddSourceResult.Added).id

    @Test
    fun `new source gets a panel with its latest release`() = runTest {
        val id = addSource("one")
        assertNull(db.panel(id))
        results["o/one"] = success("v1.19", "app.apk")

        assertTrue(refresh()())

        val panel = db.panel(id)!!
        assertEquals("v1.19", panel.latestTag)
        assertEquals("https://github.com/o/r/releases/tag/v1.19", panel.releaseUrl)
        assertEquals(5_000L, panel.checkedAt)
        assertNull(panel.errorKind)
    }

    @Test
    fun `deleted source's panel stays gone after refresh`() = runTest {
        val keep = addSource("keep")
        val gone = addSource("gone")
        val useCase = refresh()
        useCase()
        assertEquals(setOf(keep, gone), db.panels.value.keys)

        sources.delete(gone)
        assertEquals(setOf(keep), db.panels.value.keys)
        useCase()

        assertEquals(setOf(keep), db.panels.value.keys)
        // Checks follow the Name order: "GONE" before "KEEP".
        assertEquals(listOf("o/gone", "o/keep", "o/keep"), calls)
    }

    @Test
    fun `sources are checked in name order`() = runTest {
        sources.add("Zeta", "https://github.com/o/zeta")
        sources.add("alpha", "https://github.com/o/alpha")
        sources.add("Mid", "https://github.com/o/mid")

        refresh()()

        assertEquals(listOf("o/alpha", "o/mid", "o/zeta"), calls)
    }

    @Test
    fun `under a rate limit the first source by name is the one checked`() = runTest {
        sources.add("Zeta", "https://github.com/o/zeta")
        sources.add("Alpha", "https://github.com/o/alpha")
        val limitedChecker = ReleaseChecker { owner, repo, _ ->
            calls += "$owner/$repo"
            CheckResult.Failure(CheckError.RateLimited(resetAtMillis = 9_000))
        }

        refresh(limitedChecker)()

        assertEquals(listOf("o/alpha"), calls)
    }

    @Test
    fun `orphan panels are removed`() = runTest {
        db.putPanel(PanelEntity(sourceId = 99, latestTag = "old"))

        refresh()()

        assertNull(db.panel(99))
    }

    @Test
    fun `one failing source does not affect the others`() = runTest {
        val ok = addSource("ok")
        val missing = addSource("missing")
        results["o/missing"] = CheckResult.Failure(CheckError.NotFound)

        refresh()()

        assertEquals("v1", db.panel(ok)!!.latestTag)
        assertNull(db.panel(ok)!!.errorKind)
        assertEquals(PanelErrorKind.NOT_FOUND, db.panel(missing)!!.errorKind)
        assertNull(db.panel(missing)!!.latestTag)
    }

    @Test
    fun `unexpected error fails only that source`() = runTest {
        val ok = addSource("ok")
        val broken = addSource("broken")
        val throwing = ReleaseChecker { owner, repo, _ ->
            if (repo == "broken") throw IllegalStateException("boom") else checker.check(owner, repo, false)
        }

        assertTrue(refresh(throwing)())

        assertEquals("v1", db.panel(ok)!!.latestTag)
        assertEquals(PanelErrorKind.UNKNOWN, db.panel(broken)!!.errorKind)
        assertNull(db.panel(broken)!!.errorDetail)
    }

    @Test
    fun `offline keeps previous content and records the reason`() = runTest {
        val id = addSource("app")
        results["o/app"] = success("v2", "app.apk")
        val useCase = refresh()
        useCase()

        results["o/app"] = CheckResult.Failure(CheckError.NoNetwork)
        useCase()

        val panel = db.panel(id)!!
        assertEquals("v2", panel.latestTag)
        assertEquals("https://github.com/o/r/releases/tag/v2", panel.releaseUrl)
        assertEquals(PanelErrorKind.NO_NETWORK, panel.errorKind)
        assertEquals(listOf("app.apk"), db.assetsOf(id).map { it.name })
    }

    @Test
    fun `success clears a previous error`() = runTest {
        val id = addSource("app")
        results["o/app"] = CheckResult.Failure(CheckError.Unknown(502))
        val useCase = refresh()
        useCase()
        assertEquals(PanelErrorKind.UNKNOWN, db.panel(id)!!.errorKind)
        assertEquals("502", db.panel(id)!!.errorDetail)

        results.remove("o/app")
        useCase()

        assertNull(db.panel(id)!!.errorKind)
        assertNull(db.panel(id)!!.errorDetail)
    }

    @Test
    fun `only apk and zip assets are stored and they replace earlier ones`() = runTest {
        val id = addSource("app")
        results["o/app"] = success("v1", "old.apk")
        val useCase = refresh()
        useCase()

        results["o/app"] = success("v2", "new-arm64.apk", "extras.ZIP", "new.APK", "checksums.txt", "driver.7z")
        useCase()

        assertEquals(listOf("new-arm64.apk", "extras.ZIP", "new.APK"), db.assetsOf(id).map { it.name })
    }

    @Test
    fun `zip assets are stored for a source without the Drivers tag`() = runTest {
        val id = addSource("app")
        results["o/app"] = success("v1", "app.apk", "driver.zip", "notes.txt")

        refresh()()

        assertEquals(listOf("app.apk", "driver.zip"), db.assetsOf(id).map { it.name })
    }

    @Test
    fun `previous version survives a refresh`() = runTest {
        val id = addSource("app")
        val useCase = refresh()
        useCase()
        db.putPanel(db.panel(id)!!.copy(previousTag = "v0"))

        useCase()

        assertEquals("v0", db.panel(id)!!.previousTag)
    }

    @Test
    fun `second concurrent refresh is a no-op`() = runTest {
        addSource("slow")
        val gate = CompletableDeferred<Unit>()
        val slowChecks = AtomicInteger()
        val useCase = refresh { _, _, _ ->
            slowChecks.incrementAndGet()
            gate.await()
            success("v1")
        }

        val first = async { useCase() }
        runCurrent()
        assertTrue(useCase.isRefreshing.value)

        assertFalse(useCase())

        gate.complete(Unit)
        assertTrue(first.await())
        assertEquals(1, slowChecks.get())
        assertFalse(useCase.isRefreshing.value)
    }

    @Test
    fun `rate limit stops further calls and marks the remaining sources`() = runTest {
        val ids = (1..6).map { addSource("r$it") }
        val limitedChecker = ReleaseChecker { owner, repo, _ ->
            calls += "$owner/$repo"
            CheckResult.Failure(CheckError.RateLimited(resetAtMillis = 9_000))
        }

        refresh(limitedChecker)()

        assertEquals(1, calls.size)
        ids.forEach { id ->
            val panel = db.panel(id)!!
            assertEquals(PanelErrorKind.RATE_LIMITED, panel.errorKind)
            assertEquals(9_000L, panel.rateLimitResetAt)
        }
    }

    @Test
    fun `checks run concurrently but at most four at a time`() = runTest {
        repeat(10) { addSource("r$it") }
        val inFlight = AtomicInteger()
        val maxInFlight = AtomicInteger()
        val gate = CompletableDeferred<Unit>()
        val useCase = refresh { _, _, _ ->
            maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
            gate.await()
            inFlight.decrementAndGet()
            success("v1")
        }

        val job = async { useCase() }
        runCurrent()
        assertEquals(RefreshUseCase.PARALLELISM, inFlight.get())

        gate.complete(Unit)
        job.await()
        assertEquals(RefreshUseCase.PARALLELISM, maxInFlight.get())
        assertEquals(10, db.panels.value.values.count { it.latestTag == "v1" })
    }

    @Test
    fun `results are written as they arrive`() = runTest {
        val fast = addSource("fast")
        val slow = addSource("slow")
        val slowGate = CompletableDeferred<Unit>()
        val useCase = refresh { _, repo, _ ->
            if (repo == "slow") slowGate.await()
            success("v-$repo")
        }

        val job = async { useCase() }
        runCurrent()
        assertEquals("v-fast", db.panel(fast)!!.latestTag)
        assertNull(db.panel(slow)!!.latestTag)

        slowGate.complete(Unit)
        job.await()
        assertEquals("v-slow", db.panel(slow)!!.latestTag)
    }

    /** Adds source `o/app` and refreshes it, running [edit] while its check is still in flight. */
    private suspend fun TestScope.refreshWhileEditing(result: CheckResult, edit: suspend (Long) -> Unit): Long {
        val id = addSource("app")
        val gate = CompletableDeferred<Unit>()
        val useCase = refresh { _, _, _ ->
            gate.await()
            result
        }
        val job = async { useCase() }
        runCurrent()
        edit(id)
        gate.complete(Unit)
        job.await()
        return id
    }

    @Test
    fun `result for the old repository is discarded after a repository change`() = runTest {
        val id = refreshWhileEditing(success("v9", "old.apk")) { id ->
            assertEquals(UpdateSourceResult.Updated, sources.update(id, "APP", "https://github.com/o/moved"))
        }

        assertNull(db.panel(id)!!.latestTag)
        assertNull(db.panel(id)!!.checkedAt)
        assertTrue(db.assetsOf(id).isEmpty())
    }

    @Test
    fun `failure for the old repository is discarded after a repository change`() = runTest {
        val id = refreshWhileEditing(CheckResult.Failure(CheckError.RateLimited(resetAtMillis = 9_000))) { id ->
            sources.update(id, "APP", "https://github.com/o/moved")
        }

        assertNull(db.panel(id)!!.errorKind)
        assertNull(db.panel(id)!!.rateLimitResetAt)
    }

    @Test
    fun `result lands after a rename during the check`() = runTest {
        val id = refreshWhileEditing(success("v9", "app.apk")) { id ->
            assertEquals(UpdateSourceResult.Updated, sources.update(id, "Renamed", "https://github.com/O/APP.git"))
        }

        assertEquals("v9", db.panel(id)!!.latestTag)
        assertEquals(listOf("app.apk"), db.assetsOf(id).map { it.name })
    }

    @Test
    fun `each source's pre-release setting reaches the checker`() = runTest {
        addSource("stable")
        val beta = addSource("beta")
        db.updateSource(db.getById(beta)!!.copy(includePrereleases = true), repoChanged = false)
        val seen = mutableMapOf<String, Boolean>()

        refresh { _, repo, includePrereleases ->
            synchronized(seen) { seen[repo] = includePrereleases }
            success("v1")
        }()

        assertEquals(mapOf("stable" to false, "beta" to true), seen)
    }

    @Test
    fun `only pre-releases failure is stored as such`() = runTest {
        val id = addSource("beta")
        results["o/beta"] = CheckResult.Failure(CheckError.OnlyPreReleases)

        refresh()()

        val panel = db.panel(id)!!
        assertEquals(PanelErrorKind.ONLY_PRERELEASES, panel.errorKind)
        assertNull(panel.latestTag)
    }
}
