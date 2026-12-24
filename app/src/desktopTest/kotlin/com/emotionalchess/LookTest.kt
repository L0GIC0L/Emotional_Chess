package com.emotionalchess

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.emotionalchess.engine.Mood
import com.emotionalchess.ui.AccentColor
import com.emotionalchess.ui.AppColors
import com.emotionalchess.ui.Contrast
import com.emotionalchess.ui.LookModel
import com.emotionalchess.ui.PaletteStyle
import com.emotionalchess.ui.UiPrefs
import com.emotionalchess.ui.accentSwatch
import com.emotionalchess.ui.blackened
import com.emotionalchess.ui.boardOf
import com.emotionalchess.ui.builtInScheme
import com.emotionalchess.ui.candleScheme
import com.emotionalchess.ui.contrasted
import com.emotionalchess.ui.inkOf
import com.emotionalchess.ui.moodColor
import com.emotionalchess.ui.styled
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** The text the app draws, and what it draws it on. */
    private fun ColorScheme.pairs() = listOf(
        Triple("onPrimary/primary", onPrimary, primary),
        Triple("onSecondary/secondary", onSecondary, secondary),
        Triple("onTertiary/tertiary", onTertiary, tertiary),
        Triple("onPrimaryContainer/primaryContainer", onPrimaryContainer, primaryContainer),
        Triple("onSecondaryContainer/secondaryContainer", onSecondaryContainer, secondaryContainer),
        Triple("onTertiaryContainer/tertiaryContainer", onTertiaryContainer, tertiaryContainer),
        Triple("onSurface/surface", onSurface, surface),
        Triple("onSurface/surfaceContainerHighest", onSurface, surfaceContainerHighest),
        Triple("onSurfaceVariant/surfaceContainer", onSurfaceVariant, surfaceContainer),
        Triple("onSurfaceVariant/surfaceContainerHigh", onSurfaceVariant, surfaceContainerHigh),
        Triple("primary/surface", primary, surface),
        Triple("primary/surfaceContainer", primary, surfaceContainer),
        Triple("tertiary/surfaceContainer", tertiary, surfaceContainer),
        Triple("error/surfaceContainer", error, surfaceContainer),
    )

    /** Every accent and custom hue, in every palette style and contrast, light, dark and black. */
    @Test fun everyPaletteKeepsReadableText() {
        val hues = AccentColor.entries.map { it.hueShift } + (-180..180 step 15).map { it.toFloat() }
        val worst = ArrayList<String>()
        for (dark in listOf(false, true)) for (black in if (dark) listOf(false, true) else listOf(false)) {
            for (hue in hues) for (style in PaletteStyle.entries) for (level in Contrast.entries) {
                val scheme = builtInScheme(dark, hue).styled(style, dark).let { if (black) it.blackened() else it }.contrasted(level, dark)
                for ((name, text, behind) in scheme.pairs()) {
                    val c = contrast(text, behind)
                    if (c < 4.5f) worst += "%.2f %s dark=%s black=%s hue=%.0f %s %s".format(c, name, dark, black, hue, style, level)
                }
            }
        }
        assertTrue(worst.sorted().take(12).joinToString("\n") + "\n(${worst.size} in all)", worst.isEmpty())
    }

    @Test fun candlelightKeepsReadableText() {
        for (black in listOf(false, true)) for (level in Contrast.entries) {
            for ((name, text, behind) in candleScheme().let { if (black) it.blackened() else it }.contrasted(level, true).pairs()) {
                val c = contrast(text, behind)
                assertTrue("$name black=$black $level: $c", c >= 4.5f)
            }
        }
    }

    @Test fun everyAccentSwatchKeepsReadableText() {
        for (accent in AccentColor.entries) assertTrue(accent.label, contrast(accentSwatch(accent.hueShift), Color.White) >= 4.5f)
    }

    /** Feelings are written in their own colors, which the light theme has to darken. */
    @Test fun feelingsAreReadableInTheLightTheme() {
        for (mood in Mood.entries) for (style in PaletteStyle.entries) {
            val ink = inkOf(moodColor(mood) ?: continue)
            val c = contrast(ink, builtInScheme(false, 0f).styled(style, false).surfaceContainer)
            assertTrue("$mood $style: $c", c >= 4.5f)
        }
    }

    /** The two kinds of squares must stay apart in every color. */
    @Test fun squaresStayApart() {
        for (dark in listOf(false, true)) for (accent in AccentColor.entries) for (style in PaletteStyle.entries) {
            val plain = builtInScheme(dark, accent.hueShift)
            val board = boardOf(plain.styled(style, dark), plain)
            assertTrue("$accent $style dark=$dark", contrast(board.light, board.dark) >= 2.5f)
        }
    }

    @Test fun choicesAreKept() {
        val storage = MemoryStorage()
        LookModel(storage, Dispatchers.Unconfined).change { copy(colors = AppColors.CANDLELIGHT, customHue = 40f) }
        assertEquals(UiPrefs(colors = AppColors.CANDLELIGHT, customHue = 40f), LookModel(storage).prefs)
    }

    /** From a later version, or damaged. */
    @Test fun unknownChoicesFallBack() {
        assertEquals(UiPrefs(reduceMotion = true), LookModel(MemoryStorage("""{"colors":"NEON","reduceMotion":true,"new":1}""")).prefs)
        assertEquals(UiPrefs(), LookModel(MemoryStorage("not json")).prefs)
    }
}
