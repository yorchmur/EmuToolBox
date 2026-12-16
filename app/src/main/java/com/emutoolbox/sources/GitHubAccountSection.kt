package com.emutoolbox.sources

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emutoolbox.R
import com.emutoolbox.data.account.SignInFailure
import com.emutoolbox.details.rememberUrlLauncher
import com.emutoolbox.ui.theme.PrimaryActionButton
import com.emutoolbox.ui.theme.SecondaryActionButton
import kotlinx.coroutines.launch

/** Signed-in state and the Sign in / Sign out button, shown on the Credentials screen. */
@Composable
fun GitHubAccountSection(
    account: AccountUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().testTag("github_account")) {
        Text(
            text = stringResource(R.string.github_account_title),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Row(
            // Button height even while loading, so the list below doesn't jump when the button appears.
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = ButtonDefaults.MinHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val status = when {
                account.loading -> ""
                !account.signInAvailable && !account.signedIn -> stringResource(R.string.github_account_unavailable)
                !account.signedIn -> stringResource(R.string.github_account_signed_out)
                account.login != null -> stringResource(R.string.github_account_signed_in_as, account.login)
                else -> stringResource(R.string.github_account_signed_in)
            }
            Text(text = status, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            when {
                account.loading -> Unit
                account.signedIn -> SecondaryActionButton(onClick = onSignOut) {
                    Text(stringResource(R.string.github_sign_out))
                }
                account.signInAvailable -> PrimaryActionButton(onClick = onSignIn) {
                    Text(stringResource(R.string.github_sign_in))
                }
            }
        }
    }
}

/** The device-code dialog; nothing is shown while [state] is idle. */
@Composable
fun GitHubSignInDialog(
    state: SignInUiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    if (state == SignInUiState.Idle) return
    val urlLauncher = rememberUrlLauncher()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.github_sign_in_title)) },
        text = {
            when (state) {
                SignInUiState.Idle -> Unit
                SignInUiState.RequestingCode -> Waiting(stringResource(R.string.github_sign_in_requesting))
                is SignInUiState.Waiting -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.github_sign_in_instructions, state.verificationUri))
                    Text(
                        text = state.userCode,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.align(Alignment.CenterHorizontally).testTag("github_user_code"),
                    )
                    PrimaryActionButton(
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("GitHub code", state.userCode)))
                                urlLauncher.open(state.verificationUri)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.github_sign_in_copy_and_open)) }
                    Waiting(stringResource(R.string.github_sign_in_waiting))
                }
                is SignInUiState.Failed -> Text(failureText(state.reason))
            }
        },
        confirmButton = {
            if (state is SignInUiState.Failed) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                ) { Text(stringResource(R.string.github_sign_in_retry)) }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                Text(
                    stringResource(
                        if (state is SignInUiState.Failed) R.string.github_sign_in_close else R.string.github_sign_in_cancel,
                    ),
                )
            }
        },
    )
}

@Composable
private fun Waiting(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun failureText(reason: SignInFailure): String = when (reason) {
    SignInFailure.Expired -> stringResource(R.string.github_sign_in_expired)
    SignInFailure.Denied -> stringResource(R.string.github_sign_in_denied)
    SignInFailure.NoNetwork -> stringResource(R.string.github_sign_in_no_network)
    SignInFailure.Disabled -> stringResource(R.string.github_sign_in_disabled)
    SignInFailure.CannotStore -> stringResource(R.string.github_sign_in_cannot_store)
    SignInFailure.NotConfigured -> stringResource(R.string.github_account_unavailable)
    is SignInFailure.Unknown -> reason.httpCode?.let { stringResource(R.string.github_sign_in_failed_code, it) }
        ?: stringResource(R.string.github_sign_in_failed)
}
