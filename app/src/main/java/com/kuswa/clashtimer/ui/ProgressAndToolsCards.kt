package com.kuswa.clashtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AchievementGemHelper
import com.kuswa.clashtimer.core.GameCatalog
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.ItemKind
import com.kuswa.clashtimer.core.MagicItemKind
import com.kuswa.clashtimer.core.MaxingCategoryStat
import com.kuswa.clashtimer.core.MaxingSummary
import com.kuswa.clashtimer.core.OnlineEquipment
import com.kuswa.clashtimer.core.OnlineHero
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.OnlineUnit
import com.kuswa.clashtimer.core.OreFilterMode
import com.kuswa.clashtimer.core.OrePlanner
import com.kuswa.clashtimer.core.OreType
import com.kuswa.clashtimer.core.PlayerInsightsResponse
import com.kuswa.clashtimer.core.ProgressCategory
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.core.VillageProgressReport
import com.kuswa.clashtimer.core.ZapQuakeCalculator
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.OnlineApiClient
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashElixir
import com.kuswa.clashtimer.ui.theme.ClashElixirBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import java.util.Locale

/** Builds a synthetic [OnlinePlayer] from offline [VillageExport] so CN-server and offline users see the Army tab. */
fun buildOfflinePlayerFromExport(
    export: VillageExport,
    customAlias: String?,
    catalog: GameCatalog,
): OnlinePlayer {
    val th = (export.townHallLevel ?: 1).coerceAtLeast(1)
    val bh = export.builderHallLevel
    val heroes = mutableListOf<OnlineHero>()
    val units = mutableListOf<OnlineUnit>()
    for (entry in export.inventory) {
        val meta = catalog.item(entry.dataId) ?: continue
        val hall = if (entry.village == "builder") (bh ?: 1) else th
        val maxLvl = meta.maxLevelForTh(hall).coerceAtLeast(entry.level)
        when (entry.kind) {
            ItemKind.HERO -> heroes += OnlineHero(meta.name, entry.level, maxLvl, if (entry.village == "builder") "builderBase" else "home")
            ItemKind.PET -> units += OnlineUnit(meta.name, entry.level, maxLvl, "pet")
            ItemKind.SPELL -> units += OnlineUnit(meta.name, entry.level, maxLvl, if (entry.village == "builder") "bb_spell" else "spell")
            ItemKind.SIEGE_MACHINE -> units += OnlineUnit(meta.name, entry.level, maxLvl, "siege")
            ItemKind.TROOP -> units += OnlineUnit(meta.name, entry.level, maxLvl, if (entry.village == "builder") "bb_troop" else "troop")
            else -> Unit
        }
    }
    val equip = export.equipment.mapNotNull { e ->
        val meta = catalog.equipment(e.dataId) ?: return@mapNotNull null
        OnlineEquipment(meta.name, e.level, meta.maxLevel, meta.isEpic)
    }

    fun statOf(list: List<Pair<Int, Int>>): MaxingCategoryStat {
        val cur = list.sumOf { it.first.coerceIn(0, it.second) }
        val max = list.sumOf { it.second }
        val maxed = list.count { it.second > 0 && it.first >= it.second }
        val pct = if (max > 0) (cur * 100) / max else 100
        return MaxingCategoryStat(cur, max, maxed, list.size, pct)
    }

    val hStat = statOf(heroes.filter { it.village != "builderBase" }.map { it.level to it.maxLevel })
    val eqStat = statOf(equip.map { it.level to it.maxLevel })
    val tStat = statOf(units.filter { it.category == "troop" }.map { it.level to it.maxLevel })
    val spStat = statOf(units.filter { it.category == "spell" }.map { it.level to it.maxLevel })
    val sgStat = statOf(units.filter { it.category == "siege" }.map { it.level to it.maxLevel })
    val pStat = statOf(units.filter { it.category == "pet" }.map { it.level to it.maxLevel })
    val bbStat = statOf(
        (units.filter { it.category == "bb_troop" }.map { it.level to it.maxLevel }) +
            (heroes.filter { it.village == "builderBase" }.map { it.level to it.maxLevel }),
    )
    val allList = listOf(hStat, eqStat, tStat, spStat, sgStat, pStat, bbStat)
    val totCur = allList.sumOf { it.currentLevels }
    val totMax = allList.sumOf { it.maxLevels }
    val overall = MaxingCategoryStat(
        currentLevels = totCur,
        maxLevels = totMax,
        maxedCount = allList.sumOf { it.maxedCount },
        totalCount = allList.sumOf { it.totalCount },
        pct = if (totMax > 0) (totCur * 100) / totMax else 100,
    )

    return OnlinePlayer(
        tag = export.tag,
        name = customAlias?.ifBlank { null } ?: export.playerName?.ifBlank { null } ?: export.tag,
        townHallLevel = th,
        builderHallLevel = bh,
        heroes = heroes,
        heroEquipment = equip,
        units = units,
        maxing = MaxingSummary(overall, hStat, eqStat, tStat, spStat, sgStat, pStat, bbStat),
    )
}

@Composable
fun FullVillageProgressCard(
    report: VillageProgressReport,
    cosmeticsText: String?,
    zh: Boolean,
) {
    val palette = ClashTheme.colors
    val overall = report.overall
    val progressColor = if (overall.pct >= 100) {
        if (palette.isDark) ClashEmeraldBright else ClashEmerald
    } else {
        if (palette.isDark) ClashGoldBright else ClashGold
    }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "全村满本进度 (${report.townHallLevel}本)" else "Full TH${report.townHallLevel} Maxing Progress",
            accentColor = progressColor,
            assetName = ArmyCatalog.townHallIcon(report.townHallLevel),
            fallbackIconRes = R.drawable.ic_cat_building,
            badgeText = "${overall.pct}%",
            badgeColor = progressColor,
        )
        ClashProgressBar(progress = (overall.pct / 100f).coerceIn(0f, 1f), topColor = progressColor, height = 7.dp)
        if (report.goldPassBoostPct > 0) {
            Text(
                text = if (zh) "已应用月卡 ${report.goldPassBoostPct}% 时间与资源折扣 · ${report.builderCount} 工人"
                else "Gold Pass ${report.goldPassBoostPct}% boost · ${report.builderCount} builders",
                style = MaterialTheme.typography.labelSmall,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = if (zh) "建筑工期 (${report.builderCount}工并行)" else "Builders (${report.builderCount}x)",
                value = formatDaysHours(report.remainingBuilderSecEffective, zh),
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = if (zh) "实验室 / 战宠工期" else "Lab / Pets",
                value = "${formatDaysHours(report.remainingLabSec, zh)} · ${formatDaysHours(report.remainingPetSec, zh)}",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = if (zh) "待耗金币 (含城墙)" else "Gold (+Walls)",
                value = "${formatCompactRes(report.remainingGold)} (+${formatCompactRes(report.remainingWallGold)})",
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = if (zh) "待耗圣水 / 黑油" else "Elixir / Dark",
                value = "${formatCompactRes(report.remainingElixir)} / ${formatCompactRes(report.remainingDarkElixir)}",
                modifier = Modifier.weight(1f),
            )
        }

        ClashDivider()
        val cats = listOf(
            ProgressCategory.DEFENSES to (if (zh) "防御" else "Defenses"),
            ProgressCategory.TRAPS to (if (zh) "陷阱" else "Traps"),
            ProgressCategory.BUILDINGS to (if (zh) "建筑" else "Buildings"),
            ProgressCategory.WALLS to (if (zh) "城墙" else "Walls"),
            ProgressCategory.HEROES to (if (zh) "英雄" else "Heroes"),
            ProgressCategory.EQUIPMENT to (if (zh) "装备" else "Gear"),
            ProgressCategory.LAB to (if (zh) "科技" else "Lab"),
            ProgressCategory.PETS to (if (zh) "战宠" else "Pets"),
            ProgressCategory.BUILDER_BASE to (if (zh) "夜世界" else "Builder Base"),
        )
        cats.chunked(3).forEach { rowCats ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowCats.forEach { (cat, label) ->
                    val st = report.categories[cat]
                    if (st != null && st.totalCount > 0) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.cardInnerBg)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
                                Text(
                                    "${st.pct}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (st.pct >= 100) (if (palette.isDark) ClashEmeraldBright else ClashEmerald) else palette.textPrimary,
                                )
                            }
                            ClashProgressBar(
                                progress = (st.pct / 100f).coerceIn(0f, 1f),
                                topColor = if (st.pct >= 100) ClashEmerald else ClashGold,
                                height = 4.dp,
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                repeat(3 - rowCats.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (!cosmeticsText.isNullOrBlank()) {
            Text(cosmeticsText, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrePlannerCard(
    export: VillageExport?,
    onlinePlayer: OnlinePlayer?,
    catalog: GameCatalog,
    zh: Boolean,
) {
    val palette = ClashTheme.colors
    var filter by remember { mutableStateOf(OreFilterMode.ALL) }
    var warsPerWeek by remember { mutableIntStateOf(3) }
    var includeTrader by remember { mutableStateOf(false) }

    val plan = remember(export, onlinePlayer, filter, warsPerWeek, includeTrader) {
        OrePlanner.calculate(
            export = export,
            onlinePlayer = onlinePlayer,
            catalog = catalog,
            filter = filter,
            warsPerWeek = warsPerWeek,
            warWinRatePct = 60,
            includeTraderOre = includeTrader,
        )
    }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "英雄装备矿石规划器" else "Hero Equipment Ore Planner",
            accentColor = ClashRoyalBlue,
            assetName = ArmyCatalog.ICON_BLACKSMITH,
            fallbackIconRes = R.drawable.ic_cat_troop,
            badgeText = if (plan.estimatedDaysToMax == 0) (if (zh) "已满" else "MAX") else "${plan.estimatedDaysToMax}d",
            badgeColor = ClashRoyalBlue,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ClashChoiceChip(
                label = if (zh) "全部装备" else "All Gear",
                selected = filter == OreFilterMode.ALL,
                onClick = { filter = OreFilterMode.ALL },
                activeTone = ClashButtonTone.GOLD,
            )
            ClashChoiceChip(
                label = if (zh) "仅史诗" else "Epic Only",
                selected = filter == OreFilterMode.EPIC_ONLY,
                onClick = { filter = OreFilterMode.EPIC_ONLY },
                activeTone = ClashButtonTone.ROYAL_BLUE,
            )
            if (onlinePlayer != null) {
                ClashChoiceChip(
                    label = if (zh) "当前佩戴" else "Equipped",
                    selected = filter == OreFilterMode.EQUIPPED_ONLY,
                    onClick = { filter = OreFilterMode.EQUIPPED_ONLY },
                    activeTone = ClashButtonTone.EMERALD,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (zh) "每周参战: ${warsPerWeek}场" else "Wars/wk: $warsPerWeek",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ClashChoiceChip("−", selected = false, onClick = { if (warsPerWeek > 0) warsPerWeek-- })
            ClashChoiceChip("+", selected = false, onClick = { if (warsPerWeek < 4) warsPerWeek++ })
            ClashChoiceChip(
                label = if (zh) "商人周购" else "Trader",
                selected = includeTrader,
                onClick = { includeTrader = !includeTrader },
                activeTone = ClashButtonTone.EMERALD,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = if (zh) "闪亮矿石 (${plan.daysForShiny}天)" else "Shiny (${plan.daysForShiny}d)",
                value = formatNumber(plan.totalShinyNeeded),
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = if (zh) "璀璨矿石 (${plan.daysForGlowy}天)" else "Glowy (${plan.daysForGlowy}d)",
                value = formatNumber(plan.totalGlowyNeeded),
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = if (zh) "星辉矿石 (${plan.daysForStarry}天)" else "Starry (${plan.daysForStarry}d)",
                value = formatNumber(plan.totalStarryNeeded),
                modifier = Modifier.weight(1f),
            )
        }

        val bottleneckLabel = when (plan.bottleneckOre) {
            OreType.STARRY -> if (zh) "星辉矿石" else "Starry Ore"
            OreType.GLOWY -> if (zh) "璀璨矿石" else "Glowy Ore"
            OreType.SHINY -> if (zh) "闪亮矿石" else "Shiny Ore"
        }
        if (plan.items.isEmpty()) {
            Text(
                text = if (zh) "当前筛选下所有已解锁装备均已满级，或请先同步最新村庄数据。"
                else "All owned equipment in this filter is maxed, or sync village export first.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            Text(
                text = if (zh) "当前瓶颈: $bottleneckLabel · 预计约 ${plan.estimatedDaysToMax} 天拉满（日均 ${String.format(Locale.US, "%.0f", plan.dailyShinyIncome)}/${String.format(Locale.US, "%.0f", plan.dailyGlowyIncome)}/${String.format(Locale.US, "%.1f", plan.dailyStarryIncome)}）"
                else "Bottleneck: $bottleneckLabel · ~${plan.estimatedDaysToMax} days (${String.format(Locale.US, "%.0f", plan.dailyShinyIncome)}/${String.format(Locale.US, "%.0f", plan.dailyGlowyIncome)}/${String.format(Locale.US, "%.1f", plan.dailyStarryIncome)}/day)",
                style = MaterialTheme.typography.labelSmall,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
            )
            plan.items.take(6).forEach { eq ->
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
                        text = "${eq.name} (${eq.currentLevel}→${eq.targetLevel})",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (eq.isEpic) (if (palette.isDark) ClashElixirBright else ClashElixir) else palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${formatCompactRes(eq.shinyNeeded)} / ${eq.glowyNeeded} / ${eq.starryNeeded}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun MagicItemRoiCard(
    report: VillageProgressReport,
    zh: Boolean,
) {
    if (report.magicItemTop.isEmpty() && report.builderCollisions.isEmpty()) return
    val palette = ClashTheme.colors
    ClashCard {
        SectionHeaderRow(
            title = if (zh) "魔法书/锤性价比 & 工人撞车" else "Magic Item ROI & Collisions",
            accentColor = ClashGold,
            assetName = GameIds.BUILDERS_HUT.toString(),
            fallbackIconRes = R.drawable.ic_spark,
        )
        if (report.builderCollisions.isNotEmpty()) {
            val c = report.builderCollisions.first()
            Text(
                text = if (zh) "⚠ 工人撞车预警：${c.firstName} 与 ${c.secondName} 完工仅差 ${c.gapSec / 60} 分钟"
                else "⚠ Builder collision: ${c.firstName} & ${c.secondName} finish ${c.gapSec / 60}m apart",
                style = MaterialTheme.typography.bodySmall,
                color = if (palette.isDark) ClashGoldBright else ClashAmberWarn,
            )
        }
        report.magicItemTop.forEach { rec ->
            val kindName = when (rec.kind) {
                MagicItemKind.BOOK_OF_BUILDING -> if (zh) "建筑书" else "Building"
                MagicItemKind.BOOK_OF_FIGHTING -> if (zh) "战斗书" else "Fighting"
                MagicItemKind.BOOK_OF_SPELLS -> if (zh) "法术书" else "Spells"
                MagicItemKind.BOOK_OF_HEROES -> if (zh) "英雄书" else "Heroes"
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
                MicroPill(kindName, ClashGold.copy(alpha = 0.16f), if (palette.isDark) ClashGoldBright else ClashGold)
                Text(
                    text = "${rec.name} → Lv.${rec.targetLevel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (if (zh) "省 " else "Save ") + formatDaysHours(rec.timeSavedSec, zh),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                )
            }
        }
    }
}

@Composable
fun AchievementGemCard(
    onlinePlayer: OnlinePlayer?,
    catalog: GameCatalog,
    zh: Boolean,
) {
    val summary = remember(onlinePlayer?.achievements) {
        AchievementGemHelper.evaluate(onlinePlayer?.achievements.orEmpty(), catalog)
    }
    if (summary.topCandidates.isEmpty()) return
    val palette = ClashTheme.colors
    ClashCard {
        SectionHeaderRow(
            title = if (zh) "成就宝石矿" else "Achievement Gem Mines",
            accentColor = ClashEmerald,
            assetName = ArmyCatalog.ICON_TROPHY,
            fallbackIconRes = R.drawable.ic_spark,
            badgeText = if (zh) "可拿 ${formatNumber(summary.totalClaimableGemsRemaining)}💎" else "${formatNumber(summary.totalClaimableGemsRemaining)}💎 left",
            badgeColor = ClashEmerald,
        )
        summary.topCandidates.forEach { a ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cardInnerBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${a.name} (${a.stars}★)",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "+${a.nextTierGems}💎 · ${a.progressPct}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                    )
                }
                ClashProgressBar(progress = (a.progressPct / 100f).coerceIn(0f, 1f), topColor = ClashEmerald, height = 4.dp)
            }
        }
    }
}

@Composable
fun PlayerInsightsTabContent(
    playerTag: String?,
    settings: OnlineSettings,
    zh: Boolean,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var loading by remember(playerTag) { mutableStateOf(false) }
    var insights by remember(playerTag) { mutableStateOf<PlayerInsightsResponse?>(null) }
    var errorMsg by remember(playerTag) { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(playerTag, refreshNonce) {
        if (playerTag.isNullOrBlank()) return@LaunchedEffect
        loading = true
        OnlineApiClient.fetchPlayerInsights(context, playerTag, settings, forceRefresh = refreshNonce > 0)
            .onSuccess { insights = it; errorMsg = null }
            .onFailure { errorMsg = it.message }
        loading = false
    }

    if (playerTag.isNullOrBlank()) {
        ClashCard {
            Text(
                text = if (zh) "请先同步村庄导出数据以获取玩家标签。" else "Sync a village export first to view player insights.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
        return
    }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "个人竞技档案 (ClashKing)" else "Competitive Insights",
            accentColor = ClashRoyalBlue,
            assetName = ArmyCatalog.ICON_WAR_STAR,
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
        if (loading && insights == null) {
            Text(if (zh) "正在从 ClashKing 聚合历史战绩…" else "Loading ClashKing history…", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        } else if (errorMsg != null && insights == null) {
            Text(
                text = if (zh) "暂无战绩数据（国服账号或网络受限时不可用）：$errorMsg" else "Unavailable: $errorMsg",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else if (insights != null) {
            val ins = insights!!
            // 1. Personal War Hitrate
            val ws = ins.warStats
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatMiniBox(if (zh) "部落战三星率" else "War 3★ Rate", "${ws.threeStarRatePct}% (${ws.triples}/${ws.attacksTotal})", Modifier.weight(1f))
                StatMiniBox(if (zh) "场均星 / 摧毁率" else "Avg ★ / %", "${ws.avgStars}★ · ${ws.avgDestruction}%", Modifier.weight(1f))
            }

            // 2. Today Legend / Legend Season
            ins.todayLegend?.let { td ->
                if (td.attackCount > 0 || td.defenseCount > 0 || td.trophies > 0) {
                    ClashDivider()
                    val sign = if (td.netTrophies >= 0) "+" else ""
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatMiniBox(
                            label = if (zh) "今日传奇战报 (${td.day})" else "Today Legend (${td.day})",
                            value = "+${td.attackTrophies} / -${td.defenseTrophies} ($sign${td.netTrophies})",
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniBox(
                            label = if (zh) "当前杯 / 攻防数" else "Trophies / Hits",
                            value = "${td.trophies} (${td.attackCount}A/${td.defenseCount}D)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. 30-day activity
            ins.activity30d?.let { act ->
                if (act.gold > 0 || act.donated > 0 || act.farmingAttacks > 0 || act.legendAttacks > 0) {
                    ClashDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatMiniBox(
                            label = if (zh) "近30天掠夺 (金/水/黑)" else "30d Loot (G/E/DE)",
                            value = "${formatCompactRes(act.gold)}/${formatCompactRes(act.elixir)}/${formatCompactRes(act.darkElixir)}",
                            modifier = Modifier.weight(1f),
                        )
                        StatMiniBox(
                            label = if (zh) "近30天进攻 / 捐收" else "30d Hits / Don",
                            value = "${act.farmingAttacks + act.rankedAttacks + act.legendAttacks} · ${act.donated}/${act.received}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 4. CWL History
            if (ins.cwlHistory.isNotEmpty()) {
                ClashDivider()
                Text(if (zh) "历届 CWL 记录" else "CWL History", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                ins.cwlHistory.take(4).forEach { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardInnerBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${c.season} · ${c.clanName}", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${c.stars}★ (${c.attacksCount}刀 · ${c.avgDestruction}%)", style = MaterialTheme.typography.labelSmall, color = if (palette.isDark) ClashGoldBright else ClashGold)
                    }
                }
            }

            // 5. Join/Leave Timeline
            if (ins.clanHistory.isNotEmpty()) {
                ClashDivider()
                Text(if (zh) "部落进出履历" else "Clan Join/Leave History", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                ins.clanHistory.take(6).forEach { h ->
                    val isJoin = h.type.equals("join", ignoreCase = true)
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
                            text = if (isJoin) (if (zh) "加入" else "JOIN") else (if (zh) "离开" else "LEAVE"),
                            bgColor = (if (isJoin) ClashEmerald else ClashCrimson).copy(alpha = 0.16f),
                            textColor = if (isJoin) (if (palette.isDark) ClashEmeraldBright else ClashEmerald) else (if (palette.isDark) ClashCrimsonBright else ClashCrimson),
                        )
                        Text(h.clanName.ifBlank { h.clanTag }, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            val cleanTag = playerTag.removePrefix("#")
            ClashDivider()
            Text(
                text = "Data powered by ${ins.attribution}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ClashButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.clashofstats.com/players/$cleanTag/summary"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) { Text("Clash of Stats") }
                ClashButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://clashspot.net/en/player/$cleanTag/view"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) { Text("ClashSpot") }
            }
        }
    }
}

@Composable
fun ZapQuakeCard(
    export: VillageExport?,
    onlinePlayer: OnlinePlayer?,
    catalog: GameCatalog,
    zh: Boolean,
) {
    val palette = ClashTheme.colors
    val zq = catalog.data.zapQuake
    val defenses = zq.defenses
    if (defenses.isEmpty()) return

    val maxZapLvl = remember(zq) { zq.lightning.keys.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 12 }
    val maxEqLvl = remember(zq) { zq.earthquake.keys.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 5 }

    val defaultZap = remember(export, onlinePlayer, maxZapLvl) {
        val fromOnline = onlinePlayer?.units?.firstOrNull { it.name.equals("Lightning Spell", ignoreCase = true) }?.level
        val fromExport = export?.inventory?.firstOrNull { it.dataId == GameIds.LIGHTNING_SPELL }?.level
        (fromOnline ?: fromExport ?: maxZapLvl).coerceIn(1, maxZapLvl)
    }
    val defaultEq = remember(export, onlinePlayer, maxEqLvl) {
        val fromOnline = onlinePlayer?.units?.firstOrNull { it.name.equals("Earthquake Spell", ignoreCase = true) }?.level
        val fromExport = export?.inventory?.firstOrNull { it.dataId == GameIds.EARTHQUAKE_SPELL }?.level
        (fromOnline ?: fromExport ?: maxEqLvl).coerceIn(1, maxEqLvl)
    }

    var zapLvl by remember(defaultZap) { mutableIntStateOf(defaultZap) }
    var eqLvl by remember(defaultEq) { mutableIntStateOf(defaultEq) }
    var selectedDefIdx by remember { mutableIntStateOf(0) }
    val def = defenses[selectedDefIdx.coerceIn(0, defenses.lastIndex)]
    var defLvl by remember(def.dataId) { mutableIntStateOf(def.levels.lastOrNull()?.lvl ?: 1) }

    val defLevelObj = def.levels.firstOrNull { it.lvl == defLvl } ?: def.levels.last()
    val zapDmg = zq.lightning[zapLvl.toString()] ?: 600
    val eqPct = zq.earthquake[eqLvl.toString()] ?: 29.0
    val options = remember(defLevelObj.hp, zapDmg, eqPct) {
        ZapQuakeCalculator.calculate(defLevelObj.hp, zapDmg, eqPct, maxEarthquakes = 3)
    }

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "闪震计算器 (ZapQuake)" else "ZapQuake Calculator",
            accentColor = ClashRoyalBlue,
            assetName = GameIds.LIGHTNING_SPELL.toString(),
            fallbackIconRes = R.drawable.ic_cat_spell,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(defenses.indices.toList()) { idx ->
                val d = defenses[idx]
                ClashChoiceChip(
                    label = d.name,
                    selected = idx == selectedDefIdx,
                    onClick = { selectedDefIdx = idx },
                    activeTone = ClashButtonTone.GOLD,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StepperMini(
                label = if (zh) "目标等级" else "Target Lv",
                value = "Lv.${defLevelObj.lvl} (${defLevelObj.hp} HP)",
                onDec = {
                    val idx = def.levels.indexOfFirst { it.lvl == defLevelObj.lvl }
                    if (idx > 0) defLvl = def.levels[idx - 1].lvl
                },
                onInc = {
                    val idx = def.levels.indexOfFirst { it.lvl == defLevelObj.lvl }
                    if (idx in 0 until def.levels.lastIndex) defLvl = def.levels[idx + 1].lvl
                },
                modifier = Modifier.weight(1.2f),
            )
            StepperMini(
                label = if (zh) "闪电" else "Zap",
                value = "Lv.$zapLvl ($zapDmg)",
                onDec = { if (zapLvl > 1) zapLvl-- },
                onInc = { if (zapLvl < maxZapLvl) zapLvl++ },
                modifier = Modifier.weight(1f),
            )
            StepperMini(
                label = if (zh) "地震" else "EQ",
                value = "Lv.$eqLvl (${eqPct.toInt()}%)",
                onDec = { if (eqLvl > 1) eqLvl-- },
                onInc = { if (eqLvl < maxEqLvl) eqLvl++ },
                modifier = Modifier.weight(1f),
            )
        }
        ClashDivider()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { opt ->
                val accent = if (opt.isOptimal) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else palette.textPrimary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (opt.isOptimal) ClashEmerald.copy(alpha = 0.14f) else palette.cardInnerBg)
                        .border(
                            0.75.dp,
                            if (opt.isOptimal) ClashEmerald.copy(alpha = 0.45f) else palette.cardBorder,
                            RoundedCornerShape(9.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${opt.lightnings} ⚡  +  ${opt.earthquakes} 🌋",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Text(
                        text = if (opt.isOptimal) {
                            if (zh) "最优 · ${opt.totalHousingSpace}格" else "Best · ${opt.totalHousingSpace} space"
                        } else {
                            if (zh) "${opt.totalHousingSpace}格" else "${opt.totalHousingSpace} space"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperMini(
    label: String,
    value: String,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardInnerBg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.slotBg)
                    .clickable(onClick = onDec)
                    .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) { Text("−", fontWeight = FontWeight.Bold, color = palette.textPrimary) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.slotBg)
                    .clickable(onClick = onInc)
                    .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) { Text("+", fontWeight = FontWeight.Bold, color = palette.textPrimary) }
        }
    }
}

private fun formatDaysHours(sec: Long, zh: Boolean): String {
    if (sec <= 0L) return if (zh) "0天" else "0d"
    val hours = sec / 3600L
    val d = hours / 24L
    val h = hours % 24L
    return if (zh) {
        if (d > 0) "${d}天${h}时" else "${h}小时"
    } else {
        if (d > 0) "${d}d ${h}h" else "${h}h"
    }
}

private fun formatCompactRes(amount: Long): String = when {
    amount >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", amount / 1_000_000_000.0)
    amount >= 1_000_000L -> String.format(Locale.US, "%.1fM", amount / 1_000_000.0)
    amount >= 1_000L -> String.format(Locale.US, "%.0fK", amount / 1_000.0)
    else -> amount.toString()
}
