package com.emutoolbox.testing

import android.content.Context
import androidx.room.Room
import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.data.account.TokenStore
import com.emutoolbox.data.db.AppDatabase
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.details.DownloadStatus
import com.emutoolbox.details.DownloadStatusSource
import com.emutoolbox.details.Downloader
import com.emutoolbox.di.AccountModule
import com.emutoolbox.di.DatabaseModule
import com.emutoolbox.di.DocumentsModule
import com.emutoolbox.di.ServicesModule
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseChecker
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
