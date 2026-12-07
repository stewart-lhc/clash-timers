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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.core.CalendarEventKind
import com.kuswa.clashtimer.core.CalendarEventStatus
import com.kuswa.clashtimer.core.EventsMetaResponse
import com.kuswa.clashtimer.core.GameCalendar
import com.kuswa.clashtimer.core.OnlineFormat
import com.kuswa.clashtimer.core.OnlineRaidSnapshot
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MaintenanceBanner(zh: Boolean) {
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
            text = if (zh) "官方维护" else "MAINTENANCE",
            bgColor = ClashAmberWarn,
            textColor = androidx.compose.ui.graphics.Color(0xFF1E1404),
        )
        Text(
            text = if (zh) "Supercell 服务器正在维护，本地计时不受影响" else "Supercell servers are under maintenance. Local timers remain active.",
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
    zh: Boolean,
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
            val label = eventShortLabel(ev.kind, zh)
            val timeStr = OnlineFormat.formatShortTimeLeft(ev.secondsLeft, zh)
            val urgent = (ev.kind == CalendarEventKind.GOLD_PASS && ev.secondsLeft <= 48 * 3600L) ||
                (ev.kind == CalendarEventKind.TRADER_RESET && ev.secondsLeft <= 12 * 3600L)
            val accent = when {
                ev.isActiveNow -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                urgent -> if (palette.isDark) ClashGoldBright else ClashAmberWarn
                else -> palette.textSecondary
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
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = if (ev.isActiveNow) (if (zh) "进行·余$timeStr" else "Live·$timeStr") else timeStr,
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(blue.copy(alpha = 0.14f))
                        .border(0.75.dp, blue.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSheet)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = if (zh) "官方资讯 ($newsCount)" else "News ($newsCount)",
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
    zh: Boolean,
    refreshing: Boolean,
    onRefreshMeta: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val events = remember(now / 60L, eventsMeta?.goldPass?.endTime, raid?.state, raid?.endTime) {
        GameCalendar.evaluateAll(now, eventsMeta?.goldPass?.endTime, raid)
    }
    val dateFmt = remember(zh) {
        DateTimeFormatter.ofPattern(if (zh) "MM-dd HH:mm" else "MMM d HH:mm", if (zh) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH)
    }

    ClashDialog(
        onDismissRequest = onDismiss,
        title = if (zh) "活动日历与官方资讯" else "Events Calendar & Official News",
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClashButton(
                    onClick = onRefreshMeta,
                    enabled = !refreshing,
                    tone = ClashButtonTone.ROYAL_BLUE,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (refreshing) (if (zh) "刷新中…" else "Refreshing…") else (if (zh) "刷新资讯" else "Refresh"))
                }
                ClashButton(
                    onClick = onDismiss,
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (zh) "关闭" else "Close")
                }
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
                val dateLabel = dateFmt.format(Instant.ofEpochSecond(ev.targetEpochSec).atZone(ZoneId.systemDefault()))
                val timeStr = OnlineFormat.formatShortTimeLeft(ev.secondsLeft, zh)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = eventFullLabel(ev.kind, zh),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = (if (ev.isActiveNow) (if (zh) "结束于 " else "Ends ") else (if (zh) "开始/刷新于 " else "Starts ")) + dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                    MicroPill(
                        text = if (ev.isActiveNow) (if (zh) "进行中 · $timeStr" else "Active · $timeStr") else timeStr,
                        bgColor = accent.copy(alpha = 0.16f),
                        textColor = accent,
                    )
                }
            }

            val news = eventsMeta?.news.orEmpty()
            if (news.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                ClashDivider()
                Text(
                    text = if (zh) "官方博客最新动态" else "Official Clash of Clans Blog",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                )
                news.take(8).forEach { article ->
                    val pubDate = if (article.publishedAt > 0L) {
                        dateFmt.format(Instant.ofEpochSecond(article.publishedAt).atZone(ZoneId.systemDefault()))
                    } else ""
                    Column(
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
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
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
                }
            }
        }
    }
}

private fun eventShortLabel(kind: CalendarEventKind, zh: Boolean): String = when (kind) {
    CalendarEventKind.GOLD_PASS -> if (zh) "月卡" else "Gold Pass"
    CalendarEventKind.CWL -> if (zh) "联赛" else "CWL"
    CalendarEventKind.CLAN_GAMES -> if (zh) "竞赛" else "Games"
    CalendarEventKind.RAID_WEEKEND -> if (zh) "突袭" else "Raid"
    CalendarEventKind.TRADER_RESET -> if (zh) "商人" else "Trader"
}

private fun eventFullLabel(kind: CalendarEventKind, zh: Boolean): String = when (kind) {
    CalendarEventKind.GOLD_PASS -> if (zh) "黄金令牌赛季 (Gold Pass)" else "Gold Pass Season"
    CalendarEventKind.CWL -> if (zh) "部落对战联赛 (每月1日)" else "Clan War League (1st–11th)"
    CalendarEventKind.CLAN_GAMES -> if (zh) "部落竞赛 (每月22日)" else "Clan Games (22nd–28th)"
    CalendarEventKind.RAID_WEEKEND -> if (zh) "都城突袭周末 (周五–周一)" else "Capital Raid Weekend"
    CalendarEventKind.TRADER_RESET -> if (zh) "商人周商店刷新 (每周二)" else "Trader Weekly Reset (Tue)"
}
