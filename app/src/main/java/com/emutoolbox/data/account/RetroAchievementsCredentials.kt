package com.emutoolbox.data.account

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** A signed-in RetroAchievements user. */
data class RetroAchievementsAccount(val username: String)

/** RetroAchievements credentials as the API client sees them. */
interface RetroAchievementsApiCredentials {
    /** The current Web API key, or null when signed out. */
    fun apiKey(): String?

    /** The current username, or null when signed out. */
    fun username(): String?

    /** RetroAchievements rejected [apiKey] with HTTP 401: forget it unless replaced meanwhile. */
    fun invalidate(apiKey: String)
}

/**
 * The signed-in RetroAchievements username and Web API key, held in memory and backed by
 * [RetroAchievementsCredentialStore]. Call [load] off the main thread before UI reads.
 */
@Singleton
class RetroAchievementsCredentials @Inject constructor(
    private val store: RetroAchievementsCredentialStore,
) : RetroAchievementsApiCredentials {
    private val lock = Any()
    private var current: StoredRetroAchievementsCredentials? = null
    private val _account = MutableStateFlow<RetroAchievementsAccount?>(null)
    private val _loaded = MutableStateFlow(false)

    /** Null while signed out (or before [load]). */
    val account: StateFlow<RetroAchievementsAccount?> = _account.asStateFlow()

    /** False until the store has been read, so the UI can tell "signed out" from "not known yet". */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    fun load() {
        synchronized(lock) {
            if (_loaded.value) return
            set(store.load())
        }
    }

    override fun apiKey(): String? {
        load()
        return synchronized(lock) { current?.apiKey }
    }

    override fun username(): String? {
        load()
        return synchronized(lock) { current?.username }
    }

    /** False when the store could not keep the credentials; existing state is left untouched. */
    fun save(username: String, apiKey: String): Boolean {
        synchronized(lock) {
            val credentials = StoredRetroAchievementsCredentials(username = username, apiKey = apiKey)
            if (!store.save(credentials)) return false
            set(credentials)
        }
        return true
    }

    fun signOut() {
        synchronized(lock) {
            store.clear()
            set(null)
        }
    }

    override fun invalidate(apiKey: String) {
        synchronized(lock) {
            if (current?.apiKey != apiKey) return
            store.clear()
            set(null)
        }
    }

    private fun set(credentials: StoredRetroAchievementsCredentials?) {
        current = credentials
        _account.value = credentials?.let { RetroAchievementsAccount(it.username) }
        _loaded.value = true
    }
}
