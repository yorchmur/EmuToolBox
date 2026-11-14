package com.emutoolbox.data.account

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.Base64

/**
 * The real Keystore-backed store, on a device. Uses its own preferences file and key alias so a sign-in
 * on the device under test is left alone.
 */
@RunWith(AndroidJUnit4::class)
class KeystoreTokenStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun newStore() = KeystoreTokenStore(context, PREFS, KEY_ALIAS)

    @Before
    @After
    fun reset() {
        prefs.edit(commit = true) { clear() }
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)
    }

    @Test
    fun nothingStoredReadsAsSignedOut() {
        assertNull(newStore().load())
    }

    @Test
    fun savedTokenSurvivesARestart() {
        assertTrue(newStore().save(StoredCredentials("gho_secret", "octocat")))

        assertEquals(StoredCredentials("gho_secret", "octocat"), newStore().load())
    }

    @Test
    fun tokenIsStoredEncrypted() {
        newStore().save(StoredCredentials("gho_secret", "octocat"))

        prefs.all.values.forEach { assertFalse("$it holds the token", it.toString().contains("gho_secret")) }
    }

    @Test
    fun savingWithoutLoginForgetsTheOldLogin() {
        val store = newStore()
        store.save(StoredCredentials("t1", "octocat"))
        store.save(StoredCredentials("t2", null))

        assertEquals(StoredCredentials("t2", null), newStore().load())
    }

    @Test
    fun clearSignsOut() {
        val store = newStore()
        store.save(StoredCredentials("t1", "octocat"))
        store.clear()

        assertNull(newStore().load())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun tamperedCiphertextIsDeleted() {
        newStore().save(StoredCredentials("t1", "octocat"))
        val stored = Base64.getDecoder().decode(prefs.getString(KEY_TOKEN, null))
        stored[0] = (stored[0].toInt() xor 1).toByte()
        prefs.edit(commit = true) { putString(KEY_TOKEN, Base64.getEncoder().encodeToString(stored)) }

        assertNull(newStore().load())
        assertTrue("stored values are cleared", prefs.all.isEmpty())
    }

    @Test
    fun malformedValueIsDeleted() {
        newStore().save(StoredCredentials("t1", "octocat"))
        prefs.edit(commit = true) { putString(KEY_IV, "not base64 !") }

        assertNull(newStore().load())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun lostKeyIsDeleted() {
        newStore().save(StoredCredentials("t1", "octocat"))
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)

        assertNull(newStore().load())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun signingInAgainAfterALostKeyWorks() {
        newStore().save(StoredCredentials("t1", "octocat"))
        val firstIv = prefs.getString(KEY_IV, null)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)
        newStore().load()

        newStore().save(StoredCredentials("t2", "octocat"))

        assertEquals(StoredCredentials("t2", "octocat"), newStore().load())
        assertNotEquals(firstIv, prefs.getString(KEY_IV, null))
    }

    private companion object {
        const val PREFS = "github_account_test"
        const val KEY_ALIAS = "github_token_key_test"

        // The store's preference keys, which tampering tests overwrite.
        const val KEY_TOKEN = "token"
        const val KEY_IV = "token_iv"
    }
}
