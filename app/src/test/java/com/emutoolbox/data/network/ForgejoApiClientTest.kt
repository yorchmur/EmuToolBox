package com.emutoolbox.data.network

import kotlinx.coroutines.test.runTest
import okhttp3.Cache
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The Eden client's HTTP cache, against a local server sending git.eden-emu.dev's cache headers. */
class ForgejoApiClientTest {
    @get:Rule val tempFolder = TemporaryFolder()

    private val server = MockWebServer()
    private lateinit var cache: Cache
    private lateinit var api: ForgejoApi

    @Before
    fun setUp() {
        server.start()
        cache = Cache(tempFolder.newFolder("eden-http"), 1024 * 1024)
        api = ForgejoApi.create(server.url("/api/v1/").toString(), ForgejoApi.okHttpClient("EmuToolBox/test", cache))
    }

    @After
    fun tearDown() {
        server.shutdown()
        cache.close()
    }

    private fun release(tag: String) = MockResponse().setResponseCode(200)
        .addHeader("Content-Type", "application/json")
        .addHeader("Cache-Control", "public, max-age=180")
        .setBody("""{"tag_name": "$tag", "html_url": "https://git.eden-emu.dev/a/b/releases/tag/$tag"}""")

    @Test
    fun `a second refresh within the freshness window is answered from the cache`() = runTest {
        server.enqueue(release("v0.2.1"))

        val first = api.latestRelease("eden-emu", "eden").body()!!.tagName
        val second = api.latestRelease("eden-emu", "eden").body()!!.tagName

        assertEquals("v0.2.1", first)
        assertEquals("v0.2.1", second)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a rate-limit refusal is not cached`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(429).addHeader("Retry-After", "60")
                .addHeader("Cache-Control", "public, max-age=180"),
        )
        server.enqueue(release("v0.2.1"))

        assertEquals(429, api.latestRelease("eden-emu", "eden").code())
        assertEquals("v0.2.1", api.latestRelease("eden-emu", "eden").body()!!.tagName)
        assertEquals(2, server.requestCount)
    }
}
