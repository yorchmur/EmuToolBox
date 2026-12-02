package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.domain.RawEntry
import com.emutoolbox.domain.RepoHost
import com.emutoolbox.domain.SourcesFileParse
import com.emutoolbox.domain.parseSourcesFile
import com.emutoolbox.testing.FakeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class SourceRepositoryTest {
    private val db = FakeDatabase()
    private val repository = SourceRepository(db, Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC))

    @Test
    fun `valid source is saved trimmed and normalised`() = runTest {
        val result = repository.add("  PPSSPP ", " https://github.com/hrydgard/ppsspp/ ")

        assertTrue(result is AddSourceResult.Added)
        val saved = repository.observeSources().first().single()
        assertEquals("PPSSPP", saved.name)
        assertEquals("https://github.com/hrydgard/ppsspp", saved.url)
        assertEquals("hrydgard", saved.owner)
        assertEquals("ppsspp", saved.repo)
        assertEquals("hrydgard/ppsspp", saved.repoKey)
        assertEquals(1_000, saved.createdAt)
    }

    @Test
    fun `invalid URL is rejected without saving`() = runTest {
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "http://github.com/hrydgard/ppsspp"))
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "https://gitlab.com/a/b"))
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "https://github.com/a/b/issues"))
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `releases page URL is saved as the repository URL`() = runTest {
        val result = repository.add("BoxShelf", "https://github.com/sassiestrhihno/boxshelf-beta/releases")

        assertTrue(result is AddSourceResult.Added)
        val saved = db.getAll().single()
        assertEquals("https://github.com/sassiestrhihno/boxshelf-beta", saved.url)
        assertEquals("sassiestrhihno/boxshelf-beta", saved.repoKey)
    }

    @Test
    fun `blank input is rejected`() = runTest {
        assertEquals(AddSourceResult.BlankInput, repository.add("   ", "https://github.com/a/b"))
        assertEquals(AddSourceResult.BlankInput, repository.add("A", "  "))
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `duplicate is rejected ignoring case and dot-git`() = runTest {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        assertEquals(AddSourceResult.Duplicate, repository.add("Again", "https://github.com/HRYDGARD/PPSSPP.git"))
        assertEquals(AddSourceResult.Duplicate, repository.add("Again", "https://GITHUB.com/hrydgard/ppsspp/"))
        assertEquals(1, db.getAll().size)
    }

    @Test
    fun `unique index violation is reported as duplicate`() = runTest {
        val racing = object : com.emutoolbox.data.db.SourceDao by db {
            override suspend fun existsByRepoKey(repoKey: String) = false
            override suspend fun insert(source: SourceEntity): Long = throw SQLiteConstraintException("UNIQUE")
        }
        val repo = SourceRepository(racing, Clock.systemUTC())
        assertEquals(AddSourceResult.Duplicate, repo.add("A", "https://github.com/a/b"))
    }

    @Test
    fun `sources are listed by name and can be deleted`() = runTest {
        repository.add("Second", "https://github.com/a/two")
        val first = repository.add("First", "https://github.com/a/one") as AddSourceResult.Added

        assertEquals(listOf("First", "Second"), repository.observeSources().first().map { it.name })

        repository.delete(first.id)
        assertEquals(listOf("Second"), repository.observeSources().first().map { it.name })
    }

    @Test
    fun `renaming a source moves it to its new place in the list`() = runTest {
        val azahar = add("Azahar", "https://github.com/a/azahar")
        add("Dolphin", "https://github.com/a/dolphin")
        add("PPSSPP", "https://github.com/a/ppsspp")

        assertEquals(UpdateSourceResult.Updated, repository.update(azahar, "RetroArch", "https://github.com/a/azahar"))

        assertEquals(listOf("Dolphin", "PPSSPP", "RetroArch"), repository.observeSources().first().map { it.name })
    }

    private suspend fun add(name: String, url: String) = (repository.add(name, url) as AddSourceResult.Added).id

    /** Gives [id] a checked release, a previous version and a pending download. */
    private suspend fun check(id: Long) {
        db.createMissingPanels()
        db.recordSuccess(id, db.getById(id)!!.repoKey, "v1.19", "https://r", 5, listOf(ReleaseAssetEntity(sourceId = id, name = "a.apk", downloadUrl = "https://a")))
        db.putPanel(db.panel(id)!!.copy(previousTag = "v1.18", pendingDownloadId = 7, pendingTag = "v1.19"))
    }

    @Test
    fun `name-only edit keeps release information`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)
        val before = db.panel(id)

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "  PPSSPP Gold ", "https://github.com/hrydgard/ppsspp"))

        val saved = db.getById(id)!!
        assertEquals("PPSSPP Gold", saved.name)
        assertEquals(1_000, saved.createdAt)
        assertEquals(before, db.panel(id))
        assertEquals(listOf("a.apk"), db.assetsOf(id).map { it.name })
    }

    @Test
    fun `case or dot-git change updates the URL and keeps release information`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)
        val before = db.panel(id)

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "PPSSPP", "https://github.com/HRYDGARD/PPSSPP.git"))

        val saved = db.getById(id)!!
        assertEquals("https://github.com/HRYDGARD/PPSSPP", saved.url)
        assertEquals("HRYDGARD", saved.owner)
        assertEquals("PPSSPP", saved.repo)
        assertEquals("hrydgard/ppsspp", saved.repoKey)
        assertEquals(before, db.panel(id))
        assertEquals(1, db.assetsOf(id).size)
    }

    @Test
    fun `suffix-only source change saves the bare URL and keeps release information`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)
        val before = db.panel(id)

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp/releases"))

        assertEquals("https://github.com/hrydgard/ppsspp", db.getById(id)!!.url)
        assertEquals(before, db.panel(id))
        assertEquals(1, db.assetsOf(id).size)
    }

    @Test
    fun `repository change resets release information`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "Dolphin", "https://github.com/dolphin-emu/dolphin"))

        val saved = db.getById(id)!!
        assertEquals("Dolphin", saved.name)
        assertEquals("dolphin-emu/dolphin", saved.repoKey)
        assertEquals(1_000, saved.createdAt)
        assertEquals(PanelEntity(sourceId = id), db.panel(id))
        assertTrue(db.assetsOf(id).isEmpty())
    }

    @Test
    fun `edit to another source's repository is a duplicate`() = runTest {
        add("RetroArch", "https://github.com/libretro/RetroArch")
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        assertEquals(UpdateSourceResult.Duplicate, repository.update(id, "PPSSPP", "https://github.com/LIBRETRO/retroarch"))
        assertEquals("hrydgard/ppsspp", db.getById(id)!!.repoKey)
    }

    @Test
    fun `own repository is not a duplicate`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "Renamed", "https://github.com/hrydgard/ppsspp"))
    }

    @Test
    fun `invalid edit is rejected without saving`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        assertEquals(UpdateSourceResult.InvalidUrl, repository.update(id, "X", "https://gitlab.com/a/b"))
        assertEquals(UpdateSourceResult.BlankInput, repository.update(id, "  ", "https://github.com/a/b"))
        assertEquals(UpdateSourceResult.BlankInput, repository.update(id, "X", " "))
        assertEquals("PPSSPP", db.getById(id)!!.name)
        assertEquals("hrydgard/ppsspp", db.getById(id)!!.repoKey)
    }

    @Test
    fun `editing a deleted source is not found and creates nothing`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        repository.delete(id)

        assertEquals(UpdateSourceResult.NotFound, repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp"))
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `tags are saved normalised`() = runTest {
        val id = (repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", " Sony , ,PSP,sony ") as AddSourceResult.Added).id

        assertEquals("Sony,PSP", db.getById(id)!!.tags)

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp", "Handheld, psp"))
        assertEquals("Handheld,psp", db.getById(id)!!.tags)

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp", " , "))
        assertEquals("", db.getById(id)!!.tags)
    }

    @Test
    fun `tag limit breach saves nothing`() = runTest {
        val tooMany = (1..21).joinToString(",") { "t$it" }
        val tooLong = "a".repeat(31)

        assertEquals(AddSourceResult.TagsTooMany, repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", tooMany))
        assertEquals(AddSourceResult.TagsTooMany, repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", tooLong))
        assertTrue(db.getAll().isEmpty())

        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        assertEquals(UpdateSourceResult.TagsTooMany, repository.update(id, "Renamed", "https://github.com/a/b", tooMany))
        assertEquals(UpdateSourceResult.TagsTooMany, repository.update(id, "Renamed", "https://github.com/a/b", tooLong))
        val saved = db.getById(id)!!
        assertEquals("PPSSPP", saved.name)
        assertEquals("hrydgard/ppsspp", saved.repoKey)
        assertEquals("", saved.tags)
    }

    @Test
    fun `tag-only edit keeps release information and is not a repository change`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)
        val before = db.panel(id)
        val repoChanges = mutableListOf<Boolean>()
        val recording = object : SourceDao by db {
            override suspend fun updateSource(source: SourceEntity, repoChanged: Boolean): Boolean {
                repoChanges += repoChanged
                return db.updateSource(source, repoChanged)
            }
        }

        val result = SourceRepository(recording, Clock.systemUTC()).update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony, PSP")

        assertEquals(UpdateSourceResult.Updated, result)
        assertEquals(listOf(false), repoChanges)
        assertEquals("Sony,PSP", db.getById(id)!!.tags)
        assertEquals(before, db.panel(id))
        assertEquals(listOf("a.apk"), db.assetsOf(id).map { it.name })
    }

    @Test
    fun `unique index violation on update is reported as duplicate`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val racing = object : SourceDao by db {
            override suspend fun existsByRepoKey(repoKey: String) = false
            override suspend fun updateSource(source: SourceEntity, repoChanged: Boolean): Boolean =
                throw SQLiteConstraintException("UNIQUE")
        }
        val repo = SourceRepository(racing, Clock.systemUTC())
        assertEquals(UpdateSourceResult.Duplicate, repo.update(id, "A", "https://github.com/a/b"))
    }

    @Test
    fun `pre-release setting is saved on add and update`() = runTest {
        val stable = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        val beta = (repository.add("Beta", "https://github.com/a/beta", includePrereleases = true) as AddSourceResult.Added).id

        assertEquals(false, db.getById(stable)!!.includePrereleases)
        assertEquals(true, db.getById(beta)!!.includePrereleases)

        repository.update(beta, "Beta", "https://github.com/a/beta", includePrereleases = false)
        assertEquals(false, db.getById(beta)!!.includePrereleases)
    }

    @Test
    fun `pre-release-only edit keeps release information`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)
        val before = db.panel(id)

        assertEquals(
            UpdateSourceResult.Updated,
            repository.update(id, "PPSSPP", "https://github.com/hrydgard/ppsspp", includePrereleases = true),
        )

        assertTrue(db.getById(id)!!.includePrereleases)
        assertEquals(before, db.panel(id))
        assertEquals(1, db.assetsOf(id).size)
    }

    // Export and import

    private fun valid(name: String, source: String, tags: List<String> = emptyList(), pre: Boolean = false) =
        RawEntry.Valid(name, source, tags, pre)

    @Test
    fun `export holds only the four fields per entry, in list order, and no release information`() = runTest {
        val id = (repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony, PSP", includePrereleases = true) as AddSourceResult.Added).id
        repository.add("Azahar", "https://github.com/azahar-emu/azahar")
        repository.add("Dolphin", "https://github.com/dolphin-emu/dolphin")
        check(id)
        db.completePendingDownload(id, 7)
        assertEquals("v1.19", db.panel(id)!!.previousTag)

        val export = repository.exportText()

        assertEquals(3, export.count)
        val root = Json.parseToJsonElement(export.text).jsonObject
        assertEquals("1970-01-01T00:00:01Z", root.getValue("exportedAt").jsonPrimitive.content)
        val entries = root.getValue("sources").jsonArray.map { it.jsonObject }
        assertEquals(listOf("Azahar", "Dolphin", "PPSSPP"), entries.map { it.getValue("name").jsonPrimitive.content })
        entries.forEach { assertEquals(setOf("name", "source", "tags", "includePrereleases"), it.keys) }
        assertEquals(
            Json.parseToJsonElement(
                """{"name":"PPSSPP","source":"https://github.com/hrydgard/ppsspp","tags":["Sony","PSP"],"includePrereleases":true}""",
            ),
            entries[2],
        )
        assertFalse(export.text.contains("v1.1"))
        assertFalse(export.text.contains("a.apk"))
        assertFalse(export.text.contains("\"id\""))
    }

    @Test
    fun `import normalises entries as the add screen does`() = runTest {
        val result = repository.import(
            listOf(valid(" PPSSPP ", "https://github.com/hrydgard/ppsspp/releases", listOf(" Sony ", "sony", "PSP"), pre = true)),
        )

        assertEquals(ImportResult.Imported(added = 1, alreadySaved = 0, invalid = 0), result)
        val saved = db.getAll().single()
        assertEquals("PPSSPP", saved.name)
        assertEquals("https://github.com/hrydgard/ppsspp", saved.url)
        assertEquals("hrydgard/ppsspp", saved.repoKey)
        assertEquals("Sony,PSP", saved.tags)
        assertTrue(saved.includePrereleases)
    }

    @Test
    fun `entries that break the add rules are counted invalid and the rest are saved`() = runTest {
        val result = repository.import(
            listOf(
                valid("   ", "https://github.com/a/blank"),
                valid("Http", "http://github.com/a/b"),
                valid("Other", "https://example.com/a/b"),
                valid("Many", "https://github.com/a/many", (1..21).map { "t$it" }),
                valid("Long", "https://github.com/a/long", listOf("x".repeat(31))),
                RawEntry.Invalid,
                valid("A", "https://github.com/a/one"),
                valid("B", "https://github.com/a/two", (1..20).map { "t$it" }),
                valid("C", "https://github.com/a/three", listOf("x".repeat(30))),
            ),
        )

        assertEquals(ImportResult.Imported(added = 3, alreadySaved = 0, invalid = 6), result)
        assertEquals(listOf("A", "B", "C"), db.getAll().map { it.name })
    }

    @Test
    fun `entry for a saved repository is skipped and the saved source is unchanged`() = runTest {
        val id = add("PPSSPP", "https://github.com/hrydgard/ppsspp")
        check(id)
        val before = db.getById(id)
        val panelBefore = db.panel(id)

        val result = repository.import(listOf(valid("PSP emulator", "https://github.com/HRYDGARD/PPSSPP.git", listOf("Sony"), pre = true)))

        assertEquals(ImportResult.Imported(added = 0, alreadySaved = 1, invalid = 0), result)
        assertEquals(listOf(before), db.getAll())
        assertEquals(panelBefore, db.panel(id))
        assertEquals("v1.18", db.panel(id)!!.previousTag)
    }

    @Test
    fun `repeated entry in the file is saved once`() = runTest {
        val result = repository.import(
            listOf(valid("First", "https://github.com/a/b"), valid("Second", "https://github.com/A/B/")),
        )

        assertEquals(ImportResult.Imported(added = 1, alreadySaved = 1, invalid = 0), result)
        assertEquals("First", db.getAll().single().name)
    }

    @Test
    fun `equal names keep file order after a saved one`() = runTest {
        add("turnip", "https://github.com/saved/turnip")

        repository.import(listOf(valid("Turnip", "https://github.com/first/turnip"), valid("turnip", "https://github.com/second/turnip")))

        assertEquals(
            listOf("saved/turnip", "first/turnip", "second/turnip"),
            repository.observeSources().first().map { it.repoKey },
        )
    }

    @Test
    fun `imported sources have no release information`() = runTest {
        repository.import(listOf(valid("A", "https://github.com/a/b")))

        val id = db.getAll().single().id
        assertNull(db.panel(id))
        assertTrue(db.assetsOf(id).isEmpty())
    }

    @Test
    fun `constraint failure saves nothing and is reported as failed`() = runTest {
        val racing = object : SourceDao by db {
            override suspend fun insertAll(sources: List<SourceEntity>) {
                db.insert(sources.last().copy(name = "Raced"))
                db.insertAll(sources)
            }
        }
        val repo = SourceRepository(racing, Clock.systemUTC())

        val result = repo.import(listOf(valid("A", "https://github.com/a/one"), valid("B", "https://github.com/a/two")))

        assertEquals(ImportResult.Failed, result)
        assertEquals(listOf("Raced"), db.getAll().map { it.name })
    }

    @Test
    fun `fake batch insert is all or nothing`() = runTest {
        add("Saved", "https://github.com/a/saved")
        val fresh = SourceEntity(name = "New", owner = "a", repo = "new", url = "https://github.com/a/new", repoKey = "a/new", createdAt = 1)

        assertThrows(SQLiteConstraintException::class.java) {
            kotlinx.coroutines.runBlocking { db.insertAll(listOf(fresh, fresh.copy(name = "Clash", repoKey = "a/saved"))) }
        }
        assertEquals(listOf("Saved"), db.getAll().map { it.name })
    }

    @Test
    fun `export, delete all and import restores the same sources`() = runTest {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp", "Sony, PSP", includePrereleases = true)
        repository.add("Azahar", "https://github.com/azahar-emu/azahar")
        repository.add("Turnip", "https://github.com/K11MCH1/AdrenoToolsDrivers", "Drivers")
        fun settings() = db.sources.value.sortedBy { it.name }.map { listOf(it.name, it.url, it.tags, it.includePrereleases) }
        val before = settings()
        val text = repository.exportText().text
        db.getAll().forEach { repository.delete(it.id) }

        val result = repository.import((parseSourcesFile(text) as SourcesFileParse.Ok).entries)

        assertEquals(ImportResult.Imported(added = 3, alreadySaved = 0, invalid = 0), result)
        assertEquals(before, settings())
    }

    // git.eden-emu.dev sources

    @Test
    fun `Eden source is saved normalised on its host`() = runTest {
        val result = repository.add("Eden", "https://git.eden-emu.dev/eden-emu/eden/")

        assertTrue(result is AddSourceResult.Added)
        val saved = db.getAll().single()
        assertEquals("https://git.eden-emu.dev/eden-emu/eden", saved.url)
        assertEquals(RepoHost.EDEN.domain, saved.host)
        assertEquals("eden-emu", saved.owner)
        assertEquals("eden", saved.repo)
        assertEquals("git.eden-emu.dev/eden-emu/eden", saved.repoKey)
    }

    @Test
    fun `Eden nightly releases page is saved as the repository URL`() = runTest {
        repository.add("Eden Nightly", "https://git.eden-emu.dev/eden-ci/nightly/releases")

        assertEquals("https://git.eden-emu.dev/eden-ci/nightly", db.getAll().single().url)
    }

    @Test
    fun `GitHub sources are saved on the GitHub host`() = runTest {
        repository.add("PPSSPP", "https://github.com/hrydgard/ppsspp")

        assertEquals(RepoHost.GITHUB.domain, db.getAll().single().host)
    }

    @Test
    fun `Eden duplicate in other case or with a suffix is rejected`() = runTest {
        repository.add("Eden", "https://git.eden-emu.dev/eden-emu/eden")

        assertEquals(AddSourceResult.Duplicate, repository.add("Again", "https://git.eden-emu.dev/Eden-Emu/Eden/releases"))
        assertEquals(AddSourceResult.Duplicate, repository.add("Again", "https://GIT.EDEN-EMU.DEV/eden-emu/eden.git"))
        assertEquals(1, db.getAll().size)
    }

    @Test
    fun `the same owner and repo on both hosts are two sources`() = runTest {
        assertTrue(repository.add("Eden GitHub", "https://github.com/eden-emu/eden") is AddSourceResult.Added)
        assertTrue(repository.add("Eden", "https://git.eden-emu.dev/eden-emu/eden") is AddSourceResult.Added)

        assertEquals(
            listOf("git.eden-emu.dev/eden-emu/eden", "eden-emu/eden"),
            db.getAll().map { it.repoKey },
        )
    }

    @Test
    fun `other hosts are rejected`() = runTest {
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "https://codeberg.org/a/b"))
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "https://eden-emu.dev/a/b"))
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "http://git.eden-emu.dev/eden-emu/eden"))
        assertTrue(db.getAll().isEmpty())
    }

    @Test
    fun `moving a source to the other host resets release information`() = runTest {
        val id = add("Eden", "https://github.com/eden-emu/eden")
        check(id)
        val oldKey = db.getById(id)!!.repoKey

        assertEquals(UpdateSourceResult.Updated, repository.update(id, "Eden", "https://git.eden-emu.dev/eden-emu/eden"))

        val saved = db.getById(id)!!
        assertEquals(RepoHost.EDEN.domain, saved.host)
        assertEquals("https://git.eden-emu.dev/eden-emu/eden", saved.url)
        assertEquals("git.eden-emu.dev/eden-emu/eden", saved.repoKey)
        assertEquals(PanelEntity(sourceId = id), db.panel(id))
        assertTrue(db.assetsOf(id).isEmpty())

        // A GitHub check that was in flight lands for the old key and is discarded.
        db.recordSuccess(id, oldKey, "v9", "https://r", 6, listOf(ReleaseAssetEntity(sourceId = id, name = "x.apk", downloadUrl = "https://x")))
        assertEquals(PanelEntity(sourceId = id), db.panel(id))
        assertTrue(db.assetsOf(id).isEmpty())
    }

    @Test
    fun `Eden suffix-only edit keeps release information`() = runTest {
        val id = add("Eden", "https://git.eden-emu.dev/eden-emu/eden")
        check(id)
        val before = db.panel(id)

        assertEquals(
            UpdateSourceResult.Updated,
            repository.update(id, "Eden", "https://git.eden-emu.dev/eden-emu/eden/src/branch/master"),
        )

        assertEquals("https://git.eden-emu.dev/eden-emu/eden", db.getById(id)!!.url)
        assertEquals(before, db.panel(id))
        assertEquals(1, db.assetsOf(id).size)
    }

    @Test
    fun `editing onto a saved repository on the other host is a duplicate`() = runTest {
        add("Eden", "https://git.eden-emu.dev/eden-emu/eden")
        val id = add("Eden GitHub", "https://github.com/eden-emu/eden")

        assertEquals(UpdateSourceResult.Duplicate, repository.update(id, "Eden GitHub", "https://git.eden-emu.dev/EDEN-EMU/eden"))
        assertEquals(RepoHost.GITHUB.domain, db.getById(id)!!.host)
    }

    @Test
    fun `import accepts Eden entries, treats a cross-host pair as two sources and rejects other hosts`() = runTest {
        add("Eden GitHub", "https://github.com/eden-emu/eden")

        val result = repository.import(
            listOf(
                valid("Eden", "https://git.eden-emu.dev/eden-emu/eden/releases"),
                valid("Codeberg", "https://codeberg.org/a/b"),
                valid("Eden again", "https://git.eden-emu.dev/EDEN-EMU/EDEN"),
            ),
        )

        assertEquals(ImportResult.Imported(added = 1, alreadySaved = 1, invalid = 1), result)
        val eden = db.getAll().single { it.host == RepoHost.EDEN.domain }
        assertEquals("Eden", eden.name)
        assertEquals("https://git.eden-emu.dev/eden-emu/eden", eden.url)
        assertEquals(2, db.getAll().size)
    }

    @Test
    fun `Eden sources round-trip through export and import`() = runTest {
        repository.add("Eden", "https://git.eden-emu.dev/eden-emu/eden", "Switch")
        repository.add("Eden Nightly", "https://git.eden-emu.dev/eden-ci/nightly", includePrereleases = true)
        val text = repository.exportText().text
        db.getAll().forEach { repository.delete(it.id) }

        val parsed = parseSourcesFile(text) as SourcesFileParse.Ok
        assertEquals(ImportResult.Imported(added = 2, alreadySaved = 0, invalid = 0), repository.import(parsed.entries))

        assertEquals(
            listOf(
                Triple("https://git.eden-emu.dev/eden-emu/eden", "Switch", false),
                Triple("https://git.eden-emu.dev/eden-ci/nightly", "", true),
            ),
            db.getAll().map { Triple(it.url, it.tags, it.includePrereleases) },
        )
        assertTrue(db.getAll().all { it.host == RepoHost.EDEN.domain })
    }
}
