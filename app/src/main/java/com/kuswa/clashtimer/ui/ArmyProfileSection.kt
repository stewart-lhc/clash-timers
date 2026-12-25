package com.kuswa.clashtimer.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.kuswa.clashtimer.core.GameCatalog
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
import com.kuswa.clashtimer.data.ExtraNames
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
import com.kuswa.clashtimer.ui.theme.ClashGoldDeep
import com.kuswa.clashtimer.ui.theme.ClashInkDark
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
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

            AnimatedContent(
                targetState = topTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                label = "army_top_tab",
            ) { currentTopTab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (currentTopTab) {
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
                                extraNames = extraNames,
                                gameCatalog = gameCatalog,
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
                                        localizedLeagueName = player.leagueName?.let { ExtraNames.resolve(extraNames, it) },
                                    )
                                },
                                onShareLegend = if (player.isLegendRanked) {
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
                                ClashCard(contentPadding = PaddingValues(14.dp)) {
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
                                player = player,
                                extraNames = extraNames,
                                gameCatalog = gameCatalog,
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
    extraNames: Map<String, String> = emptyMap(),
    @Suppress("UNUSED_PARAMETER") gameCatalog: GameCatalog = GameCatalog.EMPTY,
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
    var showShareMenu by remember { mutableStateOf(false) }

    if (showShareMenu && onShareLegend != null) {
        ClashBottomSheet(
            title = stringResource(R.string.share_poster_title),
            onDismissRequest = { showShareMenu = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ClashSettingRow(
                    title = stringResource(R.string.share_poster_resume_btn),
                    iconRes = R.drawable.ic_share,
                    iconTint = if (palette.isDark) ClashGoldBright else ClashGold,
                    onClick = {
                        showShareMenu = false
                        onShareResume()
                    },
                )
                ClashDivider()
                ClashSettingRow(
                    title = stringResource(R.string.share_poster_legend_btn),
                    assetName = ArmyCatalog.ICON_TROPHY,
                    iconRes = R.drawable.ic_trophy,
                    iconTint = if (palette.isDark) ClashGoldBright else ClashGold,
                    onClick = {
                        showShareMenu = false
                        onShareLegend()
                    },
                )
            }
        }
    }

    ClashCard(
        contentPadding = PaddingValues(0.dp),
        borderColor = palette.heroBorder.copy(alpha = 0.72f),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            BundledShareArtImage(
                assetKey = "bg_legend_arena",
                fallbackColors = listOf(Color(0xFF331F49), Color(0xFF1A1026)),
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xBF140C1C), Color(0x9A170D21), Color(0xBC140C1C)),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RemoteBadgeImage(
                        url = player.leagueIconUrl,
                        assetFallbackName = ArmyCatalog.townHallIcon(player.townHallLevel),
                        fallbackRes = R.drawable.ic_shield,
                        size = 42.dp,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = player.name,
                            color = Color(0xFFFFFBF2),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isVerified) {
                            VerifiedSealIcon(size = 15.dp)
                        }
                    }

                    val subLine = remember(player.name, player.tag, player.clan?.name, customAlias) {
                        listOfNotNull(
                            player.tag.takeIf { it.isNotBlank() && !it.equals(player.name, ignoreCase = true) },
                            player.clan?.name?.takeIf { it.isNotBlank() },
                            customAlias?.let { "($it)" },
                        ).joinToString(" · ")
                    }
                    if (subLine.isNotEmpty()) {
                        Text(
                            text = subLine,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = Color(0xFFE0D4C3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!isVerified && onClickVerify != null) {
                    ClashIconButton(
                        iconRes = R.drawable.ic_shield,
                        contentDescription = stringResource(R.string.verify_btn),
                        onClick = onClickVerify,
                        style = ClashIconButtonStyle.TONAL,
                        size = 32.dp,
                        iconSize = 15.dp,
                        onDarkBar = true,
                    )
                }
                ClashIconButton(
                    iconRes = R.drawable.ic_share,
                    contentDescription = stringResource(R.string.share_poster_resume_btn),
                    onClick = {
                        if (onShareLegend != null) showShareMenu = true else onShareResume()
                    },
                    style = ClashIconButtonStyle.ACCENT,
                    size = 32.dp,
                    iconSize = 15.dp,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(palette.heroBorder.copy(alpha = 0.45f)),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val thText = buildString {
                append(strings.thShort(player.townHallLevel))
                player.townHallWeaponLevel?.takeIf { it > 0 }?.let { append(" ★$it") }
            }
            MicroPill(
                text = thText,
                bgColor = ClashGold.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                textColor = palette.goldAccent,
                borderColor = ClashGold.copy(alpha = 0.42f),
                iconRes = R.drawable.ic_cat_building,
                assetName = ArmyCatalog.townHallIcon(player.townHallLevel),
            )
            MicroPill(
                text = stringResource(R.string.player_lv_fmt, player.expLevel),
                bgColor = palette.slotBg,
                textColor = palette.textPrimary,
                borderColor = palette.slotBorder,
                iconRes = R.drawable.ic_star_filled,
                assetName = ArmyCatalog.ICON_XP,
            )
            player.leagueName?.takeIf { it.isNotBlank() }?.let { rawLeague ->
                val leagueBg = if (player.isLegendRanked) ClashElixir else ClashGold
                val leagueFg = if (player.isLegendRanked) {
                    if (palette.isDark) ClashElixirBright else ClashElixir
                } else {
                    palette.goldAccent
                }
                MicroPill(
                    text = ExtraNames.resolve(extraNames, rawLeague),
                    bgColor = leagueBg.copy(alpha = if (palette.isDark) 0.18f else 0.13f),
                    textColor = leagueFg,
                    borderColor = leagueBg.copy(alpha = 0.38f),
                    iconRes = R.drawable.ic_trophy,
                    assetName = ArmyCatalog.ICON_TROPHY,
                )
            }
            player.warPreference?.let { pref ->
                val optedIn = pref == "in"
                val warBg = if (optedIn) ClashEmerald else ClashCrimson
                val warColor = if (optedIn) palette.emeraldAccent else palette.crimsonAccent
                MicroPill(
                    text = stringResource(if (optedIn) R.string.army_war_in else R.string.army_war_out),
                    bgColor = warBg.copy(alpha = if (palette.isDark) 0.18f else 0.12f),
                    textColor = warColor,
                    borderColor = warBg.copy(alpha = 0.36f),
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
                color = if (ok) palette.emeraldAccent else palette.crimsonAccent,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.army_overall_progress),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                )
                Text(
                    text = "${overall.maxedCount}/${overall.totalCount} · ${overall.pct}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (overall.pct >= 100) palette.emeraldAccent else palette.goldAccent,
                )
            }
            ClashProgressBar(
                progress = (overall.pct / 100f).coerceIn(0f, 1f),
                topColor = if (overall.pct >= 100) ClashEmerald else ClashGold,
                height = 7.dp,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(palette.slotBg)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 18.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontSize = 13.sp),
                fontWeight = FontWeight.Bold,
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
    val haptic = rememberHapticTick()

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items, key = { it.tab.name }) { item ->
            val isSelected = item.tab == selected
            val shape = RoundedCornerShape(8.dp)
            val contentColor = if (isSelected) {
                if (palette.isDark) ClashGoldBright else Color(0xFF262320)
            } else palette.textSecondary

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .height(30.dp)
                    .clip(shape)
                    .background(
                        if (isSelected) {
                            if (palette.isDark) Color(0xFF5A4A3E) else Color.White
                        } else {
                            palette.slotBg
                        },
                    )
                    .clickable {
                        if (!isSelected) {
                            haptic()
                            onSelect(item.tab)
                        }
                    }
                    .padding(horizontal = 9.dp),
            ) {
                if (item.assetName != null) {
                    AssetArtworkIcon(
                        assetName = item.assetName,
                        fallbackRes = item.iconRes,
                        size = 14.dp,
                        tintFallback = contentColor,
                    )
                } else {
                    Icon(
                        painter = painterResource(item.iconRes),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                )
                Text(
                    text = "${item.pct}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) {
                        if (palette.isDark) Color(0xFFF5DFB0) else Color(0xFF4A2D09)
                    } else palette.textSecondary,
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.slotBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            AssetArtworkIcon(
                                assetName = heroIcon,
                                fallbackRes = R.drawable.ic_coc_nav_army,
                                size = 34.dp,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = heroDisplay,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${stringResource(R.string.player_lv_fmt, hero.level)}/${hero.maxLevel}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (maxed) palette.emeraldAccent else palette.goldAccent,
                                )
                            }
                            ClashProgressBar(
                                progress = progress,
                                topColor = if (maxed) ClashEmerald else ClashGold,
                                height = 5.5.dp,
                            )
                        }
                    }

                    if (hero.equipment.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            hero.equipment.forEach { eq ->
                                val eqMaxed = eq.maxLevel > 0 && eq.level >= eq.maxLevel
                                val eqIcon = catalog.iconFor(eq.name) ?: ArmyCatalog.ICON_BLACKSMITH
                                val eqName = catalog.displayName(eq.name, names, extraNames, resolvedLang)
                                val chipBg = if (eq.isEpic) {
                                    ClashElixir.copy(alpha = if (palette.isDark) 0.22f else 0.12f)
                                } else {
                                    palette.slotBg
                                }
                                val lvColor = when {
                                    eqMaxed -> palette.emeraldAccent
                                    eq.isEpic -> palette.elixirAccent
                                    else -> palette.goldAccent
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(chipBg)
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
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
                ClashIconButton(
                    iconRes = R.drawable.ic_filter,
                    contentDescription = stringResource(R.string.army_only_unmaxed),
                    onClick = onToggleUnmaxed,
                    style = if (onlyUnmaxed) ClashIconButtonStyle.ACCENT else ClashIconButtonStyle.TONAL,
                    size = 34.dp,
                    iconSize = 16.dp,
                    badgeDot = onlyUnmaxed,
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
            .clip(RoundedCornerShape(14.dp))
            .background(tileBg)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            contentDescription = stringResource(R.string.army_epic_tag),
                            tint = epicColor,
                            modifier = Modifier.size(11.dp),
                        )
                    } else if (item.isMaxed) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check_mono),
                            contentDescription = stringResource(R.string.army_max_tag),
                            tint = barColor,
                            modifier = Modifier.size(11.dp),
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
