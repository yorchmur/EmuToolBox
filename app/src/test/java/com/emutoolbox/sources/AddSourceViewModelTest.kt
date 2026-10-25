package com.emutoolbox.sources

import androidx.lifecycle.SavedStateHandle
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
}
