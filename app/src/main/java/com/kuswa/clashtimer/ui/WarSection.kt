package com.kuswa.clashtimer.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.OnlineClan
import com.kuswa.clashtimer.core.OnlineFormat
import com.kuswa.clashtimer.core.OnlineRaidSnapshot
import com.kuswa.clashtimer.core.OnlineWarSnapshot
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.OnlineSyncManager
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
import java.text.NumberFormat
import java.util.Locale

private enum class WarSubTab { LIVE, CWL_RAID, HISTORY_CLAN }

@Composable
fun WarTab(
    accounts: Accounts,
    state: AppState,
    settings: AppSettings,
    strings: CoreStrings,
    now: Long,
    refreshing: Boolean,
    onRefreshOnline: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val zh = strings.isChinese
    var subTab by remember { mutableStateOf(WarSubTab.LIVE) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.online == null || state.onlineSyncError != null) {
            OnlineStatusCard(
                error = state.onlineSyncError,
                hasCachedData = state.online != null,
                zh = zh,
                refreshing = refreshing,
                onRefreshOnline = onRefreshOnline,
                onOpenSettings = onOpenSettings,
            )
        }

        val snap = state.online
        if (snap != null) {
            ClashSegmentedBar(
                items = listOf(
                    WarSubTab.LIVE to (if (zh) "实时战况" else "Live"),
                    WarSubTab.CWL_RAID to (if (zh) "联赛·突袭" else "CWL & Raid"),
                    WarSubTab.HISTORY_CLAN to (if (zh) "战史·部落" else "Clan & Log"),
                ),
                selected = subTab,
                onSelect = { subTab = it },
            )

            when (subTab) {
                WarSubTab.LIVE -> {
                    WarBattleCard(
                        war = snap.war,
                        fallbackClanName = snap.player.clan?.name,
                        fallbackClanBadge = snap.player.clan?.badgeUrl,
                        settings = settings,
                        strings = strings,
                        now = now,
                    )
                }
                WarSubTab.CWL_RAID -> {
                    CwlStandingsCard(
                        season = snap.war.cwlSeason,
                        warLeagueName = snap.player.clan?.warLeague,
                        standings = snap.war.cwlStandings,
                        bonusCandidates = snap.war.cwlBonusCandidates,
                        zh = zh,
                    )
                    CapitalRaidCard(
                        raid = snap.raid,
                        zh = zh,
                        now = now,
                    )
                }
                WarSubTab.HISTORY_CLAN -> {
                    ClanWarLogCard(
                        clanTag = snap.player.clan?.tag,
                        settings = settings.online,
                        zh = zh,
                    )
                    ClanGamesTrackerCard(
                        clanTag = snap.player.clan?.tag,
                        settings = settings.online,
                        strings = strings,
                    )
                    ClanInfoCard(
                        clan = snap.player.clan,
                        zh = zh,
                    )
                    ClanRosterAndExternalCard(
                        clan = snap.player.clan,
                        strings = strings,
                    )
                }
            }
        }
    }
}

@Composable
internal fun OnlineStatusCard(
    error: String?,
    hasCachedData: Boolean,
    zh: Boolean,
    refreshing: Boolean,
    onRefreshOnline: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = ClashTheme.colors
    val apiKeyPrefix = "${OnlineSyncManager.ERROR_CODE_API_KEY_NOT_CONFIGURED}:"
    val (title, desc, accent) = when {
        error != null && error.startsWith(apiKeyPrefix) -> Triple(
            stringResource(R.string.online_api_key_needed_title),
            stringResource(R.string.online_api_key_needed_desc),
            ClashAmberWarn,
        )
        error == OnlineSyncManager.ERROR_CODE_CN_NOT_FOUND -> Triple(
            stringResource(R.string.online_cn_not_found_title),
            stringResource(R.string.online_cn_not_found_desc),
            ClashRoyalBlue,
        )
        error == OnlineSyncManager.ERROR_CODE_MAINTENANCE -> Triple(
            if (zh) "游戏服务器维护中" else "Server Under Maintenance",
            if (zh) "官方战况服务正在维护，请稍后刷新；本地村庄计时不受影响。"
            else "Online war service is under maintenance. Local village timers continue working normally.",
            ClashAmberWarn,
        )
        error != null -> Triple(
            if (zh) if (hasCachedData) "暂时无法更新（显示上次数据）" else "战况拉取失败"
            else if (hasCachedData) "Unable to update (showing cached)" else "Sync failed",
            if (zh) "请检查网络连接或稍后重试，本地村庄升级倒计时不受影响。"
            else "Please check your connection or try again later. Local village timers continue working normally.",
            ClashCrimson,
        )
        else -> Triple(
            stringResource(R.string.online_not_synced_title),
            stringResource(R.string.online_not_synced_desc),
            ClashGold,
        )
    }

    ClashCard {
        SectionHeaderRow(
            title = title,
            accentColor = accent,
            assetName = ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = if (error != null) (if (zh) "提示" else "INFO") else null,
            badgeColor = accent,
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        ClashButton(
            onClick = onRefreshOnline,
            enabled = !refreshing,
            tone = ClashButtonTone.GOLD,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sync),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (refreshing) stringResource(R.string.btn_refreshing_online) else stringResource(R.string.btn_refresh_online),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WarBattleCard(
    war: OnlineWarSnapshot,
    fallbackClanName: String?,
    fallbackClanBadge: String?,
    settings: AppSettings,
    strings: CoreStrings,
    now: Long,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese

    val stateLabel = when (war.state) {
        "inWar" -> stringResource(R.string.war_state_inwar)
        "preparation" -> stringResource(R.string.war_state_prep)
        "warEnded" -> stringResource(R.string.war_state_ended)
        "privateWarLog" -> stringResource(R.string.war_state_private_log)
        else -> stringResource(R.string.war_state_not_in_war)
    }
    val stateColor = when (war.state) {
        "inWar" -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
        "preparation" -> if (palette.isDark) ClashGoldBright else ClashAmberWarn
        "warEnded" -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        else -> palette.textSecondary
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.war_battle_title),
            accentColor = stateColor,
            assetName = if (war.isCwl) ArmyCatalog.ICON_CWL else ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = stateLabel,
            badgeColor = stateColor,
        )

        val hasWarContent = (war.isActive || war.state == "warEnded") &&
            (war.clanName != null || war.opponentName != null || war.teamSize > 0)

        if (!hasWarContent) {
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            return@ClashCard
        }

        // Metadata line: CWL round / team size + live countdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val typeLabel = when {
                war.isCwl -> stringResource(R.string.war_type_cwl, war.cwlRound ?: 1)
                war.teamSize > 0 -> stringResource(R.string.war_type_regular, war.teamSize)
                else -> ""
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                )
                val mod = war.battleModifier?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
                if (mod != null) {
                    val modText = when {
                        mod.contains("hard", ignoreCase = true) -> if (zh) "困难模式" else "Hard Mode"
                        else -> mod
                    }
                    MicroPill(
                        text = modText,
                        bgColor = (if (palette.isDark) ClashCrimsonBright else ClashCrimson).copy(alpha = 0.16f),
                        textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                    )
                }
            }

            val countdownText = when (war.state) {
                "inWar" -> war.endTime?.let { end ->
                    val left = end - now
                    if (left > 0) {
                        (if (zh) "结束 " else "Ends ") + OnlineFormat.formatShortTimeLeft(left, zh)
                    } else null
                }
                "preparation" -> (war.startTime ?: war.endTime)?.let { target ->
                    val left = target - now
                    if (left > 0) {
                        (if (zh) "开战 " else "Starts ") + OnlineFormat.formatShortTimeLeft(left, zh)
                    } else null
                }
                else -> null
            }
            if (countdownText != null) {
                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (war.state == "inWar") {
                        if (palette.isDark) ClashCrimsonBright else ClashCrimson
                    } else {
                        if (palette.isDark) ClashGoldBright else ClashGold
                    },
                )
            }
        }

        // Clean borderless VS Scoreboard
        WarVsScoreboard(
            war = war,
            fallbackClanName = fallbackClanName,
            fallbackClanBadge = fallbackClanBadge,
        )

        ClashDivider()

        // My attacks section
        if (!war.playerInWar) {
            Text(
                text = stringResource(R.string.war_not_in_roster),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            val rem = war.remainingAttacks
            val myToneColor = when {
                rem <= 0 -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                war.isBattleDay -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
                else -> if (palette.isDark) ClashGoldBright else ClashGold
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MicroPill(
                    text = stringResource(R.string.war_my_attacks, war.playerAttacksUsed, war.playerAttacksTotal),
                    bgColor = myToneColor.copy(alpha = 0.14f),
                    textColor = myToneColor,
                )
                if (war.playerBestStars > 0) {
                    Text(
                        text = "★".repeat(war.playerBestStars.coerceIn(0, 3)),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (palette.isDark) ClashGoldBright else ClashGold,
                    )
                }
            }

            if (war.playerAttacks.isEmpty()) {
                Text(
                    text = if (war.isBattleDay) {
                        if (zh) "尚未出刀 — 记得在战斗日结束前完成进攻" else "No attacks used yet"
                    } else {
                        if (zh) "备战中，等待战斗日开启" else "Preparing for battle day"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    war.playerAttacks.forEach { atk ->
                        val starsStr = "★".repeat(atk.stars.coerceIn(0, 3)) +
                            "☆".repeat((3 - atk.stars).coerceIn(0, 3))
                        val defLabel = buildString {
                            append(atk.defenderName?.takeIf { it.isNotBlank() } ?: atk.defenderTag)
                            atk.defenderTownHall?.let { append(" (${strings.thShort(it)})") }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.cardInnerBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            atk.defenderTownHall?.let { th ->
                                AssetArtworkIcon(
                                    assetName = ArmyCatalog.townHallIcon(th),
                                    fallbackRes = R.drawable.ic_cat_building,
                                    size = 20.dp,
                                )
                            }
                            Text(
                                text = defLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = starsStr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (palette.isDark) ClashGoldBright else ClashGold,
                            )
                            Text(
                                text = "${formatPct(atk.destructionPercentage)}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Collapsible unattacked clanmates
        if (war.unattackedMembers.isNotEmpty()) {
            ClashDivider()
            var expanded by remember { mutableStateOf(false) }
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
                        text = stringResource(R.string.war_unattacked_toggle, war.unattackedMembers.size),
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
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        war.unattackedMembers.forEachIndexed { idx, m ->
                            val zeroUsed = m.attacksUsed == 0
                            val toneColor = if (zeroUsed) {
                                if (palette.isDark) ClashCrimsonBright else ClashCrimson
                            } else {
                                if (palette.isDark) ClashGoldBright else ClashAmberWarn
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AssetArtworkIcon(
                                    assetName = ArmyCatalog.townHallIcon(m.townHallLevel),
                                    fallbackRes = R.drawable.ic_cat_building,
                                    size = 18.dp,
                                )
                                Text(
                                    text = "#${m.mapPosition} · ${m.name} (${strings.thShort(m.townHallLevel)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${m.attacksUsed}/${m.attacksTotal}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = toneColor,
                                )
                            }
                            if (idx < war.unattackedMembers.lastIndex) ClashDivider()
                        }
                    }
                }
            }
        }

        if (war.opponentMembers.isNotEmpty()) {
            ClashDivider()
            EnemyCleanupBoardSection(
                enemyBases = war.opponentMembers,
                strings = strings,
            )
        }

        if (!war.opponentTag.isNullOrBlank()) {
            ClashDivider()
            OpponentScoutSection(
                opponentTag = war.opponentTag,
                opponentName = war.opponentName,
                settings = settings.online,
                zh = zh,
            )
        }
    }
}

@Composable
private fun WarVsScoreboard(
    war: OnlineWarSnapshot,
    fallbackClanName: String?,
    fallbackClanBadge: String?,
) {
    val palette = ClashTheme.colors
    val maxClanAttacks = if (war.teamSize > 0) war.teamSize * war.attacksPerMember else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WarSideColumn(
            badgeUrl = war.clanBadgeUrl ?: fallbackClanBadge,
            clanName = war.clanName ?: fallbackClanName ?: "-",
            stars = war.clanStars,
            destruction = war.clanDestruction,
            attacksUsed = war.clanAttacksUsed,
            maxAttacks = maxClanAttacks,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = "VS",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        WarSideColumn(
            badgeUrl = war.opponentBadgeUrl,
            clanName = war.opponentName ?: "-",
            stars = war.opponentStars,
            destruction = war.opponentDestruction,
            attacksUsed = war.opponentAttacksUsed,
            maxAttacks = maxClanAttacks,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WarSideColumn(
    badgeUrl: String?,
    clanName: String,
    stars: Int,
    destruction: Double,
    attacksUsed: Int,
    maxAttacks: Int,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        RemoteBadgeImage(
            url = badgeUrl,
            assetFallbackName = GameIds.TOWN_HALL.toString(),
            fallbackRes = R.drawable.ic_shield,
            size = 44.dp,
        )
        Text(
            text = clanName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AssetArtworkIcon(
                assetName = ArmyCatalog.ICON_WAR_STAR,
                fallbackRes = R.drawable.ic_spark,
                size = 15.dp,
            )
            Text(
                text = stars.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
            )
        }
        val atkText = if (maxAttacks > 0) "$attacksUsed/$maxAttacks" else "$attacksUsed"
        Text(
            text = "${formatPct(destruction)}% · $atkText",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CapitalRaidCard(
    raid: OnlineRaidSnapshot,
    zh: Boolean,
    now: Long,
) {
    val palette = ClashTheme.colors
    val stateLabel = when (raid.state) {
        "ongoing" -> stringResource(R.string.raid_state_ongoing)
        "ended" -> stringResource(R.string.raid_state_ended)
        else -> stringResource(R.string.raid_state_none)
    }
    val stateColor = when (raid.state) {
        "ongoing" -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        "ended" -> if (palette.isDark) ClashGoldBright else ClashGold
        else -> palette.textSecondary
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.raid_title),
            accentColor = stateColor,
            assetName = ArmyCatalog.ICON_RAID_ATTACK,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = stateLabel,
            badgeColor = stateColor,
        )

        if (raid.state == "none") {
            Text(
                text = stringResource(R.string.raid_state_none),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            if (raid.recentSeasons.isNotEmpty()) {
                RaidDistrictsAndHistorySection(
                    currentDistricts = emptyList(),
                    recentSeasons = raid.recentSeasons,
                    zh = zh,
                )
            }
            return@ClashCard
        }

        if (raid.isOngoing && raid.endTime != null && raid.endTime > now) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (zh) "本轮结束倒计时" else "Time remaining",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Text(
                    text = OnlineFormat.formatShortTimeLeft(raid.endTime - now, zh),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                )
            }
        }

        val total = maxOf(raid.playerAttacksTotal, raid.playerAttacksUsed)
        val bonusCount = (raid.playerBonusAttackLimit ?: 0).coerceAtLeast(0)
        val lootText = formatCompactNumber(raid.playerLooted)

        if (total > 0) {
            val progress = (raid.playerAttacksUsed.toFloat() / total).coerceIn(0f, 1f)
            val done = raid.playerAttacksUsed >= total
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.raid_my_progress, raid.playerAttacksUsed, total, lootText),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (bonusCount > 0) {
                        val bonusColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        MicroPill(
                            text = if (zh) "含+${bonusCount}奖励" else "+${bonusCount} bonus",
                            bgColor = bonusColor.copy(alpha = 0.14f),
                            textColor = bonusColor,
                        )
                    }
                }
                ClashProgressBar(
                    progress = progress,
                    topColor = if (done) {
                        if (palette.isDark) ClashEmeraldBright else ClashEmerald
                    } else {
                        if (palette.isDark) ClashGoldBright else ClashGold
                    },
                    height = 6.dp,
                )
            }
        } else {
            Text(
                text = when {
                    raid.isOngoing -> if (zh) "当前账号本轮无可用突袭次数" else "No raid attacks available this weekend"
                    else -> if (zh) "上轮突袭未参与" else "Did not participate last weekend"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }

        Text(
            text = stringResource(
                R.string.raid_clan_summary,
                raid.raidsCompleted,
                raid.enemyDistrictsDestroyed,
                formatCompactNumber(raid.capitalTotalLoot),
            ),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
        )

        if (raid.estimatedMedals > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardInnerBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssetArtworkIcon(
                    assetName = ArmyCatalog.ICON_RAID_MEDALS,
                    fallbackRes = R.drawable.ic_spark,
                    size = 18.dp,
                )
                Text(
                    text = stringResource(R.string.raid_est_medals, raid.estimatedMedals),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                    modifier = Modifier.weight(1f),
                )
                if (raid.participantsCount > 0) {
                    Text(
                        text = if (zh) "${raid.participantsCount}人参与" else "${raid.participantsCount} raiders",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                    )
                }
            }
        }

        RaidDistrictsAndHistorySection(
            currentDistricts = raid.currentDistricts,
            recentSeasons = raid.recentSeasons,
            zh = zh,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClanInfoCard(
    clan: OnlineClan?,
    zh: Boolean,
) {
    val palette = ClashTheme.colors
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.clan_card_title),
            accentColor = ClashRoyalBlue,
            assetName = ArmyCatalog.ICON_LEAGUE_MEDALS,
            fallbackIconRes = R.drawable.ic_shield,
        )
        if (clan == null) {
            Text(
                text = stringResource(R.string.clan_none),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            return@ClashCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RemoteBadgeImage(
                url = clan.badgeUrl,
                assetFallbackName = GameIds.TOWN_HALL.toString(),
                fallbackRes = R.drawable.ic_shield,
                size = 42.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = clan.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val role = clan.roleLabel(zh)
                val sub = listOfNotNull(
                    clan.tag,
                    "Lv.${clan.level}",
                    role.takeIf { it.isNotEmpty() },
                ).joinToString(" · ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val stats = listOfNotNull(
            clan.warLeague?.let { (if (zh) "联赛段位" else "War League") to it },
            clan.membersCount?.let { (if (zh) "部落人数" else "Members") to "$it / 50" },
            clan.warWinStreak?.let { streak ->
                val winsSuffix = clan.warWins?.let { w -> if (zh) " · ${w}胜" else " · ${w}W" } ?: ""
                (if (zh) "连胜记录" else "Win Streak") to "$streak$winsSuffix"
            },
            clan.capitalHallLevel?.let { (if (zh) "都城大本" else "Capital Hall") to "Lv.$it" },
        )
        if (stats.isNotEmpty()) {
            ClashDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { (k, v) ->
                            StatMiniBox(label = k, value = v, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardInnerBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatPct(value: Double): String {
    val clamped = value.coerceIn(0.0, 100.0)
    return if (clamped % 1.0 == 0.0) clamped.toInt().toString()
    else String.format(Locale.US, "%.1f", clamped)
}

internal fun formatNumber(value: Number): String =
    NumberFormat.getIntegerInstance(Locale.US).format(value)

internal fun formatCompactNumber(value: Long): String = when {
    value >= 1_000_000L -> String.format(Locale.US, "%.2fM", value / 1_000_000.0)
    else -> NumberFormat.getIntegerInstance(Locale.US).format(value)
}
