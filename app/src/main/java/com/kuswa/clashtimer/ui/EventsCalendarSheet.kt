package com.kuswa.clashtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.CalendarEventKind
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.EnglishCoreStrings
import com.kuswa.clashtimer.core.EventsMetaResponse
import com.kuswa.clashtimer.core.GameCalendar
import com.kuswa.clashtimer.core.OnlineRaidSnapshot
import com.kuswa.clashtimer.core.SeasonalEventItem
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme

@Composable
fun MaintenanceBanner(@Suppress("UNUSED_PARAMETER") zh: Boolean = false) {
    val palette = ClashTheme.colors
    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(brandGold.copy(alpha = if (palette.isDark) 0.14f else 0.10f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        MicroPill(
            text = stringResource(R.string.maintenance_badge),
            bgColor = brandGold,
            textColor = if (palette.isDark) Color(0xFF14161A) else Color.White,
            iconRes = R.drawable.ic_warning,
        )
        Text(
            text = stringResource(R.string.maintenance_desc),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun EventCycleStrip(
    now: Long,
    eventsMeta: EventsMetaResponse?,
    raid: OnlineRaidSnapshot?,
    strings: CoreStrings = EnglishCoreStrings,
    onOpenSheet: () -> Unit,
) {
    val palette = ClashTheme.colors
    val events = remember(now / 60L, eventsMeta?.goldPass?.endTime, raid?.state, raid?.endTime) {
        GameCalendar.evaluateAll(now, eventsMeta?.goldPass?.endTime, raid)
    }
    val newsCount = eventsMeta?.news?.size ?: 0

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        items(events, key = { it.kind.name }) { ev ->
            val label = eventShortLabel(ev.kind)
            val timeStr = strings.formatShortTimeLeft(ev.secondsLeft)
            val urgent = (ev.kind == CalendarEventKind.GOLD_PASS && ev.secondsLeft <= 48 * 3600L) ||
                (ev.kind == CalendarEventKind.RANKED_TOURNAMENT && ev.isActiveNow && ev.secondsLeft <= 12 * 3600L) ||
                (ev.kind == CalendarEventKind.TRADER_RESET && ev.secondsLeft <= 12 * 3600L)
            val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
            val accent = when {
                ev.isActiveNow || urgent -> brandGold
                else -> palette.textSecondary
            }
            val (iconRes, assetName) = when (ev.kind) {
                CalendarEventKind.GOLD_PASS -> R.drawable.ic_star_filled to ArmyCatalog.ICON_GOLD_PASS
                CalendarEventKind.CWL -> R.drawable.ic_trophy to ArmyCatalog.ICON_CWL
                CalendarEventKind.RANKED_TOURNAMENT -> R.drawable.ic_trophy to ArmyCatalog.ICON_TROPHY
                CalendarEventKind.CLAN_GAMES -> R.drawable.ic_calendar to ArmyCatalog.ICON_CLAN_GAMES
                CalendarEventKind.RAID_WEEKEND -> R.drawable.ic_sword to ArmyCatalog.ICON_RAID_ATTACK
                CalendarEventKind.TRADER_RESET -> R.drawable.ic_gem to ArmyCatalog.ICON_TRADER
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.cardBg)
                    .clickable(onClick = onOpenSheet)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                AssetArtworkIcon(
                    assetName = assetName,
                    fallbackRes = iconRes,
                    size = 16.dp,
                    tintFallback = accent,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = if (ev.isActiveNow) stringResource(R.string.event_live_rem, timeStr) else timeStr,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                )
            }
        }
        if (newsCount > 0) {
            item(key = "news_chip") {
                val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(brandGold.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenSheet)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_news),
                        contentDescription = null,
                        tint = brandGold,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.event_news_chip, newsCount),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = brandGold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun EventsCalendarDialog(
    now: Long,
    eventsMeta: EventsMetaResponse?,
    raid: OnlineRaidSnapshot?,
    strings: CoreStrings = EnglishCoreStrings,
    zh: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    val events = remember(now / 60L, eventsMeta?.goldPass?.endTime, raid?.state, raid?.endTime) {
        GameCalendar.evaluateAll(now, eventsMeta?.goldPass?.endTime, raid)
    }

    val (gameplayEvents, cosmeticEvents) = remember(now / 60L, eventsMeta?.seasonalEvents) {
        val ongoingOrUpcoming = eventsMeta?.seasonalEvents
            .orEmpty()
            .filter { it.endAt > now }
        val sortComparator = compareBy<SeasonalEventItem>(
            { if (it.startAt <= now) 0 else 1 },
            { it.startAt },
            { it.id },
        )
        val gameplay = ongoingOrUpcoming
            .filter { it.kind == "event" }
            .sortedWith(sortComparator)
        val cosmetics = ongoingOrUpcoming
            .filter { it.kind == "cosmetic" }
            .sortedWith(sortComparator)
        gameplay to cosmetics
    }
    var showCosmetics by remember { mutableStateOf(false) }

    val syncedSubtitle = eventsMeta?.fetchedAt
        ?.takeIf { it > 0L }
        ?.let { stringResource(R.string.event_synced_at, formatLibraryDateTime(it)) }

    ClashBottomSheet(
        title = stringResource(R.string.events_dialog_title),
        subtitle = syncedSubtitle,
        trailingAction = if (onRefresh != null) {
            {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.cardInnerBg)
                        .clickable(enabled = !isRefreshing, onClick = onRefresh),
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = brandGold,
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_sync),
                            contentDescription = stringResource(R.string.event_refresh_cd),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        } else {
            null
        },
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (gameplayEvents.isNotEmpty() || cosmeticEvents.isNotEmpty()) {
                val seasonLabel = (gameplayEvents.firstOrNull() ?: cosmeticEvents.firstOrNull())
                    ?.localizedSeasonTitle(zh)
                    ?.takeIf { it.isNotBlank() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_flame),
                        contentDescription = null,
                        tint = brandGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.event_seasonal_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = brandGold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (seasonLabel != null) {
                        MicroPill(
                            text = seasonLabel,
                            bgColor = brandGold.copy(alpha = 0.14f),
                            textColor = brandGold,
                        )
                    }
                }

                gameplayEvents.forEach { ev ->
                    SeasonalEventCard(
                        event = ev,
                        now = now,
                        zh = zh,
                        strings = strings,
                        compact = false,
                        onOpenUrl = { url -> openExternalUrl(context, url) },
                    )
                }

                if (cosmeticEvents.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardInnerBg.copy(alpha = 0.72f))
                            .clickable { showCosmetics = !showCosmetics }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.event_cosmetics_toggle, cosmeticEvents.size),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(
                                if (showCosmetics) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down,
                            ),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (showCosmetics) {
                        cosmeticEvents.forEach { ev ->
                            SeasonalEventCard(
                                event = ev,
                                now = now,
                                zh = zh,
                                strings = strings,
                                compact = true,
                                onOpenUrl = { url -> openExternalUrl(context, url) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                ClashDivider()
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(R.string.event_cycles_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary,
                )
            }

            events.forEach { ev ->
                val accent = if (ev.isActiveNow) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    brandGold
                }
                val dateLabel = strings.formatDateShort(ev.targetEpochSec)
                val timeStr = strings.formatShortTimeLeft(ev.secondsLeft)
                val (evIcon, evAsset) = when (ev.kind) {
                    CalendarEventKind.GOLD_PASS -> R.drawable.ic_star_filled to ArmyCatalog.ICON_GOLD_PASS
                    CalendarEventKind.CWL -> R.drawable.ic_trophy to ArmyCatalog.ICON_CWL
                    CalendarEventKind.RANKED_TOURNAMENT -> R.drawable.ic_trophy to ArmyCatalog.ICON_TROPHY
                    CalendarEventKind.CLAN_GAMES -> R.drawable.ic_calendar to ArmyCatalog.ICON_CLAN_GAMES
                    CalendarEventKind.RAID_WEEKEND -> R.drawable.ic_sword to ArmyCatalog.ICON_RAID_ATTACK
                    CalendarEventKind.TRADER_RESET -> R.drawable.ic_gem to ArmyCatalog.ICON_TRADER
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = evAsset,
                        fallbackRes = evIcon,
                        size = 24.dp,
                        tintFallback = accent,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = eventFullLabel(ev.kind),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = if (ev.isActiveNow) {
                                stringResource(R.string.event_ends_at, dateLabel)
                            } else {
                                stringResource(R.string.event_starts_at, dateLabel)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                    MicroPill(
                        text = if (ev.isActiveNow) stringResource(R.string.event_active_rem, timeStr) else timeStr,
                        bgColor = accent.copy(alpha = 0.16f),
                        textColor = accent,
                    )
                }
            }

            val news = eventsMeta?.news.orEmpty()
            if (news.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                ClashDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_news),
                        contentDescription = null,
                        tint = brandGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.event_blog_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = brandGold,
                    )
                }
                news.take(8).forEach { article ->
                    val pubDate = if (article.publishedAt > 0L) formatLibraryDate(article.publishedAt) else ""
                    val targetUrl = article.localizedUrl(zh)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.cardInnerBg)
                            .clickable { openExternalUrl(context, targetUrl) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = article.localizedTitle(zh),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(
                                    article.category.takeIf { it.isNotBlank() },
                                    pubDate.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_external_link),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonalEventCard(
    event: SeasonalEventItem,
    now: Long,
    zh: Boolean,
    strings: CoreStrings,
    compact: Boolean,
    onOpenUrl: (String) -> Unit,
) {
    val palette = ClashTheme.colors
    val isActive = event.startAt <= now
    val accent = when {
        isActive && event.kind == "event" -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        !isActive && event.kind == "event" -> if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue
        else -> if (palette.isDark) ClashGoldBright else ClashGold
    }
    val remaining = if (isActive) (event.endAt - now).coerceAtLeast(0L) else (event.startAt - now).coerceAtLeast(0L)
    val timeStr = strings.formatShortTimeLeft(remaining)
    val pillText = if (isActive) {
        stringResource(R.string.event_active_rem, timeStr)
    } else {
        stringResource(R.string.event_upcoming_in, timeStr)
    }
    val dateRange = if (event.endAt - event.startAt <= 86400L) {
        formatLibraryDate(event.startAt)
    } else {
        "${formatLibraryDate(event.startAt)} ~ ${formatLibraryDate(event.endAt)}"
    }
    val summary = event.localizedSummary(zh)
    val url = event.localizedUrl(zh)

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardInnerBg)
            .clickable(enabled = url.isNotBlank()) { onOpenUrl(url) }
            .padding(horizontal = 14.dp, vertical = if (compact) 9.dp else 11.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = event.localizedTitle(zh),
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MicroPill(
                text = pillText,
                bgColor = accent.copy(alpha = 0.16f),
                textColor = accent,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = dateRange,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                modifier = Modifier.weight(1f),
            )
            if (url.isNotBlank()) {
                Icon(
                    painter = painterResource(R.drawable.ic_external_link),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        if (!compact && summary.isNotBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@Composable
private fun eventShortLabel(kind: CalendarEventKind): String = when (kind) {
    CalendarEventKind.GOLD_PASS -> stringResource(R.string.event_short_gold_pass)
    CalendarEventKind.CWL -> stringResource(R.string.event_short_cwl)
    CalendarEventKind.RANKED_TOURNAMENT -> stringResource(R.string.event_short_ranked)
    CalendarEventKind.CLAN_GAMES -> stringResource(R.string.event_short_clan_games)
    CalendarEventKind.RAID_WEEKEND -> stringResource(R.string.event_short_raid)
    CalendarEventKind.TRADER_RESET -> stringResource(R.string.event_short_trader)
}

@Composable
private fun eventFullLabel(kind: CalendarEventKind): String = when (kind) {
    CalendarEventKind.GOLD_PASS -> stringResource(R.string.event_full_gold_pass)
    CalendarEventKind.CWL -> stringResource(R.string.event_full_cwl)
    CalendarEventKind.RANKED_TOURNAMENT -> stringResource(R.string.event_full_ranked)
    CalendarEventKind.CLAN_GAMES -> stringResource(R.string.event_full_clan_games)
    CalendarEventKind.RAID_WEEKEND -> stringResource(R.string.event_full_raid)
    CalendarEventKind.TRADER_RESET -> stringResource(R.string.event_full_trader)
}
