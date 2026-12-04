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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.model.ThemePreference

@Immutable
data class MonochromePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val divider: Color,
    val disabled: Color,
)

val LocalMonochromePalette = staticCompositionLocalOf {
    MonochromePalette(
        isDark = true,
        background = DarkBackground,
        surface = DarkSurface,
        elevatedSurface = DarkElevatedSurface,
        primaryText = DarkPrimaryText,
        secondaryText = DarkSecondaryText,
        divider = DarkDivider,
        disabled = DarkDisabled,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryText,
    onPrimary = DarkBackground,
    primaryContainer = DarkElevatedSurface,
    onPrimaryContainer = DarkPrimaryText,
    secondary = DarkSecondaryText,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurface,
    onSecondaryContainer = DarkPrimaryText,
    tertiary = DarkSecondaryText,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkPrimaryText,
    surface = DarkSurface,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkElevatedSurface,
    onSurfaceVariant = DarkSecondaryText,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkElevatedSurface,
    surfaceContainerHighest = DarkElevatedSurface,
    outline = DarkDivider,
    outlineVariant = DarkDivider,
    error = DarkPrimaryText,
    onError = DarkBackground,
    errorContainer = DarkElevatedSurface,
    onErrorContainer = DarkPrimaryText,
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryText,
    onPrimary = LightBackground,
    primaryContainer = LightElevatedSurface,
    onPrimaryContainer = LightPrimaryText,
    secondary = LightSecondaryText,
    onSecondary = LightBackground,
    secondaryContainer = LightSurface,
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightSecondaryText,
    onTertiary = LightBackground,
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightSurface,
    onSurface = LightPrimaryText,
    surfaceVariant = LightElevatedSurface,
    onSurfaceVariant = LightSecondaryText,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightElevatedSurface,
    surfaceContainerHighest = LightElevatedSurface,
    outline = LightDivider,
    outlineVariant = LightDivider,
    error = LightPrimaryText,
    onError = LightBackground,
    errorContainer = LightElevatedSurface,
    onErrorContainer = LightPrimaryText,
)

private val MonochromeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun InvisibleLockerTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val palette = if (useDark) {
        MonochromePalette(
            isDark = true,
            background = DarkBackground,
            surface = DarkSurface,
            elevatedSurface = DarkElevatedSurface,
            primaryText = DarkPrimaryText,
            secondaryText = DarkSecondaryText,
            divider = DarkDivider,
            disabled = DarkDisabled,
        )
    } else {
        MonochromePalette(
            isDark = false,
            background = LightBackground,
            surface = LightSurface,
            elevatedSurface = LightElevatedSurface,
            primaryText = LightPrimaryText,
            secondaryText = LightSecondaryText,
            divider = LightDivider,
            disabled = LightDisabled,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalMonochromePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = MonochromeShapes,
            content = content,
        )
    }
}
