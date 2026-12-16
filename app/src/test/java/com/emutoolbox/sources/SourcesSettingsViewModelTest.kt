package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
import app.cash.turbine.test
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.MAX_IMPORT_BYTES
import com.emutoolbox.domain.MAX_IMPORT_SOURCES
import com.emutoolbox.testing.FakeDatabase
import com.emutoolbox.testing.FakeSourcesDocuments
import com.emutoolbox.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class SourcesSettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val db = FakeDatabase()
    private val documents = FakeSourcesDocuments()

    /** 29 November 2026, 10:15 UTC. */
    private val clock = Clock.fixed(Instant.parse("2026-11-29T10:15:30Z"), ZoneOffset.UTC)
    private val repository = SourceRepository(db, clock)

    private fun viewModel(dao: SourceDao = db): SourcesSettingsViewModel =
        SourcesSettingsViewModel(SourceRepository(dao, clock), documents, clock, mainDispatcherRule.dispatcher)

    private fun entry(name: String, repo: String, tags: String = "[]", pre: Boolean = false) =
        """{"name":"$name","source":"https://github.com/$repo","tags":$tags,"includePrereleases":$pre}"""

    private fun sourcesFile(vararg entries: String, version: Int = 1) =
        """{"format":"emutoolbox-sources","version":$version,"exportedAt":"2026-11-29T10:15:30Z","sources":[${entries.joinToString(",")}]}"""

    private suspend fun addThree() {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony, PSP", includePrereleases = true)
        repository.add("Azahar", "https://github.com/azahar-emu/azahar")
        repository.add("Dolphin", "https://github.com/dolphin-emu/dolphin")
    }

    @Test
    fun `export is possible only with saved sources`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.canExport.collect {} }
        advanceUntilIdle()
        assertFalse(vm.canExport.value)

        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        advanceUntilIdle()
        assertTrue(vm.canExport.value)
    }

    @Test
    fun `suggested name uses the local date`() {
        assertEquals("emutoolbox-sources-2026-11-29.json", viewModel().suggestedExportName())
    }

    @Test
    fun `export writes the sources file and reports the count`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        val vm = viewModel()

        vm.messages.test {
            vm.export("content://doc/1")
            assertEquals(SettingsMessage.Exported(3), awaitItem())
        }

        assertEquals(mapOf("content://doc/1" to repository.exportText().text), documents.written)
    }

    @Test
    fun `a write failure is reported and changes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        documents.failWrites = true
        val before = db.getAll()
        val vm = viewModel()

        vm.messages.test {
            vm.export("content://doc/1")
            assertEquals(SettingsMessage.ExportFailed, awaitItem())
        }
        assertEquals(before, db.getAll())
    }

    @Test
    fun `import reports added, already saved and invalid counts`() = runTest(mainDispatcherRule.dispatcher) {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        documents.serve(
            "content://doc/in",
            sourcesFile(
                entry("Azahar", "azahar-emu/azahar"),
                entry("Dolphin", "dolphin-emu/dolphin", """["Nintendo"]""", pre = true),
                entry("PSP emulator", "HRYDGARD/PPSSPP"),
                entry("Azahar again", "azahar-emu/azahar"),
                entry("   ", "a/blank"),
            ),
        )
        val vm = viewModel()

        vm.messages.test {
            vm.import("content://doc/in")
            assertEquals(SettingsMessage.Imported(added = 2, alreadySaved = 2, invalid = 1), awaitItem())
        }
        assertEquals(listOf("Azahar", "Dolphin", "PPSSPP"), db.getAll().map { it.name })
        assertEquals(listOf(MAX_IMPORT_BYTES), documents.readLimits)
    }

    @Test
    fun `rejected files change nothing`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        val before = db.getAll()
        documents.readable["content://big"] = DocumentRead.TooLarge
        documents.serve("content://text", "PPSSPP https://github.com/hrydgard/ppsspp")
        documents.serve("content://other", """{"name": "not ours"}""")
        documents.serve("content://v2", sourcesFile(entry("New", "a/new"), version = 2))
        documents.serve("content://many", sourcesFile(*Array(MAX_IMPORT_SOURCES + 1) { entry("S$it", "a/s$it") }))
        val vm = viewModel()

        vm.messages.test {
            vm.import("content://big")
            assertEquals(SettingsMessage.FileTooLarge, awaitItem())
            vm.import("content://text")
            assertEquals(SettingsMessage.InvalidFile, awaitItem())
            vm.import("content://other")
            assertEquals(SettingsMessage.InvalidFile, awaitItem())
            vm.import("content://unreadable")
            assertEquals(SettingsMessage.InvalidFile, awaitItem())
            vm.import("content://v2")
            assertEquals(SettingsMessage.NewerVersion, awaitItem())
            vm.import("content://many")
            assertEquals(SettingsMessage.TooManySources, awaitItem())
        }
        assertEquals(before, db.getAll())
    }

    @Test
    fun `a failed save is reported`() = runTest(mainDispatcherRule.dispatcher) {
        val racing = object : SourceDao by db {
            override suspend fun insertAll(sources: List<SourceEntity>) = throw SQLiteConstraintException("UNIQUE")
        }
        val vm = viewModel(dao = racing)
        documents.serve("content://doc/in", sourcesFile(entry("A", "a/b")))

        vm.messages.test {
            vm.import("content://doc/in")
            assertEquals(SettingsMessage.ImportFailed, awaitItem())
        }
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `each message is delivered once, also when no one was collecting`() = runTest(mainDispatcherRule.dispatcher) {
        documents.serve("content://doc/in", sourcesFile(entry("A", "a/b")))
        val vm = viewModel()

        // As during rotation: the import finishes while the screen is not collecting.
        vm.import("content://doc/in")
        advanceUntilIdle()
        assertEquals(1, db.getAll().size)

        vm.messages.test {
            assertEquals(SettingsMessage.Imported(added = 1, alreadySaved = 0, invalid = 0), awaitItem())
            expectNoEvents()
        }
        vm.messages.test { expectNoEvents() }
    }

    @Test
    fun `export holds only source settings and no credential fields`() = runTest(mainDispatcherRule.dispatcher) {
        addThree()
        val vm = viewModel()

        vm.messages.test {
            vm.export("content://doc/1")
            assertEquals(SettingsMessage.Exported(3), awaitItem())
        }

        val text = documents.written.getValue("content://doc/1")
        assertFalse(text.contains("token", ignoreCase = true))
        assertFalse(text.contains("apiKey", ignoreCase = true))
        assertFalse(text.contains("username", ignoreCase = true))
        assertFalse(text.contains("login", ignoreCase = true))
    }
}
