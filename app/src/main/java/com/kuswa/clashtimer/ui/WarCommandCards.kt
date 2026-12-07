package com.kuswa.clashtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.ClanGamesResponse
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.OnlineClan
import com.kuswa.clashtimer.core.OnlineCwlMemberStat
import com.kuswa.clashtimer.core.OnlineCwlStanding
import com.kuswa.clashtimer.core.OnlineRaidDistrict
import com.kuswa.clashtimer.core.OnlineRaidHistoryItem
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.OnlineWarEnemyBase
import com.kuswa.clashtimer.core.WarLogResponse
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.GameCatalogLoader
import com.kuswa.clashtimer.data.OnlineApiClient
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun EnemyCleanupBoardSection(
    enemyBases: List<OnlineWarEnemyBase>,
    strings: CoreStrings,
) {
    if (enemyBases.isEmpty()) return
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    var expanded by remember { mutableStateOf(false) }
    val remainingTargets = remember(enemyBases) { enemyBases.count { it.bestStars < 3 } }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (zh) "敌方残局分刀板 (未三星 $remainingTargets/${enemyBases.size})"
                else "Enemy Cleanup Board ($remainingTargets/${enemyBases.size} un-tripled)",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (expanded) "▲" else "▼",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                enemyBases.forEach { b ->
                    val starsText = "★".repeat(b.bestStars.coerceIn(0, 3)) +
                        "☆".repeat((3 - b.bestStars).coerceIn(0, 3))
                    val tone = when {
                        b.bestStars >= 3 -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        b.bestStars >= 1 -> if (palette.isDark) ClashGoldBright else ClashAmberWarn
                        else -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardInnerBg)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AssetArtworkIcon(
                            assetName = ArmyCatalog.townHallIcon(b.townHallLevel),
                            fallbackRes = R.drawable.ic_cat_building,
                            size = 18.dp,
                        )
                        Text(
                            text = "#${b.mapPosition} · ${b.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = starsText,
                            style = MaterialTheme.typography.labelMedium,
                            color = tone,
                        )
                        Text(
                            text = "${b.bestDestruction.toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OpponentScoutSection(
    opponentTag: String?,
    opponentName: String?,
    settings: OnlineSettings,
    zh: Boolean,
) {
    if (opponentTag.isNullOrBlank()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    var expanded by remember(opponentTag) { mutableStateOf(false) }
    var loading by remember(opponentTag) { mutableStateOf(false) }
    var warLog by remember(opponentTag) { mutableStateOf<WarLogResponse?>(null) }
    var errorMsg by remember(opponentTag) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    expanded = !expanded
                    if (expanded && warLog == null && !loading) {
                        loading = true
                        scope.launch {
                            OnlineApiClient.fetchWarLog(context, opponentTag, settings)
                                .onSuccess { warLog = it; errorMsg = null }
                                .onFailure { errorMsg = it.message }
                            loading = false
                        }
                    }
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (zh) "战前对手侦察 (${opponentName ?: opponentTag})" else "Opponent Scout (${opponentName ?: opponentTag})",
                style = MaterialTheme.typography.labelLarge,
                color = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (expanded) "▲" else "▼",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
            )
        }
        AnimatedVisibility(visible = expanded) {
            when {
                loading -> Text(
                    text = if (zh) "正在读取对手公开战绩…" else "Loading opponent war log…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                errorMsg != null -> Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                )
                warLog?.isPrivate == true -> Text(
                    text = if (zh) "对手部落战日志设为私密，无法公开侦察" else "Opponent war log is private",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                warLog != null -> {
                    val wl = warLog!!
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatMiniBox(
                                label = if (zh) "近20场胜负" else "Recent W/L/T",
                                value = "${wl.wins}W-${wl.losses}L-${wl.ties}T",
                                modifier = Modifier.weight(1f),
                            )
                            StatMiniBox(
                                label = if (zh) "胜率 / 摧毁率" else "Win% / Avg%",
                                value = "${wl.winRatePct}% · ${wl.avgDestruction}%",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        wl.items.take(5).forEach { w ->
                            val badge = when (w.result) {
                                "win" -> (if (zh) "胜" else "W") to (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
                                "lose" -> (if (zh) "负" else "L") to (if (palette.isDark) ClashCrimsonBright else ClashCrimson)
                                else -> (if (zh) "平" else "T") to palette.textSecondary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.cardInnerBg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MicroPill(
                                    text = badge.first,
                                    bgColor = badge.second.copy(alpha = 0.16f),
                                    textColor = badge.second,
                                )
                                Text(
                                    text = "vs ${w.opponentName} (${w.teamSize}v${w.teamSize})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${w.clanStars}★:${w.opponentStars}★",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary,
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
fun CwlStandingsCard(
    season: String?,
    warLeagueName: String?,
    standings: List<OnlineCwlStanding>,
    bonusCandidates: List<OnlineCwlMemberStat>,
    zh: Boolean,
) {
    if (standings.isEmpty()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val catalog = remember(context) { GameCatalogLoader.get(context) }
    val leagueInfo = remember(warLeagueName) { catalog.warLeague(warLeagueName) }
    val promos = leagueInfo?.promotions ?: 1
    val demos = leagueInfo?.demotions ?: 2
    var showBonus by remember { mutableStateOf(false) }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "CWL 小组积分榜" else "CWL Group Standings",
            accentColor = ClashGold,
            assetName = ArmyCatalog.ICON_CWL,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = season ?: warLeagueName,
            badgeColor = ClashGold,
        )
        standings.forEachIndexed { idx, row ->
            val rank = idx + 1
            val isPromo = rank <= promos
            val isDemo = rank > standings.size - demos && standings.size >= 4
            val zoneColor = when {
                isPromo -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                isDemo -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
                else -> palette.textSecondary
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (row.isOurClan) ClashGold.copy(alpha = 0.14f) else palette.cardInnerBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = zoneColor,
                )
                RemoteBadgeImage(
                    url = row.badgeUrl,
                    assetFallbackName = ArmyCatalog.ICON_CWL,
                    fallbackRes = R.drawable.ic_shield,
                    size = 20.dp,
                )
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (row.isOurClan) FontWeight.Bold else FontWeight.Medium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${row.warsWon}W",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                )
                Text(
                    text = "${row.stars}★",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                )
                Text(
                    text = "${row.destruction.toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                )
            }
        }
        if (bonusCandidates.isNotEmpty()) {
            ClashDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showBonus = !showBonus }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val minBonuses = leagueInfo?.minBonuses?.let { " (保底${it}席)" } ?: ""
                Text(
                    text = if (zh) "额外奖章推荐榜$minBonuses" else "Bonus Medal Candidates",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
                Text(text = if (showBonus) "▲" else "▼", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
            }
            AnimatedVisibility(visible = showBonus) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bonusCandidates.take(12).forEachIndexed { idx, m ->
                        val thPrefix = if (zh) "${m.townHallLevel}本" else "TH${m.townHallLevel}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardInnerBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary,
                            )
                            Text(
                                text = "${m.name} ($thPrefix)",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${m.stars}★ · ${m.attacksUsed}/${m.attacksPossible}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (palette.isDark) ClashGoldBright else ClashGold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RaidDistrictsAndHistorySection(
    currentDistricts: List<OnlineRaidDistrict>,
    recentSeasons: List<OnlineRaidHistoryItem>,
    zh: Boolean,
) {
    val palette = ClashTheme.colors
    if (currentDistricts.isNotEmpty()) {
        ClashDivider()
        Text(
            text = if (zh) "当前进攻目标子区进度" else "Current Enemy Districts",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            currentDistricts.forEach { d ->
                val done = d.destructionPercent >= 100
                val barColor = if (done) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashGoldBright else ClashAmberWarn
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${d.districtName} (CH${d.hallLevel})",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${d.destructionPercent}% · ${d.attackCount}${if (zh) "刀" else " atk"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = barColor,
                    )
                }
            }
        }
    }
    if (recentSeasons.size > 1) {
        ClashDivider()
        val fmt = remember(zh) {
            DateTimeFormatter.ofPattern(if (zh) "MM/dd" else "MMM d", if (zh) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH)
        }
        Text(
            text = if (zh) "近 ${recentSeasons.size} 周突袭趋势" else "Recent ${recentSeasons.size} Raid Weekends",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            recentSeasons.forEach { s ->
                val dt = s.startTime?.let { fmt.format(Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault())) } ?: "-"
                val medals = s.offensiveReward * s.playerAttacksUsed + s.defensiveReward
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(dt, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = if (zh) "个人 ${s.playerAttacksUsed}刀 · ${formatCompactNumber(s.playerLooted)}金"
                        else "${s.playerAttacksUsed} atk · ${formatCompactNumber(s.playerLooted)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (medals > 0) {
                        Text(
                            text = "~$medals",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (palette.isDark) ClashGoldBright else ClashGold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClanWarLogCard(
    clanTag: String?,
    settings: OnlineSettings,
    zh: Boolean,
) {
    if (clanTag.isNullOrBlank()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var loading by remember(clanTag) { mutableStateOf(false) }
    var warLog by remember(clanTag) { mutableStateOf<WarLogResponse?>(null) }
    var errorMsg by remember(clanTag) { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableStateOf(0) }

    LaunchedEffect(clanTag, refreshNonce) {
        loading = true
        OnlineApiClient.fetchWarLog(context, clanTag, settings, forceRefresh = refreshNonce > 0)
            .onSuccess { warLog = it; errorMsg = null }
            .onFailure { errorMsg = it.message }
        loading = false
    }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "本部落近期战绩" else "Clan War Log",
            accentColor = ClashGold,
            assetName = ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            trailing = {
                ClashButton(
                    onClick = { refreshNonce += 1 },
                    enabled = !loading,
                    tone = ClashButtonTone.OAK,
                    compact = true,
                ) {
                    Text(if (loading) "…" else "↻")
                }
            },
        )
        when {
            loading && warLog == null -> Text(if (zh) "加载中…" else "Loading…", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            errorMsg != null && warLog == null -> Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            warLog?.isPrivate == true -> Text(
                text = if (zh) "部落战日志当前为私密状态" else "Clan war log is set to private",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            warLog != null -> {
                val wl = warLog!!
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMiniBox(if (zh) "胜 / 负 / 平" else "W / L / T", "${wl.wins} / ${wl.losses} / ${wl.ties}", Modifier.weight(1f))
                    StatMiniBox(if (zh) "胜率 · 均摧毁" else "Win% · Avg%", "${wl.winRatePct}% · ${wl.avgDestruction}%", Modifier.weight(1f))
                }
                wl.items.take(8).forEach { w ->
                    val badge = when (w.result) {
                        "win" -> (if (zh) "胜" else "W") to (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
                        "lose" -> (if (zh) "负" else "L") to (if (palette.isDark) ClashCrimsonBright else ClashCrimson)
                        else -> (if (zh) "平" else "T") to palette.textSecondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardInnerBg)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MicroPill(badge.first, badge.second.copy(alpha = 0.16f), badge.second)
                        Text(
                            text = "vs ${w.opponentName} (${w.teamSize}v${w.teamSize})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${w.clanStars}★:${w.opponentStars}★ (${w.clanDestruction.toInt()}%)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClanGamesTrackerCard(
    clanTag: String?,
    settings: OnlineSettings,
    strings: CoreStrings,
) {
    if (clanTag.isNullOrBlank()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    var resp by remember(clanTag) { mutableStateOf<ClanGamesResponse?>(null) }
    var loading by remember(clanTag) { mutableStateOf(false) }

    LaunchedEffect(clanTag) {
        loading = true
        OnlineApiClient.fetchClanGames(context, clanTag, settings).onSuccess { resp = it }
        loading = false
    }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "部落竞赛积分增量追踪" else "Clan Games Tracker",
            accentColor = ClashEmerald,
            assetName = ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_spark,
            badgeText = resp?.month,
            badgeColor = ClashEmerald,
        )
        val members = resp?.members.orEmpty()
        if (loading && resp == null) {
            Text(if (zh) "加载中…" else "Loading…", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        } else if (members.isEmpty()) {
            Text(
                text = if (zh) "尚无本月对比快照。每次同步在线数据会自动记录全天基线，竞赛期间可在此查看成员积分增量。"
                else "No monthly snapshots yet. Syncing online data automatically records daily Games Champion baselines.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            Text(
                text = if (zh) "已追踪成员本月累计增量: ${formatNumber(resp?.totalClanPoints ?: 0)} 分"
                else "Tracked monthly delta: ${formatNumber(resp?.totalClanPoints ?: 0)} pts",
                style = MaterialTheme.typography.labelLarge,
                color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
            )
            members.take(15).forEach { m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${m.name} (${strings.thShort(m.townHall)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "+${formatNumber(m.deltaPoints)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = if (palette.isDark) ClashGoldBright else ClashGold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClanRosterAndExternalCard(
    clan: OnlineClan?,
    strings: CoreStrings,
) {
    if (clan == null) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    var showRoster by remember { mutableStateOf(false) }
    var sortByDonations by remember { mutableStateOf(true) }

    if (clan.capitalDistricts.isNotEmpty() || clan.memberRoster.isNotEmpty()) {
        ClashCard {
            SectionHeaderRow(
                title = if (zh) "都城详情与成员名册" else "Capital Districts & Roster",
                accentColor = ClashRoyalBlue,
                assetName = ArmyCatalog.ICON_CAPITAL_GOLD,
                fallbackIconRes = R.drawable.ic_shield,
            )
            if (clan.capitalDistricts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    clan.capitalDistricts.forEach { d ->
                        ClashBadge(
                            text = "${d.name} Lv.${d.level}",
                            bgColor = palette.slotBg,
                            textColor = palette.textPrimary,
                        )
                    }
                }
            }
            if (clan.memberRoster.isNotEmpty()) {
                ClashDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showRoster = !showRoster }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (zh) "部落成员列表 (${clan.memberRoster.size}人)" else "Member Roster (${clan.memberRoster.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                    )
                    Text(text = if (showRoster) "▲" else "▼", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                }
                AnimatedVisibility(visible = showRoster) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ClashChoiceChip(
                                label = if (zh) "按捐兵排序" else "By Donations",
                                selected = sortByDonations,
                                onClick = { sortByDonations = true },
                                activeTone = ClashButtonTone.GOLD,
                            )
                            ClashChoiceChip(
                                label = if (zh) "按杯数排序" else "By Trophies",
                                selected = !sortByDonations,
                                onClick = { sortByDonations = false },
                                activeTone = ClashButtonTone.ROYAL_BLUE,
                            )
                        }
                        val sorted = remember(clan.memberRoster, sortByDonations) {
                            if (sortByDonations) clan.memberRoster.sortedByDescending { it.donations }
                            else clan.memberRoster.sortedByDescending { it.trophies }
                        }
                        sorted.forEach { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.cardInnerBg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AssetArtworkIcon(
                                    assetName = ArmyCatalog.townHallIcon(m.townHallLevel),
                                    fallbackRes = R.drawable.ic_cat_building,
                                    size = 18.dp,
                                )
                                Text(
                                    text = m.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (sortByDonations) "${m.donations}/${m.donationsReceived}" else "${m.trophies}🏆",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
            val cleanTag = clan.tag.removePrefix("#")
            ClashDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ClashButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.clashofstats.com/clans/$cleanTag/summary"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Clash of Stats", maxLines = 1)
                }
                Spacer(Modifier.width(2.dp))
                ClashButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://clashspot.net/en/clan/$cleanTag/view"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("ClashSpot", maxLines = 1)
                }
            }
        }
    }
}
