package com.emutoolbox.sources

import com.emutoolbox.data.account.GitHubAuth
import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.data.account.RaSignInFailure
import com.emutoolbox.data.account.RetroAchievementsAuth
import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.data.account.SignInFailure
import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials
import com.emutoolbox.data.network.GitHubApi
import com.emutoolbox.data.network.GitHubDeviceFlowApi
import com.emutoolbox.data.network.RetroAchievementsApi
import android.database.sqlite.SQLiteConstraintException
import app.cash.turbine.test
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.MAX_IMPORT_BYTES
import com.emutoolbox.domain.MAX_IMPORT_SOURCES
import com.emutoolbox.testing.FakeDatabase
import com.emutoolbox.testing.FakeSourcesDocuments
import com.emutoolbox.testing.InMemoryRetroAchievementsCredentialStore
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val server = MockWebServer()
    private val store = InMemoryTokenStore()
    private val credentials = GitHubCredentials(store)
    private val raStore = InMemoryRetroAchievementsCredentialStore()
    private val raCredentials = RetroAchievementsCredentials(raStore)
    private val db = FakeDatabase()
    private val documents = FakeSourcesDocuments()

    /** 29 November 2026, 10:15 UTC. */
    private val clock = Clock.fixed(Instant.parse("2026-11-29T10:15:30Z"), ZoneOffset.UTC)
    private val repository = SourceRepository(db, clock)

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
        val raAuth = RetroAchievementsAuth(
            api = RetroAchievementsApi.create(base, RetroAchievementsApi.okHttpClient("t")),
            credentials = raCredentials,
            io = dispatcher,
        )
        return SettingsViewModel(repository, credentials, auth, raCredentials, raAuth, documents, clock, dispatcher)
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

    // Export and import

    private fun entry(name: String, repo: String, tags: String = "[]", pre: Boolean = false) =
        """{"name":"$name","source":"https://github.com/$repo","tags":$tags,"includePrereleases":$pre}"""

    private fun sourcesFile(vararg entries: String, version: Int = 1) =
        """{"format":"emutoolbox-sources","version":$version,"exportedAt":"2026-11-29T10:15:30Z","sources":[${entries.joinToString(",")}]}"""

    private suspend fun addThree() {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony, PSP", includePrereleases = true)
        repository.add("Azahar", "https://github.com/azahar-emu/azahar")
        repository.add("Dolphin", "https://github.com/dolphin-emu/dolphin")
    }

    @Test
    fun `export is possible only with saved sources`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.canExport.collect {} }
        advanceUntilIdle()
        assertFalse(vm.canExport.value)

        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        advanceUntilIdle()
        assertTrue(vm.canExport.value)
    }

    @Test
    fun `suggested name uses the local date`() {
        assertEquals("emutoolbox-sources-2026-11-29.json", viewModel().suggestedExportName())
    }

    @Test
    fun `export writes the sources file and reports the count`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        val vm = viewModel()

        vm.messages.test {
            vm.export("content://doc/1")
            assertEquals(SettingsMessage.Exported(3), awaitItem())
        }

        assertEquals(mapOf("content://doc/1" to repository.exportText().text), documents.written)
    }

    @Test
    fun `a write failure is reported and changes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        documents.failWrites = true
        val before = db.getAll()
        val vm = viewModel()

        vm.messages.test {
            vm.export("content://doc/1")
            assertEquals(SettingsMessage.ExportFailed, awaitItem())
        }
        assertEquals(before, db.getAll())
    }

    @Test
    fun `import reports added, already saved and invalid counts`() = runTest(mainDispatcherRule.dispatcher) {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        documents.serve(
            "content://doc/in",
            sourcesFile(
                entry("Azahar", "azahar-emu/azahar"),
                entry("Dolphin", "dolphin-emu/dolphin", """["Nintendo"]""", pre = true),
                entry("PSP emulator", "HRYDGARD/PPSSPP"),
                entry("Azahar again", "azahar-emu/azahar"),
                entry("   ", "a/blank"),
            ),
        )
        val vm = viewModel()

        vm.messages.test {
            vm.import("content://doc/in")
            assertEquals(SettingsMessage.Imported(added = 2, alreadySaved = 2, invalid = 1), awaitItem())
        }
        assertEquals(listOf("Azahar", "Dolphin", "PPSSPP"), db.getAll().map { it.name })
        assertEquals(listOf(MAX_IMPORT_BYTES), documents.readLimits)
    }

    @Test
    fun `rejected files change nothing`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        val before = db.getAll()
        documents.readable["content://big"] = DocumentRead.TooLarge
        documents.serve("content://text", "PPSSPP https://github.com/hrydgard/ppsspp")
        documents.serve("content://other", """{"name": "not ours"}""")
        documents.serve("content://v2", sourcesFile(entry("New", "a/new"), version = 2))
        documents.serve("content://many", sourcesFile(*Array(MAX_IMPORT_SOURCES + 1) { entry("S$it", "a/s$it") }))
        val vm = viewModel()

        vm.messages.test {
            vm.import("content://big")
            assertEquals(SettingsMessage.FileTooLarge, awaitItem())
            vm.import("content://text")
            assertEquals(SettingsMessage.InvalidFile, awaitItem())
            vm.import("content://other")
            assertEquals(SettingsMessage.InvalidFile, awaitItem())
            vm.import("content://unreadable")
            assertEquals(SettingsMessage.InvalidFile, awaitItem())
            vm.import("content://v2")
            assertEquals(SettingsMessage.NewerVersion, awaitItem())
            vm.import("content://many")
            assertEquals(SettingsMessage.TooManySources, awaitItem())
        }
        assertEquals(before, db.getAll())
    }

    @Test
    fun `a failed save is reported`() = runTest(mainDispatcherRule.dispatcher) {
        val racing = object : SourceDao by db {
            override suspend fun insertAll(sources: List<SourceEntity>) = throw SQLiteConstraintException("UNIQUE")
        }
        val base = server.url("/").toString()
        val auth = GitHubAuth(
            deviceFlow = GitHubDeviceFlowApi.create(base, GitHubDeviceFlowApi.okHttpClient("t")),
            api = GitHubApi.create(base, GitHubApi.okHttpClient("t")),
            credentials = credentials,
            clientId = "client-1",
            io = mainDispatcherRule.dispatcher,
        )
        val raAuth = RetroAchievementsAuth(
            api = RetroAchievementsApi.create(base, RetroAchievementsApi.okHttpClient("t")),
            credentials = raCredentials,
            io = mainDispatcherRule.dispatcher,
        )
        val vm = SettingsViewModel(
            SourceRepository(racing, clock),
            credentials,
            auth,
            raCredentials,
            raAuth,
            documents,
            clock,
            mainDispatcherRule.dispatcher,
        )
        documents.serve("content://doc/in", sourcesFile(entry("A", "a/b")))

        vm.messages.test {
            vm.import("content://doc/in")
            assertEquals(SettingsMessage.ImportFailed, awaitItem())
        }
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `each message is delivered once, also when no one was collecting`() = runTest(mainDispatcherRule.dispatcher) {
        documents.serve("content://doc/in", sourcesFile(entry("A", "a/b")))
        val vm = viewModel()

        // As during rotation: the import finishes while the screen is not collecting.
        vm.import("content://doc/in")
        advanceUntilIdle()
        assertEquals(1, db.getAll().size)

        vm.messages.test {
            assertEquals(SettingsMessage.Imported(added = 1, alreadySaved = 0, invalid = 0), awaitItem())
            expectNoEvents()
        }
        vm.messages.test { expectNoEvents() }
    }

    @Test
    fun `a signed-in export holds no token and no login`() = runTest(mainDispatcherRule.dispatcher) {
        store.stored = StoredCredentials("gho_secret123", "octocat")
        raStore.stored = StoredRetroAchievementsCredentials("RetroPlayer", "ra_super_secret_key")
        addThree()
        val vm = viewModel()
        backgroundScope.launch { vm.account.collect {} }
        backgroundScope.launch { vm.raAccount.collect {} }
        advanceUntilIdle()
        assertEquals("octocat", vm.account.value.login)
        assertEquals("RetroPlayer", vm.raAccount.value.username)

        vm.messages.test {
            vm.export("content://doc/1")
            assertEquals(SettingsMessage.Exported(3), awaitItem())
        }

        val text = documents.written.getValue("content://doc/1")
        assertFalse(text.contains("gho_secret123"))
        assertFalse(text.contains("octocat"))
        assertFalse(text.contains("RetroPlayer"))
        assertFalse(text.contains("ra_super_secret_key"))
    }

    @Test
    fun `RetroAchievements sign-in validates, saves and closes dialog`() = runTest(mainDispatcherRule.dispatcher) {
        server.enqueue(json("""{"User":"RetroPlayer"}"""))
        val vm = viewModel()
        backgroundScope.launch { vm.raAccount.collect {} }
        advanceUntilIdle()

        vm.openRaSignIn()
        vm.updateRaUsername("RetroPlayer")
        vm.updateRaApiKey("ra_valid_key")
        vm.submitRaSignIn()
        vm.raSignIn.first { !it.open }
        advanceUntilIdle()

        assertFalse(vm.raSignIn.value.open)
        assertEquals(RaAccountUiState(signedIn = true, username = "RetroPlayer"), vm.raAccount.value)
        assertEquals(StoredRetroAchievementsCredentials("RetroPlayer", "ra_valid_key"), raStore.stored)
    }

    @Test
    fun `RetroAchievements invalid credentials keep dialog open with typed values`() = runTest(mainDispatcherRule.dispatcher) {
        server.enqueue(MockResponse().setResponseCode(401))
        val vm = viewModel()
        backgroundScope.launch { vm.raAccount.collect {} }
        advanceUntilIdle()

        vm.openRaSignIn()
        vm.updateRaUsername("RetroPlayer")
        vm.updateRaApiKey("wrong_key")
        vm.submitRaSignIn()
        vm.raSignIn.first { it.error != null }

        assertTrue(vm.raSignIn.value.open)
        assertEquals("RetroPlayer", vm.raSignIn.value.username)
        assertEquals("wrong_key", vm.raSignIn.value.apiKey)
        assertEquals(RaSignInFailure.InvalidCredentials, vm.raSignIn.value.error)
        assertNull(raStore.stored)
    }

    @Test
    fun `RetroAchievements sign-out clears stored credentials`() = runTest(mainDispatcherRule.dispatcher) {
        raStore.stored = StoredRetroAchievementsCredentials("RetroPlayer", "ra_valid_key")
        val vm = viewModel()
        backgroundScope.launch { vm.raAccount.collect {} }
        advanceUntilIdle()
        assertTrue(vm.raAccount.value.signedIn)

        vm.signOutRa()
        advanceUntilIdle()

        assertFalse(vm.raAccount.value.signedIn)
        assertNull(raStore.stored)
    }
}
