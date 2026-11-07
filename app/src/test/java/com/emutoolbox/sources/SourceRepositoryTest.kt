package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.ReleaseAssetEntity
import com.emutoolbox.data.db.SourceDao
import com.emutoolbox.data.db.SourceEntity
import com.emutoolbox.testing.FakeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
}
