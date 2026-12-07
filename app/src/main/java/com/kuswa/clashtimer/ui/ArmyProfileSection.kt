package com.kuswa.clashtimer.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.OnlineHero
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.VillageProgressEngine
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.GameCatalogLoader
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

private enum class ArmySectionTab {
    HEROES,
    EQUIPMENT,
    TROOP,
    SPELL,
    SIEGE_PET,
    BUILDER,
}

private enum class ArmyTopTab {
    OVERVIEW,
    PLANNER,
    INSIGHTS,
    TOOLS,
}

private data class RosterItem(
    val rawName: String,
    val displayName: String,
    val iconName: String?,
    @DrawableRes val fallbackRes: Int,
    val level: Int,
    val maxLevel: Int,
    val isEpic: Boolean = false,
    val isEquipment: Boolean = false,
) {
    val isMaxed: Boolean get() = maxLevel > 0 && level >= maxLevel
    val progress: Float
        get() = if (maxLevel > 0) (level.toFloat() / maxLevel).coerceIn(0f, 1f) else 0f
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArmyProfileTab(
    accounts: Accounts,
    state: AppState,
    settings: AppSettings = AppSettings(),
    names: NameMap = NameMap(emptyMap()),
    model: WidgetModel? = null,
    strings: CoreStrings,
    refreshing: Boolean,
    onRefreshOnline: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val catalog = remember(context) { ArmyCatalog.get(context) }
    val gameCatalog = remember(context) { GameCatalogLoader.get(context) }
    val zh = strings.isChinese
    var topTab by remember { mutableStateOf(ArmyTopTab.OVERVIEW) }
    var selectedTab by remember { mutableStateOf(ArmySectionTab.HEROES) }
    var onlyUnmaxed by remember { mutableStateOf(false) }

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

        val export = state.export
        val onlinePlayer = state.online?.player
        val customAlias = remember(accounts, onlinePlayer, export) {
            val tag = onlinePlayer?.tag ?: export?.tag
            if (tag == null) null
            else accounts.displayNames[tag]?.trim()?.takeIf { it.isNotEmpty() && it != onlinePlayer?.name }
        }
        val player = remember(onlinePlayer, export, customAlias, gameCatalog) {
            onlinePlayer ?: export?.let { buildOfflinePlayerFromExport(it, customAlias, gameCatalog) }
        } ?: return

        val progressReport = remember(export, gameCatalog, settings.goldPassBoostPct, model, names) {
            export?.let {
                VillageProgressEngine.evaluate(
                    export = it,
                    catalog = gameCatalog,
                    builderCount = (model?.buildersTotal ?: 5).coerceAtLeast(1),
                    goldPassBoostPct = settings.goldPassBoostPct,
                    names = names,
                    model = model,
                )
            }
        }
        val cosmeticsText = remember(export, zh) {
            val c = export?.cosmetics ?: return@remember null
            if (c.skins == 0 && c.sceneries == 0 && c.decos == 0 && c.obstacles == 0 && c.emotes == 0) {
                null
            } else if (zh) {
                "皮肤 ${c.skins} · 场景 ${c.sceneries} · 装饰 ${c.decos} · 障碍物 ${c.obstacles}"
            } else {
                "${c.skins} skins · ${c.sceneries} sceneries · ${c.decos} decos · ${c.obstacles} obstacles"
            }
        }

        ClashSegmentedBar(
            items = listOf(
                ArmyTopTab.OVERVIEW to (if (zh) "总览" else "Overview"),
                ArmyTopTab.PLANNER to (if (zh) "规划" else "Planner"),
                ArmyTopTab.INSIGHTS to (if (zh) "趋势" else "Insights"),
                ArmyTopTab.TOOLS to (if (zh) "工具" else "Tools"),
            ),
            selected = topTab,
            onSelect = { topTab = it },
        )

        when (topTab) {
            ArmyTopTab.OVERVIEW -> {
                // 1. Compact Chief Profile + Overall Maxing Card
                ChiefSummaryCard(
                    player = player,
                    customAlias = customAlias,
                    strings = strings,
                )

                if (player.activeSuperTroops.isNotEmpty()) {
                    ClashCard(contentPadding = PaddingValues(12.dp)) {
                        Text(
                            text = if (zh) "当前激活超级部队" else "Active Super Troops",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ClashTheme.colors.isDark) ClashGoldBright else ClashGold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            player.activeSuperTroops.forEach { superName ->
                                val localized = catalog.displayName(superName, zh)
                                MicroPill(
                                    text = "⚡ $localized",
                                    bgColor = (if (ClashTheme.colors.isDark) ClashElixirBright else ClashElixir).copy(alpha = 0.16f),
                                    textColor = if (ClashTheme.colors.isDark) ClashElixirBright else ClashElixir,
                                )
                            }
                        }
                    }
                }

                if (progressReport != null) {
                    FullVillageProgressCard(
                        report = progressReport,
                        cosmeticsText = cosmeticsText,
                        zh = zh,
                    )
                }

                // 2. Clean 1-line scrollable Category Tabs with live % completion
                val maxing = player.maxing
                val siegePetsPct = remember(maxing) {
                    val maxSum = maxing.siegeMachines.maxedCount + maxing.pets.maxedCount
                    val totSum = maxing.siegeMachines.totalCount + maxing.pets.totalCount
                    if (totSum > 0) (maxSum * 100) / totSum else 0
                }
                val tabItems = listOf(
                    Triple(ArmySectionTab.HEROES, stringResource(R.string.army_cat_heroes), maxing.heroes.pct),
                    Triple(ArmySectionTab.EQUIPMENT, stringResource(R.string.army_cat_equipment), maxing.equipment.pct),
                    Triple(ArmySectionTab.TROOP, stringResource(R.string.army_cat_troops), maxing.homeTroops.pct),
                    Triple(ArmySectionTab.SPELL, stringResource(R.string.army_cat_spells), maxing.spells.pct),
                    Triple(ArmySectionTab.SIEGE_PET, if (zh) "攻城宠" else "Siege+", siegePetsPct),
                    Triple(ArmySectionTab.BUILDER, stringResource(R.string.army_cat_bb), maxing.builderBase.pct),
                )
                ArmyCategoryStrip(
                    items = tabItems,
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                )

                // 3. Single focused Roster Card with real CoC artwork
                if (selectedTab == ArmySectionTab.HEROES) {
                    val homeHeroes = remember(player.heroes) {
                        player.heroes.filter { it.village != "builderBase" }
                    }
                    HeroesFocusedCard(
                        heroes = homeHeroes,
                        catalog = catalog,
                        zh = zh,
                    )
                } else {
                    RosterGridCard(
                        player = player,
                        tab = selectedTab,
                        catalog = catalog,
                        onlyUnmaxed = onlyUnmaxed,
                        onToggleUnmaxed = { onlyUnmaxed = !onlyUnmaxed },
                        zh = zh,
                    )
                }
            }

            ArmyTopTab.PLANNER -> {
                OrePlannerCard(
                    export = export,
                    onlinePlayer = onlinePlayer,
                    catalog = gameCatalog,
                    zh = zh,
                )
                if (progressReport != null) {
                    MagicItemRoiCard(
                        report = progressReport,
                        zh = zh,
                    )
                }
                AchievementGemCard(
                    onlinePlayer = onlinePlayer,
                    catalog = gameCatalog,
                    zh = zh,
                )
            }

            ArmyTopTab.INSIGHTS -> {
                PlayerInsightsTabContent(
                    playerTag = player.tag,
                    settings = settings.online,
                    zh = zh,
                )
            }

            ArmyTopTab.TOOLS -> {
                ZapQuakeCard(
                    export = export,
                    onlinePlayer = onlinePlayer,
                    catalog = gameCatalog,
                    zh = zh,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChiefSummaryCard(
    player: OnlinePlayer,
    customAlias: String?,
    strings: CoreStrings,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val overall = player.maxing.overall
    val progressColor = if (overall.pct >= 100) {
        if (palette.isDark) ClashEmeraldBright else ClashEmerald
    } else {
        if (palette.isDark) ClashGoldBright else ClashGold
    }

    ClashCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RemoteBadgeImage(
                url = player.leagueIconUrl,
                assetFallbackName = ArmyCatalog.townHallIcon(player.townHallLevel),
                fallbackRes = R.drawable.ic_shield,
                size = 48.dp,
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
                        text = player.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (customAlias != null) {
                        Text(
                            text = "($customAlias)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val thText = buildString {
                        append(strings.thShort(player.townHallLevel))
                        player.townHallWeaponLevel?.takeIf { it > 0 }?.let { append(" ★$it") }
                    }
                    MicroPill(
                        text = thText,
                        bgColor = ClashGold.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                        textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                    )
                    MicroPill(
                        text = "EXP ${player.expLevel}",
                        bgColor = palette.slotBg,
                        textColor = palette.textSecondary,
                    )
                    player.warPreference?.let { pref ->
                        val optedIn = pref == "in"
                        val warColor = if (optedIn) {
                            if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        } else {
                            if (palette.isDark) ClashCrimsonBright else ClashCrimson
                        }
                        MicroPill(
                            text = stringResource(if (optedIn) R.string.army_war_in else R.string.army_war_out),
                            bgColor = warColor.copy(alpha = 0.14f),
                            textColor = warColor,
                        )
                    }
                }
            }
        }

        // Overall technology maxing bar
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.army_overall_progress),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary,
                )
                Text(
                    text = "${overall.maxedCount}/${overall.totalCount} · ${overall.pct}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = progressColor,
                )
            }
            ClashProgressBar(
                progress = (overall.pct / 100f).coerceIn(0f, 1f),
                topColor = progressColor,
                height = 6.dp,
            )
        }

        ClashDivider()

        // Clean 2x2 stat grid with official CoC icons
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconStatTile(
                    assetName = ArmyCatalog.ICON_TROPHY,
                    fallbackRes = R.drawable.ic_spark,
                    label = if (zh) "当前杯数 (最高 ${formatNumber(player.bestTrophies)})" else "Trophies (Best ${formatNumber(player.bestTrophies)})",
                    value = formatNumber(player.trophies),
                    modifier = Modifier.weight(1f),
                )
                IconStatTile(
                    assetName = ArmyCatalog.ICON_WAR_STAR,
                    fallbackRes = R.drawable.ic_coc_nav_war,
                    label = stringResource(R.string.army_stat_stars),
                    value = formatNumber(player.warStars),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconStatTile(
                    assetName = ArmyCatalog.ICON_XP,
                    fallbackRes = R.drawable.ic_cat_troop,
                    label = stringResource(R.string.army_stat_donations),
                    value = "${formatNumber(player.donations)} / ${formatNumber(player.donationsReceived)}",
                    modifier = Modifier.weight(1f),
                )
                IconStatTile(
                    assetName = ArmyCatalog.ICON_CAPITAL_GOLD,
                    fallbackRes = R.drawable.ic_cat_building,
                    label = stringResource(R.string.army_stat_capital),
                    value = formatCompactNumber(player.clanCapitalContributions.toLong()),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun IconStatTile(
    assetName: String,
    @DrawableRes fallbackRes: Int,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardInnerBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 18.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ArmyCategoryStrip(
    items: List<Triple<ArmySectionTab, String, Int>>,
    selected: ArmySectionTab,
    onSelect: (ArmySectionTab) -> Unit,
) {
    val palette = ClashTheme.colors
    val activeBg = if (palette.isDark) ClashGoldBright else ClashGold
    val activeTxt = if (palette.isDark) Color(0xFF141814) else Color.White

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        items(items, key = { it.first.name }) { (tab, label, pct) ->
            val isSelected = tab == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) activeBg else palette.cardBg)
                    .then(
                        if (!isSelected) Modifier.border(0.75.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                        else Modifier,
                    )
                    .clickable { if (!isSelected) onSelect(tab) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) activeTxt else palette.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isSelected) activeTxt.copy(alpha = 0.85f) else palette.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroesFocusedCard(
    heroes: List<OnlineHero>,
    catalog: ArmyCatalog,
    zh: Boolean,
) {
    val palette = ClashTheme.colors
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.army_heroes_title),
            accentColor = ClashGold,
            assetName = "28000000",
            fallbackIconRes = R.drawable.ic_coc_nav_army,
            badgeText = "${heroes.size}",
            badgeColor = ClashGold,
        )

        if (heroes.isEmpty()) {
            Text(
                text = if (zh) "尚未解锁家乡英雄" else "No home heroes unlocked",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            return@ClashCard
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            heroes.forEachIndexed { idx, hero ->
                val maxed = hero.maxLevel > 0 && hero.level >= hero.maxLevel
                val progress = if (hero.maxLevel > 0) (hero.level.toFloat() / hero.maxLevel).coerceIn(0f, 1f) else 0f
                val heroIcon = catalog.iconFor(hero.name, isBuilderBase = false) ?: "28000000"
                val heroDisplay = catalog.displayName(hero.name, zh, isBuilderBase = false)
                val barColor = if (maxed) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashGoldBright else ClashGold
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AssetArtworkIcon(
                            assetName = heroIcon,
                            fallbackRes = R.drawable.ic_coc_nav_army,
                            size = 46.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = heroDisplay,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Lv ${hero.level}/${hero.maxLevel}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = if (maxed) {
                                        if (palette.isDark) ClashEmeraldBright else ClashEmerald
                                    } else {
                                        palette.textSecondary
                                    },
                                )
                            }
                            ClashProgressBar(
                                progress = progress,
                                topColor = barColor,
                                height = 5.dp,
                            )
                        }
                    }

                    if (hero.equipment.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            hero.equipment.forEach { eq ->
                                val eqMaxed = eq.maxLevel > 0 && eq.level >= eq.maxLevel
                                val eqIcon = catalog.iconFor(eq.name) ?: ArmyCatalog.ICON_BLACKSMITH
                                val eqName = catalog.displayName(eq.name, zh)
                                val chipBg = if (eq.isEpic) {
                                    ClashElixir.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
                                } else {
                                    palette.cardInnerBg
                                }
                                val lvColor = when {
                                    eqMaxed -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                                    eq.isEpic -> if (palette.isDark) ClashElixirBright else ClashElixir
                                    else -> if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(chipBg)
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    AssetArtworkIcon(
                                        assetName = eqIcon,
                                        fallbackRes = R.drawable.ic_coc_nav_army,
                                        size = 22.dp,
                                    )
                                    Text(
                                        text = eqName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${eq.level}/${eq.maxLevel}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = lvColor,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (zh) "暂未佩戴装备" else "No gear equipped",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                }
                if (idx < heroes.lastIndex) ClashDivider()
            }
        }
    }
}

@Composable
private fun RosterGridCard(
    player: OnlinePlayer,
    tab: ArmySectionTab,
    catalog: ArmyCatalog,
    onlyUnmaxed: Boolean,
    onToggleUnmaxed: () -> Unit,
    zh: Boolean,
) {
    val palette = ClashTheme.colors

    val (sectionTitle, sectionIcon, fallbackRes) = when (tab) {
        ArmySectionTab.EQUIPMENT -> Triple(
            stringResource(R.string.army_cat_equipment),
            ArmyCatalog.ICON_BLACKSMITH,
            R.drawable.ic_coc_nav_army,
        )
        ArmySectionTab.TROOP -> Triple(
            stringResource(R.string.army_cat_troops),
            "1000006",
            R.drawable.ic_cat_troop,
        )
        ArmySectionTab.SPELL -> Triple(
            stringResource(R.string.army_cat_spells),
            "1000020",
            R.drawable.ic_cat_spell,
        )
        ArmySectionTab.SIEGE_PET -> Triple(
            if (zh) "攻城机器与战宠" else "Siege & Pets",
            GameIds.PET_HOUSE.toString(),
            R.drawable.ic_cat_pet,
        )
        ArmySectionTab.BUILDER -> Triple(
            stringResource(R.string.army_cat_bb),
            GameIds.BUILDER_HALL.toString(),
            R.drawable.ic_cat_building,
        )
        ArmySectionTab.HEROES -> Triple("", "", R.drawable.ic_coc_nav_army)
    }

    val rawItems = remember(player, tab, catalog, zh) {
        when (tab) {
            ArmySectionTab.EQUIPMENT -> player.heroEquipment.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, zh),
                    iconName = catalog.iconFor(it.name) ?: ArmyCatalog.ICON_BLACKSMITH,
                    fallbackRes = R.drawable.ic_coc_nav_army,
                    level = it.level,
                    maxLevel = it.maxLevel,
                    isEpic = it.isEpic,
                    isEquipment = true,
                )
            }
            ArmySectionTab.TROOP -> player.units.filter { it.category == "troop" }.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, zh, isBuilderBase = false),
                    iconName = catalog.iconFor(it.name, isBuilderBase = false),
                    fallbackRes = R.drawable.ic_cat_troop,
                    level = it.level,
                    maxLevel = it.maxLevel,
                )
            }
            ArmySectionTab.SPELL -> player.units.filter { it.category == "spell" }.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, zh),
                    iconName = catalog.iconFor(it.name),
                    fallbackRes = R.drawable.ic_cat_spell,
                    level = it.level,
                    maxLevel = it.maxLevel,
                )
            }
            ArmySectionTab.SIEGE_PET -> player.units.filter { it.category == "siege" || it.category == "pet" }.map {
                val fb = if (it.category == "pet") R.drawable.ic_cat_pet else R.drawable.ic_cat_troop
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, zh),
                    iconName = catalog.iconFor(it.name),
                    fallbackRes = fb,
                    level = it.level,
                    maxLevel = it.maxLevel,
                )
            }
            ArmySectionTab.BUILDER -> player.units.filter { it.category == "bb_troop" || it.category == "bb_hero" }.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, zh, isBuilderBase = true),
                    iconName = catalog.iconFor(it.name, isBuilderBase = true),
                    fallbackRes = R.drawable.ic_cat_troop,
                    level = it.level,
                    maxLevel = it.maxLevel,
                )
            }
            ArmySectionTab.HEROES -> emptyList()
        }
    }

    val displayed = remember(rawItems, onlyUnmaxed) {
        if (onlyUnmaxed) rawItems.filter { !it.isMaxed } else rawItems
    }
    val maxedCount = rawItems.count { it.isMaxed }

    ClashCard {
        SectionHeaderRow(
            title = sectionTitle,
            accentColor = ClashGold,
            assetName = sectionIcon,
            fallbackIconRes = fallbackRes,
            badgeText = "$maxedCount/${rawItems.size}",
            badgeColor = if (maxedCount >= rawItems.size && rawItems.isNotEmpty()) {
                if (palette.isDark) ClashEmeraldBright else ClashEmerald
            } else {
                palette.textSecondary
            },
            trailing = {
                ClashChoiceChip(
                    label = stringResource(R.string.army_only_unmaxed),
                    selected = onlyUnmaxed,
                    onClick = onToggleUnmaxed,
                    activeTone = ClashButtonTone.ROYAL_BLUE,
                )
            },
        )

        if (displayed.isEmpty()) {
            val emptyText = when {
                rawItems.isEmpty() -> if (zh) "暂无该分类数据" else "No entries in this category"
                onlyUnmaxed -> if (zh) "该分类已全部满级！" else "Everything in this category is maxed!"
                else -> if (zh) "暂无数据" else "No items"
            }
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (onlyUnmaxed && rawItems.isNotEmpty()) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    palette.textSecondary
                },
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayed.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { item ->
                            RosterIconTile(
                                item = item,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RosterIconTile(
    item: RosterItem,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    val barColor = when {
        item.isMaxed -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        item.isEpic -> if (palette.isDark) ClashElixirBright else ClashElixir
        else -> if (palette.isDark) ClashGoldBright else ClashGold
    }
    val tileBg = if (item.isEpic) {
        ClashElixir.copy(alpha = if (palette.isDark) 0.11f else 0.07f)
    } else {
        palette.cardInnerBg
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tileBg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssetArtworkIcon(
                assetName = item.iconName ?: "",
                fallbackRes = item.fallbackRes,
                size = 34.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${item.level}/${item.maxLevel}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 11.sp,
                        ),
                        color = if (item.isMaxed) barColor else palette.textSecondary,
                    )
                    if (item.isEpic && !item.isMaxed) {
                        Text(
                            text = stringResource(R.string.army_epic_tag),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (palette.isDark) ClashElixirBright else ClashElixir,
                        )
                    } else if (item.isMaxed) {
                        Text(
                            text = stringResource(R.string.army_max_tag),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = barColor,
                        )
                    }
                }
            }
        }

        ClashProgressBar(
            progress = item.progress,
            topColor = barColor,
            height = 4.dp,
        )
    }
}
