package com.emutoolbox.testing

import android.content.Context
import androidx.room.Room
import com.emutoolbox.data.account.RetroAchievementsCredentialStore
import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials
import com.emutoolbox.data.account.TokenStore
import com.emutoolbox.data.db.AppDatabase
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.RetroAchievementsDao
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.details.DownloadStatus
import com.emutoolbox.details.DownloadStatusSource
import com.emutoolbox.details.Downloader
import com.emutoolbox.di.AccountModule
import com.emutoolbox.di.DatabaseModule
import com.emutoolbox.di.DocumentsModule
import com.emutoolbox.di.ServicesModule
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.RaAchievement
import com.emutoolbox.domain.RaComment
import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import com.emutoolbox.sources.DocumentRead
import com.emutoolbox.sources.SourcesDocuments
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object InMemoryDatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

    @Provides
    fun sourceDao(db: AppDatabase): SourceDao = db.sourceDao()

    @Provides
    fun panelDao(db: AppDatabase): PanelDao = db.panelDao()

    @Provides
    fun retroAchievementsDao(db: AppDatabase): RetroAchievementsDao = db.retroAchievementsDao()
}

/** No network or system downloads in instrumented tests. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [ServicesModule::class])
object FakeServicesModule {
    @Provides
    fun releaseChecker(): ReleaseChecker = ReleaseChecker { host, owner, repo, _ ->
        CheckResult.Success(Release("v1", "https://${host.domain}/$owner/$repo/releases/tag/v1", emptyList()))
    }

    @Provides
    fun downloader(): Downloader = FakeDownloads

    @Provides
    fun downloadStatusSource(): DownloadStatusSource = DownloadStatusSource { DownloadStatus.IN_PROGRESS }

    @Provides
    fun retroAchievementsService(): RetroAchievementsService = FakeRetroAchievementsService
}

/** Documents live in memory, so tests never open the system pickers' files. Unknown URIs are unreadable. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DocumentsModule::class])
object InMemoryDocumentsModule {
    @Provides
    @Singleton
    fun sourcesDocuments(): SourcesDocuments = object : SourcesDocuments {
        private val documents = mutableMapOf<String, String>()
        override suspend fun write(uri: String, text: String) {
            documents[uri] = text
        }
        override suspend fun read(uri: String, maxBytes: Int): DocumentRead {
            val text = documents[uri] ?: return DocumentRead.Unreadable
            return if (text.toByteArray().size > maxBytes) DocumentRead.TooLarge else DocumentRead.Content(text)
        }
    }
}

/** Starts signed out and keeps the token in memory, so tests never touch the Keystore or a real sign-in. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [AccountModule::class])
object InMemoryAccountModule {
    @Provides
    @Singleton
    fun tokenStore(): TokenStore = object : TokenStore {
        private var stored: StoredCredentials? = null
        override fun load() = stored
        override fun save(credentials: StoredCredentials): Boolean {
            stored = credentials
            return true
        }
        override fun clear() { stored = null }
    }

    @Provides
    @Singleton
    fun retroAchievementsCredentialStore(): RetroAchievementsCredentialStore = object : RetroAchievementsCredentialStore {
        private var stored: StoredRetroAchievementsCredentials? = null
        override fun load() = stored
        override fun save(credentials: StoredRetroAchievementsCredentials): Boolean {
            stored = credentials
            return true
        }
        override fun clear() { stored = null }
    }
}

/** Deterministic RetroAchievements service for instrumented tests; never hits the network. */
object FakeRetroAchievementsService : RetroAchievementsService {
    var consoles: RetroAchievementsResult<List<RaConsole>> = RetroAchievementsResult.Success(
        listOf(
            RaConsole(id = 3, name = "SNES"),
            RaConsole(id = 4, name = "Game Boy"),
        ),
    )

    var gamesByConsole: Map<Int, List<RaGameSummary>> = mapOf(
        3 to listOf(
            RaGameSummary(
                id = 355,
                consoleId = 3,
                title = "The Legend of Zelda: A Link to the Past",
                consoleName = "SNES",
                imageIcon = "/Images/000355.png",
                numAchievements = 50,
                points = 400,
            ),
            RaGameSummary(
                id = 228,
                consoleId = 3,
                title = "Super Mario World",
                consoleName = "SNES",
                imageIcon = "/Images/000228.png",
                numAchievements = 89,
                points = 600,
            ),
        ),
        4 to listOf(
            RaGameSummary(
                id = 504,
                consoleId = 4,
                title = "The Legend of Zelda: Link's Awakening",
                consoleName = "Game Boy",
                imageIcon = "/Images/000504.png",
                numAchievements = 65,
                points = 500,
            ),
        ),
    )

    var detailsByGame: Map<Int, RaGameDetails> = mapOf(
        355 to RaGameDetails(
            id = 355,
            title = "The Legend of Zelda: A Link to the Past",
            consoleId = 3,
            consoleName = "SNES",
            imageIcon = "/Images/000355.png",
            developer = "Nintendo",
            publisher = "Nintendo",
            genre = "Action-Adventure",
            released = "1991-11-21",
            numAchievements = 2,
            numAwardedToUser = 1,
            numAwardedToUserHardcore = 1,
            achievements = listOf(
                RaAchievement(
                    id = 1001,
                    title = "Master Sword",
                    description = "Pull the Master Sword from the pedestal in the Lost Woods.",
                    points = 10,
                    badgeName = "1001",
                    displayOrder = 1,
                    unlocked = true,
                    unlockedHardcore = true,
                ),
                RaAchievement(
                    id = 1002,
                    title = "Defeat Ganon",
                    description = "Defeat Ganon inside the Pyramid of Power and claim the Triforce.",
                    points = 25,
                    badgeName = "1002",
                    displayOrder = 2,
                    unlocked = false,
                    unlockedHardcore = false,
                ),
            ),
        ),
    )

    var commentsByAchievement: Map<Int, List<RaComment>> = mapOf(
        1001 to listOf(
            RaComment(user = "RetroFan", submitted = "2026-01-10T12:00:00Z", text = "Collect all three pendants first."),
            RaComment(user = "LinkMain", submitted = "2026-02-14T18:30:00Z", text = "Watch out for the fake swords!"),
        ),
    )

    override suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>> = consoles

    override suspend fun getGamesForConsole(
        consoleId: Int,
        consoleName: String,
    ): RetroAchievementsResult<List<RaGameSummary>> =
        RetroAchievementsResult.Success(gamesByConsole[consoleId].orEmpty())

    override suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails> =
        detailsByGame[gameId]?.let { RetroAchievementsResult.Success(it) }
            ?: RetroAchievementsResult.Failure(RetroAchievementsError.NotFound)

    override suspend fun getAchievementComments(
        achievementId: Int,
        offset: Int,
        count: Int,
    ): RetroAchievementsResult<RaCommentsPage> {
        val all = commentsByAchievement[achievementId].orEmpty()
        val slice = all.drop(offset).take(count)
        return RetroAchievementsResult.Success(RaCommentsPage(comments = slice, total = all.size))
    }
}

/** The downloads instrumented tests "start": recorded as `url to fileName`, never handed to the system. */
object FakeDownloads : Downloader {
    val enqueued = java.util.concurrent.CopyOnWriteArrayList<Pair<String, String>>()

    override suspend fun exists(fileName: String) = false

    override suspend fun enqueue(url: String, fileName: String, title: String): Long {
        enqueued += url to fileName
        return enqueued.size.toLong()
    }
}
