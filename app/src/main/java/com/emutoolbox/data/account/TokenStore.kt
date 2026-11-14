package com.emutoolbox.data.account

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

data class StoredCredentials(val token: String, val login: String?)

/** Where the signed-in user's token is kept between launches. */
interface TokenStore {
    /** Null when nothing is stored or the stored token cannot be read. */
    fun load(): StoredCredentials?

    /** False when the token could not be stored; whatever was stored before is left as it was. */
    fun save(credentials: StoredCredentials): Boolean
    fun clear()
}

/**
 * The token is encrypted with an AES-256-GCM key that never leaves the Android Keystore; the IV and
 * ciphertext live in private preferences, which are excluded from backups like all app data. A token
 * that cannot be decrypted (for example after the key was lost) is deleted and reads as signed out.
 */
class KeystoreTokenStore internal constructor(
    context: Context,
    prefsName: String,
    private val keyAlias: String,
) : TokenStore {
    @Inject constructor(@ApplicationContext context: Context) : this(context, PREFS_NAME, KEY_ALIAS)

    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun load(): StoredCredentials? {
        val iv = prefs.getString(KEY_IV, null)
        val ciphertext = prefs.getString(KEY_TOKEN, null)
        if (iv == null || ciphertext == null) return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, existingKey() ?: throw GeneralSecurityException("key missing"),
                GCMParameterSpec(TAG_BITS, decode(iv)))
            val token = String(cipher.doFinal(decode(ciphertext)), Charsets.UTF_8)
            StoredCredentials(token, prefs.getString(KEY_LOGIN, null))
        } catch (_: GeneralSecurityException) {
            clear()
            null
        } catch (_: ProviderException) {
            // Some Keystore implementations report failures as this unchecked exception.
            clear()
            null
        } catch (_: IllegalArgumentException) {
            clear()
            null
        }
    }

    override fun save(credentials: StoredCredentials): Boolean {
        val (iv, ciphertext) = try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: newKey())
            cipher.iv to cipher.doFinal(credentials.token.toByteArray(Charsets.UTF_8))
        } catch (_: GeneralSecurityException) {
            return false
        } catch (_: ProviderException) {
            return false
        }
        return prefs.edit()
            .putString(KEY_IV, encode(iv))
            .putString(KEY_TOKEN, encode(ciphertext))
            .apply { if (credentials.login != null) putString(KEY_LOGIN, credentials.login) else remove(KEY_LOGIN) }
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
        const val PREFS_NAME = "github_account"
        const val KEY_IV = "token_iv"
        const val KEY_TOKEN = "token"
        const val KEY_LOGIN = "login"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "github_token_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
    }
}
