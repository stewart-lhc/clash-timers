package com.kuswa.clashtimer.ui

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.ui.theme.ClashBodyFont
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashDisplayFont
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashGoldDeep
import com.kuswa.clashtimer.ui.theme.ClashInkDark
import com.kuswa.clashtimer.ui.theme.ClashPalette
import com.kuswa.clashtimer.ui.theme.ClashTheme

enum class ClashButtonTone { GOLD, EMERALD, ROYAL_BLUE, OAK, CRIMSON }

enum class ClashIconButtonStyle { TONAL, ACCENT, GHOST, FILLED, DANGER }

private data class ButtonCraftPalette(
    val top: Color,
    val bottom: Color,
    val text: Color,
    val textShadow: Color?,
)

private fun resolveButtonPalette(tone: ClashButtonTone, palette: ClashPalette): ButtonCraftPalette = when (tone) {
    ClashButtonTone.EMERALD -> ButtonCraftPalette(
        top = Color(0xFF75CC29),
        bottom = Color(0xFF4CA114),
        text = Color.White,
        textShadow = Color(0x44102804),
    )
    ClashButtonTone.GOLD -> ButtonCraftPalette(
        top = Color(0xFFF5C136),
        bottom = Color(0xFFD99212),
        text = Color(0xFF231507),
        textShadow = null,
    )
    ClashButtonTone.ROYAL_BLUE -> ButtonCraftPalette(
        top = Color(0xFF3A8FF2),
        bottom = Color(0xFF1F60C4),
        text = Color.White,
        textShadow = Color(0x44091E45),
    )
    ClashButtonTone.CRIMSON -> ButtonCraftPalette(
        top = Color(0xFFE3473D),
        bottom = Color(0xFFB5231C),
        text = Color.White,
        textShadow = Color(0x44330805),
    )
    ClashButtonTone.OAK -> if (palette.isDark) {
        ButtonCraftPalette(
            top = Color(0xFF4D3F34),
            bottom = Color(0xFF41352B),
            text = Color(0xFFF6F1E9),
            textShadow = null,
        )
    } else {
        ButtonCraftPalette(
            top = Color(0xFFEDE9E1),
            bottom = Color(0xFFE4DFD5),
            text = Color(0xFF262320),
            textShadow = null,
        )
    }
}

private fun isLatinOrNumeric(text: String): Boolean {
    if (text.isEmpty()) return false
    for (ch in text) {
        if (ch.code > 0x024F && ch != '·' && ch != '•' && ch != '×' && ch != '★' && ch != '→') {
            return false
        }
    }
    return true
}

/**
 * Physics-based spring tokens for smooth 60/120fps interactions.
 */
object ClashMotion {
    fun <T> fastSpatial(): SpringSpec<T> = spring(dampingRatio = 0.78f, stiffness = 850f)
    fun <T> defaultSpatial(): SpringSpec<T> = spring(dampingRatio = 0.86f, stiffness = 460f)
    fun <T> effects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1400f)
}

@Composable
fun rememberHapticTick(): () -> Unit {
    val view = LocalView.current
    return remember(view) {
        {
            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            Unit
        }
    }
}

/**
 * Clean borderless vertical gradient backdrop matching official Oct 2026 CoC
 * Alabaster Stone (light) and Warm Walnut Timber (dark) surfaces.
 */
@Composable
fun ClashCanvasBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    Box(
        modifier = modifier.drawBehind {
            drawRect(
                brush = Brush.verticalGradient(listOf(palette.canvasTop, palette.canvasBottom)),
            )
        },
        content = content,
    )
}

/**
 * Clean Clash display typography with soft drop shadow (no harsh strokes or outlines).
 */
@Composable
fun ClashOutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    outlineColor: Color = ClashInkDark,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    @Suppress("UNUSED_PARAMETER") strokeWidth: Float = 4f,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
    shadowOffsetY: Dp = 1.dp,
    useDisplayFont: Boolean = true,
) {
    val resolvedColor = if (color == Color.Unspecified) ClashTheme.colors.textPrimary else color
    val latinOnly = remember(text) { isLatinOrNumeric(text) }
    val density = LocalDensity.current
    val shadowDy = with(density) { shadowOffsetY.toPx() }
    val softShadow = if (outlineColor != Color.Transparent) {
        Shadow(color = outlineColor.copy(alpha = 0.42f), offset = Offset(0f, shadowDy), blurRadius = 3f)
    } else null

    val effectiveStyle = style.copy(
        fontFamily = if (latinOnly && useDisplayFont) ClashDisplayFont else ClashBodyFont,
        fontWeight = FontWeight.Bold,
        shadow = softShadow,
    )

    Text(
        text = text,
        color = resolvedColor,
        style = effectiveStyle,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        modifier = modifier,
    )
}

/**
 * Borderless tonal icon button with smooth spring press scale.
 */
@Composable
fun ClashIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ClashIconButtonStyle = ClashIconButtonStyle.TONAL,
    enabled: Boolean = true,
    size: Dp = 32.dp,
    iconSize: Dp = 15.dp,
    tintOverride: Color? = null,
    badgeDot: Boolean = false,
    badgeCount: Int = 0,
    spinning: Boolean = false,
    onDarkBar: Boolean = false,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = ClashMotion.fastSpatial(),
        label = "icon_btn_scale",
    )

    val rotation = if (spinning) {
        val infiniteTransition = rememberInfiniteTransition(label = "icon_spin")
        val deg by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "spin_deg",
        )
        deg
    } else 0f

    val craft = when (style) {
        ClashIconButtonStyle.FILLED -> resolveButtonPalette(ClashButtonTone.EMERALD, palette)
        ClashIconButtonStyle.ACCENT -> resolveButtonPalette(ClashButtonTone.GOLD, palette)
        ClashIconButtonStyle.DANGER -> ButtonCraftPalette(
            top = ClashCrimson.copy(alpha = if (palette.isDark) 0.24f else 0.12f),
            bottom = ClashCrimson.copy(alpha = if (palette.isDark) 0.20f else 0.10f),
            text = palette.crimsonAccent,
            textShadow = null,
        )
        ClashIconButtonStyle.TONAL -> if (onDarkBar) {
            ButtonCraftPalette(
                top = Color.White.copy(alpha = 0.14f),
                bottom = Color.White.copy(alpha = 0.10f),
                text = Color(0xFFF6F1E9),
                textShadow = null,
            )
        } else {
            ButtonCraftPalette(
                top = palette.slotBg,
                bottom = palette.slotBg,
                text = palette.textPrimary,
                textShadow = null,
            )
        }
        ClashIconButtonStyle.GHOST -> ButtonCraftPalette(
            top = Color.Transparent,
            bottom = Color.Transparent,
            text = if (onDarkBar) Color(0xFFF6F1E9) else palette.textSecondary,
            textShadow = null,
        )
    }

    val iconTint = tintOverride ?: craft.text
    val shape = RoundedCornerShape(9.dp)
    val clampedSize = size.coerceAtLeast(28.dp)

    Box(
        modifier = modifier
            .size(clampedSize)
            .scale(scale)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(shape)
            .then(
                if (style != ClashIconButtonStyle.GHOST) {
                    Modifier.background(Brush.verticalGradient(listOf(craft.top, craft.bottom)))
                } else Modifier,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size(iconSize)
                .rotate(rotation),
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(1.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(ClashCrimson),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    fontSize = 8.5.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        } else if (badgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(6.5.dp)
                    .clip(CircleShape)
                    .background(ClashCrimsonBright),
            )
        }
    }
}

/**
 * Borderless smooth Supercell jewel-tone button with soft elevation and zero lip.
 */
@Composable
fun ClashButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ClashButtonTone = ClashButtonTone.GOLD,
    enabled: Boolean = true,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = ClashMotion.fastSpatial(),
        label = "btn_scale",
    )

    val craft = resolveButtonPalette(tone, palette)
    val shape = RoundedCornerShape(9.dp)
    val minHeight = if (compact) 29.dp else 35.dp

    Box(
        modifier = modifier
            .scale(scale)
            .alpha(if (enabled) (if (pressed) 0.92f else 1f) else 0.45f)
            .shadow(
                elevation = if (enabled && tone != ClashButtonTone.OAK) 2.dp else 0.dp,
                shape = shape,
                ambientColor = Color(0x301A1008),
                spotColor = Color(0x241A1008),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(craft.top, craft.bottom)))
            .then(
                if (tone != ClashButtonTone.OAK) {
                    Modifier.drawBehind {
                        drawRect(
                            color = Color.White.copy(alpha = 0.22f),
                            size = androidx.compose.ui.geometry.Size(size.width, 1.5.dp.toPx()),
                        )
                    }
                } else Modifier,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        val textShadow = craft.textShadow?.let { Shadow(color = it, offset = Offset(0f, 1f), blurRadius = 2f) }
        CompositionLocalProvider(
            LocalContentColor provides craft.text,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(
                color = craft.text,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 12.sp else 13.sp,
                shadow = textShadow,
            ),
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = minHeight)
                    .padding(horizontal = if (compact) 10.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/**
 * Pure borderless tonal card with gentle ambient elevation.
 */
@Composable
fun ClashPanelCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    @Suppress("UNUSED_PARAMETER") borderColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") ledgeColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") topGloss: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val bgTop = containerColor ?: palette.cardBg
    val bgBottom = containerColor?.let { lerp(it, Color.Black, if (palette.isDark) 0.05f else 0.02f) }
        ?: palette.cardBottomBg

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (palette.isDark) 1.5.dp else 1.5.dp,
                shape = shape,
                ambientColor = Color(0x1F1E1812),
                spotColor = Color(0x1A1E1812),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/**
 * Subtle gold-diamond group header placed above Settings and section cards.
 */
@Composable
fun ClashSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.padding(start = 6.dp, top = 4.dp, bottom = 1.dp),
    ) {
        Canvas(modifier = Modifier.size(6.dp)) {
            val w = size.width
            val h = size.height
            val diamond = Path().apply {
                moveTo(w / 2f, 0f)
                lineTo(w, h / 2f)
                lineTo(w / 2f, h)
                lineTo(0f, h / 2f)
                close()
            }
            drawPath(diamond, Brush.verticalGradient(listOf(ClashGoldBright, ClashGoldDeep)))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = palette.goldAccent,
        )
    }
}

/**
 * Compact borderless settings / action row. Floating artwork when `assetName` is provided,
 * soft tonal pill otherwise.
 */
@Composable
fun ClashSettingRow(
    title: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes iconRes: Int? = null,
    assetName: String? = null,
    iconTint: Color = ClashTheme.colors.goldAccent,
    iconBgColor: Color? = null,
    valueText: String? = null,
    showChevron: Boolean = onClick != null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.99f else 1f,
        animationSpec = ClashMotion.fastSpatial(),
        label = "setting_row_scale",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            haptic()
                            onClick()
                        },
                    )
                } else Modifier,
            )
            .heightIn(min = 42.dp)
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        if (assetName != null) {
            Box(
                modifier = Modifier.size(30.dp),
                contentAlignment = Alignment.Center,
            ) {
                AssetArtworkIcon(
                    assetName = assetName,
                    fallbackRes = iconRes ?: R.drawable.ic_info,
                    size = 24.dp,
                    tintFallback = iconTint,
                )
            }
        } else if (iconRes != null) {
            val badgeBg = iconBgColor ?: palette.slotBg
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!valueText.isNullOrBlank()) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 128.dp),
            )
        }

        if (trailing != null) {
            trailing()
        } else if (showChevron) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = palette.textSecondary.copy(alpha = 0.65f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Expandable header with spring-rotating chevron and smooth vertical reveal.
 */
@Composable
fun ClashExpandableRow(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    assetName: String? = null,
    iconTint: Color = ClashTheme.colors.goldAccent,
    badgeText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = ClashMotion.fastSpatial(),
        label = "expand_chevron",
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    haptic()
                    onToggle()
                }
                .padding(vertical = 5.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (assetName != null) {
                AssetArtworkIcon(
                    assetName = assetName,
                    fallbackRes = iconRes ?: R.drawable.ic_info,
                    size = 18.dp,
                    tintFallback = iconTint,
                )
            } else if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!badgeText.isNullOrBlank()) {
                ClashBadge(
                    text = badgeText,
                    bgColor = palette.slotBg,
                    textColor = palette.textSecondary,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                tint = palette.goldAccent,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRot),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(ClashMotion.defaultSpatial()) + fadeIn(ClashMotion.effects()),
            exit = shrinkVertically(ClashMotion.defaultSpatial()) + fadeOut(ClashMotion.effects()),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
        }
    }
}

/**
 * Compact borderless pill stepper `[ - ] value [ + ]`.
 */
@Composable
fun ClashStepper(
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    decEnabled: Boolean = true,
    incEnabled: Boolean = true,
) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(palette.slotBg)
            .padding(2.dp),
    ) {
        ClashIconButton(
            iconRes = R.drawable.ic_remove_minus,
            contentDescription = "-",
            onClick = onDecrement,
            enabled = decEnabled,
            style = ClashIconButtonStyle.GHOST,
            size = 26.dp,
            iconSize = 14.dp,
            tintOverride = palette.textPrimary,
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        ClashIconButton(
            iconRes = R.drawable.ic_add,
            contentDescription = "+",
            onClick = onIncrement,
            enabled = incEnabled,
            style = ClashIconButtonStyle.ACCENT,
            size = 26.dp,
            iconSize = 14.dp,
        )
    }
}

/**
 * Borderless stone-taupe Modal Bottom Sheet matching official Oct 2026 CoC drawers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClashBottomSheet(
    title: String,
    onDismissRequest: () -> Unit,
    subtitle: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(palette.dockTop, palette.dockBottom)))
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f)),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF6F1E9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1C9BF),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (trailingAction != null) {
                        trailingAction()
                    }
                    ClashIconButton(
                        iconRes = R.drawable.ic_close,
                        contentDescription = stringResource(R.string.btn_close),
                        onClick = onDismissRequest,
                        style = ClashIconButtonStyle.TONAL,
                        size = 30.dp,
                        iconSize = 14.dp,
                        onDarkBar = true,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

/**
 * Subtle hairline divider for dividing settings rows inside cards.
 */
@Composable
fun ClashDivider(modifier: Modifier = Modifier) {
    val color = if (ClashTheme.colors.isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.055f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 40.dp)
            .height(0.7.dp)
            .background(color),
    )
}

/**
 * Borderless heraldic ribbon banner.
 */
@Composable
fun ClashDovetailBanner(
    title: String,
    tone: ClashButtonTone = ClashButtonTone.GOLD,
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
) {
    val palette = ClashTheme.colors
    val craft = resolveButtonPalette(tone, palette)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val notch = size.height * 0.34f
                val h = size.height
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width - notch, h / 2f)
                    lineTo(size.width, h)
                    lineTo(0f, h)
                    lineTo(notch, h / 2f)
                    close()
                }
                drawPath(path, brush = Brush.verticalGradient(listOf(craft.top, craft.bottom)))
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = craft.text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                shadow = craft.textShadow?.let { Shadow(color = it, offset = Offset(0f, 1f), blurRadius = 2f) },
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

/**
 * Clean borderless section header with floating real game artwork icon beside a bold 14sp title.
 */
@Composable
fun ClashSectionRibbon(
    title: String,
    accentColor: Color = ClashGold,
    assetName: String? = null,
    @DrawableRes fallbackIconRes: Int? = null,
    badgeText: String? = null,
    badgeColor: Color = accentColor,
    trailing: @Composable (() -> Unit)? = null,
) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (assetName != null && fallbackIconRes != null) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = fallbackIconRes,
                size = 20.dp,
                tintFallback = accentColor,
            )
        } else if (fallbackIconRes != null) {
            Icon(
                painter = painterResource(fallbackIconRes),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(17.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!badgeText.isNullOrEmpty()) {
            val resolvedText = if (palette.isDark) lerp(badgeColor, Color.White, 0.22f) else lerp(badgeColor, ClashInkDark, 0.26f)
            ClashBadge(
                text = badgeText,
                bgColor = badgeColor.copy(alpha = if (palette.isDark) 0.20f else 0.13f),
                textColor = resolvedText,
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Borderless compact pill badge.
 */
@Composable
fun ClashBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") borderColor: Color? = null,
    @DrawableRes leadingIconRes: Int? = null,
    assetName: String? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (assetName != null) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = leadingIconRes ?: R.drawable.ic_info,
                size = 12.dp,
                tintFallback = textColor,
            )
        } else if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Borderless smooth Clash progress meter.
 */
@Composable
fun ClashProgressBar(
    progress: Float,
    topColor: Color,
    bottomColor: Color = topColor,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
) {
    val palette = ClashTheme.colors
    val effectiveHeight = height.coerceAtLeast(4.5.dp)
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = ClashMotion.defaultSpatial(),
        label = "progress_bar",
    )
    val brightTop = remember(topColor) { lerp(topColor, Color.White, 0.14f) }
    val deepBottom = remember(topColor, bottomColor) {
        if (bottomColor == topColor) lerp(topColor, Color.Black, 0.14f) else bottomColor
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(effectiveHeight)
            .clip(CircleShape)
            .background(palette.trackBg),
    ) {
        if (animatedProgress > 0f) {
            val fillWidthFraction = animatedProgress.coerceAtLeast(0.03f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillWidthFraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(brightTop, deepBottom))),
            )
        }
    }
}

/**
 * Borderless pill switch (`42x24dp`) with CoC leaf-green active track and ivory thumb.
 */
@Composable
fun ClashSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 3.dp,
        animationSpec = ClashMotion.fastSpatial(),
        label = "switch_thumb",
    )
    val trackBrush = if (checked) {
        Brush.verticalGradient(listOf(Color(0xFF75CC29), Color(0xFF4CA114)))
    } else {
        Brush.verticalGradient(listOf(palette.trackBg, palette.trackBg))
    }

    Box(
        modifier = modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(CircleShape)
            .background(trackBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
            ) {
                haptic()
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .shadow(1.5.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x28000000))
                .clip(CircleShape)
                .background(Color(0xFFFDFCFA)),
        )
    }
}

/**
 * Borderless tonal choice chip with gentle press scale.
 */
@Composable
fun ClashChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeTone: ClashButtonTone = ClashButtonTone.GOLD,
    @DrawableRes leadingIconRes: Int? = null,
    assetName: String? = null,
    onRemove: (() -> Unit)? = null,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = ClashMotion.fastSpatial(),
        label = "chip_scale",
    )

    val craft = if (selected) {
        resolveButtonPalette(activeTone, palette)
    } else {
        ButtonCraftPalette(
            top = palette.slotBg,
            bottom = palette.slotBg,
            text = palette.textPrimary,
            textShadow = null,
        )
    }
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(craft.top, craft.bottom)))
            .then(
                if (selected && activeTone != ClashButtonTone.OAK) {
                    Modifier.drawBehind {
                        drawRect(
                            color = Color.White.copy(alpha = 0.22f),
                            size = androidx.compose.ui.geometry.Size(size.width, 1.25.dp.toPx()),
                        )
                    }
                } else Modifier,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic()
                    onClick()
                },
            )
            .padding(
                start = 9.dp,
                end = if (onRemove != null) 4.dp else 9.dp,
                top = 5.dp,
                bottom = 5.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (assetName != null) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = leadingIconRes ?: R.drawable.ic_cat_troop,
                size = 14.dp,
                tintFallback = craft.text,
            )
        } else if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = craft.text,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                shadow = craft.textShadow?.let { Shadow(color = it, offset = Offset(0f, 1f), blurRadius = 1.5f) },
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = craft.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (selected) 0.18f else 0.08f))
                    .clickable {
                        haptic()
                        onRemove()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = null,
                    tint = craft.text,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
    }
}

/**
 * Borderless radio selection row.
 */
@Composable
fun ClashRadioTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes leadingIconRes: Int? = null,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val accent = palette.goldAccent
    val rowBg by animateColorAsState(
        targetValue = if (selected) ClashGold.copy(alpha = if (palette.isDark) 0.22f else 0.16f) else palette.slotBg,
        animationSpec = ClashMotion.effects(),
        label = "radio_bg",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .clickable {
                haptic()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(17.dp)
                .clip(CircleShape)
                .background(if (selected) ClashGold else palette.trackBg),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
        if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = if (selected) accent else palette.textSecondary,
                modifier = Modifier.size(15.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = palette.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

/**
 * Borderless checkbox tile with CoC leaf-green check.
 */
@Composable
fun ClashCheckboxTile(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val rowBg by animateColorAsState(
        targetValue = if (checked) ClashEmerald.copy(alpha = if (palette.isDark) 0.20f else 0.13f) else palette.slotBg,
        animationSpec = ClashMotion.effects(),
        label = "checkbox_bg",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .clickable {
                haptic()
                onToggle()
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(
                    if (checked) Brush.verticalGradient(listOf(Color(0xFF75CC29), Color(0xFF4CA114)))
                    else Brush.verticalGradient(listOf(palette.trackBg, palette.trackBg)),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_mono),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = palette.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

/**
 * Compact stepper button (`-` / `+`).
 */
@Composable
fun ClashMiniIconBtn(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tone: ClashButtonTone = ClashButtonTone.OAK,
) {
    ClashButton(
        onClick = onClick,
        enabled = enabled,
        tone = tone,
        compact = true,
        modifier = Modifier.width(34.dp),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Segmented tab descriptor pairing a clear icon with a concise label.
 */
data class SegmentedTabItem<T>(
    val value: T,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
    val assetName: String? = null,
)

/**
 * Borderless 35dp segmented bar matching official Oct 2026 CoC sub-tab pills:
 * Light mode: pure elevated white pill (#FFFFFF) with dark espresso text.
 * Dark mode: warm walnut pill (#5A4A3E) with gold text.
 */
@Composable
fun <T> ClashSegmentedBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    ClashSegmentedBar(
        tabItems = items.map { SegmentedTabItem(it.first, it.second) },
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
    )
}

@Composable
@JvmName("ClashSegmentedTabBar")
fun <T> ClashSegmentedBar(
    tabItems: List<SegmentedTabItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabItems.isEmpty()) return
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val density = LocalDensity.current

    var containerWidthPx by remember { mutableIntStateOf(0) }
    val selectedIdx = tabItems.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val count = tabItems.size
    val padPx = with(density) { 3.dp.roundToPx() }
    val usableWidthPx = (containerWidthPx - padPx * 2).coerceAtLeast(0)
    val segmentWidthPx = if (count > 0) usableWidthPx / count else 0

    val pillOffsetPx by animateIntAsState(
        targetValue = padPx + selectedIdx * segmentWidthPx,
        animationSpec = ClashMotion.defaultSpatial(),
        label = "seg_pill_offset",
    )

    val activePillBg = if (palette.isDark) Color(0xFF5A4A3E) else Color.White
    val activeTextColor = if (palette.isDark) ClashGoldBright else Color(0xFF262320)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(35.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.dockTabBg)
            .onSizeChanged { containerWidthPx = it.width },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (segmentWidthPx > 0) {
            val pillWidthDp = with(density) { segmentWidthPx.toDp() }
            val pillShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .offset { IntOffset(pillOffsetPx, 0) }
                    .width(pillWidthDp)
                    .fillMaxHeight()
                    .padding(vertical = 3.dp)
                    .shadow(
                        elevation = if (palette.isDark) 1.dp else 1.5.dp,
                        shape = pillShape,
                        ambientColor = Color(0x281E1812),
                        spotColor = Color(0x201E1812),
                    )
                    .clip(pillShape)
                    .background(activePillBg),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (item in tabItems) {
                val isSelected = item.value == selected
                val contentTint by animateColorAsState(
                    targetValue = if (isSelected) activeTextColor else palette.textSecondary,
                    animationSpec = ClashMotion.effects(),
                    label = "seg_tint",
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!isSelected) {
                                haptic()
                                onSelect(item.value)
                            }
                        }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (item.assetName != null && item.iconRes != null) {
                        AssetArtworkIcon(
                            assetName = item.assetName,
                            fallbackRes = item.iconRes,
                            size = 15.dp,
                            tintFallback = contentTint,
                        )
                        Spacer(Modifier.width(4.dp))
                    } else if (item.iconRes != null) {
                        Icon(
                            painter = painterResource(item.iconRes),
                            contentDescription = null,
                            tint = contentTint,
                            modifier = Modifier.size(13.5.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = contentTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Calm guidance banner when server data could not be loaded after automatic retries.
 */
@Composable
fun FriendlyNetworkNoticeCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    ClashPanelCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = null,
                tint = palette.goldAccent,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

/**
 * Clean borderless sunken input field (subtle focus ring only while typing).
 */
@Composable
fun ClashTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    supportingText: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val palette = ClashTheme.colors
    var focused by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.slotBg)
                .then(
                    if (focused) {
                        Modifier.border(1.25.dp, ClashGold, RoundedCornerShape(9.dp))
                    } else Modifier,
                )
                .padding(horizontal = 11.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary.copy(alpha = 0.65f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(palette.goldAccent),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/**
 * Borderless stone-taupe modal dialog with soft shadow.
 */
@Composable
fun ClashDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable RowScope.() -> Unit,
    dismissButton: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .shadow(10.dp, shape, ambientColor = Color(0x44000000), spotColor = Color(0x36000000))
                .clip(shape)
                .background(Brush.verticalGradient(listOf(palette.cardBg, palette.cardBottomBg))),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(palette.dockTop, palette.dockBottom)))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = title,
                    color = Color(0xFFF6F1E9),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                content()
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                    }
                    confirmButton()
                }
            }
        }
    }
}
