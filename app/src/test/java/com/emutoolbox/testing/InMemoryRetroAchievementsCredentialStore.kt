package com.emutoolbox.testing

import com.emutoolbox.data.account.RetroAchievementsCredentialStore
import com.emutoolbox.data.account.StoredRetroAchievementsCredentials

/** Plain in-memory store for unit tests, with switches to fail saves or count loads. */
class InMemoryRetroAchievementsCredentialStore(
    var stored: StoredRetroAchievementsCredentials? = null,
    var failSaves: Boolean = false,
) : RetroAchievementsCredentialStore {
    var loads = 0

    override fun load(): StoredRetroAchievementsCredentials? {
        loads++
        return stored
    }

    override fun save(credentials: StoredRetroAchievementsCredentials): Boolean {
        if (failSaves) return false
        stored = credentials
        return true
    }

    override fun clear() {
        stored = null
    }
}
