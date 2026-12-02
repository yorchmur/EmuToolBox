package com.emutoolbox.data.network

import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.di.NetworkModule
import com.emutoolbox.testing.InMemoryTokenStore
import kotlinx.coroutines.test.runTest
import okhttp3.Cache
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The GitHub token reaches only the GitHub client. Both clients talk to the same local server here, so the
 * Eden client is shown to carry no token by how it is built, not by the GitHub client's host check.
 */
class TokenScopeTest {
    @get:Rule val tempFolder = TemporaryFolder()

    private val server = MockWebServer()
    private val credentials = GitHubCredentials(InMemoryTokenStore())
    private lateinit var gitHubCache: Cache
    private lateinit var edenCache: Cache
    private lateinit var gitHub: GitHubApi
    private lateinit var eden: ForgejoApi

    @Before
    fun setUp() {
        server.start()
        gitHubCache = Cache(tempFolder.newFolder(NetworkModule.GITHUB_CACHE_DIR), 1024 * 1024)
        edenCache = Cache(tempFolder.newFolder(NetworkModule.EDEN_CACHE_DIR), 1024 * 1024)
        gitHub = GitHubApi.create(
            server.url("/").toString(),
            GitHubApi.okHttpClient("EmuToolBox/test", gitHubCache, credentials, authHost = server.hostName),
        )
        eden = ForgejoApi.create(server.url("/api/v1/").toString(), ForgejoApi.okHttpClient("EmuToolBox/test", edenCache))
    }

    @After
    fun tearDown() {
        server.shutdown()
        gitHubCache.close()
        edenCache.close()
    }

    private fun release(tag: String) = MockResponse().setResponseCode(200)
        .addHeader("Content-Type", "application/json")
        .setBody("""{"tag_name": "$tag", "html_url": "https://example.com/releases/tag/$tag"}""")

    @Test
    fun `signed in, the Eden request carries no Authorization header while the GitHub one does`() = runTest {
        credentials.save("t1", "octocat")
        server.enqueue(release("gh"))
        server.enqueue(release("eden"))

        gitHub.latestRelease("a", "b")
        eden.latestRelease("eden-emu", "eden")

        assertEquals("Bearer t1", server.takeRequest().getHeader("Authorization"))
        val edenRequest = server.takeRequest()
        assertEquals("/api/v1/repos/eden-emu/eden/releases/latest", edenRequest.path)
        assertNull(edenRequest.getHeader("Authorization"))
    }

    @Test
    fun `signed out, the Eden request carries no Authorization header`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).addHeader("Content-Type", "application/json").setBody("[]"))

        eden.listReleases("eden-emu", "eden", limit = 1)

        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `the two clients keep their caches in different directories`() {
        assertNotEquals(NetworkModule.GITHUB_CACHE_DIR, NetworkModule.EDEN_CACHE_DIR)
        assertNotEquals(gitHubCache.directory.canonicalPath, edenCache.directory.canonicalPath)
    }
}
