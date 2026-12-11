package com.emutoolbox.data.account

import com.emutoolbox.data.network.RetroAchievementsApi
import com.emutoolbox.testing.InMemoryRetroAchievementsCredentialStore
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class RetroAchievementsAuthTest {
    private val server = MockWebServer()
    private val store = InMemoryRetroAchievementsCredentialStore()
    private val credentials = RetroAchievementsCredentials(store)

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun auth(dispatcher: kotlinx.coroutines.CoroutineDispatcher): RetroAchievementsAuth {
        val api = RetroAchievementsApi.create(
            baseUrl = server.url("/").toString(),
            client = RetroAchievementsApi.okHttpClient("test-agent"),
        )
        return RetroAchievementsAuth(api, credentials, dispatcher)
    }

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).addHeader("Content-Type", "application/json").setBody(body)

    @Test
    fun `trims inputs, verifies profile and saves canonical username`() = runTest {
        server.enqueue(json("""{"User":"RetroPlayer","TotalPoints":1200}"""))
        val result = auth(StandardTestDispatcher(testScheduler)).signIn("  retroplayer ", "  secret_key_123  ")

        assertEquals(RaSignInResult.Success("RetroPlayer"), result)
        assertEquals(StoredRetroAchievementsCredentials("RetroPlayer", "secret_key_123"), store.stored)
        val req = server.takeRequest()
        assertEquals("retroplayer", req.requestUrl?.queryParameter("u"))
        assertEquals("secret_key_123", req.requestUrl?.queryParameter("y"))
    }

    @Test
    fun `rejects HTTP 401, 403 and 404 without saving`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        listOf(401, 403, 404).forEach { code ->
            server.enqueue(MockResponse().setResponseCode(code).setBody("""{"message":"Unauthenticated"}"""))
            val result = auth(dispatcher).signIn("user", "bad_key")
            assertEquals(RaSignInResult.Failure(RaSignInFailure.InvalidCredentials), result)
            assertNull(store.stored)
        }
    }

    @Test
    fun `rejects empty user profile body as invalid credentials`() = runTest {
        server.enqueue(json("""{}"""))
        val result = auth(StandardTestDispatcher(testScheduler)).signIn("ghost", "key")

        assertEquals(RaSignInResult.Failure(RaSignInFailure.InvalidCredentials), result)
        assertNull(store.stored)
    }

    @Test
    fun `reports rate limit on HTTP 429`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))
        val result = auth(StandardTestDispatcher(testScheduler)).signIn("user", "key")

        assertEquals(RaSignInResult.Failure(RaSignInFailure.RateLimited), result)
        assertNull(store.stored)
    }

    @Test
    fun `reports network failure when server is unreachable`() = runTest {
        server.shutdown()
        val result = auth(StandardTestDispatcher(testScheduler)).signIn("user", "key")

        assertEquals(RaSignInResult.Failure(RaSignInFailure.NoNetwork), result)
        assertNull(store.stored)
    }

    @Test
    fun `reports storage failure when Keystore save fails`() = runTest {
        store.failSaves = true
        server.enqueue(json("""{"User":"RetroPlayer"}"""))
        val result = auth(StandardTestDispatcher(testScheduler)).signIn("RetroPlayer", "key")

        assertEquals(RaSignInResult.Failure(RaSignInFailure.CannotStore), result)
        assertNull(store.stored)
    }
}
