package com.emutoolbox.data.account

import com.emutoolbox.data.network.ApiCredentials
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

/** A signed-in GitHub user. [login] is null when it could not be read at sign-in. */
data class GitHubAccount(val login: String?)

/**
 * The signed-in user's token, held in memory and backed by [TokenStore]. Both the API client and
 * sign-in depend on this, so neither depends on the other. The store is read once, on first use;
 * that decrypts with the Keystore, so callers on the main thread should call [load] off it first.
 */
@Singleton
class GitHubCredentials @Inject constructor(
    private val store: TokenStore,
) : ApiCredentials {
    private val lock = Any()
    private var current: StoredCredentials? = null
    private val _account = MutableStateFlow<GitHubAccount?>(null)
    private val _loaded = MutableStateFlow(false)
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    /** Null while signed out (or before [load]). */
    val account: StateFlow<GitHubAccount?> = _account.asStateFlow()

    /** False until the store has been read, so the UI can tell "signed out" from "not known yet". */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    fun load() {
        synchronized(lock) {
            if (_loaded.value) return
            set(store.load())
        }
    }

    override fun token(): String? {
        load()
        return synchronized(lock) { current?.token }
    }

    /** False when the store could not keep the token; the account is then left as it was. */
    fun save(token: String, login: String?): Boolean {
        synchronized(lock) {
            val credentials = StoredCredentials(token, login)
            if (!store.save(credentials)) return false
            set(credentials)
        }
        notifyChanged()
        return true
    }

    fun signOut() {
        synchronized(lock) {
            store.clear()
            set(null)
        }
        notifyChanged()
    }

    override fun invalidate(token: String) {
        synchronized(lock) {
            // Checked under the lock, so a sign-in that lands meanwhile is kept.
            if (current?.token != token) return
            store.clear()
            set(null)
        }
        notifyChanged()
    }

    override fun addChangeListener(listener: () -> Unit) {
        listeners += listener
    }

    /** Outside [lock], so a listener doing I/O (such as clearing the HTTP cache) never blocks [token]. */
    private fun notifyChanged() = listeners.forEach { it() }

    /** Every caller has just read or replaced the stored value, so the account is known from here on. */
    private fun set(credentials: StoredCredentials?) {
        current = credentials
        _account.value = credentials?.let { GitHubAccount(it.login) }
        _loaded.value = true
    }
}
