package com.emotionalchess.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emotionalchess.engine.Mode
import com.emotionalchess.engine.Mood

// Candlelight, the dark theme the game came with: it lives next to a real board, often in the evening.
private val CandleColors = darkColorScheme(
    primary = Color(0xFFFF7096),
    onPrimary = Color(0xFF3E0618),
    primaryContainer = Color(0xFF5E1B35),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = Color(0xFFC9B0FF),
    onSecondary = Color(0xFF2B1755),
    secondaryContainer = Color(0xFF3B2D57),
    onSecondaryContainer = Color(0xFFEADDFF),
    tertiary = Color(0xFFFFC66E),
    onTertiary = Color(0xFF432C00),
    tertiaryContainer = Color(0xFF5A4110),
    onTertiaryContainer = Color(0xFFFFDDB0),
    error = Color(0xFFFF5D62),
    errorContainer = Color(0xFF6B1A20),
    onErrorContainer = Color(0xFFFFDAD8),
    background = Color(0xFF110C17),
    onBackground = Color(0xFFEDE5F4),
    surface = Color(0xFF17111F),
    onSurface = Color(0xFFEDE5F4),
    surfaceVariant = Color(0xFF2C2238),
    onSurfaceVariant = Color(0xFFB9ACC9),
    surfaceContainerLowest = Color(0xFF0D0912),
    surfaceContainerLow = Color(0xFF1A1323),
    surfaceContainer = Color(0xFF211929),
    surfaceContainerHigh = Color(0xFF2A2134),
    surfaceContainerHighest = Color(0xFF342A40),
    outline = Color(0xFF6A5C7C),
    outlineVariant = Color(0xFF3E3350),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3A5BA9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDAE2FF),
    onPrimaryContainer = Color(0xFF001946),
    secondary = Color(0xFF575E71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE2F9),
    onSecondaryContainer = Color(0xFF141B2C),
    tertiary = Color(0xFF8B5000),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCBE),
    onTertiaryContainer = Color(0xFF2C1600),
    background = Color(0xFFFAF8FF),
    surface = Color(0xFFFAF8FF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB1C5FF),
    onPrimary = Color(0xFF002C70),
    primaryContainer = Color(0xFF1D438F),
    onPrimaryContainer = Color(0xFFDAE2FF),
    secondary = Color(0xFFBFC6DC),
    onSecondary = Color(0xFF293041),
    secondaryContainer = Color(0xFF3F4759),
    onSecondaryContainer = Color(0xFFDBE2F9),
    tertiary = Color(0xFFFFB870),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF6A3B00),
    onTertiaryContainer = Color(0xFFFFDCBE),
    background = Color(0xFF121318),
    surface = Color(0xFF121318),
)

private fun typography(display: FontFamily) = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = display),
        displayMedium = t.displayMedium.copy(fontFamily = display),
        displaySmall = t.displaySmall.copy(fontFamily = display),
        headlineLarge = t.headlineLarge.copy(fontFamily = display),
        headlineMedium = t.headlineMedium.copy(fontFamily = display),
        headlineSmall = t.headlineSmall.copy(fontFamily = display),
        titleLarge = t.titleLarge.copy(fontFamily = display, fontSize = 24.sp),
    )
}

/** The app's theme as set in Settings. */
@Composable
fun EmotionalChessTheme(prefs: UiPrefs = UiPrefs(), content: @Composable () -> Unit) {
    val candle = prefs.colors == AppColors.CANDLELIGHT
    val dark = candle || when (prefs.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val wallpaper = if (prefs.dynamicColor && !candle) wallpaperScheme(dark) else null
    val scheme = remember(wallpaper, dark, candle, prefs.pureBlack, prefs.accentHue, prefs.palette, prefs.contrast) {
        val base = if (candle) candleScheme() else (wallpaper ?: builtInScheme(dark, prefs.accentHue)).styled(prefs.palette, dark)
        base.let { if (dark && prefs.pureBlack) it.blackened() else it }.contrasted(prefs.contrast, dark)
    }
    val board = remember(scheme, wallpaper, candle, prefs.accentHue) {
        if (candle) CandleBoard else boardOf(scheme, wallpaper ?: builtInScheme(dark, prefs.accentHue))
    }
    val backdrop = remember(scheme, candle, prefs.pureBlack) {
        when {
            dark && prefs.pureBlack -> SolidColor(Color.Black)
            candle -> Brush.verticalGradient(listOf(Color(0xFF241631), Color(0xFF140E1B), Color(0xFF0D0912)))
            else -> Brush.verticalGradient(listOf(lerp(scheme.background, scheme.primaryContainer, 0.4f), scheme.background))
        }
    }
    val display = displayFontFamily()
    val type = remember(display) { typography(display) }
    val motion = remember(prefs.motion, prefs.motionSpeed, prefs.reduceMotion) { Motion(prefs.motion == MotionStyle.BOUNCY, prefs.motionSpeed.factor, !prefs.reduceMotion) }
    CompositionLocalProvider(
        LocalCorners provides prefs.corners.factor, LocalDark provides dark, LocalMotion provides motion,
        LocalBoardColors provides board, LocalBackdrop provides backdrop,
    ) {
        val colors = animateColorScheme(scheme, motion)
        MaterialTheme(colorScheme = colors, typography = type, shapes = remember(prefs.corners) { scaledShapes(prefs.corners.factor) }) {
            // Screens draw on a transparent backdrop, so set the default text colour explicitly.
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}

/** The app's own colors, turned to an accent, for where there is no wallpaper to take them from, as in a browser. */
fun builtInScheme(dark: Boolean, accentHue: Float): ColorScheme = (if (dark) DarkColors else LightColors).rotateHue(accentHue)

fun candleScheme(): ColorScheme = CandleColors

/** The primary color of the built-in palette turned by [hueShift], for color swatches. */
fun accentSwatch(hueShift: Float): Color = LightColors.primary.tuned(hueShift, 1.7f)

/** Whether the dark theme is on, whoever chose it. */
val LocalDark = staticCompositionLocalOf { true }

/** Behind every screen: a faint glow from above. */
val LocalBackdrop = staticCompositionLocalOf<Brush> { SolidColor(Color.Black) }

/** The squares, and what is drawn on them for the move in hand. */
@Immutable
data class BoardColors(
    val light: Color,
    val dark: Color,
    val lastMoveLight: Color,
    val lastMoveDark: Color,
    val selected: Color,
    /** The arrow of a hint, and the glow of a piece that can be healed. */
    val hint: Color,
)

private val CandleBoard = BoardColors(
    light = Color(0xFFEADCC8), dark = Color(0xFF9479B0), lastMoveLight = Color(0xFFF6E7A8), lastMoveDark = Color(0xFFC59BC4),
    selected = Color(0xFFFF7096), hint = Color(0xFFFFC66E),
)

/**
 * A board in the colors of [scheme], as bright as the candle-lit one, so both sides' pieces stand out as well on it in the
 * light theme as in the dark one. The last move is always yellow. The selected square is a third of the color wheel away
 * from the board, and it and the hint come from [plain], the scheme before its palette style, so neither gets lost on a
 * board of one color.
 */
fun boardOf(scheme: ColorScheme, plain: ColorScheme): BoardColors {
    // The deeper of the two has the more color: in the dark theme, primary is nearly white.
    fun ColorScheme.deep() = if (primary.luminance() < primaryContainer.luminance()) primary else primaryContainer
    val base = scheme.deep().tuned(vividness = 0.7f)
    return BoardColors(
        light = base.atLuminance(CandleBoard.light.luminance()),
        dark = base.atLuminance(CandleBoard.dark.luminance()),
        lastMoveLight = Color(0xFFF6E7A8), lastMoveDark = Color(0xFFD0B658),
        selected = plain.deep().tuned(120f, vividness = 1.5f).atLuminance(CandleBoard.selected.luminance()),
        hint = plain.tertiary.tuned(vividness = 2f).atLuminance(0.3f),
    )
}

val LocalBoardColors = staticCompositionLocalOf { CandleBoard }

/** Material's corner sizes, scaled. */
private fun scaledShapes(factor: Float): Shapes {
    fun r(size: Int) = RoundedCornerShape((size * factor).dp)
    return Shapes(extraSmall = r(4), small = r(8), medium = r(12), large = r(16), extraLarge = r(28))
}

/** Fixed mood colours so the glows read the same everywhere. */
fun moodColor(mood: Mood): Color? = when (mood) {
    Mood.CALM -> null
    Mood.UNAFFECTED -> Color(0xFF4CD58A)
    Mood.GUILTY -> Color(0xFFFF8A3D)
    Mood.DEVASTATED -> Color(0xFF4DA3FF)
    Mood.PSYCHOPATH -> Color(0xFFC04DFF)
    Mood.INFECTED -> Color(0xFF9BD53A)
    Mood.IMMUNE -> Color(0xFF3CCFCF)
}

/** [moodColor] for text: darker in the light theme, where the glows' own colors are too pale to read. */
@Composable
@ReadOnlyComposable
fun moodInk(mood: Mood): Color? = moodColor(mood)?.let { if (LocalDark.current) it else inkOf(it) }

internal fun inkOf(color: Color): Color = if (color.luminance() > 0.1f) color.atLuminance(0.1f) else color

fun moodEmoji(mood: Mood, mode: Mode): String = when (mood) {
    Mood.CALM -> if (mode == Mode.EMOTIONAL) "😇" else "🙂"
    Mood.UNAFFECTED -> "😌"
    Mood.GUILTY -> if (mode == Mode.EMOTIONAL) "😰" else "😔"
    Mood.DEVASTATED -> "😭"
    Mood.PSYCHOPATH -> "😈"
    Mood.INFECTED -> "🤢"
    Mood.IMMUNE -> "💪"
}

/** Theme changes fade between colours instead of snapping. */
@Composable
private fun animateColorScheme(target: ColorScheme, motion: Motion): ColorScheme {
    val spec = tween<Color>(motion.ms(400))
    @Composable
    fun a(c: Color) = animateColorAsState(c, spec, label = "scheme").value
    return target.copy(
        primary = a(target.primary),
        onPrimary = a(target.onPrimary),
        primaryContainer = a(target.primaryContainer),
        onPrimaryContainer = a(target.onPrimaryContainer),
        secondary = a(target.secondary),
        onSecondary = a(target.onSecondary),
        secondaryContainer = a(target.secondaryContainer),
        onSecondaryContainer = a(target.onSecondaryContainer),
        tertiary = a(target.tertiary),
        onTertiary = a(target.onTertiary),
        tertiaryContainer = a(target.tertiaryContainer),
        onTertiaryContainer = a(target.onTertiaryContainer),
        background = a(target.background),
        onBackground = a(target.onBackground),
        surface = a(target.surface),
        onSurface = a(target.onSurface),
        surfaceVariant = a(target.surfaceVariant),
        onSurfaceVariant = a(target.onSurfaceVariant),
        outline = a(target.outline),
        outlineVariant = a(target.outlineVariant),
        surfaceContainerLowest = a(target.surfaceContainerLowest),
        surfaceContainerLow = a(target.surfaceContainerLow),
        surfaceContainer = a(target.surfaceContainer),
        surfaceContainerHigh = a(target.surfaceContainerHigh),
        surfaceContainerHighest = a(target.surfaceContainerHighest),
        error = a(target.error),
        errorContainer = a(target.errorContainer),
        onErrorContainer = a(target.onErrorContainer),
    )
}
