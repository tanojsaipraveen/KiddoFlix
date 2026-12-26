package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.preferences.ThemeMode

private val KiddoFlixLightColorScheme = lightColorScheme(
    primary = SoftBlue,
    onPrimary = PureWhite,
    primaryContainer = SoftBlueLight,
    onPrimaryContainer = SoftBlueDark,
    secondary = WarmYellow,
    onSecondary = DarkNavy,
    secondaryContainer = WarmYellowLight,
    onSecondaryContainer = WarmYellowDark,
    tertiary = CoralAccent,
    onTertiary = PureWhite,
    tertiaryContainer = CoralLight,
    onTertiaryContainer = CoralDark,
    background = WarmOffWhite,
    onBackground = DarkNavy,
    surface = PureWhite,
    onSurface = DarkNavy,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedNavy,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = WarmOffWhite,
    surfaceContainer = WarmSurfaceVariant,
    surfaceContainerHigh = WarmSurfaceHigh,
    surfaceContainerHighest = WarmSurfaceHighest,
    outline = SubtleOutline,
    outlineVariant = SubtleOutline,
    error = CoralDark,
    onError = PureWhite,
    errorContainer = CoralLight,
    onErrorContainer = CoralDark
)

private val KiddoFlixDarkColorScheme = darkColorScheme(
    primary = SoftBlueOnDark,
    onPrimary = OnSoftBlueDark,
    primaryContainer = SoftBlueContainerDark,
    onPrimaryContainer = SoftBlueContentDark,
    secondary = WarmYellowOnDark,
    onSecondary = DarkNavy,
    secondaryContainer = WarmYellowContainerDark,
    onSecondaryContainer = WarmYellowContentDark,
    tertiary = CoralOnDark,
    onTertiary = OnCoralDark,
    tertiaryContainer = CoralContainerDark,
    onTertiaryContainer = CoralContentDark,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = CoralOnDark,
    onError = OnCoralDark,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralContentDark
)

val KiddoFlixShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Exposes whether KiddoFlix is currently rendering in dark mode (respecting user preference). */
val LocalKiddoDarkTheme = staticCompositionLocalOf { false }

val isKiddoDarkTheme: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalKiddoDarkTheme.current

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}

/**
 * Dynamically keeps status bar and navigation bar icons/text readable on every screen:
 * dark icons on warm off-white / yellow screens, light icons on dark mode, player, and bedtime screens.
 */
@Composable
fun AdaptiveSystemBars(darkBackground: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkBackground
            controller.isAppearanceLightNavigationBars = !darkBackground
        }
    }
}

@Composable
fun KiddoFlixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KiddoFlixDarkColorScheme else KiddoFlixLightColorScheme
    CompositionLocalProvider(LocalKiddoDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = KiddoFlixShapes,
            content = content
        )
    }
}
