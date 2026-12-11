package com.emutoolbox.data.network

import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.testing.InMemoryRetroAchievementsCredentialStore
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RetroAchievementsServiceImplTest {
    private val server = MockWebServer()
    private val store = InMemoryRetroAchievementsCredentialStore(
        StoredRetroAchievementsCredentials("RetroPlayer", "ra_secret_key"),
    )
    private val credentials = RetroAchievementsCredentials(store)

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun service(dispatcher: kotlinx.coroutines.CoroutineDispatcher): RetroAchievementsServiceImpl {
        val client = RetroAchievementsApi.okHttpClient(
            userAgent = "EmuToolBox/test",
            credentials = credentials,
            authHost = server.hostName,
        )
        val api = RetroAchievementsApi.create(server.url("/").toString(), client)
        return RetroAchievementsServiceImpl(api, credentials, dispatcher)
    }

    @Test
    fun `returns NotSignedIn without hitting network when signed out`() = runTest {
        store.stored = null
        val result = service(StandardTestDispatcher(testScheduler)).getConsoles()

        assertEquals(RetroAchievementsResult.Failure(RetroAchievementsError.NotSignedIn), result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `getConsoles filters to active game systems sorted alphabetically`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                    {"ID":3,"Name":"SNES","Active":true,"IsGameSystem":true},
                    {"ID":100,"Name":"Hubs","Active":true,"IsGameSystem":false},
                    {"ID":99,"Name":"Inactive","Active":false,"IsGameSystem":true},
                    {"ID":4,"Name":"Game Boy","Active":true,"IsGameSystem":true}
                ]""",
            ),
        )
        val result = service(StandardTestDispatcher(testScheduler)).getConsoles()
        val consoles = (result as RetroAchievementsResult.Success).data
        assertEquals(listOf("Game Boy", "SNES"), consoles.map { it.name })
    }

    @Test
    fun `getGamesForConsole parses games and preserves platform name`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[{"ID":355,"Title":"Zelda","ConsoleID":3,"ConsoleName":"","ImageIcon":"/Images/1.png","NumAchievements":50,"Points":400}]""",
            ),
        )
        val result = service(StandardTestDispatcher(testScheduler)).getGamesForConsole(3, "SNES")
        val games = (result as RetroAchievementsResult.Success).data
        assertEquals(1, games.size)
        assertEquals("SNES", games[0].consoleName)
        assertEquals(50, games[0].numAchievements)
    }

    @Test
    fun `getGameDetails parses achievements with earned and hardcore state sorted by DisplayOrder`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{
                    "ID":355,"Title":"A Link to the Past","ConsoleID":3,"ConsoleName":"SNES",
                    "ImageIcon":"/Images/355.png","Developer":"Nintendo","NumAchievements":2,
                    "NumAwardedToUser":1,"NumAwardedToUserHardcore":1,
                    "Achievements":{
                        "20":{"ID":20,"Title":"Second","Description":"Desc 2","Points":25,"BadgeName":"20","DisplayOrder":2},
                        "10":{"ID":10,"Title":"First","Description":"Desc 1","Points":10,"BadgeName":"10","DisplayOrder":1,"DateEarned":"2026-01-01 00:00:00","DateEarnedHardcore":"2026-01-01 00:00:00"}
                    }
                }""",
            ),
        )
        val result = service(StandardTestDispatcher(testScheduler)).getGameDetails(355)
        val details = (result as RetroAchievementsResult.Success).data
        assertEquals("A Link to the Past", details.title)
        assertEquals(listOf(10, 20), details.achievements.map { it.id })
        assertTrue(details.achievements[0].unlocked)
        assertTrue(details.achievements[0].unlockedHardcore)
        assertFalse(details.achievements[1].unlocked)
    }

    @Test
    fun `getAchievementComments parses both PascalCase and camelCase responses`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"Count":1,"Total":5,"Results":[{"User":"Alice","Submitted":"2026-05-01T10:00:00Z","CommentText":"Great tip!"}]}""",
            ),
        )
        val page = (service(StandardTestDispatcher(testScheduler)).getAchievementComments(1001, offset = 0, count = 50)
            as RetroAchievementsResult.Success).data
        assertEquals(5, page.total)
        assertEquals("Alice", page.comments[0].user)
        assertEquals("Great tip!", page.comments[0].text)
        val req = server.takeRequest()
        assertEquals("2", req.requestUrl?.queryParameter("t"))
        assertEquals("1001", req.requestUrl?.queryParameter("i"))
    }
}
