package com.emutoolbox.sources

import androidx.lifecycle.SavedStateHandle
import com.emutoolbox.shell.AddSource
import com.emutoolbox.testing.FakeDatabase
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock

class AddSourceViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val db = FakeDatabase()
    private val repository = SourceRepository(db, Clock.systemUTC())

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = AddSourceViewModel(handle, repository)

    @Test
    fun `starts empty with Accept disabled`() {
        val state = viewModel().uiState.value
        assertEquals("", state.name)
        assertEquals("", state.source)
        assertFalse(state.canAccept)
    }

    @Test
    fun `Accept needs both fields to have non-whitespace text`() {
        val vm = viewModel()
        vm.onNameChange("PPSSPP")
        assertFalse("source empty", vm.uiState.value.canAccept)

        vm.onNameChange("   ")
        vm.onSourceChange("https://github.com/hrydgard/ppsspp")
        assertFalse("name whitespace only", vm.uiState.value.canAccept)

        vm.onNameChange("PPSSPP")
        assertTrue("both filled", vm.uiState.value.canAccept)

        vm.onSourceChange(" \t ")
        assertFalse("source whitespace only", vm.uiState.value.canAccept)
    }

    @Test
    fun `invalid URL shows an error and saves nothing`() = runTest {
        val vm = viewModel()
        vm.onNameChange("PPSSPP")
        vm.onSourceChange("http://github.com/hrydgard/ppsspp")

        vm.accept()

        val state = vm.uiState.value
        assertEquals(SourceFieldError.INVALID_URL, state.sourceError)
        assertFalse(state.isSaved)
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `duplicate shows an error and saves nothing`() = runTest {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val vm = viewModel()
        vm.onNameChange("Again")
        vm.onSourceChange("https://github.com/HRYDGARD/PPSSPP.git")

        vm.accept()

        assertEquals(SourceFieldError.DUPLICATE, vm.uiState.value.sourceError)
        assertFalse(vm.uiState.value.isSaved)
        assertEquals(1, db.getAll().size)
    }

    @Test
    fun `editing the source clears its error`() {
        val vm = viewModel()
        vm.onNameChange("A")
        vm.onSourceChange("nope")
        vm.accept()
        assertEquals(SourceFieldError.INVALID_URL, vm.uiState.value.sourceError)

        vm.onSourceChange("https://github.com/a/b")

        assertNull(vm.uiState.value.sourceError)
    }

    @Test
    fun `valid input is saved trimmed and the screen closes`() = runTest {
        val vm = viewModel()
        vm.onNameChange("  PPSSPP  ")
        vm.onSourceChange(" https://github.com/hrydgard/ppsspp/ ")

        vm.accept()

        assertTrue(vm.uiState.value.isSaved)
        assertFalse(vm.uiState.value.canAccept)
        val saved = db.getAll().single()
        assertEquals("PPSSPP", saved.name)
        assertEquals("https://github.com/hrydgard/ppsspp", saved.url)
    }

    @Test
    fun `input and error are restored from saved state`() {
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onNameChange("PPSSPP")
            onSourceChange("bad")
            accept()
        }

        val restored = viewModel(handle).uiState.value

        assertEquals("PPSSPP", restored.name)
        assertEquals("bad", restored.source)
        assertEquals(SourceFieldError.INVALID_URL, restored.sourceError)
    }

    @Test
    fun `add mode is not edit mode`() {
        assertFalse(viewModel().uiState.value.isEdit)
    }

    private suspend fun saved(name: String, url: String) = (repository.add(name, url) as AddSourceResult.Added).id

    private fun editViewModel(id: Long, handle: SavedStateHandle = SavedStateHandle(mapOf(AddSource.SOURCE_ID to id))) =
        viewModel(handle)

    @Test
    fun `edit mode is prefilled with the saved source`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")

        val state = editViewModel(id).uiState.value

        assertTrue(state.isEdit)
        assertEquals("PPSSPP", state.name)
        assertEquals("https://github.com/hrydgard/ppsspp", state.source)
        assertTrue(state.canAccept)
    }

    @Test
    fun `recreated edit form keeps the edited text`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val handle = SavedStateHandle(mapOf(AddSource.SOURCE_ID to id))
        editViewModel(id, handle).onNameChange("PPSSPP Gold")

        val restored = editViewModel(id, handle).uiState.value

        assertEquals("PPSSPP Gold", restored.name)
        assertEquals("https://github.com/hrydgard/ppsspp", restored.source)
    }

    @Test
    fun `accepting an edit saves it in place and closes`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val vm = editViewModel(id)
        vm.onNameChange(" PPSSPP Gold ")

        vm.accept()

        assertTrue(vm.uiState.value.isSaved)
        val source = db.getAll().single()
        assertEquals(id, source.id)
        assertEquals("PPSSPP Gold", source.name)
    }

    @Test
    fun `edit to another source's repository shows the duplicate error and stays open`() = runTest {
        saved("RetroArch", "https://github.com/libretro/RetroArch")
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val vm = editViewModel(id)
        vm.onSourceChange("https://github.com/LIBRETRO/retroarch")

        vm.accept()

        assertEquals(SourceFieldError.DUPLICATE, vm.uiState.value.sourceError)
        assertFalse(vm.uiState.value.isSaved)
        assertEquals("hrydgard/ppsspp", db.getById(id)!!.repoKey)
    }

    @Test
    fun `invalid URL while editing shows the error and stays open`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val vm = editViewModel(id)
        vm.onSourceChange("https://gitlab.com/a/b")

        vm.accept()

        assertEquals(SourceFieldError.INVALID_URL, vm.uiState.value.sourceError)
        assertFalse(vm.uiState.value.isSaved)
    }

    @Test
    fun `edit mode is prefilled with the saved tags`() = runTest {
        val id = (repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony,PSP") as AddSourceResult.Added).id

        assertEquals("Sony, PSP", editViewModel(id).uiState.value.tags)
    }

    @Test
    fun `recreated form keeps the typed tags`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val handle = SavedStateHandle(mapOf(AddSource.SOURCE_ID to id))
        editViewModel(id, handle).onTagsChange("Sony, Hand")

        assertEquals("Sony, Hand", editViewModel(id, handle).uiState.value.tags)

        val addHandle = SavedStateHandle()
        viewModel(addHandle).onTagsChange("Nintendo")
        assertEquals("Nintendo", viewModel(addHandle).uiState.value.tags)
    }

    @Test
    fun `too many tags show the limits error, keep the form open and clear on typing`() = runTest {
        val vm = viewModel()
        vm.onNameChange("PPSSPP")
        vm.onSourceChange("https://github.com/hrydgard/ppsspp")
        vm.onTagsChange((1..21).joinToString(", ") { "t$it" })

        vm.accept()

        assertTrue(vm.uiState.value.tagsError)
        assertNull(vm.uiState.value.sourceError)
        assertFalse(vm.uiState.value.isSaved)
        assertTrue(db.getAll().isEmpty())

        vm.onTagsChange("Sony")

        assertFalse(vm.uiState.value.tagsError)
    }

    @Test
    fun `tags are saved with the source`() = runTest {
        val vm = viewModel()
        vm.onNameChange("PPSSPP")
        vm.onSourceChange("https://github.com/hrydgard/ppsspp")
        vm.onTagsChange(" Sony , ,PSP,sony ")

        vm.accept()

        assertTrue(vm.uiState.value.isSaved)
        assertEquals("Sony,PSP", db.getAll().single().tags)
    }

    @Test
    fun `tags alone do not enable Accept`() {
        val vm = viewModel()
        vm.onTagsChange("Sony")
        assertFalse(vm.uiState.value.canAccept)

        vm.onSourceChange("https://github.com/hrydgard/ppsspp")
        assertFalse("name still empty", vm.uiState.value.canAccept)
    }

    @Test
    fun `missing source closes the edit form`() = runTest {
        assertTrue(editViewModel(42).uiState.value.isSaved)
    }

    @Test
    fun `source deleted before accept closes without creating one`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val vm = editViewModel(id)
        repository.delete(id)

        vm.accept()

        assertTrue(vm.uiState.value.isSaved)
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `include pre-releases starts off and does not enable Accept`() {
        val vm = viewModel()
        assertFalse(vm.uiState.value.includePrereleases)

        vm.onIncludePrereleasesChange(true)

        assertTrue(vm.uiState.value.includePrereleases)
        assertFalse(vm.uiState.value.canAccept)
    }

    @Test
    fun `include pre-releases is saved with a new source`() = runTest {
        val vm = viewModel()
        vm.onNameChange("BoxShelf")
        vm.onSourceChange("https://github.com/sassiestrhihno/boxshelf-beta/releases")
        vm.onIncludePrereleasesChange(true)

        vm.accept()

        assertTrue(vm.uiState.value.isSaved)
        val source = db.getAll().single()
        assertTrue(source.includePrereleases)
        assertEquals("https://github.com/sassiestrhihno/boxshelf-beta", source.url)
    }

    @Test
    fun `edit mode is prefilled with the saved pre-release setting`() = runTest {
        val id = (repository.add("Beta", "https://github.com/a/beta", includePrereleases = true) as AddSourceResult.Added).id

        assertTrue(editViewModel(id).uiState.value.includePrereleases)
    }

    @Test
    fun `recreated edit form keeps the changed pre-release setting`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val handle = SavedStateHandle(mapOf(AddSource.SOURCE_ID to id))
        editViewModel(id, handle).onIncludePrereleasesChange(true)

        assertTrue(editViewModel(id, handle).uiState.value.includePrereleases)
    }

    @Test
    fun `turning pre-releases on while editing saves it`() = runTest {
        val id = saved("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val vm = editViewModel(id)
        vm.onIncludePrereleasesChange(true)

        vm.accept()

        assertTrue(vm.uiState.value.isSaved)
        assertTrue(db.getById(id)!!.includePrereleases)
    }
}
