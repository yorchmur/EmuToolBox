package com.emutoolbox.updates

import androidx.lifecycle.SavedStateHandle
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.CheckResult
import com.emutoolbox.domain.Release
import com.emutoolbox.domain.ReleaseChecker
import com.emutoolbox.domain.RepoHost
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

class AppsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val db = FakeDatabase()
    private val sources = SourceRepository(db, Clock.systemUTC())
    private val refresh = RefreshUseCase(db, db, ReleaseChecker { _, _, _, _ -> CheckResult.Success(Release("v1", "https://r", emptyList())) }, Clock.systemUTC())

    private fun TestScope.viewModel(handle: SavedStateHandle = SavedStateHandle()): AppsViewModel {
        val vm = AppsViewModel(db, refresh, handle)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private suspend fun add(name: String, tags: String): Long {
        val id = (sources.add(name, "https://github.com/o/${name.lowercase()}", tags) as AddSourceResult.Added).id
        db.createMissingPanels()
        return id
    }

    /** Gives [id] a release newer than the downloaded one. */
    private suspend fun withUpdate(id: Long) {
        db.recordSuccess(id, db.getById(id)!!.repoKey, "v2", "https://r", 1, emptyList())
        db.putPanel(db.panel(id)!!.copy(previousTag = "v1"))
    }

    @Test
    fun `tags are listed once ignoring case and sorted ignoring case`() = runTest {
        add("A", "Sony")
        add("B", "psp")
        add("C", "Nintendo, sony")

        val state = viewModel().uiState.value

        assertEquals(listOf("Nintendo", "psp", "Sony"), state.availableTags)
        assertNull(state.selectedTag)
        assertEquals(3, state.panels.size)
    }

    @Test
    fun `no tags anywhere lists none`() = runTest {
        add("A", "")

        assertEquals(emptyList<String>(), viewModel().uiState.value.availableTags)
    }

    @Test
    fun `source without a panel offers no tags`() = runTest {
        add("A", "Sony")
        sources.add("Sega", "https://github.com/o/sega", "Sega")

        assertEquals(listOf("Sony"), viewModel().uiState.value.availableTags)
    }

    @Test
    fun `choosing a tag filters ignoring case and All restores every panel`() = runTest {
        add("A", "Sony")
        add("B", "Nintendo")
        add("C", "SONY, PSP")
        val vm = viewModel()

        vm.selectTag("sony")

        val filtered = vm.uiState.value
        assertEquals(listOf("A", "C"), filtered.panels.map { it.name })
        assertEquals("Sony", filtered.selectedTag)
        assertTrue(filtered.hasAnyPanels)

        vm.selectTag(null)

        assertEquals(listOf("A", "B", "C"), vm.uiState.value.panels.map { it.name })
        assertNull(vm.uiState.value.selectedTag)
    }

    /** Mirrors `AppDatabaseTest.sortIgnoresCaseAndKeepsAddOrderForEqualNames`, so the fake and SQLite agree. */
    @Test
    fun `panels are sorted by name ignoring case with equal names in add order`() = runTest {
        suspend fun addAs(name: String, repo: String) =
            (sources.add(name, "https://github.com/o/$repo") as AddSourceResult.Added).id
        addAs("Eden", "eden")
        val first = addAs("Turnip", "turnip-a")
        addAs("dolphin", "dolphin")
        addAs("émulator", "emu-lower")
        val second = addAs("turnip", "turnip-b")
        addAs("Zelda", "zelda")
        addAs("Émulator", "emu-upper")
        addAs("Citra", "citra")
        db.createMissingPanels()

        val panels = viewModel().uiState.value.panels

        assertEquals(
            listOf("Citra", "dolphin", "Eden", "Turnip", "turnip", "Zelda", "Émulator", "émulator"),
            panels.map { it.name },
        )
        assertEquals(listOf(first, second), panels.map { it.sourceId }.subList(3, 5))
    }

    @Test
    fun `filters keep the name order`() = runTest {
        withUpdate(add("PPSSPP", "Sony"))
        withUpdate(add("Dolphin", "Nintendo"))
        withUpdate(add("Azahar", "Nintendo"))
        add("Citra", "Nintendo")
        val vm = viewModel()

        vm.selectTag("Nintendo")
        assertEquals(listOf("Azahar", "Citra", "Dolphin"), vm.uiState.value.panels.map { it.name })

        vm.selectTag(null)
        vm.toggleUpdatesOnly()
        assertEquals(listOf("Azahar", "Dolphin", "PPSSPP"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `renaming a source moves its panel without a refresh`() = runTest {
        val azahar = add("Azahar", "")
        add("Dolphin", "")
        add("PPSSPP", "")
        val vm = viewModel()

        sources.update(azahar, "RetroArch", "https://github.com/o/azahar")

        assertEquals(listOf("Dolphin", "PPSSPP", "RetroArch"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `only pre-releases failure is read back as such`() = runTest {
        val id = add("Beta", "")
        db.recordFailure(id, db.getById(id)!!.repoKey, PanelErrorKind.ONLY_PRERELEASES, null, null, 1)

        val vm = viewModel()

        assertEquals(CheckError.OnlyPreReleases, vm.uiState.value.panels.single().failure)
    }

    @Test
    fun `counter counts only the panels shown`() = runTest {
        val sony = add("A", "Sony")
        val other = add("B", "Nintendo")
        withUpdate(sony)
        withUpdate(other)
        val vm = viewModel()
        assertEquals(2, vm.uiState.value.updateCount)

        vm.selectTag("Sony")

        assertEquals(1, vm.uiState.value.updateCount)
    }

    @Test
    fun `selection falls back to All when its last source is deleted`() = runTest {
        add("A", "Sony")
        val sega = add("B", "Sega")
        val vm = viewModel()
        vm.selectTag("Sega")
        assertEquals(listOf("B"), vm.uiState.value.panels.map { it.name })

        sources.delete(sega)

        assertNull(vm.uiState.value.selectedTag)
        assertEquals(listOf("A"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `selection falls back to All when the tag is edited away`() = runTest {
        add("A", "Sony")
        val sega = add("B", "Sega")
        val vm = viewModel()
        vm.selectTag("Sega")

        sources.update(sega, "B", "https://github.com/o/b", "")

        assertNull(vm.uiState.value.selectedTag)
        assertEquals(listOf("A", "B"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `new view model over the same saved state keeps the selection`() = runTest {
        add("A", "Sony")
        add("B", "Nintendo")
        val handle = SavedStateHandle()
        viewModel(handle).selectTag("Sony")

        val restored = viewModel(handle).uiState.value

        assertEquals("Sony", restored.selectedTag)
        assertEquals(listOf("A"), restored.panels.map { it.name })
    }

    @Test
    fun `fresh launch starts on All with the updates filter off`() = runTest {
        withUpdate(add("A", "Sony"))
        add("B", "Nintendo")
        viewModel().apply {
            selectTag("Sony")
            toggleUpdatesOnly()
        }

        // A launch from the launcher gets an empty SavedStateHandle; nothing else stores the filters.
        val relaunched = viewModel().uiState.value

        assertNull(relaunched.selectedTag)
        assertFalse(relaunched.updatesOnly)
        assertEquals(listOf("A", "B"), relaunched.panels.map { it.name })
    }

    @Test
    fun `hasAnyPanels counts panels before filtering`() = runTest {
        val vm = viewModel()
        assertFalse(vm.uiState.value.hasAnyPanels)

        add("A", "Sony")
        add("B", "")
        vm.selectTag("Sony")

        assertTrue(vm.uiState.value.hasAnyPanels)
        assertEquals(listOf("A"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `updates filter shows only panels with an update and off restores the list`() = runTest {
        val upToDate = add("A", "")
        withUpdate(add("B", ""))
        add("C", "")
        withUpdate(add("D", ""))
        db.recordSuccess(upToDate, db.getById(upToDate)!!.repoKey, "v1", "https://r", 1, emptyList())
        db.putPanel(db.panel(upToDate)!!.copy(previousTag = "v1"))
        val vm = viewModel()
        assertEquals(PanelStatus.UP_TO_DATE, vm.uiState.value.panels.first().status)
        assertEquals(PanelStatus.NOT_CHECKED, vm.uiState.value.panels[2].status)
        assertFalse(vm.uiState.value.updatesOnly)

        vm.toggleUpdatesOnly()

        val on = vm.uiState.value
        assertTrue(on.updatesOnly)
        assertEquals(listOf("B", "D"), on.panels.map { it.name })
        assertEquals(2, on.updateCount)

        vm.toggleUpdatesOnly()

        assertFalse(vm.uiState.value.updatesOnly)
        assertEquals(listOf("A", "B", "C", "D"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `both filters on show panels with the tag and an update`() = runTest {
        val sonyUpdate = add("A", "Sony")
        add("B", "Sony")
        withUpdate(add("C", "Nintendo"))
        withUpdate(sonyUpdate)
        val vm = viewModel()

        vm.selectTag("Sony")
        vm.toggleUpdatesOnly()

        assertEquals(listOf("A"), vm.uiState.value.panels.map { it.name })
        assertEquals(1, vm.uiState.value.updateCount)
    }

    @Test
    fun `choosing All keeps the updates filter and toggling keeps the tag`() = runTest {
        withUpdate(add("A", "Sony"))
        add("B", "Sony")
        withUpdate(add("C", "Nintendo"))
        val vm = viewModel()
        vm.selectTag("Sony")
        vm.toggleUpdatesOnly()

        vm.selectTag(null)

        assertTrue(vm.uiState.value.updatesOnly)
        assertEquals(listOf("A", "C"), vm.uiState.value.panels.map { it.name })

        vm.selectTag("Sony")
        vm.toggleUpdatesOnly()

        assertEquals("Sony", vm.uiState.value.selectedTag)
        assertEquals(listOf("A", "B"), vm.uiState.value.panels.map { it.name })
    }

    @Test
    fun `updates filter stays on when the last update is downloaded`() = runTest {
        val id = add("A", "")
        withUpdate(id)
        val vm = viewModel()
        vm.toggleUpdatesOnly()
        assertEquals(listOf("A"), vm.uiState.value.panels.map { it.name })

        db.setPendingDownload(id, 7, "v2")
        db.completePendingDownload(id, 7)

        val state = vm.uiState.value
        assertTrue(state.updatesOnly)
        assertEquals(0, state.updateCount)
        assertTrue(state.panels.isEmpty())
        assertTrue(state.hasAnyPanels)
    }

    @Test
    fun `new view model over the same saved state keeps the updates filter`() = runTest {
        withUpdate(add("A", ""))
        add("B", "")
        val handle = SavedStateHandle()
        viewModel(handle).toggleUpdatesOnly()

        val restored = viewModel(handle).uiState.value

        assertTrue(restored.updatesOnly)
        assertEquals(listOf("A"), restored.panels.map { it.name })
    }

    @Test
    fun `an Eden panel carries its host and maps the unreachable reason back`() = runTest {
        val id = (sources.add("Eden", "https://git.eden-emu.dev/eden-emu/eden") as AddSourceResult.Added).id
        db.createMissingPanels()
        db.recordSuccess(id, db.getById(id)!!.repoKey, "v0.2.1", "https://r", 1, emptyList())
        db.recordFailure(id, db.getById(id)!!.repoKey, PanelErrorKind.SERVER_UNREACHABLE, null, null, 2)

        val panel = viewModel().uiState.value.panels.single()

        assertEquals(RepoHost.EDEN, panel.host)
        assertEquals(CheckError.ServerUnreachable, panel.failure)
        assertEquals("v0.2.1", panel.latestTag)
    }

    @Test
    fun `a GitHub panel carries the GitHub host`() = runTest {
        add("A", "")

        assertEquals(RepoHost.GITHUB, viewModel().uiState.value.panels.single().host)
    }
}
