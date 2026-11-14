package com.emutoolbox.testing

import com.emutoolbox.data.account.StoredCredentials
import com.emutoolbox.data.account.TokenStore

/** [failSaves] makes every save fail, as when the Keystore cannot encrypt. */
class InMemoryTokenStore(
    var stored: StoredCredentials? = null,
    var failSaves: Boolean = false,
) : TokenStore {
    var loads = 0
        private set

    override fun load(): StoredCredentials? {
        loads++
        return stored
    }

    override fun save(credentials: StoredCredentials): Boolean {
        if (failSaves) return false
        stored = credentials
        return true
    }

    override fun clear() {
        stored = null
    }
}
