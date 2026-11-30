package com.kuswa.clashtimer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ClashDarkScheme = darkColorScheme(
    primary = ClashGoldBright,
    onPrimary = ClashOakDeep,
    primaryContainer = ClashOak,
    onPrimaryContainer = ClashGoldBright,
    secondary = ClashEmeraldBright,
    onSecondary = ClashOakDeep,
    secondaryContainer = Color(0xFF254516),
    onSecondaryContainer = ClashEmeraldBright,
    tertiary = ClashCrimson,
    background = ClashBackgroundDark,
    onBackground = ClashTextDark,
    surface = ClashCardDark,
    onSurface = ClashTextDark,
    surfaceVariant = Color(0xFF33251B),
    onSurfaceVariant = ClashSubtextDark,
    outlineVariant = Color(0xFF4B3728),
)

private val ClashLightScheme = lightColorScheme(
    primary = ClashGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFECC2),
    onPrimaryContainer = ClashOakDeep,
    secondary = ClashEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F3D6),
    onSecondaryContainer = Color(0xFF1B3A0B),
    tertiary = ClashCrimson,
    background = ClashCream,
    onBackground = ClashTextLight,
    surface = ClashCardLight,
    onSurface = ClashTextLight,
    surfaceVariant = Color(0xFFF1E5D4),
    onSurfaceVariant = ClashSubtextLight,
    outlineVariant = Color(0xFFE0D0BA),
)

@Composable
fun ClashTimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ClashDarkScheme else ClashLightScheme,
        typography = Typography,
        content = content,
    )
}
