package com.emutoolbox.di

import android.content.Context
import android.os.Build
import androidx.room.Room
import com.emutoolbox.BuildConfig
import com.emutoolbox.data.db.AppDatabase
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.network.GitHubApi
import com.emutoolbox.data.network.GitHubReleaseChecker
import com.emutoolbox.details.DownloadStatusSource
import com.emutoolbox.details.Downloader
import com.emutoolbox.details.SystemDownloadService
import com.emutoolbox.domain.ReleaseChecker
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun gitHubApi(): GitHubApi =
        GitHubApi.create(GitHubApi.BASE_URL, GitHubApi.okHttpClient("EmuToolBox/${BuildConfig.VERSION_NAME}"))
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
    abstract fun releaseChecker(impl: GitHubReleaseChecker): ReleaseChecker

    @Binds
    abstract fun downloader(impl: SystemDownloadService): Downloader

    @Binds
    abstract fun downloadStatusSource(impl: SystemDownloadService): DownloadStatusSource
}
