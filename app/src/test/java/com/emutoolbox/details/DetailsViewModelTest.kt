package com.emutoolbox.details

import androidx.lifecycle.SavedStateHandle
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.shell.Details
import com.emutoolbox.sources.AddSourceResult
import com.emutoolbox.sources.SourceRepository
import com.emutoolbox.testing.FakeDatabase
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Clock

class DetailsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val db = FakeDatabase()

    private class FakeDownloader : Downloader {
        val existing = mutableSetOf<String>()
        val enqueued = mutableListOf<Pair<String, String>>()
        var fail = false

        override suspend fun exists(fileName: String) = fileName in existing

        override suspend fun enqueue(url: String, fileName: String, title: String): Long {
            if (fail) error("DownloadManager unavailable")
            enqueued += url to fileName
            return 100L + enqueued.size
        }
    }

    private val downloader = FakeDownloader()

    private suspend fun source(panel: (Long) -> PanelEntity?, vararg assets: Pair<String, String>): Long {
        val id = (SourceRepository(db, Clock.systemUTC()).add("PPSSPP", "https://github.com/hrydgard/ppsspp")
            as AddSourceResult.Added).id
        panel(id)?.let(db::putPanel)
        db.insertAssets(assets.map { (name, url) -> ReleaseAssetEntity(sourceId = id, name = name, downloadUrl = url) })
        return id
    }

    private fun viewModel(id: Long) = DetailsViewModel(
        SavedStateHandle(mapOf(Details.SOURCE_ID to id)),
        db,
        downloader,
        listOf("arm64-v8a"),
    )

    /** Keeps the WhileSubscribed state flowing, as the screen would. */
    private fun TestScope.observe(vm: DetailsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
    }

    private val release = { id: Long ->
        PanelEntity(id, latestTag = "v1.19", releaseUrl = "https://github.com/hrydgard/ppsspp/releases/tag/v1.19")
    }

    @Test
    fun `never downloaded shows the release and offers the ABI-matching APK`() = runTest {
        val id = source(release, "app-universal.apk" to "https://dl/u", "app-arm64-v8a.apk" to "https://dl/a")
        val vm = viewModel(id)
        observe(vm)

        val state = vm.uiState.value
        assertEquals("PPSSPP", state.name)
        assertNull(state.previousTag)
        assertEquals("v1.19", state.latestTag)
        assertEquals("https://github.com/hrydgard/ppsspp/releases/tag/v1.19", state.webUrl)
        assertEquals("app-arm64-v8a.apk", (state.download as DownloadAvailability.Available).asset.name)
    }

    @Test
    fun `never checked has no release and links to the repository`() = runTest {
        val id = source({ PanelEntity(it) })
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.NoRelease, vm.uiState.value.download)
        assertEquals("https://github.com/hrydgard/ppsspp", vm.uiState.value.webUrl)
    }

    @Test
    fun `release without APK cannot be downloaded`() = runTest {
        val id = source(release)
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.NoApk, vm.uiState.value.download)
    }

    @Test
    fun `non-https release page falls back to the repository`() = runTest {
        val id = source({ PanelEntity(it, latestTag = "v1", releaseUrl = "http://evil.example/x") })
        val vm = viewModel(id)
        observe(vm)

        assertEquals("https://github.com/hrydgard/ppsspp", vm.uiState.value.webUrl)
    }

    @Test
    fun `download enqueues a sanitised unique name and records it as pending`() = runTest {
        val id = source(release, "../../PPSSPP arm64-v8a.apk" to "https://dl/a")
        downloader.existing += "PPSSPP_arm64-v8a.apk"
        val vm = viewModel(id)
        observe(vm)

        vm.download()

        assertEquals(listOf("https://dl/a" to "PPSSPP_arm64-v8a (1).apk"), downloader.enqueued)
        assertEquals(DownloadMessage.Started("PPSSPP_arm64-v8a (1).apk"), vm.uiState.value.downloadMessage)
        val panel = db.panel(id)!!
        assertEquals(101L, panel.pendingDownloadId)
        assertEquals("v1.19", panel.pendingTag)
        assertNull("previous version changes only on completion", panel.previousTag)
    }

    @Test
    fun `non-https asset is refused`() = runTest {
        val id = source(release, "app.apk" to "http://dl/a")
        val vm = viewModel(id)
        observe(vm)

        vm.download()

        assertEquals(DownloadMessage.Failed, vm.uiState.value.downloadMessage)
        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
    }

    @Test
    fun `enqueue failure is reported`() = runTest {
        val id = source(release, "app.apk" to "https://dl/a")
        downloader.fail = true
        val vm = viewModel(id)
        observe(vm)

        vm.download()

        assertEquals(DownloadMessage.Failed, vm.uiState.value.downloadMessage)
        assertNull(db.panel(id)!!.pendingDownloadId)
    }
}
