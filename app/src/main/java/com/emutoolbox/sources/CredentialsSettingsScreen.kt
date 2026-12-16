package com.emutoolbox.sources

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emutoolbox.R

@Composable
fun CredentialsSettingsScreen(
    onBack: () -> Unit,
    viewModel: CredentialsViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val signIn by viewModel.signIn.collectAsStateWithLifecycle()
    val raAccount by viewModel.raAccount.collectAsStateWithLifecycle()
    val raSignIn by viewModel.raSignIn.collectAsStateWithLifecycle()

    CredentialsSettingsContent(
        onBack = onBack,
        account = account,
        signIn = signIn,
        onSignIn = viewModel::startSignIn,
        onSignOut = viewModel::signOut,
        onCloseSignIn = viewModel::closeSignIn,
        raAccount = raAccount,
        raSignIn = raSignIn,
        onOpenRaSignIn = viewModel::openRaSignIn,
        onRaUsernameChange = viewModel::updateRaUsername,
        onRaApiKeyChange = viewModel::updateRaApiKey,
        onSubmitRaSignIn = viewModel::submitRaSignIn,
        onCloseRaSignIn = viewModel::closeRaSignIn,
        onSignOutRa = viewModel::signOutRa,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialsSettingsContent(
    onBack: () -> Unit,
    account: AccountUiState = AccountUiState(signInAvailable = false),
    signIn: SignInUiState = SignInUiState.Idle,
    onSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onCloseSignIn: () -> Unit = {},
    raAccount: RaAccountUiState = RaAccountUiState(),
    raSignIn: RaSignInUiState = RaSignInUiState(),
    onOpenRaSignIn: () -> Unit = {},
    onRaUsernameChange: (String) -> Unit = {},
    onRaApiKeyChange: (String) -> Unit = {},
    onSubmitRaSignIn: () -> Unit = {},
    onCloseRaSignIn: () -> Unit = {},
    onSignOutRa: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_credentials_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .testTag("settings_credentials_content"),
        ) {
            GitHubAccountSection(
                account = account,
                onSignIn = onSignIn,
                onSignOut = onSignOut,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider(Modifier.padding(bottom = 8.dp))
            RetroAchievementsAccountSection(
                account = raAccount,
                onSignIn = onOpenRaSignIn,
                onSignOut = onSignOutRa,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }

    GitHubSignInDialog(state = signIn, onRetry = onSignIn, onClose = onCloseSignIn)
    RetroAchievementsSignInDialog(
        state = raSignIn,
        onUsernameChange = onRaUsernameChange,
        onApiKeyChange = onRaApiKeyChange,
        onSubmit = onSubmitRaSignIn,
        onClose = onCloseRaSignIn,
    )
}
