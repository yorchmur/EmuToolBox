package com.emutoolbox.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RetroAchievementsMediaTest {
    @Test
    fun `valid game icon path builds HTTPS media URL`() {
        assertEquals(
            "https://media.retroachievements.org/Images/012345.png",
            RetroAchievementsMedia.gameIconUrl("/Images/012345.png"),
        )
        assertEquals(
            "https://media.retroachievements.org/Images/000001.png",
            RetroAchievementsMedia.gameIconUrl("  /Images/000001.png  "),
        )
    }

    @Test
    fun `unsafe or non-relative game icon paths are rejected`() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "Images/012345.png",
            "//evil.example/a.png",
            "https://evil.example/a.png",
            "http://media.retroachievements.org/Images/1.png",
            "/Images/../secret.png",
            "/Images/./a.png",
            "/Images/a.png?y=secret",
            "/Images/a.png#frag",
            "/Images/has space.png",
        )
        rejected.forEach { input ->
            assertNull("Expected null for '$input'", RetroAchievementsMedia.gameIconUrl(input))
        }
    }

    @Test
    fun `valid badge name builds earned and locked HTTPS URLs`() {
        assertEquals(
            "https://media.retroachievements.org/Badge/54321.png",
            RetroAchievementsMedia.achievementBadgeUrl("54321", unlocked = true),
        )
        assertEquals(
            "https://media.retroachievements.org/Badge/54321_lock.png",
            RetroAchievementsMedia.achievementBadgeUrl("54321", unlocked = false),
        )
        assertEquals(
            "https://media.retroachievements.org/Badge/abc_123-4.png",
            RetroAchievementsMedia.achievementBadgeUrl(" abc_123-4 ", unlocked = true),
        )
    }

    @Test
    fun `unsafe badge names are rejected`() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "../123",
            "123/456",
            "123.png",
            "https://evil.example/123",
            "123?y=key",
        )
        rejected.forEach { input ->
            assertNull("Expected null for '$input'", RetroAchievementsMedia.achievementBadgeUrl(input, unlocked = true))
        }
    }
}
