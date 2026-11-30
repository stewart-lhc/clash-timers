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
    primaryContainer = Color(0xFF4B351D),
    onPrimaryContainer = ClashGoldBright,
    secondary = ClashEmeraldBright,
    onSecondary = ClashOakDeep,
    secondaryContainer = Color(0xFF234216),
    onSecondaryContainer = ClashEmeraldBright,
    tertiary = ClashCrimson,
    onTertiary = Color.White,
    background = ClashBackgroundDark,
    onBackground = ClashTextDark,
    surface = ClashCardDark,
    onSurface = ClashTextDark,
    surfaceVariant = Color(0xFF2E2219),
    onSurfaceVariant = ClashSubtextDark,
    outlineVariant = Color(0xFF3E2E22),
)

private val ClashLightScheme = lightColorScheme(
    primary = ClashGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDC4),
    onPrimaryContainer = ClashOakDeep,
    secondary = ClashEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1F3D7),
    onSecondaryContainer = Color(0xFF1B3A0B),
    tertiary = ClashCrimson,
    onTertiary = Color.White,
    background = ClashCream,
    onBackground = ClashTextLight,
    surface = ClashCardLight,
    onSurface = ClashTextLight,
    surfaceVariant = Color(0xFFEFE4D3),
    onSurfaceVariant = ClashSubtextLight,
    outlineVariant = Color(0xFFE3D5C2),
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
