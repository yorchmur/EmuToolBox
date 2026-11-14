package com.emutoolbox.sources

import com.emutoolbox.data.account.GitHubAuth
import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.data.account.SignInFailure
import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.data.network.GitHubApi
import com.emutoolbox.data.network.GitHubDeviceFlowApi
import com.emutoolbox.testing.FakeDatabase
import com.emutoolbox.testing.InMemoryTokenStore
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val server = MockWebServer()
    private val store = InMemoryTokenStore()
    private val credentials = GitHubCredentials(store)

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun viewModel(clientId: String = "client-1"): SettingsViewModel {
        val base = server.url("/").toString()
        val dispatcher = mainDispatcherRule.dispatcher
        val auth = GitHubAuth(
            deviceFlow = GitHubDeviceFlowApi.create(base, GitHubDeviceFlowApi.okHttpClient("t")),
            api = GitHubApi.create(base, GitHubApi.okHttpClient("t")),
            credentials = credentials,
            clientId = clientId,
            io = dispatcher,
        )
        return SettingsViewModel(SourceRepository(FakeDatabase(), Clock.systemUTC()), credentials, auth, dispatcher)
    }

    private fun json(body: String) = MockResponse().addHeader("Content-Type", "application/json").setBody(body)

    private val deviceCode = """{"device_code": "dc", "user_code": "WDJB-MJHT",
        "verification_uri": "https://github.com/login/device", "expires_in": 900, "interval": 5}"""

    @Test
    fun `loads the stored account`() = runTest(mainDispatcherRule.dispatcher) {
        store.stored = StoredCredentials("t1", "octocat")
        val vm = viewModel()
        backgroundScope.launch { vm.account.collect {} }
        advanceUntilIdle()

        assertEquals(AccountUiState(signInAvailable = true, signedIn = true, login = "octocat"), vm.account.value)
    }

    @Test
    fun `the account is loading until the store has been read`() = runTest(mainDispatcherRule.dispatcher) {
        store.stored = StoredCredentials("t1", "octocat")
        val vm = viewModel()

        assertEquals(AccountUiState(signInAvailable = true, loading = true), vm.account.value)

        backgroundScope.launch { vm.account.collect {} }
        advanceUntilIdle()
        assertEquals(AccountUiState(signInAvailable = true, signedIn = true, login = "octocat"), vm.account.value)
    }

    @Test
    fun `sign-in is unavailable without a client ID`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel(clientId = "")
        backgroundScope.launch { vm.account.collect {} }
        advanceUntilIdle()

        assertEquals(AccountUiState(signInAvailable = false), vm.account.value)
    }

    @Test
    fun `sign in shows the code, then the account once approved`() = runTest(mainDispatcherRule.dispatcher) {
        server.enqueue(json(deviceCode))
        server.enqueue(json("""{"access_token": "gho_1"}"""))
        server.enqueue(json("""{"login": "octocat"}"""))
        val vm = viewModel()
        backgroundScope.launch { vm.account.collect {} }

        vm.startSignIn()
        assertEquals(
            SignInUiState.Waiting("WDJB-MJHT", "https://github.com/login/device"),
            vm.signIn.first { it is SignInUiState.Waiting },
        )
        vm.signIn.first { it == SignInUiState.Idle }
        advanceUntilIdle()

        assertEquals(AccountUiState(signInAvailable = true, signedIn = true, login = "octocat"), vm.account.value)
    }

    @Test
    fun `a failed sign-in shows the reason`() = runTest(mainDispatcherRule.dispatcher) {
        server.enqueue(json(deviceCode))
        server.enqueue(json("""{"error": "access_denied"}"""))
        val vm = viewModel()

        vm.startSignIn()

        assertEquals(SignInUiState.Failed(SignInFailure.Denied), vm.signIn.first { it is SignInUiState.Failed })
    }

    @Test
    fun `cancel stops polling`() = runTest(mainDispatcherRule.dispatcher) {
        server.enqueue(json(deviceCode))
        val vm = viewModel()

        vm.startSignIn()
        vm.signIn.first { it is SignInUiState.Waiting }
        vm.closeSignIn()
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(SignInUiState.Idle, vm.signIn.value)
        assertEquals(1, server.requestCount)
        assertNull(store.stored)
    }

    @Test
    fun `sign out forgets the account`() = runTest(mainDispatcherRule.dispatcher) {
        store.stored = StoredCredentials("t1", "octocat")
        val vm = viewModel()
        backgroundScope.launch { vm.account.collect {} }
        advanceUntilIdle()

        vm.signOut()
        advanceUntilIdle()

        assertEquals(AccountUiState(signInAvailable = true), vm.account.value)
        assertNull(store.stored)
    }
}
