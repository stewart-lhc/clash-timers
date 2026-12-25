package com.kuswa.clashtimer.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.lerp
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
import com.kuswa.clashtimer.ui.theme.ClashInkDark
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
    contentPadding: PaddingValues = PaddingValues(12.dp),
    borderColor: Color? = null,
    ledgeColor: Color? = null,
    topGloss: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    ClashPanelCard(
        modifier = modifier,
        containerColor = containerColor,
        contentPadding = contentPadding,
        borderColor = borderColor,
        ledgeColor = ledgeColor,
        topGloss = topGloss,
        content = content,
    )
}

private object ShareArtCache {
    private val map = HashMap<String, Bitmap?>()

    fun getOrLoad(context: android.content.Context, key: String): Bitmap? {
        synchronized(map) {
            if (map.containsKey(key)) return map[key]
        }
        val bmp = runCatching {
            context.assets.open("share_art/$key.webp").use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
        synchronized(map) {
            map[key] = bmp
        }
        return bmp
    }
}

/**
 * Displays a bundled high-res Clash WebP from `assets/share_art/` using an in-memory cache,
 * falling back to a rich themed gradient when unavailable (such as in layout previews).
 */
@Composable
fun BundledShareArtImage(
    assetKey: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackColors: List<Color> = listOf(Color(0xFF4F311B), Color(0xFF28160B)),
) {
    val context = LocalContext.current
    val bmp = remember(assetKey) { ShareArtCache.getOrLoad(context, assetKey) }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(Brush.verticalGradient(fallbackColors)),
        )
    }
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
    val bg = ClashEmerald.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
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
 * Authentic Oct 2026 CoC in-game upgrade job row:
 * - Running: ENTIRE row IS the borderless horizontal progress bar (dark recessed track +
 *   vivid vertical gradient fill), floating 36dp artwork on the left, bold white title + level
 *   badge on the left, white countdown + cream meta on the right.
 * - Idle / Completed: clean borderless warm bar with floating 34dp artwork and crisp status.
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
    val pctInt = (row.progress * 100f).roundToInt().coerceIn(0, 100)
    val progressFrac = row.progress.coerceIn(0f, 1f)

    val timeText = when (row.kind) {
        RowKind.RUNNING -> Countdown.text(row.remaining)
        RowKind.COMPLETED -> stringResource(R.string.done_short)
        RowKind.IDLE -> stringResource(R.string.idle_short)
    }

    if (isRunning) {
        val trackColor = if (palette.isDark) Color(0xFF28201A) else Color(0xFF3E3126)
        val fillTop = when {
            waste != null -> Color(0xFFEB5349)
            accentColor == ClashEmerald || accentColor == ClashEmeraldBright -> Color(0xFF70CC1F)
            accentColor == com.kuswa.clashtimer.ui.theme.ClashElixir || accentColor == com.kuswa.clashtimer.ui.theme.ClashElixirBright -> Color(0xFFC152EA)
            accentColor == com.kuswa.clashtimer.ui.theme.ClashPetTeal || accentColor == com.kuswa.clashtimer.ui.theme.ClashPetTealBright -> Color(0xFF2FBAB0)
            accentColor == com.kuswa.clashtimer.ui.theme.ClashRoyalBlue || accentColor == com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright -> Color(0xFF429CEB)
            else -> lerp(accentColor, Color.White, 0.14f)
        }
        val fillBottom = when {
            waste != null -> Color(0xFFB01F18)
            accentColor == ClashEmerald || accentColor == ClashEmeraldBright -> Color(0xFF4BA110)
            accentColor == com.kuswa.clashtimer.ui.theme.ClashElixir || accentColor == com.kuswa.clashtimer.ui.theme.ClashElixirBright -> Color(0xFF8522BF)
            accentColor == com.kuswa.clashtimer.ui.theme.ClashPetTeal || accentColor == com.kuswa.clashtimer.ui.theme.ClashPetTealBright -> Color(0xFF168279)
            accentColor == com.kuswa.clashtimer.ui.theme.ClashRoyalBlue || accentColor == com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright -> Color(0xFF1F5EB8)
            else -> lerp(accentColor, Color.Black, 0.16f)
        }
        val barShape = RoundedCornerShape(11.dp)
        val badgeScrim = Color(0xDC221A14)
        val textShadow = androidx.compose.ui.graphics.Shadow(
            color = Color(0xB3000000),
            offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
            blurRadius = 4f,
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(barShape)
                    .background(trackColor),
            ) {
                if (progressFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFrac.coerceAtLeast(0.03f))
                            .height(46.dp)
                            .background(Brush.verticalGradient(listOf(fillTop, fillBottom))),
                    ) {
                        // Subtle Supercell top inner sheen
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .align(Alignment.TopStart)
                                .background(Color.White.copy(alpha = 0.24f)),
                        )
                        // Subtle leading-edge highlight separating fill from track
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(46.dp)
                                .align(Alignment.CenterEnd)
                                .background(Color.White.copy(alpha = 0.28f)),
                        )
                    }
                }
                // Soft right-side readability scrim so countdown stays razor-crisp even at 96%+
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(126.dp)
                        .height(46.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color(0x6617100A)),
                            ),
                        ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 9.dp),
                ) {
                    GameItemIcon(
                        iconIds = row.iconIds,
                        fallbackIcon = row.fallbackIcon,
                        size = 36.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = row.name,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 13.5.sp,
                                    shadow = textShadow,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (!row.levelText.isNullOrBlank()) {
                                val rawLv = row.levelText.trim()
                                val cleanLv = when {
                                    rawLv == "(新)" || rawLv == "（新）" -> "新"
                                    rawLv.equals("(new)", ignoreCase = true) -> "NEW"
                                    row.showArrow -> "→$rawLv"
                                    else -> rawLv
                                }
                                val isNewBadge = cleanLv == "新" || cleanLv == "NEW"
                                Text(
                                    text = cleanLv,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontSize = 10.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNewBadge) ClashGoldBright else Color(0xFFFFF8E6),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(badgeScrim)
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            if (row.goblin) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(badgeScrim),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_flame),
                                        contentDescription = row.strings.goblinTag,
                                        tint = ClashGoldBright,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                            if (row.helperRecurrent) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(badgeScrim),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_recurrent),
                                        contentDescription = stringResource(R.string.recur_tag),
                                        tint = ClashGoldBright,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                        if (row.button == RowButton.APPRENTICE || row.button == RowButton.LAB_ASSISTANT || waste != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (row.button == RowButton.APPRENTICE || row.button == RowButton.LAB_ASSISTANT) {
                                    Text(
                                        text = stringResource(R.string.helper_active),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            shadow = textShadow,
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = ClashGoldBright,
                                        maxLines = 1,
                                    )
                                }
                                if (waste != null) {
                                    Text(
                                        text = waste.badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            shadow = textShadow,
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFE5E0),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontSize = 13.sp,
                                shadow = textShadow,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        val metaText = buildString {
                            row.finishClock?.let { append(it) }
                            if (!row.finishClock.isNullOrBlank()) append(" · ")
                            append("$pctInt%")
                        }
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontSize = 10.sp,
                                shadow = textShadow,
                            ),
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFF7F2EA),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (waste != null) {
                val wallStr = row.strings.formatDurationShort(waste.wastedWallSec)
                val savedStr = row.strings.formatDurationShort(waste.wastedSavedSec)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(ClashCrimson.copy(alpha = if (palette.isDark) 0.24f else 0.13f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spark),
                        contentDescription = null,
                        tint = palette.crimsonAccent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.waste_alert_detail, wallStr, savedStr),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.crimsonAccent,
                    )
                }
            }
        }
    } else {
        val barBg = if (palette.isDark) Color(0xFF4A3C31) else Color(0xFFEDE8DF)
        val statusColor = if (row.kind == RowKind.COMPLETED) palette.emeraldAccent else palette.textSecondary
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(barBg)
                .padding(horizontal = 10.dp),
        ) {
            GameItemIcon(
                iconIds = row.iconIds,
                fallbackIcon = row.fallbackIcon,
                size = 34.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = row.staticStatus,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Medium,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = statusColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        if (row.kind == RowKind.COMPLETED) ClashEmerald.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
                        else palette.trackBg.copy(alpha = if (palette.isDark) 0.65f else 0.85f),
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                maxLines = 1,
            )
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
            .clip(RoundedCornerShape(16.dp))
            .background(bgBrush)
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
