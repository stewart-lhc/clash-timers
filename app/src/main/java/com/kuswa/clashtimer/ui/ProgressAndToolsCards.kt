package com.kuswa.clashtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AchievementGemHelper
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.GameCalendar
import com.kuswa.clashtimer.core.GameCatalog
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.InsightsLegendDay
import com.kuswa.clashtimer.core.ItemKind
import com.kuswa.clashtimer.core.MagicItemKind
import com.kuswa.clashtimer.core.MaxingCategoryStat
import com.kuswa.clashtimer.core.MaxingSummary
import com.kuswa.clashtimer.core.NameMap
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
import com.kuswa.clashtimer.core.ShareCardBuilder
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.core.VillageProgressReport
import com.kuswa.clashtimer.core.ZapQuakeCalculator
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ExtraNames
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

private data class ProgressCategoryItem(
    val category: ProgressCategory,
    val label: String,
    val assetName: String,
    @DrawableRes val iconRes: Int,
)

@Composable
fun FullVillageProgressCard(
    report: VillageProgressReport,
    cosmeticsText: String?,
    strings: CoreStrings,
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
            title = stringResource(R.string.progress_full_title, report.townHallLevel),
            accentColor = progressColor,
            assetName = ArmyCatalog.townHallIcon(report.townHallLevel),
            fallbackIconRes = R.drawable.ic_cat_building,
            badgeText = "${overall.pct}%",
            badgeColor = progressColor,
        )
        ClashProgressBar(progress = (overall.pct / 100f).coerceIn(0f, 1f), topColor = if (overall.pct >= 100) ClashEmerald else ClashGold, height = 7.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = stringResource(R.string.progress_builders_x, report.builderCount),
                value = strings.formatShortTimeLeft(report.remainingBuilderSecEffective),
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_cat_building,
                assetName = GameIds.BUILDERS_HUT.toString(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.slotBg)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AssetArtworkIcon(GameIds.LABORATORY.toString(), R.drawable.ic_cat_spell, size = 15.dp)
                    Text(
                        text = stringResource(R.string.progress_cat_lab),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = strings.formatShortTimeLeft(report.remainingLabSec),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AssetArtworkIcon(GameIds.PET_HOUSE.toString(), R.drawable.ic_cat_pet, size = 15.dp)
                    Text(
                        text = stringResource(R.string.progress_cat_pets),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = strings.formatShortTimeLeft(report.remainingPetSec),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            val resourceRows = listOf(
                listOf(
                    Triple(ArmyCatalog.ICON_GOLD, R.drawable.ic_shield, strings.formatCompactNumber(report.remainingGold)),
                    Triple(GameIds.WALL.toString(), R.drawable.ic_cat_building, strings.formatCompactNumber(report.remainingWallGold)),
                ),
                listOf(
                    Triple(ArmyCatalog.ICON_ELIXIR, R.drawable.ic_cat_spell, strings.formatCompactNumber(report.remainingElixir)),
                    Triple(ArmyCatalog.ICON_DARK_ELIXIR, R.drawable.ic_ore, strings.formatCompactNumber(report.remainingDarkElixir)),
                ),
            )
            resourceRows.forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (iconId, fallback, amount) ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.slotBg)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AssetArtworkIcon(iconId, fallback, size = 18.dp)
                            Text(
                                text = amount,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        ClashDivider()
        val cats = listOf(
            ProgressCategoryItem(ProgressCategory.DEFENSES, stringResource(R.string.progress_cat_defenses), "1000008", R.drawable.ic_shield),
            ProgressCategoryItem(ProgressCategory.TRAPS, stringResource(R.string.progress_cat_traps), "12000000", R.drawable.ic_warning),
            ProgressCategoryItem(ProgressCategory.BUILDINGS, stringResource(R.string.progress_cat_buildings), GameIds.TOWN_HALL.toString(), R.drawable.ic_cat_building),
            ProgressCategoryItem(ProgressCategory.WALLS, stringResource(R.string.progress_cat_walls), GameIds.WALL.toString(), R.drawable.ic_cat_building),
            ProgressCategoryItem(ProgressCategory.HEROES, stringResource(R.string.progress_cat_heroes), "28000000", R.drawable.ic_coc_nav_army),
            ProgressCategoryItem(ProgressCategory.EQUIPMENT, stringResource(R.string.progress_cat_equipment), ArmyCatalog.ICON_BLACKSMITH, R.drawable.ic_sword),
            ProgressCategoryItem(ProgressCategory.LAB, stringResource(R.string.progress_cat_lab), GameIds.LABORATORY.toString(), R.drawable.ic_cat_spell),
            ProgressCategoryItem(ProgressCategory.PETS, stringResource(R.string.progress_cat_pets), GameIds.PET_HOUSE.toString(), R.drawable.ic_cat_pet),
            ProgressCategoryItem(ProgressCategory.BUILDER_BASE, stringResource(R.string.progress_cat_bb), GameIds.BUILDER_HALL.toString(), R.drawable.ic_cat_building),
        )
        cats.chunked(3).forEach { rowCats ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowCats.forEach { item ->
                    val st = report.categories[item.category]
                    if (st != null && st.totalCount > 0) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (st.pct >= 100) ClashEmerald.copy(alpha = if (palette.isDark) 0.20f else 0.12f)
                                    else palette.slotBg,
                                )
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    AssetArtworkIcon(
                                        assetName = item.assetName,
                                        fallbackRes = item.iconRes,
                                        size = 13.dp,
                                        tintFallback = palette.textSecondary,
                                    )
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    "${st.pct}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (st.pct >= 100) palette.emeraldAccent else palette.textPrimary,
                                )
                            }
                            ClashProgressBar(
                                progress = (st.pct / 100f).coerceIn(0f, 1f),
                                topColor = if (st.pct >= 100) ClashEmerald else ClashGold,
                                height = 5.dp,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AssetArtworkIcon(
                    assetName = ArmyCatalog.ICON_STAR_BONUS,
                    fallbackRes = R.drawable.ic_star_outline,
                    size = 15.dp,
                    tintFallback = palette.textSecondary,
                )
                Text(cosmeticsText, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrePlannerCard(
    export: VillageExport?,
    onlinePlayer: OnlinePlayer?,
    catalog: GameCatalog,
    extraNames: Map<String, String> = emptyMap(),
    strings: CoreStrings,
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

    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.ore_planner_title),
            accentColor = brandGold,
            assetName = ArmyCatalog.ICON_BLACKSMITH,
            fallbackIconRes = R.drawable.ic_ore,
            badgeText = if (plan.estimatedDaysToMax == 0) {
                stringResource(R.string.ore_max_badge)
            } else {
                stringResource(R.string.ore_days_badge, plan.estimatedDaysToMax)
            },
            badgeColor = brandGold,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ClashChoiceChip(
                label = stringResource(R.string.ore_filter_all),
                selected = filter == OreFilterMode.ALL,
                onClick = { filter = OreFilterMode.ALL },
                activeTone = ClashButtonTone.GOLD,
                leadingIconRes = R.drawable.ic_filter,
                assetName = ArmyCatalog.ICON_BLACKSMITH,
            )
            ClashChoiceChip(
                label = stringResource(R.string.ore_filter_epic),
                selected = filter == OreFilterMode.EPIC_ONLY,
                onClick = { filter = OreFilterMode.EPIC_ONLY },
                activeTone = ClashButtonTone.ROYAL_BLUE,
                leadingIconRes = R.drawable.ic_star_filled,
                assetName = ArmyCatalog.ICON_ORE_STARRY,
            )
            if (onlinePlayer != null) {
                ClashChoiceChip(
                    label = stringResource(R.string.ore_filter_equipped),
                    selected = filter == OreFilterMode.EQUIPPED_ONLY,
                    onClick = { filter = OreFilterMode.EQUIPPED_ONLY },
                    activeTone = ClashButtonTone.EMERALD,
                    leadingIconRes = R.drawable.ic_sword,
                    assetName = "28000000",
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AssetArtworkIcon(
                assetName = ArmyCatalog.ICON_CLAN_WAR,
                fallbackRes = R.drawable.ic_sword,
                size = 18.dp,
            )
            Text(
                text = stringResource(R.string.ore_wars_per_wk, warsPerWeek),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ClashStepper(
                valueText = warsPerWeek.toString(),
                onDecrement = { if (warsPerWeek > 0) warsPerWeek-- },
                onIncrement = { if (warsPerWeek < 4) warsPerWeek++ },
                decEnabled = warsPerWeek > 0,
                incEnabled = warsPerWeek < 4,
            )
            ClashChoiceChip(
                label = stringResource(R.string.ore_trader_buy),
                selected = includeTrader,
                onClick = { includeTrader = !includeTrader },
                activeTone = ClashButtonTone.EMERALD,
                leadingIconRes = R.drawable.ic_gem,
                assetName = ArmyCatalog.ICON_TRADER,
            )
        }

        // Three ore totals represented directly with real CoC Shiny / Glowy / Starry Ore icons
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OreSummaryTile(
                assetName = ArmyCatalog.ICON_ORE_SHINY,
                daysBadge = stringResource(R.string.ore_days_badge, plan.daysForShiny),
                totalNeeded = plan.totalShinyNeeded,
                modifier = Modifier.weight(1f),
            )
            OreSummaryTile(
                assetName = ArmyCatalog.ICON_ORE_GLOWY,
                daysBadge = stringResource(R.string.ore_days_badge, plan.daysForGlowy),
                totalNeeded = plan.totalGlowyNeeded,
                modifier = Modifier.weight(1f),
            )
            OreSummaryTile(
                assetName = ArmyCatalog.ICON_ORE_STARRY,
                daysBadge = stringResource(R.string.ore_days_badge, plan.daysForStarry),
                totalNeeded = plan.totalStarryNeeded,
                modifier = Modifier.weight(1f),
            )
        }

        val bottleneckOreIcon = when (plan.bottleneckOre) {
            OreType.STARRY -> ArmyCatalog.ICON_ORE_STARRY
            OreType.GLOWY -> ArmyCatalog.ICON_ORE_GLOWY
            OreType.SHINY -> ArmyCatalog.ICON_ORE_SHINY
        }
        if (plan.items.isEmpty()) {
            Text(
                text = stringResource(R.string.ore_all_maxed),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            val goldColor = if (palette.isDark) ClashGoldBright else ClashGold
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(goldColor.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                AssetArtworkIcon(
                    assetName = bottleneckOreIcon,
                    fallbackRes = R.drawable.ic_ore,
                    size = 18.dp,
                )
                Text(
                    text = "~${stringResource(R.string.ore_days_badge, plan.estimatedDaysToMax)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = goldColor,
                )
                Spacer(Modifier.weight(1f))
                OreRatePill(ArmyCatalog.ICON_ORE_SHINY, String.format(Locale.US, "%.0f", plan.dailyShinyIncome))
                OreRatePill(ArmyCatalog.ICON_ORE_GLOWY, String.format(Locale.US, "%.0f", plan.dailyGlowyIncome))
                OreRatePill(ArmyCatalog.ICON_ORE_STARRY, String.format(Locale.US, "%.1f/d", plan.dailyStarryIncome))
            }

            plan.items.take(10).forEach { eq ->
                val localizedEqName = ExtraNames.resolve(extraNames, eq.name)
                val rowBg = if (eq.isEpic) {
                    ClashElixir.copy(alpha = if (palette.isDark) 0.14f else 0.08f)
                } else {
                    palette.cardInnerBg
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.slotBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        AssetArtworkIcon(
                            assetName = eq.dataId.toString(),
                            fallbackRes = if (eq.isEpic) R.drawable.ic_star_filled else R.drawable.ic_sword,
                            size = 34.dp,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = localizedEqName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (eq.isEpic) (if (palette.isDark) ClashElixirBright else ClashElixir) else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${stringResource(R.string.player_lv_fmt, eq.currentLevel)} → ${eq.targetLevel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (eq.shinyNeeded > 0L) {
                            OreRatePill(ArmyCatalog.ICON_ORE_SHINY, strings.formatCompactNumber(eq.shinyNeeded))
                        }
                        if (eq.glowyNeeded > 0L) {
                            OreRatePill(ArmyCatalog.ICON_ORE_GLOWY, formatNumber(eq.glowyNeeded))
                        }
                        if (eq.starryNeeded > 0L) {
                            OreRatePill(ArmyCatalog.ICON_ORE_STARRY, formatNumber(eq.starryNeeded))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OreSummaryTile(
    assetName: String,
    daysBadge: String,
    totalNeeded: Long,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardInnerBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = R.drawable.ic_ore,
                size = 22.dp,
            )
            ClashBadge(
                text = daysBadge,
                bgColor = palette.slotBg,
                textColor = palette.textSecondary,
            )
        }
        Text(
            text = formatNumber(totalNeeded),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OreRatePill(assetName: String, valueText: String) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AssetArtworkIcon(
            assetName = assetName,
            fallbackRes = R.drawable.ic_ore,
            size = 14.dp,
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
        )
    }
}

@Composable
fun MagicItemRoiCard(
    report: VillageProgressReport,
    strings: CoreStrings,
) {
    if (report.magicItemTop.isEmpty() && report.builderCollisions.isEmpty()) return
    val palette = ClashTheme.colors
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.books_card_title),
            accentColor = ClashGold,
            assetName = ArmyCatalog.ICON_BOOK_EVERYTHING,
            fallbackIconRes = R.drawable.ic_book,
        )
        report.builderCollisions.take(3).forEach { c ->
            val warnColor = if (palette.isDark) ClashGoldBright else ClashAmberWarn
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(warnColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    GameItemIcon(
                        iconIds = c.firstIconIds,
                        fallbackIcon = FallbackIcon.BUILDING,
                        size = 24.dp,
                    )
                    GameItemIcon(
                        iconIds = c.secondIconIds,
                        fallbackIcon = FallbackIcon.BUILDING,
                        size = 24.dp,
                    )
                }
                Text(
                    text = stringResource(R.string.books_collision_warn, c.firstName, c.secondName, (c.gapSec / 60).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = warnColor,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        report.magicItemTop.forEach { rec ->
            val (bookAsset, itemFallbackRes) = when (rec.kind) {
                MagicItemKind.BOOK_OF_BUILDING -> ArmyCatalog.ICON_BOOK_BUILDING to R.drawable.ic_cat_building
                MagicItemKind.BOOK_OF_FIGHTING -> ArmyCatalog.ICON_BOOK_FIGHTING to R.drawable.ic_cat_troop
                MagicItemKind.BOOK_OF_SPELLS -> ArmyCatalog.ICON_BOOK_SPELLS to R.drawable.ic_cat_spell
                MagicItemKind.BOOK_OF_HEROES -> ArmyCatalog.ICON_BOOK_HEROES to R.drawable.ic_coc_nav_army
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardInnerBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssetArtworkIcon(
                    assetName = bookAsset,
                    fallbackRes = R.drawable.ic_book,
                    size = 28.dp,
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.slotBg),
                    contentAlignment = Alignment.Center,
                ) {
                    AssetArtworkIcon(
                        assetName = rec.dataId.toString(),
                        fallbackRes = itemFallbackRes,
                        size = 30.dp,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = rec.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.player_lv_fmt, rec.targetLevel),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                    )
                }
                ClashBadge(
                    text = stringResource(R.string.books_save_fmt, strings.formatShortTimeLeft(rec.timeSavedSec)),
                    bgColor = ClashEmerald.copy(alpha = 0.14f),
                    textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                    leadingIconRes = R.drawable.ic_clock_mono,
                )
            }
        }
    }
}

@Composable
fun AchievementGemCard(
    onlinePlayer: OnlinePlayer?,
    catalog: GameCatalog,
    extraNames: Map<String, String> = emptyMap(),
    @Suppress("UNUSED_PARAMETER") strings: CoreStrings,
) {
    val summary = remember(onlinePlayer?.achievements) {
        AchievementGemHelper.evaluate(onlinePlayer?.achievements.orEmpty(), catalog)
    }
    if (summary.topCandidates.isEmpty()) return
    val palette = ClashTheme.colors
    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.ach_gems_title),
            accentColor = brandGold,
            assetName = ArmyCatalog.ICON_GEM,
            fallbackIconRes = R.drawable.ic_gem,
            badgeText = formatNumber(summary.totalClaimableGemsRemaining),
            badgeColor = brandGold,
        )
        summary.topCandidates.forEach { a ->
            val localizedName = ExtraNames.resolve(extraNames, a.name)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cardInnerBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.ICON_WAR_STAR,
                        fallbackRes = R.drawable.ic_star_filled,
                        size = 15.dp,
                    )
                    Text(
                        text = "$localizedName (${a.stars})",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.ICON_GEM,
                        fallbackRes = R.drawable.ic_gem,
                        size = 15.dp,
                    )
                    Text(
                        text = "+${a.nextTierGems} · ${a.progressPct}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = brandGold,
                    )
                }
                ClashProgressBar(progress = (a.progressPct / 100f).coerceIn(0f, 1f), topColor = brandGold, height = 4.dp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RankedLeagueCard(
    player: OnlinePlayer,
    insights: PlayerInsightsResponse?,
    loading: Boolean,
    extraNames: Map<String, String>,
    gameCatalog: GameCatalog,
    strings: CoreStrings,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    val elixirAccent = if (palette.isDark) ClashElixirBright else ClashElixir
    val accentColor = if (player.isLegendRanked) elixirAccent else brandGold

    val nowEpochSec = remember(insights?.fetchedAt, player.tag) { System.currentTimeMillis() / 1000L }
    val cycle = remember(nowEpochSec / 60L) { GameCalendar.rankedTournament(nowEpochSec) }
    val cycleTimeStr = strings.formatShortTimeLeft(cycle.secondsLeft)
    val cycleBadgeText = if (cycle.isActiveNow) {
        stringResource(R.string.ranked_cycle_active, cycleTimeStr)
    } else {
        stringResource(R.string.ranked_cycle_settling, cycleTimeStr)
    }
    val cycleBadgeColor = if (cycle.isActiveNow) {
        if (palette.isDark) ClashEmeraldBright else ClashEmerald
    } else {
        brandGold
    }

    val tierInfo = remember(player.leagueName, player.leagueTierId, gameCatalog) {
        gameCatalog.rankedLeagueTier(name = player.leagueName, id = player.leagueTierId)
    }
    val localizedLeague = remember(player.leagueName, extraNames) {
        val raw = player.leagueName?.takeIf { it.isNotBlank() } ?: "Unranked"
        ExtraNames.resolve(extraNames, raw)
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.ranked_card_title),
            accentColor = accentColor,
            assetName = ArmyCatalog.ICON_TROPHY,
            fallbackIconRes = R.drawable.ic_trophy,
            badgeText = cycleBadgeText,
            badgeColor = cycleBadgeColor,
        )

        // Identity row: league badge + localized name + rules | current / best trophies
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RemoteBadgeImage(
                url = player.leagueIconUrl,
                assetFallbackName = ArmyCatalog.ICON_TROPHY,
                fallbackRes = R.drawable.ic_trophy,
                size = 44.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = localizedLeague,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (tierInfo != null && (tierInfo.promotePct > 0 || tierInfo.demotePct > 0 || !tierInfo.battleModifier.isNullOrBlank())) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (tierInfo.promotePct > 0 && tierInfo.demotePct > 0) {
                            MicroPill(
                                text = stringResource(R.string.ranked_promo_demo_fmt, tierInfo.promotePct, tierInfo.demotePct),
                                bgColor = palette.cardInnerBg,
                                textColor = palette.textSecondary,
                            )
                        } else if (tierInfo.promotePct > 0) {
                            MicroPill(
                                text = stringResource(R.string.ranked_promo_only_fmt, tierInfo.promotePct),
                                bgColor = ClashEmerald.copy(alpha = 0.14f),
                                textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                            )
                        }
                        tierInfo.battleModifier?.takeIf { it.isNotBlank() }?.let { mod ->
                            val modLabel = ExtraNames.resolve(extraNames, mod)
                            MicroPill(
                                text = modLabel,
                                bgColor = (if (palette.isDark) ClashCrimsonBright else ClashCrimson).copy(alpha = 0.15f),
                                textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                                iconRes = R.drawable.ic_flame,
                            )
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.ICON_TROPHY,
                        fallbackRes = R.drawable.ic_trophy,
                        size = 15.dp,
                    )
                    Text(
                        text = formatNumber(player.trophies),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                    )
                }
                if (player.bestTrophies > 0) {
                    Text(
                        text = stringResource(R.string.army_trophies_best, formatNumber(player.bestTrophies)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }

        // KPI row: battle quota & medals cap | season attack/defense wins (and legend rank when present)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (tierInfo != null && tierInfo.battleCount > 0) {
                val quotaLabel = if (tierInfo.maxWeeklyMedals > 0) {
                    stringResource(R.string.ranked_medals_cap_fmt, formatNumber(tierInfo.maxWeeklyMedals))
                } else {
                    stringResource(R.string.ranked_tier_label)
                }
                val quotaValue = if (tierInfo.isTopLegendDaily) {
                    stringResource(R.string.ranked_daily_quota, tierInfo.battleCount)
                } else {
                    stringResource(R.string.ranked_weekly_quota, tierInfo.battleCount)
                }
                StatMiniBox(
                    label = quotaLabel,
                    value = quotaValue,
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_sword,
                    assetName = ArmyCatalog.ICON_LEAGUE_MEDALS,
                )
            }
            val winsValue = if (player.legendRank != null && player.legendRank > 0) {
                "#${formatNumber(player.legendRank)} · ${player.attackWins} / ${player.defenseWins}"
            } else {
                "${player.attackWins} / ${player.defenseWins}"
            }
            StatMiniBox(
                label = stringResource(R.string.ranked_season_wins),
                value = winsValue,
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_shield,
                assetName = ArmyCatalog.ICON_CLAN_WAR,
            )
        }

        // Legend career strip (only when Legend history fields exist)
        val hasLegendCareer = player.legendTrophies != null ||
            player.legendBestTrophies != null ||
            player.legendPrevTrophies != null
        if (hasLegendCareer) {
            ClashDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AssetArtworkIcon(
                    assetName = ArmyCatalog.ICON_TROPHY,
                    fallbackRes = R.drawable.ic_trophy,
                    size = 16.dp,
                )
                Text(
                    text = stringResource(R.string.ranked_legend_career),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                player.legendTrophies?.let { lt ->
                    MicroPill(
                        text = if (zh) "传奇杯 ${formatNumber(lt)}" else "Legend ${formatNumber(lt)}",
                        bgColor = elixirAccent.copy(alpha = 0.14f),
                        textColor = elixirAccent,
                    )
                }
                player.legendBestTrophies?.let { bt ->
                    val rankSuffix = player.legendBestRank?.takeIf { it > 0 }?.let { " (#${formatNumber(it)})" }.orEmpty()
                    MicroPill(
                        text = (if (zh) "最佳 ${formatNumber(bt)}" else "Best ${formatNumber(bt)}") + rankSuffix,
                        bgColor = brandGold.copy(alpha = 0.14f),
                        textColor = brandGold,
                    )
                }
                player.legendPrevTrophies?.let { pt ->
                    val rankSuffix = player.legendPrevRank?.takeIf { it > 0 }?.let { " (#${formatNumber(it)})" }.orEmpty()
                    MicroPill(
                        text = (if (zh) "上季 ${formatNumber(pt)}" else "Prev ${formatNumber(pt)}") + rankSuffix,
                        bgColor = palette.cardInnerBg,
                        textColor = palette.textSecondary,
                    )
                }
            }
        }

        // Archived weekly Ranked history (from ClashKing)
        val rankedHistory = insights?.rankedHistory.orEmpty()
        if (rankedHistory.isNotEmpty()) {
            ClashDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_chart),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(R.string.ranked_history_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
            }
            rankedHistory.take(6).forEach { r ->
                val histLeague = ExtraNames.resolve(extraNames, r.leagueName)
                val leftText = listOfNotNull(
                    r.season.takeIf { it.isNotBlank() },
                    histLeague.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                val rightParts = buildList {
                    r.rank?.takeIf { it > 0 }?.let { add("#$it") }
                    r.trophies?.takeIf { it > 0 }?.let { add("${formatNumber(it)}🏆") }
                    if (r.attackWins > 0) add("${r.attackWins}W")
                    if (r.attackStars > 0) add("${r.attackStars}★")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = leftText.ifBlank { "-" },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (rightParts.isNotEmpty()) {
                        Text(
                            text = rightParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = accentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        } else if (!loading && insights != null) {
            ClashDivider()
            Text(
                text = stringResource(R.string.ranked_history_empty),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
fun PlayerInsightsTabContent(
    playerTag: String?,
    settings: OnlineSettings,
    refreshNonce: Int = 0,
    strings: CoreStrings,
    playerName: String? = null,
    townHallLevel: Int = 1,
    leagueIconUrl: String? = null,
    currentTrophies: Int = 0,
    legendTrophies: Int? = null,
    isVerified: Boolean = false,
    player: OnlinePlayer? = null,
    extraNames: Map<String, String> = emptyMap(),
    gameCatalog: GameCatalog = GameCatalog.EMPTY,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    var loading by remember(playerTag) { mutableStateOf(false) }
    var insights by remember(playerTag) { mutableStateOf<PlayerInsightsResponse?>(null) }
    var failed by remember(playerTag) { mutableStateOf(false) }
    var shareLegendPayload by remember { mutableStateOf<ShareCardPayload?>(null) }

    if (shareLegendPayload != null) {
        SharePosterDialog(
            payload = shareLegendPayload!!,
            zh = zh,
            onDismiss = { shareLegendPayload = null },
        )
    }

    LaunchedEffect(playerTag, settings.enabled, refreshNonce) {
        if (playerTag.isNullOrBlank()) return@LaunchedEffect
        loading = true
        failed = false
        OnlineApiClient.fetchPlayerInsights(context, playerTag, settings, forceRefresh = refreshNonce > 0)
            .onSuccess { insights = it; failed = false }
            .onFailure { failed = true }
        loading = false
    }

    if (playerTag.isNullOrBlank()) {
        FriendlyNetworkNoticeCard(
            title = stringResource(R.string.insights_title),
            body = stringResource(R.string.insights_sync_first),
        )
        return
    }

    val isLegendPlayer = player?.isLegendRanked ?: (currentTrophies >= 4500 || legendTrophies != null)
    val ins = insights
    val legendTodayRaw = ins?.todayLegend
    val hasRealLegendToday = legendTodayRaw != null && (
        legendTodayRaw.attackCount > 0 ||
            legendTodayRaw.defenseCount > 0 ||
            legendTodayRaw.attackTrophies > 0 ||
            legendTodayRaw.defenseTrophies > 0 ||
            legendTodayRaw.trophies > 0
        )
    val hasRealLegendSeason = ins?.legendSeason != null && (
        ins.legendSeason.attacks > 0 || ins.legendSeason.defenses > 0
        )
    val showLegendBlock = isLegendPlayer || hasRealLegendToday || hasRealLegendSeason

    if (player != null) {
        RankedLeagueCard(
            player = player,
            insights = ins,
            loading = loading,
            extraNames = extraNames,
            gameCatalog = gameCatalog,
            strings = strings,
        )
    }

    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.insights_title),
            accentColor = brandGold,
            assetName = ArmyCatalog.ICON_WAR_STAR,
            fallbackIconRes = R.drawable.ic_chart,
            trailing = if (showLegendBlock) {
                {
                    val effectiveDay = legendTodayRaw ?: InsightsLegendDay(
                        day = ShareCardBuilder.todayDateText(),
                        trophies = currentTrophies,
                    )
                    ClashIconButton(
                        iconRes = R.drawable.ic_share,
                        contentDescription = stringResource(R.string.share_poster_legend_btn),
                        onClick = {
                            val payloadDay = if (effectiveDay.trophies <= 0 && currentTrophies > 0) {
                                effectiveDay.copy(trophies = currentTrophies)
                            } else effectiveDay
                            shareLegendPayload = ShareCardBuilder.buildLegendDay(
                                playerName = playerName ?: playerTag,
                                playerTag = playerTag,
                                townHallLevel = townHallLevel,
                                leagueIconUrl = leagueIconUrl,
                                today = payloadDay,
                                season = ins?.legendSeason,
                                isVerified = isVerified,
                            )
                        },
                        style = ClashIconButtonStyle.ACCENT,
                        size = 34.dp,
                        iconSize = 16.dp,
                    )
                }
            } else null,
        )
        if (loading && insights == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sync),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.insights_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        } else if (failed && insights == null) {
            FriendlyNetworkNoticeCard(
                title = stringResource(R.string.info_badge),
                body = stringResource(R.string.insights_unavailable),
            )
        }

        if (showLegendBlock) {
            val effectiveDay = legendTodayRaw ?: InsightsLegendDay(
                day = ShareCardBuilder.todayDateText(),
                trophies = currentTrophies,
            )
            val hasHitsToday = effectiveDay.attackCount > 0 || effectiveDay.defenseCount > 0 || effectiveDay.attackTrophies > 0 || effectiveDay.defenseTrophies > 0
            val sign = if (effectiveDay.netTrophies >= 0) "+" else ""
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatMiniBox(
                    label = stringResource(R.string.insights_today_legend, effectiveDay.day),
                    value = if (hasHitsToday) {
                        "+${effectiveDay.attackTrophies} / -${effectiveDay.defenseTrophies} ($sign${effectiveDay.netTrophies})"
                    } else {
                        if (zh) "待攻防同步" else "Pending hits"
                    },
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_trophy,
                    assetName = ArmyCatalog.ICON_TROPHY,
                )
                StatMiniBox(
                    label = stringResource(R.string.insights_trophies_hits),
                    value = stringResource(
                        R.string.insights_hits_fmt,
                        effectiveDay.trophies.takeIf { it > 0 } ?: currentTrophies,
                        effectiveDay.attackCount,
                        effectiveDay.defenseCount,
                    ),
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_shield,
                    assetName = ArmyCatalog.ICON_CLAN_WAR,
                )
            }
        }

        if (ins != null) {
            val ws = ins.warStats
            if (showLegendBlock) ClashDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatMiniBox(
                    label = stringResource(R.string.insights_war_3star),
                    value = "${ws.threeStarRatePct}% (${ws.triples}/${ws.attacksTotal})",
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_sword,
                    assetName = ArmyCatalog.ICON_WAR_STAR,
                )
                StatMiniBox(
                    label = stringResource(R.string.insights_avg_star_pct),
                    value = "${ws.avgStars}★ · ${ws.avgDestruction}%",
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_star_filled,
                    assetName = ArmyCatalog.ICON_WAR_STAR,
                )
            }

            ins.activity30d?.let { act ->
                if (act.gold > 0 || act.donated > 0 || act.farmingAttacks > 0 || act.rankedAttacks > 0 || act.legendAttacks > 0) {
                    ClashDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .weight(1.25f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.cardInnerBg)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.insights_loot_30d),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OreRatePill(ArmyCatalog.ICON_GOLD, strings.formatCompactNumber(act.gold))
                                OreRatePill(ArmyCatalog.ICON_ELIXIR, strings.formatCompactNumber(act.elixir))
                                OreRatePill(ArmyCatalog.ICON_DARK_ELIXIR, strings.formatCompactNumber(act.darkElixir))
                            }
                        }
                        StatMiniBox(
                            label = stringResource(R.string.insights_hits_don_30d),
                            value = "${act.farmingAttacks + act.rankedAttacks + act.legendAttacks} · ${act.donated}/${act.received}",
                            modifier = Modifier.weight(0.95f),
                            iconRes = R.drawable.ic_people,
                            assetName = ArmyCatalog.ICON_XP,
                        )
                    }
                }
            }

            if (ins.cwlHistory.isNotEmpty()) {
                ClashDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.ICON_CWL,
                        fallbackRes = R.drawable.ic_trophy,
                        size = 18.dp,
                    )
                    Text(
                        text = stringResource(R.string.insights_cwl_history),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                    )
                }
                ins.cwlHistory.take(4).forEach { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardInnerBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${c.season} · ${c.clanName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.insights_cwl_row_fmt, c.stars, c.attacksCount, c.avgDestruction.toString()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (palette.isDark) ClashGoldBright else ClashGold,
                        )
                    }
                }
            }

            if (ins.clanHistory.isNotEmpty()) {
                ClashDivider()
                Row(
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
                        text = stringResource(R.string.insights_clan_history),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                    )
                }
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
                            text = stringResource(if (isJoin) R.string.insights_join else R.string.insights_leave),
                            bgColor = (if (isJoin) ClashEmerald else ClashCrimson).copy(alpha = 0.16f),
                            textColor = if (isJoin) (if (palette.isDark) ClashEmeraldBright else ClashEmerald) else (if (palette.isDark) ClashCrimsonBright else ClashCrimson),
                            iconRes = if (isJoin) R.drawable.ic_check_mono else R.drawable.ic_chevron_right,
                        )
                        Text(
                            text = h.clanName.ifBlank { h.clanTag },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val cleanTag = playerTag.removePrefix("#")
            ClashDivider()
            ClashSettingRow(
                title = stringResource(R.string.ext_clash_of_stats),
                iconRes = R.drawable.ic_external_link,
                iconTint = if (palette.isDark) ClashGoldBright else ClashGold,
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.clashofstats.com/players/$cleanTag/summary"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            )
            ClashDivider()
            ClashSettingRow(
                title = stringResource(R.string.ext_clashspot),
                iconRes = R.drawable.ic_external_link,
                iconTint = if (palette.isDark) ClashGoldBright else ClashGold,
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://clashspot.net/en/player/$cleanTag/view"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            )
        }
    }
}

@Composable
fun ZapQuakeCard(
    export: VillageExport?,
    onlinePlayer: OnlinePlayer?,
    catalog: GameCatalog,
    names: NameMap = NameMap(emptyMap()),
    @Suppress("UNUSED_PARAMETER") strings: CoreStrings,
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

    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.zap_title),
            accentColor = brandGold,
            assetName = GameIds.LIGHTNING_SPELL.toString(),
            fallbackIconRes = R.drawable.ic_tools,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(defenses.indices.toList()) { idx ->
                val d = defenses[idx]
                ClashChoiceChip(
                    label = names.nameOrNull(d.dataId) ?: d.name,
                    selected = idx == selectedDefIdx,
                    onClick = { selectedDefIdx = idx },
                    activeTone = ClashButtonTone.GOLD,
                    leadingIconRes = R.drawable.ic_shield,
                    assetName = d.dataId.toString(),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StepperMini(
                label = names.nameOrNull(def.dataId) ?: def.name,
                value = stringResource(R.string.zap_hp_fmt, defLevelObj.lvl, defLevelObj.hp),
                assetName = def.dataId.toString(),
                fallbackIconRes = R.drawable.ic_shield,
                onDec = {
                    val idx = def.levels.indexOfFirst { it.lvl == defLevelObj.lvl }
                    if (idx > 0) defLvl = def.levels[idx - 1].lvl
                },
                onInc = {
                    val idx = def.levels.indexOfFirst { it.lvl == defLevelObj.lvl }
                    if (idx in 0 until def.levels.lastIndex) defLvl = def.levels[idx + 1].lvl
                },
                modifier = Modifier.weight(1.25f),
            )
            StepperMini(
                label = names.nameOrNull(GameIds.LIGHTNING_SPELL) ?: stringResource(R.string.zap_lightning),
                value = "${stringResource(R.string.player_lv_fmt, zapLvl)} ($zapDmg)",
                assetName = GameIds.LIGHTNING_SPELL.toString(),
                fallbackIconRes = R.drawable.ic_cat_spell,
                onDec = { if (zapLvl > 1) zapLvl-- },
                onInc = { if (zapLvl < maxZapLvl) zapLvl++ },
                modifier = Modifier.weight(1f),
            )
            StepperMini(
                label = names.nameOrNull(GameIds.EARTHQUAKE_SPELL) ?: stringResource(R.string.zap_earthquake),
                value = "${stringResource(R.string.player_lv_fmt, eqLvl)} (${eqPct.toInt()}%)",
                assetName = GameIds.EARTHQUAKE_SPELL.toString(),
                fallbackIconRes = R.drawable.ic_flame,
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
                        .background(if (opt.isOptimal) ClashEmerald.copy(alpha = if (palette.isDark) 0.22f else 0.14f) else palette.slotBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AssetArtworkIcon(
                            assetName = GameIds.LIGHTNING_SPELL.toString(),
                            fallbackRes = R.drawable.ic_cat_spell,
                            size = 24.dp,
                        )
                        Text(
                            text = "×${opt.lightnings}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                        if (opt.earthquakes > 0) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary,
                            )
                            AssetArtworkIcon(
                                assetName = GameIds.EARTHQUAKE_SPELL.toString(),
                                fallbackRes = R.drawable.ic_flame,
                                size = 24.dp,
                            )
                            Text(
                                text = "×${opt.earthquakes}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                        }
                    }
                    ClashBadge(
                        text = if (opt.isOptimal) {
                            stringResource(R.string.zap_best_space, opt.totalHousingSpace)
                        } else {
                            stringResource(R.string.zap_space, opt.totalHousingSpace)
                        },
                        bgColor = if (opt.isOptimal) ClashEmerald.copy(alpha = 0.18f) else palette.slotBg,
                        textColor = accent,
                        leadingIconRes = if (opt.isOptimal) R.drawable.ic_check_mono else null,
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
    assetName: String,
    @DrawableRes fallbackIconRes: Int,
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = fallbackIconRes,
                size = 20.dp,
                tintFallback = palette.textSecondary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            ClashIconButton(
                iconRes = R.drawable.ic_remove_minus,
                contentDescription = "-",
                onClick = onDec,
                style = ClashIconButtonStyle.TONAL,
                size = 30.dp,
                iconSize = 14.dp,
                modifier = Modifier.weight(1f),
            )
            ClashIconButton(
                iconRes = R.drawable.ic_add,
                contentDescription = "+",
                onClick = onInc,
                style = ClashIconButtonStyle.TONAL,
                size = 30.dp,
                iconSize = 14.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
