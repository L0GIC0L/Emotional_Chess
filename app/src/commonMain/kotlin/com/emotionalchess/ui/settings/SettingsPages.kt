package com.emotionalchess.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.emotionalchess.ui.AccentColor
import com.emotionalchess.ui.AppColors
import com.emotionalchess.ui.AppIcons
import com.emotionalchess.ui.Contrast
import com.emotionalchess.ui.Corners
import com.emotionalchess.ui.MotionSpeed
import com.emotionalchess.ui.MotionStyle
import com.emotionalchess.ui.PaletteStyle
import com.emotionalchess.ui.ThemeMode
import com.emotionalchess.ui.UiPrefs
import com.emotionalchess.ui.hasWallpaperColors

/** One setting. The search looks through [title] and [words]. */
internal class SettingRow(val title: String, val words: String, val content: @Composable () -> Unit)

internal class SettingGroup(val title: String?, val rows: List<SettingRow>)

/**
 * One page of Settings: groups of rows, under a [preview] that shows what they do. [turn] is how far
 * round the color wheel the page's colors are from the theme's own.
 */
internal class SettingPage(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val turn: Float,
    val preview: (@Composable () -> Unit)? = null,
    val groups: List<SettingGroup>,
)

/** What the rows ask of the screen they are on. */
internal class SettingsActions(
    val change: (UiPrefs.() -> UiPrefs) -> Unit = {},
    val reset: () -> Unit = {},
    val about: () -> Unit = {},
)

private class Rows(private val act: SettingsActions) {
    val list = mutableListOf<SettingRow>()

    fun row(title: String, words: String = "", content: @Composable () -> Unit) {
        list += SettingRow(title, words, content)
    }

    fun switch(title: String, subtitle: String?, icon: ImageVector, on: Boolean, enabled: Boolean = true, set: UiPrefs.(Boolean) -> UiPrefs) =
        row(title, subtitle.orEmpty()) { SwitchRow(title, subtitle, icon, on, enabled) { v -> act.change { set(v) } } }

    fun <T> choice(
        title: String, icon: ImageVector, options: List<T>, current: T, label: (T) -> String,
        subtitle: String? = null, icons: List<ImageVector>? = null, enabled: Boolean = true, set: UiPrefs.(T) -> UiPrefs,
    ) = row(title, subtitle.orEmpty() + " " + options.joinToString(" ", transform = label)) {
        ChoiceRow(title, subtitle, icon, options.map(label), options.indexOf(current), icons, enabled) { i -> act.change { set(options[i]) } }
    }

    fun action(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) = row(title, subtitle.orEmpty()) { ActionRow(title, subtitle, icon, onClick) }
}

/** Every page with the current values, built again whenever one of them changes. */
internal fun settingsPages(p: UiPrefs, act: SettingsActions): List<SettingPage> {
    fun group(title: String? = null, build: Rows.() -> Unit) = SettingGroup(title, Rows(act).apply(build).list)
    // Only Android 12 and later have wallpaper colors.
    val materialYou = p.colors == AppColors.MATERIAL_YOU
    val hasWallpaper = hasWallpaperColors
    return listOf(
        SettingPage(
            "look", "Look", "Theme, colors, contrast and corners", AppIcons.Palette, 112f, { LookPreview() },
            listOf(
                group("Color") {
                    choice("Theme", AppIcons.Brightness, ThemeMode.entries, p.theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) }, if (materialYou) null else "Candlelight is always dark", enabled = materialYou,
                        icons = listOf(AppIcons.Brightness, AppIcons.LightMode, AppIcons.DarkMode)) { copy(theme = it) }
                    choice("Colors", AppIcons.AutoAwesome, AppColors.entries, p.colors, AppColors::label, "The app and the board in one set of colors, or the dark violet and rose of an evening game") { copy(colors = it) }
                    if (hasWallpaper) switch("Dynamic color", "Colors from your wallpaper", AppIcons.Wallpaper, p.dynamicColor, enabled = materialYou) { copy(dynamicColor = it) }
                    row("Accent color", AccentColor.entries.joinToString(" ") { it.label } + " hue") {
                        AccentRow(p.accent, p.customHue, blocked = when { !materialYou -> "Choose Material You to pick one"; p.dynamicColor && hasWallpaper -> "Turn off Dynamic color to choose one"; else -> null },
                            onPick = { a -> act.change { copy(accent = a) } }, onHue = { h -> act.change { copy(customHue = h) } })
                    }
                    choice("Palette", AppIcons.ColorLens, PaletteStyle.entries, p.palette, PaletteStyle::label, "How colorful everything is", enabled = materialYou) { copy(palette = it) }
                    choice("Contrast", AppIcons.Contrast, Contrast.entries, p.contrast, Contrast::label) { copy(contrast = it) }
                    switch("Pure black", "Black background in the dark theme and in Candlelight", AppIcons.InvertColors, p.pureBlack) { copy(pureBlack = it) }
                },
                group("Shapes") { choice("Corners", AppIcons.RoundedCorner, Corners.entries, p.corners, Corners::label) { copy(corners = it) } },
            ),
        ),
        SettingPage(
            "motion", "Motion", "Springs, their speed, and less of it all", AppIcons.Animation, 45f, { MotionPreview(p) },
            listOf(
                group {
                    choice("Movement", AppIcons.Gesture, MotionStyle.entries, p.motion, MotionStyle::label, "Springs that overshoot, or glide to a stop") { copy(motion = it) }
                    choice("Speed", AppIcons.Speed, MotionSpeed.entries, p.motionSpeed, MotionSpeed::label) { copy(motionSpeed = it) }
                    switch("Reduce motion", "Turns off everything that moves only for its looks", AppIcons.Animation, p.reduceMotion) { copy(reduceMotion = it) }
                },
            ),
        ),
        SettingPage(
            "about", "About and reset", "The source code, or start afresh", Icons.Default.Info, 20f,
            groups = listOf(
                group {
                    action("About Emotional Chess", "What it is and where it comes from", Icons.Default.Info, act.about)
                    action("Reset settings", "Everything in Settings back to its default. Your game stays.", AppIcons.Reset, act.reset)
                },
            ),
        ),
    )
}
