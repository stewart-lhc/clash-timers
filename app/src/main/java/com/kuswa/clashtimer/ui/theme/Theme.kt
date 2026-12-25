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
    val cardBottomBg: Color = cardBg,
    val watermarkTint: Color = Color.Transparent,
    val goldAccent: Color = if (isDark) ClashGoldBright else ClashGoldInk,
    val emeraldAccent: Color = if (isDark) ClashEmeraldBright else ClashEmeraldInk,
    val crimsonAccent: Color = if (isDark) ClashCrimsonBright else Color(0xFFC22720),
    val blueAccent: Color = if (isDark) ClashRoyalBlueBright else Color(0xFF1D62BD),
    val elixirAccent: Color = if (isDark) ClashElixirBright else Color(0xFF7D24B8),
)

private val LightClashPalette = ClashPalette(
    isDark = false,
    canvasTop = ClashParchmentTop,
    canvasBottom = ClashParchmentBottom,
    cardBg = Color(0xFFFAF8F4),
    cardBottomBg = Color(0xFFF6F3EC),
    cardInnerBg = Color(0xFFEFEDE7),
    cardBorder = Color.Transparent,
    cardLedge = Color.Transparent,
    cardHighlight = Color(0x99FFFFFF),
    slotBg = Color(0xFFEFEDE7),
    slotBorder = Color.Transparent,
    trackBg = Color(0xFFDDD7CC),
    dockTop = ClashDockTopLight,
    dockBottom = ClashDockBottomLight,
    dockRail = Color.Transparent,
    dockInactiveText = Color(0xFFC7C0B8),
    dockActiveText = ClashGoldBright,
    dockTabBg = Color(0xFFE3DED5),
    dockTabBorder = Color.Transparent,
    heroBorder = Color.Transparent,
    heroLedge = Color.Transparent,
    ribbonBg = Color(0xFF564F47),
    ribbonBorder = Color.Transparent,
    textPrimary = ClashTextLight,
    textSecondary = ClashSubtextLight,
    watermarkTint = Color.Transparent,
    goldAccent = ClashGoldInk,
    emeraldAccent = ClashEmeraldInk,
    crimsonAccent = Color(0xFFC22720),
    blueAccent = Color(0xFF1D62BD),
    elixirAccent = Color(0xFF7D24B8),
)

private val DarkClashPalette = ClashPalette(
    isDark = true,
    canvasTop = ClashCitadelTop,
    canvasBottom = ClashCitadelBottom,
    cardBg = Color(0xFF3C3027),
    cardBottomBg = Color(0xFF362B23),
    cardInnerBg = Color(0xFF30261F),
    cardBorder = Color.Transparent,
    cardLedge = Color.Transparent,
    cardHighlight = Color(0x14FFF3DE),
    slotBg = Color(0xFF30261F),
    slotBorder = Color.Transparent,
    trackBg = Color(0xFF241C16),
    dockTop = ClashDockTopDark,
    dockBottom = ClashDockBottomDark,
    dockRail = Color.Transparent,
    dockInactiveText = Color(0xFFB3A99E),
    dockActiveText = ClashGoldBright,
    dockTabBg = Color(0xFF211914),
    dockTabBorder = Color.Transparent,
    heroBorder = Color.Transparent,
    heroLedge = Color.Transparent,
    ribbonBg = Color(0xFF473A30),
    ribbonBorder = Color.Transparent,
    textPrimary = ClashTextDark,
    textSecondary = ClashSubtextDark,
    watermarkTint = Color.Transparent,
    goldAccent = ClashGoldBright,
    emeraldAccent = ClashEmeraldBright,
    crimsonAccent = ClashCrimsonBright,
    blueAccent = Color(0xFF70C2FF),
    elixirAccent = ClashElixirBright,
)

val LocalClashColors = staticCompositionLocalOf { LightClashPalette }

object ClashTheme {
    val colors: ClashPalette
        @Composable
        get() = LocalClashColors.current
}

private val ClashDarkScheme = darkColorScheme(
    primary = ClashGoldBright,
    onPrimary = ClashOakDeep,
    primaryContainer = Color(0xFF4D3B26),
    onPrimaryContainer = ClashGoldBright,
    secondary = ClashEmeraldBright,
    onSecondary = ClashInkDark,
    secondaryContainer = Color(0xFF2C421C),
    onSecondaryContainer = ClashEmeraldBright,
    tertiary = ClashCrimsonBright,
    onTertiary = Color.White,
    background = ClashBackgroundDark,
    onBackground = ClashTextDark,
    surface = ClashCardDark,
    onSurface = ClashTextDark,
    surfaceVariant = Color(0xFF312720),
    onSurfaceVariant = ClashSubtextDark,
    surfaceContainerLowest = Color(0xFF201914),
    surfaceContainerLow = Color(0xFF2A211B),
    surfaceContainer = ClashCardDark,
    surfaceContainerHigh = Color(0xFF45372D),
    surfaceContainerHighest = Color(0xFF524236),
    outline = Color(0xFF5E4E41),
    outlineVariant = Color(0xFF473B31),
)

private val ClashLightScheme = lightColorScheme(
    primary = ClashGoldInk,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6E7C3),
    onPrimaryContainer = Color(0xFF3D2605),
    secondary = ClashEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFF0D1),
    onSecondaryContainer = Color(0xFF1F5407),
    tertiary = ClashCrimson,
    onTertiary = Color.White,
    background = ClashCream,
    onBackground = ClashTextLight,
    surface = ClashCardLight,
    onSurface = ClashTextLight,
    surfaceVariant = ClashSlotLight,
    onSurfaceVariant = ClashSubtextLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF8F4),
    surfaceContainer = Color(0xFFF3EFE8),
    surfaceContainerHigh = Color(0xFFEBE5DA),
    surfaceContainerHighest = Color(0xFFDDD7CC),
    outline = Color(0xFFC2B9AC),
    outlineVariant = Color(0xFFDFD8CD),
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
