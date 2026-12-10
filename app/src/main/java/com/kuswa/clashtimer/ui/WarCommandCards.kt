package com.kuswa.clashtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.ClanGamesResponse
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.OnlineClan
import com.kuswa.clashtimer.core.OnlineCwlMemberStat
import com.kuswa.clashtimer.core.OnlineCwlPlayerStats
import com.kuswa.clashtimer.core.OnlineCwlStanding
import com.kuswa.clashtimer.core.OnlineRaidDistrict
import com.kuswa.clashtimer.core.OnlineRaidHistoryItem
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.OnlineWarEnemyBase
import com.kuswa.clashtimer.core.ShareCardBuilder
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.WarLogResponse
import com.kuswa.clashtimer.core.containsVerifiedTag
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ExtraNames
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
import java.util.Locale

@Composable
fun EnemyCleanupBoardSection(
    enemyBases: List<OnlineWarEnemyBase>,
    @Suppress("UNUSED_PARAMETER") strings: CoreStrings,
) {
    if (enemyBases.isEmpty()) return
    val palette = ClashTheme.colors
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sword),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(R.string.war_cleanup_title, remainingTargets, enemyBases.size),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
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
    strings: CoreStrings,
    refreshNonce: Int = 0,
) {
    if (opponentTag.isNullOrBlank()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    var expanded by remember(opponentTag) { mutableStateOf(false) }
    var loading by remember(opponentTag) { mutableStateOf(false) }
    var warLog by remember(opponentTag) { mutableStateOf<WarLogResponse?>(null) }
    var failed by remember(opponentTag) { mutableStateOf(false) }

    LaunchedEffect(opponentTag, refreshNonce) {
        if (refreshNonce > 0 && expanded && !loading) {
            loading = true
            OnlineApiClient.fetchWarLog(context, opponentTag, settings, forceRefresh = true)
                .onSuccess { warLog = it; failed = false }
                .onFailure { failed = true }
            loading = false
        }
    }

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
                                .onSuccess { warLog = it; failed = false }
                                .onFailure { failed = true }
                            loading = false
                        }
                    }
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(R.string.war_scout_title, opponentName ?: opponentTag),
                style = MaterialTheme.typography.labelLarge,
                color = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            when {
                loading -> Text(
                    text = stringResource(R.string.war_scout_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                failed && warLog == null -> Text(
                    text = stringResource(R.string.net_pull_to_retry),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                warLog?.isPrivate == true -> Text(
                    text = stringResource(R.string.war_scout_private),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                warLog != null -> {
                    val wl = warLog!!
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatMiniBox(
                                label = stringResource(R.string.war_recent_wlt),
                                value = stringResource(R.string.war_wlt_fmt, wl.wins, wl.losses, wl.ties),
                                iconRes = R.drawable.ic_chart,
                                modifier = Modifier.weight(1f),
                            )
                            StatMiniBox(
                                label = stringResource(R.string.war_win_avg),
                                value = "${wl.winRatePct}% · ${wl.avgDestruction}%",
                                iconRes = R.drawable.ic_trophy,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        wl.items.take(5).forEach { w ->
                            val badge = when (w.result) {
                                "win" -> stringResource(R.string.war_res_win) to (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
                                "lose" -> stringResource(R.string.war_res_lose) to (if (palette.isDark) ClashCrimsonBright else ClashCrimson)
                                else -> stringResource(R.string.war_res_tie) to palette.textSecondary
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
                                    text = "${strings.warTypeShort(false, null)} · ${w.opponentName} (${w.teamSize}v${w.teamSize})",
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
    strings: CoreStrings,
    extraNames: Map<String, String> = emptyMap(),
    activeClanName: String? = null,
    playerTag: String? = null,
    verifiedTags: Set<String> = emptySet(),
    cwlPlayerStats: OnlineCwlPlayerStats? = null,
    isLoading: Boolean = false,
    onSwitchCwlClan: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val catalog = remember(context) { GameCatalogLoader.get(context) }
    val leagueInfo = remember(warLeagueName) { catalog.warLeague(warLeagueName) }
    val promos = leagueInfo?.promotions ?: 1
    val demos = leagueInfo?.demotions ?: 2
    var showBonus by remember { mutableStateOf(false) }
    var shareCwlPayload by remember { mutableStateOf<ShareCardPayload?>(null) }

    if (shareCwlPayload != null) {
        SharePosterDialog(
            payload = shareCwlPayload!!,
            zh = zh,
            onDismiss = { shareCwlPayload = null },
        )
    }

    val badgeText = season ?: warLeagueName?.let { ExtraNames.resolve(extraNames, it) }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.cwl_standings_title),
            accentColor = ClashGold,
            assetName = ArmyCatalog.ICON_CWL,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = badgeText,
            badgeColor = ClashGold,
            trailing = if (standings.isNotEmpty()) {
                {
                    ClashButton(
                        onClick = {
                            val ourClan = standings.firstOrNull { it.isOurClan }
                            shareCwlPayload = ShareCardBuilder.buildCwlSummary(
                                season = season,
                                warLeagueName = warLeagueName?.let { ExtraNames.resolve(extraNames, it) },
                                clanName = ourClan?.name ?: activeClanName,
                                clanBadgeUrl = ourClan?.badgeUrl,
                                standings = standings,
                                bonusCandidates = bonusCandidates,
                                promoCount = promos,
                                demoCount = demos,
                                minBonuses = leagueInfo?.minBonuses,
                            )
                        },
                        tone = ClashButtonTone.GOLD,
                        compact = true,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.share_poster_cwl_btn), maxLines = 1)
                    }
                }
            } else null,
        )
        if (standings.isEmpty()) {
            Text(
                text = when {
                    isLoading -> if (zh) "正在读取该部落的联赛战况…" else "Loading CWL standings for this clan…"
                    else -> if (zh) {
                        "当前部落（${activeClanName ?: "-"}）暂未检测到进行中的联赛小组赛。如果你去了其他部落打联赛/部落战，可点击下方按钮添加并切换部落标签查看战绩与出图。"
                    } else {
                        "No active CWL group found for ${activeClanName ?: "this clan"}. If you're fighting CWL in another clan, pin its #TAG below to view standings and share posters."
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            if (onSwitchCwlClan != null) {
                ClashButton(
                    onClick = onSwitchCwlClan,
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_people),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (zh) "切换 / 添加联赛部落" else "Switch / Add CWL Clan",
                        maxLines = 1,
                    )
                }
            }
            return@ClashCard
        }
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
                    text = stringResource(R.string.cwl_wins_fmt, row.warsWon),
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
        val normPlayerTag = remember(playerTag) {
            playerTag?.trim()?.removePrefix("#")?.uppercase()?.replace('O', '0')?.let { if (it.isNotEmpty()) "#$it" else null }
        }
        val fallbackMyStat = remember(normPlayerTag, bonusCandidates) {
            if (normPlayerTag == null) null
            else bonusCandidates.firstOrNull {
                val t = it.tag.trim().removePrefix("#").uppercase().replace('O', '0')
                "#$t" == normPlayerTag
            }
        }
        if (cwlPlayerStats != null || fallbackMyStat != null) {
            ClashDivider()
            PersonalCwlPerformanceSection(
                stats = cwlPlayerStats,
                fallbackStat = fallbackMyStat,
                fallbackRank = if (fallbackMyStat != null) bonusCandidates.indexOf(fallbackMyStat) + 1 else 0,
                rosterSize = bonusCandidates.size,
                isVerified = verifiedTags.containsVerifiedTag(normPlayerTag ?: cwlPlayerStats?.tag ?: fallbackMyStat?.tag),
                strings = strings,
            )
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AssetArtworkIcon(
                    assetName = ArmyCatalog.ICON_LEAGUE_MEDALS,
                    fallbackRes = R.drawable.ic_trophy,
                    size = 18.dp,
                    tintFallback = if (palette.isDark) ClashGoldBright else ClashGold,
                )
                Text(
                    text = leagueInfo?.minBonuses?.let { stringResource(R.string.cwl_bonus_title_min, it) }
                        ?: stringResource(R.string.cwl_bonus_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(if (showBonus) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedVisibility(visible = showBonus) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bonusCandidates.take(12).forEachIndexed { idx, m ->
                        val thPrefix = strings.thShort(m.townHallLevel)
                        val isMe = normPlayerTag != null && "#${m.tag.trim().removePrefix("#").uppercase().replace('O', '0')}" == normPlayerTag
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isMe) ClashGold.copy(alpha = 0.16f) else palette.cardInnerBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (isMe) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textSecondary,
                                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
                            )
                            Text(
                                text = "${m.name} ($thPrefix)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isMe) {
                                MicroPill(
                                    text = if (zh) "我" else "Me",
                                    bgColor = ClashGold.copy(alpha = 0.22f),
                                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                )
                            }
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
private fun PersonalCwlPerformanceSection(
    stats: OnlineCwlPlayerStats?,
    fallbackStat: OnlineCwlMemberStat?,
    fallbackRank: Int,
    rosterSize: Int,
    isVerified: Boolean = false,
    strings: CoreStrings,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val goldAccent = if (palette.isDark) ClashGoldBright else ClashGold
    val greenAccent = if (palette.isDark) ClashEmeraldBright else ClashEmerald
    val crimsonAccent = if (palette.isDark) ClashCrimsonBright else ClashCrimson

    val name = stats?.name?.ifBlank { null } ?: fallbackStat?.name ?: "-"
    val thLevel = stats?.townHallLevel ?: fallbackStat?.townHallLevel ?: 1
    val rank = stats?.rankInClan?.takeIf { it > 0 } ?: fallbackRank
    val totalRoster = stats?.rosterSize?.takeIf { it > 0 } ?: rosterSize
    val stars = stats?.stars ?: fallbackStat?.stars ?: 0
    val destruction = stats?.destruction ?: fallbackStat?.destruction ?: 0.0
    val attacksUsed = stats?.attacksUsed ?: fallbackStat?.attacksUsed ?: 0
    val attacksPossible = stats?.attacksPossible ?: fallbackStat?.attacksPossible ?: 0
    val avgStars = stats?.avgStars ?: if (attacksUsed > 0) (stars.toDouble() / attacksUsed) else 0.0
    val avgDest = stats?.avgDestruction ?: if (attacksUsed > 0) (destruction / attacksUsed) else 0.0

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ClashGold.copy(alpha = if (palette.isDark) 0.10f else 0.08f))
            .border(0.75.dp, ClashGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AssetArtworkIcon(
                assetName = ArmyCatalog.townHallIcon(thLevel),
                fallbackRes = R.drawable.ic_cat_building,
                size = 24.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (zh) "我的联赛个人战绩" else "My CWL Performance",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$name (${strings.thShort(thLevel)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isVerified) {
                        VerifiedSealIcon(size = 13.dp)
                    }
                }
            }
            if (rank > 0 && totalRoster > 0) {
                MicroPill(
                    text = if (zh) "队内 #$rank/$totalRoster" else "Rank #$rank/$totalRoster",
                    bgColor = ClashGold.copy(alpha = 0.22f),
                    textColor = goldAccent,
                )
            }
            MicroPill(
                text = if (zh) "$attacksUsed/$attacksPossible 刀" else "$attacksUsed/$attacksPossible hits",
                bgColor = (if (attacksUsed >= attacksPossible && attacksPossible > 0) greenAccent else goldAccent).copy(alpha = 0.16f),
                textColor = if (attacksUsed >= attacksPossible && attacksPossible > 0) greenAccent else goldAccent,
            )
        }

        // Row 1 KPI: Stars + Destruction
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = if (zh) "总得星 / 场均" else "Total / Avg Stars",
                value = "$stars★ · ${String.format(Locale.US, "%.2f", avgStars)}★",
                assetName = ArmyCatalog.ICON_WAR_STAR,
                iconRes = R.drawable.ic_spark,
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = if (zh) "场均摧毁 / 累计" else "Avg / Total Dest",
                value = "${String.format(Locale.US, "%.1f", avgDest)}% · ${destruction.toInt()}%",
                assetName = ArmyCatalog.ICON_CLAN_WAR,
                iconRes = R.drawable.ic_chart,
                modifier = Modifier.weight(1f),
            )
        }

        if (stats != null) {
            val triplePct = if (attacksUsed > 0) ((stats.triples * 100.0) / attacksUsed).toInt() else 0
            val avgDefStars = if (stats.defensesTaken > 0) stats.defenseStarsConceded.toDouble() / stats.defensesTaken else 0.0
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatMiniBox(
                    label = if (zh) "三星表现 · 分布" else "3★ Rate · Split",
                    value = "${stats.triples}次 ($triplePct%) · 3★×${stats.triples} 2★×${stats.twoStars}" +
                        if (stats.oneStars + stats.zeroStars > 0) " 1★×${stats.oneStars}" else "",
                    assetName = ArmyCatalog.ICON_TROPHY,
                    iconRes = R.drawable.ic_trophy,
                    modifier = Modifier.weight(1f),
                )
                StatMiniBox(
                    label = if (zh) "个人防守表现" else "Defense Held",
                    value = if (stats.defensesTaken > 0) {
                        if (zh) {
                            "被攻${stats.defensesTaken}次 · 均${String.format(Locale.US, "%.1f", avgDefStars)}★ ${stats.avgDefenseDestruction.toInt()}%"
                        } else {
                            "${stats.defensesTaken} def · ${String.format(Locale.US, "%.1f", avgDefStars)}★ ${stats.avgDefenseDestruction.toInt()}%"
                        }
                    } else {
                        if (zh) "暂未被进攻" else "No defenses yet"
                    },
                    iconRes = R.drawable.ic_shield,
                    modifier = Modifier.weight(1f),
                )
            }

            if (stats.rounds.isNotEmpty()) {
                Text(
                    text = if (zh) "逐轮战绩详情 (${stats.rounds.size}轮)" else "Round-by-Round Log (${stats.rounds.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    stats.rounds.forEach { r ->
                        val atkSummary = when {
                            r.attacked -> {
                                val starsText = "★".repeat(r.stars.coerceIn(0, 3)).ifEmpty { "0★" }
                                val targetText = buildString {
                                    r.defenderMapPosition?.let { append("#$it ") }
                                    r.defenderName?.takeIf { it.isNotBlank() }?.let { append(it) }
                                    r.defenderTownHall?.let { append(" (${strings.thShort(it)})") }
                                }
                                if (targetText.isNotBlank()) {
                                    "$starsText ${r.destruction.toInt()}% · $targetText"
                                } else {
                                    "$starsText ${r.destruction.toInt()}%"
                                }
                            }
                            r.state == "preparation" -> if (zh) "备战中 · #${r.mapPosition}位" else "Prep · Pos #${r.mapPosition}"
                            else -> if (zh) "未出刀" else "Unused"
                        }
                        val atkColor = when {
                            r.attacked && r.stars >= 3 -> greenAccent
                            r.attacked && r.stars == 2 -> goldAccent
                            r.attacked -> crimsonAccent
                            r.state == "preparation" -> palette.textSecondary
                            else -> crimsonAccent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardBg.copy(alpha = 0.72f))
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            MicroPill(
                                text = "R${r.round}",
                                bgColor = ClashRoyalBlue.copy(alpha = 0.16f),
                                textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "vs ${r.opponentName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = atkSummary,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = atkColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (r.defenseStars != null) {
                                val defPct = r.defenseDestruction?.toInt() ?: 0
                                MicroPill(
                                    text = if (zh) "防 ${r.defenseStars}★ $defPct%" else "Def ${r.defenseStars}★ $defPct%",
                                    bgColor = palette.slotBg,
                                    textColor = palette.textSecondary,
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
fun RaidDistrictsAndHistorySection(
    currentDistricts: List<OnlineRaidDistrict>,
    recentSeasons: List<OnlineRaidHistoryItem>,
    strings: CoreStrings,
    extraNames: Map<String, String> = emptyMap(),
) {
    val palette = ClashTheme.colors
    if (currentDistricts.isNotEmpty()) {
        ClashDivider()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.raid_districts_title),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            currentDistricts.forEach { d ->
                val done = d.destructionPercent >= 100
                val barColor = if (done) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashGoldBright else ClashAmberWarn
                }
                val districtLabel = ExtraNames.resolve(extraNames, d.districtName)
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
                        text = "$districtLabel (${stringResource(R.string.player_lv_fmt, d.hallLevel)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.raid_district_fmt, d.destructionPercent, d.attackCount),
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_chart),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.raid_history_title, recentSeasons.size),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            recentSeasons.forEach { s ->
                val dt = s.startTime?.let { strings.formatDateShort(it) } ?: "-"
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
                        text = stringResource(
                            R.string.raid_history_row_fmt,
                            s.playerAttacksUsed,
                            strings.formatCompactNumber(s.playerLooted),
                        ),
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
    @Suppress("UNUSED_PARAMETER") strings: CoreStrings,
    refreshNonce: Int = 0,
) {
    if (clanTag.isNullOrBlank()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var loading by remember(clanTag) { mutableStateOf(false) }
    var warLog by remember(clanTag) { mutableStateOf<WarLogResponse?>(null) }
    var failed by remember(clanTag) { mutableStateOf(false) }
    var lastHandledRefreshNonce by remember { mutableIntStateOf(refreshNonce) }

    LaunchedEffect(clanTag, refreshNonce) {
        val isManualRefresh = refreshNonce != lastHandledRefreshNonce
        lastHandledRefreshNonce = refreshNonce
        loading = true
        OnlineApiClient.fetchWarLog(context, clanTag, settings, forceRefresh = isManualRefresh)
            .onSuccess { warLog = it; failed = false }
            .onFailure { failed = true }
        loading = false
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.war_log_title),
            accentColor = ClashGold,
            assetName = ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
        )
        when {
            loading && warLog == null -> Text(
                text = stringResource(R.string.loading_short),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            failed && warLog == null -> Text(
                text = stringResource(R.string.net_pull_to_retry),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            warLog?.isPrivate == true -> Text(
                text = stringResource(R.string.war_log_private),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            warLog != null -> {
                val wl = warLog!!
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMiniBox(
                        label = stringResource(R.string.war_log_wlt_label),
                        value = "${wl.wins} / ${wl.losses} / ${wl.ties}",
                        iconRes = R.drawable.ic_chart,
                        assetName = ArmyCatalog.ICON_CLAN_WAR,
                        modifier = Modifier.weight(1f),
                    )
                    StatMiniBox(
                        label = stringResource(R.string.war_win_avg),
                        value = "${wl.winRatePct}% · ${wl.avgDestruction}%",
                        iconRes = R.drawable.ic_trophy,
                        assetName = ArmyCatalog.ICON_WAR_STAR,
                        modifier = Modifier.weight(1f),
                    )
                }
                wl.items.take(8).forEach { w ->
                    val badge = when (w.result) {
                        "win" -> stringResource(R.string.war_res_win) to (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
                        "lose" -> stringResource(R.string.war_res_lose) to (if (palette.isDark) ClashCrimsonBright else ClashCrimson)
                        else -> stringResource(R.string.war_res_tie) to palette.textSecondary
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
                            text = "${w.opponentName} (${w.teamSize}v${w.teamSize})",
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
    refreshNonce: Int = 0,
) {
    if (clanTag.isNullOrBlank()) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var resp by remember(clanTag) { mutableStateOf<ClanGamesResponse?>(null) }
    var loading by remember(clanTag) { mutableStateOf(false) }
    var lastHandledRefreshNonce by remember { mutableIntStateOf(refreshNonce) }

    LaunchedEffect(clanTag, refreshNonce) {
        val isManualRefresh = refreshNonce != lastHandledRefreshNonce
        lastHandledRefreshNonce = refreshNonce
        loading = true
        OnlineApiClient.fetchClanGames(context, clanTag, settings, forceRefresh = isManualRefresh)
            .onSuccess { resp = it }
        loading = false
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.clan_games_title),
            accentColor = ClashEmerald,
            assetName = ArmyCatalog.ICON_CLAN_GAMES,
            fallbackIconRes = R.drawable.ic_calendar,
            badgeText = resp?.month,
            badgeColor = ClashEmerald,
        )
        val members = resp?.members.orEmpty()
        if (loading && resp == null) {
            Text(stringResource(R.string.loading_short), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        } else if (members.isEmpty()) {
            Text(
                text = stringResource(R.string.clan_games_empty),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            Text(
                text = stringResource(R.string.clan_games_total_fmt, formatNumber(resp?.totalClanPoints ?: 0)),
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
    @Suppress("UNUSED_PARAMETER") strings: CoreStrings,
    extraNames: Map<String, String> = emptyMap(),
    verifiedTags: Set<String> = emptySet(),
) {
    if (clan == null) return
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var showRoster by remember { mutableStateOf(false) }
    var sortByDonations by remember { mutableStateOf(true) }

    if (clan.capitalDistricts.isNotEmpty() || clan.memberRoster.isNotEmpty()) {
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.clan_roster_title),
                accentColor = ClashRoyalBlue,
                assetName = ArmyCatalog.ICON_CAPITAL_GOLD,
                fallbackIconRes = R.drawable.ic_people,
            )
            if (clan.capitalDistricts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    clan.capitalDistricts.forEach { d ->
                        val districtLabel = ExtraNames.resolve(extraNames, d.name)
                        ClashBadge(
                            text = "$districtLabel ${stringResource(R.string.player_lv_fmt, d.level)}",
                            bgColor = palette.slotBg,
                            textColor = palette.textPrimary,
                            leadingIconRes = R.drawable.ic_shield,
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_people),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.clan_member_list_fmt, clan.memberRoster.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = painterResource(if (showRoster) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                AnimatedVisibility(visible = showRoster) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ClashChoiceChip(
                                label = stringResource(R.string.clan_sort_donations),
                                selected = sortByDonations,
                                onClick = { sortByDonations = true },
                                activeTone = ClashButtonTone.GOLD,
                                leadingIconRes = R.drawable.ic_sort,
                            )
                            ClashChoiceChip(
                                label = stringResource(R.string.clan_sort_trophies),
                                selected = !sortByDonations,
                                onClick = { sortByDonations = false },
                                activeTone = ClashButtonTone.ROYAL_BLUE,
                                leadingIconRes = R.drawable.ic_trophy,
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
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = m.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (verifiedTags.containsVerifiedTag(m.tag)) {
                                        VerifiedSealIcon(size = 14.dp)
                                    }
                                }
                                if (sortByDonations) {
                                    Text(
                                        text = "${m.donations}/${m.donationsReceived}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary,
                                    )
                                } else {
                                    AssetArtworkIcon(
                                        assetName = ArmyCatalog.ICON_TROPHY,
                                        fallbackRes = R.drawable.ic_trophy,
                                        size = 13.dp,
                                    )
                                    Text(
                                        text = m.trophies.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary,
                                    )
                                }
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
                    Icon(painterResource(R.drawable.ic_external_link), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.ext_clash_of_stats), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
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
                    Icon(painterResource(R.drawable.ic_external_link), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.ext_clashspot), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
