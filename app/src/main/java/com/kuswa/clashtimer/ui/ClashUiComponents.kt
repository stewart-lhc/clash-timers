package com.kuswa.clashtimer.ui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.BoostWaste
import com.kuswa.clashtimer.core.Countdown
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.RowButton
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.widget.WidgetRenderer
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashOak
import com.kuswa.clashtimer.ui.theme.ClashOakDeep
import com.kuswa.clashtimer.ui.theme.ClashSlateBottom
import com.kuswa.clashtimer.ui.theme.ClashSlateTop
import com.kuswa.clashtimer.ui.theme.ClashWoodBottom
import com.kuswa.clashtimer.ui.theme.ClashWoodTop
import com.kuswa.clashtimer.widget.WidgetIcons
import kotlin.math.roundToInt

@Composable
fun ClashCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    badgeText: String? = null,
    badgeColor: Color = accentColor,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!badgeText.isNullOrEmpty()) {
            MicroPill(
                text = badgeText,
                bgColor = badgeColor.copy(alpha = 0.14f),
                textColor = badgeColor,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

@Composable
fun MicroPill(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
fun GameItemIcon(
    iconIds: List<Int>,
    fallbackIcon: FallbackIcon = FallbackIcon.BUILDING,
    size: Dp = 42.dp,
    slotBg: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.toPx().roundToInt().coerceAtLeast(32) }
    val bmp: Bitmap? = remember(iconIds, px) {
        val icons = WidgetIcons.get(context)
        iconIds.firstNotNullOfOrNull { icons.bitmap(it.toString(), px) }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(slotBg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size - 6.dp)
                    .padding(1.dp),
            )
        } else {
            val res = when (fallbackIcon) {
                FallbackIcon.BUILDING -> R.drawable.ic_cat_building
                FallbackIcon.TROOP -> R.drawable.ic_cat_troop
                FallbackIcon.SQUAD -> R.drawable.ic_cat_squad
                FallbackIcon.SPELL -> R.drawable.ic_cat_spell
                FallbackIcon.PET -> R.drawable.ic_cat_pet
            }
            Icon(
                painter = painterResource(res),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}

@Composable
fun AssetArtworkIcon(
    assetName: String,
    @DrawableRes fallbackRes: Int,
    size: Dp = 20.dp,
    tintFallback: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.toPx().roundToInt().coerceAtLeast(24) }
    val bmp: Bitmap? = remember(assetName, px) {
        WidgetIcons.get(context).bitmap(assetName, px)
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size),
        )
    } else {
        Icon(
            painter = painterResource(fallbackRes),
            contentDescription = null,
            tint = tintFallback,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
fun <T> SegmentedPillBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((value, label) in items) {
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { if (!isSelected) onSelect(value) }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun UpgradeJobRow(
    row: WidgetRow,
    zh: Boolean,
    accentColor: Color,
) {
    val waste = row.wasteWarning
    val isRunning = row.kind == RowKind.RUNNING
    val barColor = when {
        waste != null -> ClashCrimson
        row.kind == RowKind.COMPLETED -> ClashEmerald
        else -> accentColor
    }
    val pctInt = (row.progress * 100f).roundToInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            GameItemIcon(
                iconIds = row.iconIds,
                fallbackIcon = row.fallbackIcon,
                size = 44.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isRunning && !row.levelText.isNullOrBlank()) {
                        val lvText = if (row.showArrow) "→${row.levelText}" else row.levelText
                        MicroPill(
                            text = lvText,
                            bgColor = accentColor.copy(alpha = 0.14f),
                            textColor = accentColor,
                        )
                    }
                    if (row.goblin) {
                        MicroPill(
                            text = row.strings.goblinTag,
                            bgColor = ClashEmerald.copy(alpha = 0.16f),
                            textColor = ClashEmerald,
                        )
                    }
                    if (row.helperRecurrent) {
                        MicroPill(
                            text = if (zh) "循环" else "RECUR",
                            bgColor = ClashGold.copy(alpha = 0.18f),
                            textColor = ClashGold,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isRunning) {
                        row.finishClock?.let { fc ->
                            Text(
                                text = fc,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "· $pctInt%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = row.staticStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.kind == RowKind.COMPLETED) ClashEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (row.button == RowButton.APPRENTICE || row.button == RowButton.LAB_ASSISTANT) {
                        MicroPill(
                            text = stringResource(R.string.helper_active),
                            bgColor = MaterialTheme.colorScheme.primaryContainer,
                            textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                val timeText = when (row.kind) {
                    RowKind.RUNNING -> Countdown.text(row.remaining)
                    RowKind.COMPLETED -> stringResource(R.string.done_short)
                    RowKind.IDLE -> stringResource(R.string.idle_short)
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = when {
                        waste != null -> ClashCrimson
                        row.kind == RowKind.COMPLETED -> ClashEmerald
                        row.kind == RowKind.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                if (waste != null) {
                    Spacer(Modifier.height(2.dp))
                    MicroPill(
                        text = waste.badgeText,
                        bgColor = ClashCrimson.copy(alpha = 0.16f),
                        textColor = ClashCrimson,
                    )
                }
            }
        }

        if (isRunning) {
            LinearProgressIndicator(
                progress = { row.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                strokeCap = StrokeCap.Round,
            )
            if (waste != null) {
                val wallStr = BoostWaste.formatDurationShort(waste.wastedWallSec)
                val savedStr = BoostWaste.formatDurationShort(waste.wastedSavedSec)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ClashAmberWarn.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spark),
                        contentDescription = null,
                        tint = ClashCrimson,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.waste_alert_detail, wallStr, savedStr),
                        style = MaterialTheme.typography.labelSmall,
                        color = ClashCrimson,
                    )
                }
            }
        }
    }
}

@Composable
fun VisualWidgetPreviewCard(
    model: WidgetModel,
    themeStyle: WidgetThemeStyle,
    countdownStyle: CountdownStyle,
    zh: Boolean,
    availableAccountsCount: Int = 1,
) {
    val bgBrush = when (themeStyle) {
        WidgetThemeStyle.DARK_SLATE -> Brush.verticalGradient(listOf(ClashSlateTop, ClashSlateBottom))
        WidgetThemeStyle.CLASSIC_WOOD, WidgetThemeStyle.COMPACT_TOP3 ->
            Brush.verticalGradient(listOf(ClashWoodTop, ClashOak, ClashWoodBottom))
    }
    val borderColor = when (themeStyle) {
        WidgetThemeStyle.DARK_SLATE -> Color(0xFF424A59)
        WidgetThemeStyle.CLASSIC_WOOD, WidgetThemeStyle.COMPACT_TOP3 -> Color(0xFF2A1D13)
    }

    val headerBadge = model.townHall?.let { " TH$it" } ?: model.builderHall?.let { " BH$it" } ?: ""
    val headerSub = model.exportedAt?.let {
        WidgetRenderer.formatUpdateLabel(it, multi = false, strings = model.strings)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bgBrush)
            .border(2.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = model.playerName,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (headerBadge.isNotEmpty()) {
                            Text(
                                text = headerBadge,
                                color = ClashGoldBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                        if (availableAccountsCount > 1) {
                            Text(
                                text = " ▾",
                                color = ClashGoldBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                    if (headerSub != null) {
                        Text(
                            text = headerSub,
                            color = Color(0xFFE9DCC8),
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
                if (model.hasData && model.idleBuildersCount > 0) {
                    MicroPill(
                        text = model.strings.freeBadge(model.idleBuildersCount),
                        bgColor = Color(0xFF2A1E14),
                        textColor = ClashGoldBright,
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF523926), Color(0xFF332216))))
                        .border(1.dp, Color(0xFF8E6A44), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_open_app),
                        contentDescription = null,
                        tint = Color(0xFFFFE8B3),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.widget_open_app_btn),
                        color = Color(0xFFFFE8B3),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFD768), Color(0xFFE9A92A))))
                        .border(1.dp, Color(0xFF8A5A10), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sync),
                        contentDescription = null,
                        tint = ClashOakDeep,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.widget_sync_btn),
                        color = ClashOakDeep,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!model.hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (model.syncFailed) model.strings.syncFailed else model.strings.noData,
                        color = Color(0xFFE9DCC8),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                val previewRows = if (themeStyle == WidgetThemeStyle.COMPACT_TOP3) {
                    model.top3Rows
                } else {
                    model.allRows.ifEmpty {
                        listOf(WidgetModelBuilder.idleRow(model.strings.buildersSummaryName, GameIds.BUILDERS_HUT, model.strings))
                    }.take(5)
                }
                val sectionLabel = if (themeStyle == WidgetThemeStyle.COMPACT_TOP3) {
                    model.strings.soonestTop3(model.buildersBusy, model.buildersTotal)
                } else {
                    model.buildersLabel
                }
                Text(
                    text = sectionLabel,
                    color = Color(0xFFFFE8B3),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                previewRows.forEach { row ->
                    MiniWidgetRow(row = row, style = countdownStyle)
                }
                if (model.allRows.size > previewRows.size && themeStyle != WidgetThemeStyle.COMPACT_TOP3) {
                    Text(
                        text = stringResource(R.string.widget_scroll_all_hint, model.allRows.size),
                        color = Color(0xFFE9DCC8).copy(alpha = 0.85f),
                        fontSize = 10.sp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                ) {
                    Text(
                        text = model.footerLeft.firstOrNull()?.text ?: "",
                        color = Color(0xFFE9DCC8),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = model.footerRight,
                        color = Color(0xFFCBB89E),
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniWidgetRow(row: WidgetRow, style: CountdownStyle) {
    val barBrush = if (row.wasteWarning != null) {
        Brush.horizontalGradient(listOf(Color(0xFFC94B38), Color(0xFF8B2E20)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF6BB536), Color(0xFF498521)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (row.kind == RowKind.RUNNING) Color(0xFF2B1E14) else Color(0xFF33261B))
            .border(1.dp, Color(0xFF1A120B), RoundedCornerShape(8.dp)),
    ) {
        if (row.kind == RowKind.RUNNING) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(row.progress.coerceIn(0.05f, 1f))
                    .height(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(barBrush),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GameItemIcon(
                iconIds = row.iconIds,
                fallbackIcon = row.fallbackIcon,
                size = 20.dp,
                slotBg = Color(0xFF3E2C1E),
            )
            val lv = row.levelText?.takeIf { row.kind == RowKind.RUNNING }
                ?.let { if (row.showArrow) " → $it" else " $it" } ?: ""
            Text(
                text = row.name + lv,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val timeText = when (row.kind) {
                RowKind.RUNNING -> if (style == CountdownStyle.TIME_LEFT) Countdown.text(row.remaining) else row.statusText(style)
                else -> row.staticStatus
            }
            Text(
                text = timeText,
                color = if (row.kind == RowKind.RUNNING) Color.White else Color(0xFFE9DCC8),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}
