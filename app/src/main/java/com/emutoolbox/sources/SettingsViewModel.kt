package com.emutoolbox.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.account.DeviceCodeResult
import com.emutoolbox.data.account.GitHubAccount
import com.emutoolbox.data.account.GitHubAuth
import com.emutoolbox.data.account.GitHubCredentials
import com.emutoolbox.data.account.RaSignInFailure
import com.emutoolbox.data.account.RaSignInResult
import com.emutoolbox.data.account.RetroAchievementsAccount
import com.emutoolbox.data.account.RetroAchievementsAuth
import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.data.account.SignInFailure
import com.emutoolbox.data.account.SignInResult
import com.emutoolbox.di.IoDispatcher
import com.emutoolbox.domain.MAX_IMPORT_BYTES
import com.emutoolbox.domain.SourcesFileParse
import com.emutoolbox.domain.decodeTags
import com.emutoolbox.domain.parseSourcesFile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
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

/** The RetroAchievements account section; [loading] is true until the Keystore has been read. */
data class RaAccountUiState(
    val loading: Boolean = false,
    val signedIn: Boolean = false,
    val username: String? = null,
)

/** State of the RetroAchievements username + Web API key sign-in dialog; survives rotation in ViewModel. */
data class RaSignInUiState(
    val open: Boolean = false,
    val username: String = "",
    val apiKey: String = "",
    val verifying: Boolean = false,
    val error: RaSignInFailure? = null,
)

/** One-shot results of an export or import, shown once on the Settings screen. */
sealed interface SettingsMessage {
    data class Exported(val count: Int) : SettingsMessage
    data object ExportFailed : SettingsMessage
    data class Imported(val added: Int, val alreadySaved: Int, val invalid: Int) : SettingsMessage
    data object ImportFailed : SettingsMessage
    data object InvalidFile : SettingsMessage
    data object NewerVersion : SettingsMessage
    data object FileTooLarge : SettingsMessage
    data object TooManySources : SettingsMessage
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SourceRepository,
    private val credentials: GitHubCredentials,
    private val auth: GitHubAuth,
    private val raCredentials: RetroAchievementsCredentials,
    private val raAuth: RetroAchievementsAuth,
    private val documents: SourcesDocuments,
    private val clock: Clock,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    /** Null until the list has loaded. */
    val sources: StateFlow<List<SourceRow>?> = repository.observeSources()
        .map { list -> list.map { SourceRow(it.id, it.name, it.url, decodeTags(it.tags)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Export sources" is enabled only while at least one source is saved. */
    val canExport: StateFlow<Boolean> = repository.observeSources()
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _messages = Channel<SettingsMessage>(Channel.BUFFERED)

    /** Each message is delivered once, also when it arrives while the screen is being recreated. */
    val messages: Flow<SettingsMessage> = _messages.receiveAsFlow()

    val account: StateFlow<AccountUiState> = combine(credentials.account, credentials.loaded, ::accountState)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            accountState(credentials.account.value, credentials.loaded.value),
        )

    private val _signIn = MutableStateFlow<SignInUiState>(SignInUiState.Idle)
    val signIn: StateFlow<SignInUiState> = _signIn.asStateFlow()

    val raAccount: StateFlow<RaAccountUiState> = combine(raCredentials.account, raCredentials.loaded, ::raAccountState)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            raAccountState(raCredentials.account.value, raCredentials.loaded.value),
        )

    private val _raSignIn = MutableStateFlow(RaSignInUiState())
    val raSignIn: StateFlow<RaSignInUiState> = _raSignIn.asStateFlow()

    private var signInJob: Job? = null
    private var raSignInJob: Job? = null

    init {
        // Reading stored credentials decrypts with the Keystore; keep it off the main thread.
        viewModelScope.launch(io) {
            credentials.load()
            raCredentials.load()
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    /** The name the save picker suggests, for today's local date. */
    fun suggestedExportName(): String = "emutoolbox-sources-${LocalDate.now(clock)}.json"

    /** Writes every saved source to [uri]. Runs in viewModelScope, so it finishes across rotation. */
    fun export(uri: String) {
        viewModelScope.launch {
            val message = try {
                val export = repository.exportText()
                documents.write(uri, export.text)
                SettingsMessage.Exported(export.count)
            } catch (_: IOException) {
                SettingsMessage.ExportFailed
            }
            _messages.send(message)
        }
    }

    /** Merges the sources file at [uri] into the list. Runs in viewModelScope, so it finishes across rotation. */
    fun import(uri: String) {
        viewModelScope.launch {
            _messages.send(importMessage(uri))
        }
    }

    private suspend fun importMessage(uri: String): SettingsMessage {
        val text = when (val read = documents.read(uri, MAX_IMPORT_BYTES)) {
            DocumentRead.TooLarge -> return SettingsMessage.FileTooLarge
            DocumentRead.Unreadable -> return SettingsMessage.InvalidFile
            is DocumentRead.Content -> read.text
        }
        val entries = when (val parsed = withContext(io) { parseSourcesFile(text) }) {
            SourcesFileParse.NotSourcesFile -> return SettingsMessage.InvalidFile
            SourcesFileParse.NewerVersion -> return SettingsMessage.NewerVersion
            SourcesFileParse.TooManyEntries -> return SettingsMessage.TooManySources
            is SourcesFileParse.Ok -> parsed.entries
        }
        return when (val result = repository.import(entries)) {
            ImportResult.Failed -> SettingsMessage.ImportFailed
            is ImportResult.Imported -> SettingsMessage.Imported(result.added, result.alreadySaved, result.invalid)
        }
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

    fun openRaSignIn() {
        raSignInJob?.cancel()
        raSignInJob = null
        _raSignIn.value = RaSignInUiState(open = true)
    }

    fun updateRaUsername(value: String) {
        _raSignIn.value = _raSignIn.value.copy(username = value, error = null)
    }

    fun updateRaApiKey(value: String) {
        _raSignIn.value = _raSignIn.value.copy(apiKey = value, error = null)
    }

    fun submitRaSignIn() {
        val current = _raSignIn.value
        if (!current.open || current.verifying) return
        if (current.username.isBlank() || current.apiKey.isBlank()) return
        raSignInJob?.cancel()
        raSignInJob = viewModelScope.launch {
            _raSignIn.value = current.copy(verifying = true, error = null)
            when (val result = raAuth.signIn(current.username, current.apiKey)) {
                is RaSignInResult.Success -> _raSignIn.value = RaSignInUiState(open = false)
                is RaSignInResult.Failure -> _raSignIn.value = _raSignIn.value.copy(
                    verifying = false,
                    error = result.reason,
                )
            }
        }
    }

    fun closeRaSignIn() {
        raSignInJob?.cancel()
        raSignInJob = null
        _raSignIn.value = RaSignInUiState(open = false)
    }

    fun signOutRa() {
        viewModelScope.launch { withContext(io) { raAuth.signOut() } }
    }

    private fun accountState(account: GitHubAccount?, loaded: Boolean) = AccountUiState(
        signInAvailable = auth.isAvailable,
        loading = !loaded,
        signedIn = account != null,
        login = account?.login,
    )

    private fun raAccountState(account: RetroAchievementsAccount?, loaded: Boolean) = RaAccountUiState(
        loading = !loaded,
        signedIn = account != null,
        username = account?.username,
    )
}
