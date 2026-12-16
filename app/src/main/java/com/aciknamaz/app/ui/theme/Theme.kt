package com.aciknamaz.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalNamazColors = staticCompositionLocalOf { LightNamazColors }

private fun NamazColors.toColorScheme(isDark: Boolean): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = accentContainer,
        onPrimaryContainer = foreground,
        secondary = foreground,
        onSecondary = background,
        secondaryContainer = surfaceVariant,
        onSecondaryContainer = foreground,
        tertiary = accent,
        onTertiary = onAccent,
        background = background,
        onBackground = foreground,
        surface = surface,
        onSurface = foreground,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = mutedForeground,
        outline = outline,
        outlineVariant = outline,
        error = error,
        onError = onError,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerLow = background,
        surfaceContainerHighest = surfaceVariant,
        scrim = Color.Black,
    )
}

@Composable
fun AcikNamazTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkNamazColors else LightNamazColors
    val colorScheme = colors.toColorScheme(darkTheme)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(LocalNamazColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NamazTypography,
            content = content,
        )
    }
}

object NamazTheme {
    val colors: NamazColors
        @Composable get() = LocalNamazColors.current
}
