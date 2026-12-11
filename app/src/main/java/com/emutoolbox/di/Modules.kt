package com.emutoolbox.di

import android.content.Context
import android.os.Build
import androidx.room.Room
import com.emutoolbox.BuildConfig
import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.data.account.KeystoreRetroAchievementsCredentialStore
import com.emutoolbox.data.account.KeystoreTokenStore
import com.emutoolbox.data.account.RetroAchievementsCredentialStore
import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.data.account.TokenStore
import com.emutoolbox.data.db.AppDatabase
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.RetroAchievementsDao
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.network.ForgejoApi
import com.emutoolbox.data.network.GitHubApi
import com.emutoolbox.data.network.GitHubDeviceFlowApi
import com.emutoolbox.data.network.RetroAchievementsApi
import com.emutoolbox.data.network.RetroAchievementsServiceImpl
import com.emutoolbox.data.network.RoutingReleaseChecker
import com.emutoolbox.details.DownloadStatusSource
import com.emutoolbox.details.Downloader
import com.emutoolbox.details.SystemDownloadService
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RetroAchievementsService
import com.emutoolbox.sources.ContentResolverDocuments
import com.emutoolbox.sources.SourcesDocuments
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.Cache
import java.io.File
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SupportedAbis

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides
    fun sourceDao(db: AppDatabase): SourceDao = db.sourceDao()

    @Provides
    fun panelDao(db: AppDatabase): PanelDao = db.panelDao()

    @Provides
    fun retroAchievementsDao(db: AppDatabase): RetroAchievementsDao = db.retroAchievementsDao()
}

/** The GitHub OAuth App client ID for device-flow sign-in; blank when the build has none. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GitHubClientId

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val USER_AGENT = "EmuToolBox/${BuildConfig.VERSION_NAME}"
    internal const val GITHUB_CACHE_DIR = "github-http"
    private const val GITHUB_CACHE_BYTES = 10L * 1024 * 1024
    internal const val EDEN_CACHE_DIR = "eden-http"
    private const val EDEN_CACHE_BYTES = 5L * 1024 * 1024

    @Provides
    @Singleton
    fun gitHubApi(@ApplicationContext context: Context, credentials: GitHubCredentials): GitHubApi {
        val cache = Cache(File(context.cacheDir, GITHUB_CACHE_DIR), GITHUB_CACHE_BYTES)
        return GitHubApi.create(GitHubApi.BASE_URL, GitHubApi.okHttpClient(USER_AGENT, cache, credentials))
    }

    /** Its own client and cache directory: no GitHub credentials, and untouched by account changes. */
    @Provides
    @Singleton
    fun forgejoApi(@ApplicationContext context: Context): ForgejoApi {
        val cache = Cache(File(context.cacheDir, EDEN_CACHE_DIR), EDEN_CACHE_BYTES)
        return ForgejoApi.create(ForgejoApi.BASE_URL, ForgejoApi.okHttpClient(USER_AGENT, cache))
    }

    @Provides
    @Singleton
    fun gitHubDeviceFlowApi(): GitHubDeviceFlowApi =
        GitHubDeviceFlowApi.create(GitHubDeviceFlowApi.BASE_URL, GitHubDeviceFlowApi.okHttpClient(USER_AGENT))

    /** Dedicated cache-free client for retroachievements.org so the `y` API key is never cached on disk. */
    @Provides
    @Singleton
    fun retroAchievementsApi(credentials: RetroAchievementsCredentials): RetroAchievementsApi =
        RetroAchievementsApi.create(
            RetroAchievementsApi.BASE_URL,
            RetroAchievementsApi.okHttpClient(USER_AGENT, credentials),
        )

    @Provides
    @GitHubClientId
    fun gitHubClientId(): String = BuildConfig.GITHUB_CLIENT_ID
}

/** Where the GitHub token and RetroAchievements key are kept; replaced with in-memory stores in instrumented tests. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AccountModule {
    @Binds
    abstract fun tokenStore(impl: KeystoreTokenStore): TokenStore

    @Binds
    abstract fun retroAchievementsCredentialStore(
        impl: KeystoreRetroAchievementsCredentialStore,
    ): RetroAchievementsCredentialStore
}

@Module
@InstallIn(SingletonComponent::class)
object PlatformModule {
    @Provides
    fun clock(): Clock = Clock.systemDefaultZone()

    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @SupportedAbis
    fun supportedAbis(): List<String> = Build.SUPPORTED_ABIS.toList()
}

/** Bindings to real network and download services; replaced with fakes in instrumented tests. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ServicesModule {
    @Binds
    abstract fun releaseChecker(impl: RoutingReleaseChecker): ReleaseChecker

    @Binds
    abstract fun downloader(impl: SystemDownloadService): Downloader

    @Binds
    abstract fun downloadStatusSource(impl: SystemDownloadService): DownloadStatusSource

    @Binds
    abstract fun retroAchievementsService(impl: RetroAchievementsServiceImpl): RetroAchievementsService
}

/** Access to the documents the user picks for export and import; replaced with a fake in instrumented tests. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DocumentsModule {
    @Binds
    abstract fun sourcesDocuments(impl: ContentResolverDocuments): SourcesDocuments
}
