package com.kuswa.clashtimer.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme

enum class ClashButtonTone { GOLD, EMERALD, ROYAL_BLUE, OAK, CRIMSON }

/**
 * Clean headline text helper retained for API compatibility across App and WidgetConfigActivity.
 */
@Composable
fun ClashOutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    outlineColor: Color = Color.Transparent,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    strokeWidth: Float = 0f,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
) {
    val resolvedColor = if (color == Color.Unspecified) ClashTheme.colors.textPrimary else color
    Text(
        text = text,
        color = resolvedColor,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        modifier = modifier,
    )
}

/**
 * Tactile matte button without heavy bevels or gloss streaks.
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "btn_scale",
    )

    val (bgColor, textColor, borderColor) = when (tone) {
        ClashButtonTone.GOLD -> Triple(
            if (palette.isDark) ClashGoldBright else ClashGold,
            if (palette.isDark) Color(0xFF141814) else Color(0xFFFFFDF8),
            Color.Transparent,
        )
        ClashButtonTone.EMERALD -> Triple(
            ClashEmerald.copy(alpha = if (palette.isDark) 0.20f else 0.14f),
            if (palette.isDark) ClashEmeraldBright else ClashEmerald,
            Color.Transparent,
        )
        ClashButtonTone.ROYAL_BLUE -> Triple(
            ClashRoyalBlue.copy(alpha = if (palette.isDark) 0.20f else 0.13f),
            if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
            Color.Transparent,
        )
        ClashButtonTone.OAK -> Triple(
            palette.slotBg,
            palette.textPrimary,
            palette.cardBorder,
        )
        ClashButtonTone.CRIMSON -> Triple(
            ClashCrimson.copy(alpha = if (palette.isDark) 0.20f else 0.13f),
            if (palette.isDark) ClashCrimsonBright else ClashCrimson,
            Color.Transparent,
        )
    }

    val radius = if (compact) 10.dp else 12.dp
    val shape = RoundedCornerShape(radius)
    val minHeight = if (compact) 34.dp else 40.dp

    Box(
        modifier = modifier
            .scale(scale)
            .alpha(if (enabled) (if (pressed) 0.88f else 1f) else 0.45f)
            .clip(shape)
            .background(bgColor)
            .then(if (borderColor != Color.Transparent) Modifier.border(0.75.dp, borderColor, shape) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides textColor,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 12.5.sp else 13.5.sp,
            ),
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = minHeight)
                    .padding(horizontal = if (compact) 12.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/**
 * Calm tonal container with hairline border and crisp 16dp spacing.
 */
@Composable
fun ClashPanelCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = ClashTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val bg = containerColor ?: palette.cardBg

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(0.75.dp, palette.cardBorder, shape)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/**
 * Clean 0.75dp hairline separator for dividing rows inside a single card.
 */
@Composable
fun ClashDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(ClashTheme.colors.cardBorder),
    )
}

/**
 * Open section header without boxed borders around titles or icons.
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
            AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackIconRes, size = 20.dp)
        } else if (fallbackIconRes != null) {
            Icon(
                painter = painterResource(fallbackIconRes),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!badgeText.isNullOrEmpty()) {
            ClashBadge(
                text = badgeText,
                bgColor = badgeColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                textColor = badgeColor,
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Borderless flat tonal badge / pill.
 */
@Composable
fun ClashBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    @DrawableRes leadingIconRes: Int? = null,
    assetName: String? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (assetName != null) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = leadingIconRes ?: com.kuswa.clashtimer.R.drawable.ic_info,
                size = 14.dp,
                tintFallback = textColor,
            )
        } else if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Sleek flat matte progress pill without borders or specular white streaks.
 */
@Composable
fun ClashProgressBar(
    progress: Float,
    topColor: Color,
    bottomColor: Color = topColor,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
) {
    val palette = ClashTheme.colors
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(palette.trackBg),
    ) {
        if (clamped > 0f) {
            val fillWidthFraction = clamped.coerceAtLeast(0.03f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillWidthFraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(topColor),
            )
        }
    }
}

/**
 * Clean matte pill switch.
 */
@Composable
fun ClashSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) ClashEmerald else palette.trackBg,
        label = "switch_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "switch_thumb",
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 24.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) Color.White else palette.textSecondary),
        )
    }
}

/**
 * Clean borderless tonal choice chip.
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
    val shape = RoundedCornerShape(8.dp)
    val (bg, txt) = if (selected) {
        when (activeTone) {
            ClashButtonTone.EMERALD -> ClashEmerald to Color.White
            ClashButtonTone.ROYAL_BLUE -> (if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue) to
                (if (palette.isDark) Color(0xFF0E161E) else Color.White)
            ClashButtonTone.CRIMSON -> ClashCrimson to Color.White
            else -> (if (palette.isDark) ClashGoldBright else ClashGold) to
                (if (palette.isDark) Color(0xFF141814) else Color.White)
        }
    } else {
        palette.slotBg to palette.textSecondary
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(
                start = 11.dp,
                end = if (onRemove != null) 6.dp else 11.dp,
                top = 6.dp,
                bottom = 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (assetName != null) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = leadingIconRes ?: com.kuswa.clashtimer.R.drawable.ic_cat_troop,
                size = 16.dp,
                tintFallback = txt,
            )
        } else if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = txt,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = txt,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(txt.copy(alpha = 0.14f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(com.kuswa.clashtimer.R.drawable.ic_close),
                    contentDescription = null,
                    tint = txt,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

/**
 * Flat borderless selection row with radio ring.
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
    val accent = if (palette.isDark) ClashGoldBright else ClashGold
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(1.8.dp, if (selected) accent else palette.textSecondary.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
        if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = if (selected) accent else palette.textSecondary,
                modifier = Modifier.size(16.dp),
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
 * Flat borderless selection row with crisp checkmark box (used in WidgetConfigActivity too).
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
    val accent = ClashEmerald
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) accent.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (checked) accent else Color.Transparent)
                .border(1.5.dp, if (checked) accent else palette.textSecondary.copy(alpha = 0.6f), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Text(
                    text = "✓",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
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
        modifier = Modifier.width(36.dp),
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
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
 * Clean flat segmented bar matching Obsidian Command style, supporting icon + label tabs.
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
    val palette = ClashTheme.colors
    val activeBg = if (palette.isDark) ClashGoldBright else ClashGold
    val activeText = if (palette.isDark) Color(0xFF141814) else Color.White
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.dockTabBg)
            .border(0.75.dp, palette.dockTabBorder, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (item in tabItems) {
            val isSelected = item.value == selected
            val contentTint = if (isSelected) activeText else palette.textSecondary
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isSelected) activeBg else Color.Transparent)
                    .clickable { if (!isSelected) onSelect(item.value) }
                    .padding(vertical = 7.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (item.assetName != null && item.iconRes != null) {
                    AssetArtworkIcon(
                        assetName = item.assetName,
                        fallbackRes = item.iconRes,
                        size = 14.dp,
                        tintFallback = contentTint,
                    )
                    Spacer(Modifier.width(4.dp))
                } else if (item.iconRes != null) {
                    Icon(
                        painter = painterResource(item.iconRes),
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = contentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Calm neutral guidance banner used when server data could not be loaded after automatic retries.
 */
@Composable
fun FriendlyNetworkNoticeCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    val accent = if (palette.isDark) ClashGoldBright else ClashGold
    ClashPanelCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(com.kuswa.clashtimer.R.drawable.ic_info),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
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
 * Subtle recessed text field.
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

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.slotBg)
                .border(
                    width = if (focused) 1.2.dp else 0.75.dp,
                    color = if (focused) ClashGoldBright else palette.slotBorder,
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                cursorBrush = SolidColor(if (palette.isDark) ClashGoldBright else ClashGold),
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
 * Clean Obsidian modal dialog with hairline divider and open header.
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
    val shape = RoundedCornerShape(20.dp)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(palette.cardBg)
                .border(0.75.dp, palette.cardBorder, shape),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            )
            ClashDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
