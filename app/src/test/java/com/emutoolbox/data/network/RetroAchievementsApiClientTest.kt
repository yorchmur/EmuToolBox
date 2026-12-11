package com.emutoolbox.data.network

import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.testing.InMemoryRetroAchievementsCredentialStore
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class RetroAchievementsApiClientTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `injects y query parameter only for matching host and attaches no disk cache`() = runTest {
        val store = InMemoryRetroAchievementsCredentialStore(
            StoredRetroAchievementsCredentials("RetroPlayer", "secret_api_key"),
        )
        val creds = RetroAchievementsCredentials(store)
        val client = RetroAchievementsApi.okHttpClient(
            userAgent = "EmuToolBox/test",
            credentials = creds,
            authHost = server.hostName,
        )
        assertNull("RA OkHttpClient must not attach an on-disk HTTP cache", client.cache)

        val api = RetroAchievementsApi.create(server.url("/").toString(), client)
        server.enqueue(MockResponse().setBody("""[{"ID":3,"Name":"SNES","Active":true,"IsGameSystem":true}]"""))

        val response = api.consoleIds()
        assertTrue(response.isSuccessful)
        val req = server.takeRequest()
        assertEquals("secret_api_key", req.requestUrl?.queryParameter("y"))
        assertEquals("EmuToolBox/test", req.getHeader("User-Agent"))
    }

    @Test
    fun `never sends y query parameter to another host`() = runTest {
        val store = InMemoryRetroAchievementsCredentialStore(
            StoredRetroAchievementsCredentials("RetroPlayer", "secret_api_key"),
        )
        val creds = RetroAchievementsCredentials(store)
        val client = RetroAchievementsApi.okHttpClient(
            userAgent = "EmuToolBox/test",
            credentials = creds,
            authHost = "retroachievements.org",
        )
        val api = RetroAchievementsApi.create(server.url("/").toString(), client)
        server.enqueue(MockResponse().setBody("[]"))

        api.consoleIds()
        val req = server.takeRequest()
        assertNull("Must not attach RA key to non-matching host", req.requestUrl?.queryParameter("y"))
    }

    @Test
    fun `invalidates credentials on HTTP 401 for interceptor-authenticated request`() = runTest {
        val store = InMemoryRetroAchievementsCredentialStore(
            StoredRetroAchievementsCredentials("RetroPlayer", "revoked_key"),
        )
        val creds = RetroAchievementsCredentials(store)
        val client = RetroAchievementsApi.okHttpClient(
            userAgent = "EmuToolBox/test",
            credentials = creds,
            authHost = server.hostName,
        )
        val api = RetroAchievementsApi.create(server.url("/").toString(), client)
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Unauthenticated"}"""))

        val response = api.consoleIds()
        assertEquals(401, response.code())
        assertNull(creds.apiKey())
        assertNull(store.stored)
    }

    @Test
    fun `explicit y parameter on validation request does not trigger invalidation on 401`() = runTest {
        val store = InMemoryRetroAchievementsCredentialStore(
            StoredRetroAchievementsCredentials("SavedUser", "saved_key"),
        )
        val creds = RetroAchievementsCredentials(store)
        val client = RetroAchievementsApi.okHttpClient(
            userAgent = "EmuToolBox/test",
            credentials = creds,
            authHost = server.hostName,
        )
        val api = RetroAchievementsApi.create(server.url("/").toString(), client)
        server.enqueue(MockResponse().setResponseCode(401))

        api.userProfile("OtherUser", "bad_candidate_key")

        assertEquals("saved_key", creds.apiKey())
        assertEquals("bad_candidate_key", server.takeRequest().requestUrl?.queryParameter("y"))
    }

    @Test
    fun `decodes empty array Achievements quirk cleanly`() = runTest {
        val api = RetroAchievementsApi.create(
            server.url("/").toString(),
            RetroAchievementsApi.okHttpClient("EmuToolBox/test"),
        )
        server.enqueue(
            MockResponse().setBody(
                """{"ID":999,"Title":"Empty Game","ConsoleID":3,"ConsoleName":"SNES","NumAchievements":0,"Achievements":[]}""",
            ),
        )

        val response = api.gameInfoAndUserProgress(gameId = 999, username = "RetroPlayer")
        assertTrue(response.isSuccessful)
        assertEquals(emptyMap<String, RaAchievementDto>(), response.body()?.achievements)
    }

    @Test
    fun `error classifier maps codes and exceptions without leaking URLs or keys`() {
        assertEquals(RetroAchievementsError.InvalidCredentials, RetroAchievementsErrorClassifier.fromHttpCode(401))
        assertEquals(RetroAchievementsError.InvalidCredentials, RetroAchievementsErrorClassifier.fromHttpCode(403))
        assertEquals(RetroAchievementsError.NotFound, RetroAchievementsErrorClassifier.fromHttpCode(404))
        assertEquals(RetroAchievementsError.RateLimited, RetroAchievementsErrorClassifier.fromHttpCode(429))
        assertEquals(RetroAchievementsError.ServerUnavailable, RetroAchievementsErrorClassifier.fromHttpCode(503))
        assertEquals(RetroAchievementsError.Unexpected(418), RetroAchievementsErrorClassifier.fromHttpCode(418))
        val err = RetroAchievementsErrorClassifier.fromThrowable(
            IOException("Failed connecting to https://retroachievements.org/API/test?y=TOP_SECRET_KEY"),
        )
        assertEquals(RetroAchievementsError.NoNetwork, err)
    }
}
