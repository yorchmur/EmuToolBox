package com.emutoolbox.data.account

import com.emutoolbox.testing.InMemoryTokenStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubCredentialsTest {
    @Test
    fun `starts signed out until loaded, then reads the store once`() {
        val store = InMemoryTokenStore(StoredCredentials("t1", "octocat"))
        val credentials = GitHubCredentials(store)

        assertNull(credentials.account.value)
        credentials.load()
        credentials.load()

        assertEquals(GitHubAccount("octocat"), credentials.account.value)
        assertEquals("t1", credentials.token())
        assertEquals(1, store.loads)
    }

    @Test
    fun `token loads the store on first use`() {
        val credentials = GitHubCredentials(InMemoryTokenStore(StoredCredentials("t1", null)))

        assertEquals("t1", credentials.token())
        assertEquals(GitHubAccount(null), credentials.account.value)
    }

    @Test
    fun `save and sign out update the store and the account`() {
        val store = InMemoryTokenStore()
        val credentials = GitHubCredentials(store)

        credentials.save("t1", "octocat")
        assertEquals(StoredCredentials("t1", "octocat"), store.stored)
        assertEquals(GitHubAccount("octocat"), credentials.account.value)

        credentials.signOut()
        assertNull(store.stored)
        assertNull(credentials.account.value)
        assertNull(credentials.token())
    }

    @Test
    fun `invalidate forgets only the token it names`() {
        val store = InMemoryTokenStore()
        val credentials = GitHubCredentials(store)
        credentials.save("new", "octocat")

        credentials.invalidate("old")
        assertEquals("new", credentials.token())

        credentials.invalidate("new")
        assertNull(credentials.token())
        assertNull(store.stored)
    }

    @Test
    fun `a failed save keeps the previous account and tells no one`() {
        val store = InMemoryTokenStore(StoredCredentials("t1", "octocat"))
        val credentials = GitHubCredentials(store)
        var changes = 0
        credentials.addChangeListener { changes++ }
        store.failSaves = true

        assertFalse(credentials.save("t2", "someone"))

        assertEquals("t1", credentials.token())
        assertEquals(GitHubAccount("octocat"), credentials.account.value)
        assertEquals(StoredCredentials("t1", "octocat"), store.stored)
        assertEquals(0, changes)
    }

    @Test
    fun `loaded turns true once the store is read`() {
        val credentials = GitHubCredentials(InMemoryTokenStore())

        assertFalse(credentials.loaded.value)
        credentials.load()

        assertTrue(credentials.loaded.value)
        assertNull(credentials.account.value)
    }

    @Test
    fun `listeners hear sign-in, sign-out and invalidation but not loading`() {
        val credentials = GitHubCredentials(InMemoryTokenStore(StoredCredentials("t1", "octocat")))
        var changes = 0
        credentials.addChangeListener { changes++ }

        credentials.load()
        assertEquals(0, changes)

        credentials.save("t2", "octocat")
        credentials.invalidate("t1")
        assertEquals(1, changes)

        credentials.invalidate("t2")
        credentials.save("t3", null)
        credentials.signOut()
        assertEquals(4, changes)
    }
}
