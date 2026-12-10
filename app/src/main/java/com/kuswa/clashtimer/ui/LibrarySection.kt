package com.kuswa.clashtimer.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.kuswa.clashtimer.core.ArmyCompItem
import com.kuswa.clashtimer.core.ArmyReadinessChecker
import com.kuswa.clashtimer.core.BaseLayoutItem
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.GameCatalog
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.LibraryFavorites
import com.kuswa.clashtimer.core.LibraryMetaResponse
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.PersonalVault
import com.kuswa.clashtimer.core.PersonalVaultItem
import com.kuswa.clashtimer.core.ReadinessLevel
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ClashDeepLinkLauncher
import com.kuswa.clashtimer.data.GameCatalogLoader
import com.kuswa.clashtimer.data.LibraryApiClient
import com.kuswa.clashtimer.data.RemoteImageCache
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class LibrarySubTab { BASES, ARMIES, SAVED }

private data class DetailTarget(
    val base: BaseLayoutItem? = null,
    val army: ArmyCompItem? = null,
    val autoPlayVideo: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySection(
    accounts: Accounts,
    state: AppState?,
    settings: AppSettings,
    favorites: LibraryFavorites,
    names: NameMap = NameMap(emptyMap()),
    extraNames: Map<String, String> = emptyMap(),
    resolvedLang: AppLanguage = AppLanguage.EN,
    strings: CoreStrings,
    subTab: LibrarySubTab,
    onSelectSubTab: (LibrarySubTab) -> Unit,
    listState: LazyListState,
    onToggleFavoriteBase: (BaseLayoutItem) -> Unit,
    onToggleFavoriteArmy: (ArmyCompItem) -> Unit,
    vault: PersonalVault = PersonalVault(),
    onUpsertVaultItem: (PersonalVaultItem) -> Unit = {},
    onDeleteVaultItem: (String) -> Unit = {},
    onRecordVaultWin: (String) -> Unit = {},
    onRecordVaultLoss: (String) -> Unit = {},
    onResetVaultRecord: (String) -> Unit = {},
    onRecordFavWin: (String) -> Unit = {},
    onRecordFavLoss: (String) -> Unit = {},
    onSaveFavNote: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    val catalog = remember(context) { ArmyCatalog.get(context) }

    val onlinePlayer = state?.online?.player
    val export = state?.export
    val gameCatalog = remember(context) { GameCatalogLoader.get(context) }
    val playerHomeTh = onlinePlayer?.townHallLevel ?: export?.townHallLevel
    val playerBuilderBh = onlinePlayer?.builderHallLevel ?: export?.builderHallLevel
    val useZhContent = resolvedLang == AppLanguage.ZH_CN || resolvedLang == AppLanguage.ZH_TW
    val apiLangParam = if (useZhContent) "zh" else "en"
    val defaultRegion = remember(context, useZhContent) { ClashDeepLinkLauncher.defaultRegion(context, useZhContent) }

    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        delay(320)
        debouncedQuery = searchQuery.trim()
    }

    var lastAccountTag by rememberSaveable { mutableStateOf<String?>(null) }
    var baseVillage by rememberSaveable { mutableStateOf("home") }
    var baseRegion by rememberSaveable { mutableStateOf(defaultRegion) }
    var baseThFilter by rememberSaveable { mutableIntStateOf(playerHomeTh ?: 0) }
    var baseCategory by rememberSaveable { mutableStateOf("all") }
    var baseTag by rememberSaveable { mutableStateOf("all") }
    var baseProOnly by rememberSaveable { mutableStateOf(false) }
    var baseSort by rememberSaveable { mutableStateOf("recommended") }
    var baseHasVideo by rememberSaveable { mutableStateOf(false) }

    var armyThFilter by rememberSaveable { mutableIntStateOf(playerHomeTh ?: 0) }
    var armyStyle by rememberSaveable { mutableStateOf("all") }
    var armyScenario by rememberSaveable { mutableStateOf("all") }
    var armyDifficulty by rememberSaveable { mutableIntStateOf(0) }
    var armyUnit by rememberSaveable { mutableStateOf("all") }
    var armyProOnly by rememberSaveable { mutableStateOf(false) }
    var armySort by rememberSaveable { mutableStateOf("recommended") }
    var armyHasVideo by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(accounts.current, playerHomeTh) {
        if (accounts.current != lastAccountTag) {
            lastAccountTag = accounts.current
            if (playerHomeTh != null && playerHomeTh >= 4) {
                baseThFilter = if (baseVillage == "builder") (playerBuilderBh ?: 0) else playerHomeTh
                armyThFilter = playerHomeTh
            }
        }
    }

    var meta by remember { mutableStateOf<LibraryMetaResponse?>(null) }
    var bases by remember { mutableStateOf<List<BaseLayoutItem>>(emptyList()) }
    var basesHasMore by remember { mutableStateOf(false) }
    var basesOffset by remember { mutableIntStateOf(0) }
    var basesLoading by remember { mutableStateOf(false) }
    var basesFailed by remember { mutableStateOf(false) }

    var armies by remember { mutableStateOf<List<ArmyCompItem>>(emptyList()) }
    var armiesHasMore by remember { mutableStateOf(false) }
    var armiesOffset by remember { mutableIntStateOf(0) }
    var armiesLoading by remember { mutableStateOf(false) }
    var armiesFailed by remember { mutableStateOf(false) }

    var refreshNonce by remember { mutableIntStateOf(0) }
    var forceRefreshNext by remember { mutableStateOf(false) }
    var pullRefreshing by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var activeDetail by remember { mutableStateOf<DetailTarget?>(null) }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(3600)
            feedbackBanner = null
        }
    }

    LaunchedEffect(refreshNonce) {
        LibraryApiClient.fetchMeta(
            context = context,
            settings = settings.online,
            forceRefresh = forceRefreshNext,
        ).onSuccess { meta = it }
    }

    LaunchedEffect(
        subTab,
        baseThFilter,
        baseVillage,
        baseRegion,
        baseCategory,
        baseTag,
        baseProOnly,
        debouncedQuery,
        baseHasVideo,
        baseSort,
        apiLangParam,
        refreshNonce,
    ) {
        if (subTab != LibrarySubTab.BASES) return@LaunchedEffect
        basesLoading = true
        basesFailed = false
        val force = forceRefreshNext
        forceRefreshNext = false
        LibraryApiClient.fetchBases(
            context = context,
            settings = settings.online,
            th = baseThFilter.takeIf { it > 0 },
            village = baseVillage,
            region = baseRegion,
            category = baseCategory.takeIf { it != "all" },
            tag = baseTag.takeIf { it != "all" },
            tier = if (baseProOnly) "pro" else null,
            q = debouncedQuery.takeIf { it.isNotEmpty() },
            hasVideo = baseHasVideo,
            sort = baseSort,
            lang = apiLangParam,
            limit = 20,
            offset = 0,
            forceRefresh = force,
        ).onSuccess { res ->
            bases = res.items
            basesHasMore = res.hasMore
            basesOffset = res.nextOffset
            basesFailed = false
        }.onFailure {
            basesFailed = true
        }
        basesLoading = false
        pullRefreshing = false
    }

    LaunchedEffect(
        subTab,
        armyThFilter,
        armyStyle,
        armyScenario,
        armyDifficulty,
        armyUnit,
        armyProOnly,
        debouncedQuery,
        armyHasVideo,
        armySort,
        apiLangParam,
        refreshNonce,
    ) {
        if (subTab != LibrarySubTab.ARMIES) return@LaunchedEffect
        armiesLoading = true
        armiesFailed = false
        val force = forceRefreshNext
        forceRefreshNext = false
        LibraryApiClient.fetchArmies(
            context = context,
            settings = settings.online,
            th = armyThFilter.takeIf { it > 0 },
            style = armyStyle.takeIf { it != "all" },
            scenario = armyScenario.takeIf { it != "all" },
            difficulty = armyDifficulty.takeIf { it in 1..3 },
            unit = armyUnit.takeIf { it != "all" },
            tier = if (armyProOnly) "pro" else null,
            q = debouncedQuery.takeIf { it.isNotEmpty() },
            hasVideo = armyHasVideo,
            sort = armySort,
            lang = apiLangParam,
            limit = 20,
            offset = 0,
            forceRefresh = force,
        ).onSuccess { res ->
            armies = res.items
            armiesHasMore = res.hasMore
            armiesOffset = res.nextOffset
            armiesFailed = false
        }.onFailure {
            armiesFailed = true
        }
        armiesLoading = false
        pullRefreshing = false
    }

    activeDetail?.let { target ->
        LibraryDetailDialog(
            base = target.base,
            army = target.army,
            onlinePlayer = onlinePlayer,
            export = export,
            gameCatalog = gameCatalog,
            names = names,
            extraNames = extraNames,
            resolvedLang = resolvedLang,
            strings = strings,
            isFavorited = when {
                target.base != null -> favorites.isBaseFavorited(target.base.id)
                target.army != null -> favorites.isArmyFavorited(target.army.id)
                else -> false
            },
            preferCnClient = baseRegion == "cn",
            settings = settings.online,
            autoPlayVideo = target.autoPlayVideo,
            onToggleFavorite = {
                target.base?.let(onToggleFavoriteBase)
                target.army?.let(onToggleFavoriteArmy)
            },
            onDismiss = { activeDetail = null },
        )
    }

    val activeSecondaryCount = if (subTab == LibrarySubTab.BASES) {
        listOf(
            baseVillage != "home",
            baseCategory != "all",
            baseTag != "all",
            baseSort != "recommended",
        ).count { it }
    } else if (subTab == LibrarySubTab.ARMIES) {
        listOf(
            armyStyle != "all",
            armyScenario != "all",
            armyDifficulty != 0,
            armyUnit != "all",
            armySort != "recommended",
        ).count { it }
    } else 0

    PullToRefreshBox(
        isRefreshing = pullRefreshing,
        onRefresh = {
            if (!pullRefreshing) {
                pullRefreshing = true
                forceRefreshNext = true
                refreshNonce += 1
                if (subTab == LibrarySubTab.SAVED) {
                    scope.launch {
                        LibraryApiClient.fetchMeta(context, settings.online, forceRefresh = true)
                            .onSuccess { meta = it }
                        pullRefreshing = false
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val savedCount = favorites.baseIds.size + favorites.armyIds.size
                    val savedTitle = if (savedCount > 0) {
                        "${stringResource(R.string.library_title_saved)} ($savedCount)"
                    } else {
                        stringResource(R.string.library_title_saved)
                    }
                    SegmentedIconPillBar(
                        items = listOf(
                            SegmentedTabItem(LibrarySubTab.BASES, stringResource(R.string.library_title_bases), R.drawable.ic_cat_building, ArmyCatalog.townHallIcon(playerHomeTh)),
                            SegmentedTabItem(LibrarySubTab.ARMIES, stringResource(R.string.library_title_armies), R.drawable.ic_sword, "1000006"),
                            SegmentedTabItem(LibrarySubTab.SAVED, savedTitle, R.drawable.ic_star_filled),
                        ),
                        selected = subTab,
                        onSelect = onSelectSubTab,
                    )

                    if (!feedbackBanner.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ClashEmerald.copy(alpha = 0.16f))
                                .border(0.75.dp, ClashEmerald.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = feedbackBanner!!,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (subTab != LibrarySubTab.SAVED) {
                item(key = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactSearchBar(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = if (subTab == LibrarySubTab.BASES) {
                                    stringResource(R.string.lib_search_bases)
                                } else {
                                    stringResource(R.string.lib_search_armies)
                                },
                                modifier = Modifier.weight(1f),
                            )

                            val filterActive = filtersExpanded || activeSecondaryCount > 0
                            val filterColor = if (filterActive) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textPrimary
                            val filterLabel = if (activeSecondaryCount > 0) {
                                stringResource(R.string.lib_filter_count, activeSecondaryCount)
                            } else {
                                stringResource(R.string.lib_filter)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (filterActive) {
                                            (if (palette.isDark) ClashGoldBright else ClashGold).copy(alpha = 0.18f)
                                        } else {
                                            palette.cardBg
                                        },
                                    )
                                    .border(
                                        width = 0.75.dp,
                                        color = if (filterActive) {
                                            (if (palette.isDark) ClashGoldBright else ClashGold).copy(alpha = 0.5f)
                                        } else {
                                            palette.cardBorder
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { filtersExpanded = !filtersExpanded }
                                    .padding(horizontal = 12.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_filter),
                                    contentDescription = null,
                                    tint = filterColor,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = filterLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (filterActive) FontWeight.Bold else FontWeight.Medium,
                                    color = filterColor,
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (subTab == LibrarySubTab.BASES) {
                                item {
                                    ClashChoiceChip(
                                        label = stringResource(R.string.lib_region_cn),
                                        selected = baseRegion == "cn",
                                        onClick = { baseRegion = "cn" },
                                        activeTone = ClashButtonTone.EMERALD,
                                        leadingIconRes = R.drawable.ic_globe,
                                    )
                                }
                                item {
                                    ClashChoiceChip(
                                        label = stringResource(R.string.lib_region_global),
                                        selected = baseRegion == "global",
                                        onClick = { baseRegion = "global" },
                                        activeTone = ClashButtonTone.ROYAL_BLUE,
                                        leadingIconRes = R.drawable.ic_globe,
                                    )
                                }
                                item {
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(16.dp)
                                            .background(palette.cardBorder),
                                    )
                                }
                                item {
                                    ClashChoiceChip(
                                        label = stringResource(R.string.lib_pro_badge),
                                        selected = baseProOnly,
                                        onClick = { baseProOnly = !baseProOnly },
                                        activeTone = ClashButtonTone.GOLD,
                                        leadingIconRes = R.drawable.ic_trophy,
                                        assetName = ArmyCatalog.ICON_TROPHY,
                                    )
                                }
                                item {
                                    ClashChoiceChip(
                                        label = stringResource(R.string.lib_has_video),
                                        selected = baseHasVideo,
                                        onClick = { baseHasVideo = !baseHasVideo },
                                        activeTone = ClashButtonTone.ROYAL_BLUE,
                                        leadingIconRes = R.drawable.ic_play,
                                    )
                                }
                                val thOptions = if (baseVillage == "builder") {
                                    listOf(0, 10, 9, 8, 7, 6, 5, 4)
                                } else {
                                    listOf(0, 19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4)
                                }
                                items(thOptions) { th ->
                                    val label = when {
                                        th == 0 -> stringResource(R.string.lib_all)
                                        baseVillage == "builder" -> strings.bhShort(th)
                                        else -> strings.thShort(th)
                                    }
                                    ClashChoiceChip(
                                        label = label,
                                        selected = baseThFilter == th,
                                        onClick = { baseThFilter = th },
                                    )
                                }
                            } else {
                                item {
                                    ClashChoiceChip(
                                        label = stringResource(R.string.lib_pro_badge),
                                        selected = armyProOnly,
                                        onClick = { armyProOnly = !armyProOnly },
                                        activeTone = ClashButtonTone.GOLD,
                                        leadingIconRes = R.drawable.ic_trophy,
                                        assetName = ArmyCatalog.ICON_TROPHY,
                                    )
                                }
                                item {
                                    ClashChoiceChip(
                                        label = stringResource(R.string.lib_has_video),
                                        selected = armyHasVideo,
                                        onClick = { armyHasVideo = !armyHasVideo },
                                        activeTone = ClashButtonTone.ROYAL_BLUE,
                                        leadingIconRes = R.drawable.ic_play,
                                    )
                                }
                                val thOptions = listOf(0, 19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5)
                                items(thOptions) { th ->
                                    ClashChoiceChip(
                                        label = if (th == 0) stringResource(R.string.lib_all) else strings.thShort(th),
                                        selected = armyThFilter == th,
                                        onClick = { armyThFilter = th },
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = filtersExpanded) {
                            ClashCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_filter),
                                            contentDescription = null,
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.lib_filter_advanced),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                        )
                                    }
                                    if (activeSecondaryCount > 0 || baseProOnly || armyProOnly || baseHasVideo || armyHasVideo) {
                                        val resetColor = if (palette.isDark) ClashGoldBright else ClashGold
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    if (subTab == LibrarySubTab.BASES) {
                                                        baseVillage = "home"
                                                        baseCategory = "all"
                                                        baseTag = "all"
                                                        baseProOnly = false
                                                        baseHasVideo = false
                                                        baseSort = "recommended"
                                                    } else {
                                                        armyStyle = "all"
                                                        armyScenario = "all"
                                                        armyDifficulty = 0
                                                        armyUnit = "all"
                                                        armyProOnly = false
                                                        armyHasVideo = false
                                                        armySort = "recommended"
                                                    }
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_reset),
                                                contentDescription = null,
                                                tint = resetColor,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.lib_filter_reset),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = resetColor,
                                            )
                                        }
                                    }
                                }

                                if (subTab == LibrarySubTab.BASES) {
                                    Text(
                                        text = stringResource(R.string.lib_village_sort),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_village_home),
                                                selected = baseVillage == "home",
                                                onClick = {
                                                    baseVillage = "home"
                                                    baseThFilter = playerHomeTh ?: 0
                                                },
                                                leadingIconRes = R.drawable.ic_cat_building,
                                                assetName = ArmyCatalog.townHallIcon(playerHomeTh),
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_village_bh),
                                                selected = baseVillage == "builder",
                                                onClick = {
                                                    baseVillage = "builder"
                                                    baseThFilter = playerBuilderBh ?: 0
                                                },
                                                leadingIconRes = R.drawable.ic_cat_building,
                                                assetName = GameIds.BUILDER_HALL.toString(),
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_sort_rec),
                                                selected = baseSort == "recommended",
                                                onClick = { baseSort = "recommended" },
                                                activeTone = ClashButtonTone.GOLD,
                                                leadingIconRes = R.drawable.ic_sort,
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_sort_new),
                                                selected = baseSort == "newest",
                                                onClick = { baseSort = "newest" },
                                                leadingIconRes = R.drawable.ic_clock,
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_sort_hot),
                                                selected = baseSort == "hot",
                                                onClick = { baseSort = "hot" },
                                                leadingIconRes = R.drawable.ic_flame,
                                            )
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.lib_base_purpose),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                    val categories = listOf(
                                        "all" to stringResource(R.string.lib_purpose_all),
                                        "war_anti3" to stringResource(R.string.lib_purpose_anti3),
                                        "war_anti2" to stringResource(R.string.lib_purpose_anti2),
                                        "cwl" to stringResource(R.string.lib_purpose_cwl),
                                        "trophy" to stringResource(R.string.lib_purpose_trophy),
                                        "farming" to stringResource(R.string.lib_purpose_farming),
                                        "hybrid" to stringResource(R.string.lib_purpose_hybrid),
                                        "progress" to stringResource(R.string.lib_purpose_progress),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(categories) { (key, label) ->
                                            ClashChoiceChip(
                                                label = label,
                                                selected = baseCategory == key,
                                                onClick = { baseCategory = key },
                                                activeTone = ClashButtonTone.ROYAL_BLUE,
                                            )
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.lib_tactical_traits),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                    val tacticalTags = listOf(
                                        "all" to stringResource(R.string.lib_trait_all),
                                        "防飞龙" to stringResource(R.string.lib_trait_antidragon),
                                        "防根蔓" to stringResource(R.string.lib_trait_antiroot),
                                        "防电龙" to stringResource(R.string.lib_trait_antiedrag),
                                        "回字阵" to stringResource(R.string.lib_trait_ring),
                                        "引导阵" to stringResource(R.string.lib_trait_teaser),
                                        "孤岛阵" to stringResource(R.string.lib_trait_island),
                                        "双毒塔" to stringResource(R.string.lib_trait_poison),
                                        "隐身塔" to stringResource(R.string.lib_trait_invis),
                                        "护黑水" to stringResource(R.string.lib_trait_de),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(tacticalTags) { (key, label) ->
                                            ClashChoiceChip(
                                                label = label,
                                                selected = baseTag == key,
                                                onClick = { baseTag = key },
                                                activeTone = ClashButtonTone.EMERALD,
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.lib_sort_scenario),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                    val scenarios = listOf(
                                        "all" to stringResource(R.string.lib_scenario_all),
                                        "war" to stringResource(R.string.lib_scenario_war),
                                        "trophy" to stringResource(R.string.lib_scenario_trophy),
                                        "farming" to stringResource(R.string.lib_scenario_farming),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_sort_rec),
                                                selected = armySort == "recommended",
                                                onClick = { armySort = "recommended" },
                                                activeTone = ClashButtonTone.GOLD,
                                                leadingIconRes = R.drawable.ic_sort,
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_sort_new),
                                                selected = armySort == "newest",
                                                onClick = { armySort = "newest" },
                                                leadingIconRes = R.drawable.ic_clock,
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_sort_hot),
                                                selected = armySort == "hot",
                                                onClick = { armySort = "hot" },
                                                leadingIconRes = R.drawable.ic_flame,
                                            )
                                        }
                                        items(scenarios) { (key, label) ->
                                            ClashChoiceChip(
                                                label = label,
                                                selected = armyScenario == key,
                                                onClick = { armyScenario = key },
                                            )
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.lib_attack_style),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                    val styles = listOf(
                                        "all" to stringResource(R.string.lib_style_all),
                                        "air" to stringResource(R.string.lib_style_air),
                                        "spam" to stringResource(R.string.lib_style_spam),
                                        "smash" to stringResource(R.string.lib_style_smash),
                                        "blimp" to stringResource(R.string.lib_style_blimp),
                                        "queen_charge" to stringResource(R.string.lib_style_qc),
                                        "hybrid" to stringResource(R.string.lib_style_hybrid),
                                        "ground" to stringResource(R.string.lib_style_ground),
                                        "farming" to stringResource(R.string.lib_style_farming),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(styles) { (key, label) ->
                                            ClashChoiceChip(
                                                label = label,
                                                selected = armyStyle == key,
                                                onClick = { armyStyle = key },
                                                activeTone = ClashButtonTone.ROYAL_BLUE,
                                            )
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.lib_unit_diff),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                    val unitKeys = listOf(
                                        "all",
                                        "Dragon",
                                        "Root Rider",
                                        "Electro Dragon",
                                        "Yeti",
                                        "Thrower",
                                        "Witch",
                                        "Hog Rider",
                                        "Miner",
                                        "Balloon",
                                        "Goblin",
                                        "P.E.K.K.A",
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(unitKeys) { key ->
                                            val label = if (key == "all") {
                                                stringResource(R.string.lib_any_unit)
                                            } else {
                                                catalog.displayName(key, names, extraNames, resolvedLang)
                                            }
                                            ClashChoiceChip(
                                                label = label,
                                                selected = armyUnit == key,
                                                onClick = { armyUnit = key },
                                                activeTone = ClashButtonTone.GOLD,
                                                assetName = if (key == "all") null else catalog.iconFor(key),
                                            )
                                        }
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            ClashChoiceChip(
                                                label = stringResource(R.string.lib_any_diff),
                                                selected = armyDifficulty == 0,
                                                onClick = { armyDifficulty = 0 },
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = "${stringResource(R.string.lib_diff_easy)} ★",
                                                selected = armyDifficulty == 1,
                                                onClick = { armyDifficulty = 1 },
                                                activeTone = ClashButtonTone.EMERALD,
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = "${stringResource(R.string.lib_diff_med)} ★★",
                                                selected = armyDifficulty == 2,
                                                onClick = { armyDifficulty = 2 },
                                                activeTone = ClashButtonTone.EMERALD,
                                            )
                                        }
                                        item {
                                            ClashChoiceChip(
                                                label = "${stringResource(R.string.lib_diff_hard)} ★★★",
                                                selected = armyDifficulty == 3,
                                                onClick = { armyDifficulty = 3 },
                                                activeTone = ClashButtonTone.EMERALD,
                                            )
                                        }
                                    }
                                }

                                meta?.let { m ->
                                    Text(
                                        text = stringResource(
                                            R.string.lib_meta_summary,
                                            m.totalBases,
                                            m.cnBases,
                                            m.globalBases,
                                            m.totalArmies,
                                            m.totalVideos,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (subTab) {
                LibrarySubTab.BASES -> {
                    if (basesLoading && bases.isEmpty()) {
                        item(key = "bases_loading") { LoadingCard() }
                    } else if (basesFailed && bases.isEmpty()) {
                        item(key = "bases_err") {
                            FriendlyNetworkNoticeCard(
                                title = stringResource(R.string.info_badge),
                                body = stringResource(R.string.net_pull_to_retry),
                            )
                        }
                    } else if (bases.isEmpty()) {
                        item(key = "bases_empty") {
                            ClashCard {
                                Text(
                                    text = if (baseRegion == "cn") {
                                        stringResource(R.string.lib_empty_cn)
                                    } else {
                                        stringResource(R.string.lib_empty_bases)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                                if (baseRegion == "cn") {
                                    ClashButton(
                                        onClick = { baseRegion = "global" },
                                        tone = ClashButtonTone.ROYAL_BLUE,
                                        compact = true,
                                    ) {
                                        Icon(painterResource(R.drawable.ic_globe), contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(stringResource(R.string.lib_switch_global))
                                    }
                                }
                            }
                        }
                    } else {
                        items(bases, key = { it.id }) { item ->
                            BaseCard(
                                item = item,
                                useZhContent = useZhContent,
                                strings = strings,
                                isFavorited = favorites.isBaseFavorited(item.id),
                                onOpenDetail = { autoVideo ->
                                    activeDetail = DetailTarget(base = item, autoPlayVideo = autoVideo)
                                },
                                onCopyLayout = {
                                    val res = ClashDeepLinkLauncher.copyAndOpenBase(context, item)
                                    feedbackBanner = res.message
                                    scope.launch {
                                        LibraryApiClient.reportEvent(settings.online, "base", item.id, "copy")
                                    }
                                },
                                onToggleFavorite = { onToggleFavoriteBase(item) },
                            )
                        }
                        if (basesHasMore) {
                            item(key = "bases_more") {
                                LoadMoreButton(
                                    loading = basesLoading,
                                    onClick = {
                                        scope.launch {
                                            basesLoading = true
                                            LibraryApiClient.fetchBases(
                                                context = context,
                                                settings = settings.online,
                                                th = baseThFilter.takeIf { it > 0 },
                                                village = baseVillage,
                                                region = baseRegion,
                                                category = baseCategory.takeIf { it != "all" },
                                                tag = baseTag.takeIf { it != "all" },
                                                tier = if (baseProOnly) "pro" else null,
                                                q = debouncedQuery.takeIf { it.isNotEmpty() },
                                                hasVideo = baseHasVideo,
                                                sort = baseSort,
                                                lang = apiLangParam,
                                                limit = 20,
                                                offset = basesOffset,
                                            ).onSuccess { res ->
                                                val existing = bases.map { it.id }.toSet()
                                                bases = bases + res.items.filter { it.id !in existing }
                                                basesHasMore = res.hasMore
                                                basesOffset = res.nextOffset
                                            }
                                            basesLoading = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                LibrarySubTab.ARMIES -> {
                    if (armiesLoading && armies.isEmpty()) {
                        item(key = "armies_loading") { LoadingCard() }
                    } else if (armiesFailed && armies.isEmpty()) {
                        item(key = "armies_err") {
                            FriendlyNetworkNoticeCard(
                                title = stringResource(R.string.info_badge),
                                body = stringResource(R.string.net_pull_to_retry),
                            )
                        }
                    } else if (armies.isEmpty()) {
                        item(key = "armies_empty") {
                            EmptyStateCard(message = stringResource(R.string.lib_empty_armies))
                        }
                    } else {
                        items(armies, key = { it.id }) { item ->
                            ArmyCard(
                                item = item,
                                onlinePlayer = onlinePlayer,
                                export = export,
                                catalog = catalog,
                                gameCatalog = gameCatalog,
                                useZhContent = useZhContent,
                                strings = strings,
                                isFavorited = favorites.isArmyFavorited(item.id),
                                onOpenDetail = { autoVideo ->
                                    activeDetail = DetailTarget(army = item, autoPlayVideo = autoVideo)
                                },
                                onCopyArmy = {
                                    val res = ClashDeepLinkLauncher.copyAndOpenArmy(context, item, baseRegion == "cn")
                                    feedbackBanner = res.message
                                    scope.launch {
                                        LibraryApiClient.reportEvent(settings.online, "army", item.id, "copy")
                                    }
                                },
                                onToggleFavorite = { onToggleFavoriteArmy(item) },
                            )
                        }
                        if (armiesHasMore) {
                            item(key = "armies_more") {
                                LoadMoreButton(
                                    loading = armiesLoading,
                                    onClick = {
                                        scope.launch {
                                            armiesLoading = true
                                            LibraryApiClient.fetchArmies(
                                                context = context,
                                                settings = settings.online,
                                                th = armyThFilter.takeIf { it > 0 },
                                                style = armyStyle.takeIf { it != "all" },
                                                scenario = armyScenario.takeIf { it != "all" },
                                                difficulty = armyDifficulty.takeIf { it in 1..3 },
                                                unit = armyUnit.takeIf { it != "all" },
                                                tier = if (armyProOnly) "pro" else null,
                                                q = debouncedQuery.takeIf { it.isNotEmpty() },
                                                hasVideo = armyHasVideo,
                                                sort = armySort,
                                                lang = apiLangParam,
                                                limit = 20,
                                                offset = armiesOffset,
                                            ).onSuccess { res ->
                                                val existing = armies.map { it.id }.toSet()
                                                armies = armies + res.items.filter { it.id !in existing }
                                                armiesHasMore = res.hasMore
                                                armiesOffset = res.nextOffset
                                            }
                                            armiesLoading = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                LibrarySubTab.SAVED -> {
                    item(key = "personal_vault_block") {
                        PersonalVaultBlock(
                            vault = vault,
                            defaultTownHall = playerHomeTh ?: 16,
                            strings = strings,
                            onUpsertItem = onUpsertVaultItem,
                            onDeleteItem = onDeleteVaultItem,
                            onRecordWin = onRecordVaultWin,
                            onRecordLoss = onRecordVaultLoss,
                            onResetRecord = onResetVaultRecord,
                            onFeedback = { msg -> feedbackBanner = msg },
                        )
                    }
                    if (favorites.savedBases.isEmpty() && favorites.savedArmies.isEmpty()) {
                        if (vault.items.isEmpty()) {
                            item(key = "saved_empty") {
                                EmptyStateCard(message = stringResource(R.string.lib_empty_saved))
                            }
                        }
                    } else {
                        if (favorites.savedBases.isNotEmpty()) {
                            item(key = "saved_bases_hdr") {
                                SectionHeaderRow(
                                    title = stringResource(R.string.lib_saved_bases),
                                    badgeText = favorites.savedBases.size.toString(),
                                    fallbackIconRes = R.drawable.ic_cat_building,
                                )
                            }
                            items(favorites.savedBases, key = { "saved_b_${it.id}" }) { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BaseCard(
                                        item = item,
                                        useZhContent = useZhContent,
                                        strings = strings,
                                        isFavorited = true,
                                        onOpenDetail = { autoVideo ->
                                            activeDetail = DetailTarget(base = item, autoPlayVideo = autoVideo)
                                        },
                                        onCopyLayout = {
                                            val res = ClashDeepLinkLauncher.copyAndOpenBase(context, item)
                                            feedbackBanner = res.message
                                        },
                                        onToggleFavorite = { onToggleFavoriteBase(item) },
                                    )
                                    FavoriteTacticalMetaStrip(
                                        itemId = item.id,
                                        isBase = true,
                                        meta = vault.favoriteMeta[item.id],
                                        zh = useZhContent,
                                        onWin = { onRecordFavWin(item.id) },
                                        onLoss = { onRecordFavLoss(item.id) },
                                        onSaveNote = { n -> onSaveFavNote(item.id, n) },
                                    )
                                }
                            }
                        }
                        if (favorites.savedArmies.isNotEmpty()) {
                            item(key = "saved_armies_hdr") {
                                SectionHeaderRow(
                                    title = stringResource(R.string.lib_saved_armies),
                                    badgeText = favorites.savedArmies.size.toString(),
                                    fallbackIconRes = R.drawable.ic_coc_nav_army,
                                )
                            }
                            items(favorites.savedArmies, key = { "saved_a_${it.id}" }) { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ArmyCard(
                                        item = item,
                                        onlinePlayer = onlinePlayer,
                                        export = export,
                                        catalog = catalog,
                                        gameCatalog = gameCatalog,
                                        useZhContent = useZhContent,
                                        strings = strings,
                                        isFavorited = true,
                                        onOpenDetail = { autoVideo ->
                                            activeDetail = DetailTarget(army = item, autoPlayVideo = autoVideo)
                                        },
                                        onCopyArmy = {
                                            val res = ClashDeepLinkLauncher.copyAndOpenArmy(context, item, baseRegion == "cn")
                                            feedbackBanner = res.message
                                        },
                                        onToggleFavorite = { onToggleFavoriteArmy(item) },
                                    )
                                    FavoriteTacticalMetaStrip(
                                        itemId = item.id,
                                        isBase = false,
                                        meta = vault.favoriteMeta[item.id],
                                        zh = useZhContent,
                                        onWin = { onRecordFavWin(item.id) },
                                        onLoss = { onRecordFavLoss(item.id) },
                                        onSaveNote = { n -> onSaveFavNote(item.id, n) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardBg)
            .border(0.75.dp, palette.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(16.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                ),
                cursorBrush = SolidColor(if (palette.isDark) ClashGoldBright else ClashGold),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.btn_clear),
                tint = palette.textSecondary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onValueChange("") }
                    .padding(4.dp)
                    .size(16.dp),
            )
        }
    }
}

@Composable
private fun BaseCard(
    item: BaseLayoutItem,
    useZhContent: Boolean,
    strings: CoreStrings,
    isFavorited: Boolean,
    onOpenDetail: (Boolean) -> Unit,
    onCopyLayout: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val hasExactVideo = item.primaryVideo != null && item.videoMatchType == "exact"

    var retryNonce by remember(item.imageUrl, item.fallbackImageUrl) { mutableIntStateOf(0) }
    var previewBmp by remember(item.imageUrl, item.fallbackImageUrl) {
        mutableStateOf<Bitmap?>(RemoteImageCache.getPreviewMemoryCached(item.imageUrl, item.fallbackImageUrl))
    }
    val hasAnyImage = !item.imageUrl.isNullOrBlank() || !item.fallbackImageUrl.isNullOrBlank()
    var imageLoading by remember(item.imageUrl, item.fallbackImageUrl) {
        mutableStateOf(hasAnyImage && previewBmp == null)
    }
    var imageFailed by remember(item.imageUrl, item.fallbackImageUrl) { mutableStateOf(false) }

    LaunchedEffect(item.imageUrl, item.fallbackImageUrl, retryNonce) {
        val url = item.imageUrl
        val fallbackUrl = item.fallbackImageUrl
        if (url.isNullOrBlank() && fallbackUrl.isNullOrBlank()) {
            imageLoading = false
            imageFailed = false
            return@LaunchedEffect
        }
        if (previewBmp != null) {
            imageLoading = false
            imageFailed = false
            return@LaunchedEffect
        }
        imageLoading = true
        imageFailed = false
        val loaded = RemoteImageCache.getOrLoadPreview(
            context = context,
            url = url,
            maxWidthPx = 960,
            fallbackUrl = fallbackUrl,
        )
        previewBmp = loaded
        imageLoading = false
        imageFailed = loaded == null
    }

    ClashCard(
        modifier = Modifier.clickable { onOpenDetail(false) },
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(palette.slotBg),
            contentAlignment = Alignment.Center,
        ) {
            if (previewBmp != null) {
                Image(
                    bitmap = previewBmp!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                            ),
                        ),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.townHallIcon(item.thLevel),
                        fallbackRes = R.drawable.ic_cat_building,
                        size = 44.dp,
                    )
                    when {
                        imageLoading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                                )
                                Text(
                                    text = stringResource(R.string.lib_loading_preview),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        imageFailed -> {
                            ClashBadge(
                                text = stringResource(R.string.lib_retry_image),
                                bgColor = palette.cardInnerBg,
                                textColor = palette.textSecondary,
                                leadingIconRes = R.drawable.ic_info,
                                modifier = Modifier.clickable { retryNonce += 1 },
                            )
                        }
                        else -> Unit
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ClashBadge(
                    text = if (item.village == "builder") strings.bhShort(item.thLevel) else strings.thShort(item.thLevel),
                    bgColor = Color.Black.copy(alpha = 0.64f),
                    textColor = ClashGoldBright,
                    leadingIconRes = R.drawable.ic_cat_building,
                    assetName = if (item.village == "builder") GameIds.BUILDER_HALL.toString() else ArmyCatalog.townHallIcon(item.thLevel),
                )
                ClashBadge(
                    text = stringResource(if (item.region == "cn") R.string.lib_region_cn else R.string.lib_region_global),
                    bgColor = Color.Black.copy(alpha = 0.64f),
                    textColor = if (item.region == "cn") ClashEmeraldBright else ClashRoyalBlueBright,
                    leadingIconRes = R.drawable.ic_globe,
                )
                if (item.qualityTier == "pro") {
                    ClashBadge(
                        text = stringResource(R.string.lib_pro_badge),
                        bgColor = ClashGold.copy(alpha = 0.88f),
                        textColor = Color.Black,
                        leadingIconRes = R.drawable.ic_trophy,
                        assetName = ArmyCatalog.ICON_TROPHY,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (isFavorited) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
                    contentDescription = null,
                    tint = if (isFavorited) ClashGoldBright else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }

            if (hasExactVideo) {
                ClashBadge(
                    text = stringResource(R.string.lib_video_pill),
                    bgColor = ClashRoyalBlue.copy(alpha = 0.88f),
                    textColor = Color.White,
                    leadingIconRes = R.drawable.ic_play,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clickable { onOpenDetail(true) },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.localizedTitle(useZhContent),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val dateStr = formatPublishedMonth(item.publishedAt)
                val sourceDisplay = item.sourceLabel.ifBlank { item.authorName }
                val catLabel = categoryLabel(item.category)
                val baseMetaText = buildString {
                    append(catLabel)
                    append(" · ")
                    append(sourceDisplay)
                    if (dateStr.isNotEmpty()) {
                        append(" · ")
                        append(dateStr)
                    }
                }
                Text(
                    text = baseMetaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.tags.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(item.tags.take(3)) { tag ->
                            ClashBadge(
                                text = tag,
                                bgColor = palette.slotBg,
                                textColor = palette.textSecondary,
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ClashButton(
                    onClick = onCopyLayout,
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.lib_copy_base),
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (hasExactVideo) {
                    ClashButton(
                        onClick = { onOpenDetail(true) },
                        tone = ClashButtonTone.ROYAL_BLUE,
                        compact = true,
                    ) {
                        Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.lib_video_short))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArmyCard(
    item: ArmyCompItem,
    onlinePlayer: OnlinePlayer?,
    export: VillageExport? = null,
    catalog: ArmyCatalog,
    gameCatalog: GameCatalog? = null,
    useZhContent: Boolean,
    strings: CoreStrings,
    isFavorited: Boolean,
    onOpenDetail: (Boolean) -> Unit,
    onCopyArmy: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val palette = ClashTheme.colors
    val parsed = item.parsedArmy
    val readiness = remember(parsed, onlinePlayer, export, gameCatalog) {
        if (onlinePlayer != null) {
            ArmyReadinessChecker.evaluate(parsed, onlinePlayer, gameCatalog)
        } else {
            ArmyReadinessChecker.evaluateOffline(parsed, export, gameCatalog ?: GameCatalog.EMPTY)
        }
    }
    val hasExactArmyVideo = item.primaryVideo != null && item.videoMatchType == "exact"

    ClashCard(
        modifier = Modifier.clickable { onOpenDetail(false) },
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ClashBadge(
                text = strings.thShort(item.thLevel),
                bgColor = ClashGold.copy(alpha = 0.16f),
                textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                leadingIconRes = R.drawable.ic_cat_building,
                assetName = ArmyCatalog.townHallIcon(item.thLevel),
            )
            ClashBadge(
                text = styleLabel(item.style),
                bgColor = ClashRoyalBlue.copy(alpha = 0.14f),
                textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                leadingIconRes = R.drawable.ic_sword,
            )
            if (item.qualityTier == "pro") {
                ClashBadge(
                    text = stringResource(R.string.lib_pro_short),
                    bgColor = ClashGold.copy(alpha = 0.24f),
                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                    leadingIconRes = R.drawable.ic_trophy,
                    assetName = ArmyCatalog.ICON_TROPHY,
                )
            }
            if (item.housingSpace > 0) {
                Text(
                    text = stringResource(R.string.lib_housing_space, item.housingSpace),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
            Spacer(Modifier.weight(1f))
            when (readiness.level) {
                ReadinessLevel.READY -> ClashBadge(
                    text = stringResource(R.string.lib_ready),
                    bgColor = ClashEmerald.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                    leadingIconRes = R.drawable.ic_check,
                )
                ReadinessLevel.PARTIAL -> ClashBadge(
                    text = stringResource(R.string.lib_missing_short, readiness.missing.size),
                    bgColor = ClashGold.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                    leadingIconRes = R.drawable.ic_warning,
                )
                ReadinessLevel.LOW -> ClashBadge(
                    text = stringResource(R.string.lib_missing_short, readiness.missing.size),
                    bgColor = ClashCrimson.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                    leadingIconRes = R.drawable.ic_warning,
                )
                ReadinessLevel.UNKNOWN -> Unit
            }
            if (readiness.matchedActiveSuperTroops.isNotEmpty()) {
                ClashBadge(
                    text = stringResource(R.string.lib_super_on),
                    bgColor = ClashRoyalBlue.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                    leadingIconRes = R.drawable.ic_flame,
                    assetName = ArmyCatalog.ICON_SUPER_POTION,
                )
            }
            if (readiness.underleveled.isNotEmpty()) {
                ClashBadge(
                    text = stringResource(R.string.lib_low_short, readiness.underleveled.size),
                    bgColor = ClashGold.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(palette.slotBg)
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (isFavorited) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
                    contentDescription = null,
                    tint = if (isFavorited) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        val cleanTitle = item.localizedTitle(useZhContent)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val summary = item.localizedSummary(useZhContent)
            if (summary.isNotBlank() && !summary.equals(cleanTitle, ignoreCase = true)) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.tags.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(item.tags.take(3)) { tag ->
                        ClashBadge(
                            text = tag,
                            bgColor = palette.slotBg,
                            textColor = palette.textSecondary,
                        )
                    }
                }
            }
        }

        val previewUnits = remember(parsed) {
            if (parsed == null) emptyList() else (parsed.troops + parsed.spells + parsed.sieges).take(10)
        }
        if (previewUnits.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(previewUnits) { u ->
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.slotBg)
                            .border(0.75.dp, palette.slotBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AssetArtworkIcon(
                            assetName = catalog.iconFor(u.name) ?: "ic_coc_nav_army",
                            fallbackRes = if (u.type == "Spell") R.drawable.ic_cat_spell else R.drawable.ic_cat_troop,
                            size = 28.dp,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 3.5.dp, vertical = 0.5.dp),
                        ) {
                            Text(
                                text = "×${u.count}",
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val dateStr = formatPublishedMonth(item.publishedAt)
            val sourceDisplay = item.sourceLabel.ifBlank { item.authorName }
            val diffLabel = difficultyLabel(item.difficulty)
            val armyMetaText = buildString {
                append(sourceDisplay)
                append(" · ")
                append(diffLabel)
                if (dateStr.isNotEmpty()) {
                    append(" · ")
                    append(dateStr)
                }
            }
            Text(
                text = armyMetaText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (hasExactArmyVideo) {
                ClashButton(
                    onClick = { onOpenDetail(true) },
                    tone = ClashButtonTone.ROYAL_BLUE,
                    compact = true,
                ) {
                    Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.lib_video_short))
                }
            }
            ClashButton(
                onClick = onCopyArmy,
                tone = ClashButtonTone.GOLD,
                compact = true,
            ) {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.lib_copy_army),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LoadingCard() {
    val palette = ClashTheme.colors
    ClashCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
            )
            Text(
                text = stringResource(R.string.lib_loading_list),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun EmptyStateCard(message: String) {
    val palette = ClashTheme.colors
    ClashCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun LoadMoreButton(loading: Boolean, onClick: () -> Unit) {
    ClashButton(
        onClick = onClick,
        enabled = !loading,
        tone = ClashButtonTone.OAK,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            painter = painterResource(if (loading) R.drawable.ic_sync else R.drawable.ic_chevron_down),
            contentDescription = null,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(stringResource(if (loading) R.string.loading_short else R.string.lib_load_more))
    }
}

@Composable
private fun difficultyLabel(diff: Int): String = when (diff.coerceIn(1, 3)) {
    1 -> "${stringResource(R.string.lib_diff_easy)} ★"
    3 -> "${stringResource(R.string.lib_diff_hard)} ★★★"
    else -> "${stringResource(R.string.lib_diff_med)} ★★"
}

@Composable
private fun categoryLabel(raw: String): String = when (raw) {
    "war_anti3" -> stringResource(R.string.lib_purpose_anti3)
    "war_anti2" -> stringResource(R.string.lib_purpose_anti2)
    "cwl" -> stringResource(R.string.lib_purpose_cwl)
    "trophy" -> stringResource(R.string.lib_purpose_trophy)
    "farming" -> stringResource(R.string.lib_purpose_farming)
    "hybrid" -> stringResource(R.string.lib_purpose_hybrid)
    "progress" -> stringResource(R.string.lib_purpose_progress)
    "builder" -> stringResource(R.string.lib_village_bh)
    else -> raw
}

private fun formatPublishedMonth(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val fmt = SimpleDateFormat("yyyy-MM", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(epochSec * 1000L))
}

@Composable
private fun styleLabel(raw: String): String = when (raw) {
    "air" -> stringResource(R.string.lib_style_air)
    "spam" -> stringResource(R.string.lib_style_spam)
    "smash" -> stringResource(R.string.lib_style_smash)
    "blimp" -> stringResource(R.string.lib_style_blimp)
    "queen_charge" -> stringResource(R.string.lib_style_qc)
    "hybrid" -> stringResource(R.string.lib_style_hybrid)
    "farming" -> stringResource(R.string.lib_style_farming)
    else -> stringResource(R.string.lib_style_ground)
}
