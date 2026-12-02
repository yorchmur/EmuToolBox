package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.RepoHost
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

    private fun release(tag: String, prerelease: Boolean = false, draft: Boolean = false, asset: String = "app.apk") = """
        {
          "tag_name": "$tag",
          "html_url": "https://github.com/a/b/releases/tag/$tag",
          "draft": $draft,
          "prerelease": $prerelease,
          "assets": [{"name": "$asset", "browser_download_url": "https://github.com/d/$asset"}]
        }
    """.trimIndent()

    @Test
    fun `200 returns the latest release`() = runTest {
        server.enqueue(json(200, releaseJson))

        val result = checker.check(RepoHost.GITHUB, "hrydgard", "ppsspp", includePrereleases = false)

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
    fun `404 then empty release list means no releases`() = runTest {
        server.enqueue(json(404, """{"message":"Not Found"}"""))
        server.enqueue(json(200, "[]"))

        assertEquals(CheckResult.Failure(CheckError.NoReleases), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
        assertEquals("/repos/a/b/releases/latest", server.takeRequest().path)
        assertEquals("/repos/a/b/releases?per_page=1", server.takeRequest().path)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `404 then non-empty release list means only pre-releases`() = runTest {
        server.enqueue(json(404, """{"message":"Not Found"}"""))
        server.enqueue(json(200, "[${release("v1.82.0-beta.8", prerelease = true)}]"))

        assertEquals(
            CheckResult.Failure(CheckError.OnlyPreReleases),
            checker.check(RepoHost.GITHUB, "sassiestrhihno", "boxshelf-beta", includePrereleases = false),
        )
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `stable release is chosen over a newer pre-release when pre-releases are off`() = runTest {
        server.enqueue(json(200, release("v1.9")))

        val result = checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false)

        assertEquals("v1.9", (result as CheckResult.Success).release.tag)
        assertEquals("/repos/a/b/releases/latest", server.takeRequest().path)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `newest release wins when pre-releases are on`() = runTest {
        server.enqueue(json(200, "[${release("v2.0-beta.1", prerelease = true, asset = "beta.apk")}, ${release("v1.9")}]"))

        val result = checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = true)

        assertEquals(
            CheckResult.Success(
                Release(
                    tag = "v2.0-beta.1",
                    htmlUrl = "https://github.com/a/b/releases/tag/v2.0-beta.1",
                    assets = listOf(ReleaseAsset("beta.apk", "https://github.com/d/beta.apk")),
                ),
            ),
            result,
        )
        assertEquals("/repos/a/b/releases?per_page=${GitHubReleaseChecker.LIST_PAGE_SIZE}", server.takeRequest().path)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `drafts are skipped when pre-releases are on`() = runTest {
        server.enqueue(json(200, "[${release("v3-draft", draft = true)}, ${release("v2.0-beta.1", prerelease = true)}]"))

        val result = checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = true)

        assertEquals("v2.0-beta.1", (result as CheckResult.Success).release.tag)
    }

    @Test
    fun `empty or drafts-only list means no releases when pre-releases are on`() = runTest {
        server.enqueue(json(200, "[]"))
        server.enqueue(json(200, "[${release("v1", draft = true)}]"))

        assertEquals(CheckResult.Failure(CheckError.NoReleases), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = true))
        assertEquals(CheckResult.Failure(CheckError.NoReleases), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = true))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `404 means not found when pre-releases are on`() = runTest {
        server.enqueue(json(404, """{"message":"Not Found"}"""))

        assertEquals(CheckResult.Failure(CheckError.NotFound), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = true))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `rate limit is reported when pre-releases are on`() = runTest {
        server.enqueue(
            json(403, "{}")
                .addHeader("X-RateLimit-Remaining", "0")
                .addHeader("X-RateLimit-Reset", "1700003600"),
        )

        assertEquals(
            CheckResult.Failure(CheckError.RateLimited(1_700_003_600_000)),
            checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = true),
        )
    }

    @Test
    fun `404 then release list 404 means not found`() = runTest {
        server.enqueue(json(404, """{"message":"Not Found"}"""))
        server.enqueue(json(404, """{"message":"Not Found"}"""))

        assertEquals(CheckResult.Failure(CheckError.NotFound), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `403 with no remaining requests is a rate limit with reset time`() = runTest {
        server.enqueue(
            json(403, """{"message":"API rate limit exceeded"}""")
                .addHeader("X-RateLimit-Remaining", "0")
                .addHeader("X-RateLimit-Reset", "1700003600"),
        )

        assertEquals(CheckResult.Failure(CheckError.RateLimited(1_700_003_600_000)), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `429 is a rate limit`() = runTest {
        server.enqueue(json(429, "{}").addHeader("Retry-After", "60"))

        assertEquals(
            CheckResult.Failure(CheckError.RateLimited(now.toEpochMilli() + 60_000)),
            checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false),
        )
    }

    @Test
    fun `rate limit on the follow-up call is reported as such`() = runTest {
        server.enqueue(json(404, "{}"))
        server.enqueue(json(403, "{}").addHeader("X-RateLimit-Remaining", "0"))

        assertEquals(CheckResult.Failure(CheckError.RateLimited(null)), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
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
            checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false),
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `403 without rate-limit headers is unknown`() = runTest {
        server.enqueue(json(403, "{}").addHeader("X-RateLimit-Remaining", "12"))

        assertEquals(CheckResult.Failure(CheckError.Unknown(403)), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
    }

    @Test
    fun `server error is unknown with its status`() = runTest {
        server.enqueue(json(502, "{}"))

        assertEquals(CheckResult.Failure(CheckError.Unknown(502)), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
    }

    @Test
    fun `dropped connection means no network`() = runTest {
        // OkHttp retries a connection failure once, so both attempts are dropped.
        repeat(2) { server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)) }

        assertEquals(CheckResult.Failure(CheckError.NoNetwork), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
    }

    @Test
    fun `malformed body is unknown`() = runTest {
        server.enqueue(json(200, """{"unexpected": true}"""))

        assertEquals(CheckResult.Failure(CheckError.Unknown(null)), checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false))
    }

    @Test
    fun `release notes are never read for GitHub sources`() = runTest {
        server.enqueue(
            json(
                200,
                """
                {
                  "tag_name": "v1", "html_url": "https://github.com/a/b/releases/tag/v1",
                  "body": "[apk](https://nightly.eden-emu.dev/v1/app.apk) https://github.com/a/b/releases/download/v1/x.apk",
                  "assets": []
                }
                """.trimIndent(),
            ),
        )

        val result = checker.check(RepoHost.GITHUB, "a", "b", includePrereleases = false)

        assertEquals(emptyList<ReleaseAsset>(), (result as CheckResult.Success).release.assets)
    }
}
