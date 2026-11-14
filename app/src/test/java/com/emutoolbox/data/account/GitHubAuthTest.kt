package com.emutoolbox.data.account

import com.emutoolbox.data.network.GitHubApi
import com.emutoolbox.data.network.GitHubDeviceFlowApi
import com.emutoolbox.testing.InMemoryTokenStore
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Device flow against a local server; polling waits run on virtual time. */
class GitHubAuthTest {
    private val server = MockWebServer()
    private val store = InMemoryTokenStore()
    private val credentials = GitHubCredentials(store)

    private val code = DeviceCode(
        deviceCode = "dc",
        userCode = "WDJB-MJHT",
        verificationUri = "https://github.com/login/device",
        expiresInSeconds = 900,
        intervalSeconds = 5,
    )

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun TestScope.auth(clientId: String = "client-1"): GitHubAuth {
        val base = server.url("/").toString()
        return GitHubAuth(
            deviceFlow = GitHubDeviceFlowApi.create(base, GitHubDeviceFlowApi.okHttpClient("EmuToolBox/test")),
            api = GitHubApi.create(base, GitHubApi.okHttpClient("EmuToolBox/test")),
            credentials = credentials,
            clientId = clientId,
            io = UnconfinedTestDispatcher(testScheduler),
        )
    }

    private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code)
        .addHeader("Content-Type", "application/json").setBody(body)

    private fun pending() = json("""{"error": "authorization_pending"}""")
    private fun token(value: String = "gho_1") = json("""{"access_token": "$value", "token_type": "bearer", "scope": ""}""")
    private fun user(login: String = "octocat") = json("""{"login": "$login"}""")

    @Test
    fun `requestCode returns the code and sends the client ID with no scope`() = runTest {
        server.enqueue(
            json(
                """{"device_code": "dc", "user_code": "WDJB-MJHT", "verification_uri": "https://github.com/login/device",
                   "expires_in": 900, "interval": 5}""",
            ),
        )

        val result = auth().requestCode()

        assertEquals(DeviceCodeResult.Success(code), result)
        val request = server.takeRequest()
        assertEquals("/login/device/code", request.path)
        assertEquals("application/json", request.getHeader("Accept"))
        assertEquals("client_id=client-1", request.body.readUtf8())
    }

    @Test
    fun `requestCode reports a disabled device flow`() = runTest {
        server.enqueue(json("""{"error": "device_flow_disabled"}""", code = 400))

        assertEquals(DeviceCodeResult.Failure(SignInFailure.Disabled), auth().requestCode())
    }

    @Test
    fun `requestCode offline reports no network`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertEquals(DeviceCodeResult.Failure(SignInFailure.NoNetwork), auth().requestCode())
    }

    @Test
    fun `without a client ID nothing is requested`() = runTest {
        val auth = auth(clientId = "")

        assertFalse(auth.isAvailable)
        assertEquals(DeviceCodeResult.Failure(SignInFailure.NotConfigured), auth.requestCode())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `approval after pending saves the token and login`() = runTest {
        server.enqueue(pending())
        server.enqueue(token())
        server.enqueue(user())

        val result = auth().awaitApproval(code)

        assertEquals(SignInResult.Success(GitHubAccount("octocat")), result)
        assertEquals(StoredCredentials("gho_1", "octocat"), store.stored)
        assertEquals(GitHubAccount("octocat"), credentials.account.value)
        assertEquals(10_000L, currentTime)

        val poll = server.takeRequest()
        assertEquals("/login/oauth/access_token", poll.path)
        assertEquals(
            "client_id=client-1&device_code=dc&grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code",
            poll.body.readUtf8(),
        )
        server.takeRequest()
        val userRequest = server.takeRequest()
        assertEquals("/user", userRequest.path)
        assertEquals("Bearer gho_1", userRequest.getHeader("Authorization"))
    }

    @Test
    fun `slow_down uses the interval GitHub gives`() = runTest {
        server.enqueue(json("""{"error": "slow_down", "interval": 10}"""))
        server.enqueue(pending())
        server.enqueue(token())
        server.enqueue(user())

        auth().awaitApproval(code)

        assertEquals((5 + 10 + 10) * 1000L, currentTime)
    }

    @Test
    fun `slow_down without an interval adds five seconds`() = runTest {
        server.enqueue(json("""{"error": "slow_down"}"""))
        server.enqueue(token())
        server.enqueue(user())

        auth().awaitApproval(code)

        assertEquals((5 + 10) * 1000L, currentTime)
    }

    @Test
    fun `the code expires when the waits pass expires_in`() = runTest {
        repeat(2) { server.enqueue(pending()) }

        val result = auth().awaitApproval(code.copy(expiresInSeconds = 12))

        assertEquals(SignInResult.Failure(SignInFailure.Expired), result)
        assertEquals(2, server.requestCount)
        assertNull(store.stored)
    }

    @Test
    fun `expired_token and access_denied end the sign-in`() = runTest {
        server.enqueue(json("""{"error": "expired_token"}"""))
        assertEquals(SignInResult.Failure(SignInFailure.Expired), auth().awaitApproval(code))

        server.enqueue(json("""{"error": "access_denied"}"""))
        assertEquals(SignInResult.Failure(SignInFailure.Denied), auth().awaitApproval(code))
        assertNull(store.stored)
    }

    @Test
    fun `an unexpected error reports the HTTP status`() = runTest {
        server.enqueue(json("""{"error": "incorrect_client_credentials"}""", code = 400))

        assertEquals(SignInResult.Failure(SignInFailure.Unknown(400)), auth().awaitApproval(code))
    }

    @Test
    fun `a network drop while polling is retried`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        server.enqueue(token())
        server.enqueue(user())

        val result = auth().awaitApproval(code)

        assertEquals(SignInResult.Success(GitHubAccount("octocat")), result)
    }

    @Test
    fun `a failed login lookup still signs in`() = runTest {
        server.enqueue(token())
        server.enqueue(MockResponse().setResponseCode(500))

        val result = auth().awaitApproval(code)

        assertEquals(SignInResult.Success(GitHubAccount(null)), result)
        assertEquals(StoredCredentials("gho_1", null), store.stored)
    }

    @Test
    fun `a token the device cannot store fails the sign-in`() = runTest {
        store.failSaves = true
        server.enqueue(token())
        server.enqueue(user())

        val result = auth().awaitApproval(code)

        assertEquals(SignInResult.Failure(SignInFailure.CannotStore), result)
        assertNull(store.stored)
        assertNull(credentials.account.value)
    }
}
