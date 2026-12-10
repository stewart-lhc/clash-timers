package com.kuswa.clashtimer.ui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.kuswa.clashtimer.core.AlertSeverity
import com.kuswa.clashtimer.core.Countdown
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.OnlineAccountSnapshot
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.PriorityAlerts
import com.kuswa.clashtimer.core.RowButton
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.OnlineApiClient
import com.kuswa.clashtimer.data.RemoteImageCache
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashDisplayFont
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashOak
import com.kuswa.clashtimer.ui.theme.ClashOakDeep
import com.kuswa.clashtimer.ui.theme.ClashSlateBottom
import com.kuswa.clashtimer.ui.theme.ClashSlateTop
import com.kuswa.clashtimer.ui.theme.ClashTheme
import com.kuswa.clashtimer.ui.theme.ClashWoodBottom
import com.kuswa.clashtimer.ui.theme.ClashWoodTop
import com.kuswa.clashtimer.widget.WidgetIcons
import com.kuswa.clashtimer.widget.WidgetRenderer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ClashCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    ClashPanelCard(
        modifier = modifier,
        containerColor = containerColor,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun SectionHeaderRow(
    title: String,
    accentColor: Color = ClashGold,
    badgeText: String? = null,
    badgeColor: Color = accentColor,
    assetName: String? = null,
    @DrawableRes fallbackIconRes: Int? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    ClashSectionRibbon(
        title = title,
        accentColor = accentColor,
        assetName = assetName,
        fallbackIconRes = fallbackIconRes,
        badgeText = badgeText,
        badgeColor = badgeColor,
        trailing = trailing,
    )
}

@Composable
fun MicroPill(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    @DrawableRes iconRes: Int? = null,
    assetName: String? = null,
) {
    ClashBadge(
        text = text,
        bgColor = bgColor,
        textColor = textColor,
        modifier = modifier,
        borderColor = borderColor,
        leadingIconRes = iconRes,
        assetName = assetName,
    )
}

/**
 * Multi-color Clash official player verification seal. Uses [Image] directly so the emerald/gold
 * rosette and white checkmark are never flattened by monochrome icon tinting.
 */
@Composable
fun VerifiedSealIcon(
    size: Dp = 15.dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(R.drawable.ic_verified_badge),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
    )
}

@Composable
fun VerifiedPillBadge(
    zh: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    val emeraldText = if (palette.isDark) ClashEmeraldBright else ClashEmerald
    val goldBorder = if (palette.isDark) ClashGoldBright else ClashGold
    val bg = ClashEmerald.copy(alpha = if (palette.isDark) 0.22f else 0.14f)
    val border = goldBorder.copy(alpha = if (palette.isDark) 0.65f else 0.55f)
    val label = if (compact) {
        if (zh) "已认证" else "Verified"
    } else {
        if (zh) "官方认证" else "Verified"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(999.dp))
            .padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 3.dp,
            ),
    ) {
        VerifiedSealIcon(size = if (compact) 12.dp else 14.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            color = emeraldText,
            maxLines = 1,
        )
    }
}

@Composable
fun VerifyPlayerTokenDialog(
    playerTag: String,
    onlineSettings: OnlineSettings,
    onMarkVerified: suspend (String) -> Unit,
    onResult: (ok: Boolean, message: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    var tokenInput by remember { mutableStateOf("") }
    var verifying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val verifyOkMsg = stringResource(R.string.verify_success_msg)
    val verifyFailMsg = stringResource(R.string.verify_failed_msg)

    ClashDialog(
        onDismissRequest = { if (!verifying) onDismiss() },
        title = stringResource(R.string.verify_dialog_title),
        confirmButton = {
            ClashButton(
                onClick = {
                    errorMsg = null
                    verifying = true
                    scope.launch {
                        val res = OnlineApiClient.verifyPlayerToken(playerTag, tokenInput, onlineSettings)
                        verifying = false
                        res.fold(
                            onSuccess = { valid ->
                                if (valid) {
                                    onMarkVerified(playerTag)
                                    tokenInput = ""
                                    onResult(true, verifyOkMsg)
                                    onDismiss()
                                } else {
                                    errorMsg = verifyFailMsg
                                    onResult(false, verifyFailMsg)
                                }
                            },
                            onFailure = {
                                errorMsg = verifyFailMsg
                                onResult(false, verifyFailMsg)
                            },
                        )
                    }
                },
                enabled = tokenInput.isNotBlank() && !verifying,
                tone = ClashButtonTone.EMERALD,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(if (verifying) R.string.verify_checking else R.string.verify_submit))
            }
        },
        dismissButton = {
            ClashButton(
                onClick = onDismiss,
                enabled = !verifying,
                tone = ClashButtonTone.OAK,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.btn_cancel))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.verify_dialog_desc, playerTag),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            ClashTextField(
                value = tokenInput,
                onValueChange = {
                    tokenInput = it
                    errorMsg = null
                },
                placeholder = stringResource(R.string.verify_token_placeholder),
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                )
            }
        }
    }
}

/**
 * Clean borderless game artwork icon from `assets/icons/`.
 */
@Composable
fun GameItemIcon(
    iconIds: List<Int>,
    fallbackIcon: FallbackIcon = FallbackIcon.BUILDING,
    size: Dp = 40.dp,
    slotBg: Color? = null,
    borderColor: Color? = null,
) {
    val palette = ClashTheme.colors
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.toPx().roundToInt().coerceAtLeast(32) }
    val bmp: Bitmap? = remember(iconIds, px) {
        val icons = WidgetIcons.get(context)
        iconIds.firstNotNullOfOrNull { icons.bitmap(it.toString(), px) }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size),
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
            tint = palette.textSecondary,
            modifier = Modifier.size(size * 0.72f),
        )
    }
}

@Composable
fun AssetArtworkIcon(
    assetName: String,
    @DrawableRes fallbackRes: Int,
    size: Dp = 20.dp,
    tintFallback: Color = Color.Unspecified,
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

/**
 * Loads and caches a remote Clan Badge or League Icon PNG asynchronously via [RemoteImageCache],
 * falling back cleanly to a local CoC artwork asset while offline or loading.
 */
@Composable
fun RemoteBadgeImage(
    url: String?,
    assetFallbackName: String,
    @DrawableRes fallbackRes: Int,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var remoteBmp by remember(url) { mutableStateOf(RemoteImageCache.getMemoryCached(url)) }
    LaunchedEffect(url) {
        if (!url.isNullOrBlank() && remoteBmp == null) {
            remoteBmp = RemoteImageCache.getOrLoad(context, url)
        }
    }
    if (remoteBmp != null) {
        Image(
            bitmap = remoteBmp!!.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    } else {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            AssetArtworkIcon(assetName = assetFallbackName, fallbackRes = fallbackRes, size = size)
        }
    }
}

@Composable
fun <T> SegmentedPillBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    ClashSegmentedBar(
        items = items,
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
    )
}

@Composable
fun <T> SegmentedIconPillBar(
    items: List<SegmentedTabItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    ClashSegmentedBar(
        tabItems = items,
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
    )
}

/**
 * Hairline-structured borderless upgrade job row matching Obsidian Command clarity.
 */
@Composable
fun UpgradeJobRow(
    row: WidgetRow,
    @Suppress("UNUSED_PARAMETER") zh: Boolean = false,
    accentColor: Color,
) {
    val palette = ClashTheme.colors
    val waste = row.wasteWarning
    val isRunning = row.kind == RowKind.RUNNING
    val barColor = when {
        waste != null -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
        row.kind == RowKind.COMPLETED -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        else -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
    }
    val pctInt = (row.progress * 100f).roundToInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            GameItemIcon(
                iconIds = row.iconIds,
                fallbackIcon = row.fallbackIcon,
                size = 40.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isRunning && !row.levelText.isNullOrBlank()) {
                        val lvText = if (row.showArrow) "→${row.levelText}" else row.levelText
                        Text(
                            text = lvText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                        )
                    }
                    if (row.goblin) {
                        MicroPill(
                            text = row.strings.goblinTag,
                            bgColor = ClashEmerald.copy(alpha = 0.14f),
                            textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                        )
                    }
                    if (row.helperRecurrent) {
                        MicroPill(
                            text = stringResource(R.string.recur_tag),
                            bgColor = ClashGold.copy(alpha = 0.16f),
                            textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                            iconRes = R.drawable.ic_recurrent,
                        )
                    }
                }

                if (isRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClashProgressBar(
                            progress = row.progress,
                            topColor = barColor,
                            height = 5.dp,
                            modifier = Modifier.weight(1f),
                        )
                        val metaText = buildString {
                            row.finishClock?.let { append(it) }
                            if (!row.finishClock.isNullOrBlank()) append(" · ")
                            append("$pctInt%")
                        }
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                            maxLines = 1,
                        )
                    }
                } else {
                    Text(
                        text = row.staticStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (row.kind == RowKind.COMPLETED) {
                            if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        } else palette.textSecondary,
                    )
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
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 13.5.sp,
                    ),
                    color = when {
                        waste != null -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
                        row.kind == RowKind.COMPLETED -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        row.kind == RowKind.IDLE -> palette.textSecondary
                        else -> palette.textPrimary
                    },
                )
                if (row.button == RowButton.APPRENTICE || row.button == RowButton.LAB_ASSISTANT) {
                    Text(
                        text = stringResource(R.string.helper_active),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (palette.isDark) ClashGoldBright else ClashGold,
                    )
                }
                if (waste != null) {
                    Text(
                        text = waste.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                    )
                }
            }
        }

        if (isRunning && waste != null) {
            val wallStr = row.strings.formatDurationShort(waste.wastedWallSec)
            val savedStr = row.strings.formatDurationShort(waste.wastedSavedSec)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ClashCrimson.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_spark),
                    contentDescription = null,
                    tint = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.waste_alert_detail, wallStr, savedStr),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                )
            }
        }
    }
}

@Composable
fun VisualWidgetPreviewCard(
    model: WidgetModel,
    themeStyle: WidgetThemeStyle,
    countdownStyle: CountdownStyle,
    @Suppress("UNUSED_PARAMETER") zh: Boolean = false,
    availableAccountsCount: Int = 1,
    previewModels: List<WidgetModel> = emptyList(),
    onSelectPreviewAccount: ((String) -> Unit)? = null,
    online: OnlineAccountSnapshot? = null,
    onlineByTag: Map<String, OnlineAccountSnapshot?> = emptyMap(),
) {
    val bgBrush = when (themeStyle) {
        WidgetThemeStyle.DARK_SLATE -> Brush.verticalGradient(listOf(ClashSlateTop, ClashSlateBottom))
        WidgetThemeStyle.CLASSIC_WOOD, WidgetThemeStyle.COMPACT_TOP3 ->
            Brush.verticalGradient(listOf(ClashWoodTop, ClashOak, ClashWoodBottom))
    }
    val borderColor = when (themeStyle) {
        WidgetThemeStyle.DARK_SLATE -> Color(0xFF39414E)
        WidgetThemeStyle.CLASSIC_WOOD, WidgetThemeStyle.COMPACT_TOP3 -> Color(0xFF2B1D13)
    }

    val headerBadge = model.townHall?.let { " ${model.strings.thShort(it)}" }
        ?: model.builderHall?.let { " ${model.strings.bhShort(it)}" }
        ?: ""
    val updateLabel = model.exportedAt?.let {
        WidgetRenderer.formatUpdateLabel(it, multi = false, strings = model.strings)
    }
    val headerSub = listOfNotNull(
        model.accountTag?.takeIf { it.isNotBlank() },
        online?.player?.clan?.name?.takeIf { it.isNotBlank() },
        updateLabel,
    ).joinToString(" · ").takeIf { it.isNotEmpty() }

    val nowSec = remember(model.exportedAt, online?.fetchedAt) { System.currentTimeMillis() / 1000 }
    val priorityAlerts = remember(model, online, nowSec) {
        PriorityAlerts.evaluate(model, online, nowSec, model.strings).take(3)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .border(1.2.dp, borderColor, RoundedCornerShape(18.dp))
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
                            fontFamily = ClashDisplayFont,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (headerBadge.isNotEmpty()) {
                            Text(
                                text = headerBadge,
                                color = ClashGoldBright,
                                fontFamily = ClashDisplayFont,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (headerSub != null) {
                        Text(
                            text = headerSub,
                            color = Color(0xFFE9DCC8),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (priorityAlerts.isEmpty() && model.hasData && model.idleBuildersCount > 0) {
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
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_settings),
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

            if (priorityAlerts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    priorityAlerts.forEach { alert ->
                        val (bgTop, bgBot, txtColor) = when (alert.severity) {
                            AlertSeverity.CRITICAL -> Triple(Color(0xFFEB5747), Color(0xFFC63226), Color.White)
                            AlertSeverity.WARNING -> Triple(Color(0xFFFFD966), Color(0xFFE49D20), Color(0xFF3A2008))
                            AlertSeverity.READY -> Triple(Color(0xFF7BD138), Color(0xFF489E15), Color.White)
                            AlertSeverity.INFO -> Triple(Color(0xFF489AF7), Color(0xFF2366C9), Color.White)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = alert.shortChipText,
                                color = txtColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                    }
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
                    buildList {
                        addAll(model.top3Rows)
                        if (model.hasLaboratory && model.labRow.kind == RowKind.IDLE && none { it.name == model.labRow.name }) {
                            add(model.labRow)
                        } else if (model.hasPetHouse && model.petRow.kind == RowKind.IDLE && none { it.name == model.petRow.name }) {
                            add(model.petRow)
                        }
                    }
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

            val tabsToShow = previewModels.takeIf { it.size > 1 }
            if (tabsToShow != null || availableAccountsCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF23160D))
                        .horizontalScroll(rememberScrollState())
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val items = tabsToShow ?: listOf(model)
                    items.forEach { m ->
                        val active = m.accountTag == model.accountTag
                        val tabOnline = m.accountTag?.let { onlineByTag[it] }
                        val urgency = PriorityAlerts.accountUrgency(m, tabOnline, nowSec)
                        val dot = if (urgency == AlertSeverity.CRITICAL || urgency == AlertSeverity.WARNING) "● " else ""
                        val sub = listOfNotNull(
                            m.townHall?.let { m.strings.thShort(it) },
                            m.accountTag,
                        ).joinToString(" · ")
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (active) Brush.verticalGradient(listOf(Color(0xFFFFD966), Color(0xFFE49D20)))
                                    else Brush.verticalGradient(listOf(Color(0xFF3A2618), Color(0xFF291A10))),
                                )
                                .then(
                                    if (onSelectPreviewAccount != null && m.accountTag != null) {
                                        Modifier.clickable { onSelectPreviewAccount(m.accountTag) }
                                    } else Modifier,
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = dot + m.playerName,
                                color = if (active) Color(0xFF3A2008) else Color(0xFFFFF7E6),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            if (sub.isNotEmpty()) {
                                Text(
                                    text = sub,
                                    color = if (active) Color(0xFF664010) else Color(0xFFC4AF92),
                                    fontSize = 8.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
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
            .background(if (row.kind == RowKind.RUNNING) Color(0xFF2B1E14) else Color(0xFF33261B)),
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
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GameItemIcon(
                iconIds = row.iconIds,
                fallbackIcon = row.fallbackIcon,
                size = 18.dp,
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
