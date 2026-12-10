package com.kuswa.clashtimer.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.ChronicleRecorder
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.InsightsLegendDay
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.OnlineHero
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.ShareCardBuilder
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.ShareHeroEntry
import com.kuswa.clashtimer.core.VillageChronicleStore
import com.kuswa.clashtimer.core.VillageProgressEngine
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.containsVerifiedTag
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.GameCatalogLoader
import com.kuswa.clashtimer.data.OnlineApiClient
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
import kotlinx.coroutines.launch

enum class ArmySectionTab {
    HEROES,
    EQUIPMENT,
    TROOP,
    SPELL,
    SIEGE_PET,
    BUILDER,
}

enum class ArmyTopTab {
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

private data class ArmyCategoryPill(
    val tab: ArmySectionTab,
    val label: String,
    val pct: Int,
    val assetName: String?,
    @DrawableRes val iconRes: Int,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArmyProfileTab(
    accounts: Accounts,
    state: AppState,
    settings: AppSettings = AppSettings(),
    names: NameMap = NameMap(emptyMap()),
    extraNames: Map<String, String> = emptyMap(),
    resolvedLang: AppLanguage = AppLanguage.EN,
    model: WidgetModel? = null,
    strings: CoreStrings,
    topTab: ArmyTopTab,
    onSelectTopTab: (ArmyTopTab) -> Unit,
    sectionTab: ArmySectionTab,
    onSelectSectionTab: (ArmySectionTab) -> Unit,
    onlyUnmaxed: Boolean,
    onToggleUnmaxed: (Boolean) -> Unit,
    scrollState: ScrollState,
    refreshNonce: Int = 0,
    refreshing: Boolean,
    onRefreshOnline: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenSettings: () -> Unit = {},
    chronicles: VillageChronicleStore = VillageChronicleStore(),
    verifiedTags: Set<String> = emptySet(),
    onMarkTagVerified: (suspend (String) -> Unit)? = null,
    onRecordChronicleToday: ((String, com.kuswa.clashtimer.core.ChronicleSnapshot) -> Unit)? = null,
) {
    val context = LocalContext.current
    val catalog = remember(context) { ArmyCatalog.get(context) }
    val gameCatalog = remember(context) { GameCatalogLoader.get(context) }
    val palette = ClashTheme.colors

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefreshOnline,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.online == null || state.onlineSyncError != null) {
                OnlineStatusCard(
                    error = state.onlineSyncError,
                    hasCachedData = state.online != null,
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
            } ?: return@PullToRefreshBox
            val isCurrentVerified = verifiedTags.containsVerifiedTag(player.tag)

            val progressReport = remember(export, gameCatalog, model, names) {
                export?.let {
                    VillageProgressEngine.evaluate(
                        export = it,
                        catalog = gameCatalog,
                        builderCount = (model?.buildersTotal ?: 5).coerceAtLeast(1),
                        goldPassBoostPct = 0,
                        names = names,
                        model = model,
                    )
                }
            }
            val cosmetics = export?.cosmetics
            val cosmeticsText = if (
                cosmetics != null &&
                (cosmetics.skins > 0 || cosmetics.sceneries > 0 || cosmetics.decos > 0 || cosmetics.obstacles > 0)
            ) {
                stringResource(
                    R.string.progress_cosmetics_fmt,
                    cosmetics.skins,
                    cosmetics.sceneries,
                    cosmetics.decos,
                    cosmetics.obstacles,
                )
            } else {
                null
            }

            SegmentedIconPillBar(
                items = listOf(
                    SegmentedTabItem(ArmyTopTab.OVERVIEW, stringResource(R.string.army_top_overview), R.drawable.ic_coc_nav_army, "28000000"),
                    SegmentedTabItem(ArmyTopTab.PLANNER, stringResource(R.string.army_top_planner), R.drawable.ic_planner, ArmyCatalog.ICON_BOOK_EVERYTHING),
                    SegmentedTabItem(ArmyTopTab.INSIGHTS, stringResource(R.string.army_top_insights), R.drawable.ic_chart, ArmyCatalog.ICON_TROPHY),
                    SegmentedTabItem(ArmyTopTab.TOOLS, stringResource(R.string.army_top_tools), R.drawable.ic_tools, GameIds.LIGHTNING_SPELL.toString()),
                ),
                selected = topTab,
                onSelect = onSelectTopTab,
            )

            when (topTab) {
                ArmyTopTab.OVERVIEW -> {
                    val overviewScope = rememberCoroutineScope()
                    var shareResumePayload by remember { mutableStateOf<ShareCardPayload?>(null) }
                    var shareLegendPayload by remember { mutableStateOf<ShareCardPayload?>(null) }
                    var showVerifyDialog by remember { mutableStateOf(false) }
                    var verifyStatusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
                    if (showVerifyDialog && onMarkTagVerified != null) {
                        VerifyPlayerTokenDialog(
                            playerTag = player.tag,
                            onlineSettings = settings.online,
                            onMarkVerified = onMarkTagVerified,
                            onResult = { ok, message -> verifyStatusBanner = ok to message },
                            onDismiss = { showVerifyDialog = false },
                        )
                    }
                    if (shareResumePayload != null) {
                        SharePosterDialog(
                            payload = shareResumePayload!!,
                            zh = strings.isChinese,
                            onDismiss = { shareResumePayload = null },
                        )
                    }
                    if (shareLegendPayload != null) {
                        SharePosterDialog(
                            payload = shareLegendPayload!!,
                            zh = strings.isChinese,
                            onDismiss = { shareLegendPayload = null },
                        )
                    }
                    ChiefSummaryCard(
                        player = player,
                        customAlias = customAlias,
                        isVerified = isCurrentVerified,
                        verifyStatusBanner = verifyStatusBanner,
                        onClickVerify = if (!isCurrentVerified && onlinePlayer != null && onMarkTagVerified != null) {
                            { showVerifyDialog = true }
                        } else null,
                        strings = strings,
                        onShareResume = {
                            val homeHeroes = player.heroes
                                .filter { it.village != "builderBase" }
                                .map { h ->
                                    ShareHeroEntry(
                                        name = catalog.displayName(h.name, names, extraNames, resolvedLang),
                                        level = h.level,
                                        maxLevel = h.maxLevel,
                                        iconAsset = catalog.iconFor(h.name),
                                    )
                                }
                            shareResumePayload = ShareCardBuilder.buildVillageResume(
                                player = player,
                                progress = progressReport,
                                cosmeticsText = cosmeticsText,
                                heroes = homeHeroes,
                                zh = strings.isChinese,
                                isVerified = isCurrentVerified,
                            )
                        },
                        onShareLegend = if (player.trophies >= 4500 || player.legendTrophies != null) {
                            {
                                overviewScope.launch {
                                    val ins = OnlineApiClient.fetchPlayerInsights(context, player.tag, settings.online).getOrNull()
                                    val today = ins?.todayLegend?.let { td ->
                                        if (td.trophies <= 0 && player.trophies > 0) td.copy(trophies = player.trophies) else td
                                    } ?: InsightsLegendDay(
                                        day = ShareCardBuilder.todayDateText(),
                                        trophies = player.trophies,
                                    )
                                    shareLegendPayload = ShareCardBuilder.buildLegendDay(
                                        playerName = player.name,
                                        playerTag = player.tag,
                                        townHallLevel = player.townHallLevel,
                                        leagueIconUrl = player.leagueIconUrl,
                                        today = today,
                                        season = ins?.legendSeason,
                                        isVerified = isCurrentVerified,
                                    )
                                }
                            }
                        } else null,
                    )

                    if (player.activeSuperTroops.isNotEmpty()) {
                        val goldAccent = if (palette.isDark) ClashGoldBright else ClashGold
                        ClashCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AssetArtworkIcon(
                                    assetName = ArmyCatalog.ICON_SUPER_POTION,
                                    fallbackRes = R.drawable.ic_flame,
                                    size = 18.dp,
                                    tintFallback = goldAccent,
                                )
                                Text(
                                    text = stringResource(R.string.army_super_active),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = goldAccent,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                player.activeSuperTroops.forEach { superName ->
                                    val localized = catalog.displayName(superName, names, extraNames, resolvedLang)
                                    MicroPill(
                                        text = localized,
                                        bgColor = (if (palette.isDark) ClashElixirBright else ClashElixir).copy(alpha = 0.16f),
                                        textColor = if (palette.isDark) ClashElixirBright else ClashElixir,
                                        iconRes = R.drawable.ic_flame,
                                        assetName = catalog.iconFor(superName),
                                    )
                                }
                            }
                        }
                    }

                    if (progressReport != null) {
                        FullVillageProgressCard(
                            report = progressReport,
                            cosmeticsText = cosmeticsText,
                            strings = strings,
                        )
                    }

                    val maxing = player.maxing
                    val siegePetsPct = remember(maxing) {
                        val maxSum = maxing.siegeMachines.maxedCount + maxing.pets.maxedCount
                        val totSum = maxing.siegeMachines.totalCount + maxing.pets.totalCount
                        if (totSum > 0) (maxSum * 100) / totSum else 0
                    }
                    val tabItems = listOf(
                        ArmyCategoryPill(ArmySectionTab.HEROES, stringResource(R.string.army_cat_heroes), maxing.heroes.pct, "28000000", R.drawable.ic_coc_nav_army),
                        ArmyCategoryPill(ArmySectionTab.EQUIPMENT, stringResource(R.string.army_cat_equipment), maxing.equipment.pct, ArmyCatalog.ICON_BLACKSMITH, R.drawable.ic_sword),
                        ArmyCategoryPill(ArmySectionTab.TROOP, stringResource(R.string.army_cat_troops), maxing.homeTroops.pct, "1000006", R.drawable.ic_cat_troop),
                        ArmyCategoryPill(ArmySectionTab.SPELL, stringResource(R.string.army_cat_spells), maxing.spells.pct, "1000020", R.drawable.ic_cat_spell),
                        ArmyCategoryPill(ArmySectionTab.SIEGE_PET, stringResource(R.string.army_cat_siege_pet), siegePetsPct, GameIds.PET_HOUSE.toString(), R.drawable.ic_cat_pet),
                        ArmyCategoryPill(ArmySectionTab.BUILDER, stringResource(R.string.army_cat_bb), maxing.builderBase.pct, GameIds.BUILDER_HALL.toString(), R.drawable.ic_cat_building),
                    )
                    ArmyCategoryStrip(
                        items = tabItems,
                        selected = sectionTab,
                        onSelect = onSelectSectionTab,
                    )

                    if (sectionTab == ArmySectionTab.HEROES) {
                        val homeHeroes = remember(player.heroes) {
                            player.heroes.filter { it.village != "builderBase" }
                        }
                        HeroesFocusedCard(
                            heroes = homeHeroes,
                            catalog = catalog,
                            names = names,
                            extraNames = extraNames,
                            resolvedLang = resolvedLang,
                        )
                    } else {
                        RosterGridCard(
                            player = player,
                            tab = sectionTab,
                            catalog = catalog,
                            names = names,
                            extraNames = extraNames,
                            resolvedLang = resolvedLang,
                            onlyUnmaxed = onlyUnmaxed,
                            onToggleUnmaxed = { onToggleUnmaxed(!onlyUnmaxed) },
                        )
                    }
                }

                ArmyTopTab.PLANNER -> {
                    OrePlannerCard(
                        export = export,
                        onlinePlayer = onlinePlayer,
                        catalog = gameCatalog,
                        extraNames = extraNames,
                        strings = strings,
                    )
                    if (progressReport != null) {
                        MagicItemRoiCard(
                            report = progressReport,
                            strings = strings,
                        )
                    }
                    AchievementGemCard(
                        onlinePlayer = onlinePlayer,
                        catalog = gameCatalog,
                        extraNames = extraNames,
                        strings = strings,
                    )
                }

                ArmyTopTab.INSIGHTS -> {
                    val activeTag = export?.tag ?: player.tag
                    val accountChronicle = chronicles.forTag(activeTag)
                    VillageChronicleCard(
                        chronicle = accountChronicle,
                        currentExport = export,
                        strings = strings,
                        onRecordTodayNow = if (export != null && onRecordChronicleToday != null) {
                            {
                                val snap = ChronicleRecorder.snapshotOf(export, gameCatalog, onlinePlayer)
                                onRecordChronicleToday(export.tag, snap)
                            }
                        } else null,
                    )
                    PlayerInsightsTabContent(
                        playerTag = player.tag,
                        playerName = player.name,
                        townHallLevel = player.townHallLevel,
                        leagueIconUrl = player.leagueIconUrl,
                        currentTrophies = player.trophies,
                        legendTrophies = player.legendTrophies,
                        isVerified = isCurrentVerified,
                        settings = settings.online,
                        refreshNonce = refreshNonce,
                        strings = strings,
                    )
                }

                ArmyTopTab.TOOLS -> {
                    ZapQuakeCard(
                        export = export,
                        onlinePlayer = onlinePlayer,
                        catalog = gameCatalog,
                        names = names,
                        strings = strings,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChiefSummaryCard(
    player: OnlinePlayer,
    customAlias: String?,
    isVerified: Boolean,
    verifyStatusBanner: Pair<Boolean, String>? = null,
    onClickVerify: (() -> Unit)? = null,
    strings: CoreStrings,
    onShareResume: () -> Unit,
    onShareLegend: (() -> Unit)? = null,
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RemoteBadgeImage(
                url = player.leagueIconUrl,
                assetFallbackName = ArmyCatalog.townHallIcon(player.townHallLevel),
                fallbackRes = R.drawable.ic_shield,
                size = 44.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                    if (isVerified) {
                        VerifiedPillBadge(zh = zh, compact = true)
                    } else if (onClickVerify != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.slotBg)
                                .border(0.75.dp, palette.cardBorder, RoundedCornerShape(999.dp))
                                .clickable(onClick = onClickVerify)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shield),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = stringResource(R.string.verify_btn),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                val subLine = remember(player.tag, player.clan?.name, customAlias) {
                    listOfNotNull(
                        player.tag.takeIf { it.isNotBlank() },
                        player.clan?.name?.takeIf { it.isNotBlank() },
                        customAlias?.let { "($it)" },
                    ).joinToString(" · ")
                }
                if (subLine.isNotEmpty()) {
                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (onShareLegend == null) {
                val goldAccent = if (palette.isDark) ClashGoldBright else ClashGold
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ClashGold.copy(alpha = if (palette.isDark) 0.18f else 0.13f))
                        .border(0.8.dp, goldAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onShareResume)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = null,
                        tint = goldAccent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.share_poster_resume_btn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = goldAccent,
                        maxLines = 1,
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val thText = buildString {
                append(strings.thShort(player.townHallLevel))
                player.townHallWeaponLevel?.takeIf { it > 0 }?.let { append(" ★$it") }
            }
            MicroPill(
                text = thText,
                bgColor = ClashGold.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                iconRes = R.drawable.ic_cat_building,
                assetName = ArmyCatalog.townHallIcon(player.townHallLevel),
            )
            MicroPill(
                text = stringResource(R.string.player_lv_fmt, player.expLevel),
                bgColor = palette.slotBg,
                textColor = palette.textSecondary,
                iconRes = R.drawable.ic_star_filled,
                assetName = ArmyCatalog.ICON_XP,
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
                    iconRes = R.drawable.ic_sword,
                    assetName = ArmyCatalog.ICON_CLAN_WAR,
                )
            }
        }

        if (verifyStatusBanner != null) {
            val (ok, msg) = verifyStatusBanner
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ok) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashCrimsonBright else ClashCrimson
                },
            )
        }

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

        if (onShareLegend != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClashButton(
                    onClick = onShareResume,
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.share_poster_resume_btn), maxLines = 1)
                }
                ClashButton(
                    onClick = onShareLegend,
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.ICON_TROPHY,
                        fallbackRes = R.drawable.ic_trophy,
                        size = 14.dp,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (zh) "传奇战报图" else "Legend Report", maxLines = 1)
                }
            }
        }

        ClashDivider()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconStatTile(
                    assetName = ArmyCatalog.ICON_TROPHY,
                    fallbackRes = R.drawable.ic_trophy,
                    label = stringResource(R.string.army_trophies_best, formatNumber(player.bestTrophies)),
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
                    value = strings.formatCompactNumber(player.clanCapitalContributions.toLong()),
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
    items: List<ArmyCategoryPill>,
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
        items(items, key = { it.tab.name }) { item ->
            val isSelected = item.tab == selected
            val contentColor = if (isSelected) activeTxt else palette.textPrimary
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
                    .clickable { if (!isSelected) onSelect(item.tab) }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
            ) {
                if (item.assetName != null) {
                    AssetArtworkIcon(
                        assetName = item.assetName,
                        fallbackRes = item.iconRes,
                        size = 16.dp,
                        tintFallback = contentColor,
                    )
                } else {
                    Icon(
                        painter = painterResource(item.iconRes),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                )
                Text(
                    text = "${item.pct}%",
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
    names: NameMap,
    extraNames: Map<String, String>,
    resolvedLang: AppLanguage,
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
                text = stringResource(R.string.army_heroes_empty),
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
                val heroDisplay = catalog.displayName(hero.name, names, extraNames, resolvedLang, isBuilderBase = false)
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
                                    text = "${stringResource(R.string.player_lv_fmt, hero.level)}/${hero.maxLevel}",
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
                                val eqName = catalog.displayName(eq.name, names, extraNames, resolvedLang)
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
                            text = stringResource(R.string.army_no_gear),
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
    names: NameMap,
    extraNames: Map<String, String>,
    resolvedLang: AppLanguage,
    onlyUnmaxed: Boolean,
    onToggleUnmaxed: () -> Unit,
) {
    val palette = ClashTheme.colors

    val (sectionTitle, sectionIcon, fallbackRes) = when (tab) {
        ArmySectionTab.EQUIPMENT -> Triple(
            stringResource(R.string.army_cat_equipment),
            ArmyCatalog.ICON_BLACKSMITH,
            R.drawable.ic_sword,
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
            stringResource(R.string.army_cat_siege_pet),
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

    val rawItems = remember(player, tab, catalog, names, extraNames, resolvedLang) {
        when (tab) {
            ArmySectionTab.EQUIPMENT -> player.heroEquipment.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, names, extraNames, resolvedLang),
                    iconName = catalog.iconFor(it.name) ?: ArmyCatalog.ICON_BLACKSMITH,
                    fallbackRes = R.drawable.ic_sword,
                    level = it.level,
                    maxLevel = it.maxLevel,
                    isEpic = it.isEpic,
                    isEquipment = true,
                )
            }
            ArmySectionTab.TROOP -> player.units.filter { it.category == "troop" }.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, names, extraNames, resolvedLang, isBuilderBase = false),
                    iconName = catalog.iconFor(it.name, isBuilderBase = false),
                    fallbackRes = R.drawable.ic_cat_troop,
                    level = it.level,
                    maxLevel = it.maxLevel,
                )
            }
            ArmySectionTab.SPELL -> player.units.filter { it.category == "spell" }.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, names, extraNames, resolvedLang),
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
                    displayName = catalog.displayName(it.name, names, extraNames, resolvedLang),
                    iconName = catalog.iconFor(it.name),
                    fallbackRes = fb,
                    level = it.level,
                    maxLevel = it.maxLevel,
                )
            }
            ArmySectionTab.BUILDER -> player.units.filter { it.category == "bb_troop" || it.category == "bb_hero" }.map {
                RosterItem(
                    rawName = it.name,
                    displayName = catalog.displayName(it.name, names, extraNames, resolvedLang, isBuilderBase = true),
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
                    leadingIconRes = R.drawable.ic_filter,
                )
            },
        )

        if (displayed.isEmpty()) {
            val emptyText = when {
                rawItems.isEmpty() -> stringResource(R.string.army_empty_cat)
                onlyUnmaxed -> stringResource(R.string.army_empty_maxed)
                else -> stringResource(R.string.army_empty_none)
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
                        val epicColor = if (palette.isDark) ClashElixirBright else ClashElixir
                        Icon(
                            painter = painterResource(R.drawable.ic_star_filled),
                            contentDescription = null,
                            tint = epicColor,
                            modifier = Modifier.size(10.dp),
                        )
                        Text(
                            text = stringResource(R.string.army_epic_tag),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = epicColor,
                        )
                    } else if (item.isMaxed) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = barColor,
                            modifier = Modifier.size(10.dp),
                        )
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
