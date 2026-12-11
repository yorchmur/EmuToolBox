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

@RunWith(AndroidJUnit4::class)
class KeystoreRetroAchievementsCredentialStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun newStore() = KeystoreRetroAchievementsCredentialStore(context, PREFS, KEY_ALIAS)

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
    fun savedCredentialsSurviveRestart() {
        val creds = StoredRetroAchievementsCredentials("RetroPlayer", "ra_secret_api_key")
        assertTrue(newStore().save(creds))
        assertEquals(creds, newStore().load())
    }

    @Test
    fun apiKeyIsStoredEncrypted() {
        newStore().save(StoredRetroAchievementsCredentials("RetroPlayer", "ra_secret_api_key"))
        prefs.all.values.forEach {
            assertFalse("$it holds plaintext API key", it.toString().contains("ra_secret_api_key"))
        }
    }

    @Test
    fun clearSignsOut() {
        val store = newStore()
        store.save(StoredRetroAchievementsCredentials("RetroPlayer", "ra_secret_api_key"))
        store.clear()

        assertNull(newStore().load())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun tamperedCiphertextIsDeleted() {
        newStore().save(StoredRetroAchievementsCredentials("RetroPlayer", "ra_secret_api_key"))
        val stored = Base64.getDecoder().decode(prefs.getString(KEY_API_KEY, null))
        stored[0] = (stored[0].toInt() xor 1).toByte()
        prefs.edit(commit = true) { putString(KEY_API_KEY, Base64.getEncoder().encodeToString(stored)) }

        assertNull(newStore().load())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun lostKeyIsDeletedAndCanBeReSaved() {
        newStore().save(StoredRetroAchievementsCredentials("RetroPlayer", "ra_key_1"))
        val firstIv = prefs.getString(KEY_IV, null)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)

        assertNull(newStore().load())
        assertTrue(prefs.all.isEmpty())

        assertTrue(newStore().save(StoredRetroAchievementsCredentials("RetroPlayer", "ra_key_2")))
        assertEquals(StoredRetroAchievementsCredentials("RetroPlayer", "ra_key_2"), newStore().load())
        assertNotEquals(firstIv, prefs.getString(KEY_IV, null))
    }

    private companion object {
        const val PREFS = "retroachievements_account_test"
        const val KEY_ALIAS = "retroachievements_api_key_test"
        const val KEY_API_KEY = "api_key"
        const val KEY_IV = "api_key_iv"
    }
}
