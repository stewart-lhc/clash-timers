package com.kuswa.clashtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ClashAmberWarn.copy(alpha = if (palette.isDark) 0.18f else 0.12f))
            .border(0.75.dp, ClashAmberWarn.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        MicroPill(
            text = stringResource(R.string.maintenance_badge),
            bgColor = ClashAmberWarn,
            textColor = Color(0xFF1E1404),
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
                (ev.kind == CalendarEventKind.TRADER_RESET && ev.secondsLeft <= 12 * 3600L)
            val accent = when {
                ev.isActiveNow -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                urgent -> if (palette.isDark) ClashGoldBright else ClashAmberWarn
                else -> palette.textSecondary
            }
            val (iconRes, assetName) = when (ev.kind) {
                CalendarEventKind.GOLD_PASS -> R.drawable.ic_star_filled to ArmyCatalog.ICON_GOLD_PASS
                CalendarEventKind.CWL -> R.drawable.ic_trophy to ArmyCatalog.ICON_CWL
                CalendarEventKind.CLAN_GAMES -> R.drawable.ic_calendar to ArmyCatalog.ICON_CLAN_GAMES
                CalendarEventKind.RAID_WEEKEND -> R.drawable.ic_sword to ArmyCatalog.ICON_RAID_ATTACK
                CalendarEventKind.TRADER_RESET -> R.drawable.ic_gem to ArmyCatalog.ICON_TRADER
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardBg)
                    .border(0.75.dp, if (ev.isActiveNow || urgent) accent.copy(alpha = 0.45f) else palette.cardBorder, RoundedCornerShape(10.dp))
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
                val blue = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(blue.copy(alpha = 0.14f))
                        .border(0.75.dp, blue.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSheet)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_news),
                        contentDescription = null,
                        tint = blue,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.event_news_chip, newsCount),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = blue,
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
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val events = remember(now / 60L, eventsMeta?.goldPass?.endTime, raid?.state, raid?.endTime) {
        GameCalendar.evaluateAll(now, eventsMeta?.goldPass?.endTime, raid)
    }

    ClashDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.events_dialog_title),
        confirmButton = {
            ClashButton(
                onClick = onDismiss,
                tone = ClashButtonTone.GOLD,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.btn_close))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            events.forEach { ev ->
                val accent = if (ev.isActiveNow) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashGoldBright else ClashGold
                }
                val dateLabel = strings.formatDateShort(ev.targetEpochSec)
                val timeStr = strings.formatShortTimeLeft(ev.secondsLeft)
                val (evIcon, evAsset) = when (ev.kind) {
                    CalendarEventKind.GOLD_PASS -> R.drawable.ic_star_filled to ArmyCatalog.ICON_GOLD_PASS
                    CalendarEventKind.CWL -> R.drawable.ic_trophy to ArmyCatalog.ICON_CWL
                    CalendarEventKind.CLAN_GAMES -> R.drawable.ic_calendar to ArmyCatalog.ICON_CLAN_GAMES
                    CalendarEventKind.RAID_WEEKEND -> R.drawable.ic_sword to ArmyCatalog.ICON_RAID_ATTACK
                    CalendarEventKind.TRADER_RESET -> R.drawable.ic_gem to ArmyCatalog.ICON_TRADER
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = evAsset,
                        fallbackRes = evIcon,
                        size = 20.dp,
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
                Spacer(Modifier.width(4.dp))
                ClashDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_news),
                        contentDescription = null,
                        tint = if (palette.isDark) ClashGoldBright else ClashGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.event_blog_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) ClashGoldBright else ClashGold,
                    )
                }
                news.take(8).forEach { article ->
                    val pubDate = if (article.publishedAt > 0L) strings.formatDateShort(article.publishedAt) else ""
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.cardInnerBg)
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(article.url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(article.category.takeIf { it.isNotBlank() }, pubDate.takeIf { it.isNotBlank() })
                                    .joinToString(" · "),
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
private fun eventShortLabel(kind: CalendarEventKind): String = when (kind) {
    CalendarEventKind.GOLD_PASS -> stringResource(R.string.event_short_gold_pass)
    CalendarEventKind.CWL -> stringResource(R.string.event_short_cwl)
    CalendarEventKind.CLAN_GAMES -> stringResource(R.string.event_short_clan_games)
    CalendarEventKind.RAID_WEEKEND -> stringResource(R.string.event_short_raid)
    CalendarEventKind.TRADER_RESET -> stringResource(R.string.event_short_trader)
}

@Composable
private fun eventFullLabel(kind: CalendarEventKind): String = when (kind) {
    CalendarEventKind.GOLD_PASS -> stringResource(R.string.event_full_gold_pass)
    CalendarEventKind.CWL -> stringResource(R.string.event_full_cwl)
    CalendarEventKind.CLAN_GAMES -> stringResource(R.string.event_full_clan_games)
    CalendarEventKind.RAID_WEEKEND -> stringResource(R.string.event_full_raid)
    CalendarEventKind.TRADER_RESET -> stringResource(R.string.event_full_trader)
}
