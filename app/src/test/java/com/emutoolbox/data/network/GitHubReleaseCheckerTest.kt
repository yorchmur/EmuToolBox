package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseAsset
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class GitHubReleaseCheckerTest {
    private val server = MockWebServer()
    private val now = Instant.ofEpochSecond(1_700_000_000)
    private lateinit var checker: GitHubReleaseChecker

    @Before
    fun setUp() {
        server.start()
        val api = GitHubApi.create(server.url("/").toString(), GitHubApi.okHttpClient("EmuToolBox/test"))
        checker = GitHubReleaseChecker(api, Clock.fixed(now, ZoneOffset.UTC))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(code: Int, body: String) = MockResponse().setResponseCode(code).setBody(body)
        .addHeader("Content-Type", "application/json")

    private val releaseJson = """
        {
          "tag_name": "v1.19",
          "html_url": "https://github.com/hrydgard/ppsspp/releases/tag/v1.19",
          "draft": false,
          "assets": [
            {"name": "PPSSPP-arm64.apk", "browser_download_url": "https://github.com/d/PPSSPP-arm64.apk", "size": 1}
          ]
        }
    """.trimIndent()

    @Test
    fun `200 returns the latest release`() = runTest {
        server.enqueue(json(200, releaseJson))

        val result = checker.check("hrydgard", "ppsspp")

        assertEquals(
            CheckResult.Success(
                Release(
                    tag = "v1.19",
                    htmlUrl = "https://github.com/hrydgard/ppsspp/releases/tag/v1.19",
                    assets = listOf(ReleaseAsset("PPSSPP-arm64.apk", "https://github.com/d/PPSSPP-arm64.apk")),
                ),
            ),
            result,
        )
        val request = server.takeRequest()
        assertEquals("/repos/hrydgard/ppsspp/releases/latest", request.path)
        assertEquals("application/vnd.github+json", request.getHeader("Accept"))
        assertEquals(GitHubApi.API_VERSION, request.getHeader("X-GitHub-Api-Version"))
        assertEquals("EmuToolBox/test", request.getHeader("User-Agent"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `404 then repository 200 means no releases`() = runTest {
        server.enqueue(json(404, """{"message":"Not Found"}"""))
        server.enqueue(json(200, """{"full_name":"a/b"}"""))

        assertEquals(CheckResult.Failure(CheckError.NoReleases), checker.check("a", "b"))
        server.takeRequest()
        assertEquals("/repos/a/b", server.takeRequest().path)
    }

    @Test
    fun `404 then repository 404 means not found`() = runTest {
        server.enqueue(json(404, """{"message":"Not Found"}"""))
        server.enqueue(json(404, """{"message":"Not Found"}"""))

        assertEquals(CheckResult.Failure(CheckError.NotFound), checker.check("a", "b"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `403 with no remaining requests is a rate limit with reset time`() = runTest {
        server.enqueue(
            json(403, """{"message":"API rate limit exceeded"}""")
                .addHeader("X-RateLimit-Remaining", "0")
                .addHeader("X-RateLimit-Reset", "1700003600"),
        )

        assertEquals(CheckResult.Failure(CheckError.RateLimited(1_700_003_600_000)), checker.check("a", "b"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `429 is a rate limit`() = runTest {
        server.enqueue(json(429, "{}").addHeader("Retry-After", "60"))

        assertEquals(
            CheckResult.Failure(CheckError.RateLimited(now.toEpochMilli() + 60_000)),
            checker.check("a", "b"),
        )
    }

    @Test
    fun `rate limit on the follow-up call is reported as such`() = runTest {
        server.enqueue(json(404, "{}"))
        server.enqueue(json(403, "{}").addHeader("X-RateLimit-Remaining", "0"))

        assertEquals(CheckResult.Failure(CheckError.RateLimited(null)), checker.check("a", "b"))
    }

    @Test
    fun `403 with Retry-After is a secondary rate limit`() = runTest {
        server.enqueue(
            json(403, """{"message":"You have exceeded a secondary rate limit"}""")
                .addHeader("X-RateLimit-Remaining", "42")
                .addHeader("Retry-After", "120"),
        )

        assertEquals(
            CheckResult.Failure(CheckError.RateLimited(now.toEpochMilli() + 120_000)),
            checker.check("a", "b"),
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `403 without rate-limit headers is unknown`() = runTest {
        server.enqueue(json(403, "{}").addHeader("X-RateLimit-Remaining", "12"))

        assertEquals(CheckResult.Failure(CheckError.Unknown(403)), checker.check("a", "b"))
    }

    @Test
    fun `server error is unknown with its status`() = runTest {
        server.enqueue(json(502, "{}"))

        assertEquals(CheckResult.Failure(CheckError.Unknown(502)), checker.check("a", "b"))
    }

    @Test
    fun `dropped connection means no network`() = runTest {
        // OkHttp retries a connection failure once, so both attempts are dropped.
        repeat(2) { server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)) }

        assertEquals(CheckResult.Failure(CheckError.NoNetwork), checker.check("a", "b"))
    }

    @Test
    fun `malformed body is unknown`() = runTest {
        server.enqueue(json(200, """{"unexpected": true}"""))

        assertEquals(CheckResult.Failure(CheckError.Unknown(null)), checker.check("a", "b"))
    }
}
