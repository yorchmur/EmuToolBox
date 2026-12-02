package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.RepoHost
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/** Fixtures in `resources/eden` are cut from git.eden-emu.dev's real answers of 2026-11-30. */
class ForgejoReleaseCheckerTest {
    private val server = MockWebServer()
    private val now = Instant.ofEpochSecond(1_700_000_000)
    private lateinit var checker: ForgejoReleaseChecker

    @Before
    fun setUp() {
        server.start()
        val client = ForgejoApi.okHttpClient("EmuToolBox/test").newBuilder()
            .readTimeout(1, TimeUnit.SECONDS)
            .build()
        val api = ForgejoApi.create(server.url("/api/v1/").toString(), client)
        checker = ForgejoReleaseChecker(api, Clock.fixed(now, ZoneOffset.UTC))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun resource(path: String): String = checkNotNull(javaClass.getResource(path)) { path }.readText()

    private fun json(code: Int, body: String) = MockResponse().setResponseCode(code).setBody(body)
        .addHeader("Content-Type", "application/json")

    private val notFound = """{"message":"The target couldn't be found.","url":"https://git.eden-emu.dev/api/swagger","errors":[]}"""

    private fun release(tag: String, prerelease: Boolean = false, draft: Boolean = false, body: String = "") = """
        {
          "tag_name": "$tag",
          "html_url": "https://git.eden-emu.dev/eden-emu/eden/releases/tag/$tag",
          "draft": $draft,
          "prerelease": $prerelease,
          "body": ${kotlinx.serialization.json.JsonPrimitive(body)},
          "assets": [{"name": "Eden-$tag-standard.apk", "browser_download_url": "https://stable.eden-emu.dev/$tag/Eden-$tag-standard.apk"}]
        }
    """.trimIndent()

    private suspend fun check(includePrereleases: Boolean = false, owner: String = "eden-emu", repo: String = "eden") =
        checker.check(RepoHost.EDEN, owner, repo, includePrereleases)

    @Test
    fun `stable v0_2_1 with its attached assets`() = runTest {
        server.enqueue(json(200, resource("/eden/eden-v0.2.1.json")))

        val result = check() as CheckResult.Success

        assertEquals("v0.2.1", result.release.tag)
        assertEquals("https://git.eden-emu.dev/eden-emu/eden/releases/tag/v0.2.1", result.release.htmlUrl)
        assertEquals(35, result.release.assets.size)
        assertEquals(
            listOf(
                ReleaseAsset(
                    "Eden-Android-v0.2.1-chromeos.apk",
                    "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-chromeos.apk",
                ),
                ReleaseAsset("Eden-Android-v0.2.1-legacy.apk", "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-legacy.apk"),
                ReleaseAsset(
                    "Eden-Android-v0.2.1-optimized.apk",
                    "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-optimized.apk",
                ),
                ReleaseAsset(
                    "Eden-Android-v0.2.1-standard.apk",
                    "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-standard.apk",
                ),
            ),
            result.release.assets.filter { it.name.endsWith(".apk") },
        )
        val request = server.takeRequest()
        assertEquals("/api/v1/repos/eden-emu/eden/releases/latest", request.path)
        assertEquals("application/json", request.getHeader("Accept"))
        assertEquals("EmuToolBox/test", request.getHeader("User-Agent"))
        assertNull(request.getHeader("Authorization"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `nightly with no attached files takes its APKs from the notes`() = runTest {
        // The stable path reads `latest`; the nightly's newest release is a stable one.
        val nightlyList = resource("/eden/nightly-list.json")
        val nightly = nightlyList.trim().removePrefix("[").removeSuffix("]")
        server.enqueue(json(200, nightly))

        val result = check(owner = "eden-ci", repo = "nightly") as CheckResult.Success

        val tag = "v1795995219.ef22d01ad2"
        assertEquals(tag, result.release.tag)
        assertEquals("https://git.eden-emu.dev/eden-ci/nightly/releases/tag/$tag", result.release.htmlUrl)
        assertEquals(
            listOf(
                ReleaseAsset("Eden-Android-ef22d01ad2-standard.apk", "https://nightly.eden-emu.dev/$tag/Eden-Android-ef22d01ad2-standard.apk"),
                ReleaseAsset("Eden-Android-ef22d01ad2-optimized.apk", "https://nightly.eden-emu.dev/$tag/Eden-Android-ef22d01ad2-optimized.apk"),
                ReleaseAsset("Eden-Android-ef22d01ad2-legacy.apk", "https://nightly.eden-emu.dev/$tag/Eden-Android-ef22d01ad2-legacy.apk"),
            ),
            result.release.assets,
        )
    }

    @Test
    fun `nightly list with pre-releases on also reads the notes`() = runTest {
        server.enqueue(json(200, resource("/eden/nightly-list.json")))

        val result = check(includePrereleases = true, owner = "eden-ci", repo = "nightly") as CheckResult.Success

        assertEquals(3, result.release.assets.size)
        assertTrue(result.release.assets.all { it.downloadUrl.startsWith("https://nightly.eden-emu.dev/") })
        assertEquals("/api/v1/repos/eden-ci/nightly/releases?limit=10", server.takeRequest().path)
    }

    @Test
    fun `attached assets take precedence over links in the notes`() = runTest {
        server.enqueue(json(200, release("v0.3.0", body = "[x](https://nightly.eden-emu.dev/v1/notes.apk)")))

        val result = check() as CheckResult.Success

        assertEquals(listOf("Eden-v0.3.0-standard.apk"), result.release.assets.map { it.name })
    }

    @Test
    fun `notes are read when the attached files hold no APK or ZIP`() = runTest {
        val body = """
            {
              "tag_name": "v1", "html_url": "https://git.eden-emu.dev/a/b/releases/tag/v1",
              "body": "[apk](https://nightly.eden-emu.dev/v1/app.apk)",
              "assets": [{"name": "notes.txt", "browser_download_url": "https://stable.eden-emu.dev/v1/notes.txt"}]
            }
        """.trimIndent()
        server.enqueue(json(200, body))

        val result = check() as CheckResult.Success

        assertEquals(listOf("notes.txt", "app.apk"), result.release.assets.map { it.name })
    }

    @Test
    fun `notes without APK links give no files and the check still succeeds`() = runTest {
        server.enqueue(json(200, release("v1", body = "No files yet.").replace(Regex(""""assets": \[.*]"""), "\"assets\": []")))

        val result = check() as CheckResult.Success

        assertEquals(emptyList<ReleaseAsset>(), result.release.assets)
    }

    @Test
    fun `pre-release switch on picks the first non-draft`() = runTest {
        server.enqueue(
            json(
                200,
                "[${release("v0.4.0", draft = true)}, ${release("v0.3.0-rc1", prerelease = true)}, ${release("v0.2.1")}]",
            ),
        )

        val result = check(includePrereleases = true) as CheckResult.Success

        assertEquals("v0.3.0-rc1", result.release.tag)
        val request = server.takeRequest()
        assertEquals("/api/v1/repos/eden-emu/eden/releases?limit=10", request.path)
        assertFalse(request.path!!.contains("per_page"))
    }

    @Test
    fun `pre-release switch on with no releases`() = runTest {
        server.enqueue(json(200, "[]"))

        assertEquals(CheckResult.Failure(CheckError.NoReleases), check(includePrereleases = true))
    }

    @Test
    fun `pre-release switch on with a missing repository`() = runTest {
        server.enqueue(json(404, notFound))

        assertEquals(CheckResult.Failure(CheckError.NotFound), check(includePrereleases = true))
    }

    @Test
    fun `stable 404 for a missing repository is not found`() = runTest {
        server.enqueue(json(404, notFound))
        server.enqueue(json(404, notFound))

        assertEquals(CheckResult.Failure(CheckError.NotFound), check())
        assertEquals("/api/v1/repos/eden-emu/eden/releases/latest", server.takeRequest().path)
        assertEquals("/api/v1/repos/eden-emu/eden/releases?limit=1", server.takeRequest().path)
    }

    @Test
    fun `stable 404 with no releases at all is no releases`() = runTest {
        server.enqueue(json(404, notFound))
        server.enqueue(json(200, "[]"))

        assertEquals(CheckResult.Failure(CheckError.NoReleases), check())
    }

    @Test
    fun `stable 404 with only pre-releases is only pre-releases`() = runTest {
        server.enqueue(json(404, notFound))
        server.enqueue(json(200, "[${release("v0.3.0-rc1", prerelease = true)}]"))

        assertEquals(CheckResult.Failure(CheckError.OnlyPreReleases), check())
    }

    @Test
    fun `429 with Retry-After is rate limited`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "120"))

        assertEquals(
            CheckResult.Failure(CheckError.RateLimited(resetAtMillis = now.toEpochMilli() + 120_000)),
            check(),
        )
    }

    @Test
    fun `429 without a reset time is rate limited with none`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))

        assertEquals(CheckResult.Failure(CheckError.RateLimited(resetAtMillis = null)), check())
    }

    @Test
    fun `500 is an unknown error with its code`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(CheckResult.Failure(CheckError.Unknown(500)), check())
    }

    @Test
    fun `malformed JSON is an unknown error`() = runTest {
        server.enqueue(json(200, """{"tag_name": 5"""))

        assertEquals(CheckResult.Failure(CheckError.Unknown(null)), check())
    }

    @Test
    fun `a socket timeout means the server could not be reached`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        assertEquals(CheckResult.Failure(CheckError.ServerUnreachable), check())
    }

    @Test
    fun `a closed connection means the server could not be reached`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertEquals(CheckResult.Failure(CheckError.ServerUnreachable), check())
    }

    @Test
    fun `a server that is down means it could not be reached`() = runTest {
        server.shutdown()

        assertEquals(CheckResult.Failure(CheckError.ServerUnreachable), check())
    }
}
