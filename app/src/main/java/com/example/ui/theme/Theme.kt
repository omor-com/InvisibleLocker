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
    val primaryAccent: Color = IndigoPrimaryDark,
    val secondaryAccent: Color = CyanAccentDark,
    val successAccent: Color = EmeraldSuccessDark,
    val warningAccent: Color = AmberWarningDark,
    val dangerAccent: Color = RoseDangerDark,
    val supportAccent: Color = VioletSupportDark,
    val onAccent: Color = Color.White,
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
        primaryAccent = IndigoPrimaryDark,
        secondaryAccent = CyanAccentDark,
        successAccent = EmeraldSuccessDark,
        warningAccent = AmberWarningDark,
        dangerAccent = RoseDangerDark,
        supportAccent = VioletSupportDark,
        onAccent = Color.White,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = DarkElevatedSurface,
    onPrimaryContainer = DarkPrimaryText,
    secondary = CyanAccentDark,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = DarkSurface,
    onSecondaryContainer = DarkPrimaryText,
    tertiary = VioletSupportDark,
    onTertiary = Color.White,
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
    error = RoseDangerDark,
    onError = Color.White,
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFFE4E6),
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = LightElevatedSurface,
    onPrimaryContainer = LightPrimaryText,
    secondary = CyanAccent,
    onSecondary = Color.White,
    secondaryContainer = LightSurface,
    onSecondaryContainer = LightPrimaryText,
    tertiary = VioletSupport,
    onTertiary = Color.White,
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
    error = RoseDanger,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337),
)

private val LockerShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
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
            primaryAccent = IndigoPrimaryDark,
            secondaryAccent = CyanAccentDark,
            successAccent = EmeraldSuccessDark,
            warningAccent = AmberWarningDark,
            dangerAccent = RoseDangerDark,
            supportAccent = VioletSupportDark,
            onAccent = Color.White,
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
            primaryAccent = IndigoPrimary,
            secondaryAccent = CyanAccent,
            successAccent = EmeraldSuccess,
            warningAccent = AmberWarning,
            dangerAccent = RoseDanger,
            supportAccent = VioletSupport,
            onAccent = Color.White,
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
            shapes = LockerShapes,
            content = content,
        )
    }
}
