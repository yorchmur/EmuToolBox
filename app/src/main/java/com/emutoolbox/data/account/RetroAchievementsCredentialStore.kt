package com.emutoolbox.data.account

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

data class StoredRetroAchievementsCredentials(val username: String, val apiKey: String)

/** Where the signed-in RetroAchievements user's credentials are kept between launches. */
interface RetroAchievementsCredentialStore {
    /** Null when nothing is stored or the stored API key cannot be decrypted. */
    fun load(): StoredRetroAchievementsCredentials?

    /** False when the credentials could not be stored; whatever was stored before is left untouched. */
    fun save(credentials: StoredRetroAchievementsCredentials): Boolean

    fun clear()
}

/**
 * The RetroAchievements Web API key is encrypted with an AES-256-GCM key held in the Android Keystore;
 * the IV, ciphertext and username live in private preferences, excluded from backups like all app data.
 * An unreadable key is deleted and reads as signed out.
 */
class KeystoreRetroAchievementsCredentialStore internal constructor(
    context: Context,
    prefsName: String,
    private val keyAlias: String,
) : RetroAchievementsCredentialStore {
    @Inject constructor(@ApplicationContext context: Context) : this(context, PREFS_NAME, KEY_ALIAS)

    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun load(): StoredRetroAchievementsCredentials? {
        val username = prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() }
        val iv = prefs.getString(KEY_IV, null)
        val ciphertext = prefs.getString(KEY_API_KEY, null)
        if (username == null || iv == null || ciphertext == null) return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                existingKey() ?: throw GeneralSecurityException("key missing"),
                GCMParameterSpec(TAG_BITS, decode(iv)),
            )
            val apiKey = String(cipher.doFinal(decode(ciphertext)), Charsets.UTF_8)
            if (apiKey.isBlank()) {
                clear()
                null
            } else {
                StoredRetroAchievementsCredentials(username = username, apiKey = apiKey)
            }
        } catch (_: GeneralSecurityException) {
            clear()
            null
        } catch (_: ProviderException) {
            clear()
            null
        } catch (_: IllegalArgumentException) {
            clear()
            null
        }
    }

    @SuppressLint("UseKtx") // Needs commit()'s Boolean return value to report storage failures accurately.
    override fun save(credentials: StoredRetroAchievementsCredentials): Boolean {
        val (iv, ciphertext) = try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: newKey())
            cipher.iv to cipher.doFinal(credentials.apiKey.toByteArray(Charsets.UTF_8))
        } catch (_: GeneralSecurityException) {
            return false
        } catch (_: ProviderException) {
            return false
        }
        return prefs.edit()
            .putString(KEY_USERNAME, credentials.username)
            .putString(KEY_IV, encode(iv))
            .putString(KEY_API_KEY, encode(ciphertext))
            .commit()
    }

    override fun clear() {
        prefs.edit(commit = true) { clear() }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun existingKey(): SecretKey? = (keyStore().getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
        init(
            KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build(),
        )
        generateKey()
    }

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    private fun decode(text: String): ByteArray = Base64.getDecoder().decode(text)

    private companion object {
        const val PREFS_NAME = "retroachievements_account"
        const val KEY_USERNAME = "username"
        const val KEY_IV = "api_key_iv"
        const val KEY_API_KEY = "api_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "retroachievements_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
    }
}
