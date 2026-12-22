package com.example.ui.theme

import android.app.Activity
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

private val JejakDarkColorScheme = darkColorScheme(
    primary = DarkTerracotta,
    onPrimary = DarkOnTerracotta,
    primaryContainer = DarkTerracottaContainer,
    onPrimaryContainer = DarkInk,
    secondary = DarkSage,
    onSecondary = DarkOnSage,
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = DarkInk,
    tertiary = DarkBrass,
    onTertiary = DarkBg,
    tertiaryContainer = DarkBrassContainer,
    onTertiaryContainer = DarkInk,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkBg,
    onSurface = DarkInk,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkHairline,
    outlineVariant = DarkHairline,
    error = DarkDanger,
    onError = DarkBg,
    errorContainer = DarkDangerContainer,
    onErrorContainer = DarkInk,
)

private val JejakLightColorScheme = lightColorScheme(
    primary = LightTerracotta,
    onPrimary = LightOnTerracotta,
    primaryContainer = LightTerracottaContainer,
    onPrimaryContainer = LightInk,
    secondary = LightSage,
    onSecondary = LightOnSage,
    secondaryContainer = LightSageContainer,
    onSecondaryContainer = LightInk,
    tertiary = LightBrass,
    onTertiary = LightBg,
    tertiaryContainer = LightBrassContainer,
    onTertiaryContainer = LightInk,
    background = LightBg,
    onBackground = LightInk,
    surface = LightBg,
    onSurface = LightInk,
    surfaceVariant = LightSurface,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = LightBg,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightHairline,
    outlineVariant = LightHairline,
    error = LightDanger,
    onError = LightBg,
    errorContainer = LightDangerContainer,
    onErrorContainer = LightInk,
)

private val JejakShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val LocalJejakColors = staticCompositionLocalOf { LightJejakExtended }

object JejakThemeTokens {
    val colors: JejakExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalJejakColors.current
}

@Composable
fun JejakTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) JejakDarkColorScheme else JejakLightColorScheme
    val extendedColors = if (darkTheme) DarkJejakExtended else LightJejakExtended

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(activity.window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalJejakColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JejakTypography,
            shapes = JejakShapes,
            content = content,
        )
    }
}
