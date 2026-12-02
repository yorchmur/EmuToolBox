package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.RepoHost
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock

/** Each host's checker talks to its own server here, so a request reaching the wrong one is visible. */
class RoutingReleaseCheckerTest {
    private val gitHubServer = MockWebServer()
    private val edenServer = MockWebServer()
    private lateinit var checker: RoutingReleaseChecker

    @Before
    fun setUp() {
        gitHubServer.start()
        edenServer.start()
        val clock = Clock.systemUTC()
        val gitHub = GitHubApi.create(gitHubServer.url("/").toString(), GitHubApi.okHttpClient("EmuToolBox/test"))
        val eden = ForgejoApi.create(edenServer.url("/api/v1/").toString(), ForgejoApi.okHttpClient("EmuToolBox/test"))
        checker = RoutingReleaseChecker(GitHubReleaseChecker(gitHub, clock), ForgejoReleaseChecker(eden, clock))
    }

    @After
    fun tearDown() {
        gitHubServer.shutdown()
        edenServer.shutdown()
    }

    private fun release(tag: String) = MockResponse().setResponseCode(200)
        .addHeader("Content-Type", "application/json")
        .setBody("""{"tag_name": "$tag", "html_url": "https://example.com/releases/tag/$tag"}""")

    @Test
    fun `an Eden source is checked on the Eden server only`() = runTest {
        edenServer.enqueue(release("v0.2.1"))

        val result = checker.check(RepoHost.EDEN, "eden-emu", "eden", includePrereleases = false)

        assertEquals("v0.2.1", (result as CheckResult.Success).release.tag)
        assertEquals("/api/v1/repos/eden-emu/eden/releases/latest", edenServer.takeRequest().path)
        assertEquals(0, gitHubServer.requestCount)
    }

    @Test
    fun `a GitHub source is checked on GitHub only`() = runTest {
        gitHubServer.enqueue(release("v1.19"))

        val result = checker.check(RepoHost.GITHUB, "hrydgard", "ppsspp", includePrereleases = false)

        assertEquals("v1.19", (result as CheckResult.Success).release.tag)
        assertEquals("/repos/hrydgard/ppsspp/releases/latest", gitHubServer.takeRequest().path)
        assertEquals(0, edenServer.requestCount)
    }
}
