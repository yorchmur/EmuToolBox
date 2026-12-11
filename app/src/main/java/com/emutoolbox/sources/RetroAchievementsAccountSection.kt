package com.emutoolbox.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.emutoolbox.R
import com.emutoolbox.data.account.RaSignInFailure
import com.emutoolbox.ui.theme.PrimaryActionButton
import com.emutoolbox.ui.theme.SecondaryActionButton
import com.emutoolbox.ui.theme.gameBoyTextFieldColors

/** Signed-in state and the Sign in / Sign out button for RetroAchievements, shown below GitHub account. */
@Composable
fun RetroAchievementsAccountSection(
    account: RaAccountUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().testTag("retroachievements_account")) {
        Text(
            text = stringResource(R.string.ra_account_title),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = ButtonDefaults.MinHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val status = when {
                account.loading -> ""
                account.signedIn && account.username != null ->
                    stringResource(R.string.ra_account_signed_in_as, account.username)
                else -> stringResource(R.string.ra_account_signed_out)
            }
            Text(text = status, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            when {
                account.loading -> Unit
                account.signedIn -> SecondaryActionButton(onClick = onSignOut) {
                    Text(stringResource(R.string.ra_sign_out))
                }
                else -> PrimaryActionButton(onClick = onSignIn) {
                    Text(stringResource(R.string.ra_sign_in))
                }
            }
        }
    }
}

/** Username + Web API key sign-in dialog for RetroAchievements; hidden when [state.open] is false. */
@Composable
fun RetroAchievementsSignInDialog(
    state: RaSignInUiState,
    onUsernameChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    if (!state.open) return
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    val canSubmit = state.username.isNotBlank() && state.apiKey.isNotBlank() && !state.verifying

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ra_sign_in_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.ra_sign_in_hint),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    label = { Text(stringResource(R.string.ra_username_label)) },
                    singleLine = true,
                    enabled = !state.verifying,
                    shape = MaterialTheme.shapes.small,
                    colors = gameBoyTextFieldColors(),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("ra_username_field"),
                )
                OutlinedTextField(
                    value = state.apiKey,
                    onValueChange = onApiKeyChange,
                    label = { Text(stringResource(R.string.ra_api_key_label)) },
                    singleLine = true,
                    enabled = !state.verifying,
                    shape = MaterialTheme.shapes.small,
                    colors = gameBoyTextFieldColors(),
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showApiKey = !showApiKey },
                            modifier = Modifier.testTag("ra_api_key_toggle"),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (showApiKey) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                                ),
                                contentDescription = stringResource(
                                    if (showApiKey) R.string.ra_api_key_hide else R.string.ra_api_key_show,
                                ),
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit() }),
                    modifier = Modifier.fillMaxWidth().testTag("ra_api_key_field"),
                )
                if (state.verifying) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("ra_sign_in_progress"),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.ra_sign_in_verifying),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                state.error?.let { reason ->
                    Text(
                        text = raFailureText(reason),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("ra_sign_in_error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSubmit,
                enabled = canSubmit,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("ra_sign_in_submit"),
            ) { Text(stringResource(R.string.ra_sign_in)) }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.testTag("ra_sign_in_cancel"),
            ) { Text(stringResource(R.string.ra_sign_in_cancel)) }
        },
    )
}

@Composable
private fun raFailureText(reason: RaSignInFailure): String = when (reason) {
    RaSignInFailure.InvalidCredentials -> stringResource(R.string.ra_sign_in_invalid)
    RaSignInFailure.NoNetwork -> stringResource(R.string.ra_sign_in_no_network)
    RaSignInFailure.RateLimited -> stringResource(R.string.ra_sign_in_rate_limited)
    RaSignInFailure.CannotStore -> stringResource(R.string.ra_sign_in_cannot_store)
    is RaSignInFailure.Unknown -> reason.httpCode?.let { stringResource(R.string.ra_sign_in_failed_code, it) }
        ?: stringResource(R.string.ra_sign_in_failed)
}
