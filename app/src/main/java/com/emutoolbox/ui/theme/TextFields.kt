package com.emutoolbox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable

/**
 * Outlined text field filled with Game Boy screen green in every state, with dark green text.
 * Errors keep the green fill and show only in the outline, label and supporting text.
 */
@Composable
fun gameBoyTextFieldColors(): TextFieldColors {
    val error = MaterialTheme.colorScheme.error
    val disabledInk = GameBoy.ScreenDarkestGreen.copy(alpha = 0.38f)
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = GameBoy.ScreenDarkestGreen,
        unfocusedTextColor = GameBoy.ScreenDarkestGreen,
        disabledTextColor = disabledInk,
        errorTextColor = GameBoy.ScreenDarkestGreen,
        focusedContainerColor = GameBoy.ScreenGreen,
        unfocusedContainerColor = GameBoy.ScreenGreen,
        disabledContainerColor = GameBoy.ScreenGreen,
        errorContainerColor = GameBoy.ScreenGreen,
        cursorColor = GameBoy.ScreenDarkestGreen,
        errorCursorColor = error,
        focusedBorderColor = GameBoy.ScreenDarkestGreen,
        errorBorderColor = error,
        focusedLabelColor = GameBoy.ScreenDarkestGreen,
        unfocusedLabelColor = GameBoy.ScreenDarkestGreen,
        disabledLabelColor = disabledInk,
        errorLabelColor = error,
        focusedPlaceholderColor = GameBoy.ScreenDarkGreen,
        unfocusedPlaceholderColor = GameBoy.ScreenDarkGreen,
        disabledPlaceholderColor = disabledInk,
        errorPlaceholderColor = GameBoy.ScreenDarkGreen,
        errorSupportingTextColor = error,
    )
}
