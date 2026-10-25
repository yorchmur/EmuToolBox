package com.emutoolbox.sources

import android.database.sqlite.SQLiteConstraintException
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
        assertEquals(AddSourceResult.InvalidUrl, repository.add("X", "https://github.com/a/b/releases"))
        assertTrue(db.getAll().isEmpty())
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
    fun `sources are listed in insertion order and can be deleted`() = runTest {
        val first = repository.add("First", "https://github.com/a/one") as AddSourceResult.Added
        repository.add("Second", "https://github.com/a/two")

        assertEquals(listOf("First", "Second"), repository.observeSources().first().map { it.name })

        repository.delete(first.id)
        assertEquals(listOf("Second"), repository.observeSources().first().map { it.name })
    }
}
