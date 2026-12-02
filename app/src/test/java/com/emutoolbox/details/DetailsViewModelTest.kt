package com.emutoolbox.details

import androidx.lifecycle.SavedStateHandle
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.domain.ReleaseAsset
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private val repository = SourceRepository(db, Clock.systemUTC())

    private suspend fun source(
        panel: (Long) -> PanelEntity?,
        vararg assets: Pair<String, String>,
        tags: String = "",
    ): Long {
        val id = (repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", tags) as AddSourceResult.Added).id
        panel(id)?.let(db::putPanel)
        setAssets(id, *assets)
        return id
    }

    /** Replaces the stored assets, as a Refresh would. */
    private suspend fun setAssets(id: Long, vararg assets: Pair<String, String>) {
        db.deleteAssets(id)
        db.insertAssets(assets.map { (name, url) -> ReleaseAssetEntity(sourceId = id, name = name, downloadUrl = url) })
    }

    private fun handle(id: Long) = SavedStateHandle(mapOf(Details.SOURCE_ID to id))

    private fun viewModel(id: Long, handle: SavedStateHandle = handle(id)) = DetailsViewModel(
        handle,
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

        assertEquals(DownloadAvailability.NoFile(isDrivers = false), vm.uiState.value.download)
    }

    private val apk = ReleaseAsset("tool.apk", "https://dl/tool.apk")
    private val zipA7 = ReleaseAsset("turnip-a7xx.zip", "https://dl/a7")
    private val zipA6 = ReleaseAsset("turnip-a6xx.zip", "https://dl/a6")

    private fun ReleaseAsset.pair() = name to downloadUrl

    @Test
    fun `untagged source with APK and ZIP offers only the APK`() = runTest {
        val id = source(release, zipA7.pair(), apk.pair())
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.Available(apk), vm.uiState.value.download)
    }

    @Test
    fun `drivers source with one ZIP offers it directly`() = runTest {
        val id = source(release, zipA7.pair(), "notes.txt" to "https://dl/n", tags = "GPU, drivers")
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.Available(zipA7), vm.uiState.value.download)
    }

    @Test
    fun `drivers source with two files offers a choice in GitHub order`() = runTest {
        val id = source(release, zipA7.pair(), apk.pair(), zipA6.pair(), tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.Choose(listOf(zipA7, apk, zipA6)), vm.uiState.value.download)
        assertFalse(vm.uiState.value.pickerOpen)
    }

    @Test
    fun `drivers source with only a 7z has no file`() = runTest {
        val id = source(release, "turnip.7z" to "https://dl/7z", tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.NoFile(isDrivers = true), vm.uiState.value.download)
    }

    @Test
    fun `untagged source with only ZIPs has no file`() = runTest {
        val id = source(release, zipA7.pair(), zipA6.pair())
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.NoFile(isDrivers = false), vm.uiState.value.download)
    }

    @Test
    fun `adding and removing the Drivers tag applies without a refresh`() = runTest {
        val id = source(release, zipA7.pair())
        val vm = viewModel(id)
        observe(vm)
        assertEquals(DownloadAvailability.NoFile(isDrivers = false), vm.uiState.value.download)

        repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp", "Drivers")
        assertEquals(DownloadAvailability.Available(zipA7), vm.uiState.value.download)

        repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp", "")
        assertEquals(DownloadAvailability.NoFile(isDrivers = false), vm.uiState.value.download)
    }

    @Test
    fun `download with several files opens the list and downloads nothing`() = runTest {
        val id = source(release, zipA7.pair(), zipA6.pair(), tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)

        vm.download()

        assertTrue(vm.uiState.value.pickerOpen)
        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
        assertNull(vm.uiState.value.downloadMessage)
    }

    @Test
    fun `choosing a file closes the list and downloads it`() = runTest {
        val id = source(release, zipA7.pair(), zipA6.pair(), tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        vm.download(zipA6)

        assertFalse(vm.uiState.value.pickerOpen)
        assertEquals(listOf("https://dl/a6" to "turnip-a6xx.zip"), downloader.enqueued)
        assertEquals(DownloadMessage.Started("turnip-a6xx.zip"), vm.uiState.value.downloadMessage)
    }

    @Test
    fun `dismissing the list downloads nothing`() = runTest {
        val id = source({ release(it).copy(previousTag = "v1.18") }, zipA7.pair(), zipA6.pair(), tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        vm.dismissPicker()

        assertFalse(vm.uiState.value.pickerOpen)
        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
        assertNull(db.panel(id)!!.pendingDownloadId)
        assertEquals("v1.18", db.panel(id)!!.previousTag)
    }

    private val edenApks = listOf("chromeos", "legacy", "optimized", "standard").map {
        ReleaseAsset("Eden-Android-v0.2.1-$it.apk", "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-$it.apk")
    }

    private fun ReleaseAsset.asPair() = name to downloadUrl

    @Test
    fun `non-drivers source with several unlabelled APKs offers a choice in asset order`() = runTest {
        val id = source(release, *edenApks.map { it.asPair() }.toTypedArray(), "Eden-Windows.zip" to "https://dl/w.zip")
        val vm = viewModel(id)
        observe(vm)

        assertEquals(DownloadAvailability.Choose(edenApks), vm.uiState.value.download)
        assertFalse(vm.uiState.value.pickerOpen)
    }

    @Test
    fun `opening the APK list starts nothing`() = runTest {
        val id = source(release, *edenApks.map { it.asPair() }.toTypedArray())
        val vm = viewModel(id)
        observe(vm)

        vm.download()

        assertTrue(vm.uiState.value.pickerOpen)
        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
        assertNull(db.panel(id)!!.pendingDownloadId)
    }

    @Test
    fun `choosing an APK from the list enqueues it`() = runTest {
        val id = source(release, *edenApks.map { it.asPair() }.toTypedArray())
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        vm.download(edenApks[3])

        assertFalse(vm.uiState.value.pickerOpen)
        assertEquals(listOf(edenApks[3].downloadUrl to "Eden-Android-v0.2.1-standard.apk"), downloader.enqueued)
        assertEquals(DownloadMessage.Started("Eden-Android-v0.2.1-standard.apk"), vm.uiState.value.downloadMessage)
        assertEquals("v1.19", db.panel(id)!!.pendingTag)
    }

    @Test
    fun `dismissing the APK list leaves the previous version unchanged`() = runTest {
        val id = source({ release(it).copy(previousTag = "v1.18") }, *edenApks.map { it.asPair() }.toTypedArray())
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        vm.dismissPicker()

        assertFalse(vm.uiState.value.pickerOpen)
        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
        assertNull(db.panel(id)!!.pendingDownloadId)
        assertEquals("v1.18", db.panel(id)!!.previousTag)
    }

    @Test
    fun `open list survives a rebuilt ViewModel`() = runTest {
        val id = source(release, zipA7.pair(), zipA6.pair(), tags = "Drivers")
        val handle = handle(id)
        val first = viewModel(id, handle)
        observe(first)
        first.download()

        val rebuilt = viewModel(id, handle)
        observe(rebuilt)

        assertTrue(rebuilt.uiState.value.pickerOpen)
        assertEquals(DownloadAvailability.Choose(listOf(zipA7, zipA6)), rebuilt.uiState.value.download)
    }

    @Test
    fun `refresh leaving one file closes the list`() = runTest {
        val id = source(release, zipA7.pair(), zipA6.pair(), tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        setAssets(id, zipA7.pair())
        assertFalse(vm.uiState.value.pickerOpen)
        assertEquals(DownloadAvailability.Available(zipA7), vm.uiState.value.download)

        setAssets(id, zipA7.pair(), zipA6.pair())
        assertFalse("the list does not come back by itself", vm.uiState.value.pickerOpen)
    }

    @Test
    fun `an asset that is not a current candidate is refused`() = runTest {
        val id = source(release, zipA7.pair(), zipA6.pair(), tags = "Drivers")
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        vm.download(ReleaseAsset("turnip-a6xx.zip", "https://evil.example/a6"))
        vm.download(ReleaseAsset("other.zip", "https://dl/other"))

        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
        assertNull(db.panel(id)!!.pendingDownloadId)
        assertFalse(vm.uiState.value.pickerOpen)
    }

    @Test
    fun `chosen ZIP keeps its extension, is unique and is recorded as pending`() = runTest {
        val id = source(release, "../drivers/turnip-v24.zip" to "https://dl/v24", apk.pair(), tags = "Drivers")
        downloader.existing += "turnip-v24.zip"
        val vm = viewModel(id)
        observe(vm)
        vm.download()

        vm.download(ReleaseAsset("../drivers/turnip-v24.zip", "https://dl/v24"))

        assertEquals(listOf("https://dl/v24" to "turnip-v24 (1).zip"), downloader.enqueued)
        assertEquals(DownloadMessage.Started("turnip-v24 (1).zip"), vm.uiState.value.downloadMessage)
        val panel = db.panel(id)!!
        assertEquals(101L, panel.pendingDownloadId)
        assertEquals("v1.19", panel.pendingTag)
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

        // Never offered: "Download" is disabled because no downloadable file is left.
        assertEquals(DownloadAvailability.NoFile(isDrivers = false), vm.uiState.value.download)
        vm.download()

        assertNull(vm.uiState.value.downloadMessage)
        assertEquals(emptyList<Pair<String, String>>(), downloader.enqueued)
    }

    @Test
    fun `non-https asset is skipped when an https one is left`() = runTest {
        val id = source(release, "app-full.apk" to "http://dl/full", "app-lite.apk" to "https://dl/lite")
        val vm = viewModel(id)
        observe(vm)

        assertEquals(
            DownloadAvailability.Available(ReleaseAsset("app-lite.apk", "https://dl/lite")),
            vm.uiState.value.download,
        )
        vm.download()

        assertEquals(listOf("https://dl/lite" to "app-lite.apk"), downloader.enqueued)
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
