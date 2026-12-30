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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealDeep,
    secondary = LimeAccent,
    onSecondary = LimeDarkInk,
    secondaryContainer = LimeSoft,
    onSecondaryContainer = LimeDarkInk,
    tertiary = CoralAccent,
    onTertiary = Color.White,
    tertiaryContainer = CoralSoft,
    onTertiaryContainer = CoralDark,
    background = BackgroundCream,
    onBackground = InkDark,
    surface = SurfaceWhite,
    onSurface = InkDark,
    surfaceVariant = SoftWash,
    onSurfaceVariant = InkMuted,
    outline = LineSubtle,
    outlineVariant = TealBorder,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SoftWash,
    surfaceContainer = TealSoft,
    surfaceContainerHigh = Color(0xFFE3F0EC),
    surfaceContainerHighest = Color(0xFFD8E8E3),
)

private val DarkColorScheme = darkColorScheme(
    primary = TealLightForDark,
    onPrimary = TealDeep,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = Color(0xFFBDF5EF),
    secondary = LimeAccent,
    onSecondary = LimeDarkInk,
    secondaryContainer = Color(0xFF3E4900),
    onSecondaryContainer = LimeAccent,
    tertiary = CoralLightForDark,
    onTertiary = Color(0xFF471608),
    tertiaryContainer = Color(0xFF5D2415),
    onTertiaryContainer = Color(0xFFFFDBD1),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    outlineVariant = Color(0xFF2D5552),
    surfaceContainerLowest = Color(0xFF070F0F),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF1F3836),
    surfaceContainerHighest = Color(0xFF284644),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BadmintonLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
