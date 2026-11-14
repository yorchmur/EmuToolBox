package com.emutoolbox.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.account.DeviceCodeResult
import com.emutoolbox.data.account.GitHubAccount
import com.emutoolbox.data.account.GitHubAuth
import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.data.account.SignInFailure
import com.emutoolbox.data.account.SignInResult
import com.emutoolbox.di.IoDispatcher
import com.emutoolbox.domain.decodeTags
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SourceRow(val id: Long, val name: String, val url: String, val tags: List<String> = emptyList())

/**
 * The GitHub account section. [loading] is true until the stored token has been read, so a signed-in
 * user never sees "Not signed in" for a moment. [signedIn] false with [login] null means signed out.
 */
data class AccountUiState(
    val signInAvailable: Boolean,
    val loading: Boolean = false,
    val signedIn: Boolean = false,
    val login: String? = null,
)

/** The sign-in dialog; [Idle] means it is closed. */
sealed interface SignInUiState {
    data object Idle : SignInUiState
    data object RequestingCode : SignInUiState
    data class Waiting(val userCode: String, val verificationUri: String) : SignInUiState
    data class Failed(val reason: SignInFailure) : SignInUiState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SourceRepository,
    private val credentials: GitHubCredentials,
    private val auth: GitHubAuth,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    /** Null until the list has loaded. */
    val sources: StateFlow<List<SourceRow>?> = repository.observeSources()
        .map { list -> list.map { SourceRow(it.id, it.name, it.url, decodeTags(it.tags)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val account: StateFlow<AccountUiState> = combine(credentials.account, credentials.loaded, ::accountState)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            accountState(credentials.account.value, credentials.loaded.value),
        )

    private val _signIn = MutableStateFlow<SignInUiState>(SignInUiState.Idle)
    val signIn: StateFlow<SignInUiState> = _signIn.asStateFlow()

    private var signInJob: Job? = null

    init {
        // Reading the stored token decrypts with the Keystore; keep it off the main thread.
        viewModelScope.launch(io) { credentials.load() }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    /** Runs in viewModelScope, so it survives rotation and the trip to the browser. */
    fun startSignIn() {
        signInJob?.cancel()
        signInJob = viewModelScope.launch {
            _signIn.value = SignInUiState.RequestingCode
            val code = when (val result = auth.requestCode()) {
                is DeviceCodeResult.Failure -> {
                    _signIn.value = SignInUiState.Failed(result.reason)
                    return@launch
                }
                is DeviceCodeResult.Success -> result.code
            }
            _signIn.value = SignInUiState.Waiting(code.userCode, code.verificationUri)
            _signIn.value = when (val result = auth.awaitApproval(code)) {
                is SignInResult.Success -> SignInUiState.Idle
                is SignInResult.Failure -> SignInUiState.Failed(result.reason)
            }
        }
    }

    /** Cancel while waiting, or Close after a failure. */
    fun closeSignIn() {
        signInJob?.cancel()
        signInJob = null
        _signIn.value = SignInUiState.Idle
    }

    fun signOut() {
        viewModelScope.launch { withContext(io) { auth.signOut() } }
    }

    private fun accountState(account: GitHubAccount?, loaded: Boolean) = AccountUiState(
        signInAvailable = auth.isAvailable,
        loading = !loaded,
        signedIn = account != null,
        login = account?.login,
    )
}
