package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.ThemePreference

private val PinkoraLightColorScheme = lightColorScheme(
    primary = PinkoraPrimary,
    onPrimary = PinkoraWhite,
    primaryContainer = PinkoraLightSurface,
    onPrimaryContainer = PinkoraDeep,
    secondary = PinkoraDeep,
    onSecondary = PinkoraWhite,
    secondaryContainer = PinkoraLightSurface,
    onSecondaryContainer = PinkoraTextPrimary,
    tertiary = PinkoraSuccess,
    onTertiary = PinkoraWhite,
    background = PinkoraSoftBackground,
    onBackground = PinkoraTextPrimary,
    surface = PinkoraWhite,
    onSurface = PinkoraTextPrimary,
    surfaceVariant = PinkoraLightSurface,
    onSurfaceVariant = PinkoraTextSecondary,
    outline = PinkoraOutlineLight,
    outlineVariant = PinkoraLightSurface,
    error = PinkoraError,
    onError = PinkoraWhite
)

private val PinkoraDarkColorScheme = darkColorScheme(
    primary = PinkoraDarkPrimary,
    onPrimary = PinkoraDarkOnPrimary,
    primaryContainer = PinkoraDarkSurfaceVariant,
    onPrimaryContainer = PinkoraLightSurface,
    secondary = PinkoraPrimary,
    onSecondary = PinkoraWhite,
    secondaryContainer = PinkoraDarkSurfaceVariant,
    onSecondaryContainer = PinkoraDarkTextPrimary,
    tertiary = PinkoraSuccess,
    onTertiary = PinkoraWhite,
    background = PinkoraDarkBackground,
    onBackground = PinkoraDarkTextPrimary,
    surface = PinkoraDarkSurface,
    onSurface = PinkoraDarkTextPrimary,
    surfaceVariant = PinkoraDarkSurfaceVariant,
    onSurfaceVariant = PinkoraDarkTextSecondary,
    outline = PinkoraDarkOutline,
    outlineVariant = PinkoraDarkSurfaceVariant,
    error = PinkoraError,
    onError = PinkoraWhite
)

val PinkoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PinkoraTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) PinkoraDarkColorScheme else PinkoraLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDarkTheme
                isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PinkoraTypography,
        shapes = PinkoraShapes,
        content = content
    )
}
