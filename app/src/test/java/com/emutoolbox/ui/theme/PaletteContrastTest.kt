package com.emutoolbox.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The contrast table in the gameboy-theme design, checked with the WCAG 2.1 formula. */
class PaletteContrastTest {

    private class ContrastPair(val name: String, val foreground: Color, val background: Color, val needed: Double)

    private val text = 4.5
    private val nonText = 3.0

    private val pairs = listOf(
        ContrastPair("ink on body", GameBoy.Ink, GameBoy.Body, text),
        ContrastPair("ink on frame", GameBoy.Ink, GameBoy.Frame, text),
        ContrastPair("muted ink on frame", GameBoy.InkMuted, GameBoy.Frame, text),
        ContrastPair("white on red", GameBoy.White, GameBoy.ButtonRed, text),
        ContrastPair("white on Start/Select grey", GameBoy.White, GameBoy.StartSelectGrey, text),
        ContrastPair("red icon on frame", GameBoy.ButtonRed, GameBoy.Frame, nonText),
        ContrastPair("dark green icon on frame", GameBoy.ScreenDarkGreen, GameBoy.Frame, nonText),
        ContrastPair("error on frame", GameBoy.Error, GameBoy.Frame, text),
        ContrastPair("error on body", GameBoy.Error, GameBoy.Body, text),
        ContrastPair("error on green", GameBoy.Error, GameBoy.ScreenGreen, text),
        ContrastPair("darkest green on screen green", GameBoy.ScreenDarkestGreen, GameBoy.ScreenGreen, text),
        ContrastPair("dark green placeholder on screen green", GameBoy.ScreenDarkGreen, GameBoy.ScreenGreen, text),
        ContrastPair("red on body", GameBoy.ButtonRed, GameBoy.Body, text),
        ContrastPair("grey button boundary on body", GameBoy.StartSelectGrey, GameBoy.Body, nonText),
        ContrastPair("white on lettering blue", GameBoy.White, GameBoy.ButtonLetterBlue, text),
        ContrastPair("lettering blue on body", GameBoy.ButtonLetterBlue, GameBoy.Body, nonText),
        ContrastPair("ink icon on body", GameBoy.Ink, GameBoy.Body, nonText),
        ContrastPair("ink ring on body", GameBoy.Ink, GameBoy.Body, nonText),
    )

    @Test
    fun `every pair in the design meets its WCAG threshold`() {
        val failures = pairs
            .map { it to contrast(it.foreground, it.background) }
            .filter { (pair, ratio) -> ratio < pair.needed }
            .map { (pair, ratio) -> "${pair.name}: %.2f < %.1f".format(ratio, pair.needed) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun luminance(color: Color): Double {
        val argb = color.toArgb()
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
