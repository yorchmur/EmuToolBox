package com.emutoolbox.data.account

import com.emutoolbox.testing.InMemoryRetroAchievementsCredentialStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroAchievementsCredentialsTest {
    @Test
    fun `loads stored credentials once and exposes account`() {
        val store = InMemoryRetroAchievementsCredentialStore(
            stored = StoredRetroAchievementsCredentials(username = "RetroPlayer", apiKey = "ra_key_1"),
        )
        val creds = RetroAchievementsCredentials(store)

        assertFalse(creds.loaded.value)
        assertNull(creds.account.value)

        creds.load()
        creds.load()

        assertEquals(1, store.loads)
        assertTrue(creds.loaded.value)
        assertEquals(RetroAchievementsAccount("RetroPlayer"), creds.account.value)
        assertEquals("ra_key_1", creds.apiKey())
        assertEquals("RetroPlayer", creds.username())
    }

    @Test
    fun `save persists credentials and updates account`() {
        val store = InMemoryRetroAchievementsCredentialStore()
        val creds = RetroAchievementsCredentials(store)

        assertTrue(creds.save("RetroPlayer", "ra_key_1"))

        assertEquals(StoredRetroAchievementsCredentials("RetroPlayer", "ra_key_1"), store.stored)
        assertEquals(RetroAchievementsAccount("RetroPlayer"), creds.account.value)
        assertTrue(creds.loaded.value)
    }

    @Test
    fun `failed save leaves prior credentials untouched`() {
        val store = InMemoryRetroAchievementsCredentialStore(
            stored = StoredRetroAchievementsCredentials("OldUser", "old_key"),
        )
        val creds = RetroAchievementsCredentials(store)
        creds.load()
        store.failSaves = true

        assertFalse(creds.save("NewUser", "new_key"))

        assertEquals(RetroAchievementsAccount("OldUser"), creds.account.value)
        assertEquals("old_key", creds.apiKey())
    }

    @Test
    fun `signOut clears store and account`() {
        val store = InMemoryRetroAchievementsCredentialStore(
            stored = StoredRetroAchievementsCredentials("RetroPlayer", "ra_key_1"),
        )
        val creds = RetroAchievementsCredentials(store)
        creds.load()

        creds.signOut()

        assertNull(store.stored)
        assertNull(creds.account.value)
        assertNull(creds.apiKey())
    }

    @Test
    fun `invalidate clears only matching key`() {
        val store = InMemoryRetroAchievementsCredentialStore()
        val creds = RetroAchievementsCredentials(store)
        creds.save("RetroPlayer", "new_key")

        creds.invalidate("stale_key")
        assertEquals("new_key", creds.apiKey())
        assertEquals(RetroAchievementsAccount("RetroPlayer"), creds.account.value)

        creds.invalidate("new_key")
        assertNull(creds.apiKey())
        assertNull(creds.account.value)
        assertNull(store.stored)
    }
}
