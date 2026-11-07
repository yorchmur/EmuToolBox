package com.emutoolbox.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private val name = "migration-test.db"

    @Test
    fun migrate1To2KeepsSourcesAndReleaseInformation() {
        helper.createDatabase(name, 1).apply {
            execSQL(
                "INSERT INTO source (id, name, owner, repo, url, repoKey, createdAt) VALUES " +
                    "(1, 'PPSSPP', 'hrydgard', 'ppsspp', 'https://github.com/hrydgard/ppsspp', 'hrydgard/ppsspp', 10), " +
                    "(2, 'Dolphin', 'dolphin-emu', 'dolphin', 'https://github.com/dolphin-emu/dolphin', " +
                    "'dolphin-emu/dolphin', 20)",
            )
            execSQL(
                "INSERT INTO panel (sourceId, latestTag, releaseUrl, previousTag, checkedAt) " +
                    "VALUES (1, 'v1.19', 'https://r', 'v1.18', 5)",
            )
            execSQL("INSERT INTO release_asset (id, sourceId, name, downloadUrl) VALUES (1, 1, 'a.apk', 'https://a')")
            close()
        }

        val db = helper.runMigrationsAndValidate(name, 2, true)

        db.query("SELECT id, name, url, tags FROM source ORDER BY createdAt, id").use { c ->
            val rows = buildList {
                while (c.moveToNext()) add(listOf(c.getLong(0).toString(), c.getString(1), c.getString(2), c.getString(3)))
            }
            assertEquals(
                listOf(
                    listOf("1", "PPSSPP", "https://github.com/hrydgard/ppsspp", ""),
                    listOf("2", "Dolphin", "https://github.com/dolphin-emu/dolphin", ""),
                ),
                rows,
            )
        }
        db.query("SELECT sourceId, latestTag, releaseUrl, previousTag, checkedAt FROM panel").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(0))
            assertEquals("v1.19", c.getString(1))
            assertEquals("https://r", c.getString(2))
            assertEquals("v1.18", c.getString(3))
            assertEquals(5L, c.getLong(4))
        }
        db.query("SELECT sourceId, name, downloadUrl FROM release_asset").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(0))
            assertEquals("a.apk", c.getString(1))
            assertEquals("https://a", c.getString(2))
        }
        db.close()
    }

    @Test
    fun migrate2To3KeepsSourcesAndReleaseInformation() {
        helper.createDatabase(name, 2).apply {
            execSQL(
                "INSERT INTO source (id, name, owner, repo, url, repoKey, createdAt, tags) VALUES " +
                    "(1, 'PPSSPP', 'hrydgard', 'ppsspp', 'https://github.com/hrydgard/ppsspp', 'hrydgard/ppsspp', 10, " +
                    "'Sony,PSP'), " +
                    "(2, 'Dolphin', 'dolphin-emu', 'dolphin', 'https://github.com/dolphin-emu/dolphin', " +
                    "'dolphin-emu/dolphin', 20, '')",
            )
            execSQL(
                "INSERT INTO panel (sourceId, latestTag, releaseUrl, previousTag, checkedAt, errorKind) " +
                    "VALUES (1, 'v1.19', 'https://r', 'v1.18', 5, 'NO_NETWORK')",
            )
            execSQL("INSERT INTO release_asset (id, sourceId, name, downloadUrl) VALUES (1, 1, 'a.apk', 'https://a')")
            close()
        }

        val db = helper.runMigrationsAndValidate(name, 3, true)

        db.query("SELECT id, name, tags, includePrereleases FROM source ORDER BY createdAt, id").use { c ->
            val rows = buildList {
                while (c.moveToNext()) add(listOf(c.getLong(0).toString(), c.getString(1), c.getString(2), c.getInt(3).toString()))
            }
            assertEquals(
                listOf(
                    listOf("1", "PPSSPP", "Sony,PSP", "0"),
                    listOf("2", "Dolphin", "", "0"),
                ),
                rows,
            )
        }
        db.query("SELECT sourceId, latestTag, previousTag, errorKind FROM panel").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(0))
            assertEquals("v1.19", c.getString(1))
            assertEquals("v1.18", c.getString(2))
            assertEquals("NO_NETWORK", c.getString(3))
        }
        db.query("SELECT sourceId, name FROM release_asset").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(0))
            assertEquals("a.apk", c.getString(1))
        }
        db.close()
    }
}
