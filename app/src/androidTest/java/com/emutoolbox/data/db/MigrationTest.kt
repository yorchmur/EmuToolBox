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

    /**
     * Three sources: one with tags and an update, one whose download completed (previous = latest),
     * and one mid-download. Creation order differs from id order, so the list order is checked too.
     */
    @Test
    fun migrate2To3KeepsSourcesAndReleaseInformation() {
        helper.createDatabase(name, 2).apply {
            execSQL(
                "INSERT INTO source (id, name, owner, repo, url, repoKey, createdAt, tags) VALUES " +
                    "(1, 'PPSSPP', 'hrydgard', 'ppsspp', 'https://github.com/hrydgard/ppsspp', 'hrydgard/ppsspp', 10, " +
                    "'Sony,PSP'), " +
                    "(2, 'Dolphin', 'dolphin-emu', 'dolphin', 'https://github.com/dolphin-emu/dolphin', " +
                    "'dolphin-emu/dolphin', 30, ''), " +
                    "(3, 'RetroArch', 'libretro', 'RetroArch', 'https://github.com/libretro/RetroArch', " +
                    "'libretro/retroarch', 20, 'Drivers')",
            )
            execSQL(
                "INSERT INTO panel (sourceId, latestTag, releaseUrl, previousTag, checkedAt, errorKind, " +
                    "rateLimitResetAt, pendingDownloadId, pendingTag) VALUES " +
                    "(1, 'v1.19', 'https://r1', 'v1.18', 5, 'NO_NETWORK', NULL, NULL, NULL), " +
                    "(2, '2509', 'https://r2', '2509', 6, NULL, NULL, NULL, NULL), " +
                    "(3, 'v1.21', 'https://r3', 'v1.20', 7, 'RATE_LIMITED', 9000, 42, 'v1.21')",
            )
            execSQL(
                "INSERT INTO release_asset (id, sourceId, name, downloadUrl) VALUES " +
                    "(1, 1, 'a.apk', 'https://a'), (2, 2, 'd.apk', 'https://d'), (3, 3, 'r.zip', 'https://z')",
            )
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
                    listOf("3", "RetroArch", "Drivers", "0"),
                    listOf("2", "Dolphin", "", "0"),
                ),
                rows,
            )
        }
        db.query(
            "SELECT sourceId, latestTag, releaseUrl, previousTag, checkedAt, errorKind, rateLimitResetAt, " +
                "pendingDownloadId, pendingTag FROM panel ORDER BY sourceId",
        ).use { c ->
            val rows = buildList {
                while (c.moveToNext()) add((0 until c.columnCount).map { if (c.isNull(it)) null else c.getString(it) })
            }
            assertEquals(
                listOf(
                    listOf("1", "v1.19", "https://r1", "v1.18", "5", "NO_NETWORK", null, null, null),
                    listOf("2", "2509", "https://r2", "2509", "6", null, null, null, null),
                    listOf("3", "v1.21", "https://r3", "v1.20", "7", "RATE_LIMITED", "9000", "42", "v1.21"),
                ),
                rows,
            )
        }
        db.query("SELECT sourceId, name FROM release_asset ORDER BY id").use { c ->
            val rows = buildList { while (c.moveToNext()) add(c.getLong(0) to c.getString(1)) }
            assertEquals(listOf(1L to "a.apk", 2L to "d.apk", 3L to "r.zip"), rows)
        }
        db.close()
    }

    /**
     * Three sources: one with tags, one with pre-releases on, and one with a panel, assets and a
     * completed download. Every row becomes a GitHub source and keeps its key and release information.
     */
    @Test
    fun migrate3To4MakesEverySourceAGitHubSourceAndKeepsEverything() {
        helper.createDatabase(name, 3).apply {
            execSQL(
                "INSERT INTO source (id, name, owner, repo, url, repoKey, createdAt, tags, includePrereleases) VALUES " +
                    "(1, 'PPSSPP', 'hrydgard', 'ppsspp', 'https://github.com/hrydgard/ppsspp', 'hrydgard/ppsspp', 10, " +
                    "'Sony,PSP', 0), " +
                    "(2, 'BoxShelf', 'sassiestrhihno', 'boxshelf-beta', " +
                    "'https://github.com/sassiestrhihno/boxshelf-beta', 'sassiestrhihno/boxshelf-beta', 30, '', 1), " +
                    "(3, 'Dolphin', 'dolphin-emu', 'dolphin', 'https://github.com/dolphin-emu/dolphin', " +
                    "'dolphin-emu/dolphin', 20, '', 0)",
            )
            execSQL(
                "INSERT INTO panel (sourceId, latestTag, releaseUrl, previousTag, checkedAt, errorKind, " +
                    "rateLimitResetAt, pendingDownloadId, pendingTag) VALUES " +
                    "(3, '2509', 'https://r3', '2509', 6, NULL, NULL, NULL, NULL)",
            )
            execSQL(
                "INSERT INTO release_asset (id, sourceId, name, downloadUrl) VALUES " +
                    "(1, 3, 'dolphin-universal.apk', 'https://d1'), (2, 3, 'dolphin-arm64.apk', 'https://d2')",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(name, 4, true)

        db.query(
            "SELECT id, name, host, url, repoKey, tags, includePrereleases FROM source ORDER BY createdAt, id",
        ).use { c ->
            val rows = buildList {
                while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) })
            }
            assertEquals(
                listOf(
                    listOf("1", "PPSSPP", "github.com", "https://github.com/hrydgard/ppsspp", "hrydgard/ppsspp", "Sony,PSP", "0"),
                    listOf("3", "Dolphin", "github.com", "https://github.com/dolphin-emu/dolphin", "dolphin-emu/dolphin", "", "0"),
                    listOf(
                        "2", "BoxShelf", "github.com", "https://github.com/sassiestrhihno/boxshelf-beta",
                        "sassiestrhihno/boxshelf-beta", "", "1",
                    ),
                ),
                rows,
            )
        }
        db.query(
            "SELECT sourceId, latestTag, releaseUrl, previousTag, checkedAt, errorKind, pendingDownloadId FROM panel",
        ).use { c ->
            val rows = buildList {
                while (c.moveToNext()) add((0 until c.columnCount).map { if (c.isNull(it)) null else c.getString(it) })
            }
            assertEquals(listOf(listOf("3", "2509", "https://r3", "2509", "6", null, null)), rows)
        }
        db.query("SELECT id, sourceId, name, downloadUrl FROM release_asset ORDER BY id").use { c ->
            val rows = buildList {
                while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) })
            }
            assertEquals(
                listOf(
                    listOf("1", "3", "dolphin-universal.apk", "https://d1"),
                    listOf("2", "3", "dolphin-arm64.apk", "https://d2"),
                ),
                rows,
            )
        }
        db.close()
    }

    /** Upgrading from v4 to v5 adds RetroAchievements tables and leaves all sources, panels and assets intact. */
    @Test
    fun migrate4To5KeepsExistingSourcesAndPanels() {
        helper.createDatabase(name, 4).apply {
            execSQL(
                "INSERT INTO source (id, name, owner, repo, url, repoKey, createdAt, tags, includePrereleases, host) VALUES " +
                    "(1, 'PPSSPP', 'hrydgard', 'ppsspp', 'https://github.com/hrydgard/ppsspp', 'hrydgard/ppsspp', 10, " +
                    "'Sony,PSP', 0, 'github.com'), " +
                    "(2, 'Eden', 'eden-emu', 'eden', 'https://git.eden-emu.dev/eden-emu/eden', " +
                    "'git.eden-emu.dev/eden-emu/eden', 20, '', 1, 'git.eden-emu.dev')",
            )
            execSQL(
                "INSERT INTO panel (sourceId, latestTag, releaseUrl, previousTag, checkedAt) VALUES " +
                    "(1, 'v1.19', 'https://r1', 'v1.18', 5)",
            )
            execSQL(
                "INSERT INTO release_asset (id, sourceId, name, downloadUrl) VALUES (1, 1, 'ppsspp.apk', 'https://a1')",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(name, 5, true)

        db.query("SELECT id, name, host, tags, includePrereleases FROM source ORDER BY id").use { c ->
            val rows = buildList { while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) }) }
            assertEquals(
                listOf(
                    listOf("1", "PPSSPP", "github.com", "Sony,PSP", "0"),
                    listOf("2", "Eden", "git.eden-emu.dev", "", "1"),
                ),
                rows,
            )
        }
        db.query("SELECT sourceId, latestTag, previousTag FROM panel").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(0))
            assertEquals("v1.19", c.getString(1))
            assertEquals("v1.18", c.getString(2))
        }
        db.query("SELECT id, sourceId, name FROM release_asset").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("ppsspp.apk", c.getString(2))
        }
        listOf("ra_console", "ra_game", "ra_favorite_game", "ra_favorite_achievement").forEach { table ->
            db.query("SELECT COUNT(*) FROM $table").use { c ->
                c.moveToFirst()
                assertEquals("table $table starts empty", 0, c.getInt(0))
            }
        }
        db.close()
    }
}
