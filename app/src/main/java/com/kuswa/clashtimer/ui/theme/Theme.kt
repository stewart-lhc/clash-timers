package com.kuswa.clashtimer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ClashPalette(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val cardBg: Color,
    val cardInnerBg: Color,
    val cardBorder: Color,
    val cardLedge: Color,
    val cardHighlight: Color,
    val slotBg: Color,
    val slotBorder: Color,
    val trackBg: Color,
    val dockTop: Color,
    val dockBottom: Color,
    val dockRail: Color,
    val dockInactiveText: Color,
    val dockActiveText: Color,
    val dockTabBg: Color,
    val dockTabBorder: Color,
    val heroBorder: Color,
    val heroLedge: Color,
    val ribbonBg: Color,
    val ribbonBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
)

private val LightClashPalette = ClashPalette(
    isDark = false,
    canvasTop = ClashParchmentTop,
    canvasBottom = ClashParchmentBottom,
    cardBg = ClashCardLight,
    cardInnerBg = Color(0xFFF3F0E8),
    cardBorder = Color(0xFFE4DFD4),
    cardLedge = Color.Transparent,
    cardHighlight = Color.Transparent,
    slotBg = ClashSlotLight,
    slotBorder = Color(0xFFDDD7C9),
    trackBg = Color(0xFFE3DFD5),
    dockTop = ClashDockTopLight,
    dockBottom = ClashDockBottomLight,
    dockRail = ClashDockBorderLight,
    dockInactiveText = Color(0xFF747E78),
    dockActiveText = ClashGold,
    dockTabBg = Color(0xFFEEEAE0),
    dockTabBorder = Color(0xFFDDD7C9),
    heroBorder = Color(0xFFE4DFD4),
    heroLedge = Color.Transparent,
    ribbonBg = Color.Transparent,
    ribbonBorder = Color.Transparent,
    textPrimary = ClashTextLight,
    textSecondary = ClashSubtextLight,
)

private val DarkClashPalette = ClashPalette(
    isDark = true,
    canvasTop = ClashCitadelTop,
    canvasBottom = ClashCitadelBottom,
    cardBg = ClashCardDark,
    cardInnerBg = Color(0xFF19211D),
    cardBorder = Color(0xFF212A25),
    cardLedge = Color.Transparent,
    cardHighlight = Color.Transparent,
    slotBg = ClashSlotDark,
    slotBorder = Color(0xFF25302A),
    trackBg = Color(0xFF232C27),
    dockTop = ClashDockTopDark,
    dockBottom = ClashDockBottomDark,
    dockRail = ClashDockBorderDark,
    dockInactiveText = Color(0xFF7D8B83),
    dockActiveText = ClashGoldBright,
    dockTabBg = Color(0xFF19211D),
    dockTabBorder = Color(0xFF26312B),
    heroBorder = Color(0xFF242E28),
    heroLedge = Color.Transparent,
    ribbonBg = Color.Transparent,
    ribbonBorder = Color.Transparent,
    textPrimary = ClashTextDark,
    textSecondary = ClashSubtextDark,
)

val LocalClashColors = staticCompositionLocalOf { DarkClashPalette }

object ClashTheme {
    val colors: ClashPalette
        @Composable
        get() = LocalClashColors.current
}

private val ClashDarkScheme = darkColorScheme(
    primary = ClashGoldBright,
    onPrimary = Color(0xFF141914),
    primaryContainer = Color(0xFF28241A),
    onPrimaryContainer = ClashGoldBright,
    secondary = ClashEmeraldBright,
    onSecondary = Color(0xFF141914),
    secondaryContainer = Color(0xFF1B2B1B),
    onSecondaryContainer = ClashEmeraldBright,
    tertiary = ClashCrimsonBright,
    onTertiary = Color.White,
    background = ClashBackgroundDark,
    onBackground = ClashTextDark,
    surface = ClashCardDark,
    onSurface = ClashTextDark,
    surfaceVariant = Color(0xFF1B231F),
    onSurfaceVariant = ClashSubtextDark,
    surfaceContainerLowest = Color(0xFF0B0F0D),
    surfaceContainerLow = Color(0xFF111614),
    surfaceContainer = ClashCardDark,
    surfaceContainerHigh = Color(0xFF19211D),
    surfaceContainerHighest = Color(0xFF212B25),
    outline = Color(0xFF2E3B34),
    outlineVariant = Color(0xFF212A25),
)

private val ClashLightScheme = lightColorScheme(
    primary = ClashGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3EAD7),
    onPrimaryContainer = Color(0xFF47330C),
    secondary = ClashEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2F0DA),
    onSecondaryContainer = Color(0xFF203D14),
    tertiary = ClashCrimson,
    onTertiary = Color.White,
    background = ClashCream,
    onBackground = ClashTextLight,
    surface = ClashCardLight,
    onSurface = ClashTextLight,
    surfaceVariant = ClashSlotLight,
    onSurfaceVariant = ClashSubtextLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF8F3),
    surfaceContainer = Color(0xFFF3F0E8),
    surfaceContainerHigh = Color(0xFFEEEAE0),
    surfaceContainerHighest = Color(0xFFE4DFD4),
    outline = Color(0xFFC9C2B3),
    outlineVariant = Color(0xFFE4DFD4),
)

@Composable
fun ClashTimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkClashPalette else LightClashPalette
    CompositionLocalProvider(LocalClashColors provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) ClashDarkScheme else ClashLightScheme,
            typography = Typography,
            content = content,
        )
    }
}
