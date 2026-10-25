package com.emutoolbox.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Colours of the original Game Boy. Screens use colour scheme roles, not these constants. The one
 * exception is the update counter, which reads [ButtonLetterBlue] and [White] directly.
 */
object GameBoy {
    /** Light grey of the console body: backgrounds, top bar, drawer and dialogs. */
    val Body = Color(0xFFC8C6C1)

    /** Mid grey of the frame around the screen: panels and other variant surfaces. */
    val Frame = Color(0xFFA8A6AE)

    val Ink = Color(0xFF1C1C22)
    val InkMuted = Color(0xFF2E2E36)

    /** Crimson of the A/B buttons: main actions. */
    val ButtonRed = Color(0xFF8A1745)

    /** Dark grey of the Start/Select buttons: secondary actions. */
    val StartSelectGrey = Color(0xFF5A5A66)

    /** Dark blue of the button lettering: the update counter. */
    val ButtonLetterBlue = Color(0xFF2B2F7A)

    val ScreenGreen = Color(0xFF9BBC0F)
    val ScreenDarkGreen = Color(0xFF1E4A1E)
    val ScreenDarkestGreen = Color(0xFF0F380F)

    /** Rust brown, so an error never looks like a red main action. */
    val Error = Color(0xFF6B2700)

    val White = Color(0xFFFFFFFF)
}
