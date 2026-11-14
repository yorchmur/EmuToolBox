package com.emutoolbox.data.network

import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.testing.InMemoryTokenStore
import kotlinx.coroutines.test.runTest
import okhttp3.Cache
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The API client's token handling and HTTP cache, against a local server. */
class GitHubApiClientTest {
    @get:Rule val tempFolder = TemporaryFolder()

    private val server = MockWebServer()
    private val store = InMemoryTokenStore()
    private val credentials = GitHubCredentials(store)
    private lateinit var cache: Cache
    private lateinit var api: GitHubApi

    @Before
    fun setUp() {
        server.start()
        cache = Cache(tempFolder.newFolder("http"), 1024 * 1024)
        val client = GitHubApi.okHttpClient("EmuToolBox/test", cache, credentials, authHost = server.hostName)
        api = GitHubApi.create(server.url("/").toString(), client)
    }

    @After
    fun tearDown() {
        server.shutdown()
        cache.close()
    }

    private fun release(tag: String) = MockResponse().setResponseCode(200)
        .addHeader("Content-Type", "application/json")
        .setBody("""{"tag_name": "$tag", "html_url": "https://github.com/a/b/releases/tag/$tag"}""")

    @Test
    fun `signed out requests carry no token`() = runTest {
        server.enqueue(release("v1"))

        api.latestRelease("a", "b")

        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `signed in requests carry the token`() = runTest {
        credentials.save("t1", "octocat")
        server.enqueue(release("v1"))

        api.latestRelease("a", "b")

        assertEquals("Bearer t1", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `an explicit Authorization header is left alone`() = runTest {
        credentials.save("t1", "octocat")
        server.enqueue(MockResponse().setBody("""{"login": "someone"}""").addHeader("Content-Type", "application/json"))

        assertEquals("someone", api.user("Bearer t2").body()?.login)
        assertEquals("Bearer t2", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `no token is sent to another host`() = runTest {
        credentials.save("t1", "octocat")
        val other = GitHubApi.create(
            server.url("/").toString(),
            GitHubApi.okHttpClient("EmuToolBox/test", credentials = credentials, authHost = "api.github.com"),
        )
        server.enqueue(release("v1"))

        other.latestRelease("a", "b")

        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `a rejected token is forgotten and the request retried anonymously`() = runTest {
        store.stored = StoredCredentials("revoked", "octocat")
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message": "Bad credentials"}"""))
        server.enqueue(release("v1"))

        val response = api.latestRelease("a", "b")

        assertEquals("v1", response.body()?.tagName)
        assertEquals("Bearer revoked", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
        assertNull(credentials.account.value)
        assertNull(store.stored)
    }

    @Test
    fun `a fresh answer is reused without a request`() = runTest {
        server.enqueue(release("v1").addHeader("Cache-Control", "public, max-age=60").addHeader("ETag", "\"e1\""))

        api.latestRelease("a", "b")
        val second = api.latestRelease("a", "b")

        assertEquals("v1", second.body()?.tagName)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a stale answer is revalidated and a 304 reuses it`() = runTest {
        server.enqueue(release("v1").addHeader("Cache-Control", "public, max-age=0").addHeader("ETag", "\"e1\""))
        server.enqueue(MockResponse().setResponseCode(304).addHeader("ETag", "\"e1\""))

        api.latestRelease("a", "b")
        val second = api.latestRelease("a", "b")

        assertEquals(200, second.code())
        assertEquals("v1", second.body()?.tagName)
        server.takeRequest()
        assertEquals("\"e1\"", server.takeRequest().getHeader("If-None-Match"))
    }

    @Test
    fun `a rate-limit refusal is not reused`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(403)
                .addHeader("X-RateLimit-Remaining", "0")
                .addHeader("Cache-Control", "public, max-age=60")
                .setBody("""{"message": "API rate limit exceeded"}"""),
        )
        server.enqueue(release("v1"))

        assertEquals(403, api.latestRelease("a", "b").code())
        assertEquals("v1", api.latestRelease("a", "b").body()?.tagName)
        assertEquals(2, server.requestCount)
    }

    /** GitHub's real answers vary on the token; OkHttp would otherwise write it into the cache file. */
    private fun cacheableRelease(tag: String) = release(tag)
        .addHeader("Cache-Control", "private, max-age=60")
        .addHeader("Vary", "Accept, Authorization, Cookie, X-GitHub-OTP")
        .addHeader("ETag", "\"e1\"")

    @Test
    fun `the token never reaches the cache files`() = runTest {
        credentials.save("gho_secret", "octocat")
        server.enqueue(cacheableRelease("v1"))

        api.latestRelease("a", "b")
        val second = api.latestRelease("a", "b")
        cache.flush()

        assertEquals("the answer was cached", 1, server.requestCount)
        assertEquals("v1", second.body()?.tagName)
        val files = cache.directory.walkTopDown().filter { it.isFile }.toList()
        assertTrue("cache files were written", files.isNotEmpty())
        files.forEach { assertFalse("${it.name} holds the token", it.readText().contains("gho_secret")) }
    }

    @Test
    fun `signing in or out drops cached answers`() = runTest {
        repeat(3) { server.enqueue(cacheableRelease("v1")) }

        api.latestRelease("a", "b")
        credentials.save("t1", "octocat")
        api.latestRelease("a", "b")
        credentials.signOut()
        api.latestRelease("a", "b")

        assertEquals(3, server.requestCount)
        assertNull(server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer t1", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `a rejected token drops cached answers`() = runTest {
        store.stored = StoredCredentials("revoked", "octocat")
        repeat(2) { server.enqueue(cacheableRelease("v1")) }

        api.latestRelease("a", "b")
        credentials.invalidate("revoked")
        api.latestRelease("a", "b")

        assertEquals(2, server.requestCount)
        assertEquals("Bearer revoked", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `an answer to a token other than the current one is not cached`() = runTest {
        credentials.save("t1", "octocat")
        repeat(2) {
            server.enqueue(
                MockResponse().setBody("""{"login": "someone"}""").addHeader("Content-Type", "application/json")
                    .addHeader("Cache-Control", "private, max-age=60").addHeader("Vary", "Authorization"),
            )
        }

        api.user("Bearer t2")
        api.user("Bearer t2")

        assertEquals(2, server.requestCount)
    }
}
